package dev.equalparts.glyph_catch.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppAlertDialog
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppEmptyState
import dev.equalparts.glyph_catch.AppScreenHeader
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.PokedexSpriteCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.ScenicCardBackdrop
import dev.equalparts.glyph_catch.ScenicForegroundSprite
import dev.equalparts.glyph_catch.components.PokemonFilterSearchField
import dev.equalparts.glyph_catch.components.PokemonSearch
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.Rumor
import dev.equalparts.glyph_catch.data.Rumors
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.ndotFontFamily
import dev.equalparts.glyph_catch.rememberScenicBackdrop
import dev.equalparts.glyph_catch.screens.professor.ownedItems
import dev.equalparts.glyph_catch.util.PokemonSpriteUtils

private data class PokedexScreenState(
    val region: PokedexRegion,
    val caughtSpeciesIds: Set<Int>,
    val shinySpeciesIds: Set<Int>,
    val maxedSpeciesIds: Set<Int> = emptySet()
) {
    val progress: Int get() = caughtSpeciesIds.count { it in region.range }
    val shinyProgress: Int get() = shinySpeciesIds.count { it in region.range }
}

private enum class PokedexRegion(@StringRes val labelRes: Int, val range: IntRange) {
    ALL(R.string.pokedex_region_all, 1..Pokemon.POKEDEX_SIZE),
    KANTO(R.string.pokedex_region_kanto, 1..151),
    JOHTO(R.string.pokedex_region_johto, 152..251),
    HOENN(R.string.pokedex_region_hoenn, 252..386),
    SINNOH(R.string.pokedex_region_sinnoh, 387..493),
    UNOVA(R.string.pokedex_region_unova, 494..649)
}

