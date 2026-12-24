package dev.equalparts.glyph_catch.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.PokemonSpriteCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.data.usesFemaleSprite

/** A look the Pokémon can take, as a sprite to tap, or a "?" until it has been seen. */
@Composable
internal fun SpriteBubble(
    speciesId: Int,
    name: String,
    known: Boolean,
    newLabel: String?,
    selected: Boolean,
    shiny: Boolean,
    form: String?,
    female: Boolean = false,
    showShinyBadge: Boolean = false,
    detail: String? = null,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingTiny),
        modifier = Modifier
            .width(if (compact) 60.dp else 76.dp)
            .clip(shape)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(enabled = !selected, onClick = onClick) else Modifier)
            .padding(vertical = AppSizes.spacingSmall)
    ) {
        Box(contentAlignment = Alignment.Center) {
            PokemonSpriteCircle(
                pokemonId = speciesId,
                pokemonName = name,
                showSprite = known,
                size = if (compact) 44.dp else 56.dp,
                shiny = shiny,
                form = form,
                female = female,
                showShinyBadge = showShinyBadge
            )
            if (!known) {
                Text(text = "?", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
        }
        if (name.isNotEmpty()) BubbleText(name)
        detail?.let { BubbleText(it) }
        newLabel?.let { BubbleText(it, MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun BubbleText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = color, textAlign = TextAlign.Center)
}

/**
 * What [pokemon] can evolve into, looking as it would: a shiny's evolution is a shiny. A species never
 * seen stays a "?"; one only missing as a shiny is shown, but still marked as new.
 */
@Composable
internal fun EvolutionBubbles(
    db: PokemonDatabase,
    pokemon: CaughtPokemon,
    targets: List<PokemonSpecies>,
    selectedId: Int? = null,
    compact: Boolean = false,
    detail: @Composable (PokemonSpecies) -> String? = { null },
    onChoose: ((PokemonSpecies) -> Unit)? = null
) {
    val context = LocalContext.current
    val seen by remember(db) { db.pokemonDao().watchCaughtSpeciesIds() }.collectAsStateWithLifecycle(null)
    val shinies by remember(db) { db.pokemonDao().watchShinySpeciesIds() }.collectAsStateWithLifecycle(null)
    // Until both lists are read, nothing is called new
    val known = seen ?: return
    val had = (if (pokemon.isShiny) shinies else seen) ?: return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
    ) {
        targets.forEach { target ->
            SpriteBubble(
                speciesId = target.id,
                name = target.displayName,
                known = target.id in known,
                newLabel = stringResource(R.string.evolution_new).takeIf { target.id !in had },
                selected = target.id == selectedId,
                shiny = pokemon.isShiny,
                form = Forms.formAfterEvolution(pokemon.form, target.id),
                female = remember(pokemon.id, target.id) { usesFemaleSprite(context, pokemon.id, target.id) },
                showShinyBadge = pokemon.isShiny,
                detail = detail(target),
                compact = compact,
                onClick = onChoose?.let { { it(target) } }
            )
        }
    }
}
