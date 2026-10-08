package com.karan.anuj.steps

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.karan.anuj.core.domain.track.RestStretch
import com.karan.anuj.core.domain.track.ScreenChange
import com.karan.anuj.core.domain.track.restStretches
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the phone itself remembers of when its screen was on and off. The
 * phone keeps this whether or not the app was running, so it answers "when
 * was I asleep?" for stretches the watcher never saw. The user has to allow
 * it once, in the phone's own "usage access" list.
 */
@Singleton
class PhoneRestHistory @Inject constructor(@ApplicationContext private val context: Context) {

    /** The phone only began recording the screen going on and off in Android 9. */
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    val allowed: Boolean
        get() {
            val ops = context.getSystemService(AppOpsManager::class.java)
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }

    /** Opens the phone's list where the user allows this; there is no dialog an app can show for it. */
    fun askToAllow() {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The stretches of [minimumHours] or more, between the two moments, in which the screen stayed off. */
    fun stretches(fromMillis: Long, untilMillis: Long, minimumHours: Double): List<RestStretch> {
        if (!supported || !allowed) return emptyList()
        val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(fromMillis, untilMillis)
        val changes = mutableListOf<ScreenChange>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> changes += ScreenChange(event.timeStamp, on = true)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> changes += ScreenChange(event.timeStamp, on = false)
            }
        }
        return restStretches(changes, fromMillis, untilMillis, minimumHours)
    }
}
