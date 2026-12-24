package dev.equalparts.glyph_catch.gameplay.spawner

import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Eggs
import dev.equalparts.glyph_catch.data.FOSSILS
import dev.equalparts.glyph_catch.data.Incenses
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.Mining
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.Type
import dev.equalparts.glyph_catch.gameplay.Nightmare
import dev.equalparts.glyph_catch.gameplay.spawner.models.SpawnRules
import dev.equalparts.glyph_catch.gameplay.spawner.models.SpawnScaling
import dev.equalparts.glyph_catch.gameplay.spawner.models.increaseBy
import dev.equalparts.glyph_catch.gameplay.spawner.models.percent
import kotlin.time.Duration.Companion.minutes

/** The pool of the Poochyena that chases Professor Birch. */
const val BIRCH_POOL = "Birch"

/** Delibird and Stantler in the cold, outside Christmas; their summary says which winter. */
const val WINTER_POOL = "Winter"
private val WINTER_POOLS = listOf(
    "$WINTER_POOL Delibird" to Pokemon.DELIBIRD,
    "$WINTER_POOL Stantler" to Pokemon.STANTLER
)

/** The pool of the Spiritomb called with the Odd Keystones. */
const val SPIRITOMB_POOL = "Spiritomb"

/**
 * Articuno and Moltres out of season: 0.5 % per Pokémon after 3 h face down (sleep included).
 * About 7 of those in a night: some 3–4 % a night, so a few weeks; in season it's days.
 */
const val OFF_SEASON_BIRD_CHANCE = 0.5f
const val OFF_SEASON_BIRD_MINUTES = 3 * 60

/** The pools a Max Repel keeps away while it lasts: only rare Pokémon (and legendaries) get through. */
val MAX_REPEL_POOLS = setOf("Common", "Uncommon", "$WINTER_POOL Delibird", "$WINTER_POOL Stantler")

/**
 * Pools that open on a date or a situation (seasons, storms, charging, full moon): what they bring counts
 * as an event in the PC. Eggs, gifts, rods and Honey are conditional too, but not events.
 */
val EVENT_POOLS = setOf(
    "Halloween",
    "Halloween (Johto-Unova)",
    "Christmas",
    "Valentine's Day",
    "Pokémon Day",
    "New Year",
    "San Juan",
    "Thunderstorm",
    "Thunderstorm (Johto-Unova)",
    "Charging",
    "Charging Joltik",
    "Full moon"
) + WINTER_POOLS.map { it.first }

/** Specials and event pools. Read from the pool name so catches saved before 4.1.0 count too. */
val CaughtPokemon.isEventCatch: Boolean
    get() = isSpecialSpawn || isConditionalSpawn || spawnPoolName in EVENT_POOLS

/** The pool each rod (or the Honey) fishes from. */
val LURE_POOLS = mapOf(
    Item.OLD_ROD to "Old Rod",
    Item.GOOD_ROD to "Good Rod",
    Item.SUPER_ROD to "Super Rod",
    Item.HONEY to "Honey"
)

/** What a lure can hook, most common first, for the Home banner. Special spawns stay a surprise. */
fun lurePoolSpecies(context: GameplayContext, item: Item): List<PokemonSpecies> =
    createSpawnRules(context).pools.firstOrNull { it.name == LURE_POOLS[item] }
        ?.inhabitants?.sortedByDescending { it.baseWeight }?.map { it.pokemon }.orEmpty()

/**
 * This defines the spawn rules for the game using a custom DSL.
 */
