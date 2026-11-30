package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.util.EventHelpers
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Everything about the pace of the mine, in one place so it's easy to retune. */
object MiningConfig {
    const val WIDTH = 13
    const val HEIGHT = 10
    const val MIN_LAYERS = 2
    const val MAX_LAYERS = 6
    const val MIN_ITEMS = 2
    const val MAX_ITEMS = 4

    /** The wall gives way once the cracks reach this; a sturdy wall (a setting) takes twice as many. */
    const val MAX_CRACKS = 50
    const val STURDY_MAX_CRACKS = 100

    fun maxCracks(sturdy: Boolean): Int = if (sturdy) STURDY_MAX_CRACKS else MAX_CRACKS
    const val PICK_CRACKS = 1
    const val HAMMER_CRACKS = 2

    /** The miner calls once you've caught this many, then sends a fragment every so many catches. */
    const val MINER_CALL_CATCHES = 25
    const val CATCHES_PER_FRAGMENT = 10

    /** Fragments you can hold, counting the one being dug. */
    const val MAX_FRAGMENTS = 3

    const val REVIVE_MILLIS = 60 * 60 * 1000L

    /** A Max Revive leaves two minutes of the wait; a Revive takes half an hour off. */
    const val MAX_REVIVE_MILLIS = 2 * 60 * 1000L
    const val REVIVE_CUT_MILLIS = 30 * 60 * 1000L

    /** Chance for each item on the wall; everything else is an evolution stone. At most one fossil per wall. */
    const val FOSSIL_CHANCE = 0.25
    const val MAX_REVIVE_CHANCE = 0.01
    const val REVIVE_CHANCE = 0.08
}

enum class MiningTool { PICK, HAMMER }

@Serializable
data class Buried(val item: Item, val x: Int, val y: Int)

/** A rock fragment being dug: rock left on each cell (row by row), what's buried and the cracks so far. */
@Serializable
data class Dig(val layers: List<Int>, val items: List<Buried>, val cracks: Int = 0)

object Mining {
    /** The pool revived fossils join the Glyph Matrix queue with. */
    const val FOSSIL_POOL = "Fossil"

    /** Where an item sits on the wall, as (x, y) cells. */
    fun cells(buried: Buried): List<Pair<Int, Int>> {
        val rows = MiningShapes.ROWS.getValue(buried.item)
        return rows.indices.flatMap { dy ->
            rows[dy].indices.filter { dx -> rows[dy][dx] == '#' }.map { dx -> buried.x + dx to buried.y + dy }
        }
    }

    /** The fossils that can turn up: those of the regions that are active. */
    fun lootPool(activeRegions: Set<Region>): List<Item> =
        FOSSILS.filterValues { Region.of(it) in activeRegions }.keys.toList()

    fun newDig(activeRegions: Set<Region>, random: Random = Random): Dig {
        val fossils = lootPool(activeRegions)
        val items = mutableListOf<Buried>()
        val taken = mutableSetOf<Pair<Int, Int>>()
        val wanted = random.nextInt(MiningConfig.MIN_ITEMS, MiningConfig.MAX_ITEMS + 1)
        repeat(wanted * 20) {
            if (items.size == wanted) return@repeat
            val item = pick(fossils, hasFossil = items.any { it.item.isFossil }, random)
            val shape = MiningShapes.ROWS.getValue(item)
            val x = random.nextInt(0, MiningConfig.WIDTH - shape[0].length + 1)
            val y = random.nextInt(0, MiningConfig.HEIGHT - shape.size + 1)
            val buried = Buried(item, x, y)
            val cells = cells(buried)
            if (cells.none { it in taken }) {
                items += buried
                taken += cells
            }
        }
        val layers = List(MiningConfig.WIDTH * MiningConfig.HEIGHT) {
            random.nextInt(MiningConfig.MIN_LAYERS, MiningConfig.MAX_LAYERS + 1)
        }
        return Dig(layers, items)
    }

