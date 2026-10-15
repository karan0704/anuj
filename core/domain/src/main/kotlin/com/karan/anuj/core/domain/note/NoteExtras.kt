package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.place.NotePlace
import com.karan.anuj.core.domain.place.NotePlaceRepository
import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.reminder.Reminder
import com.karan.anuj.core.domain.reminder.ReminderCategory
import com.karan.anuj.core.domain.reminder.ReminderId
import com.karan.anuj.core.domain.reminder.ReminderRepository
import com.karan.anuj.core.domain.reminder.ReminderSchedule
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.time.TimeSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * An earlier form of a note's words, kept when a changed note was left, so
 * it can be read again and brought back.
 *
 * @property stamps createdAt is when this form was written, not when it was kept
 */
data class NoteVersion(
    val id: String,
    val noteId: NoteId,
    val title: String,
    val text: String,
    val stamps: RecordStamps,
)

interface NoteVersionRepository {
    /** The note's earlier forms, the newest first. */
    fun observe(noteId: NoteId): Flow<List<NoteVersion>>

    suspend fun save(version: NoteVersion)
}

/**
 * The history of a note's words. A form is kept each time a note is left
 * after its words changed, not on every key, so the list reads as visits.
 * Every form is kept; nothing here removes one.
 */
class NoteVersionsUseCase @Inject constructor(
    private val versions: NoteVersionRepository,
    private val notes: KeptNoteRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    fun observe(noteId: NoteId): Flow<List<NoteVersion>> = versions.observe(noteId)

    /**
     * Keeps the words the note had when it was opened, now that they have changed.
     *
     * @param writtenAt when those words were last saved
     */
    suspend fun keep(noteId: NoteId, title: String, text: String, writtenAt: Long) {
        val now = time.nowMillis()
        versions.save(NoteVersion(ids.newId(), noteId, title, text, RecordStamps(createdAt = writtenAt, updatedAt = now)))
    }

    /** Puts [version]'s words back on the note; the words it has now are kept as a version first, so nothing is lost. */
    suspend fun bringBack(version: NoteVersion) {
        val note = notes.get(version.noteId) ?: return
        keep(note.id, note.title, note.text, note.stamps.updatedAt)
        notes.save(note.copy(title = version.title, text = version.text, stamps = note.stamps.touched(time.nowMillis())))
    }
}

/**
 * A note's reminders: once at a time, or on arriving at or leaving a saved
 * place. A time reminder is an ordinary one-off reminder of the Tasks kind,
 * so quiet hours, calm mode and the daily limit apply to it, and tapping it
 * opens the note.
 */
class NoteRemindersUseCase @Inject constructor(
    private val reminders: ReminderRepository,
    private val notePlaces: NotePlaceRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /** The note's time reminders that are not cancelled, the soonest first. */
    fun observeTimes(noteId: NoteId): Flow<List<Reminder>> = reminders.observeStanding().map { all ->
        all.filter { it.noteId == noteId && it.schedule is ReminderSchedule.Once }
            .sortedBy { (it.schedule as ReminderSchedule.Once).at }
    }

    suspend fun remindAt(noteId: NoteId, title: String, at: Long) {
        reminders.save(
            listOf(
                Reminder(
                    id = ReminderId(ids.newId()),
                    noteId = noteId,
                    title = title,
                    schedule = ReminderSchedule.Once(at),
                    category = ReminderCategory.TASK,
                    stamps = RecordStamps.created(time.nowMillis()),
                ),
            ),
        )
    }

    suspend fun cancel(reminder: Reminder) {
        reminders.save(listOf(reminder.copy(stamps = reminder.stamps.deleted(time.nowMillis()))))
    }

    fun observePlace(noteId: NoteId): Flow<NotePlace?> = notePlaces.observeNotePlace(noteId)

    /** Ties the note to a place, or unties it with null. */
    suspend fun tiePlace(noteId: NoteId, tie: NotePlace?) = notePlaces.setNotePlace(noteId, tie)
}
