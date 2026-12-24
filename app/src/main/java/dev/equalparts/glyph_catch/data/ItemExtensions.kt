package dev.equalparts.glyph_catch.data

import androidx.annotation.StringRes
import dev.equalparts.glyph_catch.R

const val SUPER_ROD_DURATION_MINUTES = 60

val FISHING_RODS = listOf(Item.OLD_ROD, Item.GOOD_ROD, Item.SUPER_ROD)

val Item.isFishingRod: Boolean get() = this in FISHING_RODS

/** Rods and Honey each bring their own Pokémon, so only one of them works at a time. */
val LURES = FISHING_RODS + Item.HONEY

/** The ten evolution stones, found when catching and given for missions. */
val EVOLUTION_STONES = listOf(
    Item.FIRE_STONE,
    Item.WATER_STONE,
    Item.THUNDER_STONE,
    Item.LEAF_STONE,
    Item.MOON_STONE,
    Item.SUN_STONE,
    Item.SHINY_STONE,
    Item.DUSK_STONE,
    Item.DAWN_STONE,
    Item.ICE_STONE
)

/** Timed items used up when switched on, unlike the rods and the Honey. */
val Item.isUsedUp: Boolean get() = isIncense || this == Item.MAX_REPEL

@StringRes
fun Item.nameRes(): Int = when (this) {
    Item.FIRE_STONE -> R.string.item_fire_stone_name
    Item.WATER_STONE -> R.string.item_water_stone_name
    Item.THUNDER_STONE -> R.string.item_thunder_stone_name
    Item.LEAF_STONE -> R.string.item_leaf_stone_name
    Item.MOON_STONE -> R.string.item_moon_stone_name
    Item.SUN_STONE -> R.string.item_sun_stone_name
    Item.SUPER_ROD -> R.string.item_super_rod_name
    Item.RARE_CANDY -> R.string.item_rare_candy_name
    Item.LINKING_CORD -> R.string.item_linking_cord_name
    Item.REPEL -> R.string.item_repel_name
    Item.SUPER_REPEL -> R.string.item_super_repel_name
    Item.HONEY -> R.string.item_honey_name
    Item.INCENSE -> R.string.item_incense_name
    Item.SHINY_STONE -> R.string.item_shiny_stone_name
    Item.DUSK_STONE -> R.string.item_dusk_stone_name
    Item.DAWN_STONE -> R.string.item_dawn_stone_name
    Item.ICE_STONE -> R.string.item_ice_stone_name
    Item.OLD_ROD -> R.string.item_old_rod_name
    Item.GOOD_ROD -> R.string.item_good_rod_name
    Item.POKEDEX_JOHTO -> R.string.item_pokedex_johto_name
    Item.POKEDEX_HOENN -> R.string.item_pokedex_hoenn_name
    Item.POKEDEX_SINNOH -> R.string.item_pokedex_sinnoh_name
    Item.POKEDEX_UNOVA -> R.string.item_pokedex_unova_name
    Item.TOWN_MAP -> R.string.item_town_map_name
    Item.OLD_SEA_MAP -> R.string.item_old_sea_map_name
    Item.TIDAL_BELL -> R.string.item_tidal_bell_name
    Item.CLEAR_BELL -> R.string.item_clear_bell_name
    Item.METEORITE -> R.string.item_meteorite_name
    Item.EON_TICKET -> R.string.item_eon_ticket_name
    Item.BLUE_ORB -> R.string.item_blue_orb_name
    Item.RED_ORB -> R.string.item_red_orb_name
    Item.JADE_ORB -> R.string.item_jade_orb_name
    Item.ADAMANT_ORB -> R.string.item_adamant_orb_name
    Item.LUSTROUS_ORB -> R.string.item_lustrous_orb_name
    Item.GRISEOUS_ORB -> R.string.item_griseous_orb_name
    Item.LUNAR_WING -> R.string.item_lunar_wing_name
    Item.MAGMA_STONE -> R.string.item_magma_stone_name
    Item.MEMBER_CARD -> R.string.item_member_card_name
    Item.OAKS_LETTER -> R.string.item_oaks_letter_name
    Item.AZURE_FLUTE -> R.string.item_azure_flute_name
    Item.LIBERTY_PASS -> R.string.item_liberty_pass_name
    Item.LIGHT_STONE -> R.string.item_light_stone_name
    Item.DARK_STONE -> R.string.item_dark_stone_name
    Item.DNA_SPLICERS -> R.string.item_dna_splicers_name
    Item.REVEAL_GLASS -> R.string.item_reveal_glass_name
    Item.POKEDEX_KANTO -> R.string.item_pokedex_kanto_name
    Item.SHINY_CHARM -> R.string.item_shiny_charm_name
    Item.EXP_SHARE -> R.string.item_exp_share_name
    Item.HELIX_FOSSIL -> R.string.item_helix_fossil_name
    Item.DOME_FOSSIL -> R.string.item_dome_fossil_name
    Item.OLD_AMBER -> R.string.item_old_amber_name
    Item.ROOT_FOSSIL -> R.string.item_root_fossil_name
    Item.CLAW_FOSSIL -> R.string.item_claw_fossil_name
    Item.SKULL_FOSSIL -> R.string.item_skull_fossil_name
    Item.ARMOR_FOSSIL -> R.string.item_armor_fossil_name
    Item.COVER_FOSSIL -> R.string.item_cover_fossil_name
    Item.PLUME_FOSSIL -> R.string.item_plume_fossil_name
    Item.MAX_REVIVE -> R.string.item_max_revive_name
    Item.REVIVE -> R.string.item_revive_name
    Item.LEFTOVERS -> R.string.item_leftovers_name
    Item.ITEMFINDER -> R.string.item_itemfinder_name
    Item.RADIO_CARD -> R.string.item_radio_card_name
    Item.MACH_BIKE -> R.string.item_mach_bike_name
    Item.POKE_RADAR -> R.string.item_poke_radar_name
    Item.OVAL_CHARM -> R.string.item_oval_charm_name
    Item.HEART_SCALE -> R.string.item_heart_scale_name
    Item.SPHERE -> R.string.item_sphere_name
    Item.PRISM_SCALE -> R.string.item_prism_scale_name
    Item.ODD_KEYSTONE -> R.string.item_odd_keystone_name
    Item.SOOTHE_BELL -> R.string.item_soothe_bell_name
    Item.LUCKY_EGG -> R.string.item_lucky_egg_name
    Item.MAX_REPEL -> R.string.item_max_repel_name
    Item.DOUSE_DRIVE -> R.string.item_douse_drive_name
    Item.SHOCK_DRIVE -> R.string.item_shock_drive_name
    Item.BURN_DRIVE -> R.string.item_burn_drive_name
    Item.CHILL_DRIVE -> R.string.item_chill_drive_name
    Item.MICROWAVE -> R.string.item_microwave_name
    Item.WASHING_MACHINE -> R.string.item_washing_machine_name
    Item.FRIDGE -> R.string.item_fridge_name
    Item.ELECTRIC_FAN -> R.string.item_electric_fan_name
    Item.LAWN_MOWER -> R.string.item_lawn_mower_name
    Item.NORMAL_GEM -> R.string.item_normal_gem_name
    Item.FIRE_GEM -> R.string.item_fire_gem_name
    Item.WATER_GEM -> R.string.item_water_gem_name
    Item.GRASS_GEM -> R.string.item_grass_gem_name
    Item.ICE_GEM -> R.string.item_ice_gem_name
    Item.FIGHTING_GEM -> R.string.item_fighting_gem_name
    Item.POISON_GEM -> R.string.item_poison_gem_name
    Item.GROUND_GEM -> R.string.item_ground_gem_name
    Item.FLYING_GEM -> R.string.item_flying_gem_name
    Item.PSYCHIC_GEM -> R.string.item_psychic_gem_name
    Item.BUG_GEM -> R.string.item_bug_gem_name
    Item.ROCK_GEM -> R.string.item_rock_gem_name
    Item.GHOST_GEM -> R.string.item_ghost_gem_name
    Item.DRAGON_GEM -> R.string.item_dragon_gem_name
    Item.DARK_GEM -> R.string.item_dark_gem_name
    Item.STEEL_GEM -> R.string.item_steel_gem_name
    Item.FAIRY_GEM -> R.string.item_fairy_gem_name
    Item.NORMAL_INCENSE -> R.string.item_normal_incense_name
    Item.FIRE_INCENSE -> R.string.item_fire_incense_name
    Item.SEA_INCENSE -> R.string.item_sea_incense_name
    Item.ROSE_INCENSE -> R.string.item_rose_incense_name
    Item.ICE_INCENSE -> R.string.item_ice_incense_name
    Item.FIGHTING_INCENSE -> R.string.item_fighting_incense_name
    Item.POISON_INCENSE -> R.string.item_poison_incense_name
    Item.GROUND_INCENSE -> R.string.item_ground_incense_name
    Item.FLYING_INCENSE -> R.string.item_flying_incense_name
    Item.ODD_INCENSE -> R.string.item_odd_incense_name
    Item.BUG_INCENSE -> R.string.item_bug_incense_name
    Item.ROCK_INCENSE -> R.string.item_rock_incense_name
    Item.GHOST_INCENSE -> R.string.item_ghost_incense_name
    Item.DRAGON_INCENSE -> R.string.item_dragon_incense_name
    Item.DARK_INCENSE -> R.string.item_dark_incense_name
    Item.STEEL_INCENSE -> R.string.item_steel_incense_name
    Item.FAIRY_INCENSE -> R.string.item_fairy_incense_name
}

