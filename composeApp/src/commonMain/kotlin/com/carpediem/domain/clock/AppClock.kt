package com.carpediem.domain.clock

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

interface AppClock {
    fun today(): LocalDate
    fun nowTime(): LocalTime
    fun nowDateTime(): LocalDateTime
    fun nowEpochMillis(): Long
}

@OptIn(ExperimentalTime::class)
class SystemAppClock(
    private val timeZoneProvider: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : AppClock {
    override fun today(): LocalDate = nowDateTime().date

    override fun nowTime(): LocalTime = nowDateTime().time

    override fun nowDateTime(): LocalDateTime =
        Clock.System.now().toLocalDateTime(timeZoneProvider())

    override fun nowEpochMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
