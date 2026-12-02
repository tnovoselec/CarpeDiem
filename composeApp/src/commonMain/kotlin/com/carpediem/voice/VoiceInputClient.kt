package com.carpediem.voice

import kotlinx.coroutines.flow.StateFlow

enum class VoiceInputError {
    PERMISSION_DENIED,
    UNSUPPORTED,
    NO_SPEECH,
    RECOGNITION_FAILED,
}

sealed interface VoiceInputState {
    data object Idle : VoiceInputState
    data object Listening : VoiceInputState
    data class Partial(val transcript: String) : VoiceInputState
    data class Result(val transcript: String) : VoiceInputState
    data class Error(val reason: VoiceInputError) : VoiceInputState
}

interface VoiceInputClient {
    val isSupported: Boolean
    val capabilityNote: String?
    val state: StateFlow<VoiceInputState>

    fun startListening()
    fun stopListening()
    fun cancel()
    fun reset()
}

expect fun createVoiceInputClient(): VoiceInputClient
