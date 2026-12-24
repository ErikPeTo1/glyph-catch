package dev.equalparts.glyph_catch.screens.professor

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppAlertDialog
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.ItemGlyphCircle
import dev.equalparts.glyph_catch.PokemonSpriteCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Collector
import dev.equalparts.glyph_catch.data.Egg
import dev.equalparts.glyph_catch.data.Eggs
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.Npc
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.canSpawnSpecies
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.data.nameRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CollectorStep { TALK, NO_EGG, PICK, CHOOSE_BABY, THANKS, SHOP, MAX_REPEL }

/**
 * A call to the Collector: he greets you (and explains the deal the first time), then you pick
 * the stones and Linking Cords to give and get an Egg for them.
 */
@Composable
fun CollectorCall(db: PokemonDatabase, preferencesManager: PreferencesManager, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(null)
    val eggs by remember(db) { db.eggDao().watchEggs() }.collectAsStateWithLifecycle(null)
    val rows = inventory ?: return
    val eggCount = eggs?.size ?: return
    val stock = remember(rows) {
        rows.mapNotNull { row -> Item.entries.getOrNull(row.itemId)?.let { it to row.quantity } }.toMap()
    }
    val owned = remember(rows) { rows.ownedItems() }
    val regions = remember(owned) { Region.active(owned, preferencesManager.disabledRegions) }
    val allowed: (Int) -> Boolean = { canSpawnSpecies(it, owned, regions) }
    val accepted = Collector.ACCEPTS.sumOf { stock[it] ?: 0 }
    val room = Eggs.capacity(owned, preferencesManager)
    // Rolled each time the items are handed over: going back and giving them again rolls again
    var shiny by remember { mutableStateOf(false) }

    var step by remember { mutableStateOf(CollectorStep.TALK) }
    var chosen by remember { mutableStateOf(emptyMap<Item, Int>()) }
    var busy by remember { mutableStateOf(false) }
    val name = stringResource(Npc.COLLECTOR.nameRes)
    val give: (Egg) -> Unit = { egg ->
        if (!busy) {
            busy = true
            scope.launch {
                val done = withContext(Dispatchers.IO) { Collector.trade(db, preferencesManager, chosen, egg) }
                busy = false
                step = if (done) CollectorStep.THANKS else CollectorStep.PICK
            }
        }
    }

    when (step) {
        // One menu: the shop (late game, once the clerk has brought the first Max Repels), the Eggs, goodbye
        CollectorStep.TALK -> {
            val pages = remember {
                val choices = listOfNotNull(
                    DialogueChoice(context.getString(R.string.collector_menu_trade)) {
                        step = CollectorStep.SHOP
                    }.takeIf { Item.MAX_REPEL in stock },
                    DialogueChoice(context.getString(R.string.collector_menu_eggs)) {
                        val canTrade = eggCount < room &&
                            Collector.babies(Collector.Offer.RANDOM, allowed).isNotEmpty() &&
                            accepted >= Collector.Offer.RANDOM.price
                        step = if (canTrade) CollectorStep.PICK else CollectorStep.NO_EGG
                    },
                    DialogueChoice(context.getString(R.string.collector_menu_bye)) {}
                )
                listOf(DialoguePage(context.getString(R.string.collector_hello), choices = choices))
            }
            CharacterDialog(
                sprite = Npc.COLLECTOR.sprite,
                name = name,
                pages = pages,
                onFinish = {
                    if (step == CollectorStep.TALK) onClose()
                },
                onDismiss = onClose
            )
        }
        CollectorStep.NO_EGG -> {
            val pages = remember {
                val reason = when {
                    eggCount >= room -> R.string.collector_full
                    // Unova has no babies: with only it on in the Town Map, no Egg can come out
                    Collector.babies(Collector.Offer.RANDOM, allowed).isEmpty() -> R.string.collector_no_babies
                    else -> R.string.collector_not_enough
                }
                listOf(DialoguePage(context.getString(reason)))
            }
            CharacterDialog(
                sprite = Npc.COLLECTOR.sprite,
                name = name,
                pages = pages,
                onFinish = { step = CollectorStep.TALK },
                onDismiss = onClose
            )
        }
        CollectorStep.SHOP -> {
            val pages = remember {
                if ((stock[Item.HEART_SCALE] ?: 0) >= Collector.MAX_REPEL_PRICE) {
                    listOf(
                        DialoguePage(
                            context.getString(R.string.collector_max_repel_ask, Collector.MAX_REPEL_PRICE),
                            choices = listOf(
                                DialogueChoice(context.getString(R.string.collector_max_repel_yes)) {
                                    if (busy) return@DialogueChoice
                                    busy = true
                                    step = CollectorStep.MAX_REPEL
                                    scope.launch {
                                        withContext(Dispatchers.IO) { Collector.tradeMaxRepel(db) }
                                        busy = false
                                    }
                                },
                                DialogueChoice(context.getString(R.string.collector_not_now)) {}
                            )
                        )
                    )
                } else {
                    listOf(
                        DialoguePage(context.getString(R.string.collector_max_repel_short, Collector.MAX_REPEL_PRICE))
                    )
                }
            }
            CharacterDialog(
                sprite = Npc.COLLECTOR.sprite,
                name = name,
                pages = pages,
                onFinish = { if (step == CollectorStep.SHOP) step = CollectorStep.TALK },
                onDismiss = onClose
            )
        }
        CollectorStep.PICK -> CollectorPicker(
            stock = stock,
            chosen = chosen,
            busy = busy,
            offerAvailable = { Collector.babies(it, allowed).isNotEmpty() },
            onChange = { chosen = it },
            onGive = { offer ->
                if (busy) return@CollectorPicker
                shiny = Eggs.rollShiny()
                if (offer == Collector.Offer.CHOICE) {
                    step = CollectorStep.CHOOSE_BABY
                } else {
                    give(Collector.eggOf(Collector.babies(offer, allowed).random(), shiny))
                }
            },
            onDismiss = onClose
        )
        CollectorStep.CHOOSE_BABY -> BabyChoice(
            babies = Collector.babies(Collector.Offer.CHOICE, allowed),
            shiny = shiny,
            busy = busy,
            onPick = { speciesId -> give(Collector.eggOf(speciesId, shiny)) },
            onBack = { step = CollectorStep.PICK }
        )
        CollectorStep.THANKS -> {
            val pages = remember { listOf(DialoguePage(context.getString(R.string.collector_thanks), egg = true)) }
            CharacterDialog(sprite = Npc.COLLECTOR.sprite, name = name, pages = pages, onFinish = onClose)
        }
        CollectorStep.MAX_REPEL -> {
            val pages = remember {
                listOf(DialoguePage(context.getString(R.string.collector_max_repel_done), gift = Item.MAX_REPEL))
            }
            CharacterDialog(sprite = Npc.COLLECTOR.sprite, name = name, pages = pages, onFinish = onClose)
        }
    }
}

