package com.karan.anuj.core.data.phoneuse

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.karan.anuj.core.domain.phoneuse.AppRules
import com.karan.anuj.core.domain.phoneuse.BlockSettings
import com.karan.anuj.core.domain.phoneuse.BlockSettingsRepository
import com.karan.anuj.core.domain.phoneuse.BlockWindow
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.blockStore: DataStore<Preferences> by preferencesDataStore(name = "app_block")

/** The app blocker's settings, kept in DataStore: the guard reads them before the database is open. */
@Singleton
class DataStoreBlockSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : BlockSettingsRepository {

    override val settings: Flow<BlockSettings> = context.blockStore.data.map(::read).distinctUntilChanged()

    override suspend fun update(change: (BlockSettings) -> BlockSettings) {
        context.blockStore.edit { prefs ->
            val next = change(read(prefs))
            prefs[RULES] = next.rules.entries.joinToString(LINE) { (app, rules) -> encode(app, rules) }
            OLD_KEYS.forEach { prefs.remove(it) }
            prefs[EYE_EVERY] = next.eyeRestEveryMinutes
            prefs[EYE_FOR] = next.eyeRestMinutes
            prefs[HYPERFOCUS] = next.hyperfocusMinutes
        }
    }

    private fun read(prefs: Preferences): BlockSettings {
        val usual = BlockSettings()
        return BlockSettings(
            rules = prefs[RULES]?.let(::decodeRules) ?: oldRules(prefs),
            eyeRestEveryMinutes = prefs[EYE_EVERY] ?: usual.eyeRestEveryMinutes,
            eyeRestMinutes = prefs[EYE_FOR] ?: usual.eyeRestMinutes,
            hyperfocusMinutes = prefs[HYPERFOCUS] ?: usual.hyperfocusMinutes,
        )
    }

    /** The first version kept one set of rules for all apps; each app takes that set as its own. */
    private fun oldRules(prefs: Preferences): Map<String, AppRules> {
        val usual = AppRules()
        val shared = AppRules(
            dailyLimitMinutes = prefs[LIMIT] ?: usual.dailyLimitMinutes,
            windows = prefs[WINDOWS].orEmpty().split(";").mapNotNull(::decode),
            pauseSeconds = prefs[PAUSE] ?: usual.pauseSeconds,
            askEachOpen = prefs[ASK] ?: usual.askEachOpen,
            cooldownMinutes = prefs[COOLDOWN] ?: usual.cooldownMinutes,
            duringFocus = prefs[FOCUS] ?: usual.duringFocus,
        )
        return prefs[APPS].orEmpty().associateWith { shared }
    }

    /** One app on one line: its package, then each rule, tab-separated; the set times last, separated by ";". */
    private fun encode(app: String, rules: AppRules): String = listOf(
        app,
        rules.dailyLimitMinutes,
        rules.pauseSeconds,
        if (rules.askEachOpen) 1 else 0,
        rules.cooldownMinutes,
        if (rules.duringFocus) 1 else 0,
        rules.windows.joinToString(";", transform = ::encode),
    ).joinToString(TAB)

    private fun decodeRules(text: String): Map<String, AppRules> = text.split(LINE).mapNotNull { line ->
        val parts = line.split(TAB)
        if (parts.size < RULE_PARTS || parts[0].isBlank()) return@mapNotNull null
        val usual = AppRules()
        parts[0] to AppRules(
            dailyLimitMinutes = parts[1].toIntOrNull() ?: usual.dailyLimitMinutes,
            pauseSeconds = parts[2].toIntOrNull() ?: usual.pauseSeconds,
            askEachOpen = parts[3] == "1",
            cooldownMinutes = parts[4].toIntOrNull() ?: usual.cooldownMinutes,
            duringFocus = parts[5] == "1",
            windows = parts[6].split(";").mapNotNull(::decode),
        )
    }.toMap()

    /** "1234567|1320|420": the days by number, then from and until as minutes of the day. */
    private fun encode(window: BlockWindow): String =
        "${window.days.sorted().joinToString("") { it.value.toString() }}|${window.from.toSecondOfDay() / 60}|${window.until.toSecondOfDay() / 60}"

    private fun decode(text: String): BlockWindow? {
        val parts = text.split("|")
        if (parts.size != 3) return null
        val from = parts[1].toIntOrNull() ?: return null
        val until = parts[2].toIntOrNull() ?: return null
        return BlockWindow(
            days = parts[0].mapNotNull { it.digitToIntOrNull()?.takeIf { day -> day in 1..7 }?.let(DayOfWeek::of) }.toSet(),
            from = LocalTime.ofSecondOfDay(from * 60L % SECONDS_PER_DAY),
            until = LocalTime.ofSecondOfDay(until * 60L % SECONDS_PER_DAY),
        )
    }

    private companion object {
        val RULES = stringPreferencesKey("rules")
        const val LINE = "\n"
        const val TAB = "\t"
        const val RULE_PARTS = 7

        /** The keys of the first version, read once and then dropped. */
        val APPS = stringSetPreferencesKey("apps")
        val LIMIT = intPreferencesKey("daily_limit")
        val WINDOWS = stringPreferencesKey("windows")
        val PAUSE = intPreferencesKey("pause_seconds")
        val ASK = booleanPreferencesKey("ask_each_open")
        val COOLDOWN = intPreferencesKey("cooldown_minutes")
        val FOCUS = booleanPreferencesKey("during_focus")
        val OLD_KEYS = listOf(APPS, LIMIT, WINDOWS, PAUSE, ASK, COOLDOWN, FOCUS)
        val EYE_EVERY = intPreferencesKey("eye_rest_every")
        val EYE_FOR = intPreferencesKey("eye_rest_minutes")
        val HYPERFOCUS = intPreferencesKey("hyperfocus_minutes")
        const val SECONDS_PER_DAY = 86_400L
    }
}
