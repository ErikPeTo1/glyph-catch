package dev.equalparts.glyph_catch.gameplay

import dev.equalparts.glyph_catch.data.Eggs
import org.junit.Assert.assertFalse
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
    }
}
