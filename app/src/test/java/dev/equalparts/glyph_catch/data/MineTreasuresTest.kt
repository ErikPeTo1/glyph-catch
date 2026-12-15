package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.gameplay.spawner.Season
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
        val possible = MiningConfig.TREASURE_CHANCES.map { it.first } + FOSSILS.keys + EVOLUTION_STONES + Incenses.GEMS
        possible.forEach {
            assertTrue("$it has no shape", it in MiningShapes.ROWS)
            it.pocket
        }
    }

    @Test
    fun `treasures stay rarer than stones and held items are a rare treat`() {
        val random = Random(42)
        val fossils = FOSSILS.keys.toList()
        val picks = List(200_000) { Mining.pick(fossils, hasFossil = false, MineBiome.CAVE, random) }
        val share = picks.groupingBy { it }.eachCount().mapValues { it.value / picks.size.toDouble() }
        val held = (share[Item.LUCKY_EGG] ?: 0.0) + (share[Item.SOOTHE_BELL] ?: 0.0)
        assertEquals(0.005, held, 0.001)
        assertEquals(0.15, share.getValue(Item.ODD_KEYSTONE), 0.005)
        assertEquals(0.25, fossils.sumOf { share[it] ?: 0.0 }, 0.005)
        assertEquals(MiningConfig.GEM_CHANCE, Incenses.GEMS.sumOf { share[it] ?: 0.0 }, 0.005)
        // Gems took most of the stones' room, but some still turn up
        assertTrue(EVOLUTION_STONES.sumOf { share[it] ?: 0.0 } > 0.08)
    }

    @Test
    fun `each biome keeps its own stones, gems and treasures`() {
        val stones = MineBiome.entries.flatMap { it.stones }
        val gems = MineBiome.entries.flatMap { it.gems }
        // Every stone and gem lives in exactly one biome
        assertEquals(EVOLUTION_STONES.sorted(), stones.sorted())
        assertEquals(Incenses.GEMS.sorted(), gems.sorted())
        val fossils = FOSSILS.keys.toList()
        MineBiome.entries.forEach { biome ->
            val random = Random(biome.ordinal)
            val picks = List(50_000) { Mining.pick(fossils, hasFossil = false, biome, random) }.toSet()
            val others = MineBiome.entries - biome
            others.forEach { other ->
                assertTrue(
                    "$other stuff in $biome",
                    picks.none {
                        it in other.stones ||
                            it in other.gems ||
                            it in other.exclusive
                    }
                )
            }
            assertTrue(picks.containsAll(biome.exclusive))
        }
    }

    @Test
    fun `the season tips the biome odds`() {
        MiningConfig.BIOME_WEIGHTS.values.forEach { assertEquals(1.0, it.values.sum(), 1e-9) }
        val random = Random(3)
        fun share(season: Season, biome: MineBiome) =
            List(20_000) { MineBiome.roll(season, random) }.count { it == biome } / 20_000.0
        assertTrue(share(Season.WINTER, MineBiome.CRYSTAL) > 0.45)
        assertTrue(share(Season.SUMMER, MineBiome.VOLCANIC) > 0.45)
        // The wall keeps the biome it was rolled with
        val winter = List(200) { Mining.newDig(Region.entries.toSet(), Random(it), season = Season.WINTER).biome }
        assertEquals(MineBiome.CRYSTAL, winter.groupingBy { it }.eachCount().maxBy { it.value }.key)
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
        val walls = List(300) { Mining.newDig(Region.entries.toSet(), Random(it), halloween = false) }
        walls.flatMap { it.items }.filter { it.item == Item.ODD_KEYSTONE }.forEach {
            assertTrue(it.count in MiningConfig.MIN_KEYSTONES..MiningConfig.MAX_KEYSTONES)
        }
    }

    @Test
    fun `halloween doubles the odd keystone veins`() {
        val normal = Mining.newDig(Region.entries.toSet(), Random(7), halloween = false)
        val spooky = Mining.newDig(Region.entries.toSet(), Random(7), halloween = true)
        val keystones = { dig: Dig -> dig.items.filter { it.item == Item.ODD_KEYSTONE }.map { it.count } }
        assertEquals(keystones(normal).map { it * MiningConfig.HALLOWEEN_KEYSTONE_MULTIPLIER }, keystones(spooky))
    }

    @Test
    fun `after the first spiritomb the veins double`() {
        val keystones = { dig: Dig -> dig.items.filter { it.item == Item.ODD_KEYSTONE }.map { it.count } }
        val before = (0 until 50).flatMap {
            keystones(Mining.newDig(Region.entries.toSet(), Random(it), halloween = false))
        }
        val after = (0 until 50).flatMap {
            keystones(Mining.newDig(Region.entries.toSet(), Random(it), halloween = false, hadSpiritomb = true))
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
}
