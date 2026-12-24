package dev.equalparts.glyph_catch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.data.usesFemaleSprite
import dev.equalparts.glyph_catch.gameplay.LevelCalculator
import dev.equalparts.glyph_catch.util.CardPosture
import dev.equalparts.glyph_catch.util.ItemSpriteUtils
import dev.equalparts.glyph_catch.util.PokemonSpriteUtils

@Composable
fun AppScreenHeader(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier) {
        Spacer(modifier = Modifier.Companion.height(AppSizes.spacingMedium))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontFamily = ndotFontFamily,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Normal
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            trailing?.invoke()
        }

        Spacer(modifier = Modifier.Companion.height(AppSizes.spacingMedium))
    }
}

@Composable
fun AppEmptyState(modifier: Modifier = Modifier, primaryText: String, secondaryText: String? = null) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            Text(
                text = primaryText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            secondaryText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    colors: CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    content: @Composable () -> Unit
) {
    if (onClick != null) {
        Card(
            modifier = modifier,
            onClick = onClick,
            shape = RoundedCornerShape(AppSizes.cardCornerRadius),
            colors = colors
        ) {
            content()
        }
    } else {
        Card(
            modifier = modifier,
            shape = RoundedCornerShape(AppSizes.cardCornerRadius),
            colors = colors
        ) {
            content()
        }
    }
}

/** Every dialog in the app: the gray of the chips, or white, instead of Material's own tint. */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        // What is this same gray elsewhere goes a step lighter, or it would disappear in here
        colorScheme = if (dark) {
            colors.copy(
                surfaceVariant = CatchColors.DialogGray,
                primaryContainer = CatchColors.DialogGray,
                secondaryContainer = CatchColors.DialogGray,
                outline = CatchColors.LightGray.copy(alpha = 0.35f)
            )
        } else {
            colors
        }
    ) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            title = title,
            text = text,
            containerColor = if (dark) CatchColors.MediumGray else CatchColors.White
        )
    }
}

@Composable
private fun spriteCircleStyle(isGlyphMode: Boolean, caught: Boolean = true): Pair<Color, Color?> {
    val dark = isSystemInDarkTheme()
    if (!caught) {
        return if (dark) {
            MaterialTheme.colorScheme.surfaceVariant to null
        } else {
            LIGHT_UNCAUGHT_BG to
                LIGHT_UNCAUGHT_BORDER
        }
    }
    return if (dark || isGlyphMode) CatchColors.Black to null else LIGHT_SPRITE_BG to LIGHT_SPRITE_BORDER
}

private val LIGHT_SPRITE_BG = Color(0xFFF0F0F0)
private val LIGHT_SPRITE_BORDER = Color(0xFFE0E0E0)
private val LIGHT_UNCAUGHT_BG = Color(0xFFE4E4E4)
private val LIGHT_UNCAUGHT_BORDER = Color(0xFFD6D6D6)

@Composable
fun PokedexSpriteCircle(
    modifier: Modifier = Modifier,
    pokemonId: Int,
    pokemonName: String,
    caught: Boolean,
    size: Dp? = AppSizes.pokemonImageSize,
    shinyCaught: Boolean = false,
    showShiny: Boolean = false
) {
    PokemonSpriteCircle(
        modifier = modifier,
        pokemonId = pokemonId,
        pokemonName = pokemonName,
        showSprite = caught,
        size = size,
        shiny = showShiny && shinyCaught,
        showShinyBadge = shinyCaught
    )
}

