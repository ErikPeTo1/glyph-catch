package dev.equalparts.glyph_catch.gameplay

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import dev.equalparts.glyph_catch.MainActivity
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.util.PokemonSpriteUtils

/**
 * A quiet notification while Pokémon are waiting, with a button to throw a Poké Ball right from
 * the lock screen. Unlocking resets the time with the screen off, so catching without unlocking
 * keeps it going. On by default on the Phone (4a) Pro, whose Glyph button can't catch.
 */
object WaitingNotification {
    private const val CHANNEL_ID = "waiting_pokemon"
    private const val NOTIFICATION_ID = 1001
    private const val ACTION_THROW = "dev.equalparts.glyph_catch.THROW_POKE_BALL"
    private const val ACTION_FLEE = "dev.equalparts.glyph_catch.FLEE"

    /** What was last shown, so the same queue isn't posted again (and dismissing it sticks). */
    @Volatile
    private var shown: List<String> = emptyList()

    fun canPost(context: Context): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

    /** Shows, updates or removes the notification to match the Pokémon waiting. */
    fun update(context: Context) {
        val app = context.applicationContext
        val queue = PokemonGlyphToyService.readSavedQueue(app)
        val manager = NotificationManagerCompat.from(app)
        if (queue.isEmpty() || !PreferencesManager(app).waitingNotification || !canPost(app)) {
            manager.cancel(NOTIFICATION_ID)
            shown = emptyList()
            return
        }
        val signature = queue.map { "${it.pokemonId}:${it.spawnedAtMillis}" }
        if (signature == shown) return
        shown = signature

        createChannel(app)
        val first = queue.first()
        // A nightmare doesn't say who it is (see [Nightmare])
        val nightmare = first.poolName == Nightmare.POOL
        val name = Pokemon[first.pokemonId]?.displayName.orEmpty()
        val sprite = if (nightmare) {
            null
        } else {
            BitmapFactory.decodeResource(
                app.resources,
                PokemonSpriteUtils.getColorResourceId(app, first.pokemonId, first.isShiny, first.form),
                BitmapFactory.Options().apply { inScaled = false }
            )?.let { it.scale(it.width * 2, it.height * 2, false) }
        }
        val more = queue.size - 1
        val moreText = if (more >
            0
        ) {
            app.resources.getQuantityString(R.plurals.home_encounter_more, more, more)
        } else {
            null
        }

        val flee = PendingIntent.getBroadcast(
            app,
            1,
            Intent(app, FleeReceiver::class.java).setAction(ACTION_FLEE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.icon_pokeball)
            .setLargeIcon(sprite)
            .setContentTitle(
                if (nightmare) {
                    app.getString(R.string.nightmare_title)
                } else {
                    app.getString(R.string.home_encounter_wild, name) + if (first.isShiny) " ✨" else ""
                }
            )
            .setContentText(moreText)
            .setContentIntent(openApp(app))
            .addAction(0, app.getString(R.string.home_throw_ball), throwBall(app))
            .apply { if (!first.isKeeper) addAction(0, app.getString(R.string.home_flee), flee) }
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(false)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_waiting),
            NotificationManager.IMPORTANCE_LOW
        ).apply { lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    internal fun openApp(app: Context): PendingIntent = PendingIntent.getActivity(
        app,
        0,
        Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Catches the first one waiting, no unlocking needed. */
    internal fun throwBall(app: Context): PendingIntent = PendingIntent.getBroadcast(
        app,
        0,
        Intent(app, ThrowPokeBallReceiver::class.java).setAction(ACTION_THROW),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

/**
 * A nightmare on the lock screen: it pops up with a light vibration and no sound, doesn't say who
 * it is and is gone in a few seconds. Its Poké Ball catches it without unlocking (see [Nightmare]).
 */
object NightmareNotification {
    private const val CHANNEL_ID = "nightmare"
    private const val NOTIFICATION_ID = 1002
    private const val SHOWN_MS = 9_000L
    private val VIBRATION = longArrayOf(0, 60, 220, 60)

    fun show(context: Context) {
        val app = context.applicationContext
        if (!WaitingNotification.canPost(app)) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            app.getString(R.string.notification_channel_nightmare),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = VIBRATION
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        app.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.icon_pokeball)
            .setContentTitle(app.getString(R.string.nightmare_title))
            .setContentIntent(WaitingNotification.openApp(app))
            .addAction(0, app.getString(R.string.home_throw_ball), WaitingNotification.throwBall(app))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setTimeoutAfter(SHOWN_MS)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification) }
    }

    fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
}

/** The notification's "Throw a Poké Ball": catches the first one, no unlocking needed. */
class ThrowPokeBallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        PokemonGlyphToyService.catchOne(context, from = "notification") { pending.finish() }
    }
}

/** The notification's "Flee": the first one goes away uncaught. */
class FleeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        PokemonGlyphToyService.fleeOne(context, from = "notification") { pending.finish() }
    }
}
