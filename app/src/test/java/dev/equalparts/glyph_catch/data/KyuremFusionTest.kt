package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KyuremFusionTest {
    private val zekrom = CaughtPokemon(
        speciesId = 644,
        caughtAt = 1_234L,
        nickname = "Volt",
        exp = 321,
        level = 42,
        isShiny = true,
        friendship = 200
    )

    @Test
    fun `the absorbed Pokémon comes back exactly as it went in`() {
        val kyurem = CaughtPokemon(speciesId = 646, isShiny = true)
        val fused = kyurem.copy(fusedWith = KyuremFusion.encode(Fusion(zekrom, kyurem.isShiny)))
        val back = KyuremFusion.decode(fused)!!
        assertEquals(zekrom, back.partner)
        assertTrue(back.kyuremShiny)
    }

    @Test
    fun `fused Kyurem is only shiny when both are`() {
        assertTrue(KyuremFusion.fusedShiny(kyuremShiny = true, partnerShiny = true))
        assertFalse(KyuremFusion.fusedShiny(kyuremShiny = true, partnerShiny = false))
        assertFalse(KyuremFusion.fusedShiny(kyuremShiny = false, partnerShiny = true))
        assertFalse(KyuremFusion.fusedShiny(kyuremShiny = false, partnerShiny = false))
    }

    @Test
    fun `Reshiram makes White Kyurem and Zekrom Black Kyurem`() {
        assertEquals("white", KyuremFusion.PARTNER_FORM[643])
        assertEquals("black", KyuremFusion.PARTNER_FORM[644])
        assertTrue(KyuremFusion.canBeAbsorbed(zekrom))
        assertFalse(KyuremFusion.canBeAbsorbed(zekrom.copy(isTraining = true)))
        assertFalse(KyuremFusion.canFuse(CaughtPokemon(speciesId = 646, fusedWith = "{}")))
    }

    @Test
    fun `a level 100 Kyurem passes its Exp to the absorbed one`() {
        val fused = CaughtPokemon(speciesId = 646, level = 100, fusedWith = KyuremFusion.encode(Fusion(zekrom, false)))
        val partner = KyuremFusion.decode(fused.copy(fusedWith = KyuremFusion.withPartnerExp(fused, 300)))!!.partner
        assertEquals(43, partner.level)
        assertEquals(null, KyuremFusion.withPartnerExp(fused.copy(level = 99), 300))
    }

    @Test
    fun `wild Kyurem is never fused`() {
        repeat(20) { assertEquals("normal", Forms.formFor(646, Forms.Conditions())) }
    }
}
