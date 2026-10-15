package com.karan.anuj.notes

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.karan.anuj.MainActivity
import com.karan.anuj.R
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.NoteOrder
import com.karan.anuj.core.domain.note.NoteText
import com.karan.anuj.core.domain.note.ObserveNotesUseCase
import com.karan.anuj.core.domain.note.arranged
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The notes widget on the home screen: a "+" for a new note, then the
 * latest notes (pinned first), each opening its note. A locked note shows
 * only its title. It is filled every half hour by the launcher and each
 * time the app is left, through [refresh].
 */
@AndroidEntryPoint
class NotesWidget : AppWidgetProvider() {

    @Inject
    lateinit var observeNotes: ObserveNotesUseCase

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val notes = observeNotes().first().arranged("", NoteOrder.EDITED).take(LINES.size)
                val views = viewsFor(context, notes)
                widgetIds.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun viewsFor(context: Context, notes: List<KeptNote>): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_notes).apply {
            setOnClickPendingIntent(R.id.widget_notes_add, pendingFor(context, REQUEST_NEW, NoteRequest.newNoteIntent(context)))
            setViewVisibility(R.id.widget_notes_empty, if (notes.isEmpty()) View.VISIBLE else View.GONE)
            LINES.forEachIndexed { index, line ->
                val note = notes.getOrNull(index)
                if (note == null) {
                    setViewVisibility(line, View.GONE)
                } else {
                    setViewVisibility(line, View.VISIBLE)
                    setTextViewText(line, lineOf(context, note))
                    val open = Intent(context, MainActivity::class.java)
                        .putExtra(NoteRequest.EXTRA_NOTE_ID, note.id.value)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    setOnClickPendingIntent(line, pendingFor(context, REQUEST_OPEN + index, open))
                }
            }
        }

    /** The note's heading, and under it the first words, without the marks of formatting. */
    private fun lineOf(context: Context, note: KeptNote): String {
        val heading = note.heading.ifBlank { context.getString(R.string.notes_untitled_widget) }
        if (note.locked) return "$heading\n${context.getString(R.string.widget_note_locked)}"
        val first = NoteText.preview(note.text).lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && it != heading }
        return if (first == null) heading else "$heading\n$first"
    }

    private fun pendingFor(context: Context, request: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(context, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val LINES = listOf(R.id.widget_note_0, R.id.widget_note_1, R.id.widget_note_2, R.id.widget_note_3)
        private const val REQUEST_NEW = 40
        private const val REQUEST_OPEN = 41

        /** Asks every notes widget on the home screen to fill itself again; nothing happens when there is none. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NotesWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, NotesWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
