package dev.equalparts.glyph_catch.screens.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.PokemonSpriteCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.gameplay.RandomWeatherProvider
import dev.equalparts.glyph_catch.gameplay.spawner.GameplayContext
import dev.equalparts.glyph_catch.gameplay.spawner.lurePoolSpecies
import dev.equalparts.glyph_catch.screens.professor.ownedItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One region's share of what a rod or the Honey can hook. */
data class LureRegion(
    val region: Region,
    val unlocked: Boolean,
    val active: Boolean,
    val species: List<Pair<PokemonSpecies, Boolean>>
)

/** What the lure hooks, region by region in the regions' order, leaving out the regions with nothing. */
fun lureRegions(
    species: List<PokemonSpecies>,
    unlocked: Set<Region>,
    active: Set<Region>,
    registered: Set<Int>
): List<LureRegion> {
    val byRegion = species.groupBy { Region.of(it.id) }
    return Region.entries.mapNotNull { region ->
        byRegion[region]?.let { list ->
            LureRegion(region, region in unlocked, region in active, list.map { it to (it.id in registered) })
        }
    }
}

/**
 * What a rod or the Honey can hook, region by region: a filled dot for the regions that are on, an
 * empty one (and greyed out) for the rest. All closed to start with; tap a region to open it.
 */
@Composable
fun LureRegionsList(
    db: PokemonDatabase,
    preferences: PreferencesManager,
    item: Item,
    onSpeciesClick: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val regions by produceState(emptyList<LureRegion>(), item) {
        value = withContext(Dispatchers.IO) {
            val owned = db.inventoryDao().getAllItems().ownedItems()
            val unlocked = Region.entries.filter { it.pokedex == null || it.pokedex in owned }.toSet()
            val gameplay = GameplayContext(context.applicationContext, RandomWeatherProvider(), emptyList())
            lureRegions(
                lurePoolSpecies(gameplay, item),
                unlocked,
                Region.active(owned, preferences.disabledRegions),
                db.pokemonDao().getPokedexSpeciesIds().toSet()
            )
        }
    }
    var open by remember(item) { mutableStateOf(emptySet<Region>()) }
    Column(verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
        regions.forEach { entry ->
            val expanded = entry.region in open
            val containerShape = RoundedCornerShape(AppSizes.spacingSmall)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, containerShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, containerShape)
                    .clickable { open = if (expanded) open - entry.region else open + entry.region }
                    .padding(AppSizes.spacingMedium),
                verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dot = Modifier.size(10.dp)
                    Box(
                        if (entry.active) {
                            dot.background(MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            dot.border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                        }
                    )
                    Spacer(Modifier.size(AppSizes.spacingMedium))
                    Text(
                        stringResource(entry.region.nameRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(if (expanded) "▴" else "▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (expanded) {
                    Column(
                        modifier = Modifier.alpha(if (entry.active) 1f else 0.4f),
                        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
                    ) {
                        if (!entry.active) {
                            Text(
                                stringResource(
                                    if (entry.unlocked) R.string.lure_region_off else R.string.lure_region_locked
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        entry.species.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                                row.forEach { (species, known) ->
                                    LureSpecies(species, known, Modifier.weight(1f), onSpeciesClick)
                                }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LureSpecies(species: PokemonSpecies, known: Boolean, modifier: Modifier, onSpeciesClick: ((Int) -> Unit)?) {
    Column(
        modifier = modifier.clickable(enabled = known && onSpeciesClick != null) { onSpeciesClick?.invoke(species.id) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            PokemonSpriteCircle(pokemonId = species.id, pokemonName = species.displayName, showSprite = known)
            if (!known) {
                Text(
                    "?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = if (known) species.displayName else "???",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
