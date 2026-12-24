package dev.equalparts.glyph_catch.gameplay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.text.format.DateFormat
import android.util.Log
import androidx.core.content.edit
import com.nothing.ketchum.GlyphMatrixFrame
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.GlyphMatrixObject
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.DayTime
import dev.equalparts.glyph_catch.data.Eggs
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.FriendshipDaily
import dev.equalparts.glyph_catch.data.FriendshipRules
import dev.equalparts.glyph_catch.data.GIFT_POOLS
import dev.equalparts.glyph_catch.data.HeldItems
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.KyuremFusion
import dev.equalparts.glyph_catch.data.LEGENDARY_SPECIES
import dev.equalparts.glyph_catch.data.Mining
import dev.equalparts.glyph_catch.data.PokedexData
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Revival
import dev.equalparts.glyph_catch.data.Stat
import dev.equalparts.glyph_catch.data.WrappedLog
import dev.equalparts.glyph_catch.data.creditTeamFriendship
import dev.equalparts.glyph_catch.data.withHeldBonus
import dev.equalparts.glyph_catch.debug.DebugCaptureManager
import dev.equalparts.glyph_catch.debug.DebugExceptionTracker
import dev.equalparts.glyph_catch.debug.DebugSnapshot
import dev.equalparts.glyph_catch.gameplay.animation.AnimationCoordinator
import dev.equalparts.glyph_catch.gameplay.animation.GlyphMatrixHelper
import dev.equalparts.glyph_catch.gameplay.animation.ProgressRing
import dev.equalparts.glyph_catch.gameplay.animation.SmallClock
import dev.equalparts.glyph_catch.gameplay.spawner.BIRCH_POOL
import dev.equalparts.glyph_catch.gameplay.spawner.GameplayContext
import dev.equalparts.glyph_catch.gameplay.spawner.SPIRITOMB_POOL
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnCadenceController
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnContext
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnHistoryTracker
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnResult
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnRulesEngine
import dev.equalparts.glyph_catch.gameplay.spawner.createSpawnRules
import dev.equalparts.glyph_catch.gameplay.spawner.models.SpawnPool
import dev.equalparts.glyph_catch.util.EventHelpers
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.util.GlyphMatrixService
import dev.equalparts.glyph_catch.util.findLevelEvolutionTarget
import dev.equalparts.glyph_catch.widget.WidgetUpdater
import dev.equalparts.glyph_catch.widget.decodeQueue
import dev.equalparts.glyph_catch.widget.widgetJson
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Simplified spawn data for persistence.
 */
@Serializable
data class PersistentSpawn(
    val pokemonId: Int,
    val poolName: String,
    val isSpecial: Boolean,
    val isConditional: Boolean,
    val screenOffDurationMinutes: Int,
    val spawnedAtMillis: Long = System.currentTimeMillis(),
    val isShiny: Boolean = false,
    val form: String? = null
)

/**
 * Too rare to lose: shinies, legendaries, one-off specials and what came from an Egg, the lab or a call.
 * You can't flee from them and they're never let go on their own.
 * Conditional pools (charging, storms, full moon, seasons) don't count: they come often while active.
 */
val PersistentSpawn.isKeeper: Boolean
    get() = isShiny ||
        isSpecial ||
        pokemonId in LEGENDARY_SPECIES ||
        poolName in PokemonGlyphToyService.ALWAYS_JOIN_POOLS ||
        poolName in GIFT_POOLS

/** Finds the saved pool by name, or synthesizes one so a renamed pool never wipes the waiting queue. */
internal fun restorePool(pools: List<SpawnPool>, persistent: PersistentSpawn): SpawnPool =
    pools.find { it.name == persistent.poolName }
        ?: SpawnPool(
            name = persistent.poolName,
            isSpecial = persistent.isSpecial,
            isConditional = persistent.isConditional
        )

private fun SpawnResult.toPersistent() = PersistentSpawn(
    pokemonId = pokemon.id,
    poolName = pool.name,
    isSpecial = pool.isSpecial,
    isConditional = pool.isConditional,
    screenOffDurationMinutes = screenOffDurationMinutes,
    spawnedAtMillis = spawnedAtMillis,
    isShiny = isShiny,
    form = form
)

/** Who leaves a full queue: never a keeper; of the rest the commonest, and the oldest of those. Null = nobody. */
internal fun queueVictim(queue: List<SpawnResult>): SpawnResult? = queue
    .filterNot { it.toPersistent().isKeeper }
    .maxWithOrNull(compareBy({ !it.pool.isConditional }, { it.pool.basePercentage }, { -it.spawnedAtMillis }))

/**
 * The interactive Glyph Toy.
 */
class PokemonGlyphToyService : GlyphMatrixService("Pokemon-Glyph-Toy") {

    private var coroutineScope: CoroutineScope? = null

    /** Blinks a shiny's dot around the Poké Ball; stopped whenever the matrix changes. */
    private var dotsJob: Job? = null
    private var reviveJob: Job? = null
    private val lifecycleLogScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private lateinit var db: PokemonDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var frameFactory: GlyphMatrixHelper
    private lateinit var animationCoordinator: AnimationCoordinator

    private lateinit var gameplayContext: GameplayContext
    private lateinit var spawnEngine: SpawnRulesEngine
    private lateinit var spawnHistory: SpawnHistoryTracker
    private lateinit var cadenceController: SpawnCadenceController

    private var localClockJob: Job? = null
    private var aodActive = false
    private var lastTickMinute = -1L

    private val animationWakeLockMutex = Any()
    private var animationWakeLock: PowerManager.WakeLock? = null
    private var activeAnimationWakeLockHolders = 0

    private val spawnQueue = mutableListOf<SpawnResult>()
    private var displayedSpawn: SpawnResult? = null

    /** Points to a hiding legendary; see [LegendaryCompass]. */
    private val compass by lazy { LegendaryCompass(this) { _, _ -> updateGlyphMatrix() } }
    private var compassSpawn: SpawnResult? = null

    /** Catches the first one waiting with a throw, on phones without a button for it. */
    private val throwGesture by lazy {
        ThrowGesture(this) {
            preferencesManager.dailyStats.bump("throw_gesture")
            coroutineScope?.launch { catchFirst() }
        }
    }

    /** Until when the compass is being tried out from Settings, with no Pokémon involved. */
    private var compassPreviewUntil = 0L

