package com.karan.anuj.core.domain.track

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.time.TimeSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Something the user keeps a daily record of. Each one says for itself how
 * an entry is put in and how a day of entries is summed up, so a new thing
 * to track is a new object here and nothing else in the rules changes.
 *
 * @property key the name it is stored under; never changed once used
 * @property quickAmounts amounts offered as one-tap buttons; empty when it is typed or said instead
 * @property takesWords true when an entry is words (a meal, a journal line) and not a number
 */
sealed class Tracker(val key: String, val quickAmounts: List<Double> = emptyList(), val takesWords: Boolean = false) {

    /** What a day of [entries] comes to, newest entry first in the list given. */
    abstract fun summary(entries: List<TrackEntry>): TrackSummary

    /** Glasses drunk; they add up over the day. */
    data object Water : Tracker("WATER", quickAmounts = listOf(1.0)) {
        override fun summary(entries: List<TrackEntry>) = TrackSummary.Total(entries.sumOf { it.amount ?: 0.0 })
    }

    /** Hours slept. A night and a nap are separate entries, and they add up over the day. */
    data object Sleep : Tracker("SLEEP", quickAmounts = listOf(5.0, 6.0, 7.0, 8.0)) {
        override fun summary(entries: List<TrackEntry>) = TrackSummary.Total(entries.sumOf { it.amount ?: 0.0 })
    }

    /** Minutes spent meditating; several sittings add up. */
    data object Meditation : Tracker("MEDITATION", quickAmounts = listOf(5.0, 10.0, 15.0, 20.0)) {
        override fun summary(entries: List<TrackEntry>) = TrackSummary.Total(entries.sumOf { it.amount ?: 0.0 })
    }

    /** Steps walked; several entries add up. */
    data object Steps : Tracker("STEPS", quickAmounts = listOf(1_000.0, 5_000.0)) {
        override fun summary(entries: List<TrackEntry>) = TrackSummary.Total(entries.sumOf { it.amount ?: 0.0 })
    }

    /** Body weight in kilograms; the latest entry stands. */
    data object Weight : Tracker("WEIGHT") {
        override fun summary(entries: List<TrackEntry>) = latestAmount(entries)
    }

    /** Blood pressure, written as it is read off the cuff, such as 120/80. */
    data object BloodPressure : Tracker("BLOOD_PRESSURE", takesWords = true) {
        override fun summary(entries: List<TrackEntry>) = latestWords(entries)
    }

    /** What was eaten, a line per meal. */
    data object Food : Tracker("FOOD", takesWords = true) {
        override fun summary(entries: List<TrackEntry>) = TrackSummary.Count(entries.size)
    }

    /** A line or more about the day. */
    data object Journal : Tracker("JOURNAL", takesWords = true) {
        override fun summary(entries: List<TrackEntry>) = TrackSummary.Count(entries.size)
    }

    protected fun latestAmount(entries: List<TrackEntry>): TrackSummary =
        entries.firstOrNull()?.amount?.let { TrackSummary.Latest(it) } ?: TrackSummary.Nothing

    protected fun latestWords(entries: List<TrackEntry>): TrackSummary =
        entries.firstOrNull()?.let { TrackSummary.Words(it.text) } ?: TrackSummary.Nothing

    companion object {
        /**
         * In the order they are shown. Built on first use and not when this
         * class loads: the trackers are objects of this class, so reading
         * them while it is still loading would find them not made yet.
         */
        val all: List<Tracker> by lazy { listOf(Steps, Sleep, Water, Meditation, Food, Weight, BloodPressure, Journal) }

        fun named(key: String): Tracker? = all.firstOrNull { it.key == key }
    }
}

/** What a day of one tracker comes to. */
sealed interface TrackSummary {
    data object Nothing : TrackSummary
    data class Total(val amount: Double) : TrackSummary
    data class Latest(val amount: Double) : TrackSummary
    data class Words(val text: String) : TrackSummary
    data class Count(val entries: Int) : TrackSummary
}

/**
 * One thing recorded.
 *
 * @property amount the number, for a tracker that counts or measures; null for one that takes words
 * @property at the moment it was recorded
 */
data class TrackEntry(
    val id: String,
    val tracker: Tracker,
    val amount: Double? = null,
    val text: String = "",
    val at: Long,
    val stamps: RecordStamps,
)

interface TrackRepository {
    /** Entries recorded from [fromMillis] up to but not including [untilMillis], newest first, deleted ones left out. */
    fun observeBetween(fromMillis: Long, untilMillis: Long): Flow<List<TrackEntry>>

    suspend fun get(id: String): TrackEntry?

    suspend fun save(entry: TrackEntry)
}

/**
 * One tracker's day: what was recorded and what it comes to.
 *
 * @property before what each of the days leading up to this one came to, oldest first
 */
data class TrackedDay(
    val tracker: Tracker,
    val entries: List<TrackEntry>,
    val summary: TrackSummary,
    val before: List<TrackSummary> = emptyList(),
)

