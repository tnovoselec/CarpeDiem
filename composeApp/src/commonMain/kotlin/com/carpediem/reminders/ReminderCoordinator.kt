package com.carpediem.reminders

import com.carpediem.domain.clock.AppClock
import com.carpediem.domain.engine.RecurrenceEngine
import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.OccurrenceKey
import com.carpediem.domain.model.Task
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus

class ReminderCoordinator(
    private val clock: AppClock,
    private val scheduler: ReminderScheduler,
) {
    val capabilityNote: String?
        get() = scheduler.capabilityNote

    val dueInAppReminders
        get() = scheduler.dueInAppReminders

    fun computeNextReminder(
        task: Task,
        records: List<CompletionRecord>,
    ): ScheduledReminder? {
        val reminderTime = task.reminderTime ?: return null
        val now = clock.nowDateTime()
        val firstCandidateDay = if (reminderTime > now.time) {
            now.date
        } else {
            now.date.plus(1, DateTimeUnit.DAY)
        }

        val resolvedKeys = records
            .asSequence()
            .filter { it.taskId == task.id }
            .map { it.key }
            .toSet()

        var searchFrom = firstCandidateDay
        val maxIterations = resolvedKeys.size + MAX_LOOKAHEAD_STEPS
        repeat(maxIterations) {
            val occurrenceDate = RecurrenceEngine.nextOccurrenceOnOrAfter(task, searchFrom)
                ?: return null
            if (OccurrenceKey(task.id, occurrenceDate) !in resolvedKeys) {
                return ScheduledReminder(
                    taskId = task.id,
                    title = task.title,
                    notes = task.notes,
                    triggerDate = occurrenceDate,
                    triggerTime = reminderTime,
                )
            }
            searchFrom = occurrenceDate.plus(1, DateTimeUnit.DAY)
        }
        return null
    }

    suspend fun syncTask(
        task: Task,
        records: List<CompletionRecord>,
        requestPermission: Boolean = false,
    ): ReminderPermissionStatus? {
        val nextReminder = computeNextReminder(task, records)
        if (nextReminder == null) {
            scheduler.cancel(task.id)
            return null
        }

        val permission = if (requestPermission) {
            scheduler.requestPermissionIfNeeded()
        } else {
            null
        }

        if (permission == ReminderPermissionStatus.DENIED) {
            scheduler.cancel(task.id)
        } else {
            scheduler.schedule(nextReminder)
        }
        return permission
    }

    fun syncTaskSchedule(
        task: Task,
        records: List<CompletionRecord>,
    ) {
        val nextReminder = computeNextReminder(task, records)
        if (nextReminder != null) {
            scheduler.schedule(nextReminder)
        } else {
            scheduler.cancel(task.id)
        }
    }

    fun onTaskDeleted(taskId: String) {
        scheduler.cancel(taskId)
    }

    fun syncAll(
        tasks: List<Task>,
        records: List<CompletionRecord>,
    ) {
        for (task in tasks) {
            syncTaskSchedule(task, records)
        }
    }

    private companion object {
        const val MAX_LOOKAHEAD_STEPS = 16
    }
}
