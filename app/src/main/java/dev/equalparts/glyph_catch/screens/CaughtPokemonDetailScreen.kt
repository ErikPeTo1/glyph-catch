package dev.equalparts.glyph_catch.screens

import android.text.format.DateFormat
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppBadge
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppEmptyState
import dev.equalparts.glyph_catch.AppScaffoldWithTopBar
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.ItemGlyphCircle
import dev.equalparts.glyph_catch.PokemonSpriteCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.components.formLabel
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.HeldItems
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.KyuremFusion
import dev.equalparts.glyph_catch.data.LEGENDARY_SPECIES
import dev.equalparts.glyph_catch.data.NpcEvents
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDao
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.SHEDINJA_POOL
import dev.equalparts.glyph_catch.data.Stat
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.data.releasePokemon
import dev.equalparts.glyph_catch.gameplay.spawner.WINTER_POOL
import dev.equalparts.glyph_catch.screens.inventory.UseItemDialog
import dev.equalparts.glyph_catch.util.EventHelpers
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.util.canHoldEverstone
import dev.equalparts.glyph_catch.util.canUseItemOn
import dev.equalparts.glyph_catch.util.levelChoiceTargets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private data class CaughtPokemonDetailInfo(
    val speciesId: Int?,
    val level: Int,
    val experience: Int,
    val appearedLabel: String?,
    val caughtLabel: String,
    val screenOffLabel: String,
    val spawnPoolName: String?,
    val isSpecialSpawn: Boolean,
    val isConditionalSpawn: Boolean,
    /** Delibird and Stantler only come at Christmas: the year they came, to show in the summary. */
    val christmasYear: Int? = null,

    /** The same for those met in the cold outside Christmas: the winter they came, by its first year. */
    val winterYear: Int? = null
)

