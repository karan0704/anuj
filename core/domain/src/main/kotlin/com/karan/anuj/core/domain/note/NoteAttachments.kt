package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.AttachmentFileStore
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.time.TimeSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** What a file kept with a note is. */
enum class NoteFileKind(val extension: String) {
    PHOTO("jpg"),
    DRAWING("png"),
    RECORDING("m4a"),
}

/**
 * A photo, drawing or voice recording kept with a note. The file lives in
 * the app's own attachment folder with the photos of tasks, so a backup
 * takes it along.
 *
 * @property lengthMillis how long a recording plays; null for a picture
 */
data class NoteAttachment(
    val id: String,
    val noteId: NoteId,
    val kind: NoteFileKind,
    val fileName: String,
    val lengthMillis: Long? = null,
    val stamps: RecordStamps,
)

interface NoteAttachmentRepository {
    /** The note's files that are not removed, oldest first. */
    fun observe(noteId: NoteId): Flow<List<NoteAttachment>>

    /** Every file of these notes, removed or not, for deleting them with the notes for good. */
    suspend fun allOf(noteIds: Collection<NoteId>): List<NoteAttachment>

    suspend fun save(attachment: NoteAttachment)
}

/**
 * The files of one note: adding a photo (taken or picked), a drawing or a
 * recording, and taking one off again. Taking one off only marks it, so it
 * can be undone; the file goes when its note is deleted for good.
 */
class NoteAttachmentsUseCase @Inject constructor(
    private val attachments: NoteAttachmentRepository,
    private val files: AttachmentFileStore,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    fun observe(noteId: NoteId): Flow<List<NoteAttachment>> = attachments.observe(noteId)

    /** Copies a picked picture into the app and keeps it with the note. */
    suspend fun addPicked(noteId: NoteId, sourceUri: String) = attach(noteId, NoteFileKind.PHOTO, files.importFrom(sourceUri))

    /**
     * Makes the empty file a camera, the drawing pad or the recorder will fill.
     * @return the file's name and the address another app (the camera) can write it through
     */
    suspend fun reserve(kind: NoteFileKind): Pair<String, String> {
        val fileName = files.reserve(kind.extension)
        return fileName to files.shareableUriFor(fileName)
    }

    /** The file was filled, so it is kept with the note; or it was not (cancelled), so it is thrown away. */
    suspend fun finish(noteId: NoteId, kind: NoteFileKind, fileName: String, kept: Boolean, lengthMillis: Long? = null) {
        if (kept) attach(noteId, kind, fileName, lengthMillis) else files.delete(listOf(fileName))
    }

    suspend fun remove(attachment: NoteAttachment) = attachments.save(attachment.copy(stamps = attachment.stamps.deleted(time.nowMillis())))

    suspend fun restore(attachment: NoteAttachment) = attachments.save(attachment.copy(stamps = attachment.stamps.restored(time.nowMillis())))

    /**
     * A drawing drawn on again is kept in a new file, so no picture shown
     * from the old one is mistaken for it; the old file goes.
     */
    suspend fun redrawn(attachment: NoteAttachment, newFileName: String) {
        attachments.save(attachment.copy(fileName = newFileName, stamps = attachment.stamps.touched(time.nowMillis())))
        files.delete(listOf(attachment.fileName))
    }

    fun pathOf(fileName: String): String = files.pathOf(fileName)

    private suspend fun attach(noteId: NoteId, kind: NoteFileKind, fileName: String, lengthMillis: Long? = null) {
        attachments.save(NoteAttachment(ids.newId(), noteId, kind, fileName, lengthMillis, RecordStamps.created(time.nowMillis())))
    }
}
