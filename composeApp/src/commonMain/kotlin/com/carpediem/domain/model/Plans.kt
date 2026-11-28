package com.carpediem.domain.model

import kotlinx.datetime.LocalDate

data class TodayPlan(
    val today: LocalDate,
    val overdue: List<TaskOccurrence>,
    val todayActive: List<TaskOccurrence>,
    val completedToday: List<TaskOccurrence>,
) {
    val completedCount: Int
        get() = completedToday.size

    val totalCount: Int
        get() = todayActive.size + overdue.size + completedToday.size

    val hasOverdue: Boolean
        get() = overdue.isNotEmpty()

    val isAllClear: Boolean
        get() = overdue.isEmpty() && todayActive.isEmpty()
}

data class DaySchedule(
    val date: LocalDate,
    val isToday: Boolean,
    val occurrences: List<TaskOccurrence>,
) {
    val totalCount: Int
        get() = occurrences.size

    val activeCount: Int
        get() = occurrences.count { it.status == OccurrenceStatus.ACTIVE }

    val completedCount: Int
        get() = occurrences.count { it.status == OccurrenceStatus.COMPLETED }
}

data class WeekPlan(
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val today: LocalDate,
    val days: List<DaySchedule>,
) {
    val isCurrentWeek: Boolean
        get() = today in weekStart..weekEnd
}
