package dev.equalparts.glyph_catch.gameplay

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import kotlin.math.sqrt

/**
 * Tells a throw from everything else: a strong pull (m/s², without gravity) and a quick turn of the
 * wrist (rad/s) at almost the same time. Real throws peaked at 48-97 and 16-28, handling the phone at 15 and 18.
 */
class ThrowDetector {
    private var pulledAt = Long.MIN_VALUE / 2
    private var turnedAt = Long.MIN_VALUE / 2
    private var thrownAt = Long.MIN_VALUE / 2

    fun onPull(strength: Float, now: Long): Boolean {
        if (strength >= PULL) pulledAt = now
        return check(now)
    }

    fun onTurn(speed: Float, now: Long): Boolean {
        if (speed >= TURN) turnedAt = now
        return check(now)
    }

    private fun check(now: Long): Boolean {
        if (now - pulledAt > TOGETHER_MS || now - turnedAt > TOGETHER_MS || now - thrownAt < REST_MS) return false
        thrownAt = now
        return true
    }

    companion object {
        const val PULL = 28f
        const val TURN = 10f
        const val TOGETHER_MS = 250L
        const val REST_MS = 2500L
    }
}

/**
 * Listens for a throw while a Pokémon waits. To let the phone sleep, only the tilt sensor stays on: it
 * wakes the phone when it's picked up, and then there are [LISTEN_MS] to throw, renewed while it moves.
 */
class ThrowGesture(context: Context, private val onThrow: () -> Unit) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val pull = sensors?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val turn = sensors?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val tilt = sensors?.getDefaultSensor(TYPE_TILT_DETECTOR)
    private val wakeLock = context.getSystemService(PowerManager::class.java)
        ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "glyphcatch:throw")?.apply { setReferenceCounted(false) }
    private val handler = Handler(Looper.getMainLooper())
    private val sleep = Runnable { rest() }
    private var detector = ThrowDetector()
    private var waiting = false
    private var listening = false
    private var renewedAt = 0L
    private var maxPull = 0f
    private var maxTurn = 0f

    /** Someone waits. Calling it again changes nothing. */
    fun start() {
        if (waiting || pull == null || turn == null || tilt == null) return
        waiting = true
        sensors?.registerListener(this, tilt, SensorManager.SENSOR_DELAY_NORMAL)
        // The phone may be in the hand already
        listen()
    }

    fun stop() {
        if (!waiting) return
        waiting = false
        rest()
        sensors?.unregisterListener(this)
    }

    private fun listen() {
        if (!waiting) return
        wakeLock?.acquire(LISTEN_MS + 1000)
        handler.removeCallbacks(sleep)
        handler.postDelayed(sleep, LISTEN_MS)
        renewedAt = SystemClock.elapsedRealtime()
        if (listening) return
        listening = true
        detector = ThrowDetector()
        maxPull = 0f
        maxTurn = 0f
        sensors?.registerListener(this, pull, SensorManager.SENSOR_DELAY_GAME)
        sensors?.registerListener(this, turn, SensorManager.SENSOR_DELAY_GAME)
        Log.d(TAG, "Listening")
    }

    private fun rest() {
        handler.removeCallbacks(sleep)
        if (listening) {
            listening = false
            sensors?.unregisterListener(this, pull)
            sensors?.unregisterListener(this, turn)
            Log.d(TAG, "Resting, strongest pull %.1f and turn %.1f".format(maxPull, maxTurn))
        }
        wakeLock?.takeIf { it.isHeld }?.release()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == TYPE_TILT_DETECTOR) return listen()
        if (!listening) return
        val (x, y, z) = event.values
        val size = sqrt(x * x + y * y + z * z)
        val now = event.timestamp / 1_000_000
        val thrown = if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            maxTurn = maxOf(maxTurn, size)
            // Still in the hand
            if (size > MOVING && SystemClock.elapsedRealtime() - renewedAt > RENEW_MS) listen()
            detector.onTurn(size, now)
        } else {
            maxPull = maxOf(maxPull, size)
            detector.onPull(size, now)
        }
        if (thrown) {
            Log.d(TAG, "Thrown")
            onThrow()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val TAG = "ThrowGesture"

        /** Sensor.TYPE_TILT_DETECTOR, left out of the SDK: wakes the phone when it tilts 35° or more. */
        private const val TYPE_TILT_DETECTOR = 22
        private const val LISTEN_MS = 20_000L
        private const val RENEW_MS = 2_000L
        private const val MOVING = 1f
    }
}
