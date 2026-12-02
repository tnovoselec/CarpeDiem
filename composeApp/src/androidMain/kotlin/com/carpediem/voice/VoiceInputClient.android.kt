package com.carpediem.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.carpediem.AndroidPlatformContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

object AndroidAudioPermissionBridge {
    private var requester: ((onResult: (Boolean) -> Unit) -> Unit)? = null

    fun attach(handler: (onResult: (Boolean) -> Unit) -> Unit) {
        requester = handler
    }

    fun detach() {
        requester = null
    }

    fun requestRecordAudio(onResult: (Boolean) -> Unit) {
        val handler = requester
        if (handler == null) {
            onResult(false)
        } else {
            handler(onResult)
        }
    }
}

class AndroidVoiceInputClient(
    private val context: Context,
) : VoiceInputClient {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<VoiceInputState>(VoiceInputState.Idle)
    override val state: StateFlow<VoiceInputState> = _state.asStateFlow()

    override val isSupported: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    override val capabilityNote: String? = null

    private var activeRecognizer: SpeechRecognizer? = null
    private var latestPartial: String = ""

    override fun startListening() {
        if (!isSupported) {
            _state.value = VoiceInputState.Error(VoiceInputError.UNSUPPORTED)
            return
        }

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            launchRecognitionOnMainThread()
        } else {
            AndroidAudioPermissionBridge.requestRecordAudio { allowed ->
                if (allowed) {
                    launchRecognitionOnMainThread()
                } else {
                    _state.value = VoiceInputState.Error(VoiceInputError.PERMISSION_DENIED)
                }
            }
        }
    }

    override fun stopListening() {
        mainHandler.post {
            val captured = latestPartial.trim()
            val recognizer = activeRecognizer
            if (recognizer != null) {
                recognizer.stopListening()
            } else if (captured.isNotEmpty()) {
                _state.value = VoiceInputState.Result(captured)
            } else {
                _state.value = VoiceInputState.Idle
            }
        }
    }

    override fun cancel() {
        mainHandler.post {
            teardownRecognizer()
            latestPartial = ""
            _state.value = VoiceInputState.Idle
        }
    }

    override fun reset() {
        latestPartial = ""
        _state.value = VoiceInputState.Idle
    }

    private fun launchRecognitionOnMainThread() {
        mainHandler.post {
            teardownRecognizer()
            latestPartial = ""

            val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }
                .getOrNull()
            if (recognizer == null) {
                _state.value = VoiceInputState.Error(VoiceInputError.UNSUPPORTED)
                return@post
            }

            activeRecognizer = recognizer
            recognizer.setRecognitionListener(buildListener())

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _state.value = VoiceInputState.Listening
            runCatching { recognizer.startListening(intent) }.onFailure {
                teardownRecognizer()
                _state.value = VoiceInputState.Error(VoiceInputError.RECOGNITION_FAILED)
            }
        }
    }

    private fun buildListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (_state.value is VoiceInputState.Idle) {
                _state.value = VoiceInputState.Listening
            }
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                latestPartial = text
                _state.value = VoiceInputState.Partial(text)
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val finalText = matches?.firstOrNull()?.trim().orEmpty().ifEmpty { latestPartial.trim() }
            teardownRecognizer()
            latestPartial = ""
            _state.value = if (finalText.isNotEmpty()) {
                VoiceInputState.Result(finalText)
            } else {
                VoiceInputState.Error(VoiceInputError.NO_SPEECH)
            }
        }

        override fun onError(error: Int) {
            val fallback = latestPartial.trim()
            teardownRecognizer()
            latestPartial = ""
            if (fallback.isNotEmpty() && (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)) {
                _state.value = VoiceInputState.Result(fallback)
                return
            }
            val mapped = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceInputError.PERMISSION_DENIED
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceInputError.NO_SPEECH
                else -> VoiceInputError.RECOGNITION_FAILED
            }
            _state.value = VoiceInputState.Error(mapped)
        }
    }

    private fun teardownRecognizer() {
        activeRecognizer?.let { recognizer ->
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
        }
        activeRecognizer = null
    }
}

actual fun createVoiceInputClient(): VoiceInputClient =
    AndroidVoiceInputClient(AndroidPlatformContext.requireContext())