@Composable
fun CaughtPokemonDetailScreen(
    db: PokemonDatabase,
    preferencesManager: PreferencesManager,
    pokemonId: String,
    onNavigateUp: () -> Unit,
    onOpenPokedex: (Int) -> Unit = {}
) {
    val pokemonDao = remember(db) { db.pokemonDao() }
    // Swipe sideways through the list it was opened from: the PC as filtered, the team...
    val ids = remember(pokemonId) { PokemonBrowse.ids.takeIf { pokemonId in it } ?: listOf(pokemonId) }
    val pager = rememberPagerState(initialPage = ids.indexOf(pokemonId).coerceAtLeast(0)) { ids.size }
    val scope = rememberCoroutineScope()
    // Shared across pager pages so toggling team/companion on one page doesn't leave neighbors stale
    var team by remember { mutableStateOf(preferencesManager.team) }
    var companionId by remember { mutableStateOf(preferencesManager.companionId) }
    var idleDisplay by remember { mutableStateOf(preferencesManager.glyphIdleDisplay) }

    AppScaffoldWithTopBar(
        title = if (ids.size > 1) {
            stringResource(R.string.caught_detail_position, pager.currentPage + 1, ids.size)
        } else {
            stringResource(R.string.caught_detail_title)
        },
        onBackClick = onNavigateUp
    ) { paddingValues ->
        HorizontalPager(
            state = pager,
            key = { ids[it] },
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) { page ->
            val id = ids[page]
            val caughtPokemon by remember(pokemonDao, id) { pokemonDao.watchCaughtPokemon(id) }
                .collectAsStateWithLifecycle(null)
            CaughtPokemonDetailContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSizes.spacingLarge),
                pokemon = caughtPokemon,
                db = db,
                pokemonDao = pokemonDao,
                preferencesManager = preferencesManager,
                team = team,
                onTeamChange = {
                    preferencesManager.team = it
                    team = preferencesManager.team
                },
                companionId = companionId,
                idleDisplay = idleDisplay,
                onCompanionRefresh = {
                    companionId = preferencesManager.companionId
                    idleDisplay = preferencesManager.glyphIdleDisplay
                },
                onRelease = { pokemon ->
                    scope.launch {
                        releasePokemon(db, preferencesManager, listOf(pokemon.id))
                        onNavigateUp()
                    }
                },
                onOpenPokedex = onOpenPokedex
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CaughtPokemonDetailContent(
    modifier: Modifier,
    pokemon: CaughtPokemon?,
    db: PokemonDatabase,
    pokemonDao: PokemonDao,
    preferencesManager: PreferencesManager,
    team: List<String>,
    onTeamChange: (List<String>) -> Unit,
    companionId: String?,
    idleDisplay: String,
    onCompanionRefresh: () -> Unit,
    onRelease: (CaughtPokemon) -> Unit,
    onOpenPokedex: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isStartingTraining by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        if (pokemon == null) {
            AppEmptyState(
                primaryText = stringResource(R.string.caught_detail_empty_title),
                secondaryText = stringResource(R.string.caught_detail_empty_subtitle)
            )
        } else {
            PokemonHero(
                pokemon = pokemon,
                onToggleFavorite = { scope.launch { pokemonDao.updateFavorite(pokemon.id, !pokemon.isFavorite) } },
                onRename = { nickname -> scope.launch { pokemonDao.updateNickname(pokemon.id, nickname) } },
                onTakeHeldItem = { scope.launch { HeldItems.take(db, pokemon.id) } }
            )

            // Training, team and the Glyph Matrix: filled when it's on
            val context = LocalContext.current
            val inTeam = pokemon.id in team
            // Without a companion picked, the matrix shows the training partner
            val isCompanion = companionId == pokemon.id ||
                (companionId == null && pokemon.isTraining && idleDisplay == PreferencesManager.IDLE_COMPANION)
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                DetailAction(
                    label = stringResource(
                        if (pokemon.isTraining) R.string.detail_action_training else R.string.detail_action_train
                    ),
                    on = pokemon.isTraining,
                    enabled = !isStartingTraining,
                    modifier = Modifier.weight(1f)
                ) {
                    scope.launch {
                        if (pokemon.isTraining) {
                            pokemonDao.clearTrainingPartner()
                            preferencesManager.clearTrainingPartner()
                        } else {
                            isStartingTraining = true
                            try {
                                pokemonDao.setActiveTrainingPartner(pokemon.id)
                                preferencesManager.markTrainingPartner(pokemon.id)
                            } finally {
                                isStartingTraining = false
                            }
                        }
                    }
                }
                DetailAction(
                    label = stringResource(R.string.detail_action_team),
                    on = inTeam,
                    enabled = inTeam || team.size < PreferencesManager.TEAM_SIZE,
                    modifier = Modifier.weight(1f)
                ) {
                    onTeamChange(if (inTeam) team - pokemon.id else team + pokemon.id)
                }
                // No Pokémon fits the (4a) Pro's small matrix, so there's no companion to show there
                if (!GlyphDevice.isPhone4aPro) {
                    DetailAction(
                        label = stringResource(R.string.detail_action_glyph),
                        on = isCompanion,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isCompanion) {
                            // Back to what it showed before, unless that would still be this Pokémon
                            preferencesManager.companionId = null
                            val before = preferencesManager.idleBeforeCompanion ?: idleDisplay
                            preferencesManager.idleBeforeCompanion = null
                            preferencesManager.glyphIdleDisplay =
                                if (before == PreferencesManager.IDLE_COMPANION && pokemon.isTraining) {
                                    PreferencesManager.IDLE_CLOCK
                                } else {
                                    before
                                }
                        } else {
                            // Choosing one means you want to see it
                            if (idleDisplay != PreferencesManager.IDLE_COMPANION) {
                                preferencesManager.idleBeforeCompanion = idleDisplay
                            }
                            preferencesManager.companionId = pokemon.id
                            preferencesManager.glyphIdleDisplay = PreferencesManager.IDLE_COMPANION
                        }
                        onCompanionRefresh()
                    }
                }
            }

            // A shiny legendary doesn't need its 1-in-32 odds card
            if (!(pokemon.isShiny && pokemon.speciesId in EventHelpers.FIXED_ODDS_SPECIES)) {
                ShinyChainCard(pokemon = pokemon)
            }

            val choices = remember(pokemon) { levelChoiceTargets(pokemon) }
            if (choices.isNotEmpty()) {
                EvolutionChoiceCard(choices = choices) { target ->
                    scope.launch {
                        val registered = pokemonDao.evolveCaught(pokemon, target.id, pokemon.level, pokemon.exp)
                        preferencesManager.dailyStats.add(Stat.EVOLUTIONS)
                        preferencesManager.dailyStats.add(Stat.NEW_SPECIES, registered)
                        preferencesManager.enqueueEvolutionNotification(
                            pokemon.speciesId,
                            target.id,
                            pokemon.isShiny,
                            pokemon.id
                        )
                    }
                }
            }

            KyuremFusionSection(db = db, preferences = preferencesManager, kyurem = pokemon)
            FormsSection(db = db, pokemon = pokemon)

            val everstone = canHoldEverstone(pokemon)
            if (everstone || friendshipEvolutions(pokemon).isNotEmpty()) {
                DetailSection(title = stringResource(R.string.detail_section_evolution)) {
                    FriendshipEvolutionHint(pokemon = pokemon)
                    if (everstone) {
                        EverstoneRow(locked = pokemon.evolutionLocked) { locked ->
                            scope.launch { pokemonDao.updateEvolutionLocked(pokemon.id, locked) }
                        }
                    }
                }
            }

            ItemsSection(db = db, preferences = preferencesManager, pokemon = pokemon)

            DetailSection(title = stringResource(R.string.detail_section_capture)) {
                CaptureDetails(pokemon = pokemon, pokemonDao = pokemonDao)
            }

            OutlinedButton(onClick = { onOpenPokedex(pokemon.speciesId) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pokedex_open))
            }

            ReleaseButton(pokemon = pokemon, onRelease = { onRelease(pokemon) })
        }
    }
}

