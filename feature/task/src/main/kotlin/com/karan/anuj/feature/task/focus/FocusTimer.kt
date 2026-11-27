package com.karan.anuj.feature.task.focus

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.karan.anuj.core.domain.phoneuse.FocusStatus
import com.karan.anuj.core.domain.reminder.NotificationPolicy
import com.karan.anuj.core.domain.reminder.ReminderSettingsRepository
import com.karan.anuj.core.domain.task.FocusPhase
import com.karan.anuj.core.domain.task.FocusPlan
import com.karan.anuj.core.domain.task.FocusSettings
import com.karan.anuj.core.domain.task.FocusSound
import com.karan.anuj.core.domain.task.ObserveTaskDetailUseCase
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.domain.track.SleepNowStore
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import java.time.LocalTime
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile

/**
 * Where a focus session stands.
 *
 * @property endsAt when the running stretch ends; null while it waits to be started or is paused
 * @property leftMillis how long the stretch has left while it is not running
 * @property fresh the stretch has not been started yet, so new lengths from the settings still apply to it
 * @property warmUp the stretch is "just 2 minutes": when it ends, a full focus round waits to be started, with no break
 */
data class FocusRun(
    val taskId: String,
    val taskName: String,
    val phase: FocusPhase = FocusPhase.FOCUS,
    val roundsDone: Int = 0,
    val endsAt: Long? = null,
    val leftMillis: Long = 0,
    val fresh: Boolean = true,
    val warmUp: Boolean = false,
) {
    val running: Boolean get() = endsAt != null

    fun leftAt(now: Long): Long = endsAt?.let { (it - now).coerceAtLeast(0) } ?: leftMillis

    companion object {
        /** The task id a session started without a task carries, to just get to work; no task ever has it. */
        const val FREE_FOCUS = "free"
    }
}

/**
 * The one focus session, kept outside any screen, as a phone's own timer
 * is: leaving the focus screen, going home or closing the app does not stop
 * or reset it. While a session is on, an ongoing notification shows it:
 * running, it counts down by itself (drawn by the phone, so nothing has to
 * stay awake) with Pause, Skip and Stop; paused or waiting, it says so with
 * Resume or Start. An exact alarm at the end sounds and buzzes as the focus
 * settings say and moves on to the next stretch, even with the app closed.
 * In calm mode, in quiet hours and while the user sleeps it moves on
 * silently, as reminders keep silent then.
 *
 * What is running is kept in storage, so the alarm and the notification's
 * buttons find it after the app was closed. The end is kept as time since
 * the phone started too, so changing the phone's clock does not move it; a
 * restart of the phone sets the alarm again ([restore]).
 *
 * As in other focus apps, the session belongs to its task: once the task is
 * ticked done, moved to the trash or deleted, the session ends by itself;
 * renamed, the notification shows the new name.
 */
