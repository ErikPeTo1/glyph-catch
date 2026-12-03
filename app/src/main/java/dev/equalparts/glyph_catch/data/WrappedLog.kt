package dev.equalparts.glyph_catch.data

import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What the player did each year, for the Wrapped: minutes with each companion and each team,
 * catches by species, days with catches and releases. It only lives in the main preferences
 * (so local backups keep it); it's never sent anywhere.
 */
object WrappedLog {
    /** The first year counted from January 1st; earlier ones fall back to the all-time counters. */
    const val FIRST_FULL_YEAR = 2027

    @Serializable
    data class Buddy(val species: Int, val shiny: Boolean = false, val form: String? = null)

    @Serializable
    data class Timed(val members: List<Buddy>, val minutes: Int = 0)

    @Serializable
    data class Year(
        /** By caught id, so two of the same species count apart. */
        val companion: Map<String, Timed> = emptyMap(),
        /** By the team's sorted caught ids. */
        val team: Map<String, Timed> = emptyMap(),
        val minutes: Int = 0,
        val catches: Map<Int, Int> = emptyMap(),
        /** Days of the year with a catch. */
        val days: Set<Int> = emptySet(),
        val released: Int = 0
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()

    fun parse(raw: String?): Map<Int, Year> =
        raw?.let { runCatching { json.decodeFromString<Map<Int, Year>>(it) }.getOrNull() }.orEmpty()

    fun year(raw: String?, year: Int): Year = parse(raw)[year] ?: Year()

    /** Minutes face down, given to the companion (or training partner) and the team of that moment. */
    fun withMinutes(
        raw: String?,
        companion: CaughtPokemon?,
        team: List<CaughtPokemon>,
        minutes: Int,
        date: LocalDate = LocalDate.now()
    ): String = update(raw, date.year) { year ->
        year.copy(
            minutes = year.minutes + minutes,
            companion = companion?.let { year.companion.plusTime(it.id, listOf(it.buddy()), minutes) }
                ?: year.companion,
            team = if (team.isEmpty()) {
                year.team
            } else {
                year.team.plusTime(team.map { it.id }.sorted().joinToString(","), team.map { it.buddy() }, minutes)
            }
        )
    }

    fun withCatch(raw: String?, speciesId: Int, date: LocalDate = LocalDate.now()): String =
        update(raw, date.year) { year ->
            year.copy(
                catches = year.catches + (speciesId to (year.catches[speciesId] ?: 0) + 1),
                days = year.days + date.dayOfYear
            )
        }

    fun withReleased(raw: String?, count: Int, date: LocalDate = LocalDate.now()): String =
        update(raw, date.year) { it.copy(released = it.released + count) }

    /** Reads and writes under one lock: the minute tick and a catch can land at the same time. */
    fun edit(preferences: PreferencesManager, change: (String?) -> String) {
        synchronized(lock) { preferences.wrappedLog = change(preferences.wrappedLog) }
    }

    suspend fun recordMinutes(db: PokemonDatabase, preferences: PreferencesManager, minutes: Int) {
        val dao = db.pokemonDao()
        val companion = preferences.companionId?.let { dao.getCaughtPokemon(it) } ?: dao.getActiveTrainingPartner()
        val team = preferences.team.mapNotNull { dao.getCaughtPokemon(it) }
        edit(preferences) { withMinutes(it, companion, team, minutes) }
    }

    private fun update(raw: String?, year: Int, change: (Year) -> Year): String {
        val all = parse(raw)
        return json.encodeToString(all + (year to change(all[year] ?: Year())))
    }

    // The members are refreshed each time, so an evolved companion shows as what it is now
    private fun Map<String, Timed>.plusTime(key: String, members: List<Buddy>, minutes: Int) =
        this + (key to Timed(members, (this[key]?.minutes ?: 0) + minutes))

    private fun CaughtPokemon.buddy() = Buddy(speciesId, isShiny, form)
}
