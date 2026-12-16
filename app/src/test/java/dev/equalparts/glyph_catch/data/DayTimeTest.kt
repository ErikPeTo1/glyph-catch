package dev.equalparts.glyph_catch.data

import dev.equalparts.glyph_catch.gameplay.OpenMeteoProvider
import dev.equalparts.glyph_catch.gameplay.spawner.Weather
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayTimeTest {
    @Test
    fun `without live weather night is from 20 to 6`() {
        assertEquals(DayTime.DAY, DayTime.at(LocalTime.of(6, 0), sun = null))
        assertEquals(DayTime.DAY, DayTime.at(LocalTime.of(19, 59), sun = null))
        assertEquals(DayTime.NIGHT, DayTime.at(LocalTime.of(20, 0), sun = null))
        assertEquals(DayTime.NIGHT, DayTime.at(LocalTime.of(5, 59), sun = null))
    }

    @Test
    fun `with live weather night follows the sun`() {
        // A winter day in Spain: sunrise 8:05, sunset 17:42
        val sun = (8 * 60 + 5) to (17 * 60 + 42)
        assertEquals(DayTime.NIGHT, DayTime.at(LocalTime.of(8, 4), sun))
        assertEquals(DayTime.DAY, DayTime.at(LocalTime.of(8, 5), sun))
        assertEquals(DayTime.DAY, DayTime.at(LocalTime.of(17, 41), sun))
        assertEquals(DayTime.NIGHT, DayTime.at(LocalTime.of(17, 42), sun))
    }

    @Test
    fun `coordinates go out rounded to one decimal`() {
        assertEquals("41.7", OpenMeteoProvider.coarse(41.7283))
        assertEquals("1.8", OpenMeteoProvider.coarse(1.8262))
        assertEquals("-0.4", OpenMeteoProvider.coarse(-0.3763))
    }

    @Test
    fun `wmo weather codes turn into the game's weather`() {
        assertEquals(Weather.CLEAR, OpenMeteoProvider.weatherFromCode(0))
        assertEquals(Weather.CLOUDY, OpenMeteoProvider.weatherFromCode(3))
        assertEquals(Weather.CLOUDY, OpenMeteoProvider.weatherFromCode(45))
        assertEquals(Weather.RAIN, OpenMeteoProvider.weatherFromCode(61))
        assertEquals(Weather.RAIN, OpenMeteoProvider.weatherFromCode(81))
        assertEquals(Weather.SNOW, OpenMeteoProvider.weatherFromCode(73))
        assertEquals(Weather.SNOW, OpenMeteoProvider.weatherFromCode(86))
        assertEquals(Weather.THUNDERSTORM, OpenMeteoProvider.weatherFromCode(95))
    }

    @Test
    fun `equator and prime meridian coordinates are accepted`() {
        assertFalse(WeatherConfig(useLiveWeather = true, latitude = 0f, longitude = 0f).hasValidCoordinates)
        assertTrue(WeatherConfig(useLiveWeather = true, latitude = 39.98f, longitude = 0f).hasValidCoordinates)
        assertTrue(WeatherConfig(useLiveWeather = true, latitude = 0f, longitude = -78.5f).hasValidCoordinates)
    }
}
