package dev.equalparts.glyph_catch.screens.inventory

import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.Region
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LureRegionsTest {
    @Test
    fun `each species sits under its region, and a region switched off still shows`() {
        val species = listOf(Pokemon.MAGIKARP, Pokemon.BARBOACH, Pokemon.GOLDEEN)
        val regions = lureRegions(
            species,
            unlocked = setOf(Region.KANTO, Region.HOENN),
            active = setOf(Region.KANTO),
            registered = setOf(Pokemon.MAGIKARP.id)
        )
        assertEquals(listOf(Region.KANTO, Region.HOENN), regions.map { it.region })
        val hoenn = regions.last()
        assertEquals(listOf(Pokemon.BARBOACH), hoenn.species.map { it.first })
        assertTrue(hoenn.unlocked && !hoenn.active)
        // Only the registered ones are shown
        assertEquals(listOf(true, false), regions.first().species.map { it.second })
        assertFalse(regions.any { it.region == Region.JOHTO })
    }
}
