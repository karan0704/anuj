package com.karan.anuj.core.domain.track

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.reminder.ZoneSource
import com.karan.anuj.core.domain.time.TimeSource
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The phone's own count of steps. The phone does the counting, in a chip made for it; the app only reads the figure. */
interface StepSource {
    /** False on a phone with no step sensor. */
    val available: Boolean

    /** False until the user has allowed the app to read physical activity. */
    val permitted: Boolean

    /** @return every step counted since the phone was last switched on, or null when it cannot be read */
    suspend fun totalSinceBoot(): Long?
}

/** Remembers the last figure read from the phone, so the next reading can be told apart from it. */
interface StepReadingStore {
    suspend fun last(): Long?

    suspend fun save(total: Long)

    /** Whether the user has switched automatic counting on. Off until they do. */
    suspend fun isOn(): Boolean

    suspend fun setOn(on: Boolean)

    /** Whether the user wants to be asked about sleep after the phone has lain untouched. Off until they say so. */
    suspend fun isSleepOn(): Boolean

    suspend fun setSleepOn(on: Boolean)
}

/**
 * A day's steps, and what they come to.
 *
 * The distance and the energy are rough: they assume an average stride and
 * an average body, as every step counter without more to go on does.
 *
 * @property goal the number of steps the day aims for
 */
data class StepFigures(val steps: Int, val goal: Int = DEFAULT_GOAL) {
    /** How far towards the goal, from 0 to 1; a day past its goal stays at 1. */
    val progress: Float get() = if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 1f)
    val kilometres: Double get() = steps * METRES_PER_STEP / METRES_PER_KILOMETRE
    val kilocalories: Double get() = steps * KILOCALORIES_PER_STEP

    companion object {
        /** Assumption pending confirmation: it should become a setting. */
        const val DEFAULT_GOAL = 6_000
        private const val METRES_PER_STEP = 0.75
        private const val METRES_PER_KILOMETRE = 1_000.0
        private const val KILOCALORIES_PER_STEP = 0.04
    }
}

/**
 * Turns the phone's running count into steps for today.
 *
 * The phone gives one figure that only grows until it is switched off, so
 * what was walked is the difference between two readings. Those steps go
 * into one entry per day, which grows through the day and sits beside
 * anything the user adds by hand; the Steps card adds the two together.
 *
 * The first reading ever only sets the starting point. A figure lower than
 * the last one means the phone was restarted, and everything it shows was
 * walked since. Steps between two readings count for the day of the later
 * one, so the readings are taken often enough for that to be a small error.
 *
 * There is one of these for the whole app, and readings are taken in one
 * at a time: two arriving together would otherwise both be measured
 * against the same earlier figure and the steps counted twice.
 */
@Singleton
class CountStepsUseCase @Inject constructor(
    private val source: StepSource,
    private val store: StepReadingStore,
    private val entries: TrackRepository,
    private val time: TimeSource,
    private val zones: ZoneSource,
) {
    private val oneAtATime = Mutex()

    /** Asks the phone for its figure and takes it in. Does nothing when counting is not possible or not allowed. */
    suspend operator fun invoke() {
        if (!source.available || !source.permitted) return
        reading(source.totalSinceBoot() ?: return)
    }

    /** Takes in a figure the phone has just reported. */
    suspend fun reading(total: Long) = oneAtATime.withLock {
        val last = store.last()
        store.save(total)
        if (last == null) return@withLock
        val walked = if (total >= last) total - last else total
        if (walked > 0) addToToday(walked)
    }

    private suspend fun addToToday(walked: Long) {
        val now = time.nowMillis()
        val today = Instant.ofEpochMilli(now).atZone(zones.zone()).toLocalDate()
        val id = AUTOMATIC_ID_PREFIX + today.toEpochDay()
        val soFar = entries.get(id)
        entries.save(
            when {
                soFar == null -> TrackEntry(id, Tracker.Steps, walked.toDouble(), at = now, stamps = RecordStamps.created(now))
                /** Removed by the user: the count for the day starts again from here instead of bringing back what was removed. */
                soFar.stamps.isDeleted -> soFar.copy(amount = walked.toDouble(), stamps = soFar.stamps.restored(now))
                else -> soFar.copy(amount = (soFar.amount ?: 0.0) + walked, stamps = soFar.stamps.touched(now))
            },
        )
    }

    companion object {
        /** The day's automatic entry is stored under this and the day's number, so there is exactly one per day. */
        const val AUTOMATIC_ID_PREFIX = "steps-auto-"
    }
}
