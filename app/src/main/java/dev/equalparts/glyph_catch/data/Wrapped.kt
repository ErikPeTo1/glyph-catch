package dev.equalparts.glyph_catch.data

import android.content.Context
import androidx.annotation.ArrayRes
import dev.equalparts.glyph_catch.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

enum class WrappedCardKind {
    INTRO,
    TOTAL,
    COLLECTION,
    SHINIES,
    RAREST,
    OBSESSION,
    HOURS,
    STREAK,
    COMPANION,
    TEAM,
    RELEASED,
    SUMMARY
}

/**
 * One full-screen card of the Wrapped. Only game stats: no player name, nicknames or device.
 */
data class WrappedCard(
    val label: String,
    val value: String,
    val subject: String? = null,
    val phrase: String,
    val sprites: List<WrappedLog.Buddy> = emptyList(),
    /** The line for the summary card; null keeps it out. */
    val summary: Pair<String, String>? = null,
    val kind: WrappedCardKind = WrappedCardKind.INTRO
)

enum class Tier { LOW, MID, HIGH }

fun tier(value: Int, mid: Int, high: Int): Tier = when {
    value >= high -> Tier.HIGH
    value >= mid -> Tier.MID
    else -> Tier.LOW
}

/** The most days in a row in [days]. */
fun longestStreak(days: Set<LocalDate>): Int {
    var best = 0
    days.filter { it.minusDays(1) !in days }.forEach { start ->
        var length = 1
        while (start.plusDays(length.toLong()) in days) length++
        best = maxOf(best, length)
    }
    return best
}

/** How rare a catch was: legendary 4, then the rarity of its pool. */
fun rarityRank(pokemon: CaughtPokemon): Int = when {
    pokemon.speciesId in LEGENDARY_SPECIES -> 4
    pokemon.spawnPoolName == "Very Rare" -> 3
    pokemon.spawnPoolName == "Rare" -> 2
    pokemon.spawnPoolName == "Uncommon" -> 1
    else -> 0
}

object Wrapped {
    /** December shows this year; January still shows the one that just ended. */
    fun currentYear(today: LocalDate = LocalDate.now()): Int = if (today.monthValue == 1) today.year - 1 else today.year

