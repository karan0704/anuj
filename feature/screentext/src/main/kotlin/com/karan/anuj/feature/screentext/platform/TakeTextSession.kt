package com.karan.anuj.feature.screentext.platform

import android.app.assist.AssistContent
import android.app.assist.AssistStructure
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.karan.anuj.core.domain.screentext.Box
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.ClipActionsUseCase
import com.karan.anuj.core.domain.screentext.ClipSource
import com.karan.anuj.core.domain.settings.ObserveSettingsUseCase
import com.karan.anuj.feature.screentext.take.TakeOverlay
import com.karan.anuj.feature.screentext.take.TakeState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the frame over the screen needs from the rest of the app, gathered so the session asks for one thing. */
class TakeDesk @Inject constructor(
    val actions: ClipActionsUseCase,
    val buttons: ClipButtons,
    val reader: PictureTextReader,
    val settings: ObserveSettingsUseCase,
)

/** The phone builds the session itself, so it cannot be handed its parts; it asks the app for them through this. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TakeEntryPoint {
    fun takeDesk(): TakeDesk
}

/**
 * A Compose screen needs to be told when it is on show and when it is not.
 * An activity does that for its screens; a session's window belongs to no
 * activity, so this stands in for one.
 */
private class WindowOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
    }

    fun attachTo(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    fun reach(event: Lifecycle.Event) = registry.handleLifecycleEvent(event)
}

/**
 * One call of the assistant. The phone hands over what the app on screen
 * says about itself and a picture of the screen; this puts the frame over
 * that picture, and stays until the user goes back, so several pieces can
 * be taken from one screen.
 *
 * Both answers come a moment after the window is shown, each on its own, and
 * either can be missing: the user can switch them off in the phone's
 * settings, and a protected app sends neither.
 */
internal class TakeTextSession(context: Context) : VoiceInteractionSession(context) {

    private val desk = EntryPointAccessors.fromApplication(context.applicationContext, TakeEntryPoint::class.java).takeDesk()
    private val owner = WindowOwner()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val state = TakeState()

    /**
     * Asking the phone for the sound, for a short while, is how whatever is
     * playing underneath (a reel, a video, music) is told to pause. It is
     * given back when the window closes, which lets the player carry on.
     */
    private val quiet = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).build()
    private val sound get() = context.getSystemService(AudioManager::class.java)

    /** The timer of the newest message in the panel, so an older one cannot wipe a newer message early. */
    private var saying: Job? = null

    override fun onCreate() {
        super.onCreate()
        owner.reach(Lifecycle.Event.ON_CREATE)
    }

    /**
     * The owner is set on the window's outermost view as well as on the
     * Compose view, because Compose looks for it from the top of the window.
     */
    override fun onCreateContentView(): View = ComposeView(context).also { view ->
        listOfNotNull(view, window?.window?.decorView).forEach(owner::attachTo)
        view.setContent {
            TakeOverlay(state = state, desk = desk, onRun = ::run, onClose = ::hide)
        }
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val metrics = context.resources.displayMetrics
        val answers = listOf(SHOW_WITH_ASSIST, SHOW_WITH_SCREENSHOT).count { showFlags and it != 0 }
        state.begin(Box(0f, 0f, metrics.widthPixels.toFloat(), metrics.heightPixels.toFloat()), answers)
        sound.requestAudioFocus(quiet)
        owner.reach(Lifecycle.Event.ON_RESUME)
    }

    /** The older form of this call is the one overridden, because the phone still routes the newer one through it. */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onHandleAssist(data: Bundle?, structure: AssistStructure?, content: AssistContent?) {
        scope.launch {
            /** Reading the report asks the other app for it piece by piece, which is too slow for the main thread. */
            val lines = withContext(Dispatchers.Default) { structure?.textLines().orEmpty() }
            state.appAnswered(lines, structure?.source(context) ?: ClipSource())
        }
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        if (screenshot == null) {
            state.pictureAnswered(emptyList())
            return
        }
        val scale = state.screen.width / screenshot.width
        state.pictureArrived(screenshot.asImageBitmap(), screenshot.height * scale)
        scope.launch { state.pictureAnswered(desk.reader.read(screenshot, scale)) }
    }

    /**
     * Runs a button on the chosen text and says in the panel what happened.
     * The frame closes only for a button that opens something else.
     */
    private fun run(action: ClipAction) {
        val runner = desk.buttons.of(action.kind) ?: return
        val taken = state.taken()
        scope.launch {
            val message = runner.run(taken, action)
            if (runner.opensElsewhere && message == null) hide() else say(message)
        }
    }

    private fun say(message: Int?) {
        saying?.cancel()
        state.said = message
        saying = scope.launch {
            delay(MESSAGE_SHOWN_MILLIS)
            state.said = null
        }
    }

    /** The picture is let go of as soon as the window is gone, so a screen is never held longer than it was looked at. */
    override fun onHide() {
        scope.coroutineContext.job.cancelChildren()
        state.clear()
        sound.abandonAudioFocusRequest(quiet)
        owner.reach(Lifecycle.Event.ON_STOP)
        super.onHide()
    }

    override fun onDestroy() {
        scope.cancel()
        owner.reach(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    private companion object {
        const val MESSAGE_SHOWN_MILLIS = 2_000L
    }
}
