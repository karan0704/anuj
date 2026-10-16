package com.karan.anuj.feature.task.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DensityMedium
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ViewAgenda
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
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.PickSeveral
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.Stepper
import com.karan.anuj.core.ui.components.SwitchRow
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

private enum class TaskSettingSheet { NONE, CARRY_OVER, CARRY_LIMIT, DAY_PARTS, ESTIMATES, PARTS, SECTIONS }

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
 */
@Composable
fun TaskSettingsRows(viewModel: TaskSettingsViewModel = hiltViewModel()) {
    val prefs by viewModel.state.collectAsStateWithLifecycle()
    val today = Day.now().date
    var sheet by rememberSaveable { mutableStateOf(TaskSettingSheet.NONE) }

    /** Which part of the day's clock is open, as its position in [rows]; saved so it survives rotation. */
    var editingPart by rememberSaveable { mutableStateOf<Int?>(null) }

    PickOne(
        options = TodayLook.entries,
        selected = prefs.todayLook,
        label = { stringResource(if (it == TodayLook.TIMELINE) R.string.today_look_timeline else R.string.today_look_list) },
        onSelect = viewModel::setTodayLook,
        title = stringResource(R.string.today_look_title),
        icon = Icons.AutoMirrored.Filled.List,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    PickOne(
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
        title = stringResource(R.string.sort_title),
        icon = Icons.AutoMirrored.Filled.Sort,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    val look = prefs.look
    PickOne(
        options = TaskGroup.entries,
        selected = look.group,
        label = { stringResource(groupName(it)) },
        onSelect = { choice -> viewModel.setLook { it.copy(group = choice) } },
        title = stringResource(R.string.group_title),
        icon = Icons.Filled.ViewAgenda,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    PickOne(
        options = SwipeAction.entries,
        selected = look.swipeRight,
        label = { swipeName(it) },
        onSelect = { choice -> viewModel.setLook { it.copy(swipeRight = choice) } },
        title = stringResource(R.string.swipe_right_title),
        icon = Icons.AutoMirrored.Filled.ArrowForward,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    PickOne(
        options = SwipeAction.entries,
        selected = look.swipeLeft,
        label = { swipeName(it) },
        onSelect = { choice -> viewModel.setLook { it.copy(swipeLeft = choice) } },
        title = stringResource(R.string.swipe_left_title),
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    FieldRow(
        label = stringResource(R.string.parts_title),
        value = look.parts.map { partName(it) }.joinToString(", ").ifEmpty { stringResource(R.string.parts_none) },
        onClick = { sheet = TaskSettingSheet.PARTS },
    )
    FieldRow(
        label = stringResource(R.string.sections_title),
        value = TasksSection.entries.filter { it !in look.hiddenSections }.map { sectionName(it) }.joinToString(", ")
            .ifEmpty { stringResource(R.string.sections_today_only) },
        onClick = { sheet = TaskSettingSheet.SECTIONS },
    )
    PickOne(
        options = listOf(true, false),
        selected = look.newTaskToday,
        label = { stringResource(if (it) R.string.task_today else R.string.task_no_date) },
        onSelect = { choice -> viewModel.setLook { it.copy(newTaskToday = choice) } },
        title = stringResource(R.string.new_task_day_title),
        icon = Icons.Filled.Event,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    PickOne(
        options = listOf(false, true),
        selected = look.compact,
        label = { stringResource(if (it) R.string.rows_compact else R.string.rows_roomy) },
        onSelect = { choice -> viewModel.setLook { it.copy(compact = choice) } },
        title = stringResource(R.string.rows_title),
        icon = Icons.Filled.DensityMedium,
        modifier = Modifier.padding(horizontal = RowGap, vertical = TextGap),
    )
    SwitchRow(stringResource(R.string.tick_sound), look.tickSound, { on -> viewModel.setLook { it.copy(tickSound = on) } })
    SwitchRow(stringResource(R.string.tick_vibrate), look.tickVibrate, { on -> viewModel.setLook { it.copy(tickVibrate = on) } })
    FieldRow(
        label = stringResource(R.string.carry_default_title),
        value = carryOverLabel(prefs.defaultCarryOver, today),
        onClick = { sheet = TaskSettingSheet.CARRY_OVER },
    )
    FieldRow(
        label = stringResource(R.string.carry_limit_title),
        value = stringResource(R.string.carry_limit_value, prefs.carryLimit),
        onClick = { sheet = TaskSettingSheet.CARRY_LIMIT },
    )
    FieldRow(
        label = stringResource(R.string.settings_day_parts),
        value = prefs.dayParts.rows().joinToString(" · ") { timeLabel(it.time) },
        onClick = { sheet = TaskSettingSheet.DAY_PARTS },
    )
    FieldRow(
        label = stringResource(R.string.settings_estimates),
        value = prefs.estimateChoices.map { estimateLabel(it) }.joinToString(" · "),
        onClick = { sheet = TaskSettingSheet.ESTIMATES },
    )

    when (sheet) {
        TaskSettingSheet.NONE -> Unit
        TaskSettingSheet.PARTS -> AnujBottomSheet(onDismiss = { sheet = TaskSettingSheet.NONE }, title = stringResource(R.string.parts_title)) {
            Text(
                stringResource(R.string.parts_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = RowGap),
            )
            /** The shown parts first, in their order, each with a switch and arrows to move it; the hidden ones after. */
            val shown = look.parts
            (shown + DetailPart.entries.filter { it !in shown }).forEach { part ->
                val on = part in shown
                val at = shown.indexOf(part)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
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
            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = { sheet = TaskSettingSheet.NONE })
        }
        TaskSettingSheet.SECTIONS -> AnujBottomSheet(onDismiss = { sheet = TaskSettingSheet.NONE }, title = stringResource(R.string.sections_title)) {
            PickSeveral(
                options = TasksSection.entries,
                selected = TasksSection.entries.filter { it !in look.hiddenSections }.toSet(),
                label = { sectionName(it) },
                onToggle = { section ->
                    viewModel.setLook { it.copy(hiddenSections = if (section in it.hiddenSections) it.hiddenSections - section else it.hiddenSections + section) }
                },
            )
            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = { sheet = TaskSettingSheet.NONE })
        }
        TaskSettingSheet.CARRY_OVER -> CarryOverSheet(
            title = stringResource(R.string.carry_default_title),
            rule = prefs.defaultCarryOver,
            /** The app-wide default has nothing above it to fall back on, so it must always be a rule. */
            inheritLabel = null,
            today = today,
            onChange = { it?.let(viewModel::setDefaultCarryOver) },
            onDismiss = { sheet = TaskSettingSheet.NONE },
        )
        TaskSettingSheet.CARRY_LIMIT -> AnujBottomSheet(
            onDismiss = { sheet = TaskSettingSheet.NONE },
            title = stringResource(R.string.carry_limit_title),
        ) {
            Stepper(
                value = prefs.carryLimit,
                onChange = viewModel::setCarryLimit,
                range = 1..20,
                lessLabel = stringResource(R.string.repeat_gap_less),
                moreLabel = stringResource(R.string.repeat_gap_more),
                valueText = stringResource(R.string.carry_limit_value, prefs.carryLimit),
            )
            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = { sheet = TaskSettingSheet.NONE })
        }
        TaskSettingSheet.DAY_PARTS -> AnujBottomSheet(
            onDismiss = { sheet = TaskSettingSheet.NONE },
            title = stringResource(R.string.settings_day_parts),
        ) {
            prefs.dayParts.rows().forEachIndexed { index, part ->
                FieldRow(
                    label = stringResource(part.label),
                    value = timeLabel(part.time),
                    onClick = { editingPart = index },
                )
            }
            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = { sheet = TaskSettingSheet.NONE })
        }
        TaskSettingSheet.ESTIMATES -> AnujBottomSheet(
            onDismiss = { sheet = TaskSettingSheet.NONE },
            title = stringResource(R.string.settings_estimates),
        ) {
            PickSeveral(
                options = (TaskPreferences.ESTIMATE_CANDIDATES + prefs.estimateChoices).distinct().sorted(),
                selected = prefs.estimateChoices.toSet(),
                label = { estimateLabel(it) },
                onToggle = viewModel::toggleEstimateChoice,
            )
            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = { sheet = TaskSettingSheet.NONE })
        }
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
