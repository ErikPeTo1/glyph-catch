package dev.equalparts.glyph_catch.screens.professor

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppAlertDialog
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.ItemGlyphCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.MineBiome
import dev.equalparts.glyph_catch.data.MineUpgrade
import dev.equalparts.glyph_catch.data.Npc
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.gameplay.CatchRecorder
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private sealed interface MinerStep {
    data object Talk : MinerStep
    data object Upgrades : MinerStep
    data class Ask(val upgrade: MineUpgrade) : MinerStep
    data class Bought(val upgrade: MineUpgrade) : MinerStep
    data object Notebook : MinerStep
}

/** A call to Roark: he improves the mine for Spheres, and lends you his notebook of what's come out of it. */
@Composable
fun MinerCall(db: PokemonDatabase, preferencesManager: PreferencesManager, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(null)
    val spheres = (inventory ?: return).firstOrNull { it.itemId == Item.SPHERE.ordinal }?.quantity ?: 0
    var step by remember { mutableStateOf<MinerStep>(MinerStep.Talk) }
    var busy by remember { mutableStateOf(false) }

    fun buy(upgrade: MineUpgrade) {
        if (busy) return
        busy = true
        // Outside the call, so closing it right away can't take the Spheres for nothing
        val job = CatchRecorder.scope.async { MineUpgrade.buy(db, preferencesManager, upgrade) }
        scope.launch {
            step = if (job.await()) MinerStep.Bought(upgrade) else MinerStep.Ask(upgrade)
            busy = false
        }
    }

    fun choice(@StringRes label: Int, onPick: () -> Unit) =
        DialogueChoice(context.getString(label), advances = false, onPick = onPick)

    if (step == MinerStep.Notebook) {
        MineNotebook(preferencesManager.mineLog, onBack = { step = MinerStep.Talk })
        return
    }

    val pages = remember(step) {
        val page = when (val current = step) {
            MinerStep.Talk, MinerStep.Notebook -> DialoguePage(
                context.getString(R.string.miner_hello),
                choices = listOf(
                    choice(R.string.miner_menu_upgrades) { step = MinerStep.Upgrades },
                    choice(R.string.miner_menu_notebook) { step = MinerStep.Notebook },
                    choice(R.string.collector_menu_bye, onClose)
                )
            )
            MinerStep.Upgrades -> {
                val left = MineUpgrade.entries.mapNotNull { upgrade ->
                    val level = preferencesManager.mineUpgradeLevel(upgrade)
                    val price = upgrade.priceAfter(level) ?: return@mapNotNull null
                    val now = upgrade.base + level
                    val label = "${context.getString(upgrade.nameRes())}: $now → ${now + 1}"
                    DialogueChoice(label, advances = false, spheres = price) { step = MinerStep.Ask(upgrade) }
                }
                DialoguePage(
                    if (left.isEmpty()) {
                        context.getString(R.string.miner_upgrades_none)
                    } else {
                        context.getString(R.string.miner_upgrades_which)
                    },
                    choices = left + choice(R.string.common_back) { step = MinerStep.Talk }
                )
            }
            is MinerStep.Ask -> {
                val level = preferencesManager.mineUpgradeLevel(current.upgrade)
                val price = current.upgrade.priceAfter(level) ?: 0
                val effect = context.getString(current.upgrade.effectRes(), current.upgrade.base + level + 1)
                if (spheres < price) {
                    DialoguePage(
                        effect + " " + context.getString(R.string.miner_upgrade_short, price, spheres),
                        choices = listOf(choice(R.string.common_back) { step = MinerStep.Upgrades })
                    )
                } else {
                    DialoguePage(
                        effect + " " + context.getString(R.string.miner_upgrade_ask, price),
                        choices = listOf(
                            choice(R.string.miner_upgrade_yes) { buy(current.upgrade) },
                            choice(R.string.ruin_maniac_not_now) { step = MinerStep.Upgrades }
                        )
                    )
                }
            }
            is MinerStep.Bought -> DialoguePage(context.getString(R.string.miner_upgrade_done))
        }
        listOf(page)
    }
    CharacterDialog(
        sprite = Npc.MINER.sprite,
        name = stringResource(Npc.MINER.nameRes),
        pages = pages,
        // Only the thanks can be tapped through: every other page waits for a choice
        onFinish = { step = MinerStep.Upgrades },
        onDismiss = onClose,
        top = { SpherePill(spheres) }
    )
}

/** How many Spheres are in the Bag. Black in both themes, like the calls it's shown in. */
@Composable
internal fun SpherePill(count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Color.Black, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .padding(start = AppSizes.spacingTiny, end = AppSizes.spacingMedium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingTiny)
    ) {
        ItemGlyphCircle(
            Item.SPHERE,
            stringResource(R.string.item_sphere_name),
            backgroundColor = Color.Transparent,
            size = 36.dp
        )
        Text(count.toString(), color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

/** Each biome with what can come out of it: a "?" until it has, and rare biomes unnamed until dug in. */
@Composable
private fun MineNotebook(log: Set<String>, onBack: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onBack,
        title = { Text(stringResource(R.string.miner_menu_notebook)) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
            ) {
                items(MineBiome.REGULAR + (MineBiome.entries - MineBiome.REGULAR.toSet())) { biome ->
                    val visited = biome.name in log
                    val found = biome.loot.filter { "$biome:$it" in log }
                    Column(verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (visited || !biome.isRare) stringResource(biome.titleRes()) else "???",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text("${found.size}/${biome.loot.size}", style = MaterialTheme.typography.labelMedium)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
                            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
                        ) {
                            biome.loot.forEach { item ->
                                if (item in found) {
                                    ItemGlyphCircle(item, stringResource(item.nameRes()), size = 36.dp)
                                } else {
                                    Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                        Text("?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) } }
    )
}

@StringRes
private fun MineUpgrade.nameRes(): Int = when (this) {
    MineUpgrade.DESTINATIONS -> R.string.mine_upgrade_destinations
    MineUpgrade.STORAGE -> R.string.mine_upgrade_storage
    MineUpgrade.DETECTOR -> R.string.mine_upgrade_detector
}

@StringRes
private fun MineUpgrade.effectRes(): Int = when (this) {
    MineUpgrade.DESTINATIONS -> R.string.mine_upgrade_destinations_effect
    MineUpgrade.STORAGE -> R.string.mine_upgrade_storage_effect
    MineUpgrade.DETECTOR -> R.string.mine_upgrade_detector_effect
}
