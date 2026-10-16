package com.karan.anuj.core.domain.reminder

import com.karan.anuj.core.domain.task.MONDAY
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Skipped days, important reminders, a repeat gap per clock time, headings, and today's list. */
class ReminderGroupsTest {

    private val eight = LocalTime.of(8, 0)
    private val two = LocalTime.of(14, 0)
    private val tuesday = MONDAY.plusDays(1)
    private val wednesday = MONDAY.plusDays(2)

    private fun world() = ReminderWorld().apply { clock.now = moment(MONDAY, 12) }

    private suspend fun ReminderWorld.change(id: String, change: (Reminder) -> Reminder) =
        reminders.save(listOf(change(reminders.reminder(id))))

    @Test
    fun `a skipped day is passed over and the reminder comes back the day after`() = runTest {
        val w = world()
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(eight, two)))
        w.change("Water") { it.copy(skippedDays = setOf(tuesday)) }

        w.syncAt(moment(MONDAY, 15))

        assertEquals(moment(wednesday, 8), w.alarms.wakeAt)
    }

    @Test
    fun `nothing is shown on a skipped day`() = runTest {
        val w = world()
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(eight)))
        w.change("Water") { it.copy(skippedDays = setOf(tuesday)) }

        w.syncAt(moment(tuesday, 9))

        assertTrue(w.notifier.shown.isEmpty())
    }

    @Test
    fun `an important reminder is shown during quiet hours and keeps repeating past its count`() = runTest {
        val quiet = ReminderSettings(autoRemindTimedTasks = false, quietHours = QuietHours(enabled = true))
        val w = ReminderWorld(quiet).apply { clock.now = moment(MONDAY, 12) }
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(23, 0))), nagging = Nagging(10, times = 1))
        w.change("Tablet") { it.copy(important = true) }

        w.syncAt(moment(MONDAY, 23))
        w.syncAt(moment(MONDAY, 23, 10))
        w.syncAt(moment(MONDAY, 23, 20))

        assertEquals("shown once and repeated twice, though its count was one", 3, w.notifier.shown.size)
        assertEquals(moment(MONDAY, 23, 30), w.alarms.wakeAt)
    }

    @Test
    fun `an ordinary reminder is held during quiet hours`() = runTest {
        val quiet = ReminderSettings(autoRemindTimedTasks = false, quietHours = QuietHours(enabled = true))
        val w = ReminderWorld(quiet).apply { clock.now = moment(MONDAY, 12) }
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(23, 0))))

        w.syncAt(moment(MONDAY, 23))

        assertTrue(w.notifier.shown.isEmpty())
    }

    @Test
    fun `while asleep an ordinary reminder is held, an important one rings, and waking shows what was held`() = runTest {
        val w = ReminderWorld().apply { clock.now = moment(MONDAY, 12) }
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(14, 0))))
        w.givenReminder("Medicine", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(14, 0))))
        w.change("Medicine") { it.copy(important = true) }
        w.sleep.begin(moment(MONDAY, 13))

        w.syncAt(moment(MONDAY, 14))
        assertEquals("only the important one rang", 1, w.notifier.shown.size)
        assertTrue(w.notifier.summaries.isEmpty())

        w.sleep.end()
        w.clock.now = moment(MONDAY, 15)
        w.sync(releaseHeld = true)
        assertEquals(listOf(listOf("Tablet")), w.notifier.summaries)
    }

    @Test
    fun `a clock time with a gap of its own repeats at that gap and the others at the reminder's`() = runTest {
        val w = world()
        w.clock.now = moment(MONDAY, 6)
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(eight, two)), nagging = Nagging(10, times = 3))
        w.change("Water") { it.copy(nagMinutesByTime = mapOf(eight to 5)) }

        w.syncAt(moment(MONDAY, 8))
        assertEquals(moment(MONDAY, 8, 5), w.alarms.wakeAt)

        w.answer.done(ReminderId("Water"))
        w.syncAt(moment(MONDAY, 14))
        assertEquals(moment(MONDAY, 14, 10), w.alarms.wakeAt)
    }

    @Test
    fun `the days and gaps survive being written as text`() {
        val days = setOf(tuesday, wednesday)
        val gaps = mapOf(eight to 5, two to 30)

        assertEquals(days, ReminderExtrasCodec.decodeDays(ReminderExtrasCodec.encodeDays(days)))
        assertEquals(gaps, ReminderExtrasCodec.decodeGaps(ReminderExtrasCodec.encodeGaps(gaps)))
        assertTrue(ReminderExtrasCodec.decodeDays("").isEmpty())
        assertTrue(ReminderExtrasCodec.decodeGaps("nonsense,9999:5,480:0").isEmpty())
    }

    @Test
    fun `renaming a heading moves every reminder under it and leaves the others`() = runTest {
        val w = world()
        w.givenReminder("Tablet A", schedule = ReminderSchedule.AtTimes(listOf(eight)))
        w.givenReminder("Tablet B", schedule = ReminderSchedule.AtTimes(listOf(two)))
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(two)))
        w.change("Tablet A") { it.copy(groupName = "Migraine") }
        w.change("Tablet B") { it.copy(groupName = "Migraine") }

        w.standing.renameGroup("Migraine", "Migraine medication")

        assertEquals("Migraine medication", w.reminders.reminder("Tablet A").groupName)
        assertEquals("Migraine medication", w.reminders.reminder("Tablet B").groupName)
        assertEquals("", w.reminders.reminder("Water").groupName)
    }

    @Test
    fun `skipping a day does not forget that the reminder is waiting for an answer`() = runTest {
        val w = world()
        w.clock.now = moment(MONDAY, 6)
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(eight)))
        w.syncAt(moment(MONDAY, 8))

        w.standing.setSkipped(ReminderId("Water"), tuesday, skipped = true)

        val kept = w.reminders.reminder("Water")
        assertEquals(setOf(tuesday), kept.skippedDays)
        assertTrue(kept.state.isWaitingForAnswer)
        w.standing.setSkipped(ReminderId("Water"), tuesday, skipped = false)
        assertTrue(w.reminders.reminder("Water").skippedDays.isEmpty())
    }

    @Test
    fun `today's list has what is planned today, says what is waiting, and marks a skipped one`() = runTest {
        val w = world()
        w.clock.now = moment(MONDAY, 6)
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(two, eight)))
        w.givenReminder("Fridays", schedule = ReminderSchedule.AtTimes(listOf(eight), setOf(java.time.DayOfWeek.FRIDAY)))
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(21, 0))))
        w.change("Tablet") { it.copy(skippedDays = setOf(MONDAY)) }
        w.syncAt(moment(MONDAY, 8))

        val today = w.todaysReminders().first()

        assertEquals(listOf("Water", "Tablet"), today.map { it.reminder.title })
        val water = today.first()
        assertEquals(listOf(eight, two), water.times)
        assertTrue(water.waiting)
        assertFalse(water.skippedToday)
        val tablet = today.last()
        assertTrue(tablet.skippedToday)
        assertTrue(tablet.times.isEmpty())
        assertNull(today.firstOrNull { it.reminder.title == "Fridays" })
    }
}
