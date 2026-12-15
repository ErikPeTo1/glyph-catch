package dev.equalparts.glyph_catch.gameplay

import dev.equalparts.glyph_catch.gameplay.spawner.Weather
import dev.equalparts.glyph_catch.gameplay.spawner.WeatherProvider
import java.util.Calendar
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * Default weather provider that generates a random weather condition per day.
 */
class RandomWeatherProvider : WeatherProvider {

    override fun getCurrentWeather(): Weather = calculateWeatherForToday()

    override fun watchWeather(): Flow<Weather> = flow {
        while (true) {
            emit(calculateWeatherForToday())
            delay(REFRESH_INTERVAL_MS)
        }
    }.distinctUntilChanged()

    private fun calculateWeatherForToday(): Weather {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        return generateDailyWeather(year, dayOfYear)
    }

    private fun generateDailyWeather(year: Int, dayOfYear: Int): Weather {
        val seed = (year * 1000L) + dayOfYear
        val random = Random(seed)
        val roll = random.nextFloat()

        return when {
            roll < 0.50f -> Weather.CLEAR // 50% chance
            roll < 0.75f -> Weather.CLOUDY // 25% chance
            roll < 0.90f -> Weather.RAIN // 15% chance
            roll < 0.95f -> Weather.THUNDERSTORM // 5% chance
            else -> Weather.SNOW // 5% chance
        }
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 60 * 60 * 1000L
    }
}
