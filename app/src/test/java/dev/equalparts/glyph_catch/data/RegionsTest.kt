package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionsTest {

    @Test
    fun `regions cover the whole Pokédex once`() {
        assertEquals(Pokemon.POKEDEX_SIZE, Region.entries.sumOf { it.size })
        assertEquals(Region.JOHTO, Region.of(172))
        assertEquals(Region.UNOVA, Region.of(494))
    }

    @Test
    fun `a new player meets Oak and nobody else`() {
        assertEquals(listOf(ProfessorEvent.Intro), ProfessorEvents.pending(false, 0, emptySet()))
        assertTrue(ProfessorEvents.pending(true, 49, setOf(Item.POKEDEX_KANTO)).isEmpty())
        assertEquals(listOf(ProfessorEvent.KantoPokedex), ProfessorEvents.pending(true, 49, emptySet()))
    }

    @Test
    fun `at each stage Oak asks where to go, and that professor brings their Pokédex`() {
        val kanto = setOf(Item.POKEDEX_KANTO)
        assertTrue(ProfessorEvents.pending(true, 49, kanto).isEmpty())
        assertEquals(
            listOf(ProfessorEvent.ChooseRegion(listOf(Region.JOHTO, Region.HOENN, Region.SINNOH, Region.UNOVA))),
            ProfessorEvents.pending(true, 50, kanto)
        )
        // Sinnoh picked at 50: Rowan calls, and the next choice waits for 120
        assertEquals(
            listOf(ProfessorEvent.RegionPokedex(Region.SINNOH)),
            ProfessorEvents.pending(true, 60, kanto, chosen = Region.SINNOH)
        )
        val afterSinnoh = kanto + Item.POKEDEX_SINNOH
        assertEquals(
            listOf(ProfessorEvent.ChooseRegion(listOf(Region.JOHTO, Region.HOENN, Region.UNOVA))),
            ProfessorEvents.pending(true, 120, afterSinnoh, openedAt = mapOf(Region.SINNOH to 50))
        )
    }

    @Test
    fun `the last region needs no asking`() {
        val owned = setOf(Item.POKEDEX_KANTO, Item.POKEDEX_JOHTO, Item.POKEDEX_SINNOH, Item.POKEDEX_UNOVA)
        val events = ProfessorEvents.pending(true, 300, owned)
        assertEquals(ProfessorEvent.RegionPokedex(Region.HOENN), events.first())
        assertTrue(events.none { it is ProfessorEvent.ChooseRegion })
    }

    @Test
    fun `a save from before keeps its regions and picks the rest`() {
        val owned = setOf(Item.POKEDEX_KANTO, Item.POKEDEX_JOHTO, Item.POKEDEX_HOENN)
        assertEquals(
            listOf(ProfessorEvent.ChooseRegion(listOf(Region.SINNOH, Region.UNOVA))),
            ProfessorEvents.pending(true, 200, owned).filterNot { it is ProfessorEvent.LegendaryGifts }
        )
        // Regions opened back then count from their old milestone: nothing changes for them
        val path = RegionPath(owned)
        assertEquals(180, path.progress(Region.JOHTO, 180))
        assertEquals(180, path.progress(Region.HOENN, 180))
    }

    @Test
    fun `legendaries keep their pace whichever order the regions open in`() {
        // Johto opened last, at 300: Lugia's rumor (160 with the old order) comes 110 species later
        val all = REGION_POKEDEXES.toSet() + Item.POKEDEX_KANTO + Item.TOWN_MAP + Item.EXP_SHARE
        val opened = mapOf(Region.JOHTO to 300)
        fun gifts(count: Int) = ProfessorEvents.pending(true, count, all, openedAt = opened).flatMap { it.gifts }
        assertFalse(Item.TIDAL_BELL in gifts(409))
        assertTrue(Item.TIDAL_BELL in gifts(410))
        assertEquals(410, RegionPath(all, opened).pokedexFor(Region.JOHTO, 160))
        // Opened early, at 50: Dialga and Palkia still wait for 250, like with the old order
        val early = setOf(Item.POKEDEX_KANTO, Item.POKEDEX_SINNOH)
        fun sinnoh(count: Int) = ProfessorEvents.pending(true, count, early, openedAt = mapOf(Region.SINNOH to 50))
            .flatMap { it.gifts }
        assertFalse(Item.ADAMANT_ORB in sinnoh(120))
        assertTrue(Item.ADAMANT_ORB in sinnoh(250))
        assertEquals(250, RegionPath(early, mapOf(Region.SINNOH to 50)).pokedexFor(Region.SINNOH, 250))
        // A closed region is never far enough along
        assertFalse(RegionPath(emptySet()).progress(Region.JOHTO, 649) >= 0)
    }

    @Test
    fun `an advanced save gets everything in order, ending with the legendary items`() {
        val events = ProfessorEvents.pending(false, 649, REGION_POKEDEXES.toSet())
        assertEquals(ProfessorEvent.Intro, events.first())
        assertEquals(ProfessorEvent.ExpShare, events[1])
        assertEquals(ProfessorEvent.TownMap, events[2])
        assertEquals(ProfessorEvent.ShinyCharm, events[3])
        val gifts = events.drop(4).flatMap { it.gifts }
        assertEquals(LegendaryItems.species.keys, gifts.toSet())
        events.drop(4).forEach { event ->
            event.gifts.forEach { assertEquals(event.professor, LegendaryItems.region(it).professor) }
        }
    }

    @Test
    fun `legendary items wait for their region`() {
        // Victini's rumor is unlocked at 400, but Unova isn't open without its Pokédex
        val owned = setOf(Item.POKEDEX_JOHTO, Item.POKEDEX_HOENN, Item.POKEDEX_SINNOH)
        val gifts = ProfessorEvents.pending(true, 400, owned + Item.TOWN_MAP + Item.POKEDEX_UNOVA).flatMap { it.gifts }
        assertTrue(Item.LIBERTY_PASS in gifts)
        val unovaClosed = Region.active(owned, emptySet())
        assertFalse(Region.UNOVA in unovaClosed)
    }

    @Test
    fun `species need an open region and their key item`() {
        val regions = Region.active(setOf(Item.POKEDEX_HOENN), emptySet())
        assertTrue(canSpawnSpecies(25, emptySet(), regions))
        assertFalse(canSpawnSpecies(152, emptySet(), regions))
        assertFalse(canSpawnSpecies(381, emptySet(), regions))
        assertTrue(canSpawnSpecies(381, setOf(Item.EON_TICKET), regions))
        assertTrue(canSpawnSpecies(377, emptySet(), regions))
    }

    @Test
    fun `the Town Map filter never switches every region off`() {
        val owned = REGION_POKEDEXES.toSet() + Item.TOWN_MAP
        assertEquals(setOf(Region.HOENN), Region.active(owned, Region.entries.map { it.name }.toSet() - "HOENN"))
        assertEquals(Region.entries.toSet(), Region.active(owned, Region.entries.map { it.name }.toSet()))
        // Without the map, switches are ignored
        assertEquals(Region.entries.toSet(), Region.active(REGION_POKEDEXES.toSet(), setOf("KANTO")))
    }

    @Test
    fun `Oak gives the Exp Share once every region is open`() {
        val before = setOf(Item.POKEDEX_KANTO, Item.POKEDEX_JOHTO, Item.POKEDEX_HOENN, Item.POKEDEX_SINNOH)
        assertTrue(ProfessorEvent.ExpShare !in ProfessorEvents.pending(true, 299, before))
        assertTrue(ProfessorEvent.ExpShare in ProfessorEvents.pending(true, 300, before))
        assertTrue(
            ProfessorEvent.ExpShare !in ProfessorEvents.pending(true, 300, before + Item.POKEDEX_UNOVA + Item.EXP_SHARE)
        )
    }

    @Test
    fun `legendaries are caught at high levels, gentle mythicals lower`() {
        assertEquals(70..80, legendaryLevels(150))
        assertEquals(80..90, legendaryLevels(493))
        assertEquals(30..45, legendaryLevels(151))
        assertEquals(null, legendaryLevels(25))
    }

    @Test
    fun `Tyrogue can become any of the three Hitmon`() {
        assertEquals(setOf(106, 107, 237), Pokemon[236]!!.evolvesTo.toSet())
        assertEquals(EvolutionRequirement.Level(20), Pokemon[106]!!.evolutionRequirement)
    }

    @Test
    fun `the clerk brings the Super Repel at 150 species`() {
        val bag = setOf(Item.REPEL)
        assertTrue(NpcEvent.SuperRepel !in NpcEvents.pending(0, 149, bag, true))
        assertTrue(NpcEvent.SuperRepel in NpcEvents.pending(0, 150, bag, true))
        assertTrue(NpcEvent.SuperRepel !in NpcEvents.pending(0, 300, bag + Item.SUPER_REPEL, true))
    }

    @Test
    fun `a Bug Catcher brings the Honey five species after Sinnoh opens`() {
        val bag = setOf(Item.POKEDEX_SINNOH)
        assertTrue(NpcEvent.Honey !in NpcEvents.pending(0, 204, bag, true))
        assertTrue(NpcEvent.Honey in NpcEvents.pending(0, 205, bag, true))
        assertTrue(NpcEvent.Honey !in NpcEvents.pending(0, 300, emptySet(), true))
        assertTrue(NpcEvent.Honey !in NpcEvents.pending(0, 300, bag + Item.HONEY, true))
    }

    @Test
    fun `Oak explains the compass once the first rumor is out, only when asked to`() {
        val kanto = setOf(Item.POKEDEX_KANTO)
        assertTrue(ProfessorEvent.CompassTip !in ProfessorEvents.pending(true, 19, kanto, compassTip = true))
        assertTrue(ProfessorEvent.CompassTip in ProfessorEvents.pending(true, 20, kanto, compassTip = true))
        assertTrue(ProfessorEvent.CompassTip !in ProfessorEvents.pending(true, 20, kanto, compassTip = false))
    }

    @Test
    fun `Oak says where the rumors are kept with the first one, after the compass`() {
        val kanto = setOf(Item.POKEDEX_KANTO)
        assertTrue(ProfessorEvent.RumorTip !in ProfessorEvents.pending(true, 19, kanto, rumorTip = true))
        val both = ProfessorEvents.pending(true, 20, kanto, compassTip = true, rumorTip = true)
        assertTrue(both.indexOf(ProfessorEvent.CompassTip) < both.indexOf(ProfessorEvent.RumorTip))
        assertTrue(ProfessorEvent.RumorTip !in ProfessorEvents.pending(true, 20, kanto, rumorTip = false))
    }

    @Test
    fun `opening a region late never locks its late-game legendaries`() {
        val all = REGION_POKEDEXES.toSet() + Item.POKEDEX_KANTO + Item.TOWN_MAP + Item.EXP_SHARE
        val late = RegionPath(
            all,
            openedAt = mapOf(Region.UNOVA to 375, Region.SINNOH to 390, Region.HOENN to 420)
        )
        assertEquals(600, late.progress(Region.UNOVA, 600))
        assertEquals(580, late.pokedexFor(Region.UNOVA, 580))
        assertEquals(500, late.progress(Region.SINNOH, 600))
        assertEquals(360, late.progress(Region.HOENN, 540))
    }

    @Test
    fun `Birch calls back once his Poochyena is caught`() {
        val kanto = setOf(Item.POKEDEX_KANTO)
        assertTrue(ProfessorEvent.BirchThanks in ProfessorEvents.pending(true, 10, kanto, birchThanks = true))
        assertTrue(ProfessorEvent.BirchThanks !in ProfessorEvents.pending(true, 10, kanto))
        assertEquals(Professor.BIRCH, ProfessorEvent.BirchThanks.professor)
    }
}
