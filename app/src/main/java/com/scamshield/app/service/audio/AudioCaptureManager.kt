package com.scamshield.app.service.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/**
 * Captures 16kHz 16-bit mono PCM audio.
 * - Non-root mode: tries VOICE_RECOGNITION first, then UNPROCESSED (with speaker ON).
 * - Root mode: checks su, tries VOICE_DOWNLINK / VOICE_CALL first (no speaker needed),
 *   and falls back to speaker + VOICE_RECOGNITION/UNPROCESSED if ROM blocks call capture.
 * Never saves audio to disk or logs.
 */
class AudioCaptureManager {
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    @Volatile
    var onAudioChunk: ((ByteArray, Int) -> Unit)? = null

    @Volatile
    var onFallbackToSpeaker: (() -> Unit)? = null

    @Volatile
    var onMicSilenced: (() -> Unit)? = null

    companion object {
        const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val SILENT_FRAMES_THRESHOLD = 20

        fun isRootAvailable(): Boolean {
            return try {
                val proc = ProcessBuilder("su", "-c", "id").start()
                val finished = proc.waitFor(1500, TimeUnit.MILLISECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    false
                } else {
                    proc.exitValue() == 0
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    fun start(
        scope: CoroutineScope,
        mode: AudioSourceMode = AudioSourceMode.AUTO,
        rootMode: Boolean = false,
    ) {
        stop()

        captureJob = scope.launch(Dispatchers.IO) {
            val micSources = when (mode) {
                AudioSourceMode.AUTO -> listOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION",
                    MediaRecorder.AudioSource.UNPROCESSED to "UNPROCESSED",
                    MediaRecorder.AudioSource.MIC to "MIC",
                )
                AudioSourceMode.VOICE_RECOGNITION -> listOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION",
                    MediaRecorder.AudioSource.MIC to "MIC",
                )
                AudioSourceMode.UNPROCESSED -> listOf(
                    MediaRecorder.AudioSource.UNPROCESSED to "UNPROCESSED",
                    MediaRecorder.AudioSource.MIC to "MIC",
                )
            }

            val sourcesToTry = if (rootMode && isRootAvailable()) {
                listOf(
                    MediaRecorder.AudioSource.VOICE_DOWNLINK to "ROOT_VOICE_DOWNLINK",
                    MediaRecorder.AudioSource.VOICE_CALL to "ROOT_VOICE_CALL",
                ) + micSources
            } else {
                if (rootMode) {
                    AudioTestState.setStatusMessage("Root (su) not granted; using Speaker + Mic")
                    onFallbackToSpeaker?.invoke()
                }
                micSources
            }

            var notifiedFallback = false
            for ((index, pair) in sourcesToTry.withIndex()) {
                val (source, label) = pair
                if (rootMode && !notifiedFallback && !label.startsWith("ROOT_")) {
                    notifiedFallback = true
                    onFallbackToSpeaker?.invoke()
                }
                val hasFallback = index < sourcesToTry.lastIndex
                val switched = runCaptureLoop(source, label, allowSilenceFallback = hasFallback)
                if (!switched || !isActive) break
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun runCaptureLoop(
        audioSource: Int,
        label: String,
        allowSilenceFallback: Boolean,
    ): Boolean {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBuf <= 0) {
            AudioTestState.setStatusMessage("$label: invalid buffer size")
            return allowSilenceFallback
        }
        // ~100ms chunks at 16kHz 16-bit mono = 3200 bytes (1600 shorts) for low latency
        val chunkBytes = 3200
        val bufferSize = maxOf(minBuf * 2, chunkBytes * 2)

        val recorder = try {
            AudioRecord(audioSource, SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize)
        } catch (_: Exception) {
            AudioTestState.setStatusMessage("$label: init failed")
            return allowSilenceFallback
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            AudioTestState.setStatusMessage("$label: not initialized")
            return allowSilenceFallback
        }

        audioRecord = recorder
        val shortBuffer = ShortArray(chunkBytes / 2)
        val byteBuffer = ByteArray(chunkBytes)
        var consecutiveZeroFrames = 0
        var frameCounter = 0
        var lastClientSilenced = false
        var silencedNotified = false

        return try {
            recorder.startRecording()
            AudioTestState.setListening(true)
            AudioTestState.setActiveSource(label)
            AudioTestState.setStatusMessage("Listening ($label)")

            while (captureJob?.isActive == true && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val readCount = recorder.read(shortBuffer, 0, shortBuffer.size)
                if (readCount <= 0) continue
                frameCounter++

                if (frameCounter % 5 == 1) {
                    lastClientSilenced = try {
                        recorder.activeRecordingConfiguration?.isClientSilenced == true
                    } catch (_: Exception) {
                        false
                    }
                }

                var sumSquares = 0.0
                var maxAbs = 0
                for (i in 0 until readCount) {
                    val sample = shortBuffer[i].toInt()
                    val absVal = if (sample < 0) -sample else sample
                    if (absVal > maxAbs) maxAbs = absVal
                    sumSquares += sample * sample.toDouble()
                    byteBuffer[i * 2] = (sample and 0xFF).toByte()
                    byteBuffer[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
                }

                if (maxAbs == 0 || lastClientSilenced) {
                    consecutiveZeroFrames++
                    val shouldSwitch = allowSilenceFallback && (
                        (lastClientSilenced && consecutiveZeroFrames >= 5) ||
                            consecutiveZeroFrames >= SILENT_FRAMES_THRESHOLD
                        )
                    if (shouldSwitch) {
                        AudioTestState.setStatusMessage("$label silenced, trying next source")
                        return true
                    }
                    if (!allowSilenceFallback && !silencedNotified && (
                            (lastClientSilenced && consecutiveZeroFrames >= 10) ||
                                consecutiveZeroFrames >= SILENT_FRAMES_THRESHOLD
                            )
                    ) {
                        silencedNotified = true
                        AudioTestState.setStatusMessage("Phone muted mic on $label during call")
                        onMicSilenced?.invoke()
                    }
                } else {
                    consecutiveZeroFrames = 0
                }

                val rms = sqrt(sumSquares / readCount).toFloat()
                val normalized = (rms / 8000f).coerceIn(0f, 1f)
                AudioTestState.setSoundLevel(normalized)

                if (!lastClientSilenced) {
                    onAudioChunk?.invoke(byteBuffer, readCount * 2)
                }
            }
            false
        } catch (_: Exception) {
            AudioTestState.setStatusMessage("$label: read error")
            allowSilenceFallback
        } finally {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            } catch (_: Exception) {
            }
            recorder.release()
            if (audioRecord === recorder) {
                audioRecord = null
            }
            AudioTestState.setSoundLevel(0f)
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        try {
            audioRecord?.let {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    it.stop()
                }
                it.release()
            }
        } catch (_: Exception) {
        }
        audioRecord = null
        AudioTestState.setSoundLevel(0f)
        AudioTestState.setListening(false)
    }
}
