package com.karan.anuj.steps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.karan.anuj.MainActivity
import com.karan.anuj.R
import com.karan.anuj.core.domain.time.TimeSource
import com.karan.anuj.core.domain.track.CountStepsUseCase
import com.karan.anuj.core.domain.track.ObserveTrackedDayUseCase
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.StepReadingStore
import com.karan.anuj.core.domain.track.StepSource
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.restedHours
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val WATCH_CHANNEL = "watching"
private const val SLEEP_CHANNEL = "sleep_question"
private const val WATCH_NOTIFICATION = 7101
private const val SLEEP_NOTIFICATION = 7102

/** The phone may hold steps back and hand them over together this often, which lets its main chip sleep in between. */
private const val STEPS_HANDED_OVER_EVERY_MICROS = 30_000_000

/**
 * A stretch with the screen off shorter than this is not asked about.
 * Assumption pending confirmation: three hours; it should become a setting.
 */
const val SHORTEST_SLEEP_HOURS = 3.0

private val ClockFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val HoursFormat = DecimalFormat("0.##")
private val StepsFormat = DecimalFormat("#,##0")

/** A stretch of time written the way the Sleep card lists it: "11:40 PM – 6:50 AM". */
fun sleepLabel(fromMillis: Long, untilMillis: Long): String {
    val zone = ZoneId.systemDefault()
    fun clock(at: Long) = Instant.ofEpochMilli(at).atZone(zone).format(ClockFormat)
    return "${clock(fromMillis)} – ${clock(untilMillis)}"
}

/**
 * Stays running so that two things are noticed as they happen: the steps
 * the phone counts, and long stretches in which the phone is not touched.
 * Each is switched on by itself, on its own card of the Track screen; the
 * watcher runs while either is on and does only what is switched on.
 *
 * The step sensor only counts while something is listening to it, and it
 * says nothing until a step is taken, so reading it now and then misses
 * steps; listening all the time does not. The phone hands the steps over
 * in batches, so this costs very little.
 *
 * A running service must show a notification. This one says how many steps
 * today has come to, is silent, and opens the app when tapped.
 */
@AndroidEntryPoint
class WatchService : Service(), SensorEventListener {

    @Inject lateinit var countSteps: CountStepsUseCase
    @Inject lateinit var observeDay: ObserveTrackedDayUseCase
    @Inject lateinit var store: StepReadingStore
    @Inject lateinit var time: TimeSource

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sensors get() = getSystemService(SensorManager::class.java)
    private val notifications get() = getSystemService(NotificationManager::class.java)
    private var watchingScreen = false

    /** When the screen last went off, while it is off. */
    private var restingSince: Long? = null

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> restingSince = time.nowMillis()
                /** Asked only once the phone has been unlocked: the question never wakes anyone, it waits for them. */
                Intent.ACTION_USER_PRESENT -> {
                    val since = restingSince ?: return
                    restingSince = null
                    val now = time.nowMillis()
                    if (restedHours(since, now, SHORTEST_SLEEP_HOURS) != null) askAboutSleep(since, now)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(WATCH_CHANNEL, getString(R.string.watch_channel), NotificationManager.IMPORTANCE_LOW),
        )
        notifications.createNotificationChannel(
            NotificationChannel(SLEEP_CHANNEL, getString(R.string.sleep_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        ServiceCompat.startForeground(
            this,
            WATCH_NOTIFICATION,
            standing(getString(R.string.watch_title_starting)),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0,
        )
        _running.value = true
        scope.launch {
            val steps = store.isOn()
            val sleep = store.isSleepOn()
            if (steps) {
                sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
                    sensors.registerListener(this@WatchService, it, SensorManager.SENSOR_DELAY_NORMAL, STEPS_HANDED_OVER_EVERY_MICROS)
                }
                showStepsSoFar()
            } else {
                notifications.notify(WATCH_NOTIFICATION, standing(getString(R.string.watch_title_sleep)))
            }
            if (sleep) {
                val screenChanges = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }
                ContextCompat.registerReceiver(this@WatchService, screen, screenChanges, ContextCompat.RECEIVER_NOT_EXPORTED)
                watchingScreen = true
            }
        }
    }

