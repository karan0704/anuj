package com.karan.anuj.screens

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.karan.anuj.BuildConfig
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.ui.theme.Feature
import com.karan.anuj.ui.settings.SettingsSection
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The groups the choosable screens are listed in, in the order they are
 * shown. Home, Tasks, Notes, the Add sheet, Trash and the Display, Lock
 * and Your data settings are always there and are not in any group.
 */
enum class AreaGroup(@StringRes val title: Int, @StringRes val detail: Int) {
    HEALTH(R.string.group_health, R.string.group_health_detail),
    ORGANISE(R.string.group_organise, R.string.group_organise_detail),
    POWER(R.string.group_power, R.string.group_power_detail),
    DIARY(R.string.group_diary, R.string.group_diary_detail),
}

/**
 * One part of the app the user can choose to see. Hiding a part only
 * takes its screens, rows and menu lines away: its data, its code and its
 * background work are untouched, so switching it on again brings
 * everything back.
 *
 * @property inPlay whether the store edition has it at all; a part that is not is never shown there
 */
enum class Area(
    val key: String,
    val group: AreaGroup,
    @StringRes val label: Int,
    @StringRes val detail: Int,
    val icon: ImageVector,
    val feature: Feature,
    val inPlay: Boolean = true,
) {
    STEPS("steps", AreaGroup.HEALTH, R.string.area_steps, R.string.area_steps_detail, Icons.AutoMirrored.Filled.DirectionsRun, Feature.STEPS),
    SLEEP("sleep", AreaGroup.HEALTH, R.string.area_sleep, R.string.area_sleep_detail, Icons.Filled.Bedtime, Feature.SLEEP),
    WATER("water", AreaGroup.HEALTH, R.string.area_water, R.string.area_water_detail, Icons.Filled.LocalDrink, Feature.WATER),
    MEDITATION("meditation", AreaGroup.HEALTH, R.string.area_meditation, R.string.area_meditation_detail, Icons.Filled.SelfImprovement, Feature.MEDITATION),
    WEIGHT("weight", AreaGroup.HEALTH, R.string.area_weight, R.string.area_weight_detail, Icons.Filled.MonitorWeight, Feature.WEIGHT),

    REMINDERS("reminders", AreaGroup.ORGANISE, R.string.area_reminders, R.string.area_reminders_detail, Icons.Filled.Notifications, Feature.REMINDERS),
    INBOX("inbox", AreaGroup.ORGANISE, R.string.area_inbox, R.string.area_inbox_detail, Icons.Filled.Inbox, Feature.INBOX),
    AGENDA("agenda", AreaGroup.ORGANISE, R.string.area_agenda, R.string.area_agenda_detail, Icons.Filled.Event, Feature.AGENDA),
    BACKUP("backup", AreaGroup.ORGANISE, R.string.area_backup, R.string.area_backup_detail, Icons.Filled.Backup, Feature.BACKUP),
    STORAGE("storage", AreaGroup.ORGANISE, R.string.area_storage, R.string.area_storage_detail, Icons.Filled.Storage, Feature.TRASH),

    PLACES("places", AreaGroup.POWER, R.string.area_places, R.string.area_places_detail, Icons.Filled.Place, Feature.PLACES, inPlay = false),
    PHONE_USE("phone_use", AreaGroup.POWER, R.string.area_phone_use, R.string.area_phone_use_detail, Icons.Filled.PhonelinkLock, Feature.PHONE_USE, inPlay = false),
    SCREEN_TEXT("screen_text", AreaGroup.POWER, R.string.area_screen_text, R.string.area_screen_text_detail, Icons.Filled.TextSnippet, Feature.SCREEN_TEXT, inPlay = false),
    COMPANION("companion", AreaGroup.POWER, R.string.area_companion, R.string.area_companion_detail, Icons.Filled.Pets, Feature.COMPANION, inPlay = false),
    VOICE("voice", AreaGroup.POWER, R.string.area_voice, R.string.area_voice_detail, Icons.Filled.Mic, Feature.VOICE, inPlay = false),

    FOOD("food", AreaGroup.DIARY, R.string.area_food, R.string.area_food_detail, Icons.Filled.Restaurant, Feature.FOOD, inPlay = false),
    BLOOD_PRESSURE("blood_pressure", AreaGroup.DIARY, R.string.area_pressure, R.string.area_pressure_detail, Icons.Filled.MonitorHeart, Feature.PRESSURE, inPlay = false),
    JOURNAL("journal", AreaGroup.DIARY, R.string.area_journal, R.string.area_journal_detail, Icons.AutoMirrored.Filled.MenuBook, Feature.JOURNAL, inPlay = false);

    /** Whether this edition of the app has the part at all. */
    val available: Boolean get() = !BuildConfig.PLAY_EDITION || inPlay

    companion object {
        fun named(key: String): Area? = entries.firstOrNull { it.key == key }

        /** What this edition offers, in showing order. */
        val offered: List<Area> get() = entries.filter { it.available }
    }
}

