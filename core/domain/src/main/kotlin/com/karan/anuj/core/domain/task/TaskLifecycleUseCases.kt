package com.karan.anuj.core.domain.task

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.time.TimeSource
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class CreateTaskUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /**
     * @param today used as the day of a task given a time or a rhythm but no
     * date: a rhythm needs a day to start from, and "at 6" with no day means
     * today, or it would never remind and never reach the timeline
     * @return the new task, or null when the name is blank
     */
    suspend operator fun invoke(draft: TaskDraft, today: LocalDate): Task? {
        val name = draft.name.trim()
        if (name.isEmpty()) return null

        val task = Task(
            id = TaskId(ids.newId()),
            parentId = draft.parentId,
            name = name,
            description = draft.description.trim(),
            dueDate = draft.dueDate ?: today.takeIf { draft.repetition != null || draft.dueTime != null },
            dueTime = draft.dueTime,
            repetition = draft.repetition,
            daysOff = draft.daysOff,
            priority = draft.priority,
            energy = draft.energy,
            estimatedMinutes = draft.estimatedMinutes,
            carryOver = draft.carryOver,
            tagIds = draft.tagIds,
            stamps = RecordStamps.created(time.nowMillis()),
        )
        tasks.save(listOf(task))
        return task
    }
}

class UpdateTaskUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val editor: TaskEditor,
) {
    /**
     * Applies [change] to the task as it is stored right now, not to a copy
     * a screen has been holding, so two quick edits cannot overwrite each
     * other. A blank name is refused and the old one kept.
     */
    suspend operator fun invoke(id: TaskId, change: (Task) -> Task) {
        val before = tasks.get(id) ?: return
        val changed = change(before)
        /** A repeating task always needs a day; removing the date from one would stop it silently. */
        val dueDate = changed.dueDate ?: before.dueDate.takeIf { changed.repetition != null }
        val after = changed.copy(
            id = before.id,
            name = changed.name.trim().ifEmpty { before.name },
            dueDate = dueDate,
            /** A time is a time on its day; with the day taken away it would be kept for nothing. */
            dueTime = changed.dueTime.takeIf { dueDate != null },
        )
        editor.apply(listOf(before to after))
    }
}

/** Everything a completion changed, so "Undo" can put it back exactly. */
data class CompletionUndo(
    val tasks: List<Task>,
    val occurrenceId: String?,
)

class CompleteTaskUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val editor: TaskEditor,
    private val ids: IdGenerator,
) {
    /**
     * Marks a task done.
     *
     * A one-off task is closed together with every open sub-task beneath it:
     * ticking the parent means the whole thing is finished.
     *
     * A repeating task is never closed. The round is recorded as done and the
     * task moves to its next due day with its steps reopened.
     *
     * @return what to hand to [UndoCompletionUseCase], or null if the task
     * does not exist or is already closed
     */
    suspend operator fun invoke(id: TaskId, today: LocalDate): CompletionUndo? {
        val subtree = tasks.getSubtree(id).filterNot { it.stamps.isDeleted }
        val task = subtree.firstOrNull { it.id == id } ?: return null
        if (!task.isOpen) return null
        val now = editor.now()

        val rule = task.repetition
        val due = task.dueDate
        if (rule != null && due != null) {
            val occurrence = TaskOccurrence(ids.newId(), task.id, due, OccurrenceOutcome.DONE, now)
            val next = RepetitionCalculator.nextAfter(rule, due, today, task.daysOff)
            val roundsSoFar = tasks.observeOccurrencesOf(task.id).first().size + 1
            tasks.addOccurrence(occurrence)
            /** The last round of a repeat that ends: the task is finished for good, like a one-off. */
            if (!rule.end.allows(next, roundsSoFar)) {
                val closing = subtree.filter { it.isOpen }
                editor.apply(closing.map { it to it.copy(completedAt = now) }, now)
                return CompletionUndo(tasks = closing, occurrenceId = occurrence.id)
            }
            val before = editor.startNewRound(task, subtree, next, now)
            return CompletionUndo(before, occurrence.id)
        }

        val closing = subtree.filter { it.isOpen }
        editor.apply(closing.map { it to it.copy(completedAt = now) }, now)
        return CompletionUndo(tasks = closing, occurrenceId = null)
    }
}

class UndoCompletionUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val editor: TaskEditor,
) {
    suspend operator fun invoke(undo: CompletionUndo) {
        val now = editor.now()
        val changes = undo.tasks.mapNotNull { before -> tasks.get(before.id)?.let { current -> current to before } }
        editor.apply(changes, now)
        undo.occurrenceId?.let { tasks.removeOccurrence(it) }
    }
}

/**
 * Puts a finished or missed one-off task back on the list, and with it the
 * steps that were closed by finishing it. Those are told apart by their
 * moment: ticking a task closes its open steps in the same instant, while a
 * step ticked by hand earlier has a moment of its own and stays done.
 */
class ReopenTaskUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val editor: TaskEditor,
) {
    suspend operator fun invoke(id: TaskId) {
        val subtree = tasks.getSubtree(id).filterNot { it.stamps.isDeleted }
        val task = subtree.firstOrNull { it.id == id } ?: return
        val closedWithIt = task.completedAt?.let { moment -> subtree.filter { it.id != id && it.completedAt == moment } }.orEmpty()
        editor.apply((listOf(task) + closedWithIt).map { it to it.copy(completedAt = null, missedAt = null) })
    }
}

class MoveTaskToDayUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val editor: TaskEditor,
) {
    /**
     * @param date the new day, or null to take the date away
     * @param countsAsCarry true when the task is being pushed back because it
     * was not done, which is what the carry count keeps track of
     */
    suspend operator fun invoke(id: TaskId, date: LocalDate?, countsAsCarry: Boolean) {
        val task = tasks.get(id) ?: return
        /** A repeating task cannot be left without a day, so taking the date away is ignored for it. */
        if (date == null && task.repetition != null) return
        editor.apply(
            listOf(
                task to task.copy(
                    dueDate = date,
                    dueTime = task.dueTime.takeIf { date != null },
                    missedAt = null,
                    carryCount = if (countsAsCarry) task.carryCount + 1 else task.carryCount,
                ),
            ),
        )
    }
}

class DuplicateTaskUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {
    /**
     * Copies a task with every step beneath it. The copy starts fresh:
     * nothing done, never carried.
     *
     * @return the id of the copy, or null if the task does not exist
     */
    suspend operator fun invoke(id: TaskId, nameOfCopy: (String) -> String): TaskId? {
        val subtree = tasks.getSubtree(id).filterNot { it.stamps.isDeleted }
        if (subtree.none { it.id == id }) return null
        val now = time.nowMillis()
        val newIds = subtree.associate { it.id to TaskId(ids.newId()) }

        val copies = orderedParentsFirst(subtree, rootId = id).map { original ->
            original.copy(
                id = newIds.getValue(original.id),
                parentId = if (original.id == id) original.parentId else original.parentId?.let(newIds::get),
                name = if (original.id == id) nameOfCopy(original.name) else original.name,
                carryCount = 0,
                completedAt = null,
                missedAt = null,
                /** The copy of the task itself is a new line among its neighbours; its steps keep their order. */
                position = if (original.id == id) 0 else original.position,
                stamps = RecordStamps.created(now),
            )
        }
        tasks.save(copies)
        return newIds.getValue(id)
    }
}

class MoveTaskUnderUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val editor: TaskEditor,
) {
    /** The tasks this one could be put under: every open task but itself and what is already beneath it, by name. */
    suspend fun choices(id: TaskId): List<Task> {
        val beneath = tasks.getSubtree(id).mapTo(HashSet()) { it.id }
        return tasks.getOpen().filter { it.id !in beneath }.sortedBy { it.name.lowercase() }
    }

    /**
     * Makes the task a step of [parent], or a task of its own when [parent]
     * is null. Everything beneath it moves with it. Putting a task under
     * itself or under one of its own steps is refused, since the tree would
     * then have no top. It arrives as never placed, so it goes after the
     * steps already put in order there.
     *
     * A task made its own that has no day is a thought again, and is found
     * in the Inbox until it is given one.
     */
    suspend operator fun invoke(id: TaskId, parent: TaskId?) {
        val subtree = tasks.getSubtree(id)
        val task = subtree.firstOrNull { it.id == id } ?: return
        if (parent != null && (subtree.any { it.id == parent } || tasks.get(parent) == null)) return
        editor.apply(listOf(task to task.copy(parentId = parent, position = 0)))
    }
}

class ReorderStepsUseCase @Inject constructor(
    private val tasks: TaskRepository,
    private val time: TimeSource,
) {
    /**
     * Puts the steps of one task in the order given. Every step named gets
     * its place, so the whole list is then in the user's order and none of
     * it is left to priority or age.
     *
     * It is saved without a line in the change history: the history says
     * what was changed about a task, and where it stands in a list is not
     * something about the task.
     *
     * @param inOrder the ids of the steps, first to last; an id that is not a task is passed over
     */
    suspend operator fun invoke(inOrder: List<TaskId>) {
        val now = time.nowMillis()
        val moved = inOrder.mapNotNull { tasks.get(it) }.mapIndexedNotNull { index, step ->
            step.takeIf { it.position != index + 1 }?.copy(position = index + 1, stamps = step.stamps.touched(now))
        }
        if (moved.isNotEmpty()) tasks.save(moved)
    }
}

/** Storage needs a parent saved before its children; this lists a subtree in that order. */
internal fun orderedParentsFirst(subtree: List<Task>, rootId: TaskId): List<Task> {
    val childrenOf = subtree.groupBy { it.parentId }
    val ordered = ArrayList<Task>(subtree.size)
    val queue = ArrayDeque(subtree.filter { it.id == rootId })
    val seen = HashSet<TaskId>()
    while (queue.isNotEmpty()) {
        val task = queue.removeFirst()
        if (!seen.add(task.id)) continue
        ordered += task
        queue.addAll(childrenOf[task.id].orEmpty())
    }
    return ordered
}
