package dev.equalparts.glyph_catch.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppEmptyState
import dev.equalparts.glyph_catch.AppScreenHeader
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.ItemGlyphCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.components.SortChip
import dev.equalparts.glyph_catch.data.BagPocket
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.bagIndex
import dev.equalparts.glyph_catch.data.isKeyItem
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.data.pocket
import dev.equalparts.glyph_catch.ndotFontFamily
import dev.equalparts.glyph_catch.screens.inventory.ItemBrowse
import dev.equalparts.glyph_catch.screens.inventory.itemDescription
import kotlin.math.abs

private data class InventoryUiItem(val item: Item, val quantity: Int, val name: String)

private enum class ItemSort(@StringRes val labelRes: Int) {
    TYPE(R.string.inventory_sort_type),
    NAME(R.string.pokemon_sort_name),
    QUANTITY(R.string.inventory_sort_quantity)
}

@Composable
fun InventoryScreen(db: PokemonDatabase, onItemClick: (Item) -> Unit = {}, onScreenShown: () -> Unit = {}) {
    LaunchedEffect(Unit) {
        onScreenShown()
    }

    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context) }
    val inventoryItems by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    var sort by rememberSaveable { mutableStateOf(ItemSort.TYPE) }
    var gridView by remember { mutableStateOf(preferences.bagGridView) }
    var pocket by rememberSaveable { mutableStateOf<BagPocket?>(null) }
    val ownedItems = remember(inventoryItems, sort) {
        val items = inventoryItems.mapNotNull { entry ->
            val item = Item.entries.getOrNull(entry.itemId) ?: return@mapNotNull null
            if (entry.quantity <= 0) return@mapNotNull null
            InventoryUiItem(item = item, quantity = entry.quantity, name = context.getString(item.nameRes()))
        }
        when (sort) {
            ItemSort.TYPE -> items.sortedBy { it.item.bagIndex }
            ItemSort.NAME -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            ItemSort.QUANTITY -> items.sortedWith(
                compareByDescending<InventoryUiItem> {
                    it.quantity
                }.thenBy { it.name }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSizes.spacingXLarge)
    ) {
        AppScreenHeader(
            title = stringResource(R.string.inventory_title),
            trailing = if (ownedItems.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = {
                        gridView = !gridView
                        preferences.bagGridView = gridView
                    }) {
                        if (gridView) {
                            Icon(
                                painter = painterResource(R.drawable.ic_view_list),
                                contentDescription = stringResource(R.string.caught_screen_list_view),
                                tint = Color.Unspecified,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Icon(
                                painterResource(R.drawable.icon_grid_dots),
                                contentDescription = stringResource(R.string.caught_screen_grid_view)
                            )
                        }
                    }
                }
            }
        )

        // Only pockets with something in them; one that runs out goes back to everything
        val available = BagPocket.entries.filter { p -> ownedItems.any { it.item.pocket == p } }
        val shown = pocket?.takeIf { it in available }

        if (ownedItems.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SortChip(
                    selected = sort,
                    options = ItemSort.entries,
                    label = { stringResource(it.labelRes) },
                    onSelect = { sort = it }
                )
                IconButton(onClick = { pocket = step(available, shown, -1) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.bag_previous_pocket)
                    )
                }
                Text(
                    text = stringResource(shown?.label ?: R.string.bag_all),
                    fontFamily = ndotFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { pocket = step(available, shown, 1) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.bag_next_pocket)
                    )
                }
                FilterChip(
                    selected = shown == null,
                    onClick = { pocket = null },
                    label = { Text(stringResource(R.string.bag_all)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(AppSizes.spacingLarge))

        if (ownedItems.isEmpty()) {
            InventoryEmptyState()
        } else {
            // Swiping sideways flips pockets like the arrows (the grid only scrolls up and down)
            val swipe = with(LocalDensity.current) { SWIPE_DISTANCE.toPx() }
            Box(
                modifier = Modifier.pointerInput(available, shown) {
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = {
                            if (abs(dragged) > swipe) pocket = step(available, shown, if (dragged < 0) 1 else -1)
                        }
                    ) { _, amount -> dragged += amount }
                }
            ) {
                val pocketItems = shown?.let { p -> ownedItems.filter { it.item.pocket == p } } ?: ownedItems
                InventoryGrid(
                    items = pocketItems,
                    pockets = shown == null && sort == ItemSort.TYPE,
                    gridView = gridView,
                    onItemClick = { item ->
                        ItemBrowse.ids = pocketItems.map { it.item.ordinal }
                        onItemClick(item)
                    }
                )
            }
        }
    }
}

