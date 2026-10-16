package com.karan.anuj.core.domain.reminder

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskRepository
import com.karan.anuj.core.domain.task.TaskTree
import com.karan.anuj.core.domain.time.TimeSource
import com.karan.anuj.core.domain.track.SleepNowStore
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one step that keeps reminders true: show everything that has come
 * due, then ask the phone to wake the app at the next due moment.
 *
 * It is safe to run at any time and any number of times. Everything that
 * could change what is due (an alarm going off, a restart, a clock or zone
 * change, a task or reminder being edited) simply runs it again.
 */
@Singleton
class SyncRemindersUseCase @Inject constructor(
    private val reminders: ReminderRepository,
    private val tasks: TaskRepository,
    private val settingsRepository: ReminderSettingsRepository,
    private val notifier: ReminderNotifier,
    private val alarms: AlarmGateway,
    private val zones: ZoneSource,
    private val time: TimeSource,
    private val ids: IdGenerator,
    private val sleep: SleepNowStore,
) {
    /** Two runs at once could show the same reminder twice. */
    private val oneAtATime = Mutex()

    /**
     * @param releaseHeld the user has just woken: what was held back while
     * they slept is shown now, in one summary, and not at the next summary time
     */
    suspend operator fun invoke(releaseHeld: Boolean = false) = oneAtATime.withLock {
        val now = time.nowMillis()
        val zone = zones.zone()
        val settings = settingsRepository.settings.first()
        val openTasks = tasks.getOpen().associateBy { it.id }
        /** While the user sleeps (they said so on the Sleep tracker), reminders are held as in quiet hours; important ones still ring. */
        val asleep = sleep.since.first() != null

        addAutomaticReminders(openTasks.values, settings, now)

        val live = reminders.getLive()
        val run = Run(now, zone, settings, openTasks, shownToday = countShownToday(now, zone, live, settings), asleep = asleep, releaseHeld = releaseHeld)
        val after = live.map { reminder -> run.settle(reminder) }
        val changed = after.filter { it.changed }.map { it.reminder }
        if (changed.isNotEmpty()) reminders.save(changed)

        val summaryAt = showOrPlanSummary(run)
        val nextFire = after.mapNotNull { it.next }.minByOrNull { it.at }
        val wakeAt = listOfNotNull(nextFire?.at, summaryAt).minOrNull()
        alarms.setNext(wakeAt, asAlarmClock = nextFire != null && nextFire.at == wakeAt && nextFire.isAlarm)
    }

    /** A reminder after one run, and when it is due next. */
    private class Settled(val reminder: Reminder, val changed: Boolean, val next: NextFire?)

    private class NextFire(val at: Long, val isAlarm: Boolean)

    /** The facts of one run, and the work done on each reminder within it. */
    private inner class Run(
        val now: Long,
        val zone: ZoneId,
        val settings: ReminderSettings,
        val openTasks: Map<TaskId, Task>,
        var shownToday: Int,
        val asleep: Boolean,
        val releaseHeld: Boolean,
    ) {
        val clockTime = Instant.ofEpochMilli(now).atZone(zone).toLocalTime()

        suspend fun settle(original: Reminder): Settled {
            val context = ScheduleContext(zone, original.taskId?.let(openTasks::get), settings.allDayTime)
            var reminder = withdrawIfLeftBehind(original, context)
            ReminderPlanner.next(reminder, context)?.takeIf { it.at <= now }?.let { due ->
                reminder = fire(reminder, due, context.task)
            }
            val next = ReminderPlanner.next(reminder, context)
            return Settled(reminder, changed = reminder != original, next?.let {
                NextFire(it.at, reminder.style == ReminderStyle.ALARM)
            })
        }

        /**
         * A task's reminder that showed and was never answered, while the
         * task has since been finished, trashed or moved to a later time:
         * its notification is taken down, as nobody is waiting on it any more.
         */
        private fun withdrawIfLeftBehind(reminder: Reminder, context: ScheduleContext): Reminder {
            if (reminder.isStanding || !reminder.state.isWaitingForAnswer) return reminder
            val next = ReminderPlanner.next(reminder, context)
            val taskClosed = context.task == null
            val taskMovedOn = next is PlannedFire.Occurrence && next.at > now
            if (!taskClosed && !taskMovedOn) return reminder
            notifier.cancel(reminder.id)
            return reminder.copy(state = reminder.state.copy(answeredAt = now))
        }

        private suspend fun fire(reminder: Reminder, due: PlannedFire, task: Task?): Reminder {
            val category = settings.category(reminder.category).forImportance(reminder.important)
            val verdict = NotificationPolicy.decide(category, settings, shownToday, clockTime, asleep)
            val isRepeat = due is PlannedFire.Nag
            val title = task?.name ?: reminder.title

            if (verdict == Verdict.SHOW) {
                notifier.show(noticeFor(reminder, task, title, category, isRepeat))
                if (category.countsTowardLimit) shownToday++
            }
            eventKindFor(verdict, isRepeat)?.let { kind ->
                reminders.log(ReminderEvent(ids.newId(), reminder.id, reminder.taskId, title, kind, at = now))
            }

            /** Every planned time up to now is used up by this one showing, so times missed while the phone was off do not arrive in a burst. */
            val state = reminder.state
            val after = when {
                verdict == Verdict.SHOW -> state.copy(
                    lastOccurrenceAt = now,
                    lastFiredAt = now,
                    nagsSent = if (isRepeat) state.nagsSent + 1 else 0,
                    snoozedUntil = null,
                )
                /**
                 * A repeat held back: the first showing is still on the screen
                 * and still waiting, but it is not repeated any more, as each
                 * repeat would only be held again.
                 */
                isRepeat && verdict == Verdict.HOLD -> state.copy(
                    lastOccurrenceAt = now,
                    nagsSent = reminder.nagging?.times ?: state.nagsSent,
                    snoozedUntil = null,
                )
                /**
                 * Held back or switched off: nothing showed, so nothing is
                 * waiting for an answer and there is nothing to repeat. It
                 * reaches the user through the summary, or not at all.
                 */
                else -> state.copy(
                    lastOccurrenceAt = now,
                    lastFiredAt = now,
                    answeredAt = now,
                    nagsSent = 0,
                    snoozedUntil = null,
                )
            }
            return reminder.copy(state = after)
        }

        private suspend fun noticeFor(
            reminder: Reminder,
            task: Task?,
            title: String,
            category: CategorySettings,
            isRepeat: Boolean,
        ) = ReminderNotice(
            reminderId = reminder.id,
            taskId = reminder.taskId,
            noteId = reminder.noteId,
            title = title,
            category = reminder.category,
            settings = category,
            style = reminder.style,
            toneUri = reminder.toneUri,
            leadMinutes = (reminder.schedule as? ReminderSchedule.BeforeTask)?.leadMinutes ?: 0,
            isRepeat = isRepeat,
            bring = task?.let { tasks.getSubtree(it.id) }.orEmpty()
                .filter { it.parentId == task?.id && it.isOpen && !it.stamps.isDeleted }
                .sortedWith(TaskTree.treeOrder)
                .map { it.name },
            snoozeMinutes = settings.defaultSnoozeMinutes,
            timerSeconds = reminder.timerSeconds,
        )
    }

    /** A held repeat is not logged again: the summary should name a reminder once. */
    private fun eventKindFor(verdict: Verdict, isRepeat: Boolean): ReminderEventKind? = when (verdict) {
        Verdict.SHOW -> if (isRepeat) ReminderEventKind.NAGGED else ReminderEventKind.SHOWN
        Verdict.HOLD -> ReminderEventKind.HELD.takeIf { !isRepeat }
        Verdict.DROP -> null
    }

    /**
     * A task that has a day and a time but has never had a reminder set
     * gets one at its time, so "remember this at 6" needs no extra taps. A
     * task whose reminders the user removed is left alone: the removed rows
     * are what record that choice.
     */
    private suspend fun addAutomaticReminders(openTasks: Collection<Task>, settings: ReminderSettings, now: Long) {
        if (!settings.autoRemindTimedTasks) return
        val alreadySet = reminders.taskIdsEverReminded()
        val added = openTasks
            .filter { it.dueDate != null && it.dueTime != null && it.id !in alreadySet }
            .map { task ->
                Reminder(
                    id = ReminderId(ids.newId()),
                    taskId = task.id,
                    schedule = ReminderSchedule.BeforeTask(),
                    nagging = settings.defaultNagging,
                    stamps = RecordStamps.created(now),
                )
            }
        if (added.isNotEmpty()) reminders.save(added)
    }

    /**
     * What has interrupted today and counts toward the daily limit. An
     * alarm or an important reminder is shown without counting, so it is
     * left out here as well; one whose reminder is gone is counted, as
     * nothing is left to say it should not be.
     */
    private suspend fun countShownToday(now: Long, zone: ZoneId, live: List<Reminder>, settings: ReminderSettings): Int {
        val dayStart = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val byId = live.associateBy { it.id }
        return reminders.eventsSince(dayStart).count { event ->
            val shown = event.kind == ReminderEventKind.SHOWN || event.kind == ReminderEventKind.NAGGED
            val reminder = event.reminderId?.let(byId::get)
            shown && (reminder == null || settings.category(reminder.category).forImportance(reminder.important).countsTowardLimit)
        }
    }

    /**
     * Shows the summary of held reminders if its time has come, and returns
     * the moment the app should next wake for a summary, or null when
     * nothing is being held.
     */
    private suspend fun showOrPlanSummary(run: Run): Long? {
        val settings = run.settings
        val category = settings.category(ReminderCategory.SUMMARY)
        if (!category.enabled) return null

        val lastSummaryAt = reminders.lastEventAt(ReminderEventKind.SUMMARY) ?: 0L
        val held = reminders.eventsSince(lastSummaryAt).filter { it.kind == ReminderEventKind.HELD }
        val firstHeldAt = held.firstOrNull()?.at ?: return null

        /** The end of quiet hours is a summary time too: that is when what was held overnight should be seen. */
        val quiet = settings.quietHours
        val times = settings.summaryTimes + listOfNotNull(quiet.until.takeIf { quiet.enabled })
        val schedule = ReminderSchedule.AtTimes(times)
        val context = ScheduleContext(run.zone, task = null, allDayTime = settings.allDayTime)

        val quietNow = quiet.covers(run.clockTime) || settings.calmMode
        /** Asleep, nothing is summed up; waking runs this again with [Run.releaseHeld]. */
        if (run.asleep) return null
        val dueAt = schedule.nextOccurrence(after = firstHeldAt, context) ?: return null
        if (dueAt > run.now && !(run.releaseHeld && !quietNow)) return dueAt
        if (quietNow) return schedule.nextOccurrence(after = run.now, context)

        notifier.showSummary(held.map { it.title }.distinct(), category)
        reminders.log(ReminderEvent(ids.newId(), title = "", kind = ReminderEventKind.SUMMARY, at = run.now))
        return null
    }
}
