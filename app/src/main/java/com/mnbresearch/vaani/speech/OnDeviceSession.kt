package com.mnbresearch.vaani.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.mnbresearch.vaani.core.Level

/**
 * The phone's own speech recogniser. Asks for offline recognition and, on
 * Android 12+, uses the on-device recogniser when the phone has one.
 *
 * Recognisers stop on their own after a pause. While the button is still
 * held, the session restarts and keeps what was already heard, so a long
 * thought with pauses isn't cut short.
 */
class OnDeviceSession(
    private val context: Context,
    private val language: String,
    private val listener: DictationListener,
) : DictationSession {
    private var recognizer: SpeechRecognizer? = null
    private val heard = StringBuilder()
    private var lastPartial = ""
    private var holding = false
    private var done = false
    private var onDevice = false
    private var lastIntent: Intent? = null

    override fun start() {
        holding = true
        listen()
    }

    private fun listen() {
        recognizer?.destroy()
        val useOnDevice = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val r = if (useOnDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        onDevice = useOnDevice
        r.setRecognitionListener(Callbacks())
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            if (language.isNotBlank()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            if (Build.VERSION.SDK_INT >= 33) putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        }
        lastPartial = ""
        lastIntent = intent
        r.startListening(intent)
    }

    override fun finish() {
        holding = false
        recognizer?.stopListening()
    }

    override fun cancel() {
        holding = false
        done = true
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
    }

    private fun append(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        if (heard.isNotEmpty()) heard.append(' ')
        heard.append(t)
    }

    private fun deliver() {
        if (done) return
        done = true
        recognizer?.destroy()
        recognizer = null
        listener.onFinal(heard.toString())
    }

    private inner class Callbacks : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) = listener.onLevel(Level.fromRecognizerDb(rmsdB))
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
            lastPartial = p
            listener.onPartial((heard.toString() + " " + p).trim())
        }

        override fun onResults(results: Bundle?) {
            append(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: lastPartial)
            if (holding && !done) listen() else deliver()
        }

        override fun onError(error: Int) {
            if (done) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    append(lastPartial)
                    if (holding) listen() else deliver()
                }
                SpeechRecognizer.ERROR_CLIENT -> deliver() // stopListening before any audio
                else -> {
                    append(lastPartial)
                    if (heard.isNotEmpty()) deliver()
                    else {
                        done = true
                        val message = if (requestLanguagePack(error)) {
                            "Downloading this language for offline use. Try again in a minute."
                        } else describe(error)
                        recognizer?.destroy(); recognizer = null
                        listener.onError(message)
                    }
                }
            }
        }
    }

    /**
     * A phone can support on-device recognition but not have the pack for this language yet.
     * From Android 13 the recogniser can be asked to fetch it; that's the system's own download,
     * and Vaani still never falls back to sending audio to a server.
     */
    private fun requestLanguagePack(error: Int): Boolean {
        if (Build.VERSION.SDK_INT < 33 || !onDevice || error != SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) return false
        val r = recognizer ?: return false
        val intent = lastIntent ?: return false
        return try { r.triggerModelDownload(intent); true } catch (_: Exception) { false }
    }

    private fun describe(error: Int) = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Vaani needs microphone access. Open the Vaani app to allow it."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "This language isn't available offline on this phone. Download it in your phone's speech settings."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech recogniser is busy. Try again."
        SpeechRecognizer.ERROR_AUDIO -> "The microphone couldn't be opened."
        else -> if (Build.VERSION.SDK_INT >= 31 && error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
            "This language isn't available for speech recognition on this phone."
        else "Speech recognition failed (code $error)."
    }
}
