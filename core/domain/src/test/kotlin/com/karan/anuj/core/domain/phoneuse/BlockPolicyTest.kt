package com.karan.anuj.core.domain.phoneuse

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockPolicyTest {
    private val zone = ZoneOffset.UTC
    private val insta = "com.instagram.android"

    /** Monday 20 October 2026 at [hour]:[minute]. */
    private fun at(hour: Int, minute: Int = 0): Long = LocalDateTime.of(2026, 10, 20, hour, minute).toInstant(zone).toEpochMilli()

    private fun decide(rules: AppRules = AppRules(), today: AppToday = AppToday(), now: Long = at(12), focusing: Boolean = false) =
        BlockPolicy.decide(insta, BlockSettings(rules = mapOf(insta to rules)), today, now, zone, focusing)

    @Test
    fun `an app that is not held back always opens, and one with no rule on opens too`() {
        val strict = BlockSettings(rules = mapOf(insta to AppRules(duringFocus = true)))
        assertEquals(BlockVerdict.Open, BlockPolicy.decide("com.other", strict, AppToday(), at(12), zone, focusRunning = true))
        assertEquals(BlockVerdict.Open, decide())
        assertTrue(AppRules().none)
    }

    @Test
    fun `each app keeps its own rules`() {
        val settings = BlockSettings(rules = mapOf(insta to AppRules(dailyLimitMinutes = 15), "com.whatsapp" to AppRules()))
        val used = AppToday(usedMillis = 20 * 60_000L)

        assertTrue(BlockPolicy.decide(insta, settings, used, at(12), zone, false) is BlockVerdict.Locked)
        assertEquals(BlockVerdict.Open, BlockPolicy.decide("com.whatsapp", settings, used, at(12), zone, false))
        assertEquals(setOf(insta), BlockPolicy.lockedApps(settings, mapOf(insta to used, "com.whatsapp" to used), at(12), zone, false))
    }

    @Test
    fun `a window over midnight locks late at night and early next morning until its end`() {
        val nights = AppRules(windows = listOf(BlockWindow(from = LocalTime.of(22, 0), until = LocalTime.of(7, 0))))

        val late = decide(nights, now = at(23)) as BlockVerdict.Locked
        assertEquals(LockReason.SET_TIME, late.reason)
        assertEquals(LocalDateTime.of(2026, 10, 21, 7, 0).toInstant(zone).toEpochMilli(), late.until)
        assertTrue(decide(nights, now = at(6, 59)) is BlockVerdict.Locked)
        assertEquals(BlockVerdict.Open, decide(nights, now = at(7)))
    }

    @Test
    fun `a window only for some days does not lock on the others`() {
        val weekends = AppRules(windows = listOf(BlockWindow(days = setOf(DayOfWeek.SATURDAY), from = LocalTime.of(9, 0), until = LocalTime.of(17, 0))))

        assertEquals(BlockVerdict.Open, decide(weekends, now = at(12)))
        assertNull(BlockWindow(days = setOf(DayOfWeek.SUNDAY), from = LocalTime.of(22, 0), until = LocalTime.of(7, 0)).endIfCovering(LocalDateTime.of(2026, 10, 20, 6, 0)))
    }

    @Test
    fun `the daily limit used up locks until midnight`() {
        val limited = AppRules(dailyLimitMinutes = 30)

        assertEquals(BlockVerdict.Open, decide(limited, AppToday(usedMillis = 29 * 60_000L)))
        val locked = decide(limited, AppToday(usedMillis = 30 * 60_000L)) as BlockVerdict.Locked
        assertEquals(LockReason.DAILY_LIMIT, locked.reason)
        assertEquals(LocalDateTime.of(2026, 10, 21, 0, 0).toInstant(zone).toEpochMilli(), locked.until)
    }

    @Test
    fun `each opening asks how long, opens for that, then locks for the set time`() {
        val asking = AppRules(askEachOpen = true, cooldownMinutes = 30)

        assertEquals(BlockVerdict.AskHowLong, decide(asking))
        assertEquals(BlockVerdict.Open, decide(asking, AppToday(sessionEndsAt = at(12, 10)), now = at(12, 5)))
        val after = decide(asking, AppToday(sessionEndsAt = at(12, 10)), now = at(12, 20)) as BlockVerdict.Locked
        assertEquals(LockReason.AFTER_SESSION, after.reason)
        assertEquals(at(12, 40), after.until)
        assertEquals(BlockVerdict.AskHowLong, decide(asking, AppToday(sessionEndsAt = at(12, 10)), now = at(12, 40)))
    }

    @Test
    fun `the pause comes before the question and is not shown again once sat through`() {
        val pausing = AppRules(pauseSeconds = 10, askEachOpen = true)

        assertEquals(BlockVerdict.Pause(10), decide(pausing))
        assertEquals(BlockVerdict.AskHowLong, decide(pausing, AppToday(pausePassed = true)))
    }

    @Test
    fun `a focus round locks the app whatever else is set`() {
        val focus = AppRules(duringFocus = true)

        assertEquals(BlockVerdict.Locked(LockReason.FOCUS, null), decide(focus, focusing = true))
        assertEquals(BlockVerdict.Open, decide(focus, focusing = false))
    }

    @Test
    fun `eye rest comes after the set stretch of use, before the hyperfocus nudge, and never while quiet`() {
        val care = BlockSettings(eyeRestEveryMinutes = 20, hyperfocusMinutes = 60)
        val start = at(12)

        assertNull(CarePolicy.due(care, at(12, 19), start, start, quiet = false))
        assertEquals(CareNudge.EYE_REST, CarePolicy.due(care, at(12, 20), start, start, quiet = false))
        assertEquals(CareNudge.HYPERFOCUS, CarePolicy.due(care, at(13), lastEyeRest = at(12, 50), lastNudge = start, quiet = false))
        assertNull(CarePolicy.due(care, at(13), start, start, quiet = true))
    }
}
