package dev.equalparts.glyph_catch.gameplay

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dev.equalparts.glyph_catch.gameplay.animation.MAX_LED_BRIGHTNESS
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Legendaries hide somewhere around you (an idea from the forum): an arrow on the Glyph Matrix
 * points to them, and they only show up, and can be caught, once the top of the phone faces
 * them. The phone has to lie flat, as it does face-down on a table.
 */
object CompassMath {
    /** Five directions around you, like the forum idea had for legendaries; never straight ahead. */
    const val DIRECTIONS = 5
    private const val STEP = 360f / DIRECTIONS

    /** How close the top of the phone has to point for the legendary to show up. */
    const val TOLERANCE = 30f

    fun target(startHeading: Float, random: Random = Random): Float =
        normalize(startHeading + STEP * random.nextInt(1, DIRECTIONS))

    /** Where the target is from where the phone points, -180..180, clockwise seen from above. */
    fun relative(target: Float, heading: Float): Float {
        val d = normalize(target - heading)
        return if (d > 180f) d - 360f else d
    }

    fun isAligned(target: Float, heading: Float): Boolean = abs(relative(target, heading)) <= TOLERANCE

    fun normalize(angle: Float): Float = ((angle % 360f) + 360f) % 360f

    /**
     * An arrow from the centre towards [angle] (0 = the top of the phone, clockwise as seen on
     * the back), as a matrix frame.
     */
    fun arrowFrame(size: Int, angle: Float, thick: Boolean = false, scale: Float = 1f): IntArray {
        val frame = IntArray(size * size)
        val c = (size - 1) / 2f
        val rad = Math.toRadians(angle.toDouble())
        val dx = sin(rad).toFloat()
        val dy = -cos(rad).toFloat()
        fun dot(x: Float, y: Float, brightness: Int) {
            val px = x.roundToInt()
            val py = y.roundToInt()
            if (px in 0 until size &&
                py in 0 until size
            ) {
                frame[py * size + px] = maxOf(frame[py * size + px], brightness)
            }
        }

        // A thick arrow draws each point again half a LED to either side, across the stroke
        fun plot(x: Float, y: Float, brightness: Int) {
            dot(x, y, brightness)
            if (thick) {
                dot(x - dy * 0.6f, y + dx * 0.6f, brightness)
                dot(x + dy * 0.6f, y - dx * 0.6f, brightness)
            }
        }
        val length = size * 0.38f * scale
        // Shaft
        var t = -length * 0.5f
        while (t <= length) {
            plot(c + dx * t, c + dy * t, MAX_LED_BRIGHTNESS / 4)
            t += 0.5f
        }
        // Head: two strokes back from the tip, 35° either side
        val tipX = c + dx * length
        val tipY = c + dy * length
        for (side in listOf(-1, 1)) {
            val back = rad + Math.PI + side * Math.toRadians(35.0)
            var s = 0f
            while (s <= size * 0.22f * scale) {
                plot(tipX + sin(back).toFloat() * s, tipY - cos(back).toFloat() * s, MAX_LED_BRIGHTNESS / 2)
                s += 0.5f
            }
        }
        return frame
    }

    /** How close the top of the phone points to the legendary: 1 straight at it, 0 right behind. */
    fun closeness(relative: Float): Float = 1f - abs(relative) / 180f

    /** The compass arrow: thick and reaching almost to the edge of the matrix. */
    fun bigArrowFrame(size: Int, angle: Float): IntArray = arrowFrame(size, angle, thick = true, scale = 1.25f)

    /**
     * Three chevrons in a row towards the legendary, lighting up one by one as the phone turns
     * towards it: one when it points away, all three when it's close.
     */
    fun chevronFrame(size: Int, angle: Float): IntArray {
        val frame = IntArray(size * size)
        val c = (size - 1) / 2f
        val rad = Math.toRadians(angle.toDouble())
        val dx = sin(rad).toFloat()
        val dy = -cos(rad).toFloat()
        fun plot(x: Float, y: Float, brightness: Int) {
            val px = x.roundToInt()
            val py = y.roundToInt()
            if (px in 0 until size &&
                py in 0 until size
            ) {
                frame[py * size + px] = maxOf(frame[py * size + px], brightness)
            }
        }
        val lit = (closeness(angle) * 3).toInt().coerceIn(0, 2) + 1
        for (i in 0 until 3) {
            val brightness = if (i < lit) MAX_LED_BRIGHTNESS / 2 else MAX_LED_BRIGHTNESS / 20
            val tip = size * (0.04f + 0.18f * i)
            val tipX = c + dx * tip
            val tipY = c + dy * tip
            for (side in listOf(-1, 1)) {
                val back = rad + Math.PI + side * Math.toRadians(50.0)
                var s = 0f
                while (s <= size * 0.2f) {
                    plot(tipX + sin(back).toFloat() * s, tipY - cos(back).toFloat() * s, brightness)
                    s += 0.5f
                }
            }
        }
        return frame
    }

    /** The direction the top of the phone points, in degrees, from a rotation vector. */
    fun heading(rotationVector: FloatArray): Float {
        val r = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(r, rotationVector)
        // The device's y axis (its top) in world coordinates: east and north parts
        return normalize(Math.toDegrees(atan2(r[1].toDouble(), r[4].toDouble())).toFloat())
    }
}

/** Listens to the phone turning while a legendary hides, and tells the toy what to draw. */
class LegendaryCompass(context: Context, private val onChange: (aligned: Boolean, relative: Float) -> Unit) :
    SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)

    // Relative turning is all it needs, so no magnetometer (steadier indoors)
    private val sensor: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private var target: Float? = null
    private var lastStep: Int? = null
    var aligned = false
        private set
    var relative = 0f
        private set
    var isRunning = false
        private set

    val isAvailable: Boolean get() = sensor != null

    fun start() {
        if (sensor == null || isRunning) return
        isRunning = true
        aligned = false
        sensors?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        if (!isRunning) return
        sensors?.unregisterListener(this)
        isRunning = false
        target = null
        lastStep = null
        aligned = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val heading = CompassMath.heading(event.values)
        val goal = target ?: CompassMath.target(heading).also { target = it }
        val relative = CompassMath.relative(goal, heading)
        val nowAligned = CompassMath.isAligned(goal, heading)
        // Redraw only when the arrow would really move (every 10°) or the legendary appears
        val step = if (nowAligned) Int.MAX_VALUE else (relative / 10f).roundToInt()
        if (step == lastStep) return
        lastStep = step
        aligned = nowAligned
        this.relative = relative
        onChange(nowAligned, relative)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
