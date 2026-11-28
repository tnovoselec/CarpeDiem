package com.carpediem.reminders

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

enum class ReminderPermissionStatus {
    GRANTED,
    DENIED,
    NOT_REQUIRED,
}

data class ScheduledReminder(
    val taskId: String,
    val title: String,
    val notes: String,
    val triggerDate: LocalDate,
    val triggerTime: LocalTime,
)

interface ReminderScheduler {
    val capabilityNote: String?
    val dueInAppReminders: Flow<ScheduledReminder>

    suspend fun requestPermissionIfNeeded(): ReminderPermissionStatus
    fun schedule(reminder: ScheduledReminder)
    fun cancel(taskId: String)
    fun cancelAll()
}

expect fun createReminderScheduler(): ReminderScheduler
