package dev.equalparts.glyph_catch.screens.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.ItemGlyphCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.ActiveItem
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Incenses
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.LURES
import dev.equalparts.glyph_catch.data.LegendaryItems
import dev.equalparts.glyph_catch.data.ODD_KEYSTONES_FOR_SPIRITOMB
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.REGION_REWARDS
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.Revival
import dev.equalparts.glyph_catch.data.descriptionRes
import dev.equalparts.glyph_catch.data.effectDurationMinutes
import dev.equalparts.glyph_catch.data.isFossil
import dev.equalparts.glyph_catch.data.isGem
import dev.equalparts.glyph_catch.data.isHoldable
import dev.equalparts.glyph_catch.data.isIncense
import dev.equalparts.glyph_catch.data.isKeyItem
import dev.equalparts.glyph_catch.data.isUsedUp
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.data.spawnFilter
import dev.equalparts.glyph_catch.data.stackedExpiresAt
import dev.equalparts.glyph_catch.gameplay.CatchRecorder
import dev.equalparts.glyph_catch.gameplay.PersistentSpawn
import dev.equalparts.glyph_catch.gameplay.spawner.LURE_POOLS
import dev.equalparts.glyph_catch.gameplay.spawner.SPIRITOMB_POOL
import dev.equalparts.glyph_catch.ndotFontFamily
import dev.equalparts.glyph_catch.screens.professor.ownedItems
import dev.equalparts.glyph_catch.util.EventHelpers
import dev.equalparts.glyph_catch.util.rememberActiveItemStatus
import dev.equalparts.glyph_catch.util.rememberIncenseLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InventoryItemContent(
    db: PokemonDatabase,
    item: Item,
    quantity: Int,
    preferencesManager: PreferencesManager,
    onSelectPokemonClick: (Item) -> Unit,
    onSummoningChange: (Boolean) -> Unit = {},
    onSummoned: (CaughtPokemon) -> Unit = {}
) {
    val name = stringResource(item.nameRes())
    val description = itemDescription(item)
    val durationMinutes = item.effectDurationMinutes()

    InventoryItemInfoCard(
        item = item,
        name = name,
        description = description,
        quantity = quantity
    )

    when {
        durationMinutes != null -> {
            TimedItemActions(db, item, name, durationMinutes, quantity)
            if (item in LURE_POOLS) LureRegionsList(db, preferencesManager, item)
        }
        item == Item.REPEL -> RepelToggleCard(preferencesManager)
        item == Item.SUPER_REPEL -> KeyItemToggleCard(
            label = stringResource(R.string.item_super_repel_toggle_label),
            subtitle = stringResource(R.string.item_super_repel_toggle_subtitle),
            initial = preferencesManager.isSuperRepelActive
        ) { on -> preferencesManager.isSuperRepelActive = on }
        item == Item.TOWN_MAP -> RegionFilterCard(db, preferencesManager)
        item == Item.SHINY_CHARM -> KeyItemToggleCard(
            label = stringResource(R.string.item_shiny_charm_toggle_label),
            subtitle = stringResource(R.string.item_shiny_charm_toggle_subtitle),
            initial = preferencesManager.shinyCharmEnabled
        ) { on ->
            preferencesManager.shinyCharmEnabled = on
            EventHelpers.hasShinyCharm = on
        }
        item == Item.EXP_SHARE -> KeyItemToggleCard(
            label = stringResource(R.string.item_exp_share_toggle_label),
            subtitle = stringResource(R.string.item_exp_share_toggle_subtitle),
            initial = preferencesManager.expShareEnabled
        ) { on -> preferencesManager.expShareEnabled = on }
        item in REGION_REWARDS.values -> KeyItemToggleCard(
            label = stringResource(R.string.item_reward_toggle_label),
            subtitle = stringResource(R.string.item_reward_toggle_subtitle),
            initial = preferencesManager.isItemOn(item)
        ) { on -> preferencesManager.setItemOn(item, on) }
        item.isKeyItem -> Unit
        // Fossils and the Max Revive are taken to Ada in the Pokégear, not used on a Pokémon
        item.isFossil || item == Item.MAX_REVIVE || item == Item.REVIVE -> Unit
        // Heart Scales pay the Collector, Howard takes the Gems and Roark the Spheres, all in the Pokégear
        item == Item.HEART_SCALE || item == Item.SPHERE || item.isGem -> Unit
        item == Item.ODD_KEYSTONE -> OddKeystoneActions(
            db,
            preferencesManager,
            quantity,
            onSummoningChange = onSummoningChange,
            onSummoned = onSummoned
        )
        else -> UseOnPokemonButton(
            stringResource(
                if (item.isHoldable) R.string.held_give_bag_button else R.string.inventory_item_use_on_pokemon_button,
                name
            ),
            quantity
        ) { onSelectPokemonClick(item) }
    }
}

