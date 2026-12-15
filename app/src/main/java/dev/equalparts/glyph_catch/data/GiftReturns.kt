package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.gameplay.CatchRecorder
import dev.equalparts.glyph_catch.gameplay.PersistentSpawn
import dev.equalparts.glyph_catch.gameplay.spawner.BIRCH_POOL

/**
 * Erik's Eevee and Birch's Poochyena come back once if they're let go: [DAYS_AWAY] days after the
 * game notices they're gone, Ada calls with them. Never shiny, since there's no telling whether the
 * one let go was.
 */
object GiftReturns {
    const val DAYS_AWAY = 4
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

    enum class Gift(val pool: String, val species: Int) {
        EEVEE(NpcEvents.GIFT_POOL, 133),
        POOCHYENA(BIRCH_POOL, 261)
    }

    /** When it went missing (0 while it's here, or once it can't come back). */
    internal fun missingSince(had: Boolean, returned: Boolean, present: Boolean, since: Long, now: Long): Long = when {
        !had || returned || present -> 0L
        since == 0L -> now
        else -> since
    }

    internal fun isDue(since: Long, now: Long): Boolean = since > 0 && now - since >= DAYS_AWAY * DAY_MILLIS

    /** The gifts Ada should bring back now; also notes when each one went missing. */
    suspend fun due(db: PokemonDatabase, preferences: PreferencesManager, now: Long): List<Gift> {
        val pools = db.pokemonDao().getAllCaught().mapNotNullTo(HashSet()) { it.spawnPoolName }
        return Gift.entries.filter { gift ->
            val present = gift.pool in pools
            // The Poochyena counts once it's been caught; a Poochyena still in the PC from before counts too
            if (present && gift == Gift.POOCHYENA) preferences.birchPoochyenaCaught = true
            val had = if (gift == Gift.EEVEE) preferences.eeveeGiftReceived else preferences.birchPoochyenaCaught
            val since =
                missingSince(
                    had,
                    preferences.giftReturned(gift.pool),
                    present,
                    preferences.giftMissingSince(gift.pool),
                    now
                )
            preferences.setGiftMissingSince(gift.pool, since)
            isDue(since, now)
        }
    }

    /** Hands it back, at the usual level for its species and never shiny. */
    suspend fun bringBack(db: PokemonDatabase, preferences: PreferencesManager, gift: Gift): CaughtPokemon {
        preferences.setGiftReturned(gift.pool)
        preferences.setGiftMissingSince(gift.pool, 0L)
        return CatchRecorder.record(
            db,
            preferences,
            PersistentSpawn(
                pokemonId = gift.species,
                poolName = gift.pool,
                isSpecial = false,
                isConditional = false,
                screenOffDurationMinutes = 0
            ),
            canSpawn = spawnFilter(db, preferences)
        )
    }
}
