package com.carpediem.reminders

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.datetime.number
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume

class IosReminderScheduler(
    private val center: UNUserNotificationCenter = UNUserNotificationCenter.currentNotificationCenter(),
) : ReminderScheduler {

    override val capabilityNote: String? = null
    override val dueInAppReminders: Flow<ScheduledReminder> = emptyFlow()

    override suspend fun requestPermissionIfNeeded(): ReminderPermissionStatus =
        suspendCancellableCoroutine { continuation ->
            val options = UNAuthorizationOptionAlert or
                UNAuthorizationOptionSound or
                UNAuthorizationOptionBadge
            center.requestAuthorizationWithOptions(options) { granted, _ ->
                if (continuation.isActive) {
                    val status = if (granted) {
                        ReminderPermissionStatus.GRANTED
                    } else {
                        ReminderPermissionStatus.DENIED
                    }
                    continuation.resume(status)
                }
            }
        }

    override fun schedule(reminder: ScheduledReminder) {
        val content = UNMutableNotificationContent().apply {
            setTitle(reminder.title)
            setBody(reminder.notes.ifBlank { "Scheduled chore reminder" })
            setSound(UNNotificationSound.defaultSound())
        }

        val components = NSDateComponents().apply {
            year = reminder.triggerDate.year.toLong()
            month = reminder.triggerDate.month.number.toLong()
            day = reminder.triggerDate.day.toLong()
            hour = reminder.triggerTime.hour.toLong()
            minute = reminder.triggerTime.minute.toLong()
        }

        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
            dateComponents = components,
            repeats = false,
        )

        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = reminder.taskId,
            content = content,
            trigger = trigger,
        )
        center.addNotificationRequest(request, withCompletionHandler = null)
    }

    override fun cancel(taskId: String) {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(taskId))
    }

    override fun cancelAll() {
        center.removeAllPendingNotificationRequests()
    }
}

actual fun createReminderScheduler(): ReminderScheduler = IosReminderScheduler()
