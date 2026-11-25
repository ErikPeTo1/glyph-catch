package dev.equalparts.glyph_catch.gameplay.animation

import kotlin.math.PI
import kotlin.math.atan2

/**
 * Progress drawn around the edge of the round Glyph Matrix, clockwise from the top, under whatever
 * the frame already shows (the clock). Dimmer than the time so the time stays easy to read.
 */
internal object ProgressRing {
    const val BRIGHTNESS = MAX_LED_BRIGHTNESS / 3

    /** The whole ring shows faintly from the start, so it's there before the first LED fills. */
    const val TRACK = MAX_LED_BRIGHTNESS / 12

    /** The outermost LEDs of a round matrix, in clockwise order from 12 o'clock. */
    fun ring(size: Int): List<Int> {
        val center = (size - 1) / 2f
        val radius = size / 2f
        fun visible(x: Int, y: Int) = x in 0 until size &&
            y in 0 until size &&
            (x - center).let { it * it } + (y - center).let { it * it } <= radius * radius
        val edge = (0 until size).flatMap { y -> (0 until size).map { x -> x to y } }.filter { (x, y) ->
            visible(x, y) && listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).any { (nx, ny) -> !visible(nx, ny) }
        }
        return edge
            .sortedBy { (x, y) -> (atan2((x - center).toDouble(), (center - y).toDouble()) + 2 * PI) % (2 * PI) }
            .map { (x, y) -> y * size + x }
    }

    /** [avoid]: LEDs the ring must leave alone (the Phone (4a) Pro clock fills almost the whole matrix). */
    fun overlay(frame: IntArray, size: Int, fraction: Float, avoid: Set<Int> = emptySet()): IntArray {
        val ring = ring(size).filter { it !in avoid }
        val lit = (ring.size * fraction.coerceIn(0f, 1f)).toInt()
        return frame.copyOf().also { out ->
            ring.forEachIndexed { i, led -> out[led] = maxOf(out[led], if (i < lit) BRIGHTNESS else TRACK) }
        }
    }
}
