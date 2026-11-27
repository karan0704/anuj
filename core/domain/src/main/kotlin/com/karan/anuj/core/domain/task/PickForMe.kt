package com.karan.anuj.core.domain.task

import java.time.LocalDate
import javax.inject.Inject

/**
 * Chooses one task for the time the user has and how they feel, so there is
 * no list to weigh up. Only open tasks for today or earlier, or with no day,
 * are offered; one that takes longer than the time there is, or more energy
 * than the user has, is passed over. Of the rest: overdue first, then due
 * today, then the higher priority, then the shorter.
 */
object TaskPicker {
    /**
     * @param minutes the time the user has
     * @param skipped tasks already offered and passed over with "Another"
     * @return the task to do, or null when none fits
     */
    fun pick(tasks: List<Task>, today: LocalDate, minutes: Int, energy: Energy, skipped: Set<TaskId> = emptySet()): Task? =
        tasks.asSequence()
            .filter { it.isOpen && it.id !in skipped }
            .filter { it.dueDate == null || !it.dueDate.isAfter(today) }
            .filter { (it.estimatedMinutes ?: 0) <= minutes }
            .filter { (it.energy ?: Energy.LOW) <= energy }
            .sortedWith(
                compareBy<Task>(
                    { if (it.dueDate != null && it.dueDate.isBefore(today)) 0 else if (it.dueDate == today) 1 else 2 },
                    { -it.priority.ordinal },
                    { it.estimatedMinutes ?: Int.MAX_VALUE },
                    { it.position },
                ),
            )
            .firstOrNull()

    val MINUTE_CHOICES = listOf(5, 15, 30, 60)
}

class PickForMeUseCase @Inject constructor(private val tasks: TaskRepository) {
    suspend operator fun invoke(today: LocalDate, minutes: Int, energy: Energy, skipped: Set<TaskId>): Task? =
        TaskPicker.pick(tasks.getOpen(), today, minutes, energy, skipped)
}
