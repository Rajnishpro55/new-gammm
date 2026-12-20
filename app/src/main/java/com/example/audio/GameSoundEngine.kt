package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class GameSoundEngine {
    @Volatile
    var isMuted: Boolean = false

    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    private val jumpPcm by lazy { synthesizeSweep(startHz = 210f, endHz = 590f, durationSec = 0.16f, gain = 0.25f) }
    private val uiPcm by lazy { synthesizeTone(freqHz = 540f, durationSec = 0.05f, gain = 0.14f) }
    private val doorPcm by lazy { synthesizeDoorClunk() }
    private val hornPcm by lazy { synthesizeHorn() }
    private val nitroPcm by lazy { synthesizeNoiseSweep(durationSec = 0.28f, gain = 0.26f) }
    private val cashPcm by lazy { synthesizeArpeggio(floatArrayOf(880f, 1174.66f, 1396.91f), noteDur = 0.055f, gain = 0.20f) }
    private val stuntPcm by lazy { synthesizeArpeggio(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), noteDur = 0.07f, gain = 0.24f) }
    private val bumpPcm by lazy { synthesizeCrash(durationSec = 0.22f, gain = 0.26f) }
    private val teleportPcm by lazy { synthesizeSweep(startHz = 300f, endHz = 1040f, durationSec = 0.26f, gain = 0.22f) }

    fun playJump() = playIfEnabled(jumpPcm)
    fun playUiTap() = playIfEnabled(uiPcm)
    fun playCarDoor() = playIfEnabled(doorPcm)
    fun playHorn() = playIfEnabled(hornPcm)
    fun playNitro() = playIfEnabled(nitroPcm)
    fun playCash() = playIfEnabled(cashPcm)
    fun playStunt() = playIfEnabled(stuntPcm)
    fun playBump() = playIfEnabled(bumpPcm)
    fun playTeleport() = playIfEnabled(teleportPcm)

    fun release() {
        executor.shutdownNow()
    }

    private fun playIfEnabled(pcm: ShortArray) {
        if (isMuted) return
        runCatching {
            executor.execute {
                val byteSize = pcm.size * 2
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
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                runCatching {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep((pcm.size * 1000L / sampleRate) + 25L)
                }
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun synthesizeTone(freqHz: Float, durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 28f).toDouble()).toFloat()
            out[i] = (sin(2.0 * PI * freqHz * t).toFloat() * env * gain * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeDoorClunk(): ShortArray {
        val count = (sampleRate * 0.14f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            phase += 2.0 * PI * (180f - p * 110f) / sampleRate
            val env = exp((-p * 11f).toDouble()).toFloat()
            out[i] = (sin(phase).toFloat() * env * 0.30f * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeHorn(): ShortArray {
        val count = (sampleRate * 0.34f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = if (p < 0.08f) p / 0.08f else if (p > 0.85f) (1f - p) / 0.15f else 1f
            val s1 = sin(2.0 * PI * 370.0 * t).toFloat()
            val s2 = sin(2.0 * PI * 466.16 * t).toFloat()
            val sample = ((s1 + s2) * 0.5f * env * 0.24f).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeSweep(startHz: Float, endHz: Float, durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * p
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(p * PI).toFloat() * exp((-p * 1.4f).toDouble()).toFloat()
            out[i] = (sin(phase).toFloat() * env * gain * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeNoiseSweep(durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var prev = 0f
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val n = Random.nextFloat() * 2f - 1f
            prev = prev * 0.65f + n * 0.35f
            val env = (1f - p) * sin(p * PI).toFloat()
            out[i] = (prev * env * gain * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeArpeggio(freqs: FloatArray, noteDur: Float, gain: Float): ShortArray {
        val perNote = (sampleRate * noteDur).toInt()
        val out = ShortArray(perNote * freqs.size)
        for (nIdx in freqs.indices) {
            val f = freqs[nIdx]
            for (i in 0 until perNote) {
                val t = i.toFloat() / sampleRate
                val env = exp((-t * 16f).toDouble()).toFloat()
                val v = sin(2.0 * PI * f * t).toFloat() * env * gain
                out[nIdx * perNote + i] = (v * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }

    private fun synthesizeCrash(durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var lp = 0f
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            phase += 2.0 * PI * (120f * (1f - p * 0.65f)) / sampleRate
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.6f + noise * 0.4f
            val env = exp((-p * 6.5f).toDouble()).toFloat()
            val sample = (sin(phase).toFloat() * 0.65f + lp * 0.65f) * env * gain
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
