package com.carpediem.presentation

import com.carpediem.domain.engine.TaskValidationResult
import com.carpediem.domain.model.DaySchedule
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import com.carpediem.domain.model.TodayPlan
import com.carpediem.domain.model.WeekPlan
import com.carpediem.reminders.ScheduledReminder
import com.carpediem.voice.VoiceInputState
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

enum class AppTab {
    TODAY,
    WEEK,
}

enum class RecurrenceMode {
    NONE,
    DAILY,
    WEEKLY,
}

data class TaskEditorState(
    val editingTaskId: String? = null,
    val title: String = "",
    val notes: String = "",
    val scheduledDate: LocalDate,
    val recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
    val selectedWeekdays: Set<DayOfWeek> = emptySet(),
    val reminderEnabled: Boolean = false,
    val reminderTime: LocalTime = LocalTime(9, 0),
    val validation: TaskValidationResult = TaskValidationResult(),
    val hasAttemptedSave: Boolean = false,
    val filledFromVoice: Boolean = false,
) {
    val isEditing: Boolean
        get() = editingTaskId != null

    val effectiveReminderTime: LocalTime?
        get() = if (reminderEnabled) reminderTime else null

    fun toRecurrenceRule(): RecurrenceRule = when (recurrenceMode) {
        RecurrenceMode.NONE -> RecurrenceRule.None
        RecurrenceMode.DAILY -> RecurrenceRule.Daily
        RecurrenceMode.WEEKLY -> RecurrenceRule.Weekly(selectedWeekdays)
    }
}

data class CarpeDiemUiState(
    val activeTab: AppTab = AppTab.TODAY,
    val todayPlan: TodayPlan,
    val isCompletedSectionExpanded: Boolean = false,
    val weekAnchorDate: LocalDate,
    val selectedWeekDate: LocalDate,
    val weekPlan: WeekPlan,
    val editor: TaskEditorState? = null,
    val pendingDeleteTask: Task? = null,
    val reschedulingTask: Task? = null,
    val reminderCapabilityNote: String? = null,
    val activeReminderBanner: ScheduledReminder? = null,
    val snackbarMessage: String? = null,
    val voiceInputState: VoiceInputState = VoiceInputState.Idle,
    val isVoiceSupported: Boolean = false,
    val voiceCapabilityNote: String? = null,
) {
    val selectedDaySchedule: DaySchedule?
        get() = weekPlan.days.firstOrNull { it.date == selectedWeekDate }
            ?: weekPlan.days.firstOrNull()
}
