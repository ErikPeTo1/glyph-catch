package dev.equalparts.glyph_catch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IncensesTest {
    private val hour = 60 * 60_000L
    private val now = 1_000_000_000L

    private fun lit(vararg items: Item): List<ActiveItem> = items.fold(emptyList()) { rows, item ->
        val changed = Incenses.light(rows, item, now, 60, 1)
        rows.filter { row -> changed.none { it.itemId == row.itemId } } + changed
    }

    @Test
    fun `every type but electric has a gem and an incense, and they match`() {
        assertEquals(Type.entries - Type.ELECTRIC, Incenses.TYPES)
        assertEquals(Type.FIRE, Incenses.typeOf(Item.FIRE_INCENSE))
        assertEquals(Type.WATER, Incenses.typeOf(Item.SEA_INCENSE))
        assertEquals(Type.PSYCHIC, Incenses.typeOf(Item.ODD_INCENSE))
        assertNull(Incenses.typeOf(Item.INCENSE))
        assertEquals(Item.GRASS_GEM, Incenses.GEM_OF[Type.GRASS])
        assertTrue(Item.ROCK_INCENSE.isIncense && Item.ROCK_INCENSE.isUsedUp && !Item.ROCK_GEM.isIncense)
        (Incenses.GEMS + Incenses.TYPED).forEach { it.pocket }
    }

    @Test
    fun `a second incense waits in line and lights when the first burns out`() {
        val rows = lit(Item.FIRE_INCENSE, Item.ROCK_INCENSE)
        val fire = rows.first { it.itemId == Item.FIRE_INCENSE.ordinal }
        val rock = rows.first { it.itemId == Item.ROCK_INCENSE.ordinal }
        assertEquals(now + hour, fire.expiresAt)
        assertEquals(fire.expiresAt, rock.activatedAt)
        assertEquals(Item.FIRE_INCENSE, Incenses.burning(rows, now))
        assertEquals(Item.ROCK_INCENSE, Incenses.burning(rows, now + hour + 1))
        assertNull(Incenses.burning(rows, now + 2 * hour))
    }

    @Test
    fun `lighting the same one again burns longer and pushes back the line`() {
        val rows = lit(Item.FIRE_INCENSE, Item.ROCK_INCENSE, Item.FIRE_INCENSE)
        val fire = rows.first { it.itemId == Item.FIRE_INCENSE.ordinal }
        val rock = rows.first { it.itemId == Item.ROCK_INCENSE.ordinal }
        assertEquals(now, fire.activatedAt)
        assertEquals(now + 2 * hour, fire.expiresAt)
        assertEquals(now + 2 * hour, rock.activatedAt)
        assertEquals(now + 3 * hour, rock.expiresAt)
    }

    @Test
    fun `lighting one first sends the burning one back with the time it had left`() {
        val later = now + 20 * 60_000L
        val line = Incenses.line(lit(Item.FIRE_INCENSE, Item.ROCK_INCENSE), later)
        val rows = Incenses.relay(line, listOf(Item.ROCK_INCENSE, Item.FIRE_INCENSE), later)
        assertEquals(listOf(Item.ROCK_INCENSE.ordinal, Item.FIRE_INCENSE.ordinal), rows.map { it.itemId })
        assertEquals(later, rows[0].activatedAt)
        assertEquals(later + hour, rows[0].expiresAt)
        assertEquals(later + hour, rows[1].activatedAt)
        // Fire had burnt 20 minutes: 40 left
        assertEquals(later + hour + 40 * 60_000L, rows[1].expiresAt)
    }

    @Test
    fun `putting one out brings the rest forward and never adds time`() {
        val line = Incenses.line(lit(Item.FIRE_INCENSE, Item.ROCK_INCENSE, Item.INCENSE), now)
        val noFire = Incenses.relay(line, listOf(Item.ROCK_INCENSE, Item.INCENSE), now)
        assertEquals(now, noFire[0].activatedAt)
        assertEquals(now + 2 * hour, noFire[1].expiresAt)
        val noRock = Incenses.relay(line, listOf(Item.FIRE_INCENSE, Item.INCENSE), now)
        assertEquals(now + hour, noRock[1].activatedAt)
        assertTrue(noRock.maxOf { it.expiresAt } < line.maxOf { it.expiresAt })
    }

    @Test
    fun `the plain incense takes its turn like the typed ones`() {
        val rows = lit(Item.INCENSE, Item.FIRE_INCENSE)
        assertEquals(Item.INCENSE, Incenses.burning(rows, now))
        assertEquals(now + hour, rows.first { it.itemId == Item.FIRE_INCENSE.ordinal }.activatedAt)
    }

    @Test
    fun `howard calls with the first gem, once`() {
        fun pending(bag: Set<Item>, met: Boolean) = NpcEvents.pending(0, 0, bag, breederMet = true, ruinManiacMet = met)
        assertTrue(NpcEvent.RuinManiac in pending(setOf(Item.FIRE_GEM), met = false))
        assertTrue(NpcEvent.RuinManiac !in pending(emptySet(), met = false))
        assertTrue(NpcEvent.RuinManiac !in pending(setOf(Item.FIRE_GEM), met = true))
    }

    @Test
    fun `howard needs an incense and five gems of the type`() {
        assertEquals(emptyList<Type>(), Incenses.makeable(mapOf(Item.FIRE_GEM to 9)))
        assertEquals(emptyList<Type>(), Incenses.makeable(mapOf(Item.INCENSE to 1, Item.FIRE_GEM to 4)))
        assertEquals(
            listOf(Type.FIRE, Type.ROCK),
            Incenses.makeable(mapOf(Item.INCENSE to 1, Item.FIRE_GEM to 5, Item.ROCK_GEM to 7, Item.ICE_GEM to 2))
        )
    }
}
