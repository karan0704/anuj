package com.karan.anuj.feature.reminder.standing

import androidx.lifecycle.ViewModel
import com.karan.anuj.core.domain.reminder.StandingPresets
import com.karan.anuj.core.domain.reminder.StandingRemindersUseCase
import com.karan.anuj.feature.reminder.platform.ReminderRunner
import com.karan.anuj.feature.reminder.platform.ReminderToOpen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * Makes a regular reminder from somewhere that is not the reminders screen:
 * an inbox thought that turns out to be "ring at a time". The reminder gets
 * the thought's words as its name and a ready-made time, and the reminders
 * screen opens it so the times can be set.
 */
@HiltViewModel
class MakeReminderViewModel @Inject constructor(
    private val standing: StandingRemindersUseCase,
    private val runner: ReminderRunner,
    private val toOpen: ReminderToOpen,
) : ViewModel() {

    fun make(title: String) {
        runner.launch {
            val made = standing.add(StandingPresets.custom.copy(title = title))
            toOpen.ids.send(made.id)
        }
    }
}
