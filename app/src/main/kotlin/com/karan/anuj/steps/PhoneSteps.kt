package com.karan.anuj.steps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.karan.anuj.core.domain.meditate.Level
import com.karan.anuj.core.domain.meditate.MeditationLevelStore
import com.karan.anuj.core.domain.track.CountStepsUseCase
import com.karan.anuj.core.domain.track.SleepNowStore
import com.karan.anuj.core.domain.track.StepReadingStore
import com.karan.anuj.core.domain.track.StepSource
import com.karan.anuj.core.domain.track.TrackGoalStore
import com.karan.anuj.core.domain.track.Tracker
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * How long to wait for the phone to hand over its figure before giving up on this reading.
 * The sensor often says nothing until a step is taken, so a phone lying still may give none;
 * that is why the watcher listens all the time and this one-off reading is only a fallback.
 */
private const val READING_WAIT_MILLIS = 15_000L

/** How often the figure is read while the app is closed. The phone will not run it more often than every fifteen minutes. */
private const val READ_EVERY_MINUTES = 30L
private const val WORK_NAME = "count-steps"

/**
 * Reads the step sensor that the phone keeps running by itself. Listening
 * is only for the moment it takes to get one figure, so nothing is left
 * running and the battery is not touched.
 */
@Singleton
class PhoneStepSource @Inject constructor(@ApplicationContext private val context: Context) : StepSource {

    private val sensors get() = context.getSystemService(SensorManager::class.java)
    private val counter: Sensor? get() = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    override val available: Boolean get() = counter != null

    /** Before Android 10 reading steps needed no permission from the user. */
    override val permitted: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    override suspend fun totalSinceBoot(): Long? {
        val sensor = counter ?: return null
        return withTimeoutOrNull(READING_WAIT_MILLIS) {
            suspendCancellableCoroutine { waiting ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        sensors.unregisterListener(this)
                        if (waiting.isActive) waiting.resume(event.values.first().toLong())
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                waiting.invokeOnCancellation { sensors.unregisterListener(listener) }
            }
        }
    }
}

private val Context.stepStore: DataStore<Preferences> by preferencesDataStore(name = "step_counter")

/** One number that is rewritten with every reading, so it is kept in a small settings file and not in the database. */
@Singleton
class DataStoreStepReadingStore @Inject constructor(
    @ApplicationContext private val context: Context
) : StepReadingStore {

    override suspend fun last(): Long? = context.stepStore.data.first()[LAST_TOTAL]

    override suspend fun save(total: Long) {
        context.stepStore.edit { it[LAST_TOTAL] = total }
    }

    override suspend fun isOn(): Boolean = context.stepStore.data.first()[ON] ?: false

    override suspend fun setOn(on: Boolean) {
        context.stepStore.edit { it[ON] = on }
    }

    override suspend fun isSleepOn(): Boolean = context.stepStore.data.first()[SLEEP_ON] ?: false

    override suspend fun setSleepOn(on: Boolean) {
        context.stepStore.edit { it[SLEEP_ON] = on }
    }

    private companion object {
        val LAST_TOTAL = longPreferencesKey("last_total")
        val ON = booleanPreferencesKey("counting_on")
        val SLEEP_ON = booleanPreferencesKey("sleep_asking_on")
    }
}

/** The goals the user has set, one number per tracker, in the same small settings file as the counting switches. */
@Singleton
class DataStoreTrackGoalStore @Inject constructor(@ApplicationContext private val context: Context) : TrackGoalStore {

    override val goals: Flow<Map<Tracker, Double>> = context.stepStore.data.map { stored ->
        Tracker.all.mapNotNull { tracker -> stored[keyOf(tracker)]?.let { tracker to it } }.toMap()
    }

    override suspend fun set(tracker: Tracker, goal: Double) {
        if (goal > 0) context.stepStore.edit { it[keyOf(tracker)] = goal }
    }

    private fun keyOf(tracker: Tracker) = doublePreferencesKey("goal_" + tracker.key)
}

/** The level the user meditates at, in the same small settings file as the other tracking choices. */
@Singleton
class DataStoreMeditationLevelStore @Inject constructor(
    @ApplicationContext private val context: Context
) : MeditationLevelStore {

    override val level: Flow<Level> = context.stepStore.data.map { stored -> Level.entries.firstOrNull {
        it.name == stored[LEVEL]
    } ?: Level.BEGINNER }

    override suspend fun set(level: Level) {
        context.stepStore.edit { it[LEVEL] = level.name }
    }

    private companion object {
        val LEVEL = stringPreferencesKey("meditation_level")
    }
}

/** The moment a sleep under way began, in the same small settings file as the other tracking choices. */
@Singleton
class DataStoreSleepNowStore @Inject constructor(@ApplicationContext private val context: Context) : SleepNowStore {

    override val since: Flow<Long?> = context.stepStore.data.map { it[SLEEPING_SINCE] }

    override suspend fun begin(atMillis: Long) {
        context.stepStore.edit { it[SLEEPING_SINCE] = atMillis }
    }

    override suspend fun end() {
        context.stepStore.edit { it.remove(SLEEPING_SINCE) }
    }

    private companion object {
        val SLEEPING_SINCE = longPreferencesKey("sleeping_since")
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StepsModule {
    @Binds abstract fun source(impl: PhoneStepSource): StepSource

    @Binds abstract fun store(impl: DataStoreStepReadingStore): StepReadingStore

    @Binds abstract fun goals(impl: DataStoreTrackGoalStore): TrackGoalStore
    @Binds abstract fun sleepNow(impl: DataStoreSleepNowStore): SleepNowStore

    @Binds abstract fun level(impl: DataStoreMeditationLevelStore): MeditationLevelStore
}

/** The phone builds the worker itself, so the worker asks the app for what it needs through this. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface StepsEntryPoint {
    fun countSteps(): CountStepsUseCase
}

/** Reads the figure in the background now and then, so the day's steps are right even if the app is never opened. */
class StepCountWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        EntryPointAccessors.fromApplication(applicationContext, StepsEntryPoint::class.java).countSteps()()
        return Result.success()
    }

    companion object {
        /** Safe to call again and again: a schedule that is already there is left as it is. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<StepCountWorker>(READ_EVERY_MINUTES, TimeUnit.MINUTES).build(),
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
