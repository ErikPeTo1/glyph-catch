package dev.equalparts.glyph_catch.screens.professor

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppAlertDialog
import dev.equalparts.glyph_catch.AppScaffoldWithTopBar
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.ItemGlyphCircle
import dev.equalparts.glyph_catch.LocalColorSprites
import dev.equalparts.glyph_catch.LocalGlyphSprites
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Dig
import dev.equalparts.glyph_catch.data.InventoryItem
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.MineBiome
import dev.equalparts.glyph_catch.data.MineUpgrade
import dev.equalparts.glyph_catch.data.Mining
import dev.equalparts.glyph_catch.data.MiningConfig
import dev.equalparts.glyph_catch.data.MiningShapes
import dev.equalparts.glyph_catch.data.MiningTool
import dev.equalparts.glyph_catch.data.Npc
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
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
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
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val spheres = inventory.firstOrNull { it.itemId == Item.SPHERE.ordinal }?.quantity
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val detector = remember { preferencesManager.mineUpgradeLevel(MineUpgrade.DETECTOR) }
    val maxCracks = remember { MiningConfig.maxCracks(preferencesManager.sturdyWall) }
    var dig by remember { mutableStateOf(preferencesManager.miningDig) }
    var fragments by remember { mutableIntStateOf(preferencesManager.miningFragments) }
    var destinations by remember { mutableStateOf(preferencesManager.miningDestinations) }
    var tool by remember { mutableStateOf(MiningTool.PICK) }
    val context = LocalContext.current
    val color = LocalColorSprites.current
    var finished by remember { mutableStateOf<Dig?>(null) }
    val hadSpiritomb by produceState(false) {
        value = withContext(Dispatchers.IO) { db.pokemonDao().hasPokedexEntry(Pokemon.SPIRITOMB.id) }
    }

    val offered = remember {
        MiningConfig.DESTINATIONS + preferencesManager.mineUpgradeLevel(MineUpgrade.DESTINATIONS)
    }
    LaunchedEffect(dig, fragments) {
        if (dig == null && fragments > 0 && destinations.size < offered) {
            val rolled = MineBiome.rollDestinations(Season.current(preferencesManager), Random, offered, destinations)
            preferencesManager.miningDestinations = rolled
            destinations = rolled
        }
    }

    var rerolling by remember { mutableStateOf(false) }
    fun reroll() {
        if (rerolling) return
        rerolling = true
        // Outside the screen's scope, so leaving right away can't take the Spheres for nothing
        val job = CatchRecorder.scope.async { MineBiome.reroll(db, preferencesManager, offered) }
        scope.launch {
            job.await()?.let { destinations = it }
            rerolling = false
        }
    }

    fun finish(done: Dig) {
        if (preferencesManager.miningDig == null) return
        val items = Mining.collected(done)
        // Cleared before handing out the items, so a dig is never paid twice
        preferencesManager.miningDig = null
        preferencesManager.dailyStats.bump("mining_digs")
        preferencesManager.mineLog += items.map { "${done.biome}:$it" } + done.biome.name
        dig = null
        finished = done
        // Granted outside the screen's scope, so pressing Back right away can't lose the loot
        CatchRecorder.scope.launch { items.forEach { CatchRecorder.grant(db, it) } }
    }

    fun startExpedition(chosen: MineBiome) {
        if (fragments <= 0 || dig != null) return
        val owned = inventory.ownedItems()
        val fresh = Mining.newDig(
            Region.active(owned, preferencesManager.disabledRegions),
            hadSpiritomb = hadSpiritomb,
            season = Season.current(preferencesManager),
            biome = chosen
        )
        preferencesManager.miningDig = fresh
        preferencesManager.miningFragments = fragments - 1
        preferencesManager.miningDestinations = emptyList()
        fragments -= 1
        destinations = emptyList()
        dig = fresh
    }

    AppScaffoldWithTopBar(
        title = stringResource(R.string.mine_title),
        onBackClick = onBackClick,
        // From the first ones on, even once they're all spent
        actions = {
            spheres?.let { SpherePill(it, Modifier.padding(end = AppSizes.spacingLarge)) }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val activeDig = dig
            if (activeDig != null) {
                BiomeBackdrop(biome = activeDig.biome, color = color)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSizes.spacingLarge),
                verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    pluralStringResource(R.plurals.miner_subtitle, fragments, fragments),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeDig == null) {
                    if (fragments > 0) {
                        Text(
                            stringResource(R.string.mine_choose_destination),
                            style = MaterialTheme.typography.labelLarge
                        )
                        destinations.forEach { biome ->
                            ExpeditionCard(
                                biome = biome,
                                color = color,
                                onClick = { if (!rerolling) startExpedition(biome) }
                            )
                        }
                        // Like the count in the corner, from the first Spheres on
                        spheres?.let { count ->
                            OutlinedButton(
                                onClick = ::reroll,
                                enabled = !rerolling && count >= MiningConfig.REROLL_PRICE
                            ) {
                                Text(stringResource(R.string.mine_reroll))
                                ItemGlyphCircle(
                                    Item.SPHERE,
                                    stringResource(R.string.item_sphere_name),
                                    modifier = Modifier.padding(horizontal = AppSizes.spacingSmall),
                                    size = 28.dp
                                )
                                Text(MiningConfig.REROLL_PRICE.toString())
                            }
                        }
                    } else {
                        Text(
                            stringResource(R.string.mine_empty, MiningConfig.CATCHES_PER_FRAGMENT),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    return@Column
                }

                Text(
                    stringResource(activeDig.biome.titleRes()),
                    style = MaterialTheme.typography.labelLarge
                )
                CrackBar(activeDig.cracks, maxCracks)
                MineWall(activeDig, Mining.detected(activeDig, detector)) { x, y ->
                    view.performHapticFeedback(
                        if (tool == MiningTool.HAMMER) {
                            HapticFeedbackConstants.LONG_PRESS
                        } else {
                            HapticFeedbackConstants.CLOCK_TICK
                        }
                    )
                    val next = Mining.hit(activeDig, x, y, tool, maxCracks)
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
    }

    finished?.let { done ->
        val items = Mining.collected(done)
        val cleared = Mining.isCleared(done)
        AppAlertDialog(
            onDismissRequest = { finished = null },
            title = { Text(stringResource(if (cleared) R.string.mine_cleared else R.string.mine_collapsed)) },
            text = {
                val loot = if (items.isEmpty()) {
                    stringResource(R.string.mine_nothing)
                } else {
                    val lines = items.groupingBy { it }.eachCount().map { (item, count) ->
                        context.getString(item.nameRes()) + if (count > 1) " ×$count" else ""
                    }
                    (listOf(stringResource(R.string.mine_found)) + lines).joinToString("\n")
                }
                // A vein is one treasure, however many it gives
                val dug = done.items.count { Mining.isUncovered(done, it) }
                Text(
                    if (cleared) {
                        loot
                    } else {
                        loot + "\n\n" + stringResource(R.string.mine_treasures, dug, done.items.size)
                    }
                )
            },
            confirmButton = { TextButton(onClick = { finished = null }) { Text(stringResource(android.R.string.ok)) } }
        )
    }
}

private const val CRACK_DOTS = 25

/** How many cracks the wall can take, as a row of dots that light up like the Glyph Matrix. */
@Composable
private fun CrackBar(cracks: Int, maxCracks: Int) {
    val critical = maxCracks > 0 && cracks * 5 >= maxCracks * 4
    val lit = if (critical) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
 * The rock wall: pixel-art rock that gets harder-looking the more layers are left. Each biome keeps
 * its own silhouette in no-color mode too, desaturated to greyscale. [marks] are the cells the detector
 * points at.
 */
@Composable
private fun MineWall(dig: Dig, marks: List<Pair<Int, Int>>, onHit: (Int, Int) -> Unit) {
    val context = LocalContext.current
    val color = LocalColorSprites.current
    val tileFilter = if (color) null else MonochromeFilter
    // Ground first, then soft, medium and hard rock
    val tiles = wallTiles(dig.biome).map { ImageBitmap.imageResource(it) }
    val textures = remember(dig.biome) {
        tiles.map { tile -> RockTexture(IntArray(tile.width * tile.height).also { tile.readPixels(it) }, tile.width) }
    }
    // Each wall starts at a different point of the rock, the same one until it is finished
    val shift = remember(dig.items) {
        val random = Random(dig.items.fold(7) { sum, it -> sum * 31 + it.y * MiningConfig.WIDTH + it.x })
        random.nextInt(MineWallArt.WIDTH) to random.nextInt(MineWallArt.HEIGHT)
    }
    val ground = remember(textures, shift) {
        wallImage(
            IntArray(MineWallArt.WIDTH * MineWallArt.HEIGHT) {
                textures[0].at(it % MineWallArt.WIDTH + shift.first, it / MineWallArt.WIDTH + shift.second)
            }
        )
    }
    val rock = remember(textures, shift, dig.layers) {
        wallImage(MineWallArt.paint(dig.layers, textures.drop(1), shift))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(MiningConfig.WIDTH / MiningConfig.HEIGHT.toFloat())
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawWall(ground, tileFilter)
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
            drawWall(rock, tileFilter)
        }
        // On its own canvas, so the wall isn't drawn again with every twinkle
        if (marks.isNotEmpty()) Sparkles(marks)
    }
}

/** What the detector points at: little glints that come and go around each of the [cells]. */
@Composable
private fun Sparkles(cells: List<Pair<Int, Int>>) {
    val time by rememberInfiniteTransition(label = "detector").animateFloat(
        initialValue = 0f,
        targetValue = SPARKLE_ROUNDS.toFloat(),
        animationSpec = infiniteRepeatable(tween(SPARKLE_ROUNDS * SPARKLE_MILLIS, easing = LinearEasing)),
        label = "glints"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        // The size of the rock's own pixels
        val pixel = size.width / MineWallArt.WIDTH
        cells.forEach { (x, y) ->
            repeat(SPARKLES) { i ->
                val turn = time + i / SPARKLES.toFloat()
                val round = turn.toInt() % SPARKLE_ROUNDS
                val progress = turn - turn.toInt()
                // Each round somewhere else, always the same places for the same cell
                val spot = Random(((y * MiningConfig.WIDTH + x) * SPARKLES + i) * SPARKLE_ROUNDS + round)
                val left = x * MineWallArt.CELL + spot.nextInt(1, MineWallArt.CELL - 1)
                val top = y * MineWallArt.CELL + spot.nextInt(3, MineWallArt.CELL + 1) - (progress * 3).toInt()
                sparkle(left, top, (sin(progress * PI) * SPARKLE_REACH).roundToInt(), pixel)
            }
        }
    }
}

/** A four-pointed star of pixels, [reach] long each way, dark around so it shows on the palest rock too. */
private fun DrawScope.sparkle(x: Int, y: Int, reach: Int, pixel: Float) {
    fun box(color: Color, w: Int, h: Int) = drawRect(
        color,
        topLeft = Offset((x - w) * pixel, (y - h) * pixel),
        size = Size((2 * w + 1) * pixel, (2 * h + 1) * pixel)
    )
    val shade = Color.Black.copy(alpha = 0.55f)
    box(shade, reach + 1, 1)
    box(shade, 1, reach + 1)
    if (reach > 2) box(shade, 2, 2)
    box(SparkleGold, reach, 0)
    box(SparkleGold, 0, reach)
    if (reach > 2) box(SparkleGold, 1, 1)
    box(Color.White, reach / 2, 0)
    box(Color.White, 0, reach / 2)
}

private val SparkleGold = Color(0xFFFFD95A)
private const val SPARKLES = 3
private const val SPARKLE_REACH = 5
private const val SPARKLE_MILLIS = 1100

/** Rounds before the same places come again. */
private const val SPARKLE_ROUNDS = 8

/** Faint tiled biome atmosphere behind an active expedition, fading into OLED black. */
@Composable
private fun BiomeBackdrop(biome: MineBiome, color: Boolean) {
    val tile = ImageBitmap.imageResource(wallTiles(biome)[2])
    val filter = if (color) null else MonochromeFilter
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = (size.width / 8f).coerceAtLeast(32f)
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    drawTile(tile, x, y, cell, filter, alpha = if (color) 0.14f else 0.08f)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.55f),
                            Color.Black.copy(alpha = 0.88f)
                        )
                    )
                )
        )
    }
}

