package com.carpediem.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable

@Serializable
data class Task(
    val id: String,
    val title: String,
    val notes: String = "",
    val scheduledDate: LocalDate,
    val recurrence: RecurrenceRule = RecurrenceRule.None,
    val reminderTime: LocalTime? = null,
    val createdAtEpochMillis: Long,
)

@Serializable
sealed interface RecurrenceRule {
    @Serializable
    data object None : RecurrenceRule

    @Serializable
    data object Daily : RecurrenceRule

    @Serializable
    data class Weekly(val daysOfWeek: Set<DayOfWeek>) : RecurrenceRule
}
