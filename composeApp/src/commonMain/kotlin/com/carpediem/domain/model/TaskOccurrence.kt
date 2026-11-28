package com.carpediem.domain.model

import kotlinx.datetime.LocalDate

enum class OccurrenceStatus {
    ACTIVE,
    COMPLETED,
    SKIPPED,
}

data class TaskOccurrence(
    val task: Task,
    val occurrenceDate: LocalDate,
    val status: OccurrenceStatus,
    val isOverdue: Boolean = false,
    val missedYesterday: Boolean = false,
) {
    val key: OccurrenceKey
        get() = OccurrenceKey(taskId = task.id, occurrenceDate = occurrenceDate)
}