    /** If the phone stops the service to free memory, it is started again when memory allows. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onSensorChanged(event: SensorEvent) {
        val total = event.values.first().toLong()
        scope.launch {
            countSteps.reading(total)
            showStepsSoFar()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Puts today's steps, counted and typed in together, on the standing notification. */
    private suspend fun showStepsSoFar() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val day = observeDay(today.atStartOfDay(zone).toInstant().toEpochMilli(), today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()).first()
        val steps = (day.firstOrNull { it.tracker == Tracker.Steps }?.summary as? TrackSummary.Total)?.amount ?: 0.0
        notifications.notify(WATCH_NOTIFICATION, standing(getString(R.string.watch_title_steps, StepsFormat.format(steps))))
    }

    private fun standing(title: String): Notification =
        NotificationCompat.Builder(this, WATCH_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(getString(R.string.watch_text))
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()

    private fun askAboutSleep(from: Long, until: Long) {
        fun answer(code: Int, asleep: Boolean) = PendingIntent.getBroadcast(
            this,
            code,
            Intent(this, SleepAnswerReceiver::class.java).apply {
                if (asleep) {
                    putExtra(SleepAnswerReceiver.EXTRA_FROM, from)
                    putExtra(SleepAnswerReceiver.EXTRA_UNTIL, until)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val hours = restedHours(from, until, minimumHours = 0.0) ?: return
        val question = NotificationCompat.Builder(this, SLEEP_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.sleep_question_title))
            .setContentText(getString(R.string.sleep_question_body, sleepLabel(from, until), HoursFormat.format(hours)))
            .addAction(0, getString(R.string.sleep_question_yes), answer(0, asleep = true))
            .addAction(0, getString(R.string.sleep_question_no), answer(1, asleep = false))
            .setAutoCancel(true)
            .build()
        notifications.notify(SLEEP_NOTIFICATION, question)
    }

    override fun onDestroy() {
        _running.value = false
        sensors.unregisterListener(this)
        if (watchingScreen) unregisterReceiver(screen)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private val _running = MutableStateFlow(false)

        /** True while the watcher is alive in this run of the app, so a screen can say when the phone has stopped it. */
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, WatchService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WatchService::class.java))
        }

        /** Stops and starts it, so it takes up what is switched on now and listens to the sensor afresh. */
        fun restart(context: Context) {
            stop(context)
            start(context)
        }

        internal fun dismissSleepQuestion(context: Context) {
            context.getSystemService(NotificationManager::class.java).cancel(SLEEP_NOTIFICATION)
        }
    }
}

/** Takes the answer to "were you asleep?": yes writes that stretch to the Sleep tracker, no writes nothing. */
@AndroidEntryPoint
class SleepAnswerReceiver : BroadcastReceiver() {

    @Inject lateinit var record: RecordTrackEntryUseCase

    override fun onReceive(context: Context, intent: Intent) {
        WatchService.dismissSleepQuestion(context)
        val from = intent.getLongExtra(EXTRA_FROM, 0)
        val until = intent.getLongExtra(EXTRA_UNTIL, 0)
        if (until <= from) return
        /** The write is short, but the phone may end a receiver the moment it returns; this asks it to wait. */
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                record.sleep(from, until, sleepLabel(from, until))
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_FROM = "from"
        const val EXTRA_UNTIL = "until"
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WatchEntryPoint {
    fun store(): StepReadingStore
    fun source(): StepSource
}

/**
 * Starts the watcher when the app comes to the front, if the user has
 * switched on anything it does. It is started from here and not from the
 * background because the phone only lets an app start such a service while
 * the app is on screen; this is also what brings it back after the phone
 * restarts or after the phone has stopped it.
 */
@Composable
fun KeepWatching() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val parts = EntryPointAccessors.fromApplication(context.applicationContext, WatchEntryPoint::class.java)
        val steps = parts.store().isOn() && parts.source().available && parts.source().permitted
        if (steps || parts.store().isSleepOn()) WatchService.start(context)
    }
}
