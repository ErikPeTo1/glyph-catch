package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BagOrderTest {
    @Test
    fun `every item is in the Bag exactly once`() {
        val listed = BAG_ORDER.flatMap { it.second }
        assertEquals(listed.size, listed.toSet().size)
        assertEquals(Item.entries.toSet(), listed.toSet())
    }

    @Test
    fun `the rods stay together, with the Honey after them`() {
        val rods = FISHING_RODS.map { it.bagIndex }
        assertEquals(rods, rods.indices.map { rods.first() + it })
        assertTrue(Item.HONEY.bagIndex > Item.SUPER_ROD.bagIndex)
    }

    @Test
    fun `fossils have their own pocket and key items come last`() {
        assertTrue(Item.entries.filter { it.isFossil }.all { it.pocket == BagPocket.FOSSILS })
        assertEquals(BagPocket.KEY_ITEMS, BAG_ORDER.last().first)
    }

    @Test
    fun `passive items are kept apart from key items`() {
        assertEquals(BagPocket.PASSIVE, Item.SHINY_CHARM.pocket)
        assertEquals(BagPocket.PASSIVE, Item.EXP_SHARE.pocket)
        assertEquals(BagPocket.KEY_ITEMS, Item.POKEDEX_KANTO.pocket)
    }
}
