package com.karan.anuj.core.domain.track

import com.karan.anuj.core.domain.record.RecordStamps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackTest {

    private class FakeTrackRepository : TrackRepository {
        val stored = MutableStateFlow(emptyList<TrackEntry>())

        override fun observeBetween(fromMillis: Long, untilMillis: Long): Flow<List<TrackEntry>> = stored.map { all ->
            all.filter { it.at in fromMillis until untilMillis && !it.stamps.isDeleted }.sortedByDescending { it.at }
        }

        override suspend fun get(id: String): TrackEntry? = stored.value.firstOrNull { it.id == id }

        override suspend fun save(entry: TrackEntry) {
            stored.value = stored.value.filterNot { it.id == entry.id } + entry
        }
    }

    private val repository = FakeTrackRepository()
    private var now = 100L
    private var nextId = 0
    private val record = RecordTrackEntryUseCase(repository, { "id${nextId++}" }, { now })
    private val day = ObserveTrackedDayUseCase(repository)

    private suspend fun summaryOf(tracker: Tracker) = day(0, 1_000).first().first { it.tracker == tracker }.summary

    @Test
    fun `glasses of water add up over the day`() = runTest {
        record.amount(Tracker.Water, 1.0)
        now = 200
        record.amount(Tracker.Water, 1.0)

        assertEquals(TrackSummary.Total(2.0), summaryOf(Tracker.Water))
    }

    @Test
    fun `the latest weight stands, and a comma is read as a decimal point`() = runTest {
        record.words(Tracker.Weight, "72")
        now = 200
        record.words(Tracker.Weight, "71,5")

        assertEquals(TrackSummary.Latest(71.5), summaryOf(Tracker.Weight))
    }

    @Test
    fun `words given to a tracker that measures are not recorded`() = runTest {
        record.words(Tracker.Weight, "heavy")
        record.amount(Tracker.Steps, 0.0)

        assertEquals(TrackSummary.Nothing, summaryOf(Tracker.Weight))
        assertEquals(TrackSummary.Total(0.0), summaryOf(Tracker.Steps))
    }

    @Test
    fun `blood pressure is kept as it was written, and meals are counted`() = runTest {
        record.words(Tracker.BloodPressure, " 120/80 ")
        record.words(Tracker.Food, "Poha")
        now = 200
        record.words(Tracker.Food, "Dal rice")

        assertEquals(TrackSummary.Words("120/80"), summaryOf(Tracker.BloodPressure))
        assertEquals(TrackSummary.Count(2), summaryOf(Tracker.Food))
    }

    @Test
    fun `the days before are summed up one by one, oldest first, and kept out of today`() = runTest {
        now = 150
        record.amount(Tracker.Water, 1.0)
        now = 250
        record.amount(Tracker.Water, 1.0)
        record.amount(Tracker.Water, 1.0)
        now = 350
        record.amount(Tracker.Water, 1.0)

        val water = day(300, 400, earlierDayStarts = listOf(100, 200)).first().first { it.tracker == Tracker.Water }

        assertEquals(TrackSummary.Total(1.0), water.summary)
        assertEquals(listOf(TrackSummary.Total(1.0), TrackSummary.Total(2.0)), water.before)
    }

    @Test
    fun `a run of days is summed up day by day, and an entry put in afterwards lands on its own day`() = runTest {
        now = 350
        record.amount(Tracker.Water, 1.0)
        record.amount(Tracker.Water, 2.0, at = 150)
        record.words(Tracker.Food, "Poha", at = 250)

        val spans = ObserveTrackedDaysUseCase(repository)(listOf(100, 200, 300, 400)).first()
        val water = spans.first { it.tracker == Tracker.Water }
        val food = spans.first { it.tracker == Tracker.Food }

        assertEquals(listOf(2.0, 0.0, 1.0), water.days.map { it.summary.size })
        assertEquals(listOf(0.0, 1.0, 0.0), food.days.map { it.summary.size })
        assertEquals(listOf("Poha"), food.days[1].entries.map { it.text })
    }

    @Test
    fun `two sittings of meditation add up in minutes`() = runTest {
        record.amount(Tracker.Meditation, 10.0)
        now = 200
        record.words(Tracker.Meditation, "15")

        assertEquals(TrackSummary.Total(25.0), summaryOf(Tracker.Meditation))
    }

    @Test
    fun `a night and a nap are two entries that add up`() = runTest {
        val hour = 3_600_000L
        record.sleep(0, 7 * hour, "11:00 PM – 6:00 AM")
        now = 200
        record.sleep(0, hour + hour / 2, "2:00 PM – 3:30 PM")

        assertEquals(TrackSummary.Total(8.5), summaryOf(Tracker.Sleep))
        assertEquals(listOf("2:00 PM – 3:30 PM", "11:00 PM – 6:00 AM"), day(0, 1_000).first().first {
            it.tracker == Tracker.Sleep
        }.entries.map { it.text })
    }

    @Test
    fun `a deleted entry and one from another day are left out`() = runTest {
        record.amount(Tracker.Water, 1.0)
        now = 5_000
        record.amount(Tracker.Water, 1.0)
        DeleteTrackEntryUseCase(repository) { now }("id0")

        assertEquals(TrackSummary.Total(0.0), summaryOf(Tracker.Water))
        assertEquals(RecordStamps.created(100).deleted(5_000), repository.get("id0")!!.stamps)
    }
}
