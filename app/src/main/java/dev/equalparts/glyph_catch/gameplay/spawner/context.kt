package dev.equalparts.glyph_catch.gameplay.spawner

import android.app.KeyguardManager
import android.content.Context
import android.content.Context.BATTERY_SERVICE
import android.content.Context.KEYGUARD_SERVICE
import android.content.Context.POWER_SERVICE
import android.os.BatteryManager
import android.os.PowerManager
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.DayTime
import dev.equalparts.glyph_catch.data.Incenses
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.LEGENDARY_SPECIES
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.RegionPath
import dev.equalparts.glyph_catch.data.canSpawnSpecies
import dev.equalparts.glyph_catch.util.EventHelpers
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking

/** How many of the [minutesOff] minutes face down up to [now] fall between [from] and [to]. */
internal fun minutesFaceDownWithin(now: ZonedDateTime, minutesOff: Int, from: ZonedDateTime, to: ZonedDateTime): Int {
    val offSince = now.minusMinutes(minutesOff.toLong())
    return Duration.between(maxOf(offSince, from), minOf(now, to)).toMinutes().toInt().coerceAtLeast(0)
}

/**
 * Provides external data for the spawn rules, such as current time and weather.
 */
@Suppress("unused")
data class GameplayContext(
    val applicationContext: Context,
    val weatherProvider: WeatherProvider,
    var spawnQueue: List<SpawnResult>
) {
    val time = TimeConditions()
    val weather = WeatherConditions()
    val season = SeasonalConditions()
    val events = EventConditions()
    val sleep = SleepState()
    val phone = PhoneState()
    val trainer = TrainerState()

    /**
     * Conditions related to time of day, using real sunrise/sunset when available via [DayTime].
     */
    inner class TimeConditions {
        val night: Boolean
            get() = DayTime.now() == DayTime.NIGHT

        val day: Boolean
            get() = DayTime.now() == DayTime.DAY
    }

    /**
     * Conditions related to current weather.
     */
    inner class WeatherConditions {
        val rain: Boolean
            get() = weatherProvider.getCurrentWeather() == Weather.RAIN

        val thunderstorm: Boolean
            get() = weatherProvider.getCurrentWeather() == Weather.THUNDERSTORM

        val snow: Boolean
            get() = weatherProvider.getCurrentWeather() == Weather.SNOW

        val clear: Boolean
            get() = weatherProvider.getCurrentWeather() == Weather.CLEAR

        val cloudy: Boolean
            get() = weatherProvider.getCurrentWeather() == Weather.CLOUDY
    }

    /**
     * Conditions related to current season.
     */
    inner class SeasonalConditions {
        private val preferences = PreferencesManager(applicationContext)

        /** The season by the calendar, unless one is forced in the hidden settings. */
        private val current: Season get() = Season.current(preferences)

        val winter: Boolean get() = current == Season.WINTER
        val spring: Boolean get() = current == Season.SPRING
        val summer: Boolean get() = current == Season.SUMMER
        val autumn: Boolean get() = current == Season.AUTUMN
    }

    /**
     * Conditions related to special events.
     */
    inner class EventConditions {
        val halloween: Boolean
            get() = EventHelpers.isHalloween()

        val christmas: Boolean
            get() = EventHelpers.isChristmas()

        val fullMoon: Boolean
            get() = EventHelpers.isFullMoon()

        val valentines: Boolean
            get() = EventHelpers.isValentines()

        val pokemonDay: Boolean
            get() = EventHelpers.isPokemonDay()

        val newYear: Boolean
            get() = EventHelpers.isNewYear()

        val sanJuan: Boolean
            get() = EventHelpers.isSanJuan()
    }

    /**
     * Information about the phone itself, like battery level.
     */
    inner class PhoneState {
        var minutesOff: Int = 0
        var battery: Int = 100

        /** `true` while the phone is plugged in and charging. */
        var isCharging: Boolean = false

        /**
         * `true` while the phone is unlocked and in use. Turning on the screen without
         * unlocking (lock screen, notifications) does not count as using the phone.
         */
        var isInteractive: Boolean = false

        /**
         * Set when the phone was unlocked between two ticks, so short unlocks aren't missed.
         */
        @Volatile
        var unlockedSinceLastTick: Boolean = false

        /**
         * `true` when the game should act as if the phone were locked: either it is, or the
         * hidden "play while in use" setting is on.
         */
        var countsAsAway: Boolean = true

        private val preferences = PreferencesManager(applicationContext)

        val minutesOffOutsideBedtime: Int
            get() = sleep.minutesOffOutsideBedtime

        /**
         * Call this periodically to refresh the data.
         */
        fun refresh() {
            val batteryManager = applicationContext.getSystemService(BATTERY_SERVICE) as? BatteryManager

            battery = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            isCharging = batteryManager?.isCharging ?: false

            val interactive = isUnlockedNow() || unlockedSinceLastTick
            unlockedSinceLastTick = false
            isInteractive = interactive
            countsAsAway = !interactive || preferences.playWhileInUse

            if (!countsAsAway) {
                minutesOff = 0
            } else {
                minutesOff++
            }

            val now = ZonedDateTime.now()
            sleep.refresh(now, interactive, minutesOff)
        }

        /**
         * The system can switch the toy off for hours (a bedtime schedule, for one). If the phone
         * is still locked when it's back, the count goes on from [minutesBefore] as if it had
         * stayed face down for [minutesAway] more. Returns whether it did.
         */
        fun resumeAfterSwitchedOff(minutesBefore: Int, minutesAway: Int): Boolean {
            if (isUnlockedNow() && !preferences.playWhileInUse) return false
            minutesOff = minutesBefore + minutesAway
            sleep.resume(ZonedDateTime.now(), minutesOff)
            return true
        }

        private fun isUnlockedNow(): Boolean {
            val powerManager = applicationContext.getSystemService(POWER_SERVICE) as PowerManager
            val keyguardManager = applicationContext.getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
            return powerManager.isInteractive && keyguardManager?.isKeyguardLocked == false
        }
    }

    /**
     * Information about the sleep schedule mechanic.
     */
    inner class SleepState {
        private val prefs = PreferencesManager(applicationContext)
        private val tracker = SleepTracker(
            bedtimeMinutesProvider = { prefs.bedtimeMinutes },
            bonusExpiresAtProvider = { prefs.sleepBonusExpiresAt }
        )

        val isBedtime: Boolean get() = tracker.isBedtime
        val hasSleepBonus: Boolean get() = tracker.hasSleepBonus
        val minutesOffOutsideBedtime: Int get() = tracker.minutesOffOutsideBedtime
        val bedtime: LocalTime get() = tracker.bedtime

        fun refresh(now: ZonedDateTime, isInteractive: Boolean, currentMinutesOff: Int) =
            tracker.refresh(now, isInteractive, currentMinutesOff)

        fun resume(now: ZonedDateTime, minutesOff: Int) = tracker.resume(now, minutesOff)
    }

    /**
     * Information about the player.
     */
    inner class TrainerState {
        private val preferences = PreferencesManager(applicationContext)
        private val dayMillis = 24L * 60 * 60 * 1000

        var pokedexCount: Int = 0
        var currentPartnerDays: Int = 0

        /** Shown on the Glyph Matrix while nobody is waiting, if the player wants. */
        var companion: CaughtPokemon? = null
        var ownedItems: Set<Item> = emptySet()
        var activeRegions: Set<Region> = Region.entries.toSet()
        var regionPath: RegionPath = RegionPath(Item.entries.toSet())
        var catchCounts: Map<Int, Int> = emptyMap()

        /** Whether a shiny is in the Pokédex yet; until then they're likelier. */
        var hasShiny: Boolean = true

        /** Species in the Pokédex and in the PC, for the repels to check during the draw. */
        var registeredIds: Set<Int> = emptySet()
        var ownedIds: Set<Int> = emptySet()

        /** The Incense burning now, plain or typed (the rest wait in line), as of the last [refresh]. */
        var burningIncense: Item? = null

        /**
         * Yields `true` if the given Pokémon species is not in the current spawn queue
         * and has not been caught before. Legendary Pokémon only need to be missing from the
         * PC, so a released one can be met again (one at a time).
         */
        fun hasNotFound(species: PokemonSpecies): Boolean = runBlocking {
            val dao = PokemonDatabase.getInstance(applicationContext).pokemonDao()
            val found = if (species.id in LEGENDARY_SPECIES) {
                dao.isSpeciesOwned(species.id)
            } else {
                dao.hasPokedexEntry(species.id)
            }
            if (found) {
                return@runBlocking false
            }
            // Same lock as the Glyph Toy: Eggs, fossils and calls add to the queue from other threads
            val queue = spawnQueue
            return@runBlocking synchronized(queue) { queue.none { it.pokemon.id == species.id } }
        }

        /**
         * The Pokédex as the species' region sees it: counted from when that region opened, so
         * legendaries keep their pace whatever order the player picked (see [RegionPath.progress]).
         */
        fun progress(species: PokemonSpecies): Int = regionPath.progress(Region.of(species.id), pokedexCount)

        /**
         * Yields `true` if the species is in the Pokédex, even if it was released later.
         */
        fun hasRegistered(species: PokemonSpecies): Boolean = runBlocking {
            PokemonDatabase.getInstance(applicationContext).pokemonDao().hasPokedexEntry(species.id)
        }

        /**
         * Yields `true` if the species' region is active and, for legendaries, the player has
         * the key item it needs.
         */
        fun canSpawn(speciesId: Int): Boolean = canSpawnSpecies(speciesId, ownedItems, activeRegions)

        /**
         * Yields `true` if the given Pokémon species are not in the current spawn queue
         * and have not been caught before.
         */
        fun hasNotFoundAny(species: List<PokemonSpecies>): Boolean = species.all { hasNotFound(it) }

        /**
         * Returns the days elapsed since any given Pokémon species was caught, or `null`
         * if none of the specified species have been caught.
         */
        fun daysSinceLastCaught(vararg speciesIds: Int): Int? = runBlocking {
            if (speciesIds.isEmpty()) return@runBlocking null
            val db = PokemonDatabase.getInstance(applicationContext)
            val lastCaught = db.pokemonDao().getLastCaughtAtForSpecies(speciesIds.toList()) ?: return@runBlocking null
            val now = System.currentTimeMillis()
            ((now - lastCaught) / dayMillis).coerceAtLeast(0).toInt()
        }

        /**
         * Returns the count of Pokémon at or above the specified level.
         */
        fun countPokemonAtLevel(minLevel: Int): Int = runBlocking {
            val db = PokemonDatabase.getInstance(applicationContext)
            db.pokemonDao().countPokemonAtLevel(minLevel)
        }

        /**
         * Yields `true` if the player possesses one or more of the given item.
         */
        fun hasItem(item: Item): Boolean = runBlocking {
            val db = PokemonDatabase.getInstance(applicationContext)
            val inventoryItem = db.inventoryDao().getItem(item.ordinal)
            (inventoryItem?.quantity ?: 0) > 0
        }

        /**
         * Yields `true` while a mission reward makes rarer Pokémon more likely.
         */
        val hasRarityBoost: Boolean
            get() = preferences.isRarityBoostActive

        /**
         * Yields `true` if the effect of the given item is currently active.
         */
        fun isUsingItem(item: Item): Boolean = runBlocking {
            val db = PokemonDatabase.getInstance(applicationContext)
            val activeItem = db.activeItemDao().getActiveItem(item.ordinal)
            activeItem != null
        }

        /**
         * Call this periodically to refresh the data.
         */
        fun refresh() {
            val database = PokemonDatabase.getInstance(applicationContext)
            val dao = database.pokemonDao()
            val now = System.currentTimeMillis()

            runBlocking {
                pokedexCount = dao.getUniqueSpeciesCount()
                ownedItems = database.inventoryDao().getAllItems()
                    .filter { it.quantity > 0 }
                    .mapNotNull { Item.entries.getOrNull(it.itemId) }
                    // A region reward switched off in the Bag works as if it weren't there
                    .filter { preferences.isItemOn(it) }
                    .toSet()
                activeRegions = Region.active(ownedItems, preferences.disabledRegions)
                regionPath = preferences.regionPath(ownedItems)
                EventHelpers.hasShinyCharm = Item.SHINY_CHARM in ownedItems && preferences.shinyCharmEnabled
                if (!preferences.hasCatchCounts) {
                    preferences.seedCatchCounts(dao.countOwnedBySpecies().associate { it.speciesId to it.count })
                }
                catchCounts = preferences.shinyChainCounts
                registeredIds = dao.getPokedexSpeciesIds().toSet()
                ownedIds = dao.countOwnedBySpecies().mapTo(HashSet()) { it.speciesId }
                hasShiny = dao.getShinyPokedexSpeciesIds().isNotEmpty()
                burningIncense = Incenses.burning(database.activeItemDao().getAllActiveItems(now), now)

                val activePartner = dao.getActiveTrainingPartner()
                companion = preferences.companionId?.let { dao.getCaughtPokemon(it) } ?: activePartner
                if (activePartner == null) {
                    currentPartnerDays = 0
                    preferences.clearTrainingPartner()
                } else {
                    if (preferences.activeTrainingPartnerId != activePartner.id) {
                        preferences.markTrainingPartner(activePartner.id, now)
                    } else {
                        val startedAt = preferences.trainingPartnerBeganAt
                        currentPartnerDays = ((now - startedAt) / dayMillis).coerceAtLeast(0).toInt()
                    }
                }
            }
        }
    }
}