/** Expedition destination card textured with the biome's rock so you see where you're heading. */
@Composable
private fun ExpeditionCard(biome: MineBiome, color: Boolean, onClick: () -> Unit) {
    val rock = ImageBitmap.imageResource(wallTiles(biome).last())
    val filter = if (color) null else MonochromeFilter
    val shape = RoundedCornerShape(12.dp)
    val borderColor = if (biome.isRare) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cell = 48.dp.toPx()
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    drawTile(rock, x, y, cell, filter, alpha = 0.55f)
                }
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.86f),
                            Color.Black.copy(alpha = 0.68f),
                            Color.Black.copy(alpha = 0.45f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSizes.spacingLarge, vertical = AppSizes.spacingXXLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
            ) {
                Text(
                    stringResource(biome.titleRes()),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                if (biome.isRare) {
                    Text(
                        stringResource(R.string.mine_biome_rare_tag),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

internal fun MineBiome.titleRes(): Int = when (this) {
    MineBiome.CAVE -> R.string.mine_biome_cave
    MineBiome.MOSS -> R.string.mine_biome_moss
    MineBiome.CRYSTAL -> R.string.mine_biome_crystal
    MineBiome.VOLCANIC -> R.string.mine_biome_volcanic
    MineBiome.SUNKEN -> R.string.mine_biome_sunken
    MineBiome.METAL -> R.string.mine_biome_metal
    MineBiome.MAGNETIC -> R.string.mine_biome_magnetic
    MineBiome.CRYPT -> R.string.mine_biome_crypt
    MineBiome.DISTORTION -> R.string.mine_biome_distortion
}

/** The wall's tiles (ground, soft, medium, hard) for [biome]. */
private fun wallTiles(biome: MineBiome): List<Int> = when (biome) {
    MineBiome.CAVE -> listOf(
        R.drawable.mine_ground,
        R.drawable.mine_rock_soft,
        R.drawable.mine_rock_medium,
        R.drawable.mine_rock_hard
    )
    MineBiome.MOSS -> listOf(
        R.drawable.mine_moss_ground,
        R.drawable.mine_moss_rock_soft,
        R.drawable.mine_moss_rock_medium,
        R.drawable.mine_moss_rock_hard
    )
    MineBiome.CRYSTAL -> listOf(
        R.drawable.mine_crystal_ground,
        R.drawable.mine_crystal_rock_soft,
        R.drawable.mine_crystal_rock_medium,
        R.drawable.mine_crystal_rock_hard
    )
    MineBiome.VOLCANIC -> listOf(
        R.drawable.mine_volcanic_ground,
        R.drawable.mine_volcanic_rock_soft,
        R.drawable.mine_volcanic_rock_medium,
        R.drawable.mine_volcanic_rock_hard
    )
    MineBiome.SUNKEN -> listOf(
        R.drawable.mine_sunken_ground,
        R.drawable.mine_sunken_rock_soft,
        R.drawable.mine_sunken_rock_medium,
        R.drawable.mine_sunken_rock_hard
    )
    MineBiome.METAL -> listOf(
        R.drawable.mine_mono_ground,
        R.drawable.mine_mono_rock_soft,
        R.drawable.mine_mono_rock_medium,
        R.drawable.mine_mono_rock_hard
    )
    MineBiome.MAGNETIC -> listOf(
        R.drawable.mine_magnetic_ground,
        R.drawable.mine_magnetic_rock_soft,
        R.drawable.mine_magnetic_rock_medium,
        R.drawable.mine_magnetic_rock_hard
    )
    MineBiome.CRYPT -> listOf(
        R.drawable.mine_crypt_ground,
        R.drawable.mine_crypt_rock_soft,
        R.drawable.mine_crypt_rock_medium,
        R.drawable.mine_crypt_rock_hard
    )
    MineBiome.DISTORTION -> listOf(
        R.drawable.mine_distortion_ground,
        R.drawable.mine_distortion_rock_soft,
        R.drawable.mine_distortion_rock_medium,
        R.drawable.mine_distortion_rock_hard
    )
}

private fun wallImage(pixels: IntArray): ImageBitmap =
    Bitmap.createBitmap(pixels, MineWallArt.WIDTH, MineWallArt.HEIGHT, Bitmap.Config.ARGB_8888).asImageBitmap()

/** The whole wall, scaled up without smoothing. */
private fun DrawScope.drawWall(image: ImageBitmap, colorFilter: ColorFilter?) = drawImage(
    image,
    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    colorFilter = colorFilter,
    filterQuality = FilterQuality.None
)

/** One cell of pixel-art rock, scaled up without smoothing. */
private fun DrawScope.drawTile(
    image: ImageBitmap,
    x: Int,
    y: Int,
    cell: Float,
    colorFilter: ColorFilter? = null,
    alpha: Float = 1f
) {
    drawImage(
        image,
        srcOffset = IntOffset(x * MineWallArt.CELL % image.width, y * MineWallArt.CELL % image.height),
        srcSize = IntSize(MineWallArt.CELL, MineWallArt.CELL),
        dstOffset = IntOffset((x * cell).roundToInt(), (y * cell).roundToInt()),
        dstSize = IntSize(
            ((x + 1) * cell).roundToInt() - (x * cell).roundToInt(),
            ((y + 1) * cell).roundToInt() - (y * cell).roundToInt()
        ),
        alpha = alpha,
        colorFilter = colorFilter,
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

/** Explicit state machine for Ada's call so accelerators and follow-up fossils flow without cutting off. */
internal sealed interface AdaStep {
    data object PickFossil : AdaStep
    data object Started : AdaStep
    data class Reviving(val minutes: Int, val afterRevive: Boolean = false) : AdaStep
    data class Ready(val instant: Boolean = false) : AdaStep
    data object AskAnother : AdaStep
    data object NoFossil : AdaStep
    data class Bye(val messageRes: Int) : AdaStep
}

/** Pure transition rules for Ada's fossil lab dialogue, kept outside Compose so they are unit-tested. */
internal object AdaFlow {
    fun minutesLeft(readyAt: Long, now: Long): Int = ((readyAt - now + 59_999L) / 60_000L).coerceAtLeast(1).toInt()

    fun fossilEntry(isReady: Boolean, isReviving: Boolean, readyAt: Long, now: Long, hasFossils: Boolean): AdaStep =
        when {
            isReady -> AdaStep.Ready(instant = false)
            isReviving -> AdaStep.Reviving(minutesLeft(readyAt, now), afterRevive = false)
            hasFossils -> AdaStep.PickFossil
            else -> AdaStep.NoFossil
        }

    fun afterRevive(readyAt: Long, now: Long): AdaStep = if (readyAt <= now) {
        AdaStep.Ready(instant = true)
    } else {
        AdaStep.Reviving(minutesLeft(readyAt, now), afterRevive = true)
    }

    fun afterHandOver(hasMoreFossils: Boolean, byeRes: Int): AdaStep =
        if (hasMoreFossils) AdaStep.AskAnother else AdaStep.Bye(byeRes)
}

/**
 * The scientist who revives fossils: one at a time, ready in an hour, then it shows up on the
 * Glyph Matrix like a wild Pokémon. With a Max Revive or once ready, she can hand it over here.
 */
@Composable
fun ScientistCall(db: PokemonDatabase, preferencesManager: PreferencesManager, onClose: () -> Unit) {
    val context = LocalContext.current
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }
        .collectAsStateWithLifecycle<List<InventoryItem>?>(null)
    val scope = rememberCoroutineScope()
    var revived by remember { mutableStateOf<CaughtPokemon?>(null) }
    val initialBag = inventory ?: return

    fun List<InventoryItem>.toOwnedSet(): Set<Item> =
        filter { it.quantity > 0 }.mapNotNull { Item.entries.getOrNull(it.itemId) }.toSet()

    var owned by remember { mutableStateOf(initialBag.toOwnedSet()) }
    var busy by remember { mutableStateOf(false) }

    fun entryForFossils(items: Set<Item>): AdaStep {
        val now = System.currentTimeMillis()
        return AdaFlow.fossilEntry(
            isReady = Revival.isReady(preferencesManager, now),
            isReviving = Revival.isReviving(preferencesManager),
            readyAt = preferencesManager.reviveReadyAt,
            now = now,
            hasFossils = items.any { it.isFossil }
        )
    }

    // Only fossils: Rotom's and Deoxys's forms are picked on their own page (FormsSection)
    var step by remember { mutableStateOf(entryForFossils(owned)) }
    var stepVersion by remember { mutableIntStateOf(0) }

    fun go(next: AdaStep) {
        step = next
        stepVersion++
    }

    suspend fun recordRevived(species: Int): CaughtPokemon = CatchRecorder.record(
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

    fun startFossil(fossil: Item) {
        if (busy) return
        busy = true
        val app = context.applicationContext
        // Deducted outside the call's scope before starting, so closing right away can't duplicate it
        val job = CatchRecorder.scope.async {
            labMutex.withLock {
                if (Revival.isReviving(preferencesManager)) return@withLock null
                if ((db.inventoryDao().getItem(fossil.ordinal)?.quantity ?: 0) < 1) return@withLock null
                db.inventoryDao().useItems(fossil.ordinal, 1)
                Revival.start(preferencesManager, fossil)
                ReviveNotification.update(app)
                db.inventoryDao().getAllItems().toOwnedSet()
            }
        }
        scope.launch {
            val freshOwned = job.await()
            busy = false
            if (freshOwned != null) {
                owned = freshOwned
                go(AdaStep.Started)
            }
        }
    }

    fun useRevive() {
        if (busy) return
        busy = true
        val app = context.applicationContext
        val job = CatchRecorder.scope.async {
            labMutex.withLock {
                if (!Revival.isReviving(preferencesManager)) return@withLock null
                if ((db.inventoryDao().getItem(Item.REVIVE.ordinal)?.quantity ?: 0) < 1) return@withLock null
                db.inventoryDao().useItems(Item.REVIVE.ordinal, 1)
                val now = System.currentTimeMillis()
                val newReadyAt = Revival.revivedReadyAt(preferencesManager.reviveReadyAt, now)
                preferencesManager.reviveReadyAt = newReadyAt
                ReviveNotification.update(app)
                Triple(newReadyAt, now, db.inventoryDao().getAllItems().toOwnedSet())
            }
        }
        scope.launch {
            val result = job.await()
            busy = false
            if (result != null) {
                val (newReadyAt, now, freshOwned) = result
                owned = freshOwned
                go(AdaFlow.afterRevive(newReadyAt, now))
            }
        }
    }

    fun useMaxRevive() {
        if (busy) return
        busy = true
        val app = context.applicationContext
        // Finishes and hands over the fossil right away under the mutex, outside the call's scope
        val job = CatchRecorder.scope.async {
            labMutex.withLock {
                if (!Revival.isReviving(preferencesManager)) return@withLock null
                if ((db.inventoryDao().getItem(Item.MAX_REVIVE.ordinal)?.quantity ?: 0) < 1) return@withLock null
                db.inventoryDao().useItems(Item.MAX_REVIVE.ordinal, 1)
                val now = System.currentTimeMillis()
                preferencesManager.reviveReadyAt = Revival.hurriedReadyAt(preferencesManager.reviveReadyAt, now)
                val species = Revival.take(preferencesManager, now) ?: return@withLock null
                ReviveNotification.update(app)
                recordRevived(species) to db.inventoryDao().getAllItems().toOwnedSet()
            }
        }
        scope.launch {
            val result = job.await()
            busy = false
            if (result != null) {
                val (caught, freshOwned) = result
                owned = freshOwned
                revived = caught
            }
        }
    }

    fun takeHere() {
        if (busy) return
        busy = true
        val app = context.applicationContext
        val job = CatchRecorder.scope.async {
            labMutex.withLock {
                val species = Revival.take(preferencesManager) ?: return@withLock null
                ReviveNotification.update(app)
                recordRevived(species) to db.inventoryDao().getAllItems().toOwnedSet()
            }
        }
        scope.launch {
            val result = job.await()
            busy = false
            if (result != null) {
                val (caught, freshOwned) = result
                owned = freshOwned
                revived = caught
            }
        }
    }

    fun acceleratorChoices(items: Set<Item>): List<DialogueChoice> {
        val actions = listOfNotNull(
            if (Item.MAX_REVIVE in items) {
                DialogueChoice(context.getString(R.string.scientist_use_max_revive), advances = false) {
                    useMaxRevive()
                }
            } else {
                null
            },
            if (Item.REVIVE in items) {
                DialogueChoice(context.getString(R.string.scientist_use_revive), advances = false) {
                    useRevive()
                }
            } else {
                null
            }
        )
        return if (actions.isEmpty()) {
            emptyList()
        } else {
            actions + DialogueChoice(context.getString(R.string.scientist_keep_waiting), advances = false) {
                go(AdaStep.Bye(R.string.scientist_bye_waiting))
            }
        }
    }

    val pages = remember(step, stepVersion, owned) {
        val fossils = owned.filter { it.isFossil }
        when (val current = step) {
            AdaStep.PickFossil -> listOf(
                DialoguePage(
                    context.getString(R.string.scientist_which),
                    choices = fossils.map { fossil ->
                        DialogueChoice(context.getString(fossil.nameRes()), advances = false) {
                            startFossil(fossil)
                        }
                    } + DialogueChoice(context.getString(R.string.scientist_not_now), advances = false) {
                        onClose()
                    }
                )
            )
            AdaStep.Started -> listOf(
                DialoguePage(
                    context.getString(R.string.scientist_started),
                    choices = acceleratorChoices(owned)
                )
            )
            is AdaStep.Reviving -> listOf(
                DialoguePage(
                    context.resources.getQuantityString(
                        if (current.afterRevive) R.plurals.scientist_revive_used else R.plurals.scientist_reviving,
                        current.minutes,
                        current.minutes
                    ),
                    choices = acceleratorChoices(owned)
                )
            )
            is AdaStep.Ready -> listOf(
                DialoguePage(
                    context.getString(
                        if (current.instant) R.string.scientist_revive_instant else R.string.scientist_ready
                    ),
                    choices = listOf(
                        DialogueChoice(context.getString(R.string.scientist_take_here), advances = false) {
                            takeHere()
                        },
                        DialogueChoice(context.getString(R.string.scientist_wait_matrix), advances = false) {
                            go(AdaStep.Bye(R.string.scientist_bye_matrix))
                        }
                    )
                )
            )
            AdaStep.AskAnother -> listOf(
                DialoguePage(
                    context.getString(R.string.scientist_another_fossil),
                    choices = listOf(
                        DialogueChoice(context.getString(R.string.scientist_another_yes), advances = false) {
                            go(AdaStep.PickFossil)
                        },
                        DialogueChoice(context.getString(R.string.scientist_not_now), advances = false) {
                            go(AdaStep.Bye(R.string.scientist_bye))
                        }
                    )
                )
            )
            AdaStep.NoFossil -> listOf(DialoguePage(context.getString(R.string.scientist_no_fossil)))
            is AdaStep.Bye -> listOf(DialoguePage(context.getString(current.messageRes)))
        }
    }

    CharacterDialog(
        sprite = Npc.SCIENTIST.sprite,
        name = stringResource(Npc.SCIENTIST.nameRes),
        pages = pages,
        onFinish = onClose,
        onDismiss = onClose
    )
    revived?.let { pokemon ->
        GiftBubble(pokemon) {
            revived = null
            go(AdaFlow.afterHandOver(owned.any { it.isFossil }, R.string.scientist_bye))
        }
    }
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
