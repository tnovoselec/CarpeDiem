package com.carpediem.domain.engine

import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.OccurrenceKey
import com.carpediem.domain.model.OccurrenceStatus
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import com.carpediem.domain.model.TaskOccurrence
import com.carpediem.domain.model.TodayPlan
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

object TodayPlanner {

    private val overdueComparator = compareBy<TaskOccurrence>(
        { it.occurrenceDate },
        { it.task.reminderTime == null },
        { it.task.reminderTime },
        { it.task.createdAtEpochMillis },
        { it.task.id },
    )

    private val todayActiveComparator = compareBy<TaskOccurrence>(
        { it.task.reminderTime == null },
        { it.task.reminderTime },
        { it.task.createdAtEpochMillis },
        { it.task.id },
    )

    fun buildPlan(
        today: LocalDate,
        tasks: List<Task>,
        records: List<CompletionRecord>,
    ): TodayPlan {
        val tasksById = tasks.associateBy { it.id }
        val recordsByKey = records.associateBy { it.key }
        val yesterday = today.minus(1, DateTimeUnit.DAY)

        val overdue = mutableListOf<TaskOccurrence>()
        val todayActive = mutableListOf<TaskOccurrence>()

        for (task in tasks) {
            when (task.recurrence) {
                RecurrenceRule.None -> {
                    if (task.scheduledDate < today) {
                        val key = OccurrenceKey(task.id, task.scheduledDate)
                        if (key !in recordsByKey) {
                            overdue += TaskOccurrence(
                                task = task,
                                occurrenceDate = task.scheduledDate,
                                status = OccurrenceStatus.ACTIVE,
                                isOverdue = true,
                            )
                        }
                    } else if (task.scheduledDate == today) {
                        val key = OccurrenceKey(task.id, today)
                        if (key !in recordsByKey) {
                            todayActive += TaskOccurrence(
                                task = task,
                                occurrenceDate = today,
                                status = OccurrenceStatus.ACTIVE,
                                isOverdue = false,
                            )
                        }
                    }
                }

                RecurrenceRule.Daily -> {
                    if (RecurrenceEngine.occursOn(task, today)) {
                        val todayKey = OccurrenceKey(task.id, today)
                        if (todayKey !in recordsByKey) {
                            val missedYesterday = yesterday >= task.scheduledDate &&
                                OccurrenceKey(task.id, yesterday) !in recordsByKey
                            todayActive += TaskOccurrence(
                                task = task,
                                occurrenceDate = today,
                                status = OccurrenceStatus.ACTIVE,
                                isOverdue = false,
                                missedYesterday = missedYesterday,
                            )
                        }
                    }
                }

                is RecurrenceRule.Weekly -> {
                    if (RecurrenceEngine.occursOn(task, today)) {
                        val todayKey = OccurrenceKey(task.id, today)
                        if (todayKey !in recordsByKey) {
                            todayActive += TaskOccurrence(
                                task = task,
                                occurrenceDate = today,
                                status = OccurrenceStatus.ACTIVE,
                                isOverdue = false,
                            )
                        }
                    } else {
                        val mostRecent = RecurrenceEngine.mostRecentOccurrenceBefore(task, today)
                        if (mostRecent != null && OccurrenceKey(task.id, mostRecent) !in recordsByKey) {
                            overdue += TaskOccurrence(
                                task = task,
                                occurrenceDate = mostRecent,
                                status = OccurrenceStatus.ACTIVE,
                                isOverdue = true,
                            )
                        }
                    }
                }
            }
        }

        val completedToday = records
            .asSequence()
            .filter { it.status == CompletionStatus.COMPLETED && it.recordedOnDate == today }
            .sortedWith(
                compareByDescending<CompletionRecord> { it.recordedAtEpochMillis }
                    .thenBy { it.taskId },
            )
            .mapNotNull { record ->
                val task = tasksById[record.taskId] ?: return@mapNotNull null
                TaskOccurrence(
                    task = task,
                    occurrenceDate = record.occurrenceDate,
                    status = OccurrenceStatus.COMPLETED,
                    isOverdue = record.occurrenceDate < today,
                )
            }
            .toList()

        return TodayPlan(
            today = today,
            overdue = overdue.sortedWith(overdueComparator),
            todayActive = todayActive.sortedWith(todayActiveComparator),
            completedToday = completedToday,
        )
    }
}