/** The next pocket with items in [direction], wrapping around; from everything, the first or the last. */
private fun step(available: List<BagPocket>, current: BagPocket?, direction: Int): BagPocket? {
    if (available.isEmpty()) return null
    val index = current?.let { available.indexOf(it) } ?: -1
    if (index < 0) return if (direction > 0) available.first() else available.last()
    return available[(index + direction).mod(available.size)]
}

/** One grid for both views (one column for the list), with each pocket titled when sorted by type. */
@Composable
private fun InventoryGrid(
    items: List<InventoryUiItem>,
    pockets: Boolean,
    gridView: Boolean,
    onItemClick: (Item) -> Unit
) {
    val groups = if (pockets) items.groupBy { it.item.pocket }.toList() else listOf(null to items)
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (gridView) 3 else 1),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(if (gridView) AppSizes.spacingLarge else AppSizes.spacingSmall)
    ) {
        groups.forEach { (pocket, pocketItems) ->
            if (pocket != null) {
                item(key = pocket.name, span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(pocket.label),
                        fontFamily = ndotFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = AppSizes.spacingSmall)
                    )
                }
            }
            items(pocketItems, key = { it.item.name }) { uiItem ->
                if (gridView) {
                    InventoryItemCard(uiItem = uiItem, onItemClick = onItemClick)
                } else {
                    InventoryItemRow(uiItem = uiItem, onItemClick = onItemClick)
                }
            }
        }
    }
}

@Composable
private fun InventoryItemRow(uiItem: InventoryUiItem, onItemClick: (Item) -> Unit) {
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onItemClick(uiItem.item) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(AppSizes.spacingMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)
        ) {
            ItemGlyphCircle(item = uiItem.item, contentDescription = uiItem.name, size = LIST_ICON_SIZE)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiItem.name,
                    fontFamily = ndotFontFamily,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = itemDescription(uiItem.item),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = quantityLabel(uiItem),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val LIST_ICON_SIZE = 48.dp
private val SWIPE_DISTANCE = 80.dp

@Composable
private fun quantityLabel(uiItem: InventoryUiItem): String = if (uiItem.item.isKeyItem) {
    stringResource(R.string.inventory_key_item)
} else {
    stringResource(R.string.inventory_item_quantity, uiItem.quantity)
}

@Composable
private fun InventoryItemCard(uiItem: InventoryUiItem, onItemClick: (Item) -> Unit) {
    val name = stringResource(uiItem.item.nameRes())
    val quantityLabel = quantityLabel(uiItem)

    val cardModifier = Modifier
        .aspectRatio(0.85f)
        .clickable { onItemClick(uiItem.item) }

    AppCard(
        modifier = cardModifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSizes.spacingExtraSmall),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ItemGlyphCircle(
                item = uiItem.item,
                contentDescription = name,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .aspectRatio(1f)
            )

            Spacer(modifier = Modifier.height(AppSizes.spacingMicro))

            val fontSize = when {
                name.length >= 10 -> MaterialTheme.typography.labelMedium.fontSize
                else -> MaterialTheme.typography.labelLarge.fontSize
            }
            Text(
                text = name,
                fontFamily = ndotFontFamily,
                fontSize = fontSize,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )

            Text(
                text = quantityLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InventoryEmptyState() {
    AppEmptyState(
        primaryText = stringResource(R.string.inventory_empty_title),
        secondaryText = stringResource(R.string.inventory_empty_subtitle)
    )
}
