package dev.equalparts.glyph_catch.gameplay.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressRingTest {
    private fun lit(frame: IntArray) = frame.indices.filter { frame[it] > 0 }.toSet()
    private fun filled(frame: IntArray) = frame.indices.filter { frame[it] >= ProgressRing.BRIGHTNESS }.toSet()

    @Test
    fun `the whole ring shows faintly from the start and fills up by the end`() {
        listOf(13, 25).forEach { size ->
            val blank = IntArray(size * size)
            val ring = ProgressRing.ring(size).toSet()
            val start = ProgressRing.overlay(blank, size, 0f)
            assertEquals(ring, lit(start))
            assertTrue(filled(start).isEmpty())
            assertEquals(ring, filled(ProgressRing.overlay(blank, size, 1f)))
        }
    }

    @Test
    fun `it fills clockwise from the top`() {
        val size = 25
        val ring = ProgressRing.ring(size)
        val first = ring.first()
        assertEquals(0, first / size)
        val quarter = filled(ProgressRing.overlay(IntArray(size * size), size, 0.25f))
        // A quarter of the way round only fills the top-right part
        assertTrue(quarter.isNotEmpty())
        assertTrue(quarter.all { it % size >= size / 2 && it / size <= size / 2 })
    }

    @Test
    fun `on the Phone (4a) Pro it never touches the clock digits`() {
        val size = SmallClock.SIZE
        val ring = lit(ProgressRing.overlay(IntArray(size * size), size, 1f, SmallClock.reach))
        assertTrue("the ring still shows", ring.size >= 8)
        for (hour in 0..23) {
            for (minute in 0..59) {
                val digits = lit(SmallClock.render(hour, minute, padHour = true))
                assertTrue("$hour:$minute", digits.none { it in ring })
            }
        }
    }
}
