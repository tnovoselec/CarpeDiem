package com.carpediem.domain

import com.carpediem.domain.engine.VoiceTaskParser
import com.carpediem.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VoiceTaskParserTest {

    // Wednesday 2026-12-02
    private val today = LocalDate(2026, 12, 2)

    @Test
    fun ac008_1_parsesWeeklyChoreWithEveningReminderTime() {
        val parsed = VoiceTaskParser.parse("Take out trash every Tuesday at 6pm", today)

        assertEquals("Take out trash", parsed.title)
        assertNull(parsed.scheduledDate)
        assertEquals(RecurrenceRule.Weekly(setOf(DayOfWeek.TUESDAY)), parsed.recurrence)
        assertEquals(LocalTime(18, 0), parsed.reminderTime)
    }

    @Test
    fun ac008_2_parsesTomorrowAndAmTime() {
        val parsed = VoiceTaskParser.parse("Call dentist tomorrow at 9:30 am", today)

        assertEquals("Call dentist", parsed.title)
        assertEquals(LocalDate(2026, 12, 3), parsed.scheduledDate)
        assertNull(parsed.recurrence)
        assertEquals(LocalTime(9, 30), parsed.reminderTime)
    }

    @Test
    fun ac008_3_parsesMultipleWeekdaysAndDailyPhrases() {
        val multiDay = VoiceTaskParser.parse("water plants every Monday and Thursday", today)
        assertEquals("Water plants", multiDay.title)
        assertEquals(
            RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
            multiDay.recurrence,
        )
        assertNull(multiDay.reminderTime)

        val threeDays = VoiceTaskParser.parse("Gym session every Mon, Wed, and Fri at 7:15 a.m.", today)
        assertEquals("Gym session", threeDays.title)
        assertEquals(
            RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
            threeDays.recurrence,
        )
        assertEquals(LocalTime(7, 15), threeDays.reminderTime)

        val daily = VoiceTaskParser.parse("Take vitamins daily at 8am", today)
        assertEquals("Take vitamins", daily.title)
        assertEquals(RecurrenceRule.Daily, daily.recurrence)
        assertEquals(LocalTime(8, 0), daily.reminderTime)

        val everyDay = VoiceTaskParser.parse("Stretch every day at 20:45", today)
        assertEquals("Stretch", everyDay.title)
        assertEquals(RecurrenceRule.Daily, everyDay.recurrence)
        assertEquals(LocalTime(20, 45), everyDay.reminderTime)
    }

    @Test
    fun ac008_4_plainPhrasePreservesDefaultsWithoutFalsePositives() {
        val plain = VoiceTaskParser.parse("buy milk and eggs", today)
        assertEquals("Buy milk and eggs", plain.title)
        assertNull(plain.scheduledDate)
        assertNull(plain.recurrence)
        assertNull(plain.reminderTime)

        // Ensure "sun" or "sat" in normal words does not falsely trigger Sunday/Saturday
        val sunPhrase = VoiceTaskParser.parse("Put plant in the sun", today)
        assertEquals("Put plant in the sun", sunPhrase.title)
        assertNull(sunPhrase.scheduledDate)
        assertNull(sunPhrase.recurrence)
    }

    @Test
    fun parsesWeekdaysWeekendsNamedWeekdaysAndSpecialTimes() {
        // On Wednesday 2026-12-02 -> Friday is 2026-12-04; next Wednesday is 2026-12-09
        val onFriday = VoiceTaskParser.parse("Submit report on Friday at noon", today)
        assertEquals("Submit report", onFriday.title)
        assertEquals(LocalDate(2026, 12, 4), onFriday.scheduledDate)
        assertNull(onFriday.recurrence)
        assertEquals(LocalTime(12, 0), onFriday.reminderTime)

        val nextWed = VoiceTaskParser.parse("Review budget next Wednesday at midnight", today)
        assertEquals("Review budget", nextWed.title)
        assertEquals(LocalDate(2026, 12, 9), nextWed.scheduledDate)
        assertEquals(LocalTime(0, 0), nextWed.reminderTime)

        val weekdays = VoiceTaskParser.parse("Standup prep on weekdays at 9:00", today)
        assertEquals("Standup prep", weekdays.title)
        assertEquals(
            RecurrenceRule.Weekly(
                setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY,
                ),
            ),
            weekdays.recurrence,
        )
        assertEquals(LocalTime(9, 0), weekdays.reminderTime)

        val weekends = VoiceTaskParser.parse("Wash car every weekend", today)
        assertEquals("Wash car", weekends.title)
        assertEquals(
            RecurrenceRule.Weekly(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
            weekends.recurrence,
        )
    }

    @Test
    fun fallsBackToRawTranscriptIfExtractionLeavesEmptyTitle() {
        val onlyTimeAndDate = VoiceTaskParser.parse("tomorrow at 6pm", today)
        assertEquals("Tomorrow at 6pm", onlyTimeAndDate.title)
        assertEquals(LocalDate(2026, 12, 3), onlyTimeAndDate.scheduledDate)
        assertEquals(LocalTime(18, 0), onlyTimeAndDate.reminderTime)
    }
}
