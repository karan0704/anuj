package com.karan.anuj.core.domain.task

import java.time.LocalDate
import java.time.LocalTime

/** One visible row of the task tree. [depth] is 0 for a top-level task. */
data class TaskNode(
    val task: Task,
    val depth: Int,
    val hasChildren: Boolean,
    val expanded: Boolean,
)

object TaskTree {

    /**
     * Tasks the user has put in an order of their own come first, in that
     * order, and stay there when ticked: a list arranged by hand is read top
     * to bottom, and a line that left its place on being done would break it.
     * The rest follow: open ones first, then by priority, then oldest first
     * so the order does not jump around.
     */
    val treeOrder: Comparator<Task> =
        compareBy<Task> { if (it.position > 0) it.position else Int.MAX_VALUE }
            .thenBy { it.position == 0 && !it.isOpen }
            .thenByDescending { it.priority.ordinal }
            .thenBy { it.stamps.createdAt }
            .thenBy { it.id.value }

    /**
     * The order the user chose for tasks that stand on their own. Finished
     * ones come last in every order, and where two tasks tie, the usual
     * order decides.
     */
    fun orderOf(sort: TaskSort): Comparator<Task> = when (sort) {
        TaskSort.PRIORITY -> treeOrder
        TaskSort.DAY ->
            compareBy<Task> { !it.isOpen }.thenBy { it.dueDate ?: LocalDate.MAX }.thenBy { it.dueTime ?: LocalTime.MAX }.then(treeOrder)
        TaskSort.NAME -> compareBy<Task> { !it.isOpen }.thenBy { it.name.lowercase() }.then(treeOrder)
        TaskSort.NEWEST -> compareBy<Task> { !it.isOpen }.thenByDescending { it.stamps.createdAt }.then(treeOrder)
    }

    /** Timed tasks in clock order, then untimed ones, each group by priority. */
    val dayOrder: Comparator<Task> =
        compareBy<Task> { it.dueTime == null }
            .thenBy { it.dueTime }
            .thenByDescending { it.priority.ordinal }
            .thenBy { it.stamps.createdAt }
            .thenBy { it.id.value }

    /**
     * Turns a flat list of tasks into the rows to draw, top to bottom:
     * each task followed by its children, but only where the parent is in
     * [expanded].
     *
     * A task whose parent is not in [tasks] (filtered out, or finished and
     * hidden) is shown at the top level rather than disappearing.
     *
     * @param topOrder the order of the tasks at the top level; steps under a task are always in [treeOrder]
     */
    fun flatten(tasks: List<Task>, expanded: Set<TaskId>, topOrder: Comparator<Task> = treeOrder): List<TaskNode> {
        val ids = tasks.mapTo(HashSet()) { it.id }
        val childrenOf = tasks
            .filter { it.parentId != null && it.parentId in ids }
            .groupBy { it.parentId }
        val roots = tasks.filter { it.parentId == null || it.parentId !in ids }

        val rows = ArrayList<TaskNode>(tasks.size)
        val visited = HashSet<TaskId>()

        fun add(task: Task, depth: Int) {
            /** Guards against a parent loop in damaged data; each task is drawn once. */
            if (!visited.add(task.id)) return
            val children = childrenOf[task.id].orEmpty()
            val isExpanded = task.id in expanded
            rows += TaskNode(task, depth, hasChildren = children.isNotEmpty(), expanded = isExpanded)
            if (isExpanded) children.sortedWith(treeOrder).forEach { add(it, depth + 1) }
        }

        roots.sortedWith(topOrder).forEach { add(it, 0) }
        return rows
    }

    /** The chain of parents above [task], nearest first. */
    fun ancestorsOf(task: Task, byId: Map<TaskId, Task>): List<Task> {
        val chain = mutableListOf<Task>()
        val seen = mutableSetOf(task.id)
        var parent = task.parentId?.let(byId::get)
        while (parent != null && seen.add(parent.id)) {
            chain += parent
            parent = parent.parentId?.let(byId::get)
        }
        return chain
    }
}
