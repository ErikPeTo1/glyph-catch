package dev.equalparts.glyph_catch.gameplay

import android.content.Context
import android.content.pm.ApplicationInfo
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.random.Random

/**
 * Darkrai comes in a nightmare: wake up after [MIN_SLEEP_MINUTES] with the phone locked, close to
 * tonight's secret time (between 1:00 and 5:00, different every night and for every player), and
 * something moves behind the phone. Not caught before the screen goes off, or within
 * [LASTS_MILLIS], it fades away like a dream.
 */
object Nightmare {
    /** Its own pool, so a Darkrai still waiting from before keeps waiting instead of fading. */
    const val POOL = "special:nightmare"
    const val MIN_SLEEP_MINUTES = 120
    const val MARGIN_MINUTES = 30
    const val LASTS_MILLIS = 5 * 60_000L
    private const val EARLIEST_MINUTE = 60
    private const val LATEST_MINUTE = 300

    /** Tonight's secret time in minutes after midnight: the same all night, whatever restarts the toy. */
    fun secretMinute(day: LocalDate, salt: Long): Int =
        EARLIEST_MINUTE + Random(day.toEpochDay() * 31 + salt).nextInt(LATEST_MINUTE - EARLIEST_MINUTE)

    /** Whether waking up [now], after [minutesAsleep] locked, brings it; once a night ([lastDay]). */
    fun isDue(now: LocalDateTime, minutesAsleep: Int, salt: Long, lastDay: Long): Boolean {
        val day = now.toLocalDate()
        if (minutesAsleep < MIN_SLEEP_MINUTES || day.toEpochDay() == lastDay) return false
        return abs(now.hour * 60 + now.minute - secretMinute(day, salt)) <= MARGIN_MINUTES
    }

    /** A waiting nightmare is over once the screen goes off or its time is up. */
    fun hasFaded(spawnedAtMillis: Long, nowMillis: Long, screenOn: Boolean): Boolean =
        !screenOn || nowMillis - spawnedAtMillis >= LASTS_MILLIS

    /** The night ahead: after noon, it's the one that starts at midnight. */
    fun tonight(now: LocalDateTime): LocalDate = now.plusHours(12).toLocalDate()

    /** The nightmare tests in the hidden settings: debug builds only, or they'd hand out a legendary. */
    fun canTest(context: Context): Boolean = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Each install gets its own secret times, so they can't be shared. */
    fun salt(context: Context): Long = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
}
