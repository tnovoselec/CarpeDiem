@file:OptIn(ExperimentalWasmJsInterop::class)

package com.carpediem.reminders

import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString
import kotlin.js.Promise
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

private const val WEB_CAPABILITY_NOTE =
    "On Web, reminders fire while this tab is open. Background notifications when closed will come in a future sync release."

private fun getBrowserNotificationPermission(): String =
    js("typeof Notification === 'undefined' ? 'unsupported' : Notification.permission")

private fun requestBrowserNotificationPermissionPromise(): Promise<JsString> =
    js("Notification.requestPermission()")

private fun showBrowserNotification(title: String, body: String): Unit =
    js("new Notification(title, { body: body })")

class WasmReminderScheduler : ReminderScheduler {

    private val timerHandles = mutableMapOf<String, Int>()
    private val _dueInAppReminders = MutableSharedFlow<ScheduledReminder>(extraBufferCapacity = 16)

    override val capabilityNote: String = WEB_CAPABILITY_NOTE
    override val dueInAppReminders: Flow<ScheduledReminder> = _dueInAppReminders.asSharedFlow()

    override suspend fun requestPermissionIfNeeded(): ReminderPermissionStatus {
        return when (getBrowserNotificationPermission()) {
            "granted" -> ReminderPermissionStatus.GRANTED
            "denied" -> ReminderPermissionStatus.DENIED
            "unsupported" -> ReminderPermissionStatus.NOT_REQUIRED
            else -> {
                val result = runCatching {
                    requestBrowserNotificationPermissionPromise().await<JsString>().toString()
                }.getOrDefault("denied")
                if (result == "granted") {
                    ReminderPermissionStatus.GRANTED
                } else {
                    ReminderPermissionStatus.DENIED
                }
            }
        }
    }

    @OptIn(ExperimentalTime::class)
    override fun schedule(reminder: ScheduledReminder) {
        cancel(reminder.taskId)

        val triggerAtMillis = LocalDateTime(reminder.triggerDate, reminder.triggerTime)
            .toInstant(TimeZone.currentSystemDefault())
            .toEpochMilliseconds()
        val nowMillis = Clock.System.now().toEpochMilliseconds()
        val delayMillis = triggerAtMillis - nowMillis

        if (delayMillis <= 0L || delayMillis > Int.MAX_VALUE.toLong()) {
            return
        }

        val handle = window.setTimeout(
            handler = {
                timerHandles.remove(reminder.taskId)
                _dueInAppReminders.tryEmit(reminder)
                if (getBrowserNotificationPermission() == "granted") {
                    runCatching {
                        showBrowserNotification(
                            title = reminder.title,
                            body = reminder.notes.ifBlank { "Scheduled chore reminder" },
                        )
                    }
                }
                null
            },
            timeout = delayMillis.toInt(),
        )
        timerHandles[reminder.taskId] = handle
    }

    override fun cancel(taskId: String) {
        val handle = timerHandles.remove(taskId) ?: return
        window.clearTimeout(handle)
    }

    override fun cancelAll() {
        timerHandles.values.forEach { window.clearTimeout(it) }
        timerHandles.clear()
    }
}

actual fun createReminderScheduler(): ReminderScheduler = WasmReminderScheduler()
