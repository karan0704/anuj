package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.task.TagId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Notes kept in memory, for tests. */
class FakeKeptNoteRepository : KeptNoteRepository {
    val notes = MutableStateFlow<List<KeptNote>>(emptyList())

    override fun observe(): Flow<List<KeptNote>> = notes.map { all -> all.filter { !it.stamps.isDeleted } }

    override suspend fun get(id: NoteId): KeptNote? = notes.value.firstOrNull { it.id == id }

    override suspend fun save(note: KeptNote) {
        val labels = get(note.id)?.labels ?: note.labels
        notes.value = notes.value.filter { it.id != note.id } + note.copy(labels = labels)
    }

    override suspend fun setLabels(id: NoteId, labels: Set<TagId>) {
        notes.value = notes.value.map { if (it.id == id) it.copy(labels = labels) else it }
    }

    override fun observeTrash(): Flow<List<KeptNote>> = notes.map { all -> all.filter { it.stamps.isDeleted } }

    override suspend fun getTrash(): List<KeptNote> = notes.value.filter { it.stamps.isDeleted }

    override suspend fun deleteForever(ids: Collection<NoteId>) {
        notes.value = notes.value.filter { it.id !in ids }
    }
}
