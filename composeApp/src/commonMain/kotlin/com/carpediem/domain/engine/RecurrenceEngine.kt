package com.carpediem.domain.engine

import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

object RecurrenceEngine {

    fun occursOn(task: Task, date: LocalDate): Boolean {
        if (date < task.scheduledDate) return false
        return when (val rule = task.recurrence) {
            RecurrenceRule.None -> date == task.scheduledDate
            RecurrenceRule.Daily -> true
            is RecurrenceRule.Weekly -> date.dayOfWeek in rule.daysOfWeek
        }
    }

    fun mostRecentOccurrenceBefore(task: Task, beforeDate: LocalDate): LocalDate? {
        if (beforeDate <= task.scheduledDate) return null
        return when (val rule = task.recurrence) {
            RecurrenceRule.None -> task.scheduledDate
            RecurrenceRule.Daily -> beforeDate.minus(1, DateTimeUnit.DAY)
            is RecurrenceRule.Weekly -> {
                if (rule.daysOfWeek.isEmpty()) return null
                for (offset in 1..7) {
                    val candidate = beforeDate.minus(offset, DateTimeUnit.DAY)
                    if (candidate < task.scheduledDate) return null
                    if (candidate.dayOfWeek in rule.daysOfWeek) return candidate
                }
                null
            }
        }
    }

    fun nextOccurrenceOnOrAfter(task: Task, fromDate: LocalDate): LocalDate? {
        val searchStart = if (fromDate > task.scheduledDate) fromDate else task.scheduledDate
        return when (val rule = task.recurrence) {
            RecurrenceRule.None -> if (task.scheduledDate >= fromDate) task.scheduledDate else null
            RecurrenceRule.Daily -> searchStart
            is RecurrenceRule.Weekly -> {
                if (rule.daysOfWeek.isEmpty()) return null
                for (offset in 0..6) {
                    val candidate = searchStart.plus(offset, DateTimeUnit.DAY)
                    if (candidate.dayOfWeek in rule.daysOfWeek) return candidate
                }
                null
            }
        }
    }
}