/**
 * Rare Candies, stones and the like from the Bag, one button each, when they'd do something to this
 * Pokémon. Uses the same dialog as the Bag, so it asks the same things.
 */
@Composable
private fun ItemsSection(db: PokemonDatabase, preferences: PreferencesManager, pokemon: CaughtPokemon) {
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val usable = inventory.mapNotNull { entry ->
        val item = Item.entries.getOrNull(entry.itemId) ?: return@mapNotNull null
        if (entry.quantity > 0 && canUseItemOn(item, pokemon)) item to entry.quantity else null
    }
    var using by remember { mutableStateOf<Item?>(null) }
    if (usable.isEmpty()) return

    DetailSection(title = stringResource(R.string.detail_section_items)) {
        // A plain grid: the details already scroll, so a lazy one can't go inside
        usable.chunked(ITEM_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                row.forEach { (item, _) ->
                    val name = stringResource(item.nameRes())
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { using = item }
                            .padding(AppSizes.spacingExtraSmall),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingExtraSmall)
                    ) {
                        ItemGlyphCircle(item = item, contentDescription = name, size = 56.dp)
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
                repeat(ITEM_COLUMNS - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
    using?.let { item ->
        UseItemDialog(
            db = db,
            preferencesManager = preferences,
            item = item,
            selectedPokemon = pokemon,
            quantity = usable.firstOrNull { it.first == item }?.second ?: 0,
            onUsed = {},
            onClose = { using = null }
        )
    }
}

private const val ITEM_COLUMNS = 3

/**
 * Letting it go from its details, asked twice since it can't be undone. Favorites and the
 * training partner can't be released, like in the PC.
 */
@Composable
private fun ReleaseButton(pokemon: CaughtPokemon, onRelease: () -> Unit) {
    var step by remember(pokemon.id) { mutableIntStateOf(0) }
    val protected = pokemon.isFavorite || pokemon.isTraining
    val name = pokemon.nickname ?: Pokemon[pokemon.speciesId]?.displayName.orEmpty()
    OutlinedButton(
        onClick = { step = 1 },
        enabled = !protected,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.caught_screen_release_button),
            color = if (protected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        )
    }
    if (protected) {
        Text(
            text = stringResource(R.string.detail_release_protected),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (step > 0) {
        AlertDialog(
            onDismissRequest = { step = 0 },
            title = {
                Text(
                    stringResource(
                        if (step == 1) R.string.detail_release_title else R.string.detail_release_again_title,
                        name
                    )
                )
            },
            text = {
                Text(
                    if (step == 1) {
                        stringResource(R.string.caught_screen_release_message) + "\n\n" +
                            pluralStringResource(R.plurals.release_candy_note, 1, 1)
                    } else {
                        stringResource(R.string.detail_release_again_message, name)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (step == 1) {
                        step = 2
                    } else {
                        step = 0
                        onRelease()
                    }
                }) {
                    Text(
                        text = stringResource(
                            if (step ==
                                1
                            ) {
                                R.string.caught_screen_release_confirm
                            } else {
                                R.string.detail_release_again_button
                            }
                        ),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { step = 0 }) { Text(stringResource(R.string.caught_screen_release_cancel)) }
            }
        )
    }
}

/**
 * The DNA Splicers on a Kyurem: fuse it with a Reshiram or Zekrom from the PC, or split them again.
 * The absorbed one comes back exactly as it went in.
 */
@Composable
private fun KyuremFusionSection(db: PokemonDatabase, preferences: PreferencesManager, kyurem: CaughtPokemon) {
    if (kyurem.speciesId != KyuremFusion.KYUREM) return
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val fusion = remember(kyurem.fusedWith) { KyuremFusion.decode(kyurem) }
    val hasSplicers = inventory.any { it.itemId == Item.DNA_SPLICERS.ordinal && it.quantity > 0 }
    if (!hasSplicers && fusion == null) return
    val all by remember(db) { db.pokemonDao().watchAllCaught() }.collectAsStateWithLifecycle(emptyList())
    val partners = all.filter { KyuremFusion.canBeAbsorbed(it) }
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<CaughtPokemon?>(null) }

    DetailSection(title = stringResource(Item.DNA_SPLICERS.nameRes()), initiallyOpen = true) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
            when {
                fusion != null -> {
                    Text(
                        text = stringResource(R.string.fusion_fused_with, partnerLabel(fusion.partner)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(
                        onClick = { scope.launch { KyuremFusion.split(db, kyurem) } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.fusion_split)) }
                }
                partners.isEmpty() -> Text(
                    text = stringResource(R.string.fusion_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> partners.forEach { partner ->
                    Button(onClick = { confirm = partner }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fusion_with, partnerLabel(partner)))
                    }
                }
            }
        }
    }

    confirm?.let { partner ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.fusion_title)) },
            text = { Text(stringResource(R.string.fusion_confirm, partnerLabel(partner))) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch { KyuremFusion.fuse(db, preferences, kyurem, partner) }
                }) { Text(stringResource(R.string.fusion_title)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.caught_screen_release_cancel)) }
            }
        )
    }
}