@StringRes
fun Item.descriptionRes(): Int = when (this) {
    Item.FIRE_STONE -> R.string.item_fire_stone_description
    Item.WATER_STONE -> R.string.item_water_stone_description
    Item.THUNDER_STONE -> R.string.item_thunder_stone_description
    Item.LEAF_STONE -> R.string.item_leaf_stone_description
    Item.MOON_STONE -> R.string.item_moon_stone_description
    Item.SUN_STONE -> R.string.item_sun_stone_description
    Item.SUPER_ROD -> R.string.item_super_rod_description
    Item.RARE_CANDY -> R.string.item_rare_candy_description
    Item.LINKING_CORD -> R.string.item_linking_cord_description
    Item.REPEL -> R.string.item_repel_description
    Item.SUPER_REPEL -> R.string.item_super_repel_description
    Item.HONEY -> R.string.item_honey_description
    Item.INCENSE -> R.string.item_incense_description
    Item.SHINY_STONE -> R.string.item_shiny_stone_description
    Item.DUSK_STONE -> R.string.item_dusk_stone_description
    Item.DAWN_STONE -> R.string.item_dawn_stone_description
    Item.ICE_STONE -> R.string.item_ice_stone_description
    Item.OLD_ROD -> R.string.item_old_rod_description
    Item.GOOD_ROD -> R.string.item_good_rod_description
    Item.POKEDEX_KANTO, Item.POKEDEX_JOHTO, Item.POKEDEX_HOENN,
    Item.POKEDEX_SINNOH, Item.POKEDEX_UNOVA -> R.string.item_pokedex_description
    Item.TOWN_MAP -> R.string.item_town_map_description
    Item.SHINY_CHARM -> R.string.item_shiny_charm_description
    Item.EXP_SHARE -> R.string.item_exp_share_description
    Item.OLD_SEA_MAP,
    Item.TIDAL_BELL,
    Item.CLEAR_BELL,
    Item.METEORITE,
    Item.EON_TICKET,
    Item.BLUE_ORB,
    Item.RED_ORB,
    Item.JADE_ORB,
    Item.ADAMANT_ORB,
    Item.LUSTROUS_ORB,
    Item.GRISEOUS_ORB,
    Item.LUNAR_WING,
    Item.MAGMA_STONE,
    Item.MEMBER_CARD,
    Item.OAKS_LETTER,
    Item.AZURE_FLUTE,
    Item.LIBERTY_PASS,
    Item.LIGHT_STONE,
    Item.DARK_STONE,
    Item.DNA_SPLICERS,
    Item.REVEAL_GLASS -> R.string.item_legendary_description
    Item.HELIX_FOSSIL, Item.DOME_FOSSIL, Item.OLD_AMBER, Item.ROOT_FOSSIL, Item.CLAW_FOSSIL,
    Item.SKULL_FOSSIL, Item.ARMOR_FOSSIL, Item.COVER_FOSSIL, Item.PLUME_FOSSIL -> R.string.item_fossil_description
    Item.MAX_REVIVE -> R.string.item_max_revive_description
    Item.REVIVE -> R.string.item_revive_description
    Item.LEFTOVERS -> R.string.item_leftovers_description
    Item.ITEMFINDER -> R.string.item_itemfinder_description
    Item.RADIO_CARD -> R.string.item_radio_card_description
    Item.MACH_BIKE -> R.string.item_mach_bike_description
    Item.POKE_RADAR -> R.string.item_poke_radar_description
    Item.OVAL_CHARM -> R.string.item_oval_charm_description
    Item.HEART_SCALE -> R.string.item_heart_scale_description
    Item.SPHERE -> R.string.item_sphere_description
    Item.PRISM_SCALE -> R.string.item_prism_scale_description
    Item.ODD_KEYSTONE -> R.string.item_odd_keystone_description
    Item.SOOTHE_BELL -> R.string.item_soothe_bell_description
    Item.LUCKY_EGG -> R.string.item_lucky_egg_description
    Item.MAX_REPEL -> R.string.item_max_repel_description
    Item.DOUSE_DRIVE, Item.SHOCK_DRIVE, Item.BURN_DRIVE, Item.CHILL_DRIVE -> R.string.item_drive_description
    Item.MICROWAVE, Item.WASHING_MACHINE, Item.FRIDGE, Item.ELECTRIC_FAN, Item.LAWN_MOWER ->
        R.string.item_appliance_description
    Item.NORMAL_GEM, Item.FIRE_GEM, Item.WATER_GEM, Item.GRASS_GEM, Item.ICE_GEM, Item.FIGHTING_GEM,
    Item.POISON_GEM, Item.GROUND_GEM, Item.FLYING_GEM, Item.PSYCHIC_GEM, Item.BUG_GEM, Item.ROCK_GEM,
    Item.GHOST_GEM, Item.DRAGON_GEM, Item.DARK_GEM, Item.STEEL_GEM, Item.FAIRY_GEM -> R.string.item_gem_description
    Item.NORMAL_INCENSE, Item.FIRE_INCENSE, Item.SEA_INCENSE, Item.ROSE_INCENSE, Item.ICE_INCENSE,
    Item.FIGHTING_INCENSE, Item.POISON_INCENSE, Item.GROUND_INCENSE, Item.FLYING_INCENSE, Item.ODD_INCENSE,
    Item.BUG_INCENSE, Item.ROCK_INCENSE, Item.GHOST_INCENSE, Item.DRAGON_INCENSE, Item.DARK_INCENSE,
    Item.STEEL_INCENSE, Item.FAIRY_INCENSE -> R.string.item_typed_incense_description
}

