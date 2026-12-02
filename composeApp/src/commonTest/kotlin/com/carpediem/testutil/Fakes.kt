package com.carpediem.testutil

import com.carpediem.data.PlatformStorage
import com.carpediem.domain.clock.AppClock
import com.carpediem.domain.model.RecurrenceRule
import com.carpediem.domain.model.Task
import com.carpediem.reminders.ReminderPermissionStatus
import com.carpediem.reminders.ReminderScheduler
import com.carpediem.reminders.ScheduledReminder
import com.carpediem.voice.VoiceInputClient
import com.carpediem.voice.VoiceInputError
import com.carpediem.voice.VoiceInputState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

class FakeAppClock(
    var currentDate: LocalDate = LocalDate(2026, 11, 28),
    var currentTime: LocalTime = LocalTime(9, 0),
    var epochMillis: Long = 1_795_852_800_000L,
) : AppClock {
    override fun today(): LocalDate = currentDate

    override fun nowTime(): LocalTime = currentTime

    override fun nowDateTime(): LocalDateTime = LocalDateTime(currentDate, currentTime)

    override fun nowEpochMillis(): Long = epochMillis

    fun advanceDays(days: Int) {
        currentDate = currentDate.plus(days, DateTimeUnit.DAY)
        epochMillis += days * 86_400_000L
    }
}

class InMemoryPlatformStorage(
    var storedValue: String? = null,
) : PlatformStorage {
    var writeCount: Int = 0
        private set

    override fun read(): String? = storedValue

    override fun write(value: String) {
        storedValue = value
        writeCount++
    }

    override fun clear() {
        storedValue = null
    }
}

class FakeReminderScheduler(
    var permissionResult: ReminderPermissionStatus = ReminderPermissionStatus.GRANTED,
    override val capabilityNote: String? = null,
) : ReminderScheduler {
    private val _dueInAppReminders = MutableSharedFlow<ScheduledReminder>(extraBufferCapacity = 16)
    override val dueInAppReminders: Flow<ScheduledReminder> = _dueInAppReminders.asSharedFlow()

    val scheduled: MutableMap<String, ScheduledReminder> = linkedMapOf()
    val cancelledIds: MutableList<String> = mutableListOf()
    var permissionRequestCount: Int = 0
        private set

    override suspend fun requestPermissionIfNeeded(): ReminderPermissionStatus {
        permissionRequestCount++
        return permissionResult
    }

    override fun schedule(reminder: ScheduledReminder) {
        scheduled[reminder.taskId] = reminder
    }

    override fun cancel(taskId: String) {
        scheduled.remove(taskId)
        cancelledIds += taskId
    }

    override fun cancelAll() {
        cancelledIds += scheduled.keys
        scheduled.clear()
    }

    fun emitDueReminder(reminder: ScheduledReminder) {
        _dueInAppReminders.tryEmit(reminder)
    }
}

class FakeVoiceInputClient(
    override var isSupported: Boolean = true,
    override val capabilityNote: String? = null,
) : VoiceInputClient {
    private val _state = MutableStateFlow<VoiceInputState>(VoiceInputState.Idle)
    override val state: StateFlow<VoiceInputState> = _state.asStateFlow()

    var startCount: Int = 0
        private set
    var stopCount: Int = 0
        private set
    var cancelCount: Int = 0
        private set

    override fun startListening() {
        startCount++
        _state.value = if (isSupported) {
            VoiceInputState.Listening
        } else {
            VoiceInputState.Error(VoiceInputError.UNSUPPORTED)
        }
    }

    override fun stopListening() {
        stopCount++
    }

    override fun cancel() {
        cancelCount++
        _state.value = VoiceInputState.Idle
    }

    override fun reset() {
        _state.value = VoiceInputState.Idle
    }

    fun emitPartial(transcript: String) {
        _state.value = VoiceInputState.Partial(transcript)
    }

    fun emitResult(transcript: String) {
        _state.value = VoiceInputState.Result(transcript)
    }

    fun emitError(reason: VoiceInputError) {
        _state.value = VoiceInputState.Error(reason)
    }
}

fun sampleTask(
    id: String = "task-1",
    title: String = "Water plants",
    notes: String = "",
    scheduledDate: LocalDate = LocalDate(2026, 11, 28),
    recurrence: RecurrenceRule = RecurrenceRule.None,
    reminderTime: LocalTime? = null,
    createdAtEpochMillis: Long = 1_000L,
): Task = Task(
    id = id,
    title = title,
    notes = notes,
    scheduledDate = scheduledDate,
    recurrence = recurrence,
    reminderTime = reminderTime,
    createdAtEpochMillis = createdAtEpochMillis,
)
