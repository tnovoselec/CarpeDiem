package com.carpediem.domain

import com.carpediem.domain.engine.TodayPlanner
import com.carpediem.domain.engine.WeekPlanner
import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.OccurrenceStatus
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.testutil.FakeAppClock
import com.carpediem.testutil.sampleTask
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TodayPlannerTest {

    @Test
    fun ac002_1_and_ac002_2_progressSummaryAndCompletionTransition() {
        val today = LocalDate(2026, 11, 28)
        val t1 = sampleTask(id = "t1", title = "Task 1", scheduledDate = today, createdAtEpochMillis = 1L)
        val t2 = sampleTask(id = "t2", title = "Task 2", scheduledDate = today, createdAtEpochMillis = 2L)
        val t3 = sampleTask(id = "t3", title = "Task 3", scheduledDate = today, createdAtEpochMillis = 3L)

        val initialRecords = listOf(
            CompletionRecord(
                taskId = "t1",
                occurrenceDate = today,
                status = CompletionStatus.COMPLETED,
                recordedOnDate = today,
                recordedAtEpochMillis = 100L,
            ),
        )

        val planBefore = TodayPlanner.buildPlan(today, listOf(t1, t2, t3), initialRecords)
        assertEquals(1, planBefore.completedCount)
        assertEquals(3, planBefore.totalCount)
        assertEquals(listOf("t2", "t3"), planBefore.todayActive.map { it.task.id })
        assertEquals(listOf("t1"), planBefore.completedToday.map { it.task.id })

        // AC-002.2: Checking off t2 moves it to Completed Today and increments progress
        val updatedRecords = initialRecords + CompletionRecord(
            taskId = "t2",
            occurrenceDate = today,
            status = CompletionStatus.COMPLETED,
            recordedOnDate = today,
            recordedAtEpochMillis = 200L,
        )
        val planAfter = TodayPlanner.buildPlan(today, listOf(t1, t2, t3), updatedRecords)
        assertEquals(2, planAfter.completedCount)
        assertEquals(3, planAfter.totalCount)
        assertEquals(listOf("t3"), planAfter.todayActive.map { it.task.id })
        assertEquals(listOf("t2", "t1"), planAfter.completedToday.map { it.task.id })
    }

    @Test
    fun ac002_3_undoMovesItemBackToTodayOrOverdue() {
        val today = LocalDate(2026, 11, 28)
        val dueToday = sampleTask(id = "today-task", scheduledDate = today)
        val overdueTask = sampleTask(id = "overdue-task", scheduledDate = LocalDate(2026, 11, 25))
        val tasks = listOf(dueToday, overdueTask)

        val bothCompleted = listOf(
            CompletionRecord("today-task", today, CompletionStatus.COMPLETED, today, 100L),
            CompletionRecord("overdue-task", LocalDate(2026, 11, 25), CompletionStatus.COMPLETED, today, 200L),
        )
        val completedPlan = TodayPlanner.buildPlan(today, tasks, bothCompleted)
        assertEquals(2, completedPlan.completedCount)
        assertEquals(2, completedPlan.totalCount)
        assertTrue(completedPlan.todayActive.isEmpty())
        assertTrue(completedPlan.overdue.isEmpty())

        // Undo overdue task -> returns to Overdue
        val afterUndoOverdue = TodayPlanner.buildPlan(today, tasks, bothCompleted.take(1))
        assertEquals(1, afterUndoOverdue.completedCount)
        assertEquals(2, afterUndoOverdue.totalCount)
        assertEquals(listOf("overdue-task"), afterUndoOverdue.overdue.map { it.task.id })
        assertTrue(afterUndoOverdue.todayActive.isEmpty())

        // Undo today task -> returns to Today
        val afterUndoAll = TodayPlanner.buildPlan(today, tasks, emptyList())
        assertEquals(0, afterUndoAll.completedCount)
        assertEquals(2, afterUndoAll.totalCount)
        assertEquals(listOf("overdue-task"), afterUndoAll.overdue.map { it.task.id })
        assertEquals(listOf("today-task"), afterUndoAll.todayActive.map { it.task.id })
    }

    @Test
    fun ac002_4_and_ac002_5_hiddenOverdueAndEmptyState() {
        val today = LocalDate(2026, 11, 28)
        val futureTask = sampleTask(id = "future", scheduledDate = LocalDate(2026, 11, 30))

        val plan = TodayPlanner.buildPlan(today, listOf(futureTask), emptyList())
        assertFalse(plan.hasOverdue)
        assertTrue(plan.overdue.isEmpty())
        assertTrue(plan.todayActive.isEmpty())
        assertTrue(plan.isAllClear)
    }

    @Test
    fun todayActiveSortsTimedRemindersFirstThenCreationOrder() {
        val today = LocalDate(2026, 11, 28)
        val untimedEarly = sampleTask(id = "u1", scheduledDate = today, reminderTime = null, createdAtEpochMillis = 10L)
        val untimedLate = sampleTask(id = "u2", scheduledDate = today, reminderTime = null, createdAtEpochMillis = 20L)
        val evening = sampleTask(id = "r2", scheduledDate = today, reminderTime = LocalTime(18, 0), createdAtEpochMillis = 5L)
        val morning = sampleTask(id = "r1", scheduledDate = today, reminderTime = LocalTime(8, 30), createdAtEpochMillis = 30L)

        val plan = TodayPlanner.buildPlan(
            today = today,
            tasks = listOf(untimedLate, evening, untimedEarly, morning),
            records = emptyList(),
        )

        assertEquals(listOf("r1", "r2", "u1", "u2"), plan.todayActive.map { it.task.id })
    }

    @Test
    fun ac004_2_dailyChoreCompletedTodayIsUncompletedTomorrow() {
        val clock = FakeAppClock(currentDate = LocalDate(2026, 11, 28))
        val daily = sampleTask(
            id = "daily-1",
            title = "Stretch",
            scheduledDate = LocalDate(2026, 11, 28),
            recurrence = RecurrenceRule.Daily,
        )
        val records = listOf(
            CompletionRecord(
                taskId = daily.id,
                occurrenceDate = LocalDate(2026, 11, 28),
                status = CompletionStatus.COMPLETED,
                recordedOnDate = LocalDate(2026, 11, 28),
                recordedAtEpochMillis = 500L,
            ),
        )

        val day1Plan = TodayPlanner.buildPlan(clock.today(), listOf(daily), records)
        assertTrue(day1Plan.todayActive.isEmpty())
        assertEquals(1, day1Plan.completedToday.size)

        clock.advanceDays(1) // 2026-11-29
        val day2Plan = TodayPlanner.buildPlan(clock.today(), listOf(daily), records)
        assertEquals(1, day2Plan.todayActive.size)
        assertEquals(LocalDate(2026, 11, 29), day2Plan.todayActive.single().occurrenceDate)
        assertFalse(day2Plan.todayActive.single().missedYesterday)
        assertTrue(day2Plan.completedToday.isEmpty())
        assertTrue(day2Plan.overdue.isEmpty())
    }

    @Test
    fun ac004_3_weeklyChoreCompletedOnTuesdayLeavesFridayUncompleted() {
        // Tue 2026-11-24, Fri 2026-11-27
        val weekly = sampleTask(
            id = "weekly-1",
            title = "Water garden",
            scheduledDate = LocalDate(2026, 11, 23),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)),
        )
        val records = listOf(
            CompletionRecord(
                taskId = weekly.id,
                occurrenceDate = LocalDate(2026, 11, 24),
                status = CompletionStatus.COMPLETED,
                recordedOnDate = LocalDate(2026, 11, 24),
                recordedAtEpochMillis = 100L,
            ),
        )

        // On Thursday 2026-11-26, Tuesday was completed so nothing is overdue
        val thursdayPlan = TodayPlanner.buildPlan(LocalDate(2026, 11, 26), listOf(weekly), records)
        assertTrue(thursdayPlan.overdue.isEmpty())

        // On Friday 2026-11-27, Friday's occurrence is active and uncompleted
        val fridayPlan = TodayPlanner.buildPlan(LocalDate(2026, 11, 27), listOf(weekly), records)
        assertEquals(1, fridayPlan.todayActive.size)
        assertEquals(LocalDate(2026, 11, 27), fridayPlan.todayActive.single().occurrenceDate)
        assertEquals(OccurrenceStatus.ACTIVE, fridayPlan.todayActive.single().status)
    }

    @Test
    fun ac005_1_ac005_2_ac005_6_oneTimeOverdueRolloverAndMoves() {
        val today = LocalDate(2026, 11, 28)
        val threeDaysAgo = LocalDate(2026, 11, 25)
        val task = sampleTask(id = "bills", title = "Pay bills", scheduledDate = threeDaysAgo)

        // AC-005.1: Appears in Overdue with original due date
        val overduePlan = TodayPlanner.buildPlan(today, listOf(task), emptyList())
        assertEquals(1, overduePlan.overdue.size)
        assertEquals(threeDaysAgo, overduePlan.overdue.single().occurrenceDate)
        assertTrue(overduePlan.overdue.single().isOverdue)

        // AC-005.2: Move to Today -> leaves Overdue, appears in Today
        val movedToToday = task.copy(scheduledDate = today)
        val todayPlan = TodayPlanner.buildPlan(today, listOf(movedToToday), emptyList())
        assertTrue(todayPlan.overdue.isEmpty())
        assertEquals(listOf("bills"), todayPlan.todayActive.map { it.task.id })

        // AC-005.6: Move to Tomorrow -> leaves Overdue & Today, appears on tomorrow in Week View
        val tomorrow = today.plus(1, DateTimeUnit.DAY)
        val movedToTomorrow = task.copy(scheduledDate = tomorrow)
        val afterMoveTomorrow = TodayPlanner.buildPlan(today, listOf(movedToTomorrow), emptyList())
        assertTrue(afterMoveTomorrow.overdue.isEmpty())
        assertTrue(afterMoveTomorrow.todayActive.isEmpty())

        val weekPlan = WeekPlanner.buildWeek(today, today, listOf(movedToTomorrow), emptyList())
        val tomorrowSchedule = weekPlan.days.first { it.date == tomorrow }
        assertEquals(listOf("bills"), tomorrowSchedule.occurrences.map { it.task.id })
    }

    @Test
    fun ac005_3_and_ac005_4_weeklyOverdueCapsAtOneAndSkipClearsIt() {
        // Missed Tue 2026-11-10, Tue 2026-11-17, and Tue 2026-11-24; viewing on Thu 2026-11-26
        val thursday = LocalDate(2026, 11, 26)
        val weeklyTrash = sampleTask(
            id = "trash",
            title = "Take out trash",
            scheduledDate = LocalDate(2026, 11, 9),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY)),
        )

        // AC-005.3: At most 1 overdue occurrence (most recent Tuesday: 2026-11-24)
        val thursdayPlan = TodayPlanner.buildPlan(thursday, listOf(weeklyTrash), emptyList())
        assertEquals(1, thursdayPlan.overdue.size)
        assertEquals(LocalDate(2026, 11, 24), thursdayPlan.overdue.single().occurrenceDate)

        // When next scheduled Tuesday arrives (2026-12-01), only today's occurrence is in Today (none in Overdue)
        val nextTuesdayPlan = TodayPlanner.buildPlan(LocalDate(2026, 12, 1), listOf(weeklyTrash), emptyList())
        assertTrue(nextTuesdayPlan.overdue.isEmpty())
        assertEquals(1, nextTuesdayPlan.todayActive.size)
        assertEquals(LocalDate(2026, 12, 1), nextTuesdayPlan.todayActive.single().occurrenceDate)

        // AC-005.4: Skipping most recent overdue Tuesday removes it without resurrecting older Tuesdays
        val skipped = listOf(
            CompletionRecord(
                taskId = weeklyTrash.id,
                occurrenceDate = LocalDate(2026, 11, 24),
                status = CompletionStatus.SKIPPED,
                recordedOnDate = thursday,
                recordedAtEpochMillis = 300L,
            ),
        )
        val afterSkipPlan = TodayPlanner.buildPlan(thursday, listOf(weeklyTrash), skipped)
        assertTrue(afterSkipPlan.overdue.isEmpty())
        assertTrue(afterSkipPlan.completedToday.isEmpty())

        // Future occurrence on next Tuesday is still unaffected
        val futureTuesdayPlan = TodayPlanner.buildPlan(LocalDate(2026, 12, 1), listOf(weeklyTrash), skipped)
        assertEquals(1, futureTuesdayPlan.todayActive.size)
    }

    @Test
    fun ac005_5_dailyChoreShowsMissedYesterdayChipWithoutOverduePileup() {
        val today = LocalDate(2026, 11, 28)
        val yesterday = LocalDate(2026, 11, 27)
        val existingDaily = sampleTask(
            id = "daily-existing",
            title = "Journal",
            scheduledDate = LocalDate(2026, 11, 20),
            recurrence = RecurrenceRule.Daily,
        )
        val newTodayDaily = sampleTask(
            id = "daily-new",
            title = "Meditate",
            scheduledDate = today,
            recurrence = RecurrenceRule.Daily,
        )

        val missedPlan = TodayPlanner.buildPlan(today, listOf(existingDaily, newTodayDaily), emptyList())
        assertTrue(missedPlan.overdue.isEmpty())
        val existingOccurrence = missedPlan.todayActive.first { it.task.id == "daily-existing" }
        val newOccurrence = missedPlan.todayActive.first { it.task.id == "daily-new" }
        assertTrue(existingOccurrence.missedYesterday)
        assertFalse(newOccurrence.missedYesterday)

        // Skipping yesterday clears the "Missed yesterday" chip
        val skippedYesterday = listOf(
            CompletionRecord(
                taskId = "daily-existing",
                occurrenceDate = yesterday,
                status = CompletionStatus.SKIPPED,
                recordedOnDate = yesterday,
                recordedAtEpochMillis = 100L,
            ),
        )
        val afterSkipYesterday = TodayPlanner.buildPlan(today, listOf(existingDaily), skippedYesterday)
        assertFalse(afterSkipYesterday.todayActive.single().missedYesterday)
    }
}
