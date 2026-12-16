package dev.equalparts.glyph_catch.gameplay

import android.util.Log
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.SunTimes
import dev.equalparts.glyph_catch.data.WeatherConnectionStatus
import dev.equalparts.glyph_catch.gameplay.spawner.Weather
import dev.equalparts.glyph_catch.gameplay.spawner.WeatherProvider
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Live weather from Open-Meteo (free, no account or key), plus today's sunrise and sunset at the
 * same place for day and night (see [SunTimes]). Only the chosen coordinates are sent.
 */
class OpenMeteoProvider(
    private val prefs: PreferencesManager,
    private val latitude: Double,
    private val longitude: Double
) : WeatherProvider {

    private var cachedWeather = Weather.CLEAR
    private var lastFetchTime = 0L
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val weatherState = MutableStateFlow(cachedWeather)
    private val initialFetch: Job

    init {
        if (prefs.weatherLastUpdateEpochMillis == 0L) {
            prefs.weatherConnectionStatus = WeatherConnectionStatus.NEVER_CONNECTED
        }
        initialFetch = fetchWeatherAsync()
    }

    override fun getCurrentWeather(): Weather {
        val now = System.currentTimeMillis()
        if (now - lastFetchTime > TTL) {
            fetchWeatherAsync()
        }
        return cachedWeather
    }

    override fun watchWeather(): Flow<Weather> = weatherState

    override suspend fun awaitReady() {
        withTimeoutOrNull(AWAIT_TIMEOUT_MILLIS) { initialFetch.join() }
    }

    override fun close() {
        coroutineScope.cancel()
    }

    private fun fetchWeatherAsync(): Job {
        // Counted when it starts, not when it succeeds: otherwise every weather check while a call is
        // in flight or failing fires another one
        val fetchStartedAt = System.currentTimeMillis()
        lastFetchTime = fetchStartedAt
        return coroutineScope.launch {
            try {
                val weather = fetchWeatherFromApi()
                cachedWeather = weather
                weatherState.value = weather
                prefs.weatherConnectionStatus = WeatherConnectionStatus.CONNECTED
                prefs.weatherLastUpdateEpochMillis = fetchStartedAt
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch weather", e)
                if (prefs.weatherLastUpdateEpochMillis == 0L) {
                    prefs.weatherConnectionStatus = WeatherConnectionStatus.FAILED
                }
            }
        }
    }

    private suspend fun fetchWeatherFromApi(): Weather = withContext(Dispatchers.IO) {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=${coarse(latitude)}&longitude=${coarse(longitude)}" +
                "&current=weather_code&daily=sunrise,sunset&timezone=auto&forecast_days=1"
        )

        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Unexpected response code ${connection.responseCode}")
            }

            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val code = json.optJSONObject("current")?.optInt("weather_code", -1) ?: -1
            if (code < 0) throw IOException("Missing weather code in response")

            // Times come in the place's own time zone, as "2026-11-28T07:52"
            json.optJSONObject("daily")?.let { daily ->
                val sunrise = daily.optJSONArray("sunrise")?.optString(0)
                val sunset = daily.optJSONArray("sunset")?.optString(0)
                if (!sunrise.isNullOrEmpty() && !sunset.isNullOrEmpty()) {
                    SunTimes.save(prefs, minutesOfDay(sunrise), minutesOfDay(sunset))
                }
            }

            return@withContext weatherFromCode(code)
        } finally {
            connection.disconnect()
        }
    }

    private fun minutesOfDay(isoTime: String): Int = LocalDateTime.parse(isoTime).toLocalTime().let {
        it.hour * 60 + it.minute
    }

    companion object {
        private const val TAG = "OpenMeteoProvider"
        private const val TTL = 60 * 60 * 1000 // 1 hour
        private const val AWAIT_TIMEOUT_MILLIS = 5_000L

        /**
         * One decimal (about 11 km): plenty for the weather and the sun, without sending where
         * exactly the player is. An idea from Timotej979's pull request.
         */
        fun coarse(degrees: Double): String = String.format(Locale.US, "%.1f", degrees)

        /** WMO weather codes, as Open-Meteo gives them, to the game's weather. */
        fun weatherFromCode(code: Int): Weather = when (code) {
            0, 1 -> Weather.CLEAR // Clear sky, mainly clear
            2, 3, 45, 48 -> Weather.CLOUDY // Partly cloudy, overcast, fog
            in 51..67, in 80..82 -> Weather.RAIN // Drizzle, rain, showers
            in 71..77, 85, 86 -> Weather.SNOW // Snow, snow grains, snow showers
            in 95..99 -> Weather.THUNDERSTORM
            else -> Weather.CLEAR
        }
    }
}
