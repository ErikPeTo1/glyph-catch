package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.gameplay.spawner.Season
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

    /** Halloween week (25–31 Oct): Roark keeps more for you. */
    const val HALLOWEEN_MAX_FRAGMENTS = 5

    const val REVIVE_MILLIS = 60 * 60 * 1000L

    /** A Max Revive leaves two minutes of the wait; a Revive takes half an hour off. */
    const val MAX_REVIVE_MILLIS = 2 * 60 * 1000L
    const val REVIVE_CUT_MILLIS = 30 * 60 * 1000L

    /**
     * Chance for each item on the wall; what's left is an evolution stone. At most one fossil per wall
     * (without one, that chance goes to a stone too). Held items stay a rare treat.
     */
    const val FOSSIL_CHANCE = 0.25
    val TREASURE_CHANCES: List<Pair<Item, Double>> = listOf(
        Item.LUCKY_EGG to 0.0025,
        Item.SOOTHE_BELL to 0.0025,
        Item.MAX_REVIVE to 0.01,
        Item.PRISM_SCALE to 0.02,
        Item.REVIVE to 0.08,
        Item.INCENSE to 0.08,
        Item.HEART_SCALE to 0.15,
        Item.ODD_KEYSTONE to 0.15
    )

    /** Odd Keystones come in a vein of a few at once, so the 108 for Spiritomb take weeks, not months. */
    const val MIN_KEYSTONES = 3
    const val MAX_KEYSTONES = 6

    /** Halloween week (25–31 Oct): each vein holds twice as many. */
    const val HALLOWEEN_KEYSTONE_MULTIPLIER = 2

    /** Once you've had a Spiritomb, veins hold twice as many, so the next ones take days, not weeks. */
    const val SPIRITOMB_KEYSTONE_MULTIPLIER = 2

    /** The only items that can lie turned under the rock; the rest are always drawn straight. */
    val ROTATES: Set<Item> = setOf(Item.PRISM_SCALE)

    /**
     * Gems come in small veins of one type, picked at random among the 17. Tuned so a typed incense
     * (an Incense and five Gems of a type, at Howard's) comes about once a week for a keen player.
     */
    const val GEM_CHANCE = 0.15
    const val MIN_GEMS = 2
    const val MAX_GEMS = 4

    /** How likely each biome is for a new wall, by season: crystal in winter, the volcano in summer. */
    val BIOME_WEIGHTS: Map<Season, Map<MineBiome, Double>> = mapOf(
        Season.SPRING to mapOf(MineBiome.CAVE to 0.50, MineBiome.CRYSTAL to 0.25, MineBiome.VOLCANIC to 0.25),
        Season.SUMMER to mapOf(MineBiome.CAVE to 0.35, MineBiome.CRYSTAL to 0.15, MineBiome.VOLCANIC to 0.50),
        Season.AUTUMN to mapOf(MineBiome.CAVE to 0.60, MineBiome.CRYSTAL to 0.20, MineBiome.VOLCANIC to 0.20),
        Season.WINTER to mapOf(MineBiome.CAVE to 0.35, MineBiome.CRYSTAL to 0.50, MineBiome.VOLCANIC to 0.15)
    )
}

/** Where the wall comes from: each one holds its own stones and gems, and a few things only it has. */
enum class MineBiome(val stones: List<Item>, val gems: List<Item>, val exclusive: Set<Item> = emptySet()) {
    CAVE(
        stones = listOf(Item.MOON_STONE, Item.DUSK_STONE, Item.LEAF_STONE),
        gems = listOf(Item.NORMAL_GEM, Item.GRASS_GEM, Item.BUG_GEM, Item.POISON_GEM, Item.GHOST_GEM, Item.DARK_GEM),
        exclusive = setOf(Item.ODD_KEYSTONE)
    ),
    CRYSTAL(
        stones = listOf(Item.WATER_STONE, Item.ICE_STONE, Item.SHINY_STONE, Item.DAWN_STONE),
        gems = listOf(
            Item.WATER_GEM,
            Item.ICE_GEM,
            Item.PSYCHIC_GEM,
            Item.FAIRY_GEM,
            Item.FLYING_GEM,
            Item.DRAGON_GEM
        ),
        exclusive = setOf(Item.PRISM_SCALE)
    ),
    VOLCANIC(
        stones = listOf(Item.FIRE_STONE, Item.THUNDER_STONE, Item.SUN_STONE),
        gems = listOf(Item.FIRE_GEM, Item.GROUND_GEM, Item.ROCK_GEM, Item.FIGHTING_GEM, Item.STEEL_GEM)
    );

    companion object {
        private val ALL_EXCLUSIVE = entries.flatMap { it.exclusive }.toSet()

        fun roll(season: Season, random: Random): MineBiome {
            var roll = random.nextDouble()
            for ((biome, weight) in MiningConfig.BIOME_WEIGHTS.getValue(season)) {
                if (roll < weight) return biome
                roll -= weight
            }
            return CAVE
        }

        /** Whether [item] can turn up in [biome]: anything not kept for one biome, plus that biome's own. */
        fun allows(biome: MineBiome, item: Item): Boolean = item !in ALL_EXCLUSIVE || item in biome.exclusive
    }
}

enum class MiningTool { PICK, HAMMER }

/** An item under the rock, turned [turns] quarter turns clockwise; [count] is how many you get for it (a vein). */
@Serializable
data class Buried(val item: Item, val x: Int, val y: Int, val count: Int = 1, val turns: Int = 0)

