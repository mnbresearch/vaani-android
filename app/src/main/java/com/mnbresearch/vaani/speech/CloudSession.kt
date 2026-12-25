package com.mnbresearch.vaani.speech

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.mnbresearch.vaani.core.AIClient
import com.mnbresearch.vaani.core.Level
import com.mnbresearch.vaani.core.Wav
import kotlin.concurrent.thread

/**
 * Records 16 kHz mono audio while the button is held, then sends it to the
 * provider's speech-to-text. Only used when the user picks the AI provider
 * for speech in settings. Audio stays in memory and is never written to disk.
 */
class CloudSession(
    private val client: AIClient,
    language: String,
    private val listener: DictationListener,
) : DictationSession {
    private val main = Handler(Looper.getMainLooper())
    /** The APIs want a language code like "en" or "hi". */
    private val languageCode = language.substringBefore('-').ifBlank { null }
    @Volatile private var recording = false
    @Volatile private var cancelled = false

    @SuppressLint("MissingPermission") // checked by the keyboard before a session starts
    override fun start() {
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE / 5 * 2))
        } catch (e: Exception) { null }
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            rec?.release()
            listener.onError("The microphone couldn't be opened.")
            return
        }
        recording = true
        thread(name = "vaani-record") {
            var all = ShortArray(RATE * 10)
            var n = 0
            val chunk = ShortArray(RATE / 20) // 50 ms
            rec.startRecording()
            while (recording && n < MAX_SAMPLES) {
                val got = rec.read(chunk, 0, minOf(chunk.size, MAX_SAMPLES - n))
                if (got <= 0) continue
                if (n + got > all.size) all = all.copyOf(minOf(MAX_SAMPLES, all.size * 2))
                System.arraycopy(chunk, 0, all, n, got)
                n += got
                val level = Level.fromPcm(chunk, got)
                main.post { listener.onLevel(level) }
            }
            rec.stop()
            rec.release()
            if (cancelled) return@thread
            if (n < RATE / 4 || !Level.heardSomething(all, n, RATE)) { main.post { listener.onFinal("") }; return@thread }
            try {
                val text = client.transcribe(Wav.encode(all, RATE, n), languageCode)
                main.post { if (!cancelled) listener.onFinal(text) }
            } catch (e: Exception) {
                main.post { if (!cancelled) listener.onError(e.message ?: "Cloud speech-to-text failed.") }
            }
        }
    }

    override fun finish() { recording = false }

    override fun cancel() { cancelled = true; recording = false }

    private companion object {
        const val RATE = 16_000
        /** About 10 minutes; longer recordings are cut, not sent unbounded. */
        const val MAX_SAMPLES = RATE * 600
    }
}
