package com.karan.anuj.feature.task.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.CompanionSound
import com.karan.anuj.core.domain.task.FocusSettings
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class CompanionSettingsViewModel @Inject constructor(
    private val preferences: TaskPreferencesUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    val focus: StateFlow<FocusSettings> =
        preferences.observe().map { it.focus }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusSettings())

    fun setShown(shown: Boolean) = save { it.copy(companion = shown) }

    fun setSound(sound: CompanionSound) = save { it.copy(companionSound = sound) }

    /** Read fresh at the moment of saving, so a change made on the focus screen meanwhile is kept. */
    private fun save(change: (FocusSettings) -> FocusSettings) {
        writes.launch { preferences.setFocus(change(focus.value)) }
    }
}

@StringRes
private fun CompanionSound.labelRes(): Int = when (this) {
    CompanionSound.OFF -> R.string.companion_sound_off
    CompanionSound.RARE -> R.string.companion_sound_rare
    CompanionSound.NORMAL -> R.string.companion_sound_normal
}

/**
 * The companion animal that keeps the user company on the focus screen:
 * Chai, the cat, for now. Whether it shows, and how often it makes a sound.
 */
@Composable
fun CompanionSettingsRows(viewModel: CompanionSettingsViewModel = hiltViewModel()) {
    val focus by viewModel.focus.collectAsStateWithLifecycle()
    var choosingSound by rememberSaveable { mutableStateOf(false) }

    SwitchRow(
        label = stringResource(R.string.companion_show),
        icon = Icons.Filled.Pets,
        detail = stringResource(R.string.companion_show_detail),
        checked = focus.companion,
        onChange = viewModel::setShown,
    )
    FieldRow(stringResource(R.string.companion_sound), stringResource(focus.companionSound.labelRes()), {
        choosingSound = true
    }, icon = Icons.AutoMirrored.Filled.VolumeUp)

    if (choosingSound) {
        AnujBottomSheet(onDismiss = { choosingSound = false }, title = stringResource(R.string.companion_sound)) {
            PickOne(
                options = CompanionSound.entries,
                selected = focus.companionSound,
                label = { stringResource(it.labelRes()) },
                onSelect = viewModel::setSound,
            )
        }
    }
}
