package com.karan.anuj.feature.task.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.CarryOverRule
import com.karan.anuj.core.domain.task.DayParts
import com.karan.anuj.core.domain.task.DetailPart
import com.karan.anuj.core.domain.task.SwipeAction
import com.karan.anuj.core.domain.task.TaskGroup
import com.karan.anuj.core.domain.task.TaskLook
import com.karan.anuj.core.domain.task.TaskPreferences
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.domain.task.TaskSort
import com.karan.anuj.core.domain.task.TasksSection
import com.karan.anuj.core.domain.task.TodayLook
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SettingsCheckRows
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsLink
import com.karan.anuj.core.ui.components.SettingsRadioRows
import com.karan.anuj.core.ui.components.SettingsRule
import com.karan.anuj.core.ui.components.SettingsSwitch
import com.karan.anuj.core.ui.components.Stepper
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.CarryOverSheet
import com.karan.anuj.feature.task.common.Day
import com.karan.anuj.feature.task.common.TimePickDialog
import com.karan.anuj.feature.task.common.WriteScope
import com.karan.anuj.feature.task.common.carryOverLabel
import com.karan.anuj.feature.task.common.estimateLabel
import com.karan.anuj.feature.task.common.swipeLabel
import com.karan.anuj.feature.task.common.timeLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class TaskSettingsViewModel @Inject constructor(
    private val preferences: TaskPreferencesUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    val state: StateFlow<TaskPreferences> =
        preferences.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskPreferences())

    fun setDefaultCarryOver(rule: CarryOverRule) {
        writes.launch { preferences.setDefaultCarryOver(rule) }
    }

    fun setTodayLook(look: TodayLook) {
        writes.launch { preferences.setTodayLook(look) }
    }

    fun setSort(sort: TaskSort) {
        writes.launch { preferences.setSort(sort) }
    }

    fun setCarryLimit(limit: Int) {
        writes.launch { preferences.setCarryLimit(limit) }
    }

    fun setDayParts(parts: DayParts) {
        writes.launch { preferences.setDayParts(parts) }
    }

    fun setLook(change: (TaskLook) -> TaskLook) {
        val look = change(state.value.look)
        writes.launch { preferences.setLook(look) }
    }

    fun toggleEstimateChoice(minutes: Int) {
        val current = state.value.estimateChoices
        writes.launch { preferences.setEstimateChoices(if (minutes in current) current - minutes else current + minutes) }
    }
}

/** The one thing on this page that still needs a picker of its own besides a time of day. */
private enum class TaskSettingSheet { NONE, CARRY_OVER }

