package com.karan.anuj.ui.agenda

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.R
import com.karan.anuj.core.domain.task.AgendaDay
import com.karan.anuj.core.domain.task.ObserveAgendaUseCase
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private val DayFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val TimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

@HiltViewModel
class AgendaViewModel @Inject constructor(observeAgenda: ObserveAgendaUseCase) : ViewModel() {

    /** Fixed when the screen opens, so "Today" does not change under a list that is being read. */
    val today: LocalDate = LocalDate.now()

    val days: StateFlow<List<AgendaDay>> =
        observeAgenda(today).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/**
 * What is coming, day by day: every open task that has a day, under the
 * day it falls on, the nearest first. Anything whose day has passed is
 * gathered at the top so it is not lost off the start of the list.
 */
@Composable
fun AgendaScreen(onBack: () -> Unit, onOpenTask: (TaskId) -> Unit, viewModel: AgendaViewModel = hiltViewModel()) {
    val days by viewModel.days.collectAsStateWithLifecycle()
    OneHandList(title = stringResource(R.string.agenda_title), onBack = onBack) {
        if (days.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.agenda_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
                )
            }
        }
        days.forEach { day ->
            item(key = "day-${day.date}") { SectionTitle(dayTitle(day.date, viewModel.today)) }
            items(day.tasks, key = { it.id.value }) { task ->
                ChoiceRow(
                    title = task.name,
                    detail = task.dueTime?.format(TimeFormat),
                    onClick = { onOpenTask(task.id) },
                    modifier = Modifier.padding(horizontal = ScreenPadding),
                )
            }
        }
    }
}

@Composable
private fun dayTitle(date: LocalDate?, today: LocalDate): String = when (date) {
    null -> stringResource(R.string.agenda_earlier)
    today -> stringResource(R.string.agenda_today)
    today.plusDays(1) -> stringResource(R.string.agenda_tomorrow)
    else -> date.format(DayFormat)
}
