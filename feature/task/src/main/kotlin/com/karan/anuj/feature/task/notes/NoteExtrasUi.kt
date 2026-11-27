package com.karan.anuj.feature.task.notes

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.note.NoteVersion
import com.karan.anuj.core.domain.note.NoteText
import com.karan.anuj.core.domain.place.NotePlace
import com.karan.anuj.core.domain.place.Place
import com.karan.anuj.core.domain.place.PlaceMoment
import com.karan.anuj.core.domain.reminder.Reminder
import com.karan.anuj.core.domain.reminder.ReminderSchedule
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.AnujPopup
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.PressShape
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.DayField
import com.karan.anuj.feature.task.common.TimeField
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private val LockSize = 48.dp
private const val VERSION_PREVIEW_LINES = 2

/** "Fri 16 Oct, 09:00" in the phone's own way of writing dates and times. */
@Composable
private fun moment(millis: Long): String =
    DateUtils.formatDateTime(LocalContext.current, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL)

/**
 * The choice of when a note should come up: once at a day and time, or on
 * arriving at or leaving a saved place. A place needs Places switched on
 * and a saved place; with none, the sheet says so.
 */
@Composable
fun NoteReminderSheet(
    places: List<Place>,
    current: NotePlace?,
    onTime: (LocalDate, LocalTime) -> Unit,
    onPlace: (NotePlace?) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = LocalDate.now()
    var day by rememberSaveable { mutableStateOf<LocalDate?>(today) }
    var time by rememberSaveable { mutableStateOf<LocalTime?>(LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)) }
    var placeId by rememberSaveable { mutableStateOf(current?.placeId?.value ?: places.firstOrNull()?.id?.value) }
    var moment by rememberSaveable { mutableStateOf(current?.moment ?: PlaceMoment.ARRIVE) }

    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.notes_remind)) {
        Column(verticalArrangement = Arrangement.spacedBy(RowGap / 2)) {
            SectionTitle(stringResource(R.string.notes_remind_time))
            DayField(date = day, today = today, onChange = { day = it })
            TimeField(time = time, onChange = { time = it })
            PrimaryButton(text = stringResource(R.string.notes_remind_set_time), icon = Icons.Filled.Alarm, onClick = {
                val pickedDay = day ?: today
                val pickedTime = time ?: LocalTime.of(9, 0)
                onTime(pickedDay, pickedTime)
                onDismiss()
            })
            SectionTitle(stringResource(R.string.notes_remind_place))
            if (places.isEmpty()) {
                Text(stringResource(R.string.notes_remind_no_places), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                PickOne(
                    options = places.map { it.id.value },
                    selected = placeId ?: places.first().id.value,
                    label = { id -> places.firstOrNull { it.id.value == id }?.name?.ifBlank { null } ?: stringResource(R.string.notes_place_unnamed) },
                    onSelect = { placeId = it },
                    title = stringResource(R.string.notes_remind_which_place),
                    icon = Icons.Filled.Place,
                )
                PickOne(
                    options = PlaceMoment.entries,
                    selected = moment,
                    label = { stringResource(if (it == PlaceMoment.ARRIVE) R.string.notes_place_arrive else R.string.notes_place_leave) },
                    onSelect = { moment = it },
                    title = stringResource(R.string.notes_remind_when_there),
                )
                PrimaryButton(text = stringResource(R.string.notes_remind_set_place), icon = Icons.Filled.Place, onClick = {
                    val place = places.firstOrNull { it.id.value == placeId } ?: places.first()
                    onPlace(NotePlace(com.karan.anuj.core.domain.note.NoteId(""), place.id, moment))
                    onDismiss()
                })
            }
        }
    }
}

