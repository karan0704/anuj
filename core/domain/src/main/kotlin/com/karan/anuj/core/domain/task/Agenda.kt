package com.karan.anuj.core.domain.task

import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The open tasks of one day, in the order they come up.
 *
 * @property date the day; null for the one group that gathers everything whose day has already passed
 */
data class AgendaDay(val date: LocalDate?, val tasks: List<Task>)

/**
 * Lays [tasks] out by day from [today] on. Tasks with no day are left out:
 * they have nothing to be placed under. Within a day, tasks with a time
 * come first in time order, then the ones for any time that day.
 */
fun agendaOf(tasks: List<Task>, today: LocalDate): List<AgendaDay> {
    val inDayOrder = compareBy<Task>({ it.dueTime ?: LocalTime.MAX }, { it.name.lowercase() })
    val dated = tasks.filter { it.dueDate != null }
    val (passed, coming) = dated.partition { it.dueDate!! < today }
    val earlier = passed.takeIf {
        it.isNotEmpty()
    }?.let { AgendaDay(null, it.sortedWith(compareBy<Task> { it.dueDate }.then(inDayOrder))) }
    val byDay = coming.groupBy {
        it.dueDate!!
    }.toSortedMap().map { (date, onDay) -> AgendaDay(date, onDay.sortedWith(inDayOrder)) }
    return listOfNotNull(earlier) + byDay
}

class ObserveAgendaUseCase @Inject constructor(private val tasks: TaskRepository) {
    operator fun invoke(today: LocalDate): Flow<List<AgendaDay>> = tasks.observeOpen().map { agendaOf(it, today) }
}
