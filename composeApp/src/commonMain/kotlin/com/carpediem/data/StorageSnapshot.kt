package com.carpediem.data

import com.carpediem.domain.model.CompletionRecord
import com.carpediem.domain.model.Task
import kotlinx.serialization.Serializable

@Serializable
data class CarpeDiemSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val tasks: List<Task> = emptyList(),
    val completionRecords: List<CompletionRecord> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