/** The note's reminders, under its words: each with its time or place, and a cross to cancel it. */
@Composable
fun NoteReminderLines(times: List<Reminder>, place: NotePlace?, places: List<Place>, onCancelTime: (Reminder) -> Unit, onCancelPlace: () -> Unit) {
    val now = System.currentTimeMillis()
    times.forEach { reminder ->
        val at = (reminder.schedule as? ReminderSchedule.Once)?.at ?: return@forEach
        ReminderLine(
            icon = Icons.Filled.Alarm,
            text = if (at > now) moment(at) else stringResource(R.string.notes_reminder_rang, moment(at)),
            cancelLabel = stringResource(R.string.notes_reminder_cancel),
            onCancel = { onCancelTime(reminder) },
        )
    }
    place?.let { tie ->
        val name = places.firstOrNull { it.id == tie.placeId }?.name?.ifBlank { null } ?: stringResource(R.string.notes_place_unnamed)
        ReminderLine(
            icon = Icons.Filled.Place,
            text = stringResource(if (tie.moment == PlaceMoment.ARRIVE) R.string.notes_place_arriving_at else R.string.notes_place_leaving, name),
            cancelLabel = stringResource(R.string.notes_reminder_cancel),
            onCancel = onCancelPlace,
        )
    }
}

/** What the note's reminder is, in a few words for the ⋮ sheet: the next time it rings, or else its place; null when it has none. */
@Composable
fun noteRemindSummary(times: List<Reminder>, place: NotePlace?, places: List<Place>): String? {
    val now = System.currentTimeMillis()
    val next = times.mapNotNull { (it.schedule as? ReminderSchedule.Once)?.at }.filter { it > now }.minOrNull()
    if (next != null) {
        return DateUtils.formatDateTime(LocalContext.current, next, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL)
    }
    return place?.let { tie -> places.firstOrNull { it.id == tie.placeId }?.name?.ifBlank { null } ?: stringResource(R.string.notes_place_unnamed) }
}

@Composable
private fun ReminderLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, cancelLabel: String, onCancel: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap / 2),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding, end = RowGap / 2),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, contentDescription = cancelLabel) }
    }
}

/** The earlier forms of a note, newest first: when each was written and its first lines. A tap shows one whole. */
@Composable
fun NoteVersionsSheet(versions: List<NoteVersion>, onOpen: (NoteVersion) -> Unit, onDismiss: () -> Unit) {
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.notes_versions)) {
        if (versions.isEmpty()) {
            Text(stringResource(R.string.notes_versions_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        versions.forEach { version ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RowGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PressShape)
                    .clickable(role = Role.Button) { onOpen(version) }
                    .heightIn(min = ChoiceLineHeight)
                    .padding(vertical = TextGap),
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(modifier = Modifier.weight(1f)) {
                    Text(moment(version.stamps.createdAt), style = MaterialTheme.typography.labelLarge)
                    Text(
                        NoteText.preview(listOf(version.title, version.text).filter { it.isNotBlank() }.joinToString("\n")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = VERSION_PREVIEW_LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** One earlier form shown whole, with the way to bring it back. */
@Composable
fun NoteVersionView(version: NoteVersion, onBringBack: () -> Unit, onDismiss: () -> Unit) {
    AnujPopup(onDismiss = onDismiss, title = moment(version.stamps.createdAt)) {
        Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(horizontal = RowGap)) {
            if (version.title.isNotBlank()) Text(version.title, style = MaterialTheme.typography.titleMedium)
            Text(NoteText.preview(version.text), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.size(RowGap))
        PrimaryButton(text = stringResource(R.string.notes_version_bring_back), icon = Icons.Filled.Restore, onClick = {
            onBringBack()
            onDismiss()
        })
    }
}

/** What a locked note shows until the phone's lock lets the person in. */
@Composable
fun LockedNote(onUnlock: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RowGap, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxSize()
            .padding(ScreenPadding),
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(LockSize))
        Text(stringResource(R.string.notes_locked_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.notes_locked_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        PrimaryButton(text = stringResource(R.string.notes_unlock), icon = Icons.Filled.LockOpen, onClick = onUnlock)
    }
}

/** The zone notes' times are read in: the phone's own. */
internal val NoteZone: ZoneId get() = ZoneId.systemDefault()
