package com.karan.anuj.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.R
import com.karan.anuj.core.domain.settings.AppSettings
import com.karan.anuj.core.domain.settings.ColourStyle
import com.karan.anuj.core.domain.settings.HandSide
import com.karan.anuj.core.domain.settings.ListGlide
import com.karan.anuj.core.domain.settings.SwipeDistance
import com.karan.anuj.core.domain.settings.TextScale
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.domain.settings.ThumbReach
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ColourDots
import com.karan.anuj.core.ui.components.DotStrip
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.feature.reminder.settings.ReminderSettingsRows
import com.karan.anuj.feature.task.settings.CompanionSettingsRows
import com.karan.anuj.feature.task.settings.NoteSettingsRows
import com.karan.anuj.feature.task.settings.TaskSettingsRows

/**
 * The branches of the settings tree. The first screen lists only these,
 * each with a line saying what is inside, and every branch opens a screen of
 * its own, so no screen ever shows more than one subject.
 */
enum class SettingsSection(
    val route: String,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val icon: ImageVector
) {
    DISPLAY("settings/display", R.string.settings_section_display, R.string.settings_summary_display, Icons.Filled.Palette),
    TASKS("settings/tasks", R.string.settings_section_tasks, R.string.settings_summary_tasks, Icons.Filled.Checklist),
    NOTES("settings/notes", R.string.settings_section_notes, R.string.settings_summary_notes, Icons.AutoMirrored.Filled.StickyNote2),
    REMINDERS("settings/reminders", R.string.settings_section_reminders, R.string.settings_summary_reminders, Icons.Filled.Notifications),
    PLACES("settings/places", R.string.settings_section_places, R.string.settings_summary_places, Icons.Filled.Place),
    VOICE("settings/voice", R.string.settings_section_voice, R.string.settings_summary_voice, Icons.Filled.Mic),
    COMPANION("settings/companion", R.string.settings_section_companion, R.string.settings_summary_companion, Icons.Filled.Pets),
    LOCK("settings/lock", R.string.settings_section_lock, R.string.settings_summary_lock, Icons.Filled.Lock),
    BACKUP("settings/backup", R.string.settings_section_backup, R.string.settings_summary_backup, Icons.Filled.Backup),
    STORAGE("settings/storage", R.string.settings_section_storage, R.string.settings_summary_storage, Icons.Filled.Storage),
}

/** The root of the settings tree: one row per branch and nothing else. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpen: (SettingsSection) -> Unit) {
    OneHandColumn(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
    ) {
        SettingsSection.entries.forEach { section ->
            FieldRow(
                label = stringResource(section.summary),
                value = stringResource(section.title),
                onClick = { onOpen(section) },
                valueFirst = true,
                icon = section.icon,
            )
        }
    }
}

/**
 * One branch of the tree. Each feature draws its own rows; this screen only
 * gives them a title and a way back, so adding a feature's settings never
 * means editing another feature's.
 *
 * @param lockAvailable false when the phone has no screen lock to check against
 * @param onAppLockToggled handled by the activity, because switching the lock
 * on first shows the system unlock prompt
 * @param onOpenNotifications, onOpenRegularReminders, onOpenReminderCheck open
 * the reminder screens one level further down
 * @param onOpenHistory opens the screen that shows the logs
 */
@Composable
fun SettingsSectionScreen(
    section: SettingsSection,
    onBack: () -> Unit,
    lockAvailable: Boolean,
    onAppLockToggled: (Boolean) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenRegularReminders: () -> Unit,
    onOpenReminderCheck: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    OneHandColumn(
        title = stringResource(section.title),
        onBack = onBack,
    ) {
        when (section) {
            SettingsSection.DISPLAY -> DisplaySettingsRows()
            SettingsSection.TASKS -> TaskSettingsRows()
            SettingsSection.NOTES -> NoteSettingsRows()
            SettingsSection.REMINDERS -> ReminderSettingsRows(
                onOpenNotifications = onOpenNotifications,
                onOpenRegular = onOpenRegularReminders,
                onOpenCheck = onOpenReminderCheck,
            )
            SettingsSection.COMPANION -> CompanionSettingsRows()
            SettingsSection.LOCK -> LockSettingsRows(lockAvailable, onAppLockToggled)
            SettingsSection.BACKUP -> BackupSettingsRows()
            SettingsSection.STORAGE -> StorageSettingsRows(onOpenHistory)
            /** Places and voice each have a full screen of their own in their feature; the root rows open those directly. */
            SettingsSection.PLACES, SettingsSection.VOICE -> Unit
        }
    }
}

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@StringRes
private fun ColourStyle.labelRes(): Int = when (this) {
    ColourStyle.TEAL -> R.string.colours_teal
    ColourStyle.IVORY -> R.string.colours_ivory
    ColourStyle.CHAMPAGNE_ROSE -> R.string.colours_champagne_rose
    ColourStyle.SAGE_STONE -> R.string.colours_sage_stone
    ColourStyle.SOFT_LAVENDER -> R.string.colours_soft_lavender
    ColourStyle.WARM_MOCHA -> R.string.colours_warm_mocha
    ColourStyle.MISTY_BLUE -> R.string.colours_misty_blue
    ColourStyle.PEACH_DUSK -> R.string.colours_peach_dusk
}

