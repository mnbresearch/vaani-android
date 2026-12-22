package com.mnbresearch.vaani.speech

/** Callbacks from a speech session, always delivered on the main thread. */
interface DictationListener {
    /** Loudness from 0 to 1, for the meters. */
    fun onLevel(level: Float)
    /** Text heard so far, when the engine offers it. */
    fun onPartial(text: String) {}
    /** The final transcript. Empty if nothing was heard. */
    fun onFinal(text: String)
    fun onError(message: String)
}

/** One hold-to-talk recording. [start] on press, [finish] on release. */
interface DictationSession {
    fun start()
    fun finish()
    fun cancel()
}
