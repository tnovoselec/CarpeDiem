@file:OptIn(ExperimentalWasmJsInterop::class)

package com.carpediem.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

private const val WEB_VOICE_NOTE =
    "Voice input uses your browser's Web Speech API (supported in Chrome, Edge, and Safari)."

private fun isWebSpeechApiAvailable(): Boolean =
    js("typeof window !== 'undefined' && (typeof window.SpeechRecognition !== 'undefined' || typeof window.webkitSpeechRecognition !== 'undefined')")

private fun startWebSpeechSession(
    onStart: () -> Unit,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (String) -> Unit,
    onEnd: () -> Unit,
): JsAny? = js(
    """(() => {
        const Ctor = window.SpeechRecognition || window.webkitSpeechRecognition;
        if (!Ctor) return null;
        const rec = new Ctor();
        rec.continuous = false;
        rec.interimResults = true;
        rec.maxAlternatives = 1;
        rec.lang = (navigator && navigator.language) ? navigator.language : 'en-US';
        rec.onstart = () => onStart();
        rec.onresult = (event) => {
            let finalText = '';
            let interimText = '';
            for (let i = 0; i < event.results.length; i++) {
                const res = event.results[i];
                const chunk = res[0] ? res[0].transcript : '';
                if (res.isFinal) finalText += chunk;
                else interimText += chunk;
            }
            if (finalText.trim().length > 0) onFinal(finalText.trim());
            else if (interimText.trim().length > 0) onPartial(interimText.trim());
        };
        rec.onerror = (event) => onError(event && event.error ? String(event.error) : 'unknown');
        rec.onend = () => onEnd();
        rec.start();
        return rec;
    })()""",
)

private fun stopWebSpeechSession(session: JsAny): Unit =
    js("(() => { try { session.stop(); } catch (e) {} })()")

private fun abortWebSpeechSession(session: JsAny): Unit =
    js("(() => { try { session.abort(); } catch (e) {} })()")

class WasmVoiceInputClient : VoiceInputClient {

    private val _state = MutableStateFlow<VoiceInputState>(VoiceInputState.Idle)
    override val state: StateFlow<VoiceInputState> = _state.asStateFlow()

    override val isSupported: Boolean
        get() = runCatching { isWebSpeechApiAvailable() }.getOrDefault(false)

    override val capabilityNote: String = WEB_VOICE_NOTE

    private var activeSession: JsAny? = null
    private var latestPartial: String = ""
    private var completedCurrentSession: Boolean = false

    override fun startListening() {
        if (!isSupported) {
            _state.value = VoiceInputState.Error(VoiceInputError.UNSUPPORTED)
            return
        }

        activeSession?.let(::abortWebSpeechSession)
        activeSession = null
        latestPartial = ""
        completedCurrentSession = false

        val session = runCatching {
            startWebSpeechSession(
                onStart = {
                    if (!completedCurrentSession) {
                        _state.value = VoiceInputState.Listening
                    }
                },
                onPartial = { text ->
                    if (!completedCurrentSession) {
                        latestPartial = text
                        _state.value = VoiceInputState.Partial(text)
                    }
                },
                onFinal = { text ->
                    if (!completedCurrentSession) {
                        completedCurrentSession = true
                        activeSession = null
                        latestPartial = ""
                        _state.value = VoiceInputState.Result(text)
                    }
                },
                onError = { code ->
                    if (!completedCurrentSession) {
                        completedCurrentSession = true
                        activeSession = null
                        val fallback = latestPartial.trim()
                        latestPartial = ""
                        if (fallback.isNotEmpty() && code == "no-speech") {
                            _state.value = VoiceInputState.Result(fallback)
                        } else {
                            val mapped = when (code) {
                                "not-allowed", "service-not-allowed" -> VoiceInputError.PERMISSION_DENIED
                                "no-speech" -> VoiceInputError.NO_SPEECH
                                else -> VoiceInputError.RECOGNITION_FAILED
                            }
                            _state.value = VoiceInputState.Error(mapped)
                        }
                    }
                },
                onEnd = {
                    if (!completedCurrentSession) {
                        completedCurrentSession = true
                        activeSession = null
                        val fallback = latestPartial.trim()
                        latestPartial = ""
                        _state.value = if (fallback.isNotEmpty()) {
                            VoiceInputState.Result(fallback)
                        } else {
                            VoiceInputState.Error(VoiceInputError.NO_SPEECH)
                        }
                    }
                },
            )
        }.getOrNull()

        if (session == null) {
            _state.value = VoiceInputState.Error(VoiceInputError.UNSUPPORTED)
        } else {
            activeSession = session
            _state.value = VoiceInputState.Listening
        }
    }

    override fun stopListening() {
        val captured = latestPartial.trim()
        val session = activeSession
        if (session != null) {
            stopWebSpeechSession(session)
        }
        if (!completedCurrentSession && captured.isNotEmpty()) {
            completedCurrentSession = true
            activeSession = null
            latestPartial = ""
            _state.value = VoiceInputState.Result(captured)
        }
    }

    override fun cancel() {
        completedCurrentSession = true
        activeSession?.let(::abortWebSpeechSession)
        activeSession = null
        latestPartial = ""
        _state.value = VoiceInputState.Idle
    }

    override fun reset() {
        latestPartial = ""
        _state.value = VoiceInputState.Idle
    }
}

actual fun createVoiceInputClient(): VoiceInputClient = WasmVoiceInputClient()
