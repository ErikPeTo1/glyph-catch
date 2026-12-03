package dev.equalparts.glyph_catch.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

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
    val summary: Pair<String, String>? = null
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

        val phrases = Phrases(random)
        val cards = mutableListOf<WrappedCard>()
        cards += WrappedCard(label = "GLYPH CATCH WRAPPED", value = "$year", phrase = phrases.intro())

        cards += WrappedCard(
            label = "CAPTURAS",
            value = "$total",
            phrase = phrases.pick(Phrases.TOTAL, tier(total, 100, 500), total),
            summary = "Capturas" to "$total"
        )

        val owned = dao.getUniqueSpeciesCount()
        cards += WrappedCard(
            label = "COLECCIÓN",
            value = "$owned/${Pokemon.POKEDEX_SIZE}",
            phrase = phrases.pick(Phrases.COLLECTION, tier(owned, 150, 400), owned),
            summary = "Colección" to "$owned/${Pokemon.POKEDEX_SIZE}"
        )

        val shinies = inYear.filter { it.isShiny }.sortedBy { it.caughtAt }
        val firstShiny = shinies.firstOrNull()
        cards += WrappedCard(
            label = "SHINIES",
            value = "${shinies.size}",
            subject = firstShiny?.let { "El primero: ${nameOf(it.speciesId)}, ${shortDate(dateOf(it.caughtAt))}" },
            phrase = phrases.pick(Phrases.SHINIES, tier(shinies.size, 2, 6), shinies.size),
            sprites = listOfNotNull(firstShiny?.buddy()),
            summary = "Shinies" to "${shinies.size}"
        )

        inYear.maxWithOrNull(compareBy<CaughtPokemon> { rarityRank(it) }.thenByDescending { it.caughtAt })
            ?.let { rarest ->
                val rank = rarityRank(rarest)
                val name = nameOf(rarest.speciesId)
                cards += WrappedCard(
                    label = "LA MÁS RARA",
                    value = name,
                    subject = "${RARITY_NAMES[rank]} · ${shortDate(dateOf(rarest.caughtAt))}",
                    phrase = phrases.pick(Phrases.RAREST, tier(rank, 2, 4), rank, name),
                    sprites = listOf(rarest.buddy())
                )
            }

        catches.maxByOrNull { it.value }?.let { (species, count) ->
            val name = nameOf(species)
            cards += WrappedCard(
                label = "TU OBSESIÓN",
                value = "x$count",
                subject = name,
                phrase = phrases.pick(Phrases.OBSESSION, tier(count, 10, 30), count, name),
                sprites = listOf(WrappedLog.Buddy(species)),
                summary = "Obsesión" to "$name x$count"
            )
        }

        val minutes = if (fullYear) log.minutes else preferences.dailyStats.total(Stat.MINUTES)
        val hours = minutes / 60
        cards += WrappedCard(
            label = "BOCA ABAJO",
            value = "$hours h",
            phrase = phrases.pick(Phrases.HOURS, tier(hours, 50, 300), hours),
            summary = "Boca abajo" to "$hours h"
        )

        val streak = longestStreak(catchDays(preferences, inYear.map { dateOf(it.caughtAt) }, log, year))
        cards += WrappedCard(
            label = "RACHA",
            value = "$streak días",
            phrase = phrases.pick(Phrases.STREAK, tier(streak, 5, 20), streak),
            summary = "Racha" to "$streak días"
        )

        val since = if (fullYear) null else "desde diciembre"
        log.companion.values.maxByOrNull { it.minutes }?.takeIf { it.minutes >= 60 }?.let { buddy ->
            val name = nameOf(buddy.members.first().species)
            val h = buddy.minutes / 60
            cards += WrappedCard(
                label = "TU COLEGA",
                value = "$h h",
                subject = listOfNotNull(name, since).joinToString(" · "),
                phrase = phrases.pick(Phrases.COMPANION, tier(h, 24, 200), h, name),
                sprites = buddy.members,
                summary = "Compañero" to name
            )
        }

        log.team.values.maxByOrNull { it.minutes }?.takeIf { it.minutes >= 60 }?.let { team ->
            val h = team.minutes / 60
            cards += WrappedCard(
                label = "TU EQUIPO",
                value = "$h h",
                subject = since,
                phrase = phrases.pick(Phrases.TEAM, tier(h, 24, 200), h),
                sprites = team.members
            )
        }

        val released = if (fullYear) log.released else preferences.releasedCount
        cards += WrappedCard(
            label = "ABANDONADOS",
            value = "$released",
            phrase = phrases.pick(Phrases.RELEASED, tier(released, 20, 150), released),
            summary = "Liberados" to "$released"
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

    private val RARITY_NAMES = listOf("Común", "Poco común", "Rara", "Muy rara", "Legendaria")
    private val DATE = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))

    private fun shortDate(date: LocalDate) = date.format(DATE).removeSuffix(".")
    private fun nameOf(species: Int) = Pokemon[species]?.displayName ?: "???"
    private fun CaughtPokemon.buddy() = WrappedLog.Buddy(speciesId, isShiny, form)
}

/**
 * Cheeky lines by how good the number is. One is picked at random per card each time the
 * Wrapped opens, so the saved image matches the screen. {n} = the number, {s} = the species.
 */
private class Phrases(private val random: Random) {
    fun intro() = INTRO.random(random)

    fun pick(table: Map<Tier, List<String>>, tier: Tier, n: Int, s: String = "") =
        table.getValue(tier).random(random).replace("{n}", "$n").replace("{s}", s)

