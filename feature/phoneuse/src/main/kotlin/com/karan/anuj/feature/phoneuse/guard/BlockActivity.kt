package com.karan.anuj.feature.phoneuse.guard

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.phoneuse.AppBlockUseCase
import com.karan.anuj.core.domain.phoneuse.AppRules
import com.karan.anuj.core.domain.phoneuse.BlockSettings
import com.karan.anuj.core.domain.phoneuse.BlockVerdict
import com.karan.anuj.core.domain.phoneuse.LockReason
import com.karan.anuj.core.domain.settings.AppSettings
import com.karan.anuj.core.domain.settings.ObserveSettingsUseCase
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.ui.components.ButtonPair
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.core.ui.theme.AnujTheme
import com.karan.anuj.feature.phoneuse.R
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class BlockViewModel @Inject constructor(
    observeSettings: ObserveSettingsUseCase,
    block: AppBlockUseCase,
    val memory: GuardMemory,
) : ViewModel() {
    val app: StateFlow<AppSettings> = observeSettings().stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val rules: StateFlow<BlockSettings> = block.observe().stateIn(viewModelScope, SharingStarted.Eagerly, BlockSettings())
}

/** Which of the guard's screens is shown. */
private enum class Shown { LOCKED, PAUSE, ASK, REST }

