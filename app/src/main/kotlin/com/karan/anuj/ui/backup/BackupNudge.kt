package com.karan.anuj.ui.backup

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.R
import com.karan.anuj.core.domain.backup.BackupUseCase
import com.karan.anuj.core.domain.time.TimeSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val MILLIS_PER_DAY = 86_400_000L

@HiltViewModel
class BackupNudgeViewModel @Inject constructor(backup: BackupUseCase, time: TimeSource) : ViewModel() {

    /**
     * How many whole days it is since a backup last worked; null while that
     * is not known yet, and [NEVER] when there has not been one at all.
     */
    val daysSinceBackup: StateFlow<Long?> = backup.observe()
        .map { settings -> settings.lastBackupAt?.let { (time.nowMillis() - it) / MILLIS_PER_DAY } ?: NEVER }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Said at most once each time the app is started, so it cannot become a nag. */
    var said = false

    companion object {
        const val NEVER = -1L
    }
}

/**
 * A quiet word, once per start of the app, when nothing has been backed up
 * for a day or more. It is a message at the foot of the screen with a way
 * to the backup settings, never a notification: it cannot interrupt, and it
 * is only seen by someone already looking at the app.
 */
@Composable
fun BackupNudge(
    snackbar: SnackbarHostState,
    onOpenBackup: () -> Unit,
    viewModel: BackupNudgeViewModel = hiltViewModel()
) {
    val days by viewModel.daysSinceBackup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(days) {
        val since = days ?: return@LaunchedEffect
        if (viewModel.said || since in 0 until 1) return@LaunchedEffect
        viewModel.said = true
        val message = if (since == BackupNudgeViewModel.NEVER) {
            context.getString(R.string.backup_nudge_never)
        } else {
            context.resources.getQuantityString(R.plurals.backup_nudge_days, since.toInt(), since.toInt())
        }
        val answer = snackbar.showSnackbar(message, context.getString(R.string.backup_nudge_open), duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) onOpenBackup()
    }
}
