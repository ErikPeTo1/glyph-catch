package dev.equalparts.glyph_catch.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.gameplay.CatchRecorder
import dev.equalparts.glyph_catch.gameplay.PersistentSpawn
import java.time.LocalDate

/**
 * People who show up once to hand over an item. The clerk and the breeder are a man or a woman
 * depending on the save.
 */
enum class Npc(@param:DrawableRes val sprite: Int, @param:StringRes val nameRes: Int) {
    FISHERMAN(R.drawable.npc_fisherman, R.string.npc_fisherman),
    CLERK_M(R.drawable.npc_vendor_m, R.string.npc_clerk_m),
    CLERK_F(R.drawable.npc_vendor_f, R.string.npc_clerk_f),
    BREEDER_M(R.drawable.npc_breeder_m, R.string.npc_breeder_m),
    BREEDER_F(R.drawable.npc_breeder_f, R.string.npc_breeder_f),
    BUG_CATCHER(R.drawable.npc_bug_catcher, R.string.npc_bug_catcher),

    /** On the Pokégear once you know about Eggs: trades them for stones (see [Collector]). */
    COLLECTOR(R.drawable.npc_collector, R.string.npc_collector),

    /** An unknown number: the developer, asking about the anonymous stats. */
    DEVELOPER(R.drawable.npc_unknown, R.string.npc_unknown_number),

    /** On the Pokégear once he calls: sends the rock fragments dug in the mine. */
    MINER(R.drawable.npc_miner, R.string.npc_miner),

    /** On the Pokégear once you find a fossil: revives it. */
    SCIENTIST(R.drawable.npc_scientist, R.string.npc_scientist),

    /** Howard, a Ruin Maniac, on the Pokégear once you dig up a Gem: turns them into typed incenses. */
    RUIN_MANIAC(R.drawable.npc_ruin_maniac, R.string.npc_ruin_maniac)
}

sealed class NpcEvent(val gift: Item?, val giftCount: Int = 1) {
    /** The Fisherman's rods, at 15, 45 and 100 catches. */
    data class Rod(val rod: Item) : NpcEvent(rod)

    /** A clerk gives away the Repel once the Pokédex has 50 entries. */
    data object Repel : NpcEvent(Item.REPEL)

    /** The same clerk comes back with the Super Repel at 150 entries. */
    data object SuperRepel : NpcEvent(Item.SUPER_REPEL)

    /** Late in the game (400 entries), the clerk explains the Max Repel and gives the first two. */
    data object MaxRepel : NpcEvent(Item.MAX_REPEL, giftCount = 2)

    /** A Bug Catcher shares his Honey a few species after the Sinnoh Pokédex. */
    data object Honey : NpcEvent(Item.HONEY)

    /** With the Johto Pokédex, a breeder explains how Eggs work and gives the first one. */
    data object Breeder : NpcEvent(null)

    /** Once you know about Eggs, the Collector introduces himself and leaves his number. */
    data object Collector : NpcEvent(null)

    /** After a few catches, a mysterious call: the developer asks whether to share anonymous stats. */
    data object Developer : NpcEvent(null)

    /** For those playing in Japanese: thanks, and a word that Erik doesn't speak it, so they can report mistakes. */
    data object JapaneseThanks : NpcEvent(null)

    /**
     * After the first few catches, the developer calls with an Eevee: something special early on, and a use for
     * the evolution stones every new player starts with.
     */
    data object EeveeGift : NpcEvent(null)

    /** After some catches, the miner calls with a first rock fragment and sends more as you keep catching. */
    data object Miner : NpcEvent(null)

    /** With the first fossil in the Bag, the scientist who revives them introduces herself. */
    data object Scientist : NpcEvent(null)

    /** Once Genesect is caught, the scientist hands over its four Drives (see [Forms.GENESECT_DRIVES]). */
    data object GenesectDrives : NpcEvent(null)

    /** With the first Gem in the Bag, Howard the Ruin Maniac introduces himself. */
    data object RuinManiac : NpcEvent(null)

    /** With the first Sphere in the Bag, Roark explains what he takes them for (see [MineUpgrade]). */
    data object Spheres : NpcEvent(null)

