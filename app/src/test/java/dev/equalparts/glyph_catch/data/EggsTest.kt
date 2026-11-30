package dev.equalparts.glyph_catch.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EggsTest {

    @Test
    fun `every baby Pokémon but Munchlax hatches from an egg`() {
        // Munchlax is on hold: for now it only comes to Honey
        assertEquals(17, Eggs.species.size)
        assertTrue(Eggs.species.none { it.id == 446 })
        Eggs.species.forEach { baby ->
            assertNull("${baby.name} shouldn't evolve from anything", baby.evolutionRequirement)
            assertTrue("${baby.name} should evolve into something", baby.evolvesTo.isNotEmpty())
        }
    }

    @Test
    fun `eggs only hold babies from open regions`() {
        assertNull(Eggs.newEgg { false })
        repeat(20) { assertEquals(172, Eggs.newEgg(Random(it)) { id -> id == 172 }!!.speciesId) }
    }

    @Test
    fun `babies of egg-only lines also hatch in their evolution's region`() {
        val johto: (Int) -> Boolean = { Region.of(it) == Region.JOHTO }
        // Azurill (Hoenn) for Marill, Wynaut for Wobbuffet, Bonsly for Sudowoodo, Mantyke for Mantine
        val johtoBabies = setOf(172, 173, 174, 175, 236, 238, 239, 240)
        assertEquals(
            johtoBabies + setOf(298, 360, 438, 458),
            Eggs.hatchHours.keys.filter { Eggs.canHatch(it, johto) }.toSet()
        )
        // Pichu and the other Johto babies of Kanto lines don't come with Kanto alone
        assertNull(Eggs.newEgg { Region.of(it) == Region.KANTO })
        repeat(20) { assertEquals(298, Eggs.newEgg(Random(it)) { id -> id == 183 }!!.speciesId) }
    }

    @Test
    fun `eggs take 2, 5 or 10 hours to hatch`() {
        assertTrue(Eggs.hatchHours.values.all { it in setOf(2, 5, 10) })
        repeat(50) {
            val egg = Eggs.newEgg(Random(it))!!
            assertEquals(Eggs.hatchHours.getValue(egg.speciesId) * 60, egg.minutesNeeded)
            assertEquals(0, egg.minutesProgress)
        }
    }
}
