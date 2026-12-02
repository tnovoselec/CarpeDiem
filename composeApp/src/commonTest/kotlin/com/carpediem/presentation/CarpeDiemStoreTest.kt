package com.carpediem.presentation

import com.carpediem.data.LocalTaskRepository
import com.carpediem.domain.engine.RecurrenceValidationError
import com.carpediem.domain.engine.TitleValidationError
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.reminders.ReminderCoordinator
import com.carpediem.reminders.ReminderPermissionStatus
import com.carpediem.reminders.ScheduledReminder
import com.carpediem.testutil.FakeAppClock
import com.carpediem.testutil.FakeReminderScheduler
import com.carpediem.testutil.FakeVoiceInputClient
import com.carpediem.testutil.InMemoryPlatformStorage
import com.carpediem.testutil.sampleTask
import com.carpediem.voice.VoiceInputError
import com.carpediem.voice.VoiceInputState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CarpeDiemStoreTest {

    private data class StoreHarness(
        val clock: FakeAppClock,
        val storage: InMemoryPlatformStorage,
        val repository: LocalTaskRepository,
        val scheduler: FakeReminderScheduler,
        val coordinator: ReminderCoordinator,
        val voiceClient: FakeVoiceInputClient,
        val store: CarpeDiemStore,
    )

    private fun TestScope.createHarness(
        date: LocalDate = LocalDate(2026, 11, 28), // Saturday
        time: LocalTime = LocalTime(9, 0),
        storage: InMemoryPlatformStorage = InMemoryPlatformStorage(),
        permissionResult: ReminderPermissionStatus = ReminderPermissionStatus.GRANTED,
        capabilityNote: String? = null,
        voiceSupported: Boolean = true,
    ): StoreHarness {
        val clock = FakeAppClock(currentDate = date, currentTime = time)
        val repository = LocalTaskRepository(storage)
        val scheduler = FakeReminderScheduler(
            permissionResult = permissionResult,
            capabilityNote = capabilityNote,
        )
        val coordinator = ReminderCoordinator(clock, scheduler)
        val voiceClient = FakeVoiceInputClient(isSupported = voiceSupported)
        var nextId = 0
        val store = CarpeDiemStore(
            repository = repository,
            clock = clock,
            reminderCoordinator = coordinator,
            scope = backgroundScope,
            voiceInputClient = voiceClient,
            idGenerator = { "id-${++nextId}" },
        )
        return StoreHarness(clock, storage, repository, scheduler, coordinator, voiceClient, store)
    }

    @Test
    fun ac001_1_quickCaptureCreatesPersistsAndShowsTaskToday() = runTest(UnconfinedTestDispatcher()) {
        val harness = createHarness()

        harness.store.openCreateTask()
        harness.store.updateDraftTitle("  Water monstera  ")
        val saved = harness.store.saveDraftAndAwait()

        assertTrue(saved)
        assertNull(harness.store.uiState.value.editor)
        val active = harness.store.uiState.value.todayPlan.todayActive
        assertEquals(1, active.size)
        assertEquals("Water monstera", active.single().task.title)
        assertEquals(1, harness.repository.tasks.value.size)
    }

    @Test
    fun ac001_2_and_ac001_3_validationBlocksSaveAndClearsLiveWhenFixed() = runTest(UnconfinedTestDispatcher()) {
        val harness = createHarness()

        harness.store.openCreateTask()
        harness.store.updateDraftTitle("   ")
        harness.store.updateDraftRecurrenceMode(RecurrenceMode.WEEKLY)

        val blocked = harness.store.saveDraftAndAwait()
        assertFalse(blocked)
        val editorWithErrors = harness.store.uiState.value.editor
        assertNotNull(editorWithErrors)
        assertTrue(editorWithErrors.hasAttemptedSave)
        assertEquals(TitleValidationError.BLANK, editorWithErrors.validation.titleError)
        assertEquals(RecurrenceValidationError.WEEKLY_DAYS_EMPTY, editorWithErrors.validation.recurrenceError)
        assertTrue(harness.repository.tasks.value.isEmpty())

        // Fix both fields -> errors clear immediately and save succeeds
        harness.store.updateDraftTitle("Take out trash")
        harness.store.toggleDraftWeekday(DayOfWeek.MONDAY)
        assertTrue(harness.store.uiState.value.editor!!.validation.isValid)

        assertTrue(harness.store.saveDraftAndAwait())
        val savedTask = harness.repository.tasks.value.single()
        assertEquals(RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY)), savedTask.recurrence)
    }

    @Test
    fun ac001_4_editingTaskUpdatesPersistenceAndReschedulesReminder() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 11, 28)
        val harness = createHarness(date = today, time = LocalTime(9, 0))
        val initial = sampleTask(
            id = "edit-1",
            title = "Pay rent",
            scheduledDate = today,
            reminderTime = LocalTime(12, 0),
        )
        harness.repository.saveTask(initial)
        harness.store.refreshForCurrentDate()

        harness.store.openEditTask("edit-1")
        harness.store.updateDraftTitle("Pay rent and utilities")
        harness.store.updateDraftNotes("Bank transfer")
        harness.store.updateDraftReminderTime(LocalTime(17, 30))
        assertTrue(harness.store.saveDraftAndAwait())

        val updated = harness.repository.getTask("edit-1")
        assertNotNull(updated)
        assertEquals("Pay rent and utilities", updated.title)
        assertEquals("Bank transfer", updated.notes)
        assertEquals(LocalTime(17, 30), harness.scheduler.scheduled["edit-1"]?.triggerTime)
    }

    @Test
    fun ac001_5_deleteConfirmationForRecurringAndImmediateForOneTime() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 11, 28)
        val harness = createHarness(date = today, time = LocalTime(8, 0))
        val oneTime = sampleTask(id = "one", title = "Call dentist", scheduledDate = today, reminderTime = LocalTime(14, 0))
        val daily = sampleTask(
            id = "daily",
            title = "Vitamins",
            scheduledDate = today,
            recurrence = RecurrenceRule.Daily,
            reminderTime = LocalTime(15, 0),
        )
        harness.repository.saveTask(oneTime)
        harness.repository.saveTask(daily)
        harness.store.refreshForCurrentDate()

        // One-time task deletes immediately and cancels reminder
        harness.store.requestDeleteTask("one")
        assertNull(harness.repository.getTask("one"))
        assertNull(harness.scheduler.scheduled["one"])
        assertNull(harness.store.uiState.value.pendingDeleteTask)

        // Recurring task asks for confirmation first
        harness.store.requestDeleteTask("daily")
        assertEquals(daily, harness.store.uiState.value.pendingDeleteTask)
        assertNotNull(harness.repository.getTask("daily"))

        // Dismiss keeps the task intact
        harness.store.dismissDeleteDialog()
        assertNull(harness.store.uiState.value.pendingDeleteTask)
        assertNotNull(harness.repository.getTask("daily"))

        // Confirm removes the recurring task and cancels its reminder
        harness.store.requestDeleteTask("daily")
        harness.store.confirmDeleteTask()
        assertNull(harness.repository.getTask("daily"))
        assertNull(harness.scheduler.scheduled["daily"])
        assertNull(harness.store.uiState.value.pendingDeleteTask)
    }

    @Test
    fun ac002_completeAndUndoTransitionBetweenActiveOverdueAndCompletedToday() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 11, 28)
        val overdueDate = LocalDate(2026, 11, 25)
        val harness = createHarness(date = today)

        harness.repository.saveTask(sampleTask(id = "t-today", title = "Dishes", scheduledDate = today))
        harness.repository.saveTask(sampleTask(id = "t-overdue", title = "Return books", scheduledDate = overdueDate))
        harness.store.refreshForCurrentDate()

        assertEquals(0, harness.store.uiState.value.todayPlan.completedCount)
        assertEquals(2, harness.store.uiState.value.todayPlan.totalCount)

        // Complete today task
        harness.store.toggleComplete("t-today", today)
        assertEquals(1, harness.store.uiState.value.todayPlan.completedCount)
        assertTrue(harness.store.uiState.value.todayPlan.todayActive.isEmpty())

        // Complete overdue task
        harness.store.toggleComplete("t-overdue", overdueDate)
        assertEquals(2, harness.store.uiState.value.todayPlan.completedCount)
        assertTrue(harness.store.uiState.value.todayPlan.overdue.isEmpty())

        // Undo overdue task -> returns to Overdue
        harness.store.toggleComplete("t-overdue", overdueDate)
        assertEquals(1, harness.store.uiState.value.todayPlan.completedCount)
        assertEquals(listOf("t-overdue"), harness.store.uiState.value.todayPlan.overdue.map { it.task.id })

        // Undo today task -> returns to Today
        harness.store.toggleComplete("t-today", today)
        assertEquals(0, harness.store.uiState.value.todayPlan.completedCount)
        assertEquals(listOf("t-today"), harness.store.uiState.value.todayPlan.todayActive.map { it.task.id })
    }

    @Test
    fun ac003_weekNavigationDayAddAndRescheduleUpdateReminder() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 11, 23) // Monday
        val tuesday = LocalDate(2026, 11, 24)
        val friday = LocalDate(2026, 11, 27)
        val nextWednesday = LocalDate(2026, 12, 2)
        val harness = createHarness(date = today, time = LocalTime(8, 0))

        harness.store.selectTab(AppTab.WEEK)
        harness.store.nextWeek()
        harness.store.selectWeekDay(nextWednesday)
        assertFalse(harness.store.uiState.value.weekPlan.isCurrentWeek)

        // AC-003.2: Add task directly on next Wednesday
        harness.store.openCreateTask()
        assertEquals(nextWednesday, harness.store.uiState.value.editor?.scheduledDate)
        harness.store.updateDraftTitle("Car service")
        assertTrue(harness.store.saveDraftAndAwait())
        assertEquals(
            listOf("Car service"),
            harness.store.uiState.value.selectedDaySchedule?.occurrences?.map { it.task.title },
        )

        // AC-003.3: Jump back to This Week
        harness.store.jumpToThisWeek()
        assertTrue(harness.store.uiState.value.weekPlan.isCurrentWeek)
        assertEquals(today, harness.store.uiState.value.selectedWeekDate)

        // AC-003.4: Reschedule one-time task from Tuesday to Friday and update reminder
        val tuesdayTask = sampleTask(
            id = "exp",
            title = "Submit expenses",
            scheduledDate = tuesday,
            reminderTime = LocalTime(16, 0),
        )
        harness.repository.saveTask(tuesdayTask)
        harness.store.refreshForCurrentDate()
        assertEquals(tuesday, harness.scheduler.scheduled["exp"]?.triggerDate)

        harness.store.rescheduleTask("exp", friday)
        val weekDays = harness.store.uiState.value.weekPlan.days
        assertTrue(weekDays.first { it.date == tuesday }.occurrences.isEmpty())
        assertEquals(listOf("exp"), weekDays.first { it.date == friday }.occurrences.map { it.task.id })
        assertEquals(friday, harness.scheduler.scheduled["exp"]?.triggerDate)
    }

    @Test
    fun ac005_overdueMoveToTodayMoveToTomorrowSkipAndDailyMissedChip() = runTest(UnconfinedTestDispatcher()) {
        // Thursday 2026-11-26
        val thursday = LocalDate(2026, 11, 26)
        val tomorrow = thursday.plus(1, DateTimeUnit.DAY)
        val harness = createHarness(date = thursday, time = LocalTime(8, 0))

        val overdueOne = sampleTask(
            id = "o1",
            title = "Fix hinge",
            scheduledDate = LocalDate(2026, 11, 23),
            reminderTime = LocalTime(14, 0),
        )
        val overdueTwo = sampleTask(
            id = "o2",
            title = "Order filter",
            scheduledDate = LocalDate(2026, 11, 24),
            reminderTime = LocalTime(15, 0),
        )
        val weeklyMissed = sampleTask(
            id = "w1",
            title = "Take out trash",
            scheduledDate = LocalDate(2026, 11, 10),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY)),
        )
        val dailyMissed = sampleTask(
            id = "d1",
            title = "Stretch",
            scheduledDate = LocalDate(2026, 11, 20),
            recurrence = RecurrenceRule.Daily,
        )

        listOf(overdueOne, overdueTwo, weeklyMissed, dailyMissed).forEach(harness.repository::saveTask)
        harness.store.refreshForCurrentDate()

        // Verify initial state: 3 overdue (o1, o2, most recent Tue of w1), dailyMissed in Today with chip
        assertEquals(setOf("o1", "o2", "w1"), harness.store.uiState.value.todayPlan.overdue.map { it.task.id }.toSet())
        assertTrue(harness.store.uiState.value.todayPlan.todayActive.single { it.task.id == "d1" }.missedYesterday)

        // AC-005.2: Move o1 to Today
        harness.store.moveTaskToToday("o1")
        assertTrue(harness.store.uiState.value.todayPlan.overdue.none { it.task.id == "o1" })
        assertTrue(harness.store.uiState.value.todayPlan.todayActive.any { it.task.id == "o1" })
        assertEquals(thursday, harness.scheduler.scheduled["o1"]?.triggerDate)

        // AC-005.6: Move o2 to Tomorrow
        harness.store.moveTaskToTomorrow("o2")
        assertTrue(harness.store.uiState.value.todayPlan.overdue.none { it.task.id == "o2" })
        assertTrue(harness.store.uiState.value.todayPlan.todayActive.none { it.task.id == "o2" })
        val tomorrowSchedule = harness.store.uiState.value.weekPlan.days.first { it.date == tomorrow }
        assertTrue(tomorrowSchedule.occurrences.any { it.task.id == "o2" })
        assertEquals(tomorrow, harness.scheduler.scheduled["o2"]?.triggerDate)

        // AC-005.4: Skip overdue weekly occurrence (Tue 2026-11-24)
        harness.store.skipOccurrence("w1", LocalDate(2026, 11, 24))
        assertTrue(harness.store.uiState.value.todayPlan.overdue.isEmpty())
    }

    @Test
    fun ac006_permissionDenialRecurringAdvancementAndInAppBanner() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 11, 28)
        val webNote = "On Web, reminders fire while this tab is open."
        val deniedHarness = createHarness(
            date = today,
            time = LocalTime(8, 0),
            permissionResult = ReminderPermissionStatus.DENIED,
            capabilityNote = webNote,
        )

        assertEquals(webNote, deniedHarness.store.uiState.value.reminderCapabilityNote)

        // AC-006.3: Denied permission still saves task and sets non-blocking message
        deniedHarness.store.openCreateTask()
        deniedHarness.store.updateDraftTitle("Take vitamins")
        deniedHarness.store.updateDraftReminderEnabled(true)
        deniedHarness.store.updateDraftReminderTime(LocalTime(18, 0))
        assertTrue(deniedHarness.store.saveDraftAndAwait())
        assertEquals(1, deniedHarness.repository.tasks.value.size)
        assertEquals(CarpeDiemStore.PERMISSION_DENIED_MESSAGE, deniedHarness.store.uiState.value.snackbarMessage)
        assertTrue(deniedHarness.scheduler.scheduled.isEmpty())

        deniedHarness.store.dismissSnackbar()
        assertNull(deniedHarness.store.uiState.value.snackbarMessage)

        // In-app due reminder banner (Web)
        val due = ScheduledReminder("id-1", "Take vitamins", "", today, LocalTime(18, 0))
        deniedHarness.scheduler.emitDueReminder(due)
        assertEquals(due, deniedHarness.store.uiState.value.activeReminderBanner)
        deniedHarness.store.dismissReminderBanner()
        assertNull(deniedHarness.store.uiState.value.activeReminderBanner)

        // AC-006.4: Granted permission + completing daily task advances reminder to tomorrow
        val grantedHarness = createHarness(date = today, time = LocalTime(8, 0))
        grantedHarness.store.openCreateTask()
        grantedHarness.store.updateDraftTitle("Evening walk")
        grantedHarness.store.updateDraftRecurrenceMode(RecurrenceMode.DAILY)
        grantedHarness.store.updateDraftReminderEnabled(true)
        grantedHarness.store.updateDraftReminderTime(LocalTime(19, 0))
        assertTrue(grantedHarness.store.saveDraftAndAwait())

        val taskId = grantedHarness.repository.tasks.value.single().id
        assertEquals(today, grantedHarness.scheduler.scheduled[taskId]?.triggerDate)

        grantedHarness.store.toggleComplete(taskId, today)
        assertEquals(today.plus(1, DateTimeUnit.DAY), grantedHarness.scheduler.scheduled[taskId]?.triggerDate)
    }

    @Test
    fun ac007_1_statePersistsAcrossRestartAndResetsDailyChoreNextDay() = runTest(UnconfinedTestDispatcher()) {
        val sharedStorage = InMemoryPlatformStorage()
        val day1 = LocalDate(2026, 11, 28)

        val session1 = createHarness(date = day1, time = LocalTime(8, 0), storage = sharedStorage)
        session1.store.openCreateTask()
        session1.store.updateDraftTitle("Make bed")
        session1.store.updateDraftRecurrenceMode(RecurrenceMode.DAILY)
        session1.store.updateDraftReminderEnabled(true)
        session1.store.updateDraftReminderTime(LocalTime(9, 30))
        assertTrue(session1.store.saveDraftAndAwait())

        val taskId = session1.repository.tasks.value.single().id
        session1.store.toggleComplete(taskId, day1)
        assertEquals(1, session1.store.uiState.value.todayPlan.completedCount)

        // Simulate app restart on same day -> completion preserved and tomorrow's reminder synced on launch
        val session2 = createHarness(date = day1, time = LocalTime(10, 0), storage = sharedStorage)
        assertEquals(1, session2.store.uiState.value.todayPlan.completedCount)
        assertTrue(session2.store.uiState.value.todayPlan.todayActive.isEmpty())
        assertEquals(day1.plus(1, DateTimeUnit.DAY), session2.scheduler.scheduled[taskId]?.triggerDate)

        // Advance clock to next day -> fresh occurrence active without "Missed yesterday"
        session2.clock.advanceDays(1)
        session2.store.refreshForCurrentDate()
        val day2Plan = session2.store.uiState.value.todayPlan
        assertEquals(0, day2Plan.completedCount)
        assertEquals(1, day2Plan.todayActive.size)
        assertFalse(day2Plan.todayActive.single().missedYesterday)
    }

    @Test
    fun ac008_1_to_ac008_4_quickMicPreFillsEditorWithoutAutoSaving() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 12, 2) // Wednesday
        val harness = createHarness(date = today, time = LocalTime(9, 0))

        harness.store.startVoiceCapture(fromEditor = false)
        assertEquals(VoiceInputState.Listening, harness.store.uiState.value.voiceInputState)

        harness.voiceClient.emitPartial("Take out trash")
        assertEquals(VoiceInputState.Partial("Take out trash"), harness.store.uiState.value.voiceInputState)

        harness.voiceClient.emitResult("Take out trash every Tuesday at 6pm")

        // Editor opens pre-filled for review; task is NOT auto-saved yet
        assertEquals(VoiceInputState.Idle, harness.store.uiState.value.voiceInputState)
        assertTrue(harness.repository.tasks.value.isEmpty())

        val draft = harness.store.uiState.value.editor
        assertNotNull(draft)
        assertTrue(draft.filledFromVoice)
        assertEquals("Take out trash", draft.title)
        assertEquals(RecurrenceMode.WEEKLY, draft.recurrenceMode)
        assertEquals(setOf(DayOfWeek.TUESDAY), draft.selectedWeekdays)
        assertTrue(draft.reminderEnabled)
        assertEquals(LocalTime(18, 0), draft.reminderTime)

        // 1-tap Save persists the parsed task and schedules its reminder
        assertTrue(harness.store.saveDraftAndAwait())
        val saved = harness.repository.tasks.value.single()
        assertEquals("Take out trash", saved.title)
        assertEquals(RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY)), saved.recurrence)
        assertEquals(LocalTime(18, 0), saved.reminderTime)
    }

    @Test
    fun ac008_5_inEditorVoiceDictationUpdatesExistingDraftInPlace() = runTest(UnconfinedTestDispatcher()) {
        val today = LocalDate(2026, 12, 2) // Wednesday
        val harness = createHarness(date = today)

        harness.store.openCreateTask(initialDate = LocalDate(2026, 12, 5))
        harness.store.updateDraftNotes("Remember insurance card")
        harness.store.startVoiceCapture(fromEditor = true)
        harness.voiceClient.emitResult("Call dentist tomorrow at 9:30 am")

        val draft = harness.store.uiState.value.editor
        assertNotNull(draft)
        assertTrue(draft.filledFromVoice)
        assertEquals("Call dentist", draft.title)
        assertEquals("Remember insurance card", draft.notes) // existing notes preserved
        assertEquals(LocalDate(2026, 12, 3), draft.scheduledDate)
        assertTrue(draft.reminderEnabled)
        assertEquals(LocalTime(9, 30), draft.reminderTime)
    }

    @Test
    fun ac008_6_voiceErrorsAndUnsupportedDevicesShowNonBlockingFeedback() = runTest(UnconfinedTestDispatcher()) {
        val unsupportedHarness = createHarness(voiceSupported = false)
        unsupportedHarness.store.startVoiceCapture()
        assertEquals(VoiceInputState.Idle, unsupportedHarness.store.uiState.value.voiceInputState)
        assertEquals(
            CarpeDiemStore.VOICE_UNSUPPORTED_MESSAGE,
            unsupportedHarness.store.uiState.value.snackbarMessage,
        )

        val harness = createHarness(voiceSupported = true)
        harness.store.startVoiceCapture()
        harness.voiceClient.emitError(VoiceInputError.PERMISSION_DENIED)
        assertEquals(VoiceInputState.Idle, harness.store.uiState.value.voiceInputState)
        assertEquals(
            CarpeDiemStore.VOICE_PERMISSION_DENIED_MESSAGE,
            harness.store.uiState.value.snackbarMessage,
        )

        harness.store.startVoiceCapture()
        harness.voiceClient.emitError(VoiceInputError.NO_SPEECH)
        assertEquals(
            CarpeDiemStore.VOICE_NO_SPEECH_MESSAGE,
            harness.store.uiState.value.snackbarMessage,
        )
    }
}
