package com.carpediem.data

import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.CompletionStatus
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.testutil.InMemoryPlatformStorage
import com.carpediem.testutil.sampleTask
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TaskRepositoryTest {

    @Test
    fun ac001_1_savingTaskPersistsAndUpdatesStateFlow() {
        val storage = InMemoryPlatformStorage()
        val repository = LocalTaskRepository(storage)
        val task = sampleTask(id = "t1", title = "Buy coffee", scheduledDate = LocalDate(2026, 11, 28))

        repository.saveTask(task)

        assertEquals(listOf(task), repository.tasks.value)
        assertEquals(task, repository.getTask("t1"))
        assertNotNull(storage.storedValue)
        assertTrue(storage.storedValue!!.contains("Buy coffee"))
    }

    @Test
    fun ac001_4_editingExistingTaskUpdatesInPlaceWithoutDuplicating() {
        val storage = InMemoryPlatformStorage()
        val repository = LocalTaskRepository(storage)
        val original = sampleTask(
            id = "t1",
            title = "Pay electric bill",
            notes = "Online portal",
            scheduledDate = LocalDate(2026, 11, 28),
            reminderTime = LocalTime(9, 0),
        )
        repository.saveTask(original)

        val edited = original.copy(
            title = "Pay utility bills",
            notes = "Electric and water",
            scheduledDate = LocalDate(2026, 11, 29),
            reminderTime = LocalTime(18, 30),
        )
        repository.saveTask(edited)

        assertEquals(1, repository.tasks.value.size)
        assertEquals(edited, repository.getTask("t1"))
    }

    @Test
    fun ac001_5_deletingTaskRemovesTaskAndAssociatedCompletionRecords() {
        val storage = InMemoryPlatformStorage()
        val repository = LocalTaskRepository(storage)
        val taskA = sampleTask(id = "a", title = "Trash", recurrence = RecurrenceRule.Daily)
        val taskB = sampleTask(id = "b", title = "Dishes", recurrence = RecurrenceRule.Daily)
        repository.saveTask(taskA)
        repository.saveTask(taskB)

        val recA = CompletionRecord("a", LocalDate(2026, 11, 28), CompletionStatus.COMPLETED, LocalDate(2026, 11, 28), 10L)
        val recB = CompletionRecord("b", LocalDate(2026, 11, 28), CompletionStatus.COMPLETED, LocalDate(2026, 11, 28), 20L)
        repository.recordCompletion(recA)
        repository.recordCompletion(recB)

        repository.deleteTask("a")

        assertNull(repository.getTask("a"))
        assertEquals(listOf(taskB), repository.tasks.value)
        assertEquals(listOf(recB), repository.completionRecords.value)
    }

    @Test
    fun ac007_1_allTasksRecurrenceRulesAndCompletionStatesSurviveRestart() {
        val sharedStorage = InMemoryPlatformStorage()
        val firstSession = LocalTaskRepository(sharedStorage)

        val oneTime = sampleTask(
            id = "one",
            title = "Call plumber",
            scheduledDate = LocalDate(2026, 11, 28),
            reminderTime = LocalTime(10, 15),
        )
        val weekly = sampleTask(
            id = "weekly",
            title = "Take out recycling",
            scheduledDate = LocalDate(2026, 11, 23),
            recurrence = RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        )
        firstSession.saveTask(oneTime)
        firstSession.saveTask(weekly)

        val completed = CompletionRecord("one", LocalDate(2026, 11, 28), CompletionStatus.COMPLETED, LocalDate(2026, 11, 28), 100L)
        val skipped = CompletionRecord("weekly", LocalDate(2026, 11, 26), CompletionStatus.SKIPPED, LocalDate(2026, 11, 28), 200L)
        firstSession.recordCompletion(completed)
        firstSession.recordCompletion(skipped)

        // Simulate app restart / browser reload with fresh repository backed by same PlatformStorage
        val reloadedSession = LocalTaskRepository(sharedStorage)
        assertEquals(listOf(oneTime, weekly), reloadedSession.tasks.value)
        assertEquals(listOf(completed, skipped), reloadedSession.completionRecords.value)

        // Clearing completion (Undo) also persists across reloads
        reloadedSession.clearCompletion("one", LocalDate(2026, 11, 28))
        val thirdSession = LocalTaskRepository(sharedStorage)
        assertEquals(listOf(skipped), thirdSession.completionRecords.value)
    }

    @Test
    fun ac007_2_corruptedOrBlankStorageRecoversGracefullyOffline() {
        val corruptedStorage = InMemoryPlatformStorage(storedValue = "{ not valid json")
        val repository = LocalTaskRepository(corruptedStorage)

        assertTrue(repository.tasks.value.isEmpty())
        assertTrue(repository.completionRecords.value.isEmpty())

        val task = sampleTask(id = "recovered", title = "Fresh start")
        repository.saveTask(task)
        assertEquals(listOf(task), LocalTaskRepository(corruptedStorage).tasks.value)
    }

    @Test
    fun recordingCompletionForSameKeyUpsertsStatusWithoutDuplicate() {
        val storage = InMemoryPlatformStorage()
        val repository = LocalTaskRepository(storage)
        val date = LocalDate(2026, 11, 28)

        repository.recordCompletion(CompletionRecord("t1", date, CompletionStatus.SKIPPED, date, 10L))
        repository.recordCompletion(CompletionRecord("t1", date, CompletionStatus.COMPLETED, date, 20L))

        assertEquals(1, repository.completionRecords.value.size)
        assertEquals(CompletionStatus.COMPLETED, repository.completionRecords.value.single().status)
    }
}
