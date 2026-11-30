package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.util.canUseItemOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeldItemsAndRewardsTest {
    private val kanto = setOf(Item.POKEDEX_KANTO)

    @Test
    fun `Oak's friendship call comes once, with the Leftovers`() {
        assertEquals(
            listOf(ProfessorEvent.FriendshipTip),
            ProfessorEvents.pending(true, 10, kanto, friendshipTip = true)
        )
        assertEquals(listOf(Item.LEFTOVERS), ProfessorEvent.FriendshipTip.gifts)
        assertTrue(ProfessorEvents.pending(true, 10, kanto).isEmpty())
    }

    @Test
    fun `completing a region brings its professor's reward, once`() {
        val events = ProfessorEvents.pending(true, 49, kanto, completed = setOf(Region.KANTO))
        assertEquals(listOf(ProfessorEvent.RegionComplete(Region.KANTO)), events)
        assertEquals(Professor.OAK, events.single().professor)
        assertEquals(listOf(Item.ITEMFINDER), events.single().gifts)
        assertTrue(
            ProfessorEvents.pending(true, 49, kanto + Item.ITEMFINDER, completed = setOf(Region.KANTO)).isEmpty()
        )
    }

    @Test
    fun `a region's reward waits for its Pokédex`() {
        val events = ProfessorEvents.pending(true, 49, kanto, completed = setOf(Region.JOHTO))
        assertTrue(events.none { it is ProfessorEvent.RegionComplete })
    }

    @Test
    fun `every region has its own reward, which can be switched off`() {
        assertEquals(Region.entries.toSet(), REGION_REWARDS.keys)
        assertEquals(REGION_REWARDS.size, REGION_REWARDS.values.toSet().size)
        assertTrue(REGION_REWARDS.values.all { it.pocket == BagPocket.ACTIVE && it.isKeyItem })
    }

    @Test
    fun `Leftovers sit in their own pocket and can be given to anyone not holding them already`() {
        assertEquals(BagPocket.HELD, Item.LEFTOVERS.pocket)
        val eevee = CaughtPokemon(speciesId = 133)
        assertTrue(canUseItemOn(Item.LEFTOVERS, eevee))
        val holding = eevee.copy(heldItem = Item.LEFTOVERS.ordinal)
        assertFalse(canUseItemOn(Item.LEFTOVERS, holding))
        assertEquals(Item.LEFTOVERS, HeldItems.of(holding))
    }
}
