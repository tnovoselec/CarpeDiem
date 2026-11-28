package com.carpediem.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class CompletionStatus {
    COMPLETED,
    SKIPPED,
}

data class OccurrenceKey(
    val taskId: String,
    val occurrenceDate: LocalDate,
)

@Serializable
data class CompletionRecord(
    val taskId: String,
    val occurrenceDate: LocalDate,
    val status: CompletionStatus,
    val recordedOnDate: LocalDate,
    val recordedAtEpochMillis: Long,
) {
    val key: OccurrenceKey
        get() = OccurrenceKey(taskId = taskId, occurrenceDate = occurrenceDate)
}
