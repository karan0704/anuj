package com.karan.anuj.feature.reminder.platform

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import com.karan.anuj.core.domain.reminder.AppStopSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Asks Android why the app's process last ended.
 *
 * Android reports a force stop as "requested by the user" whoever asked for
 * it: the Force stop button, a battery saver, or a phone maker's cleaner
 * (Xiaomi's shows as "LockScreenClean"). Installing a new build is reported
 * the same way and is left out, because an update restarts the reminders by
 * itself. Android versions before 11 keep no such record.
 */
@Singleton
class AndroidAppStops @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppStopSource {

    override fun lastForcedStopAt(): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val last = context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(context.packageName, 0, 1)
            .firstOrNull() ?: return null
        val forced = last.reason == ApplicationExitInfo.REASON_USER_REQUESTED
        val forUpdate = last.description?.contains(INSTALL_MARK, ignoreCase = true) == true
        return last.timestamp.takeIf { forced && !forUpdate }
    }

    private companion object {
        /** Part of the description Android gives a stop made to install an update. */
        const val INSTALL_MARK = "install"
    }
}
