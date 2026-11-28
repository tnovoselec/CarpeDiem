package com.carpediem.data

import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.OccurrenceKey
import com.carpediem.domain.model.Task
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

interface TaskRepository {
    val tasks: StateFlow<List<Task>>
    val completionRecords: StateFlow<List<CompletionRecord>>

    fun getTask(taskId: String): Task?
    fun saveTask(task: Task)
    fun deleteTask(taskId: String)
    fun recordCompletion(record: CompletionRecord)
    fun clearCompletion(taskId: String, occurrenceDate: LocalDate)
    fun reload()
}

class LocalTaskRepository(
    private val storage: PlatformStorage,
    private val json: Json = DefaultJson,
) : TaskRepository {

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    override val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    private val _completionRecords = MutableStateFlow<List<CompletionRecord>>(emptyList())
    override val completionRecords: StateFlow<List<CompletionRecord>> = _completionRecords.asStateFlow()

    init {
        reload()
    }

    override fun getTask(taskId: String): Task? = _tasks.value.firstOrNull { it.id == taskId }

    override fun saveTask(task: Task) {
        val current = _tasks.value
        val existingIndex = current.indexOfFirst { it.id == task.id }
        val updated = if (existingIndex >= 0) {
            current.toMutableList().apply { set(existingIndex, task) }
        } else {
            current + task
        }
        _tasks.value = updated
        persist()
    }

    override fun deleteTask(taskId: String) {
        _tasks.value = _tasks.value.filterNot { it.id == taskId }
        _completionRecords.value = _completionRecords.value.filterNot { it.taskId == taskId }
        persist()
    }

    override fun recordCompletion(record: CompletionRecord) {
        val targetKey = record.key
        val current = _completionRecords.value
        val existingIndex = current.indexOfFirst { it.key == targetKey }
        val updated = if (existingIndex >= 0) {
            current.toMutableList().apply { set(existingIndex, record) }
        } else {
            current + record
        }
        _completionRecords.value = updated
        persist()
    }

    override fun clearCompletion(taskId: String, occurrenceDate: LocalDate) {
        val targetKey = OccurrenceKey(taskId = taskId, occurrenceDate = occurrenceDate)
        val filtered = _completionRecords.value.filterNot { it.key == targetKey }
        if (filtered.size != _completionRecords.value.size) {
            _completionRecords.value = filtered
            persist()
        }
    }

    override fun reload() {
        val raw = storage.read()
        val snapshot = if (raw.isNullOrBlank()) {
            CarpeDiemSnapshot()
        } else {
            runCatching { json.decodeFromString<CarpeDiemSnapshot>(raw) }
                .getOrElse { CarpeDiemSnapshot() }
        }
        _tasks.value = snapshot.tasks
        _completionRecords.value = snapshot.completionRecords
    }

    private fun persist() {
        val snapshot = CarpeDiemSnapshot(
            schemaVersion = CarpeDiemSnapshot.CURRENT_SCHEMA_VERSION,
            tasks = _tasks.value,
            completionRecords = _completionRecords.value,
        )
        storage.write(json.encodeToString(snapshot))
    }

    companion object {
        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