@Composable
fun ItemGlyphCircle(
    item: Item,
    contentDescription: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    size: Dp? = AppSizes.pokemonImageSize
) {
    val context = LocalContext.current
    val resourceId = remember(item, context) {
        ItemSpriteUtils.getMatrixResourceId(context, item)
    }
    val colorResourceId = remember(item, context) {
        ItemSpriteUtils.getColorResourceId(context, item)
    }
    val color = LocalColorSprites.current
    val usesColorOrGray = (color || !LocalGlyphSprites.current) && colorResourceId != 0
    val (adaptiveBg, borderColor) = spriteCircleStyle(isGlyphMode = !usesColorOrGray)
    val circleBg = backgroundColor ?: adaptiveBg

    Box(
        modifier = modifier
            .then(if (size != null) Modifier.size(size) else Modifier)
            .clip(CircleShape)
            .background(circleBg)
            .then(
                if (backgroundColor == null && borderColor != null) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (usesColorOrGray) {
            Image(
                bitmap = ImageBitmap.imageResource(colorResourceId),
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSizes.spacingSmall),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                colorFilter = if (color) null else GrayFilter
            )
        } else if (resourceId != 0) {
            Image(
                painter = painterResource(resourceId),
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSizes.spacingTiny),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(
                text = contentDescription.take(1).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** The little icon in a Pokémon's corner for the item it holds, like the PC in the games. */
@Composable
fun HeldItemBadge(item: Item, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val resourceId = remember(item, context) { ItemSpriteUtils.getColorResourceId(context, item) }
    if (resourceId == 0) return
    Image(
        bitmap = ImageBitmap.imageResource(resourceId),
        contentDescription = stringResource(R.string.held_item_description, stringResource(item.nameRes())),
        modifier = modifier.size(20.dp),
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
        colorFilter = if (LocalColorSprites.current) null else GrayFilter
    )
}

/** Whether this Pokémon is shown with its species' female look, like Pikachu's heart-shaped tail. */
@Composable
fun rememberFemaleSprite(pokemon: CaughtPokemon): Boolean {
    val context = LocalContext.current
    return remember(pokemon.id, pokemon.speciesId) { pokemon.usesFemaleSprite(context) }
}

/**
 * Whether the app shows Pokémon in color instead of the Glyph Matrix style.
 */
val LocalColorSprites = compositionLocalOf { false }

/** Without color, whether sprites are the Glyph Matrix dots (true) or plain black and white. */
val LocalGlyphSprites = compositionLocalOf { true }

/** A shiny's name is written in this gold instead of a ✨. */
val ShinyGold = Color(0xFFE0B030)

/** Hidden setting: show scenic habitat backdrops behind iconic Pokémon cards. */
val LocalScenicCards = compositionLocalOf { true }

private val GrayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private val MutedBackdropFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.76f) })

/** The scenic backdrop for [pokemonId] once [unlocked] (level 100), or 0 if locked / disabled / Glyph mode / no art. */
@Composable
fun rememberScenicBackdrop(pokemonId: Int, unlocked: Boolean): Int {
    if (!unlocked || !LocalScenicCards.current) return 0
    if (!LocalColorSprites.current && LocalGlyphSprites.current) return 0
    val context = LocalContext.current
    return remember(pokemonId, context) { PokemonSpriteUtils.getCardBackdropResourceId(context, pokemonId) }
}

/**
 * Full-bleed scenic pixel-art habitat kept slightly calmer in contrast so the real Gen 5 sprite
 * in front pops cleanly, with a bottom scrim for crisp white labels.
 */
@Composable
fun ScenicCardBackdrop(@androidx.annotation.DrawableRes backdropRes: Int, modifier: Modifier = Modifier) {
    val colorSprites = LocalColorSprites.current
    Box(modifier = modifier) {
        Image(
            bitmap = ImageBitmap.imageResource(backdropRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            colorFilter = if (colorSprites) MutedBackdropFilter else GrayFilter,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.14f),
                        0.56f to Color.Black.copy(alpha = 0.16f),
                        0.82f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.8f)
                    )
                )
        )
    }
}

/**
 * Crisp foreground Gen 5 sprite lifted cleanly off a [ScenicCardBackdrop], anchored by [posture]:
 * grounded Pokémon stand on a soft elliptical contact shadow; flying/floating/swimming ones float
 * over a subtle radial halo.
 */
@Composable
fun ScenicForegroundSprite(
    pokemonId: Int,
    pokemonName: String,
    modifier: Modifier = Modifier,
    posture: CardPosture = CardPosture.FLOAT,
    shiny: Boolean = false,
    form: String? = null,
    female: Boolean = false
) {
    val context = LocalContext.current
    val colorSprites = LocalColorSprites.current
    val colorResourceId = remember(pokemonId, shiny, form, female, context) {
        PokemonSpriteUtils.getColorResourceId(context, pokemonId, shiny, form, female)
    }
    val spriteAlignment = when (posture) {
        CardPosture.GROUND -> Alignment.BottomCenter
        CardPosture.SKY -> BiasAlignment(0f, -0.2f)
        CardPosture.FLOAT, CardPosture.WATER -> Alignment.Center
    }
    val haloModifier = if (posture == CardPosture.GROUND) {
        modifier
    } else {
        modifier.background(
            Brush.radialGradient(
                0f to Color.Black.copy(alpha = 0.42f),
                0.68f to Color.Black.copy(alpha = 0.14f),
                1f to Color.Transparent
            )
        )
    }
    Box(modifier = haloModifier, contentAlignment = spriteAlignment) {
        if (posture == CardPosture.GROUND) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val shadowW = size.width * 0.68f
                val shadowH = size.height * 0.16f
                drawOval(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = Offset((size.width - shadowW) / 2f, size.height - shadowH * 0.9f),
                    size = Size(shadowW, shadowH)
                )
            }
        }
        if (colorResourceId != 0) {
            Image(
                bitmap = ImageBitmap.imageResource(colorResourceId),
                contentDescription = pokemonName,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                colorFilter = if (colorSprites) null else GrayFilter
            )
        }
    }
}

