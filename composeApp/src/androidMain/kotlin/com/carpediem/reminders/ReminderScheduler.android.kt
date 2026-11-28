package com.carpediem.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.carpediem.AndroidPlatformContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.ExperimentalTime

object AndroidNotificationPermissionBridge {
    private var requester: ((onResult: (Boolean) -> Unit) -> Unit)? = null

    fun attach(handler: (onResult: (Boolean) -> Unit) -> Unit) {
        requester = handler
    }

    fun detach() {
        requester = null
    }

    suspend fun requestPostNotifications(): Boolean {
        val handler = requester ?: return false
        val result = CompletableDeferred<Boolean>()
        handler { granted ->
            if (!result.isCompleted) {
                result.complete(granted)
            }
        }
        return result.await()
    }
}

class AndroidReminderScheduler(
    private val context: Context,
) : ReminderScheduler {

    private val scheduledTaskIds = mutableSetOf<String>()

    override val capabilityNote: String? = null
    override val dueInAppReminders: Flow<ScheduledReminder> = emptyFlow()

    override suspend fun requestPermissionIfNeeded(): ReminderPermissionStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return ReminderPermissionStatus.NOT_REQUIRED
        }
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) {
            return ReminderPermissionStatus.GRANTED
        }
        val granted = AndroidNotificationPermissionBridge.requestPostNotifications()
        return if (granted) ReminderPermissionStatus.GRANTED else ReminderPermissionStatus.DENIED
    }

    @OptIn(ExperimentalTime::class)
    override fun schedule(reminder: ScheduledReminder) {
        ReminderBroadcastReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = LocalDateTime(reminder.triggerDate, reminder.triggerTime)
            .toInstant(TimeZone.currentSystemDefault())
            .toEpochMilliseconds()

        val pendingIntent = buildPendingIntent(
            taskId = reminder.taskId,
            title = reminder.title,
            notes = reminder.notes,
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
        scheduledTaskIds += reminder.taskId
    }

    override fun cancel(taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(taskId = taskId, title = "", notes = "")
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        scheduledTaskIds -= taskId
    }

    override fun cancelAll() {
        scheduledTaskIds.toList().forEach(::cancel)
    }

    private fun buildPendingIntent(
        taskId: String,
        title: String,
        notes: String,
    ): PendingIntent {
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            action = "com.carpediem.REMINDER_$taskId"
            putExtra(ReminderBroadcastReceiver.EXTRA_TASK_ID, taskId)
            putExtra(ReminderBroadcastReceiver.EXTRA_TITLE, title)
            putExtra(ReminderBroadcastReceiver.EXTRA_NOTES, notes)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

actual fun createReminderScheduler(): ReminderScheduler =
    AndroidReminderScheduler(AndroidPlatformContext.requireContext())
