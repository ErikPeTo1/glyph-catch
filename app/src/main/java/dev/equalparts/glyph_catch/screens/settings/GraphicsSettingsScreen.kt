package dev.equalparts.glyph_catch.screens.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.AppAlertDialog
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.SpawnPace
import dev.equalparts.glyph_catch.gameplay.PokemonGlyphToyService
import dev.equalparts.glyph_catch.gameplay.ReviveNotification
import dev.equalparts.glyph_catch.gameplay.WaitingNotification
import dev.equalparts.glyph_catch.screens.WidgetPicker
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.widget.Achievement
import dev.equalparts.glyph_catch.widget.AchievementState
import dev.equalparts.glyph_catch.widget.Achievements
import dev.equalparts.glyph_catch.widget.BoxWallpaper
import dev.equalparts.glyph_catch.widget.WidgetBackground
import kotlin.math.roundToInt

/**
 * The rules of the game: trainer profile, sleep and weather, spawn pace, alerts and mine.
 */
@Composable
fun GameSettingsScreen(modifier: Modifier, onOpen: (SettingsDestination) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        TrainerNameCard(prefs)

        SettingsSectionCard(
            icon = R.drawable.ic_settings_wb_sunny,
            title = stringResource(R.string.settings_weather_title),
            description = weatherSummary(prefs),
            onClick = { onOpen(SettingsDestination.Weather) }
        )

        SleepSettingsCard(prefs)

        // The hidden setting keeps its own pace and queue, so these are greyed out while it's on
        val ownPace = !prefs.playWhileInUse
        SpawnPaceCard(prefs, enabled = ownPace)
        MaxWaitingCard(prefs, enabled = ownPace)
        AutoReleaseCard(prefs)

        var notify by remember { mutableStateOf(prefs.waitingNotification && WaitingNotification.canPost(context)) }
        val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            prefs.waitingNotification = granted
            notify = granted
        }
        VisualToggleCard(
            title = stringResource(R.string.settings_waiting_notification_title),
            subtitle = stringResource(R.string.settings_waiting_notification_subtitle),
            checked = notify,
            onCheckedChange = { enabled ->
                if (enabled && !WaitingNotification.canPost(context)) {
                    askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    prefs.waitingNotification = enabled
                    notify = enabled
                }
            }
        )

        var tapCry by remember { mutableStateOf(prefs.tapCry) }
        VisualToggleCard(
            title = stringResource(R.string.settings_tap_cry_title),
            subtitle = stringResource(R.string.settings_tap_cry_subtitle),
            checked = tapCry,
            onCheckedChange = { on ->
                prefs.tapCry = on
                tapCry = on
            }
        )

        var sturdyWall by remember { mutableStateOf(prefs.sturdyWall) }
        VisualToggleCard(
            title = stringResource(R.string.settings_sturdy_wall_title),
            subtitle = stringResource(R.string.settings_sturdy_wall_subtitle),
            checked = sturdyWall,
            onCheckedChange = { on ->
                prefs.sturdyWall = on
                sturdyWall = on
            }
        )
    }
}

/**
 * What the Glyph Matrix shows, how bright, and the legendary compass styles.
 */
@Composable
fun MatrixSettingsScreen(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    val lowerBrightness by produceState(initialValue = prefs.glyphToyLowerBrightness, key1 = prefs) {
        prefs.watchGlyphToyLowerBrightness().collect { value = it }
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        IdleDisplayCard(prefs)

        VisualToggleCard(
            title = stringResource(R.string.settings_graphics_brightness_title),
            subtitle = stringResource(R.string.settings_graphics_brightness_subtitle),
            checked = lowerBrightness,
            onCheckedChange = { enabled -> prefs.glyphToyLowerBrightness = enabled }
        )

        if (!GlyphDevice.isPhone4aPro) CompassCard(prefs)
        if (GlyphDevice.pokeBallMode(prefs)) ThrowCard(prefs)

        MatrixProgressCard(prefs)

        Text(
            text = stringResource(R.string.settings_graphics_note_cycle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

/** Throwing to catch, off until the player has read how not to break anything. */
@Composable
private fun ThrowCard(prefs: PreferencesManager) {
    var on by remember { mutableStateOf(prefs.throwToCatch) }
    var asking by remember { mutableStateOf(false) }
    fun set(value: Boolean) {
        on = value
        prefs.throwToCatch = value
        // Right now, not when the toy next redraws up to a minute later
        PokemonGlyphToyService.refreshIdleDisplay()
    }
    VisualToggleCard(
        title = stringResource(R.string.settings_throw_title),
        subtitle = stringResource(R.string.settings_throw_subtitle),
        checked = on,
        onCheckedChange = { if (it) asking = true else set(false) }
    )
    if (asking) {
        AppAlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.settings_throw_warning_title)) },
            text = { Text(stringResource(R.string.settings_throw_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    set(true)
                    asking = false
                }) { Text(stringResource(R.string.settings_throw_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.item_usage_cancel_button)) }
            }
        )
    }
}

