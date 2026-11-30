package dev.equalparts.glyph_catch.gameplay

import android.content.Context
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.SunTimes
import dev.equalparts.glyph_catch.data.WeatherConfig
import dev.equalparts.glyph_catch.data.WeatherConnectionStatus
import dev.equalparts.glyph_catch.gameplay.spawner.WeatherProvider

/**
 * Factory for creating the appropriate weather provider based on user settings.
 */
object WeatherProviderFactory {

    fun create(context: Context): WeatherProvider = PreferencesManager(context).let { prefs ->
        create(prefs, prefs.getWeatherConfig())
    }

    fun create(prefs: PreferencesManager, config: WeatherConfig = prefs.getWeatherConfig()): WeatherProvider {
        prefs.forgetOpenWeatherMapKey()
        if (config.isConfigured) {
            SunTimes.load(prefs)
            return OpenMeteoProvider(
                prefs = prefs,
                latitude = config.latitude.toDouble(),
                longitude = config.longitude.toDouble()
            )
        }
        // Without live weather, day and night go back to the fixed hours
        SunTimes.forget(prefs)
        prefs.weatherConnectionStatus = if (config.useLiveWeather) {
            WeatherConnectionStatus.NEVER_CONNECTED
        } else {
            WeatherConnectionStatus.DISABLED
        }
        prefs.weatherLastUpdateEpochMillis = 0L
        return RandomWeatherProvider()
    }
}