    companion object {
        val INTRO = listOf(
            "Tu año boca abajo, resumido. Ponte cómodo.",
            "Han pasado cosas. Muchas, boca abajo.",
            "Agárrate, que vienen datos."
        )
        val TOTAL = mapOf(
            Tier.LOW to listOf(
                "Ánimo, campeón, que esto es una maratón.",
                "Algo es algo. El año que viene, más.",
                "Calentando motores, ¿no?"
            ),
            Tier.MID to listOf(
                "Nada mal, nada mal.",
                "{n} bichos a la saca. Respeto.",
                "Se nota que el móvil pasa tiempo boca abajo."
            ),
            Tier.HIGH to listOf(
                "{n} capturas. ¿Tú duermes?",
                "Esto ya no es un hobby, es un trabajo.",
                "Los bichos te tienen miedo."
            )
        )
        val COLLECTION = mapOf(
            Tier.LOW to listOf(
                "Queda tela, pero vas.",
                "Colección en construcción.",
                "Hay que empezar por algún sitio."
            ),
            Tier.MID to listOf(
                "Esto empieza a tener buena pinta.",
                "Coleccionista de verdad.",
                "Ya no te sorprende cualquier bicho."
            ),
            Tier.HIGH to listOf(
                "Ya casi no quedan bichos que no conozcas.",
                "Enciclopedia andante.",
                "A estas alturas los bichos te piden autógrafos."
            )
        )
        val SHINIES = mapOf(
            Tier.LOW to listOf(
                "La suerte no se compra… todavía.",
                "Los brillos se hacen de rogar.",
                "Paciencia, que el año que viene brillas."
            ),
            Tier.MID to listOf(
                "Brillas un poco.",
                "Nada mal para no hacer trampas.",
                "La suerte te mira de reojo."
            ),
            Tier.HIGH to listOf(
                "¿Has hecho un pacto con alguien?",
                "Esto es brillar y lo demás es tontería.",
                "El resto de jugadores te odia."
            )
        )
        val RAREST = mapOf(
            Tier.LOW to listOf(
                "Bueno… es lo que hay.",
                "Raro, raro, no es, pero te quiere.",
                "Algún día saldrá algo gordo."
            ),
            Tier.MID to listOf(
                "Esto no le sale a cualquiera.",
                "Lo enseñas y la gente pregunta.",
                "Un buen golpe de suerte."
            ),
            Tier.HIGH to listOf(
                "Legendario. Ni más ni menos.",
                "Esto no te sale ni en sueños… ah, que sí.",
                "Ponlo en un cuadro."
            )
        )
        val OBSESSION = mapOf(
            Tier.LOW to listOf(
                "Obsesión suave, de momento.",
                "Te gusta {s}, se nota.",
                "Empezó como un juego…"
            ),
            Tier.MID to listOf(
                "{n} {s}. ¿Está todo bien en casa?",
                "Ya le pones nombre a cada uno, ¿no?",
                "Esto ya es una relación."
            ),
            Tier.HIGH to listOf(
                "{n} {s}. Necesitas ayuda.",
                "Tienes un problema y se llama {s}.",
                "Podrías montar una granja."
            )
        )
        val HOURS = mapOf(
            Tier.LOW to listOf(
                "Ese móvil necesita más descanso.",
                "Suelta el móvil, que no muerde.",
                "El Glyph se aburre."
            ),
            Tier.MID to listOf(
                "Tu tiempo de pantalla te lo agradece.",
                "Desconectar también es jugar.",
                "Nivel zen: intermedio."
            ),
            Tier.HIGH to listOf(
                "Monje tibetano desbloqueado.",
                "Tu móvil descansa más que tú.",
                "Desintoxicación digital nivel experto."
            )
        )
        val STREAK = mapOf(
            Tier.LOW to listOf(
                "La constancia no es lo tuyo, ¿eh?",
                "Hay que darle más caña.",
                "Corta pero intensa."
            ),
            Tier.MID to listOf(
                "Disciplina de gimnasio.",
                "{n} días sin fallar. Respeto.",
                "Eso es compromiso."
            ),
            Tier.HIGH to listOf(
                "Esto ya es una religión.",
                "Ni el gimnasio te ve tanto.",
                "Imparable."
            )
        )
        val COMPANION = mapOf(
            Tier.LOW to listOf(
                "Os estáis conociendo.",
                "Una amistad que empieza.",
                "Primera cita."
            ),
            Tier.MID to listOf(
                "Inseparables.",
                "Más tiempo que con tus amigos.",
                "Esto es amor."
            ),
            Tier.HIGH to listOf(
                "Ya sois familia.",
                "{s} sabe todos tus secretos.",
                "{s} pide la custodia."
            )
        )
        val TEAM = mapOf(
            Tier.LOW to listOf(
                "Un equipo en rodaje.",
                "Todavía os estáis aprendiendo los nombres.",
                "Hay futuro."
            ),
            Tier.MID to listOf(
                "Equipazo.",
                "Se entienden sin hablar.",
                "La alineación titular."
            ),
            Tier.HIGH to listOf(
                "Equipo de leyenda.",
                "Nadie toca a este equipo.",
                "{n} horas juntos. Ni los Beatles."
            )
        )
        val RELEASED = mapOf(
            Tier.LOW to listOf(
                "Corazón de oro.",
                "Te cuesta soltar, ¿eh?",
                "Casi un santo."
            ),
            Tier.MID to listOf(
                "Sin remordimientos.",
                "Ellos no te olvidan.",
                "Por los caramelos, claro."
            ),
            Tier.HIGH to listOf(
                "Frío como el hielo.",
                "Sin pestañear.",
                "Tu PC es una puerta giratoria."
            )
        )
    }
}
