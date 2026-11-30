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
    fun `fossils have their own pocket and passive items come last`() {
        assertTrue(Item.entries.filter { it.isFossil }.all { it.pocket == BagPocket.FOSSILS })
        assertEquals(BagPocket.PASSIVE, BAG_ORDER.last().first)
    }

    @Test
    fun `what can be switched off is kept apart from what can't`() {
        assertEquals(BagPocket.ACTIVE, Item.SHINY_CHARM.pocket)
        assertEquals(BagPocket.ACTIVE, Item.EXP_SHARE.pocket)
        assertEquals(BagPocket.PASSIVE, Item.POKEDEX_KANTO.pocket)
    }
}
