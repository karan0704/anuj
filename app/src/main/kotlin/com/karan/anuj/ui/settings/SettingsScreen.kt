package com.karan.anuj.ui.settings

import com.karan.anuj.core.ui.components.FieldCardInset
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.IconBadge
import com.karan.anuj.core.ui.components.SettingsSwitch
import com.karan.anuj.core.ui.components.SettingsLink
import com.karan.anuj.core.ui.components.doodleWall
import com.karan.anuj.core.ui.components.fieldCard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Slider
import kotlin.math.roundToInt
import com.karan.anuj.core.ui.components.ActionLine
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AddPhotoAlternate
import com.karan.anuj.core.ui.components.DoodleStyle
import com.karan.anuj.screens.LookViewModel
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Draw
import com.karan.anuj.screens.ScreensPicker
import com.karan.anuj.screens.sections
import com.karan.anuj.screens.LocalScreens
import androidx.compose.material.icons.filled.Tune
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Backup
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
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.feature.reminder.settings.ReminderSettingsRows
import com.karan.anuj.feature.task.settings.CompanionSettingsRows
import com.karan.anuj.feature.task.settings.NoteSettingsRows
import com.karan.anuj.feature.task.settings.TaskSettingsRows
import com.karan.anuj.core.ui.theme.Feature
import com.karan.anuj.core.ui.components.SettingsFact
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsRule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Share

/**
 * The branches of the settings tree. The first screen lists only these,
 * each with a line saying what is inside, and every branch opens a screen of
 * its own, so no screen ever shows more than one subject.
 */
enum class SettingsSection(
    val route: String,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val icon: ImageVector,
    val feature: Feature,
    val heading: SettingsHeading,
) {
    DISPLAY("settings/display", R.string.settings_section_display, R.string.settings_summary_display, Icons.Filled.Palette, Feature.DISPLAY, SettingsHeading.APP),
    SCREENS("settings/screens", R.string.settings_section_screens, R.string.settings_summary_screens, Icons.Filled.Tune, Feature.DISPLAY, SettingsHeading.APP),
    TASKS("settings/tasks", R.string.settings_section_tasks, R.string.settings_summary_tasks, Icons.Filled.Checklist, Feature.TASKS, SettingsHeading.FEATURES),
    NOTES("settings/notes", R.string.settings_section_notes, R.string.settings_summary_notes, Icons.AutoMirrored.Filled.StickyNote2, Feature.NOTES, SettingsHeading.FEATURES),
    REMINDERS("settings/reminders", R.string.settings_section_reminders, R.string.settings_summary_reminders, Icons.Filled.Notifications, Feature.REMINDERS, SettingsHeading.FEATURES),
    PLACES("settings/places", R.string.settings_section_places, R.string.settings_summary_places, Icons.Filled.Place, Feature.PLACES, SettingsHeading.FEATURES),
    VOICE("settings/voice", R.string.settings_section_voice, R.string.settings_summary_voice, Icons.Filled.Mic, Feature.VOICE, SettingsHeading.FEATURES),
    COMPANION("settings/companion", R.string.settings_section_companion, R.string.settings_summary_companion, Icons.Filled.Pets, Feature.COMPANION, SettingsHeading.FEATURES),
    LOCK("settings/lock", R.string.settings_section_lock, R.string.settings_summary_lock, Icons.Filled.Lock, Feature.LOCK, SettingsHeading.PRIVACY),
    BACKUP("settings/backup", R.string.settings_section_backup, R.string.settings_summary_backup, Icons.Filled.Backup, Feature.BACKUP, SettingsHeading.PRIVACY),
    STORAGE("settings/storage", R.string.settings_section_storage, R.string.settings_summary_storage, Icons.Filled.Storage, Feature.TRASH, SettingsHeading.PRIVACY),
    DATA("settings/data", R.string.settings_section_data, R.string.settings_summary_data, Icons.Filled.Shield, Feature.PRIVACY, SettingsHeading.PRIVACY),
}

/** The headings the branches stand under on the first screen of Settings, in their order. */
enum class SettingsHeading(@StringRes val title: Int) {
    APP(R.string.settings_group_app),
    FEATURES(R.string.settings_group_features),
    PRIVACY(R.string.settings_group_privacy),
}

