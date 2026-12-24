package dev.equalparts.glyph_catch.screens.settings

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.widget.Achievements
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SettingsSectionList(modifier: Modifier, onSectionSelected: (SettingsDestination) -> Unit) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val hasNewWallpaper by produceState(false) { value = Achievements.refresh(context).unseen.isNotEmpty() }
    Column(
        modifier = modifier.verticalScroll(scrollState).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        SettingsSectionCard(
            icon = R.drawable.ic_settings_game,
            title = stringResource(R.string.settings_game_title),
            description = stringResource(R.string.settings_section_game_description),
            onClick = { onSectionSelected(SettingsDestination.Game) }
        )

        SettingsSectionCard(
            icon = R.drawable.ic_settings_lightbulb,
            title = stringResource(R.string.settings_graphics_title),
            description = stringResource(R.string.settings_section_toy_description),
            onClick = { onSectionSelected(SettingsDestination.Matrix) }
        )

        SettingsSectionCard(
            icon = R.drawable.ic_settings_palette,
            title = stringResource(R.string.settings_appearance_title),
            description = stringResource(R.string.settings_section_appearance_description),
            onClick = { onSectionSelected(SettingsDestination.Appearance) }
        )

        // The wallpapers are picked in Widgets, so that's where a new one is announced
        SettingsSectionCard(
            icon = R.drawable.ic_settings_widgets,
            title = stringResource(R.string.settings_widgets_title),
            description = if (hasNewWallpaper) {
                stringResource(R.string.settings_summary_new_wallpaper)
            } else {
                stringResource(R.string.settings_section_widgets_description)
            },
            onClick = { onSectionSelected(SettingsDestination.Widgets) }
        )

        SettingsSectionCard(
            icon = R.drawable.ic_action_info,
            title = stringResource(R.string.settings_tutorials_title),
            description = stringResource(R.string.settings_section_tutorials_description),
            onClick = { onSectionSelected(SettingsDestination.Tutorials) }
        )

        SettingsSectionCard(
            icon = R.drawable.ic_settings_backup,
            title = stringResource(R.string.settings_backup_title),
            description = stringResource(R.string.settings_section_backup_description),
            onClick = { onSectionSelected(SettingsDestination.Backup) }
        )

        SettingsSectionCard(
            icon = R.drawable.ic_settings_forum,
            title = stringResource(R.string.settings_community_title),
            description = stringResource(R.string.settings_section_community_description),
            onClick = { onSectionSelected(SettingsDestination.Community) }
        )

        if (remember { PreferencesManager(context).hiddenSettingsUnlocked }) {
            SettingsSectionCard(
                icon = R.drawable.ic_settings_hidden,
                title = stringResource(R.string.hidden_settings_title),
                description = stringResource(R.string.hidden_settings_description),
                onClick = { onSectionSelected(SettingsDestination.Hidden) }
            )
        }
    }
}

/**
 * The version number, at the end of Community. Tapping it seven times reveals the hidden
 * settings, which then show up in the list of sections.
 */
@Composable
private fun VersionText() {
    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context) }
    var unlocked by remember { mutableStateOf(preferences.hiddenSettingsUnlocked) }
    var taps by remember { mutableIntStateOf(0) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    Text(
        text = "Glyph Catch $version",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (unlocked) return@clickable
                taps++
                if (taps >= HIDDEN_SETTINGS_TAPS) {
                    unlocked = true
                    preferences.hiddenSettingsUnlocked = true
                    Toast.makeText(context, R.string.hidden_settings_unlocked, Toast.LENGTH_SHORT).show()
                }
            }
            .padding(vertical = AppSizes.spacingMedium)
    )
}

private const val HIDDEN_SETTINGS_TAPS = 7

/** The Glyph Catch thread in the Nothing Community, where players already talk to the developer. */
private const val FORUM_URL = "https://nothing.community/d/64460"

/** The players' Discord server, to share catches and chat. The invite never expires. */
private const val DISCORD_URL = "https://discord.gg/MXMttXBfeF"

/** The README's thanks to everyone who helped with code, ideas or reports. */
private const val THANKS_URL = "https://github.com/ErikPeTo1/glyph-catch#contributors"

/** The forum thread and the thanks to the people who shaped Glyph Catch. */
@Composable
fun CommunitySettingsScreen(modifier: Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        SettingsSectionCard(
            icon = R.drawable.ic_settings_forum,
            title = stringResource(R.string.settings_forum_title),
            description = stringResource(R.string.settings_forum_description),
            onClick = { uriHandler.openUri(FORUM_URL) }
        )
        SettingsSectionCard(
            icon = R.drawable.ic_settings_groups,
            title = stringResource(R.string.settings_discord_title),
            description = stringResource(R.string.settings_discord_description),
            onClick = { uriHandler.openUri(DISCORD_URL) }
        )
        SettingsSectionCard(
            icon = R.drawable.ic_settings_favorite,
            title = stringResource(R.string.settings_thanks_title),
            description = stringResource(R.string.settings_thanks_description),
            onClick = { uriHandler.openUri(THANKS_URL) }
        )
        VersionText()
    }
}

@Composable
internal fun weatherSummary(preferences: PreferencesManager): String {
    val city = preferences.weatherLocationName
    return if (preferences.useLiveWeather && !city.isNullOrBlank()) {
        stringResource(R.string.settings_summary_weather_live, city)
    } else {
        stringResource(R.string.settings_weather_provider_random)
    }
}

internal fun bedtimeText(minutes: Int): String =
    LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

@Composable
internal fun SettingsSectionCard(@DrawableRes icon: Int?, title: String, description: String, onClick: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSizes.spacingLarge),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(AppSizes.spacingLarge))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(AppSizes.spacingTiny))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
