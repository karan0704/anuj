package com.karan.anuj.feature.task.common

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.task.CarryOverRule
import com.karan.anuj.core.domain.task.DayParts
import com.karan.anuj.core.domain.task.RepeatEnd
import com.karan.anuj.core.domain.task.Repetition
import com.karan.anuj.core.domain.task.withEnd
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.ClockDialog
import com.karan.anuj.core.ui.components.PickField
import com.karan.anuj.core.ui.components.PressShape
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.Stepper
import com.karan.anuj.core.ui.components.WheelPicker
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.components.withinThumbReach
import com.karan.anuj.feature.task.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.drop

/**
 * The sheets and dialogs a task's values are chosen with. Each offers the
 * common answers as chips first and a full picker behind one more tap, so
 * the usual case never needs the keyboard.
 */

/**
 * The clock times behind the part-of-day chips are the user's own, passed in
 * as [DayParts] and changed in Settings.
 */

/**
 * A month calendar drawn inside the sheet it is in, never as a window over
 * it. Tapping a day picks it at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InlineCalendar(initial: LocalDate, onPicked: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    /** The picker works in UTC midnights, so the date goes in and comes out through UTC and never shifts by a day. */
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val picked by rememberUpdatedState(onPicked)
    LaunchedEffect(state) {
        snapshotFlow { state.selectedDateMillis }.drop(1).collect { millis ->
            millis?.let { picked(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
        }
    }
    DatePicker(
        state = state,
        title = null,
        headline = null,
        showModeToggle = false,
        colors = DatePickerDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier,
    )
}

/**
 * A time on two wheels side by side, hours and minutes, in the phone's own
 * 12- or 24-hour style. Minutes go in fives; a minute set elsewhere that is
 * not a five stays on the wheel.
 */
@Composable
fun ClockWheels(time: LocalTime, onChange: (LocalTime) -> Unit, modifier: Modifier = Modifier) {
    val twentyFour = DateFormat.is24HourFormat(LocalContext.current)
    val hourFormat = remember(twentyFour) { DateTimeFormatter.ofPattern(if (twentyFour) "HH" else "h a", Locale.getDefault()) }
    val minutes = remember(time.minute) { ((0 until MINUTES_IN_HOUR step MINUTE_STEP).toList() + time.minute).distinct().sorted() }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RowGap)) {
        WheelPicker(
            options = (0 until HOURS_IN_DAY).toList(),
            selected = time.hour,
            label = { LocalTime.of(it, 0).format(hourFormat) },
            onSelect = { onChange(time.withHour(it)) },
            modifier = Modifier.weight(1f),
        )
        WheelPicker(
            options = minutes,
            selected = time.minute,
            label = { "%02d".format(it) },
            onSelect = { onChange(time.withMinute(it)) },
            modifier = Modifier.weight(1f),
        )
    }
}

private const val HOURS_IN_DAY = 24
private const val MINUTES_IN_HOUR = 60
private const val MINUTE_STEP = 5

