package com.carpediem.domain.engine

import com.carpediem.domain.model.RecurrenceRule
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

data class ParsedVoiceTask(
    val title: String,
    val scheduledDate: LocalDate?,
    val recurrence: RecurrenceRule?,
    val reminderTime: LocalTime?,
    val rawTranscript: String,
)

object VoiceTaskParser {

    private const val ANY_DAY_TOKEN =
        "(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tues|tue|wed|thurs|thur|thu|fri|sat|sun)s?"

    private const val FULL_DAY_TOKEN =
        "(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)"

    private val TIME_REGEX = Regex(
        pattern = """\bat\s+(?:(noon)|(midnight)|(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)|(\d{1,2}):(\d{2}))(?!\w)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val EVERY_WEEKDAYS_LIST_REGEX = Regex(
        pattern = """\bevery\s+($ANY_DAY_TOKEN(?:\s*(?:,\s*(?:\band\b|&)?|&|\band\b)\s*$ANY_DAY_TOKEN)*)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val EVERY_WEEKDAY_REGEX = Regex(
        pattern = """\b(?:every\s+weekdays?|(?:on\s+)?weekdays)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val EVERY_WEEKEND_REGEX = Regex(
        pattern = """\b(?:every\s+weekends?|(?:on\s+)?weekends)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val DAILY_REGEX = Regex(
        pattern = """\b(?:every\s+day|everyday|daily)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val TOMORROW_REGEX = Regex(
        pattern = """\b(?:(?:for|on)\s+)?tomorrow\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val TODAY_REGEX = Regex(
        pattern = """\b(?:(?:for|on)\s+)?today\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val DATE_WEEKDAY_REGEX = Regex(
        pattern = """\b(?:(?:next|on)\s+($ANY_DAY_TOKEN)|($FULL_DAY_TOKEN))\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SINGLE_DAY_FINDER = Regex(
        pattern = """\b$ANY_DAY_TOKEN\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val WEEKDAYS_SET = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    )

    private val WEEKENDS_SET = setOf(
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY,
    )

    fun parse(
        transcript: String,
        today: LocalDate,
    ): ParsedVoiceTask {
        val normalizedRaw = transcript.trim().replace(Regex("\\s+"), " ")
        if (normalizedRaw.isEmpty()) {
            return ParsedVoiceTask(
                title = "",
                scheduledDate = null,
                recurrence = null,
                reminderTime = null,
                rawTranscript = transcript,
            )
        }

        var working = normalizedRaw
        var reminderTime: LocalTime? = null
        var recurrence: RecurrenceRule? = null
        var scheduledDate: LocalDate? = null

        // 1. Extract reminder time ("at 6pm", "at 9:30 am", "at 18:30", "at noon", "at midnight")
        val timeMatch = TIME_REGEX.find(working)
        if (timeMatch != null) {
            val parsedTime = parseMatchedTime(timeMatch)
            if (parsedTime != null) {
                reminderTime = parsedTime
                working = working.removeRange(timeMatch.range)
            }
        }

        // 2. Extract recurrence ("every Tuesday", "every Mon and Thu", "weekdays", "weekends", "daily")
        val everyDaysMatch = EVERY_WEEKDAYS_LIST_REGEX.find(working)
        if (everyDaysMatch != null) {
            val days = extractDays(everyDaysMatch.groupValues[1])
            if (days.isNotEmpty()) {
                recurrence = RecurrenceRule.Weekly(days)
                working = working.removeRange(everyDaysMatch.range)
            }
        }

        if (recurrence == null) {
            val weekdayMatch = EVERY_WEEKDAY_REGEX.find(working)
            if (weekdayMatch != null) {
                recurrence = RecurrenceRule.Weekly(WEEKDAYS_SET)
                working = working.removeRange(weekdayMatch.range)
            }
        }

        if (recurrence == null) {
            val weekendMatch = EVERY_WEEKEND_REGEX.find(working)
            if (weekendMatch != null) {
                recurrence = RecurrenceRule.Weekly(WEEKENDS_SET)
                working = working.removeRange(weekendMatch.range)
            }
        }

        if (recurrence == null) {
            val dailyMatch = DAILY_REGEX.find(working)
            if (dailyMatch != null) {
                recurrence = RecurrenceRule.Daily
                working = working.removeRange(dailyMatch.range)
            }
        }

        // 3. Extract explicit date ("tomorrow", "today", "on Friday", "next Monday", "Thursday")
        val tomorrowMatch = TOMORROW_REGEX.find(working)
        if (tomorrowMatch != null) {
            scheduledDate = today.plus(1, DateTimeUnit.DAY)
            working = working.removeRange(tomorrowMatch.range)
        } else {
            val todayMatch = TODAY_REGEX.find(working)
            if (todayMatch != null) {
                scheduledDate = today
                working = working.removeRange(todayMatch.range)
            } else if (recurrence == null) {
                val weekdayDateMatch = DATE_WEEKDAY_REGEX.find(working)
                if (weekdayDateMatch != null) {
                    val token = weekdayDateMatch.groupValues[1].ifBlank { weekdayDateMatch.groupValues[2] }
                    val targetDay = parseSingleDay(token)
                    if (targetDay != null) {
                        scheduledDate = nextWeekdayAfter(today, targetDay)
                        working = working.removeRange(weekdayDateMatch.range)
                    }
                }
            }
        }

        val cleanedTitle = cleanTitle(working).ifBlank {
            capitalizeFirst(normalizedRaw)
        }

        return ParsedVoiceTask(
            title = cleanedTitle,
            scheduledDate = scheduledDate,
            recurrence = recurrence,
            reminderTime = reminderTime,
            rawTranscript = transcript,
        )
    }

    private fun parseMatchedTime(match: MatchResult): LocalTime? {
        if (match.groupValues[1].isNotEmpty()) return LocalTime(12, 0) // noon
        if (match.groupValues[2].isNotEmpty()) return LocalTime(0, 0) // midnight

        val twelveHourStr = match.groupValues[3]
        if (twelveHourStr.isNotEmpty()) {
            val rawHour = twelveHourStr.toIntOrNull() ?: return null
            val minute = match.groupValues[4].ifEmpty { "0" }.toIntOrNull() ?: return null
            val meridiem = match.groupValues[5].replace(".", "").lowercase()
            if (rawHour !in 1..12 || minute !in 0..59) return null
            val hour24 = when {
                meridiem == "am" && rawHour == 12 -> 0
                meridiem == "am" -> rawHour
                meridiem == "pm" && rawHour == 12 -> 12
                meridiem == "pm" -> rawHour + 12
                else -> return null
            }
            return LocalTime(hour24, minute)
        }

        val twentyFourHourStr = match.groupValues[6]
        val twentyFourMinStr = match.groupValues[7]
        if (twentyFourHourStr.isNotEmpty() && twentyFourMinStr.isNotEmpty()) {
            val hour = twentyFourHourStr.toIntOrNull() ?: return null
            val minute = twentyFourMinStr.toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            return LocalTime(hour, minute)
        }

        return null
    }

    private fun extractDays(daysClause: String): Set<DayOfWeek> =
        SINGLE_DAY_FINDER.findAll(daysClause)
            .mapNotNull { parseSingleDay(it.value) }
            .toSet()

    private fun parseSingleDay(rawToken: String): DayOfWeek? {
        val normalized = rawToken.lowercase().trimEnd('s')
        return when {
            normalized == "mon" || normalized == "monday" -> DayOfWeek.MONDAY
            normalized == "tue" || normalized == "tuesday" -> DayOfWeek.TUESDAY
            normalized == "wed" || normalized == "wednesday" -> DayOfWeek.WEDNESDAY
            normalized == "thu" || normalized == "thur" || normalized == "thursday" -> DayOfWeek.THURSDAY
            normalized == "fri" || normalized == "friday" -> DayOfWeek.FRIDAY
            normalized == "sat" || normalized == "saturday" -> DayOfWeek.SATURDAY
            normalized == "sun" || normalized == "sunday" -> DayOfWeek.SUNDAY
            else -> null
        }
    }

    private fun nextWeekdayAfter(today: LocalDate, targetDay: DayOfWeek): LocalDate {
        for (offset in 1..7) {
            val candidate = today.plus(offset, DateTimeUnit.DAY)
            if (candidate.dayOfWeek == targetDay) return candidate
        }
        return today.plus(7, DateTimeUnit.DAY)
    }

    private fun cleanTitle(raw: String): String {
        var cleaned = raw
            .replace(Regex("""\s+"""), " ")
            .replace(Regex("""\s+([,.;:])"""), "$1")
            .trim()

        // Strip leading/trailing punctuation or dangling prepositions left behind after clause removal
        val trimEdgeRegex = Regex("""^(?:[,.;:\-–—]+|\b(?:on|at|for)\b)\s*|\s*(?:[,.;:\-–—]+|\b(?:on|at|for)\b)$""", RegexOption.IGNORE_CASE)
        var previous: String
        do {
            previous = cleaned
            cleaned = cleaned.replace(trimEdgeRegex, "").trim()
        } while (cleaned != previous && cleaned.isNotEmpty())

        return capitalizeFirst(cleaned)
    }

    private fun capitalizeFirst(text: String): String {
        if (text.isEmpty()) return text
        return text.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.uppercaseChar() else ch
        }
    }
}
