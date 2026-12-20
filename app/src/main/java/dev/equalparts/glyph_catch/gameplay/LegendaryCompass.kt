package dev.equalparts.glyph_catch.gameplay

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.gameplay.animation.MAX_LED_BRIGHTNESS
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Legendaries hide somewhere around you (an idea from the forum): a compass on the Glyph Matrix
 * points to them, and they only show up once the top of the phone faces them. The phone has to
 * stay reasonably flat so rotation readings remain steady.
 */
object CompassMath {
    /** Five directions around you, like the forum idea had for legendaries; never straight ahead. */
    const val DIRECTIONS = 5
    private const val STEP = 360f / DIRECTIONS

    /** How close the top of the phone has to point for the legendary to show up. */
    const val TOLERANCE = 30f

    /** Minimum |r[8]| (cos of tilt from horizontal) to accept heading without gimbal lock. */
    const val FLAT_THRESHOLD = 0.55f

    /** Minimum angular movement (degrees) before redrawing to prevent jitter at step boundaries. */
    const val REDRAW_HYSTERESIS_DEGREES = 6f

    private const val BRIGHT = MAX_LED_BRIGHTNESS / 2
    private const val MEDIUM = MAX_LED_BRIGHTNESS / 4
    private const val DIM = MAX_LED_BRIGHTNESS / 14
    private const val FAINT = MAX_LED_BRIGHTNESS / 20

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
     * Quantizes [relative] into wrap-safe steps [0, steps) so ±180° maps to the same bucket
     * instead of oscillating between +18 and -18.
     */
    fun stepIndex(relative: Float, stepDegrees: Float = 10f): Int {
        val steps = (360f / stepDegrees).roundToInt().coerceAtLeast(1)
        return (normalize(relative) / stepDegrees).roundToInt() % steps
    }

    /** True when [current] moved far enough from [lastAngle] (around the circle) to justify a redraw. */
    fun shouldRedraw(lastAngle: Float?, current: Float, threshold: Float = REDRAW_HYSTERESIS_DEGREES): Boolean {
        if (lastAngle == null) return true
        return abs(relative(current, lastAngle)) >= threshold
    }

    /** Subtle center pulse shown before the first sensor reading arrives (avoids flashing 0°). */
    fun calibratingFrame(size: Int): IntArray {
        val frame = IntArray(size * size)
        val c = size / 2
        frame[c * size + c] = MEDIUM
        if (size > 13) {
            for ((dx, dy) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
                frame[(c + dy) * size + (c + dx)] = DIM
            }
        }
        return frame
    }

