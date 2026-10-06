package com.karan.anuj.feature.reminder.platform

import com.karan.anuj.core.domain.reminder.ReminderId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel

/**
 * Reminders that were made on another screen and are waiting to be opened on
 * the reminders screen. They are held here because that screen may not exist
 * yet when the reminder is made; it takes them when it appears.
 */
@Singleton
class ReminderToOpen @Inject constructor() {
    val ids = Channel<ReminderId>(Channel.BUFFERED)
}
