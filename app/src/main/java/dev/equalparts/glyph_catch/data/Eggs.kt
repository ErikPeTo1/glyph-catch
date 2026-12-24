package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.util.EventHelpers
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Eggs: the only way to get baby Pokémon. They're found when catching, hatch after a few hours
 * of real time, phone in use or not, and appear on the Glyph Matrix like a wild Pokémon.
 */
object Eggs {
    const val MAX_EGGS = 3

    /** With the Oval Charm on: it finds Eggs twice as often, so it needs the room for them. */
    const val MAX_EGGS_OVAL_CHARM = 6
    const val DROP_CHANCE = 0.08

    /** Room in the incubator, given the items in the Bag. */
    fun capacity(owned: Collection<Item>, preferences: PreferencesManager): Int =
        if (Item.OVAL_CHARM in owned && preferences.isItemOn(Item.OVAL_CHARM)) MAX_EGGS_OVAL_CHARM else MAX_EGGS

    suspend fun capacity(db: PokemonDatabase, preferences: PreferencesManager): Int {
        val charm = (db.inventoryDao().getItem(Item.OVAL_CHARM.ordinal)?.quantity ?: 0) > 0
        return capacity(if (charm) listOf(Item.OVAL_CHARM) else emptyList(), preferences)
    }
    const val POOL_NAME = "Egg"

    /**
     * Hours of real time, phone in use or not, that each baby needs to hatch.
     */
    val hatchHours: Map<Int, Int> = mapOf(
        172 to 2, // Pichu
        173 to 2, // Cleffa
        174 to 2, // Igglybuff
        298 to 2, // Azurill
        360 to 2, // Wynaut
        406 to 2, // Budew
        438 to 2, // Bonsly
        175 to 5, // Togepi
        238 to 5, // Smoochum
        239 to 5, // Elekid
        240 to 5, // Magby
        433 to 5, // Chingling
        439 to 5, // Mime Jr.
        458 to 5, // Mantyke
        236 to 10, // Tyrogue
        440 to 10, // Happiny
        // Munchlax (446) is on hold: for now it only comes to Honey
        447 to 10 // Riolu
    )

    val species: List<PokemonSpecies> get() = hatchHours.keys.mapNotNull { Pokemon[it] }

    /**
     * Babies from a later region whose whole line only comes from Eggs, by the Pokémon they
     * evolve into: they also hatch when that one's region is open, or Marill's line would be
     * impossible with Johto on and Hoenn off.
     */
    private val eggOnlyLines: Map<Int, Int> = mapOf(
        298 to 183, // Azurill → Marill
        360 to 202, // Wynaut → Wobbuffet
        438 to 185, // Bonsly → Sudowoodo
        458 to 226, // Mantyke → Mantine
        406 to 315, // Budew → Roselia
        433 to 358 // Chingling → Chimecho
    )

    /** Whether this baby can hatch, with [allowed] telling which Pokémon can appear (open regions). */
    fun canHatch(speciesId: Int, allowed: (Int) -> Boolean): Boolean =
        allowed(speciesId) || eggOnlyLines[speciesId]?.let(allowed) == true

    /**
     * A random egg among the babies that [allowed] accepts (those from open regions), or
     * `null` if there are none.
     */
    fun newEgg(random: Random = Random.Default, allowed: (Int) -> Boolean = { true }): Egg? {
        val speciesId = hatchHours.keys.filter { canHatch(it, allowed) }.randomOrNull(random) ?: return null
        return Egg(
            speciesId = speciesId,
            minutesNeeded = hatchHours.getValue(speciesId) * 60,
            isShiny = rollShiny(random)
        )
    }

    /**
     * Hatched Pokémon are four times as likely to be shiny as wild ones, holiday boosts included.
     */
    fun shinyOdds(): Int = (EventHelpers.shinyOdds() / 4).coerceAtLeast(1)

    private val warming = Mutex()

    /**
     * Eggs are timers: they warm up by the whole minutes since the last time, wherever that was
     * (the Glyph Toy every minute, the app when it opens). Returns the ones that hatch, already
     * out of the incubator.
     */
    suspend fun warmUp(
        db: PokemonDatabase,
        preferences: PreferencesManager,
        now: Long = System.currentTimeMillis()
    ): List<Egg> = warming.withLock {
        val last = preferences.lastEggTickAt
        if (last == 0L || now < last) {
            preferences.lastEggTickAt = now
            return@withLock emptyList()
        }
        val minutes = ((now - last) / MINUTE_MILLIS).toInt()
        if (minutes <= 0) return@withLock emptyList()
        // The seconds left over count towards the next minute
        preferences.lastEggTickAt = last + minutes * MINUTE_MILLIS
        val dao = db.eggDao()
        // The Mach Bike: Eggs hatch twice as fast
        val bike = (db.inventoryDao().getItem(Item.MACH_BIKE.ordinal)?.quantity ?: 0) > 0 &&
            preferences.isItemOn(Item.MACH_BIKE)
        dao.advanceEggs(if (bike) minutes * 2 else minutes)
        dao.getHatched().onEach { dao.deleteEgg(it.id) }
    }

    private const val MINUTE_MILLIS = 60_000L

    /** Whether a new Egg will hatch shiny. */
    fun rollShiny(random: Random = Random.Default): Boolean = random.nextInt(shinyOdds()) == 0
}
