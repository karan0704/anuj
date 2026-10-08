package com.karan.anuj.ui.guide

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.karan.anuj.R
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle

/** One part of the guide: a heading and its steps, in the order they are done. */
private enum class GuidePart(@StringRes val title: Int, @ArrayRes val steps: Int) {
    TASKS(R.string.guide_tasks, R.array.guide_tasks_steps),
    REMINDERS(R.string.guide_reminders, R.array.guide_reminders_steps),
    INBOX(R.string.guide_inbox, R.array.guide_inbox_steps),
    PLACES(R.string.guide_places, R.array.guide_places_steps),
    SCREEN_TEXT(R.string.guide_screen_text, R.array.guide_screen_text_steps),
}

private val StepNumberWidth = 28.dp

/**
 * How to use the app, as short numbered steps for each of its areas. It is
 * only read: every step names what to tap, in the words the screens use, so
 * a step that stops matching its screen is a mistake to fix here.
 */
@Composable
fun GuideScreen(onBack: () -> Unit) {
    OneHandColumn(title = stringResource(R.string.guide_title), onBack = onBack) {
        SectionTitle(stringResource(R.string.guide_which))
        Text(
            stringResource(R.string.guide_which_body),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = ScreenPadding),
        )
        GuidePart.entries.forEach { part ->
            Spacer(Modifier.height(RowGap))
            HorizontalDivider()
            SectionTitle(stringResource(part.title))
            stringArrayResource(part.steps).forEachIndexed { index, step ->
                Row(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap / 2)) {
                    Text(
                        text = "${index + 1}.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(StepNumberWidth),
                    )
                    Text(step, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Spacer(Modifier.height(GroupGap))
    }
}
