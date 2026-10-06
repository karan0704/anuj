package com.karan.anuj.feature.reminder.health

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.core.domain.reminder.StoppedByPhoneUseCase
import com.karan.anuj.core.domain.reminder.StoppedReport
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.withinThumbReach
import com.karan.anuj.feature.reminder.R
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class StoppedNoticeViewModel @Inject constructor(
    private val stopped: StoppedByPhoneUseCase,
) : ViewModel() {
    val report: StateFlow<StoppedReport?> = stopped.report

    fun dismiss() = stopped.dismiss()
}

/** How many missed reminders are named before the rest become a count. */
private const val MOST_NAMED = 6

private val DayAndTime: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.ENGLISH)

private fun dayAndTime(millis: Long): String = DayAndTime.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

/**
 * Shown once after the phone had stopped the app: from when to when, what
 * could not ring, and the way to the screen that says how to prevent it.
 * Nothing is shown when the app's last end was an ordinary one.
 *
 * @param onOpenCheck opens the Reminder check
 */
@Composable
fun StoppedNotice(onOpenCheck: () -> Unit, viewModel: StoppedNoticeViewModel = hiltViewModel()) {
    val report by viewModel.report.collectAsStateWithLifecycle()
    val current = report ?: return
    val unnamed = current.missed.size - MOST_NAMED

    AnujBottomSheet(onDismiss = viewModel::dismiss, title = stringResource(R.string.stopped_title)) {
        Column(modifier = Modifier.withinThumbReach().verticalScroll(rememberScrollState())) {
            Text(
                stringResource(R.string.stopped_body, dayAndTime(current.from), dayAndTime(current.until)),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            current.missed.take(MOST_NAMED).forEach { missed ->
                Text(
                    stringResource(R.string.stopped_missed_line, missed.title, dayAndTime(missed.at)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (unnamed > 0) {
                Text(
                    pluralStringResource(R.plurals.stopped_more, unnamed, unnamed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = stringResource(R.string.stopped_prevent),
                onClick = {
                    viewModel.dismiss()
                    onOpenCheck()
                },
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(text = stringResource(R.string.reminder_ok), onClick = viewModel::dismiss)
        }
    }
}
