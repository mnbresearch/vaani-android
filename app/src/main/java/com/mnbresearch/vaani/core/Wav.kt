package com.mnbresearch.vaani.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 16-bit mono PCM WAV, the format both speech-to-text APIs accept. */
object Wav {
    fun encode(samples: ShortArray, sampleRate: Int, count: Int = samples.size): ByteArray {
        val dataBytes = count * 2
        val b = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray(Charsets.US_ASCII)).putInt(36 + dataBytes)
        b.put("WAVE".toByteArray(Charsets.US_ASCII))
        b.put("fmt ".toByteArray(Charsets.US_ASCII)).putInt(16)
        b.putShort(1)                       // PCM
        b.putShort(1)                       // mono
        b.putInt(sampleRate)
        b.putInt(sampleRate * 2)            // byte rate
        b.putShort(2)                       // block align
        b.putShort(16)                      // bits per sample
        b.put("data".toByteArray(Charsets.US_ASCII)).putInt(dataBytes)
        for (i in 0 until count) b.putShort(samples[i])
        return b.array()
    }
}

/** Maps raw loudness to the 0…1 range the meters draw. */
object Level {
    /** From PCM samples: RMS in dBFS, -50 dB → 0 and -10 dB → 1. */
    fun fromPcm(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sum = 0.0
        for (i in 0 until count) { val v = samples[i] / 32768.0; sum += v * v }
        val rms = Math.sqrt(sum / count)
        if (rms <= 0.0) return 0f
        val db = 20 * Math.log10(rms)
        return ((db + 50) / 40).toFloat().coerceIn(0f, 1f)
    }

    /**
     * True when some 50 ms stretch of the recording is louder than near-silence (about -46 dBFS).
     * Speech-to-text models tend to invent words ("Thank you.") for silent audio, so a silent
     * recording is never sent.
     */
    fun heardSomething(samples: ShortArray, count: Int, rate: Int = 16_000): Boolean {
        val window = maxOf(1, rate / 20)
        var start = 0
        while (start < count) {
            val end = minOf(count, start + window)
            var sum = 0.0
            for (i in start until end) { val v = samples[i] / 32768.0; sum += v * v }
            if (Math.sqrt(sum / (end - start)) >= SILENCE_RMS) return true
            start = end
        }
        return false
    }

    /** About -46 dBFS. */
    private const val SILENCE_RMS = 0.005

    /** From SpeechRecognizer's onRmsChanged, which reports roughly -2…10 dB. */
    fun fromRecognizerDb(db: Float): Float = ((db + 2f) / 12f).coerceIn(0f, 1f)
}
