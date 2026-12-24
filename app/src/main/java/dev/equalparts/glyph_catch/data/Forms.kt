package dev.equalparts.glyph_catch.data

import kotlin.random.Random

/**
 * Alternate forms. The first form of each species uses the regular sprite; the others have
 * their own sprites named `<prefix>_<id>_<form>`. Forms don't count separately in the Pokédex.
 */
object Forms {
    private val UNOWN = ('a'..'z').map { it.toString() } + listOf("exclamation", "question")
    private val SEASONS = listOf("spring", "summer", "autumn", "winter")
    private val CLOAKS = listOf("plant", "sandy", "trash")
    private val SEAS = listOf("west", "east")

    private val forms: Map<Int, List<String>> = mapOf(
        201 to UNOWN,
        351 to listOf("normal", "sunny", "rainy", "snowy"),
        412 to CLOAKS,
        413 to CLOAKS,
        422 to SEAS,
        423 to SEAS,
        585 to SEASONS,
        586 to SEASONS,
        DEOXYS to listOf("normal", "attack", "defense", "speed"),
        // Rotom and Deoxys change on their page (choosableForms), Genesect follows its Drive (HeldItems)
        ROTOM to listOf("normal", "heat", "wash", "frost", "fan", "mow"),
        // Kyurem fused with Reshiram or Zekrom (KyuremFusion); never like this in the wild
        646 to listOf("normal", "white", "black"),
        GENESECT to listOf("normal", "douse", "shock", "burn", "chill")
    )

    const val DEOXYS = 386
    const val ROTOM = 479
    const val GENESECT = 649

    val GENESECT_DRIVES: Map<Item, String> = linkedMapOf(
        Item.DOUSE_DRIVE to "douse",
        Item.SHOCK_DRIVE to "shock",
        Item.BURN_DRIVE to "burn",
        Item.CHILL_DRIVE to "chill"
    )

    /** In the order the clerk hands them over. */
    val ROTOM_APPLIANCES: Map<Item, String> = linkedMapOf(
        Item.MICROWAVE to "heat",
        Item.WASHING_MACHINE to "wash",
        Item.FRIDGE to "frost",
        Item.ELECTRIC_FAN to "fan",
        Item.LAWN_MOWER to "mow"
    )

    // Held in the games (Drives, one day the Griseous Orb): equipped. Used (appliances, Meteorite): choosableForms
    private val HELD_FORMS = mapOf(GENESECT to GENESECT_DRIVES)

    /**
     * The forms picked on a Pokémon's page, one Pokémon at a time: Rotom with each appliance in the Bag,
     * Deoxys with the Meteorite. Empty when there's nothing to pick from.
     */
    fun choosableForms(speciesId: Int, owned: Set<Item>): List<String> = when (speciesId) {
        ROTOM -> listOf("normal") + ROTOM_APPLIANCES.filterKeys { it in owned }.values
        DEOXYS -> if (Item.METEORITE in owned) forms.getValue(DEOXYS) else emptyList()
        else -> emptyList()
    }.takeIf { it.size > 1 }.orEmpty()

    suspend fun choose(db: PokemonDatabase, pokemon: CaughtPokemon, form: String) {
        db.pokemonDao().updateForm(pokemon.id, form)
        db.pokemonDao().insertForm(PokedexForm(pokemon.speciesId, form))
    }

    /** The look of a Pokémon whose form follows what it holds, or `null` if it has no such forms. */
    fun heldForm(speciesId: Int, held: Item?): String? = HELD_FORMS[speciesId]?.let { it[held] ?: "normal" }

    /**
     * Conditions at the moment a Pokémon appears.
     */
    data class Conditions(
        val sunny: Boolean = false,
        val rainy: Boolean = false,
        val snowy: Boolean = false,
        val season: String = "spring"
    )

    fun formsOf(speciesId: Int): List<String> = forms[speciesId].orEmpty()

    fun hasForms(speciesId: Int): Boolean = speciesId in forms

    /**
     * Picks the form of a wild Pokémon: Castform follows the weather, Deerling and Sawsbuck the
     * season, and Unown, Burmy, Wormadam, Shellos and Gastrodon are random.
     */
    fun formFor(speciesId: Int, conditions: Conditions, random: Random = Random.Default): String? = when (speciesId) {
        351 -> when {
            conditions.snowy -> "snowy"
            conditions.rainy -> "rainy"
            conditions.sunny -> "sunny"
            else -> "normal"
        }
        585, 586 -> conditions.season
        // Deoxys and Rotom change on their page, Genesect with its Drive, Kyurem by fusing
        DEOXYS, ROTOM, 646, GENESECT -> "normal"
        else -> forms[speciesId]?.random(random)
    }

    /**
     * Forms carry over when the evolution has the same forms (Burmy → Wormadam,
     * Shellos → Gastrodon, Deerling → Sawsbuck); otherwise they're dropped (Burmy → Mothim).
     */
    fun formAfterEvolution(form: String?, targetSpeciesId: Int): String? =
        form?.takeIf { it in formsOf(targetSpeciesId) }

    /**
     * Suffix for the sprite resource name, or null for the regular sprite.
     */
    fun spriteSuffix(speciesId: Int, form: String?): String? {
        val all = formsOf(speciesId)
        return form?.takeIf { it in all && it != all.first() }
    }
}
