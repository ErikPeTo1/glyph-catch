package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.screens.professor.MineWallArt
import dev.equalparts.glyph_catch.screens.professor.RockTexture
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MineWallTest {
    private fun center(i: Int): Int {
        val x = i % MiningConfig.WIDTH * MineWallArt.CELL + MineWallArt.CELL / 2
        val y = i / MiningConfig.WIDTH * MineWallArt.CELL + MineWallArt.CELL / 2
        return y * MineWallArt.WIDTH + x
    }

    @Test
    fun `the broken edges never hide what is at the center of a cell`() {
        repeat(20) { seed ->
            val random = Random(seed)
            val layers = List(MiningConfig.WIDTH * MiningConfig.HEIGHT) { random.nextInt(0, 7) }
            val levels = MineWallArt.levels(layers)
            layers.forEachIndexed { i, left -> assertEquals((left + 1) / 2, levels[center(i)]) }
        }
    }

    @Test
    fun `a dug out wall is see-through and a whole one is not`() {
        val rocks = List(3) { RockTexture(intArrayOf(0xFF808080.toInt()), 1) }
        val cells = MiningConfig.WIDTH * MiningConfig.HEIGHT
        assertTrue(MineWallArt.paint(List(cells) { 0 }, rocks, 0 to 0).all { it == 0 })
        assertTrue(MineWallArt.paint(List(cells) { 6 }, rocks, 5 to 9).all { it == rocks[0].pixels[0] })
    }

    @Test
    fun `hard and soft rock come in patches`() {
        val steps = (0 until 50).flatMap { seed ->
            val layers = Mining.newDig(Region.entries.toSet(), Random(seed)).layers
            assertTrue(layers.all { it in MiningConfig.MIN_LAYERS..MiningConfig.MAX_LAYERS })
            layers.indices.filter { (it + 1) % MiningConfig.WIDTH != 0 }.map { abs(layers[it] - layers[it + 1]) }
        }
        // Drawn cell by cell, neighbors would be 1.6 layers apart
        assertTrue("average step ${steps.average()}", steps.average() < 1.0)
    }
}
