package dev.equalparts.glyph_catch.gameplay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrowDetectorTest {
    @Test
    fun `a throw needs the pull and the turn together, and then a rest`() {
        val detector = ThrowDetector()
        assertFalse("a knock on the table", detector.onPull(40f, 1000))
        assertFalse("turned too late", detector.onTurn(17f, 1400))
        assertFalse("just handling it", detector.onPull(15f, 2000))
        assertFalse(detector.onTurn(18f, 2050))
        assertFalse(detector.onTurn(17f, 3000))
        assertTrue(detector.onPull(48f, 3100))
        assertFalse("still the same throw", detector.onPull(48f, 3200))
        assertFalse(detector.onTurn(17f, 7000))
        assertTrue(detector.onPull(48f, 7100))
    }
}
