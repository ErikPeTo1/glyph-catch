package dev.equalparts.glyph_catch.gameplay

import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.util.Log
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphMatrixManager
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.gameplay.animation.GlyphMatrixHelper
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.widget.WidgetUpdater
import kotlin.coroutines.resume
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Draws on the Glyph Matrix from the app while the phone is in use, when the Glyph Toy is off,
 * so a Pokémon caught from the app or a widget still gets its animation on the back.
 */
object AppMatrix {
    private const val TAG = "AppMatrix"
    private const val CONNECT_TIMEOUT_MS = 3000L
    private const val BALL_HOLD_MS = 900L
    private const val FRAME_MS = 100L
    private const val FIRST_FRAME_MS = 500L
    private const val SHOW_CAUGHT_MS = 2500L
    private const val SHAKE_MS = 350L
    private const val WAKE_LOCK_MS = 10_000L
    private const val TOY_OFF_MS = 1500L
    private const val SLICE_MS = 250L
    private const val FADE_STEPS = 4
    private const val FADE_STEP_MS = 250L

    private val mutex = Mutex()

    /** Whether a catch is playing; further catches wait until it ends. */
    @Volatile
    var isPlaying = false
        private set

    suspend fun playCatch(context: Context, caught: CaughtPokemon) = withContext(Dispatchers.Default) {
        mutex.withLock {
            isPlaying = true
            // Locking the phone mid-catch would otherwise freeze the animation until it wakes up
            val wakeLock = context.applicationContext.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "glyphcatch:app_matrix")
                ?.apply { runCatching { acquire(WAKE_LOCK_MS) } }
            try {
                val app = context.applicationContext
                val gmm = connect(app) ?: return@withLock
                try {
                    for ((frame, millis) in catchFrames(GlyphMatrixHelper(app, GlyphDevice.matrixSize), caught)) {
                        gmm.setAppMatrixFrame(frame)
                        delay(millis)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Couldn't draw the catch", e)
                } finally {
                    runCatching { gmm.closeAppMatrix() }
                    runCatching { gmm.unInit() }
                }
            } finally {
                isPlaying = false
                wakeLock?.takeIf { it.isHeld }?.let { runCatching { it.release() } }
            }
        }
    }

