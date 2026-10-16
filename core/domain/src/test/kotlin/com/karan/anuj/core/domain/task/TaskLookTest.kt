package com.karan.anuj.core.domain.task

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskLookTest {

    @Test
    fun `a changed look is stored as one line and read back`() {
        val mine = TaskLook(
            swipeRight = SwipeAction.PICK_DAY,
            swipeLeft = SwipeAction.DELETE,
            parts = listOf(DetailPart.STEPS, DetailPart.WHEN, DetailPart.PRIORITY),
            hiddenSections = setOf(TasksSection.LATER, TasksSection.DONE),
            newTaskToday = true,
            compact = true,
            tickSound = true,
            tickVibrate = false,
            group = TaskGroup.TAG,
        )
        assertEquals(mine, TaskLook.decode(TaskLook.encode(mine)))
    }

    @Test
    fun `nothing stored or unreadable text gives the usual look`() {
        assertEquals(TaskLook(), TaskLook.decode(null))
        assertEquals(TaskLook().swipeRight, TaskLook.decode("NOT_A_SWIPE").swipeRight)
    }

    @Test
    fun `every part hidden is kept as an empty list`() {
        assertEquals(emptyList<DetailPart>(), TaskLook.decode(TaskLook.encode(TaskLook(parts = emptyList()))).parts)
    }
}
