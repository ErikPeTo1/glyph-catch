package dev.equalparts.glyph_catch.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.util.GlyphDevice
import dev.equalparts.glyph_catch.widget.GameWidget
import dev.equalparts.glyph_catch.widget.placedWidgets
import dev.equalparts.glyph_catch.widget.requestWidget

/**
 * Where the button can't catch (the Phone (4a) Pro), suggests a widget that catches until there's
 * one on the home screen or the player says no. Few players found them on their own.
 */
@Composable
internal fun WidgetHintCard() {
    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context) }
    if (!GlyphDevice.pokeBallMode(preferences)) return
    var dismissed by remember { mutableStateOf(preferences.widgetHintDismissed) }
    fun catchesPlaced() = listOf(GameWidget.POKE_BALL, GameWidget.QUEUE).any { placedWidgets(context, it.receiver) > 0 }
    var placed by remember { mutableStateOf(catchesPlaced()) }
    // Back from the launcher, the widget may be there now
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { placed = catchesPlaced() }
    if (dismissed || placed) return

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AppSizes.spacingLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            Text(
                text = stringResource(R.string.home_widget_hint_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.home_widget_hint_body),
                style = MaterialTheme.typography.bodyMedium
            )
            WidgetPicker()
            TextButton(
                onClick = {
                    preferences.widgetHintDismissed = true
                    dismissed = true
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(stringResource(R.string.home_widget_hint_dismiss))
            }
        }
    }
    Spacer(modifier = Modifier.height(AppSizes.spacingMedium))
}

/** Every widget with a button to add it, and how many are on the home screen already. */
@Composable
internal fun WidgetPicker(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showManual by remember { mutableStateOf(false) }
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumed++ }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(AppSizes.spacingMedium)) {
        GameWidget.entries.forEach { widget ->
            val placed = remember(resumed) { placedWidgets(context, widget.receiver) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(widget.nameRes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(widget.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (placed > 0) {
                        Text(
                            text = stringResource(R.string.widget_placed, placed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.padding(start = AppSizes.spacingSmall))
                OutlinedButton(onClick = { if (!requestWidget(context, widget)) showManual = true }) {
                    Text(stringResource(R.string.widget_add))
                }
            }
        }
        if (showManual) {
            Text(
                text = stringResource(R.string.home_widget_hint_manual),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
