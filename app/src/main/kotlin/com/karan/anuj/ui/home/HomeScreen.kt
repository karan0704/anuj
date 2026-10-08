package com.karan.anuj.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.karan.anuj.R
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.feature.reminder.today.rememberTodaysReminders
import com.karan.anuj.feature.task.today.TasksScreen
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val TimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val DateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

/**
 * The current time, refreshed exactly when the minute changes rather than on
 * a fixed tick, so the clock is never up to a minute behind and the screen
 * is not redrawn every second for nothing.
 */
@Composable
private fun rememberNow(): LocalDateTime {
    val now by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            val current = LocalDateTime.now()
            value = current
            val millisIntoMinute = current.second * 1_000L + current.nano / 1_000_000L
            delay(60_000L - millisIntoMinute)
        }
    }
    return now
}

/** The places the home screen and its menu lead to. One callback each, so the screen knows nothing of routes. */
class HomeLinks(
    val search: () -> Unit,
    val reminders: () -> Unit,
    val trash: () -> Unit,
    val settings: () -> Unit,
    val guide: () -> Unit,
    val screenText: () -> Unit,
    val notes: () -> Unit,
    val track: () -> Unit,
    val agenda: () -> Unit,
)

/** Where the lines at the end of every tab's menu lead. Passed as one thing, so a new line is not a new parameter everywhere. */
class MenuLinks(
    val trash: () -> Unit,
    val settings: () -> Unit,
    val guide: () -> Unit,
    val screenText: () -> Unit,
    val notes: () -> Unit,
    val track: () -> Unit,
    val agenda: () -> Unit,
)

/**
 * The screen the app opens on: the clock, and under it every task, today's
 * first. The clock is only read, so it scrolls away with the rows; search and
 * the menu are tapped, so they sit in the bar, which stays in view.
 */
@Composable
fun HomeScreen(
    snackbar: SnackbarHostState,
    onOpenTask: (TaskId) -> Unit,
    links: HomeLinks,
) {
    /** Today's reminders come from the reminder feature; the task screen only gets rows to draw. */
    val reminders = rememberTodaysReminders()
    TasksScreen(
        snackbar = snackbar,
        onOpenTask = onOpenTask,
        onOpenSearch = links.search,
        header = { Clock() },
        todayRows = { reminders.rows(this) },
        todayRowsEmpty = reminders.isEmpty,
        menuLines = { close -> AppMenuLines(close, MenuLinks(links.trash, links.settings, links.guide, links.screenText, links.notes, links.track, links.agenda)) },
        onAddReminder = links.reminders,
    )
}

/**
 * The lines every tab's menu ends with. They are the app's own, because only
 * the app knows the way to the trash, to Settings, to kept screen text and
 * to the guide.
 *
 * @param close closes the menu the lines are in
 */
@Composable
fun AppMenuLines(close: () -> Unit, links: MenuLinks) {
    ChoiceRow(
        title = stringResource(R.string.agenda_title),
        detail = stringResource(R.string.agenda_detail),
        leading = { Icon(Icons.Filled.DateRange, contentDescription = null) },
        onClick = {
            close()
            links.agenda()
        },
    )
    ChoiceRow(
        title = stringResource(R.string.menu_notes),
        leading = { Icon(Icons.Filled.Edit, contentDescription = null) },
        onClick = {
            close()
            links.notes()
        },
    )
    ChoiceRow(
        title = stringResource(R.string.track_title),
        detail = stringResource(R.string.track_detail),
        leading = { Icon(Icons.Filled.Favorite, contentDescription = null) },
        onClick = {
            close()
            links.track()
        },
    )
    ChoiceRow(
        title = stringResource(R.string.home_menu_trash),
        leading = { Icon(Icons.Filled.Delete, contentDescription = null) },
        onClick = {
            close()
            links.trash()
        },
    )
    ChoiceRow(
        title = stringResource(R.string.settings_title),
        leading = { Icon(Icons.Filled.Settings, contentDescription = null) },
        onClick = {
            close()
            links.settings()
        },
    )
    ChoiceRow(
        title = stringResource(R.string.menu_screen_text),
        detail = stringResource(R.string.menu_screen_text_detail),
        leading = { Icon(Icons.Filled.Create, contentDescription = null) },
        onClick = {
            close()
            links.screenText()
        },
    )
    ChoiceRow(
        title = stringResource(R.string.guide_title),
        detail = stringResource(R.string.guide_detail),
        leading = { Icon(Icons.Filled.Info, contentDescription = null) },
        onClick = {
            close()
            links.guide()
        },
    )
}

/** The menu button for a tab that has no lines of its own to add: it opens a sheet holding [AppMenuLines]. */
@Composable
fun AppMenuButton(links: MenuLinks) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.home_menu))
    }
    if (open) {
        val close = { open = false }
        AnujBottomSheet(onDismiss = close, title = stringResource(R.string.home_menu)) {
            AppMenuLines(close, links)
        }
    }
}

@Composable
private fun Clock() {
    val now = rememberNow()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = RowGap),
    ) {
        Text(now.format(TimeFormat), style = MaterialTheme.typography.displayMedium)
        Text(
            now.format(DateFormat),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
