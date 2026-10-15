package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.FakeFileStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTrashTest {

    private val notes = FakeKeptNoteRepository()
    private val attachments = FakeNoteAttachmentRepository()
    private val files = FakeFileStore()
    private val trash = NoteTrashUseCase(notes, attachments, files)

    @Test
    fun `a note deleted for good takes its files with it, and only its own`() = runTest {
        val gone = NoteId("gone")
        val kept = NoteId("kept")
        notes.notes.value = listOf(
            KeptNote(gone, "a", "", stamps = RecordStamps(0, 0, deletedAt = 5)),
            KeptNote(kept, "b", "", stamps = RecordStamps(0, 0)),
        )
        attachments.save(NoteAttachment("1", gone, NoteFileKind.PHOTO, "gone.jpg", stamps = RecordStamps(0, 0)))
        attachments.save(NoteAttachment("2", kept, NoteFileKind.RECORDING, "kept.m4a", 1_000, RecordStamps(0, 0)))

        trash.empty()

        assertEquals(listOf("kept"), notes.notes.value.map { it.id.value })
        assertEquals(listOf("gone.jpg"), files.deleted)
        assertTrue("kept.m4a" !in files.deleted)
    }
}
