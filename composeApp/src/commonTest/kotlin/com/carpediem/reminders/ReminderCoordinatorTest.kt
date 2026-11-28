package com.carpediem.reminders

import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.testutil.FakeAppClock
import com.carpediem.testutil.FakeReminderScheduler
import com.carpediem.testutil.sampleTask
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReminderCoordinatorTest {

    @Test
    fun ac006_1_schedulesReminderForTodayAtRequestedTime() = runTest {
        val today = LocalDate(2026, 11, 28)
        val clock = FakeAppClock(currentDate = today, currentTime = LocalTime(9, 0))
        val scheduler = FakeReminderScheduler()
        val coordinator = ReminderCoordinator(clock, scheduler)

        val task = sampleTask(
            id = "task-evening",
            title = "Start dishwasher",
            notes = "Eco mode",
            scheduledDate = today,
            reminderTime = LocalTime(18, 0),
        )

        val permission = coordinator.syncTask(task, records = emptyList(), requestPermission = true)

        assertEquals(ReminderPermissionStatus.GRANTED, permission)
        assertEquals(1, scheduler.permissionRequestCount)
        assertEquals(
            ScheduledReminder(
                taskId = "task-evening",
                title = "Start dishwasher",
                notes = "Eco mode",
                triggerDate = today,
                triggerTime = LocalTime(18, 0),
            ),
            scheduler.scheduled["task-evening"],
        )
    }

    @Test
    fun ac006_2_completingOrDeletingTaskCancelsPendingReminder() = runTest {
        val today = LocalDate(2026, 11, 28)
        val clock = FakeAppClock(currentDate = today, currentTime = LocalTime(9, 0))
        val scheduler = FakeReminderScheduler()
        val coordinator = ReminderCoordinator(clock, scheduler)

        val task = sampleTask(
            id = "t-cancel",
            title = "Send package",
            scheduledDate = today,
            reminderTime = LocalTime(16, 0),
        )
        coordinator.syncTask(task, emptyList(), requestPermission = false)
        assertTrue("t-cancel" in scheduler.scheduled)

        // Complete before reminder fires -> cancels pending notification
        val completedRecord = CompletionRecord(
            taskId = task.id,
            occurrenceDate = today,
            status = CompletionStatus.COMPLETED,
            recordedOnDate = today,
            recordedAtEpochMillis = 1_000L,
        )
        coordinator.syncTask(task, listOf(completedRecord), requestPermission = false)
        assertNull(scheduler.scheduled["t-cancel"])
        assertTrue("t-cancel" in scheduler.cancelledIds)

        // Deleting a scheduled task also cancels it
        coordinator.syncTask(task, emptyList(), requestPermission = false)
        assertTrue("t-cancel" in scheduler.scheduled)
        coordinator.onTaskDeleted("t-cancel")
        assertNull(scheduler.scheduled["t-cancel"])
    }

    @Test
    fun ac006_3_deniedPermissionDoesNotCrashAndMutesScheduling() = runTest {
        val today = LocalDate(2026, 11, 28)
        val clock = FakeAppClock(currentDate = today, currentTime = LocalTime(9, 0))
        val scheduler = FakeReminderScheduler(permissionResult = ReminderPermissionStatus.DENIED)
        val coordinator = ReminderCoordinator(clock, scheduler)

        val task = sampleTask(
            id = "t-denied",
            title = "Take medicine",
            scheduledDate = today,
            reminderTime = LocalTime(12, 0),
        )

        val permission = coordinator.syncTask(task, emptyList(), requestPermission = true)

        assertEquals(ReminderPermissionStatus.DENIED, permission)
        assertNull(scheduler.scheduled["t-denied"])
    }

    @Test
    fun ac006_4_recurringTaskSchedulesNextUncompletedOccurrence() = runTest {
        // Tuesday 2026-11-24 at 10:00
        val tuesday = LocalDate(2026, 11, 24)
        val friday = LocalDate(2026, 11, 27)
        val clock = FakeAppClock(currentDate = tuesday, currentTime = LocalTime(10, 0))
        val scheduler = FakeReminderScheduler()
        val coordinator = ReminderCoordinator(clock, scheduler)

        val weekly = sampleTask(
            id = "weekly-chore",
            title = "Water plants",
            scheduledDate = LocalDate(2026, 11, 23),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)),
            reminderTime = LocalTime(18, 0),
        )

        // Before Tuesday is completed -> scheduled for Tuesday at 18:00
        coordinator.syncTask(weekly, emptyList(), requestPermission = false)
        assertEquals(tuesday, scheduler.scheduled["weekly-chore"]?.triggerDate)

        // Once Tuesday is completed -> automatically rescheduled for Friday at 18:00
        val completedTuesday = listOf(
            CompletionRecord("weekly-chore", tuesday, CompletionStatus.COMPLETED, tuesday, 500L),
        )
        coordinator.syncTask(weekly, completedTuesday, requestPermission = false)
        assertEquals(friday, scheduler.scheduled["weekly-chore"]?.triggerDate)

        // If time has already passed today for a Daily chore -> schedules tomorrow
        clock.currentTime = LocalTime(19, 0)
        val daily = sampleTask(
            id = "daily-chore",
            title = "Evening stretch",
            scheduledDate = LocalDate(2026, 11, 20),
            recurrence = RecurrenceRule.Daily,
            reminderTime = LocalTime(18, 0),
        )
        coordinator.syncAll(listOf(weekly, daily), completedTuesday)
        assertEquals(LocalDate(2026, 11, 25), scheduler.scheduled["daily-chore"]?.triggerDate)
        assertEquals(friday, scheduler.scheduled["weekly-chore"]?.triggerDate)
    }

    @Test
    fun taskWithoutReminderCancelsAnyPreviousReminder() = runTest {
        val today = LocalDate(2026, 11, 28)
        val clock = FakeAppClock(currentDate = today, currentTime = LocalTime(9, 0))
        val scheduler = FakeReminderScheduler()
        val coordinator = ReminderCoordinator(clock, scheduler)

        val withReminder = sampleTask(id = "t1", scheduledDate = today, reminderTime = LocalTime(17, 0))
        coordinator.syncTask(withReminder, emptyList(), requestPermission = false)
        assertTrue("t1" in scheduler.scheduled)

        val withoutReminder = withReminder.copy(reminderTime = null)
        val permission = coordinator.syncTask(withoutReminder, emptyList(), requestPermission = true)

        assertNull(permission)
        assertEquals(0, scheduler.permissionRequestCount)
        assertNull(scheduler.scheduled["t1"])
    }
}