/** The fossil each Pokémon is revived from, by the region it belongs to. */
val FOSSILS: Map<Item, Int> = mapOf(
    Item.HELIX_FOSSIL to 138,
    Item.DOME_FOSSIL to 140,
    Item.OLD_AMBER to 142,
    Item.ROOT_FOSSIL to 345,
    Item.CLAW_FOSSIL to 347,
    Item.SKULL_FOSSIL to 408,
    Item.ARMOR_FOSSIL to 410,
    Item.COVER_FOSSIL to 564,
    Item.PLUME_FOSSIL to 566
)

val Item.isFossil: Boolean get() = this in FOSSILS

/** Items a Pokémon can hold, one at a time: given like any item, taken back from its details. */
val HOLDABLE_ITEMS = listOf(Item.LEFTOVERS, Item.SOOTHE_BELL, Item.LUCKY_EGG) + Forms.GENESECT_DRIVES.keys

/** Soothe Bell: friendship grows by half again. Lucky Egg: half again as much experience. */
const val HELD_BONUS_PERCENT = 50

fun withHeldBonus(amount: Int, held: Item?, bonusItem: Item): Int =
    if (held == bonusItem) amount + (amount * HELD_BONUS_PERCENT + 99) / 100 else amount

/** Laid together, this many Odd Keystones call Spiritomb, like the 108 spirits in the Underground. */
const val ODD_KEYSTONES_FOR_SPIRITOMB = 108

