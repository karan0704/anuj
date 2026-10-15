package com.karan.anuj.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.karan.anuj.core.data.note.KeptNoteAttachmentEntity
import com.karan.anuj.core.data.note.KeptNoteEntity
import com.karan.anuj.core.data.note.KeptNoteVersionEntity
import com.karan.anuj.core.data.note.NotePlaceEntity
import com.karan.anuj.core.data.note.KeptNoteTagEntity
import com.karan.anuj.core.data.track.TrackEntryEntity
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

/**
 * Every row of every table, in the shape a backup file stores them.
 *
 * Each list has a default so a backup written before a table existed still
 * reads: the missing table simply comes back empty.
 *
 * @property schemaVersion the database version the rows were read from
 */
@Serializable
data class DatabaseSnapshot(
    val schemaVersion: Int,
    val tasks: List<TaskEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val taskTags: List<TaskTagEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val occurrences: List<TaskOccurrenceEntity> = emptyList(),
    val changeHistory: List<ChangeHistoryEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val reminderEvents: List<ReminderEventEntity> = emptyList(),
    val places: List<PlaceEntity> = emptyList(),
    val placeVisits: List<PlaceVisitEntity> = emptyList(),
    val taskPlaces: List<TaskPlaceEntity> = emptyList(),
    val screenClips: List<ScreenClipEntity> = emptyList(),
    val clipActions: List<ClipActionEntity> = emptyList(),
    val keptNotes: List<KeptNoteEntity> = emptyList(),
    val keptNoteTags: List<KeptNoteTagEntity> = emptyList(),
    val keptNoteAttachments: List<KeptNoteAttachmentEntity> = emptyList(),
    val notePlaces: List<NotePlaceEntity> = emptyList(),
    val keptNoteVersions: List<KeptNoteVersionEntity> = emptyList(),
    val trackEntries: List<TrackEntryEntity> = emptyList(),
)

/**
 * How a [DatabaseSnapshot] is written to and read from a backup file.
 *
 * Reading is lenient on purpose: a column added by a newer version is
 * skipped, and a column this version added since the backup was made takes
 * its default, so an older backup keeps restoring as the app grows.
 */
@OptIn(ExperimentalSerializationApi::class)
object SnapshotFormat {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    /** Writes straight to the stream, so a large database is never held in memory as one string. */
    fun write(snapshot: DatabaseSnapshot, output: OutputStream) = json.encodeToStream(snapshot, output)

    fun read(input: InputStream): DatabaseSnapshot = json.decodeFromStream(input)
}

/** Reads and replaces the whole database at once, for backup and restore. */
@Dao
abstract class SnapshotDao {

    @Query("SELECT * FROM task")
    abstract suspend fun tasks(): List<TaskEntity>

    @Query("SELECT * FROM note")
    abstract suspend fun notes(): List<NoteEntity>

    @Query("SELECT * FROM tag")
    abstract suspend fun tags(): List<TagEntity>

    @Query("SELECT * FROM task_tag")
    abstract suspend fun taskTags(): List<TaskTagEntity>

    @Query("SELECT * FROM attachment")
    abstract suspend fun attachments(): List<AttachmentEntity>

    @Query("SELECT * FROM task_occurrence")
    abstract suspend fun occurrences(): List<TaskOccurrenceEntity>

    @Query("SELECT * FROM change_history")
    abstract suspend fun changeHistory(): List<ChangeHistoryEntity>

    @Query("SELECT * FROM reminder")
    abstract suspend fun reminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminder_event")
    abstract suspend fun reminderEvents(): List<ReminderEventEntity>

    @Query("SELECT * FROM place")
    abstract suspend fun places(): List<PlaceEntity>

    @Query("SELECT * FROM place_visit")
    abstract suspend fun placeVisits(): List<PlaceVisitEntity>

    @Query("SELECT * FROM task_place")
    abstract suspend fun taskPlaces(): List<TaskPlaceEntity>

    @Query("SELECT * FROM screen_clip")
    abstract suspend fun screenClips(): List<ScreenClipEntity>

    @Query("SELECT * FROM clip_action")
    abstract suspend fun clipActions(): List<ClipActionEntity>

    @Query("SELECT * FROM kept_note")
    abstract suspend fun keptNotes(): List<KeptNoteEntity>

    @Query("SELECT * FROM kept_note_tag")
    abstract suspend fun keptNoteTags(): List<KeptNoteTagEntity>

    @Query("SELECT * FROM kept_note_attachment")
    abstract suspend fun keptNoteAttachments(): List<KeptNoteAttachmentEntity>

    @Query("SELECT * FROM note_place")
    abstract suspend fun notePlaces(): List<NotePlaceEntity>

    @Query("SELECT * FROM kept_note_version")
    abstract suspend fun keptNoteVersions(): List<KeptNoteVersionEntity>

    @Query("SELECT * FROM track_entry")
    abstract suspend fun trackEntries(): List<TrackEntryEntity>

    @Insert abstract suspend fun insertTasks(rows: List<TaskEntity>)

    @Insert abstract suspend fun insertNotes(rows: List<NoteEntity>)

    @Insert abstract suspend fun insertTags(rows: List<TagEntity>)

    @Insert abstract suspend fun insertTaskTags(rows: List<TaskTagEntity>)

    @Insert abstract suspend fun insertAttachments(rows: List<AttachmentEntity>)

