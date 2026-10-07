package com.karan.anuj.feature.screentext.kept

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.ClipActionKind
import com.karan.anuj.core.domain.screentext.ClipActionsUseCase
import com.karan.anuj.core.domain.screentext.ClipId
import com.karan.anuj.core.domain.screentext.ClipSource
import com.karan.anuj.core.domain.screentext.DeleteClipUseCase
import com.karan.anuj.core.domain.screentext.ObserveClipsUseCase
import com.karan.anuj.core.domain.screentext.RenameClipUseCase
import com.karan.anuj.core.domain.screentext.SaveClipUseCase
import com.karan.anuj.core.domain.screentext.ScreenClip
import com.karan.anuj.core.domain.screentext.TakenText
import com.karan.anuj.feature.screentext.platform.ClipButtons
import com.karan.anuj.feature.screentext.platform.PictureTextReader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

/** Where reading a picked photo has got to. */
enum class PhotoReading { IDLE, READING, NO_TEXT }

@HiltViewModel
class KeptViewModel @Inject constructor(
    observeClips: ObserveClipsUseCase,
    private val actionsUseCase: ClipActionsUseCase,
    private val renameClip: RenameClipUseCase,
    private val deleteClip: DeleteClipUseCase,
    private val writes: ScreenTextWrites,
    val buttons: ClipButtons,
    private val reader: PictureTextReader,
    private val saveClip: SaveClipUseCase,
) : ViewModel() {

    /** True while a photo is being read, and whether the last one read had any text in it. */
    private val _photo = MutableStateFlow(PhotoReading.IDLE)
    val photo: StateFlow<PhotoReading> = _photo.asStateFlow()

    /** Reads the text of a picked photo and keeps it like text saved from a screen, marked as coming from a photo. */
    fun readPhoto(photo: Uri, from: String) {
        _photo.value = PhotoReading.READING
        writes.launch {
            val saved = saveClip(TakenText(reader.readPhoto(photo), ClipSource(appName = from)))
            _photo.value = if (saved == null) PhotoReading.NO_TEXT else PhotoReading.IDLE
        }
    }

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
