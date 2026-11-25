package dev.equalparts.glyph_catch.gameplay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.equalparts.glyph_catch.MainActivity
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.FOSSILS
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Revival
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.util.ItemSpriteUtils
import java.util.concurrent.TimeUnit

/**
 * A delivery-tracker style notification while Ada revives a fossil: a bar that fills up with the
 * fossil riding along it and a countdown, promoted to a Live Update where the system allows it.
 */
object ReviveNotification {
    private const val CHANNEL_ID = "revival"
    private const val NOTIFICATION_ID = 1002
    private const val WORK_NAME = "revive_notification"
    private const val REFRESH_MINUTES = 5L

    // Notification.EXTRA_REQUEST_PROMOTED_ONGOING, public from API 36.1; plain extras work before that
    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

    /**
     * Shows, updates or removes the notification to match the lab, and keeps it ticking. [restart]
     * posts it afresh, so Nothing OS lets go of a progress bar it was drawing on the matrix.
     */
    fun update(context: Context, restart: Boolean = false) {
        val app = context.applicationContext
        val preferences = PreferencesManager(app)
        val manager = app.getSystemService(NotificationManager::class.java)
        if (restart) manager.cancel(NOTIFICATION_ID)
        val work = WorkManager.getInstance(app)
        // The ring around the clock shows right away instead of at the next minute
        PokemonGlyphToyService.refreshIdleDisplay()
        if (!Revival.isReviving(preferences) || !WaitingNotification.canPost(app)) {
            manager.cancel(NOTIFICATION_ID)
            work.cancelUniqueWork(WORK_NAME)
            return
        }
        createChannel(app)
        val species = preferences.reviveSpecies
        val name = Pokemon[species]?.displayName.orEmpty()
        val fossil = FOSSILS.entries.firstOrNull { it.value == species }?.key
        val open = PendingIntent.getActivity(
            app,
            NOTIFICATION_ID,
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.icon_pokeball)
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)

        val now = System.currentTimeMillis()
        if (Revival.isReady(preferences, now)) {
            builder
                .setContentTitle(app.getString(R.string.revive_notification_ready, name))
                .setContentText(app.getString(R.string.revive_notification_ready_text))
                .setAutoCancel(true)
            work.cancelUniqueWork(WORK_NAME)
        } else {
            val percent = (Revival.progress(preferences.reviveStartedAt, preferences.reviveReadyAt, now) * 100).toInt()
            builder
                .setContentTitle(app.getString(R.string.revive_notification_title, name))
                .setOngoing(true)
                .setWhen(preferences.reviveReadyAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
            // Nothing OS draws any notification's progress bar on the Glyph Matrix (Live Update or
            // not), so the bar is only there when the player picked it over Glyph Catch's own ring;
            // otherwise the countdown says it all
            if (preferences.matrixProgress == PreferencesManager.PROGRESS_NOTHING) {
                builder.extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    val style = Notification.ProgressStyle()
                        .setStyledByProgress(true)
                        .setProgressSegments(listOf(Notification.ProgressStyle.Segment(100)))
                        .setProgress(percent)
                    fossil?.let { ItemSpriteUtils.getColorResourceId(app, it) }?.takeIf { it != 0 }?.let {
                        style.setProgressTrackerIcon(Icon.createWithResource(app, it))
                    }
                    builder.setStyle(style)
                } else {
                    builder.setProgress(100, percent, false)
                }
            }
            val left = preferences.reviveReadyAt - now
            work.enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<Worker>()
                    .setInitialDelay(minOf(left, TimeUnit.MINUTES.toMillis(REFRESH_MINUTES)), TimeUnit.MILLISECONDS)
                    .build()
            )
        }
        runCatching { manager.notify(NOTIFICATION_ID, builder.build()) }
    }

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_revival),
            NotificationManager.IMPORTANCE_LOW
        ).apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            update(applicationContext)
            return Result.success()
        }
    }
}
