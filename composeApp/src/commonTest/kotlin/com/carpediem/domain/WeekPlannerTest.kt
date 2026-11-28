package com.carpediem.domain

import com.carpediem.domain.engine.WeekPlanner
import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.OccurrenceStatus
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.testutil.sampleTask
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeekPlannerTest {

    @Test
    fun startOfWeekAlwaysReturnsIsoMonday() {
        val monday = LocalDate(2026, 11, 23)
        val wednesday = LocalDate(2026, 11, 25)
        val saturday = LocalDate(2026, 11, 28)
        val sunday = LocalDate(2026, 11, 29)

        assertEquals(monday, WeekPlanner.startOfWeek(monday))
        assertEquals(monday, WeekPlanner.startOfWeek(wednesday))
        assertEquals(monday, WeekPlanner.startOfWeek(saturday))
        assertEquals(monday, WeekPlanner.startOfWeek(sunday))
    }

    @Test
    fun ac003_1_weeklyChoreAppearsOnMatchingWeekdaysInCurrentAndFutureWeeks() {
        val today = LocalDate(2026, 11, 28) // Saturday
        val weeklyChore = sampleTask(
            id = "chore-mon-thu",
            title = "Water plants",
            scheduledDate = LocalDate(2026, 11, 23), // Mon
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        )

        val thisWeek = WeekPlanner.buildWeek(today, today, listOf(weeklyChore), emptyList())
        assertEquals(LocalDate(2026, 11, 23), thisWeek.weekStart)
        assertEquals(LocalDate(2026, 11, 29), thisWeek.weekEnd)
        assertEquals(7, thisWeek.days.size)
        assertEquals(DayOfWeek.MONDAY, thisWeek.days.first().date.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, thisWeek.days.last().date.dayOfWeek)

        val scheduledDaysThisWeek = thisWeek.days.filter { it.occurrences.isNotEmpty() }.map { it.date.dayOfWeek }
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), scheduledDaysThisWeek)

        val nextWeekStart = WeekPlanner.nextWeekStart(today)
        val nextWeek = WeekPlanner.buildWeek(nextWeekStart, today, listOf(weeklyChore), emptyList())
        val scheduledDaysNextWeek = nextWeek.days.filter { it.occurrences.isNotEmpty() }.map { it.date.dayOfWeek }
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), scheduledDaysNextWeek)
    }

    @Test
    fun ac003_2_and_ac003_3_weekNavigationAndJumpToCurrentWeek() {
        val today = LocalDate(2026, 11, 28) // Sat in week of Mon 2026-11-23
        val nextWeekStart = WeekPlanner.nextWeekStart(today) // Mon 2026-11-30
        val nextWednesday = LocalDate(2026, 12, 2)
        val taskOnNextWed = sampleTask(
            id = "dentist",
            title = "Dentist appointment",
            scheduledDate = nextWednesday,
        )

        val nextWeekPlan = WeekPlanner.buildWeek(nextWeekStart, today, listOf(taskOnNextWed), emptyList())
        assertFalse(nextWeekPlan.isCurrentWeek)
        assertTrue(nextWeekPlan.days.none { it.isToday })

        val wedSchedule = nextWeekPlan.days.first { it.date == nextWednesday }
        assertEquals(1, wedSchedule.totalCount)
        assertEquals(1, wedSchedule.activeCount)
        assertEquals(listOf("dentist"), wedSchedule.occurrences.map { it.task.id })

        // Jumping back to current week highlights today
        val currentWeekPlan = WeekPlanner.buildWeek(today, today, listOf(taskOnNextWed), emptyList())
        assertTrue(currentWeekPlan.isCurrentWeek)
        assertEquals(today, currentWeekPlan.days.single { it.isToday }.date)

        // Previous week helper
        assertEquals(LocalDate(2026, 11, 16), WeekPlanner.previousWeekStart(today))
    }

    @Test
    fun ac003_4_reschedulingOneTimeTaskMovesItBetweenDays() {
        val today = LocalDate(2026, 11, 23) // Mon
        val tuesday = LocalDate(2026, 11, 24)
        val friday = LocalDate(2026, 11, 27)

        val onTuesday = sampleTask(id = "report", title = "File expenses", scheduledDate = tuesday)
        val beforePlan = WeekPlanner.buildWeek(today, today, listOf(onTuesday), emptyList())
        assertEquals(1, beforePlan.days.first { it.date == tuesday }.totalCount)
        assertEquals(0, beforePlan.days.first { it.date == friday }.totalCount)

        val onFriday = onTuesday.copy(scheduledDate = friday)
        val afterPlan = WeekPlanner.buildWeek(today, today, listOf(onFriday), emptyList())
        assertEquals(0, afterPlan.days.first { it.date == tuesday }.totalCount)
        assertEquals(1, afterPlan.days.first { it.date == friday }.totalCount)
    }

    @Test
    fun skippedOccurrencesAreHiddenWhileCompletedOccurrencesShowStatusAndCounts() {
        val monday = LocalDate(2026, 11, 23)
        val tuesday = LocalDate(2026, 11, 24)
        val wednesday = LocalDate(2026, 11, 25)

        val daily = sampleTask(
            id = "daily",
            title = "Walk dog",
            scheduledDate = monday,
            recurrence = RecurrenceRule.Daily,
        )
        val records = listOf(
            CompletionRecord("daily", monday, CompletionStatus.COMPLETED, monday, 100L),
            CompletionRecord("daily", tuesday, CompletionStatus.SKIPPED, tuesday, 200L),
        )

        val week = WeekPlanner.buildWeek(wednesday, wednesday, listOf(daily), records)
        val monSchedule = week.days.first { it.date == monday }
        val tueSchedule = week.days.first { it.date == tuesday }
        val wedSchedule = week.days.first { it.date == wednesday }

        assertEquals(1, monSchedule.totalCount)
        assertEquals(0, monSchedule.activeCount)
        assertEquals(1, monSchedule.completedCount)
        assertEquals(OccurrenceStatus.COMPLETED, monSchedule.occurrences.single().status)

        assertEquals(0, tueSchedule.totalCount)
        assertTrue(tueSchedule.occurrences.isEmpty())

        assertEquals(1, wedSchedule.totalCount)
        assertEquals(1, wedSchedule.activeCount)
        assertEquals(OccurrenceStatus.ACTIVE, wedSchedule.occurrences.single().status)
    }
}
