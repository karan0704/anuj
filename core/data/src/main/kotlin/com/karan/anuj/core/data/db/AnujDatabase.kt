package com.karan.anuj.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.karan.anuj.core.data.note.KeptNoteDao
import com.karan.anuj.core.data.note.KeptNoteAttachmentEntity
import com.karan.anuj.core.data.note.KeptNoteEntity
import com.karan.anuj.core.data.note.KeptNoteVersionEntity
import com.karan.anuj.core.data.note.NotePlaceEntity
import com.karan.anuj.core.data.note.KeptNoteTagEntity
import com.karan.anuj.core.data.track.TrackDao
import com.karan.anuj.core.data.track.TrackEntryEntity

/**
 * The app's single database. Any change to an entity here needs a new version
 * number and a migration; the exported schema under `core/data/schemas` shows
 * what each version looked like.
 */
@Database(
    entities = [
        ChangeHistoryEntity::class,
        TaskEntity::class,
        NoteEntity::class,
        TagEntity::class,
        TaskTagEntity::class,
        AttachmentEntity::class,
        TaskOccurrenceEntity::class,
        TaskFtsEntity::class,
        NoteFtsEntity::class,
        ReminderEntity::class,
        ReminderEventEntity::class,
        PlaceEntity::class,
        PlaceVisitEntity::class,
        TaskPlaceEntity::class,
        ScreenClipEntity::class,
        ClipActionEntity::class,
        KeptNoteEntity::class,
        KeptNoteTagEntity::class,
        KeptNoteAttachmentEntity::class,
        NotePlaceEntity::class,
        KeptNoteVersionEntity::class,
        TrackEntryEntity::class,
    ],
    version = AnujDatabase.VERSION,
    exportSchema = true,
)
abstract class AnujDatabase : RoomDatabase() {
    abstract fun changeHistoryDao(): ChangeHistoryDao
    abstract fun taskDao(): TaskDao
    abstract fun noteDao(): NoteDao
    abstract fun tagDao(): TagDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun snapshotDao(): SnapshotDao
    abstract fun reminderDao(): ReminderDao
    abstract fun placeDao(): PlaceDao
    abstract fun screenTextDao(): ScreenTextDao
    abstract fun keptNoteDao(): KeptNoteDao
    abstract fun trackDao(): TrackDao

    companion object {
        const val FILE_NAME = "anuj.db"
        const val VERSION = 15
    }
}