    @Insert abstract suspend fun insertOccurrences(rows: List<TaskOccurrenceEntity>)

    @Insert abstract suspend fun insertChangeHistory(rows: List<ChangeHistoryEntity>)

    @Insert abstract suspend fun insertReminders(rows: List<ReminderEntity>)

    @Insert abstract suspend fun insertReminderEvents(rows: List<ReminderEventEntity>)

    @Insert abstract suspend fun insertPlaces(rows: List<PlaceEntity>)

    @Insert abstract suspend fun insertPlaceVisits(rows: List<PlaceVisitEntity>)

    @Insert abstract suspend fun insertTaskPlaces(rows: List<TaskPlaceEntity>)

    @Insert abstract suspend fun insertScreenClips(rows: List<ScreenClipEntity>)

    @Insert abstract suspend fun insertClipActions(rows: List<ClipActionEntity>)

    @Insert abstract suspend fun insertKeptNotes(rows: List<KeptNoteEntity>)

    @Insert abstract suspend fun insertKeptNoteTags(rows: List<KeptNoteTagEntity>)

    @Insert abstract suspend fun insertKeptNoteAttachments(rows: List<KeptNoteAttachmentEntity>)

    @Insert abstract suspend fun insertNotePlaces(rows: List<NotePlaceEntity>)

    @Insert abstract suspend fun insertKeptNoteVersions(rows: List<KeptNoteVersionEntity>)

    @Insert abstract suspend fun insertTrackEntries(rows: List<TrackEntryEntity>)

    @Query("DELETE FROM task")
    abstract suspend fun clearTasks()

    @Query("DELETE FROM tag")
    abstract suspend fun clearTags()

    @Query("DELETE FROM change_history")
    abstract suspend fun clearChangeHistory()

    @Query("DELETE FROM reminder")
    abstract suspend fun clearReminders()

    @Query("DELETE FROM reminder_event")
    abstract suspend fun clearReminderEvents()

    @Query("DELETE FROM place")
    abstract suspend fun clearPlaces()

    @Query("DELETE FROM screen_clip")
    abstract suspend fun clearScreenClips()

    @Query("DELETE FROM clip_action")
    abstract suspend fun clearClipActions()

    @Query("DELETE FROM kept_note")
    abstract suspend fun clearKeptNotes()

    @Query("DELETE FROM track_entry")
    abstract suspend fun clearTrackEntries()

    /** All tables are read inside one transaction so the copy is of a single moment. */
    @Transaction
    open suspend fun read(schemaVersion: Int): DatabaseSnapshot = DatabaseSnapshot(
        schemaVersion = schemaVersion,
        tasks = tasks(),
        notes = notes(),
        tags = tags(),
        taskTags = taskTags(),
        attachments = attachments(),
        occurrences = occurrences(),
        changeHistory = changeHistory(),
        reminders = reminders(),
        reminderEvents = reminderEvents(),
        places = places(),
        placeVisits = placeVisits(),
        taskPlaces = taskPlaces(),
        screenClips = screenClips(),
        clipActions = clipActions(),
        keptNotes = keptNotes(),
        keptNoteTags = keptNoteTags(),
        keptNoteAttachments = keptNoteAttachments(),
        notePlaces = notePlaces(),
        keptNoteVersions = keptNoteVersions(),
        trackEntries = trackEntries(),
    )

    /**
     * Empties the database and fills it from [snapshot] as one step: if any
     * row fails to insert, nothing is changed and the old data is still there.
     *
     * Deleting tasks and tags removes everything hanging off them (steps,
     * notes, photos, rounds, tag links, a task's reminders) through the
     * foreign keys. Reminders that stand on their own and the reminder log
     * hang off nothing, so they are cleared by name; so are places, which
     * take their visits and their ties to tasks with them, and the text
     * kept from other screens with its buttons, the notes that stand
     * on their own (with their labels and files), and the daily records of tracked things.
     */
    @Transaction
    open suspend fun replaceWith(snapshot: DatabaseSnapshot) {
        clearTasks()
        clearTags()
        clearChangeHistory()
        clearReminders()
        clearReminderEvents()
        clearPlaces()
        clearScreenClips()
        clearClipActions()
        clearKeptNotes()
        clearTrackEntries()

        insertTags(snapshot.tags)
        insertTasks(snapshot.tasks)
        insertNotes(snapshot.notes)
        insertTaskTags(snapshot.taskTags)
        insertAttachments(snapshot.attachments)
        insertOccurrences(snapshot.occurrences)
        insertChangeHistory(snapshot.changeHistory)
        insertReminders(snapshot.reminders)
        insertReminderEvents(snapshot.reminderEvents)
        insertPlaces(snapshot.places)
        insertPlaceVisits(snapshot.placeVisits)
        insertTaskPlaces(snapshot.taskPlaces)
        insertScreenClips(snapshot.screenClips)
        insertClipActions(snapshot.clipActions)
        insertKeptNotes(snapshot.keptNotes)
        insertKeptNoteTags(snapshot.keptNoteTags)
        insertKeptNoteAttachments(snapshot.keptNoteAttachments)
        insertKeptNoteVersions(snapshot.keptNoteVersions)
        insertTrackEntries(snapshot.trackEntries)
        /** After both notes and places are back, since a tie needs both. */
        insertNotePlaces(snapshot.notePlaces)
    }
}
