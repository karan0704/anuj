package com.karan.anuj.core.domain.screentext

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.time.TimeSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** The longest a title made from the text's first line is allowed to be. */
private const val TITLE_LENGTH = 60

/** The first line of [text] that says something, cut to a length that fits a list row. */
fun titleOf(text: String): String =
    text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty().take(TITLE_LENGTH)

class SaveClipUseCase @Inject constructor(
    private val clips: ScreenClipRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /** @return the kept clip, or null when there was no text to keep */
    suspend operator fun invoke(taken: TakenText): ScreenClip? {
        val text = taken.text.trim()
        if (text.isEmpty()) return null
        val clip =
            ScreenClip(ClipId(ids.newId()), titleOf(text), text, taken.source, RecordStamps.created(time.nowMillis()))
        clips.save(clip)
        return clip
    }
}

class ObserveClipsUseCase @Inject constructor(
    private val clips: ScreenClipRepository,
) {
    operator fun invoke(): Flow<List<ScreenClip>> = clips.observe()
}

class RenameClipUseCase @Inject constructor(
    private val clips: ScreenClipRepository,
    private val time: TimeSource,
) {
    /** A blank title is not taken: the clip goes back to being listed under its first line. */
    suspend operator fun invoke(id: ClipId, title: String) {
        val clip = clips.get(id) ?: return
        val named = title.trim().ifEmpty { titleOf(clip.text) }
        if (named != clip.title) clips.save(clip.copy(title = named, stamps = clip.stamps.touched(time.nowMillis())))
    }
}

class DeleteClipUseCase @Inject constructor(
    private val clips: ScreenClipRepository,
    private val time: TimeSource,
) {
    /** The row stays in the database, marked deleted, like every other record. */
    suspend operator fun invoke(id: ClipId) {
        val clip = clips.get(id) ?: return
        clips.save(clip.copy(stamps = clip.stamps.deleted(time.nowMillis())))
    }
}

/** The buttons offered under selected text: reading them in order, and switching one on or off. */
class ClipActionsUseCase @Inject constructor(
    private val actions: ClipActionRepository,
    private val time: TimeSource,
) {
    /** The first read writes the starting buttons, so from then on the stored rows are the only list there is. */
    fun observe(): Flow<List<ClipAction>> = flow {
        if (actions.getAll().isEmpty()) actions.save(ClipAction.defaults(time.nowMillis()))
        emitAll(actions.observe().map { stored -> stored.sortedBy { it.position } })
    }

    suspend fun setEnabled(kind: ClipActionKind, enabled: Boolean) {
        val action = actions.getAll().firstOrNull { it.kind == kind } ?: return
        if (action.enabled != enabled) {
            actions.save(listOf(action.copy(enabled = enabled, stamps = action.stamps.touched(time.nowMillis()))))
        }
    }
}
