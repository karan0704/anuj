package com.karan.anuj.feature.phoneuse.guard

import android.content.Context
import com.karan.anuj.core.domain.phoneuse.AppToday
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the guard remembers of each chosen app today: the time it has been
 * in front, the time picked at its last opening, and whether the pause was
 * sat through for this opening. Kept on the phone, so a restart of the app
 * or the phone forgets nothing; the use starts again at midnight.
 */
@Singleton
class GuardMemory @Inject constructor(@ApplicationContext private val context: Context) {
    private val memory get() = context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)

    fun today(app: String, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): AppToday {
        freshDay(nowMillis, zone)
        return AppToday(
            usedMillis = memory.getLong(USED + app, 0L),
            sessionEndsAt = memory.getLong(SESSION + app, 0L).takeIf { it > 0 },
            pausePassed = memory.getBoolean(PASSED + app, false),
        )
    }

    fun all(apps: Set<String>, nowMillis: Long): Map<String, AppToday> = apps.associateWith { today(it, nowMillis) }

    fun addUse(app: String, millis: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()) {
        if (millis <= 0) return
        freshDay(nowMillis, zone)
        memory.edit().putLong(USED + app, memory.getLong(USED + app, 0L) + millis).apply()
    }

    /** The user picked how long this opening is for. */
    fun startSession(app: String, minutes: Int, nowMillis: Long) {
        memory.edit().putLong(SESSION + app, nowMillis + minutes * MILLIS_PER_MINUTE).putBoolean(PASSED + app, true).apply()
    }

    fun passPause(app: String) {
        memory.edit().putBoolean(PASSED + app, true).apply()
    }

    /** The app was left: its next opening pauses again. */
    fun clearPause(app: String) {
        memory.edit().remove(PASSED + app).apply()
    }

    private fun freshDay(nowMillis: Long, zone: ZoneId) {
        val day = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()
        if (memory.getLong(DAY, -1L) == day) return
        val editor = memory.edit()
        memory.all.keys.filter { it.startsWith(USED) || it.startsWith(PASSED) }.forEach(editor::remove)
        editor.putLong(DAY, day).apply()
    }

    private companion object {
        const val MEMORY = "app_guard"
        const val DAY = "day"
        const val USED = "used_"
        const val SESSION = "session_"
        const val PASSED = "passed_"
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