@Singleton
class FocusTimer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: TaskPreferencesUseCase,
    private val observeTask: ObserveTaskDetailUseCase,
    private val writes: WriteScope,
    private val reminderSettings: ReminderSettingsRepository,
    private val sleep: SleepNowStore,
) : FocusStatus {
    private val memory get() = context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    private val _run = MutableStateFlow(read())
    val run: StateFlow<FocusRun?> = _run.asStateFlow()

    /** Watches the session's task, to follow its name and to end the session when the task is done or gone. */
    private var watching: Job? = null
    private var watchedTask: String? = null

    private val noise = FocusNoise()

    init {
        _run.value?.let { watch(it.taskId) }
        /** The focus sound plays while a focus round counts down, and stops on a pause, a break or the end. */
        writes.launch {
            combine(_run, preferences.observe().map { it.focus.focusSound }) { run, sound ->
                if (run?.running == true && run.phase == FocusPhase.FOCUS) sound else FocusSound.OFF
            }.distinctUntilChanged().collect(noise::play)
        }
    }

    /** A focus round (not a break) is counting down: the app blocker locks the chosen apps then, if set to. */
    override fun focusing(): Boolean = _run.value?.let { it.running && it.phase == FocusPhase.FOCUS } == true

    private fun watch(taskId: String) {
        if (watchedTask == taskId && watching?.isActive == true) return
        watching?.cancel()
        watchedTask = taskId
        /** A session without a task has nothing to follow, and ends only when stopped. */
        if (taskId == FocusRun.FREE_FOCUS) return
        watching = writes.launch {
            observeTask(TaskId(taskId))
                .takeWhile { it != null && !it.task.isDone && !it.task.stamps.isDeleted }
                .collect { detail -> detail?.let { renamed(taskId, it.task.name) } }
            if (_run.value?.taskId == taskId) stop()
        }
    }

    private fun renamed(taskId: String, name: String) {
        val current = _run.value ?: return
        if (current.taskId != taskId || name.isBlank() || name == current.taskName) return
        val run = current.copy(taskName = name)
        memory.edit().putString(KEY_NAME, name).apply()
        _run.value = run
        show(run)
    }

    private suspend fun settings(): FocusSettings = preferences.observe().first().focus

    /**
     * Starts the session for [taskId]. A paused stretch of the same task
     * goes on from where it stopped; a session of another task is ended and
     * this one begins with a focus round.
     */
    suspend fun start(taskId: String, taskName: String, now: Long) {
        val current = _run.value
        val run = if (current != null && current.taskId == taskId) {
            current.copy(taskName = taskName.ifBlank { current.taskName })
        } else {
            FocusRun(taskId, taskName, leftMillis = minutes(settings().focusMinutes))
        }
        save(if (run.running) run else run.copy(endsAt = now + run.leftMillis, fresh = false))
    }

    /**
     * "Just 2 minutes": the hardest part of a task is starting, so a short
     * stretch begins at once; when it ends, a full focus round waits to be
     * started, and stopping there is fine too. Another task's session ends.
     */
    fun startWarmUp(taskId: String, taskName: String, now: Long) {
        val length = minutes(WARM_UP_MINUTES)
        save(FocusRun(taskId, taskName, endsAt = now + length, leftMillis = length, fresh = false, warmUp = true))
    }


    fun pause(now: Long) {
        val current = _run.value ?: return
        val ends = current.endsAt ?: return
        save(current.copy(endsAt = null, leftMillis = (ends - now).coerceAtLeast(0)))
    }

    fun resume(now: Long) {
        val current = _run.value ?: return
        if (!current.running) save(current.copy(endsAt = now + current.leftMillis, fresh = false))
    }

    /** The running stretch is skipped: the next one is set up and, where the settings say so, started at once. */
    suspend fun skip(now: Long) {
        val current = _run.value ?: return
        moveOn(current, settings(), now)
    }

    /** Ends the session: no notification, no alarm, nothing kept. */
    fun stop() {
        watching?.cancel()
        watching = null
        watchedTask = null
        alarms.cancel(broadcast(ACTION_END))
        notifications.cancel(NOTIFICATION)
        memory.edit().clear().apply()
        _run.value = null
    }

    /**
     * The phone restarted, the app was updated or the phone's clock was
     * changed: the end alarm is set again and the notification shown again.
     * The end shown on screen is worked out again from the time since the
     * phone started, which a clock change does not touch; after a restart
     * that count begins anew, so the clock is all there is to go by. A
     * stretch that ran out meanwhile ends now.
     */
    suspend fun restore() {
        val current = _run.value ?: return
        val ends = current.endsAt
        if (ends == null) {
            show(current)
            return
        }
        val now = System.currentTimeMillis()
        val sinceStart = memory.getLong(KEY_ENDS_SINCE_START, 0L).takeIf { it > 0 && memory.getInt(KEY_BOOT, NO_BOOT) == bootCount() }
        save(current.copy(endsAt = sinceStart?.let { now + (it - SystemClock.elapsedRealtime()) } ?: ends))
        finishIfDue(now)
    }

    /** The app's notifications, and the focus timer's own kind of them, are allowed: without them the time left cannot be shown outside the app. */
    fun notificationsAllowed(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    /**
     * The stretch has run out: it sounds and buzzes as set, then moves on.
     * Both the end alarm and the open screen call this; whichever comes
     * first does it, so it happens once.
     */
    suspend fun finishIfDue(now: Long) {
        val current = _run.value ?: return
        current.endsAt ?: return
        if (!due(now)) return
        val chosen = settings()
        val quiet = NotificationPolicy.quietNow(reminderSettings.settings.first(), LocalTime.now(), asleep = sleep.since.first() != null)
        if (_run.value != current) return
        if (chosen.sound && !quiet) runCatching { endSound() }
        if (chosen.vibrate && !quiet) {
            runCatching { context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(BUZZ_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
        moveOn(current, chosen, now)
    }

    /** New lengths apply at once to a stretch that has not been started; a started one keeps its own. */
    fun settingsChanged(changed: FocusSettings) {
        val current = _run.value ?: return
        if (current.fresh && !current.running) save(current.copy(leftMillis = minutes(changed.minutesOf(current.phase))))
    }

    /** Judged by the time since the phone started while that count still holds, so a clock change cannot end a stretch early or late. */
    private fun due(now: Long): Boolean {
        val sinceStart = memory.getLong(KEY_ENDS_SINCE_START, 0L)
        if (sinceStart > 0 && memory.getInt(KEY_BOOT, NO_BOOT) == bootCount()) return SystemClock.elapsedRealtime() >= sinceStart
        return (_run.value?.endsAt ?: return false) <= now
    }

    /** Played as a notification, so the phone's Do Not Disturb silences it as well. */
    private fun endSound() {
        val ringtone = RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)) ?: return
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        ringtone.play()
    }

    private fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, NO_BOOT)

    private fun moveOn(current: FocusRun, chosen: FocusSettings, now: Long) {
        if (current.warmUp) {
            save(current.copy(phase = FocusPhase.FOCUS, endsAt = null, leftMillis = minutes(chosen.focusMinutes), fresh = true, warmUp = false))
            return
        }
        val (phase, rounds) = FocusPlan.after(current.phase, current.roundsDone, chosen)
        val length = minutes(chosen.minutesOf(phase))
        val starts = chosen.nextStartsItself(current.phase)
        save(current.copy(phase = phase, roundsDone = rounds, endsAt = if (starts) now + length else null, leftMillis = length, fresh = !starts))
    }

    private fun save(run: FocusRun) {
        val endsSinceStart = run.endsAt?.let { SystemClock.elapsedRealtime() + (it - System.currentTimeMillis()) }
        memory.edit()
            .putString(KEY_TASK, run.taskId)
            .putString(KEY_NAME, run.taskName)
            .putInt(KEY_PHASE, run.phase.ordinal)
            .putInt(KEY_ROUNDS, run.roundsDone)
            .putLong(KEY_ENDS_AT, run.endsAt ?: 0L)
            .putLong(KEY_LEFT, run.leftMillis)
            .putBoolean(KEY_FRESH, run.fresh)
            .putBoolean(KEY_WARM, run.warmUp)
            .putLong(KEY_ENDS_SINCE_START, endsSinceStart ?: 0L)
            .putInt(KEY_BOOT, bootCount())
            .apply()
        _run.value = run
        alarms.cancel(broadcast(ACTION_END))
        endsSinceStart?.let(::setEndAlarm)
        show(run)
        watch(run.taskId)
    }

    private fun read(): FocusRun? {
        val task = memory.getString(KEY_TASK, null) ?: return null
        return FocusRun(
            taskId = task,
            taskName = memory.getString(KEY_NAME, "").orEmpty(),
            phase = FocusPhase.entries.getOrElse(memory.getInt(KEY_PHASE, 0)) { FocusPhase.FOCUS },
            roundsDone = memory.getInt(KEY_ROUNDS, 0),
            endsAt = memory.getLong(KEY_ENDS_AT, 0L).takeIf { it > 0 },
            leftMillis = memory.getLong(KEY_LEFT, 0L),
            fresh = memory.getBoolean(KEY_FRESH, true),
            warmUp = memory.getBoolean(KEY_WARM, false),
        )
    }

    private fun show(run: FocusRun) {
        makeChannel()
        val phase = context.getString(phaseName(run.phase))
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_focus)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openScreen(run.taskId))
            .setContentText(run.taskName.ifBlank { context.getString(R.string.focus_free_name) })
        when {
            run.running -> builder
                .setContentTitle(if (run.warmUp) context.getString(R.string.focus_warm_up) else phase)
                .setWhen(run.endsAt ?: 0L)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .addAction(0, context.getString(R.string.focus_pause), broadcast(ACTION_PAUSE))
                .addAction(0, context.getString(R.string.focus_skip), broadcast(ACTION_SKIP))
            run.fresh -> builder
                .setContentTitle(context.getString(R.string.focus_ready, phase))
                .setShowWhen(false)
                .addAction(0, context.getString(R.string.focus_start), broadcast(ACTION_RESUME))
            else -> builder
                .setContentTitle(context.getString(R.string.focus_paused, phase, clockOf(run.leftMillis)))
                .setShowWhen(false)
                .addAction(0, context.getString(R.string.focus_resume), broadcast(ACTION_RESUME))
        }
        builder.addAction(0, context.getString(R.string.focus_stop), broadcast(ACTION_STOP))
        runCatching { notifications.notify(NOTIFICATION, builder.build()) }
    }

    /** @param endsSinceStart the end as time since the phone started, which a clock change does not move */
    private fun setEndAlarm(endsSinceStart: Long) {
        val end = broadcast(ACTION_END)
        val type = AlarmManager.ELAPSED_REALTIME_WAKEUP
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(type, endsSinceStart, end) else alarms.setAndAllowWhileIdle(type, endsSinceStart, end)
        } catch (permissionTakenAway: SecurityException) {
            alarms.setAndAllowWhileIdle(type, endsSinceStart, end)
        }
    }

    private fun makeChannel() {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.focus_channel), NotificationManager.IMPORTANCE_LOW),
        )
    }

    /** Opens the app on the focus screen of [taskId]; the main activity reads the extra. */
    private fun openScreen(taskId: String): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_SCREEN,
        Intent(Intent.ACTION_VIEW)
            .setPackage(context.packageName)
            .setComponent(context.packageManager.getLaunchIntentForPackage(context.packageName)?.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_FOCUS_TASK_ID, taskId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun broadcast(action: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        ACTIONS.indexOf(action) + REQUEST_FIRST_ACTION,
        Intent(context, FocusReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun minutes(count: Int): Long = count * MILLIS_PER_MINUTE

    companion object {
        /** On the intent that opens the app from the focus notification: the task whose focus screen to show. */
        const val EXTRA_FOCUS_TASK_ID = "com.karan.anuj.focus.TASK_ID"

        internal const val ACTION_END = "com.karan.anuj.focus.END"
        internal const val ACTION_PAUSE = "com.karan.anuj.focus.PAUSE"
        internal const val ACTION_RESUME = "com.karan.anuj.focus.RESUME"
        internal const val ACTION_SKIP = "com.karan.anuj.focus.SKIP"
        internal const val ACTION_STOP = "com.karan.anuj.focus.STOP"
        private val ACTIONS = listOf(ACTION_END, ACTION_PAUSE, ACTION_RESUME, ACTION_SKIP, ACTION_STOP)

        private const val MEMORY = "focus_timer"
        private const val KEY_TASK = "task"
        private const val KEY_NAME = "name"
        private const val KEY_PHASE = "phase"
        private const val KEY_ROUNDS = "rounds"
        private const val KEY_ENDS_AT = "ends_at"
        private const val KEY_LEFT = "left"
        private const val KEY_FRESH = "fresh"
        private const val KEY_WARM = "warm_up"
        const val WARM_UP_MINUTES = 2
        private const val KEY_ENDS_SINCE_START = "ends_since_start"
        private const val KEY_BOOT = "boot"
        private const val NO_BOOT = -1
        private const val CHANNEL = "focus_timer"
        private const val NOTIFICATION = 7301
        private const val REQUEST_SCREEN = 40
        private const val REQUEST_FIRST_ACTION = 41
        private const val BUZZ_MILLIS = 600L
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}

@StringRes
internal fun phaseName(phase: FocusPhase): Int = when (phase) {
    FocusPhase.FOCUS -> R.string.focus_phase_focus
    FocusPhase.SHORT_BREAK -> R.string.focus_phase_short
    FocusPhase.LONG_BREAK -> R.string.focus_phase_long
}

/** "25:00", "4:59": the time left as a clock shows it. */
internal fun clockOf(millis: Long): String {
    val seconds = (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60

/** The focus timer is what tells others (the app blocker) whether a focus round runs. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class FocusModule {
    @Binds
    abstract fun bindFocusStatus(impl: FocusTimer): FocusStatus
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface FocusEntryPoint {
    fun focusTimer(): FocusTimer

    fun focusWrites(): WriteScope
}

/** Sets the end alarm and the notification again after a restart of the phone, an update of the app or a change of the phone's clock. */
class FocusRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, FocusEntryPoint::class.java)
        val pending = goAsync()
        entry.focusWrites().launch {
            try {
                entry.focusTimer().restore()
            } finally {
                pending.finish()
            }
        }
    }
}

/** The end alarm, and the buttons on the focus notification. */
class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, FocusEntryPoint::class.java)
        val timer = entry.focusTimer()
        val now = System.currentTimeMillis()
        when (intent.action) {
            FocusTimer.ACTION_PAUSE -> timer.pause(now)
            FocusTimer.ACTION_RESUME -> timer.resume(now)
            FocusTimer.ACTION_STOP -> timer.stop()
            FocusTimer.ACTION_SKIP, FocusTimer.ACTION_END -> {
                val pending = goAsync()
                entry.focusWrites().launch {
                    try {
                        if (intent.action == FocusTimer.ACTION_SKIP) timer.skip(now) else timer.finishIfDue(now)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
