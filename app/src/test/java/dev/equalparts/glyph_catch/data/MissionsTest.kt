package dev.equalparts.glyph_catch.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionsTest {

    @Test
    fun `missions stay the same during the day`() {
        val date = LocalDate.of(2026, 10, 28)
        assertEquals(Missions.current(date, hasRod = true), Missions.current(date, hasRod = true))
    }

    @Test
    fun `three daily missions with different goals plus one weekly`() {
        (0L until 60L).map { LocalDate.of(2026, 1, 1).plusDays(it) }.forEach { date ->
            val missions = Missions.current(date, hasRod = true)
            val daily = missions.filterNot { it.weekly }
            assertEquals(3, daily.size)
            assertEquals(3, daily.map { it.stat }.toSet().size)
            assertEquals(1, missions.count { it.weekly })
        }
    }

    @Test
    fun `no Max Repel rewards before the clerk gives one`() {
        val days = (0L until 120L).map { LocalDate.of(2026, 1, 1).plusDays(it) }
        assertTrue(days.flatMap { Missions.current(it, hasRod = true) }.none { it.reward == Item.MAX_REPEL })
        assertTrue(
            days.flatMap { Missions.current(it, hasRod = true, hasMaxRepel = true) }.any {
                it.reward ==
                    Item.MAX_REPEL
            }
        )
    }

    @Test
    fun `no fishing missions without a rod`() {
        (0L until 60L).map { LocalDate.of(2026, 1, 1).plusDays(it) }.forEach { date ->
            assertTrue(Missions.current(date, hasRod = false).none { it.stat == Stat.ROD_CATCHES })
            // With every species registered, there's nothing new to register
            assertTrue(
                Missions.current(date, hasRod = true, pokedexComplete = true).none {
                    it.stat == Stat.NEW_SPECIES
                }
            )
        }
    }

    @Test
    fun `the weekly mission is shared by the whole week`() {
        val monday = LocalDate.of(2026, 10, 26)
        val weekly = Missions.current(monday, hasRod = true).single { it.weekly }
        (1L..6L).forEach { offset ->
            assertEquals(weekly, Missions.current(monday.plusDays(offset), hasRod = true).single { it.weekly })
        }
    }

    @Test
    fun `markClaimed rejects duplicate ids and prunes stale daily entries`() {
        val today = LocalDate.of(2026, 12, 11)
        val initial = setOf("d:2026-11-01:0", "d:2026-12-10:1", "w:2026-12-07")
        val updated = Missions.markClaimed(initial, "d:2026-12-11:0", today)
        assertEquals(setOf("d:2026-12-10:1", "w:2026-12-07", "d:2026-12-11:0"), updated)
        assertNull(Missions.markClaimed(updated!!, "d:2026-12-11:0", today))
    }
}
