package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NpcEventsTest {
    @Test
    fun `roark explains the spheres with the first one, once`() {
        fun calls(bag: Set<Item>, explained: Boolean) = NpcEvent.Spheres in
            NpcEvents.pending(0, 0, bag, breederMet = true, spheresExplained = explained)
        assertTrue(calls(setOf(Item.SPHERE), explained = false))
        assertTrue(!calls(emptySet(), explained = false))
        assertTrue(!calls(setOf(Item.SPHERE), explained = true))
    }

    private fun pending(caughtEver: Int, eeveeReceived: Boolean, developerCalled: Boolean = true) = NpcEvents.pending(
        caughtEver = caughtEver,
        pokedexCount = caughtEver,
        inBag = emptySet(),
        breederMet = false,
        developerCalled = developerCalled,
        eeveeReceived = eeveeReceived
    )

    @Test
    fun `the Eevee call asks about the stats, so there's no separate call for it`() {
        val waiting = pending(caughtEver = 12, eeveeReceived = false, developerCalled = false)
        assertTrue(NpcEvent.EeveeGift in waiting)
        assertFalse(NpcEvent.Developer in waiting)
        // Players who got the Eevee before being asked still get the old call
        assertTrue(NpcEvent.Developer in pending(caughtEver = 12, eeveeReceived = true, developerCalled = false))
    }

    @Test
    fun `the developer gives the Eevee after five catches`() {
        assertFalse(NpcEvent.EeveeGift in pending(caughtEver = 4, eeveeReceived = false))
        assertTrue(NpcEvent.EeveeGift in pending(caughtEver = 5, eeveeReceived = false))
    }

    @Test
    fun `the Eevee comes only once`() {
        assertFalse(NpcEvent.EeveeGift in pending(caughtEver = 50, eeveeReceived = true))
    }

    @Test
    fun `players further along get the Eevee before the rest`() {
        assertEquals(NpcEvent.EeveeGift, pending(caughtEver = 20, eeveeReceived = false).first())
    }

    private fun mine(
        caughtEver: Int,
        inBag: Set<Item> = emptySet(),
        minerMet: Boolean = false,
        scientistMet: Boolean = false
    ) = NpcEvents.pending(
        caughtEver = caughtEver,
        pokedexCount = caughtEver,
        inBag = inBag,
        breederMet = false,
        minerMet = minerMet,
        scientistMet = scientistMet
    )

    @Test
    fun `the miner calls once, after enough catches`() {
        assertFalse(NpcEvent.Miner in mine(caughtEver = MiningConfig.MINER_CALL_CATCHES - 1))
        assertTrue(NpcEvent.Miner in mine(caughtEver = MiningConfig.MINER_CALL_CATCHES))
        assertFalse(NpcEvent.Miner in mine(caughtEver = 200, minerMet = true))
    }

    @Test
    fun `the clerk brings two Max Repels at 400 species, once`() {
        fun max(count: Int, inBag: Set<Item> = emptySet()) =
            NpcEvent.MaxRepel in NpcEvents.pending(0, count, inBag, breederMet = true)
        assertFalse(max(NpcEvents.MAX_REPEL_UNLOCK_SPECIES_COUNT - 1))
        assertTrue(max(NpcEvents.MAX_REPEL_UNLOCK_SPECIES_COUNT))
        assertFalse(max(500, inBag = setOf(Item.MAX_REPEL)))
        assertEquals(2, NpcEvent.MaxRepel.giftCount)
    }

    @Test
    fun `Ada brings the Drives once, after you meet her and catch Genesect`() {
        fun drives(scientistMet: Boolean = true, genesect: Boolean = true, inBag: Set<Item> = emptySet()) =
            NpcEvent.GenesectDrives in NpcEvents.pending(
                0,
                0,
                inBag,
                breederMet = true,
                scientistMet = scientistMet,
                genesectCaught = genesect
            )
        assertTrue(drives())
        assertFalse(drives(genesect = false))
        assertFalse(drives(scientistMet = false))
        assertFalse(drives(inBag = setOf(Item.DOUSE_DRIVE)))
    }

    @Test
    fun `the clerk brings an appliance for Rotom each day, in order`() {
        fun next(inBag: Set<Item> = emptySet(), today: Boolean = false) = NpcEvents.pending(
            0,
            0,
            inBag,
            breederMet = true,
            rotomCaught = true,
            applianceToday = today
        ).filterIsInstance<NpcEvent.RotomAppliance>().map { it.appliance }
        assertEquals(listOf(Item.MICROWAVE), next())
        assertEquals(listOf(Item.WASHING_MACHINE), next(setOf(Item.MICROWAVE)))
        assertEquals(emptyList<Item>(), next(setOf(Item.MICROWAVE), today = true))
        assertEquals(emptyList<Item>(), next(Forms.ROTOM_APPLIANCES.keys))
        assertTrue(NpcEvents.pending(0, 0, emptySet(), breederMet = true).none { it is NpcEvent.RotomAppliance })
        // Ada does the change, so nothing comes before you've met her
        assertTrue(
            NpcEvents.pending(0, 0, emptySet(), breederMet = true, scientistMet = false, rotomCaught = true)
                .none { it is NpcEvent.RotomAppliance }
        )
    }

    @Test
    fun `the scientist shows up with the first fossil`() {
        assertFalse(NpcEvent.Scientist in mine(caughtEver = 30, inBag = setOf(Item.FIRE_STONE)))
        assertTrue(NpcEvent.Scientist in mine(caughtEver = 30, inBag = setOf(Item.OLD_AMBER)))
        assertFalse(NpcEvent.Scientist in mine(caughtEver = 30, inBag = setOf(Item.OLD_AMBER), scientistMet = true))
    }

    @Test
    fun `a Max Revive finishes revival right away without pushing back past times`() {
        val now = 1_000_000L
        assertEquals(
            now,
            Revival.hurriedReadyAt(now + MiningConfig.REVIVE_MILLIS, now)
        )
        assertEquals(now - 30_000L, Revival.hurriedReadyAt(now - 30_000L, now))
        assertEquals(0.5f, Revival.progress(0L, 100L, 50L))
    }

    @Test
    fun `a Revive takes half an hour off, down to ready now`() {
        val now = 1_000_000L
        val hour = MiningConfig.REVIVE_MILLIS
        assertEquals(now + hour - MiningConfig.REVIVE_CUT_MILLIS, Revival.revivedReadyAt(now + hour, now))
        assertEquals(now, Revival.revivedReadyAt(now + 10 * 60_000L, now))
    }

    @Test
    fun `only players in Japanese get Erik's call about the translation, after the Eevee`() {
        fun calls(japanese: Boolean, eevee: Boolean) = NpcEvents.pending(
            caughtEver = 10,
            pokedexCount = 10,
            inBag = emptySet(),
            breederMet = false,
            eeveeReceived = eevee,
            japaneseThanks = japanese
        )
        assertTrue(NpcEvent.JapaneseThanks in calls(japanese = true, eevee = true))
        assertFalse(NpcEvent.JapaneseThanks in calls(japanese = false, eevee = true))
        assertFalse(NpcEvent.JapaneseThanks in calls(japanese = true, eevee = false))
    }
}
