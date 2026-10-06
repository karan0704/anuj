package com.karan.anuj.core.domain.reminder

import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.task.TaskRepository
import com.karan.anuj.core.domain.time.TimeSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Knows when the phone last stopped the app by force.
 *
 * A phone maker's cleaner, a battery saver or "Force stop" in the phone's
 * settings all do this. A stopped app loses its alarm and cannot be woken by
 * anything but the user opening it, so until then no reminder rings.
 */
fun interface AppStopSource {
    /** The moment of the stop, or null when the app's last end was an ordinary one or the phone does not say. */
    fun lastForcedStopAt(): Long?
}

/** A reminder that was planned for a moment when the app was stopped. */
data class MissedReminder(val title: String, val at: Long)

/**
 * What was lost to one stop.
 *
 * @property from when the phone stopped the app
 * @property until when the app was next opened
 * @property missed what was planned in between, oldest first
 */
data class StoppedReport(val from: Long, val until: Long, val missed: List<MissedReminder>)

/**
 * Works out, when the app starts, whether the phone had stopped it and what
 * could not ring meanwhile, so the user is told instead of finding out from a
 * missed dose.
 *
 * Each stop is reported once: it is written to the reminder log, and the log
 * is what says a stop has already been dealt with.
 */
@Singleton
class StoppedByPhoneUseCase @Inject constructor(
    private val reminders: ReminderRepository,
    private val tasks: TaskRepository,
    private val settingsRepository: ReminderSettingsRepository,
    private val stops: AppStopSource,
    private val zones: ZoneSource,
    private val time: TimeSource,
    private val ids: IdGenerator,
) {
    private val current = MutableStateFlow<StoppedReport?>(null)

    /** The stop the user has not been told about yet, when it cost at least one reminder. */
    val report: StateFlow<StoppedReport?> = current.asStateFlow()

    suspend fun check() {
        val stoppedAt = stops.lastForcedStopAt() ?: return
        val reportedUpTo = reminders.lastEventAt(ReminderEventKind.STOPPED) ?: Long.MIN_VALUE
        if (stoppedAt <= reportedUpTo) return

        val now = time.nowMillis()
        val missed = plannedBetween(stoppedAt, now)
        reminders.log(ReminderEvent(ids.newId(), title = "", kind = ReminderEventKind.STOPPED, at = stoppedAt))
        if (missed.isNotEmpty()) current.value = StoppedReport(stoppedAt, now, missed)
    }

    fun dismiss() {
        current.value = null
    }

    /** Every time a switched-on reminder was planned for after [from] and up to [until]. */
    private suspend fun plannedBetween(from: Long, until: Long): List<MissedReminder> {
        val zone = zones.zone()
        val allDayTime = settingsRepository.settings.first().allDayTime
        val openTasks = tasks.getOpen().associateBy { it.id }

        return reminders.getLive()
            .filter { it.enabled }
            .flatMap { reminder ->
                val task = reminder.taskId?.let(openTasks::get)
                val context = ScheduleContext(zone, task, allDayTime)
                val times = generateSequence(reminder.schedule.nextOccurrence(from, context)) { at ->
                    reminder.schedule.nextOccurrence(at, context)
                }
                times.takeWhile { it <= until }
                    .take(MOST_PER_REMINDER)
                    .map { MissedReminder(task?.name ?: reminder.title, it) }
                    .toList()
            }
            .sortedBy { it.at }
    }

    private companion object {
        /** A water reminder every half hour over a week away would otherwise fill the whole list. */
        const val MOST_PER_REMINDER = 20
    }
}
