package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GiftReturnsTest {
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun `comes back four days after it's noticed missing`() {
        val since = GiftReturns.missingSince(had = true, returned = false, present = false, since = 0L, now = 10 * day)
        assertEquals(10 * day, since)
        assertFalse(GiftReturns.isDue(since, 13 * day))
        assertTrue(GiftReturns.isDue(since, 14 * day))
    }

    @Test
    fun `only once, and never for a gift still here or never received`() {
        assertEquals(
            0L,
            GiftReturns.missingSince(
                had = true,
                returned = true,
                present = false,
                since = day,
                now =
                9 * day
            )
        )
        assertEquals(
            0L,
            GiftReturns.missingSince(
                had = true,
                returned = false,
                present = true,
                since = day,
                now =
                9 * day
            )
        )
        assertEquals(
            0L,
            GiftReturns.missingSince(
                had = false,
                returned = false,
                present = false,
                since = 0L,
                now =
                9 * day
            )
        )
        assertFalse(GiftReturns.isDue(0L, 99 * day))
    }
}
