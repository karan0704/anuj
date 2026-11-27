package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.AttachmentFileStore
import com.karan.anuj.core.domain.task.CreateTaskUseCase
import com.karan.anuj.core.domain.task.IdGenerator
import com.karan.anuj.core.domain.task.TagId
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
 * @property colorIndex a place in the tag palette, drawn as a soft tint behind the note; null for no colour
 * @property archivedAt when it was put away; an archived note is kept but not listed with the others
 * @property labels the labels it carries; they are the same labels as the tags on tasks
 * @property locked its words are shown only after the phone's fingerprint or screen lock
 */
data class KeptNote(
    val id: NoteId,
    val title: String,
    val text: String,
    val taskId: TaskId? = null,
    val pinned: Boolean = false,
    val colorIndex: Int? = null,
    val archivedAt: Long? = null,
    val labels: Set<TagId> = emptySet(),
    val locked: Boolean = false,
    val stamps: RecordStamps,
) {
    /** What the list shows for it: its title, or failing that the first line that says something. */
    val heading: String get() = title.ifBlank { text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }.trim()

    val isArchived: Boolean get() = archivedAt != null
}

/** How the notes under the pinned ones are arranged. */
enum class NoteOrder { EDITED, CREATED, NAME }

/**
 * Which notes are shown. Empty sets mean no limit; a note passes when it
 * carries any one of [labels] and has any one of [colours].
 *
 * @property archived true to show the archived notes instead of the others
 */
data class NoteFilter(
    val labels: Set<TagId> = emptySet(),
    val colours: Set<Int> = emptySet(),
    val archived: Boolean = false,
) {
    val isEmpty: Boolean get() = labels.isEmpty() && colours.isEmpty() && !archived

    fun passes(note: KeptNote): Boolean =
        note.isArchived == archived &&
            (labels.isEmpty() || note.labels.any { it in labels }) &&
            (colours.isEmpty() || note.colorIndex in colours)
}

/**
 * The notes to show: those passing [filter] and containing [query] in their
 * title or text (all of them when it is blank), pinned ones first, the rest
 * by [order].
 */
fun List<KeptNote>.arranged(query: String, order: NoteOrder, filter: NoteFilter = NoteFilter()): List<KeptNote> {
    val wanted = query.trim()
    val found = filter { note ->
        filter.passes(note) &&
            (wanted.isEmpty() || note.title.contains(wanted, ignoreCase = true) || (!note.locked && note.text.contains(wanted, ignoreCase = true)))
    }
    val byOrder: Comparator<KeptNote> = when (order) {
        NoteOrder.EDITED -> compareByDescending { it.stamps.updatedAt }
        NoteOrder.CREATED -> compareByDescending { it.stamps.createdAt }
        NoteOrder.NAME -> compareBy { it.heading.lowercase() }
    }
    return found.sortedWith(compareByDescending<KeptNote> { it.pinned }.then(byOrder))
}

/**
 * How the Notes tab was last left: its order, and cards in a grid or rows
 * in a list. The grid is the default, as in the notes apps.
 */
data class NotePreferences(val order: NoteOrder = NoteOrder.EDITED, val grid: Boolean = true, val keys: NoteKeys = NoteKeys.ALL)

/**
 * What the pad of editing keys over a note shows: [ALL] is one row of
 * formatting keys with a Keys button that opens the cursor keys under it,
 * [FORMATTING] is that row alone, and [OFF] is no pad at all.
 */
enum class NoteKeys { ALL, FORMATTING, OFF }

interface NotePreferencesRepository {
    val preferences: Flow<NotePreferences>

    suspend fun setOrder(order: NoteOrder)

    suspend fun setGrid(grid: Boolean)

    suspend fun setKeys(keys: NoteKeys)
}

class NotePreferencesUseCase @Inject constructor(private val repository: NotePreferencesRepository) {
    fun observe(): Flow<NotePreferences> = repository.preferences

    suspend fun setOrder(order: NoteOrder) = repository.setOrder(order)

    suspend fun setGrid(grid: Boolean) = repository.setGrid(grid)

    suspend fun setKeys(keys: NoteKeys) = repository.setKeys(keys)
}

interface KeptNoteRepository {
    /** Notes that are not deleted, with their labels, the most recently changed first. */
    fun observe(): Flow<List<KeptNote>>

    suspend fun get(id: NoteId): KeptNote?

    /** Stores the note's own fields; its labels are stored by [setLabels]. */
    suspend fun save(note: KeptNote)

    /** Replaces the whole set of labels the note carries. */
    suspend fun setLabels(id: NoteId, labels: Set<TagId>)

