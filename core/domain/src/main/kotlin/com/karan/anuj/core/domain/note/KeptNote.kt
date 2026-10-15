package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.CreateTaskUseCase
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.task.TaskDraft
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.time.TimeSource
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

@JvmInline
value class NoteId(val value: String)

/**
 * A note that stands on its own, as opposed to the dated remarks kept on a
 * task.
 *
 * @property title what it is listed under; the first line of the text when none was given
 * @property taskId the task made from this note, once one has been
 * @property pinned kept at the top of the list
 */
data class KeptNote(
    val id: NoteId,
    val title: String,
    val text: String,
    val taskId: TaskId? = null,
    val pinned: Boolean = false,
    val stamps: RecordStamps,
) {
    /** What the list shows for it: its title, or failing that the first line that says something. */
    val heading: String get() = title.ifBlank { text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }.trim()
}

/** How the notes under the pinned ones are arranged. */
enum class NoteOrder { NEWEST, NAME }

/**
 * The notes to show: those containing [query] in their title or text (all
 * of them when it is blank), pinned ones first, the rest by [order].
 */
fun List<KeptNote>.arranged(query: String, order: NoteOrder): List<KeptNote> {
    val wanted = query.trim()
    val found = if (wanted.isEmpty()) {
        this
    } else {
        filter {
            it.title.contains(wanted, ignoreCase = true) || it.text.contains(wanted, ignoreCase = true)
        }
    }
    val byOrder: Comparator<KeptNote> = when (order) {
        NoteOrder.NEWEST -> compareByDescending { it.stamps.updatedAt }
        NoteOrder.NAME -> compareBy { it.heading.lowercase() }
    }
    return found.sortedWith(compareByDescending<KeptNote> { it.pinned }.then(byOrder))
}

interface KeptNoteRepository {
    /** Notes that are not deleted, the most recently changed first. */
    fun observe(): Flow<List<KeptNote>>

    suspend fun get(id: NoteId): KeptNote?

    suspend fun save(note: KeptNote)
}

class ObserveNotesUseCase @Inject constructor(private val notes: KeptNoteRepository) {
    operator fun invoke(): Flow<List<KeptNote>> = notes.observe()
}

class GetNoteUseCase @Inject constructor(private val notes: KeptNoteRepository) {
    suspend operator fun invoke(id: NoteId): KeptNote? = notes.get(id)
}

class SaveNoteUseCase @Inject constructor(
    private val notes: KeptNoteRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /**
     * Writes what was typed. A note that was never given a title or any text
     * is not created, so opening the editor and going back leaves nothing
     * behind.
     *
     * @param id the note being edited, or null for a new one
     * @return the id it is stored under, or null when nothing was stored
     */
    suspend operator fun invoke(id: NoteId?, title: String, text: String): NoteId? {
        val now = time.nowMillis()
        val existing = id?.let { notes.get(it) }
        if (existing == null) {
            if (title.isBlank() && text.isBlank()) return null
            val created = KeptNote(NoteId(ids.newId()), title.trim(), text, stamps = RecordStamps.created(now))
            notes.save(created)
            return created.id
        }
        if (existing.title != title.trim() || existing.text != text) {
            notes.save(existing.copy(title = title.trim(), text = text, stamps = existing.stamps.touched(now)))
        }
        return existing.id
    }
}

class DeleteNoteUseCase @Inject constructor(
    private val notes: KeptNoteRepository,
    private val time: TimeSource,
) {
    /** The row stays in the database, marked deleted, like every other record. */
    suspend operator fun invoke(id: NoteId) {
        val note = notes.get(id) ?: return
        notes.save(note.copy(stamps = note.stamps.deleted(time.nowMillis())))
    }
}

class RestoreNoteUseCase @Inject constructor(
    private val notes: KeptNoteRepository,
    private val time: TimeSource,
) {
    /** Brings back a note deleted a moment ago, for the Undo that follows a delete. */
    suspend operator fun invoke(id: NoteId) {
        val note = notes.get(id) ?: return
        if (note.stamps.isDeleted) notes.save(note.copy(stamps = note.stamps.restored(time.nowMillis())))
    }
}

class PinNoteUseCase @Inject constructor(private val notes: KeptNoteRepository) {
    /** Pinning is not an edit of the note, so its place among the newest does not change. */
    suspend operator fun invoke(id: NoteId, pinned: Boolean) {
        val note = notes.get(id) ?: return
        if (note.pinned != pinned) notes.save(note.copy(pinned = pinned))
    }
}

class MakeTaskFromNoteUseCase @Inject constructor(
    private val notes: KeptNoteRepository,
    private val createTask: CreateTaskUseCase,
    private val time: TimeSource,
) {
    /**
     * Makes a task due today out of a note: the heading is its name and the
     * text its description. The note is kept and remembers the task.
     *
     * @return the new task's id, or null when the note has nothing to name a task with
     */
    suspend operator fun invoke(id: NoteId, today: LocalDate): TaskId? {
        val note = notes.get(id) ?: return null
        val task = createTask(TaskDraft(name = note.heading, description = note.text, dueDate = today), today) ?: return null
        notes.save(note.copy(taskId = task.id, stamps = note.stamps.touched(time.nowMillis())))
        return task.id
    }
}
