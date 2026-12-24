package dev.equalparts.glyph_catch.gameplay.spawner

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun `restarting the service during the day keeps an active sleep bonus`() {
        val midday = wakeUp.plusHours(4)
        val expiresAt = wakeUp.plusHours(24).toInstant().toEpochMilli()
        val tracker = SleepTracker(bedtimeMinutesProvider = { 23 * 60 }, bonusExpiresAtProvider = { expiresAt })

        tracker.refresh(midday, isInteractive = true, currentMinutesOff = 0)
        assertTrue(tracker.hasSleepBonus)

        // Next bedtime resets the bonus for the new night
        tracker.refresh(bedtime.plusDays(1), isInteractive = false, currentMinutesOff = 10)
        assertFalse(tracker.hasSleepBonus)
    }

    @Test
    fun `restarting after a short daytime switch-off keeps an active sleep bonus`() {
        val midday = wakeUp.plusHours(4)
        val expiresAt = wakeUp.plusHours(24).toInstant().toEpochMilli()
        val tracker = SleepTracker(bedtimeMinutesProvider = { 23 * 60 }, bonusExpiresAtProvider = { expiresAt })

        tracker.resume(midday, minutesOff = 20)
        assertTrue(tracker.hasSleepBonus)

        tracker.refresh(midday.plusMinutes(1), isInteractive = false, currentMinutesOff = 21)
        assertTrue(tracker.hasSleepBonus)
    }

    @Test
    fun `a second good night with the toy off keeps its new bonus over yesterday's expiry`() {
        // Yesterday's bonus ran out in the evening, while the toy was already switched off
        var expiresAt = bedtime.minusHours(2).toInstant().toEpochMilli()
        val tracker = SleepTracker(bedtimeMinutesProvider = { 23 * 60 }, bonusExpiresAtProvider = { expiresAt })
        val back = wakeUp.plusMinutes(30)

        tracker.resume(back, minutesOff = 60 + 480 + 30)
        assertTrue(tracker.hasSleepBonus)
        tracker.refresh(back.plusMinutes(1), isInteractive = false, currentMinutesOff = 571)
        assertTrue(tracker.hasSleepBonus)

        // The service writes the new expiry; once that one passes, the bonus ends as usual
        expiresAt = back.plusHours(12).toInstant().toEpochMilli()
        tracker.refresh(back.plusMinutes(2), isInteractive = false, currentMinutesOff = 572)
        tracker.refresh(back.plusHours(13), isInteractive = false, currentMinutesOff = 573)
        assertFalse(tracker.hasSleepBonus)
    }

    @Test
    fun `an expired sleep bonus is not restored on restart`() {
        val midday = wakeUp.plusHours(4)
        val expired = midday.minusMinutes(1).toInstant().toEpochMilli()
        val tracker = SleepTracker(bedtimeMinutesProvider = { 23 * 60 }, bonusExpiresAtProvider = { expired })

        tracker.refresh(midday, isInteractive = false, currentMinutesOff = 15)
        assertFalse(tracker.hasSleepBonus)
    }

    @Test
    fun `unlocking during bedtime resets the pre-bedtime face-down offset`() {
        val tracker = SleepTracker(bedtimeMinutesProvider = { 23 * 60 }, bonusExpiresAtProvider = { 0L })

        // Face down for 2 hours before bedtime starts at 23:00
        tracker.refresh(bedtime.minusMinutes(1), isInteractive = false, currentMinutesOff = 119)
        tracker.refresh(bedtime, isInteractive = false, currentMinutesOff = 120)

        // Briefly unlocked at 23:30 (observed on tick), then sleeps 6 straight hours
        tracker.refresh(bedtime.plusMinutes(30), isInteractive = true, currentMinutesOff = 0)
        tracker.refresh(bedtime.plusMinutes(390), isInteractive = false, currentMinutesOff = 360)
        tracker.refresh(wakeUp, isInteractive = false, currentMinutesOff = 450)
        assertTrue(tracker.hasSleepBonus)
    }

    @Test
    fun `unlocking between ticks during bedtime also resets the pre-bedtime offset`() {
        val tracker = SleepTracker(bedtimeMinutesProvider = { 23 * 60 }, bonusExpiresAtProvider = { 0L })

        tracker.refresh(bedtime, isInteractive = false, currentMinutesOff = 120)
        // Phone unlocked and re-locked between ticks: currentMinutesOff dropped to 1 while screen is off
        tracker.refresh(bedtime.plusMinutes(30), isInteractive = false, currentMinutesOff = 1)
        tracker.refresh(bedtime.plusMinutes(390), isInteractive = false, currentMinutesOff = 361)
        tracker.refresh(wakeUp, isInteractive = false, currentMinutesOff = 450)
        assertTrue(tracker.hasSleepBonus)
    }
}