/** Rotom's appliances and Deoxys's Meteorite: this one changes, the rest stay as they are. */
@Composable
private fun FormsSection(db: PokemonDatabase, pokemon: CaughtPokemon) {
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val owned = inventory.filter { it.quantity > 0 }.mapNotNull { Item.entries.getOrNull(it.itemId) }.toSet()
    val forms = Forms.choosableForms(pokemon.speciesId, owned)
    if (forms.isEmpty()) return
    val found by remember(pokemon.speciesId) { db.pokemonDao().watchFormsFound(pokemon.speciesId) }
        .collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val current = pokemon.form ?: "normal"

    DetailSection(title = stringResource(R.string.detail_section_forms)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            forms.forEach { form ->
                FormBubble(
                    pokemon = pokemon,
                    form = form,
                    // Its usual look is known from catching it, even in saves from before forms were recorded
                    known = form == forms.first() || form == current || form in found,
                    current = form == current,
                    onClick = { scope.launch { Forms.choose(db, pokemon, form) } }
                )
            }
        }
    }
}

/** The form's sprite, or a "?" until it has been seen, like an evolution not had yet. */
@Composable
private fun FormBubble(pokemon: CaughtPokemon, form: String, known: Boolean, current: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingTiny),
        modifier = Modifier
            .width(76.dp)
            .clip(shape)
            .then(if (current) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(enabled = !current, onClick = onClick)
            .padding(vertical = AppSizes.spacingSmall)
    ) {
        Box(contentAlignment = Alignment.Center) {
            PokemonSpriteCircle(
                pokemonId = pokemon.speciesId,
                pokemonName = formLabel(form),
                showSprite = known,
                size = 56.dp,
                shiny = pokemon.isShiny,
                form = form,
                showShinyBadge = false
            )
            if (!known) {
                Text(text = "?", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
        }
        Text(
            text = if (known) formLabel(form) else stringResource(R.string.form_new),
            style = MaterialTheme.typography.labelSmall,
            color = if (known) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
    }
}

/** "Reshiram Lv. 42 ✨", or its nickname. */
@Composable
private fun partnerLabel(pokemon: CaughtPokemon): String =
    (pokemon.nickname ?: Pokemon[pokemon.speciesId]?.displayName.orEmpty()) + " " +
        stringResource(R.string.components_level_chip, pokemon.level) + if (pokemon.isShiny) " ✨" else ""

@Composable
private fun EvolutionChoiceCard(choices: List<PokemonSpecies>, onChoose: (PokemonSpecies) -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AppSizes.spacingLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)
        ) {
            Text(
                text = stringResource(R.string.evolution_ready_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.evolution_choose_prompt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            choices.forEach { target ->
                Button(onClick = { onChoose(target) }, modifier = Modifier.fillMaxWidth()) {
                    Text(target.displayName)
                }
            }
        }
    }
}

@Composable
private fun EverstoneRow(locked: Boolean, onToggle: (Boolean) -> Unit) {
    run {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.everstone_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.everstone_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = locked, onCheckedChange = onToggle)
        }
    }
}

