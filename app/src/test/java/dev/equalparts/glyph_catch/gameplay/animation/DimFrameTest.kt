package dev.equalparts.glyph_catch.gameplay.animation

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DimFrameTest {
    @Test
    fun `dimming keeps brighter LEDs brighter across the full SDK range`() {
        val frame = IntArray(MAX_LED_BRIGHTNESS + 1) { it }
        val dimmed = dimFrame(frame, 0.45f)
        for (i in 1 until dimmed.size) assertTrue("LED $i got darker than ${i - 1}", dimmed[i] >= dimmed[i - 1])
        assertTrue(dimmed.last() in 1840..1845)

        // Lower brightness (0.6f) must not flatten highlights above 2047
        val highlights = dimFrame(intArrayOf(3400, 4095), 0.6f)
        assertTrue(highlights[1] > highlights[0])
        assertTrue(highlights[1] > 2400)
    }

    @Test
    fun `full brightness leaves the frame alone`() {
        val frame = intArrayOf(0, 767, 2047, 4095)
        assertArrayEquals(frame, dimFrame(frame, 1f))
    }
}
