package com.carpediem.domain

import com.carpediem.domain.engine.NotesValidationError
import com.carpediem.domain.engine.RecurrenceValidationError
import com.carpediem.domain.engine.TaskValidator
import com.carpediem.domain.engine.TitleValidationError
import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import com.carpediem.testutil.sampleTask
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TaskValidatorTest {

    @Test
    fun validTasksPassValidation() {
        val oneTime = TaskValidator.validate(title = "Buy groceries", notes = "Milk and eggs")
        val daily = TaskValidator.validate(title = "Take vitamins", recurrence = RecurrenceRule.Daily)
        val weekly = TaskValidator.validate(
            title = "Take out trash",
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        )

        assertTrue(oneTime.isValid)
        assertTrue(daily.isValid)
        assertTrue(weekly.isValid)
    }

    @Test
    fun ac001_2_blankOrWhitespaceTitleIsBlocked() {
        val emptyResult = TaskValidator.validate(title = "")
        val whitespaceResult = TaskValidator.validate(title = "   \t\n  ")

        assertFalse(emptyResult.isValid)
        assertEquals(TitleValidationError.BLANK, emptyResult.titleError)

        assertFalse(whitespaceResult.isValid)
        assertEquals(TitleValidationError.BLANK, whitespaceResult.titleError)
    }

    @Test
    fun titleExceedingMaxLengthIsBlocked() {
        val exactLimit = "a".repeat(TaskValidator.MAX_TITLE_LENGTH)
        val exactWithPadding = "  $exactLimit  "
        val tooLong = "a".repeat(TaskValidator.MAX_TITLE_LENGTH + 1)

        assertTrue(TaskValidator.validate(title = exactWithPadding).isValid)

        val result = TaskValidator.validate(title = tooLong)
        assertFalse(result.isValid)
        assertEquals(TitleValidationError.TOO_LONG, result.titleError)
    }

    @Test
    fun notesExceedingMaxLengthIsBlocked() {
        val exactLimit = "n".repeat(TaskValidator.MAX_NOTES_LENGTH)
        val tooLong = "n".repeat(TaskValidator.MAX_NOTES_LENGTH + 1)

        assertTrue(TaskValidator.validate(title = "Valid", notes = exactLimit).isValid)

        val result = TaskValidator.validate(title = "Valid", notes = tooLong)
        assertFalse(result.isValid)
        assertNull(result.titleError)
        assertEquals(NotesValidationError.TOO_LONG, result.notesError)
    }

    @Test
    fun ac001_3_weeklyRecurrenceWithNoDaysSelectedIsBlocked() {
        val result = TaskValidator.validate(
            title = "Vacuum living room",
            recurrence = RecurrenceRule.Weekly(emptySet()),
        )

        assertFalse(result.isValid)
        assertEquals(RecurrenceValidationError.WEEKLY_DAYS_EMPTY, result.recurrenceError)
    }

    @Test
    fun multipleValidationErrorsAreReportedTogether() {
        val result = TaskValidator.validate(
            title = "   ",
            notes = "x".repeat(TaskValidator.MAX_NOTES_LENGTH + 5),
            recurrence = RecurrenceRule.Weekly(emptySet()),
        )

        assertFalse(result.isValid)
        assertEquals(TitleValidationError.BLANK, result.titleError)
        assertEquals(NotesValidationError.TOO_LONG, result.notesError)
        assertEquals(RecurrenceValidationError.WEEKLY_DAYS_EMPTY, result.recurrenceError)
    }

    @Test
    fun domainModelsRoundTripThroughJsonSerialization() {
        val task = sampleTask(
            id = "t-weekly",
            title = "Laundry",
            notes = "Whites and colors",
            scheduledDate = LocalDate(2026, 11, 28),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)),
            reminderTime = LocalTime(18, 30),
            createdAtEpochMillis = 42_000L,
        )
        val record = CompletionRecord(
            taskId = task.id,
            occurrenceDate = LocalDate(2026, 12, 1),
            status = CompletionStatus.COMPLETED,
            recordedOnDate = LocalDate(2026, 12, 1),
            recordedAtEpochMillis = 99_000L,
        )

        val decodedTask = Json.decodeFromString<Task>(Json.encodeToString(task))
        val decodedRecord = Json.decodeFromString<CompletionRecord>(Json.encodeToString(record))

        assertEquals(task, decodedTask)
        assertEquals(record, decodedRecord)
    }
}