@Composable
fun PokedexScreen(db: PokemonDatabase, onPokemonClick: (Int) -> Unit = {}) {
    var region by rememberSaveable { mutableStateOf(PokedexRegion.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var undiscovered by rememberSaveable { mutableStateOf(false) }
    val caughtSpeciesIds by remember(db) { db.pokemonDao().watchCaughtSpeciesIds() }
        .collectAsStateWithLifecycle(emptyList())
    val caughtSpeciesSet = remember(caughtSpeciesIds) {
        caughtSpeciesIds.toSet()
    }

    val shinySpeciesIds by remember(db) { db.pokemonDao().watchShinySpeciesIds() }
        .collectAsStateWithLifecycle(emptyList())
    val shinySpeciesSet = remember(shinySpeciesIds) { shinySpeciesIds.toSet() }
    val maxedSpeciesIds by remember(db) { db.pokemonDao().watchMaxedSpeciesIds() }
        .collectAsStateWithLifecycle(emptyList())
    val maxedSpeciesSet = remember(maxedSpeciesIds) { maxedSpeciesIds.toSet() }
    // Rumors already heard, by species: each counts from when its region opened
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current
    val rumors = remember(inventory, caughtSpeciesIds) {
        val path = PreferencesManager(context).regionPath(inventory.ownedItems())
        Rumors.all.filter { path.progress(Region.of(it.speciesId), caughtSpeciesIds.size) >= it.unlockAt }
            .associateBy { it.speciesId }
    }
    var openRumor by remember { mutableStateOf<Rumor?>(null) }
    val state =
        PokedexScreenState(
            region = region,
            caughtSpeciesIds = caughtSpeciesSet,
            shinySpeciesIds = shinySpeciesSet,
            maxedSpeciesIds = maxedSpeciesSet
        )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSizes.spacingXLarge)
    ) {
        AppScreenHeader(
            title = stringResource(R.string.pokedex_title),
            subtitle = stringResource(R.string.pokedex_progress_subtitle, state.progress, region.range.count()) +
                if (state.shinyProgress > 0) "  ✨${state.shinyProgress}" else ""
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            FilterChip(
                selected = undiscovered,
                onClick = { undiscovered = !undiscovered },
                label = { Text(stringResource(R.string.pokedex_filter_undiscovered)) }
            )
            PokedexRegion.entries.forEach { option ->
                FilterChip(
                    selected = option == region,
                    onClick = { region = option },
                    label = { Text(stringResource(option.labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(AppSizes.spacingSmall))
        PokemonFilterSearchField(
            query = query,
            onQueryChange = { query = it },
            onClearQuery = { query = "" },
            modifier = Modifier.fillMaxWidth(),
            placeholder = R.string.pokedex_search_placeholder,
            helpBody = R.string.pokedex_search_help_body
        )

        // Nothing about unseen species gives them away: only a number search shows them, as "???"
        val shown = remember(region, query, undiscovered, caughtSpeciesSet, shinySpeciesSet) {
            val all = if (query.isBlank()) {
                region.range.toList()
            } else {
                val matches = PokemonSearch.speciesMatcher(query, shinySpeciesSet, known = { it in caughtSpeciesSet })
                val byNumber = PokemonSearch.isNumberQuery(query)
                region.range.filter { id -> if (id in caughtSpeciesSet) matches(id) else byNumber && matches(id) }
            }
            // Only the numbers still to find, to look them up on your own
            if (undiscovered) all.filterNot { it in caughtSpeciesSet } else all
        }

        Spacer(modifier = Modifier.height(AppSizes.spacingLarge))
        if (shown.isEmpty()) {
            AppEmptyState(primaryText = stringResource(R.string.pokedex_search_empty), secondaryText = query)
        } else {
            PokedexGrid(
                state = state,
                ids = shown,
                showShiny = PokemonSearch.asksForShiny(query),
                rumors = rumors,
                onPokemonClick = onPokemonClick,
                onRumorClick = { openRumor = it }
            )
        }
    }

    openRumor?.let { rumor ->
        AppAlertDialog(
            onDismissRequest = { openRumor = null },
            confirmButton = {
                TextButton(onClick = { openRumor = null }) { Text(stringResource(android.R.string.ok)) }
            },
            title = { Text(stringResource(R.string.rumors_title)) },
            text = { Text(stringResource(rumor.textRes)) }
        )
    }
}

@Composable
private fun PokedexGrid(
    state: PokedexScreenState,
    ids: List<Int>,
    showShiny: Boolean,
    rumors: Map<Int, Rumor>,
    onPokemonClick: (Int) -> Unit,
    onRumorClick: (Rumor) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        items(count = ids.size, key = { ids[it] }) { index ->
            val pokemonId = ids[index]
            val caught = pokemonId in state.caughtSpeciesIds
            val species = Pokemon.all[pokemonId] ?: return@items
            // Not caught yet but already rumored: a "¿?" that tells the rumor
            val rumor = if (caught) null else rumors[pokemonId]

            PokedexEntryCard(
                pokemonId = pokemonId,
                species = species,
                caught = caught,
                shinyCaught = pokemonId in state.shinySpeciesIds,
                maxed = pokemonId in state.maxedSpeciesIds,
                showShiny = showShiny,
                rumored = rumor != null,
                onClick = when {
                    caught -> {
                        { onPokemonClick(pokemonId) }
                    }
                    rumor != null -> {
                        { onRumorClick(rumor) }
                    }
                    else -> null
                }
            )
        }
    }
}

@Composable
private fun PokedexEntryCard(
    pokemonId: Int,
    species: PokemonSpecies,
    caught: Boolean,
    shinyCaught: Boolean,
    maxed: Boolean,
    showShiny: Boolean,
    rumored: Boolean,
    onClick: (() -> Unit)?
) {
    val clickModifier = if (onClick != null) {
        Modifier.clickable { onClick() }
    } else {
        Modifier
    }

    val backdropRes = rememberScenicBackdrop(pokemonId, unlocked = caught && !rumored && maxed)
    if (backdropRes != 0) {
        val shinyActive = showShiny && shinyCaught
        Card(
            modifier = Modifier
                .aspectRatio(0.85f)
                .then(clickModifier),
            shape = RoundedCornerShape(AppSizes.cardCornerRadius)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                ScenicCardBackdrop(backdropRes = backdropRes, modifier = Modifier.fillMaxSize())
                if (shinyCaught) {
                    Text(
                        text = "✨",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(AppSizes.spacingExtraSmall)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(AppSizes.spacingExtraSmall),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ScenicForegroundSprite(
                        pokemonId = pokemonId,
                        pokemonName = species.displayName,
                        posture = PokemonSpriteUtils.getCardPosture(pokemonId),
                        shiny = shinyActive,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .aspectRatio(1f)
                    )
                    Spacer(modifier = Modifier.height(AppSizes.spacingMicro))
                    val fontSize = when {
                        species.displayName.length >= 10 -> MaterialTheme.typography.labelMedium.fontSize
                        else -> MaterialTheme.typography.labelLarge.fontSize
                    }
                    Text(
                        text = species.displayName,
                        fontFamily = ndotFontFamily,
                        fontSize = fontSize,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.pokedex_entry_number, pokemonId),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }
        }
        return
    }

    AppCard(
        modifier = Modifier
            .aspectRatio(0.85f)
            .then(clickModifier),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSizes.spacingExtraSmall),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val circle = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f)
            if (rumored) {
                Box(
                    modifier = circle.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        // Ndot has no "¿", so a plain "?" like the "???" name
                        text = "?",
                        fontFamily = ndotFontFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                PokedexSpriteCircle(
                    modifier = circle,
                    pokemonId = pokemonId,
                    pokemonName = species.displayName,
                    caught = caught,
                    shinyCaught = shinyCaught,
                    showShiny = showShiny,
                    size = null
                )
            }

            Spacer(modifier = Modifier.height(AppSizes.spacingMicro))

            PokedexEntryLabel(species = species, caught = caught)

            Text(
                text = stringResource(R.string.pokedex_entry_number, pokemonId),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PokedexEntryLabel(species: PokemonSpecies, caught: Boolean) {
    if (caught) {
        val fontSize = when {
            species.displayName.length >= 10 -> MaterialTheme.typography.labelMedium.fontSize
            else -> MaterialTheme.typography.labelLarge.fontSize
        }
        Text(
            text = species.displayName,
            fontFamily = ndotFontFamily,
            fontSize = fontSize,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    } else {
        Text(
            text = "???",
            fontFamily = ndotFontFamily,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
