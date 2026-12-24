package dev.equalparts.glyph_catch.screens.professor

import dev.equalparts.glyph_catch.data.MiningConfig
import kotlin.random.Random

/** A rock texture's pixels; it repeats if it is smaller than the wall. */
class RockTexture(val pixels: IntArray, val width: Int) {
    private val height = pixels.size / width
    fun at(x: Int, y: Int): Int = pixels[y.mod(height) * width + x.mod(width)]
}

/** Paints the mine's wall as one picture: rock with broken edges and shadows instead of square cells. */
object MineWallArt {
    const val CELL = 16
    const val WIDTH = MiningConfig.WIDTH * CELL
    const val HEIGHT = MiningConfig.HEIGHT * CELL

    /** How far around it each pixel looks: less than half a cell, so a cell's center is always its own. */
    private const val REACH = 6.5f
    private const val MAX_SHADOW = 4

    /** How much each pixel's edge is pushed, at most 0.3 either way. Always the same: edges don't crawl. */
    private val roughness by lazy {
        val coarse = noise(5, Random(1))
        val fine = noise(2, Random(2))
        FloatArray(WIDTH * HEIGHT) { (coarse[it] - 0.5f) * 0.5f + (fine[it] - 0.5f) * 0.1f }
    }

    /** The rock left at every pixel: 0 dug out, 1 soft, 2 medium, 3 hard. */
    fun levels(layers: List<Int>): IntArray {
        // 1-2 soft, 3-4 medium, 5-6 hard
        val cells = IntArray(layers.size) { ((layers[it] + 1) / 2).coerceAtMost(3) }
        return IntArray(WIDTH * HEIGHT) { i ->
            val left = i % WIDTH + 0.5f - REACH
            val top = i / WIDTH + 0.5f - REACH
            val x0 = Math.floorDiv(left.toInt() - if (left < 0) 1 else 0, CELL)
            val y0 = Math.floorDiv(top.toInt() - if (top < 0) 1 else 0, CELL)
            // The share of what this pixel sees that falls in the first column and row
            val wx = (((x0 + 1) * CELL - left) / (2 * REACH)).coerceAtMost(1f)
            val wy = (((y0 + 1) * CELL - top) / (2 * REACH)).coerceAtMost(1f)
            fun cell(x: Int, y: Int) = cells[
                y.coerceIn(0, MiningConfig.HEIGHT - 1) * MiningConfig.WIDTH + x.coerceIn(0, MiningConfig.WIDTH - 1)
            ]
            val a = cell(x0, y0)
            val b = cell(x0 + 1, y0)
            val c = cell(x0, y0 + 1)
            val d = cell(x0 + 1, y0 + 1)
            var level = 0
            for (k in 1..3) {
                val share = (if (a >= k) wx * wy else 0f) + (if (b >= k) (1 - wx) * wy else 0f) +
                    (if (c >= k) wx * (1 - wy) else 0f) + (if (d >= k) (1 - wx) * (1 - wy) else 0f)
                if (share + roughness[i] > 0.5f) level = k
            }
            level
        }
    }

    /** The wall's pixels, see-through where it is dug out. [rocks] are soft, medium and hard, moved by [shift]. */
    fun paint(layers: List<Int>, rocks: List<RockTexture>, shift: Pair<Int, Int>): IntArray {
        val levels = levels(layers)
        fun level(x: Int, y: Int) = levels[y.coerceIn(0, HEIGHT - 1) * WIDTH + x.coerceIn(0, WIDTH - 1)]
        return IntArray(WIDTH * HEIGHT) { i ->
            val x = i % WIDTH
            val y = i / WIDTH
            val here = levels[i]
            // The light comes from the top left: higher rock casts its shadow down and right
            val shaded = (1..MAX_SHADOW).any { d -> level(x - d, y - d) - here >= maxOf(1, d - 1) }
            if (here == 0) return@IntArray if (shaded) HALF_BLACK else 0
            val rock = rocks[here - 1].at(x + shift.first, y + shift.second)
            val edge = when {
                minOf(level(x + 1, y), level(x, y + 1)) < here -> tint(rock, 0.38f, 0)
                minOf(level(x - 1, y), level(x, y - 1)) < here -> tint(rock, 1f, 26)
                else -> rock
            }
            if (shaded) tint(edge, 0.5f, 0) else edge
        }
    }

    private const val HALF_BLACK = 0x80 shl 24

    private fun tint(color: Int, factor: Float, plus: Int): Int {
        fun part(bits: Int) = (((color shr bits and 0xFF) * factor).toInt() + plus).coerceAtMost(255) shl bits
        return (0xFF shl 24) or part(16) or part(8) or part(0)
    }

    /** Smooth noise from 0 to 1 with lumps [size] pixels wide. */
    private fun noise(size: Int, random: Random): FloatArray {
        val columns = WIDTH / size + 2
        val grid = FloatArray(columns * (HEIGHT / size + 2)) { random.nextFloat() }
        fun ease(t: Float) = t * t * (3 - 2 * t)
        return FloatArray(WIDTH * HEIGHT) { i ->
            val x = i % WIDTH
            val y = i / WIDTH
            val g = y / size * columns + x / size
            val u = ease(x % size / size.toFloat())
            val v = ease(y % size / size.toFloat())
            (grid[g] * (1 - u) + grid[g + 1] * u) * (1 - v) +
                (grid[g + columns] * (1 - u) + grid[g + columns + 1] * u) * v
        }
    }
}