class ObserveTrackedDayUseCase @Inject constructor(private val entries: TrackRepository) {
    /**
     * Every tracker, in showing order, with its entries of the day; a tracker
     * with none is still listed.
     *
     * @param earlierDayStarts the instants at which each of the days before began, oldest first;
     * each runs up to the start of the next, and the last up to [dayStartMillis]. The days are
     * given as instants and not counted in hours, because a day the clocks change on is not 24 hours long
     */
    operator fun invoke(dayStartMillis: Long, dayEndMillis: Long, earlierDayStarts: List<Long> = emptyList()): Flow<List<TrackedDay>> {
        val edges = earlierDayStarts + dayStartMillis
        return entries.observeBetween(edges.first(), dayEndMillis).map { recorded ->
            val byTracker = recorded.groupBy { it.tracker }
            Tracker.all.map { tracker ->
                val own = byTracker[tracker].orEmpty()
                val today = own.filter { it.at >= dayStartMillis }
                val before = edges.zipWithNext { from, until -> tracker.summary(own.filter { it.at in from until until }) }
                TrackedDay(tracker, today, tracker.summary(today), before)
            }
        }
    }
}

/**
 * How large a day's summary is, for drawing days side by side. A day that
 * holds words and no number counts as one, so it shows as written on.
 */
val TrackSummary.size: Double
    get() = when (this) {
        TrackSummary.Nothing -> 0.0
        is TrackSummary.Total -> amount
        is TrackSummary.Latest -> amount
        is TrackSummary.Words -> 1.0
        is TrackSummary.Count -> entries.toDouble()
    }

/** One tracker over a run of days, oldest first. */
data class TrackedSpan(val tracker: Tracker, val days: List<TrackedDay>)

class ObserveTrackedDaysUseCase @Inject constructor(private val entries: TrackRepository) {
    /**
     * Every tracker, in showing order, with each day of the run summed up on
     * its own.
     *
     * @param dayEdges the instant each day begins, oldest first, and last the instant the run ends;
     * so seven days are given as eight instants. They are instants and not counted in hours,
     * because a day the clocks change on is not 24 hours long
     */
    operator fun invoke(dayEdges: List<Long>): Flow<List<TrackedSpan>> =
        entries.observeBetween(dayEdges.first(), dayEdges.last()).map { recorded ->
            val byTracker = recorded.groupBy { it.tracker }
            Tracker.all.map { tracker ->
                val own = byTracker[tracker].orEmpty()
                TrackedSpan(
                    tracker,
                    dayEdges.zipWithNext { from, until ->
                        val ofDay = own.filter { it.at in from until until }
                        TrackedDay(tracker, ofDay, tracker.summary(ofDay))
                    },
                )
            }
        }
}

class RecordTrackEntryUseCase @Inject constructor(
    private val entries: TrackRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /**
     * Records a number. Nothing is recorded for a number that is not above zero.
     *
     * @param at the moment it belongs to, for something put in afterwards on an earlier day; now when left out
     */
    suspend fun amount(tracker: Tracker, amount: Double, at: Long? = null) {
        if (amount > 0) save(tracker, amount, "", at)
    }

    /**
     * Records what was typed or said. A tracker that measures takes it as a
     * number and ignores anything that is not one; a tracker that takes
     * words keeps it as it is.
     */
    suspend fun words(tracker: Tracker, said: String, at: Long? = null) {
        val text = said.trim()
        if (text.isEmpty()) return
        if (tracker.takesWords) save(tracker, null, text, at) else text.replace(',', '.').toDoubleOrNull()?.let { amount(tracker, it, at) }
    }

    /**
     * Records something that lasted a while and has a name: a sitting of
     * meditation, a breathing exercise. Nothing is recorded for no time at all.
     *
     * @param note what it was, as the user reads it in the list
     */
    suspend fun session(tracker: Tracker, amount: Double, note: String) {
        if (amount > 0) save(tracker, amount, note)
    }

    /**
     * Records one stretch of sleep. A day can have several (a night, a nap);
     * each is its own entry and the Sleep tracker adds them up.
     *
     * @param label the stretch as the user reads it, such as its two clock times
     */
    suspend fun sleep(fromMillis: Long, untilMillis: Long, label: String, at: Long? = null) {
        restedHours(fromMillis, untilMillis, minimumHours = 0.0)?.takeIf { it > 0 }?.let { save(Tracker.Sleep, it, label, at) }
    }

    private suspend fun save(tracker: Tracker, amount: Double?, text: String, at: Long? = null) {
        val now = time.nowMillis()
        entries.save(TrackEntry(ids.newId(), tracker, amount, text, at = at ?: now, stamps = RecordStamps.created(now)))
    }
}

class DeleteTrackEntryUseCase @Inject constructor(
    private val entries: TrackRepository,
    private val time: TimeSource,
) {
    suspend operator fun invoke(id: String) {
        val entry = entries.get(id) ?: return
        entries.save(entry.copy(stamps = entry.stamps.deleted(time.nowMillis())))
    }
}