/**
 * How Pokémon look in the app and on the home screen.
 */
@Composable
fun AppearanceSettingsScreen(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    val colorSprites by produceState(initialValue = prefs.colorSprites, key1 = prefs) {
        prefs.watchColorSprites().collect { value = it }
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        SpriteStyleCard(prefs, colorSprites)

        // On the Phone (4a) Pro the card is always there
        if (!GlyphDevice.pokeBallMode(prefs)) {
            var encounterCard by remember { mutableStateOf(prefs.encounterCard) }
            VisualToggleCard(
                title = stringResource(R.string.hidden_encounter_card_title),
                subtitle = stringResource(R.string.hidden_encounter_card_subtitle),
                checked = encounterCard,
                onCheckedChange = {
                    encounterCard = it
                    prefs.encounterCard = it
                }
            )
        }
    }
}

/** Adds the widgets to the home screen and picks their backgrounds. */
@Composable
fun WidgetSettingsScreen(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        AppCard(modifier = Modifier.fillMaxWidth()) {
            WidgetPicker(modifier = Modifier.padding(AppSizes.spacingLarge))
        }

        WidgetBackgroundCard(prefs)

        Text(
            text = stringResource(R.string.widget_howto),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * How often Pokémon appear: from the usual pace to one every couple of hours.
 */
@Composable
private fun SpawnPaceCard(prefs: PreferencesManager, enabled: Boolean) {
    var pace by remember { mutableStateOf(prefs.spawnPace) }
    SettingsSliderCard(
        title = stringResource(R.string.settings_pace_title),
        subtitle = stringResource(R.string.settings_pace_subtitle),
        value = stringResource(
            R.string.settings_pace_value,
            stringResource(pace.label),
            shortDuration(pace.averageMinutes)
        ),
        position = pace.ordinal,
        positions = SpawnPace.entries.size,
        enabled = enabled,
        onChange = {
            pace = SpawnPace.entries[it]
            prefs.spawnPace = pace
        }
    )
}

/**
 * How many Pokémon can wait on the Glyph Matrix at once.
 */
@Composable
private fun MaxWaitingCard(prefs: PreferencesManager, enabled: Boolean) {
    var max by remember { mutableIntStateOf(prefs.maxWaiting) }
    SettingsSliderCard(
        title = stringResource(R.string.settings_max_waiting_title),
        subtitle = stringResource(R.string.settings_max_waiting_subtitle),
        value = max.toString(),
        position = max - 1,
        positions = PreferencesManager.MAX_WAITING,
        enabled = enabled,
        onChange = {
            max = it + 1
            prefs.maxWaiting = max
        }
    )
}

/** Lets a new copy go at once when there are already this many; never shinies, legendaries or events. */
@Composable
private fun AutoReleaseCard(prefs: PreferencesManager) {
    var keep by remember { mutableIntStateOf(prefs.autoReleaseAbove) }
    SettingsSliderCard(
        title = stringResource(R.string.settings_auto_release_title),
        subtitle = stringResource(R.string.settings_auto_release_subtitle),
        value = if (keep == 0) stringResource(R.string.settings_auto_release_off) else keep.toString(),
        position = keep,
        positions = PreferencesManager.MAX_AUTO_RELEASE + 1,
        enabled = true,
        onChange = {
            keep = it
            prefs.autoReleaseAbove = keep
        }
    )
}

@Composable
private fun SettingsSliderCard(
    title: String,
    subtitle: String,
    value: String,
    position: Int,
    positions: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit
) {
    AppCard(modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else DISABLED_ALPHA)) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
            Text(text = value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Slider(
                value = position.toFloat(),
                onValueChange = { onChange(it.roundToInt().coerceIn(0, positions - 1)) },
                enabled = enabled,
                valueRange = 0f..(positions - 1).toFloat(),
                steps = (positions - 2).coerceAtLeast(0)
            )
        }
    }
}

