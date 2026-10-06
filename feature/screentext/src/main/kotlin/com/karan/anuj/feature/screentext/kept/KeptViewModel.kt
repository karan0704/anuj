package com.karan.anuj.feature.screentext.kept

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.ClipActionKind
import com.karan.anuj.core.domain.screentext.ClipActionsUseCase
import com.karan.anuj.core.domain.screentext.ClipId
import com.karan.anuj.core.domain.screentext.DeleteClipUseCase
import com.karan.anuj.core.domain.screentext.ObserveClipsUseCase
import com.karan.anuj.core.domain.screentext.RenameClipUseCase
import com.karan.anuj.core.domain.screentext.ScreenClip
import com.karan.anuj.core.domain.screentext.TakenText
import com.karan.anuj.feature.screentext.platform.ClipButtons
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Where changes to kept text are run so that they finish even when the
 * screen that started them closes straight away. A view model's own scope
 * is cancelled as its screen is left, which would drop a rename made just
 * before pressing back.
 */
@Singleton
class ScreenTextWrites @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun launch(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}

private const val KEEP_SUBSCRIBED_MILLIS = 5_000L

@HiltViewModel
class KeptViewModel @Inject constructor(
    observeClips: ObserveClipsUseCase,
    private val actionsUseCase: ClipActionsUseCase,
    private val renameClip: RenameClipUseCase,
    private val deleteClip: DeleteClipUseCase,
    private val writes: ScreenTextWrites,
    val buttons: ClipButtons,
) : ViewModel() {

    val clips: StateFlow<List<ScreenClip>> =
        observeClips().stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_SUBSCRIBED_MILLIS), emptyList())

    val actions: StateFlow<List<ClipAction>> =
        actionsUseCase.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_SUBSCRIBED_MILLIS), emptyList())

    fun setEnabled(kind: ClipActionKind, enabled: Boolean) = writes.launch { actionsUseCase.setEnabled(kind, enabled) }

    fun rename(id: ClipId, title: String) = writes.launch { renameClip(id, title) }

    fun delete(id: ClipId) = writes.launch { deleteClip(id) }

    /** Copying a kept piece goes through the same button as copying off a screen, so both behave alike. */
    fun copy(clip: ScreenClip) = writes.launch {
        val copy = actions.value.firstOrNull { it.kind == ClipActionKind.COPY } ?: return@launch
        buttons.of(ClipActionKind.COPY)?.run(TakenText(clip.text, clip.source), copy)
    }
}
