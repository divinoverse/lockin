package com.example.notifications

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.domain.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates clean, original soft acoustic sine-wave chimes locally without third-party audio files
 * or continuous audio loops, plus subtle optional haptic feedback.
 */
class SoundHapticsManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun onSessionStart(settings: UserSettings) {
        if (settings.hapticsEnabled) vibrate(28L, 110)
        if (!settings.soundMasterMuted && settings.soundSessionStart) {
            playChime(frequencies = listOf(440.0, 554.37), noteDurationMs = 150, volume = 0.22)
        }
    }

    fun onSessionComplete(settings: UserSettings) {
        if (settings.hapticsEnabled) vibratePattern(longArrayOf(0, 40, 80, 60))
        if (!settings.soundMasterMuted && settings.soundSessionComplete) {
            playChime(frequencies = listOf(523.25, 659.25, 783.99), noteDurationMs = 190, volume = 0.28)
        }
    }

    fun onBreakStart(settings: UserSettings) {
        if (settings.hapticsEnabled) vibrate(22L, 80)
        if (!settings.soundMasterMuted && settings.soundBreakStart) {
            playChime(frequencies = listOf(392.0, 329.63), noteDurationMs = 170, volume = 0.20)
        }
    }

    fun onButtonTap(settings: UserSettings) {
        if (settings.hapticsEnabled) vibrate(12L, 60)
        if (!settings.soundMasterMuted && settings.soundButtonTap) {
            playChime(frequencies = listOf(620.0), noteDurationMs = 45, volume = 0.12)
        }
    }

    fun playPreviewChime() {
        playChime(frequencies = listOf(523.25, 659.25, 783.99), noteDurationMs = 160, volume = 0.25)
    }

    fun triggerHapticConfirm(settings: UserSettings) {
        if (settings.hapticsEnabled) vibrate(30L, 120)
    }

    @Suppress("DEPRECATION")
    private fun vibrate(durationMs: Long, amplitude: Int) {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                vibrator.vibrate(durationMs)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibratePattern(timings: LongArray) {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                vibrator.vibrate(timings, -1)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun playChime(frequencies: List<Double>, noteDurationMs: Int, volume: Double) {
        scope.launch {
            runCatching {
                val sampleRate = 22050
                val samplesPerNote = (sampleRate * noteDurationMs) / 1000
                val totalSamples = samplesPerNote * frequencies.size
                val buffer = ShortArray(totalSamples)

                frequencies.forEachIndexed { noteIndex, freq ->
                    val offset = noteIndex * samplesPerNote
                    for (i in 0 until samplesPerNote) {
                        val t = i.toDouble() / sampleRate.toDouble()
                        val attack = (i / (sampleRate * 0.012)).coerceAtMost(1.0)
                        val decay = exp(-t * 8.5)
                        val sample = sin(2.0 * PI * freq * t) * attack * decay * volume
                        buffer[offset + i] = (sample * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(buffer.size * 2)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                val sleepMs = (noteDurationMs * frequencies.size + 120).toLong()
                kotlinx.coroutines.delay(sleepMs)
                track.stop()
                track.release()
            }
        }
    }
}