@StringRes
private fun TextScale.labelRes(): Int = when (this) {
    TextScale.SMALL -> R.string.text_small
    TextScale.NORMAL -> R.string.text_normal
    TextScale.LARGE -> R.string.text_large
    TextScale.EXTRA_LARGE -> R.string.text_extra_large
}

@StringRes
private fun HandSide.labelRes(): Int = when (this) {
    HandSide.RIGHT -> R.string.hand_right
    HandSide.LEFT -> R.string.hand_left
}

@StringRes
private fun ThumbReach.labelRes(): Int = when (this) {
    ThumbReach.COMPACT -> R.string.reach_compact
    ThumbReach.BALANCED -> R.string.reach_balanced
    ThumbReach.DEEP -> R.string.reach_deep
}

@StringRes
private fun SwipeDistance.labelRes(): Int = when (this) {
    SwipeDistance.SHORT -> R.string.swipe_short
    SwipeDistance.HALF -> R.string.swipe_half
    SwipeDistance.LONG -> R.string.swipe_long
}

@StringRes
private fun ListGlide.labelRes(): Int = when (this) {
    ListGlide.SHORT -> R.string.glide_short
    ListGlide.MEDIUM -> R.string.glide_medium
    ListGlide.LONG -> R.string.glide_long
}

/** Which choice sheet is open. Saved across rotation so the sheet does not vanish mid-choice. */
private enum class DisplaySheet { NONE, THEME, COLOURS, TEXT_SIZE, HAND, THUMB_REACH, SWIPE_DISTANCE, LIST_GLIDE }

/**
 * How the app looks and how it is laid out for the hand. A value with an
 * order is picked on a strip of dots, a colour set by its colour, anything
 * else by a chip or a switch.
 */