/**
 * The root of the settings tree: one row per branch and nothing else, the
 * branches in one card per heading, as Discord's settings are. A heading
 * whose branches are all hidden in Settings > Screens is left out.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpen: (SettingsSection) -> Unit) {
    OneHandColumn(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
    ) {
        val sections = LocalScreens.current.sections()
        SettingsHeading.entries.forEach { heading ->
            val branches = sections.filter { it.heading == heading }
            if (branches.isNotEmpty()) {
                SettingsGroup(stringResource(heading.title)) {
                    branches.forEachIndexed { index, section ->
                        if (index > 0) SettingsRule(underIcon = true)
                        SettingsLink(
                            label = stringResource(section.title),
                            value = null,
                            onClick = { onOpen(section) },
                            detail = stringResource(section.summary),
                            leading = { IconBadge(section.icon, feature = section.feature) },
                        )
                    }
                }
            }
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
            SettingsSection.DATA -> YourDataRows()
            SettingsSection.SCREENS -> ScreensPicker()
            /** Places and voice each have a full screen of their own in their feature; the root rows open those directly. */
            SettingsSection.PLACES, SettingsSection.VOICE -> Unit
        }
    }
}

@StringRes
internal fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@StringRes
internal fun ColourStyle.labelRes(): Int = when (this) {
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
private fun DoodleStyle.labelRes(): Int = when (this) {
    DoodleStyle.OFF -> R.string.doodles_off
    DoodleStyle.GARDEN -> R.string.doodles_garden
    DoodleStyle.SPORTS -> R.string.doodles_sports
    DoodleStyle.RIDES -> R.string.doodles_rides
    DoodleStyle.SCIENCE -> R.string.doodles_science
    DoodleStyle.TECH -> R.string.doodles_tech
    DoodleStyle.MEDICAL -> R.string.doodles_medical
    DoodleStyle.FARM -> R.string.doodles_farm
    DoodleStyle.FOCUS -> R.string.doodles_focus
    DoodleStyle.CUSTOM -> R.string.doodles_custom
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
private enum class DisplaySheet { NONE, TEXT_SIZE, HAND, THUMB_REACH, SWIPE_DISTANCE, LIST_GLIDE, DOODLES, CARDS, STRENGTH, PICTURES }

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

    /** The page is drawn in the app's theme, so a tapped tile or dot shows its colours at once. */
    val dark = isSystemInDarkTheme().let { system ->
        when (settings.themeMode) {
            ThemeMode.SYSTEM -> system
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    }
    /** A picker that is not a row stands inside its card at the rows' margin. */
    val inCard = Modifier.padding(horizontal = ScreenPadding - FieldCardInset, vertical = RowGap)
    SettingsGroup(stringResource(R.string.settings_theme)) {
        ThemeTiles(settings.themeMode, AnujPalette.named(settings.colourStyle.name), viewModel::setThemeMode, inCard)
    }
    SettingsGroup(stringResource(R.string.settings_colours), note = stringResource(R.string.settings_colours_note)) {
        ColourDots(
            options = ColourStyle.entries,
            selected = settings.colourStyle,
            swatch = { AnujPalette.named(it.name).swatch(dark) },
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setColourStyle,
            modifier = inCard,
        )
    }
    val appIcon by viewModel.appIcon.collectAsStateWithLifecycle()
    SettingsGroup(stringResource(R.string.settings_app_icon), note = stringResource(R.string.settings_app_icon_note)) {
        AppIconRow(appIcon, viewModel::setAppIcon, inCard)
    }

    val look: LookViewModel = hiltViewModel()
    val doodles by look.doodles.collectAsStateWithLifecycle()
    val seeThrough by look.seeThrough.collectAsStateWithLifecycle()
    val strength by look.strength.collectAsStateWithLifecycle()
    val pictures by look.pictures.collectAsStateWithLifecycle()
    SettingsGroup(stringResource(R.string.settings_group_background)) {
        SettingsLink(stringResource(R.string.settings_doodles), stringResource(doodles.labelRes()), { sheet = DisplaySheet.DOODLES }, icon = Icons.Filled.Draw)
        if (doodles == DoodleStyle.CUSTOM) {
            SettingsRule()
            SettingsLink(
                stringResource(R.string.settings_pictures),
                stringResource(R.string.settings_pictures_count, pictures.size),
                { sheet = DisplaySheet.PICTURES },
                icon = Icons.Filled.AddPhotoAlternate,
            )
        }
        if (doodles != DoodleStyle.OFF) {
            SettingsRule()
            SettingsLink(
                stringResource(R.string.settings_drawing_strength),
                stringResource(R.string.percent_value, (strength * 100).roundToInt()),
                { sheet = DisplaySheet.STRENGTH },
                icon = Icons.Filled.Tune,
            )
        }
        SettingsRule()
        SettingsLink(
            stringResource(R.string.settings_see_through),
            stringResource(R.string.percent_value, (seeThrough * 100).roundToInt()),
            { sheet = DisplaySheet.CARDS },
            icon = Icons.Filled.Layers,
        )
    }
    SettingsGroup(stringResource(R.string.settings_group_text)) {
        SettingsLink(stringResource(R.string.settings_text_size), stringResource(settings.textScale.labelRes()), { sheet = DisplaySheet.TEXT_SIZE }, icon = Icons.Filled.FormatSize)
    }
    SettingsGroup(stringResource(R.string.settings_group_hand)) {
        SettingsLink(stringResource(R.string.settings_hand), stringResource(settings.handSide.labelRes()), { sheet = DisplaySheet.HAND }, icon = Icons.Filled.BackHand)
        SettingsRule()
        SettingsLink(stringResource(R.string.settings_thumb_reach), stringResource(settings.thumbReach.labelRes()), { sheet = DisplaySheet.THUMB_REACH }, icon = Icons.Filled.Height)
        SettingsRule()
        SettingsLink(stringResource(R.string.settings_swipe_distance), stringResource(settings.swipeDistance.labelRes()), { sheet = DisplaySheet.SWIPE_DISTANCE }, icon = Icons.Filled.Swipe)
        SettingsRule()
        SettingsLink(stringResource(R.string.settings_list_glide), stringResource(settings.listGlide.labelRes()), { sheet = DisplaySheet.LIST_GLIDE }, icon = Icons.Filled.Speed)
        SettingsRule()
        SettingsSwitch(
            label = stringResource(R.string.settings_lower_lists),
            checked = settings.lowerLists,
            onChange = viewModel::setLowerLists,
            detail = stringResource(R.string.settings_lower_lists_detail),
            icon = Icons.Filled.VerticalAlignBottom,
        )
    }

    when (sheet) {
        DisplaySheet.NONE -> Unit

        DisplaySheet.DOODLES -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_doodles)) {
            PickOne(options = DoodleStyle.entries, selected = doodles, label = { stringResource(it.labelRes()) }, onSelect = look::setDoodles)
        }

        DisplaySheet.PICTURES -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_pictures)) {
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> look.addPictures(uris) }
            Text(stringResource(R.string.settings_pictures_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ActionLine(
                text = stringResource(R.string.settings_pictures_add),
                onClick = { pick.launch(arrayOf("image/svg+xml", "image/png", "image/jpeg", "image/webp")) },
                icon = Icons.Filled.AddPhotoAlternate,
            )
            if (pictures.isNotEmpty()) ActionLine(text = stringResource(R.string.settings_pictures_clear), onClick = look::clearPictures, icon = Icons.Filled.Delete)
        }

        DisplaySheet.CARDS -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_see_through)) {
            PercentSlider(seeThrough, look::setSeeThrough)
            /** A card over a few shapes, so the effect of the slider is seen as it moves. */
            val ink = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .drawBehind {
                        drawCircle(ink.copy(alpha = 0.5f), size.height * 0.45f, Offset(size.width * 0.2f, size.height * 0.5f))
                        drawCircle(ink.copy(alpha = 0.35f), size.height * 0.3f, Offset(size.width * 0.8f, size.height * 0.3f))
                        drawLine(ink.copy(alpha = 0.5f), Offset(0f, size.height), Offset(size.width, 0f), 10f)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.settings_sample_card), style = MaterialTheme.typography.titleMedium, modifier = Modifier.fieldCard().padding(RowGap * 2))
            }
        }

        DisplaySheet.STRENGTH -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.settings_drawing_strength)) {
            PercentSlider(strength, look::setStrength)
            Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).doodleWall())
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

    SettingsGroup(title = null) {
        /** Still switchable off when the screen lock has gone, so the setting cannot get stuck on. */
        if (lockAvailable || settings.appLockEnabled) {
            SettingsSwitch(
                label = stringResource(R.string.settings_app_lock),
                checked = settings.appLockEnabled,
                onChange = onAppLockToggled,
                detail = stringResource(if (settings.appLockEnabled) R.string.settings_app_lock_on else R.string.settings_app_lock_off),
                icon = Icons.Filled.Fingerprint,
            )
        } else {
            SettingsFact(stringResource(R.string.settings_app_lock), Icons.Filled.Fingerprint, stringResource(R.string.settings_app_lock_unavailable))
        }
        SettingsRule()
        SettingsLink(stringResource(R.string.settings_lock_after), lockAfterLabel(settings.lockAfterSeconds), { choosingDelay = true }, icon = Icons.Filled.Timer)
    }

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

    SettingsGroup(stringResource(R.string.settings_group_clearing)) {
        SettingsLink(stringResource(R.string.storage_trash), daysLabel(settings.emptyTrashAfterDays, R.string.storage_trash_never), { sheet = StorageSheet.TRASH })
        SettingsRule()
        SettingsLink(stringResource(R.string.storage_photos), daysLabel(settings.keepRemovedPhotosDays, R.string.storage_photos_at_once), { sheet = StorageSheet.PHOTOS })
        SettingsRule()
        SettingsLink(stringResource(R.string.storage_history), daysLabel(settings.keepHistoryDays, R.string.storage_history_always), { sheet = StorageSheet.HISTORY })
    }
    SettingsGroup(stringResource(R.string.settings_group_logs)) {
        SettingsLink(
            label = stringResource(R.string.history_title),
            value = null,
            onClick = onOpenHistory,
            detail = stringResource(R.string.storage_see_history_detail),
            icon = Icons.Filled.ManageSearch,
        )
    }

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

