package dev.equalparts.glyph_catch.gameplay

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.Incenses
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.LEGENDARY_SPECIES
import dev.equalparts.glyph_catch.data.PokedexData
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.gameplay.spawner.GameplayContext
import dev.equalparts.glyph_catch.gameplay.spawner.MAX_REPEL_POOLS
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnResult
import dev.equalparts.glyph_catch.gameplay.spawner.SpawnRulesEngine
import dev.equalparts.glyph_catch.gameplay.spawner.WeatherProvider
import dev.equalparts.glyph_catch.gameplay.spawner.createSpawnRules
import dev.equalparts.glyph_catch.gameplay.spawner.models.SpawnPool
import dev.equalparts.glyph_catch.util.EventHelpers
import dev.equalparts.glyph_catch.widget.WidgetUpdater
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/**
 * The hidden "play while in use" setting promises Pokémon while the phone is in use, but Nothing
 * switches Glyph Toys off then. The ones missed are added when the toy comes back, when the app
 * opens and every 15 minutes in the background. Nothing happens with the setting off.
 */
object HiddenCatchUp {
    /** Same pace as the toy itself with the setting on: every 5 minutes, or 2½ with an Incense. */
    private const val SPAWN_EVERY_MILLIS = 5 * 60_000L
    private const val INCENSE_SPAWN_EVERY_MILLIS = 150_000L
    private const val SPAWN_MINUTES = 5
    private const val WORK_NAME = "hidden_catch_up"

    /**
     * Adds the spawns missed since the toy last ticked. [toyWeather] is given by the toy itself coming
     * back, which can't wait for a fresh forecast; otherwise, nothing is done while it runs, as it keeps
     * its own pace.
     */
    suspend fun run(context: Context, toyWeather: WeatherProvider? = null) = withContext(Dispatchers.IO) {
        // App open, the Worker and the toy can start it at once: the one going fills the gap and the
        // others skip it. Never wait here: the toy calls this on the main thread
        if (!running.tryLock()) return@withContext
        try {
            val app = context.applicationContext
            val preferences = PreferencesManager(app)
            if (!preferences.playWhileInUse) return@withContext
            if (toyWeather == null && PokemonGlyphToyService.isRunning) return@withContext
            val last = preferences.lastToyTickAt
            val now = System.currentTimeMillis()
            if (last == 0L) {
                preferences.lastToyTickAt = now
                return@withContext
            }
            val incense =
                Incenses.burning(PokemonDatabase.getInstance(app).activeItemDao().getAllActiveItems(now), now) != null
            val missed = ((now - last) / if (incense) INCENSE_SPAWN_EVERY_MILLIS else SPAWN_EVERY_MILLIS).toInt()
            if (missed <= 0) return@withContext

            // Rolled against a snapshot; the new ones join under the queue lock at the end, so a catch
            // from a widget meanwhile isn't undone
            val queue = PokemonGlyphToyService.readSavedQueue(app).toMutableList()
            val waiting = queue.size
            val maxSize = PokemonGlyphToyService.maxQueueSize(preferences)
            val room = maxSize - waiting
            if (room > 0) {
                val weatherProvider = toyWeather ?: WeatherProviderFactory.create(app)
                try {
                    if (toyWeather == null) weatherProvider.awaitReady()
                    val gameplay = GameplayContext(app, weatherProvider, emptyList())
                    gameplay.phone.refresh()
                    gameplay.trainer.refresh()
                    val engine = SpawnRulesEngine(
                        rules = createSpawnRules(gameplay),
                        speciesFilter = { gameplay.trainer.canSpawn(it.id) },
                        shinyMultiplier = {
                            val trainer = gameplay.trainer
                            EventHelpers.shinyMultiplier(
                                it.id,
                                trainer.catchCounts[it.id] ?: 0,
                                firstShiny = !trainer.hasShiny
                            )
                        },
                        repelled = gameplay.repels(preferences) { queue.map { it.pokemonId } },
                        skipsPool = gameplay.skipsPool()
                    )
                    val db = PokemonDatabase.getInstance(app)
                    repeat(minOf(missed, room)) {
                        val spawn = engine.spawn(SPAWN_MINUTES)
                        if (isRepelled(spawn, preferences, db, queue.map { it.pokemonId })) return@repeat
                        // Special Pokémon like Mew are one of a kind: never a second one while one waits
                        if (spawn.pool.isSpecial && queue.any { it.pokemonId == spawn.pokemon.id }) return@repeat
                        queue += PersistentSpawn(
                            pokemonId = spawn.pokemon.id,
                            poolName = spawn.pool.name,
                            isSpecial = spawn.pool.isSpecial,
                            isConditional = spawn.pool.isConditional,
                            screenOffDurationMinutes = SPAWN_MINUTES,
                            spawnedAtMillis = now,
                            isShiny = spawn.isShiny,
                            form = Forms.formFor(spawn.pokemon.id, gameplay.formConditions())
                        )
                    }
                    val added = queue.drop(waiting)
                    PokemonGlyphToyService.updateSavedQueue(app) { current ->
                        val fresh = added.filterNot { new ->
                            new.isSpecial && current.any { it.pokemonId == new.pokemonId }
                        }
                        current + fresh.take((maxSize - current.size).coerceAtLeast(0))
                    }
                } finally {
                    if (toyWeather == null) weatherProvider.close()
                }
            }
            preferences.lastToyTickAt = now
            WidgetUpdater.refresh(app)
        } finally {
            running.unlock()
        }
    }

