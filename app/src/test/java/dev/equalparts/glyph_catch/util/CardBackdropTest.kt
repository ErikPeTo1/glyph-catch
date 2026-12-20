package dev.equalparts.glyph_catch.util

import dev.equalparts.glyph_catch.data.Rumors
import dev.equalparts.glyph_catch.data.Type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CardBackdropTest {

    @Test
    fun `every legendary in Rumors gets a scenic fallback backdrop`() {
        val legendaryIds = Rumors.all.map { it.speciesId }.toSet()
        assertEquals(48, legendaryIds.size)
        for (id in legendaryIds) {
            assertNotEquals("Missing backdrop for legendary #$id", 0, PokemonSpriteUtils.defaultLegendaryBackdrop(id))
        }
    }

    @Test
    fun `only sea dwellers get the underwater backdrop`() {
        val underwater = (1..649).filter {
            PokemonSpriteUtils.defaultLegendaryBackdrop(it) == dev.equalparts.glyph_catch.R.drawable.card_bg_ocean
        }
        assertEquals(listOf(249, 382, 489, 490), underwater)
    }

    @Test
    fun `regular species do not get a legendary fallback backdrop`() {
        val legendaryIds = Rumors.all.map { it.speciesId }.toSet()
        for (id in 1..649) {
            if (id !in legendaryIds) {
                assertEquals(
                    "Unexpected legendary backdrop for #$id",
                    0,
                    PokemonSpriteUtils.defaultLegendaryBackdrop(id)
                )
            }
        }
    }

    @Test
    fun `type backdrops try the pair in either order, then the primary type`() {
        assertEquals(
            listOf("card_bg_grass_poison", "card_bg_grass"),
            PokemonSpriteUtils.typeBackdropNames(Type.GRASS, Type.POISON)
        )
        assertEquals(
            listOf("card_bg_grass_poison", "card_bg_poison"),
            PokemonSpriteUtils.typeBackdropNames(Type.POISON, Type.GRASS)
        )
        assertEquals(listOf("card_bg_fire"), PokemonSpriteUtils.typeBackdropNames(Type.FIRE, null))
        assertEquals(
            listOf("card_bg_flying_normal_air", "card_bg_normal_air", "card_bg_flying_normal", "card_bg_normal"),
            PokemonSpriteUtils.typeBackdropNames(Type.NORMAL, Type.FLYING, air = true)
        )
    }

    @Test
    fun `postures respect natural stance and alternate forms`() {
        assertEquals(CardPosture.SKY, PokemonSpriteUtils.getCardPosture(250))
        assertEquals(CardPosture.SKY, PokemonSpriteUtils.getCardPosture(384))
        assertEquals(CardPosture.GROUND, PokemonSpriteUtils.getCardPosture(244))
        assertEquals(CardPosture.GROUND, PokemonSpriteUtils.getCardPosture(383))
        assertEquals(CardPosture.WATER, PokemonSpriteUtils.getCardPosture(382))
        assertEquals(CardPosture.FLOAT, PokemonSpriteUtils.getCardPosture(251))

        assertEquals(CardPosture.GROUND, PokemonSpriteUtils.getCardPosture(487))
        assertEquals(CardPosture.FLOAT, PokemonSpriteUtils.getCardPosture(487, "origin"))
        assertEquals(CardPosture.GROUND, PokemonSpriteUtils.getCardPosture(492))
        assertEquals(CardPosture.SKY, PokemonSpriteUtils.getCardPosture(492, "sky"))

        // Regular species: Pidgeot flies, Aggron and the perched Staraptor stand, Gastly hovers, Magikarp swims
        assertEquals(CardPosture.SKY, PokemonSpriteUtils.getCardPosture(18))
        assertEquals(CardPosture.GROUND, PokemonSpriteUtils.getCardPosture(306))
        assertEquals(CardPosture.GROUND, PokemonSpriteUtils.getCardPosture(398))
        assertEquals(CardPosture.FLOAT, PokemonSpriteUtils.getCardPosture(92))
        assertEquals(CardPosture.WATER, PokemonSpriteUtils.getCardPosture(129))
    }
}