@Composable
private fun DisplaySettingsRows(viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(DisplaySheet.NONE) }
    val close = { sheet = DisplaySheet.NONE }

    FieldRow(stringResource(R.string.settings_theme), stringResource(settings.themeMode.labelRes()), {
        sheet = DisplaySheet.THEME
    }, icon = Icons.Filled.Brightness6)
    FieldRow(stringResource(R.string.settings_colours), stringResource(settings.colourStyle.labelRes()), {
        sheet = DisplaySheet.COLOURS
    }, icon = Icons.Filled.Palette)
    FieldRow(stringResource(R.string.settings_text_size), stringResource(settings.textScale.labelRes()), {
        sheet = DisplaySheet.TEXT_SIZE
    }, icon = Icons.Filled.FormatSize)
    FieldRow(stringResource(R.string.settings_hand), stringResource(settings.handSide.labelRes()), {
        sheet = DisplaySheet.HAND
    }, icon = Icons.Filled.BackHand)
    FieldRow(stringResource(R.string.settings_thumb_reach), stringResource(settings.thumbReach.labelRes()), {
        sheet = DisplaySheet.THUMB_REACH
    }, icon = Icons.Filled.Height)
    FieldRow(
        label = stringResource(R.string.settings_swipe_distance),
        icon = Icons.Filled.Swipe,
        value = stringResource(settings.swipeDistance.labelRes()),
        onClick = { sheet = DisplaySheet.SWIPE_DISTANCE },
    )
    FieldRow(stringResource(R.string.settings_list_glide), stringResource(settings.listGlide.labelRes()), {
        sheet = DisplaySheet.LIST_GLIDE
    }, icon = Icons.Filled.Speed)
    SwitchRow(
        label = stringResource(R.string.settings_lower_lists),
        icon = Icons.Filled.VerticalAlignBottom,
        detail = stringResource(R.string.settings_lower_lists_detail),
        checked = settings.lowerLists,
        onChange = viewModel::setLowerLists,
    )

    when (sheet) {
        DisplaySheet.NONE -> Unit

        DisplaySheet.THEME -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_theme)) {
            PickOne(
                options = ThemeMode.entries,
                selected = settings.themeMode,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setThemeMode,
            )
        }

        DisplaySheet.COLOURS -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_colours)) {
            /** The sheet is drawn in the app's theme, so a tapped dot shows its colours at once. */
            val dark = isSystemInDarkTheme().let { system ->
                when (settings.themeMode) {
                    ThemeMode.SYSTEM -> system
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            }
            ColourDots(
                options = ColourStyle.entries,
                selected = settings.colourStyle,
                colour = { AnujPalette.named(it.name).accent(dark) },
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setColourStyle,
            )
            Spacer(Modifier.height(RowGap))
            Text(
                stringResource(R.string.settings_colours_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DisplaySheet.TEXT_SIZE -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_text_size)) {
            DotStrip(
                options = TextScale.entries,
                selected = settings.textScale,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setTextScale,
            )
            Spacer(Modifier.height(RowGap))
            /** Drawn inside the themed app, so it shows the chosen size as soon as a dot is tapped. */
            Text(stringResource(R.string.settings_text_size_preview), style = MaterialTheme.typography.bodyLarge)
        }

        DisplaySheet.HAND -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_hand)) {
            PickOne(
                options = HandSide.entries,
                selected = settings.handSide,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setHandSide,
            )
            Spacer(Modifier.height(RowGap))
            Text(
                stringResource(R.string.settings_hand_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DisplaySheet.THUMB_REACH -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_thumb_reach)) {
            DotStrip(
                options = ThumbReach.entries,
                selected = settings.thumbReach,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setThumbReach,
            )
        }

        DisplaySheet.SWIPE_DISTANCE -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_swipe_distance)) {
            DotStrip(
                options = SwipeDistance.entries,
                selected = settings.swipeDistance,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setSwipeDistance,
            )
            Spacer(Modifier.height(RowGap))
            Text(
                stringResource(R.string.settings_swipe_distance_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DisplaySheet.LIST_GLIDE -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_list_glide)) {
            DotStrip(
                options = ListGlide.entries,
                selected = settings.listGlide,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setListGlide,
            )
        }
    }
}

/** "Straight away", "30 seconds", "5 minutes": a delay in the words a person would use. */
@Composable
private fun lockAfterLabel(seconds: Int): String = when {
    seconds <= 0 -> stringResource(R.string.lock_after_now)
    seconds < SECONDS_PER_MINUTE -> stringResource(R.string.lock_after_seconds, seconds)
    else -> stringResource(R.string.lock_after_minutes, seconds / SECONDS_PER_MINUTE)
}

private const val SECONDS_PER_MINUTE = 60

@Composable
private fun LockSettingsRows(
    lockAvailable: Boolean,
    onAppLockToggled: (Boolean) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var choosingDelay by rememberSaveable { mutableStateOf(false) }

    /** Still switchable off when the screen lock has gone, so the setting cannot get stuck on. */
    if (lockAvailable || settings.appLockEnabled) {
        SwitchRow(
            label = stringResource(R.string.settings_app_lock),
            icon = Icons.Filled.Fingerprint,
            detail = stringResource(if (settings.appLockEnabled) R.string.settings_app_lock_on else R.string.settings_app_lock_off),
            checked = settings.appLockEnabled,
            onChange = onAppLockToggled,
        )
    } else {
        FieldRow(stringResource(R.string.settings_app_lock), stringResource(R.string.settings_app_lock_unavailable), onClick = {
        }, icon = Icons.Filled.Fingerprint)
    }
    FieldRow(stringResource(R.string.settings_lock_after), lockAfterLabel(settings.lockAfterSeconds), {
        choosingDelay = true
    }, icon = Icons.Filled.Timer)

    if (choosingDelay) {
        AnujBottomSheet(onDismiss = { choosingDelay = false }, title = stringResource(R.string.settings_lock_after)) {
            PickOne(
                /** A delay saved by another version of the app still shows as the selected chip. */
                options = (AppSettings.LOCK_AFTER_CHOICES + settings.lockAfterSeconds).distinct().sorted(),
                selected = settings.lockAfterSeconds,
                label = { lockAfterLabel(it) },
                onSelect = viewModel::setLockAfter,
            )
        }
    }
}

