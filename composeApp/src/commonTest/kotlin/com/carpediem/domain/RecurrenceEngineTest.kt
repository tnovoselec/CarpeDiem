package com.carpediem.domain

import com.carpediem.domain.engine.RecurrenceEngine
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.testutil.sampleTask
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurrenceEngineTest {

    @Test
    fun oneTimeTaskOccursOnlyOnScheduledDate() {
        val task = sampleTask(
            scheduledDate = LocalDate(2026, 11, 28),
            recurrence = RecurrenceRule.None,
        )

        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 27)))
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 28)))
        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 29)))
    }

    @Test
    fun ac004_1_dailyChoreNeverProjectsBeforeStartDate() {
        val task = sampleTask(
            scheduledDate = LocalDate(2026, 11, 28),
            recurrence = RecurrenceRule.Daily,
        )

        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 27)))
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 28)))
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 29)))
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 12, 15)))
    }

    @Test
    fun ac003_1_weeklyChoreProjectsOnlyOnConfiguredWeekdaysFromStartDate() {
        // 2026-11-23 is Monday, 2026-11-26 is Thursday
        val task = sampleTask(
            scheduledDate = LocalDate(2026, 11, 23),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        )

        // Prior week Thursday before startDate
        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 19)))
        // Start week
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 23))) // Mon
        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 24))) // Tue
        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 25))) // Wed
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 26))) // Thu
        assertFalse(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 27))) // Fri
        // Next week
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 11, 30))) // Mon
        assertTrue(RecurrenceEngine.occursOn(task, LocalDate(2026, 12, 3))) // Thu
    }

    @Test
    fun mostRecentOccurrenceBeforeHandlesAllRecurrenceTypes() {
        val oneTime = sampleTask(
            scheduledDate = LocalDate(2026, 11, 25),
            recurrence = RecurrenceRule.None,
        )
        assertNull(RecurrenceEngine.mostRecentOccurrenceBefore(oneTime, LocalDate(2026, 11, 25)))
        assertEquals(
            LocalDate(2026, 11, 25),
            RecurrenceEngine.mostRecentOccurrenceBefore(oneTime, LocalDate(2026, 11, 28)),
        )

        val daily = sampleTask(
            scheduledDate = LocalDate(2026, 11, 27),
            recurrence = RecurrenceRule.Daily,
        )
        assertNull(RecurrenceEngine.mostRecentOccurrenceBefore(daily, LocalDate(2026, 11, 27)))
        assertEquals(
            LocalDate(2026, 11, 27),
            RecurrenceEngine.mostRecentOccurrenceBefore(daily, LocalDate(2026, 11, 28)),
        )

        // Weekly Tuesday starting Mon 2026-11-16
        val weekly = sampleTask(
            scheduledDate = LocalDate(2026, 11, 16),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY)),
        )
        // Before Thu 2026-11-26 -> Tue 2026-11-24
        assertEquals(
            LocalDate(2026, 11, 24),
            RecurrenceEngine.mostRecentOccurrenceBefore(weekly, LocalDate(2026, 11, 26)),
        )
        // Exactly 7 days before Tue 2026-11-24 -> Tue 2026-11-17
        assertEquals(
            LocalDate(2026, 11, 17),
            RecurrenceEngine.mostRecentOccurrenceBefore(weekly, LocalDate(2026, 11, 24)),
        )
        // Clamped by startDate: Weekly Tue starting Wed 2026-11-25 has no occurrence before Thu 2026-11-26
        val lateStartWeekly = weekly.copy(scheduledDate = LocalDate(2026, 11, 25))
        assertNull(RecurrenceEngine.mostRecentOccurrenceBefore(lateStartWeekly, LocalDate(2026, 11, 26)))
    }

    @Test
    fun nextOccurrenceOnOrAfterHandlesAllRecurrenceTypes() {
        val oneTime = sampleTask(
            scheduledDate = LocalDate(2026, 11, 28),
            recurrence = RecurrenceRule.None,
        )
        assertEquals(
            LocalDate(2026, 11, 28),
            RecurrenceEngine.nextOccurrenceOnOrAfter(oneTime, LocalDate(2026, 11, 26)),
        )
        assertEquals(
            LocalDate(2026, 11, 28),
            RecurrenceEngine.nextOccurrenceOnOrAfter(oneTime, LocalDate(2026, 11, 28)),
        )
        assertNull(RecurrenceEngine.nextOccurrenceOnOrAfter(oneTime, LocalDate(2026, 11, 29)))

        val daily = sampleTask(
            scheduledDate = LocalDate(2026, 11, 28),
            recurrence = RecurrenceRule.Daily,
        )
        assertEquals(
            LocalDate(2026, 11, 28),
            RecurrenceEngine.nextOccurrenceOnOrAfter(daily, LocalDate(2026, 11, 20)),
        )
        assertEquals(
            LocalDate(2026, 11, 30),
            RecurrenceEngine.nextOccurrenceOnOrAfter(daily, LocalDate(2026, 11, 30)),
        )

        // Weekly(Tue, Fri) starting Wed 2026-11-25
        val weekly = sampleTask(
            scheduledDate = LocalDate(2026, 11, 25),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)),
        )
        // Starting from Mon 2026-11-23, clamped to Wed 2026-11-25 -> Fri 2026-11-27
        assertEquals(
            LocalDate(2026, 11, 27),
            RecurrenceEngine.nextOccurrenceOnOrAfter(weekly, LocalDate(2026, 11, 23)),
        )
        // From Sat 2026-11-28 -> wraps to Tue 2026-12-01
        assertEquals(
            LocalDate(2026, 12, 1),
            RecurrenceEngine.nextOccurrenceOnOrAfter(weekly, LocalDate(2026, 11, 28)),
        )
    }
}
