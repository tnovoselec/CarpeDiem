package com.carpediem

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlin.test.Test
import kotlin.test.assertEquals

class SmokeTest {
    @Test
    fun kmpTestHarnessWorks() = runTest {
        val date = LocalDate(2026, 11, 28)
        assertEquals(2026, date.year)
        assertEquals(11, date.month.number)
        assertEquals(28, date.day)
    }
}
