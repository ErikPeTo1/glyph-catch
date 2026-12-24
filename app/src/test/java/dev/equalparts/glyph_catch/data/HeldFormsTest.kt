package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class HeldFormsTest {
    @Test
    fun `Genesect takes the form of the Drive it holds`() {
        assertEquals("burn", Forms.heldForm(Forms.GENESECT, Item.BURN_DRIVE))
        assertEquals("normal", Forms.heldForm(Forms.GENESECT, null))
        assertEquals("normal", Forms.heldForm(Forms.GENESECT, Item.LUCKY_EGG))
        assertNull(Forms.heldForm(25, Item.BURN_DRIVE))
    }

    @Test
    fun `Rotom's appliances stay in the Bag and the change is picked on its page`() {
        assertNull(Forms.heldForm(Forms.ROTOM, Item.FRIDGE))
        Forms.ROTOM_APPLIANCES.keys.forEach {
            assertFalse(it.isHoldable)
            assertEquals(BagPocket.PASSIVE, it.pocket)
        }
        assertEquals(emptyList<String>(), Forms.choosableForms(Forms.ROTOM, emptySet()))
        assertEquals(listOf("normal", "frost"), Forms.choosableForms(Forms.ROTOM, setOf(Item.FRIDGE)))
    }

    @Test
    fun `Deoxys picks its Forme with the Meteorite, Genesect never because it follows its Drive`() {
        assertEquals(emptyList<String>(), Forms.choosableForms(Forms.DEOXYS, emptySet()))
        assertEquals(Forms.formsOf(Forms.DEOXYS), Forms.choosableForms(Forms.DEOXYS, setOf(Item.METEORITE)))
        assertEquals(emptyList<String>(), Forms.choosableForms(Forms.GENESECT, Forms.GENESECT_DRIVES.keys))
    }

    @Test
    fun `every form has its sprite name and wild ones are always normal`() {
        listOf(Forms.GENESECT to Forms.GENESECT_DRIVES, Forms.ROTOM to Forms.ROTOM_APPLIANCES).forEach { (id, items) ->
            assertEquals(listOf("normal") + items.values, Forms.formsOf(id))
        }
        Forms.GENESECT_DRIVES.keys.forEach { assert(it.isHoldable) }
        listOf(Forms.DEOXYS, Forms.ROTOM, Forms.GENESECT).forEach {
            repeat(20) { _ -> assertEquals("normal", Forms.formFor(it, Forms.Conditions())) }
        }
    }
}