/** When and how it was caught, and its forms. */
@Composable
private fun CaptureDetails(pokemon: CaughtPokemon, pokemonDao: PokemonDao) {
    val species = Pokemon[pokemon.speciesId]
    val formsFound by remember(pokemon.speciesId) { pokemonDao.watchFormsFound(pokemon.speciesId) }
        .collectAsStateWithLifecycle(emptyList())
    val dateFormat =
        remember {
            SimpleDateFormat(
                DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMdyyyyHHmm"),
                Locale.getDefault()
            )
        }
    val appearedAtFormatted = remember(pokemon.spawnedAt) {
        pokemon.spawnedAt.takeIf { it > 0L }?.let { Date(it) }?.let(dateFormat::format)
    }
    val caughtAtFormatted = remember(pokemon.caughtAt) { dateFormat.format(Date(pokemon.caughtAt)) }
    val screenOffText = pluralStringResource(
        R.plurals.caught_detail_screen_off_minutes,
        pokemon.screenOffDurationMinutes,
        pokemon.screenOffDurationMinutes
    )
    CaughtPokemonInfoList(
        info = CaughtPokemonDetailInfo(
            speciesId = species?.id,
            level = pokemon.level,
            experience = pokemon.exp,
            appearedLabel = appearedAtFormatted,
            caughtLabel = caughtAtFormatted,
            screenOffLabel = screenOffText,
            spawnPoolName = pokemon.spawnPoolName,
            isSpecialSpawn = pokemon.isSpecialSpawn,
            isConditionalSpawn = pokemon.isConditionalSpawn,
            christmasYear = if (pokemon.isSpecialSpawn && pokemon.speciesId in CHRISTMAS_SPECIES) {
                // When it appeared, not when it was caught: one from the 26th caught in January is still that Christmas
                java.util.Calendar.getInstance().apply {
                    timeInMillis = pokemon.spawnedAt.takeIf { it > 0L } ?: pokemon.caughtAt
                }.get(java.util.Calendar.YEAR)
            } else {
                null
            },
            winterYear = if (pokemon.spawnPoolName?.startsWith(WINTER_POOL) == true &&
                pokemon.speciesId in CHRISTMAS_SPECIES
            ) {
                // A winter goes by the year it starts in: January and February belong to the December before
                val appeared = java.util.Calendar.getInstance().apply {
                    timeInMillis = pokemon.spawnedAt.takeIf { it > 0L } ?: pokemon.caughtAt
                }
                appeared.get(java.util.Calendar.YEAR) -
                    if (appeared.get(java.util.Calendar.MONTH) <= java.util.Calendar.FEBRUARY) 1 else 0
            } else {
                null
            }
        )
    )
    if (Forms.hasForms(pokemon.speciesId)) {
        pokemon.form?.let { InfoRow(label = stringResource(R.string.form_label), value = formLabel(it)) }
        InfoRow(
            label = stringResource(R.string.forms_found_label),
            value = "${formsFound.size}/${Forms.formsOf(pokemon.speciesId).size}"
        )
    }
}

