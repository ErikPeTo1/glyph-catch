package dev.equalparts.glyph_catch.gameplay

import dev.equalparts.glyph_catch.data.Eggs
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnResult
import dev.equalparts.glyph_catch.gameplay.spawner.models.SpawnPool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeeperTest {
    private fun spawn(id: Int, pool: String = "Common", shiny: Boolean = false, special: Boolean = false) =
        PersistentSpawn(
            id,
            pool,
            isSpecial = special,
            isConditional = false,
            screenOffDurationMinutes = 0,
            isShiny = shiny
        )

    @Test
    fun `a common zubat can flee or be let go, rare ones never`() {
        assertFalse(spawn(41).isKeeper)
        assertTrue(spawn(41, shiny = true).isKeeper)
        assertTrue(spawn(244, pool = "Rare").isKeeper) // Entei
        assertTrue(spawn(133, special = true).isKeeper)
        assertTrue(spawn(172, pool = Eggs.POOL_NAME).isKeeper)
        // Charging, storms and seasons are frequent while active: blocking Flee there locked it for hours
        assertFalse(spawn(595, pool = "Charging Joltik").copy(isConditional = true).isKeeper)
    }

    private fun result(id: Int, pool: SpawnPool, at: Long, shiny: Boolean = false) =
        SpawnResult(Pokemon[id]!!, pool, screenOffDurationMinutes = 0, spawnedAtMillis = at, isShiny = shiny)

    @Test
    fun `a full queue lets the commonest go, never a keeper`() {
        val common = SpawnPool(name = "Common", basePercentage = 80f)
        val rare = SpawnPool(name = "Rare", basePercentage = 2f)
        val oldPidgey = result(16, common, at = 1)
        val dratini = result(147, rare, at = 2)
        val newPidgey = result(16, common, at = 3)
        // Used to push out the rarest one (Dratini)
        assertEquals(oldPidgey, queueVictim(listOf(dratini, oldPidgey, newPidgey)))
        // The newcomer leaves when it's the commonest
        assertEquals(newPidgey, queueVictim(listOf(dratini, newPidgey)))
        // Only keepers: nobody leaves
        assertNull(queueVictim(listOf(result(16, common, at = 1, shiny = true), result(244, rare, at = 2))))
    }

    @Test
    fun `restorePool falls back cleanly when a saved pool name is missing`() {
        val known = SpawnPool(name = "Common", basePercentage = 80f)
        assertEquals(known, restorePool(listOf(known), spawn(25, pool = "Common")))

        val renamed = spawn(150, pool = "OldEvent", special = true).copy(isConditional = true)
        val fallback = restorePool(listOf(known), renamed)
        assertEquals("OldEvent", fallback.name)
        assertTrue(fallback.isSpecial)
        assertTrue(fallback.isConditional)
    }
}
