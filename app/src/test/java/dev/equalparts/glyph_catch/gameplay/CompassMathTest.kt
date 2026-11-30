package dev.equalparts.glyph_catch.gameplay

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassMathTest {
    @Test
    fun `a legendary never hides straight ahead`() {
        repeat(200) { seed ->
            val target = CompassMath.target(startHeading = 10f, random = Random(seed))
            assertFalse(CompassMath.isAligned(target, heading = 10f))
        }
    }

    @Test
    fun `turning towards it finds it, across north too`() {
        assertEquals(-20f, CompassMath.relative(target = 350f, heading = 10f), 0.01f)
        assertTrue(CompassMath.isAligned(target = 350f, heading = 10f))
        assertEquals(90f, CompassMath.relative(target = 100f, heading = 10f), 0.01f)
        assertFalse(CompassMath.isAligned(target = 100f, heading = 10f))
    }

    @Test
    fun `the arrow points where it says`() {
        val size = 25
        fun litRows(angle: Float) = CompassMath.arrowFrame(size, angle).indices.filter {
            CompassMath.arrowFrame(size, angle)[it] > 0
        }.map { it / size }
        // Pointing up, the arrow reaches higher than it reaches down; pointing down, the other way round
        assertTrue(litRows(0f).min() < size - 1 - litRows(0f).max())
        assertTrue(litRows(180f).max() > size - 1 - litRows(180f).min())
    }

    @Test
    fun `more chevrons light up as the phone turns towards the legendary`() {
        val size = 25
        fun bright(angle: Float) = CompassMath.chevronFrame(size, angle).count { it == 2047 }
        assertTrue(bright(170f) < bright(90f))
        assertTrue(bright(90f) < bright(10f))
    }

    @Test
    fun `the compass arrow is bigger than the plain one`() {
        val big = CompassMath.bigArrowFrame(25, 0f).count { it > 0 }
        val plain = CompassMath.arrowFrame(25, 0f).count { it > 0 }
        assertTrue(big > plain)
    }
}
