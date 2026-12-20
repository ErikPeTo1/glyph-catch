package dev.equalparts.glyph_catch.screens

import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.NpcEvents
import org.junit.Assert.assertEquals
import org.junit.Test

class AllButOneTest {
    private fun caught(
        id: String,
        species: Int,
        level: Int = 10,
        shiny: Boolean = false,
        favorite: Boolean = false,
        form: String? = null
    ) = CaughtPokemon(id = id, speciesId = species, level = level, isShiny = shiny, isFavorite = favorite, form = form)

    @Test
    fun `keeps the best copy of each species`() {
        val pc = listOf(
            caught("a", 16, level = 5),
            caught("b", 16, level = 30),
            caught("c", 16, level = 12),
            caught("d", 19, level = 50),
            caught("e", 19, level = 3, shiny = true)
        )
        assertEquals(setOf("a", "c"), allButOneOfEach(pc, pc, emptySet()))
    }

    @Test
    fun `level 100 copies are never selected`() {
        val pc = listOf(caught("a", 16, level = 100), caught("b", 16, level = 100), caught("c", 16, level = 40))
        assertEquals(setOf("c"), allButOneOfEach(pc, pc, emptySet()))
    }

    @Test
    fun `a favorite or a team member is the one kept`() {
        val pc = listOf(caught("a", 16, level = 50), caught("b", 16, favorite = true), caught("c", 25), caught("d", 25))
        assertEquals(setOf("a", "c"), allButOneOfEach(pc, pc, setOf("d")))
    }

    @Test
    fun `a gift is never selected and is the one kept`() {
        val eevee = CaughtPokemon(id = "gift", speciesId = 133, level = 2, spawnPoolName = NpcEvents.GIFT_POOL)
        val pc = listOf(eevee, caught("a", 133, level = 50), caught("b", 133))
        assertEquals(setOf("a", "b"), allButOneOfEach(pc, pc, emptySet()))
        assertEquals(emptySet<String>(), allButOneOfEach(listOf(eevee), listOf(eevee), emptySet()))
    }

    @Test
    fun `shinies are never selected in bulk`() {
        val pc = listOf(caught("a", 16, favorite = true), caught("b", 16, shiny = true), caught("c", 16, shiny = true))
        assertEquals(emptySet<String>(), allButOneOfEach(pc, pc, emptySet()))
    }

    @Test
    fun `shiny does not count as the kept copy`() {
        val pc = listOf(
            caught("s", 16, level = 50, shiny = true),
            caught("a", 16, level = 5),
            caught("b", 16, level = 30),
            caught("c", 16, level = 12)
        )
        assertEquals(setOf("a", "c"), allButOneOfEach(pc, pc, emptySet()))
    }

    @Test
    fun `shiny on team does not count as the kept copy`() {
        val pc = listOf(
            caught("s", 25, level = 40, shiny = true),
            caught("a", 25, level = 5),
            caught("b", 25, level = 20)
        )
        assertEquals(setOf("a"), allButOneOfEach(pc, pc, setOf("s")))
    }

    @Test
    fun `protected normal counts as the kept copy`() {
        val pc = listOf(
            caught("p", 16, level = 5, favorite = true),
            caught("a", 16, level = 30),
            caught("b", 16, level = 12)
        )
        assertEquals(setOf("a", "b"), allButOneOfEach(pc, pc, emptySet()))
    }

    @Test
    fun `each form counts on its own`() {
        val pc =
            listOf(caught("a", 422, form = "west"), caught("b", 422, form = "east"), caught("c", 422, form = "east"))
        assertEquals(setOf("c"), allButOneOfEach(pc, pc, emptySet()))
    }
}
