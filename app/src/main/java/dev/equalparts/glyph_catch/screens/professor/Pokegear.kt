package dev.equalparts.glyph_catch.screens.professor

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppScaffoldWithTopBar
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.GiftReturns
import dev.equalparts.glyph_catch.data.InventoryItem
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.Npc
import dev.equalparts.glyph_catch.data.NpcEvent
import dev.equalparts.glyph_catch.data.NpcEvents
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Professor
import dev.equalparts.glyph_catch.data.ProfessorEvent
import dev.equalparts.glyph_catch.data.ProfessorEvents
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.gameplay.WaitingNotification
import dev.equalparts.glyph_catch.util.EventHelpers
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.widget.WidgetUpdater
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val FRIENDSHIP_TIP_AFTER_EEVEE = 5

/** A short pause between incoming NPC calls, so Roco, Ada and the clerk don't feel glued together. */
private const val NPC_CALL_GAP_MILLIS = 30_000L

fun List<InventoryItem>.ownedItems(): Set<Item> =
    filter { it.quantity > 0 }.mapNotNull { Item.entries.getOrNull(it.itemId) }.toSet()

/**
 * Gifts waiting for the player: every professor event except Oak's welcome. They're picked up
 * by calling the professor on the Pokégear.
 */
@Composable
fun rememberPendingCalls(db: PokemonDatabase, preferencesManager: PreferencesManager): List<ProfessorEvent> {
    val pokedexCount by remember(db) { db.pokemonDao().watchPokedexProgress() }.collectAsStateWithLifecycle(0)
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val pokedexIds by remember(db) { db.pokemonDao().watchCaughtSpeciesIds() }.collectAsStateWithLifecycle(emptyList())
    val totalCaught by remember(db) { db.pokemonDao().watchTotalCaughtCount() }.collectAsStateWithLifecycle(0)
    val introSeen = preferencesManager.professorIntroSeen
    val owned = inventory.ownedItems()
    // Read on every recomposition: picking a region with Oak brings that professor's call
    val chosen = preferencesManager.chosenRegion
    val completed = remember(pokedexIds) {
        val ids = pokedexIds.toSet()
        Region.entries.filter { region -> region.ids.all { it in ids } }.toSet()
    }
    // Five catches after the Eevee, which some players already had before this call existed
    val friendshipTip = !preferencesManager.friendshipTipSeen &&
        preferencesManager.eeveeGiftReceived &&
        totalCaught + preferencesManager.releasedCount >= NpcEvents.EEVEE_GIFT_CATCHES + FRIENDSHIP_TIP_AFTER_EEVEE
    return remember(introSeen, pokedexCount, owned, chosen, completed, friendshipTip) {
        if (!introSeen) {
            emptyList()
        } else {
            ProfessorEvents.pending(
                true,
                pokedexCount,
                owned,
                chosen,
                preferencesManager.regionOpenedAt,
                compassTip = preferencesManager.legendaryCompass &&
                    !preferencesManager.compassTipSeen &&
                    !GlyphDevice.pokeBallMode(preferencesManager),
                rumorTip = !preferencesManager.rumorTipSeen,
                birchThanks = preferencesManager.birchThanksPending,
                friendshipTip = friendshipTip,
                completed = completed
            )
                .filter { it != ProfessorEvent.Intro }
        }
    }
}

/**
 * Asks once about color sprites, then shows Professor Oak's welcome. Everything else arrives
 * as a call on the Pokégear.
 */
@Composable
fun ProfessorEventHost(db: PokemonDatabase, preferencesManager: PreferencesManager) {
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(null)
    var introSeen by remember { mutableStateOf(preferencesManager.professorIntroSeen) }
    var colorAsked by remember { mutableStateOf(preferencesManager.colorChoiceAsked) }
    if (!colorAsked) {
        ColorChoiceDialog { color ->
            preferencesManager.colorSprites = color
            preferencesManager.colorChoiceAsked = true
            colorAsked = true
        }
        return
    }
    val owned = inventory?.ownedItems() ?: return
    EventHelpers.hasShinyCharm = Item.SHINY_CHARM in owned && preferencesManager.shinyCharmEnabled
    var pokeBallTipSeen by remember { mutableStateOf(preferencesManager.pokeBallTipSeen) }
    // Settings changes come through here, so switching to the Poké Ball mode brings Oak right away
    val settingsChange by WidgetUpdater.changes.collectAsState()
    val pokeBallMode = remember(settingsChange) { GlyphDevice.pokeBallMode(preferencesManager) }
    if (introSeen && !pokeBallTipSeen && pokeBallMode) {
        // The Phone (4a) Pro's button can't catch, so Oak explains the Poké Ball right away
        val context = LocalContext.current
        val pages = remember { ProfessorScripts.pokeBallTip(context) }
        val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            WidgetUpdater.refresh(context)
        }
        ProfessorDialog(professor = Professor.OAK, pages = pages, onFinish = {
            preferencesManager.pokeBallTipSeen = true
            pokeBallTipSeen = true
            if (preferencesManager.waitingNotification && !WaitingNotification.canPost(context)) {
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        })
        return
    }
    var nameKnown by remember { mutableStateOf(preferencesManager.playerName != null) }
    if (introSeen && !nameKnown) {
        val context = LocalContext.current
        val pages = remember { ProfessorScripts.forgotName(context) }
        ProfessorDialog(professor = Professor.OAK, pages = pages, onFinish = { nameKnown = true })
        return
    }
    if (introSeen) {
        NpcEventHost(db, preferencesManager, inventory.orEmpty())
        return
    }

    val context = LocalContext.current
    val pages = remember { ProfessorScripts.event(context, ProfessorEvent.Intro, 0) }
    val scope = rememberCoroutineScope()
    ProfessorDialog(professor = Professor.OAK, pages = pages, onFinish = {
        introSeen = true
        nameKnown = true
        scope.launch {
            withContext(Dispatchers.IO) { ProfessorEvents.complete(ProfessorEvent.Intro, db, preferencesManager) }
        }
    })
}