@Composable
fun PokemonSpriteCircle(
    modifier: Modifier = Modifier,
    pokemonId: Int,
    pokemonName: String,
    backgroundColor: Color? = null,
    showSprite: Boolean = true,
    contentPadding: Dp = AppSizes.spacingTiny,
    size: Dp? = AppSizes.pokemonImageSize,
    shiny: Boolean = false,
    form: String? = null,
    showShinyBadge: Boolean = shiny,
    female: Boolean = false
) {
    Box(modifier = modifier.then(if (size != null) Modifier.size(size) else Modifier)) {
        PokemonSpriteCircleContent(
            pokemonId,
            pokemonName,
            backgroundColor,
            showSprite,
            contentPadding,
            shiny,
            form,
            female
        )
        if (showShinyBadge && showSprite) {
            Text(
                text = "✨",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun PokemonSpriteCircleContent(
    pokemonId: Int,
    pokemonName: String,
    backgroundColor: Color?,
    showSprite: Boolean,
    contentPadding: Dp,
    shiny: Boolean,
    form: String?,
    female: Boolean
) {
    val context = LocalContext.current
    val colorSprites = LocalColorSprites.current
    val glyphSprites = LocalGlyphSprites.current
    val colorResourceId = remember(pokemonId, shiny, form, female, context) {
        PokemonSpriteUtils.getColorResourceId(context, pokemonId, shiny, form, female)
    }
    val resourceId = remember(pokemonId, form, context) {
        PokemonSpriteUtils.getMatrixResourceId(context, pokemonId, form)
    }
    val usesColorOrGray = showSprite && (colorSprites || !glyphSprites) && colorResourceId != 0
    val usesGlyph = showSprite && !usesColorOrGray && resourceId != 0
    val (adaptiveBg, borderColor) = spriteCircleStyle(isGlyphMode = usesGlyph, caught = showSprite)
    val circleBg = backgroundColor ?: adaptiveBg

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(circleBg)
            .then(
                if (backgroundColor == null && borderColor != null) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (usesColorOrGray) {
            Image(
                bitmap = ImageBitmap.imageResource(colorResourceId),
                contentDescription = pokemonName,
                modifier = Modifier
                    // Inscribed square (~0.71) plus sprite margin keeps wings/tails inside CircleShape at any size
                    .fillMaxSize(0.78f),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                colorFilter = if (colorSprites) null else GrayFilter
            )
        } else if (usesGlyph) {
            Image(
                painter = painterResource(resourceId),
                contentDescription = pokemonName,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentScale = ContentScale.Fit,
                // Shinies use the negative image, just like on the Glyph Matrix
                colorFilter = if (shiny) InvertColorFilter else null
            )
        }
    }
}

private val InvertColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
fun PokemonTypeChips(types: List<String>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingTiny)
    ) {
        types.forEach { type ->
            PokemonTypeChip(type = type)
        }
    }
}

@Composable
fun PokemonTypeChip(modifier: Modifier = Modifier, type: String) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppSizes.chipCornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = AppSizes.spacingSmall, vertical = AppSizes.spacingMicro)
    ) {
        Text(
            text = type,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PokemonLevelChip(level: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppSizes.chipCornerRadius))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = AppSizes.spacingSmall, vertical = AppSizes.spacingMicro)
    ) {
        Text(
            text = stringResource(R.string.components_level_chip, level),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PokemonExpChip(level: Int, exp: Int, modifier: Modifier = Modifier) {
    val target = if (level >= LevelCalculator.MAX_LEVEL) null else LevelCalculator.expNeeded(level)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppSizes.chipCornerRadius))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = AppSizes.spacingSmall, vertical = AppSizes.spacingMicro)
    ) {
        Text(
            text = if (target != null) {
                stringResource(R.string.components_exp_chip, exp, target)
            } else {
                stringResource(R.string.components_exp_chip_max)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AppBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppSizes.chipCornerRadius))
            .background(containerColor)
            .padding(horizontal = AppSizes.spacingSmall, vertical = AppSizes.spacingMicro)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffoldWithTopBar(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (paddingValues: androidx.compose.foundation.layout.PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = ndotFontFamily
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                },
                actions = actions,
                windowInsets = WindowInsets(
                    left = AppSizes.none,
                    top = AppSizes.none,
                    right = AppSizes.none,
                    bottom = AppSizes.none
                )
            )
        },
        // The main screen already leaves room for the system bars and the bottom bar
        contentWindowInsets = WindowInsets(
            left = AppSizes.none,
            top = AppSizes.none,
            right = AppSizes.none,
            bottom = AppSizes.none
        ),
        content = content
    )
}