    /**
     * Darkrai on the back while it waits in a nightmare, like a light about to fail: dim, with
     * irregular cuts, well under 3 flashes a second. It stops as soon as it's caught; when its time
     * is up or the screen goes off it fades, and leaves the queue if the toy is still off.
     * The small matrix of the Phone (4a) Pro can't show it: there, only the notification.
     */
    fun playNightmare(context: Context, spawn: PersistentSpawn) {
        val app = context.applicationContext
        CatchRecorder.scope.launch {
            // The toy is still switching off, and it shares the SDK's manager
            delay(TOY_OFF_MS)
            val power = app.getSystemService(PowerManager::class.java)
            fun waiting() = PokemonGlyphToyService.readSavedQueue(app)
                .any { it.poolName == Nightmare.POOL && it.spawnedAtMillis == spawn.spawnedAtMillis }
            fun goesOn() = waiting() &&
                !Nightmare.hasFaded(spawn.spawnedAtMillis, System.currentTimeMillis(), power?.isInteractive == true)

            val wakeLock = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "glyphcatch:nightmare")
                ?.apply { runCatching { acquire(Nightmare.LASTS_MILLIS) } }
            try {
                val helper = GlyphMatrixHelper(app, GlyphDevice.matrixSize)
                if (helper.matrixSize >= 25) {
                    mutex.withLock {
                        connect(app)?.let {
                            flicker(it, helper, spawn, ::goesOn) {
                                waiting() &&
                                    power?.isInteractive == true
                            }
                        }
                    }
                }
                while (goesOn()) delay(SLICE_MS)
                if (waiting() && !PokemonGlyphToyService.isRunning) {
                    PokemonGlyphToyService.updateSavedQueue(app) { queue ->
                        queue.filterNot { it.poolName == Nightmare.POOL }
                    }
                    NightmareNotification.cancel(app)
                    WidgetUpdater.refresh(app)
                }
            } finally {
                wakeLock?.takeIf { it.isHeld }?.let { runCatching { it.release() } }
            }
        }
    }

    private suspend fun flicker(
        gmm: GlyphMatrixManager,
        helper: GlyphMatrixHelper,
        spawn: PersistentSpawn,
        goesOn: () -> Boolean,
        fadesOnScreen: () -> Boolean
    ) {
        val sprite = helper.renderPokemonFrame(spawn.pokemonId, invertColors = spawn.isShiny, form = spawn.form)
        val blank = helper.renderBlankFrame()

        // Waits in short slices, so a catch never waits long; false once it's over
        suspend fun hold(millis: Long): Boolean {
            var left = millis
            while (left > 0) {
                if (!goesOn()) return false
                delay(minOf(SLICE_MS, left))
                left -= SLICE_MS
            }
            return goesOn()
        }

        try {
            while (true) {
                gmm.setAppMatrixFrame(helper.adjustBrightness(sprite, Random.nextDouble(0.2, 0.5).toFloat()))
                if (!hold(Random.nextLong(500, 1500))) break
                gmm.setAppMatrixFrame(blank)
                if (!hold(Random.nextLong(150, 500))) break
            }
            // Caught, the catch animation follows; with the screen off, the toy is coming back
            if (fadesOnScreen()) {
                for (step in FADE_STEPS downTo 1) {
                    gmm.setAppMatrixFrame(helper.adjustBrightness(sprite, 0.4f * step / FADE_STEPS))
                    delay(FADE_STEP_MS)
                }
                gmm.setAppMatrixFrame(blank)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't draw the nightmare", e)
        } finally {
            runCatching { gmm.closeAppMatrix() }
            runCatching { gmm.unInit() }
        }
    }

    /**
     * Equal Parts' catch animation, then the Pokémon caught. The small matrix of the Phone (4a) Pro
     * can't show either, so its Poké Ball shakes instead.
     */
    private fun catchFrames(helper: GlyphMatrixHelper, caught: CaughtPokemon): List<Pair<IntArray, Long>> {
        if (helper.matrixSize < 25) {
            val ball = helper.renderPokeBallFrame(false)
            val flash = helper.renderPokeBallFrame(true)
            val blank = helper.renderBlankFrame()
            return listOf(ball to SHAKE_MS, blank to SHAKE_MS, ball to SHAKE_MS, blank to SHAKE_MS) +
                listOf(ball to BALL_HOLD_MS, flash to SHAKE_MS, ball to SHOW_CAUGHT_MS)
        }
        val animation = helper.loadCatchAnimationFrames().mapIndexed { index, frame ->
            frame to if (index == 0) FIRST_FRAME_MS else FRAME_MS
        }
        val pokemon = helper.renderPokemonFrame(caught.speciesId, invertColors = caught.isShiny, form = caught.form)
        return animation + (animation.last().first to BALL_HOLD_MS) + (pokemon to SHOW_CAUGHT_MS)
    }

    private suspend fun connect(app: Context): GlyphMatrixManager? = withTimeoutOrNull(CONNECT_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val gmm = GlyphMatrixManager.getInstance(app)
            if (gmm == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            gmm.init(object : GlyphMatrixManager.Callback {
                override fun onServiceConnected(name: ComponentName?) {
                    runCatching {
                        gmm.register(if (GlyphDevice.isPhone4aPro) Glyph.DEVICE_25111p else Glyph.DEVICE_23112)
                    }
                    if (continuation.isActive) continuation.resume(gmm)
                }

                override fun onServiceDisconnected(name: ComponentName?) {}
            })
        }
    }
}
