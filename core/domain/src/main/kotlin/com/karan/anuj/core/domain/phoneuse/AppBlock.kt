package com.karan.anuj.core.domain.phoneuse

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * A stretch of the week in which the chosen apps are locked, such as
 * 10 pm to 7 am every day. It may run over midnight: then it belongs to the
 * day it starts on.
 */
data class BlockWindow(
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val from: LocalTime = LocalTime.of(22, 0),
    val until: LocalTime = LocalTime.of(7, 0),
) {
    /** When the window covering [at] ends; null when it does not cover [at]. */
    fun endIfCovering(at: LocalDateTime): LocalDateTime? {
        val time = at.toLocalTime()
        val today = at.toLocalDate()
        return when {
            from == until -> null
            from < until -> today.atTime(until).takeIf { today.dayOfWeek in days && time >= from && time < until }
            time >= from && today.dayOfWeek in days -> today.plusDays(1).atTime(until)
            time < until && today.minusDays(1).dayOfWeek in days -> today.atTime(until)
            else -> null
        }
    }
}

/**
 * How one app is held back, all of it the user's to change. Every rule is
 * off until switched on, so an app just added opens as before.
 *
 * @property dailyLimitMinutes minutes of use a day before it locks until midnight; 0 is no limit
 * @property windows set times in which it is locked
 * @property pauseSeconds a breathing pause shown before it opens; 0 is no pause
 * @property askEachOpen each opening asks how long it is for
 * @property cooldownMinutes once that time runs out, how long it stays locked
 * @property duringFocus locked while a focus round runs
 */
data class AppRules(
    val dailyLimitMinutes: Int = 0,
    val windows: List<BlockWindow> = emptyList(),
    val pauseSeconds: Int = 0,
    val askEachOpen: Boolean = false,
    val cooldownMinutes: Int = 30,
    val duringFocus: Boolean = false,
) {
    /** No rule is switched on: the app is listed but opens freely. */
    val none: Boolean get() = dailyLimitMinutes == 0 && windows.isEmpty() && pauseSeconds == 0 && !askEachOpen && !duringFocus

    companion object {
        val LIMIT_CHOICES = listOf(0, 15, 30, 45, 60, 90, 120)
        val PAUSE_CHOICES = listOf(0, 5, 10, 20)
        val SESSION_CHOICES = listOf(5, 10, 15, 30)
        val COOLDOWN_CHOICES = listOf(15, 30, 60, 120)
    }
}

/**
 * The phone-use settings: each held-back app with its own rules (so one
 * app can be strict while the others stay free), and the eye rest and the
 * drink, eat or stand nudge, which are about the whole phone.
 *
 * @property rules each held-back app's rules, by package name
 * @property eyeRestEveryMinutes after this long of using the phone without a break, the eye rest screen asks
 *   to close the eyes; 0 is off
 * @property eyeRestMinutes how long the eyes are to stay closed
 * @property hyperfocusMinutes after this long on the phone without a break, a nudge to drink, eat or stand; 0 is off
 */
data class BlockSettings(
    val rules: Map<String, AppRules> = emptyMap(),
    val eyeRestEveryMinutes: Int = 0,
    val eyeRestMinutes: Int = 2,
    val hyperfocusMinutes: Int = 0,
) {
    val apps: Set<String> get() = rules.keys

    fun withRules(app: String, change: (AppRules) -> AppRules): BlockSettings = copy(rules = rules + (app to change(rules[app] ?: AppRules())))

    companion object {
        val EYE_REST_EVERY_CHOICES = listOf(0, 20, 30, 45, 60)
        val EYE_REST_CHOICES = listOf(1, 2, 3, 5)
        val HYPERFOCUS_CHOICES = listOf(0, 30, 45, 60, 90, 120)

        /** The screen off this long counts as a break: the count of use starts again. */
        const val BREAK_MILLIS = 60_000L
    }
}

/** Why an app is locked. */
enum class LockReason { FOCUS, SET_TIME, DAILY_LIMIT, AFTER_SESSION }

/** What happens when a chosen app comes to the front. */
sealed interface BlockVerdict {
    data object Open : BlockVerdict

    /**
     * No way in until the lock ends.
     *
     * @property until when it opens again; null while it lasts as long as the focus round
     */
    data class Locked(val reason: LockReason, val until: Long?) : BlockVerdict

    /** A breathing pause first; then it opens, or asks how long, as set. */
    data class Pause(val seconds: Int) : BlockVerdict

    /** It opens for as long as the user picks now. */
    data object AskHowLong : BlockVerdict
}

/**
 * What the guard remembers of one app today.
 *
 * @property usedMillis time it has been in front today
 * @property sessionEndsAt when the time picked at its last opening runs out; null when none was picked
 * @property pausePassed the pause has been sat through for this opening
 */
data class AppToday(val usedMillis: Long = 0, val sessionEndsAt: Long? = null, val pausePassed: Boolean = false)