/**
 * The Fisherman, the clerk and the breeder: each one appears once, when its item is earned.
 */
@Composable
private fun NpcEventHost(db: PokemonDatabase, preferencesManager: PreferencesManager, inventory: List<InventoryItem>) {
    val pokedexCount by remember(db) { db.pokemonDao().watchPokedexProgress() }.collectAsStateWithLifecycle(-1)
    val totalCaught by remember(db) { db.pokemonDao().watchTotalCaughtCount() }.collectAsStateWithLifecycle(-1)
    var finished by remember { mutableStateOf(emptySet<NpcEvent>()) }
    // The Pokémon some calls wait for: Genesect (its Drives) and Rotom (the appliances)
    val registered by produceState(emptySet<Int>(), pokedexCount) {
        value = withContext(Dispatchers.IO) {
            listOf(Forms.GENESECT, Forms.ROTOM).filter { db.pokemonDao().hasPokedexEntry(it) }.toSet()
        }
    }
    // Ticks so the next call shows up once the gap is over, without leaving Inicio
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(5_000)
            value = System.currentTimeMillis()
        }
    }
    // Erik's Eevee or Birch's Poochyena, let go a few days ago, come back on their own (checked every hour)
    var cameBack by remember { mutableStateOf<CaughtPokemon?>(null) }
    LaunchedEffect(totalCaught, now / HOUR_MILLIS, cameBack == null) {
        if (cameBack != null) return@LaunchedEffect
        cameBack = withContext(Dispatchers.IO) {
            GiftReturns.due(db, preferencesManager, System.currentTimeMillis()).firstOrNull()
                ?.let { GiftReturns.bringBack(db, preferencesManager, it) }
        }
    }
    cameBack?.let { pokemon ->
        val name = Pokemon[pokemon.speciesId]?.displayName.orEmpty()
        GiftBubble(pokemon, stringResource(R.string.gift_return_message, name)) { cameBack = null }
        return
    }
    if (pokedexCount < 0 || totalCaught < 0) return
    if (now - preferencesManager.lastNpcCallAt < NPC_CALL_GAP_MILLIS) return
    val inBag = inventory.mapNotNull { Item.entries.getOrNull(it.itemId) }.toSet()
    val caughtEver = totalCaught + preferencesManager.releasedCount
    val event = NpcEvents.pending(
        caughtEver,
        pokedexCount,
        inBag,
        preferencesManager.breederMet,
        preferencesManager.collectorMet,
        // Never in hidden mode: those stats aren't sent anyway
        preferencesManager.developerCalled || preferencesManager.playWhileInUse,
        preferencesManager.eeveeGiftReceived,
        preferencesManager.minerMet,
        preferencesManager.scientistMet,
        preferencesManager.regionPath(inBag),
        japaneseThanks = !preferencesManager.japaneseThanked &&
            LocalConfiguration.current.locales[0].language == "ja",
        genesectCaught = Forms.GENESECT in registered,
        rotomCaught = Forms.ROTOM in registered,
        applianceToday = preferencesManager.lastApplianceDay == LocalDate.now().toEpochDay(),
        ruinManiacMet = preferencesManager.ruinManiacMet,
        spheresExplained = preferencesManager.spheresExplained
    )
        .firstOrNull { it !in finished } ?: return

    val context = LocalContext.current
    val npc = remember(event) { NpcEvents.npcFor(event, preferencesManager) }
    val pages = remember(event) { NpcScripts.event(context, event, pokedexCount) }
    val scope = rememberCoroutineScope()
    CharacterDialog(sprite = npc.sprite, name = stringResource(npc.nameRes), pages = pages, onFinish = {
        finished = finished + event
        preferencesManager.lastNpcCallAt = System.currentTimeMillis()
        scope.launch { withContext(Dispatchers.IO) { NpcEvents.complete(event, db, preferencesManager) } }
    })
}

private const val HOUR_MILLIS = 60 * 60 * 1000L

/**
 * The phone from Pokémon Gold and Silver: call a professor to hear how your Pokédex is going
 * and the latest rumors. A professor with something for you has a call waiting.
 */
