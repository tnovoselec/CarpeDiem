package com.carpediem.presentation

import com.carpediem.data.TaskRepository
import com.carpediem.domain.clock.AppClock
import com.carpediem.domain.engine.TaskValidator
import com.carpediem.domain.engine.TodayPlanner
import com.carpediem.domain.engine.WeekPlanner
import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.OccurrenceKey
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import com.carpediem.reminders.ReminderCoordinator
import com.carpediem.reminders.ReminderPermissionStatus
import com.carpediem.reminders.ScheduledReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.random.Random

class CarpeDiemStore(
    private val repository: TaskRepository,
    private val clock: AppClock,
    private val reminderCoordinator: ReminderCoordinator,
    private val scope: CoroutineScope,
    private val idGenerator: () -> String = defaultIdGenerator(clock),
) {
    private var activeTab: AppTab = AppTab.TODAY
    private var isCompletedSectionExpanded: Boolean = false
    private var weekAnchorDate: LocalDate = clock.today()
    private var selectedWeekDate: LocalDate = clock.today()
    private var editor: TaskEditorState? = null
    private var pendingDeleteTask: Task? = null
    private var reschedulingTask: Task? = null
    private var activeReminderBanner: ScheduledReminder? = null
    private var snackbarMessage: String? = null

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<CarpeDiemUiState> = _uiState.asStateFlow()

    init {
        reminderCoordinator.syncAll(
            tasks = repository.tasks.value,
            records = repository.completionRecords.value,
        )
        scope.launch {
            reminderCoordinator.dueInAppReminders.collect { dueReminder ->
                activeReminderBanner = dueReminder
                publishState()
            }
        }
    }

    fun selectTab(tab: AppTab) {
        activeTab = tab
        publishState()
    }

    fun refreshForCurrentDate() {
        reminderCoordinator.syncAll(
            tasks = repository.tasks.value,
            records = repository.completionRecords.value,
        )
        publishState()
    }

    fun toggleCompletedSectionExpanded() {
        isCompletedSectionExpanded = !isCompletedSectionExpanded
        publishState()
    }

    fun openCreateTask(initialDate: LocalDate? = null) {
        val targetDate = initialDate ?: when (activeTab) {
            AppTab.TODAY -> clock.today()
            AppTab.WEEK -> selectedWeekDate
        }
        editor = TaskEditorState(
            scheduledDate = targetDate,
            reminderTime = DEFAULT_REMINDER_TIME,
        )
        publishState()
    }

    fun openEditTask(taskId: String) {
        val existing = repository.getTask(taskId) ?: return
        val (mode, weekdays) = when (val rule = existing.recurrence) {
            RecurrenceRule.None -> RecurrenceMode.NONE to emptySet()
            RecurrenceRule.Daily -> RecurrenceMode.DAILY to emptySet()
            is RecurrenceRule.Weekly -> RecurrenceMode.WEEKLY to rule.daysOfWeek
        }
        editor = TaskEditorState(
            editingTaskId = existing.id,
            title = existing.title,
            notes = existing.notes,
            scheduledDate = existing.scheduledDate,
            recurrenceMode = mode,
            selectedWeekdays = weekdays,
            reminderEnabled = existing.reminderTime != null,
            reminderTime = existing.reminderTime ?: DEFAULT_REMINDER_TIME,
        )
        publishState()
    }

    fun dismissEditor() {
        editor = null
        publishState()
    }

    fun updateDraftTitle(title: String) {
        updateEditor { it.copy(title = title) }
    }

    fun updateDraftNotes(notes: String) {
        updateEditor { it.copy(notes = notes) }
    }

    fun updateDraftDate(date: LocalDate) {
        updateEditor { it.copy(scheduledDate = date) }
    }

    fun updateDraftRecurrenceMode(mode: RecurrenceMode) {
        updateEditor { it.copy(recurrenceMode = mode) }
    }

    fun toggleDraftWeekday(day: DayOfWeek) {
        updateEditor { current ->
            val updatedDays = if (day in current.selectedWeekdays) {
                current.selectedWeekdays - day
            } else {
                current.selectedWeekdays + day
            }
            current.copy(selectedWeekdays = updatedDays)
        }
    }

    fun updateDraftReminderEnabled(enabled: Boolean) {
        updateEditor { it.copy(reminderEnabled = enabled) }
    }

    fun updateDraftReminderTime(time: LocalTime) {
        updateEditor { it.copy(reminderTime = time) }
    }

    fun saveDraft() {
        scope.launch {
            saveDraftAndAwait()
        }
    }

    suspend fun saveDraftAndAwait(): Boolean {
        val currentDraft = editor ?: return false
        val recurrence = currentDraft.toRecurrenceRule()
        val validation = TaskValidator.validate(
            title = currentDraft.title,
            notes = currentDraft.notes,
            recurrence = recurrence,
        )

        if (!validation.isValid) {
            editor = currentDraft.copy(
                validation = validation,
                hasAttemptedSave = true,
            )
            publishState()
            return false
        }

        val existing = currentDraft.editingTaskId?.let(repository::getTask)
        val task = Task(
            id = existing?.id ?: idGenerator(),
            title = currentDraft.title.trim(),
            notes = currentDraft.notes.trim(),
            scheduledDate = currentDraft.scheduledDate,
            recurrence = recurrence,
            reminderTime = currentDraft.effectiveReminderTime,
            createdAtEpochMillis = existing?.createdAtEpochMillis ?: clock.nowEpochMillis(),
        )

        repository.saveTask(task)
        editor = null
        publishState()

        val permissionStatus = reminderCoordinator.syncTask(
            task = task,
            records = repository.completionRecords.value,
            requestPermission = task.reminderTime != null,
        )
        if (permissionStatus == ReminderPermissionStatus.DENIED) {
            snackbarMessage = PERMISSION_DENIED_MESSAGE
            publishState()
        }
        return true
    }

    fun requestDeleteTask(taskId: String) {
        val task = repository.getTask(taskId) ?: return
        if (task.recurrence != RecurrenceRule.None) {
            pendingDeleteTask = task
            publishState()
        } else {
            deleteTaskInternal(task.id)
        }
    }

    fun confirmDeleteTask() {
        val target = pendingDeleteTask ?: return
        pendingDeleteTask = null
        deleteTaskInternal(target.id)
    }

    fun dismissDeleteDialog() {
        pendingDeleteTask = null
        publishState()
    }

    private fun deleteTaskInternal(taskId: String) {
        repository.deleteTask(taskId)
        reminderCoordinator.onTaskDeleted(taskId)
        if (editor?.editingTaskId == taskId) {
            editor = null
        }
        if (reschedulingTask?.id == taskId) {
            reschedulingTask = null
        }
        if (activeReminderBanner?.taskId == taskId) {
            activeReminderBanner = null
        }
        publishState()
    }

    fun toggleComplete(taskId: String, occurrenceDate: LocalDate) {
        val task = repository.getTask(taskId) ?: return
        val key = OccurrenceKey(taskId = taskId, occurrenceDate = occurrenceDate)
        val existing = repository.completionRecords.value.firstOrNull { it.key == key }

        if (existing?.status == CompletionStatus.COMPLETED) {
            repository.clearCompletion(taskId, occurrenceDate)
        } else {
            repository.recordCompletion(
                CompletionRecord(
                    taskId = taskId,
                    occurrenceDate = occurrenceDate,
                    status = CompletionStatus.COMPLETED,
                    recordedOnDate = clock.today(),
                    recordedAtEpochMillis = clock.nowEpochMillis(),
                ),
            )
        }

        reminderCoordinator.syncTaskSchedule(task, repository.completionRecords.value)
        publishState()
    }

    fun skipOccurrence(taskId: String, occurrenceDate: LocalDate) {
        val task = repository.getTask(taskId) ?: return
        repository.recordCompletion(
            CompletionRecord(
                taskId = taskId,
                occurrenceDate = occurrenceDate,
                status = CompletionStatus.SKIPPED,
                recordedOnDate = clock.today(),
                recordedAtEpochMillis = clock.nowEpochMillis(),
            ),
        )
        reminderCoordinator.syncTaskSchedule(task, repository.completionRecords.value)
        publishState()
    }

    fun moveTaskToToday(taskId: String) {
        rescheduleTask(taskId, clock.today())
    }

    fun moveTaskToTomorrow(taskId: String) {
        rescheduleTask(taskId, clock.today().plus(1, DateTimeUnit.DAY))
    }

    fun openReschedule(taskId: String) {
        val task = repository.getTask(taskId) ?: return
        if (task.recurrence != RecurrenceRule.None) return
        reschedulingTask = task
        publishState()
    }

    fun dismissReschedule() {
        reschedulingTask = null
        publishState()
    }

    fun rescheduleTask(taskId: String, newDate: LocalDate) {
        val task = repository.getTask(taskId) ?: return
        val updated = task.copy(scheduledDate = newDate)
        repository.saveTask(updated)
        reminderCoordinator.syncTaskSchedule(updated, repository.completionRecords.value)
        if (reschedulingTask?.id == taskId) {
            reschedulingTask = null
        }
        publishState()
    }

    fun selectWeekDay(date: LocalDate) {
        selectedWeekDate = date
        weekAnchorDate = WeekPlanner.startOfWeek(date)
        publishState()
    }

    fun previousWeek() {
        weekAnchorDate = WeekPlanner.previousWeekStart(weekAnchorDate)
        selectedWeekDate = selectedWeekDate.minus(7, DateTimeUnit.DAY)
        publishState()
    }

    fun nextWeek() {
        weekAnchorDate = WeekPlanner.nextWeekStart(weekAnchorDate)
        selectedWeekDate = selectedWeekDate.plus(7, DateTimeUnit.DAY)
        publishState()
    }

    fun jumpToThisWeek() {
        val today = clock.today()
        weekAnchorDate = today
        selectedWeekDate = today
        publishState()
    }

    fun dismissReminderBanner() {
        activeReminderBanner = null
        publishState()
    }

    fun dismissSnackbar() {
        snackbarMessage = null
        publishState()
    }

    private fun updateEditor(transform: (TaskEditorState) -> TaskEditorState) {
        val current = editor ?: return
        val updated = transform(current)
        editor = if (updated.hasAttemptedSave) {
            updated.copy(
                validation = TaskValidator.validate(
                    title = updated.title,
                    notes = updated.notes,
                    recurrence = updated.toRecurrenceRule(),
                ),
            )
        } else {
            updated
        }
        publishState()
    }

    private fun publishState() {
        _uiState.update { buildUiState() }
    }

    private fun buildUiState(): CarpeDiemUiState {
        val today = clock.today()
        val tasks = repository.tasks.value
        val records = repository.completionRecords.value

        return CarpeDiemUiState(
            activeTab = activeTab,
            todayPlan = TodayPlanner.buildPlan(today = today, tasks = tasks, records = records),
            isCompletedSectionExpanded = isCompletedSectionExpanded,
            weekAnchorDate = weekAnchorDate,
            selectedWeekDate = selectedWeekDate,
            weekPlan = WeekPlanner.buildWeek(
                anchorDate = weekAnchorDate,
                today = today,
                tasks = tasks,
                records = records,
            ),
            editor = editor,
            pendingDeleteTask = pendingDeleteTask,
            reschedulingTask = reschedulingTask,
            reminderCapabilityNote = reminderCoordinator.capabilityNote,
            activeReminderBanner = activeReminderBanner,
            snackbarMessage = snackbarMessage,
        )
    }

    companion object {
        val DEFAULT_REMINDER_TIME: LocalTime = LocalTime(9, 0)
        const val PERMISSION_DENIED_MESSAGE: String =
            "Task saved. Reminders are muted until notification permission is granted."

        private fun defaultIdGenerator(clock: AppClock): () -> String {
            var counter = 0L
            return {
                counter++
                "task-${clock.nowEpochMillis()}-$counter-${Random.nextInt(1000, 9999)}"
            }
        }
    }
}
