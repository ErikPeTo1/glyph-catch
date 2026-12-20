package dev.equalparts.glyph_catch.gameplay

import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.gameplay.animation.MAX_LED_BRIGHTNESS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassMathTest {
    @Test
    fun `stepIndex does not bounce across plus-minus 180 degrees`() {
        assertEquals(CompassMath.stepIndex(179f), CompassMath.stepIndex(-179f))
        assertEquals(18, CompassMath.stepIndex(180f))
        assertEquals(18, CompassMath.stepIndex(-180f))
        assertEquals(0, CompassMath.stepIndex(0f))
        assertEquals(0, CompassMath.stepIndex(359f))
    }

    @Test
    fun `shouldRedraw applies circular hysteresis across wrap-around`() {
        assertTrue(CompassMath.shouldRedraw(null, 0f))
        assertFalse(CompassMath.shouldRedraw(178f, -179f))
        assertTrue(CompassMath.shouldRedraw(178f, -172f))
        assertFalse(CompassMath.shouldRedraw(10f, 14f))
        assertTrue(CompassMath.shouldRedraw(10f, 18f))
    }

    @Test
    fun `all four compass styles render valid frames on both 25x25 and 13x13 matrices`() {
        val styles = listOf(
            PreferencesManager.COMPASS_ARROW,
            PreferencesManager.COMPASS_CHEVRONS,
            PreferencesManager.COMPASS_RADAR,
            PreferencesManager.COMPASS_DIAL
        )
        for (size in listOf(25, 13)) {
            for (style in styles) {
                val far = CompassMath.frameForStyle(style, size, 180f)
                val lock = CompassMath.frameForStyle(style, size, 0f)
                assertEquals(size * size, far.size)
                assertEquals(size * size, lock.size)
                assertTrue("$style $size far empty", far.any { it > 0 })
                assertTrue("$style $size lock empty", lock.any { it > 0 })
                assertTrue("$style $size out of bounds", far.all { it in 0..MAX_LED_BRIGHTNESS })
                assertTrue("$style $size out of bounds", lock.all { it in 0..MAX_LED_BRIGHTNESS })
                assertFalse("$style $size identical at 180 and 0", far.contentEquals(lock))
            }
            val cal = CompassMath.calibratingFrame(size)
            assertTrue("calibrating $size empty", cal.any { it > 0 })
        }
    }
}