@Composable
private fun InventoryItemInfoCard(item: Item, name: String, description: String, quantity: Int) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ItemGlyphCircle(
                item = item,
                contentDescription = name,
                modifier = Modifier.size(120.dp)
            )

            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = if (item.isKeyItem) {
                    stringResource(R.string.inventory_key_item)
                } else {
                    stringResource(R.string.inventory_item_quantity, quantity)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = ndotFontFamily
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun TimedItemActions(db: PokemonDatabase, item: Item, itemName: String, durationMinutes: Int, quantity: Int) {
    val status by rememberActiveItemStatus(db, item)
    val scope = rememberCoroutineScope()
    var isActivating by remember { mutableStateOf(false) }
    // Used-up items (Incense) stack: light several, or more while one burns
    val stacks = item.isUsedUp
    var count by remember(quantity) { mutableIntStateOf(1) }
    if (count > quantity) count = quantity.coerceAtLeast(1)

    if (stacks && quantity > 1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall, Alignment.CenterHorizontally)
        ) {
            TextButton(onClick = { count = 1 }, enabled = count > 1) { Text(stringResource(R.string.rare_candy_min)) }
            RepeatingButton(label = "−", enabled = count > 1) { count = (count - 1).coerceAtLeast(1) }
            Text(text = "×$count", style = MaterialTheme.typography.titleMedium)
            RepeatingButton(label = "+", enabled = count < quantity) { count = (count + 1).coerceAtMost(quantity) }
            TextButton(onClick = { count = quantity }, enabled = count < quantity) {
                Text(stringResource(R.string.rare_candy_max))
            }
        }
    }
    // Only one incense burns at a time: another one waits in line
    val incenseLine by rememberIncenseLine(db)
    val ownInLine = incenseLine.firstOrNull { it.itemId == item.ordinal }
    val burning = incenseLine.firstOrNull()?.let { Item.entries[it.itemId] }
    val note = when {
        !stacks || quantity <= 0 -> null
        !item.isIncense -> if (status.isActive) stringResource(R.string.max_repel_adds_up) else null
        status.isActive -> stringResource(R.string.incense_adds_up)
        ownInLine != null -> stringResource(R.string.incense_in_line)
        burning != null -> stringResource(R.string.incense_queues, stringResource(burning.nameRes()))
        else -> null
    }
    if (note != null) {
        Text(
            text = note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Button(
        onClick = {
            if (stacks || !status.isActive) {
                scope.launch {
                    isActivating = true
                    try {
                        activateItem(db, item, durationMinutes, if (stacks) count else 1)
                    } finally {
                        isActivating = false
                    }
                }
            }
        },
        enabled = (stacks || !status.isActive) && !isActivating && (!item.isUsedUp || quantity > 0),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = when {
                stacks && quantity > 0 -> stringResource(
                    if (item.isIncense) R.string.incense_count else R.string.max_repel_count,
                    count,
                    count * durationMinutes / 60
                )
                status.isActive -> stringResource(R.string.inventory_item_using_button, itemName)
                else -> stringResource(R.string.inventory_item_use_button, itemName)
            }
        )
    }

    // Switching off an Incense would waste it
    if (status.isActive && !item.isUsedUp) {
        OutlinedButton(
            onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        db.activeItemDao().deactivateItem(item.ordinal)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(R.string.inventory_item_cancel_button))
        }
    }
}

@Composable
private fun RepelToggleCard(preferencesManager: PreferencesManager) {
    val flow = remember(preferencesManager) { preferencesManager.watchRepelActive() }
    val repelActive by flow.collectAsStateWithLifecycle(preferencesManager.isRepelActive)

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.item_repel_toggle_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
                    Text(
                        text = stringResource(R.string.item_repel_toggle_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = repelActive,
                    onCheckedChange = { isEnabled ->
                        preferencesManager.isRepelActive = isEnabled
                    }
                )
            }
        }
    }
}

