package dev.equalparts.glyph_catch.gameplay

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightmareTest {
    private val salt = 1_734_000_000_000L
    private val night = LocalDate.of(2026, 12, 23)
    private val secret = Nightmare.secretMinute(night, salt)
    private fun at(minute: Int) = night.atStartOfDay().plusMinutes(minute.toLong())

    @Test
    fun `the secret time is the same all night and between 1 and 5`() {
        assertEquals(secret, Nightmare.secretMinute(night, salt))
        repeat(400) { day ->
            assertTrue(Nightmare.secretMinute(night.plusDays(day.toLong()), salt) in 60 until 300)
        }
    }

    @Test
    fun `the secret time changes from night to night and from player to player`() {
        val nights = (0L until 30L).map { Nightmare.secretMinute(night.plusDays(it), salt) }.toSet()
        assertTrue(nights.size > 20)
        val players = (0L until 30L).map { Nightmare.secretMinute(night, salt + it) }.toSet()
        assertTrue(players.size > 20)
        assertNotEquals(Nightmare.secretMinute(night, salt), Nightmare.secretMinute(night, salt + 1))
    }

    @Test
    fun `it comes within half an hour of the secret time`() {
        assertTrue(Nightmare.isDue(at(secret), 180, salt, lastDay = 0))
        assertTrue(Nightmare.isDue(at(secret - 30), 180, salt, lastDay = 0))
        assertTrue(Nightmare.isDue(at(secret + 30), 180, salt, lastDay = 0))
        assertFalse(Nightmare.isDue(at(secret - 31), 180, salt, lastDay = 0))
        assertFalse(Nightmare.isDue(at(secret + 31), 180, salt, lastDay = 0))
    }

    @Test
    fun `it needs two hours locked and comes once a night`() {
        assertFalse(Nightmare.isDue(at(secret), 119, salt, lastDay = 0))
        assertTrue(Nightmare.isDue(at(secret), 120, salt, lastDay = 0))
        assertFalse(Nightmare.isDue(at(secret), 180, salt, lastDay = night.toEpochDay()))
        assertTrue(Nightmare.isDue(at(secret), 180, salt, lastDay = night.toEpochDay() - 1))
    }

    @Test
    fun `it fades when the screen goes off or after five minutes`() {
        val spawnedAt = 1_000_000L
        assertFalse(Nightmare.hasFaded(spawnedAt, spawnedAt + 60_000, screenOn = true))
        assertTrue(Nightmare.hasFaded(spawnedAt, spawnedAt + 60_000, screenOn = false))
        assertTrue(Nightmare.hasFaded(spawnedAt, spawnedAt + Nightmare.LASTS_MILLIS, screenOn = true))
    }

    @Test
    fun `tonight is the night after midnight`() {
        assertEquals(night, Nightmare.tonight(night.minusDays(1).atTime(22, 0)))
        assertEquals(night, Nightmare.tonight(night.atTime(3, 0)))
    }
}