    /** One blow: the pick digs deep where it lands, the hammer digs wider but cracks the wall more. */
    fun hit(dig: Dig, x: Int, y: Int, tool: MiningTool, maxCracks: Int = MiningConfig.MAX_CRACKS): Dig {
        if (isFinished(dig, maxCracks)) return dig
        val layers = dig.layers.toMutableList()
        fun chip(cx: Int, cy: Int, amount: Int) {
            if (cx !in 0 until MiningConfig.WIDTH || cy !in 0 until MiningConfig.HEIGHT) return
            val i = cy * MiningConfig.WIDTH + cx
            layers[i] = (layers[i] - amount).coerceAtLeast(0)
        }
        chip(x, y, 2)
        val reach = if (tool == MiningTool.PICK) {
            listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0)
        } else {
            (-1..1).flatMap { dx -> (-1..1).map { dy -> dx to dy } }.filter { it != 0 to 0 }
        }
        val ring = if (tool == MiningTool.PICK) 1 else 2
        reach.forEach { (dx, dy) -> chip(x + dx, y + dy, ring) }
        val cracks = dig.cracks + if (tool == MiningTool.PICK) MiningConfig.PICK_CRACKS else MiningConfig.HAMMER_CRACKS
        return dig.copy(layers = layers, cracks = cracks.coerceAtMost(maxCracks))
    }

    fun isUncovered(dig: Dig, buried: Buried): Boolean =
        cells(buried).all { (x, y) -> dig.layers[y * MiningConfig.WIDTH + x] == 0 }

    /** You only keep what's fully uncovered. */
    fun collected(dig: Dig): List<Item> = dig.items.filter { isUncovered(dig, it) }.map { it.item }

    fun isFinished(dig: Dig, maxCracks: Int = MiningConfig.MAX_CRACKS): Boolean = dig.cracks >= maxCracks ||
        (dig.items.isNotEmpty() && dig.items.all { isUncovered(dig, it) })

    /** A new fragment fits if fewer than the maximum are waiting, counting the one being dug. */
    fun canReceiveFragment(waiting: Int, digging: Boolean): Boolean =
        waiting + (if (digging) 1 else 0) < MiningConfig.MAX_FRAGMENTS

    /** Fossils as one group (so more active regions don't mean more fossils), at most one per wall. */
    private fun pick(fossils: List<Item>, hasFossil: Boolean, random: Random): Item {
        val roll = random.nextDouble()
        return when {
            roll < MiningConfig.MAX_REVIVE_CHANCE -> Item.MAX_REVIVE
            roll < MiningConfig.MAX_REVIVE_CHANCE + MiningConfig.REVIVE_CHANCE -> Item.REVIVE
            roll < MiningConfig.MAX_REVIVE_CHANCE + MiningConfig.REVIVE_CHANCE + MiningConfig.FOSSIL_CHANCE &&
                !hasFossil &&
                fossils.isNotEmpty() ->
                fossils.random(random)
            else -> EVOLUTION_STONES.random(random)
        }
    }
}

/** The lab: one fossil at a time comes back to life after a wait, then joins the Glyph Matrix queue. */
object Revival {
    fun start(preferences: PreferencesManager, fossil: Item, now: Long = System.currentTimeMillis()) {
        preferences.reviveSpecies = FOSSILS.getValue(fossil)
        preferences.reviveStartedAt = now
        preferences.reviveReadyAt = now + MiningConfig.REVIVE_MILLIS
    }

    /** A Max Revive cuts what's left of the wait (never makes it longer). */
    fun hurriedReadyAt(readyAt: Long, now: Long): Long = minOf(readyAt, now + MiningConfig.MAX_REVIVE_MILLIS)

    /** A Revive takes half an hour off what's left, down to ready right now. */
    fun revivedReadyAt(readyAt: Long, now: Long): Long = maxOf(now, readyAt - MiningConfig.REVIVE_CUT_MILLIS)

    /** How far along the revival is, from 0 to 1. */
    fun progress(startedAt: Long, readyAt: Long, now: Long): Float =
        if (readyAt <= startedAt) 1f else ((now - startedAt).toFloat() / (readyAt - startedAt)).coerceIn(0f, 1f)

    /** The usual wild odds, four times likelier before the first shiny (like the Eevee gift). */
    suspend fun rollShiny(db: PokemonDatabase, preferences: PreferencesManager, species: Int): Boolean {
        val firstShiny = db.pokemonDao().getShinyPokedexSpeciesIds().isEmpty()
        val chain = preferences.shinyChainCounts[species] ?: 0
        return Random.nextInt(EventHelpers.wildShinyOdds(EventHelpers.shinyMultiplier(species, chain, firstShiny))) == 0
    }

    fun isReviving(preferences: PreferencesManager): Boolean = preferences.reviveSpecies != 0

    fun isReady(preferences: PreferencesManager, now: Long = System.currentTimeMillis()): Boolean =
        isReviving(preferences) && now >= preferences.reviveReadyAt

    /** Hands over the revived Pokémon once and clears the lab, or returns `null` if it isn't ready. */
    // The minute tick and the ring's own timer can both try at the same moment: only one gets the fossil
    @Synchronized
    fun take(preferences: PreferencesManager, now: Long = System.currentTimeMillis()): Int? {
        if (!isReady(preferences, now)) return null
        val species = preferences.reviveSpecies
        preferences.reviveSpecies = 0
        return species
    }
}