private const val DISABLED_ALPHA = 0.45f

private fun shortDuration(minutes: Int): String = if (minutes < 60) "${minutes}m" else "${minutes / 60}h"

/**
 * What the Glyph Matrix shows while no wild Pokémon is waiting.
 */
@Composable
private fun IdleDisplayCard(prefs: PreferencesManager) {
    var selected by remember { mutableStateOf(prefs.glyphIdleDisplay) }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Text(
                text = stringResource(R.string.glyph_idle_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
            Text(
                text = stringResource(R.string.glyph_idle_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                // The companion doesn't fit the Phone (4a) Pro's small matrix
                val options = if (GlyphDevice.isPhone4aPro) {
                    IDLE_OPTIONS.filter { it.first != PreferencesManager.IDLE_COMPANION }
                } else {
                    IDLE_OPTIONS
                }
                options.forEach { (value, label) ->
                    FilterChip(
                        selected = selected == value,
                        onClick = {
                            selected = value
                            prefs.glyphIdleDisplay = value
                            // Picked here on purpose: no going back to an older choice
                            prefs.idleBeforeCompanion = null
                        },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
            if (selected == PreferencesManager.IDLE_COMPANION) {
                Spacer(modifier = Modifier.height(AppSizes.spacingSmall))
                Text(
                    text = stringResource(R.string.glyph_idle_companion_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * How a reviving fossil shows on the Glyph Matrix: Glyph Catch's ring around the clock, or the
 * progress bar Nothing OS draws for the notification. Both at once would clash.
 */
@Composable
private fun MatrixProgressCard(prefs: PreferencesManager) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(prefs.matrixProgress) }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Text(
                text = stringResource(R.string.settings_matrix_progress_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
            Text(
                text = stringResource(R.string.settings_matrix_progress_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                PROGRESS_OPTIONS.forEach { (value, label) ->
                    FilterChip(
                        selected = selected == value,
                        onClick = {
                            selected = value
                            prefs.matrixProgress = value
                            ReviveNotification.update(context, restart = true)
                        },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    }
}

/** Color, black and white (no saturation) or Glyph (the Glyph Matrix dots). */
@Composable
private fun SpriteStyleCard(prefs: PreferencesManager, colorSprites: Boolean) {
    var glyph by remember { mutableStateOf(prefs.glyphSprites) }
    val selected = when {
        colorSprites -> 0
        glyph -> 2
        else -> 1
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Text(
                text = stringResource(R.string.settings_sprite_style_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
            Text(
                text = stringResource(R.string.settings_sprite_style_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                listOf(R.string.color_choice_color, R.string.settings_sprite_gray, R.string.settings_sprite_glyph)
                    .forEachIndexed { index, label ->
                        FilterChip(
                            selected = selected == index,
                            onClick = {
                                // Set before the color switch, which is what refreshes the widgets
                                if (index > 0) {
                                    prefs.glyphSprites = index == 2
                                    glyph = index == 2
                                }
                                prefs.colorSprites = index == 0
                            },
                            label = { Text(stringResource(label)) }
                        )
                    }
            }
        }
    }
}

/** Editable trainer name used in professor dialogs. */
@Composable
private fun TrainerNameCard(prefs: PreferencesManager) {
    var saved by remember { mutableStateOf(prefs.playerName.orEmpty()) }
    var draft by remember { mutableStateOf(saved) }
    val clean = draft.trim()
    val dirty = clean.isNotEmpty() && clean != saved
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Text(
                text = stringResource(R.string.settings_trainer_name_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
            Text(
                text = stringResource(R.string.settings_trainer_name_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= TRAINER_NAME_MAX_LENGTH) draft = it },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        prefs.playerName = clean
                        saved = clean
                        draft = clean
                    },
                    enabled = dirty
                ) { Text(stringResource(R.string.settings_trainer_name_save)) }
            }
        }
    }
}

private const val TRAINER_NAME_MAX_LENGTH = 12

/** Legendaries hide around you: toggle, 4 matrix styles, and a live preview button. */
@Composable
private fun CompassCard(prefs: PreferencesManager) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(prefs.legendaryCompass) }
    var style by remember { mutableStateOf(prefs.compassStyle) }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = AppSizes.spacingMedium)) {
                    Text(
                        text = stringResource(R.string.settings_compass_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
                    Text(
                        text = stringResource(R.string.settings_compass_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = on,
                    onCheckedChange = {
                        prefs.legendaryCompass = it
                        on = it
                    }
                )
            }
            if (on) {
                Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
                    verticalArrangement = Arrangement.spacedBy(AppSizes.spacingTiny)
                ) {
                    COMPASS_OPTIONS.forEach { (value, label) ->
                        FilterChip(
                            selected = style == value,
                            onClick = {
                                style = value
                                prefs.compassStyle = value
                            },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(AppSizes.spacingSmall))
                OutlinedButton(
                    onClick = {
                        if (!PokemonGlyphToyService.previewCompass()) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.settings_compass_no_toy),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_compass_try)) }
            }
        }
    }
}

private val COMPASS_OPTIONS = listOf(
    PreferencesManager.COMPASS_RADAR to R.string.settings_compass_style_radar,
    PreferencesManager.COMPASS_DIAL to R.string.settings_compass_style_dial,
    PreferencesManager.COMPASS_ARROW to R.string.settings_compass_style_arrow,
    PreferencesManager.COMPASS_CHEVRONS to R.string.settings_compass_style_chevrons
)

private val PROGRESS_OPTIONS = listOf(
    PreferencesManager.PROGRESS_RING to R.string.settings_matrix_progress_ring,
    PreferencesManager.PROGRESS_NOTHING to R.string.settings_matrix_progress_nothing,
    PreferencesManager.PROGRESS_OFF to R.string.settings_matrix_progress_off
)

private val IDLE_OPTIONS = listOf(
    PreferencesManager.IDLE_CLOCK to R.string.glyph_idle_clock,
    PreferencesManager.IDLE_COMPANION to R.string.glyph_idle_companion,
    PreferencesManager.IDLE_NONE to R.string.glyph_idle_none
)

@Composable
internal fun VisualToggleCard(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingLarge),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

/**
 * Each widget has its own background; the waiting Pokémon can also pick one on their own.
 */
@Composable
private fun WidgetBackgroundCard(prefs: PreferencesManager) {
    var editingQueue by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val achievements by produceState<AchievementState?>(null) { value = Achievements.refresh(context) }
    // New wallpapers are marked as seen once you leave, so the label shows during this visit
    DisposableEffect(achievements) {
        onDispose { achievements?.let { Achievements.markSeen(context, it) } }
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AppSizes.spacingLarge)) {
            Text(
                text = stringResource(R.string.widget_bg_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
            Text(
                text = stringResource(R.string.widget_bg_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)) {
                FilterChip(
                    selected = !editingQueue,
                    onClick = { editingQueue = false },
                    label = { Text(stringResource(R.string.widget_team_name)) }
                )
                FilterChip(
                    selected = editingQueue,
                    onClick = { editingQueue = true },
                    label = { Text(stringResource(R.string.widget_queue_name)) }
                )
            }
            key(editingQueue) {
                if (editingQueue) {
                    BackgroundEditor(prefs.queueWidgetBackground, allowAuto = true, achievements) {
                        prefs.queueWidgetBackground = it
                    }
                } else {
                    BackgroundEditor(prefs.widgetBackground, allowAuto = false, achievements) {
                        prefs.widgetBackground =
                            it
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundEditor(
    saved: String,
    allowAuto: Boolean,
    achievements: AchievementState?,
    onSave: (String) -> Unit
) {
    var selected by remember { mutableStateOf(WidgetBackground.from(saved)) }
    var color by remember { mutableIntStateOf((selected as? WidgetBackground.Solid)?.argb ?: DEFAULT_COLOR) }
    fun choose(background: WidgetBackground) {
        selected = background
        onSave(background.encode())
    }

    Column {
        Spacer(modifier = Modifier.height(AppSizes.spacingLarge))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Gray)
                    .background(Color(color))
                    .border(
                        width = if (selected is WidgetBackground.Solid) 3.dp else 1.dp,
                        color = if (selected is WidgetBackground.Solid) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { choose(WidgetBackground.Solid(color)) }
            )
            Spacer(modifier = Modifier.width(AppSizes.spacingLarge))
            Column(modifier = Modifier.weight(1f)) {
                COLOR_CHANNELS.forEach { (label, shift) ->
                    ColorSlider(
                        label = stringResource(label),
                        value = color shr shift and 0xFF,
                        onChange = { value -> color = color and (0xFF shl shift).inv() or (value shl shift) },
                        onDone = { choose(WidgetBackground.Solid(color)) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(AppSizes.spacingLarge))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.widget_bg_boxes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            achievements?.let {
                Text(
                    text = stringResource(R.string.achievements_count, it.done, it.total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSizes.spacingSmall))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            if (allowAuto) {
                val isSelected = selected == WidgetBackground.Auto
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(76.dp)
                        .clickable { choose(WidgetBackground.Auto) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 76.dp, height = 57.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = if (isSelected) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(8.dp)
                            )
                    ) {
                        // A peek at four of the boxes it can pick
                        Column {
                            AUTO_PREVIEW.chunked(2).forEach { pair ->
                                Row {
                                    pair.forEach { wallpaper ->
                                        Image(
                                            bitmap = ImageBitmap.imageResource(wallpaper.drawable),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.size(width = 38.dp, height = 28.5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.widget_bg_auto),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            BoxWallpaper.entries.forEach { wallpaper ->
                val isSelected = (selected as? WidgetBackground.Wallpaper)?.wallpaper == wallpaper
                val achievement = wallpaper.achievement
                if (achievement != null && achievements?.isUnlocked(wallpaper) != true) {
                    LockedWallpaper(wallpaper, achievement, achievements?.progress?.get(achievement) ?: 0)
                    return@forEach
                }
                val isNew = achievements?.unseen?.contains(wallpaper) == true
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(76.dp)
                        .clickable { choose(WidgetBackground.Wallpaper(wallpaper)) }
                ) {
                    Image(
                        bitmap = ImageBitmap.imageResource(wallpaper.drawable),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .size(width = 76.dp, height = 57.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (isSelected) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(8.dp)
                            )
                    )
                    Text(
                        text = if (isNew) {
                            stringResource(R.string.achievement_new, stringResource(wallpaper.nameRes))
                        } else {
                            stringResource(wallpaper.nameRes)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        color = if (isSelected || isNew) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        if (allowAuto) {
            Spacer(modifier = Modifier.height(AppSizes.spacingSmall))
            Text(
                text = stringResource(R.string.widget_bg_auto_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * A wallpaper still to be earned: just its outline, a padlock, and what it takes.
 */
@Composable
private fun LockedWallpaper(wallpaper: BoxWallpaper, achievement: Achievement, progress: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 76.dp, height = 57.dp)) {
            Image(
                bitmap = ImageBitmap.imageResource(wallpaper.drawable),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.tint(LOCKED_COLOR),
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
            )
            Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = stringResource(achievement.goalRes, achievement.target),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (achievement.target > 1) {
            Text(
                text = stringResource(R.string.achievement_progress, progress, achievement.target),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private val LOCKED_COLOR = Color(0xFF333333)

@Composable
private fun ColorSlider(label: String, value: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            onValueChangeFinished = onDone,
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Red, green, blue and opacity, with where each one sits in an ARGB color. */
private val COLOR_CHANNELS = listOf(
    R.string.widget_bg_red to 16,
    R.string.widget_bg_green to 8,
    R.string.widget_bg_blue to 0,
    R.string.widget_bg_opacity to 24
)

private val AUTO_PREVIEW = listOf(BoxWallpaper.FOREST, BoxWallpaper.VOLCANO, BoxWallpaper.SEAFLOOR, BoxWallpaper.SKY)

private const val DEFAULT_COLOR = 0xFF000000.toInt()
