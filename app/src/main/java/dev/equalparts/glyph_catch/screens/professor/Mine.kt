package dev.equalparts.glyph_catch.screens.professor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppScaffoldWithTopBar
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.LocalColorSprites
import dev.equalparts.glyph_catch.LocalGlyphSprites
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Dig
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.InventoryItem
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.MineBiome
import dev.equalparts.glyph_catch.data.Mining
import dev.equalparts.glyph_catch.data.MiningConfig
import dev.equalparts.glyph_catch.data.MiningShapes
import dev.equalparts.glyph_catch.data.MiningTool
import dev.equalparts.glyph_catch.data.Npc
import dev.equalparts.glyph_catch.data.PokedexForm
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Region
import dev.equalparts.glyph_catch.data.Revival
import dev.equalparts.glyph_catch.data.displayName
import dev.equalparts.glyph_catch.data.isFossil
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.data.spawnFilter
import dev.equalparts.glyph_catch.gameplay.CatchRecorder
import dev.equalparts.glyph_catch.gameplay.PersistentSpawn
import dev.equalparts.glyph_catch.gameplay.ReviveNotification
import dev.equalparts.glyph_catch.gameplay.spawner.Season
import dev.equalparts.glyph_catch.rememberFemaleSprite
import dev.equalparts.glyph_catch.screens.AnimatedPokemonSprite
import dev.equalparts.glyph_catch.util.ItemSpriteUtils
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Serializes lab item deductions so rapid choices can't double-spend or double-start a revival. */
private val labMutex = Mutex()

/**
 * Digging out the miner's rock fragments, with the pick and the hammer of the Sinnoh Underground.
 * Saved after every blow: you can put the phone down at any moment and lose nothing.
 */
@Composable
fun MiningScreen(db: PokemonDatabase, preferencesManager: PreferencesManager, onBackClick: () -> Unit) {
    val inventory by db.inventoryDao().watchAllItems().collectAsStateWithLifecycle(emptyList())
    val maxCracks = remember { MiningConfig.maxCracks(preferencesManager.sturdyWall) }
    var dig by remember { mutableStateOf(preferencesManager.miningDig) }
    var fragments by remember { mutableIntStateOf(preferencesManager.miningFragments) }
    var tool by remember { mutableStateOf(MiningTool.PICK) }
    val context = LocalContext.current
    var found by remember { mutableStateOf<List<Item>?>(null) }
    val hadSpiritomb by produceState(false) {
        value = withContext(Dispatchers.IO) { db.pokemonDao().hasPokedexEntry(Pokemon.SPIRITOMB.id) }
    }

    fun finish(done: Dig) {
        if (preferencesManager.miningDig == null) return
        val items = Mining.collected(done)
        // Cleared before handing out the items, so a dig is never paid twice
        preferencesManager.miningDig = null
        preferencesManager.dailyStats.bump("mining_digs")
        dig = null
        found = items
        // Granted outside the screen's scope, so pressing Back right away can't lose the loot
        CatchRecorder.scope.launch { items.forEach { CatchRecorder.grant(db, it) } }
    }

    AppScaffoldWithTopBar(title = stringResource(R.string.mine_title), onBackClick = onBackClick) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(AppSizes.spacingLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                pluralStringResource(R.plurals.miner_subtitle, fragments, fragments),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val current = dig
            if (current == null) {
                if (fragments > 0) {
                    Button(onClick = {
                        val owned = inventory.ownedItems()
                        val fresh = Mining.newDig(
                            Region.active(owned, preferencesManager.disabledRegions),
                            hadSpiritomb = hadSpiritomb,
                            season = Season.current(preferencesManager)
                        )
                        preferencesManager.miningDig = fresh
                        preferencesManager.miningFragments = fragments - 1
                        fragments -= 1
                        dig = fresh
                    }) { Text(stringResource(R.string.mine_start)) }
                } else {
                    Text(
                        stringResource(R.string.mine_empty, MiningConfig.CATCHES_PER_FRAGMENT),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                return@Column
            }

            Text(
                stringResource(
                    when (current.biome) {
                        MineBiome.CAVE -> R.string.mine_biome_cave
                        MineBiome.CRYSTAL -> R.string.mine_biome_crystal
                        MineBiome.VOLCANIC -> R.string.mine_biome_volcanic
                    }
                ),
                style = MaterialTheme.typography.labelLarge
            )
            CrackBar(current.cracks, maxCracks)
            MineWall(current) { x, y ->
                val next = Mining.hit(current, x, y, tool, maxCracks)
                // Saved before anything else: leaving now loses nothing
                preferencesManager.miningDig = next
                dig = next
                if (Mining.isFinished(next, maxCracks)) finish(next)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)) {
                FilterChip(
                    selected = tool == MiningTool.PICK,
                    onClick = { tool = MiningTool.PICK },
                    label = { Text(stringResource(R.string.mine_pick)) }
                )
                FilterChip(
                    selected = tool == MiningTool.HAMMER,
                    onClick = { tool = MiningTool.HAMMER },
                    label = { Text(stringResource(R.string.mine_hammer)) }
                )
            }
        }
    }

    found?.let { items ->
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text(stringResource(if (items.isEmpty()) R.string.mine_collapsed else R.string.mine_found)) },
            text = {
                Text(
                    if (items.isEmpty()) {
                        stringResource(R.string.mine_nothing)
                    } else {
                        items.groupingBy { it }.eachCount().entries.joinToString("\n") { (item, count) ->
                            context.getString(item.nameRes()) + if (count > 1) " ×$count" else ""
                        }
                    }
                )
            },
            confirmButton = { TextButton(onClick = { found = null }) { Text(stringResource(android.R.string.ok)) } }
        )
    }
}

