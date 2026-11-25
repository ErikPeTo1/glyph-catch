package dev.equalparts.glyph_catch.data

import androidx.room.withTransaction
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What a fused Kyurem carries: the absorbed Pokémon exactly as it was, and Kyurem's own shininess. */
@Serializable
data class Fusion(val partner: CaughtPokemon, val kyuremShiny: Boolean)

/**
 * The DNA Splicers fuse Kyurem with Reshiram (White Kyurem) or Zekrom (Black Kyurem). The absorbed
 * one leaves the PC but is kept whole inside Kyurem, so splitting them gives both back as they were.
 * The fused Kyurem is only shiny when both of them are.
 */
object KyuremFusion {
    const val KYUREM = 646
    val PARTNER_FORM = mapOf(643 to "white", 644 to "black")

    private val json = Json { ignoreUnknownKeys = true }

    fun canFuse(kyurem: CaughtPokemon): Boolean = kyurem.speciesId == KYUREM && kyurem.fusedWith == null

    fun canBeAbsorbed(pokemon: CaughtPokemon): Boolean = pokemon.speciesId in PARTNER_FORM && !pokemon.isTraining

    fun fusedShiny(kyuremShiny: Boolean, partnerShiny: Boolean): Boolean = kyuremShiny && partnerShiny

    fun encode(fusion: Fusion): String = json.encodeToString(fusion)

    fun decode(kyurem: CaughtPokemon): Fusion? = kyurem.fusedWith?.let {
        runCatching { json.decodeFromString<Fusion>(it) }.getOrNull()
    }

    suspend fun fuse(
        db: PokemonDatabase,
        preferences: PreferencesManager,
        kyurem: CaughtPokemon,
        partner: CaughtPokemon
    ) {
        if (!canFuse(kyurem) || !canBeAbsorbed(partner)) return
        val form = PARTNER_FORM.getValue(partner.speciesId)
        db.withTransaction {
            val dao = db.pokemonDao()
            dao.deleteCaught(listOf(partner.id))
            dao.updateFusion(
                kyurem.id,
                form,
                encode(Fusion(partner, kyurem.isShiny)),
                fusedShiny(kyurem.isShiny, partner.isShiny)
            )
            dao.insertForm(PokedexForm(KYUREM, form))
        }
        preferences.forgetMissingPokemon(db)
    }

    /** Gives the absorbed Pokémon back, untouched, and Kyurem its own look and shininess. */
    suspend fun split(db: PokemonDatabase, kyurem: CaughtPokemon) {
        val fusion = decode(kyurem) ?: return
        db.withTransaction {
            val dao = db.pokemonDao()
            dao.insertAllCaught(listOf(fusion.partner))
            dao.updateFusion(kyurem.id, "normal", null, fusion.kyuremShiny)
        }
    }
}
