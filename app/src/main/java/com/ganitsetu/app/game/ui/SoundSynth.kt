package com.ganitsetu.app.game.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-asset procedural audio synthesizer for Sankhya Pop (সংখ্যা পপ).
 *
 * Generates smooth 16-bit PCM sine/triangle chimes via Android [AudioTrack] with an automatic
 * [ToneGenerator] fallback so there are never missing-resource crashes on any device.
 */
class SoundSynth(
    initialMuted: Boolean = false
) {
    @Volatile
    var isMuted: Boolean = initialMuted
        private set

    private val audioExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SankhyaPop-SoundSynth").apply { isDaemon = true }
    }

    @Volatile
    private var released = false

    private var fallbackToneGenerator: ToneGenerator? = null

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    /**
     * Plays a rising-pitch chime note as the player's combo streak climbs (C5 -> E6 pentatonic).
     */
    fun playComboPop(comboCount: Int) {
        if (isMuted || released) return
        val index = (comboCount - 1).coerceIn(0, COMBO_SCALE_HZ.lastIndex)
        val freq = COMBO_SCALE_HZ[index]
        playAsync(fallbackTone = ToneGenerator.TONE_PROP_BEEP) {
            val samples = synthesizeChime(
                startFreqHz = freq,
                endFreqHz = freq * 1.015,
                durationMs = 135,
                volume = 0.42,
                triangleMix = 0.25
            )
            writePcmToAudioTrack(samples)
        }
    }

    /**
     * Plays a bright ascending two-note sparkle when floating bubbles detach for bonus points.
     */
    fun playDropBonus(detachedCount: Int) {
        if (isMuted || released) return
        val baseIdx = detachedCount.coerceIn(1, 4)
        val f1 = COMBO_SCALE_HZ[baseIdx]
        val f2 = COMBO_SCALE_HZ[(baseIdx + 2).coerceAtMost(COMBO_SCALE_HZ.lastIndex)]
        playAsync(fallbackTone = ToneGenerator.TONE_PROP_ACK) {
            val note1 = synthesizeChime(f1, f1, durationMs = 85, volume = 0.36, triangleMix = 0.2)
            val note2 = synthesizeChime(f2, f2 * 1.02, durationMs = 150, volume = 0.40, triangleMix = 0.3)
            val combined = ShortArray(note1.size + note2.size)
            System.arraycopy(note1, 0, combined, 0, note1.size)
            System.arraycopy(note2, 0, combined, note1.size, note2.size)
            writePcmToAudioTrack(combined)
        }
    }

    /**
     * Plays a short, crisp acoustic tick on wall bounce.
     */
    fun playWallBounce() {
        if (isMuted || released) return
        playAsync(fallbackTone = ToneGenerator.TONE_PROP_PROMPT) {
            val samples = synthesizeChime(
                startFreqHz = 680.0,
                endFreqHz = 540.0,
                durationMs = 36,
                volume = 0.24,
                triangleMix = 0.4
            )
            writePcmToAudioTrack(samples)
        }
    }

    /**
     * Plays a soft upward whoosh-pop when firing from the cannon.
     */
    fun playShoot() {
        if (isMuted || released) return
        playAsync(fallbackTone = ToneGenerator.TONE_PROP_BEEP) {
            val samples = synthesizeChime(
                startFreqHz = 260.0,
                endFreqHz = 440.0,
                durationMs = 55,
                volume = 0.22,
                triangleMix = 0.15
            )
            writePcmToAudioTrack(samples)
        }
    }

    /**
     * Plays a dull, low-pitched thud when an invalid math pair snaps as a blocker.
     */
    fun playWrongHit() {
        if (isMuted || released) return
        playAsync(fallbackTone = ToneGenerator.TONE_PROP_NACK) {
            val samples = synthesizeChime(
                startFreqHz = 155.0,
                endFreqHz = 92.0,
                durationMs = 125,
                volume = 0.45,
                triangleMix = 0.65
            )
            writePcmToAudioTrack(samples)
        }
    }

    /**
     * Plays a shimmering 3-note chord when activating a power-up.
     */
    fun playPowerUp() {
        if (isMuted || released) return
        playAsync(fallbackTone = ToneGenerator.TONE_PROP_BEEP2) {
            val n1 = synthesizeChime(523.25, 523.25, durationMs = 65, volume = 0.30, triangleMix = 0.25)
            val n2 = synthesizeChime(659.25, 659.25, durationMs = 65, volume = 0.32, triangleMix = 0.25)
            val n3 = synthesizeChime(783.99, 1046.50, durationMs = 140, volume = 0.38, triangleMix = 0.3)
            val combined = ShortArray(n1.size + n2.size + n3.size)
            System.arraycopy(n1, 0, combined, 0, n1.size)
            System.arraycopy(n2, 0, combined, n1.size, n2.size)
            System.arraycopy(n3, 0, combined, n1.size + n2.size, n3.size)
            writePcmToAudioTrack(combined)
        }
    }

    fun release() {
        released = true
        try {
            fallbackToneGenerator?.release()
        } catch (_: Throwable) {
            // Safe ignore
        } finally {
            fallbackToneGenerator = null
        }
        audioExecutor.shutdownNow()
    }

    private fun playAsync(fallbackTone: Int, block: () -> Unit) {
        if (released) return
        try {
            audioExecutor.execute {
                if (isMuted || released) return@execute
                try {
                    block()
                } catch (_: Throwable) {
                    playFallbackTone(fallbackTone)
                }
            }
        } catch (_: Throwable) {
            // Executor already shut down
        }
    }

    private fun synthesizeChime(
        startFreqHz: Double,
        endFreqHz: Double,
        durationMs: Int,
        volume: Double,
        triangleMix: Double
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE_HZ * durationMs) / 1000
        val buffer = ShortArray(sampleCount)
        val attackSamples = (SAMPLE_RATE_HZ * 0.008).toInt().coerceAtLeast(1)
        var phase = 0.0

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount.toDouble()
            val freq = startFreqHz + (endFreqHz - startFreqHz) * t
            phase += (2.0 * PI * freq) / SAMPLE_RATE_HZ

            val sine = sin(phase)
            val normPhase = ((phase / (2.0 * PI)) % 1.0 + 1.0) % 1.0
            val triangle = 4.0 * abs(normPhase - 0.5) - 1.0
            val wave = (1.0 - triangleMix) * sine + triangleMix * triangle

            val attackEnv = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decayEnv = exp(-4.8 * t)
            val sample = (wave * attackEnv * decayEnv * volume * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer[i] = sample.toShort()
        }
        return buffer
    }

    private fun writePcmToAudioTrack(samples: ShortArray) {
        val byteCount = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteCount)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = ((samples.size * 1000L) / SAMPLE_RATE_HZ) + 15L
            Thread.sleep(sleepMs)
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
                // Ignore if already stopped
            }
            track.release()
        }
    }

    private fun playFallbackTone(toneType: Int) {
        try {
            val tg = fallbackToneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 55).also {
                fallbackToneGenerator = it
            }
            tg.startTone(toneType, 75)
        } catch (_: Throwable) {
            // Audio hardware unavailable (e.g., headless emulator)
        }
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 22050

        // C-major pentatonic rising chime notes (C5 -> E6)
        private val COMBO_SCALE_HZ = doubleArrayOf(
            523.25, // C5 (x1)
            587.33, // D5 (x2)
            659.25, // E5 (x3)
            783.99, // G5 (x4)
            880.00, // A5 (x5)
            1046.50, // C6 (x6)
            1174.66, // D6 (x7)
            1318.51  // E6 (x8+)
        )
    }
}