val Item.isHoldable: Boolean get() = this in HOLDABLE_ITEMS

/** What each professor gives for completing their regional Pokédex, one item from each generation. */
val REGION_REWARDS: Map<Region, Item> = linkedMapOf(
    Region.KANTO to Item.ITEMFINDER,
    Region.JOHTO to Item.RADIO_CARD,
    Region.HOENN to Item.MACH_BIKE,
    Region.SINNOH to Item.POKE_RADAR,
    Region.UNOVA to Item.OVAL_CHARM
)

fun Item.effectDurationMinutes(): Int? = when {
    this == Item.OLD_ROD ||
        this == Item.GOOD_ROD ||
        this == Item.SUPER_ROD ||
        this == Item.HONEY ||
        isIncense ||
        this == Item.MAX_REPEL -> SUPER_ROD_DURATION_MINUTES
    else -> null
}

/** The Bag's pockets, like in the main games, in the order they're shown. */
enum class BagPocket(@StringRes val label: Int) {
    EVOLUTION(R.string.bag_pocket_evolution),
    ACTIVE(R.string.bag_pocket_encounters),
    FOSSILS(R.string.bag_pocket_fossils),
    HELD(R.string.bag_pocket_held),
    PASSIVE(R.string.bag_pocket_passive)
}

/**
 * Every item in its pocket, in a fixed order that's the same in every language: stones as the
 * games introduced them, rods from worst to best, fossils and legendary items by Pokédex number.
 */
