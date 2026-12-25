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
import kotlin.math.sqrt

/**
 * Captures 16kHz 16-bit mono PCM audio using VOICE_RECOGNITION first,
 * falling back to UNPROCESSED if unavailable or silent.
 * Never saves audio to disk or logs.
 */
class AudioCaptureManager {
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    @Volatile
    var onAudioChunk: ((ByteArray, Int) -> Unit)? = null

    companion object {
        const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val SILENT_FRAMES_THRESHOLD = 75 // ~2.5s of pure zero frames triggers fallback in AUTO
    }

    fun start(
        scope: CoroutineScope,
        mode: AudioSourceMode = AudioSourceMode.AUTO,
    ) {
        stop()

        captureJob = scope.launch(Dispatchers.IO) {
            val sourcesToTry = when (mode) {
                AudioSourceMode.AUTO -> listOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION",
                    MediaRecorder.AudioSource.UNPROCESSED to "UNPROCESSED",
                )
                AudioSourceMode.VOICE_RECOGNITION -> listOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION",
                )
                AudioSourceMode.UNPROCESSED -> listOf(
                    MediaRecorder.AudioSource.UNPROCESSED to "UNPROCESSED",
                )
            }

            for ((index, pair) in sourcesToTry.withIndex()) {
                val (source, label) = pair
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
        val bufferSize = maxOf(minBuf * 2, 4096)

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
        val shortBuffer = ShortArray(bufferSize / 2)
        val byteBuffer = ByteArray(bufferSize)
        var consecutiveZeroFrames = 0

        return try {
            recorder.startRecording()
            AudioTestState.setListening(true)
            AudioTestState.setActiveSource(label)
            AudioTestState.setStatusMessage("Listening ($label)")

            while (captureJob?.isActive == true && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val readCount = recorder.read(shortBuffer, 0, shortBuffer.size)
                if (readCount <= 0) continue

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

                if (maxAbs == 0) {
                    consecutiveZeroFrames++
                    if (allowSilenceFallback && consecutiveZeroFrames >= SILENT_FRAMES_THRESHOLD) {
                        AudioTestState.setStatusMessage("$label silent, switching to UNPROCESSED")
                        return true
                    }
                } else {
                    consecutiveZeroFrames = 0
                }

                val rms = sqrt(sumSquares / readCount).toFloat()
                // Normalize 16-bit PCM RMS (~0..12000 speech range) to 0..1
                val normalized = (rms / 8000f).coerceIn(0f, 1f)
                AudioTestState.setSoundLevel(normalized)

                onAudioChunk?.invoke(byteBuffer, readCount * 2)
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