    suspend fun cards(
        context: Context,
        db: PokemonDatabase,
        preferences: PreferencesManager,
        year: Int,
        random: Random
    ): List<WrappedCard> {
        val dao = db.pokemonDao()
        val zone = ZoneId.systemDefault()
        fun dateOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val inYear = dao.getAllCaught().filter { dateOf(it.caughtAt).year == year }
        val log = WrappedLog.year(preferences.wrappedLog, year)
        // Before the log's first full year, the all-time counters are the closest thing to "this year"
        val fullYear = year >= WrappedLog.FIRST_FULL_YEAR
        val catches = if (fullYear) log.catches else preferences.catchCounts
        val total = catches.values.sum()
        if (total == 0 && inYear.isEmpty()) return emptyList()

        val res = context.resources
        val phrases = Phrases(context, random)
        val rarityNames = res.getStringArray(R.array.wrapped_rarity_names)
        val dateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        fun shortDate(date: LocalDate) = date.format(dateFormatter).removeSuffix(".")

        val cards = mutableListOf<WrappedCard>()
        cards += WrappedCard(
            label = "GLYPH CATCH WRAPPED",
            value = "$year",
            phrase = phrases.intro(),
            kind = WrappedCardKind.INTRO
        )

        cards += WrappedCard(
            label = context.getString(R.string.wrapped_label_catches),
            value = "$total",
            phrase = phrases.pick(Phrases.TOTAL, tier(total, 100, 500), total),
            summary = context.getString(R.string.wrapped_summary_catches) to "$total",
            kind = WrappedCardKind.TOTAL
        )

        val owned = dao.getUniqueSpeciesCount()
        cards += WrappedCard(
            label = context.getString(R.string.wrapped_label_collection),
            value = "$owned/${Pokemon.POKEDEX_SIZE}",
            phrase = phrases.pick(Phrases.COLLECTION, tier(owned, 150, 400), owned),
            summary = context.getString(R.string.wrapped_summary_collection) to "$owned/${Pokemon.POKEDEX_SIZE}",
            kind = WrappedCardKind.COLLECTION
        )

        val shinies = inYear.filter { it.isShiny }.sortedBy { it.caughtAt }
        val firstShiny = shinies.firstOrNull()
        cards += WrappedCard(
            label = context.getString(R.string.wrapped_label_shinies),
            value = "${shinies.size}",
            subject = firstShiny?.let {
                context.getString(R.string.wrapped_first_shiny, nameOf(it.speciesId), shortDate(dateOf(it.caughtAt)))
            },
            phrase = phrases.pick(Phrases.SHINIES, tier(shinies.size, 2, 6), shinies.size),
            sprites = listOfNotNull(firstShiny?.buddy()),
            summary = context.getString(R.string.wrapped_summary_shinies) to "${shinies.size}",
            kind = WrappedCardKind.SHINIES
        )

        inYear.maxWithOrNull(compareBy<CaughtPokemon> { rarityRank(it) }.thenByDescending { it.caughtAt })
            ?.let { rarest ->
                val rank = rarityRank(rarest)
                val name = nameOf(rarest.speciesId)
                val rarity = rarityNames[rank.coerceIn(rarityNames.indices)]
                val date = shortDate(dateOf(rarest.caughtAt))
                cards += WrappedCard(
                    label = context.getString(R.string.wrapped_label_rarest),
                    value = name,
                    subject = "$rarity · $date",
                    phrase = phrases.pick(Phrases.RAREST, tier(rank, 2, 4), rank, name),
                    sprites = listOf(rarest.buddy()),
                    kind = WrappedCardKind.RAREST
                )
            }

        catches.maxByOrNull { it.value }?.let { (species, count) ->
            val name = nameOf(species)
            cards += WrappedCard(
                label = context.getString(R.string.wrapped_label_obsession),
                value = "x$count",
                subject = name,
                phrase = phrases.pick(Phrases.OBSESSION, tier(count, 10, 30), count, name),
                sprites = listOf(WrappedLog.Buddy(species)),
                summary = context.getString(R.string.wrapped_summary_obsession) to "$name x$count",
                kind = WrappedCardKind.OBSESSION
            )
        }

        val minutes = if (fullYear) log.minutes else preferences.dailyStats.total(Stat.MINUTES)
        val hours = minutes / 60
        val hoursText = context.getString(R.string.wrapped_hours_value, hours)
        cards += WrappedCard(
            label = context.getString(R.string.wrapped_label_hours),
            value = hoursText,
            phrase = phrases.pick(Phrases.HOURS, tier(hours, 50, 300), hours),
            summary = context.getString(R.string.wrapped_summary_hours) to hoursText,
            kind = WrappedCardKind.HOURS
        )

        val streak = longestStreak(catchDays(preferences, inYear.map { dateOf(it.caughtAt) }, log, year))
        val streakText = context.getString(R.string.wrapped_days_value, streak)
        cards += WrappedCard(
            label = context.getString(R.string.wrapped_label_streak),
            value = streakText,
            phrase = phrases.pick(Phrases.STREAK, tier(streak, 5, 20), streak),
            summary = context.getString(R.string.wrapped_summary_streak) to streakText,
            kind = WrappedCardKind.STREAK
        )

        val since = if (fullYear) null else context.getString(R.string.wrapped_since_december)
        log.companion.values.maxByOrNull { it.minutes }?.takeIf { it.minutes >= 60 }?.let { buddy ->
            val name = nameOf(buddy.members.first().species)
            val h = buddy.minutes / 60
            cards += WrappedCard(
                label = context.getString(R.string.wrapped_label_companion),
                value = context.getString(R.string.wrapped_hours_value, h),
                subject = listOfNotNull(name, since).joinToString(" · "),
                phrase = phrases.pick(Phrases.COMPANION, tier(h, 24, 200), h, name),
                sprites = buddy.members,
                summary = context.getString(R.string.wrapped_summary_companion) to name,
                kind = WrappedCardKind.COMPANION
            )
        }

        log.team.values.maxByOrNull { it.minutes }?.takeIf { it.minutes >= 60 }?.let { team ->
            val h = team.minutes / 60
            cards += WrappedCard(
                label = context.getString(R.string.wrapped_label_team),
                value = context.getString(R.string.wrapped_hours_value, h),
                subject = since,
                phrase = phrases.pick(Phrases.TEAM, tier(h, 24, 200), h),
                sprites = team.members,
                kind = WrappedCardKind.TEAM
            )
        }

        val released = if (fullYear) log.released else preferences.releasedCount
        cards += WrappedCard(
            label = context.getString(R.string.wrapped_label_released),
            value = "$released",
            phrase = phrases.pick(Phrases.RELEASED, tier(released, 20, 150), released),
            summary = context.getString(R.string.wrapped_summary_released) to "$released",
            kind = WrappedCardKind.RELEASED
        )

        return cards
    }

