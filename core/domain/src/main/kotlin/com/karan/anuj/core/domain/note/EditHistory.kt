package com.karan.anuj.core.domain.note

/**
 * Undo and redo for something being written. Each [record] keeps the state
 * as it was before a change; typing that follows quickly on the last change
 * joins it, so one undo takes back a burst of typing and not one letter.
 *
 * @param joinWithinMillis changes this close together are undone as one
 * @param limit how many steps back are kept; the oldest go first
 */
class EditHistory<T>(private val joinWithinMillis: Long = JOIN_WITHIN_MILLIS, private val limit: Int = LIMIT) {

    private val back = ArrayDeque<T>()
    private val forward = ArrayDeque<T>()
    private var lastAt = Long.MIN_VALUE / 2

    val canUndo: Boolean get() = back.isNotEmpty()
    val canRedo: Boolean get() = forward.isNotEmpty()

    /**
     * Notes that the state is about to change from [before] at [now]. A new
     * change clears what could be redone, as in every editor.
     *
     * @param breaks true to start a new step even within the join time (a new line, a paste, a key of the pad)
     */
    fun record(before: T, now: Long, breaks: Boolean = false) {
        if (breaks || back.isEmpty() || now - lastAt > joinWithinMillis) {
            back.addLast(before)
            if (back.size > limit) back.removeFirst()
        }
        lastAt = now
        forward.clear()
    }

    /** @return the state to go back to, given the [current] one; null when there is nothing to undo */
    fun undo(current: T): T? {
        val previous = back.removeLastOrNull() ?: return null
        forward.addLast(current)
        lastAt = Long.MIN_VALUE / 2
        return previous
    }

    /** @return the state to go forward to again, given the [current] one; null when there is nothing to redo */
    fun redo(current: T): T? {
        val next = forward.removeLastOrNull() ?: return null
        back.addLast(current)
        lastAt = Long.MIN_VALUE / 2
        return next
    }

    private companion object {
        const val JOIN_WITHIN_MILLIS = 1_000L
        const val LIMIT = 200
    }
}

/** How many words and characters [text] holds, for the line under a note. */
data class TextCount(val words: Int, val characters: Int) {
    companion object {
        fun of(text: String): TextCount = TextCount(
            words = text.split(Regex("\\s+")).count { it.isNotEmpty() },
            characters = text.length,
        )
    }
}

/** Where [query] is found in [text], ignoring case; empty for a blank query. */
fun findAll(text: String, query: String): List<IntRange> {
    if (query.isBlank()) return emptyList()
    val found = mutableListOf<IntRange>()
    var from = 0
    while (true) {
        val at = text.indexOf(query, from, ignoreCase = true)
        if (at < 0) break
        found += at until at + query.length
        from = at + query.length
    }
    return found
}
