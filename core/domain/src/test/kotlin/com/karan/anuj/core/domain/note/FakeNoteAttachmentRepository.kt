package com.karan.anuj.core.domain.note

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Note files kept in memory, for tests. */
class FakeNoteAttachmentRepository : NoteAttachmentRepository {
    val rows = MutableStateFlow<List<NoteAttachment>>(emptyList())

    override fun observe(noteId: NoteId): Flow<List<NoteAttachment>> =
        rows.map { all -> all.filter { it.noteId == noteId && !it.stamps.isDeleted } }

    override suspend fun allOf(noteIds: Collection<NoteId>): List<NoteAttachment> = rows.value.filter { it.noteId in noteIds }

    override suspend fun save(attachment: NoteAttachment) {
        rows.value = rows.value.filter { it.id != attachment.id } + attachment
    }
}
