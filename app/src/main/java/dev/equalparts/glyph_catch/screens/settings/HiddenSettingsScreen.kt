package dev.equalparts.glyph_catch.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import dev.equalparts.glyph_catch.AppCard
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Wrapped
import dev.equalparts.glyph_catch.gameplay.Nightmare
import dev.equalparts.glyph_catch.gameplay.PokemonGlyphToyService
import dev.equalparts.glyph_catch.gameplay.spawner.Season
import dev.equalparts.glyph_catch.gameplay.spawner.Weather
import dev.equalparts.glyph_catch.screens.WrappedDialog
import java.time.LocalDateTime
import java.util.Locale

/**
 * The settings revealed by tapping the version seven times.
 */
@Composable
fun HiddenSettingsScreen(modifier: Modifier, onHide: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    var playWhileInUse by remember { mutableStateOf(prefs.playWhileInUse) }
    var catchAllButton by remember { mutableStateOf(prefs.catchAllButton) }
    var simulate4aPro by remember { mutableStateOf(prefs.simulatePhone4aPro) }
    var scenicCards by remember { mutableStateOf(prefs.scenicCards) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        VisualToggleCard(
            title = stringResource(R.string.hidden_play_in_use_title),
            subtitle = stringResource(R.string.hidden_play_in_use_subtitle),
            checked = playWhileInUse,
            onCheckedChange = {
                playWhileInUse = it
                prefs.playWhileInUse = it
            }
        )

        VisualToggleCard(
            title = stringResource(R.string.hidden_catch_all_title),
            subtitle = stringResource(R.string.hidden_catch_all_subtitle),
            checked = catchAllButton,
            onCheckedChange = {
                catchAllButton = it
                prefs.catchAllButton = it
            }
        )

        VisualToggleCard(
            title = stringResource(R.string.hidden_simulate_4a_title),
            subtitle = stringResource(R.string.hidden_simulate_4a_subtitle),
            checked = simulate4aPro,
            onCheckedChange = {
                simulate4aPro = it
                prefs.simulatePhone4aPro = it
            }
        )

        VisualToggleCard(
            title = stringResource(R.string.hidden_scenic_cards_title),
            subtitle = stringResource(R.string.hidden_scenic_cards_subtitle),
            checked = scenicCards,
            onCheckedChange = {
                scenicCards = it
                prefs.scenicCards = it
            }
        )

        // Debug builds only: in a release it would be a free legendary. Tonight's secret time is
        // here, to try it for real with an alarm
        if (Nightmare.canTest(context)) {
            var nightmareTest by remember { mutableStateOf(prefs.nightmareTest) }
            val secret =
                remember { Nightmare.secretMinute(Nightmare.tonight(LocalDateTime.now()), Nightmare.salt(context)) }
            VisualToggleCard(
                title = stringResource(R.string.hidden_nightmare_title),
                subtitle = stringResource(
                    R.string.hidden_nightmare_subtitle,
                    String.format(Locale.ROOT, "%d:%02d", secret / 60, secret % 60)
                ),
                checked = nightmareTest,
                onCheckedChange = {
                    nightmareTest = it
                    prefs.nightmareTest = it
                }
            )
            OutlinedButton(onClick = {
                PokemonGlyphToyService.forceNightmare(context)
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.hidden_nightmare_now))
            }
            var expeditions by remember { mutableIntStateOf(prefs.miningFragments) }
            OutlinedButton(onClick = {
                prefs.miningFragments += 1
                expeditions = prefs.miningFragments
            }, modifier = Modifier.fillMaxWidth()) {
                Text("+1 · " + pluralStringResource(R.plurals.miner_subtitle, expeditions, expeditions))
            }
        }

        WeatherOverrideCard(prefs)
        SeasonOverrideCard(prefs)

        var showWrapped by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { showWrapped = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Wrapped ${Wrapped.currentYear()}")
        }
        if (showWrapped) WrappedDialog(onDismiss = { showWrapped = false })

        // What's switched on here keeps working; seven taps on the version bring the section back
        OutlinedButton(
            onClick = {
                prefs.hiddenSettingsUnlocked = false
                onHide()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.hidden_settings_hide))
        }
    }
}

/** Forces the weather, to try what each one brings; "Real" goes back to the actual one. */
@Composable
private fun WeatherOverrideCard(prefs: PreferencesManager) = OverrideCard(
    title = R.string.hidden_weather_title,
    subtitle = R.string.hidden_weather_subtitle,
    options = listOf(
        Weather.CLEAR to R.string.home_weather_clear,
        Weather.CLOUDY to R.string.home_weather_cloudy,
        Weather.RAIN to R.string.home_weather_rainy,
        Weather.THUNDERSTORM to R.string.home_weather_storm,
        Weather.SNOW to R.string.home_weather_snowy
    ),
    initial = prefs.weatherOverride,
    onPick = { prefs.weatherOverride = it }
)

/** Forces the season (Moltres in summer, Deerling's coat…); "Real" goes back to the calendar. */
@Composable
private fun SeasonOverrideCard(prefs: PreferencesManager) = OverrideCard(
    title = R.string.hidden_season_title,
    subtitle = R.string.hidden_season_subtitle,
    options = listOf(
        Season.SPRING to R.string.form_spring,
        Season.SUMMER to R.string.form_summer,
        Season.AUTUMN to R.string.form_autumn,
        Season.WINTER to R.string.form_winter
    ),
    initial = prefs.seasonOverride,
    onPick = { prefs.seasonOverride = it }
)

/** A row of chips to force a value for testing, "Real" (null) first. */
@Composable
private fun <T> OverrideCard(
    @StringRes title: Int,
    @StringRes subtitle: Int,
    options: List<Pair<T, Int>>,
    initial: T?,
    onPick: (T?) -> Unit
) {
    var forced by remember { mutableStateOf(initial) }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AppSizes.spacingLarge),
            verticalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
        ) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppSizes.spacingSmall)
            ) {
                (listOf<Pair<T?, Int>>(null to R.string.hidden_weather_real) + options).forEach { (value, label) ->
                    FilterChip(
                        selected = forced == value,
                        onClick = {
                            forced = value
                            onPick(value)
                        },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    }
}