/** "Never", "1 week", "3 months": a number of days in the words a person would use. */
@Composable
private fun daysLabel(days: Int?, @StringRes whenNull: Int, @StringRes whenZero: Int = whenNull): String = when {
    days == null -> stringResource(whenNull)
    days <= 0 -> stringResource(whenZero)
    days % DAYS_PER_YEAR == 0 -> pluralStringResource(R.plurals.keep_years, days / DAYS_PER_YEAR, days / DAYS_PER_YEAR)
    days % DAYS_PER_MONTH == 0 -> pluralStringResource(R.plurals.keep_months, days / DAYS_PER_MONTH, days / DAYS_PER_MONTH)
    days % DAYS_PER_WEEK == 0 -> pluralStringResource(R.plurals.keep_weeks, days / DAYS_PER_WEEK, days / DAYS_PER_WEEK)
    else -> pluralStringResource(R.plurals.keep_days, days, days)
}

private const val DAYS_PER_WEEK = 7
private const val DAYS_PER_MONTH = 30
private const val DAYS_PER_YEAR = 365

private enum class StorageSheet { NONE, TRASH, PHOTOS, HISTORY }

/**
 * What the app throws away by itself, and when. Out of the box the answer
 * is nothing: the trash waits to be emptied by hand, and the logs are kept.
 * Each of the three is the user's to change, and the logs can be read from
 * the last row.
 */
@Composable
private fun StorageSettingsRows(onOpenHistory: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(StorageSheet.NONE) }
    val close = { sheet = StorageSheet.NONE }

    FieldRow(
        stringResource(R.string.storage_trash),
        daysLabel(settings.emptyTrashAfterDays, R.string.storage_trash_never),
        { sheet = StorageSheet.TRASH },
    )
    FieldRow(
        stringResource(R.string.storage_photos),
        daysLabel(settings.keepRemovedPhotosDays, R.string.storage_photos_at_once),
        { sheet = StorageSheet.PHOTOS },
    )
    FieldRow(
        stringResource(R.string.storage_history),
        daysLabel(settings.keepHistoryDays, R.string.storage_history_always),
        { sheet = StorageSheet.HISTORY },
    )
    FieldRow(stringResource(R.string.storage_see_history_detail), stringResource(R.string.history_title), onOpenHistory, valueFirst = true, icon = Icons.Filled.ManageSearch)

    when (sheet) {
        StorageSheet.NONE -> Unit

        StorageSheet.TRASH -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.storage_trash)) {
            PickOne(
                /** "Never" first; a wait saved by another version of the app still shows as the selected chip. */
                options = (listOf<Int?>(null) + AppSettings.TRASH_DAYS_CHOICES + settings.emptyTrashAfterDays).distinct(),
                selected = settings.emptyTrashAfterDays,
                label = { daysLabel(it, R.string.storage_trash_never) },
                onSelect = viewModel::setEmptyTrashAfter,
            )
            SheetNote(R.string.storage_trash_note)
        }

        StorageSheet.PHOTOS -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.storage_photos)) {
            PickOne(
                options = (AppSettings.PHOTO_DAYS_CHOICES + settings.keepRemovedPhotosDays).distinct().sorted(),
                selected = settings.keepRemovedPhotosDays,
                label = { daysLabel(it, R.string.storage_photos_at_once) },
                onSelect = viewModel::setKeepRemovedPhotos,
            )
            SheetNote(R.string.storage_photos_note)
        }

        StorageSheet.HISTORY -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.storage_history)) {
            PickOne(
                options = (listOf<Int?>(null) + AppSettings.HISTORY_DAYS_CHOICES + settings.keepHistoryDays).distinct(),
                selected = settings.keepHistoryDays,
                label = { daysLabel(it, R.string.storage_history_always) },
                onSelect = viewModel::setKeepHistory,
            )
            SheetNote(R.string.storage_history_note)
        }
    }
}

@Composable
private fun SheetNote(@StringRes text: Int) {
    Spacer(Modifier.height(RowGap))
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
