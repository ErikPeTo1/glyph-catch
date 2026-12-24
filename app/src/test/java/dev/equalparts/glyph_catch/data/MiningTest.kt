package dev.equalparts.glyph_catch.data

import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiningTest {
    private fun wall(layers: Int, vararg items: Buried) =
        Dig(List(MiningConfig.WIDTH * MiningConfig.HEIGHT) { layers }, items.toList())

    @Test
    fun `the pick digs deep in the middle and a little around it`() {
        val dig = Mining.hit(wall(3), 5, 5, MiningTool.PICK)
        assertEquals(1, dig.layers[5 * MiningConfig.WIDTH + 5])
        assertEquals(2, dig.layers[4 * MiningConfig.WIDTH + 5])
        assertEquals(3, dig.layers[4 * MiningConfig.WIDTH + 4])
        assertEquals(MiningConfig.PICK_CRACKS, dig.cracks)
    }

    @Test
    fun `the hammer digs wider and cracks the wall more`() {
        val dig = Mining.hit(wall(3), 5, 5, MiningTool.HAMMER)
        assertEquals(1, dig.layers[4 * MiningConfig.WIDTH + 4])
        assertEquals(MiningConfig.HAMMER_CRACKS, dig.cracks)
    }

    @Test
    fun `you only keep what's fully uncovered`() {
        val stone = Buried(Item.MAX_REVIVE, 0, 0)
        var dig = wall(2, stone)
        assertTrue(Mining.collected(dig).isEmpty())
        Mining.cells(stone).forEach { (x, y) -> dig = Mining.hit(dig, x, y, MiningTool.PICK) }
        assertEquals(listOf(Item.MAX_REVIVE), Mining.collected(dig))
        assertTrue(Mining.isFinished(dig))
        assertTrue(Mining.isCleared(dig))
    }

    @Test
    fun `the dig ends when the wall gives way and nothing more can be hit`() {
        var dig = wall(MiningConfig.MAX_LAYERS, Buried(Item.FIRE_STONE, 8, 5))
        repeat(MiningConfig.MAX_CRACKS) { dig = Mining.hit(dig, 0, 0, MiningTool.PICK) }
        assertTrue(Mining.isFinished(dig))
        assertFalse(Mining.isCleared(dig))
        assertEquals(dig, Mining.hit(dig, 8, 5, MiningTool.HAMMER))
        assertTrue(Mining.collected(dig).isEmpty())
    }

    @Test
    fun `fossils only come from active regions and the mine never gives Linking Cords`() {
        val kanto = Mining.lootPool(setOf(Region.KANTO))
        assertTrue(Item.HELIX_FOSSIL in kanto)
        assertFalse(Item.ROOT_FOSSIL in kanto)
        assertEquals(FOSSILS.keys, Mining.lootPool(Region.entries.toSet()).toSet())
        repeat(300) { seed ->
            val dig = Mining.newDig(setOf(Region.KANTO), Random(seed))
            assertTrue(dig.items.none { it.item == Item.LINKING_CORD || it.item == Item.ROOT_FOSSIL })
        }
    }

    @Test
    fun `at most one fossil per wall, about one every other wall`() {
        val walls = (0 until 2000).map { Mining.newDig(Region.entries.toSet(), Random(it)) }
        val fossils = walls.map { dig -> dig.items.count { it.item.isFossil } }
        assertTrue(fossils.all { it <= 1 })
        val average = fossils.average()
        assertTrue("$average fossils per wall", average in 0.4..0.7)
    }

    @Test
    fun `a sturdy wall takes half as many cracks again`() {
        val dig = Mining.newDig(Region.entries.toSet(), Random(1)).copy(cracks = MiningConfig.MAX_CRACKS)
        assertTrue(Mining.isFinished(dig, MiningConfig.maxCracks(sturdy = false)))
        assertFalse(Mining.isFinished(dig, MiningConfig.maxCracks(sturdy = true)))
        assertTrue(
            Mining.isFinished(dig.copy(cracks = MiningConfig.STURDY_MAX_CRACKS), MiningConfig.maxCracks(sturdy = true))
        )
    }

    @Test
    fun `new walls hold items that fit and don't overlap`() {
        repeat(200) { seed ->
            val dig = Mining.newDig(Region.entries.toSet(), Random(seed))
            assertTrue(dig.items.count { it.item != Item.SPHERE } in MiningConfig.MIN_ITEMS..MiningConfig.MAX_ITEMS)
            val cells = dig.items.flatMap { Mining.cells(it) }
            assertEquals(cells.size, cells.toSet().size)
            assertTrue(cells.all { (x, y) -> x in 0 until MiningConfig.WIDTH && y in 0 until MiningConfig.HEIGHT })
        }
    }

    @Test
    fun `a dig survives being saved and loaded`() {
        val dig = Mining.hit(Mining.newDig(setOf(Region.KANTO), Random(1)), 3, 3, MiningTool.HAMMER)
        assertEquals(dig, Json.decodeFromString<Dig>(Json.encodeToString(dig)))
    }

    @Test
    fun `you hold three fragments at most, counting the one being dug`() {
        assertTrue(Mining.canReceiveFragment(waiting = 2, digging = false, halloween = false))
        assertFalse(Mining.canReceiveFragment(waiting = 2, digging = true, halloween = false))
        assertFalse(Mining.canReceiveFragment(waiting = 3, digging = false, halloween = false))
        assertTrue(Mining.canReceiveFragment(waiting = 4, digging = false, halloween = true))
        assertFalse(Mining.canReceiveFragment(waiting = 4, digging = true, halloween = true))
        assertTrue(Mining.canReceiveFragment(waiting = 4, digging = false, halloween = false, extra = 2))
        assertFalse(Mining.canReceiveFragment(waiting = 5, digging = false, halloween = false, extra = 2))
    }
}