/** A rock fragment being dug: rock left on each cell (row by row), what's buried and the cracks so far. */
@Serializable
data class Dig(
    val layers: List<Int>,
    val items: List<Buried>,
    val cracks: Int = 0,
    val biome: MineBiome = MineBiome.CAVE
)

object Mining {
    /** The pool revived fossils join the Glyph Matrix queue with. */
    const val FOSSIL_POOL = "Fossil"

    /** Where an item sits on the wall, as (x, y) cells. */
    fun cells(buried: Buried): List<Pair<Int, Int>> {
        val rows = shape(buried.item, buried.turns)
        return rows.indices.flatMap { dy ->
            rows[dy].indices.filter { dx -> rows[dy][dx] == '#' }.map { dx -> buried.x + dx to buried.y + dy }
        }
    }

    /** The item's shape, as rows of '#', turned [turns] quarter turns clockwise. */
    fun shape(item: Item, turns: Int): List<String> {
        var rows = MiningShapes.ROWS.getValue(item)
        repeat(turns % 4) {
            val prev = rows
            rows = prev[0].indices.map { c -> prev.indices.reversed().map { prev[it][c] }.joinToString("") }
        }
        return rows
    }

    /** The fossils that can turn up: those of the regions that are active. */
    fun lootPool(activeRegions: Set<Region>): List<Item> =
        FOSSILS.filterValues { Region.of(it) in activeRegions }.keys.toList()

    fun newDig(
        activeRegions: Set<Region>,
        random: Random = Random,
        halloween: Boolean = EventHelpers.isHalloween(),
        hadSpiritomb: Boolean = false,
        season: Season = Season.SPRING
    ): Dig {
        val biome = MineBiome.roll(season, random)
        val fossils = lootPool(activeRegions)
        val items = mutableListOf<Buried>()
        val taken = mutableSetOf<Pair<Int, Int>>()
        val wanted = random.nextInt(MiningConfig.MIN_ITEMS, MiningConfig.MAX_ITEMS + 1)
        repeat(wanted * 20) {
            if (items.size == wanted) return@repeat
            val item = pick(fossils, hasFossil = items.any { it.item.isFossil }, biome, random)
            val turns = if (item in MiningConfig.ROTATES) random.nextInt(4) else 0
            val shape = shape(item, turns)
            val x = random.nextInt(0, MiningConfig.WIDTH - shape[0].length + 1)
            val y = random.nextInt(0, MiningConfig.HEIGHT - shape.size + 1)
            val count = when {
                item == Item.ODD_KEYSTONE -> {
                    val vein = random.nextInt(MiningConfig.MIN_KEYSTONES, MiningConfig.MAX_KEYSTONES + 1)
                    // The spirits stir in the Halloween week: bigger veins
                    val spooky = if (halloween) vein * MiningConfig.HALLOWEEN_KEYSTONE_MULTIPLIER else vein
                    if (hadSpiritomb) spooky * MiningConfig.SPIRITOMB_KEYSTONE_MULTIPLIER else spooky
                }
                item.isGem -> random.nextInt(MiningConfig.MIN_GEMS, MiningConfig.MAX_GEMS + 1)
                else -> 1
            }
            val buried = Buried(item, x, y, count, turns)
            val cells = cells(buried)
            if (cells.none { it in taken }) {
                items += buried
                taken += cells
            }
        }
        val layers = List(MiningConfig.WIDTH * MiningConfig.HEIGHT) {
            random.nextInt(MiningConfig.MIN_LAYERS, MiningConfig.MAX_LAYERS + 1)
        }
        return Dig(layers, items, biome = biome)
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

    /** You only keep what's fully uncovered: each item as many times as it's worth. */
    fun collected(dig: Dig): List<Item> =
        dig.items.filter { isUncovered(dig, it) }.flatMap { buried -> List(buried.count) { buried.item } }

    fun isFinished(dig: Dig, maxCracks: Int = MiningConfig.MAX_CRACKS): Boolean = dig.cracks >= maxCracks ||
        (dig.items.isNotEmpty() && dig.items.all { isUncovered(dig, it) })

    /** A new fragment fits if fewer than the maximum are waiting, counting the one being dug. */
    fun canReceiveFragment(waiting: Int, digging: Boolean, halloween: Boolean = EventHelpers.isHalloween()): Boolean =
        waiting + (if (digging) 1 else 0) <
            if (halloween) MiningConfig.HALLOWEEN_MAX_FRAGMENTS else MiningConfig.MAX_FRAGMENTS

    /**
     * Fossils as one group (so more active regions don't mean more fossils), at most one per wall. Another
     * biome's own items leave their chance to the stones, which, like the gems, come from this biome.
     */
    internal fun pick(fossils: List<Item>, hasFossil: Boolean, biome: MineBiome, random: Random): Item {
        var roll = random.nextDouble()
        for ((item, chance) in MiningConfig.TREASURE_CHANCES) {
            if (roll < chance) return if (MineBiome.allows(biome, item)) item else biome.stones.random(random)
            roll -= chance
        }
        if (roll < MiningConfig.GEM_CHANCE) return biome.gems.random(random)
        roll -= MiningConfig.GEM_CHANCE
        return if (roll < MiningConfig.FOSSIL_CHANCE && !hasFossil && fossils.isNotEmpty()) {
            fossils.random(random)
        } else {
            biome.stones.random(random)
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