    /** After the first Rotom, the clerk gives away an appliance a day that the shop can't sell. */
    data class RotomAppliance(val appliance: Item) : NpcEvent(appliance)
}

object NpcEvents {
    val ROD_UNLOCK_COUNTS = listOf(Item.OLD_ROD to 15, Item.GOOD_ROD to 45, Item.SUPER_ROD to 100)
    const val REPEL_UNLOCK_SPECIES_COUNT = 50
    const val SUPER_REPEL_UNLOCK_SPECIES_COUNT = 150
    const val MAX_REPEL_UNLOCK_SPECIES_COUNT = 400

    /** Five species after Sinnoh opens, on Sinnoh's own scale (see [RegionPath.progress]). */
    val HONEY_UNLOCK_SPECIES_COUNT = Region.SINNOH.baseline + 5
    const val DEVELOPER_CALL_CATCHES = 10
    const val EEVEE_GIFT_CATCHES = 5

    /**
     * Encounters the player has earned, in order. [inBag] holds every item with a Bag entry,
     * even used up ones, so nothing is handed over twice.
     */
    fun pending(
        caughtEver: Int,
        pokedexCount: Int,
        inBag: Set<Item>,
        breederMet: Boolean,
        collectorMet: Boolean = true,
        developerCalled: Boolean = true,
        eeveeReceived: Boolean = true,
        minerMet: Boolean = true,
        scientistMet: Boolean = true,
        regionPath: RegionPath? = null,
        japaneseThanks: Boolean = false,
        genesectCaught: Boolean = false,
        rotomCaught: Boolean = false,
        applianceToday: Boolean = false,
        ruinManiacMet: Boolean = true,
        spheresExplained: Boolean = true
    ): List<NpcEvent> = buildList {
        if (!eeveeReceived && caughtEver >= EEVEE_GIFT_CATCHES) add(NpcEvent.EeveeGift)
        ROD_UNLOCK_COUNTS.forEach { (rod, count) ->
            if (rod !in inBag && caughtEver >= count) add(NpcEvent.Rod(rod))
        }
        if (Item.REPEL !in inBag && pokedexCount >= REPEL_UNLOCK_SPECIES_COUNT) add(NpcEvent.Repel)
        if (Item.SUPER_REPEL !in inBag && pokedexCount >= SUPER_REPEL_UNLOCK_SPECIES_COUNT) add(NpcEvent.SuperRepel)
        if (Item.MAX_REPEL !in inBag && pokedexCount >= MAX_REPEL_UNLOCK_SPECIES_COUNT) add(NpcEvent.MaxRepel)
        val sinnoh = regionPath?.progress(Region.SINNOH, pokedexCount) ?: pokedexCount
        if (Item.HONEY !in inBag && Item.POKEDEX_SINNOH in inBag && sinnoh >= HONEY_UNLOCK_SPECIES_COUNT) {
            add(NpcEvent.Honey)
        }
        // With the second region, whichever it is (Johto used to always come second)
        if (!breederMet && REGION_POKEDEXES.any { it in inBag }) add(NpcEvent.Breeder)
        if (breederMet && !collectorMet) add(NpcEvent.Collector)
        // Whoever hasn't had the Eevee yet gets asked during that call instead
        if (!developerCalled && eeveeReceived && caughtEver >= DEVELOPER_CALL_CATCHES) add(NpcEvent.Developer)
        // After the Eevee, so the first call a new player gets is still the welcome one
        if (japaneseThanks && eeveeReceived) add(NpcEvent.JapaneseThanks)
        if (!minerMet && caughtEver >= MiningConfig.MINER_CALL_CATCHES) add(NpcEvent.Miner)
        if (!scientistMet && inBag.any { it.isFossil }) add(NpcEvent.Scientist)
        if (scientistMet && genesectCaught && Item.DOUSE_DRIVE !in inBag) add(NpcEvent.GenesectDrives)
        if (!ruinManiacMet && inBag.any { it.isGem }) add(NpcEvent.RuinManiac)
        if (!spheresExplained && Item.SPHERE in inBag) add(NpcEvent.Spheres)
        // Ada does the change, so the appliances wait until you know her
        if (scientistMet && rotomCaught && !applianceToday) {
            Forms.ROTOM_APPLIANCES.keys.firstOrNull { it !in inBag }?.let { add(NpcEvent.RotomAppliance(it)) }
        }
    }