private const val CRACK_DOTS = 25

/** How many cracks the wall can take, as a row of dots that light up like the Glyph Matrix. */
@Composable
private fun CrackBar(cracks: Int, maxCracks: Int) {
    val lit = MaterialTheme.colorScheme.onSurface
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppSizes.spacingMedium)
    ) {
        val dots = CRACK_DOTS
        val step = size.width / dots
        // Each dot stands for the same share of the wall, sturdy or not
        val filled = (cracks * dots + maxCracks - 1) / maxCracks
        for (i in 0 until dots) {
            drawCircle(
                if (i < filled) lit else lit.copy(alpha = 0.2f),
                radius = minOf(step, size.height) * 0.35f,
                center = Offset(step * i + step / 2, size.height / 2)
            )
        }
    }
}

/**
 * The rock wall: pixel-art rock that gets harder-looking the more layers are left, from the wall's biome
 * in color and from the grey Glyph set without.
 */
@Composable
private fun MineWall(dig: Dig, onHit: (Int, Int) -> Unit) {
    val context = LocalContext.current
    val color = LocalColorSprites.current
    // Ground first, then soft, medium and hard rock
    val tiles = wallTiles(dig.biome, color).map { ImageBitmap.imageResource(it) }
    val ground = tiles[0]
    val rocks = tiles.drop(1)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(MiningConfig.WIDTH / MiningConfig.HEIGHT.toFloat())
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = size.width / MiningConfig.WIDTH
            for (y in 0 until MiningConfig.HEIGHT) {
                for (x in 0 until MiningConfig.WIDTH) drawTile(ground, x, y, cell)
            }
        }
        // Each item's own icon, drawn over its cells
        dig.items.forEach { buried ->
            val shape = MiningShapes.ROWS.getValue(buried.item)
            val glyph = !color && LocalGlyphSprites.current
            val res = if (glyph) {
                ItemSpriteUtils.getMatrixResourceId(context, buried.item)
            } else {
                ItemSpriteUtils.getColorResourceId(context, buried.item)
            }
            if (res != 0) {
                BoxWithCell(buried.x, buried.y, shape[0].length, shape.size, buried.turns) {
                    Image(
                        bitmap = ImageBitmap.imageResource(res),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        colorFilter = if (color || glyph) null else MonochromeFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(dig) {
                    detectTapGestures { offset ->
                        val cell = size.width / MiningConfig.WIDTH.toFloat()
                        val x = (offset.x / cell).toInt().coerceIn(0, MiningConfig.WIDTH - 1)
                        val y = (offset.y / cell).toInt().coerceIn(0, MiningConfig.HEIGHT - 1)
                        onHit(x, y)
                    }
                }
        ) {
            val cell = size.width / MiningConfig.WIDTH
            for (y in 0 until MiningConfig.HEIGHT) {
                for (x in 0 until MiningConfig.WIDTH) {
                    val layers = dig.layers[y * MiningConfig.WIDTH + x]
                    if (layers == 0) continue
                    // 1-2 soft, 3-4 medium, 5-6 hard
                    drawTile(rocks[((layers - 1) / 2).coerceIn(0, rocks.lastIndex)], x, y, cell)
                }
            }
        }
    }
}

/** The wall's tiles (ground, soft, medium, hard): the biome's in color, the grey Glyph set without. */
private fun wallTiles(biome: MineBiome, color: Boolean): List<Int> = when {
    !color -> listOf(
        R.drawable.mine_mono_ground,
        R.drawable.mine_mono_rock_soft,
        R.drawable.mine_mono_rock_medium,
        R.drawable.mine_mono_rock_hard
    )
    biome == MineBiome.CRYSTAL -> listOf(
        R.drawable.mine_crystal_ground,
        R.drawable.mine_crystal_rock_soft,
        R.drawable.mine_crystal_rock_medium,
        R.drawable.mine_crystal_rock_hard
    )
    biome == MineBiome.VOLCANIC -> listOf(
        R.drawable.mine_volcanic_ground,
        R.drawable.mine_volcanic_rock_soft,
        R.drawable.mine_volcanic_rock_medium,
        R.drawable.mine_volcanic_rock_hard
    )
    else -> listOf(
        R.drawable.mine_ground,
        R.drawable.mine_rock_soft,
        R.drawable.mine_rock_medium,
        R.drawable.mine_rock_hard
    )
}

/** One wall cell's pixel-art tile, scaled up without smoothing. */
private fun DrawScope.drawTile(image: ImageBitmap, x: Int, y: Int, cell: Float) {
    drawImage(
        image,
        dstOffset = IntOffset((x * cell).roundToInt(), (y * cell).roundToInt()),
        dstSize = IntSize(
            ((x + 1) * cell).roundToInt() - (x * cell).roundToInt(),
            ((y + 1) * cell).roundToInt() - (y * cell).roundToInt()
        ),
        filterQuality = FilterQuality.None
    )
}

/** Places [content], [width] x [height] cells as drawn, over the wall turned [turns] quarter turns clockwise. */
@Composable
private fun BoxWithCell(x: Int, y: Int, width: Int, height: Int, turns: Int, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val cell = maxWidth / MiningConfig.WIDTH
        val sideways = turns % 2 == 1
        Box(
            modifier = Modifier
                .offset(x = cell * x, y = cell * y)
                .size(
                    width = cell * (if (sideways) height else width),
                    height =
                    cell * (if (sideways) width else height)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .requiredSize(width = cell * width, height = cell * height)
                    .rotate(turns * 90f)
            ) { content() }
        }
    }
}

