package com.ganitsetu.app.game.car.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-asset procedural PCM audio synthesizer for GatiGanit (গতিগণিত).
 *
 * Uses lightweight Android [AudioTrack] 16-bit mono PCM synthesis on a dedicated
 * single-thread executor so sound effects never block the 120Hz Compose frame loop
 * and require zero bundled .mp3/.wav resources.
 */
class CarSoundSynth {

    companion object {
        private const val SAMPLE_RATE = 22050
        private val COMBO_PENTATONIC_HZ = floatArrayOf(
            523.25f, // C5
            587.33f, // D5
            659.25f, // E5
            783.99f, // G5
            880.00f, // A5
            1046.50f, // C6
            1174.66f, // D6
            1318.51f // E6
        )
    }

    @Volatile
    var isMuted: Boolean = false

    private val audioExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    /** Crisp aerodynamic whoosh when switching highway lanes. */
    fun playLaneWhoosh() {
        if (isMuted) return
        playAsync {
            synthesizeSweep(
                startHz = 280f,
                endHz = 560f,
                durationMs = 70,
                amplitude = 0.24f,
                addSoftNoise = true
            )
        }
    }

    /** Rising-pitch harmonic chime scaling with the player's current [combo]. */
    fun playComboChime(combo: Int) {
        if (isMuted) return
        val index = (combo - 1).coerceIn(0, COMBO_PENTATONIC_HZ.lastIndex)
        val freq = COMBO_PENTATONIC_HZ[index]
        playAsync {
            synthesizeHarmonicTone(
                baseHz = freq,
                harmonicHz = freq * 1.5f,
                durationMs = 140,
                amplitude = 0.34f
            )
        }
    }

    /** Subtle descending low-pass hum when Focus Brake engages slow-motion. */
    fun playFocusHum() {
        if (isMuted) return
        playAsync {
            synthesizeSweep(
                startHz = 240f,
                endHz = 115f,
                durationMs = 170,
                amplitude = 0.28f,
                addSoftNoise = false
            )
        }
    }

    /** Dull low-frequency thud + crack on wrong gate or shield damage. */
    fun playShieldCrack() {
        if (isMuted) return
        playAsync {
            synthesizeShieldThud(durationMs = 200, amplitude = 0.42f)
        }
    }

    /** Bright two-note ascending fanfare for Route Accumulator Toll Gate match. */
    fun playTollFanfare() {
        if (isMuted) return
        playAsync {
            val part1 = synthesizeHarmonicTone(523.25f, 783.99f, 100, 0.32f)
            val part2 = synthesizeHarmonicTone(783.99f, 1046.50f, 160, 0.36f)
            val combined = ShortArray(part1.size + part2.size)
            System.arraycopy(part1, 0, combined, 0, part1.size)
            System.arraycopy(part2, 0, combined, part1.size, part2.size)
            combined
        }
    }

    fun release() {
        audioExecutor.shutdownNow()
    }

    private fun playAsync(generator: () -> ShortArray) {
        if (audioExecutor.isShutdown) return
        audioExecutor.execute {
            if (isMuted) return@execute
            try {
                val pcm = generator()
                playPcmBuffer(pcm)
            } catch (_: Throwable) {
                // Swallow gracefully on emulators or devices without an active audio sink
            }
        }
    }

    private fun playPcmBuffer(samples: ShortArray) {
        if (samples.isEmpty()) return
        val bufferBytes = samples.size * 2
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
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / SAMPLE_RATE
            Thread.sleep(durationMs + 20L)
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
            }
            track.release()
        }
    }

    private fun synthesizeSweep(
        startHz: Float,
        endHz: Float,
        durationMs: Int,
        amplitude: Float,
        addSoftNoise: Boolean
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        var lcg = 1337
        for (i in 0 until count) {
            val t = i.toFloat() / count.toFloat()
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin(PI * t).toFloat()
            var sample = sin(phase).toFloat()
            if (addSoftNoise) {
                lcg = lcg * 1103515245 + 12345
                val noise = ((lcg ushr 16) and 0x7FFF) / 16384f - 1f
                sample = sample * 0.72f + noise * 0.28f
            }
            out[i] = (sample * env * amplitude * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeHarmonicTone(
        baseHz: Float,
        harmonicHz: Float,
        durationMs: Int,
        amplitude: Float
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val tSec = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / count.toDouble()
            val attack = (progress / 0.08).coerceAtMost(1.0)
            val decay = exp(-progress * 4.2)
            val wave = 0.72 * sin(2.0 * PI * baseHz * tSec) +
                0.28 * sin(2.0 * PI * harmonicHz * tSec)
            val scaled = (wave * attack * decay * amplitude * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = scaled.toShort()
        }
        return out
    }

    private fun synthesizeShieldThud(durationMs: Int, amplitude: Float): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        var lcg = 98765
        for (i in 0 until count) {
            val t = i.toDouble() / count.toDouble()
            val freq = 140.0 * exp(-t * 2.5) + 45.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            lcg = lcg * 1103515245 + 12345
            val noise = (((lcg ushr 16) and 0x7FFF) / 16384.0) - 1.0
            val env = exp(-t * 5.0)
            val sample = (0.65 * sin(phase) + 0.35 * noise) * env
            out[i] = (sample * amplitude * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
