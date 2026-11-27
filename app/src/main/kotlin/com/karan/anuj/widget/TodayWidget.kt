package com.karan.anuj.widget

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
import com.karan.anuj.core.domain.task.CompleteTaskUseCase
import com.karan.anuj.core.domain.task.ObserveTodayUseCase
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TodayItem
import com.karan.anuj.feature.reminder.platform.ReminderLinks
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Today's tasks on the home screen, so they are seen without opening the
 * app: a heading with how many are left and a "+", then the late tasks and
 * those due today, each with a circle that ticks it done right there and a
 * name that opens it. Filled every half hour, each time the app is left
 * ([refresh]) and after a tick.
 */
@AndroidEntryPoint
class TodayWidget : AppWidgetProvider() {

    @Inject
    lateinit var observeToday: ObserveTodayUseCase

    @Inject
    lateinit var complete: CompleteTaskUseCase

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) {
            val id = intent.getStringExtra(EXTRA_TASK) ?: return
            val pending = goAsync()
            scope.launch {
                try {
                    complete(TaskId(id), LocalDate.now())
                } finally {
                    refresh(context)
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val tasks = observeToday(
                    today,
                    today.atStartOfDay(zone).toInstant().toEpochMilli(),
                    today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                ).first()
                val left = tasks.needsDecision + tasks.due
                val views = viewsFor(context, left)
                widgetIds.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun viewsFor(context: Context, left: List<TodayItem>): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_today).apply {
            setTextViewText(
                R.id.widget_today_title,
                if (left.isEmpty()) context.getString(R.string.widget_today) else context.getString(R.string.widget_today_left, left.size),
            )
            setOnClickPendingIntent(
                R.id.widget_today_add,
                PendingIntent.getActivity(
                    context,
                    REQUEST_ADD,
                    Intent(context, AddTaskActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            setViewVisibility(R.id.widget_today_empty, if (left.isEmpty()) View.VISIBLE else View.GONE)
            val today = LocalDate.now()
            ROWS.forEachIndexed { index, row ->
                val item = left.getOrNull(index)
                if (item == null) {
                    setViewVisibility(row.line, View.GONE)
                    return@forEachIndexed
                }
                val task = item.task
                setViewVisibility(row.line, View.VISIBLE)
                val time = task.dueTime?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                val name = listOfNotNull(time, task.name).joinToString("  ")
                val late = task.dueDate?.let { it < today } == true
                setTextViewText(row.name, if (late) context.getString(R.string.widget_today_late, name) else name)
                val open = Intent(context, MainActivity::class.java)
                    .putExtra(ReminderLinks.EXTRA_TASK_ID, task.id.value)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                setOnClickPendingIntent(
                    row.name,
                    PendingIntent.getActivity(context, REQUEST_OPEN + index, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
                val tick = Intent(context, TodayWidget::class.java).setAction(ACTION_TICK).putExtra(EXTRA_TASK, task.id.value)
                setOnClickPendingIntent(
                    row.tick,
                    PendingIntent.getBroadcast(context, REQUEST_TICK + index, tick, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            }
        }

    /** One task's line on the widget: the whole line, its circle and its name. */
    private class Row(val line: Int, val tick: Int, val name: Int)

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val ROWS = listOf(
            Row(R.id.widget_today_row_0, R.id.widget_today_tick_0, R.id.widget_today_name_0),
            Row(R.id.widget_today_row_1, R.id.widget_today_tick_1, R.id.widget_today_name_1),
            Row(R.id.widget_today_row_2, R.id.widget_today_tick_2, R.id.widget_today_name_2),
            Row(R.id.widget_today_row_3, R.id.widget_today_tick_3, R.id.widget_today_name_3),
            Row(R.id.widget_today_row_4, R.id.widget_today_tick_4, R.id.widget_today_name_4),
            Row(R.id.widget_today_row_5, R.id.widget_today_tick_5, R.id.widget_today_name_5),
        )
        private const val ACTION_TICK = "com.karan.anuj.widget.TICK"
        private const val EXTRA_TASK = "task"
        private const val REQUEST_ADD = 60
        private const val REQUEST_OPEN = 61
        private const val REQUEST_TICK = 71

        /** Asks every today widget on the home screen to fill itself again; nothing happens when there is none. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, TodayWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
