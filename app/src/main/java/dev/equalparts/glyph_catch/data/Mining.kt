package dev.equalparts.glyph_catch.data

import androidx.room.withTransaction
import dev.equalparts.glyph_catch.gameplay.spawner.Season
import dev.equalparts.glyph_catch.util.EventHelpers
import kotlin.math.exp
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

    /** The wall gives way once the cracks reach this; a sturdy wall (a setting) takes half as many again. */
    const val MAX_CRACKS = 50
    const val STURDY_MAX_CRACKS = 75

    fun maxCracks(sturdy: Boolean): Int = if (sturdy) STURDY_MAX_CRACKS else MAX_CRACKS
    const val PICK_CRACKS = 1
    const val HAMMER_CRACKS = 2

    /** The miner calls once you've caught this many, then sends a fragment every so many catches. */
    const val MINER_CALL_CATCHES = 25
    const val CATCHES_PER_FRAGMENT = 10

    /** Fragments you can hold, counting the one being dug. */
    const val MAX_FRAGMENTS = 3

    /** Halloween week (25–31 Oct): Roark keeps this many more for you. */
    const val HALLOWEEN_EXTRA_FRAGMENTS = 2

    const val REVIVE_MILLIS = 60 * 60 * 1000L

    /** A Max Revive finishes revival right away; a Revive takes half an hour off. */
    const val MAX_REVIVE_MILLIS = 0L
    const val REVIVE_CUT_MILLIS = 30 * 60 * 1000L

    /**
     * Chance for universal treasures on the wall; each biome adds its own exclusive drops on top, and
     * what's left goes to that biome's evolution stones. At most one fossil per wall (without one, that
     * chance goes to a stone too). Held items stay a rare treat.
     */
    const val FOSSIL_CHANCE = 0.25
    val TREASURE_CHANCES: List<Pair<Item, Double>> = listOf(
        Item.REVIVE to 0.08,
        Item.INCENSE to 0.08,
        Item.HEART_SCALE to 0.15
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

    /**
     * Spheres pay for Roark's upgrades. They come on top of the wall's own treasures, never instead of
     * one, at about four and a half per wall: some 140 walls for every upgrade.
     */
    const val SPHERE_CHANCE = 0.9
    const val MIN_SPHERES = 3
    const val MAX_SPHERES = 7

    /** Destinations to pick from before any upgrade. */
    const val DESTINATIONS = 2

    /** Spheres to be offered other destinations: about three walls' worth. */
    const val REROLL_PRICE = 15

    /** The biome each season favors; the rest share what's left evenly. */
    val SEASON_BIOMES: Map<Season, MineBiome> = mapOf(
        Season.SPRING to MineBiome.MOSS,
        Season.SUMMER to MineBiome.VOLCANIC,
        Season.AUTUMN to MineBiome.CRYPT,
        Season.WINTER to MineBiome.CRYSTAL
    )

    fun biomeWeights(season: Season): Map<MineBiome, Double> = MineBiome.entries.associateWith {
        when (it) {
            SEASON_BIOMES[season] -> 0.32
            MineBiome.METAL -> 0.05
            MineBiome.DISTORTION -> 0.03
            else -> 0.10
        }
    }
}

/**
 * Where an expedition goes: each regular biome owns its own stones, gems, fossils and signature
 * treasure. The rare ones break the rule: [METAL] is a vault with boosted treasures, and in
 * [DISTORTION] anything can turn up.
 */
