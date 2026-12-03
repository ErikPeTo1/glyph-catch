package dev.equalparts.glyph_catch.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import dev.equalparts.glyph_catch.R
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * How close a Pokémon is to its trainer, from 0 to 255 like in the main games. It only goes up:
 * keeping it in the team, training it and leveling it up.
 */
object FriendshipRules {
    const val MAX = 255
    const val CAUGHT = 70
    const val HATCHED = 120
    const val EVOLVES_AT = 220

    const val TEAM_PER_DAY = 2
    const val LEFTOVERS_PER_DAY = 2
    const val LEFTOVERS_PER_LEVEL = 1
    const val TRAINING_MINUTES_PER_POINT = 60
    const val TRAINING_POINTS_PER_DAY = 6

    /** From this much on, a Pokémon trains a little harder for you. */
    const val EXP_BONUS_FROM = 200
    const val EXP_BONUS_PERCENT = 10

    /** 0–4 hearts every 50 points, and the fifth only at the very top. */
    fun hearts(friendship: Int): Int = if (friendship >= MAX) 5 else (friendship / 50).coerceIn(0, 4)

    /** Like in the games, each level counts a little less once a Pokémon already loves you. */
    fun levelUpGain(friendship: Int): Int = if (friendship >= EXP_BONUS_FROM) 2 else 3

    /** Holding Leftovers, each level counts one more; holding a Soothe Bell, half again. */
    fun afterLevelUps(friendship: Int, levels: Int, held: Item? = null): Int {
        val extra = if (held == Item.LEFTOVERS) LEFTOVERS_PER_LEVEL else 0
        return (0 until levels.coerceAtLeast(0)).fold(friendship) { value, _ ->
            add(value, withHeldBonus(levelUpGain(value) + extra, held, Item.SOOTHE_BELL))
        }
    }

    fun add(friendship: Int, amount: Int): Int = (friendship + amount).coerceIn(0, MAX)

    fun withExpBonus(friendship: Int, exp: Int): Int =
        if (friendship >= EXP_BONUS_FROM) exp + exp * EXP_BONUS_PERCENT / 100 else exp

    /** What the friendship checker in the games would say. */
    @StringRes
    fun phrase(friendship: Int): Int = when (hearts(friendship)) {
        0 -> R.string.friendship_0
        1 -> R.string.friendship_1
        2 -> R.string.friendship_2
        3 -> R.string.friendship_3
        4 -> R.string.friendship_4
        else -> R.string.friendship_5
    }
}

/**
 * Day or night, for evolutions like Espeon and Umbreon: between sunrise and sunset where the
 * player is when live weather knows them ([SunTimes]), from 6:00 to 19:59 otherwise.
 */
enum class DayTime {
    DAY,
    NIGHT;

    companion object {
        fun at(time: LocalTime, sun: Pair<Int, Int>? = SunTimes.current): DayTime {
            val minutes = time.hour * 60 + time.minute
            val day = if (sun != null) minutes >= sun.first && minutes < sun.second else time.hour in 6..19
            return if (day) DAY else NIGHT
        }

        fun now(): DayTime = at(LocalTime.now())
    }
}

/** Today's sunrise and sunset (minutes of the day) where the player is, from live weather. */
object SunTimes {
    @Volatile
    var current: Pair<Int, Int>? = null
        private set

    fun load(prefs: PreferencesManager) {
        val sunrise = prefs.sunriseMinutes
        val sunset = prefs.sunsetMinutes
        current = if (sunrise >= 0 && sunset > sunrise) sunrise to sunset else null
    }

    fun save(prefs: PreferencesManager, sunrise: Int, sunset: Int) {
        prefs.sunriseMinutes = sunrise
        prefs.sunsetMinutes = sunset
        load(prefs)
    }

    fun forget(prefs: PreferencesManager) {
        if (prefs.sunriseMinutes >= 0) save(prefs, -1, -1) else current = null
    }
}

/**
 * Keeps the daily limits: whether the team got its daily bonus and how long each one trained
 * today. Starts over every day.
 */
class FriendshipDaily(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Serializable
    private data class Day(
        val date: String,
        val team: Set<String> = emptySet(),
        val held: Set<String> = emptySet(),
        val trainingMinutes: Map<String, Int> = emptyMap()
    )

    private fun today(): Day {
        val date = LocalDate.now().toString()
        val saved = prefs.getString(KEY_DAY, null)
            ?.let { runCatching { json.decodeFromString<Day>(it) }.getOrNull() }
        return saved?.takeIf { it.date == date } ?: Day(date)
    }

    private fun save(day: Day) = prefs.edit { putString(KEY_DAY, json.encodeToString(day)) }

    /** The team members that haven't had today's bonus yet, marked as done. */
    @Synchronized
    fun takeTeamBonus(team: List<String>): List<String> {
        val day = today()
        val due = team.filter { it !in day.team }
        if (due.isNotEmpty()) save(day.copy(team = day.team + due))
        return due
    }

    /** Pokémon holding Leftovers that haven't had today's bonus yet, marked as done. */
    @Synchronized
    fun takeHeldBonus(holders: List<String>): List<String> {
        val day = today()
        val due = holders.filter { it !in day.held }
        if (due.isNotEmpty()) save(day.copy(held = day.held + due))
        return due
    }

    /** Counts a minute of training; returns `true` when it completes a point under today's limit. */
    @Synchronized
    fun trainMinute(pokemonId: String): Boolean = trainMinutes(pokemonId, 1) > 0

    /** [count] minutes of training at once; returns the friendship points they earn. */
    fun trainMinutes(pokemonId: String, count: Int): Int {
        val day = today()
        val before = day.trainingMinutes[pokemonId] ?: 0
        val after = before + count
        save(day.copy(trainingMinutes = day.trainingMinutes + (pokemonId to after)))
        val maxMinutes = FriendshipRules.TRAINING_MINUTES_PER_POINT * FriendshipRules.TRAINING_POINTS_PER_DAY
        return minOf(after, maxMinutes) / FriendshipRules.TRAINING_MINUTES_PER_POINT -
            minOf(before, maxMinutes) / FriendshipRules.TRAINING_MINUTES_PER_POINT
    }

    private companion object {
        const val PREFS_NAME = "friendship_daily"
        const val KEY_DAY = "day"
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** Gives the team its daily bonus for being together, and Leftovers theirs. */
suspend fun creditTeamFriendship(context: Context, db: PokemonDatabase) {
    val preferences = PreferencesManager(context)
    val dao = db.pokemonDao()
    val team = preferences.team.filter { dao.getCaughtPokemon(it) != null }
    val daily = FriendshipDaily(context)
    daily.takeTeamBonus(team).forEach { id ->
        val held = dao.getCaughtPokemon(id)?.let { HeldItems.of(it) }
        dao.addFriendship(id, withHeldBonus(FriendshipRules.TEAM_PER_DAY, held, Item.SOOTHE_BELL))
    }
    // Leftovers work wherever the Pokémon is, team or not
    daily.takeHeldBonus(dao.getHolderIds(Item.LEFTOVERS.ordinal))
        .forEach { dao.addFriendship(it, FriendshipRules.LEFTOVERS_PER_DAY) }
}