    private lateinit var debugCapture: DebugCaptureManager
    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        handleCoroutineException(throwable)
    }

    /**
     * Called by the system when the service is first created.
     */
    override fun onCreate() {
        super.onCreate()
        DebugExceptionTracker.install(applicationContext)
        // Genders, for evolutions only one gender takes
        PokedexData.init(applicationContext)

        coroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob() + coroutineExceptionHandler)

        db = PokemonDatabase.getInstance(applicationContext)
        preferencesManager = PreferencesManager(applicationContext)
        frameFactory = GlyphMatrixHelper(applicationContext, GLYPH_MATRIX_SIZE)
        animationCoordinator = AnimationCoordinator(
            glyphFrameHelper = frameFactory,
            glyphMatrixManagerProvider = { glyphMatrixManager ?: error("GlyphMatrixManager not connected") },
            animationDispatcher = Dispatchers.Main.immediate,
            onAnimationStart = {
                dotsJob?.cancel()
                acquireAnimationWakeLock()
            },
            onAnimationEnd = { releaseAnimationWakeLock() }
        )

        val weatherProvider = WeatherProviderFactory.create(applicationContext)
        gameplayContext = GameplayContext(applicationContext, weatherProvider, spawnQueue)
        spawnEngine = SpawnRulesEngine(
            rules = createSpawnRules(gameplayContext),
            speciesFilter = { gameplayContext.trainer.canSpawn(it.id) },
            shinyMultiplier = {
                val trainer = gameplayContext.trainer
                EventHelpers.shinyMultiplier(it.id, trainer.catchCounts[it.id] ?: 0, firstShiny = !trainer.hasShiny)
            },
            repelled = gameplayContext.repels(preferencesManager, ::waitingIds),
            skipsPool = gameplayContext.skipsPool()
        )
        spawnHistory = SpawnHistoryTracker(preferences = preferencesManager, pokemonDao = db.pokemonDao())
        cadenceController = SpawnCadenceController(spawnEngine = spawnEngine, history = spawnHistory)

        val powerManager = applicationContext.getSystemService(PowerManager::class.java)
        animationWakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG
        )?.apply { setReferenceCounted(false) }

        debugCapture = DebugCaptureManager.shared(applicationContext)

        registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT), RECEIVER_NOT_EXPORTED)
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON), RECEIVER_NOT_EXPORTED)
        instance = this
        logLifecycle("toy_created")
    }

    /**
     * Notes when the system starts, connects, disconnects or stops the toy. Runs on its own
     * scope so it still gets written while the service is being destroyed.
     */
    private fun logLifecycle(event: String) {
        if (!::gameplayContext.isInitialized) return
        val snapshot = runCatching { currentDebugSnapshot() }.getOrElse { DebugSnapshot.EMPTY }
        val aod = aodActive
        lifecycleLogScope.launch {
            debugCapture.log(event, snapshot) { buildJsonObject { put("aodActive", JsonPrimitive(aod)) } }
        }
    }

    /**
     * Notices every unlock, even ones that happen between two minute ticks.
     */
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (::gameplayContext.isInitialized) {
                gameplayContext.phone.unlockedSinceLastTick = true
            }
        }
    }

    /** Waking up at night while the toy is still on; usually Nothing switches it off first (see [Nightmare]). */
    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (::gameplayContext.isInitialized && glyphMatrixManager != null) maybeNightmare()
        }
    }

    /**
     * Called by the system when the service is no longer used and is being removed.
     */
    override fun onDestroy() {
        logLifecycle("toy_destroyed")
        super.onDestroy()
        if (instance === this) instance = null
        runCatching { unregisterReceiver(unlockReceiver) }
        runCatching { unregisterReceiver(screenOnReceiver) }
        if (::animationCoordinator.isInitialized) {
            animationCoordinator.cancelActive()
        }
        localClockJob?.cancel()
        localClockJob = null
        dotsJob?.cancel()
        dotsJob = null
        reviveJob?.cancel()
        reviveJob = null
        compass.stop()
        throwGesture.stop()
        if (::gameplayContext.isInitialized) {
            gameplayContext.weatherProvider.close()
        }
        coroutineScope?.cancel()
        coroutineScope = null
        synchronized(animationWakeLockMutex) {
            animationWakeLock?.let { wakeLock ->
                if (wakeLock.isHeld) {
                    runCatching { wakeLock.release() }
                        .onFailure { error -> Log.w(TAG, "Unable to release animation wake lock on destroy", error) }
                }
            }
            animationWakeLock = null
            activeAnimationWakeLockHolders = 0
        }
    }

    /**
     * Called by the system when the Glyph Toy is activated.
     */
    override fun performOnServiceConnected(context: Context, glyphMatrixManager: GlyphMatrixManager) {
        logLifecycle("toy_connected")
        // Read before the hidden catch-up moves it on
        val lastTickAt = preferencesManager.lastToyTickAt
        runBlocking { HiddenCatchUp.run(applicationContext, toyWeather = gameplayContext.weatherProvider) }
        restoreSpawnQueue()
        aodActive = false
        catchUpSwitchedOff(lastTickAt, preferencesManager.lastToyMinutesOff)
        // Until a stop says otherwise: if Android kills the toy, no stop is reported and the gap counts as switched off
        preferencesManager.toyStoppedScreenOff = true
        tick()
        startLocalClock()
    }

    /**
     * Called by the system when the Glyph Toy is deactivated.
     */
    override fun performOnServiceDisconnected(context: Context) {
        logLifecycle("toy_disconnected")
        val screenOn = getSystemService(PowerManager::class.java).isInteractive
        preferencesManager.toyStoppedScreenOff = !screenOn
        // Nothing switches the toy off as the screen turns on: maybe someone just woke up
        if (screenOn) maybeNightmare()
        super.performOnServiceDisconnected(context)
        localClockJob?.cancel()
        localClockJob = null
        dotsJob?.cancel()
        dotsJob = null
        reviveJob?.cancel()
        reviveJob = null
        compass.stop()
        throwGesture.stop()
        if (::animationCoordinator.isInitialized) {
            animationCoordinator.cancelActive()
        }
        saveSpawnQueue()
        // With the toy off, the app draws it on the back
        if (screenOn) {
            synchronized(spawnQueue) { spawnQueue.firstOrNull { it.pool.name == Nightmare.POOL } }
                ?.let { AppMatrix.playNightmare(applicationContext, it.toPersistent()) }
        }
    }

    /** Darkrai, when the player wakes up at tonight's secret time (see [Nightmare]). */
    private fun maybeNightmare() {
        val now = LocalDateTime.now()
        // A save imported into a release can't bring the test along
        val test = preferencesManager.nightmareTest && Nightmare.canTest(this)
        val darkrai = Pokemon.DARKRAI
        val trainer = gameplayContext.trainer
        // The face-down minutes up to the moment the screen came on
        val minutesOff = gameplayContext.phone.minutesOff
        val due = test ||
            (
                Nightmare.isDue(now, minutesOff, Nightmare.salt(this), preferencesManager.nightmareDay) &&
                    trainer.hasRegistered(Pokemon.CRESSELIA) &&
                    trainer.hasNotFound(darkrai) &&
                    trainer.canSpawn(darkrai.id)
                )
        if (!due) return
        // A test doesn't use up the real chance of the night
        if (test) {
            preferencesManager.nightmareTest = false
        } else {
            preferencesManager.nightmareDay = now.toLocalDate().toEpochDay()
        }
        addNightmare(test)
    }

    /** Darkrai joins the queue in a nightmare, unless one is already waiting. */
    private fun addNightmare(test: Boolean) {
        if (synchronized(spawnQueue) { spawnQueue.any { it.pool.name == Nightmare.POOL } }) return
        addToQueue(
            SpawnResult(
                pokemon = Pokemon.DARKRAI,
                pool = spawnEngine.rules.pools.first { it.name == Nightmare.POOL },
                screenOffDurationMinutes = gameplayContext.phone.minutesOff,
                spawnedAtMillis = System.currentTimeMillis(),
                isShiny = runBlocking { Revival.rollShiny(db, preferencesManager, Pokemon.DARKRAI.id) }
            )
        )
        NightmareNotification.show(applicationContext)
        logNightmare("nightmare_appeared", test)
    }

    /** A nightmare not caught in time fades like a dream: out of the queue, without counting as fled. */
    private fun fadeNightmare() {
        val screenOn = getSystemService(PowerManager::class.java).isInteractive
        val now = System.currentTimeMillis()
        val left = synchronized(spawnQueue) {
            val faded = spawnQueue.removeAll {
                it.pool.name == Nightmare.POOL && Nightmare.hasFaded(it.spawnedAtMillis, now, screenOn)
            }
            if (!faded) return
            spawnQueue.toList()
        }
        spawnHistory.updateActiveQueue(left)
        saveSpawnQueue()
        NightmareNotification.cancel(applicationContext)
        logNightmare("nightmare_faded", test = false)
        displayedSpawn = null
        updateGlyphMatrix()
    }

    /** On its own scope, so it's still written while the toy switches off. */
    private fun logNightmare(event: String, test: Boolean) {
        val snapshot = currentDebugSnapshot()
        val secret = Nightmare.secretMinute(LocalDate.now(), Nightmare.salt(this))
        lifecycleLogScope.launch {
            debugCapture.log(event, snapshot) {
                buildJsonObject {
                    put("secretMinute", JsonPrimitive(secret))
                    put("test", JsonPrimitive(test))
                }
            }
        }
    }

    /**
     * Called by the system at every full minute mark: 10:30:00, 10:31:00, etc.
     */
    override fun onAodTick() {
        if (!aodActive) {
            aodActive = true
            logLifecycle("aod_started")
        }
        tick()
    }

    /**
     * Starts a local clock that ticks every minute. It stays on with AOD too, as a backup for the
     * system's minute ticks.
     */
    private fun startLocalClock() {
        localClockJob?.cancel()
        localClockJob = coroutineScope?.launch(Dispatchers.Main) {
            while (true) {
                val calendar = Calendar.getInstance()
                val secondsUntilNextMinute = 60 - calendar.get(Calendar.SECOND)
                val millisUntilNextMinute = secondsUntilNextMinute * 1000L - calendar.get(Calendar.MILLISECOND)

                delay(millisUntilNextMinute)
                tick()
            }
        }
    }

    /**
     * Updates the game / display state. Might spawn a new Pokémon.
     */
    private fun tick() {
        // Before the once-a-minute check: right after the toy comes back, too
        fadeNightmare()
        // The AOD tick and the local clock can both fire in the same minute
        val minute = System.currentTimeMillis() / 60_000L
        if (minute == lastTickMinute) return
        lastTickMinute = minute
        preferencesManager.lastToyTickAt = System.currentTimeMillis()

        gameplayContext.phone.refresh()
        preferencesManager.lastToyMinutesOff = gameplayContext.phone.minutesOff
        gameplayContext.trainer.refresh()
        // Stats only count real time without unlocking, even with "play while in use" on
        if (!gameplayContext.phone.isInteractive) {
            preferencesManager.dailyStats.add(Stat.MINUTES)
            coroutineScope?.launch { WrappedLog.recordMinutes(db, preferencesManager, 1) }
        }
        // Eggs are timers: they hatch on time whether the phone is in use or not
        coroutineScope?.launch { advanceEggs() }
        // A fossil revived at the lab joins the queue like a hatched egg
        coroutineScope?.launch { reviveFossil() }
        followRevival()
        coroutineScope?.launch { birchPoochyena() }
        coroutineScope?.launch { oddKeystoneSpiritomb() }
        if (!gameplayContext.phone.countsAsAway) spawnHistory.resetAfterScreenOn()

        if (gameplayContext.sleep.hasSleepBonus) {
            val now = System.currentTimeMillis()
            if (preferencesManager.sleepBonusExpiresAt <= now) {
                preferencesManager.sleepBonusExpiresAt = now + SLEEP_BONUS_DURATION_MILLIS
            }
        } else if (preferencesManager.sleepBonusExpiresAt != 0L) {
            preferencesManager.sleepBonusExpiresAt = 0L
        }

        coroutineScope?.launch {
            db.activeItemDao().cleanupExpiredItems()
        }

        if (!preferencesManager.glyphToyHasTicked) {
            preferencesManager.glyphToyHasTicked = true
        }

        val now = System.currentTimeMillis()
        val spawnContext = SpawnContext(
            hasQueuedSpawns = spawnQueue.isNotEmpty(),
            phoneIsInteractive = !gameplayContext.phone.countsAsAway,
            phoneMinutesOff = gameplayContext.phone.minutesOff,
            trainerPokedexCount = gameplayContext.trainer.pokedexCount,
            isBedtime = gameplayContext.sleep.isBedtime,
            fastSpawns = preferencesManager.playWhileInUse,
            incense = gameplayContext.trainer.burningIncense != null,
            pace = preferencesManager.spawnPace.factor
        )

        if (!spawnContext.phoneIsInteractive) {
            val minutesOffSnapshot = gameplayContext.phone.minutesOff
            val isBedtimeSnapshot = gameplayContext.sleep.isBedtime
            coroutineScope?.launch {
                applyTrainingExp(minutesOffSnapshot, isBedtimeSnapshot)
            }
        }

        // Home tells the player when a repel leaves nothing to appear, so they know why
        val repelOn = preferencesManager.isRepelActive || preferencesManager.isSuperRepelActive
        val leavesNothing = repelOn && !spawnEngine.hasUnrepelledSpawns()
        if (leavesNothing != preferencesManager.repelLeavesNothing) {
            preferencesManager.repelLeavesNothing = leavesNothing
        }

        val decision = cadenceController.maybeSpawn(now, spawnContext)
        var spawned = decision.spawn
        if (spawned != null && runBlocking { isRepelled(spawned, preferencesManager, db, waitingIds()) }) {
            spawned = null
        }

        if (spawned != null) {
            addToQueue(spawned.copy(form = Forms.formFor(spawned.pokemon.id, gameplayContext.formConditions())))
        }

        coroutineScope?.launch {
            debugCapture.log("tick", currentDebugSnapshot()) {
                buildJsonObject {
                    put(
                        "decision",
                        buildJsonObject {
                            put("reason", JsonPrimitive(decision.debug.reason.name.lowercase(Locale.US)))
                            put("minutesAccumulated", JsonPrimitive(decision.debug.minutesAccumulated))
                            put("baseChance", JsonPrimitive(decision.debug.baseChance))
                            decision.debug.roll?.let { put("roll", JsonPrimitive(it)) }
                            decision.debug.initialPool?.let { put("initialPool", JsonPrimitive(it)) }
                            decision.debug.finalPool?.let { put("finalPool", JsonPrimitive(it)) }
                            decision.debug.rerollTargetPool?.let { put("rerollTargetPool", JsonPrimitive(it)) }
                            put("rerollsRequested", JsonPrimitive(decision.debug.rerollsRequested))
                            put("rerollsUsed", JsonPrimitive(decision.debug.rerollsUsed))
                        }
                    )
                    spawned?.let { spawn ->
                        put(
                            "spawn",
                            buildJsonObject {
                                put("pokemonId", JsonPrimitive(spawn.pokemon.id))
                                put("pokemonName", JsonPrimitive(spawn.pokemon.name))
                                put("pool", JsonPrimitive(spawn.pool.name))
                                put("screenOffMinutes", JsonPrimitive(spawn.screenOffDurationMinutes))
                            }
                        )
                    }
                }
            }
        }

        updateGlyphMatrix()
    }

    /**
     * Runs during ticks to level and/or evolve Pokémon.
     */
    private val friendshipDaily by lazy { FriendshipDaily(applicationContext) }

    /**
     * [minutes] above 1 makes up for a switch-off at once, without the interval bonus; [time] is
     * then when those minutes went by, for evolutions like Espeon and Umbreon (null: none of those).
     */
    private suspend fun applyTrainingExp(
        minutesOff: Int,
        isBedtime: Boolean,
        minutes: Int = 1,
        time: DayTime? = DayTime.now()
    ) {
        val dao = db.pokemonDao()
        val active = dao.getActiveTrainingPartner()
        val onInterval = minutesOff > 0 && minutesOff % TRAINING_EXP_BONUS_INTERVAL_MINUTES == 0
        val intervalBonus = if (minutes == 1 && !isBedtime && onInterval) TRAINING_EXP_BONUS_AMOUNT else 0
        val gainedExp = TRAINING_EXP_PER_MINUTE * minutes + intervalBonus
        active?.let {
            giveExp(it, gainedExp, time)
            val points = friendshipDaily.trainMinutes(it.id, minutes)
            if (points > 0) dao.addFriendship(it.id, withHeldBonus(points, HeldItems.of(it), Item.SOOTHE_BELL))
        }
        creditTeamFriendship(applicationContext, db)

        // At level 100 there are no level ups left to check evolutions on (like Umbreon), so check here
        (listOfNotNull(active?.id) + preferencesManager.team).distinct()
            .mapNotNull { dao.getCaughtPokemon(it) }
            .filter { it.level >= LevelCalculator.MAX_LEVEL }
            .forEach { maybeTriggerEvolution(it, time) }

        // With the Exp. Share on, the rest of the team earns a bit less than the training partner
        val expShare = Item.EXP_SHARE in gameplayContext.trainer.ownedItems && preferencesManager.expShareEnabled
        if (!expShare) return
        preferencesManager.team
            .filter { it != active?.id }
            .mapNotNull { dao.getCaughtPokemon(it) }
            .forEach { giveExp(it, gainedExp * EXP_SHARE_PERCENT / 100, time) }
    }

    /**
     * Nothing OS can switch the toy off for hours, like overnight with a bedtime schedule. If the
     * phone is still locked when it's back, that time counts as face down: the minute count, sleep,
     * training, stats and the Pokémon that would have appeared (up to [MAX_SWITCHED_OFF_MINUTES]).
     */
    private fun catchUpSwitchedOff(lastTickAt: Long, minutesBefore: Int) {
        if (lastTickAt == 0L) return
        // The toy also stops while the phone is in use, and that time isn't face down (unless playWhileInUse)
        if (!preferencesManager.toyStoppedScreenOff && !preferencesManager.playWhileInUse) return
        val away = ((System.currentTimeMillis() - lastTickAt) / 60_000L).toInt()
            .coerceAtMost(MAX_SWITCHED_OFF_MINUTES)
        if (away < MIN_SWITCHED_OFF_MINUTES) return
        if (!gameplayContext.phone.resumeAfterSwitchedOff(minutesBefore, away)) return

        val minutesOff = gameplayContext.phone.minutesOff
        val isBedtime = gameplayContext.sleep.isBedtime
        preferencesManager.lastToyMinutesOff = minutesOff
        preferencesManager.dailyStats.add(Stat.MINUTES, away)
        coroutineScope?.launch { WrappedLog.recordMinutes(db, preferencesManager, away) }
        gameplayContext.trainer.refresh()
        // Evolutions by time of day go by the middle of the time away, and only if it's that time of day
        // again: an Everstone taken off in the morning would let an Eevee become Umbreon at breakfast
        val middle = DayTime.at(LocalTime.now().minusMinutes(away / 2L)).takeIf { it == DayTime.now() }
        runBlocking { applyTrainingExp(minutesOff, isBedtime, minutes = away, time = middle) }

        // The hidden "play while in use" setting has its own catch-up for Pokémon
        var spawned = 0
        if (!preferencesManager.playWhileInUse) {
            val incense = gameplayContext.trainer.burningIncense != null
            val every = AVERAGE_SPAWN_MINUTES * preferencesManager.spawnPace.factor / (if (incense) 2 else 1)
            repeat((away / every).toInt()) {
                val spawn = spawnEngine.spawn(minutesOff)
                if (runBlocking { isRepelled(spawn, preferencesManager, db, waitingIds()) }) return@repeat
                addToQueue(spawn.copy(form = Forms.formFor(spawn.pokemon.id, gameplayContext.formConditions())))
                spawned++
            }
        }

        val snapshot = currentDebugSnapshot()
        coroutineScope?.launch {
            debugCapture.log("switched_off_catch_up", snapshot) {
                buildJsonObject {
                    put("minutesAway", JsonPrimitive(away))
                    put("minutesOff", JsonPrimitive(minutesOff))
                    put("spawned", JsonPrimitive(spawned))
                    put("hasSleepBonus", JsonPrimitive(gameplayContext.sleep.hasSleepBonus))
                }
            }
        }
    }

    private suspend fun giveExp(pokemon: CaughtPokemon, amount: Int, time: DayTime?) {
        val exp = withHeldBonus(
            FriendshipRules.withExpBonus(pokemon.friendship, amount),
            HeldItems.of(pokemon),
            Item.LUCKY_EGG
        )
        KyuremFusion.withPartnerExp(pokemon, exp)?.let {
            db.pokemonDao().updateFusion(pokemon.id, pokemon.form, it, pokemon.isShiny)
            return
        }
        val result = LevelCalculator.expResult(pokemon.level, pokemon.exp, exp) ?: return
        db.pokemonDao().updateTrainingProgress(pokemon.id, result.exp, result.level)
        if (result.leveledUp) {
            val levels = result.level - pokemon.level
            val friendship = FriendshipRules.afterLevelUps(pokemon.friendship, levels, HeldItems.of(pokemon))
            db.pokemonDao().updateFriendship(pokemon.id, friendship)
            preferencesManager.dailyStats.add(Stat.LEVELS, levels)
            maybeTriggerEvolution(pokemon.copy(level = result.level, exp = result.exp, friendship = friendship), time)
        }
    }

    /**
     * Called when a Pokémon levels up to trigger an evolution when needed.
     */
    private suspend fun maybeTriggerEvolution(pokemon: CaughtPokemon, time: DayTime?) {
        val species = Pokemon[pokemon.speciesId] ?: return
        val target = findLevelEvolutionTarget(pokemon, time) ?: return
        val registered = db.pokemonDao().evolveCaught(pokemon, target.id, pokemon.level, pokemon.exp)
        preferencesManager.dailyStats.add(Stat.EVOLUTIONS)
        preferencesManager.dailyStats.add(Stat.NEW_SPECIES, registered)
        preferencesManager.enqueueEvolutionNotification(
            previousSpeciesId = species.id,
            newSpeciesId = target.id,
            shiny = pokemon.isShiny,
            pokemonId = pokemon.id
        )
    }

    /**
     * Eggs warm up with the time passed, even while the toy was off; hatched ones appear on the
     * Glyph Matrix.
     */
    private suspend fun advanceEggs() {
        val hatched = Eggs.warmUp(db, preferencesManager)
        if (hatched.isEmpty()) return
        val eggPool = spawnEngine.rules.pools.first { it.name == Eggs.POOL_NAME }
        hatched.forEach { egg ->
            val species = Pokemon[egg.speciesId] ?: return@forEach
            addToQueue(
                SpawnResult(
                    pokemon = species,
                    pool = eggPool,
                    screenOffDurationMinutes = gameplayContext.phone.minutesOff,
                    spawnedAtMillis = System.currentTimeMillis(),
                    isShiny = egg.isShiny ?: Eggs.rollShiny()
                )
            )
        }
        withContext(Dispatchers.Main) { updateGlyphMatrix() }
    }

    /**
     * Between minute ticks, fills the ring LED by LED and brings the fossil out as soon as it's ready, so a
     * Max Revive's two minutes don't show as two jumps.
     */
    private fun followRevival() {
        if (reviveJob?.isActive == true || !Revival.isReviving(preferencesManager)) return
        reviveJob = coroutineScope?.launch {
            val leds = ProgressRing.ring(GLYPH_MATRIX_SIZE).size
            while (Revival.isReviving(preferencesManager)) {
                val readyAt = preferencesManager.reviveReadyAt
                val left = readyAt - System.currentTimeMillis()
                if (left <= 0) {
                    reviveFossil()
                    break
                }
                val step = ((readyAt - preferencesManager.reviveStartedAt) / leds).coerceIn(1_000L, 60_000L)
                delay(minOf(step, left))
                // The ring only shows with the clock, never over a Pokémon
                if (synchronized(spawnQueue) { spawnQueue.isEmpty() }) {
                    withContext(Dispatchers.Main) { updateGlyphMatrix() }
                }
            }
        }
    }

    private suspend fun reviveFossil() {
        val species = Revival.take(preferencesManager) ?: return
        ReviveNotification.update(this)
        val pokemon = Pokemon[species] ?: return
        addToQueue(
            SpawnResult(
                pokemon = pokemon,
                pool = spawnEngine.rules.pools.first { it.name == Mining.FOSSIL_POOL },
                screenOffDurationMinutes = gameplayContext.phone.minutesOff,
                spawnedAtMillis = System.currentTimeMillis(),
                isShiny = Revival.rollShiny(db, preferencesManager, species)
            )
        )
        withContext(Dispatchers.Main) { updateGlyphMatrix() }
    }

    private suspend fun birchPoochyena() {
        if (!preferencesManager.birchPoochyenaPending) return
        preferencesManager.birchPoochyenaPending = false
        joinQueue(Pokemon.POOCHYENA, BIRCH_POOL)
    }

    private suspend fun oddKeystoneSpiritomb() {
        if (!preferencesManager.spiritombPending) return
        preferencesManager.spiritombPending = false
        joinQueue(Pokemon.SPIRITOMB, SPIRITOMB_POOL)
    }

    /** A Pokémon someone sent your way joins the queue, shiny odds included. */
    private suspend fun joinQueue(pokemon: PokemonSpecies, poolName: String) {
        addToQueue(
            SpawnResult(
                pokemon = pokemon,
                pool = spawnEngine.rules.pools.first { it.name == poolName },
                screenOffDurationMinutes = gameplayContext.phone.minutesOff,
                spawnedAtMillis = System.currentTimeMillis(),
                isShiny = Revival.rollShiny(db, preferencesManager, pokemon.id)
            )
        )
        withContext(Dispatchers.Main) { updateGlyphMatrix() }
    }

    /** Species waiting to be caught: for a repel they count as found already. */
    private fun waitingIds(): List<Int> = synchronized(spawnQueue) { spawnQueue.map { it.pokemon.id } }

    /**
     * Adds a spawn to the queue. If that's one too many, the commonest one leaves, which can be the
     * newcomer; keepers (shinies, legendaries, Eggs, fossils, gifts) never do, even past the limit.
     */
    private fun addToQueue(spawn: SpawnResult) {
        var removed: SpawnResult? = null

        synchronized(spawnQueue) {
            spawnQueue.add(spawn)
            if (spawnQueue.size > maxQueueSize(preferencesManager)) {
                removed = queueVictim(spawnQueue)?.also { spawnQueue.remove(it) }
            }
            Log.d(TAG, "Spawned ${spawn.pokemon.name} from ${spawn.pool.name} pool, ${removed?.pokemon?.name} left")
            sortQueueByRarity()
            // Also when the newcomer found no room: it appeared and left, so the count starts again
            spawnHistory.updateActiveQueue(spawnQueue, newSpawn = spawn)
        }

        saveSpawnQueue()

        val snapshot = currentDebugSnapshot()

        coroutineScope?.launch {
            removed?.let { removedSpawn ->
                debugCapture.log("queue_evicted", snapshot) {
                    buildJsonObject {
                        put("reason", JsonPrimitive(if (removedSpawn === spawn) "no_room" else "commonest_overflow"))
                        put("removedPokemonId", JsonPrimitive(removedSpawn.pokemon.id))
                        put("removedPokemonName", JsonPrimitive(removedSpawn.pokemon.name))
                        put("removedPool", JsonPrimitive(removedSpawn.pool.name))
                    }
                }
            }

            debugCapture.log("spawn_enqueued", snapshot) {
                buildJsonObject {
                    put("pokemonId", JsonPrimitive(spawn.pokemon.id))
                    put("pokemonName", JsonPrimitive(spawn.pokemon.name))
                    put("pool", JsonPrimitive(spawn.pool.name))
                }
            }
        }
    }

    /**
     * Sorts the spawn queue by rarity. Ensures the most interesting Pokémon is visible right away.
     */
    private fun sortQueueByRarity() {
        spawnQueue.sortWith(
            compareBy(
                { it.pool.name != Nightmare.POOL }, // A nightmare first, for the lock screen's Poké Ball
                { !it.pool.isSpecial }, // Special spawns first (false < true)
                { !it.pool.isConditional }, // Then conditional spawns
                { !it.isShiny }, // Then shinies
                { it.pool.basePercentage }, // Then rarest pools first
                { -it.pokemon.id } // Then by descending Pokédex number
            )
        )
    }

    /**
     * Shows the current Pokémon or digital clock on the Glyph Matrix.
     */
    private fun updateGlyphMatrix() {
        dotsJob?.cancel()
        dotsJob = null
        val currentSpawn = synchronized(spawnQueue) {
            spawnQueue.firstOrNull()
        }

        if (::animationCoordinator.isInitialized && animationCoordinator.isAnimating) {
            return
        }

        val lowerBrightness = preferencesManager.glyphToyLowerBrightness
        val brightnessFactor = if (lowerBrightness) LOWER_BRIGHTNESS_FACTOR else null

        if (GlyphDevice.pokeBallMode(preferencesManager) && showPokeBall(brightnessFactor)) return

        if (System.currentTimeMillis() < compassPreviewUntil) {
            compass.start()
            val frame = if (compass.aligned) {
                frameFactory.renderPokeBallFrame(inverted = false)
            } else {
                compassFrame()
            }
            glyphMatrixManager?.setMatrixFrame(
                brightnessFactor?.let { frameFactory.adjustBrightness(frame, it) } ?: frame
            )
            return
        }

        // Once the spawn flash is over, a legendary hides until the phone points at it
        if (currentSpawn != null && displayedSpawn === currentSpawn && usesCompass(currentSpawn)) {
            if (compassSpawn !== currentSpawn) {
                compass.stop()
                compassSpawn = currentSpawn
            }
            compass.start()
            if (!compass.aligned) {
                val frame = compassFrame()
                glyphMatrixManager?.setMatrixFrame(
                    brightnessFactor?.let { frameFactory.adjustBrightness(frame, it) } ?: frame
                )
                return
            }
        } else {
            compass.stop()
            compassSpawn = null
        }

        if (currentSpawn != null) {
            if (displayedSpawn !== currentSpawn) {
                val scope = coroutineScope
                // No flashing on the back of the phone while the player sleeps
                if (scope != null && !gameplayContext.sleep.isBedtime) {
                    animationCoordinator.playSpawn(
                        scope = scope,
                        spawn = currentSpawn,
                        brightnessFactor = brightnessFactor,
                        onDisplayed = {
                            displayedSpawn = it
                            // Straight to the arrow, instead of waiting for the next minute
                            if (usesCompass(it)) updateGlyphMatrix()
                        }
                    )
                } else {
                    // Shown without the flash, but shown all the same: a legendary hides now too
                    displayedSpawn = currentSpawn
                    if (usesCompass(currentSpawn)) {
                        updateGlyphMatrix()
                        return
                    }
                    showPokemon(currentSpawn, brightnessFactor)
                }
            } else {
                showPokemon(currentSpawn, brightnessFactor)
            }
        } else {
            displayedSpawn = null
            val companion = gameplayContext.trainer.companion
            val idle = preferencesManager.glyphIdleDisplay
            when {
                idle == PreferencesManager.IDLE_CLOCK -> showDigitalWatch()
                // Dimmer than wild Pokémon, so it's never mistaken for one
                idle == PreferencesManager.IDLE_COMPANION && companion != null -> animationCoordinator.showPokemon(
                    pokemonId = companion.speciesId,
                    brightnessFactor = COMPANION_BRIGHTNESS * (brightnessFactor ?: 1f),
                    isShiny = companion.isShiny,
                    form = companion.form
                )
                // Nothing else to show, but a fossil coming back to life still gets its ring
                else -> glyphMatrixManager?.setMatrixFrame(
                    withProgress(frameFactory.renderBlankFrame(), GLYPH_MATRIX_SIZE)
                )
            }
        }
    }

    /**
     * Without a button to catch with, a Poké Ball tells that someone is waiting (negative for a
     * shiny); they're caught from the app or the widgets. Returns whether it drew anything.
     */
    private fun showPokeBall(brightnessFactor: Float?): Boolean {
        val waiting = synchronized(spawnQueue) { spawnQueue.toList() }
        if (waiting.isNotEmpty() && preferencesManager.throwToCatch) throwGesture.start() else throwGesture.stop()
        if (waiting.isEmpty()) {
            // Elsewhere the usual clock or companion; the small matrix only fits the time
            if (!GlyphDevice.isPhone4aPro) return false
            displayedSpawn = null
            if (preferencesManager.glyphIdleDisplay == PreferencesManager.IDLE_NONE) {
                glyphMatrixManager?.setMatrixFrame(
                    withProgress(IntArray(SmallClock.SIZE * SmallClock.SIZE), SmallClock.SIZE)
                )
            } else {
                showSmallClock(brightnessFactor)
            }
            return true
        }
        displayedSpawn = waiting.first()
        val ball = frameFactory.renderPokeBallFrame(inverted = waiting.any { it.isShiny })
        // A dot per Pokémon waiting; a shiny's dot blinks
        val shiny = waiting.take(8).indexOfFirst { it.isShiny }.takeIf { it >= 0 }
        fun draw(blinkOn: Boolean) {
            val frame = frameFactory.withWaitingDots(ball, waiting.size, shiny, blinkOn)
            glyphMatrixManager?.setMatrixFrame(
                brightnessFactor?.let { frameFactory.adjustBrightness(frame, it) } ?: frame
            )
        }
        draw(blinkOn = true)
        if (shiny != null) {
            dotsJob = coroutineScope?.launch {
                var on = true
                while (isActive) {
                    delay(DOT_BLINK_MS)
                    on = !on
                    draw(on)
                }
            }
        }
        return true
    }

    /**
     * Show the sprite of a spawned Pokémon on the Glyph Matrix.
     */
    private fun showPokemon(spawn: SpawnResult, brightnessFactor: Float?) {
        animationCoordinator.showPokemon(spawn.pokemon.id, brightnessFactor, spawn.isShiny, spawn.form)
        displayedSpawn = spawn
    }

    /**
     * Show a digital clock on the Glyph Matrix.
     */
    private fun showDigitalWatch() {
        val charHeight = 5
        val charSpacing = 1

        glyphMatrixManager?.let { gmm ->
            val currentTime = Calendar.getInstance()
            val timeText = if (DateFormat.is24HourFormat(applicationContext)) {
                val hour = currentTime.get(Calendar.HOUR_OF_DAY)
                val minute = currentTime.get(Calendar.MINUTE)
                String.format(Locale.US, "%02d:%02d", hour, minute)
            } else {
                val hour = currentTime.get(Calendar.HOUR)
                val minute = currentTime.get(Calendar.MINUTE)
                val displayHour = if (hour == 0) 12 else hour
                String.format(Locale.US, "%d:%02d", displayHour, minute)
            }

            fun getTextPixelWidth(text: String): Int {
                var width = 0
                for (i in text.indices) {
                    width += when (text[i]) {
                        ':' -> 1
                        '1' -> 3
                        else -> 4
                    }
                    if (i < text.length - 1) {
                        width += charSpacing
                    }
                }
                return width
            }

            val timeX = GLYPH_MATRIX_CENTER - getTextPixelWidth(timeText) / 2
            val timeY = GLYPH_MATRIX_CENTER - charHeight / 2

            val text = GlyphMatrixObject.Builder()
                .setText(timeText)
                .setPosition(timeX, timeY)
                .setBrightness(255)
                .build()

            val frame = GlyphMatrixFrame.Builder()
                .addTop(text)
                .build(applicationContext)

            gmm.setMatrixFrame(withProgress(frame.render(), GLYPH_MATRIX_SIZE))
        }
    }

    /**
     * The time on the Phone (4a) Pro's 13×13 matrix: hours above minutes. With the companion
     * chosen it shows too, since no Pokémon fits there and the time beats a dark matrix.
     */
    private fun showSmallClock(brightnessFactor: Float?) {
        val now = Calendar.getInstance()
        val is24Hour = DateFormat.is24HourFormat(applicationContext)
        // The 12-hour clock says 12, not 0, at noon and midnight
        val hour = if (is24Hour) now.get(Calendar.HOUR_OF_DAY) else now.get(Calendar.HOUR).takeIf { it != 0 } ?: 12
        val frame = withProgress(SmallClock.render(hour, now.get(Calendar.MINUTE), padHour = is24Hour), SmallClock.SIZE)
        glyphMatrixManager?.setMatrixFrame(brightnessFactor?.let { frameFactory.adjustBrightness(frame, it) } ?: frame)
    }

    /** A fossil coming back to life fills a ring around the clock (only the clock, never a Pokémon). */
    private fun withProgress(frame: IntArray, size: Int): IntArray {
        if (preferencesManager.matrixProgress != PreferencesManager.PROGRESS_RING) return frame
        if (!Revival.isReviving(preferencesManager)) return frame
        val fraction = Revival.progress(
            preferencesManager.reviveStartedAt,
            preferencesManager.reviveReadyAt,
            System.currentTimeMillis()
        )
        val avoid = if (size == SmallClock.SIZE) SmallClock.reach else emptySet()
        return ProgressRing.overlay(frame, size, fraction, avoid)
    }

    /**
     * Renders a fully black frame.
     */
    private fun clearGlyphMatrix() {
        glyphMatrixManager?.setMatrixFrame(frameFactory.renderBlankFrame())
    }

    /**
     * Called by the system when the user presses the touch button.
     */
    override fun onTouchPointLongPress() {
        Log.d(TAG, "Touch point long press detected")
        coroutineScope?.launch {
            val currentSpawn = synchronized(spawnQueue) {
                spawnQueue.firstOrNull()
            }
            debugCapture.log("input_long_press", currentDebugSnapshot()) {
                buildJsonObject {
                    put("hadSpawn", JsonPrimitive(currentSpawn != null))
                    currentSpawn?.let { spawn ->
                        put("pokemonId", JsonPrimitive(spawn.pokemon.id))
                        put("pokemonName", JsonPrimitive(spawn.pokemon.name))
                        put("pool", JsonPrimitive(spawn.pool.name))
                    }
                }
            }
            if (currentSpawn != null) {
                // Only while the arrow is up: a legendary the compass never got to hide can't get stuck
                val hiding = usesCompass(currentSpawn) && displayedSpawn === currentSpawn && compass.isRunning
                if (hiding && !compass.aligned) return@launch
                preferencesManager.dailyStats.bump("catch_glyph_button")
                catchPokemon(currentSpawn)
            }
        }
    }

    /** What the matrix shows while a legendary hides, in the style the player chose. */
    private fun compassFrame(): IntArray = if (!compass.hasReading) {
        CompassMath.calibratingFrame(GLYPH_MATRIX_SIZE)
    } else {
        CompassMath.frameForStyle(preferencesManager.compassStyle, GLYPH_MATRIX_SIZE, compass.relative)
    }

    /** Legendaries hide around you on phones that catch with the button, if the player wants. */
    private fun usesCompass(spawn: SpawnResult): Boolean = preferencesManager.legendaryCompass &&
        spawn.pokemon.id in LEGENDARY_SPECIES &&
        spawn.pool.name != Nightmare.POOL &&
        !GlyphDevice.pokeBallMode(preferencesManager) &&
        compass.isAvailable

    private fun previewCompass() {
        compassPreviewUntil = System.currentTimeMillis() + COMPASS_PREVIEW_MS
        compass.stop()
        updateGlyphMatrix()
        coroutineScope?.launch {
            delay(COMPASS_PREVIEW_MS)
            withContext(Dispatchers.Main) {
                compass.stop()
                updateGlyphMatrix()
            }
        }
    }

    /**
     * Catches the currently spawned Pokémon.
     */
    private suspend fun catchPokemon(spawn: SpawnResult, animate: Boolean = true) {
        Log.d(TAG, "Catching ${spawn.pokemon.name}!")
        // Taken out before saving, so two quick taps (or a tap and "catch all") can't catch it twice
        if (!synchronized(spawnQueue) { spawnQueue.remove(spawn) }) return

        var saved = false
        try {
            val caughtPokemon = CatchRecorder.record(
                db = db,
                preferences = preferencesManager,
                spawn = spawn.toPersistent(),
                canSpawn = { gameplayContext.trainer.canSpawn(it) },
                onAward = { item, reason -> logItemAward(item, reason, spawn.pokemon.id) }
            )
            saved = true
            Log.d(TAG, "Successfully saved ${spawn.pokemon.name} to database")

            val queueSnapshot = synchronized(spawnQueue) { spawnQueue.toList() }
            spawnHistory.updateActiveQueue(queueSnapshot)
            saveSpawnQueue()

            val snapshot = currentDebugSnapshot()
            debugCapture.log("catch_success", snapshot) {
                buildJsonObject {
                    put("pokemonId", JsonPrimitive(spawn.pokemon.id))
                    put("pokemonName", JsonPrimitive(spawn.pokemon.name))
                    put("pool", JsonPrimitive(spawn.pool.name))
                    put("caughtAt", JsonPrimitive(caughtPokemon.caughtAt))
                }
            }

            animationCoordinator.cancelActive()
            displayedSpawn = null

            if (animate) showCatchAnimation(faster = queueSnapshot.isNotEmpty())
        } catch (e: Exception) {
            // Only if it wasn't saved: the animation is cancelled when the toy stops, and putting an
            // already caught Pokémon back made it be caught again and again
            if (!saved) {
                synchronized(spawnQueue) {
                    spawnQueue.add(spawn)
                    sortQueueByRarity()
                }
            } else {
                saveSpawnQueue()
            }
            if (e is CancellationException) throw e
            Log.e(TAG, "Error saving caught Pokémon", e)
            DebugExceptionTracker.log(applicationContext, e, currentDebugSnapshot(), "catch_pokemon")
        }
    }

    private suspend fun logItemAward(item: Item, reason: String, speciesId: Int) {
        val snapshot = currentDebugSnapshot()
        debugCapture.log("item_award", snapshot) {
            buildJsonObject {
                put("item", JsonPrimitive(item.name.lowercase(Locale.US)))
                put("reason", JsonPrimitive(reason))
                put("speciesId", JsonPrimitive(speciesId))
            }
        }
    }

    /**
     * Plays a brief animation on the Glyph Matrix to confirm a successful catch.
     */
    private suspend fun showCatchAnimation(faster: Boolean) {
        animationCoordinator.playCatch(faster)
        updateGlyphMatrix()
    }

    /**
     * Acquires a wake lock to prevent animation freezes. Every animation renews its timeout:
     * otherwise, after a few quick catches, the first one's timeout ran out halfway through the
     * last and the phone fell asleep with the Poké Ball stuck on the Glyph Matrix.
     */
    private fun acquireAnimationWakeLock() {
        val wakeLock = animationWakeLock ?: return
        synchronized(animationWakeLockMutex) {
            val acquired = runCatching { wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS) }
                .onFailure { error -> Log.w(TAG, "Unable to acquire animation wake lock", error) }
                .isSuccess
            if (!acquired) {
                return
            }
            activeAnimationWakeLockHolders++
        }
    }

    /**
     * Releases the wake lock to preserve battery.
     */
    private fun releaseAnimationWakeLock() {
        val wakeLock = animationWakeLock ?: return
        synchronized(animationWakeLockMutex) {
            if (activeAnimationWakeLockHolders == 0) {
                return
            }
            activeAnimationWakeLockHolders--
            if (activeAnimationWakeLockHolders == 0 && wakeLock.isHeld) {
                runCatching { wakeLock.release() }
                    .onFailure { error -> Log.w(TAG, "Unable to release animation wake lock", error) }
            }
        }
    }

    /**
     * Saves the current spawn queue to SharedPreferences.
     */
    private fun saveSpawnQueue() {
        synchronized(spawnQueue) {
            val persistentSpawns = spawnQueue.map { it.toPersistent() }

            val json = Json.encodeToString(persistentSpawns)
            applicationContext.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit {
                    putString(PREFS_KEY_SPAWN_QUEUE, json)
                }
            Log.d(TAG, "Saved ${persistentSpawns.size} spawns to storage")
        }
        WidgetUpdater.refresh(applicationContext)
    }

    /**
     * Catches the first waiting Pokémon, from the app or a widget.
     */
    private suspend fun catchFirst() {
        val first = synchronized(spawnQueue) { spawnQueue.firstOrNull() } ?: return
        catchPokemon(first)
    }

    /** Lets the first one waiting go without a Poké Ball (see [isKeeper]). */
    private suspend fun fleeFirst() {
        val fled: SpawnResult
        val left = synchronized(spawnQueue) {
            val first = spawnQueue.firstOrNull() ?: return
            if (first.toPersistent().isKeeper) return
            spawnQueue.remove(first)
            fled = first
            spawnQueue.toList()
        }
        spawnHistory.updateActiveQueue(left)
        saveSpawnQueue()
        preferencesManager.addFlee(fled.pokemon.id)
        withContext(Dispatchers.Main) {
            animationCoordinator.cancelActive()
            displayedSpawn = null
            updateGlyphMatrix()
        }
    }

    private suspend fun catchAll() {
        val waiting = synchronized(spawnQueue) { spawnQueue.toList() }
        if (waiting.isEmpty()) return
        // One after another, then a single catch animation for the lot
        waiting.forEach { catchPokemon(it, animate = false) }
        withContext(Dispatchers.Main) { showCatchAnimation(faster = false) }
    }

    /**
     * Restores the spawn queue from SharedPreferences.
     */
    private fun restoreSpawnQueue() {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val json = prefs.getString(PREFS_KEY_SPAWN_QUEUE, null) ?: run {
            spawnHistory.updateActiveQueue(emptyList())
            return
        }

        var snapshot: List<SpawnResult>? = null
        synchronized(spawnQueue) {
            spawnQueue.clear()
            displayedSpawn = null

            try {
                val persistentSpawns: List<PersistentSpawn> = widgetJson.decodeFromString(json)
                persistentSpawns.forEach { persistent ->
                    val pokemon = Pokemon.all[persistent.pokemonId]
                    if (pokemon != null) {
                        val pool = restorePool(spawnEngine.rules.pools, persistent)
                        val spawn = SpawnResult(
                            pokemon = pokemon,
                            pool = pool,
                            screenOffDurationMinutes = persistent.screenOffDurationMinutes,
                            spawnedAtMillis = persistent.spawnedAtMillis,
                            isShiny = persistent.isShiny,
                            form = persistent.form
                        )
                        spawnQueue.add(spawn)
                    }
                }
                Log.d(TAG, "Restored ${spawnQueue.size} spawns from storage")
                sortQueueByRarity()
                snapshot = spawnQueue.toList()
            } catch (e: Exception) {
                Log.e(TAG, "Error restoring spawn queue", e)
                prefs.edit { remove(PREFS_KEY_SPAWN_QUEUE) }
                DebugExceptionTracker.log(applicationContext, e, currentDebugSnapshot(), "restore_spawn_queue")
            }
        }

        snapshot?.let { spawnHistory.updateActiveQueue(it) }
            ?: spawnHistory.updateActiveQueue(emptyList())
    }

    /**
     * Captures a game state snapshot for debug logging.
     */
    private fun currentDebugSnapshot(): DebugSnapshot = DebugSnapshot(
        phoneBattery = gameplayContext.phone.battery,
        phoneIsInteractive = gameplayContext.phone.isInteractive,
        phoneMinutesOff = gameplayContext.phone.minutesOff,
        phoneMinutesOffOutsideBedtime = gameplayContext.phone.minutesOffOutsideBedtime,
        queueSize = synchronized(spawnQueue) { spawnQueue.size },
        hasSleepBonus = gameplayContext.sleep.hasSleepBonus,
        isBedtime = gameplayContext.sleep.isBedtime
    )

    /**
     * Invoked when an unhandled exception occurs in a coroutine.
     */
    private fun handleCoroutineException(throwable: Throwable) {
        Log.e(TAG, "Unhandled coroutine exception", throwable)
        val snapshot = runCatching {
            if (::gameplayContext.isInitialized) {
                currentDebugSnapshot()
            } else {
                DebugSnapshot.EMPTY
            }
        }.getOrElse { DebugSnapshot.EMPTY }

        DebugExceptionTracker.log(
            context = applicationContext,
            throwable = throwable,
            snapshot = snapshot,
            source = "coroutine"
        )
    }

    companion object {
        private const val TAG = "PokemonGlyphToy"

        private const val HIDDEN_MAX_QUEUE_SIZE = 15

        /** Already taken out of the incubator, the lab or Birch's call: they join even a full queue, or they're lost. */
        internal val ALWAYS_JOIN_POOLS =
            setOf(Eggs.POOL_NAME, Mining.FOSSIL_POOL, BIRCH_POOL, SPIRITOMB_POOL, Nightmare.POOL)

        /** The hidden "play while in use" setting brings more Pokémon, so more can wait. */
        fun maxQueueSize(preferences: PreferencesManager): Int =
            if (preferences.playWhileInUse) HIDDEN_MAX_QUEUE_SIZE else preferences.maxWaiting
        private const val PREFS_NAME = "pokemon_glyph_toy_prefs"
        private const val PREFS_KEY_SPAWN_QUEUE = "spawn_queue"

        @Volatile
        private var instance: PokemonGlyphToyService? = null

        /** Whether the Glyph Toy is switched on right now. */
        val isRunning: Boolean get() = instance != null

        fun writeSavedQueue(context: Context, queue: List<PersistentSpawn>) {
            context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
                putString(PREFS_KEY_SPAWN_QUEUE, widgetJson.encodeToString(queue))
            }
        }

        /** Changes the saved queue under the lock the catches from the app and widgets take, so none is lost or doubled. */
        suspend fun updateSavedQueue(context: Context, change: (List<PersistentSpawn>) -> List<PersistentSpawn>) =
            savedQueueMutex.withLock { writeSavedQueue(context, change(readSavedQueue(context))) }

        /** Empties the queue, saved and running, so an imported save doesn't bring the old one's Pokémon. */
        fun clearQueue(context: Context) {
            instance?.let { service ->
                synchronized(service.spawnQueue) {
                    service.spawnQueue.clear()
                    service.displayedSpawn = null
                }
                service.spawnHistory.updateActiveQueue(emptyList())
            }
            writeSavedQueue(context, emptyList())
        }

        /** The Pokémon waiting on the Glyph Matrix, as last saved. */
        fun readSavedQueue(context: Context): List<PersistentSpawn> =
            decodeQueue(context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(PREFS_KEY_SPAWN_QUEUE, null))

        /**
         * Only works while the Glyph Toy is running, which is when Pokémon are waiting. Returns
         * right away: a widget button that takes too long makes Android report the app as frozen.
         */
        fun catchAllFromWidget(context: Context, from: String) {
            PreferencesManager(context).dailyStats.bump("catch_all_$from")
            val service = instance
            if (service != null) {
                service.coroutineScope?.launch { service.catchAll() }
                return
            }
            // The toy is off (the phone is in use): catch straight from the saved queue
            CatchRecorder.scope.launch {
                while (savedQueueMutex.withLock { CatchRecorder.catchFromSavedQueue(context) } != null) Unit
                WidgetUpdater.refresh(context)
            }
        }

        /** True while a catch from the app or a widget is playing on the Glyph Matrix. */
        val throwing = MutableStateFlow(false)

        /** Catches from the saved queue one at a time, so two quick taps never take the same one. */
        private val savedQueueMutex = Mutex()

        /** The last Pokémon caught with a Poké Ball from the app or a widget. */
        val lastThrowCatch = MutableStateFlow<CaughtPokemon?>(null)

        /**
         * Throws a Poké Ball at the first Pokémon waiting, from the app or a widget. With the phone
         * in use the Glyph Toy is off, so the catch plays on the Glyph Matrix from here. Every tap
         * catches right away; the Glyph Matrix shows one catch at a time and skips the rest.
         */
        fun catchOne(context: Context, from: String, onDone: () -> Unit = {}) {
            PreferencesManager(context).dailyStats.bump("throw_$from")
            val service = instance
            val serviceScope = service?.coroutineScope
            if (service != null && serviceScope != null) {
                serviceScope.launch {
                    try {
                        service.catchFirst()
                    } finally {
                        onDone()
                    }
                }
                return
            }
            CatchRecorder.scope.launch {
                try {
                    val caught =
                        savedQueueMutex.withLock { CatchRecorder.catchFromSavedQueue(context) } ?: return@launch
                    lastThrowCatch.value = caught
                    WidgetUpdater.refresh(context)
                    if (!throwing.compareAndSet(expect = false, update = true)) return@launch
                    try {
                        AppMatrix.playCatch(context, caught)
                    } finally {
                        throwing.value = false
                    }
                } finally {
                    onDone()
                }
            }
        }

        /**
         * Hidden setting: Darkrai comes in a nightmare right now, whatever the hour, to try it out
         * (see [Nightmare]). With the phone in use the toy is off, so it goes the way the toy leaves it.
         */
        fun forceNightmare(context: Context) {
            val service = instance
            if (service?.glyphMatrixManager != null) {
                service.coroutineScope?.launch(Dispatchers.Main) { service.addNightmare(test = true) }
                return
            }
            val app = context.applicationContext
            CatchRecorder.scope.launch {
                val darkrai = Pokemon.DARKRAI.id
                val spawn = PersistentSpawn(
                    pokemonId = darkrai,
                    poolName = Nightmare.POOL,
                    isSpecial = false,
                    isConditional = true,
                    screenOffDurationMinutes = 0,
                    isShiny = Revival.rollShiny(PokemonDatabase.getInstance(app), PreferencesManager(app), darkrai)
                )
                updateSavedQueue(app) { queue -> listOf(spawn) + queue.filterNot { it.poolName == Nightmare.POOL } }
                WidgetUpdater.refresh(app)
                NightmareNotification.show(app)
                AppMatrix.playNightmare(app, spawn)
            }
        }

        /** "Flee": the first Pokémon waiting goes away uncaught, unless it's one to keep (see [isKeeper]). */
        fun fleeOne(context: Context, from: String, onDone: () -> Unit = {}) {
            PreferencesManager(context).dailyStats.bump("flee_$from")
            val service = instance
            val serviceScope = service?.coroutineScope
            if (service != null && serviceScope != null) {
                serviceScope.launch {
                    try {
                        service.fleeFirst()
                    } finally {
                        onDone()
                    }
                }
                return
            }
            CatchRecorder.scope.launch {
                try {
                    savedQueueMutex.withLock {
                        val queue = readSavedQueue(context)
                        if (queue.firstOrNull()?.isKeeper != false) return@withLock
                        writeSavedQueue(context, queue.drop(1))
                        PreferencesManager(context).addFlee(queue.first().pokemonId)
                    }
                    WidgetUpdater.refresh(context)
                } finally {
                    onDone()
                }
            }
        }

        /**
         * Redraws the Glyph Matrix after the companion or what to show without Pokémon changes,
         * instead of waiting for the next minute.
         */
        /** Tries the legendary compass on the Glyph Matrix for a few seconds. False if the toy isn't running. */
        fun previewCompass(): Boolean {
            val service = instance ?: return false
            service.coroutineScope?.launch { withContext(Dispatchers.Main) { service.previewCompass() } }
                ?: return false
            return true
        }

        fun refreshIdleDisplay() {
            val service = instance ?: return
            service.coroutineScope?.launch {
                service.gameplayContext.trainer.refresh()
                withContext(Dispatchers.Main) { service.updateGlyphMatrix() }
            }
        }
        private const val SLEEP_BONUS_DURATION_MILLIS = 24L * 60 * 60 * 1000

        // 25×25 on the Phone (3), 13×13 on the Phone (4a) Pro
        private val GLYPH_MATRIX_SIZE = GlyphDevice.matrixSize
        private val GLYPH_MATRIX_CENTER = GLYPH_MATRIX_SIZE / 2
        private const val LOWER_BRIGHTNESS_FACTOR = 0.6f
        private const val COMPASS_PREVIEW_MS = 30_000L
        private const val COMPANION_BRIGHTNESS = 0.45f
        private const val DOT_BLINK_MS = 600L
        private const val WAKE_LOCK_TIMEOUT_MS = 6000L
        private const val WAKE_LOCK_TAG = "GlyphCatch:Animation"

        private const val TRAINING_EXP_PER_MINUTE = 3
        private const val TRAINING_EXP_BONUS_INTERVAL_MINUTES = 20
        private const val TRAINING_EXP_BONUS_AMOUNT = 90
        private const val EXP_SHARE_PERCENT = 67

        /** Shorter gaps are just the toy restarting; longer ones count up to 12 h. */
        private const val MIN_SWITCHED_OFF_MINUTES = 5
        private const val MAX_SWITCHED_OFF_MINUTES = 12 * 60

        /** Roughly how often a Pokémon appears at the usual pace (see SpawnCadenceController). */
        private const val AVERAGE_SPAWN_MINUTES = 25.0
    }
}