    /** Notes in the trash, the most recently deleted first. */
    fun observeTrash(): Flow<List<KeptNote>>

    suspend fun getTrash(): List<KeptNote>

    /** Removes notes for good, with their labels. Only ever on the user's word, or by the trash setting they chose. */
    suspend fun deleteForever(ids: Collection<NoteId>)
}

/**
 * Notes in the trash: listed, brought back, or removed for good. A deleted
 * note stays here until the user empties the trash, or until the days
 * chosen in Settings, Storage have passed (by default, never).
 */
class NoteTrashUseCase @Inject constructor(
    private val notes: KeptNoteRepository,
    private val attachments: NoteAttachmentRepository,
    private val files: AttachmentFileStore,
) {
    fun observe(): Flow<List<KeptNote>> = notes.observeTrash()

    /** The notes go for good, and with them their photos, drawings and recordings on disk. */
    suspend fun deleteForever(ids: Collection<NoteId>) {
        if (ids.isEmpty()) return
        val kept = attachments.allOf(ids).map { it.fileName }
        notes.deleteForever(ids)
        if (kept.isNotEmpty()) files.delete(kept)
    }

    suspend fun empty() = deleteForever(notes.getTrash().map { it.id })

    /** Removes for good the notes deleted before [cutoff]. */
    suspend fun emptyDeletedBefore(cutoff: Long) =
        deleteForever(notes.getTrash().filter { (it.stamps.deletedAt ?: cutoff) < cutoff }.map { it.id })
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
     * @param keepEmpty true to store a new note with no words, because a photo or drawing is being kept with it
     * @return the id it is stored under, or null when nothing was stored
     */
    suspend operator fun invoke(id: NoteId?, title: String, text: String, keepEmpty: Boolean = false): NoteId? {
        val now = time.nowMillis()
        val existing = id?.let { notes.get(it) }
        if (existing == null) {
            if (title.isBlank() && text.isBlank() && !keepEmpty) return null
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

/**
 * Changes made to several notes at once, from a selection, or to one from
 * its own screen. Pinning, colour, labels and archiving are not edits of the
 * words, so a note keeps its place among the last edited.
 */
class ChangeNotesUseCase @Inject constructor(
    private val notes: KeptNoteRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /** The rows stay in the database, marked deleted, like every other record. */
    suspend fun delete(ids: Collection<NoteId>) = each(ids) { it.copy(stamps = it.stamps.deleted(time.nowMillis())) }

    /** Brings back notes deleted a moment ago, for the Undo that follows a delete. */
    suspend fun restore(ids: Collection<NoteId>) = each(ids) {
        if (it.stamps.isDeleted) it.copy(stamps = it.stamps.restored(time.nowMillis())) else it
    }

    suspend fun pin(ids: Collection<NoteId>, pinned: Boolean) = each(ids) { it.copy(pinned = pinned) }

    suspend fun colour(ids: Collection<NoteId>, colorIndex: Int?) = each(ids) { it.copy(colorIndex = colorIndex) }

    suspend fun lock(ids: Collection<NoteId>, locked: Boolean) = each(ids) { it.copy(locked = locked) }

    suspend fun archive(ids: Collection<NoteId>, archived: Boolean) = each(ids) {
        it.copy(archivedAt = if (archived) it.archivedAt ?: time.nowMillis() else null)
    }

    /**
     * A copy of the note: the same words, colour and labels, made now, not
     * pinned and not archived. The copy keeps no tie to a task.
     *
     * @return the copy's id, or null when the note is gone
     */
    suspend fun duplicate(id: NoteId): NoteId? {
        val note = notes.get(id) ?: return null
        val copy = note.copy(id = NoteId(ids.newId()), taskId = null, pinned = false, archivedAt = null, stamps = RecordStamps.created(time.nowMillis()))
        notes.save(copy)
        if (note.labels.isNotEmpty()) notes.setLabels(copy.id, note.labels)
        return copy.id
    }

    /** Puts [label] on every note in [ids], or takes it off every one. */
    suspend fun label(ids: Collection<NoteId>, label: TagId, on: Boolean) {
        ids.forEach { id ->
            val note = notes.get(id) ?: return@forEach
            val changed = if (on) note.labels + label else note.labels - label
            if (changed != note.labels) notes.setLabels(id, changed)
        }
    }

    private suspend fun each(ids: Collection<NoteId>, change: (KeptNote) -> KeptNote) {
        ids.forEach { id ->
            val note = notes.get(id) ?: return@forEach
            val changed = change(note)
            if (changed != note) notes.save(changed)
        }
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
