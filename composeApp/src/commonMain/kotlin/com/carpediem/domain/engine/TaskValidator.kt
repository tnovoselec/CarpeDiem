package com.carpediem.domain.engine

import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task

enum class TitleValidationError {
    BLANK,
    TOO_LONG,
}

enum class NotesValidationError {
    TOO_LONG,
}

enum class RecurrenceValidationError {
    WEEKLY_DAYS_EMPTY,
}

data class TaskValidationResult(
    val titleError: TitleValidationError? = null,
    val notesError: NotesValidationError? = null,
    val recurrenceError: RecurrenceValidationError? = null,
) {
    val isValid: Boolean
        get() = titleError == null && notesError == null && recurrenceError == null
}

object TaskValidator {
    const val MAX_TITLE_LENGTH = 120
    const val MAX_NOTES_LENGTH = 500

    fun validate(
        title: String,
        notes: String = "",
        recurrence: RecurrenceRule = RecurrenceRule.None,
    ): TaskValidationResult {
        val trimmedTitle = title.trim()
        val titleError = when {
            trimmedTitle.isEmpty() -> TitleValidationError.BLANK
            trimmedTitle.length > MAX_TITLE_LENGTH -> TitleValidationError.TOO_LONG
            else -> null
        }

        val trimmedNotes = notes.trim()
        val notesError = if (trimmedNotes.length > MAX_NOTES_LENGTH) {
            NotesValidationError.TOO_LONG
        } else {
            null
        }

        val recurrenceError = if (recurrence is RecurrenceRule.Weekly && recurrence.daysOfWeek.isEmpty()) {
            RecurrenceValidationError.WEEKLY_DAYS_EMPTY
        } else {
            null
        }

        return TaskValidationResult(
            titleError = titleError,
            notesError = notesError,
            recurrenceError = recurrenceError,
        )
    }

    fun validate(task: Task): TaskValidationResult =
        validate(
            title = task.title,
            notes = task.notes,
            recurrence = task.recurrence,
        )
}
