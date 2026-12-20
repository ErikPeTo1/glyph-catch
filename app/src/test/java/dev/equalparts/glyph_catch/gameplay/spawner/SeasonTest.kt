package dev.equalparts.glyph_catch.gameplay.spawner

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class SeasonTest {
    @Test
    fun `seasons flip south of the equator`() {
        assertEquals(Season.WINTER, Season.of(Calendar.DECEMBER, southern = false))
        assertEquals(Season.SUMMER, Season.of(Calendar.DECEMBER, southern = true))
        assertEquals(Season.SPRING, Season.of(Calendar.APRIL, southern = false))
        assertEquals(Season.AUTUMN, Season.of(Calendar.APRIL, southern = true))
        assertEquals(Season.WINTER, Season.of(Calendar.JULY, southern = true))
        assertEquals(Season.SPRING, Season.of(Calendar.OCTOBER, southern = true))
    }
}
