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
import com.karan.anuj.R
import com.karan.anuj.core.domain.time.TimeSource
import com.karan.anuj.core.domain.track.CountStepsUseCase
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.StepReadingStore
import com.karan.anuj.core.domain.track.StepSource
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.restedHours
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val WATCH_CHANNEL = "watching"
private const val SLEEP_CHANNEL = "sleep_question"
private const val WATCH_NOTIFICATION = 7101
private const val SLEEP_NOTIFICATION = 7102

/** The phone may hold steps back and hand them over together this often, which lets its main chip sleep in between. */
private const val STEPS_HANDED_OVER_EVERY_MICROS = 60_000_000

/**
 * A stretch with the screen off shorter than this is not asked about.
 * Assumption pending confirmation: three hours; it should become a setting.
 */
private const val SHORTEST_SLEEP_HOURS = 3.0

private val ClockFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val HoursFormat = DecimalFormat("0.##")

/**
 * Stays running so that two things are noticed as they happen: the steps
 * the phone counts, and long stretches in which the phone is not touched.
 *
 * The step sensor only counts while something is listening to it, and it
 * says nothing until a step is taken, so reading it now and then misses
 * steps; listening all the time does not. The phone hands the steps over
 * in batches, so this costs very little.
 *
 * A running service must show a notification. This one is in a channel of
 * its own at the lowest importance: no sound, nothing on the lock screen.
 */
@AndroidEntryPoint
class WatchService : Service(), SensorEventListener {

    @Inject lateinit var countSteps: CountStepsUseCase
    @Inject lateinit var time: TimeSource

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sensors get() = getSystemService(SensorManager::class.java)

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
                    restedHours(since, time.nowMillis(), SHORTEST_SLEEP_HOURS)?.let { askAboutSleep(since, time.nowMillis(), it) }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(WATCH_CHANNEL, getString(R.string.watch_channel), NotificationManager.IMPORTANCE_MIN),
        )
        notifications.createNotificationChannel(
            NotificationChannel(SLEEP_CHANNEL, getString(R.string.sleep_channel), NotificationManager.IMPORTANCE_LOW),
        )
        ServiceCompat.startForeground(
            this,
            WATCH_NOTIFICATION,
            NotificationCompat.Builder(this, WATCH_CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(getString(R.string.watch_title))
                .setOngoing(true)
                .setSilent(true)
                .build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0,
        )
        sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, STEPS_HANDED_OVER_EVERY_MICROS)
        }
        val screenChanges = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }
        ContextCompat.registerReceiver(this, screen, screenChanges, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    /** If the phone stops the service to free memory, it is started again when memory allows. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onSensorChanged(event: SensorEvent) {
        val total = event.values.first().toLong()
        scope.launch { countSteps.reading(total) }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun askAboutSleep(from: Long, until: Long, hours: Double) {
        val zone = ZoneId.systemDefault()
        fun clock(at: Long) = Instant.ofEpochMilli(at).atZone(zone).format(ClockFormat)
        val yes = PendingIntent.getBroadcast(
            this,
            0,
            Intent(this, SleepAnswerReceiver::class.java).putExtra(SleepAnswerReceiver.EXTRA_HOURS, hours),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val no = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, SleepAnswerReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val question: Notification = NotificationCompat.Builder(this, SLEEP_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.sleep_question_title))
            .setContentText(getString(R.string.sleep_question_body, clock(from), clock(until), HoursFormat.format(hours)))
            .addAction(0, getString(R.string.sleep_question_yes), yes)
            .addAction(0, getString(R.string.sleep_question_no), no)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(SLEEP_NOTIFICATION, question)
    }

    override fun onDestroy() {
        sensors.unregisterListener(this)
        unregisterReceiver(screen)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, WatchService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WatchService::class.java))
        }

        internal fun dismissSleepQuestion(context: Context) {
            context.getSystemService(NotificationManager::class.java).cancel(SLEEP_NOTIFICATION)
        }
    }
}

/** Takes the answer to "were you asleep?": yes writes the hours to the Sleep tracker, no writes nothing. */
@AndroidEntryPoint
class SleepAnswerReceiver : BroadcastReceiver() {

    @Inject lateinit var record: RecordTrackEntryUseCase

    override fun onReceive(context: Context, intent: Intent) {
        WatchService.dismissSleepQuestion(context)
        val hours = intent.getDoubleExtra(EXTRA_HOURS, 0.0)
        if (hours <= 0.0) return
        /** The write is short, but the phone may end a receiver the moment it returns; this asks it to wait. */
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                record.amount(Tracker.Sleep, hours)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_HOURS = "hours"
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
 * switched it on. It is started from here and not from the background
 * because the phone only lets an app start such a service while the app is
 * on screen; this is also what brings it back after the phone restarts.
 */
@Composable
fun KeepWatching() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val parts = EntryPointAccessors.fromApplication(context.applicationContext, WatchEntryPoint::class.java)
        if (parts.store().isOn() && parts.source().available && parts.source().permitted) WatchService.start(context)
    }
}
