package com.karan.anuj.feature.screentext.kept

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.core.domain.screentext.ScreenClip
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.feature.screentext.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val KeptAtFormat = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
private val LongestTextInSheet = 280.dp

/** The setting the phone keeps its chosen assistant under, for phones too old to be asked through [RoleManager]. */
private const val ASSISTANT_SETTING = "voice_interaction_service"

/** Whether holding the power button opens this app: true once the user has picked it as the phone's assistant. */
private fun Context.isThePhonesAssistant(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT)
    } else {
        Settings.Secure.getString(contentResolver, ASSISTANT_SETTING).orEmpty().startsWith("$packageName/")
    }

/** Only the user can choose the phone's assistant, so this opens the phone's own screen for it. */
private fun Context.openAssistantChoice() {
    try {
        startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }
}

/**
 * Everything about taking text off other screens that is done inside the
 * app: switching it on, choosing which buttons are offered, and the pieces
 * that were saved.
 */
@Composable
fun ScreenTextScreen(onBack: () -> Unit, viewModel: KeptViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val clips by viewModel.clips.collectAsStateWithLifecycle()
    val actions by viewModel.actions.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<ScreenClip?>(null) }
    val photo by viewModel.photo.collectAsStateWithLifecycle()
    val fromPhoto = stringResource(R.string.kept_from_photo)

    /** The phone's own photo picker: it needs no permission, and hands over only the one photo chosen. */
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked != null) viewModel.readPhoto(picked, fromPhoto)
    }
    var query by rememberSaveable { mutableStateOf("") }

    /** Looked for in the title, the text and the name of the app it came from. */
    val shown = remember(clips, query) {
        val wanted = query.trim()
        if (wanted.isEmpty()) clips else clips.filter { clip -> listOf(clip.title, clip.text, clip.source.appName).any {
            it.contains(wanted, ignoreCase = true)
        } }
    }

    /** Read again on every return to the screen, because the choice is made in the phone's settings, not here. */
    var isAssistant by remember { mutableStateOf(context.isThePhonesAssistant()) }
    LifecycleResumeEffect(Unit) {
        isAssistant = context.isThePhonesAssistant()
        onPauseOrDispose {}
    }

    OneHandList(title = stringResource(R.string.kept_title), onBack = onBack) {
        item(key = "setup") {
            FieldRow(
                label = stringResource(R.string.kept_setup),
                value = stringResource(if (isAssistant) R.string.kept_setup_on else R.string.kept_setup_off),
                onClick = context::openAssistantChoice,
            )
        }
        item(key = "photo") {
            FieldRow(
                label = stringResource(R.string.kept_photo),
                value = stringResource(
                    when (photo) {
                        PhotoReading.IDLE -> R.string.kept_photo_idle
                        PhotoReading.READING -> R.string.take_reading
                        PhotoReading.NO_TEXT -> R.string.kept_photo_no_text
                    },
                ),
                onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        }
        item(key = "buttons") { SectionTitle(stringResource(R.string.kept_buttons)) }
        items(actions, key = { "button-${it.kind}" }) { action ->
            val button = viewModel.buttons.of(action.kind) ?: return@items
            SwitchRow(
                label = stringResource(button.label),
                checked = action.enabled,
                onChange = { viewModel.setEnabled(action.kind, it) },
            )
        }
        item(key = "saved") { SectionTitle(stringResource(R.string.kept_list)) }
        if (clips.isNotEmpty()) {
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.kept_search)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenPadding, vertical = TextGap),
                )
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(if (clips.isEmpty()) R.string.kept_empty else R.string.kept_none_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap / 2),
                )
            }
        }
        items(shown, key = { it.id.value }) { clip ->
            ChoiceRow(
                title = clip.title,
                detail = "${clip.source.appName.ifEmpty { stringResource(R.string.kept_from_unknown) }} · ${keptAt(clip)}",
                onClick = { open = clip },
                modifier = Modifier.padding(horizontal = ScreenPadding),
            )
        }
    }

    open?.let { clip ->
        ClipSheet(
            clip = clip,
            onRename = { viewModel.rename(clip.id, it) },
            onCopy = { viewModel.copy(clip) },
            onDelete = { viewModel.delete(clip.id) },
            onClose = { open = null },
        )
    }
}

private fun keptAt(clip: ScreenClip): String =
    Instant.ofEpochMilli(clip.stamps.createdAt).atZone(ZoneId.systemDefault()).format(KeptAtFormat)

/** One saved piece: its title to change, its text to read or select, and what can be done with it. */
@Composable
private fun ClipSheet(
    clip: ScreenClip,
    onRename: (String) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    var title by rememberSaveable(clip.id.value) { mutableStateOf(clip.title) }

    /** The title is kept whichever way the sheet is left, so there is no separate button to remember. */
    val closeKeepingTitle = {
        onRename(title)
        onClose()
    }
    AnujBottomSheet(onDismiss = closeKeepingTitle, title = clip.source.appName.ifEmpty {
        stringResource(R.string.kept_from_unknown)
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.kept_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SelectionContainer(
                modifier = Modifier
                    .heightIn(max = LongestTextInSheet)
                    .glideScroll(),
            ) {
                Text(clip.text, style = MaterialTheme.typography.bodyLarge)
            }
            PrimaryButton(
                text = stringResource(R.string.action_copy), icon = Icons.Filled.ContentCopy,
                onClick = {
                    onCopy()
                    closeKeepingTitle()
                },
            )
            SecondaryButton(
                text = stringResource(R.string.kept_delete), icon = Icons.Filled.Delete,
                onClick = {
                    onDelete()
                    onClose()
                },
            )
        }
    }
}
