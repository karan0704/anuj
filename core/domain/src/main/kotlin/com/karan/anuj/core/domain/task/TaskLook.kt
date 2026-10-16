package com.karan.anuj.core.domain.task

/** What a swipe across a task row does. */
enum class SwipeAction { DONE, TOMORROW, PICK_DAY, DELETE, NOTHING }

/** The parts a task's screen can show, in the order the user put them. Neighbouring chip parts share one line of chips. */
enum class DetailPart(val isChip: Boolean) {
    DESCRIPTION(false),
    WHEN(true),
    REPEAT(true),
    PRIORITY(true),
    TAGS(true),
    REMINDER_AND_PLACE(false),
    STEPS(false),
}

/** The parts of the Tasks tab that can be hidden. */
enum class TasksSection { OVERDUE, LATER, DONE }

/** How the tasks under "Later" are gathered. */
enum class TaskGroup { NONE, DAY, PRIORITY, TAG }

/**
 * How the Tasks screens look and behave, all of it the user's to change.
 *
 * @property parts the task screen's parts in order; a part left out of the list is hidden
 * @property newTaskToday a new task starts on today; otherwise it has no day until one is picked
 * @property compact rows are drawn closer together
 */
data class TaskLook(
    val swipeRight: SwipeAction = SwipeAction.DONE,
    val swipeLeft: SwipeAction = SwipeAction.TOMORROW,
    val parts: List<DetailPart> = DetailPart.entries,
    val hiddenSections: Set<TasksSection> = emptySet(),
    val newTaskToday: Boolean = false,
    val compact: Boolean = false,
    val tickSound: Boolean = false,
    val tickVibrate: Boolean = true,
    val group: TaskGroup = TaskGroup.NONE,
) {
    companion object {
        /**
         * Stored as one line of fields split by "|": swipes, shown parts in
         * order, hidden sections, then the switches and the grouping. A field
         * this version cannot read keeps its usual value.
         */
        fun encode(look: TaskLook): String = with(look) {
            listOf(
                swipeRight.name,
                swipeLeft.name,
                parts.joinToString(",") { it.name },
                hiddenSections.joinToString(",") { it.name },
                newTaskToday.bit,
                compact.bit,
                tickSound.bit,
                tickVibrate.bit,
                group.name,
            ).joinToString("|")
        }

        fun decode(text: String?): TaskLook {
            val usual = TaskLook()
            val f = text?.split("|") ?: return usual
            fun <T : Enum<T>> named(values: Array<T>, at: Int, fallback: T): T = values.firstOrNull { it.name == f.getOrNull(at) } ?: fallback
            fun bit(at: Int, fallback: Boolean): Boolean = f.getOrNull(at)?.let { it == "1" } ?: fallback
            return TaskLook(
                swipeRight = named(SwipeAction.entries.toTypedArray(), 0, usual.swipeRight),
                swipeLeft = named(SwipeAction.entries.toTypedArray(), 1, usual.swipeLeft),
                parts = f.getOrNull(2)?.let { list -> list.split(",").mapNotNull { name -> DetailPart.entries.firstOrNull { it.name == name } }.distinct() }
                    ?: usual.parts,
                hiddenSections = f.getOrNull(3)?.split(",")?.mapNotNull { name -> TasksSection.entries.firstOrNull { it.name == name } }?.toSet()
                    ?: usual.hiddenSections,
                newTaskToday = bit(4, usual.newTaskToday),
                compact = bit(5, usual.compact),
                tickSound = bit(6, usual.tickSound),
                tickVibrate = bit(7, usual.tickVibrate),
                group = named(TaskGroup.entries.toTypedArray(), 8, usual.group),
            )
        }

        private val Boolean.bit: String get() = if (this) "1" else "0"
    }
}