    private fun catchDays(
        preferences: PreferencesManager,
        caught: List<LocalDate>,
        log: WrappedLog.Year,
        year: Int
    ): Set<LocalDate> {
        val days = caught.toMutableSet()
        log.days.forEach { days += LocalDate.ofYearDay(year, it) }
        // The daily stats keep the last 40 days, released Pokémon included
        val today = LocalDate.now()
        generateSequence(today.minusDays(40)) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }
            .filter { it.year == year && preferences.dailyStats.get(Stat.CATCHES, it) > 0 }
            .forEach { days += it }
        return days
    }

    private fun nameOf(species: Int) = Pokemon[species]?.displayName ?: "???"
    private fun CaughtPokemon.buddy() = WrappedLog.Buddy(speciesId, isShiny, form)
}

/**
 * Cheeky lines by how good the number is. One is picked at random per card each time the
 * Wrapped opens, so the saved image matches the screen. {n} = the number, {s} = the species.
 */
private class Phrases(private val context: Context, private val random: Random) {
    fun intro() = array(R.array.wrapped_intro).random(random)

    fun pick(table: Map<Tier, Int>, tier: Tier, n: Int, s: String = "") =
        array(table.getValue(tier)).random(random).replace("{n}", "$n").replace("{s}", s)

    private fun array(@ArrayRes id: Int): Array<String> = context.resources.getStringArray(id)

    companion object {
        val TOTAL = mapOf(
            Tier.LOW to R.array.wrapped_total_low,
            Tier.MID to R.array.wrapped_total_mid,
            Tier.HIGH to R.array.wrapped_total_high
        )
        val COLLECTION = mapOf(
            Tier.LOW to R.array.wrapped_collection_low,
            Tier.MID to R.array.wrapped_collection_mid,
            Tier.HIGH to R.array.wrapped_collection_high
        )
        val SHINIES = mapOf(
            Tier.LOW to R.array.wrapped_shinies_low,
            Tier.MID to R.array.wrapped_shinies_mid,
            Tier.HIGH to R.array.wrapped_shinies_high
        )
        val RAREST = mapOf(
            Tier.LOW to R.array.wrapped_rarest_low,
            Tier.MID to R.array.wrapped_rarest_mid,
            Tier.HIGH to R.array.wrapped_rarest_high
        )
        val OBSESSION = mapOf(
            Tier.LOW to R.array.wrapped_obsession_low,
            Tier.MID to R.array.wrapped_obsession_mid,
            Tier.HIGH to R.array.wrapped_obsession_high
        )
        val HOURS = mapOf(
            Tier.LOW to R.array.wrapped_hours_low,
            Tier.MID to R.array.wrapped_hours_mid,
            Tier.HIGH to R.array.wrapped_hours_high
        )
        val STREAK = mapOf(
            Tier.LOW to R.array.wrapped_streak_low,
            Tier.MID to R.array.wrapped_streak_mid,
            Tier.HIGH to R.array.wrapped_streak_high
        )
        val COMPANION = mapOf(
            Tier.LOW to R.array.wrapped_companion_low,
            Tier.MID to R.array.wrapped_companion_mid,
            Tier.HIGH to R.array.wrapped_companion_high
        )
        val TEAM = mapOf(
            Tier.LOW to R.array.wrapped_team_low,
            Tier.MID to R.array.wrapped_team_mid,
            Tier.HIGH to R.array.wrapped_team_high
        )
        val RELEASED = mapOf(
            Tier.LOW to R.array.wrapped_released_low,
            Tier.MID to R.array.wrapped_released_mid,
            Tier.HIGH to R.array.wrapped_released_high
        )
    }
}
