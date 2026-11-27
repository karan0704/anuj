package com.karan.anuj

import com.karan.anuj.notes.NotesWidget
import com.karan.anuj.widget.TodayWidget
import com.karan.anuj.core.ui.components.Unlocker
import com.karan.anuj.notes.NoteRequest
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.SleepNowStore
import com.karan.anuj.core.domain.trial.TestCopy
import com.karan.anuj.core.security.BiometricAuthenticator
import com.karan.anuj.core.security.LockState
import com.karan.anuj.core.ui.components.Hand
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.OneHand
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.core.ui.theme.AnujTheme
import com.karan.anuj.feature.reminder.platform.ReminderLinks
import com.karan.anuj.feature.task.focus.FocusTimer
import com.karan.anuj.navigation.AnujApp
import com.karan.anuj.steps.sleepLabel
import com.karan.anuj.ui.lock.LockScreen
import com.karan.anuj.ui.onboarding.OnboardingScreen
import com.karan.anuj.ui.trial.TestCopyEndedScreen
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The app's only activity. It is a FragmentActivity because the system unlock
 * prompt needs one to attach to.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var authenticator: BiometricAuthenticator

    @Inject
    lateinit var sleepNow: SleepNowStore

    @Inject
    lateinit var record: RecordTrackEntryUseCase

    private val viewModel: MainViewModel by viewModels()

    /** The task a tapped reminder asked to open, until the app has opened it. */
    private var taskToOpen by mutableStateOf<String?>(null)

    /** The task whose focus screen the focus notification asked for, until the app has opened it. */
    private var focusToOpen by mutableStateOf<String?>(null)

    /** A note asked for by the shortcut, the tile or a share from another app, until the app has opened it. */
    private var noteRequest by mutableStateOf<NoteRequest?>(null)
    private var routeToOpen by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        /** Only on a fresh start: after a rotation the same intent is delivered again and must not reopen the task. */
        if (savedInstanceState == null) taskToOpen = intent.getStringExtra(ReminderLinks.EXTRA_TASK_ID)
        if (savedInstanceState == null) focusToOpen = intent.getStringExtra(FocusTimer.EXTRA_FOCUS_TASK_ID)
        if (savedInstanceState == null) noteRequest = NoteRequest.from(intent)
        if (savedInstanceState == null) takeSleepingSince(intent)
        if (savedInstanceState == null) routeToOpen = debugRoute(intent)

        val asBuilt = isBuiltAs(BuildConfig.TEST_COPY_SIGNED_BY)
        val copy = TestCopy.endingOn(BuildConfig.TEST_COPY_LAST_DAY)

        /** Only a test copy keeps its own date; the developer's build goes by the phone's. */
        val copyDay = if (copy.lastDay != null) testCopyToday() else LocalDate.now()

        setContent {
            val root by viewModel.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (root?.settings?.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM, null -> systemDark
            }

            /**
             * The status and navigation bar icons follow the app's own theme
             * choice rather than the phone's, otherwise picking Dark on a
             * light-mode phone would leave dark icons on a dark background.
             */
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }

            AnujTheme(
                darkTheme = dark,
                palette = AnujPalette.named(root?.settings?.colourStyle?.name),
                textScaleFactor = root?.settings?.textScale?.factor ?: 1f,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val current = root
                    val lockAvailable = authenticator.isAvailable(this)
                    when {
                        /** A test copy past its last day, or one that is not as it was built, shows nothing else, whatever is stored or however it is locked. */
                        copy.hasEnded(copyDay) || !asBuilt -> TestCopyEndedScreen()

                        current == null || current.lock == LockState.CHECKING -> Unit

                        current.lock == LockState.LOCKED -> LockScreen(onUnlockRequested = ::promptUnlock)

                        !current.settings.onboardingDone -> OnboardingScreen(
                            lockAvailable = lockAvailable,
                            onEnableLock = { onDone -> confirmThenEnableLock(onDone) },
                            onFinished = viewModel::finishOnboarding,
                        )

                        else -> CompositionLocalProvider(
                            LocalOneHand provides OneHand(
                                hand = Hand.named(current.settings.handSide.name),
                                lowerLists = current.settings.lowerLists,
                                reachFraction = current.settings.thumbReach.fraction,
                                glideFriction = current.settings.listGlide.friction,
                                swipeFraction = current.settings.swipeDistance.fraction,
                            ),
                        ) {
                            AnujApp(
                                lockAvailable = lockAvailable,
                                onAppLockToggled = { enable ->
                                    if (enable) confirmThenEnableLock() else viewModel.setAppLock(false)
                                },
                                onForeground = viewModel::onForeground,
                                taskToOpen = taskToOpen,
                                onTaskOpened = { taskToOpen = null },
                                focusToOpen = focusToOpen,
                                onFocusOpened = { focusToOpen = null },
                                noteRequest = noteRequest,
                                onNoteRequestHandled = { noteRequest = null },
                                routeToOpen = routeToOpen,
                                onRouteOpened = { routeToOpen = null },
                                unlocker = Unlocker(available = lockAvailable) { answer ->
                                    authenticator.authenticate(
                                        activity = this,
                                        title = getString(R.string.note_unlock_title),
                                        subtitle = getString(R.string.note_unlock_subtitle),
                                        onSuccess = { answer(true) },
                                        onCancelled = { answer(false) },
                                    )
                                },
                                copyEndsOn = copy.lastDay.takeIf { copy.endsSoon(copyDay) },
                            )
                        }
                    }
                }
            }
        }
    }

    /** The widgets are filled again each time the app is left, so they show what was just written or ticked. */
    override fun onStop() {
        super.onStop()
        NotesWidget.refresh(this)
        TodayWidget.refresh(this)
    }

    /** A reminder tapped while the app is already open arrives here instead of starting the app again. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        taskToOpen = intent.getStringExtra(ReminderLinks.EXTRA_TASK_ID)
        intent.getStringExtra(FocusTimer.EXTRA_FOCUS_TASK_ID)?.let { focusToOpen = it }
        NoteRequest.from(intent)?.let { noteRequest = it }
        takeSleepingSince(intent)
        debugRoute(intent)?.let { routeToOpen = it }
    }

    /**
     * In a debug build the moment a sleep began can be handed in over the
     * cable, for when the developer went to sleep before the button for it
     * was on the phone:
     * `adb shell am start -n com.karan.anuj/.MainActivity --el sleeping_since <milliseconds>`.
     * Given the moment of waking as well (`--el sleeping_until`), the whole
     * stretch is recorded at once and no sleep is left under way.
     * Other builds ignore both, so no other app can start or record a sleep.
     */
    /**
     * In a debug build only, a screen can be opened from the computer, so a
     * build can be looked at screen by screen without tapping the phone:
     * `adb shell am start -n com.karan.anuj/.MainActivity --es open_route settings/places`.
     */
    private fun debugRoute(intent: Intent): String? = if (BuildConfig.DEBUG) intent.getStringExtra(EXTRA_OPEN_ROUTE) else null

    private fun takeSleepingSince(intent: Intent) {
        if (!BuildConfig.DEBUG) return
        val since = intent.getLongExtra(EXTRA_SLEEPING_SINCE, 0L)
        val until = intent.getLongExtra(EXTRA_SLEEPING_UNTIL, 0L)
        if (since <= 0L) return
        lifecycleScope.launch {
            if (until > since) record.sleep(since, until, sleepLabel(since, until)) else sleepNow.begin(since)
        }
    }

    private fun promptUnlock() {
        /**
         * If the phone's screen lock was removed after app lock was switched
         * on, there is nothing left to check against. Opening the app is the
         * only way to avoid shutting the user out of their own data.
         */
        if (!authenticator.isAvailable(this)) {
            viewModel.onUnlocked()
            return
        }
        authenticator.authenticate(
            activity = this,
            title = getString(R.string.lock_prompt_title),
            subtitle = getString(R.string.lock_prompt_subtitle),
            onSuccess = viewModel::onUnlocked,
        )
    }

    /** App lock is only switched on after one successful unlock, proving the user can get back in. */
    private fun confirmThenEnableLock(onDone: () -> Unit = {}) {
        authenticator.authenticate(
            activity = this,
            title = getString(R.string.lock_prompt_confirm_title),
            subtitle = getString(R.string.lock_prompt_confirm_subtitle),
            onSuccess = {
                viewModel.setAppLock(true)
                onDone()
            },
        )
    }

    private companion object {
        const val EXTRA_SLEEPING_SINCE = "sleeping_since"
        const val EXTRA_OPEN_ROUTE = "open_route"
        const val EXTRA_SLEEPING_UNTIL = "sleeping_until"
    }
}
