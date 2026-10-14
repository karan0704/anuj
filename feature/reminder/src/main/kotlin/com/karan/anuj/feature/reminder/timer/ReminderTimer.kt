package com.karan.anuj.feature.reminder.timer

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.karan.anuj.core.domain.reminder.ReminderId
import com.karan.anuj.feature.reminder.R
import com.karan.anuj.feature.reminder.platform.ReminderEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** A timer under way: what it is for, and when it ends. */
data class RunningTimer(val reminderId: ReminderId, val title: String, val seconds: Int, val endsAt: Long)

/**
 * The short timer a reminder can carry ("blink for 30 seconds"). One runs
 * at a time. While it runs, its notification counts down by itself, drawn
 * by the phone from the moment it ends, so nothing has to stay awake to
 * update it; one alarm at the end says it is done.
 *
 * What is running is kept in storage, so the full-screen timer and the end
 * alarm find it even if the app was closed in between.
 */
@Singleton
class ReminderTimer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val memory get() = context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    fun running(): RunningTimer? {
        val id = memory.getString(KEY_ID, null) ?: return null
        val endsAt = memory.getLong(KEY_ENDS_AT, 0)
        return RunningTimer(ReminderId(id), memory.getString(KEY_TITLE, "").orEmpty(), memory.getInt(KEY_SECONDS, 0), endsAt)
    }

    fun start(id: ReminderId, title: String, seconds: Int, now: Long = System.currentTimeMillis()) {
        val endsAt = now + seconds * MILLIS_PER_SECOND
        memory.edit()
            .putString(KEY_ID, id.value)
            .putString(KEY_TITLE, title)
            .putInt(KEY_SECONDS, seconds)
            .putLong(KEY_ENDS_AT, endsAt)
            .apply()
        makeChannels()
        val countdown = NotificationCompat.Builder(context, COUNTDOWN_CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.timer_running))
            .setWhen(endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(fullScreen())
            .addAction(0, context.getString(R.string.timer_stop), broadcast(ACTION_STOP))
            .build()
        notifications.notify(COUNTDOWN_NOTIFICATION, countdown)
        setEndAlarm(endsAt)
    }

    /** Stops the timer without counting it as done. */
    fun stop() {
        alarms.cancel(broadcast(ACTION_END))
        notifications.cancel(COUNTDOWN_NOTIFICATION)
        memory.edit().clear().apply()
    }

    /** The timer has run out: the countdown gives way to a notification that sounds, and the timer is forgotten. */
    fun finish(): RunningTimer? {
        val ended = running() ?: return null
        notifications.cancel(COUNTDOWN_NOTIFICATION)
        memory.edit().clear().apply()
        makeChannels()
        val done = NotificationCompat.Builder(context, DONE_CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(context.getString(R.string.timer_done_title, ended.title))
            .setContentText(context.getString(R.string.timer_done_text, timerText(context.resources, ended.seconds)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setTimeoutAfter(DONE_SHOWN_MILLIS)
            .build()
        notifications.notify(DONE_NOTIFICATION, done)
        return ended
    }

    private fun setEndAlarm(endsAt: Long) {
        val end = broadcast(ACTION_END)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, end) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, end)
        } catch (permissionTakenAway: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, end)
        }
    }

    private fun makeChannels() {
        notifications.createNotificationChannel(
            NotificationChannel(COUNTDOWN_CHANNEL, context.getString(R.string.timer_channel), NotificationManager.IMPORTANCE_LOW),
        )
        notifications.createNotificationChannel(
            NotificationChannel(DONE_CHANNEL, context.getString(R.string.timer_done_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun fullScreen(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_SCREEN,
        Intent(context, TimerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun broadcast(action: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        if (action == ACTION_END) REQUEST_END else REQUEST_STOP,
        Intent(context, TimerReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal companion object {
        const val ACTION_END = "com.karan.anuj.reminder.TIMER_END"
        const val ACTION_STOP = "com.karan.anuj.reminder.TIMER_STOP"
        const val MILLIS_PER_SECOND = 1_000L
        private const val MEMORY = "reminder_timer"
        private const val KEY_ID = "id"
        private const val KEY_TITLE = "title"
        private const val KEY_SECONDS = "seconds"
        private const val KEY_ENDS_AT = "ends_at"
        private const val COUNTDOWN_CHANNEL = "reminder_timer"
        private const val DONE_CHANNEL = "reminder_timer_done"
        private const val COUNTDOWN_NOTIFICATION = 7201
        private const val DONE_NOTIFICATION = 7202
        private const val DONE_SHOWN_MILLIS = 5 * 60_000L
        private const val REQUEST_SCREEN = 30
        private const val REQUEST_END = 31
        private const val REQUEST_STOP = 32
    }
}

/** The end of a timer, or "Stop" pressed on its countdown. A timer that ran to its end answers its reminder as done. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, ReminderEntryPoint::class.java)
        val timer = entry.timer()
        when (intent.action) {
            ReminderTimer.ACTION_STOP -> timer.stop()
            ReminderTimer.ACTION_END -> {
                val ended = timer.finish() ?: return
                entry.runner().runFor(goAsync()) { entry.answer().done(ended.reminderId) }
            }
        }
    }
}
