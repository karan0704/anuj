package com.karan.anuj.core.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Text taken from another app's screen and kept, with the app it came from. */
@Serializable
@Entity(tableName = "screen_clip", indices = [Index("createdAt")])
data class ScreenClipEntity(
    @PrimaryKey val id: String,
    val title: String,
    val text: String,
    val sourceApp: String = "",
    val sourcePackage: String = "",
    @Embedded val stamps: StampColumns,
)

/** One button offered under selected text. There is one row per kind, so the kind is the key. */
@Serializable
@Entity(tableName = "clip_action")
data class ClipActionEntity(
    @PrimaryKey val kind: String,
    val enabled: Boolean = true,
    val position: Int,
    val address: String = "",
    @Embedded val stamps: StampColumns,
)

@Dao
interface ScreenTextDao {
    @Query("SELECT * FROM screen_clip WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeClips(): Flow<List<ScreenClipEntity>>

    @Query("SELECT * FROM screen_clip WHERE id = :id")
    suspend fun clip(id: String): ScreenClipEntity?

    @Upsert
    suspend fun upsertClip(clip: ScreenClipEntity)

    @Query("SELECT * FROM clip_action")
    fun observeActions(): Flow<List<ClipActionEntity>>

    @Query("SELECT * FROM clip_action")
    suspend fun actions(): List<ClipActionEntity>

    @Upsert
    suspend fun upsertActions(actions: List<ClipActionEntity>)
}
