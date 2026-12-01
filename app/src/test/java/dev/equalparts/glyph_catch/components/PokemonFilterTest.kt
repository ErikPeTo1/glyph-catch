package dev.equalparts.glyph_catch.components

import dev.equalparts.glyph_catch.data.CaughtPokemon
import org.junit.Assert.assertEquals
import org.junit.Test

class PokemonFilterTest {
    private val pc = listOf(
        CaughtPokemon(id = "pikachu", speciesId = 25, isShiny = true),
        CaughtPokemon(id = "rattata1", speciesId = 19),
        CaughtPokemon(id = "rattata2", speciesId = 19, isFavorite = true)
    )

    private fun ids(state: PokemonFilterState) = pc.applyFilters(state).map { it.id }.toSet()

    @Test
    fun `a tap goes off, only these, all but these, off`() {
        assertEquals(
            listOf(FilterMode.ON, FilterMode.INVERTED, FilterMode.OFF),
            generateSequence(FilterMode.OFF.next()) { it.next() }.take(3).toList()
        )
    }

    @Test
    fun `inverted shows the ones that don't match`() {
        assertEquals(setOf("pikachu"), ids(PokemonFilterState(shiny = FilterMode.ON)))
        assertEquals(setOf("rattata1", "rattata2"), ids(PokemonFilterState(shiny = FilterMode.INVERTED)))
        assertEquals(setOf("pikachu"), ids(PokemonFilterState(duplicates = FilterMode.INVERTED)))
        assertEquals(
            setOf("rattata1"),
            ids(PokemonFilterState(duplicates = FilterMode.ON, favorites = FilterMode.INVERTED))
        )
        assertEquals(3, ids(PokemonFilterState()).size)
    }
}