enum class MineBiome(
    val stones: List<Item>,
    val gems: List<Item>,
    val fossils: List<Item>,
    val exclusive: List<Pair<Item, Double>> = emptyList(),
    val isRare: Boolean = false,
    /** How many times bigger its veins are. */
    val gemVein: Int = 1,
    val sphereVein: Int = 1
) {
    CAVE(
        stones = listOf(Item.MOON_STONE),
        gems = listOf(Item.NORMAL_GEM, Item.ROCK_GEM, Item.GROUND_GEM, Item.FIGHTING_GEM),
        fossils = listOf(Item.PLUME_FOSSIL),
        exclusive = listOf(Item.LUCKY_EGG to 0.0125)
    ),
    MOSS(
        stones = listOf(Item.LEAF_STONE, Item.SUN_STONE),
        gems = listOf(Item.GRASS_GEM, Item.BUG_GEM, Item.POISON_GEM),
        fossils = listOf(Item.ROOT_FOSSIL),
        exclusive = listOf(Item.SOOTHE_BELL to 0.0125)
    ),
    CRYSTAL(
        stones = listOf(Item.ICE_STONE, Item.SHINY_STONE),
        gems = listOf(Item.ICE_GEM, Item.FAIRY_GEM),
        fossils = listOf(Item.CLAW_FOSSIL),
        exclusive = listOf(Item.PRISM_SCALE to 0.03)
    ),
    VOLCANIC(
        stones = listOf(Item.FIRE_STONE),
        gems = listOf(Item.FIRE_GEM, Item.DRAGON_GEM),
        fossils = listOf(Item.OLD_AMBER),
        exclusive = listOf(Item.MAX_REVIVE to 0.05)
    ),
    SUNKEN(
        stones = listOf(Item.WATER_STONE),
        gems = listOf(Item.WATER_GEM, Item.PSYCHIC_GEM),
        fossils = listOf(Item.HELIX_FOSSIL, Item.DOME_FOSSIL, Item.COVER_FOSSIL),
        // On top of the ones any wall can hold
        exclusive = listOf(Item.HEART_SCALE to 0.15)
    ),
    METAL(
        stones = listOf(Item.THUNDER_STONE, Item.SHINY_STONE),
        gems = listOf(Item.STEEL_GEM, Item.DRAGON_GEM, Item.PSYCHIC_GEM),
        fossils = listOf(Item.ARMOR_FOSSIL),
        exclusive = listOf(
            Item.LUCKY_EGG to 0.025,
            Item.SOOTHE_BELL to 0.025,
            Item.MAX_REVIVE to 0.12
        ),
        isRare = true
    ),
    MAGNETIC(
        stones = listOf(Item.THUNDER_STONE),
        gems = listOf(Item.STEEL_GEM, Item.FLYING_GEM),
        fossils = listOf(Item.ARMOR_FOSSIL),
        sphereVein = 2
    ),
    CRYPT(
        stones = listOf(Item.DUSK_STONE, Item.DAWN_STONE),
        gems = listOf(Item.GHOST_GEM, Item.DARK_GEM),
        fossils = listOf(Item.SKULL_FOSSIL),
        exclusive = listOf(Item.ODD_KEYSTONE to 0.25, Item.LEFTOVERS to 0.01)
    ),
    DISTORTION(
        stones = EVOLUTION_STONES,
        gems = Incenses.GEMS,
        fossils = FOSSILS.keys.toList(),
        isRare = true,
        gemVein = 3
    );

    val exclusiveItems: Set<Item> get() = exclusive.map { it.first }.toSet()

    /** What this biome is known for, in the order Roark's notebook lists it. */
    val loot: List<Item>
        get() = stones + gems + fossils + exclusiveItems + listOfNotNull(Item.SPHERE.takeIf { sphereVein > 1 })

    companion object {
        /** The standard biomes that partition every stone, gem and fossil. */
        val REGULAR: List<MineBiome> = entries.filterNot { it.isRare }

        fun roll(season: Season, random: Random, exclude: Set<MineBiome> = emptySet()): MineBiome {
            val weights = MiningConfig.biomeWeights(season).filterKeys { it !in exclude }
            var roll = random.nextDouble() * weights.values.sum()
            for ((biome, weight) in weights) {
                if (roll < weight) return biome
                roll -= weight
            }
            return weights.keys.last()
        }

        /**
         * [count] distinct destinations for an expedition, weighted by [season], keeping the [current]
         * ones. Those that come with the upgrades are always regular, so the rare biomes stay rare.
         * The first ones are never any of [avoid], so at least that many change.
         */
        fun rollDestinations(
            season: Season,
            random: Random,
            count: Int = MiningConfig.DESTINATIONS,
            current: List<MineBiome> = emptyList(),
            avoid: List<MineBiome> = emptyList()
        ): List<MineBiome> {
            val picked = current.toMutableList()
            while (picked.size < count) {
                val out = if (picked.size >= MiningConfig.DESTINATIONS) entries - REGULAR.toSet() else avoid
                picked += roll(season, random, (picked + out).toSet())
            }
            return picked
        }

        /** Other destinations than the ones offered, for Spheres, or `null` without enough of them. */
        suspend fun reroll(db: PokemonDatabase, preferences: PreferencesManager, count: Int): List<MineBiome>? =
            db.withTransaction {
                val dao = db.inventoryDao()
                val spheres = dao.getItem(Item.SPHERE.ordinal)?.quantity ?: 0
                if (spheres < MiningConfig.REROLL_PRICE) return@withTransaction null
                dao.useItems(Item.SPHERE.ordinal, MiningConfig.REROLL_PRICE)
                val season = Season.current(preferences)
                rollDestinations(season, Random, count, avoid = preferences.miningDestinations)
                    .also { preferences.miningDestinations = it }
            }
    }
}

