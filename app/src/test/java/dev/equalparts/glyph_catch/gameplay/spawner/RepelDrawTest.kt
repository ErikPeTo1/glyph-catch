package dev.equalparts.glyph_catch.gameplay.spawner

import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.gameplay.spawner.models.percent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepelDrawTest {
    private val rules = PokemonSpawnDsl(Unit).pools {
        pool("common", 90.percent) {
            Pokemon.PIDGEY at 1.0f
            Pokemon.RATTATA at 1.0f
        }
        pool("rare", 10.percent) {
            Pokemon.DRATINI at 1.0f
        }
    }
    private val common = rules.pools.first { it.name == "common" }

    @Test
    fun `a max repel keeps the common pool away`() {
        val engine = SpawnRulesEngine(rules, skipsPool = { it.name == "common" })
        assertEquals(setOf("rare"), engine.getCurrentPoolProbabilities().keys)
        repeat(200) { assertEquals(Pokemon.DRATINI, engine.spawn(0).pokemon) }
    }

    @Test
    fun `the repel lets through only what it doesn't scare off`() {
        val engine = SpawnRulesEngine(rules, repelled = { it == Pokemon.PIDGEY })
        repeat(200) { assertEquals(Pokemon.RATTATA, engine.selectRandomPokemon(common)) }
    }

    @Test
    fun `a pool the repel empties keeps its odds`() {
        // Rare stays at 10 %: the whole common pool being scared off doesn't hand its share over
        val engine = SpawnRulesEngine(rules, repelled = { it != Pokemon.DRATINI })
        assertEquals(10f, engine.getCurrentPoolProbabilities()["rare"] ?: 0f, 0.01f)
        assertTrue(engine.hasUnrepelledSpawns())
    }

    @Test
    fun `nothing left to appear is known, and drawing doesn't fail`() {
        val engine = SpawnRulesEngine(rules, repelled = { true })
        assertFalse(engine.hasUnrepelledSpawns())
        // The caller discards it: nothing appears that minute
        engine.selectRandomPokemon(common)
    }
}
