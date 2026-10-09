package com.karan.anuj.feature.voice.dictate

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.voice.Speech
import com.karan.anuj.core.domain.voice.TalkUseCase
import com.karan.anuj.core.domain.voice.VoiceSettingsUseCase
import com.karan.anuj.feature.voice.R
import com.karan.anuj.feature.voice.platform.VoiceRunner
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@HiltViewModel
class DictationViewModel @Inject constructor(
    private val talk: TalkUseCase,
    private val settings: VoiceSettingsUseCase,
    private val runner: VoiceRunner,
) : ViewModel() {

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()
    private var job: Job? = null

    val canUseMicrophone: Boolean get() = runner.canUseMicrophone

    /**
     * Listens until it is tapped again, handing each finished sentence to
     * [onText] as it comes. A pause in speaking does not switch it off: a
     * stretch of silence is simply listened through. Only a failure of the
     * microphone itself ends it without a tap.
     */
    fun toggle(onText: (String) -> Unit) {
        if (job?.isActive == true) {
            stop()
            return
        }
        _listening.value = true
        job = viewModelScope.launch {
            val wait = settings.observe().first().listenSeconds * MILLIS_PER_SECOND
            try {
                while (isActive) {
                    val heard = withTimeoutOrNull(wait) { talk.listen().first { it !is Speech.Partial } }
                    if (heard is Speech.Failed) break
                    if (heard is Speech.Final && heard.text.isNotBlank()) onText(heard.text.replaceFirstChar { it.uppercase() })
                }
            } finally {
                _listening.value = false
            }
        }
    }

    fun stop() {
        job?.cancel()
        _listening.value = false
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}

/**
 * The microphone on a text field: tap, say it, and the words fill the field.
 * It stays on until it is tapped again, and while it is on short strips
 * drift in towards it from both sides, so it is plain that it is listening.
 * It is what makes typing optional everywhere a name or a note is asked for.
 *
 * @param onText receives what was said, starting with a capital letter
 */
@Composable
fun DictationButton(
    onText: (String) -> Unit,
    viewModel: DictationViewModel = hiltViewModel(),
) {
    val listening by viewModel.listening.collectAsStateWithLifecycle()
    val deliver by rememberUpdatedState(onText)
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.toggle { deliver(it) }
    }
    DisposableEffect(Unit) { onDispose { viewModel.stop() } }

    IconButton(
        modifier = if (listening) Modifier.listeningStrips(MaterialTheme.colorScheme.primary) else Modifier,
        onClick = {
            if (viewModel.canUseMicrophone) viewModel.toggle {
                deliver(it)
            } else askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mic),
            contentDescription = stringResource(if (listening) R.string.dictate_stop else R.string.dictate_start),
            tint = if (listening) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
    }
}

private const val STRIPS_PER_SIDE = 3
private const val STRIP_JOURNEY_MILLIS = 1_100

/**
 * Draws short strips either side of the microphone that travel in towards
 * it and fade as they arrive, one after another without end.
 */
@Composable
private fun Modifier.listeningStrips(color: Color): Modifier {
    val journey by rememberInfiniteTransition(label = "listening").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(STRIP_JOURNEY_MILLIS, easing = LinearEasing)),
        label = "strips",
    )
    return drawBehind {
        val middle = Offset(size.width / 2, size.height / 2)
        val farthest = size.width / 2
        val nearest = 9.dp.toPx()
        val half = 5.dp.toPx()
        repeat(STRIPS_PER_SIDE) { strip ->
            /** How far this strip has come, from 0 at the outside to 1 at the microphone. */
            val come = (journey + strip.toFloat() / STRIPS_PER_SIDE) % 1f
            val away = farthest - (farthest - nearest) * come
            val height = half * (0.5f + come)
            listOf(-1f, 1f).forEach { side ->
                val x = middle.x + side * away
                drawLine(color.copy(alpha = 1f - come), Offset(x, middle.y - height), Offset(x, middle.y + height), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
