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

    @Test
    fun `all waiting dots sit completely inside both round matrices`() {
        val widths25 = intArrayOf(
            7, 11, 15, 17, 19, 21, 21, 23, 23, 25, 25, 25, 25,
            25, 25, 25, 23, 23, 21, 21, 19, 17, 15, 11, 7
        )
        for ((x, y) in DOTS_25) {
            for (dy in 0..1) {
                for (dx in 0..1) {
                    val px = x + dx
                    val py = y + dy
                    val lo = (25 - widths25[py]) / 2
                    val hi = lo + widths25[py] - 1
                    assertTrue("DOTS_25 LED ($px,$py) from ($x,$y) outside row $py [$lo..$hi]", px in lo..hi)
                }
            }
        }
        for ((x, y) in DOTS_13) {
            val dx = x - 6.0
            val dy = y - 6.0
            assertTrue("DOTS_13 LED ($x,$y) outside 137-LED circle", dx * dx + dy * dy <= 6.5 * 6.5)
        }
    }
}
