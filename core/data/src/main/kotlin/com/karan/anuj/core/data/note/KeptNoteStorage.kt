package com.karan.anuj.core.data.note

import com.karan.anuj.core.domain.note.NoteKeys
import com.karan.anuj.core.domain.place.PlaceMoment
import com.karan.anuj.core.domain.place.PlaceId
import com.karan.anuj.core.domain.place.NotePlaceRepository
import com.karan.anuj.core.domain.place.NotePlace
import com.karan.anuj.core.domain.note.NoteVersionRepository
import com.karan.anuj.core.domain.note.NoteVersion
import com.karan.anuj.core.data.db.PlaceEntity
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.karan.anuj.core.data.db.StampColumns
import com.karan.anuj.core.data.db.TagEntity
import com.karan.anuj.core.data.di.IoDispatcher
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.NoteAttachment
import com.karan.anuj.core.domain.note.NoteAttachmentRepository
import com.karan.anuj.core.domain.note.NoteFileKind
import com.karan.anuj.core.domain.note.KeptNoteRepository
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.NoteOrder
import com.karan.anuj.core.domain.note.NotePreferences
import com.karan.anuj.core.domain.note.NotePreferencesRepository
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.domain.task.TaskId
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/**
 * A note that stands on its own. The task made from it is remembered by id
 * only, with no tie between the tables, so that removing the task for good
 * leaves the note as it is.
 */
@Serializable
@Entity(tableName = "kept_note", indices = [Index("updatedAt")])
data class KeptNoteEntity(
    @PrimaryKey val id: String,
    val title: String = "",
    val text: String = "",
    val taskId: String? = null,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
    val colorIndex: Int? = null,
    val archivedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val locked: Boolean = false,
    @Embedded val stamps: StampColumns,
)

/**
 * Which labels a note carries; the labels are the tags of tasks. Like
 * `task_tag`, these rows are replaced as a set and carry no created /
 * updated / deleted columns of their own.
 */
@Serializable
@Entity(
    tableName = "kept_note_tag",
    primaryKeys = ["noteId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = KeptNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
            deferred = true,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
            deferred = true,
        ),
    ],
    indices = [Index("tagId")],
)
data class KeptNoteTagEntity(
    val noteId: String,
    val tagId: String,
)

/** A photo, drawing or recording kept with a note; the file itself is in the attachment folder. */
@Serializable
@Entity(
    tableName = "kept_note_attachment",
    foreignKeys = [
        ForeignKey(
            entity = KeptNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
            deferred = true,
        ),
    ],
    indices = [Index("noteId")],
)
data class KeptNoteAttachmentEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val kind: String,
    val fileName: String,
    val lengthMillis: Long? = null,
    @Embedded val stamps: StampColumns,
)

/** A note tied to a saved place, brought up on arriving there or on leaving. One place a note. */
@Serializable
@Entity(
    tableName = "note_place",
    foreignKeys = [
        ForeignKey(entity = KeptNoteEntity::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE, deferred = true),
        ForeignKey(entity = PlaceEntity::class, parentColumns = ["id"], childColumns = ["placeId"], onDelete = ForeignKey.CASCADE, deferred = true),
    ],
    indices = [Index("placeId")],
)
data class NotePlaceEntity(
    @PrimaryKey val noteId: String,
    val placeId: String,
    val moment: String,
)

/** An earlier form of a note's words. */
@Serializable
@Entity(
    tableName = "kept_note_version",
    foreignKeys = [
        ForeignKey(entity = KeptNoteEntity::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE, deferred = true),
    ],
    indices = [Index("noteId")],
)
data class KeptNoteVersionEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val title: String,
    val text: String,
    @Embedded val stamps: StampColumns,
)

@Dao
abstract class KeptNoteDao {
    @Query("SELECT * FROM note_place WHERE noteId = :noteId")
    abstract fun observeNotePlace(noteId: String): Flow<NotePlaceEntity?>

    @Upsert
    abstract suspend fun upsertNotePlace(row: NotePlaceEntity)

    @Query("DELETE FROM note_place WHERE noteId = :noteId")
    abstract suspend fun clearNotePlace(noteId: String)

    @Query("SELECT * FROM note_place WHERE placeId = :placeId")
    abstract suspend fun noteTiesOf(placeId: String): List<NotePlaceEntity>

    @Query("SELECT * FROM kept_note_version WHERE noteId = :noteId AND deletedAt IS NULL ORDER BY updatedAt DESC")
    abstract fun observeVersions(noteId: String): Flow<List<KeptNoteVersionEntity>>