@Composable
private fun CaughtPokemonInfoList(info: CaughtPokemonDetailInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
        InfoRow(
            label = stringResource(R.string.caught_detail_info_pokedex),
            value = info.speciesId?.let { stringResource(R.string.pokedex_entry_number, it) }
                ?: stringResource(R.string.common_unknown)
        )
        InfoRow(
            label = stringResource(R.string.caught_detail_info_appeared_on),
            value = info.appearedLabel ?: stringResource(R.string.common_unknown)
        )
        InfoRow(
            label = stringResource(R.string.caught_detail_info_caught_on),
            value = info.caughtLabel
        )
        InfoRow(
            label = stringResource(R.string.caught_detail_info_screen_off_time),
            value = info.screenOffLabel
        )

        when {
            info.christmasYear != null -> InfoRow(
                label = stringResource(R.string.caught_detail_info_spawn_pool),
                value = stringResource(R.string.caught_detail_encounter_christmas, info.christmasYear)
            )

            info.winterYear != null -> InfoRow(
                label = stringResource(R.string.caught_detail_info_spawn_pool),
                value = stringResource(R.string.caught_detail_encounter_winter, info.winterYear)
            )

            info.isSpecialSpawn -> InfoRow(
                label = stringResource(R.string.caught_detail_info_spawn_pool),
                value = stringResource(R.string.caught_detail_encounter_special)
            )

            info.isConditionalSpawn -> InfoRow(
                label = stringResource(R.string.caught_detail_info_spawn_pool),
                value = stringResource(R.string.caught_detail_encounter_event)
            )

            else -> info.spawnPoolName?.let { pool ->
                InfoRow(
                    label = stringResource(R.string.caught_detail_info_spawn_pool),
                    value = poolLabel(pool)
                )
            }
        }
    }
}

private val CHRISTMAS_SPECIES = setOf(Pokemon.DELIBIRD.id, Pokemon.STANTLER.id)

@Composable
private fun poolLabel(pool: String): String = when (pool) {
    "Common" -> stringResource(R.string.pool_common)
    "Uncommon" -> stringResource(R.string.pool_uncommon)
    "Rare" -> stringResource(R.string.pool_rare)
    "Very Rare", "Starter Pseudo" -> stringResource(R.string.pool_very_rare)
    "Egg" -> stringResource(R.string.pool_egg)
    NpcEvents.GIFT_POOL -> stringResource(R.string.pool_gift)
    SHEDINJA_POOL -> stringResource(R.string.pool_evolution)
    "Old Rod" -> stringResource(R.string.item_old_rod_name)
    "Good Rod" -> stringResource(R.string.item_good_rod_name)
    "Super Rod" -> stringResource(R.string.item_super_rod_name)
    else -> stringResource(R.string.caught_detail_encounter_event)
}

/**
 * The shiny chain, in one thin bar: catches of this species since its last shiny, up to the top
 * multiplier, and the multiplier reached so far.
 */
@Composable
private fun ShinyChainCard(pokemon: CaughtPokemon) {
    val context = LocalContext.current
    val caught = remember(pokemon.speciesId) { PreferencesManager(context).shinyChainCounts[pokemon.speciesId] ?: 0 }
    val legendary = pokemon.speciesId in EventHelpers.FIXED_ODDS_SPECIES
    val multiplier = EventHelpers.catchShinyMultiplier(caught)
    // The bar fills up towards the next step, and stays full at the top
    val steps = listOf(0) + EventHelpers.CATCH_STREAK_STEPS.map { it.first }
    val from = steps.last { caught >= it }
    val to = steps.firstOrNull { caught < it }
    val progress = if (to == null) 1f else (caught - from).toFloat() / (to - from)
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = AppSizes.spacingLarge, vertical = AppSizes.spacingMedium),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        if (legendary) R.string.caught_screen_filter_shiny else R.string.shiny_chain_title
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (!legendary && multiplier > 1) AppBadge(text = "×$multiplier")
            }
            if (legendary) {
                Text(
                    text = stringResource(
                        if (pokemon.speciesId in
                            LEGENDARY_SPECIES
                        ) {
                            R.string.shiny_odds_legendary
                        } else {
                            R.string.shiny_odds_fixed
                        },
                        EventHelpers.wildShinyOdds(EventHelpers.LEGENDARY_SHINY_MULTIPLIER)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = { }
            )
        }
    }
}