/** The one-tap starting points offered in onboarding and in Settings. */
enum class Preset(@StringRes val label: Int, @StringRes val detail: Int) {
    SIMPLE(R.string.preset_simple, R.string.preset_simple_detail),
    HEALTH(R.string.preset_health, R.string.preset_health_detail),
    EVERYTHING(R.string.preset_everything, R.string.preset_everything_detail);

    /** The parts this preset switches on; voice is never part of one, until it recognises speech well. */
    fun areas(): Set<Area> = when (this) {
        SIMPLE -> emptySet()
        HEALTH -> setOf(Area.STEPS, Area.SLEEP, Area.WATER, Area.MEDITATION)
        EVERYTHING -> Area.offered.filter { it != Area.VOICE }.toSet()
    }
}

/**
 * Which parts of the app are shown. It is kept on the phone and read at
 * every place that lists a screen; until the user chooses, everything the
 * edition offers is shown, except voice.
 */
@Singleton
class ScreenChoice @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val shown: StateFlow<Set<Area>> = state.asStateFlow()

    /** Whether the user has picked a preset or a part yet. */
    val chosen: Boolean get() = prefs.contains(KEY)

    /** A part switched on or off by hand is the user's own mix, and it is remembered apart from the starting points, so trying one never loses it. */
    fun set(area: Area, on: Boolean) {
        val mix = if (on) state.value + area else state.value - area
        prefs.edit().putStringSet(CUSTOM, mix.map { it.key }.toSet()).apply()
        save(mix)
    }

    /** Goes back to the user's own mix; if none was made yet, what is shown now becomes it. */
    fun useCustom() {
        val stored = prefs.getStringSet(CUSTOM, null)
        if (stored == null) {
            prefs.edit().putStringSet(CUSTOM, state.value.map { it.key }.toSet()).apply()
        } else {
            save(stored.mapNotNull(Area::named).toSet())
        }
    }

    fun preset(preset: Preset) = save(preset.areas())

    private fun save(areas: Set<Area>) {
        val kept = areas.filter { it.available }.toSet()
        prefs.edit().putStringSet(KEY, kept.map { it.key }.toSet()).apply()
        state.value = kept
    }

    private fun read(): Set<Area> {
        val stored = prefs.getStringSet(KEY, null) ?: return Preset.EVERYTHING.areas()
        return stored.mapNotNull(Area::named).filter { it.available }.toSet()
    }

    private companion object {
        const val FILE = "screens"
        const val KEY = "shown"
        const val CUSTOM = "custom"
    }
}

/** The parts shown now, for any screen to ask. Everything until the app provides the real choice. */
val LocalScreens = staticCompositionLocalOf<Set<Area>> { Area.entries.toSet() }

/** The part of the app a tracker belongs to; Weight, Food, Blood pressure and Journal are parts of their own. */
fun Tracker.area(): Area = when (this) {
    Tracker.Steps -> Area.STEPS
    Tracker.Sleep -> Area.SLEEP
    Tracker.Water -> Area.WATER
    Tracker.Meditation -> Area.MEDITATION
    Tracker.Weight -> Area.WEIGHT
    Tracker.Food -> Area.FOOD
    Tracker.BloodPressure -> Area.BLOOD_PRESSURE
    Tracker.Journal -> Area.JOURNAL
}

/** The part a settings branch belongs to; a branch that is always there has none. */
fun SettingsSection.area(): Area? = when (this) {
    SettingsSection.REMINDERS -> Area.REMINDERS
    SettingsSection.PLACES -> Area.PLACES
    SettingsSection.VOICE -> Area.VOICE
    SettingsSection.COMPANION -> Area.COMPANION
    SettingsSection.BACKUP -> Area.BACKUP
    SettingsSection.STORAGE -> Area.STORAGE
    else -> null
}

/** The branches to list for the parts shown. */
fun Set<Area>.sections(): List<SettingsSection> = SettingsSection.entries.filter { section -> section.area()?.let { it in this } ?: true }
