package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeldFormsTest {
    @Test
    fun `Genesect and Rotom take the form of what they hold`() {
        assertEquals("burn", Forms.heldForm(Forms.GENESECT, Item.BURN_DRIVE))
        assertEquals("normal", Forms.heldForm(Forms.GENESECT, null))
        assertEquals("normal", Forms.heldForm(Forms.GENESECT, Item.LUCKY_EGG))
        assertEquals("frost", Forms.heldForm(Forms.ROTOM, Item.FRIDGE))
        assertNull(Forms.heldForm(25, Item.BURN_DRIVE))
    }

    @Test
    fun `every held form has its sprite name and wild ones are always normal`() {
        listOf(Forms.GENESECT to Forms.GENESECT_DRIVES, Forms.ROTOM to Forms.ROTOM_APPLIANCES).forEach { (id, items) ->
            assertEquals(listOf("normal") + items.values, Forms.formsOf(id))
            items.keys.forEach { assert(it.isHoldable) }
        }
        listOf(Forms.DEOXYS, Forms.ROTOM, Forms.GENESECT).forEach {
            repeat(20) { _ -> assertEquals("normal", Forms.formFor(it, Forms.Conditions())) }
        }
    }
}