/**
 * A service that fetches current weather information.
 */
interface WeatherProvider {
    fun getCurrentWeather(): Weather
    fun watchWeather(): Flow<Weather>

    /** Waits briefly for an initial live fetch to settle, if this provider fetches asynchronously. */
    suspend fun awaitReady() {}

    /** Releases any background work started by this provider. */
    fun close() {}
}

/**
 * Supported weather conditions.
 */
enum class Weather {
    CLEAR, CLOUDY, RAIN, THUNDERSTORM, SNOW
}

enum class Season {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER;

    companion object {
        /** The season by the calendar, unless one is forced in the hidden settings. */
        fun current(preferences: PreferencesManager): Season = preferences.seasonOverride ?: of(
            Calendar.getInstance().get(Calendar.MONTH),
            // The weather location is the only place the game knows; without one, the north
            southern = preferences.weatherLatitude < 0f
        )

        /** Meteorological seasons for a [Calendar] month, the other way round south of the equator. */
        internal fun of(month: Int, southern: Boolean): Season {
            val north = when (month) {
                Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY -> WINTER
                Calendar.MARCH, Calendar.APRIL, Calendar.MAY -> SPRING
                Calendar.JUNE, Calendar.JULY, Calendar.AUGUST -> SUMMER
                else -> AUTUMN
            }
            return if (southern) entries[(north.ordinal + 2) % entries.size] else north
        }
    }
}

