package com.carpediem.testutil

import com.carpediem.domain.clock.AppClock
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

class FakeAppClock(
    var currentDate: LocalDate = LocalDate(2026, 11, 28),
    var currentTime: LocalTime = LocalTime(9, 0),
    var epochMillis: Long = 1_795_852_800_000L,
) : AppClock {
    override fun today(): LocalDate = currentDate

    override fun nowTime(): LocalTime = currentTime

    override fun nowDateTime(): LocalDateTime = LocalDateTime(currentDate, currentTime)

    override fun nowEpochMillis(): Long = epochMillis

    fun advanceDays(days: Int) {
        currentDate = currentDate.plus(days, DateTimeUnit.DAY)
        epochMillis += days * 86_400_000L
    }
}

fun sampleTask(
    id: String = "task-1",
    title: String = "Water plants",
    notes: String = "",
    scheduledDate: LocalDate = LocalDate(2026, 11, 28),
    recurrence: RecurrenceRule = RecurrenceRule.None,
    reminderTime: LocalTime? = null,
    createdAtEpochMillis: Long = 1_000L,
): Task = Task(
    id = id,
    title = title,
    notes = notes,
    scheduledDate = scheduledDate,
    recurrence = recurrence,
    reminderTime = reminderTime,
    createdAtEpochMillis = createdAtEpochMillis,
)
