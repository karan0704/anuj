package com.karan.anuj.feature.task.focus

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import com.karan.anuj.core.domain.task.FocusPhase
import com.karan.anuj.core.domain.task.FocusPlan
import com.karan.anuj.core.domain.task.FocusSettings
import com.karan.anuj.core.domain.task.ObserveTaskDetailUseCase
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Where a focus session stands.
 *
 * @property endsAt when the running stretch ends; null while it waits to be started or is paused
 * @property leftMillis how long the stretch has left while it is not running
 * @property fresh the stretch has not been started yet, so new lengths from the settings still apply to it
 */
data class FocusRun(
    val taskId: String,
    val taskName: String,
    val phase: FocusPhase = FocusPhase.FOCUS,
    val roundsDone: Int = 0,
    val endsAt: Long? = null,
    val leftMillis: Long = 0,
    val fresh: Boolean = true,
) {
    val running: Boolean get() = endsAt != null

    fun leftAt(now: Long): Long = endsAt?.let { (it - now).coerceAtLeast(0) } ?: leftMillis
}

/**
 * The one focus session, kept outside any screen, as a phone's own timer
 * is: leaving the focus screen, going home or closing the app does not stop
 * or reset it. While a session is on, an ongoing notification shows it:
 * running, it counts down by itself (drawn by the phone, so nothing has to
 * stay awake) with Pause, Skip and Stop; paused or waiting, it says so with
 * Resume or Start. An exact alarm at the end sounds and buzzes as the focus
 * settings say and moves on to the next stretch, even with the app closed.
 *
 * What is running is kept in storage, so the alarm and the notification's
 * buttons find it after the app was closed.
 *
 * As in other focus apps, the session belongs to its task: once the task is
 * ticked done, moved to the trash or deleted, the session ends by itself.
 */
@Singleton
class FocusTimer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: TaskPreferencesUseCase,
    private val observeTask: ObserveTaskDetailUseCase,
    private val writes: WriteScope,
) {
    private val memory get() = context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    private val _run = MutableStateFlow(read())
    val run: StateFlow<FocusRun?> = _run.asStateFlow()

    /** Watches the session's task, to end the session when the task is done or gone. */
    private var watching: Job? = null
    private var watchedTask: String? = null

    init {
        _run.value?.let { watch(it.taskId) }
    }

    private fun watch(taskId: String) {
        if (watchedTask == taskId && watching?.isActive == true) return
        watching?.cancel()
        watchedTask = taskId
        watching = writes.launch {
            observeTask(TaskId(taskId)).first { it == null || it.task.isDone || it.task.stamps.isDeleted }
            if (_run.value?.taskId == taskId) stop()
        }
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
     * The stretch has run out: it sounds and buzzes as set, then moves on.
     * Both the end alarm and the open screen call this; whichever comes
     * first does it, so it happens once.
     */
    suspend fun finishIfDue(now: Long) {
        val current = _run.value ?: return
        val ends = current.endsAt ?: return
        if (ends > now) return
        val chosen = settings()
        if (_run.value != current) return
        if (chosen.sound) runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
        if (chosen.vibrate) {
            runCatching { context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(BUZZ_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
        moveOn(current, chosen, now)
    }

    /** New lengths apply at once to a stretch that has not been started; a started one keeps its own. */
    fun settingsChanged(changed: FocusSettings) {
        val current = _run.value ?: return
        if (current.fresh && !current.running) save(current.copy(leftMillis = minutes(changed.minutesOf(current.phase))))
    }

    private fun moveOn(current: FocusRun, chosen: FocusSettings, now: Long) {
        val (phase, rounds) = FocusPlan.after(current.phase, current.roundsDone, chosen)
        val length = minutes(chosen.minutesOf(phase))
        val starts = chosen.nextStartsItself(current.phase)
        save(current.copy(phase = phase, roundsDone = rounds, endsAt = if (starts) now + length else null, leftMillis = length, fresh = !starts))
    }

    private fun save(run: FocusRun) {
        memory.edit()
            .putString(KEY_TASK, run.taskId)
            .putString(KEY_NAME, run.taskName)
            .putInt(KEY_PHASE, run.phase.ordinal)
            .putInt(KEY_ROUNDS, run.roundsDone)
            .putLong(KEY_ENDS_AT, run.endsAt ?: 0L)
            .putLong(KEY_LEFT, run.leftMillis)
            .putBoolean(KEY_FRESH, run.fresh)
            .apply()
        _run.value = run
        alarms.cancel(broadcast(ACTION_END))
        run.endsAt?.let(::setEndAlarm)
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
            .setContentText(run.taskName)
        when {
            run.running -> builder
                .setContentTitle(phase)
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

    private fun setEndAlarm(endsAt: Long) {
        val end = broadcast(ACTION_END)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, end) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, end)
        } catch (permissionTakenAway: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, end)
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

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface FocusEntryPoint {
    fun focusTimer(): FocusTimer

    fun focusWrites(): WriteScope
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
