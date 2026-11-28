package com.carpediem.ui.components

import com.carpediem.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.Month
import kotlinx.datetime.isoDayNumber

val IsoWeekdaysOrdered: List<DayOfWeek> = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
)

fun formatFullDate(date: LocalDate): String =
    "${formatFullWeekday(date.dayOfWeek)}, ${formatShortMonth(date.month)} ${date.day}"

fun formatShortDueDate(date: LocalDate): String =
    "${formatShortWeekday(date.dayOfWeek)}, ${formatShortMonth(date.month)} ${date.day}"

fun formatWeekRange(weekStart: LocalDate, weekEnd: LocalDate): String {
    val startStr = "${formatShortMonth(weekStart.month)} ${weekStart.day}"
    val endStr = if (weekStart.month == weekEnd.month) {
        "${weekEnd.day}"
    } else {
        "${formatShortMonth(weekEnd.month)} ${weekEnd.day}"
    }
    return "$startStr – $endStr, ${weekEnd.year}"
}

fun formatTime(time: LocalTime): String {
    val h = time.hour.toString().padStart(2, '0')
    val m = time.minute.toString().padStart(2, '0')
    return "$h:$m"
}

fun formatRecurrenceSummary(rule: RecurrenceRule): String? = when (rule) {
    RecurrenceRule.None -> null
    RecurrenceRule.Daily -> "Daily"
    is RecurrenceRule.Weekly -> {
        val sorted = rule.daysOfWeek.sortedBy { it.isoDayNumber }
        if (sorted.size == 7) {
            "Every day"
        } else {
            sorted.joinToString(", ") { formatShortWeekday(it) }
        }
    }
}

fun formatFullWeekday(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Monday"
    DayOfWeek.TUESDAY -> "Tuesday"
    DayOfWeek.WEDNESDAY -> "Wednesday"
    DayOfWeek.THURSDAY -> "Thursday"
    DayOfWeek.FRIDAY -> "Friday"
    DayOfWeek.SATURDAY -> "Saturday"
    DayOfWeek.SUNDAY -> "Sunday"
}

fun formatShortWeekday(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Mon"
    DayOfWeek.TUESDAY -> "Tue"
    DayOfWeek.WEDNESDAY -> "Wed"
    DayOfWeek.THURSDAY -> "Thu"
    DayOfWeek.FRIDAY -> "Fri"
    DayOfWeek.SATURDAY -> "Sat"
    DayOfWeek.SUNDAY -> "Sun"
}

fun formatSingleLetterWeekday(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "M"
    DayOfWeek.TUESDAY -> "T"
    DayOfWeek.WEDNESDAY -> "W"
    DayOfWeek.THURSDAY -> "T"
    DayOfWeek.FRIDAY -> "F"
    DayOfWeek.SATURDAY -> "S"
    DayOfWeek.SUNDAY -> "S"
}

fun formatShortMonth(month: Month): String = when (month) {
    Month.JANUARY -> "Jan"
    Month.FEBRUARY -> "Feb"
    Month.MARCH -> "Mar"
    Month.APRIL -> "Apr"
    Month.MAY -> "May"
    Month.JUNE -> "Jun"
    Month.JULY -> "Jul"
    Month.AUGUST -> "Aug"
    Month.SEPTEMBER -> "Sep"
    Month.OCTOBER -> "Oct"
    Month.NOVEMBER -> "Nov"
    Month.DECEMBER -> "Dec"
}
