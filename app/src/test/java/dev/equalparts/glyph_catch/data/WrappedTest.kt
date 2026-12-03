package dev.equalparts.glyph_catch.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WrappedTest {
    private val day = LocalDate.of(2027, 3, 10)

    @Test
    fun `the longest streak counts consecutive days only`() {
        val days = setOf(1, 2, 3, 5, 6, 7, 8, 20).map { LocalDate.of(2027, 1, it) }.toSet()
        assertEquals(4, longestStreak(days))
        assertEquals(0, longestStreak(emptySet()))
        // Across months
        assertEquals(2, longestStreak(setOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 1))))
    }

    @Test
    fun `tiers go by thresholds`() {
        assertEquals(Tier.LOW, tier(9, 10, 30))
        assertEquals(Tier.MID, tier(10, 10, 30))
        assertEquals(Tier.HIGH, tier(30, 10, 30))
    }

    @Test
    fun `minutes go to the companion and the team, each year apart`() {
        val pikachu = CaughtPokemon(id = "a", speciesId = 25)
        val eevee = CaughtPokemon(id = "b", speciesId = 133, isShiny = true)
        var raw: String? = null
        raw = WrappedLog.withMinutes(raw, pikachu, listOf(eevee, pikachu), 30, day)
        raw = WrappedLog.withMinutes(raw, eevee, listOf(pikachu, eevee), 10, day)
        raw = WrappedLog.withMinutes(raw, pikachu, emptyList(), 5, day)
        raw = WrappedLog.withMinutes(raw, eevee, emptyList(), 99, LocalDate.of(2028, 1, 1))

        val year = WrappedLog.year(raw, 2027)
        assertEquals(45, year.minutes)
        assertEquals(35, year.companion.getValue("a").minutes)
        assertEquals(10, year.companion.getValue("b").minutes)
        // The same team in another order is the same team
        assertEquals(40, year.team.getValue("a,b").minutes)
        assertEquals(true, year.companion.getValue("b").members.single().shiny)
        assertEquals(99, WrappedLog.year(raw, 2028).minutes)
    }

    @Test
    fun `catches and releases count by year`() {
        var raw: String? = null
        raw = WrappedLog.withCatch(raw, 129, day)
        raw = WrappedLog.withCatch(raw, 129, day.plusDays(1))
        raw = WrappedLog.withCatch(raw, 25, LocalDate.of(2026, 12, 31))
        raw = WrappedLog.withReleased(raw, 3, day)

        val year = WrappedLog.year(raw, 2027)
        assertEquals(mapOf(129 to 2), year.catches)
        assertEquals(setOf(day.dayOfYear, day.dayOfYear + 1), year.days)
        assertEquals(3, year.released)
        assertEquals(mapOf(25 to 1), WrappedLog.year(raw, 2026).catches)
    }

    @Test
    fun `a broken log starts over instead of crashing`() {
        assertEquals(WrappedLog.Year(), WrappedLog.year("not json", 2027))
    }

    @Test
    fun `january still shows the year that just ended`() {
        assertEquals(2026, Wrapped.currentYear(LocalDate.of(2027, 1, 15)))
        assertEquals(2026, Wrapped.currentYear(LocalDate.of(2026, 12, 2)))
    }
}
