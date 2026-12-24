package dev.equalparts.glyph_catch.components

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.AppAlertDialog
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.LEGENDARY_SPECIES
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.gameplay.LevelCalculator
import dev.equalparts.glyph_catch.gameplay.spawner.isEventCatch

/**
 * Sort orders for Pokémon lists, modelled after the box sorting options of the main games.
 */
enum class PokemonSort(@StringRes val labelRes: Int) {
    RECENT(R.string.pokemon_sort_recent),
    OLDEST(R.string.pokemon_sort_oldest),
    POKEDEX(R.string.pokemon_sort_pokedex),
    LEVEL_HIGH(R.string.pokemon_sort_level_high),
    LEVEL_LOW(R.string.pokemon_sort_level_low),
    NAME(R.string.pokemon_sort_name),
    TYPE(R.string.pokemon_sort_type),
    FAVORITES(R.string.pokemon_sort_favorites),
    DUPLICATES(R.string.pokemon_sort_duplicates)
}

/** A filter chip: off, only the Pokémon that match, or only the ones that don't. */
enum class FilterMode {
    OFF,
    ON,
    INVERTED;

    fun next(): FilterMode = entries[(ordinal + 1) % entries.size]

    fun matches(match: Boolean): Boolean = this == OFF || match == (this == ON)
}

data class PokemonFilterState(
    val searchQuery: String = "",
    val favorites: FilterMode = FilterMode.OFF,
    val shiny: FilterMode = FilterMode.OFF,
    val duplicates: FilterMode = FilterMode.OFF,
    val team: FilterMode = FilterMode.OFF,
    val legendary: FilterMode = FilterMode.OFF,
    val event: FilterMode = FilterMode.OFF,
    val maxed: FilterMode = FilterMode.OFF,
    /** The team's ids, for [team]. */
    val teamIds: Set<String> = emptySet(),
    val sort: PokemonSort = PokemonSort.RECENT
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            listOf(favorites, shiny, duplicates, team, legendary, event, maxed).any { it != FilterMode.OFF }
}

private fun CaughtPokemon.sortName(): String = nickname ?: Pokemon[speciesId]?.displayName.orEmpty()

/** The same species and form: West Sea and East Sea Shellos aren't duplicates of each other. */
internal val CaughtPokemon.copyKey: Pair<Int, String?> get() = speciesId to form

/** [copies] is how many of each species and form are in the PC, for sorting by duplicates. */
private fun PokemonSort.comparator(copies: Map<Pair<Int, String?>, Int>): Comparator<CaughtPokemon> {
    val newestFirst = compareByDescending<CaughtPokemon> { it.caughtAt }
    val byPokedex = compareBy<CaughtPokemon> { it.speciesId }
    return when (this) {
        PokemonSort.RECENT -> newestFirst
        PokemonSort.OLDEST -> compareBy { it.caughtAt }
        PokemonSort.POKEDEX -> byPokedex.thenByDescending { it.level }
        PokemonSort.LEVEL_HIGH -> compareByDescending<CaughtPokemon> { it.level }.then(byPokedex)
        PokemonSort.LEVEL_LOW -> compareBy<CaughtPokemon> { it.level }.then(byPokedex)
        PokemonSort.NAME -> compareBy<CaughtPokemon, String>(String.CASE_INSENSITIVE_ORDER) { it.sortName() }
            .then(byPokedex)
        PokemonSort.TYPE -> compareBy<CaughtPokemon> { Pokemon[it.speciesId]?.type1?.ordinal ?: Int.MAX_VALUE }
            .then(byPokedex)
        PokemonSort.FAVORITES -> compareByDescending<CaughtPokemon> { it.isFavorite }.then(newestFirst)
        PokemonSort.DUPLICATES -> compareByDescending<CaughtPokemon> { copies[it.copyKey] ?: 0 }
            .then(byPokedex)
            .thenBy { it.form.orEmpty() }
            .thenByDescending { it.level }
    }
}

fun List<CaughtPokemon>.applyFilters(state: PokemonFilterState): List<CaughtPokemon> {
    // Counted over the whole PC, so filters don't change what counts as a duplicate
    val copies = groupingBy { it.copyKey }.eachCount()
    val search = PokemonSearch.matcher(state.searchQuery)
    return filter { pokemon ->
        search(pokemon) &&
            state.favorites.matches(pokemon.isFavorite) &&
            state.shiny.matches(pokemon.isShiny) &&
            state.duplicates.matches((copies[pokemon.copyKey] ?: 0) > 1) &&
            state.team.matches(pokemon.id in state.teamIds) &&
            state.legendary.matches(pokemon.speciesId in LEGENDARY_SPECIES) &&
            state.event.matches(pokemon.isEventCatch) &&
            state.maxed.matches(pokemon.level >= LevelCalculator.MAX_LEVEL)
    }.sortedWith(state.sort.comparator(copies))
}