@Composable
private fun OddKeystoneActions(
    db: PokemonDatabase,
    preferences: PreferencesManager,
    quantity: Int,
    onSummoningChange: (Boolean) -> Unit,
    onSummoned: (CaughtPokemon) -> Unit
) {
    // Only a Spiritomb from before this update can still be waiting for the Glyph Matrix
    val pending = remember { preferences.spiritombPending }
    var busy by remember { mutableStateOf(false) }
    Text(
        text = if (pending) {
            stringResource(R.string.odd_keystone_pending)
        } else {
            stringResource(
                R.string.odd_keystone_progress,
                minOf(quantity, ODD_KEYSTONES_FOR_SPIRITOMB),
                ODD_KEYSTONES_FOR_SPIRITOMB
            )
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = {
            busy = true
            onSummoningChange(true)
            // Handed over here, like Ada's fossils, so a shiny hunt doesn't wait on the Glyph Matrix.
            // Outside the screen's scope: leaving the Bag right away can't lose the stones or Spiritomb.
            // Spiritomb first, then the stones: if the app dies in between, the worst case is a free one
            val summoning = CatchRecorder.scope.async {
                CatchRecorder.record(
                    db,
                    preferences,
                    PersistentSpawn(
                        pokemonId = Pokemon.SPIRITOMB.id,
                        poolName = SPIRITOMB_POOL,
                        isSpecial = false,
                        isConditional = false,
                        screenOffDurationMinutes = 0,
                        isShiny = Revival.rollShiny(db, preferences, Pokemon.SPIRITOMB.id)
                    ),
                    canSpawn = spawnFilter(db, preferences)
                ).also {
                    withContext(Dispatchers.IO) {
                        db.inventoryDao().useItems(Item.ODD_KEYSTONE.ordinal, ODD_KEYSTONES_FOR_SPIRITOMB)
                    }
                }
            }
            // Not this card's scope: with the last stones gone the card leaves the screen, and its scope
            // used to be cancelled before Spiritomb was shown, leaving the screen stuck on "summoning"
            CatchRecorder.scope.launch {
                val caught = summoning.await()
                withContext(Dispatchers.Main) {
                    onSummoned(caught)
                    busy = false
                    onSummoningChange(false)
                }
            }
        },
        enabled = !pending && !busy && quantity >= ODD_KEYSTONES_FOR_SPIRITOMB,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.odd_keystone_summon, ODD_KEYSTONES_FOR_SPIRITOMB))
    }
}

@Composable
private fun UseOnPokemonButton(label: String, quantity: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = quantity > 0,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label)
    }
}

private suspend fun activateItem(db: PokemonDatabase, item: Item, durationMinutes: Int, count: Int = 1) {
    val now = System.currentTimeMillis()
    withContext(Dispatchers.IO) {
        if (item in LURES) {
            LURES.filter { it != item }.forEach { db.activeItemDao().deactivateItem(it.ordinal) }
        }
        if (item.isIncense) {
            db.withTransaction {
                val rows = Incenses.light(db.activeItemDao().getAllRaw(), item, now, durationMinutes, count)
                db.inventoryDao().useItems(item.ordinal, count)
                db.activeItemDao().insertAll(rows)
            }
            return@withContext
        }
        // Used-up items add their time to what's already burning; the rest start over
        val burning = if (item.isUsedUp) db.activeItemDao().getActiveItem(item.ordinal, now) else null
        if (item.isUsedUp) db.inventoryDao().useItems(item.ordinal, count)
        db.activeItemDao().activateItem(
            ActiveItem(
                itemId = item.ordinal,
                activatedAt = burning?.activatedAt ?: now,
                expiresAt = stackedExpiresAt(burning?.expiresAt, now, durationMinutes, count)
            )
        )
    }
}

/**
 * Key items explain who gave them and what they're for.
 */
@Composable
internal fun itemDescription(item: Item): String {
    val pokedexRegion = Region.ofPokedex(item)
    // Names like Odd Incense don't say their type
    val incenseType = Incenses.typeOf(item)
    return when {
        incenseType != null -> stringResource(item.descriptionRes(), stringResource(incenseType.nameRes()))
        pokedexRegion != null -> stringResource(
            item.descriptionRes(),
            stringResource(pokedexRegion.professor.nameRes),
            stringResource(pokedexRegion.nameRes)
        )
        item in LegendaryItems.species -> stringResource(
            item.descriptionRes(),
            stringResource(LegendaryItems.region(item).professor.nameRes),
            LegendaryItems.speciesNames(item)
        )
        else -> stringResource(item.descriptionRes())
    }
}

/**
 * The Town Map: choose which of the open regions' Pokémon can appear.
 */
@Composable
private fun RegionFilterCard(db: PokemonDatabase, preferencesManager: PreferencesManager) {
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val owned = inventory.ownedItems()
    val unlocked = Region.entries.filter { it.pokedex == null || it.pokedex in owned }
    var disabled by remember { mutableStateOf(preferencesManager.disabledRegions) }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            Text(text = stringResource(R.string.region_filter_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.region_filter_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            unlocked.forEach { region ->
                val enabled = region.name !in disabled
                val isLast = enabled && unlocked.count { it.name !in disabled } == 1
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(region.nameRes),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = enabled,
                        enabled = !isLast,
                        onCheckedChange = { on ->
                            disabled = if (on) disabled - region.name else disabled + region.name
                            preferencesManager.disabledRegions = disabled
                        }
                    )
                }
            }
        }
    }
}

/**
 * The Shiny Charm can be switched off, for anyone who prefers the usual odds.
 */
@Composable
private fun KeyItemToggleCard(label: String, subtitle: String, initial: Boolean, onChange: (Boolean) -> Unit) {
    var enabled by remember { mutableStateOf(initial) }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingLarge),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { on ->
                    enabled = on
                    onChange(on)
                }
            )
        }
    }
}
