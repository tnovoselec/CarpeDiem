package com.carpediem.domain.engine

import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.DaySchedule
import com.carpediem.domain.model.OccurrenceKey
import com.carpediem.domain.model.OccurrenceStatus
import com.carpediem.domain.model.Task
import com.carpediem.domain.model.TaskOccurrence
import com.carpediem.domain.model.WeekPlan
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

object WeekPlanner {

    private val dayOccurrenceComparator = compareBy<TaskOccurrence>(
        { it.status == OccurrenceStatus.COMPLETED },
        { it.task.reminderTime == null },
        { it.task.reminderTime },
        { it.task.createdAtEpochMillis },
        { it.task.id },
    )

    fun startOfWeek(date: LocalDate): LocalDate =
        date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

    fun previousWeekStart(anchorDate: LocalDate): LocalDate =
        startOfWeek(anchorDate).minus(7, DateTimeUnit.DAY)

    fun nextWeekStart(anchorDate: LocalDate): LocalDate =
        startOfWeek(anchorDate).plus(7, DateTimeUnit.DAY)

    fun buildWeek(
        anchorDate: LocalDate,
        today: LocalDate,
        tasks: List<Task>,
        records: List<CompletionRecord>,
    ): WeekPlan {
        val weekStart = startOfWeek(anchorDate)
        val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
        val recordsByKey = records.associateBy { it.key }

        val days = (0..6).map { offset ->
            val day = weekStart.plus(offset, DateTimeUnit.DAY)
            val occurrences = tasks.mapNotNull { task ->
                if (!RecurrenceEngine.occursOn(task, day)) return@mapNotNull null
                val record = recordsByKey[OccurrenceKey(task.id, day)]
                if (record?.status == CompletionStatus.SKIPPED) return@mapNotNull null

                val status = if (record?.status == CompletionStatus.COMPLETED) {
                    OccurrenceStatus.COMPLETED
                } else {
                    OccurrenceStatus.ACTIVE
                }

                TaskOccurrence(
                    task = task,
                    occurrenceDate = day,
                    status = status,
                    isOverdue = status == OccurrenceStatus.ACTIVE && day < today,
                )
            }.sortedWith(dayOccurrenceComparator)

            DaySchedule(
                date = day,
                isToday = day == today,
                occurrences = occurrences,
            )
        }

        return WeekPlan(
            weekStart = weekStart,
            weekEnd = weekEnd,
            today = today,
            days = days,
        )
    }
}