@Composable
fun PokemonFilterControls(
    state: PokemonFilterState,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleShiny: () -> Unit,
    onSortChange: (PokemonSort) -> Unit,
    modifier: Modifier = Modifier,
    onToggleDuplicates: (() -> Unit)? = null,
    onToggleTeam: (() -> Unit)? = null,
    onToggleLegendary: (() -> Unit)? = null,
    onToggleEvent: (() -> Unit)? = null,
    onToggleMaxed: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier) {
        PokemonFilterSearchField(
            query = state.searchQuery,
            onQueryChange = onSearchChange,
            onClearQuery = onClearSearch,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(AppSizes.spacingSmall))

        // The chips scroll; whatever goes at the end (the list/grid switch) stays put
        Row(verticalAlignment = Alignment.CenterVertically) {
            PokemonFilterChips(
                filters = listOfNotNull(
                    FilterOption(
                        "favorites",
                        R.string.caught_screen_filter_favorites,
                        state.favorites,
                        onToggleFavorites
                    ),
                    FilterOption("shiny", R.string.caught_screen_filter_shiny, state.shiny, onToggleShiny),
                    onToggleEvent?.let { FilterOption("event", R.string.caught_screen_filter_event, state.event, it) },
                    onToggleLegendary?.let {
                        FilterOption("legendary", R.string.caught_screen_filter_legendary, state.legendary, it)
                    },
                    onToggleMaxed?.let {
                        FilterOption("level100", R.string.caught_screen_filter_maxed, state.maxed, it)
                    },
                    onToggleTeam?.let { FilterOption("team", R.string.caught_screen_filter_team, state.team, it) },
                    onToggleDuplicates?.let {
                        FilterOption("duplicates", R.string.caught_screen_filter_duplicates, state.duplicates, it)
                    }
                ),
                sort = state.sort,
                onSortChange = onSortChange,
                modifier = Modifier.weight(1f)
            )
            trailing?.invoke()
        }
    }
}

/** The search box, with an ⓘ that explains how to search. Also used in the Pokédex. */
@Composable
fun PokemonFilterSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes placeholder: Int = R.string.caught_screen_search_placeholder,
    @StringRes helpBody: Int = R.string.search_help_body
) {
    var showHelp by remember { mutableStateOf(false) }
    if (showHelp) SearchHelpDialog(helpBody = helpBody, onDismiss = { showHelp = false })
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(placeholder)) },
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(AppSizes.cardCornerRadius),
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = onClearQuery) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.caught_screen_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            {
                IconButton(onClick = { showHelp = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_action_info),
                        contentDescription = stringResource(R.string.search_help_title),
                        tint = Color.Unspecified,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    )
}

/** How to search like in Pokémon GO, with examples. */
@Composable
private fun SearchHelpDialog(@StringRes helpBody: Int, onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_help_title)) },
        text = {
            val rows = stringResource(helpBody).lines().mapNotNull { line ->
                val colon = line.indexOf(':')
                if (colon < 0) null else line.take(colon).trim() to line.drop(colon + 1).trim()
            }
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
            ) {
                rows.forEach { (concept, example) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = concept,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = example,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } }
    )
}

/** [key] names it in the anonymous stats. */
private data class FilterOption(
    val key: String,
    @StringRes val label: Int,
    val mode: FilterMode,
    val onToggle: () -> Unit
)

@Composable
private fun PokemonFilterChips(
    filters: List<FilterOption>,
    sort: PokemonSort,
    onSortChange: (PokemonSort) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val usage = remember(context) { PreferencesManager(context).dailyStats }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
    )
    val invertedColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.surface,
        selectedLabelColor = MaterialTheme.colorScheme.primary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
    )
    val invertedBorder = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = true,
        selectedBorderColor = MaterialTheme.colorScheme.primary,
        selectedBorderWidth = AppSizes.strokeWidthThin
    )
    val onState = stringResource(R.string.filter_state_on)
    val invertedState = stringResource(R.string.filter_state_inverted)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
    ) {
        SortChip(
            selected = sort,
            options = PokemonSort.entries,
            label = { stringResource(it.labelRes) },
            onSelect = {
                usage.bump("sort_${it.name.lowercase()}")
                onSortChange(it)
            }
        )

        // Every filter behind one button, so the row stays short; some only where they make sense (the PC)
        run {
            var open by remember { mutableStateOf(false) }
            val active = filters.count { it.mode != FilterMode.OFF }
            Box {
                FilterChip(
                    selected = active > 0,
                    onClick = { open = true },
                    label = {
                        Text(
                            stringResource(R.string.caught_screen_filter_more) + if (active > 0) " · $active" else ""
                        )
                    },
                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                    colors = chipColors
                )
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    Column(
                        modifier = Modifier.padding(horizontal = AppSizes.spacingMedium),
                        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingTiny)
                    ) {
                        filters.forEach { filter ->
                            // Each tap goes off → only these → all but these → off
                            FilterChip(
                                selected = filter.mode != FilterMode.OFF,
                                onClick = {
                                    val next = filter.mode.next()
                                    if (next !=
                                        FilterMode.OFF
                                    ) {
                                        usage.bump("filter_${filter.key}_${next.name.lowercase()}")
                                    }
                                    filter.onToggle()
                                },
                                label = { Text(stringResource(filter.label)) },
                                leadingIcon = when (filter.mode) {
                                    FilterMode.OFF -> null
                                    FilterMode.ON -> {
                                        { Icon(Icons.Default.Check, contentDescription = null) }
                                    }
                                    FilterMode.INVERTED -> {
                                        { Icon(Icons.Default.Clear, contentDescription = null) }
                                    }
                                },
                                colors = if (filter.mode == FilterMode.INVERTED) invertedColors else chipColors,
                                border = if (filter.mode == FilterMode.INVERTED) {
                                    invertedBorder
                                } else {
                                    FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = filter.mode != FilterMode.OFF
                                    )
                                },
                                modifier = Modifier.semantics {
                                    when (filter.mode) {
                                        FilterMode.ON -> stateDescription = onState
                                        FilterMode.INVERTED -> stateDescription = invertedState
                                        FilterMode.OFF -> Unit
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