/**
 * The guard's screens over a chosen app: the lock (with only "Go home": the
 * blocker is strict), the breathing pause, the question of how long, and
 * the eye rest. Laid out in the clean, centred way of OnePlus's OxygenOS:
 * one large picture, a few words in plain type, soft spring animations.
 */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {

    private val viewModel: BlockViewModel by viewModels()
    private var shownIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        shownIntent = intent
        setContent {
            val app by viewModel.app.collectAsStateWithLifecycle()
            val rules by viewModel.rules.collectAsStateWithLifecycle()
            val dark = when (app.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            AnujTheme(darkTheme = dark, palette = AnujPalette.named(app.colourStyle.name), textScaleFactor = app.textScale.factor) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    shownIntent?.let { GuardScreen(it, rules) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shownIntent = intent
    }

    @Composable
    private fun GuardScreen(intent: Intent, rules: BlockSettings) {
        val app = intent.getStringExtra(EXTRA_APP).orEmpty()
        var shown by remember(intent) { mutableStateOf(Shown.entries.getOrElse(intent.getIntExtra(EXTRA_KIND, 0)) { Shown.LOCKED }) }
        val label = remember(app) { labelOf(app) }
        val icon = remember(app) { iconOf(app) }
        BackHandler { if (shown == Shown.REST) finish() else goHome() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(ScreenPadding),
        ) {
            when (shown) {
                Shown.LOCKED -> Locked(
                    label = label,
                    icon = icon,
                    reason = LockReason.entries.getOrElse(intent.getIntExtra(EXTRA_REASON, 0)) { LockReason.SET_TIME },
                    until = intent.getLongExtra(EXTRA_UNTIL, 0L).takeIf { it > 0 },
                    onHome = ::goHome,
                )
                Shown.PAUSE -> Pause(label, icon, intent.getIntExtra(EXTRA_SECONDS, PAUSE_FALLBACK), onClose = ::goHome) {
                    viewModel.memory.passPause(app)
                    if (rules.rules[app]?.askEachOpen == true) shown = Shown.ASK else finish()
                }
                Shown.ASK -> AskHowLong(label, icon, onClose = ::goHome) { minutes ->
                    viewModel.memory.startSession(app, minutes, System.currentTimeMillis())
                    finish()
                }
                Shown.REST -> EyeRest(intent.getIntExtra(EXTRA_MINUTES, 2), onDone = ::finish, onEnd = ::chime)
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun labelOf(app: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(app, 0)).toString()
    }.getOrDefault(app)

    private fun iconOf(app: String): Drawable? = runCatching { packageManager.getApplicationIcon(app) }.getOrNull()

    /** The eyes may open: a soft sound as a notification (so the phone's Do Not Disturb applies) and a short buzz. */
    private fun chime() {
        runCatching {
            RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }?.play()
        }
        runCatching { getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(BUZZ_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    companion object {
        private const val EXTRA_APP = "app"
        private const val EXTRA_KIND = "kind"
        private const val EXTRA_REASON = "reason"
        private const val EXTRA_UNTIL = "until"
        private const val EXTRA_SECONDS = "seconds"
        private const val EXTRA_MINUTES = "minutes"
        private const val PAUSE_FALLBACK = 10
        private const val BUZZ_MILLIS = 400L

        /** The screen for what the rules decided about [app]. */
        fun intent(context: Context, app: String, verdict: BlockVerdict): Intent {
            val intent = Intent(context, BlockActivity::class.java).putExtra(EXTRA_APP, app)
            when (verdict) {
                is BlockVerdict.Locked -> intent.putExtra(EXTRA_KIND, Shown.LOCKED.ordinal)
                    .putExtra(EXTRA_REASON, verdict.reason.ordinal)
                    .putExtra(EXTRA_UNTIL, verdict.until ?: 0L)
                is BlockVerdict.Pause -> intent.putExtra(EXTRA_KIND, Shown.PAUSE.ordinal).putExtra(EXTRA_SECONDS, verdict.seconds)
                BlockVerdict.AskHowLong -> intent.putExtra(EXTRA_KIND, Shown.ASK.ordinal)
                BlockVerdict.Open -> Unit
            }
            return intent
        }

        /** The eye rest: close the eyes for [minutes]. */
        fun rest(context: Context, minutes: Int): Intent =
            Intent(context, BlockActivity::class.java).putExtra(EXTRA_KIND, Shown.REST.ordinal).putExtra(EXTRA_MINUTES, minutes)
    }
}

/** The app's own icon in its own shape (never clipped to a circle), springing in as it does when an app opens on OxygenOS. */
@Composable
private fun AppPicture(icon: Drawable?, badge: @Composable (() -> Unit)? = null) {
    val grow = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
    Box(contentAlignment = Alignment.BottomEnd, modifier = Modifier.scale(grow.value)) {
        val bitmap = remember(icon) { icon?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap() }
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, modifier = Modifier.size(PictureSize))
        } else {
            Box(Modifier.size(PictureSize).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        }
        badge?.invoke()
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Light, textAlign = TextAlign.Center)
}

@Composable
private fun Line(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Locked(label: String, icon: Drawable?, reason: LockReason, until: Long?, onHome: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val time = until?.let { DateFormat.getTimeFormat(context).format(Date(it)) }
    AppPicture(icon) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(BadgeSize).clip(CircleShape).background(MaterialTheme.colorScheme.error),
        ) { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(18.dp)) }
    }
    Spacer(Modifier.height(GroupGap))
    Title(stringResource(R.string.lock_title, label))
    Spacer(Modifier.height(RowGap))
    Line(
        when (reason) {
            LockReason.FOCUS -> stringResource(R.string.lock_focus)
            LockReason.SET_TIME -> stringResource(R.string.lock_set_time, time.orEmpty())
            LockReason.DAILY_LIMIT -> stringResource(R.string.lock_daily_limit)
            LockReason.AFTER_SESSION -> stringResource(R.string.lock_after_session, time.orEmpty())
        },
    )
    Spacer(Modifier.height(GroupGap * 2))
    PrimaryButton(text = stringResource(R.string.lock_home), icon = Icons.Filled.Home, onClick = onHome)
}

/** A circle that grows as the breath goes in and shrinks as it goes out, four seconds each way. */
@Composable
private fun Breathing(content: @Composable () -> Unit) {
    val breath = rememberInfiniteTransition(label = "breath")
    val size by breath.animateFloat(
        initialValue = BREATH_SMALL,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MILLIS), RepeatMode.Reverse),
        label = "size",
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(BreathSize)) {
        Box(Modifier.size(BreathSize).scale(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
        content()
    }
}

@Composable
private fun Pause(label: String, icon: Drawable?, seconds: Int, onClose: () -> Unit, onOpen: () -> Unit) {
    var left by remember { mutableIntStateOf(seconds) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(MILLIS_PER_SECOND)
            left--
        }
    }
    Breathing { AppPicture(icon) }
    Spacer(Modifier.height(GroupGap))
    Title(stringResource(if (left > 0) R.string.pause_breathe else R.string.pause_still, label))
    Spacer(Modifier.height(RowGap))
    Line(if (left > 0) stringResource(R.string.pause_left, left) else stringResource(R.string.pause_ask))
    Spacer(Modifier.height(GroupGap * 2))
    ButtonPair(
        negative = stringResource(R.string.pause_close),
        onNegative = onClose,
        positive = stringResource(R.string.pause_open, label),
        onPositive = onOpen,
        positiveEnabled = left == 0,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AskHowLong(label: String, icon: Drawable?, onClose: () -> Unit, onPick: (Int) -> Unit) {
    AppPicture(icon)
    Spacer(Modifier.height(GroupGap))
    Title(stringResource(R.string.ask_title, label))
    Spacer(Modifier.height(RowGap))
    Line(stringResource(R.string.ask_then_locked))
    Spacer(Modifier.height(GroupGap))
    AppRules.SESSION_CHOICES.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(RowGap), modifier = Modifier.fillMaxWidth().padding(vertical = RowGap / 2)) {
            pair.forEach { minutes ->
                OutlinedButton(onClick = { onPick(minutes) }, modifier = Modifier.weight(1f).height(ChoiceHeight)) {
                    Text(stringResource(R.string.ask_minutes, minutes), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    Spacer(Modifier.height(GroupGap))
    PrimaryButton(text = stringResource(R.string.pause_close), icon = Icons.Filled.Home, onClick = onClose)
}

@Composable
private fun EyeRest(minutes: Int, onDone: () -> Unit, onEnd: () -> Unit) {
    var left by remember { mutableIntStateOf(minutes * SECONDS_PER_MINUTE) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(MILLIS_PER_SECOND)
            left--
        }
        onEnd()
        delay(DONE_SHOWN_MILLIS)
        onDone()
    }
    Breathing {
        Text(
            "%d:%02d".format(left / SECONDS_PER_MINUTE, left % SECONDS_PER_MINUTE),
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Light,
        )
    }
    Spacer(Modifier.height(GroupGap))
    Icon(Icons.Filled.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(RowGap))
    Title(stringResource(if (left > 0) R.string.rest_title else R.string.rest_done, minutes))
    Spacer(Modifier.height(RowGap))
    Line(stringResource(if (left > 0) R.string.rest_line else R.string.rest_done_line))
    Spacer(Modifier.height(GroupGap * 2))
    PrimaryButton(text = stringResource(if (left > 0) R.string.rest_skip else R.string.rest_close), onClick = onDone)
}

private val PictureSize = 96.dp
private val BadgeSize = 32.dp
private val BreathSize = 220.dp
private val ChoiceHeight = 56.dp
private const val ICON_PX = 192
private const val BREATH_SMALL = 0.55f
private const val BREATH_MILLIS = 4_000
private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60
private const val DONE_SHOWN_MILLIS = 5_000L