    @Upsert
    abstract suspend fun upsertVersion(row: KeptNoteVersionEntity)

    @Query("SELECT * FROM kept_note_attachment WHERE noteId = :noteId AND deletedAt IS NULL ORDER BY createdAt")
    abstract fun observeAttachments(noteId: String): Flow<List<KeptNoteAttachmentEntity>>

    @Query("SELECT * FROM kept_note_attachment WHERE noteId IN (:noteIds)")
    abstract suspend fun attachmentsOf(noteIds: List<String>): List<KeptNoteAttachmentEntity>

    @Upsert
    abstract suspend fun upsertAttachment(row: KeptNoteAttachmentEntity)

    @Query("SELECT * FROM kept_note WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    abstract fun observe(): Flow<List<KeptNoteEntity>>

    @Query("SELECT * FROM kept_note_tag")
    abstract fun observeLabels(): Flow<List<KeptNoteTagEntity>>

    @Query("SELECT * FROM kept_note WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    abstract fun observeTrash(): Flow<List<KeptNoteEntity>>

    @Query("SELECT * FROM kept_note WHERE deletedAt IS NOT NULL")
    abstract suspend fun getTrash(): List<KeptNoteEntity>

    /** Their label rows go with them, through the foreign key. */
    @Query("DELETE FROM kept_note WHERE id IN (:ids)")
    abstract suspend fun deleteForever(ids: List<String>)

    @Query("SELECT * FROM kept_note WHERE id = :id")
    abstract suspend fun get(id: String): KeptNoteEntity?

    @Query("SELECT tagId FROM kept_note_tag WHERE noteId = :id")
    abstract suspend fun labelsOf(id: String): List<String>

    @Upsert
    abstract suspend fun upsert(note: KeptNoteEntity)

    @Query("DELETE FROM kept_note_tag WHERE noteId = :id")
    abstract suspend fun clearLabels(id: String)

    @Insert
    abstract suspend fun insertLabels(rows: List<KeptNoteTagEntity>)

    @Transaction
    open suspend fun replaceLabels(id: String, tagIds: Collection<String>) {
        clearLabels(id)
        insertLabels(tagIds.map { KeptNoteTagEntity(id, it) })
    }
}

private fun KeptNoteEntity.toDomain(labels: Set<TagId>) =
    KeptNote(NoteId(id), title, text, taskId?.let(::TaskId), pinned, colorIndex, archivedAt, labels, locked, stamps.toDomain())

private fun KeptNote.toEntity() =
    KeptNoteEntity(id.value, title, text, taskId?.value, pinned, colorIndex, archivedAt, locked, StampColumns.from(stamps))

/** The DAO is taken lazily and only touched on the IO dispatcher, because the first use opens the encrypted database. */
class RoomKeptNoteRepository @Inject constructor(
    private val dao: Lazy<KeptNoteDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : KeptNoteRepository {

    override fun observe(): Flow<List<KeptNote>> = flow {
        val notes = dao.get().observe()
        val labels = dao.get().observeLabels().map { rows -> rows.groupBy({ it.noteId }, { TagId(it.tagId) }) }
        emitAll(combine(notes, labels) { rows, byNote -> rows.map { it.toDomain(byNote[it.id].orEmpty().toSet()) } })
    }.flowOn(io)

    override suspend fun get(id: NoteId): KeptNote? = withContext(io) {
        dao.get().get(id.value)?.toDomain(dao.get().labelsOf(id.value).map(::TagId).toSet())
    }

    override suspend fun save(note: KeptNote) = withContext(io) { dao.get().upsert(note.toEntity()) }

    override suspend fun setLabels(id: NoteId, labels: Set<TagId>) = withContext(io) {
        dao.get().replaceLabels(id.value, labels.map { it.value })
    }

    /** A note in the trash is shown by its words alone, so its labels are not read. */
    override fun observeTrash(): Flow<List<KeptNote>> =
        flow { emitAll(dao.get().observeTrash().map { rows -> rows.map { it.toDomain(emptySet()) } }) }.flowOn(io)

    override suspend fun getTrash(): List<KeptNote> = withContext(io) { dao.get().getTrash().map { it.toDomain(emptySet()) } }

    override suspend fun deleteForever(ids: Collection<NoteId>) = withContext(io) {
        if (ids.isNotEmpty()) dao.get().deleteForever(ids.map { it.value })
    }
}

private fun KeptNoteAttachmentEntity.toDomain() = NoteAttachment(
    id = id,
    noteId = NoteId(noteId),
    /** A kind this version does not know is shown as a photo rather than lost. */
    kind = NoteFileKind.entries.firstOrNull { it.name == kind } ?: NoteFileKind.PHOTO,
    fileName = fileName,
    lengthMillis = lengthMillis,
    stamps = stamps.toDomain(),
)

private fun NoteAttachment.toEntity() =
    KeptNoteAttachmentEntity(id, noteId.value, kind.name, fileName, lengthMillis, StampColumns.from(stamps))

class RoomNoteAttachmentRepository @Inject constructor(
    private val dao: Lazy<KeptNoteDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : NoteAttachmentRepository {

    override fun observe(noteId: NoteId): Flow<List<NoteAttachment>> =
        flow { emitAll(dao.get().observeAttachments(noteId.value).map { rows -> rows.map { it.toDomain() } }) }.flowOn(io)

    override suspend fun allOf(noteIds: Collection<NoteId>): List<NoteAttachment> = withContext(io) {
        dao.get().attachmentsOf(noteIds.map { it.value }).map { it.toDomain() }
    }

    override suspend fun save(attachment: NoteAttachment) = withContext(io) { dao.get().upsertAttachment(attachment.toEntity()) }
}

private fun NotePlaceEntity.toDomain(): NotePlace? {
    val moment = PlaceMoment.entries.firstOrNull { it.name == moment } ?: return null
    return NotePlace(NoteId(noteId), PlaceId(placeId), moment)
}

class RoomNotePlaceRepository @Inject constructor(
    private val dao: Lazy<KeptNoteDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : NotePlaceRepository {

    override fun observeNotePlace(noteId: NoteId): Flow<NotePlace?> =
        flow { emitAll(dao.get().observeNotePlace(noteId.value).map { it?.toDomain() }) }.flowOn(io)

    override suspend fun setNotePlace(noteId: NoteId, tie: NotePlace?) = withContext(io) {
        if (tie == null) {
            dao.get().clearNotePlace(noteId.value)
        } else {
            dao.get().upsertNotePlace(NotePlaceEntity(noteId.value, tie.placeId.value, tie.moment.name))
        }
    }

    override suspend fun noteTiesOf(placeId: PlaceId): List<NotePlace> = withContext(io) {
        dao.get().noteTiesOf(placeId.value).mapNotNull { it.toDomain() }
    }
}

class RoomNoteVersionRepository @Inject constructor(
    private val dao: Lazy<KeptNoteDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : NoteVersionRepository {

    override fun observe(noteId: NoteId): Flow<List<NoteVersion>> = flow {
        emitAll(dao.get().observeVersions(noteId.value).map { rows -> rows.map { NoteVersion(it.id, NoteId(it.noteId), it.title, it.text, it.stamps.toDomain()) } })
    }.flowOn(io)

    override suspend fun save(version: NoteVersion) = withContext(io) {
        dao.get().upsertVersion(KeptNoteVersionEntity(version.id, version.noteId.value, version.title, version.text, StampColumns.from(version.stamps)))
    }
}

private val Context.notePreferencesStore: DataStore<Preferences> by preferencesDataStore(name = "note_preferences")

/** How the Notes tab was last left, in a small file of its own. */
@Singleton
class DataStoreNotePreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : NotePreferencesRepository {

    override val preferences: Flow<NotePreferences> = context.notePreferencesStore.data
        .map { prefs ->
            val defaults = NotePreferences()
            NotePreferences(
                /** Stored by name; a name this version does not know falls back to the default. */
                order = NoteOrder.entries.firstOrNull { it.name == prefs[ORDER] } ?: defaults.order,
                grid = prefs[GRID] ?: defaults.grid,
                keys = NoteKeys.entries.firstOrNull { it.name == prefs[KEYS] } ?: defaults.keys,
            )
        }
        .distinctUntilChanged()

    override suspend fun setOrder(order: NoteOrder) {
        context.notePreferencesStore.edit { it[ORDER] = order.name }
    }

    override suspend fun setGrid(grid: Boolean) {
        context.notePreferencesStore.edit { it[GRID] = grid }
    }

    override suspend fun setKeys(keys: NoteKeys) {
        context.notePreferencesStore.edit { it[KEYS] = keys.name }
    }

    private companion object {
        val ORDER = stringPreferencesKey("order")
        val GRID = booleanPreferencesKey("grid")
        val KEYS = stringPreferencesKey("keys")
    }
}
