package dev.equalparts.glyph_catch.data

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
        val picks = List(200_000) { Mining.pick(fossils, hasFossil = false, random = random) }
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
