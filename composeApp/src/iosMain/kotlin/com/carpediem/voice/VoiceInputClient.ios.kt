@file:OptIn(ExperimentalForeignApi::class)

package com.carpediem.voice

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryRecord
import platform.AVFAudio.AVAudioSessionModeMeasurement
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

class IosVoiceInputClient : VoiceInputClient {

    private val _state = MutableStateFlow<VoiceInputState>(VoiceInputState.Idle)
    override val state: StateFlow<VoiceInputState> = _state.asStateFlow()

    override val isSupported: Boolean
        get() = SFSpeechRecognizer().isAvailable()

    override val capabilityNote: String? = null

    private var audioEngine: AVAudioEngine? = null
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest? = null
    private var recognitionTask: SFSpeechRecognitionTask? = null
    private var latestPartial: String = ""
    private var finalized: Boolean = false

    override fun startListening() {
        val recognizer = SFSpeechRecognizer()
        if (!recognizer.isAvailable()) {
            _state.value = VoiceInputState.Error(VoiceInputError.UNSUPPORTED)
            return
        }

        SFSpeechRecognizer.requestAuthorization { authStatus ->
            dispatch_async(dispatch_get_main_queue()) {
                if (authStatus != SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) {
                    _state.value = VoiceInputState.Error(VoiceInputError.PERMISSION_DENIED)
                    return@dispatch_async
                }

                AVAudioSession.sharedInstance().requestRecordPermission { micGranted ->
                    dispatch_async(dispatch_get_main_queue()) {
                        if (!micGranted) {
                            _state.value = VoiceInputState.Error(VoiceInputError.PERMISSION_DENIED)
                            return@dispatch_async
                        }
                        beginAudioCapture(recognizer)
                    }
                }
            }
        }
    }

    override fun stopListening() {
        dispatch_async(dispatch_get_main_queue()) {
            val captured = latestPartial.trim()
            recognitionRequest?.endAudio()
            audioEngine?.stop()
            audioEngine?.inputNode?.removeTapOnBus(0u)
            if (!finalized && captured.isNotEmpty()) {
                finalized = true
                teardownCapture()
                _state.value = VoiceInputState.Result(captured)
            } else if (!finalized && recognitionTask == null) {
                teardownCapture()
                _state.value = VoiceInputState.Idle
            }
        }
    }

    override fun cancel() {
        dispatch_async(dispatch_get_main_queue()) {
            finalized = true
            teardownCapture()
            latestPartial = ""
            _state.value = VoiceInputState.Idle
        }
    }

    override fun reset() {
        latestPartial = ""
        _state.value = VoiceInputState.Idle
    }

    private fun beginAudioCapture(recognizer: SFSpeechRecognizer) {
        teardownCapture()
        latestPartial = ""
        finalized = false

        val session = AVAudioSession.sharedInstance()
        session.setCategory(
            category = AVAudioSessionCategoryRecord,
            mode = AVAudioSessionModeMeasurement,
            options = AVAudioSessionCategoryOptionDuckOthers,
            error = null,
        )
        session.setActive(
            active = true,
            withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation,
            error = null,
        )

        val engine = AVAudioEngine()
        val request = SFSpeechAudioBufferRecognitionRequest().apply {
            shouldReportPartialResults = true
        }

        val inputNode = engine.inputNode
        val recordingFormat = inputNode.outputFormatForBus(0u)
        inputNode.installTapOnBus(
            bus = 0u,
            bufferSize = 1024u,
            format = recordingFormat,
        ) { buffer, _ ->
            if (buffer != null) {
                request.appendAudioPCMBuffer(buffer)
            }
        }

        engine.prepare()
        val started = engine.startAndReturnError(null)
        if (!started) {
            inputNode.removeTapOnBus(0u)
            _state.value = VoiceInputState.Error(VoiceInputError.RECOGNITION_FAILED)
            return
        }

        audioEngine = engine
        recognitionRequest = request
        _state.value = VoiceInputState.Listening

        recognitionTask = recognizer.recognitionTaskWithRequest(request) { result, error ->
            dispatch_async(dispatch_get_main_queue()) {
                if (finalized) return@dispatch_async

                val spoken = result?.bestTranscription?.formattedString?.trim().orEmpty()
                if (spoken.isNotEmpty()) {
                    latestPartial = spoken
                    if (result?.isFinal() == true) {
                        finalized = true
                        teardownCapture()
                        _state.value = VoiceInputState.Result(spoken)
                        return@dispatch_async
                    } else {
                        _state.value = VoiceInputState.Partial(spoken)
                    }
                }

                if (error != null) {
                    val fallback = latestPartial.trim()
                    finalized = true
                    teardownCapture()
                    _state.value = if (fallback.isNotEmpty()) {
                        VoiceInputState.Result(fallback)
                    } else {
                        VoiceInputState.Error(VoiceInputError.NO_SPEECH)
                    }
                }
            }
        }
    }

    private fun teardownCapture() {
        audioEngine?.let { engine ->
            if (engine.isRunning()) {
                engine.stop()
            }
            engine.inputNode.removeTapOnBus(0u)
        }
        recognitionRequest?.endAudio()
        recognitionTask?.cancel()
        audioEngine = null
        recognitionRequest = null
        recognitionTask = null
    }
}

actual fun createVoiceInputClient(): VoiceInputClient = IosVoiceInputClient()