fun createSpawnRules(context: GameplayContext): SpawnRules {
    val dsl = PokemonSpawnDsl(context)

    val time = context.time
    val weather = context.weather
    val season = context.season
    val events = context.events
    val phone = context.phone
    val trainer = context.trainer
    val sleep = context.sleep
    val scaling = SpawnScaling(context)

    return dsl.pools {
        // Global modifiers
        // ================
        //
        // These affect all spawn pools, boosting certain types and suppressing
        // others based on weather conditions and time of day.

        modifiers {
            during(weather::rain) {
                boost(Type.WATER) by 5.0f
                boost(Type.GRASS) by 3.0f
            }

            during(weather::thunderstorm) {
                boost(Type.ELECTRIC) by 5.0f
                boost(Type.STEEL) by 3.0f
            }

            during(weather::snow) {
                boost(Type.ICE) by 5.0f
                suppress(Type.GRASS) by 0.5f
                suppress(Type.FIRE) by 0.5f
            }

            during(time::night) {
                suppress(Type.NORMAL) by 0.5f
            }

            // A typed incense draws its type, like the rain does with Water
            Incenses.TYPES.forEach { type ->
                during({ trainer.burningIncense?.let(Incenses::typeOf) == type }) {
                    boost(type) by Incenses.TYPE_BOOST
                }
            }
        }

        // Starter events
        // ==============
        //
        // The player can catch one of the three starter Pokémon shortly after
        // starting the game. The other two starters will be available from
        // the rare spawn pool. Until then, nothing else appears, except for a
        // 1% chance of a pseudo-legendary's first stage.

        val starters = listOf(
            Pokemon.BULBASAUR,
            Pokemon.CHARMANDER,
            Pokemon.SQUIRTLE
        )

        starters.forEach {
            special(it) {
                exclusive()
                activate(33.percent) given { trainer.hasNotFoundAny(starters) }
            }
        }

        pool("Starter Pseudo") {
            exclusive()
            activate(1.percent) given { trainer.hasNotFoundAny(starters) }
            Pokemon.DRATINI at 1.0f
            Pokemon.LARVITAR at 1.0f
            Pokemon.BAGON at 1.0f
            Pokemon.BELDUM at 1.0f
            Pokemon.GIBLE at 1.0f
            Pokemon.DEINO at 1.0f
        }

        // Common Pokémon
        // ==============
        //
        // As long as the player keeps their phone screen off, this percentage will
        // slowly be reallocated to other groups.

        pool("Common", 86.8.percent) {
            Pokemon.CATERPIE at 2.0f
            Pokemon.WEEDLE at 2.0f
            Pokemon.PIDGEY at 2.0f
            Pokemon.RATTATA at 2.0f
            Pokemon.SPEAROW at 1.0f
            Pokemon.EKANS at 1.0f
            Pokemon.SANDSHREW at 1.0f
            Pokemon.NIDORAN_F at 1.0f
            Pokemon.NIDORAN_M at 1.0f
            Pokemon.ODDISH at 1.0f
            Pokemon.PARAS at 1.0f
            Pokemon.DIGLETT at 1.0f
            Pokemon.MEOWTH at 1.0f
            Pokemon.PSYDUCK at 1.0f
            Pokemon.MANKEY at 1.0f
            Pokemon.POLIWAG at 1.0f
            Pokemon.MACHOP at 1.0f
            Pokemon.BELLSPROUT at 1.0f
            Pokemon.GEODUDE at 1.0f
            Pokemon.DODUO at 1.0f
            Pokemon.GRIMER at 1.0f
            Pokemon.KOFFING at 1.0f
            Pokemon.DROWZEE at 1.0f
            Pokemon.KRABBY at 1.0f
            Pokemon.GASTLY at 0.3f during time::night
            Pokemon.VENONAT at 3.0f during time::night
            Pokemon.ZUBAT at 4.0f during time::night

            // Johto - Unova
            Pokemon.SENTRET at 1.0f
            Pokemon.HOOTHOOT at 2.0f during time::night
            Pokemon.LEDYBA at 1.0f
            Pokemon.SPINARAK at 1.0f
            Pokemon.NATU at 1.0f
            Pokemon.MAREEP at 1.0f
            Pokemon.HOPPIP at 1.0f
            Pokemon.SUNKERN at 1.0f
            Pokemon.WOOPER at 1.0f
            Pokemon.UNOWN at 1.0f
            Pokemon.PINECO at 1.0f
            Pokemon.DUNSPARCE at 1.0f
            Pokemon.SNUBBULL at 1.0f
            Pokemon.SHUCKLE at 1.0f
            Pokemon.SLUGMA at 1.0f
            Pokemon.SWINUB at 1.0f
            Pokemon.POOCHYENA at 1.0f
            Pokemon.ZIGZAGOON at 1.0f
            Pokemon.WURMPLE at 1.0f
            Pokemon.LOTAD at 1.0f
            Pokemon.SEEDOT at 1.0f
            Pokemon.TAILLOW at 1.0f
            Pokemon.WINGULL at 1.0f
            Pokemon.RALTS at 1.0f
            Pokemon.SURSKIT at 1.0f
            Pokemon.SHROOMISH at 1.0f
            Pokemon.SLAKOTH at 1.0f
            Pokemon.NINCADA at 1.0f
            Pokemon.WHISMUR at 1.0f
            Pokemon.MAKUHITA at 1.0f
            Pokemon.NOSEPASS at 1.0f
            Pokemon.SKITTY at 1.0f
            Pokemon.ARON at 1.0f
            Pokemon.MEDITITE at 1.0f
            Pokemon.PLUSLE at 1.0f
            Pokemon.MINUN at 1.0f
            Pokemon.VOLBEAT at 1.0f
            Pokemon.ILLUMISE at 1.0f
            Pokemon.GULPIN at 1.0f
            Pokemon.NUMEL at 1.0f
            Pokemon.SPOINK at 1.0f
            Pokemon.SPINDA at 1.0f
            Pokemon.TRAPINCH at 1.0f
            Pokemon.CACNEA at 1.0f
            Pokemon.SWABLU at 1.0f
            Pokemon.BALTOY at 1.0f
            Pokemon.KECLEON at 1.0f
            Pokemon.SHUPPET at 2.0f during time::night
            Pokemon.DUSKULL at 2.0f during time::night
            Pokemon.TROPIUS at 1.0f
            Pokemon.SNORUNT at 1.0f
            Pokemon.SPHEAL at 1.0f
            Pokemon.STARLY at 1.0f
            Pokemon.BIDOOF at 1.0f
            Pokemon.KRICKETOT at 1.0f
            Pokemon.SHINX at 1.0f
            Pokemon.PACHIRISU at 1.0f
            Pokemon.BUIZEL at 1.0f
            Pokemon.CHERUBI at 1.0f
            Pokemon.SHELLOS at 1.0f
            Pokemon.BUNEARY at 1.0f
            Pokemon.GLAMEOW at 1.0f
            Pokemon.STUNKY at 1.0f
            Pokemon.BRONZOR at 1.0f
            Pokemon.CARNIVINE at 1.0f
            Pokemon.PATRAT at 1.0f
            Pokemon.LILLIPUP at 1.0f
            Pokemon.PURRLOIN at 1.0f
            Pokemon.PANSAGE at 1.0f
            Pokemon.PANSEAR at 1.0f
            Pokemon.PANPOUR at 1.0f
            Pokemon.MUNNA at 1.0f
            Pokemon.PIDOVE at 1.0f
            Pokemon.BLITZLE at 1.0f
            Pokemon.ROGGENROLA at 1.0f
            Pokemon.WOOBAT at 2.0f during time::night
            Pokemon.AUDINO at 1.0f
            Pokemon.TIMBURR at 1.0f
            Pokemon.TYMPOLE at 1.0f
            Pokemon.SEWADDLE at 1.0f
            Pokemon.VENIPEDE at 1.0f
            Pokemon.COTTONEE at 1.0f
            Pokemon.PETILIL at 1.0f
            Pokemon.SANDILE at 1.0f
            Pokemon.MARACTUS at 1.0f
            Pokemon.DWEBBLE at 1.0f
            Pokemon.SCRAGGY at 1.0f
            Pokemon.YAMASK at 1.0f
            Pokemon.TRUBBISH at 1.0f
            Pokemon.MINCCINO at 1.0f
            Pokemon.GOTHITA at 1.0f
            Pokemon.SOLOSIS at 1.0f
            Pokemon.DUCKLETT at 1.0f
            Pokemon.VANILLITE at 1.0f
            Pokemon.DEERLING at 1.0f
            Pokemon.EMOLGA at 1.0f
            Pokemon.KARRABLAST at 1.0f
            Pokemon.FOONGUS at 1.0f
            // Surfing only in the games, so no rod: they come with the wild ones, and the rain draws them
            Pokemon.FRILLISH at 1.0f
            Pokemon.JOLTIK at 1.0f
            Pokemon.FERROSEED at 1.0f
            Pokemon.TYNAMO at 1.0f
            Pokemon.ELGYEM at 1.0f
            Pokemon.LITWICK at 2.0f during time::night
            Pokemon.SHELMET at 1.0f
            Pokemon.MIENFOO at 1.0f
            Pokemon.GOLETT at 1.0f
            Pokemon.RUFFLET at 1.0f
            Pokemon.VULLABY at 1.0f
        }

        // Eggs
        // ====
        //
        // Baby Pokémon only hatch from eggs (see Eggs). This pool never spawns on its own;
        // hatched eggs are added to the queue with it.

        pool(Eggs.POOL_NAME) {
            Eggs.species.forEach { it at 1.0f }
        }

        // Fossils only come back to life at the lab (see Mining): this pool never spawns on its own;
        // revived fossils are added to the queue with it.

        // Birch's Poochyena joins the queue with this pool when he calls with the Hoenn Pokédex
        pool(BIRCH_POOL) {
            Pokemon.POOCHYENA at 1.0f
        }

        // Spiritomb never shows up on its own: it comes when you lay 108 Odd Keystones from the mine
        pool(SPIRITOMB_POOL) {
            Pokemon.SPIRITOMB at 1.0f
        }

        pool(Mining.FOSSIL_POOL) {
            FOSSILS.values.mapNotNull { Pokemon[it] }.forEach { it at 1.0f }
        }

        // Fishing
        // =======
        //
        // Water-bound Pokémon only appear while a fishing rod is in use. Each rod
        // hooks its own set of species, and only one rod can be used at a time.
        // Each species is on the rods it bites in the games (Gen 1-5), even if that's
        // more than one; on a rod that isn't its main one it weighs little, so every
        // rod keeps its own catch. Frillish and Alomomola are surf-only in the games.

        pool(LURE_POOLS.getValue(Item.OLD_ROD)) {
            activate(70.percent) given { trainer.isUsingItem(Item.OLD_ROD) }

            Pokemon.MAGIKARP at 4.0f
            Pokemon.TENTACOOL at 1.5f
            Pokemon.GOLDEEN at 1.5f
            Pokemon.FEEBAS at 0.5f
            Pokemon.REMORAID at 0.5f
            Pokemon.QWILFISH at 0.5f
            Pokemon.RELICANTH at 0.3f
        }

        pool(LURE_POOLS.getValue(Item.GOOD_ROD)) {
            activate(70.percent) given { trainer.isUsingItem(Item.GOOD_ROD) }

            Pokemon.SHELLDER at 1.0f
            Pokemon.HORSEA at 1.0f
            Pokemon.CHINCHOU at 1.0f
            Pokemon.REMORAID at 1.0f
            Pokemon.CORPHISH at 1.0f
            Pokemon.CARVANHA at 1.0f
            Pokemon.BARBOACH at 1.0f
            Pokemon.LUVDISC at 1.0f
            Pokemon.FINNEON at 1.0f
            Pokemon.QWILFISH at 0.7f
            Pokemon.CORSOLA at 0.7f
            Pokemon.MAGIKARP at 0.5f
            Pokemon.TENTACOOL at 0.5f
            Pokemon.GOLDEEN at 0.5f
            Pokemon.STARYU at 0.5f
            Pokemon.WAILMER at 0.5f
            Pokemon.FEEBAS at 0.3f
            Pokemon.RELICANTH at 0.3f
            Pokemon.DRATINI at 0.3f
        }

        pool(LURE_POOLS.getValue(Item.HONEY)) {
            activate(70.percent) given { trainer.isUsingItem(Item.HONEY) }

            Pokemon.COMBEE at 2.0f
            Pokemon.BURMY at 1.0f
            Pokemon.WURMPLE at 1.0f
            Pokemon.CHERUBI at 1.0f
            Pokemon.AIPOM at 1.0f
            Pokemon.TEDDIURSA at 0.7f
            Pokemon.HERACROSS at 0.5f
            // The rare prize of honey trees in Sinnoh
            Pokemon.MUNCHLAX at 0.15f
        }

        pool(LURE_POOLS.getValue(Item.SUPER_ROD)) {
            activate(70.percent) given { trainer.isUsingItem(Item.SUPER_ROD) }

            Pokemon.STARYU at 1.0f
            Pokemon.WAILMER at 1.0f
            Pokemon.CLAMPERL at 1.0f
            Pokemon.BASCULIN at 0.7f
            Pokemon.RELICANTH at 0.3f
            Pokemon.DRATINI at 0.3f
            Pokemon.MAGIKARP at 0.5f
            Pokemon.TENTACOOL at 0.5f
            Pokemon.GOLDEEN at 0.5f
            Pokemon.BARBOACH at 0.5f
            Pokemon.LUVDISC at 0.5f
            Pokemon.FINNEON at 0.5f
            Pokemon.SHELLDER at 0.5f
            Pokemon.HORSEA at 0.5f
            Pokemon.CHINCHOU at 0.5f
            Pokemon.REMORAID at 0.5f
            Pokemon.QWILFISH at 0.5f
            Pokemon.CORSOLA at 0.5f
            Pokemon.CORPHISH at 0.5f
            Pokemon.CARVANHA at 0.5f
            Pokemon.FEEBAS at 0.3f
        }

        // Uncommon & Rare
        // ===============
        //
        // These are rarer spawns with time-based scaling rules. The longer the
        // phone screen stays turned off, the higher the percentage gets.

        pool(
            "Uncommon",
            12.percent increaseBy {
                scaling.timeBoost(
                    gain = 30.percent,
                    over = 60.minutes
                ) + scaling.sleepBonus(5.percent) + (if (trainer.hasRarityBoost) 10.percent else 0f)
            }
        ) {
            Pokemon.PIKACHU at 1.0f
            Pokemon.VULPIX at 1.0f
            Pokemon.JIGGLYPUFF at 1.0f
            Pokemon.PONYTA at 1.0f
            Pokemon.SLOWPOKE at 1.0f
            Pokemon.FARFETCHD at 1.0f
            Pokemon.SEEL at 1.0f
            Pokemon.ONIX at 1.0f
            Pokemon.EXEGGCUTE at 1.0f
            Pokemon.TANGELA at 1.0f
            Pokemon.GROWLITHE at 1.0f
            Pokemon.CUBONE at 1.0f
            Pokemon.LICKITUNG at 1.0f
            Pokemon.RHYHORN at 1.0f
            Pokemon.KANGASKHAN at 1.0f
            Pokemon.CHANSEY at 0.5f
            Pokemon.MR_MIME at 0.5f
            Pokemon.SCYTHER at 0.5f
            Pokemon.JYNX at 0.5f
            Pokemon.ELECTABUZZ at 0.5f
            Pokemon.MAGMAR at 0.5f
            Pokemon.PINSIR at 0.5f
            Pokemon.TAUROS at 1.0f
            Pokemon.EEVEE at 1.0f

            // Johto - Unova
            Pokemon.YANMA at 1.0f
            Pokemon.GIRAFARIG at 1.0f
            Pokemon.GLIGAR at 1.0f
            Pokemon.SNEASEL at 1.0f
            Pokemon.TEDDIURSA at 1.0f
            Pokemon.HOUNDOUR at 1.0f
            Pokemon.PHANPY at 1.0f
            Pokemon.ELECTRIKE at 1.0f
            Pokemon.TORKOAL at 1.0f
            Pokemon.ZANGOOSE at 1.0f
            Pokemon.SEVIPER at 1.0f
            Pokemon.BURMY at 1.0f
            Pokemon.COMBEE at 1.0f
            Pokemon.DRIFLOON at 2.0f during time::night
            Pokemon.HIPPOPOTAS at 1.0f
            Pokemon.SKORUPI at 1.0f
            Pokemon.CROAGUNK at 1.0f
            Pokemon.SNOVER at 1.0f
            Pokemon.DRILBUR at 1.0f
            Pokemon.DARUMAKA at 1.0f
            Pokemon.ZORUA at 2.0f during time::night
            Pokemon.ALOMOMOLA at 1.0f
            Pokemon.KLINK at 1.0f
            Pokemon.AXEW at 1.0f
            Pokemon.CUBCHOO at 1.0f
            Pokemon.STUNFISK at 1.0f
            Pokemon.PAWNIARD at 1.0f
            Pokemon.HEATMOR at 1.0f
            Pokemon.DURANT at 1.0f
        }

        pool(
            "Rare",
            1.percent increaseBy {
                scaling.timeBoost(
                    gain = 4.percent,
                    over = 90.minutes
                ) + scaling.sleepBonus(3.percent) + (if (events.newYear) 3.percent else 0f) +
                    (if (trainer.hasRarityBoost) 3.percent else 0f)
            }
        ) {
            Pokemon.BULBASAUR at 1f
            Pokemon.CHARMANDER at 1f
            Pokemon.SQUIRTLE at 1f

            Pokemon.ABRA at 1.0f
            Pokemon.DITTO at 1.0f

            // Johto - Unova
            Pokemon.AIPOM at 1.0f
            Pokemon.MURKROW at 1.0f during time::night
            Pokemon.MISDREAVUS at 1.0f during time::night
            Pokemon.HERACROSS at 1.0f
            Pokemon.SKARMORY at 0.5f
            Pokemon.SMEARGLE at 1.0f
            Pokemon.MILTANK at 1.0f
            Pokemon.SABLEYE at 1.0f during time::night
            Pokemon.MAWILE at 1.0f
            Pokemon.LUNATONE at 1.0f
            Pokemon.SOLROCK at 1.0f
            Pokemon.CASTFORM at 1.0f
            Pokemon.CHATOT at 0.5f
            Pokemon.THROH at 1.0f
            Pokemon.SAWK at 1.0f
            Pokemon.SIGILYPH at 1.0f
            Pokemon.CRYOGONAL at 0.5f
            Pokemon.DRUDDIGON at 1.0f
            Pokemon.BOUFFALANT at 1.0f
        }

        // Very rare
        // =========
        //
        // Pseudo-legendaries, starters from other regions and a few signature
        // Pokémon. Maxes out after 2 hours of not unlocking the phone.

        pool(
            "Very Rare",
            0.2.percent increaseBy {
                scaling.timeBoost(
                    gain = 1.3.percent,
                    over = 120.minutes
                ) + scaling.sleepBonus(1.percent) + (if (trainer.hasRarityBoost) 0.5.percent else 0f)
            }
        ) {
            Pokemon.DRATINI at 1.0f
            Pokemon.LARVITAR at 1.0f
            Pokemon.BAGON at 1.0f
            Pokemon.BELDUM at 1.0f
            Pokemon.GIBLE at 1.0f
            Pokemon.DEINO at 1.0f
            Pokemon.LARVESTA at 1.0f

            Pokemon.CHIKORITA at 1.0f
            Pokemon.CYNDAQUIL at 1.0f
            Pokemon.TOTODILE at 1.0f
            Pokemon.TREECKO at 1.0f
            Pokemon.TORCHIC at 1.0f
            Pokemon.MUDKIP at 1.0f
            Pokemon.TURTWIG at 1.0f
            Pokemon.CHIMCHAR at 1.0f
            Pokemon.PIPLUP at 1.0f
            Pokemon.SNIVY at 1.0f
            Pokemon.TEPIG at 1.0f
            Pokemon.OSHAWOTT at 1.0f

            Pokemon.LAPRAS at 1.0f
            Pokemon.PORYGON at 1.0f
            Pokemon.ABSOL at 1.0f
            Pokemon.ROTOM at 1.0f
        }

        // Halloween event
        // ===============
        //
        // The Gastly and Zubat lines appear all day during the spooky season,
        // including evolved forms at night.

        pool("Halloween") {
            activate(20.percent) during events::halloween during time::night
            activate(15.percent) during events::halloween

            Pokemon.GASTLY at 1.0f

            Pokemon.HAUNTER at 2.0f during time::night
            Pokemon.GENGAR at 1.0f during time::night
            Pokemon.GOLBAT at 2.0f during time::night
        }

        // Christmas event
        // ===============
        //
        // During the holiday season, Ice-type Pokémon will appear more commonly.
        // Additionally, the Johto Pokémon Stantler and Delibird can each be
        // caught once.

        pool("Christmas") {
            activate(10.percent) during events::christmas

            Pokemon.JYNX at 2.0f
            Pokemon.SEEL at 1.5f
            Pokemon.DEWGONG at 1.0f
            Pokemon.LAPRAS at 0.25f
        }

        special(Pokemon.DELIBIRD) {
            activate(10.percent) during events::christmas given { trainer.hasNotFound(it) }
        }

        special(Pokemon.STANTLER) {
            activate(10.percent) during events::christmas given { trainer.hasNotFound(it) }
        }

        // Outside Christmas they still come in the cold, rarely, so nobody waits a year for the
        // Pokédex: all winter, and three times as often when it snows.
        // One pool each: in a shared one, snow (Ice ×5) and night (Normal ×½) left Stantler with no chance
        WINTER_POOLS.forEach { (name, species) ->
            pool(name) {
                activate(1.percent increaseBy { if (weather.snow) 2f else 0f }) given { season.winter || weather.snow }

                species at 1.0f
            }
        }

        // Valentine's Day
        // ===============
        //
        // Heart-shaped and Fairy-type Pokémon, plus couples like Volbeat and Illumise.

        pool("Valentine's Day") {
            activate(25.percent) during events::valentines

            Pokemon.LUVDISC at 3.0f
            Pokemon.VOLBEAT at 1.0f
            Pokemon.ILLUMISE at 1.0f
            Pokemon.NIDORAN_F at 1.0f
            Pokemon.NIDORAN_M at 1.0f
            Pokemon.CLEFAIRY at 1.0f
            Pokemon.SNUBBULL at 1.0f
            Pokemon.SKITTY at 1.0f
            Pokemon.ALOMOMOLA at 0.5f
        }

        // Pokémon Day
        // ===========
        //
        // On the anniversary of the first games, starters from every region show up.

        pool("Pokémon Day") {
            activate(25.percent) during events::pokemonDay

            Pokemon.PIKACHU at 2.0f
            Pokemon.BULBASAUR at 1.0f
            Pokemon.CHARMANDER at 1.0f
            Pokemon.SQUIRTLE at 1.0f
            Pokemon.CHIKORITA at 1.0f
            Pokemon.CYNDAQUIL at 1.0f
            Pokemon.TOTODILE at 1.0f
            Pokemon.TREECKO at 1.0f
            Pokemon.TORCHIC at 1.0f
            Pokemon.MUDKIP at 1.0f
            Pokemon.TURTWIG at 1.0f
            Pokemon.CHIMCHAR at 1.0f
            Pokemon.PIPLUP at 1.0f
            Pokemon.SNIVY at 1.0f
            Pokemon.TEPIG at 1.0f
            Pokemon.OSHAWOTT at 1.0f
        }

        // New Year
        // ========
        //
        // Fire-types and electric "fireworks" on New Year's Eve and Day. Rare Pokémon are
        // also more common (see the Rare pool).

        pool("New Year") {
            activate(20.percent) during events::newYear

            Pokemon.VULPIX at 1.0f
            Pokemon.GROWLITHE at 1.0f
            Pokemon.PONYTA at 1.0f
            Pokemon.SLUGMA at 1.0f
            Pokemon.NUMEL at 1.0f
            Pokemon.LITWICK at 1.0f
            Pokemon.DARUMAKA at 1.0f
            Pokemon.VOLTORB at 1.0f
            Pokemon.PLUSLE at 1.0f
            Pokemon.MINUN at 1.0f
            Pokemon.EMOLGA at 1.0f
            Pokemon.JOLTIK at 1.0f
        }

        // San Juan
        // ========
        //
        // Midsummer: beach Pokémon during the day, bonfires and the sea at night.

        pool("San Juan") {
            activate(25.percent) during events::sanJuan

            Pokemon.KRABBY at 1.0f during time::day
            Pokemon.STARYU at 1.0f during time::day
            Pokemon.CORPHISH at 1.0f during time::day
            Pokemon.WINGULL at 1.0f during time::day
            Pokemon.SHELLOS at 1.0f during time::day
            Pokemon.PSYDUCK at 1.0f during time::day
            Pokemon.VULPIX at 1.0f during time::night
            Pokemon.GROWLITHE at 1.0f during time::night
            Pokemon.PONYTA at 1.0f during time::night
            Pokemon.TORKOAL at 1.0f during time::night
            Pokemon.CHINCHOU at 1.0f during time::night
            Pokemon.TENTACOOL at 1.0f during time::night
            Pokemon.FRILLISH at 1.0f during time::night
        }

        // Thunderstorm event
        // ==================
        //
        // During thunderstorms, certain Electric-type Pokémon will frequently
        // appear, including evolved forms.

        pool("Thunderstorm") {
            activate(30.percent) during weather::thunderstorm

            Pokemon.PIKACHU at 3.0f
            Pokemon.RAICHU at 1.0f
            Pokemon.MAGNEMITE at 2.0f
            Pokemon.MAGNETON at 1.0f
        }

        // Charging event
        // ==============
        //
        // Electric-type Pokémon gather around a phone that's charging. They
        // don't take over: they get a share of the spawns, like other events.

        pool("Charging") {
            activate(15.percent) given { phone.isCharging }
            Pokemon.PIKACHU at 2.0f
            Pokemon.MAGNEMITE at 2.0f
            Pokemon.MAREEP at 2.0f
            Pokemon.CHINCHOU at 1.0f
            Pokemon.ELECTRIKE at 2.0f
            Pokemon.PLUSLE at 1.0f
            Pokemon.MINUN at 1.0f
            Pokemon.SHINX at 2.0f
            Pokemon.PACHIRISU at 1.0f
            Pokemon.BLITZLE at 2.0f
            Pokemon.EMOLGA at 1.0f
            Pokemon.TYNAMO at 1.0f
            Pokemon.ROTOM at 0.3f
        }

        // Joltik can't make electricity of its own and feeds on the tiniest static
        // charge, so it comes to a charging phone on its own (from the Unova Pokédex on).

        pool("Charging Joltik") {
            activate(5.percent) given { phone.isCharging }
            Pokemon.JOLTIK at 1.0f
        }

        // Low battery event
        // =================
        //
        // When the phone battery runs low, Voltorb come to feed on what's left,
        // more of them the closer it gets to empty. Electrode only by evolving.

        special(Pokemon.VOLTORB) {
            activate(50.percent) given { phone.battery < 10 }
            activate(20.percent) given { phone.battery < 15 }
        }

        // Fighters
        // =======
        //
        // Hitmonchan and Hitmonlee spawn based on training dedication (consecutive days
        // with a training partner).

        special(Pokemon.HITMONCHAN) {
            activate(100.percent) given { trainer.currentPartnerDays >= 3 && trainer.hasNotFound(it) }
        }

        special(Pokemon.HITMONLEE) {
            activate(100.percent) given {
                val daysSinceHitmonchan = trainer.daysSinceLastCaught(Pokemon.HITMONCHAN.id)
                trainer.currentPartnerDays >= 3 &&
                    (daysSinceHitmonchan != null && daysSinceHitmonchan >= 3) &&
                    trainer.hasNotFound(it)
            }
        }

        // Full moon event
        // ===============
        //
        // During the monthly full moon, various Fairy-type Pokémon will be common
        // spawns during both day and night.

        pool("Full moon") {
            activate(30.percent) during events::fullMoon

            Pokemon.CLEFAIRY at 5.0f during time::night
            Pokemon.CLEFABLE at 1.0f during time::night
            Pokemon.JIGGLYPUFF at 2.0f during time::day
            Pokemon.WIGGLYTUFF at 2.0f during time::day
        }

        // Snorlax event
        // =============
        //
        // Snorlax appears after N hours of screen off time. A one-time guaranteed
        // spawn occurs after 8 hours of sleep.

        special(Pokemon.SNORLAX) {
            val threshold = 8 * 60
            activate(100.percent) given { trainer.hasNotFound(it) && phone.minutesOff > threshold }
            activate(1.percent) given { phone.minutesOff > threshold }
        }

        // Legendary bird events
        // =====================
        //
        // The legendary birds are one-time spawns with special conditions:
        //
        // - Zapdos spawns during weather::thunderstorms after the player has caught
        //   a number of other Pokémon already. For areas that get few or no
        //   thunderstorms, there will be a fallback item.
        //
        // - Articuno and Moltres have a tiny chance of appearing during season::winter
        //   and summer respectively, after the phone screen has been off for
        //   at least one hour. Chances increase with screen off time.
        //   Out of season they can still come, rarely and only after a long rest (a night's
        //   sleep counts): starting in autumn used to mean nine months without Moltres.
        //   The first activator that holds wins, so in season the usual odds apply.

        special(Pokemon.ZAPDOS) {
            activate(50.percent) during weather::thunderstorm given {
                trainer.hasNotFound(it) && trainer.progress(it) > 40
            }
        }

        special(Pokemon.ARTICUNO) {
            activate(1.percent increaseBy { scaling.minutes / 60f }) during season::winter given {
                trainer.hasNotFound(it) && scaling.minutes > 30
            }
            activate(OFF_SEASON_BIRD_CHANCE) given {
                phone.minutesOff > OFF_SEASON_BIRD_MINUTES && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.MOLTRES) {
            activate(1.percent increaseBy { scaling.minutes / 60f }) during season::summer given {
                trainer.hasNotFound(it) && scaling.minutes > 30
            }
            activate(OFF_SEASON_BIRD_CHANCE) given {
                phone.minutesOff > OFF_SEASON_BIRD_MINUTES && trainer.hasNotFound(it)
            }
        }

        // Mewtwo event
        // ============
        //
        // Mewtwo appears after the player has trained six Pokémon to level 70 or higher.

        special(Pokemon.MEWTWO) {
            activate(10.percent) given {
                trainer.hasNotFound(it) && trainer.countPokemonAtLevel(70) >= 6
            }
        }

        // Mew event
        // =========
        //
        // Mew is a one-time spawn once the Pokédex reaches 300 entries.

        special(Pokemon.MEW) {
            activate(10.percent) given { trainer.hasNotFound(it) && trainer.progress(it) >= 300 }
        }

        // Shedinja
        // ========
        //
        // An empty shell is left behind after Nincada evolves into Ninjask.

        special(Pokemon.SHEDINJA) {
            activate(20.percent) given { trainer.hasNotFound(it) && trainer.hasRegistered(Pokemon.NINJASK) }
        }

        // Extra spooky & stormy spawns
        // ============================

        pool("Halloween (Johto-Unova)") {
            activate(10.percent) during events::halloween

            Pokemon.MISDREAVUS at 1.0f
            Pokemon.SHUPPET at 1.0f
            Pokemon.DUSKULL at 1.0f
            Pokemon.DRIFLOON at 1.0f
            Pokemon.LITWICK at 1.0f
        }

        pool("Thunderstorm (Johto-Unova)") {
            activate(15.percent) during weather::thunderstorm

            Pokemon.MAREEP at 2.0f
            Pokemon.ELECTRIKE at 2.0f
            Pokemon.SHINX at 2.0f
            Pokemon.BLITZLE at 2.0f
            Pokemon.JOLTIK at 1.0f
            Pokemon.ROTOM at 0.3f
        }

        // Johto legendaries
        // =================

        special(Pokemon.RAIKOU) {
            activate(30.percent) during weather::thunderstorm given {
                trainer.progress(it) >= 100 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.ENTEI) {
            activate(5.percent) during weather::clear during time::day given {
                trainer.progress(it) >= 120 && phone.minutesOff > 60 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.SUICUNE) {
            activate(10.percent) during weather::rain given {
                trainer.progress(it) >= 120 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.LUGIA) {
            activate(20.percent) during weather::rain during time::night given {
                trainer.progress(it) >= 180 && phone.minutesOff > 120 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.HO_OH) {
            activate(30.percent) during weather::clear during time::day given {
                trainer.hasNotFound(it) &&
                    trainer.hasRegistered(Pokemon.RAIKOU) &&
                    trainer.hasRegistered(Pokemon.ENTEI) &&
                    trainer.hasRegistered(Pokemon.SUICUNE)
            }
        }

        special(Pokemon.CELEBI) {
            activate(10.percent) during season::spring given {
                trainer.progress(it) >= 240 && trainer.hasNotFound(it)
            }
            activate(2.percent) given { trainer.progress(it) >= 250 && trainer.hasNotFound(it) }
        }

        // Hoenn legendaries
        // =================

        special(Pokemon.REGIROCK) {
            activate(5.percent) during weather::clear given {
                trainer.progress(it) >= 200 && phone.minutesOff > 60 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.REGICE) {
            activate(10.percent) during weather::snow given {
                trainer.progress(it) >= 200 && trainer.hasNotFound(it)
            }
            activate(2.percent) during season::winter given {
                trainer.progress(it) >= 200 && phone.minutesOff > 60 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.REGISTEEL) {
            activate(5.percent) during weather::cloudy given {
                trainer.progress(it) >= 200 && phone.minutesOff > 60 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.LATIAS) {
            activate(10.percent) during time::day given {
                trainer.progress(it) >= 220 && trainer.currentPartnerDays >= 5 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.LATIOS) {
            activate(10.percent) during time::night given {
                trainer.progress(it) >= 220 && trainer.currentPartnerDays >= 5 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.KYOGRE) {
            activate(20.percent) during weather::rain given {
                trainer.progress(it) >= 300 && phone.minutesOff > 90 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.GROUDON) {
            activate(20.percent) during weather::clear during time::day given {
                trainer.progress(it) >= 300 && phone.minutesOff > 90 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.RAYQUAZA) {
            activate(20.percent) given {
                trainer.hasNotFound(it) &&
                    trainer.hasRegistered(Pokemon.KYOGRE) &&
                    trainer.hasRegistered(Pokemon.GROUDON)
            }
        }

        special(Pokemon.JIRACHI) {
            activate(10.percent) during weather::clear during time::night given {
                trainer.progress(it) >= 250 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.DEOXYS) {
            activate(5.percent) during weather::clear during time::night given {
                trainer.progress(it) >= 380 && trainer.hasNotFound(it)
            }
        }

        // Sinnoh legendaries
        // ==================

        special(Pokemon.UXIE) {
            activate(20.percent) given {
                trainer.progress(it) >= 250 && trainer.countPokemonAtLevel(50) >= 3 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.MESPRIT) {
            activate(20.percent) during events::fullMoon given {
                trainer.progress(it) >= 250 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.AZELF) {
            activate(20.percent) given {
                trainer.progress(it) >= 250 && trainer.currentPartnerDays >= 7 && trainer.hasNotFound(it)
            }
        }

        val lakeTrio = listOf(Pokemon.UXIE, Pokemon.MESPRIT, Pokemon.AZELF)

        special(Pokemon.DIALGA) {
            activate(20.percent) during time::day given {
                phone.minutesOff > 120 && trainer.hasNotFound(it) && lakeTrio.none { trainer.hasNotFound(it) }
            }
        }

        special(Pokemon.PALKIA) {
            activate(20.percent) during time::night given {
                phone.minutesOff > 120 && trainer.hasNotFound(it) && lakeTrio.none { trainer.hasNotFound(it) }
            }
        }

        special(Pokemon.GIRATINA) {
            activate(30.percent) during events::halloween during time::night given {
                trainer.hasNotFound(it) &&
                    trainer.hasRegistered(Pokemon.DIALGA) &&
                    trainer.hasRegistered(Pokemon.PALKIA)
            }
            activate(3.percent) during time::night given {
                trainer.progress(it) >= 420 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.HEATRAN) {
            activate(10.percent) during season::summer during weather::clear given {
                trainer.progress(it) >= 350 && trainer.hasNotFound(it)
            }
            activate(1.percent) during weather::clear given {
                trainer.progress(it) >= 400 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.REGIGIGAS) {
            activate(20.percent) given {
                trainer.hasNotFound(it) &&
                    listOf(Pokemon.REGIROCK, Pokemon.REGICE, Pokemon.REGISTEEL).none { trainer.hasNotFound(it) }
            }
        }

        special(Pokemon.CRESSELIA) {
            activate(20.percent) during events::fullMoon during time::night given {
                trainer.progress(it) >= 380 && trainer.hasNotFound(it)
            }
        }

        // Darkrai never shows up on its own: it comes in a nightmare, when you wake up at night (see Nightmare)
        pool(Nightmare.POOL) {
            Pokemon.DARKRAI at 1.0f
        }

        special(Pokemon.MANAPHY) {
            activate(10.percent) given {
                trainer.progress(it) >= 400 && trainer.isUsingItem(Item.SUPER_ROD) && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.PHIONE) {
            activate(5.percent) given { trainer.isUsingItem(Item.SUPER_ROD) && trainer.hasRegistered(Pokemon.MANAPHY) }
        }

        special(Pokemon.SHAYMIN) {
            activate(10.percent) during season::spring during weather::clear given {
                trainer.progress(it) >= 400 && trainer.hasNotFound(it)
            }
            activate(1.percent) during weather::clear during time::day given {
                trainer.progress(it) >= 450 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.ARCEUS) {
            activate(10.percent) given { trainer.progress(it) >= 490 && trainer.hasNotFound(it) }
        }

        // Unova legendaries
        // =================

        special(Pokemon.VICTINI) {
            activate(20.percent) given { trainer.countPokemonAtLevel(100) >= 1 && trainer.hasNotFound(it) }
        }

        special(Pokemon.COBALION) {
            activate(10.percent) during weather::cloudy given {
                trainer.progress(it) >= 450 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.TERRAKION) {
            activate(10.percent) during weather::clear given {
                trainer.progress(it) >= 450 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.VIRIZION) {
            activate(10.percent) during weather::rain given {
                trainer.progress(it) >= 450 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.TORNADUS) {
            activate(10.percent) during weather::cloudy given {
                trainer.progress(it) >= 470 && phone.minutesOff > 120 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.THUNDURUS) {
            activate(30.percent) during weather::thunderstorm given {
                trainer.progress(it) >= 470 && trainer.hasNotFound(it)
            }
            activate(1.percent) during weather::rain given {
                trainer.progress(it) >= 520 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.LANDORUS) {
            activate(20.percent) given {
                trainer.hasNotFound(it) &&
                    trainer.hasRegistered(Pokemon.TORNADUS) &&
                    trainer.hasRegistered(Pokemon.THUNDURUS)
            }
        }

        special(Pokemon.RESHIRAM) {
            activate(10.percent) during time::day given {
                trainer.progress(it) >= 500 && trainer.countPokemonAtLevel(70) >= 3 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.ZEKROM) {
            activate(10.percent) during time::night given {
                trainer.progress(it) >= 500 && trainer.countPokemonAtLevel(70) >= 3 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.KYUREM) {
            activate(30.percent) during weather::snow given {
                trainer.hasNotFound(it) &&
                    trainer.hasRegistered(Pokemon.RESHIRAM) &&
                    trainer.hasRegistered(Pokemon.ZEKROM)
            }
            activate(5.percent) during season::winter given {
                trainer.hasNotFound(it) &&
                    trainer.hasRegistered(Pokemon.RESHIRAM) &&
                    trainer.hasRegistered(Pokemon.ZEKROM)
            }
        }

        special(Pokemon.KELDEO) {
            activate(20.percent) during weather::rain given {
                trainer.hasNotFound(it) &&
                    listOf(Pokemon.COBALION, Pokemon.TERRAKION, Pokemon.VIRIZION).none { trainer.hasNotFound(it) }
            }
        }

        special(Pokemon.MELOETTA) {
            activate(10.percent) during events::fullMoon given {
                trainer.progress(it) >= 550 && trainer.hasNotFound(it)
            }
        }

        special(Pokemon.GENESECT) {
            activate(10.percent) given { trainer.progress(it) >= 600 && trainer.hasNotFound(it) }
        }
    }
}
