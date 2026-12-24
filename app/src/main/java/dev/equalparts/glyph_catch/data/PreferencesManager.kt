package dev.equalparts.glyph_catch.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.equalparts.glyph_catch.gameplay.HiddenCatchUp
import dev.equalparts.glyph_catch.gameplay.PokemonGlyphToyService
import dev.equalparts.glyph_catch.gameplay.spawner.Season
import dev.equalparts.glyph_catch.gameplay.spawner.Weather
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.widget.WidgetBackground
import dev.equalparts.glyph_catch.widget.WidgetUpdater
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Manages app preferences including weather provider settings.
 */
class PreferencesManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    val dailyStats = DailyStats(prefs)

    /**
     * Mission reward: Uncommon, Rare and Very Rare Pokémon are more likely until this moment.
     */
    var rarityBoostUntil: Long
        get() = prefs.getLong(KEY_RARITY_BOOST_UNTIL, 0L)
        set(value) = prefs.edit { putLong(KEY_RARITY_BOOST_UNTIL, value) }

    val isRarityBoostActive: Boolean
        get() = rarityBoostUntil > System.currentTimeMillis()

    var claimedMissions: Set<String>
        get() = prefs.getStringSet(KEY_CLAIMED_MISSIONS, emptySet()).orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_CLAIMED_MISSIONS, value) }

    init {
        synchronized(pendingEvolutionNotificationsLock) {
            val persisted = getPendingEvolutionNotifications()
            if (pendingEvolutionNotificationsState.value != persisted) {
                pendingEvolutionNotificationsState.value = persisted
            }
        }
    }

    /** Live weather from Open-Meteo at the chosen place; random weather when off. */
    var useLiveWeather: Boolean
        get() = prefs.getBoolean(KEY_USE_OPENWEATHER, false)
        set(value) = prefs.edit { putBoolean(KEY_USE_OPENWEATHER, value) }

    var weatherLatitude: Float
        get() = prefs.getFloat(KEY_WEATHER_LAT, 0f)
        set(value) = prefs.edit { putFloat(KEY_WEATHER_LAT, value) }

    var weatherLongitude: Float
        get() = prefs.getFloat(KEY_WEATHER_LON, 0f)
        set(value) = prefs.edit { putFloat(KEY_WEATHER_LON, value) }

    var weatherLocationName: String?
        get() = prefs.getString(KEY_WEATHER_LOCATION_NAME, null)
        set(value) = prefs.edit { putString(KEY_WEATHER_LOCATION_NAME, value) }

    var weatherConnectionStatus: WeatherConnectionStatus
        get() = WeatherConnectionStatus.fromStored(prefs.getString(KEY_WEATHER_CONNECTION_STATUS, null))
        set(value) = prefs.edit { putString(KEY_WEATHER_CONNECTION_STATUS, value.name) }

    var weatherLastUpdateEpochMillis: Long
        get() = prefs.getLong(KEY_WEATHER_LAST_UPDATE_EPOCH, 0L)
        set(value) = prefs.edit { putLong(KEY_WEATHER_LAST_UPDATE_EPOCH, value) }

    /** Sunrise and sunset at the weather location, in minutes of the day; -1 when unknown. */
    var sunriseMinutes: Int
        get() = prefs.getInt(KEY_SUNRISE_MINUTES, -1)
        set(value) = prefs.edit { putInt(KEY_SUNRISE_MINUTES, value) }

    var sunsetMinutes: Int
        get() = prefs.getInt(KEY_SUNSET_MINUTES, -1)
        set(value) = prefs.edit { putInt(KEY_SUNSET_MINUTES, value) }

    /** The OpenWeatherMap key typed in before Open-Meteo: not needed anymore, so not kept. */
    fun forgetOpenWeatherMapKey() {
        if (prefs.contains(KEY_OPENWEATHER_API)) prefs.edit { remove(KEY_OPENWEATHER_API) }
    }

    var bedtimeMinutes: Int
        get() = prefs.getInt(KEY_BEDTIME_MINUTES, DEFAULT_BEDTIME_MINUTES)
        set(value) {
            val normalized = ((value % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
            prefs.edit { putInt(KEY_BEDTIME_MINUTES, normalized) }
        }

    var playerStartDate: Long
        get() = prefs.getLong(KEY_PLAYER_START_DATE, 0L)
        set(value) = prefs.edit { putLong(KEY_PLAYER_START_DATE, value) }

    var debugCaptureEnabled: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_CAPTURE_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_DEBUG_CAPTURE_ENABLED, value) }

    var glyphToyHasTicked: Boolean
        get() = prefs.getBoolean(KEY_GLYPH_TOY_TICKED, false)
        set(value) = prefs.edit { putBoolean(KEY_GLYPH_TOY_TICKED, value) }

    var glyphToyClockEnabled: Boolean
        get() = prefs.getBoolean(KEY_GLYPH_TOY_CLOCK_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_GLYPH_TOY_CLOCK_ENABLED, value) }

    /**
     * What the Glyph Matrix shows while no wild Pokémon is waiting: [IDLE_CLOCK], [IDLE_COMPANION]
     * or [IDLE_NONE]. Saves from before follow the old clock switch.
     */
    var glyphIdleDisplay: String
        get() = prefs.getString(KEY_GLYPH_IDLE_DISPLAY, null) ?: if (glyphToyClockEnabled) IDLE_CLOCK else IDLE_NONE
        set(value) {
            prefs.edit { putString(KEY_GLYPH_IDLE_DISPLAY, value) }
            PokemonGlyphToyService.refreshIdleDisplay()
        }

    /** What the Glyph Matrix showed before picking a companion from its details, to go back to it. */
    var idleBeforeCompanion: String?
        get() = prefs.getString(KEY_IDLE_BEFORE_COMPANION, null)
        set(value) = prefs.edit { putString(KEY_IDLE_BEFORE_COMPANION, value) }

    /** The Pokémon (caught id) shown as companion; without one, the training partner. */
    var companionId: String?
        get() = prefs.getString(KEY_COMPANION_ID, null)
        set(value) {
            prefs.edit { putString(KEY_COMPANION_ID, value) }
            PokemonGlyphToyService.refreshIdleDisplay()
        }

    /** How often Pokémon appear: the way it always was unless changed in Settings > Glyph Toy. */
    var spawnPace: SpawnPace
        get() = SpawnPace.entries.getOrNull(prefs.getInt(KEY_SPAWN_PACE, 0)) ?: SpawnPace.FAST
        set(value) = prefs.edit { putInt(KEY_SPAWN_PACE, value.ordinal) }

    /** The Spiritomb called with the Odd Keystones is waiting to join the Glyph Matrix queue. */
    var spiritombPending: Boolean
        get() = prefs.getBoolean(KEY_SPIRITOMB_PENDING, false)
        set(value) = prefs.edit { putBoolean(KEY_SPIRITOMB_PENDING, value) }

    /** The day (epoch day) of the last night Darkrai came in a nightmare: one chance a night. */
    var nightmareDay: Long
        get() = prefs.getLong(KEY_NIGHTMARE_DAY, 0L)
        set(value) = prefs.edit { putLong(KEY_NIGHTMARE_DAY, value) }

    /** Hidden setting: the next time the screen turns on, Darkrai comes in a nightmare whatever the hour. */
    var nightmareTest: Boolean
        get() = prefs.getBoolean(KEY_NIGHTMARE_TEST, false)
        set(value) = prefs.edit { putBoolean(KEY_NIGHTMARE_TEST, value) }

    /** On the Phone (4a) Pro, throwing with the phone in the hand catches the Pokémon waiting. */
    var throwToCatch: Boolean
        get() = prefs.getBoolean(KEY_THROW_TO_CATCH, false)
        set(value) = prefs.edit { putBoolean(KEY_THROW_TO_CATCH, value) }

    /** Birch's Poochyena is waiting to join the Glyph Matrix queue. */
    var birchPoochyenaPending: Boolean
        get() = prefs.getBoolean(KEY_BIRCH_POOCHYENA, false)
        set(value) = prefs.edit { putBoolean(KEY_BIRCH_POOCHYENA, value) }

    /** Birch's Poochyena has been caught at least once (see [GiftReturns]). */
    var birchPoochyenaCaught: Boolean
        get() = prefs.getBoolean(KEY_BIRCH_POOCHYENA_CAUGHT, false)
        set(value) = prefs.edit { putBoolean(KEY_BIRCH_POOCHYENA_CAUGHT, value) }

    fun giftMissingSince(pool: String): Long = prefs.getLong("gift_missing_since_$pool", 0L)

    fun setGiftMissingSince(pool: String, since: Long) = prefs.edit { putLong("gift_missing_since_$pool", since) }

    fun giftReturned(pool: String): Boolean = prefs.getBoolean("gift_returned_$pool", false)

    fun setGiftReturned(pool: String) = prefs.edit { putBoolean("gift_returned_$pool", true) }

    /** Birch calls back to thank you once his Poochyena is caught. */
    var birchThanksPending: Boolean
        get() = prefs.getBoolean(KEY_BIRCH_THANKS, false)
        set(value) = prefs.edit { putBoolean(KEY_BIRCH_THANKS, value) }

    /** Oak has explained the legendary compass. */
    var compassTipSeen: Boolean
        get() = prefs.getBoolean(KEY_COMPASS_TIP_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_COMPASS_TIP_SEEN, value) }

    /** Oak has explained where the rumors are kept. */
    var rumorTipSeen: Boolean
        get() = prefs.getBoolean(KEY_RUMOR_TIP_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_RUMOR_TIP_SEEN, value) }

    /** Legendaries hide around you and an arrow on the Glyph Matrix points to them. */
    var legendaryCompass: Boolean
        get() = prefs.getBoolean(KEY_LEGENDARY_COMPASS, true)
        set(value) = prefs.edit { putBoolean(KEY_LEGENDARY_COMPASS, value) }

    /** How the compass looks on the Glyph Matrix: arrow, chevrons, radar or dial. */
    var compassStyle: String
        get() = prefs.getString(KEY_COMPASS_STYLE, COMPASS_RADAR) ?: COMPASS_RADAR
        set(value) = prefs.edit { putString(KEY_COMPASS_STYLE, value) }

    /** Whether Erik has called the players who use the app in Japanese (see NpcEvent.JapaneseThanks). */
    var japaneseThanked: Boolean
        get() = prefs.getBoolean(KEY_JAPANESE_THANKED, false)
        set(value) = prefs.edit { putBoolean(KEY_JAPANESE_THANKED, value) }

    /** Whether the developer's call about the anonymous stats has come. */
    var developerCalled: Boolean
        get() = prefs.getBoolean(KEY_DEVELOPER_CALLED, false)
        set(value) = prefs.edit { putBoolean(KEY_DEVELOPER_CALLED, value) }

    /** Anonymous stats, off unless the player turns them on (see [AnonymousStats]). */
    var shareStats: Boolean
        get() = prefs.getBoolean(KEY_SHARE_STATS, false)
        set(value) = prefs.edit { putBoolean(KEY_SHARE_STATS, value) }

    /** When the stats were last sent. */
    var statsSentAt: Long
        get() = prefs.getLong(KEY_STATS_SENT_AT, 0)
        set(value) = prefs.edit { putLong(KEY_STATS_SENT_AT, value) }

    /** How many Pokémon can wait on the Glyph Matrix, up to [MAX_WAITING]. */
    var maxWaiting: Int
        get() = prefs.getInt(KEY_MAX_WAITING, MAX_WAITING).coerceIn(1, MAX_WAITING)
        set(value) = prefs.edit { putInt(KEY_MAX_WAITING, value.coerceIn(1, MAX_WAITING)) }

    /** Keep at most this many of each Pokémon: a new copy over it is let go at once. 0 keeps them all. */
    var autoReleaseAbove: Int
        get() = prefs.getInt(KEY_AUTO_RELEASE_ABOVE, 0).coerceIn(0, MAX_AUTO_RELEASE)
        set(value) = prefs.edit { putInt(KEY_AUTO_RELEASE_ABOVE, value.coerceIn(0, MAX_AUTO_RELEASE)) }

    var glyphToyLowerBrightness: Boolean
        get() = prefs.getBoolean(KEY_GLYPH_TOY_LOWER_BRIGHTNESS, false)
        set(value) = prefs.edit { putBoolean(KEY_GLYPH_TOY_LOWER_BRIGHTNESS, value) }

    var hasDiscoveredSuperRod: Boolean
        get() = prefs.getBoolean(KEY_SUPER_ROD_DISCOVERED, false)
        set(value) = prefs.edit { putBoolean(KEY_SUPER_ROD_DISCOVERED, value) }

    var isSuperRodIndicatorDismissed: Boolean
        get() = prefs.getBoolean(KEY_SUPER_ROD_INDICATOR_DISMISSED, false)
        set(value) = prefs.edit { putBoolean(KEY_SUPER_ROD_INDICATOR_DISMISSED, value) }

    var hasDiscoveredRepel: Boolean
        get() = prefs.getBoolean(KEY_REPEL_DISCOVERED, false)
        set(value) = prefs.edit { putBoolean(KEY_REPEL_DISCOVERED, value) }

    var isRepelIndicatorDismissed: Boolean
        get() = prefs.getBoolean(KEY_REPEL_INDICATOR_DISMISSED, false)
        set(value) = prefs.edit { putBoolean(KEY_REPEL_INDICATOR_DISMISSED, value) }

    var colorSprites: Boolean
        get() = prefs.getBoolean(KEY_COLOR_SPRITES, false)
        set(value) {
            prefs.edit { putBoolean(KEY_COLOR_SPRITES, value) }
            WidgetUpdater.refresh(appContext)
        }

    fun watchColorSprites(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == KEY_COLOR_SPRITES },
        currentValue = { colorSprites }
    )

    /**
     * Without color: the Glyph Matrix dots (true, what black and white always was) or the sprite
     * itself without saturation, like in the Pokémon's details.
     */
    var glyphSprites: Boolean
        get() = prefs.getBoolean(KEY_GLYPH_SPRITES, true)
        set(value) = prefs.edit { putBoolean(KEY_GLYPH_SPRITES, value) }

    fun watchGlyphSprites(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == KEY_GLYPH_SPRITES },
        currentValue = { glyphSprites }
    )

    var releasedCount: Int
        get() = prefs.getInt(KEY_RELEASED_COUNT, 0)
        set(value) = prefs.edit { putInt(KEY_RELEASED_COUNT, value) }

    /** The yearly log behind the Wrapped (see [WrappedLog]). */
    var wrappedLog: String?
        get() = prefs.getString(KEY_WRAPPED_LOG, null)
        set(value) = prefs.edit { putString(KEY_WRAPPED_LOG, value) }

    var hasReceivedStarterStoneGift: Boolean
        get() = prefs.getBoolean(KEY_STARTER_STONE_GIFT, false)
        set(value) = prefs.edit { putBoolean(KEY_STARTER_STONE_GIFT, value) }

    /** The player has chosen between color and Glyph Matrix style sprites. */
    var colorChoiceAsked: Boolean
        get() = prefs.getBoolean(KEY_COLOR_CHOICE_ASKED, false)
        set(value) = prefs.edit { putBoolean(KEY_COLOR_CHOICE_ASKED, value) }

    /**
     * How many times each species has been caught, released ones included (species id to
     * count). Used for the shiny odds bonus.
     */
    val catchCounts: Map<Int, Int>
        get() = prefs.getString(KEY_CATCH_COUNTS, null)
            ?.let { runCatching { json.decodeFromString<Map<Int, Int>>(it) }.getOrNull() }
            .orEmpty()

    /** How many times each species fled, for the stats' top 3. */
    val fleeCounts: Map<Int, Int>
        get() = prefs.getString(KEY_FLEE_COUNTS, null)
            ?.let { runCatching { json.decodeFromString<Map<Int, Int>>(it) }.getOrNull() }
            .orEmpty()

    fun addFlee(speciesId: Int) {
        val counts = fleeCounts.toMutableMap()
        counts[speciesId] = (counts[speciesId] ?: 0) + 1
        prefs.edit { putString(KEY_FLEE_COUNTS, json.encodeToString(counts)) }
    }

    /** The Pokédex size when each region opened (by name), for [RegionPath]. */
    var regionOpenedAt: Map<Region, Int>
        get() = prefs.getString(KEY_REGION_OPENED_AT, null)
            ?.let { runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull() }
            .orEmpty()
            .mapNotNull { (name, count) -> Region.entries.firstOrNull { it.name == name }?.let { it to count } }
            .toMap()
        set(value) = prefs.edit {
            putString(KEY_REGION_OPENED_AT, json.encodeToString(value.mapKeys { it.key.name }))
        }

    /** The region the player told Oak they want next, until its professor calls. */
    var chosenRegion: Region?
        get() = prefs.getString(KEY_CHOSEN_REGION, null)?.let { name -> Region.entries.firstOrNull { it.name == name } }
        set(value) = prefs.edit { putString(KEY_CHOSEN_REGION, value?.name) }

    fun regionPath(owned: Set<Item>): RegionPath = RegionPath(owned, regionOpenedAt)

    fun addCatch(speciesId: Int) {
        val counts = catchCounts.toMutableMap()
        counts[speciesId] = (counts[speciesId] ?: 0) + 1
        prefs.edit { putString(KEY_CATCH_COUNTS, json.encodeToString(counts)) }
        WrappedLog.edit(this) { WrappedLog.withCatch(it, speciesId) }
    }

    /**
     * Catches towards each species' shiny: every catch since the last shiny of it. The total
     * catches stay as they are for achievements.
     */
    val shinyChainCounts: Map<Int, Int>
        get() {
            val starts = shinyChainStarts
            return catchCounts.mapValues { (species, count) -> (count - (starts[species] ?: 0)).coerceAtLeast(0) }
        }

    private val shinyChainStarts: Map<Int, Int>
        get() = prefs.getString(KEY_SHINY_CHAIN_STARTS, null)
            ?.let { runCatching { json.decodeFromString<Map<Int, Int>>(it) }.getOrNull() }
            .orEmpty()

    /** A shiny was caught: its chain starts again from zero. */
    fun resetShinyChain(speciesId: Int) {
        val starts = shinyChainStarts + (speciesId to (catchCounts[speciesId] ?: 0))
        prefs.edit { putString(KEY_SHINY_CHAIN_STARTS, json.encodeToString(starts)) }
    }

    /** One extra step on this species' shiny chain without counting a catch (the Poké Radar). */
    fun extendShinyChain(speciesId: Int) {
        val starts = shinyChainStarts + (speciesId to (shinyChainStarts[speciesId] ?: 0) - 1)
        prefs.edit { putString(KEY_SHINY_CHAIN_STARTS, json.encodeToString(starts)) }
    }

    /** Saves made before catches were counted start from the Pokémon they still own. */
    fun seedCatchCounts(counts: Map<Int, Int>) {
        if (prefs.contains(KEY_CATCH_COUNTS)) return
        prefs.edit { putString(KEY_CATCH_COUNTS, json.encodeToString(counts)) }
    }

    val hasCatchCounts: Boolean get() = prefs.contains(KEY_CATCH_COUNTS)

    /** The PC shows Pokémon in a 3-column grid instead of a list. */
    var caughtGridView: Boolean
        get() = prefs.getBoolean(KEY_CAUGHT_GRID_VIEW, false)
        set(value) = prefs.edit { putBoolean(KEY_CAUGHT_GRID_VIEW, value) }

    /** The Bag shows items in a 3-column grid (the default) instead of a list. */
    var bagGridView: Boolean
        get() = prefs.getBoolean(KEY_BAG_GRID_VIEW, true)
        set(value) = prefs.edit { putBoolean(KEY_BAG_GRID_VIEW, value) }

    /** The mine wall takes twice the cracks before it gives way. */
    var sturdyWall: Boolean
        get() = prefs.getBoolean(KEY_STURDY_WALL, false)
        set(value) = prefs.edit { putBoolean(KEY_STURDY_WALL, value) }

    /** The player asked not to be told again when the Glyph Toy seems to be off. */
    var toyOffHintDismissed: Boolean
        get() = prefs.getBoolean(KEY_TOY_OFF_HINT_DISMISSED, false)
        set(value) = prefs.edit { putBoolean(KEY_TOY_OFF_HINT_DISMISSED, value) }

    /** The Glyph Toy last stopped with the screen off: switched off, not just the phone being used. */
    var toyStoppedScreenOff: Boolean
        get() = prefs.getBoolean(KEY_TOY_STOPPED_SCREEN_OFF, false)
        set(value) = prefs.edit { putBoolean(KEY_TOY_STOPPED_SCREEN_OFF, value) }

    /** Tapping a Pokémon's sprite plays its cry. */
    var tapCry: Boolean
        get() = prefs.getBoolean(KEY_TAP_CRY, true)
        set(value) = prefs.edit { putBoolean(KEY_TAP_CRY, value) }

    /** The Pokémon Breeder has explained how Eggs work. */
    var breederMet: Boolean
        get() = prefs.getBoolean(KEY_BREEDER_MET, false)
        set(value) = prefs.edit { putBoolean(KEY_BREEDER_MET, value) }

    /** The Collector has explained his trade. */
    var collectorMet: Boolean
        get() = prefs.getBoolean(KEY_COLLECTOR_MET, false)
        set(value) = prefs.edit { putBoolean(KEY_COLLECTOR_MET, value) }

    /** The miner has called and sends rock fragments from now on. */
    var minerMet: Boolean
        get() = prefs.getBoolean(KEY_MINER_MET, false)
        set(value) = prefs.edit { putBoolean(KEY_MINER_MET, value) }

    /** Rock fragments waiting to be dug, not counting the one already started. */
    var miningFragments: Int
        get() = prefs.getInt(KEY_MINING_FRAGMENTS, 0)
        set(value) = prefs.edit { putInt(KEY_MINING_FRAGMENTS, value) }

    /** The expedition wall being dug, saved after every hit so leaving never loses anything. */
    var miningDig: Dig?
        get() = prefs.getString(KEY_MINING_DIG, null)
            ?.let { runCatching { json.decodeFromString<Dig>(it) }.getOrNull() }
        set(value) = prefs.edit {
            if (value == null) remove(KEY_MINING_DIG) else putString(KEY_MINING_DIG, json.encodeToString(value))
        }

    /** The destinations offered for the next expedition, kept so backing out can't reroll them. */
    var miningDestinations: List<MineBiome>
        get() = prefs.getString(KEY_MINING_DESTINATIONS, null)
            ?.split(',')
            ?.mapNotNull { name -> MineBiome.entries.firstOrNull { it.name == name } }
            ?.distinct()
            ?: emptyList()
        set(value) = prefs.edit {
            if (value.isEmpty()) {
                remove(KEY_MINING_DESTINATIONS)
            } else {
                putString(KEY_MINING_DESTINATIONS, value.joinToString(",") { it.name })
            }
        }

    /** How many times Roark has improved this for you. */
    fun mineUpgradeLevel(upgrade: MineUpgrade): Int = prefs.getInt(upgrade.key, 0)

    fun setMineUpgradeLevel(upgrade: MineUpgrade, level: Int) = prefs.edit { putInt(upgrade.key, level) }

    /** Roark's notebook: the biomes dug in, and what came out of each as "BIOME:ITEM". */
    var mineLog: Set<String>
        get() = prefs.getStringSet(KEY_MINE_LOG, emptySet()).orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_MINE_LOG, value) }

    /** The scientist who revives fossils is in the Pokégear. */
    var scientistMet: Boolean
        get() = prefs.getBoolean(KEY_SCIENTIST_MET, false)
        set(value) = prefs.edit { putBoolean(KEY_SCIENTIST_MET, value) }

    /** Howard, who turns Gems into typed incenses, is in the Pokégear. */
    var ruinManiacMet: Boolean
        get() = prefs.getBoolean(KEY_RUIN_MANIAC_MET, false)
        set(value) = prefs.edit { putBoolean(KEY_RUIN_MANIAC_MET, value) }

    /** Roark has called about the first Spheres. */
    var spheresExplained: Boolean
        get() = prefs.getBoolean(KEY_SPHERES_EXPLAINED, false)
        set(value) = prefs.edit { putBoolean(KEY_SPHERES_EXPLAINED, value) }

    /** The fossil being revived (0: none), when it started and when it's ready. */
    var reviveSpecies: Int
        get() = prefs.getInt(KEY_REVIVE_SPECIES, 0)
        set(value) = prefs.edit { putInt(KEY_REVIVE_SPECIES, value) }

    var reviveStartedAt: Long
        get() = prefs.getLong(KEY_REVIVE_STARTED_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_REVIVE_STARTED_AT, value) }

    /** The day (epoch day) the clerk last brought one of Rotom's appliances: one a day at most. */
    var lastApplianceDay: Long
        get() = prefs.getLong(KEY_LAST_APPLIANCE_DAY, -1L)
        set(value) = prefs.edit { putLong(KEY_LAST_APPLIANCE_DAY, value) }

    /** When the last incoming NPC call ended, so they don't come one after another. */
    var lastNpcCallAt: Long
        get() = prefs.getLong(KEY_LAST_NPC_CALL_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_NPC_CALL_AT, value) }

    var reviveReadyAt: Long
        get() = prefs.getLong(KEY_REVIVE_READY_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_REVIVE_READY_AT, value) }

    /**
     * How a reviving fossil shows on the Glyph Matrix: [PROGRESS_RING] around the clock,
     * [PROGRESS_NOTHING] (the system draws the notification's progress bar) or [PROGRESS_OFF].
     */
    var matrixProgress: String
        get() = prefs.getString(KEY_MATRIX_PROGRESS, null) ?: PROGRESS_RING
        set(value) = prefs.edit { putString(KEY_MATRIX_PROGRESS, value) }

    /** Whether a character (clerk, breeder) is a woman in this save; chosen at random once. */
    fun npcVariantFemale(npc: String): Boolean {
        val key = KEY_NPC_VARIANT_PREFIX + npc
        if (!prefs.contains(key)) prefs.edit { putBoolean(key, kotlin.random.Random.nextBoolean()) }
        return prefs.getBoolean(key, false)
    }

    /** Hidden setting, revealed by tapping the version seven times in Settings. */
    var hiddenSettingsUnlocked: Boolean
        get() = prefs.getBoolean(KEY_HIDDEN_SETTINGS_UNLOCKED, false)
        set(value) = prefs.edit { putBoolean(KEY_HIDDEN_SETTINGS_UNLOCKED, value) }

    /** Pokémon, Eggs and training keep going while the phone is in use, as if it were locked. */
    var playWhileInUse: Boolean
        get() = prefs.getBoolean(KEY_PLAY_WHILE_IN_USE, false)
        set(value) {
            prefs.edit { putBoolean(KEY_PLAY_WHILE_IN_USE, value) }
            HiddenCatchUp.schedule(appContext, value)
            WidgetUpdater.refresh(appContext)
        }

    /** Hidden setting: play like on a Phone (4a) Pro (Poké Ball on the matrix, catching from widgets). */
    /** Hidden setting: the weather forced for testing, or null for the real one. */
    var weatherOverride: Weather?
        get() = prefs.getString(KEY_WEATHER_OVERRIDE, null)?.let { name ->
            Weather.entries.firstOrNull { it.name == name }
        }
        set(value) = prefs.edit {
            if (value == null) remove(KEY_WEATHER_OVERRIDE) else putString(KEY_WEATHER_OVERRIDE, value.name)
        }

    /** Hidden setting: the season forced for testing, or null for the calendar's. */
    var seasonOverride: Season?
        get() = prefs.getString(KEY_SEASON_OVERRIDE, null)?.let { name ->
            Season.entries.firstOrNull { it.name == name }
        }
        set(value) = prefs.edit {
            if (value == null) remove(KEY_SEASON_OVERRIDE) else putString(KEY_SEASON_OVERRIDE, value.name)
        }

    fun watchWeatherOverride(): Flow<Weather?> = preferenceFlow(
        shouldEmit = { key -> key == null || key == KEY_WEATHER_OVERRIDE },
        currentValue = { weatherOverride }
    )

    var simulatePhone4aPro: Boolean
        get() = prefs.getBoolean(KEY_SIMULATE_4A_PRO, false)
        set(value) {
            prefs.edit { putBoolean(KEY_SIMULATE_4A_PRO, value) }
            WidgetUpdater.refresh(appContext)
            PokemonGlyphToyService.refreshIdleDisplay()
        }

    /** Hidden setting: show scenic habitat backdrops behind iconic Pokémon cards. */
    var scenicCards: Boolean
        get() = prefs.getBoolean(KEY_SCENIC_CARDS, true)
        set(value) = prefs.edit { putBoolean(KEY_SCENIC_CARDS, value) }

    fun watchScenicCards(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == null || key == KEY_SCENIC_CARDS },
        currentValue = { scenicCards }
    )

    /** When the Eggs last warmed up (see [Eggs.warmUp]). */
    var lastEggTickAt: Long
        get() = prefs.getLong(KEY_LAST_EGG_TICK_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_EGG_TICK_AT, value) }

    /** When the Glyph Toy last ticked, to make up for the time it was switched off. */
    var lastToyTickAt: Long
        get() = prefs.getLong(KEY_LAST_TOY_TICK_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_TOY_TICK_AT, value) }

    /** The face-down minutes at the last tick, for the count to go on after a switch-off. */
    var lastToyMinutesOff: Int
        get() = prefs.getInt(KEY_LAST_TOY_MINUTES_OFF, 0)
        set(value) = prefs.edit { putInt(KEY_LAST_TOY_MINUTES_OFF, value) }

    /** The waiting Pokémon widget shows its catch-all button (with [playWhileInUse] on). */
    /** A notification to throw a Poké Ball from the lock screen; on by default on the Phone (4a) Pro. */
    var waitingNotification: Boolean
        get() = prefs.getBoolean(KEY_WAITING_NOTIFICATION, GlyphDevice.isPhone4aPro)
        set(value) {
            prefs.edit { putBoolean(KEY_WAITING_NOTIFICATION, value) }
            WidgetUpdater.refresh(appContext)
        }

    /** Shows the next Pokémon waiting on Home, as on the Phone (4a) Pro, to try it on another phone. */
    var encounterCard: Boolean
        get() = prefs.getBoolean(KEY_ENCOUNTER_CARD, false)
        set(value) = prefs.edit { putBoolean(KEY_ENCOUNTER_CARD, value) }

    var catchAllButton: Boolean
        get() = prefs.getBoolean(KEY_CATCH_ALL_BUTTON, false)
        set(value) {
            prefs.edit { putBoolean(KEY_CATCH_ALL_BUTTON, value) }
            WidgetUpdater.refresh(appContext)
        }

    /** Up to six favorite Pokémon (caught ids), shown on the team widget. */
    var team: List<String>
        get() = prefs.getString(KEY_TEAM, null)
            ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
            .orEmpty()
        set(value) {
            prefs.edit { putString(KEY_TEAM, json.encodeToString(value.distinct().take(TEAM_SIZE))) }
            WidgetUpdater.refresh(appContext)
        }

    /** Extra PC Box wallpapers earned with achievements, and those already shown as new. */
    var unlockedWallpapers: Set<String>
        get() = prefs.getStringSet(KEY_UNLOCKED_WALLPAPERS, emptySet()).orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_UNLOCKED_WALLPAPERS, value) }

    var seenWallpapers: Set<String>
        get() = prefs.getStringSet(KEY_SEEN_WALLPAPERS, emptySet()).orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_SEEN_WALLPAPERS, value) }

    /**
     * Forgets team members and the companion that are no longer in the PC, e.g. once released.
     * Earlier versions didn't, which left a team looking full with a free slot.
     */
    suspend fun forgetMissingPokemon(db: PokemonDatabase) {
        val dao = db.pokemonDao()
        val kept = team.filter { dao.getCaughtPokemon(it) != null }
        if (kept != team) team = kept
        companionId?.let { if (dao.getCaughtPokemon(it) == null) companionId = null }
        activeTrainingPartnerId?.let {
            if (dao.getCaughtPokemon(it) == null) {
                activeTrainingPartnerId = null
                trainingPartnerBeganAt = 0L
            }
        }
    }

    /** Background of the waiting Pokémon widget; by default it follows the Pokémon. */
    var queueWidgetBackground: String
        get() = prefs.getString(KEY_QUEUE_WIDGET_BACKGROUND, null) ?: WidgetBackground.Auto.encode()
        set(value) {
            prefs.edit { putString(KEY_QUEUE_WIDGET_BACKGROUND, value) }
            WidgetUpdater.refresh(appContext)
        }

    /** Background of the team widget, as saved by [WidgetBackground.encode]. */
    var widgetBackground: String
        get() = prefs.getString(KEY_WIDGET_BACKGROUND, null) ?: WidgetBackground.DEFAULT.encode()
        set(value) {
            prefs.edit { putString(KEY_WIDGET_BACKGROUND, value) }
            WidgetUpdater.refresh(appContext)
        }

    /** The Exp. Share can be switched off from the Bag. */
    var expShareEnabled: Boolean
        get() = prefs.getBoolean(KEY_EXP_SHARE_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_EXP_SHARE_ENABLED, value) }

    /** The Shiny Charm can be switched off from the Bag. */
    var shinyCharmEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHINY_CHARM_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_SHINY_CHARM_ENABLED, value) }

    /** Professor Oak has explained how to play on the Phone (4a) Pro. */
    var pokeBallTipSeen: Boolean
        get() = prefs.getBoolean(KEY_POKE_BALL_TIP_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_POKE_BALL_TIP_SEEN, value) }

    /** Items switched off in the Bag (by name): the region rewards, which start on. */
    fun isItemOn(item: Item): Boolean = item.name !in prefs.getStringSet(KEY_ITEMS_OFF, emptySet()).orEmpty()

    fun setItemOn(item: Item, on: Boolean) {
        val off = prefs.getStringSet(KEY_ITEMS_OFF, emptySet()).orEmpty()
        prefs.edit { putStringSet(KEY_ITEMS_OFF, if (on) off - item.name else off + item.name) }
    }

    /** Professor Oak has explained friendship and given the Leftovers. */
    var friendshipTipSeen: Boolean
        get() = prefs.getBoolean(KEY_FRIENDSHIP_TIP_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_FRIENDSHIP_TIP_SEEN, value) }

    /** Professor Oak has given the early Eevee. */
    var eeveeGiftReceived: Boolean
        get() = prefs.getBoolean(KEY_EEVEE_GIFT, false)
        set(value) = prefs.edit { putBoolean(KEY_EEVEE_GIFT, value) }

    /** The player turned down the Home card suggesting the Poké Ball widget. */
    var widgetHintDismissed: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_HINT_DISMISSED, false)
        set(value) = prefs.edit { putBoolean(KEY_WIDGET_HINT_DISMISSED, value) }

    /** What the player told Oak they're called, or null if he hasn't asked yet. */
    var playerName: String?
        get() = prefs.getString(KEY_PLAYER_NAME, null)
        set(value) = prefs.edit { putString(KEY_PLAYER_NAME, value) }

    /** Professor Oak has welcomed the player. */
    var professorIntroSeen: Boolean
        get() = prefs.getBoolean(KEY_PROFESSOR_INTRO_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_PROFESSOR_INTRO_SEEN, value) }

    /** Regions switched off with the Town Map. */
    var disabledRegions: Set<String>
        get() = prefs.getStringSet(KEY_DISABLED_REGIONS, emptySet()).orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_DISABLED_REGIONS, value) }

    /** Which rumor a professor tells next on the Pokégear; each call moves to the next one. */
    fun nextRumorTurn(professor: String): Int {
        val key = KEY_RUMOR_TURN_PREFIX + professor
        val turn = prefs.getInt(key, 0)
        prefs.edit { putInt(key, turn + 1) }
        return turn
    }

    /** Only one repel works at a time: switching one on switches the other off. */
    var isRepelActive: Boolean
        get() = prefs.getBoolean(KEY_REPEL_ACTIVE, false)
        set(value) = prefs.edit {
            putBoolean(KEY_REPEL_ACTIVE, value)
            if (value) putBoolean(KEY_SUPER_REPEL_ACTIVE, false)
        }

    var isSuperRepelActive: Boolean
        get() = prefs.getBoolean(KEY_SUPER_REPEL_ACTIVE, false)
        set(value) = prefs.edit {
            putBoolean(KEY_SUPER_REPEL_ACTIVE, value)
            if (value) putBoolean(KEY_REPEL_ACTIVE, false)
        }

    var activeTrainingPartnerId: String?
        get() = prefs.getString(KEY_ACTIVE_TRAINING_PARTNER_ID, null)
        set(value) {
            prefs.edit {
                if (value == null) {
                    remove(KEY_ACTIVE_TRAINING_PARTNER_ID)
                } else {
                    putString(KEY_ACTIVE_TRAINING_PARTNER_ID, value)
                }
            }
        }

    var trainingPartnerBeganAt: Long
        get() = prefs.getLong(KEY_TRAINING_PARTNER_BEGAN_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_TRAINING_PARTNER_BEGAN_AT, value) }

    fun markTrainingPartner(pokemonId: String, startedAt: Long = System.currentTimeMillis()) {
        val shouldReset = activeTrainingPartnerId != pokemonId || trainingPartnerBeganAt == 0L
        activeTrainingPartnerId = pokemonId
        if (shouldReset) {
            trainingPartnerBeganAt = startedAt
        }
    }

    fun clearTrainingPartner() {
        prefs.edit {
            remove(KEY_ACTIVE_TRAINING_PARTNER_ID)
            remove(KEY_TRAINING_PARTNER_BEGAN_AT)
        }
    }

    fun enqueueEvolutionNotification(
        previousSpeciesId: Int,
        newSpeciesId: Int,
        shiny: Boolean = false,
        pokemonId: String? = null
    ) {
        synchronized(pendingEvolutionNotificationsLock) {
            val current = getPendingEvolutionNotifications()
            val updated = mutableListOf(
                EvolutionNotification(previousSpeciesId, newSpeciesId, shiny, pokemonId = pokemonId)
            ).apply {
                addAll(current)
            }
            persistPendingEvolutionNotificationsLocked(updated)
        }
    }

    fun consumeEvolutionNotification(): EvolutionNotification? {
        synchronized(pendingEvolutionNotificationsLock) {
            val current = getPendingEvolutionNotifications()
            if (current.isEmpty()) {
                return null
            }
            val remaining = current.drop(1)
            persistPendingEvolutionNotificationsLocked(remaining)
            return current.first()
        }
    }

    fun watchPendingEvolutionNotifications(): Flow<List<EvolutionNotification>> =
        pendingEvolutionNotificationsState.asStateFlow()

    private fun getPendingEvolutionNotifications(): List<EvolutionNotification> {
        val stored = prefs.getString(KEY_PENDING_EVOLUTIONS, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(EvolutionNotification.serializer()), stored)
        }.getOrElse { emptyList() }
    }

    private fun setPendingEvolutionNotifications(notifications: List<EvolutionNotification>) {
        if (notifications.isEmpty()) {
            prefs.edit { remove(KEY_PENDING_EVOLUTIONS) }
        } else {
            val encoded = json.encodeToString(ListSerializer(EvolutionNotification.serializer()), notifications)
            prefs.edit { putString(KEY_PENDING_EVOLUTIONS, encoded) }
        }
    }

    private fun persistPendingEvolutionNotificationsLocked(notifications: List<EvolutionNotification>) {
        setPendingEvolutionNotifications(notifications)
        if (pendingEvolutionNotificationsState.value != notifications) {
            pendingEvolutionNotificationsState.value = notifications
        }
    }

    var sleepBonusExpiresAt: Long
        get() = prefs.getLong(KEY_SLEEP_BONUS_EXPIRES_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_SLEEP_BONUS_EXPIRES_AT, value) }

    var lastSpawnScreenOffMinutes: Int
        get() = prefs.getInt(KEY_LAST_SPAWN_SCREEN_OFF_MINUTES, 0)
        set(value) = prefs.edit { putInt(KEY_LAST_SPAWN_SCREEN_OFF_MINUTES, value.coerceAtLeast(0)) }

    fun watchGlyphToyHasTicked(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == KEY_GLYPH_TOY_TICKED },
        distinct = false,
        currentValue = { glyphToyHasTicked }
    )

    fun watchGlyphToyClockEnabled(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == KEY_GLYPH_TOY_CLOCK_ENABLED },
        currentValue = { glyphToyClockEnabled }
    )

    fun watchGlyphToyLowerBrightness(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == KEY_GLYPH_TOY_LOWER_BRIGHTNESS },
        currentValue = { glyphToyLowerBrightness }
    )

    fun shouldShowSuperRodIndicator(): Boolean = hasDiscoveredSuperRod && !isSuperRodIndicatorDismissed

    fun watchSuperRodIndicator(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == null || key in SUPER_ROD_KEYS },
        currentValue = { shouldShowSuperRodIndicator() }
    )

    /** Set by the toy: the active repel scares off everything that could appear right now. */
    var repelLeavesNothing: Boolean
        get() = prefs.getBoolean(KEY_REPEL_LEAVES_NOTHING, false)
        set(value) = prefs.edit { putBoolean(KEY_REPEL_LEAVES_NOTHING, value) }

    fun watchRepelLeavesNothing(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == null || key == KEY_REPEL_LEAVES_NOTHING || key in REPEL_TOGGLE_KEYS },
        // Switching the repel off hides it at once, without waiting for the toy's next minute
        currentValue = { repelLeavesNothing && (isRepelActive || isSuperRepelActive) }
    )

    fun watchRepelActive(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == null || key == KEY_REPEL_ACTIVE },
        currentValue = { isRepelActive }
    )

    fun shouldShowRepelIndicator(): Boolean = hasDiscoveredRepel && !isRepelIndicatorDismissed

    fun watchRepelIndicator(): Flow<Boolean> = preferenceFlow(
        shouldEmit = { key -> key == null || key in REPEL_KEYS },
        currentValue = { shouldShowRepelIndicator() }
    )

    fun markSuperRodDiscovered() {
        if (!hasDiscoveredSuperRod) {
            hasDiscoveredSuperRod = true
            isSuperRodIndicatorDismissed = false
        }
    }

    fun markSuperRodIndicatorSeen() {
        if (!isSuperRodIndicatorDismissed) {
            isSuperRodIndicatorDismissed = true
        }
    }

    fun markRepelDiscovered() {
        if (!hasDiscoveredRepel) {
            hasDiscoveredRepel = true
            isRepelIndicatorDismissed = false
        }
    }

    fun markRepelIndicatorSeen() {
        if (!isRepelIndicatorDismissed) {
            isRepelIndicatorDismissed = true
        }
    }

    fun isSleepBonusActive(now: Long = System.currentTimeMillis()): Boolean = sleepBonusExpiresAt > now

    fun watchSleepBonusStatus(): Flow<Boolean> = callbackFlow {
        fun emitStatus() {
            trySend(isSleepBonusActive())
        }

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == null || changedKey == KEY_SLEEP_BONUS_EXPIRES_AT) {
                emitStatus()
            }
        }

        emitStatus()
        registerListener(listener)

        val tickerJob = launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val expiresAt = sleepBonusExpiresAt
                val delayMillis = if (expiresAt <= now) {
                    SLEEP_BONUS_POLL_INACTIVE_MILLIS
                } else {
                    (expiresAt - now).coerceIn(1_000L, SLEEP_BONUS_POLL_ACTIVE_MILLIS)
                }
                delay(delayMillis)
                emitStatus()
            }
        }

        awaitClose {
            unregisterListener(listener)
            tickerJob.cancel()
        }
    }.distinctUntilChanged()

    fun hasValidWeatherConfig(): Boolean = weatherLatitude != 0f || weatherLongitude != 0f

    fun getWeatherConfig(): WeatherConfig = WeatherConfig(
        useLiveWeather = useLiveWeather,
        latitude = weatherLatitude,
        longitude = weatherLongitude
    )

    fun watchWeatherConfig(): Flow<WeatherConfig> = preferenceFlow(
        shouldEmit = { key -> key == null || key in WEATHER_CONFIG_KEYS },
        currentValue = { getWeatherConfig() }
    )

    private inline fun <T> preferenceFlow(
        crossinline shouldEmit: (String?) -> Boolean,
        distinct: Boolean = true,
        crossinline currentValue: () -> T
    ): Flow<T> {
        val flow = callbackFlow {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (shouldEmit(key)) {
                    trySend(currentValue())
                }
            }

            trySend(currentValue())
            registerListener(listener)

            awaitClose { unregisterListener(listener) }
        }

        return if (distinct) flow.distinctUntilChanged() else flow
    }

    fun watchDebugCaptureEnabled(): Flow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == KEY_DEBUG_CAPTURE_ENABLED) {
                trySend(debugCaptureEnabled)
            }
        }

        trySend(debugCaptureEnabled)
        registerListener(listener)

        awaitClose { unregisterListener(listener) }
    }.distinctUntilChanged()

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val TEAM_SIZE = 6
        const val IDLE_CLOCK = "clock"
        const val IDLE_COMPANION = "companion"
        const val IDLE_NONE = "none"
        const val PROGRESS_RING = "ring"
        const val COMPASS_ARROW = "arrow"
        const val COMPASS_CHEVRONS = "chevrons"
        const val COMPASS_RADAR = "radar"
        const val COMPASS_DIAL = "dial"
        const val PROGRESS_NOTHING = "nothing"
        const val PROGRESS_OFF = "off"
        private const val KEY_GLYPH_IDLE_DISPLAY = "glyph_idle_display"
        private const val KEY_SPAWN_PACE = "spawn_pace"
        private const val KEY_SHARE_STATS = "share_stats"
        private const val KEY_LAST_EGG_TICK_AT = "last_egg_tick_at"
        private const val KEY_DEVELOPER_CALLED = "developer_called"
        private const val KEY_STATS_SENT_AT = "stats_sent_at"
        private const val KEY_MAX_WAITING = "max_waiting"
        const val MAX_WAITING = 9
        private const val KEY_AUTO_RELEASE_ABOVE = "auto_release_above"
        const val MAX_AUTO_RELEASE = 5
        private const val KEY_COMPANION_ID = "companion_id"
        private const val KEY_IDLE_BEFORE_COMPANION = "glyph_idle_before_companion"
        private const val PREFS_NAME = "glyph_catch_prefs"
        private const val KEY_TEAM = "team"
        private const val KEY_LAST_TOY_TICK_AT = "last_toy_tick_at"
        private const val KEY_LAST_TOY_MINUTES_OFF = "last_toy_minutes_off"
        private const val KEY_REPEL_LEAVES_NOTHING = "repel_leaves_nothing"
        private val REPEL_TOGGLE_KEYS = setOf(KEY_REPEL_ACTIVE, KEY_SUPER_REPEL_ACTIVE)
        private const val KEY_SIMULATE_4A_PRO = "simulate_4a_pro"
        private const val KEY_NIGHTMARE_DAY = "nightmare_day"
        private const val KEY_THROW_TO_CATCH = "throw_to_catch"
        private const val KEY_NIGHTMARE_TEST = "nightmare_test"
        private const val KEY_SCENIC_CARDS = "scenic_cards"
        private const val KEY_WEATHER_OVERRIDE = "weather_override"
        private const val KEY_SEASON_OVERRIDE = "season_override"
        private const val KEY_CATCH_ALL_BUTTON = "catch_all_button"
        private const val KEY_ENCOUNTER_CARD = "encounter_card"
        private const val KEY_SHINY_CHAIN_STARTS = "shiny_chain_starts"
        private const val KEY_WAITING_NOTIFICATION = "waiting_notification"
        private const val KEY_POKE_BALL_TIP_SEEN = "poke_ball_tip_seen"
        private const val KEY_WIDGET_HINT_DISMISSED = "widget_hint_dismissed"
        private const val KEY_EEVEE_GIFT = "eevee_gift_received"
        private const val KEY_FRIENDSHIP_TIP_SEEN = "friendship_tip_seen"
        private const val KEY_ITEMS_OFF = "items_off"
        private const val KEY_WIDGET_BACKGROUND = "widget_background"
        private const val KEY_QUEUE_WIDGET_BACKGROUND = "queue_widget_background"
        private const val KEY_UNLOCKED_WALLPAPERS = "unlocked_wallpapers"
        private const val KEY_SEEN_WALLPAPERS = "seen_wallpapers"
        private const val KEY_RELEASED_COUNT = "released_count"
        private const val KEY_WRAPPED_LOG = "wrapped_log"
        private const val KEY_COLOR_SPRITES = "color_sprites"
        private const val KEY_RARITY_BOOST_UNTIL = "rarity_boost_until"
        private const val KEY_CLAIMED_MISSIONS = "claimed_missions"
        private const val KEY_OPENWEATHER_API = "openweather_api_key"
        private const val KEY_USE_OPENWEATHER = "use_openweather"
        private const val KEY_SUNRISE_MINUTES = "weather_sunrise_minutes"
        private const val KEY_COMPASS_STYLE = "compass_style"
        private const val KEY_SUNSET_MINUTES = "weather_sunset_minutes"
        private const val KEY_WEATHER_LAT = "weather_latitude"
        private const val KEY_WEATHER_LON = "weather_longitude"
        private const val KEY_WEATHER_LOCATION_NAME = "weather_location_name"
        private const val KEY_WEATHER_CONNECTION_STATUS = "weather_connection_status"
        private const val KEY_WEATHER_LAST_UPDATE_EPOCH = "weather_last_update_epoch"
        private const val KEY_BEDTIME_MINUTES = "bedtime_minutes"
        private const val KEY_PLAYER_START_DATE = "player_start_date"
        private const val KEY_GLYPH_TOY_TICKED = "glyph_toy_has_ticked"
        private const val KEY_GLYPH_TOY_CLOCK_ENABLED = "glyph_toy_clock_enabled"
        private const val KEY_GLYPH_TOY_LOWER_BRIGHTNESS = "glyph_toy_lower_brightness"
        private const val KEY_SUPER_ROD_DISCOVERED = "super_rod_discovered"
        private const val KEY_SUPER_ROD_INDICATOR_DISMISSED = "super_rod_indicator_dismissed"
        private const val KEY_REPEL_DISCOVERED = "repel_discovered"
        private const val KEY_REPEL_INDICATOR_DISMISSED = "repel_indicator_dismissed"
        private const val KEY_REPEL_ACTIVE = "repel_active"
        private const val KEY_SUPER_REPEL_ACTIVE = "super_repel_active"
        private const val KEY_PROFESSOR_INTRO_SEEN = "professor_intro_seen"
        private const val KEY_PLAYER_NAME = "player_name"
        private const val KEY_BREEDER_MET = "breeder_met"
        private const val KEY_COLLECTOR_MET = "collector_met"
        private const val KEY_MINER_MET = "miner_met"
        private const val KEY_MINING_FRAGMENTS = "mining_fragments"
        private const val KEY_MINING_DIG = "mining_dig"
        private const val KEY_MINE_LOG = "mine_log"
        private const val KEY_MINING_DESTINATIONS = "mining_destinations"
        private const val KEY_SCIENTIST_MET = "scientist_met"
        private const val KEY_RUIN_MANIAC_MET = "ruin_maniac_met"
        private const val KEY_SPHERES_EXPLAINED = "spheres_explained"
        private const val KEY_REVIVE_SPECIES = "revive_species"
        private const val KEY_REVIVE_STARTED_AT = "revive_started_at"
        private const val KEY_REVIVE_READY_AT = "revive_ready_at"
        private const val KEY_LAST_APPLIANCE_DAY = "last_appliance_day"
        private const val KEY_LAST_NPC_CALL_AT = "last_npc_call_at"
        private const val KEY_MATRIX_PROGRESS = "matrix_progress"
        private const val KEY_CAUGHT_GRID_VIEW = "caught_grid_view"
        private const val KEY_BAG_GRID_VIEW = "bag_grid_view"
        private const val KEY_STURDY_WALL = "sturdy_wall"
        private const val KEY_TAP_CRY = "tap_cry"
        private const val KEY_TOY_OFF_HINT_DISMISSED = "toy_off_hint_dismissed"
        private const val KEY_TOY_STOPPED_SCREEN_OFF = "toy_stopped_screen_off"
        private const val KEY_REGION_OPENED_AT = "region_opened_at"
        private const val KEY_CHOSEN_REGION = "chosen_region"
        private const val KEY_JAPANESE_THANKED = "japanese_thanked"
        private const val KEY_GLYPH_SPRITES = "glyph_sprites"
        private const val KEY_LEGENDARY_COMPASS = "legendary_compass"
        private const val KEY_COMPASS_TIP_SEEN = "compass_tip_seen"
        private const val KEY_RUMOR_TIP_SEEN = "rumor_tip_seen"
        private const val KEY_BIRCH_POOCHYENA = "birch_poochyena"
        private const val KEY_BIRCH_POOCHYENA_CAUGHT = "birch_poochyena_caught"
        private const val KEY_SPIRITOMB_PENDING = "spiritomb_pending"
        private const val KEY_BIRCH_THANKS = "birch_thanks"
        private const val KEY_CATCH_COUNTS = "catch_counts"
        private const val KEY_FLEE_COUNTS = "flee_counts"
        private const val KEY_NPC_VARIANT_PREFIX = "npc_variant_female_"
        private const val KEY_HIDDEN_SETTINGS_UNLOCKED = "hidden_settings_unlocked"
        private const val KEY_PLAY_WHILE_IN_USE = "play_while_in_use"
        private const val KEY_SHINY_CHARM_ENABLED = "shiny_charm_enabled"
        private const val KEY_EXP_SHARE_ENABLED = "exp_share_enabled"
        private const val KEY_COLOR_CHOICE_ASKED = "color_choice_asked"
        private const val KEY_DISABLED_REGIONS = "disabled_regions"
        private const val KEY_RUMOR_TURN_PREFIX = "rumor_turn_"
        private const val KEY_STARTER_STONE_GIFT = "starter_stone_gift"
        private const val KEY_SLEEP_BONUS_EXPIRES_AT = "sleep_bonus_expires_at"
        private const val KEY_DEBUG_CAPTURE_ENABLED = "debug_capture_enabled"
        private const val KEY_LAST_SPAWN_SCREEN_OFF_MINUTES = "last_spawn_screen_off_minutes"
        private const val KEY_ACTIVE_TRAINING_PARTNER_ID = "training_partner_id"
        private const val KEY_TRAINING_PARTNER_BEGAN_AT = "training_partner_began_at"
        private const val KEY_PENDING_EVOLUTIONS = "pending_evolutions"
        private const val MINUTES_PER_DAY = 24 * 60
        private const val DEFAULT_BEDTIME_MINUTES = 23 * 60
        private const val SLEEP_BONUS_POLL_ACTIVE_MILLIS = 30_000L
        private const val SLEEP_BONUS_POLL_INACTIVE_MILLIS = 60_000L

        private val WEATHER_CONFIG_KEYS = setOf(
            KEY_USE_OPENWEATHER,
            KEY_WEATHER_LAT,
            KEY_WEATHER_LON
        )

        private val SUPER_ROD_KEYS = setOf(
            KEY_SUPER_ROD_DISCOVERED,
            KEY_SUPER_ROD_INDICATOR_DISMISSED
        )

        private val REPEL_KEYS = setOf(
            KEY_REPEL_DISCOVERED,
            KEY_REPEL_INDICATOR_DISMISSED
        )

        private val pendingEvolutionNotificationsState = MutableStateFlow<List<EvolutionNotification>>(emptyList())
        private val pendingEvolutionNotificationsLock = Any()
    }
}
