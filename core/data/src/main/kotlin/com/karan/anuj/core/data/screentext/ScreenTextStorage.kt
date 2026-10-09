package com.karan.anuj.core.data.screentext

import com.karan.anuj.core.data.db.ClipActionEntity
import com.karan.anuj.core.data.db.ScreenClipEntity
import com.karan.anuj.core.data.db.ScreenTextDao
import com.karan.anuj.core.data.db.StampColumns
import com.karan.anuj.core.data.di.IoDispatcher
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.ClipActionKind
import com.karan.anuj.core.domain.screentext.ClipActionRepository
import com.karan.anuj.core.domain.screentext.ClipId
import com.karan.anuj.core.domain.screentext.ClipSource
import com.karan.anuj.core.domain.screentext.ScreenClip
import com.karan.anuj.core.domain.screentext.ScreenClipRepository
import dagger.Lazy
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private fun ScreenClipEntity.toDomain() =
    ScreenClip(ClipId(id), title, text, ClipSource(sourceApp, sourcePackage), stamps.toDomain())

private fun ScreenClip.toEntity() =
    ScreenClipEntity(id.value, title, text, source.appName, source.packageName, StampColumns.from(stamps))

/** A kind saved by a newer version of the app has no button here, so its row is passed over. */
private fun ClipActionEntity.toDomain(): ClipAction? {
    val kind = ClipActionKind.entries.firstOrNull { it.name == kind } ?: return null
    return ClipAction(kind, enabled, position, address, stamps.toDomain())
}

private fun ClipAction.toEntity() = ClipActionEntity(kind.name, enabled, position, address, StampColumns.from(stamps))

/** The DAO is taken lazily and only touched on the IO dispatcher, because the first use opens the encrypted database. */
class RoomScreenClipRepository @Inject constructor(
    private val dao: Lazy<ScreenTextDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ScreenClipRepository {

    override fun observe(): Flow<List<ScreenClip>> =
        flow { emitAll(dao.get().observeClips().map { rows -> rows.map { it.toDomain() } }) }.flowOn(io)

    override suspend fun get(id: ClipId): ScreenClip? = withContext(io) { dao.get().clip(id.value)?.toDomain() }

    override suspend fun save(clip: ScreenClip) = withContext(io) { dao.get().upsertClip(clip.toEntity()) }
}

class RoomClipActionRepository @Inject constructor(
    private val dao: Lazy<ScreenTextDao>,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ClipActionRepository {

    override fun observe(): Flow<List<ClipAction>> =
        flow { emitAll(dao.get().observeActions().map { rows -> rows.mapNotNull { it.toDomain() } }) }.flowOn(io)

    override suspend fun getAll(): List<ClipAction> = withContext(io) { dao.get().actions().mapNotNull { it.toDomain() } }

    override suspend fun save(actions: List<ClipAction>) = withContext(io) {
        dao.get().upsertActions(actions.map { it.toEntity() })
    }
}