/**
 * Pure sleep-schedule state machine backing [GameplayContext.SleepState].
 */
internal class SleepTracker(
    private val bedtimeMinutesProvider: () -> Int,
    private val bonusExpiresAtProvider: () -> Long
) {
    private val sleepDurationMinutes = 8 * 60
    private val sleepGoalMinutes = 360

    private var cachedBedtimeMinutes = bedtimeMinutesProvider()
    private var previousBedtimeStart: ZonedDateTime? = null
    private var sleepGoalMetThisBedtime = false
    private var minutesOffAtSleepStart = 0
    private var baselineMinutesOff = 0
    private var wasBedtime = false

    /** [resume] earned a new bonus, but the saved expiry is still the last one until the service renews it. */
    private var bonusEarnedOnResume = false

    var isBedtime: Boolean = false
        private set

    var hasSleepBonus: Boolean = false
        private set

    var minutesOffOutsideBedtime: Int = 0
        private set

    val bedtime: LocalTime
        get() = LocalTime.of(cachedBedtimeMinutes / 60, cachedBedtimeMinutes % 60)

    /**
     * Call this periodically to refresh the data.
     */
    fun refresh(now: ZonedDateTime, isInteractive: Boolean, currentMinutesOff: Int) {
        val bedtimeMinutes = bedtimeMinutesProvider()
        if (bedtimeMinutes != cachedBedtimeMinutes) {
            cachedBedtimeMinutes = bedtimeMinutes
        }

        val latestBedtimeStart = computeLatestBedtimeStart(now, cachedBedtimeMinutes)
        val isInBedtime = isInBedtime(now, latestBedtimeStart)
        val nowMillis = now.toInstant().toEpochMilli()
        if (isInBedtime || bonusExpiresAtProvider() > nowMillis) bonusEarnedOnResume = false

        if (previousBedtimeStart == null) {
            // Restore an active daytime bonus if the service restarted after waking up
            hasSleepBonus = !isInBedtime && bonusExpiresAtProvider() > nowMillis
            minutesOffAtSleepStart = currentMinutesOff
        } else if (previousBedtimeStart != latestBedtimeStart) { // next sleep cycle
            sleepGoalMetThisBedtime = false
            hasSleepBonus = false
            minutesOffAtSleepStart = currentMinutesOff
        }
        previousBedtimeStart = latestBedtimeStart

        if (!wasBedtime && isInBedtime) { // sleep cycle started
            minutesOffAtSleepStart = currentMinutesOff
        }

        if (isInBedtime) {
            trackSleepGoal(isInteractive, currentMinutesOff)
            baselineMinutesOff = currentMinutesOff
            minutesOffOutsideBedtime = 0
        } else {
            if (wasBedtime) {
                baselineMinutesOff = currentMinutesOff
                minutesOffOutsideBedtime = 0
                if (sleepGoalMetThisBedtime) {
                    hasSleepBonus = true
                }
            } else if (hasSleepBonus && !bonusEarnedOnResume && bonusExpiresAtProvider() in 1L..nowMillis) {
                hasSleepBonus = false
            }
            minutesOffOutsideBedtime = (currentMinutesOff - baselineMinutesOff).coerceAtLeast(0)
        }

        if (isInteractive) {
            baselineMinutesOff = 0
            minutesOffOutsideBedtime = 0
            minutesOffAtSleepStart = 0
        }

        isBedtime = isInBedtime
        wasBedtime = isInBedtime
    }

    /**
     * Works out the sleep missed while the toy was switched off, with the phone face down
     * for the last [minutesOff] minutes, as [refresh] would have tracked it minute by minute.
     */
    fun resume(now: ZonedDateTime, minutesOff: Int) {
        cachedBedtimeMinutes = bedtimeMinutesProvider()
        val start = computeLatestBedtimeStart(now, cachedBedtimeMinutes)
        val end = start.plusMinutes(sleepDurationMinutes.toLong())
        val inBedtime = isInBedtime(now, start)
        val slept = minutesFaceDownWithin(now, minutesOff, start, end)
        val nowMillis = now.toInstant().toEpochMilli()

        previousBedtimeStart = start
        minutesOffAtSleepStart = minutesOff - slept
        sleepGoalMetThisBedtime = slept >= sleepGoalMinutes
        bonusEarnedOnResume = !inBedtime && sleepGoalMetThisBedtime
        hasSleepBonus = when {
            inBedtime -> false
            sleepGoalMetThisBedtime -> true
            else -> bonusExpiresAtProvider() > nowMillis
        }
        // Face-down minutes since waking up, as refresh counts them
        minutesOffOutsideBedtime = if (inBedtime) 0 else minutesFaceDownWithin(now, minutesOff, end, now)
        baselineMinutesOff = minutesOff - minutesOffOutsideBedtime
        isBedtime = inBedtime
        wasBedtime = inBedtime
    }

    private fun computeLatestBedtimeStart(now: ZonedDateTime, bedtimeMinutes: Int): ZonedDateTime {
        val bedtimeClock = LocalTime.of(bedtimeMinutes / 60, bedtimeMinutes % 60)
        val candidate = now
            .withHour(bedtimeClock.hour)
            .withMinute(bedtimeClock.minute)
            .withSecond(0)
            .withNano(0)

        return if (candidate.isAfter(now)) {
            candidate.minusDays(1)
        } else {
            candidate
        }
    }

    private fun isInBedtime(now: ZonedDateTime, windowStart: ZonedDateTime): Boolean {
        val windowEnd = windowStart.plusMinutes(sleepDurationMinutes.toLong())
        return !now.isBefore(windowStart) && now.isBefore(windowEnd)
    }

    private fun trackSleepGoal(isInteractive: Boolean, currentMinutesOff: Int) {
        if (isInteractive) {
            minutesOffAtSleepStart = 0
            return
        }
        // A drop means the phone was unlocked between ticks, so count sleep from the new lock
        if (currentMinutesOff < minutesOffAtSleepStart) {
            minutesOffAtSleepStart = 0
        }
        val minutesSlept = currentMinutesOff - minutesOffAtSleepStart
        if (minutesSlept >= sleepGoalMinutes) {
            sleepGoalMetThisBedtime = true
        }
    }
}