/** What Roark can improve, and what each step costs in Spheres. */
enum class MineUpgrade(val key: String, val base: Int, val prices: List<Int>) {
    /** Destinations to choose from. */
    DESTINATIONS("mine_upgrade_destinations", MiningConfig.DESTINATIONS, listOf(40, 160)),

    /** Expeditions you can save up. */
    STORAGE("mine_upgrade_storage", MiningConfig.MAX_FRAGMENTS, listOf(60, 180)),

    /** Treasures marked on a new wall. */
    DETECTOR("mine_upgrade_detector", 0, listOf(50, 150));

    /** The price of the step after [level], or `null` once there's nothing left to improve. */
    fun priceAfter(level: Int): Int? = prices.getOrNull(level)

    companion object {
        /** Pays for the next step, all or nothing. */
        suspend fun buy(db: PokemonDatabase, preferences: PreferencesManager, upgrade: MineUpgrade): Boolean =
            db.withTransaction {
                val level = preferences.mineUpgradeLevel(upgrade)
                val price = upgrade.priceAfter(level) ?: return@withTransaction false
                val dao = db.inventoryDao()
                if ((dao.getItem(Item.SPHERE.ordinal)?.quantity ?: 0) < price) return@withTransaction false
                dao.useItems(Item.SPHERE.ordinal, price)
                preferences.setMineUpgradeLevel(upgrade, level + 1)
                true
            }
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

    /**
     * Fossils for [biome] within [activeRegions]: prefers the biome's native fossils, falling back to
     * any active regional fossil when none of the biome's regions are unlocked yet.
     */
    fun lootPool(activeRegions: Set<Region>, biome: MineBiome): List<Item> {
        val regional = lootPool(activeRegions)
        val native = biome.fossils.filter { it in regional }
        return native.ifEmpty { regional }
    }

    fun newDig(
        activeRegions: Set<Region>,
        random: Random = Random,
        halloween: Boolean = EventHelpers.isHalloween(),
        hadSpiritomb: Boolean = false,
        season: Season = Season.SPRING,
        biome: MineBiome = MineBiome.roll(season, random)
    ): Dig {
        val fossils = lootPool(activeRegions, biome)
        val items = mutableListOf<Buried>()
        val taken = mutableSetOf<Pair<Int, Int>>()
        val wanted = random.nextInt(MiningConfig.MIN_ITEMS, MiningConfig.MAX_ITEMS + 1)

        fun bury(item: Item) {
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
                item.isGem -> random.nextInt(MiningConfig.MIN_GEMS, MiningConfig.MAX_GEMS + 1) * biome.gemVein
                item == Item.SPHERE ->
                    random.nextInt(MiningConfig.MIN_SPHERES, MiningConfig.MAX_SPHERES + 1) * biome.sphereVein
                else -> 1
            }
            val buried = Buried(item, x, y, count, turns)
            val cells = cells(buried)
            if (cells.none { it in taken }) {
                items += buried
                taken += cells
            }
        }
        repeat(wanted * 20) {
            if (items.size < wanted) bury(pick(fossils, items.any { it.item.isFossil }, biome, random))
        }
        if (random.nextDouble() < MiningConfig.SPHERE_CHANCE) {
            repeat(20) { if (items.none { it.item == Item.SPHERE }) bury(Item.SPHERE) }
        }
        return Dig(rockLayers(random), items, biome = biome)
    }