val BAG_ORDER: List<Pair<BagPocket, List<Item>>> = listOf(
    BagPocket.EVOLUTION to EVOLUTION_STONES +
        listOf(Item.LINKING_CORD, Item.PRISM_SCALE, Item.HEART_SCALE, Item.SPHERE, Item.RARE_CANDY) + Incenses.GEMS,
    // Everything that can be switched on and off; the Town Map picks the regions Pokémon come from
    BagPocket.ACTIVE to FISHING_RODS + listOf(Item.HONEY) + Incenses.ALL + listOf(
        Item.REPEL,
        Item.SUPER_REPEL,
        Item.MAX_REPEL,
        Item.TOWN_MAP,
        Item.SHINY_CHARM,
        Item.EXP_SHARE
    ) + REGION_REWARDS.values,
    BagPocket.FOSSILS to listOf(
        Item.HELIX_FOSSIL, Item.DOME_FOSSIL, Item.OLD_AMBER, Item.ROOT_FOSSIL, Item.CLAW_FOSSIL,
        Item.SKULL_FOSSIL, Item.ARMOR_FOSSIL, Item.COVER_FOSSIL, Item.PLUME_FOSSIL, Item.REVIVE, Item.MAX_REVIVE,
        Item.ODD_KEYSTONE
    ),
    BagPocket.HELD to HOLDABLE_ITEMS,
    // Unlock something for good and can't be switched off: the Pokédexes and the legendaries' items
    BagPocket.PASSIVE to listOf(
        Item.POKEDEX_KANTO, Item.POKEDEX_JOHTO, Item.POKEDEX_HOENN, Item.POKEDEX_SINNOH, Item.POKEDEX_UNOVA,
        Item.OLD_SEA_MAP,
        Item.TIDAL_BELL, Item.CLEAR_BELL,
        Item.EON_TICKET, Item.BLUE_ORB, Item.RED_ORB, Item.JADE_ORB, Item.METEORITE,
        Item.ADAMANT_ORB, Item.LUSTROUS_ORB, Item.MAGMA_STONE, Item.GRISEOUS_ORB, Item.LUNAR_WING,
        Item.MEMBER_CARD, Item.OAKS_LETTER, Item.AZURE_FLUTE,
        Item.LIBERTY_PASS, Item.REVEAL_GLASS, Item.LIGHT_STONE, Item.DARK_STONE, Item.DNA_SPLICERS
    ) + Forms.ROTOM_APPLIANCES.keys
)

private val bagIndexes: Map<Item, Int> = BAG_ORDER.flatMap { it.second }.withIndex().associate { it.value to it.index }
private val bagPockets: Map<Item, BagPocket> = BAG_ORDER.flatMap { (pocket, items) ->
    items.map { it to pocket }
}.toMap()

val Item.bagIndex: Int get() = bagIndexes.getValue(this)
val Item.pocket: BagPocket get() = bagPockets.getValue(this)

/** When an effect ends after [count] more uses: they start once what's already burning ([current]) is over. */
fun stackedExpiresAt(current: Long?, now: Long, durationMinutes: Int, count: Int): Long =
    maxOf(now, current ?: now) + count * durationMinutes * 60_000L
