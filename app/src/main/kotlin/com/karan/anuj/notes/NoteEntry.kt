package com.karan.anuj.notes

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import androidx.lifecycle.ViewModel
import com.karan.anuj.MainActivity
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.SaveNoteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * A note asked for from outside the app: an empty one from the app icon's
 * shortcut or the quick-settings tile, or one holding text shared from
 * another app.
 */
sealed interface NoteRequest {
    data object New : NoteRequest

    data class Shared(val title: String, val text: String) : NoteRequest

    companion object {
        /** The action of the "New note" shortcut and tile. */
        const val ACTION_NEW_NOTE = "com.karan.anuj.action.NEW_NOTE"

        /** What [intent] asks for, or null when it is not about a note. */
        fun from(intent: Intent?): NoteRequest? = when (intent?.action) {
            ACTION_NEW_NOTE -> New
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                ?.takeIf { intent.type == "text/plain" && it.isNotBlank() }
                ?.let { Shared(title = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty(), text = it) }
            else -> null
        }

        fun newNoteIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_NEW_NOTE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

/** Stores shared text as a new note, so the note screen opens on something already kept. */
@HiltViewModel
class SharedNoteViewModel @Inject constructor(private val saveNote: SaveNoteUseCase) : ViewModel() {
    suspend fun keep(shared: NoteRequest.Shared): NoteId? = saveNote(null, shared.title, shared.text)
}

/** The "New note" tile in the phone's quick settings, pulled down from the top of the screen. */
class NewNoteTileService : TileService() {

    /** Android 14 takes only a pending intent here; earlier versions take the intent itself. */
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = NoteRequest.newNoteIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