    /** The rock's layers, with the hard and the soft rock gathered in patches you can dig around. */
    private fun rockLayers(random: Random): List<Int> {
        val cells = MiningConfig.WIDTH * MiningConfig.HEIGHT
        val layers = List(cells) { random.nextInt(MiningConfig.MIN_LAYERS, MiningConfig.MAX_LAYERS + 1) }.sorted()
        val lumps = List(ROCK_LUMPS) {
            val x = random.nextDouble(MiningConfig.WIDTH.toDouble())
            val y = random.nextDouble(MiningConfig.HEIGHT.toDouble())
            Triple(x, y, random.nextDouble(-1.0, 1.0))
        }
        val hardness = List(cells) { i ->
            lumps.sumOf { (x, y, weight) ->
                val dx = i % MiningConfig.WIDTH + 0.5 - x
                val dy = i / MiningConfig.WIDTH + 0.5 - y
                weight * exp(-(dx * dx + dy * dy) / ROCK_LUMP_SPREAD)
            } + random.nextDouble(ROCK_JITTER)
        }
        // As much hard and soft rock as ever: only where it goes changes
        val rank = hardness.indices.sortedBy { hardness[it] }.withIndex().associate { (place, i) -> i to place }
        return List(cells) { layers[rank.getValue(it)] }
    }

    private const val ROCK_LUMPS = 24
    private const val ROCK_LUMP_SPREAD = 5.0
    private const val ROCK_JITTER = 0.15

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

    /** Nothing left to dig out. */
    fun isCleared(dig: Dig): Boolean = dig.items.isNotEmpty() && dig.items.all { isUncovered(dig, it) }

    fun isFinished(dig: Dig, maxCracks: Int = MiningConfig.MAX_CRACKS): Boolean =
        dig.cracks >= maxCracks || isCleared(dig)

    /**
     * The spots the detector marks: one still covered cell in the middle of each of the first [count]
     * treasures. Spheres don't count, being on nearly every wall.
     */
    fun detected(dig: Dig, count: Int): List<Pair<Int, Int>> = dig.items
        .filter { it.item != Item.SPHERE }
        .take(count)
        .map { buried -> cells(buried).let { it[it.size / 2] } }
        .filter { (x, y) -> dig.layers[y * MiningConfig.WIDTH + x] > 0 }

    /**
     * A new expedition fits if fewer than the maximum are waiting, counting the one being dug; [extra]
     * is the room Roark has added.
     */
    fun canReceiveFragment(
        waiting: Int,
        digging: Boolean,
        halloween: Boolean = EventHelpers.isHalloween(),
        extra: Int = 0
    ): Boolean {
        val room = MiningConfig.MAX_FRAGMENTS + extra + if (halloween) MiningConfig.HALLOWEEN_EXTRA_FRAGMENTS else 0
        return waiting + (if (digging) 1 else 0) < room
    }

    /**
     * Biome-exclusive drops first, then universal treasures, gems, at most one fossil per wall, and
     * finally that biome's evolution stones.
     */
    internal fun pick(fossils: List<Item>, hasFossil: Boolean, biome: MineBiome, random: Random): Item {
        var roll = random.nextDouble()
        for ((item, chance) in biome.exclusive) {
            if (roll < chance) return item
            roll -= chance
        }
        for ((item, chance) in MiningConfig.TREASURE_CHANCES) {
            if (roll < chance) return item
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