    /** Renders the requested compass style for either the 25×25 (Phone 3) or 13×13 (Phone 4a Pro) matrix. */
    fun frameForStyle(style: String, size: Int, angle: Float): IntArray = when (style) {
        PreferencesManager.COMPASS_CHEVRONS -> chevronFrame(size, angle)
        PreferencesManager.COMPASS_RADAR -> radarFrame(size, angle)
        PreferencesManager.COMPASS_DIAL -> dialFrame(size, angle)
        else -> bigArrowFrame(size, angle)
    }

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
            if (insideCircle(size, px, py)) {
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
            plot(c + dx * t, c + dy * t, MEDIUM)
            t += 0.4f
        }
        // Head: two strokes back from the tip, 35° either side (38° on 13×13 for crisp diagonal)
        val tipX = c + dx * length
        val tipY = c + dy * length
        val headAngle = if (size <= 13) 38.0 else 35.0
        val headLen = if (size <= 13) 3.1f else size * 0.22f * scale
        for (side in listOf(-1, 1)) {
            val back = rad + PI + side * Math.toRadians(headAngle)
            var s = 0f
            while (s <= headLen) {
                plot(tipX + sin(back).toFloat() * s, tipY - cos(back).toFloat() * s, BRIGHT)
                s += 0.4f
            }
        }
        return frame
    }

    /** How close the top of the phone points to the legendary: 1 straight at it, 0 right behind. */
    fun closeness(relative: Float): Float = 1f - abs(relative) / 180f

    /** The compass arrow: thick on 25×25, crisp 1-LED stroke on 13×13. */
    fun bigArrowFrame(size: Int, angle: Float): IntArray = if (size <= 13) {
        arrowFrame(size, angle, thick = false, scale = 1.02f)
    } else {
        arrowFrame(size, angle, thick = true, scale = 1.25f)
    }

    /**
     * Directional chevrons towards the legendary, lighting up one by one as the phone turns
     * towards it (3 chevrons on 25×25, 2 crisp chevrons on 13×13).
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
            if (insideCircle(size, px, py)) {
                frame[py * size + px] = maxOf(frame[py * size + px], brightness)
            }
        }
        val count = if (size <= 13) 2 else 3
        val lit = if (count == 2) {
            if (closeness(angle) > 0.65f) 2 else 1
        } else {
            (closeness(angle) * 3).toInt().coerceIn(0, 2) + 1
        }
        for (i in 0 until count) {
            val brightness = if (i < lit) BRIGHT else FAINT
            val tip = if (size <= 13) 0.5f + 3.6f * i else size * (0.04f + 0.18f * i)
            val tipX = c + dx * tip
            val tipY = c + dy * tip
            val armLen = if (size <= 13) 3.1f else size * 0.2f
            for (side in listOf(-1, 1)) {
                val back = rad + PI + side * Math.toRadians(50.0)
                var s = 0f
                while (s <= armLen) {
                    plot(tipX + sin(back).toFloat() * s, tipY - cos(back).toFloat() * s, brightness)
                    s += 0.4f
                }
            }
        }
        return frame
    }

    /**
     * Nothing Radar: faint perimeter ring, bright directional arc pointing at the legendary, and
     * a center core that grows as you align. Closes into a full ring when locked on.
     */
    fun radarFrame(size: Int, angle: Float): IntArray {
        val frame = IntArray(size * size)
        val c = (size - 1) / 2f
        val close = closeness(angle)
        val targetRad = Math.toRadians(angle.toDouble())
        val ringMin = if (size <= 13) 5.0 else 9.6
        val ringMax = if (size <= 13) 6.6 else 11.7
        val coreR = if (size <= 13) 0.8 + close * 2.1 else 1.6 + close * 3.8
        val arcBright = if (size <= 13) 0.52 else 0.48
        val arcSoft = if (size <= 13) 0.80 else 0.72

        for (y in 0 until size) {
            for (x in 0 until size) {
                if (!insideCircle(size, x, y)) continue
                val rx = (x - c).toDouble()
                val ry = (y - c).toDouble()
                val r = hypot(rx, ry)
                var value = 0
                if (r in ringMin..ringMax) {
                    val a = atan2(rx, -ry)
                    var diff = abs(a - targetRad)
                    if (diff > PI) diff = 2.0 * PI - diff
                    value = when {
                        close > 0.92f -> BRIGHT
                        diff < arcBright -> BRIGHT
                        diff < arcSoft -> MEDIUM
                        else -> DIM
                    }
                }
                if (r <= coreR) {
                    val coreBright = (BRIGHT * (0.35f + close * 0.65f)).roundToInt()
                    value = maxOf(value, coreBright)
                }
                frame[y * size + x] = value
            }
        }
        return frame
    }

    /**
     * Orbital Dial: clean circular track with a fixed 12-o'clock gate and a bright orbiting
     * beacon that snaps into the top notch when aligned, illuminating the full dial.
     */
    fun dialFrame(size: Int, angle: Float): IntArray {
        val frame = IntArray(size * size)
        val c = (size - 1) / 2f
        val close = closeness(angle)
        val targetRad = Math.toRadians(angle.toDouble())
        val ringMin = if (size <= 13) 5.0 else 9.7
        val ringMax = if (size <= 13) 6.6 else 11.2
        val trackValue = if (close > 0.92f) (BRIGHT * 0.85f).roundToInt() else DIM

        for (y in 0 until size) {
            for (x in 0 until size) {
                if (!insideCircle(size, x, y)) continue
                val r = hypot((x - c).toDouble(), (y - c).toDouble())
                if (r in ringMin..ringMax) frame[y * size + x] = trackValue
            }
        }

        fun plot(x: Float, y: Float, brightness: Int) {
            val px = x.roundToInt()
            val py = y.roundToInt()
            if (insideCircle(size, px, py)) {
                frame[py * size + px] = maxOf(frame[py * size + px], brightness)
            }
        }

        // Fixed 12-o'clock gate and tiny center reference
        if (size <= 13) {
            plot(5f, 1f, MEDIUM)
            plot(7f, 1f, MEDIUM)
            plot(6f, 6f, DIM)
            val bx = c + sin(targetRad).toFloat() * 5.3f
            val by = c - cos(targetRad).toFloat() * 5.3f
            plot(bx, by, BRIGHT)
            plot(bx + 0.6f, by, (BRIGHT * 0.75f).roundToInt())
            plot(bx - 0.6f, by, (BRIGHT * 0.75f).roundToInt())
            plot(bx, by + 0.6f, (BRIGHT * 0.75f).roundToInt())
            plot(bx, by - 0.6f, (BRIGHT * 0.75f).roundToInt())
        } else {
            for ((gx, gy) in listOf(10f to 1f, 10f to 2f, 14f to 1f, 14f to 2f)) plot(gx, gy, MEDIUM)
            for ((cx, cy) in listOf(12f to 12f, 11f to 12f, 13f to 12f, 12f to 11f, 12f to 13f)) plot(cx, cy, DIM)
            val bx = c + sin(targetRad).toFloat() * 10.2f
            val by = c - cos(targetRad).toFloat() * 10.2f
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val dist = hypot(dx.toDouble(), dy.toDouble())
                    plot(bx + dx, by + dy, if (dist < 1.1) BRIGHT else (BRIGHT * 0.65f).roundToInt())
                }
            }
        }
        return frame
    }

    private fun insideCircle(size: Int, x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        val c = (size - 1) / 2.0
        val r = size / 2.0
        val dx = x - c
        val dy = y - c
        return dx * dx + dy * dy <= r * r
    }

    /** The direction the top of the phone points, in degrees, from a rotation vector. */
    fun heading(rotationVector: FloatArray): Float {
        val r = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(r, rotationVector)
        // The device's y axis (its top) in world coordinates: east and north parts
        return normalize(Math.toDegrees(atan2(r[1].toDouble(), r[4].toDouble())).toFloat())
    }

    /**
     * Same as [heading], or null when the phone is tilted too far from flat (|r[8]| < [FLAT_THRESHOLD]),
     * preventing vertical gimbal lock from spinning the arrow wildly.
     */
    fun headingOrNull(rotationVector: FloatArray): Float? {
        val r = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(r, rotationVector)
        if (abs(r[8]) < FLAT_THRESHOLD) return null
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
    private var lastDrawnAngle: Float? = null
    private var latchOnAlign = false
    var aligned = false
        private set
    var hasReading = false
        private set
    var relative = 0f
        private set
    var isRunning = false
        private set

    val isAvailable: Boolean get() = sensor != null

    /**
     * Starts listening to rotation updates. Pass [latchOnAlign] = true on phones without a Glyph
     * catch button (Phone 4a Pro) so flipping the phone face-up after aligning keeps it unlocked.
     */
    fun start(latchOnAlign: Boolean = false) {
        this.latchOnAlign = latchOnAlign
        if (sensor == null || isRunning) return
        isRunning = true
        aligned = false
        hasReading = false
        lastStep = null
        lastDrawnAngle = null
        sensors?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        if (!isRunning) return
        sensors?.unregisterListener(this)
        isRunning = false
        target = null
        lastStep = null
        lastDrawnAngle = null
        aligned = false
        hasReading = false
        latchOnAlign = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (latchOnAlign && aligned) return
        val heading = CompassMath.headingOrNull(event.values) ?: return
        val goal = target ?: CompassMath.target(heading).also { target = it }
        val relative = CompassMath.relative(goal, heading)
        val nowAligned = CompassMath.isAligned(goal, heading)
        val step = if (nowAligned) Int.MAX_VALUE else CompassMath.stepIndex(relative)
        val stateChanged = nowAligned != aligned || !hasReading
        if (!stateChanged && (step == lastStep || !CompassMath.shouldRedraw(lastDrawnAngle, relative))) return
        lastStep = step
        lastDrawnAngle = relative
        hasReading = true
        aligned = nowAligned
        this.relative = relative
        onChange(nowAligned, relative)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