/** [part] moved one place up (-1) or down (+1); a move past either end leaves the list as it is. */
private fun List<DetailPart>.moved(part: DetailPart, by: Int): List<DetailPart> {
    val from = indexOf(part)
    val to = from + by
    if (from < 0 || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

private fun groupName(group: TaskGroup): Int = when (group) {
    TaskGroup.NONE -> R.string.group_none
    TaskGroup.DAY -> R.string.group_day
    TaskGroup.PRIORITY -> R.string.detail_priority
    TaskGroup.TAG -> R.string.group_tag
}

@Composable
private fun swipeName(action: SwipeAction): String = swipeLabel(action) ?: stringResource(R.string.swipe_nothing)

@Composable
private fun partName(part: DetailPart): String = stringResource(
    when (part) {
        DetailPart.DESCRIPTION -> R.string.detail_description
        DetailPart.WHEN -> R.string.detail_when
        DetailPart.REPEAT -> R.string.detail_repeat
        DetailPart.PRIORITY -> R.string.detail_priority
        DetailPart.TAGS -> R.string.detail_tags
        DetailPart.REMINDER_AND_PLACE -> R.string.parts_reminder_place
        DetailPart.STEPS -> R.string.detail_steps
    },
)

@Composable
private fun sectionName(section: TasksSection): String = stringResource(
    when (section) {
        TasksSection.OVERDUE -> R.string.section_overdue
        TasksSection.LATER -> R.string.tasks_later
        TasksSection.DONE -> R.string.section_done
    },
)

/** One of the four named parts of the day: its label, its time, and how to store a new time for it. */
private class DayPartRow(val label: Int, val time: LocalTime, val with: (LocalTime) -> DayParts)

private fun DayParts.rows(): List<DayPartRow> = listOf(
    DayPartRow(R.string.task_morning, morning) { copy(morning = it) },
    DayPartRow(R.string.task_afternoon, afternoon) { copy(afternoon = it) },
    DayPartRow(R.string.task_evening, evening) { copy(evening = it) },
    DayPartRow(R.string.task_night, night) { copy(night = it) },
)

/**
 * The task rows of the Settings screen. The settings screen itself belongs
 * to the app; each feature contributes its own rows this way, so adding a
 * feature never means editing another feature's settings.
 *
 * Every choice shows its options in place, one group to a card (see
 * `SettingsParts`). Two exceptions open a picker from a ">" row: the rule
 * for unfinished tasks, which can hold a number of days or a date, and a
 * time of day.
 */
@Composable
fun TaskSettingsRows(viewModel: TaskSettingsViewModel = hiltViewModel()) {
    val prefs by viewModel.state.collectAsStateWithLifecycle()
    val today = Day.now().date
    var sheet by rememberSaveable { mutableStateOf(TaskSettingSheet.NONE) }
    val look = prefs.look

    /** Which part of the day's clock is open, as its position in [rows]; saved so it survives rotation. */
    var editingPart by rememberSaveable { mutableStateOf<Int?>(null) }

    SettingsGroup(stringResource(R.string.today_look_title)) {
        SettingsRadioRows(
            options = TodayLook.entries,
            selected = prefs.todayLook,
            label = { stringResource(if (it == TodayLook.TIMELINE) R.string.today_look_timeline else R.string.today_look_list) },
            onSelect = viewModel::setTodayLook,
        )
    }
    SettingsGroup(stringResource(R.string.sections_title), note = stringResource(R.string.sections_note)) {
        SettingsCheckRows(
            options = TasksSection.entries,
            chosen = TasksSection.entries.filter { it !in look.hiddenSections }.toSet(),
            label = { sectionName(it) },
            onToggle = { section ->
                viewModel.setLook { it.copy(hiddenSections = if (section in it.hiddenSections) it.hiddenSections - section else it.hiddenSections + section) }
            },
        )
    }
    SettingsGroup(stringResource(R.string.sort_title)) {
        SettingsRadioRows(
            options = TaskSort.entries,
            selected = prefs.sort,
            label = {
                stringResource(
                    when (it) {
                        TaskSort.PRIORITY -> R.string.sort_priority
                        TaskSort.DAY -> R.string.sort_day
                        TaskSort.NAME -> R.string.sort_name
                        TaskSort.NEWEST -> R.string.sort_newest
                    },
                )
            },
            onSelect = viewModel::setSort,
        )
    }
    SettingsGroup(stringResource(R.string.group_title)) {
        SettingsRadioRows(
            options = TaskGroup.entries,
            selected = look.group,
            label = { stringResource(groupName(it)) },
            onSelect = { choice -> viewModel.setLook { it.copy(group = choice) } },
        )
    }
    SettingsGroup(stringResource(R.string.rows_title)) {
        SettingsRadioRows(
            options = listOf(false, true),
            selected = look.compact,
            label = { stringResource(if (it) R.string.rows_compact else R.string.rows_roomy) },
            detail = { if (it) stringResource(R.string.rows_compact_detail) else null },
            onSelect = { choice -> viewModel.setLook { it.copy(compact = choice) } },
        )
    }
    SettingsGroup(stringResource(R.string.swipe_right_title)) {
        SettingsRadioRows(
            options = SwipeAction.entries,
            selected = look.swipeRight,
            label = { swipeName(it) },
            onSelect = { choice -> viewModel.setLook { it.copy(swipeRight = choice) } },
        )
    }
    SettingsGroup(stringResource(R.string.swipe_left_title)) {
        SettingsRadioRows(
            options = SwipeAction.entries,
            selected = look.swipeLeft,
            label = { swipeName(it) },
            onSelect = { choice -> viewModel.setLook { it.copy(swipeLeft = choice) } },
        )
    }
    SettingsGroup(stringResource(R.string.new_task_day_title)) {
        SettingsRadioRows(
            options = listOf(true, false),
            selected = look.newTaskToday,
            label = { stringResource(if (it) R.string.task_today else R.string.task_no_date) },
            onSelect = { choice -> viewModel.setLook { it.copy(newTaskToday = choice) } },
        )
    }
    SettingsGroup(stringResource(R.string.settings_estimates)) {
        SettingsCheckRows(
            options = (TaskPreferences.ESTIMATE_CANDIDATES + prefs.estimateChoices).distinct().sorted(),
            chosen = prefs.estimateChoices.toSet(),
            label = { estimateLabel(it) },
            onToggle = viewModel::toggleEstimateChoice,
        )
    }
    SettingsGroup(stringResource(R.string.parts_title), note = stringResource(R.string.parts_hint)) {
        /** The shown parts first, in their order, each with a switch and arrows to move it; the hidden ones after. */
        val shown = look.parts
        (shown + DetailPart.entries.filter { it !in shown }).forEachIndexed { index, part ->
            if (index > 0) SettingsRule()
            val on = part in shown
            val at = shown.indexOf(part)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = RowGap, end = TextGap),
            ) {
                Switch(checked = on, onCheckedChange = { turnOn ->
                    viewModel.setLook { it.copy(parts = if (turnOn) it.parts + part else it.parts - part) }
                })
                Text(partName(part), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = RowGap))
                IconButton(onClick = { viewModel.setLook { it.copy(parts = it.parts.moved(part, -1)) } }, enabled = on && at > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.step_move_up))
                }
                IconButton(onClick = { viewModel.setLook { it.copy(parts = it.parts.moved(part, 1)) } }, enabled = on && at < shown.lastIndex) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.step_move_down))
                }
            }
        }
    }
    SettingsGroup(stringResource(R.string.tick_title)) {
        SettingsSwitch(stringResource(R.string.tick_sound), look.tickSound, { on -> viewModel.setLook { it.copy(tickSound = on) } })
        SettingsRule()
        SettingsSwitch(stringResource(R.string.tick_vibrate), look.tickVibrate, { on -> viewModel.setLook { it.copy(tickVibrate = on) } })
    }
    SettingsGroup(stringResource(R.string.carry_default_title)) {
        SettingsLink(
            label = stringResource(R.string.carry_default_label),
            value = carryOverLabel(prefs.defaultCarryOver, today),
            onClick = { sheet = TaskSettingSheet.CARRY_OVER },
        )
        SettingsRule()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RowGap),
            modifier = Modifier.fillMaxWidth().padding(horizontal = RowGap, vertical = TextGap),
        ) {
            Text(stringResource(R.string.carry_limit_title), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Stepper(
                value = prefs.carryLimit,
                onChange = viewModel::setCarryLimit,
                range = 1..20,
                lessLabel = stringResource(R.string.repeat_gap_less),
                moreLabel = stringResource(R.string.repeat_gap_more),
                valueText = stringResource(R.string.carry_limit_value, prefs.carryLimit),
            )
        }
    }
    SettingsGroup(stringResource(R.string.settings_day_parts)) {
        prefs.dayParts.rows().forEachIndexed { index, part ->
            if (index > 0) SettingsRule()
            SettingsLink(label = stringResource(part.label), value = timeLabel(part.time), onClick = { editingPart = index })
        }
    }

    if (sheet == TaskSettingSheet.CARRY_OVER) {
        CarryOverSheet(
            title = stringResource(R.string.carry_default_title),
            rule = prefs.defaultCarryOver,
            /** The app-wide default has nothing above it to fall back on, so it must always be a rule. */
            inheritLabel = null,
            today = today,
            onChange = { it?.let(viewModel::setDefaultCarryOver) },
            onDismiss = { sheet = TaskSettingSheet.NONE },
        )
    }

    editingPart?.let { index ->
        val part = prefs.dayParts.rows()[index]
        TimePickDialog(
            initial = part.time,
            onPicked = { viewModel.setDayParts(part.with(it)) },
            onDismiss = { editingPart = null },
        )
    }
}
