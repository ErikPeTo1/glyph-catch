package dev.equalparts.glyph_catch.data

import androidx.room.withTransaction
import dev.equalparts.glyph_catch.gameplay.LevelCalculator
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
        val fused = db.withTransaction {
            val dao = db.pokemonDao()
            val freshKyurem = dao.getCaughtPokemon(kyurem.id) ?: return@withTransaction false
            val freshPartner = dao.getCaughtPokemon(partner.id) ?: return@withTransaction false
            if (!canFuse(freshKyurem) || !canBeAbsorbed(freshPartner)) return@withTransaction false
            val form = PARTNER_FORM[freshPartner.speciesId] ?: return@withTransaction false
            if (dao.deleteCaught(listOf(freshPartner.id)) == 0) return@withTransaction false
            dao.updateFusion(
                freshKyurem.id,
                form,
                encode(Fusion(freshPartner, freshKyurem.isShiny)),
                fusedShiny(freshKyurem.isShiny, freshPartner.isShiny)
            )
            dao.insertForm(PokedexForm(KYUREM, form))
            true
        }
        if (fused) preferences.forgetMissingPokemon(db)
    }

    /**
     * A Kyurem at level 100 has no use for Exp., so while fused the absorbed one takes it and comes
     * out stronger. Returns the updated fusion, or `null` when Kyurem keeps the Exp. itself.
     */
    fun withPartnerExp(kyurem: CaughtPokemon, exp: Int): String? {
        if (kyurem.level < LevelCalculator.MAX_LEVEL) return null
        val fusion = decode(kyurem) ?: return null
        val partner = fusion.partner
        val result = LevelCalculator.expResult(partner.level, partner.exp, exp) ?: return null
        return encode(fusion.copy(partner = partner.copy(level = result.level, exp = result.exp)))
    }

    /** Gives the absorbed Pokémon back, untouched, and Kyurem its own look and shininess. */
    suspend fun split(db: PokemonDatabase, kyurem: CaughtPokemon) {
        db.withTransaction {
            val dao = db.pokemonDao()
            val fresh = dao.getCaughtPokemon(kyurem.id) ?: return@withTransaction
            val fusion = decode(fresh) ?: return@withTransaction
            dao.insertAllCaught(listOf(fusion.partner))
            dao.updateFusion(fresh.id, "normal", null, fusion.kyuremShiny)
        }
    }
}
