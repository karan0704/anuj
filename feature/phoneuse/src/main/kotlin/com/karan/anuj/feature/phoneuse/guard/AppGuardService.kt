package com.karan.anuj.feature.phoneuse.guard

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.karan.anuj.core.domain.phoneuse.AppBlockUseCase
import com.karan.anuj.core.domain.phoneuse.BlockPolicy
import com.karan.anuj.core.domain.phoneuse.BlockSettings
import com.karan.anuj.core.domain.phoneuse.BlockVerdict
import com.karan.anuj.core.domain.phoneuse.CareNudge
import com.karan.anuj.core.domain.phoneuse.CarePolicy
import com.karan.anuj.core.domain.phoneuse.FocusStatus
import com.karan.anuj.core.domain.reminder.NotificationPolicy
import com.karan.anuj.core.domain.reminder.ReminderSettings
import com.karan.anuj.core.domain.reminder.ReminderSettingsRepository
import com.karan.anuj.core.domain.track.SleepNowStore
import com.karan.anuj.feature.phoneuse.R
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The phone-use guard. The phone tells it which app comes to the front
 * (nothing of what is on the screen); it counts the chosen apps' time and,
 * when the rules say so, covers a chosen app with the lock, pause or "how
 * long" screen ([BlockActivity]). It also counts how long the phone has been
 * in use without a break, for the eye rest and the drink, eat or stand nudge.
 *
 * It runs only while the user has switched it on in the phone's
 * accessibility settings, and needs no notification of its own.
 */
@AndroidEntryPoint
class AppGuardService : AccessibilityService() {
    @Inject lateinit var block: AppBlockUseCase
    @Inject lateinit var memory: GuardMemory
    @Inject lateinit var focus: FocusStatus
    @Inject lateinit var reminderSettings: ReminderSettingsRepository
    @Inject lateinit var sleep: SleepNowStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ticker = Handler(Looper.getMainLooper())
    private var settings = BlockSettings()
    private var quietSettings = ReminderSettings()
    private var asleep = false
    private var keyboards = emptySet<String>()

    /** The app in front, and since when its time is not yet counted. */
    private var front: String? = null
    private var since = 0L

    /** The stretch of use without a break, and when the eye rest and the nudge were last asked for in it. */
    private var usingSince = System.currentTimeMillis()
    private var lastEyeRest = usingSince
    private var lastNudge = usingSince
    private var screenOffAt: Long? = null

    private val tick = object : Runnable {
        override fun run() {
            account()
            judge()
            care()
            ticker.postDelayed(this, TICK_MILLIS)
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = System.currentTimeMillis()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    account()
                    front?.let(memory::clearPause)
                    front = null
                    screenOffAt = now
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    val off = screenOffAt
                    if (off != null && now - off >= BlockSettings.BREAK_MILLIS) restartStretch(now)
                    screenOffAt = null
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        keyboards = getSystemService(InputMethodManager::class.java)?.enabledInputMethodList.orEmpty().map { it.packageName }.toSet()
        scope.launch { block.observe().collect { settings = it } }
        scope.launch { reminderSettings.settings.collect { quietSettings = it } }
        scope.launch { sleep.since.collect { asleep = it != null } }
        ContextCompat.registerReceiver(
            this,
            screen,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ticker.postDelayed(tick, TICK_MILLIS)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val app = event.packageName?.toString() ?: return
        if (app in keyboards || app in PASSING) return
        if (app == front) return
        account()
        val left = front
        /** Leaving a chosen app for anything but its own lock screen means its next opening pauses again. */
        if (left != null && app != packageName) memory.clearPause(left)
        front = app
        judge()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        ticker.removeCallbacks(tick)
        runCatching { unregisterReceiver(screen) }
        scope.cancel()
        super.onDestroy()
    }

    /** Adds the time since the last count to the chosen app in front. */
    private fun account() {
        val now = System.currentTimeMillis()
        front?.takeIf { it in settings.apps }?.let { memory.addUse(it, now - since, now) }
        since = now
    }

    /** Covers the app in front when the rules say it may not open as it is. */
    private fun judge() {
        val app = front ?: return
        if (app !in settings.apps) return
        val now = System.currentTimeMillis()
        val verdict = BlockPolicy.decide(app, settings, memory.today(app, now), now, ZoneId.systemDefault(), focus.focusing())
        if (verdict != BlockVerdict.Open) startActivity(BlockActivity.intent(this, app, verdict).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The eye rest or the drink, eat or stand nudge, once the stretch of use is long enough. */
    private fun care() {
        if (screenOffAt != null) return
        val now = System.currentTimeMillis()
        val quiet = NotificationPolicy.quietNow(quietSettings, LocalTime.now(), asleep)
        when (CarePolicy.due(settings, now, lastEyeRest, lastNudge, quiet)) {
            CareNudge.EYE_REST -> {
                lastEyeRest = now
                startActivity(BlockActivity.rest(this, settings.eyeRestMinutes).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            CareNudge.HYPERFOCUS -> {
                lastNudge = now
                nudge((now - usingSince) / MILLIS_PER_MINUTE)
            }
            null -> Unit
        }
    }

    private fun restartStretch(now: Long) {
        usingSince = now
        lastEyeRest = now
        lastNudge = now
    }

    private fun nudge(minutes: Long) {
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.care_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_phone_use)
            .setContentTitle(getString(R.string.care_nudge_title, minutes.toInt()))
            .setContentText(getString(R.string.care_nudge_text))
            .setAutoCancel(true)
            .build()
        if (notifications.areNotificationsEnabled()) notifications.notify(NUDGE_ID, notification)
    }

    private companion object {
        /** Windows that come and go over an app without leaving it: the status bar and the phone's own overlays. */
        val PASSING = setOf("com.android.systemui")
        const val TICK_MILLIS = 15_000L
        const val MILLIS_PER_MINUTE = 60_000L
        const val CHANNEL = "phone_use"
        const val NUDGE_ID = 7401
    }
}
