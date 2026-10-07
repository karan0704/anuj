package com.karan.anuj.core.data.note

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.karan.anuj.core.data.db.StampColumns
import com.karan.anuj.core.data.di.IoDispatcher
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.KeptNoteRepository
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.task.TaskId
import dagger.Lazy
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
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
    @Embedded val stamps: StampColumns,
)

@Dao
interface KeptNoteDao {
    @Query("SELECT * FROM kept_note WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observe(): Flow<List<KeptNoteEntity>>

    @Query("SELECT * FROM kept_note WHERE id = :id")
    suspend fun get(id: String): KeptNoteEntity?

    @Upsert
    suspend fun upsert(note: KeptNoteEntity)
}

private fun KeptNoteEntity.toDomain() = KeptNote(NoteId(id), title, text, taskId?.let(::TaskId), pinned, stamps.toDomain())

private fun KeptNote.toEntity() = KeptNoteEntity(id.value, title, text, taskId?.value, pinned, StampColumns.from(stamps))

/** The DAO is taken lazily and only touched on the IO dispatcher, because the first use opens the encrypted database. */
class RoomKeptNoteRepository @Inject constructor(
    private val dao: Lazy<KeptNoteDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : KeptNoteRepository {

    override fun observe(): Flow<List<KeptNote>> =
        flow { emitAll(dao.get().observe().map { rows -> rows.map { it.toDomain() } }) }.flowOn(io)

    override suspend fun get(id: NoteId): KeptNote? = withContext(io) { dao.get().get(id.value)?.toDomain() }

    override suspend fun save(note: KeptNote) = withContext(io) { dao.get().upsert(note.toEntity()) }
}
