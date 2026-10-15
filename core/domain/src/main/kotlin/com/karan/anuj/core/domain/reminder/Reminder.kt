package com.karan.anuj.core.domain.reminder

import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.TaskId
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@JvmInline
value class ReminderId(val value: String)

/** How a reminder shows itself: a normal notification, or an alarm that takes over the screen and keeps ringing. */
enum class ReminderStyle { NOTIFICATION, ALARM }

/** Repeats a reminder that has not been answered: every [everyMinutes], at most [times] more times. */
data class Nagging(val everyMinutes: Int, val times: Int)

/**
 * What has happened to a reminder so far. Kept apart from what the user set
 * up, so the engine's bookkeeping never looks like an edit.
 *
 * @property lastOccurrenceAt every planned time up to this moment has been dealt with
 * @property lastFiredAt when it last showed (first time, repeat, or after a snooze)
 * @property nagsSent repeats sent since it last showed for the first time
 * @property snoozedUntil set while the user has asked to be reminded again later
 * @property answeredAt when the user last answered it; an answer newer than
 * [lastFiredAt] stops the repeats
 */
data class ReminderState(
    val lastOccurrenceAt: Long? = null,
    val lastFiredAt: Long? = null,
    val nagsSent: Int = 0,
    val snoozedUntil: Long? = null,
    val answeredAt: Long? = null,
) {
    /** It has shown and the user has not answered since. */
    val isWaitingForAnswer: Boolean
        get() = lastFiredAt != null && (answeredAt ?: Long.MIN_VALUE) < lastFiredAt
}

/**
 * One reminder. It either belongs to a task ([taskId] set, timed from the
 * task's day and time) or stands on its own ([taskId] null, with its own
 * [title] and clock times), as for medication, water and meals.
 *
 * @property toneUri the sound for this reminder alone; null uses its category's tone
 * @property groupName the heading it is listed under with others of its kind ("Migraine medication"
 * over its tablets); empty when it stands alone
 * @property important it must not be missed: it is shown through quiet hours, calm mode and the daily
 * limit, and its repeats do not stop at a count
 * @property skippedDays days on which it stays silent and then comes back by itself
 * @property nagMinutesByTime a repeat gap of its own for one of its clock times, where [nagging]'s gap does not suit
 * @property timerSeconds how long the thing reminded of takes ("blink for 30 seconds"); its notification
 * can then start a timer of that length. Null for a reminder that is only a nudge
 */
data class Reminder(
    val id: ReminderId,
    val taskId: TaskId? = null,
    /** The note this reminder is about, opened when it is tapped; null for any other reminder. */
    val noteId: NoteId? = null,
    val title: String = "",
    val schedule: ReminderSchedule,
    val category: ReminderCategory = ReminderCategory.TASK,
    val style: ReminderStyle = ReminderStyle.NOTIFICATION,
    val nagging: Nagging? = null,
    val toneUri: String? = null,
    val enabled: Boolean = true,
    val groupName: String = "",
    val important: Boolean = false,
    val skippedDays: Set<LocalDate> = emptySet(),
    val nagMinutesByTime: Map<LocalTime, Int> = emptyMap(),
    val timerSeconds: Int? = null,
    val state: ReminderState = ReminderState(),
    val stamps: RecordStamps,
) {
    val isStanding: Boolean get() = taskId == null

    /**
     * The first planned moment after [after] that does not fall on a
     * skipped day. A whole skipped day is stepped over at once, so a
     * reminder that comes every few minutes costs one step a day, not one a time.
     */
    fun nextOccurrence(after: Long, context: ScheduleContext): Long? {
        var from = after
        repeat(skippedDays.size + 1) {
            val at = schedule.nextOccurrence(from, context) ?: return null
            val day = Instant.ofEpochMilli(at).atZone(context.zone).toLocalDate()
            if (day !in skippedDays) return at
            from = day.plusDays(1).atStartOfDay(context.zone).toInstant().toEpochMilli() - 1
        }
        return null
    }
}

enum class ReminderEventKind {
    /** Shown for the first time for a planned time. */
    SHOWN,

    /** Shown again because it was not answered. */
    NAGGED,

    /** Not shown when it was due (quiet hours, calm mode, daily limit); waits for the next summary. */
    HELD,
    SNOOZED,

    /** Its timer was started from the reminder; DONE follows when the timer runs out. */
    STARTED,
    DONE,

    /** Moved to another day from the reminder. */
    MOVED,

    /** The summary of held reminders was shown. */
    SUMMARY,

    /** The phone stopped the app by force; nothing could ring from then until the app was opened again. */
    STOPPED,
}

/**
 * One line of the reminder log. The title is copied in, so the log still
 * reads after the task or reminder it came from is gone.
 *
 * @property minutes how long a snooze was for
 * @property reason why it was snoozed, when the user said
 */
data class ReminderEvent(
    val id: String,
    val reminderId: ReminderId? = null,
    val taskId: TaskId? = null,
    val title: String,
    val kind: ReminderEventKind,
    val at: Long,
    val minutes: Int? = null,
    val reason: String? = null,
)

/**
 * What the phone is asked to show for one reminder.
 *
 * @property leadMinutes how long before the task's time this is; zero means "now"
 * @property isRepeat true when this is a repeat of one already shown
 * @property bring the task's steps not ticked yet: the things to have ready
 * @property snoozeMinutes the length of the one-tap snooze
 * @property timerSeconds set when the reminder carries a timer, which the notification offers to start
 */
data class ReminderNotice(
    val reminderId: ReminderId,
    val taskId: TaskId?,
    val noteId: NoteId? = null,
    val title: String,
    val category: ReminderCategory,
    val settings: CategorySettings,
    val style: ReminderStyle,
    val toneUri: String?,
    val leadMinutes: Int = 0,
    val isRepeat: Boolean = false,
    val bring: List<String> = emptyList(),
    val snoozeMinutes: Int,
    val timerSeconds: Int? = null,
)