/**
 * What stays on the phone and what can leave it, in plain words. Every
 * line here is true of the code: there is no account and no server, the
 * text reader's usage reports are cut off in the manifest, and the map's
 * internet can be turned off in Places settings.
 */
@Composable
private fun YourDataRows() {
    SettingsGroup(stringResource(R.string.data_promise)) {
        SettingsFact(stringResource(R.string.data_no_account), Icons.Filled.PersonOff, stringResource(R.string.data_no_account_detail))
        SettingsRule()
        SettingsFact(stringResource(R.string.data_no_server), Icons.Filled.CloudOff, stringResource(R.string.data_no_server_detail))
        SettingsRule()
        SettingsFact(stringResource(R.string.data_locked), Icons.Filled.EnhancedEncryption, stringResource(R.string.data_locked_detail))
        SettingsRule()
        SettingsFact(stringResource(R.string.data_no_reports), Icons.Filled.Block, stringResource(R.string.data_no_reports_detail))
    }
    SettingsGroup(stringResource(R.string.data_leaves), note = stringResource(R.string.data_leaves_note)) {
        SettingsFact(stringResource(R.string.data_map), Icons.Filled.Map, stringResource(R.string.data_map_detail))
        SettingsRule()
        SettingsFact(stringResource(R.string.data_backup), Icons.Filled.Backup, stringResource(R.string.data_backup_detail))
        SettingsRule()
        SettingsFact(stringResource(R.string.data_share), Icons.Filled.Share, stringResource(R.string.data_share_detail))
    }
}

/** A value from 0 to 100 percent: the figure big on top, the slider under it, moving in steps of five. */
@Composable
private fun PercentSlider(value: Float, onChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
        Text(
            stringResource(R.string.percent_value, (value * 100).roundToInt()),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Slider(value = value, onValueChange = onChange, valueRange = 0f..1f, steps = 19)
    }
}
