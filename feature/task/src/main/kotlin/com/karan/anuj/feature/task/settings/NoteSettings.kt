package com.karan.anuj.feature.task.settings

import com.karan.anuj.core.domain.note.NoteKeys
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.note.NoteOrder
import com.karan.anuj.core.domain.note.NotePreferences
import com.karan.anuj.core.domain.note.NotePreferencesUseCase
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsRadioRows
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import com.karan.anuj.feature.task.notes.orderName
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class NoteSettingsViewModel @Inject constructor(
    private val preferences: NotePreferencesUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    val state: StateFlow<NotePreferences> =
        preferences.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotePreferences())

    fun setGrid(grid: Boolean) {
        writes.launch { preferences.setGrid(grid) }
    }

    fun setOrder(order: NoteOrder) {
        writes.launch { preferences.setOrder(order) }
    }

    fun setKeys(keys: NoteKeys) {
        writes.launch { preferences.setKeys(keys) }
    }
}

/**
 * How the Notes tab shows its notes. The same two values are changed by the
 * icons in the Notes title bar; this page shows them with every option in
 * place.
 */
@Composable
fun NoteSettingsRows(viewModel: NoteSettingsViewModel = hiltViewModel()) {
    val prefs by viewModel.state.collectAsStateWithLifecycle()

    SettingsGroup(stringResource(R.string.notes_show_as)) {
        SettingsRadioRows(
            options = listOf(true, false),
            selected = prefs.grid,
            label = { stringResource(if (it) R.string.notes_as_grid else R.string.notes_as_list) },
            onSelect = viewModel::setGrid,
        )
    }
    SettingsGroup(stringResource(R.string.notes_order), note = stringResource(R.string.notes_settings_note)) {
        SettingsRadioRows(
            options = NoteOrder.entries,
            selected = prefs.order,
            label = { stringResource(orderName(it)) },
            onSelect = viewModel::setOrder,
        )
    }
    SettingsGroup(stringResource(R.string.notes_keys_title), note = stringResource(R.string.notes_keys_note)) {
        SettingsRadioRows(
            options = NoteKeys.entries,
            selected = prefs.keys,
            label = {
                stringResource(
                    when (it) {
                        NoteKeys.ALL -> R.string.notes_keys_all
                        NoteKeys.FORMATTING -> R.string.notes_keys_formatting
                        NoteKeys.OFF -> R.string.notes_keys_off
                    },
                )
            },
            onSelect = viewModel::setKeys,
        )
    }
}
