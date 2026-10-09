package com.karan.anuj.core.data.track

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.karan.anuj.core.data.db.StampColumns
import com.karan.anuj.core.data.di.IoDispatcher
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackRepository
import com.karan.anuj.core.domain.track.Tracker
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

/** One thing recorded for a tracker: a number or some words, and the moment. */
@Serializable
@Entity(tableName = "track_entry", indices = [Index("at")])
data class TrackEntryEntity(
    @PrimaryKey val id: String,
    val tracker: String,
    val amount: Double? = null,
    val text: String = "",
    val at: Long,
    @Embedded val stamps: StampColumns,
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM track_entry WHERE at >= :from AND at < :until AND deletedAt IS NULL ORDER BY at DESC")
    fun observeBetween(from: Long, until: Long): Flow<List<TrackEntryEntity>>

    @Query("SELECT * FROM track_entry WHERE id = :id")
    suspend fun get(id: String): TrackEntryEntity?

    @Upsert
    suspend fun upsert(entry: TrackEntryEntity)
}

/** An entry for a tracker this version of the app does not know is passed over, not lost: its row stays. */
private fun TrackEntryEntity.toDomain(): TrackEntry? =
    Tracker.named(tracker)?.let { TrackEntry(id, it, amount, text, at, stamps.toDomain()) }

private fun TrackEntry.toEntity() = TrackEntryEntity(id, tracker.key, amount, text, at, StampColumns.from(stamps))

/** The DAO is taken lazily and only touched on the IO dispatcher, because the first use opens the encrypted database. */
class RoomTrackRepository @Inject constructor(
    private val dao: Lazy<TrackDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : TrackRepository {

    override fun observeBetween(fromMillis: Long, untilMillis: Long): Flow<List<TrackEntry>> =
        flow {
            emitAll(dao.get().observeBetween(fromMillis, untilMillis).map { rows -> rows.mapNotNull {
                it.toDomain()
            } })
        }.flowOn(io)

    override suspend fun get(id: String): TrackEntry? = withContext(io) { dao.get().get(id)?.toDomain() }

    override suspend fun save(entry: TrackEntry) = withContext(io) { dao.get().upsert(entry.toEntity()) }
}