    fun npcFor(event: NpcEvent, preferences: PreferencesManager): Npc = when (event) {
        is NpcEvent.Rod -> Npc.FISHERMAN
        NpcEvent.Repel, NpcEvent.SuperRepel, NpcEvent.MaxRepel, is NpcEvent.RotomAppliance -> if (
            preferences.npcVariantFemale(CLERK)
        ) {
            Npc.CLERK_F
        } else {
            Npc.CLERK_M
        }
        NpcEvent.Breeder -> if (preferences.npcVariantFemale(BREEDER)) Npc.BREEDER_F else Npc.BREEDER_M
        NpcEvent.Honey -> Npc.BUG_CATCHER
        NpcEvent.Collector -> Npc.COLLECTOR
        NpcEvent.Developer, NpcEvent.JapaneseThanks -> Npc.DEVELOPER
        NpcEvent.EeveeGift -> Npc.DEVELOPER
        NpcEvent.Miner, NpcEvent.Spheres -> Npc.MINER
        NpcEvent.Scientist, NpcEvent.GenesectDrives -> Npc.SCIENTIST
        NpcEvent.RuinManiac -> Npc.RUIN_MANIAC
    }

    suspend fun complete(event: NpcEvent, db: PokemonDatabase, preferences: PreferencesManager) {
        event.gift?.let { item ->
            if (db.inventoryDao().getItem(item.ordinal) == null) {
                db.inventoryDao().insertItem(InventoryItem(itemId = item.ordinal, quantity = event.giftCount))
            }
        }
        when (event) {
            is NpcEvent.Rod -> preferences.markSuperRodDiscovered()
            NpcEvent.Repel -> preferences.markRepelDiscovered()
            NpcEvent.SuperRepel, NpcEvent.MaxRepel, NpcEvent.Honey -> Unit
            NpcEvent.Collector -> preferences.collectorMet = true
            NpcEvent.Developer -> preferences.developerCalled = true
            NpcEvent.JapaneseThanks -> preferences.japaneseThanked = true
            NpcEvent.Miner -> {
                preferences.minerMet = true
                preferences.miningFragments += 1
            }
            NpcEvent.Scientist -> preferences.scientistMet = true
            NpcEvent.RuinManiac -> preferences.ruinManiacMet = true
            NpcEvent.Spheres -> preferences.spheresExplained = true
            NpcEvent.GenesectDrives -> Forms.GENESECT_DRIVES.keys.forEach { drive ->
                if (db.inventoryDao().getItem(drive.ordinal) == null) {
                    db.inventoryDao().insertItem(InventoryItem(itemId = drive.ordinal, quantity = 1))
                }
            }
            is NpcEvent.RotomAppliance -> preferences.lastApplianceDay = LocalDate.now().toEpochDay()
            NpcEvent.EeveeGift -> {
                // The same call asks about the stats, so there's no second one
                preferences.developerCalled = true
                giveEevee(db, preferences)
            }
            NpcEvent.Breeder -> {
                preferences.breederMet = true
                if (db.eggDao().countEggs() < Eggs.capacity(db, preferences)) {
                    Eggs.newEgg(allowed = spawnFilter(db, preferences))?.let { db.eggDao().insertEgg(it) }
                }
            }
        }
    }

    /** Recorded like any catch, with the usual shiny odds (four times likelier before the first). */
    private suspend fun giveEevee(db: PokemonDatabase, preferences: PreferencesManager) {
        if (preferences.eeveeGiftReceived) return
        preferences.eeveeGiftReceived = true
        CatchRecorder.record(
            db,
            preferences,
            PersistentSpawn(
                pokemonId = EEVEE,
                poolName = GIFT_POOL,
                isSpecial = false,
                isConditional = false,
                screenOffDurationMinutes = 0,
                isShiny = Revival.rollShiny(db, preferences, EEVEE)
            ),
            canSpawn = spawnFilter(db, preferences)
        )
    }

    private const val EEVEE = 133
    const val GIFT_POOL = "Gift"
    private const val CLERK = "clerk"
    private const val BREEDER = "breeder"
}