/** What Ada's call is about: the first question, or changing Deoxys's or Rotom's form. */
private enum class Topic { MENU, DEOXYS, ROTOM }

/** Deoxys's forms, with the names Ada offers them by. */
private val DEOXYS_FORMS = listOf(
    "normal" to R.string.deoxys_form_normal,
    "attack" to R.string.deoxys_form_attack,
    "defense" to R.string.deoxys_form_defense,
    "speed" to R.string.deoxys_form_speed
)

/**
 * The scientist who revives fossils: one at a time, ready in two hours, then it shows up on the
 * Glyph Matrix like a wild Pokémon. With no Glyph Toy running, she hands it over here.
 */
@Composable
fun ScientistCall(db: PokemonDatabase, preferencesManager: PreferencesManager, onClose: () -> Unit) {
    val context = LocalContext.current
    val inventory by db.inventoryDao().watchAllItems().collectAsStateWithLifecycle<List<InventoryItem>?>(null)
    val scope = rememberCoroutineScope()
    var revived by remember { mutableStateOf<CaughtPokemon?>(null) }
    val now = System.currentTimeMillis()
    val formChangers by produceState<Pair<List<CaughtPokemon>, List<CaughtPokemon>>?>(null) {
        value = withContext(Dispatchers.IO) {
            db.pokemonDao().getCaughtOfSpecies(Forms.DEOXYS) to db.pokemonDao().getCaughtOfSpecies(Forms.ROTOM)
        }
    }
    // Waits for the Deoxys and Rotom checks, so the call doesn't change under the player's finger
    val (found, rotoms) = formChangers ?: return
    val bag = inventory ?: return
    var topic by remember { mutableStateOf(Topic.MENU) }
    // Built once per topic: rebuilding on every Bag change sent the player back to the first question
    val pages = remember(topic) {
        val owned = bag.filter { it.quantity > 0 }.mapNotNull { Item.entries.getOrNull(it.itemId) }.toSet()
        val fossils = owned.filter { it.isFossil }

        // Every one of the species takes the chosen form
        fun formPage(ask: Int, species: Int, of: List<CaughtPokemon>, forms: List<Pair<String, String>>) = listOf(
            DialoguePage(
                context.getString(ask),
                choices = forms.map { (form, label) ->
                    DialogueChoice(label) {
                        CatchRecorder.scope.launch {
                            of.forEach { db.pokemonDao().updateForm(it.id, form) }
                            db.pokemonDao().insertForm(PokedexForm(species, form))
                        }
                    }
                } + DialogueChoice(context.getString(R.string.scientist_deoxys_skip)) {}
            ),
            DialoguePage(context.getString(R.string.scientist_deoxys_bye))
        )
        // With the Meteorite, she can also change Deoxys's form, like the meteorite in Emerald
        val canDeoxys = Item.METEORITE in owned && found.isNotEmpty()
        // Rotom moves into any appliance in the Bag, like the Rotom room in Platinum
        val appliances = Forms.ROTOM_APPLIANCES.filterKeys { it in owned }
        val canRotom = appliances.isNotEmpty() && rotoms.isNotEmpty()
        val fossilPages = when {
            Revival.isReady(preferencesManager, now) -> listOf(
                DialoguePage(
                    context.getString(R.string.scientist_ready),
                    choices = listOf(
                        DialogueChoice(context.getString(R.string.scientist_take_here)) {
                            val species = Revival.take(preferencesManager) ?: return@DialogueChoice
                            ReviveNotification.update(context)
                            // Recorded outside the call, so closing it right away can't lose the fossil
                            val recording = CatchRecorder.scope.async {
                                CatchRecorder.record(
                                    db,
                                    preferencesManager,
                                    PersistentSpawn(
                                        pokemonId = species,
                                        poolName = Mining.FOSSIL_POOL,
                                        isSpecial = false,
                                        isConditional = false,
                                        screenOffDurationMinutes = 0,
                                        isShiny = Revival.rollShiny(db, preferencesManager, species)
                                    ),
                                    canSpawn = spawnFilter(db, preferencesManager)
                                )
                            }
                            scope.launch { revived = recording.await() }
                        },
                        DialogueChoice(context.getString(R.string.scientist_wait_matrix)) {}
                    )
                ),
                DialoguePage(context.getString(R.string.scientist_bye))
            )
            Revival.isReviving(preferencesManager) -> {
                val minutes = ((preferencesManager.reviveReadyAt - now) / 60_000L).coerceAtLeast(1).toInt()
                fun use(item: Item, readyAt: (Long, Long) -> Long) {
                    val app = context.applicationContext
                    // Deducted outside the call's scope before updating the timer, so closing right away can't keep it
                    CatchRecorder.scope.launch {
                        labMutex.withLock {
                            if (!Revival.isReviving(preferencesManager)) return@withLock
                            if ((db.inventoryDao().getItem(item.ordinal)?.quantity ?: 0) < 1) return@withLock
                            db.inventoryDao().useItems(item.ordinal, 1)
                            preferencesManager.reviveReadyAt =
                                readyAt(preferencesManager.reviveReadyAt, System.currentTimeMillis())
                            ReviveNotification.update(app)
                        }
                    }
                }
                val items = listOfNotNull(
                    if (Item.MAX_REVIVE in owned) {
                        DialogueChoice(context.getString(R.string.scientist_use_max_revive)) {
                            use(Item.MAX_REVIVE, Revival::hurriedReadyAt)
                        }
                    } else {
                        null
                    },
                    if (Item.REVIVE in owned) {
                        DialogueChoice(context.getString(R.string.scientist_use_revive)) {
                            use(Item.REVIVE, Revival::revivedReadyAt)
                        }
                    } else {
                        null
                    }
                )
                val hurry = if (items.isEmpty()) {
                    emptyList()
                } else {
                    items + DialogueChoice(context.getString(R.string.scientist_keep_waiting)) {}
                }
                listOf(
                    DialoguePage(
                        context.resources.getQuantityString(R.plurals.scientist_reviving, minutes, minutes),
                        choices = hurry
                    ),
                    DialoguePage(context.getString(R.string.scientist_bye))
                )
            }
            fossils.isNotEmpty() -> listOf(
                DialoguePage(
                    context.getString(R.string.scientist_which),
                    choices = fossils.map { fossil ->
                        DialogueChoice(context.getString(fossil.nameRes())) {
                            val app = context.applicationContext
                            // Deducted outside the call's scope before starting, so closing right away can't duplicate it
                            CatchRecorder.scope.launch {
                                labMutex.withLock {
                                    if (Revival.isReviving(preferencesManager)) return@withLock
                                    if ((db.inventoryDao().getItem(fossil.ordinal)?.quantity ?: 0) < 1) return@withLock
                                    db.inventoryDao().useItems(fossil.ordinal, 1)
                                    Revival.start(preferencesManager, fossil)
                                    ReviveNotification.update(app)
                                }
                            }
                        }
                    }
                ),
                DialoguePage(context.getString(R.string.scientist_started)),
                DialoguePage(context.getString(R.string.scientist_bye))
            )
            else -> listOf(DialoguePage(context.getString(R.string.scientist_no_fossil)))
        }
        when {
            topic == Topic.DEOXYS -> formPage(
                R.string.scientist_deoxys_ask,
                Forms.DEOXYS,
                found,
                DEOXYS_FORMS.map { (form, label) -> form to context.getString(label) }
            )
            topic == Topic.ROTOM -> formPage(
                R.string.scientist_rotom_ask,
                Forms.ROTOM,
                rotoms,
                listOf("normal" to context.getString(R.string.deoxys_form_normal)) +
                    appliances.map { (item, form) -> form to context.getString(item.nameRes()) }
            )
            !canDeoxys && !canRotom -> fossilPages
            // "Fossils" just carries on to the next page; the others swap the call for their own pages
            else -> listOf(
                DialoguePage(
                    context.getString(R.string.scientist_menu),
                    choices = listOfNotNull(
                        DialogueChoice(context.getString(R.string.scientist_menu_fossils)) {},
                        DialogueChoice(context.getString(R.string.scientist_menu_deoxys)) {
                            topic = Topic.DEOXYS
                        }.takeIf { canDeoxys },
                        DialogueChoice(context.getString(R.string.scientist_menu_rotom)) {
                            topic = Topic.ROTOM
                        }.takeIf { canRotom }
                    )
                )
            ) + fossilPages
        }
    }
    CharacterDialog(
        sprite = Npc.SCIENTIST.sprite,
        name = stringResource(Npc.SCIENTIST.nameRes),
        pages = pages,
        onFinish = onClose,
        onDismiss = onClose
    )
    revived?.let { GiftBubble(it) { revived = null } }
}

/**
 * A Pokémon handed over in the app: its sprite (with ✨ if shiny) and a button to accept it. With a
 * [message] (a gift coming back) the box is bigger and says it above the button.
 */
@Composable
fun GiftBubble(pokemon: CaughtPokemon, message: String? = null, onDismiss: () -> Unit) {
    val name = Pokemon[pokemon.speciesId]?.displayName.orEmpty()
    // Same black box with a white outline as the call's own boxes
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .background(Color.Black, RoundedCornerShape(12.dp))
                .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                .padding(24.dp)
                .then(if (message == null) Modifier.width(IntrinsicSize.Max) else Modifier.fillMaxWidth()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Box(modifier = Modifier.size(if (message == null) 140.dp else 200.dp)) {
                AnimatedPokemonSprite(
                    speciesId = pokemon.speciesId,
                    shiny = pokemon.isShiny,
                    form = pokemon.form,
                    female = rememberFemaleSprite(pokemon),
                    modifier = Modifier.fillMaxSize()
                )
                if (pokemon.isShiny) {
                    Text(
                        "✨",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }
            message?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center)
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.scientist_accept, name))
            }
        }
    }
}
