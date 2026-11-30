package dev.equalparts.glyph_catch.gameplay.spawner

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class SwitchedOffSleepTest {
    private val zone = ZoneId.of("Europe/Rome")
    private val bedtime = ZonedDateTime.of(2026, 11, 27, 23, 0, 0, 0, zone)
    private val wakeUp = bedtime.plusHours(8)

    @Test
    fun `a toy off all night still counts the whole night as sleep`() {
        // Face down since 22:26, the system switched the toy off from 23:00 to 7:00
        assertEquals(480, minutesFaceDownWithin(wakeUp, 34 + 480, bedtime, wakeUp))
    }

    @Test
    fun `only the minutes after going face down count`() {
        val now = bedtime.plusHours(5)
        assertEquals(120, minutesFaceDownWithin(now, 120, bedtime, wakeUp))
    }

    @Test
    fun `minutes after waking up are outside bedtime`() {
        val now = wakeUp.plusMinutes(45)
        assertEquals(45, minutesFaceDownWithin(now, 600, wakeUp, now))
        assertEquals(480, minutesFaceDownWithin(now, 600, bedtime, wakeUp))
    }

    @Test
    fun `face down only before bedtime counts nothing`() {
        assertEquals(0, minutesFaceDownWithin(bedtime.minusHours(1), 30, bedtime, wakeUp))
    }
}