    private val running = Mutex()

    /** Runs [run] every 15 minutes while the setting is on, the shortest Android allows. */
    fun schedule(context: Context, enabled: Boolean) {
        val work = WorkManager.getInstance(context.applicationContext)
        if (enabled) {
            work.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Worker>(15, TimeUnit.MINUTES).build()
            )
        } else {
            work.cancelUniqueWork(WORK_NAME)
        }
    }

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            PokedexData.init(applicationContext)
            EggCatchUp.run(applicationContext)
            run(applicationContext)
            return Result.success()
        }
    }
}

/**
 * The Repel keeps away species already registered; the Super Repel, those still in the PC.
 * Legendaries aren't scared off; shinies are, or a repel would be a free shiny hunt.
 */
internal suspend fun isRepelled(
    spawn: SpawnResult,
    preferences: PreferencesManager,
    db: PokemonDatabase,
    waiting: Collection<Int> = emptyList()
): Boolean {
    val id = spawn.pokemon.id
    if (id in LEGENDARY_SPECIES) return false
    return when {
        // One already waiting counts as found: without it, a new species filled the whole queue
        preferences.isRepelActive -> id in waiting || db.pokemonDao().hasPokedexEntry(id)
        preferences.isSuperRepelActive -> id in waiting || db.pokemonDao().isSpeciesOwned(id)
        else -> false
    }
}

/** [isRepelled] for the draw itself, from the species the trainer already loaded. */
/** While a Max Repel lasts, the common and uncommon pools stay away. */
internal fun GameplayContext.skipsPool(): (SpawnPool) -> Boolean = {
    it.name in MAX_REPEL_POOLS && trainer.isUsingItem(Item.MAX_REPEL)
}

internal fun GameplayContext.repels(
    preferences: PreferencesManager,
    waiting: () -> Collection<Int> = { emptyList() }
): (PokemonSpecies) -> Boolean = { species ->
    when {
        species.id in LEGENDARY_SPECIES -> false
        preferences.isRepelActive -> species.id in trainer.registeredIds || species.id in waiting()
        preferences.isSuperRepelActive -> species.id in trainer.ownedIds || species.id in waiting()
        else -> false
    }
}

/** What decides a Pokémon's form when it appears: weather and season. */
internal fun GameplayContext.formConditions(): Forms.Conditions = Forms.Conditions(
    sunny = weather.clear,
    rainy = weather.rain || weather.thunderstorm,
    snowy = weather.snow,
    season = when {
        season.winter -> "winter"
        season.summer -> "summer"
        season.autumn -> "autumn"
        else -> "spring"
    }
)