/**
 * The one place that decides whether a chosen app may open. Locks come
 * first and cannot be got round (the blocker is strict): a focus round, a
 * set time, the daily limit used up, or the lock after a picked time. Then,
 * for an app that is free, the pause and the question of how long.
 */
object BlockPolicy {
    fun decide(
        app: String,
        settings: BlockSettings,
        today: AppToday,
        nowMillis: Long,
        zone: ZoneId,
        focusRunning: Boolean,
    ): BlockVerdict {
        val rules = settings.rules[app] ?: return BlockVerdict.Open
        lockOf(rules, today, nowMillis, zone, focusRunning)?.let { return it }
        val session = today.sessionEndsAt
        if (session != null && session > nowMillis) return BlockVerdict.Open
        return when {
            rules.pauseSeconds > 0 && !today.pausePassed -> BlockVerdict.Pause(rules.pauseSeconds)
            rules.askEachOpen -> BlockVerdict.AskHowLong
            else -> BlockVerdict.Open
        }
    }

    /** The lock on an app with these [settings] now, if any; the longest-lasting reason is given. */
    fun lockOf(settings: AppRules, today: AppToday, nowMillis: Long, zone: ZoneId, focusRunning: Boolean): BlockVerdict.Locked? {
        if (settings.duringFocus && focusRunning) return BlockVerdict.Locked(LockReason.FOCUS, null)
        val now = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMillis), zone)
        val locks = buildList {
            settings.windows.mapNotNull { it.endIfCovering(now) }.maxOrNull()?.let {
                add(BlockVerdict.Locked(LockReason.SET_TIME, it.atZone(zone).toInstant().toEpochMilli()))
            }
            if (settings.dailyLimitMinutes > 0 && today.usedMillis >= settings.dailyLimitMinutes * MILLIS_PER_MINUTE) {
                add(BlockVerdict.Locked(LockReason.DAILY_LIMIT, now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()))
            }
            val session = today.sessionEndsAt
            if (session != null && session <= nowMillis) {
                val opens = session + settings.cooldownMinutes * MILLIS_PER_MINUTE
                if (opens > nowMillis) add(BlockVerdict.Locked(LockReason.AFTER_SESSION, opens))
            }
        }
        return locks.maxByOrNull { it.until ?: Long.MAX_VALUE }
    }

    /**
     * The apps locked now. While an app is locked its rules cannot be
     * changed or removed (that would be a way in); the other apps' can.
     */
    fun lockedApps(settings: BlockSettings, days: Map<String, AppToday>, nowMillis: Long, zone: ZoneId, focusRunning: Boolean): Set<String> =
        settings.rules.filter { (app, rules) -> lockOf(rules, days[app] ?: AppToday(), nowMillis, zone, focusRunning) != null }.keys

    private const val MILLIS_PER_MINUTE = 60_000L
}

interface BlockSettingsRepository {
    val settings: Flow<BlockSettings>

    suspend fun update(change: (BlockSettings) -> BlockSettings)
}

/** Whether a focus round is running now, for the lock while focusing. Told by the focus timer. */
interface FocusStatus {
    fun focusing(): Boolean
}

/** What the guard asks of the user after a stretch of use without a break. */
enum class CareNudge { EYE_REST, HYPERFOCUS }

/**
 * When to ask for a break from the phone. Use counts from when the screen
 * last came on after a break (the screen off for a minute or more), and
 * from the last eye rest or nudge.
 */
object CarePolicy {
    /**
     * @param usingSince when the current stretch of use began
     * @param lastEyeRest when the eye rest was last asked for in this stretch, or [usingSince]
     * @param lastNudge when the drink, eat or stand nudge was last given in this stretch, or [usingSince]
     * @param quiet quiet hours, calm mode or sleep: nothing is asked then
     */
    fun due(settings: BlockSettings, nowMillis: Long, lastEyeRest: Long, lastNudge: Long, quiet: Boolean): CareNudge? = when {
        quiet -> null
        settings.eyeRestEveryMinutes > 0 && nowMillis - lastEyeRest >= settings.eyeRestEveryMinutes * MILLIS_PER_MINUTE -> CareNudge.EYE_REST
        settings.hyperfocusMinutes > 0 && nowMillis - lastNudge >= settings.hyperfocusMinutes * MILLIS_PER_MINUTE -> CareNudge.HYPERFOCUS
        else -> null
    }

    private const val MILLIS_PER_MINUTE = 60_000L
}

/** What the blocker's page and its guard do with the settings. */
class AppBlockUseCase @Inject constructor(private val repository: BlockSettingsRepository) {
    fun observe(): Flow<BlockSettings> = repository.settings

    suspend fun current(): BlockSettings = repository.settings.first()

    suspend fun update(change: (BlockSettings) -> BlockSettings) = repository.update(change)

    /** The day an app's use is counted under. */
    fun dayOf(nowMillis: Long, zone: ZoneId): LocalDate = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
}