/** A row of quick answers, the chosen one filled, scrolling sideways when it does not fit. */
@Composable
private fun <T> QuickChoices(options: List<T>, selected: (T) -> Boolean, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        options.forEach { option ->
            FilterChip(selected = selected(option), onClick = { onPick(option) }, label = { Text(label(option)) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickDialog(initial: LocalTime, onPicked: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    /** The clock itself lives in core:ui as [ClockDialog], because the reminder screens pick times too. */
    ClockDialog(
        initial = initial,
        okLabel = stringResource(R.string.task_ok),
        cancelLabel = stringResource(R.string.task_cancel),
        onPicked = onPicked,
        onDismiss = onDismiss,
    )
}

/** One day on the wheel of days: a named day, a day picked from the calendar, or none. */
private data class DayChoice(val date: LocalDate?, val label: String)

/** The days offered by name, the day already chosen if it is none of those, and "No date" where allowed. */
@Composable
private fun dayChoices(date: LocalDate?, today: LocalDate, allowNoDate: Boolean): List<DayChoice> {
    val named = listOf(
        DayChoice(today, stringResource(R.string.task_today)),
        DayChoice(today.plusDays(1), stringResource(R.string.task_tomorrow)),
        DayChoice(today.plusWeeks(1), stringResource(R.string.task_next_week)),
        DayChoice(today.plusMonths(1), stringResource(R.string.task_next_month)),
    )
    val other = date?.takeIf { day -> named.none { it.date == day } }?.let { DayChoice(it, dateLabel(it, today)) }
    val none = DayChoice(null, stringResource(R.string.task_no_date)).takeIf { allowNoDate }
    return named + listOfNotNull(other, none)
}

/**
 * The day as one field that opens a short list, for a sheet with no room
 * for a wheel. The last line of the list leads to the calendar.
 */
@Composable
fun DayField(date: LocalDate?, today: LocalDate, onChange: (LocalDate?) -> Unit, modifier: Modifier = Modifier, card: Boolean = true) {
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    val calendar = DayChoice(null, stringResource(R.string.task_pick_date))
    val choices = dayChoices(date, today, allowNoDate = true)
    Column(modifier = modifier) {
        PickField(
            title = stringResource(R.string.quick_day),
            options = choices + calendar,
            selected = choices.firstOrNull { it.date == date } ?: choices.first(),
            label = { it.label },
            onSelect = { if (it == calendar) showCalendar = true else onChange(it.date) },
            icon = Icons.Filled.Event,
            card = card,
        )
        /** The calendar opens under the field, in the same sheet, and folds away once a day is picked. */
        AnimatedVisibility(visible = showCalendar) {
            InlineCalendar(initial = date ?: today, onPicked = {
                onChange(it)
                showCalendar = false
            })
        }
    }
}

/** "No time", the parts of the day by name, and the time already chosen if it is none of those. */
@Composable
private fun timeChoices(time: LocalTime?, parts: DayParts): List<TimeChoice> {
    val named = listOf(
        TimeChoice(parts.morning, stringResource(R.string.task_morning)),
        TimeChoice(parts.afternoon, stringResource(R.string.task_afternoon)),
        TimeChoice(parts.evening, stringResource(R.string.task_evening)),
        TimeChoice(parts.night, stringResource(R.string.task_night)),
    )
    val other = time?.takeIf { clock -> named.none { it.time == clock } }?.let { TimeChoice(it, timeLabel(it)) }
    return listOf(TimeChoice(null, stringResource(R.string.task_no_time))) + named + listOfNotNull(other)
}

/** The time as one field that opens a short list, in the same way as [DayField]; the last line leads to the clock. */
@Composable
fun TimeField(time: LocalTime?, onChange: (LocalTime?) -> Unit, modifier: Modifier = Modifier, parts: DayParts = DayParts(), card: Boolean = true) {
    var showClock by rememberSaveable { mutableStateOf(false) }
    val clock = TimeChoice(null, stringResource(R.string.task_pick_time))
    val choices = timeChoices(time, parts)
    Column(modifier = modifier) {
        PickField(
            title = stringResource(R.string.quick_time),
            options = choices + clock,
            selected = choices.firstOrNull { it.time == time } ?: choices.first(),
            label = { it.label },
            onSelect = {
                if (it == clock) {
                    showClock = !showClock
                    if (time == null) onChange(parts.morning)
                } else {
                    onChange(it.time)
                }
            },
            icon = Icons.Filled.Schedule,
            card = card,
        )
        /** The clock wheels open under the field, in the same sheet; the time changes as they turn. */
        AnimatedVisibility(visible = showClock && time != null) {
            ClockWheels(time = time ?: parts.morning, onChange = onChange)
        }
    }
}

/** One time offered by name: a part of the day, a time picked from the clock, or none. */
private data class TimeChoice(val time: LocalTime?, val label: String)

/**
 * When a task is due, in one sheet: the day as quick answers with a month
 * calendar inside the sheet behind "Pick a date", and the time as the parts
 * of the day with hour and minute wheels. What is chosen is a draft: OK
 * keeps it, and closing the sheet any other way leaves the task as it was.
 *
 * @param onSave called with the day and time chosen, when OK is pressed
 */
@Composable
fun DueSheet(
    date: LocalDate?,
    time: LocalTime?,
    today: LocalDate,
    allowNoDate: Boolean,
    onSave: (LocalDate?, LocalTime?) -> Unit,
    onDismiss: () -> Unit,
    dayParts: DayParts = DayParts(),
) {
    var day by rememberSaveable { mutableStateOf(date?.toEpochDay()) }
    var clock by rememberSaveable { mutableStateOf(time?.toSecondOfDay()) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    val draftDate = day?.let(LocalDate::ofEpochDay)
    val draftTime = clock?.let { LocalTime.ofSecondOfDay(it.toLong()) }
    val days = dayChoices(draftDate, today, allowNoDate)
    val calendar = DayChoice(null, stringResource(R.string.task_pick_date))
    val times = timeChoices(draftTime, dayParts)

    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.detail_when)) {
        Column(modifier = Modifier.withinThumbReach().glideScroll(), verticalArrangement = Arrangement.spacedBy(RowGap)) {
            QuickChoices(
                options = days + calendar,
                selected = { if (it === calendar) showCalendar else !showCalendar && it.date == draftDate },
                label = { it.label },
                onPick = { choice ->
                    if (choice === calendar) {
                        showCalendar = !showCalendar
                    } else {
                        showCalendar = false
                        day = choice.date?.toEpochDay()
                    }
                },
            )
            AnimatedVisibility(visible = showCalendar) {
                InlineCalendar(initial = draftDate ?: today, onPicked = {
                    day = it.toEpochDay()
                    showCalendar = false
                })
            }
            QuickChoices(
                options = times,
                selected = { it.time == draftTime },
                label = { it.label },
                onPick = { clock = it.time?.toSecondOfDay() },
            )
            AnimatedVisibility(visible = draftTime != null) {
                ClockWheels(time = draftTime ?: dayParts.morning, onChange = { clock = it.toSecondOfDay() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(RowGap), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton(text = stringResource(R.string.task_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                PrimaryButton(
                    text = stringResource(R.string.task_ok),
                    icon = Icons.Filled.Check,
                    onClick = {
                        onSave(draftDate, draftTime)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * A day picked from a month calendar shown in a sheet, for a task moved to
 * another day. Tapping a day picks it and closes the sheet.
 */
@Composable
fun DateSheet(title: String, initial: LocalDate, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    AnujBottomSheet(onDismiss = onDismiss, title = title) {
        InlineCalendar(initial = initial, onPicked = {
            onPicked(it)
            onDismiss()
        })
    }
}

private val DayToggleSize = 36.dp

/**
 * The seven days of the week as a row of round marks, each switched on or
 * off by a tap: the same marks the week strip is made of, filled where the
 * day is chosen.
 */
@Composable
fun WeekdayToggles(selected: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(vertical = RowGap / 2), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { day ->
            val on = day in selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(DayToggleSize)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(day) }),
            ) {
                Text(
                    day.shortName().take(2),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

/** The named repeat choices, offered on a wheel. */
private enum class RepeatPreset { NEVER, DAILY, WEEKDAYS, WEEKLY, MONTHLY, YEARLY }

private fun presetOf(rule: Repetition?, daysOff: Set<DayOfWeek>): RepeatPreset = when (rule) {
    null -> RepeatPreset.NEVER
    is Repetition.Daily -> if (rule.every <= 1 && daysOff == Weekend) RepeatPreset.WEEKDAYS else RepeatPreset.DAILY
    is Repetition.Weekly -> RepeatPreset.WEEKLY
    is Repetition.Monthly -> RepeatPreset.MONTHLY
    is Repetition.Yearly -> RepeatPreset.YEARLY
}

/**
 * @param anchor the day the task is due on; a weekly, monthly or yearly
 * rhythm starts from this day's weekday or date
 */
@Composable
fun RepeatSheet(
    rule: Repetition?,
    daysOff: Set<DayOfWeek>,
    anchor: LocalDate,
    onChange: (Repetition?, Set<DayOfWeek>) -> Unit,
    onDismiss: () -> Unit,
) {
    val preset = presetOf(rule, daysOff)
    /** A new rhythm keeps the end already chosen. */
    val end = rule?.end ?: RepeatEnd.Never
    var showEndCalendar by rememberSaveable { mutableStateOf(false) }

    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.detail_repeat)) {
        Column(modifier = Modifier.withinThumbReach().glideScroll()) {
            WheelPicker(
                options = RepeatPreset.entries,
                selected = preset,
                label = { option ->
                    stringResource(
                        when (option) {
                            RepeatPreset.NEVER -> R.string.repeat_never
                            RepeatPreset.DAILY -> R.string.repeat_daily
                            RepeatPreset.WEEKDAYS -> R.string.repeat_weekdays
                            RepeatPreset.WEEKLY -> R.string.repeat_weekly
                            RepeatPreset.MONTHLY -> R.string.repeat_monthly
                            RepeatPreset.YEARLY -> R.string.repeat_yearly
                        },
                    )
                },
                onSelect = { option ->
                    when (option) {
                        RepeatPreset.NEVER -> onChange(null, daysOff)
                        /** Leaving "Weekdays" for "Every day" brings the weekend back. */
                        RepeatPreset.DAILY -> onChange(Repetition.Daily(end = end), if (preset == RepeatPreset.WEEKDAYS) emptySet() else daysOff)
                        RepeatPreset.WEEKDAYS -> onChange(Repetition.Daily(end = end), Weekend)
                        RepeatPreset.WEEKLY -> onChange(Repetition.Weekly(days = setOf(anchor.dayOfWeek), end = end), daysOff)
                        RepeatPreset.MONTHLY -> onChange(Repetition.Monthly(dayOfMonth = anchor.dayOfMonth, end = end), daysOff)
                        RepeatPreset.YEARLY -> onChange(Repetition.Yearly(month = anchor.monthValue, dayOfMonth = anchor.dayOfMonth, end = end), daysOff)
                    }
                },
            )

            if (rule != null) {
                Spacer(Modifier.height(RowGap))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RowGap)) {
                    Text(stringResource(R.string.repeat_gap), style = MaterialTheme.typography.titleSmall)
                    Stepper(
                        value = rule.every.coerceAtLeast(1),
                        onChange = { every ->
                            onChange(
                                when (rule) {
                                    is Repetition.Daily -> rule.copy(every = every)
                                    is Repetition.Weekly -> rule.copy(every = every)
                                    is Repetition.Monthly -> rule.copy(every = every)
                                    is Repetition.Yearly -> rule.copy(every = every)
                                },
                                daysOff,
                            )
                        },
                        range = 1..99,
                        lessLabel = stringResource(R.string.repeat_gap_less),
                        moreLabel = stringResource(R.string.repeat_gap_more),
                    )
                }
                Text(
                    repetitionLabel(rule, daysOff),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = RowGap / 2),
                )

                if (rule is Repetition.Weekly) {
                    Spacer(Modifier.height(RowGap))
                    Text(stringResource(R.string.repeat_on), style = MaterialTheme.typography.titleSmall)
                    WeekdayToggles(rule.days, onToggle = { onChange(rule.copy(days = rule.days.toggled(it)), daysOff) })
                }

                Spacer(Modifier.height(RowGap))
                Text(stringResource(R.string.repeat_days_off), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.repeat_days_off_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WeekdayToggles(daysOff, onToggle = { onChange(rule, daysOff.toggled(it)) })

                /** When it stops: never, after a last day, or after a number of rounds. */
                Spacer(Modifier.height(RowGap))
                Text(stringResource(R.string.repeat_ends), style = MaterialTheme.typography.titleSmall)
                ChoiceLine(stringResource(R.string.repeat_end_never), selected = end == RepeatEnd.Never, onClick = {
                    showEndCalendar = false
                    onChange(rule.withEnd(RepeatEnd.Never), daysOff)
                })
                ChoiceLine(
                    label = (end as? RepeatEnd.OnDate)?.let { stringResource(R.string.repeat_end_until, dateLabel(it.last, anchor)) }
                        ?: stringResource(R.string.repeat_end_on_day),
                    selected = end is RepeatEnd.OnDate,
                    onClick = { showEndCalendar = !showEndCalendar },
                )
                AnimatedVisibility(visible = showEndCalendar) {
                    InlineCalendar(initial = (end as? RepeatEnd.OnDate)?.last ?: anchor.plusMonths(1), onPicked = {
                        onChange(rule.withEnd(RepeatEnd.OnDate(it)), daysOff)
                        showEndCalendar = false
                    })
                }
                ChoiceLine(
                    label = (end as? RepeatEnd.AfterTimes)?.let { pluralStringResource(R.plurals.repeat_end_times, it.times, it.times) }
                        ?: stringResource(R.string.repeat_end_after),
                    selected = end is RepeatEnd.AfterTimes,
                    onClick = {
                        showEndCalendar = false
                        if (end !is RepeatEnd.AfterTimes) onChange(rule.withEnd(RepeatEnd.AfterTimes(DEFAULT_ROUNDS)), daysOff)
                    },
                )
                if (end is RepeatEnd.AfterTimes) {
                    Stepper(
                        value = end.times,
                        onChange = { onChange(rule.withEnd(RepeatEnd.AfterTimes(it)), daysOff) },
                        range = 1..MOST_ROUNDS,
                        lessLabel = stringResource(R.string.repeat_end_fewer),
                        moreLabel = stringResource(R.string.repeat_end_more),
                        modifier = Modifier.padding(start = ScreenPadding, bottom = RowGap / 2),
                    )
                }
            }

            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = onDismiss)
        }
    }
}

private const val DEFAULT_ROUNDS = 10
private const val MOST_ROUNDS = 999

/** A list where exactly one line is chosen, each line a full-width target. */
@Composable
private fun ChoiceLine(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ChoiceLineHeight)
            .clip(PressShape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = RowGap))
    }
}

/**
 * @param inheritLabel the wording of the "no rule of its own" choice, or
 * null to leave that choice out (the app-wide default must always be a rule)
 */
@Composable
fun CarryOverSheet(
    title: String,
    rule: CarryOverRule?,
    inheritLabel: String?,
    today: LocalDate,
    onChange: (CarryOverRule?) -> Unit,
    onDismiss: () -> Unit,
) {
    var showCalendar by rememberSaveable { mutableStateOf(false) }

    AnujBottomSheet(onDismiss = onDismiss, title = title) {
        Column(modifier = Modifier.withinThumbReach().glideScroll()) {
            if (inheritLabel != null) {
                ChoiceLine(inheritLabel, selected = rule == null, onClick = { onChange(null) })
            }
            listOf(CarryOverRule.NextDay, CarryOverRule.NextWeek, CarryOverRule.NextMonth, CarryOverRule.NextYear).forEach {
                ChoiceLine(carryOverLabel(it, today), selected = rule == it, onClick = { onChange(it) })
            }

            ChoiceLine(
                label = if (rule is CarryOverRule.InDays) carryOverLabel(rule, today) else stringResource(R.string.carry_in_days_choice),
                selected = rule is CarryOverRule.InDays,
                onClick = { if (rule !is CarryOverRule.InDays) onChange(CarryOverRule.InDays(2)) },
            )
            if (rule is CarryOverRule.InDays) {
                Stepper(
                    value = rule.days,
                    onChange = { onChange(CarryOverRule.InDays(it)) },
                    range = 1..365,
                    lessLabel = stringResource(R.string.carry_days_less),
                    moreLabel = stringResource(R.string.carry_days_more),
                    modifier = Modifier.padding(start = ScreenPadding, bottom = RowGap / 2),
                )
            }

            ChoiceLine(
                label = if (rule is CarryOverRule.OnDate) carryOverLabel(rule, today) else stringResource(R.string.carry_on_date_choice),
                selected = rule is CarryOverRule.OnDate,
                onClick = { showCalendar = !showCalendar },
            )
            AnimatedVisibility(visible = showCalendar) {
                InlineCalendar(initial = (rule as? CarryOverRule.OnDate)?.date ?: today.plusDays(1), onPicked = {
                    onChange(CarryOverRule.OnDate(it))
                    showCalendar = false
                })
            }
            ChoiceLine(carryOverLabel(CarryOverRule.AskMe, today), selected = rule == CarryOverRule.AskMe, onClick = {
                onChange(CarryOverRule.AskMe)
            })
            ChoiceLine(carryOverLabel(CarryOverRule.DontCarry, today), selected = rule == CarryOverRule.DontCarry, onClick = {
                onChange(CarryOverRule.DontCarry)
            })

            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = onDismiss)
        }
    }
}

/**
 * A sheet with one text field, for the few values that are words: a name, a
 * description, a note. The keyboard opens with it and its own done key
 * saves, and the phone keyboard's microphone can be used instead of typing.
 */
@Composable
fun TextEditSheet(
    title: String,
    initial: String,
    hint: String,
    singleLine: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    val save = {
        onSave(text)
        onDismiss()
    }

    AnujBottomSheet(onDismiss = onDismiss, title = title) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(hint) },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            maxLines = if (singleLine) 1 else 8,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = if (singleLine) ImeAction.Done else ImeAction.Default,
            ),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
        )
        Spacer(Modifier.height(RowGap))
        PrimaryButton(text = stringResource(R.string.task_save), icon = Icons.Filled.Check, onClick = save)

        /** Inside the sheet, so it runs once the field above is on screen and can take the focus. */
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