/** The stones and cords in the Bag: tap an item to add one, or tap − under it to take one back. */
@Composable
private fun CollectorPicker(
    stock: Map<Item, Int>,
    chosen: Map<Item, Int>,
    busy: Boolean,
    offerAvailable: (Collector.Offer) -> Boolean,
    onChange: (Map<Item, Int>) -> Unit,
    onGive: (Collector.Offer) -> Unit,
    onDismiss: () -> Unit
) {
    val count = chosen.values.sum()
    val offer = Collector.Offer.forCount(count)?.takeIf(offerAvailable)
    val next = Collector.Offer.after(count)
    val items = Collector.ACCEPTS.filter { (stock[it] ?: 0) > 0 }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.collector_pick_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)) {
                Collector.Offer.entries.forEach { tier ->
                    Text(
                        text = stringResource(
                            R.string.collector_offer_line,
                            tier.price,
                            stringResource(tier.labelRes())
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (tier == offer) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.heightIn(max = 300.dp),
                    horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
                    verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
                ) {
                    items(items) { item ->
                        val given = chosen[item] ?: 0
                        val left = (stock[item] ?: 0) - given
                        val itemName = stringResource(item.nameRes())
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (given > 0) {
                                        Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(12.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(enabled = !busy && left > 0 && count < Collector.Offer.MAX) {
                                    onChange(chosen + (item to given + 1))
                                }
                                .alpha(if (left > 0 || given > 0) 1f else 0.35f)
                                .padding(AppSizes.spacingTiny)
                        ) {
                            ItemGlyphCircle(item = item, contentDescription = itemName, size = 44.dp)
                            Text(
                                text = if (given > 0) "$given/${stock[item] ?: 0}" else "×$left",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center
                            )
                            if (given > 0) {
                                Text(
                                    text = "−",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = !busy) {
                                            onChange(if (given <= 1) chosen - item else chosen + (item to given - 1))
                                        }
                                        .padding(horizontal = AppSizes.spacingSmall, vertical = AppSizes.spacingMicro)
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                    TextButton(onClick = { onChange(emptyMap()) }, enabled = count > 0) {
                        Text(stringResource(R.string.collector_clear))
                    }
                    if (next != null) {
                        TextButton(onClick = { onChange(Collector.autofill(stock, chosen, next.price)) }) {
                            Text(stringResource(R.string.collector_fill, next.price))
                        }
                    }
                }
                Text(
                    text = if (offer != null) {
                        stringResource(R.string.collector_ready, stringResource(offer.labelRes()))
                    } else if (next != null) {
                        stringResource(
                            R.string.collector_need_more,
                            next.price - count,
                            stringResource(next.labelRes())
                        )
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            Button(onClick = { offer?.let(onGive) }, enabled = !busy && offer != null) {
                Text(stringResource(R.string.collector_give, count))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } }
    )
}

/** For thirty items, the baby is yours to pick. Once in a long while, they all show up shiny. */
@Composable
private fun BabyChoice(babies: List<Int>, shiny: Boolean, busy: Boolean, onPick: (Int) -> Unit, onBack: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onBack,
        title = { Text(stringResource(R.string.collector_choose_title)) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.heightIn(max = 360.dp),
                horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
                verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
            ) {
                items(babies) { speciesId ->
                    val speciesName = Pokemon[speciesId]?.displayName.orEmpty()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !busy) { onPick(speciesId) }
                            .padding(AppSizes.spacingTiny)
                    ) {
                        PokemonSpriteCircle(
                            pokemonId = speciesId,
                            pokemonName = speciesName,
                            size = 56.dp,
                            shiny = shiny
                        )
                        Text(
                            text = speciesName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) } }
    )
}

private fun Collector.Offer.labelRes(): Int = when (this) {
    Collector.Offer.RANDOM -> R.string.collector_offer_random
    Collector.Offer.RARE -> R.string.collector_offer_rare
    Collector.Offer.CHOICE -> R.string.collector_offer_choice
}

/** The Collector in the Pokégear's contacts. */
@Composable
fun CollectorContactCard(onCall: () -> Unit) {
    NpcContactCard(Npc.COLLECTOR, stringResource(R.string.collector_subtitle), onCall = onCall)
}

/**
 * Someone met along the way who stays in the Pokégear's contacts. With [onTalk], the main button is
 * something else and calling them goes under it.
 */
@Composable
fun NpcContactCard(
    npc: Npc,
    subtitle: String,
    action: String = stringResource(R.string.pokegear_call),
    onTalk: (() -> Unit)? = null,
    onCall: () -> Unit
) {
    dev.equalparts.glyph_catch.AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)
        ) {
            CharacterSprite(npc.sprite, stringResource(npc.nameRes), modifier = Modifier.size(64.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = stringResource(npc.nameRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Button(onClick = onCall) { Text(action) }
                onTalk?.let { TextButton(onClick = it) { Text(stringResource(R.string.pokegear_call)) } }
            }
        }
    }
}
