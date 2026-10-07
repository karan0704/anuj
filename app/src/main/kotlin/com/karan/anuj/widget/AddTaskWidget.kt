package com.karan.anuj.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.R
import com.karan.anuj.core.domain.settings.ObserveSettingsUseCase
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.ui.components.Hand
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.OneHand
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.core.ui.theme.AnujTheme
import com.karan.anuj.feature.task.quickadd.QuickAddSheet
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject

/**
 * The home-screen button for adding a task. It holds nothing and shows no
 * task, so it has nothing to keep up to date: all it does is open
 * [AddTaskActivity] when tapped.
 */
class AddTaskWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, AddTaskActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val views = RemoteViews(context.packageName, R.layout.widget_add_task).apply {
            setOnClickPendingIntent(R.id.widget_add_task, open)
        }
        widgetIds.forEach { manager.updateAppWidget(it, views) }
    }
}

/**
 * The add-a-task sheet on its own, over whatever is on screen, without the
 * rest of the app opening behind it. It is the same sheet the round plus
 * button opens, so a task added here is added the same way. It only adds:
 * nothing already stored is shown, which is why it does not ask for the
 * app's lock.
 */
@AndroidEntryPoint
class AddTaskActivity : ComponentActivity() {

    @Inject
    lateinit var observeSettings: ObserveSettingsUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by observeSettings().collectAsStateWithLifecycle(initialValue = null)
            val dark = when (settings?.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM, null -> isSystemInDarkTheme()
            }
            AnujTheme(
                darkTheme = dark,
                palette = AnujPalette.named(settings?.colourStyle?.name),
                textScaleFactor = settings?.textScale?.factor ?: 1f,
            ) {
                CompositionLocalProvider(LocalOneHand provides OneHand(hand = Hand.named(settings?.handSide?.name))) {
                    QuickAddSheet(parentId = null, defaultDate = LocalDate.now(), onDismiss = ::finish)
                }
            }
        }
    }
}