@Composable
fun PokegearScreen(
    db: PokemonDatabase,
    preferencesManager: PreferencesManager,
    onBackClick: () -> Unit,
    onMine: () -> Unit
) {
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val pokedexIds by remember(db) { db.pokemonDao().watchCaughtSpeciesIds() }.collectAsStateWithLifecycle(emptyList())
    val inBox by remember(db) {
        db.pokemonDao().watchAllCaught().map { all -> all.mapTo(HashSet()) { it.speciesId } }
    }.collectAsStateWithLifecycle(emptySet())
    var finished by remember { mutableStateOf(emptySet<ProfessorEvent>()) }
    // The pending list is cached and tips with nothing to hand over don't refresh it: without this, the
    // red dot stayed after the call and tapping Call did nothing
    val pendingCalls = rememberPendingCalls(db, preferencesManager).filter { it !in finished }
    val waiting = pendingCalls.map { it.professor }.toSet()
    val contacts = remember(inventory, waiting) {
        val known = ProfessorEvents.contacts(preferencesManager.professorIntroSeen, inventory.ownedItems())
        Professor.entries.filter { it in known || it in waiting }
    }
    var calling by remember { mutableStateOf<Professor?>(null) }
    var callingCollector by remember { mutableStateOf(false) }
    var callingScientist by remember { mutableStateOf(false) }
    var callingRuinManiac by remember { mutableStateOf(false) }
    var callingMiner by remember { mutableStateOf(false) }
    var giftCall by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AppScaffoldWithTopBar(title = stringResource(R.string.pokegear_title), onBackClick = onBackClick) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = AppSizes.spacingLarge),
            contentPadding = PaddingValues(vertical = AppSizes.spacingMedium),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)
        ) {
            items(contacts) { professor ->
                ContactCard(professor = professor, hasCall = professor in waiting, onCall = {
                    giftCall = professor in waiting
                    calling = professor
                })
            }
            // Once he has introduced himself, the Collector trades Eggs for the stones that pile up
            if (preferencesManager.collectorMet) {
                item { CollectorContactCard(onCall = { callingCollector = true }) }
            }
            if (preferencesManager.minerMet) {
                item {
                    val dig = preferencesManager.miningDig
                    val fragments = preferencesManager.miningFragments + if (dig != null) 1 else 0
                    NpcContactCard(
                        Npc.MINER,
                        pluralStringResource(R.plurals.miner_subtitle, fragments, fragments),
                        action = stringResource(R.string.miner_dig),
                        onTalk = { callingMiner = true },
                        onCall = onMine
                    )
                }
            }
            if (preferencesManager.scientistMet) {
                item {
                    NpcContactCard(Npc.SCIENTIST, stringResource(R.string.scientist_subtitle), onCall = {
                        callingScientist = true
                    })
                }
            }
            if (preferencesManager.ruinManiacMet) {
                item {
                    NpcContactCard(Npc.RUIN_MANIAC, stringResource(R.string.ruin_maniac_subtitle), onCall = {
                        callingRuinManiac = true
                    })
                }
            }
        }
    }

    if (callingCollector) {
        CollectorCall(db, preferencesManager, onClose = { callingCollector = false })
        return
    }
    if (callingScientist) {
        ScientistCall(db, preferencesManager, onClose = { callingScientist = false })
        return
    }
    if (callingMiner) {
        MinerCall(db, preferencesManager, onClose = { callingMiner = false })
        return
    }
    if (callingRuinManiac) {
        RuinManiacCall(db, onClose = { callingRuinManiac = false })
        return
    }

    val professor = calling ?: return
    if (giftCall) {
        // Hand over everything this professor has, one conversation after another
        val event = pendingCalls.firstOrNull { it.professor == professor && it !in finished }
        if (event == null) {
            LaunchedEffect(Unit) { calling = null }
            return
        }
        val pages = remember(event) { ProfessorScripts.event(context, event, pokedexIds.size) }
        ProfessorDialog(professor = professor, pages = pages, onFinish = {
            finished = finished + event
            scope.launch { withContext(Dispatchers.IO) { ProfessorEvents.complete(event, db, preferencesManager) } }
        })
    } else {
        val pages = remember(professor) {
            ProfessorScripts.call(
                context,
                professor,
                pokedexIds.toSet(),
                inBox,
                preferencesManager,
                inventory.ownedItems()
            )
        }
        ProfessorDialog(
            professor = professor,
            pages = pages,
            onFinish = { calling = null },
            onDismiss = { calling = null }
        )
    }
}

@Composable
private fun ContactCard(professor: Professor, hasCall: Boolean, onCall: () -> Unit) {
    val name = stringResource(professor.nameRes)
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)
        ) {
            ProfessorSprite(professor, modifier = Modifier.size(64.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (hasCall) {
                        stringResource(R.string.pokegear_has_something)
                    } else {
                        stringResource(Region.ofProfessor(professor).nameRes)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasCall) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            BadgedBox(badge = { if (hasCall) CallBadge() }) {
                Button(onClick = onCall) { Text(stringResource(R.string.pokegear_call)) }
            }
        }
    }
}
