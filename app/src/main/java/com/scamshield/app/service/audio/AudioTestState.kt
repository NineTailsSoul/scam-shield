package com.scamshield.app.service.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioSourceMode {
    AUTO,
    VOICE_RECOGNITION,
    UNPROCESSED,
}

/**
 * In-memory state for live call audio testing and monitoring.
 * Transcript and audio levels are kept only in RAM and cleared on stop.
 */
object AudioTestState {
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isTranscriptMode = MutableStateFlow(false)
    val isTranscriptMode: StateFlow<Boolean> = _isTranscriptMode.asStateFlow()

    private val _activeSource = MutableStateFlow("Stopped")
    val activeSource: StateFlow<String> = _activeSource.asStateFlow()

    private val _soundLevel = MutableStateFlow(0f)
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _speakerOn = MutableStateFlow(false)
    val speakerOn: StateFlow<Boolean> = _speakerOn.asStateFlow()

    private val _inCall = MutableStateFlow(false)
    val inCall: StateFlow<Boolean> = _inCall.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(false)
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _selectedMode = MutableStateFlow(AudioSourceMode.AUTO)
    val selectedMode: StateFlow<AudioSourceMode> = _selectedMode.asStateFlow()

    private val _rootMode = MutableStateFlow(false)
    val rootMode: StateFlow<Boolean> = _rootMode.asStateFlow()

    fun setListening(listening: Boolean) { _isListening.value = listening }
    fun setTranscriptMode(enabled: Boolean) { _isTranscriptMode.value = enabled }
    fun setActiveSource(source: String) { _activeSource.value = source }
    fun setSoundLevel(level: Float) { _soundLevel.value = level.coerceIn(0f, 1f) }
    fun setLiveTranscript(text: String) { _liveTranscript.value = text }
    fun setStatusMessage(msg: String) { _statusMessage.value = msg }
    fun setSpeakerOn(on: Boolean) { _speakerOn.value = on }
    fun setInCall(inCall: Boolean) { _inCall.value = inCall }
    fun setAccessibilityEnabled(enabled: Boolean) { _accessibilityEnabled.value = enabled }
    fun setSelectedMode(mode: AudioSourceMode) { _selectedMode.value = mode }
    fun setRootMode(enabled: Boolean) { _rootMode.value = enabled }

    fun resetAudio() {
        _isListening.value = false
        _isTranscriptMode.value = false
        _activeSource.value = "Stopped"
        _soundLevel.value = 0f
        _liveTranscript.value = ""
        _statusMessage.value = "Stopped"
    }
}
