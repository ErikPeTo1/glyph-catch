package dev.equalparts.glyph_catch.util

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.DrawableRes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.Type

/** Visual posture of a Pokémon sprite on a scenic card. */
enum class CardPosture { GROUND, SKY, FLOAT, WATER }

/**
 * Helpers for dynamically getting Pokémon sprite resources.
 */
object PokemonSpriteUtils {

    @DrawableRes
    fun getMatrixResourceId(context: Context, pokemonId: Int, form: String? = null): Int =
        find(context, "matrix", pokemonId, form)

    /** The coloured sprite; [female] picks the female look for species that have one, like Pikachu. */
    @DrawableRes
    fun getColorResourceId(
        context: Context,
        pokemonId: Int,
        shiny: Boolean = false,
        form: String? = null,
        female: Boolean = false
    ): Int {
        val prefix = if (shiny) "shiny" else "color"
        if (female) {
            identifier(context, "${prefix}_${pokemonId.toString().padStart(4, '0')}_female")
                .takeIf { it != 0 }?.let { return it }
        }
        return find(context, prefix, pokemonId, form)
    }

    @DrawableRes
    fun getSpriteResourceId(context: Context, pokemonId: Int, form: String? = null): Int {
        val resourceId = find(context, "sprite", pokemonId, form)
        return if (resourceId == 0) identifier(context, "sprite_0000") else resourceId
    }

    /**
     * Scenic backdrop for a level 100 card. Legendaries: their own `card_bg_XXXX`, else their
     * habitat. The rest: their type pair, else their primary type, else 0 (no art yet), in the
     * open-air version when the sprite flies, hovers or swims.
     */
    @DrawableRes
    fun getCardBackdropResourceId(context: Context, pokemonId: Int): Int {
        val legendary = defaultLegendaryBackdrop(pokemonId)
        if (legendary != 0) {
            val unique = identifier(context, "card_bg_${pokemonId.toString().padStart(4, '0')}")
            return if (unique != 0) unique else legendary
        }
        val species = Pokemon[pokemonId] ?: return 0
        val air = getCardPosture(pokemonId) != CardPosture.GROUND
        return typeBackdropNames(species.type1, species.type2, air)
            .firstNotNullOfOrNull { name -> identifier(context, name).takeIf { it != 0 } } ?: 0
    }

    /**
     * `card_bg_<a>_<b>` (alphabetical, so Grass/Poison and Poison/Grass share it), then `card_bg_<type1>`.
     * With [air], the `_air` versions (no ground in front) come first; the ground ones stay as a fallback.
     */
    internal fun typeBackdropNames(type1: Type, type2: Type?, air: Boolean = false): List<String> {
        val primary = "card_bg_${type1.name.lowercase()}"
        val pair = type2?.let {
            "card_bg_" + listOf(type1, type2).map { it.name.lowercase() }.sorted().joinToString("_")
        }
        val ground = listOfNotNull(pair, primary)
        return if (air) ground.map { "${it}_air" } + ground else ground
    }

    /** Default habitat backdrop for each of the 48 legendaries until its unique backdrop exists. */
    @DrawableRes
    internal fun defaultLegendaryBackdrop(pokemonId: Int): Int = when (pokemonId) {
        // Volcanic caldera: Moltres, Entei, Regirock, Groudon, Heatran, Terrakion, Reshiram
        146, 244, 377, 383, 485, 639, 643 -> R.drawable.card_bg_volcano
        // Bell Tower sunset: Zapdos, Mew, Raikou, Suicune, Ho-Oh, Latias, Latios, Rayquaza, Jirachi, Arceus, Victini,
        // Tornadus, Thundurus, Landorus
        145, 151, 243, 245, 250, 380, 381, 384, 385, 493, 494, 641, 642, 645 -> R.drawable.card_bg_bell_tower
        // Midnight rooftops & moon: Articuno, Mewtwo, Regice, Registeel, Deoxys, Dialga, Palkia, Giratina, Cresselia,
        // Darkrai, Zekrom, Kyurem, Genesect
        144, 150, 378, 379, 386, 483, 484, 487, 488, 491, 644, 646, 649 -> R.drawable.card_bg_moonlight
        // Underwater cathedral, only for those that live under the sea: Lugia, Kyogre, Phione, Manaphy
        249, 382, 489, 490 -> R.drawable.card_bg_ocean
        // Woodland shrine: Celebi, the lake trio, Regigigas, Shaymin, Cobalion, Virizion, Keldeo, Meloetta
        251, 480, 481, 482, 486, 492, 638, 640, 647, 648 -> R.drawable.card_bg_forest
        else -> 0
    }

    /**
     * How each sprite is drawn (wings spread, hovering, swimming or on its feet), so scenic cards
     * anchor feet on the ground and leave the rest in the air. Picked by eye from the Gen 5 sprites.
     */
    fun getCardPosture(pokemonId: Int, form: String? = null): CardPosture {
        if (pokemonId == 487 && form == "origin") return CardPosture.FLOAT
        if (pokemonId == 492 && form == "sky") return CardPosture.SKY
        return when (pokemonId) {
            in skyPosture -> CardPosture.SKY
            in floatPosture -> CardPosture.FLOAT
            in waterPosture -> CardPosture.WATER
            else -> CardPosture.GROUND
        }
    }

    private val skyPosture = setOf(
        12, 15, 17, 18, 21, 22, 41, 42, 49, 142, 144, 145, 146, 165, 166, 169, 176, 193, 207, 227, 249, 250,
        267, 269, 277, 278, 279, 284, 291, 329, 330, 333, 334, 380, 381, 384, 414, 468, 469, 472, 527, 528,
        567, 587, 628, 635, 637, 641, 642, 645
    )

    private val floatPosture = setOf(
        74, 81, 82, 92, 93, 109, 110, 148, 151, 187, 188, 189, 200, 201, 251, 292, 337, 338, 343, 344, 351,
        353, 354, 355, 358, 362, 374, 375, 385, 386, 415, 416, 425, 426, 429, 433, 436, 437, 455, 462, 474,
        477, 478, 479, 480, 481, 482, 488, 491, 494, 517, 518, 546, 561, 562, 577, 578, 579, 582, 583, 584,
        599, 600, 601, 602, 603, 604, 608, 609, 615, 648
    )

    private val waterPosture = setOf(
        72, 73, 116, 117, 118, 119, 120, 121, 129, 130, 131, 138, 139, 170, 171, 211, 223, 224, 226, 230,
        318, 319, 320, 321, 339, 340, 349, 350, 367, 368, 369, 370, 382, 456, 457, 458, 489, 490, 550, 592,
        593, 594
    )

    /**
     * Looks up `<prefix>_<id>_<form>`, falling back to the regular `<prefix>_<id>` sprite.
     */
    private fun find(context: Context, prefix: String, pokemonId: Int, form: String?): Int {
        val base = "${prefix}_${pokemonId.toString().padStart(4, '0')}"
        val suffix = Forms.spriteSuffix(pokemonId, form)
        if (suffix != null) {
            identifier(context, "${base}_$suffix").takeIf { it != 0 }?.let { return it }
        }
        return identifier(context, base)
    }

    @SuppressLint("DiscouragedApi")
    private fun identifier(context: Context, name: String): Int =
        context.resources.getIdentifier(name, "drawable", context.packageName)
}
