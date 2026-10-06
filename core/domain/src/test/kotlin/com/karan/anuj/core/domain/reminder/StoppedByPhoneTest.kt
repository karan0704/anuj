package com.karan.anuj.core.domain.reminder

import com.karan.anuj.core.domain.task.MONDAY
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the user is told after the phone had stopped the app. */
class StoppedByPhoneTest {

    private val wednesday = MONDAY.plusDays(2)

    private fun world() = ReminderWorld().apply { clock.now = moment(MONDAY, 12) }

    @Test
    fun `reminders planned while the app was stopped are listed, oldest first`() = runTest {
        val w = world()
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(8, 0), LocalTime.of(21, 0))))
        w.givenReminder("Water", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(10, 0))))
        w.stops.stoppedAt = moment(MONDAY, 22)
        w.clock.now = moment(wednesday, 9)

        w.stoppedByPhone.check()

        val report = w.stoppedByPhone.report.value!!
        assertEquals(moment(MONDAY, 22), report.from)
        assertEquals(moment(wednesday, 9), report.until)
        assertEquals(
            listOf(
                MissedReminder("Tablet", moment(MONDAY.plusDays(1), 8)),
                MissedReminder("Water", moment(MONDAY.plusDays(1), 10)),
                MissedReminder("Tablet", moment(MONDAY.plusDays(1), 21)),
                MissedReminder("Tablet", moment(wednesday, 8)),
            ),
            report.missed,
        )
    }

    @Test
    fun `a stop is reported once and written to the log`() = runTest {
        val w = world()
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(8, 0))))
        w.stops.stoppedAt = moment(MONDAY, 22)
        w.clock.now = moment(wednesday, 9)
        w.stoppedByPhone.check()
        w.stoppedByPhone.dismiss()

        w.stoppedByPhone.check()

        assertNull(w.stoppedByPhone.report.value)
        assertEquals(listOf(ReminderEventKind.STOPPED), w.reminders.events.map { it.kind })
    }

    @Test
    fun `a stop that cost nothing is not shown`() = runTest {
        val w = world()
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(8, 0))))
        w.stops.stoppedAt = moment(MONDAY, 13)
        w.clock.now = moment(MONDAY, 14)

        w.stoppedByPhone.check()

        assertNull(w.stoppedByPhone.report.value)
    }

    @Test
    fun `a reminder switched off or not due on those days is not counted`() = runTest {
        val w = world()
        val off = w.givenReminder("Off", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(8, 0))))
        w.reminders.save(listOf(off.copy(enabled = false)))
        w.givenReminder("Fridays", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(8, 0)), setOf(DayOfWeek.FRIDAY)))
        w.stops.stoppedAt = moment(MONDAY, 22)
        w.clock.now = moment(wednesday, 9)

        w.stoppedByPhone.check()

        assertNull(w.stoppedByPhone.report.value)
    }

    @Test
    fun `an ordinary end of the app says nothing`() = runTest {
        val w = world()
        w.givenReminder("Tablet", schedule = ReminderSchedule.AtTimes(listOf(LocalTime.of(8, 0))))
        w.clock.now = moment(wednesday, 9)

        w.stoppedByPhone.check()

        assertNull(w.stoppedByPhone.report.value)
        assertEquals(emptyList<ReminderEvent>(), w.reminders.events)
    }
}
