package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.gameplay.spawner.Season
import dev.equalparts.glyph_catch.screens.professor.AdaFlow
import dev.equalparts.glyph_catch.screens.professor.AdaStep
import dev.equalparts.glyph_catch.util.canUseItemOn
import dev.equalparts.glyph_catch.util.findStoneEvolutionTarget
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MineTreasuresTest {
    @Test
    fun `every item the wall can hold has a shape and a pocket`() {
        val exclusives = MineBiome.entries.flatMap { it.exclusiveItems }
        val possible = MiningConfig.TREASURE_CHANCES.map { it.first } + exclusives +
            FOSSILS.keys + EVOLUTION_STONES + Incenses.GEMS
        possible.forEach {
            assertTrue("$it has no shape", it in MiningShapes.ROWS)
            it.pocket
        }
    }

    @Test
    fun `treasures stay rarer than stones and held items are a rare treat`() {
        val random = Random(42)
        val cavePicks = List(200_000) { Mining.pick(MineBiome.CAVE.fossils, hasFossil = false, MineBiome.CAVE, random) }
        val caveShare = cavePicks.groupingBy { it }.eachCount().mapValues { it.value / cavePicks.size.toDouble() }
        assertEquals(0.0125, caveShare.getValue(Item.LUCKY_EGG), 0.002)
        assertEquals(0.25, MineBiome.CAVE.fossils.sumOf { caveShare[it] ?: 0.0 }, 0.005)
        assertEquals(MiningConfig.GEM_CHANCE, Incenses.GEMS.sumOf { caveShare[it] ?: 0.0 }, 0.005)
        assertTrue(EVOLUTION_STONES.sumOf { caveShare[it] ?: 0.0 } > 0.24)

        val sunkenPicks = List(200_000) {
            Mining.pick(MineBiome.SUNKEN.fossils, hasFossil = false, MineBiome.SUNKEN, random)
        }
        val sunkenShare = sunkenPicks.groupingBy { it }.eachCount().mapValues { it.value / sunkenPicks.size.toDouble() }
        assertEquals(0.25, sunkenShare.getValue(Item.ODD_KEYSTONE), 0.005)
        assertTrue(EVOLUTION_STONES.sumOf { sunkenShare[it] ?: 0.0 } > 0.03)

        val metalPicks = List(100_000) {
            Mining.pick(MineBiome.METAL.fossils, hasFossil = false, MineBiome.METAL, random)
        }
        val metalShare = metalPicks.groupingBy { it }.eachCount().mapValues { it.value / metalPicks.size.toDouble() }
        assertEquals(0.025, metalShare.getValue(Item.LUCKY_EGG), 0.003)
        assertEquals(0.025, metalShare.getValue(Item.SOOTHE_BELL), 0.003)
        assertEquals(0.12, metalShare.getValue(Item.MAX_REVIVE), 0.005)
    }

    @Test
    fun `each regular biome keeps its own stones, gems, fossils and treasures`() {
        val stones = MineBiome.REGULAR.flatMap { it.stones }
        val gems = MineBiome.REGULAR.flatMap { it.gems }
        val fossils = MineBiome.REGULAR.flatMap { it.fossils }
        val exclusives = MineBiome.REGULAR.flatMap { it.exclusiveItems }
        // Every stone, gem and fossil lives in exactly one regular biome
        assertEquals(EVOLUTION_STONES.sorted(), stones.sorted())
        assertEquals(Incenses.GEMS.sorted(), gems.sorted())
        assertEquals(FOSSILS.keys.sorted(), fossils.sorted())
        assertEquals(exclusives.size, exclusives.toSet().size)

        MineBiome.REGULAR.forEach { biome ->
            val random = Random(biome.ordinal)
            val picks = List(50_000) { Mining.pick(biome.fossils, hasFossil = false, biome, random) }.toSet()
            val others = MineBiome.REGULAR - biome
            others.forEach { other ->
                assertTrue(
                    "$other stuff in $biome",
                    picks.none {
                        it in other.stones ||
                            it in other.gems ||
                            it in other.fossils ||
                            it in other.exclusiveItems
                    }
                )
            }
            assertTrue(picks.containsAll(biome.exclusiveItems))
        }
    }

    @Test
    fun `fossils follow biome affinity with regional fallback`() {
        val allRegions = Region.entries.toSet()
        MineBiome.entries.forEach { biome ->
            assertEquals(biome.fossils, Mining.lootPool(allRegions, biome))
        }
        val kanto = setOf(Region.KANTO)
        val kantoFossils = Mining.lootPool(kanto)
        assertEquals(listOf(Item.HELIX_FOSSIL, Item.DOME_FOSSIL), Mining.lootPool(kanto, MineBiome.SUNKEN))
        assertEquals(listOf(Item.OLD_AMBER), Mining.lootPool(kanto, MineBiome.MOSS))
        // Biomes without Kanto fossils fall back to Kanto's pool so early players aren't locked out
        assertEquals(kantoFossils, Mining.lootPool(kanto, MineBiome.VOLCANIC))
        assertEquals(kantoFossils, Mining.lootPool(kanto, MineBiome.CRYSTAL))
        assertEquals(kantoFossils, Mining.lootPool(kanto, MineBiome.CAVE))
        assertEquals(kantoFossils, Mining.lootPool(kanto, MineBiome.METAL))
    }

    @Test
    fun `the season tips the biome odds and expedition pairs stay distinct`() {
        MiningConfig.BIOME_WEIGHTS.values.forEach { weights ->
            assertEquals(MineBiome.entries.toSet(), weights.keys)
            assertEquals(1.0, weights.values.sum(), 1e-9)
        }
        val random = Random(3)
        fun share(season: Season, biome: MineBiome) =
            List(20_000) { MineBiome.roll(season, random) }.count { it == biome } / 20_000.0
        assertTrue(share(Season.SPRING, MineBiome.MOSS) > 0.32)
        assertTrue(share(Season.SUMMER, MineBiome.VOLCANIC) > 0.32)
        assertTrue(share(Season.AUTUMN, MineBiome.SUNKEN) > 0.32)
        assertTrue(share(Season.WINTER, MineBiome.CRYSTAL) > 0.32)
        assertTrue(share(Season.WINTER, MineBiome.METAL) in 0.05..0.11)

        // The wall keeps the biome it was rolled with
        val winter = List(400) { Mining.newDig(Region.entries.toSet(), Random(it), season = Season.WINTER).biome }
        assertEquals(MineBiome.CRYSTAL, winter.groupingBy { it }.eachCount().maxBy { it.value }.key)

        // Expedition offers always show two distinct destinations
        repeat(500) { i ->
            val pair = MineBiome.rollPair(Season.entries[i % Season.entries.size], random)
            assertEquals(2, pair.size)
            assertEquals(2, pair.toSet().size)
        }
    }

    @Test
    fun `gems come in small veins of one type`() {
        val walls = List(500) { Mining.newDig(Region.entries.toSet(), Random(it), halloween = false) }
        val gems = walls.flatMap { it.items }.filter { it.item.isGem }
        assertTrue(gems.isNotEmpty())
        gems.forEach { assertTrue(it.count in MiningConfig.MIN_GEMS..MiningConfig.MAX_GEMS) }
        assertTrue(Item.ELECTRIC_FAN !in Incenses.GEMS && Incenses.GEMS.size == 17)
    }

    @Test
    fun `odd keystones come in a vein and count as many`() {
        val vein = Buried(Item.ODD_KEYSTONE, 0, 0, count = 4)
        var dig = Dig(List(MiningConfig.WIDTH * MiningConfig.HEIGHT) { 1 }, listOf(vein))
        Mining.cells(vein).forEach { (x, y) -> dig = Mining.hit(dig, x, y, MiningTool.PICK) }
        assertEquals(List(4) { Item.ODD_KEYSTONE }, Mining.collected(dig))
        val walls = List(300) {
            Mining.newDig(Region.entries.toSet(), Random(it), halloween = false, biome = MineBiome.SUNKEN)
        }
        val keystones = walls.flatMap { it.items }.filter { it.item == Item.ODD_KEYSTONE }
        assertTrue(keystones.isNotEmpty())
        keystones.forEach {
            assertTrue(it.count in MiningConfig.MIN_KEYSTONES..MiningConfig.MAX_KEYSTONES)
        }
    }

    @Test
    fun `halloween doubles the odd keystone veins`() {
        val keystones = { dig: Dig -> dig.items.filter { it.item == Item.ODD_KEYSTONE }.map { it.count } }
        val normal = (0 until 50).flatMap {
            keystones(Mining.newDig(Region.entries.toSet(), Random(it), halloween = false, biome = MineBiome.SUNKEN))
        }
        val spooky = (0 until 50).flatMap {
            keystones(Mining.newDig(Region.entries.toSet(), Random(it), halloween = true, biome = MineBiome.SUNKEN))
        }
        assertTrue(normal.isNotEmpty())
        assertEquals(normal.map { it * MiningConfig.HALLOWEEN_KEYSTONE_MULTIPLIER }, spooky)
    }

    @Test
    fun `after the first spiritomb the veins double`() {
        val keystones = { dig: Dig -> dig.items.filter { it.item == Item.ODD_KEYSTONE }.map { it.count } }
        val before = (0 until 50).flatMap {
            keystones(Mining.newDig(Region.entries.toSet(), Random(it), halloween = false, biome = MineBiome.SUNKEN))
        }
        val after = (0 until 50).flatMap {
            keystones(
                Mining.newDig(
                    Region.entries.toSet(),
                    Random(it),
                    halloween = false,
                    hadSpiritomb = true,
                    biome = MineBiome.SUNKEN
                )
            )
        }
        assertTrue(before.isNotEmpty())
        assertEquals(before.map { it * MiningConfig.SPIRITOMB_KEYSTONE_MULTIPLIER }, after)
    }

    @Test
    fun `only the prism scale turns on the wall`() {
        assertEquals(listOf("##", "#."), Mining.shape(Item.HEART_SCALE, 1))
        assertEquals(listOf("##", ".#"), Mining.shape(Item.HEART_SCALE, 2))
        assertEquals(Mining.shape(Item.HEART_SCALE, 0), Mining.shape(Item.HEART_SCALE, 4))
        val items = (0 until 2000).flatMap {
            Mining.newDig(Region.entries.toSet(), Random(it), halloween = false, season = Season.WINTER).items
        }
        assertTrue(items.any { it.item == Item.PRISM_SCALE && it.turns != 0 })
        items.filter { it.item !in MiningConfig.ROTATES }.forEach { assertEquals(0, it.turns) }
        // A turned item still fits on the wall
        items.flatMap { Mining.cells(it) }.forEach { (x, y) ->
            assertTrue(x in 0 until MiningConfig.WIDTH && y in 0 until MiningConfig.HEIGHT)
        }
    }

    @Test
    fun `the prism scale evolves feebas and the linking cord no longer does`() {
        val feebas = CaughtPokemon(speciesId = 349)
        assertTrue(canUseItemOn(Item.PRISM_SCALE, feebas))
        assertEquals(350, findStoneEvolutionTarget(feebas, Item.PRISM_SCALE)?.id)
        assertFalse(canUseItemOn(Item.LINKING_CORD, feebas))
    }

    @Test
    fun `soothe bell and lucky egg add half again, rounding up`() {
        assertEquals(3, withHeldBonus(2, Item.SOOTHE_BELL, Item.SOOTHE_BELL))
        assertEquals(2, withHeldBonus(1, Item.SOOTHE_BELL, Item.SOOTHE_BELL))
        assertEquals(2, withHeldBonus(2, Item.LEFTOVERS, Item.SOOTHE_BELL))
        assertEquals(15, withHeldBonus(10, Item.LUCKY_EGG, Item.LUCKY_EGG))
        assertEquals(70 + 5, FriendshipRules.afterLevelUps(70, 1, Item.SOOTHE_BELL))
    }

    @Test
    fun `heart scales pay the collector`() {
        assertTrue(Item.HEART_SCALE in Collector.ACCEPTS)
        assertTrue(Item.SOOTHE_BELL.isHoldable && Item.LUCKY_EGG.isHoldable)
    }

    @Test
    fun `ada flow stays open after revives and asks for another fossil after hand-over`() {
        val now = 10_000_000L
        val hourLater = now + MiningConfig.REVIVE_MILLIS

        // First Revive cuts 60 min down to 30 min without closing
        val afterFirst = Revival.revivedReadyAt(hourLater, now)
        assertEquals(AdaStep.Reviving(30, afterRevive = true), AdaFlow.afterRevive(afterFirst, now))

        // Second Revive finishes revival and transitions straight to Ready (instant)
        val afterSecond = Revival.revivedReadyAt(afterFirst, now)
        assertEquals(AdaStep.Ready(instant = true), AdaFlow.afterRevive(afterSecond, now))

        // Max Revive finishes revival right away
        assertEquals(now, Revival.hurriedReadyAt(hourLater, now))

        // Hand-over offers another fossil when more remain, otherwise says goodbye
        assertEquals(AdaStep.AskAnother, AdaFlow.afterHandOver(hasMoreFossils = true, byeRes = 1))
        assertEquals(AdaStep.Bye(1), AdaFlow.afterHandOver(hasMoreFossils = false, byeRes = 1))

        // Entry state picks Ready > Reviving > PickFossil > NoFossil
        assertEquals(
            AdaStep.Ready(instant = false),
            AdaFlow.fossilEntry(isReady = true, isReviving = true, readyAt = now, now = now, hasFossils = true)
        )
        assertEquals(
            AdaStep.Reviving(60, afterRevive = false),
            AdaFlow.fossilEntry(isReady = false, isReviving = true, readyAt = hourLater, now = now, hasFossils = true)
        )
        assertEquals(
            AdaStep.PickFossil,
            AdaFlow.fossilEntry(isReady = false, isReviving = false, readyAt = 0L, now = now, hasFossils = true)
        )
        assertEquals(
            AdaStep.NoFossil,
            AdaFlow.fossilEntry(isReady = false, isReviving = false, readyAt = 0L, now = now, hasFossils = false)
        )
    }
}
