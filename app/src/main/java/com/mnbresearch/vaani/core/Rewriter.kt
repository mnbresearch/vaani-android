package com.mnbresearch.vaani.core

/** What to type after a dictation, and why if the AI step was skipped. */
data class Outcome(
    val text: String,
    /** Replace the current selection instead of inserting at the cursor. */
    val replacesSelection: Boolean = false,
    /** Set when the AI step failed and plain text was used instead. */
    val notice: String? = null,
    /** True when the text is Mermaid code from Auto or Diagram & chart, so a preview can be offered. */
    val diagram: Boolean = false,
)

/**
 * The step after speech-to-text: local cleanup, then the optional AI rewrite.
 * A dictation is never lost: if the AI call fails, the cleaned-up words are
 * typed instead. In Edit Mode a failure types nothing, so the spoken
 * instruction never lands on top of the user's selected text.
 */
class Rewriter(
    private val ai: ((system: String, user: String) -> String)?,
    private val options: ProcessingOptions = ProcessingOptions(),
    private val vocabulary: List<String> = emptyList(),
    private val customInstructions: String = "",
    /** Today's date (YYYY-MM-DD), sent with chart requests so a spoken "January 5th" gets the right year. */
    private val today: () -> String = { java.time.LocalDate.now().toString() },
) {
    fun run(transcript: String, style: WritingStyle, selection: String? = null, context: String? = null,
            appName: String? = null): Outcome {
        val plain = TextProcessor.process(transcript, options)
        if (plain.isBlank()) return Outcome("")

        if (!selection.isNullOrEmpty()) {
            val call = ai ?: return Outcome("", notice = "Edit Mode needs an AI key. Your text was left as it was.")
            return try {
                val out = AIPrompt.sanitize(call(AIPrompt.editSystem, AIPrompt.editUser(plain.trim(), selection)), WritingStyle.CLEAN)
                if (out.isEmpty()) Outcome("", notice = "The AI returned nothing. Your text was left as it was.")
                else Outcome(out, replacesSelection = true)
            } catch (e: Exception) {
                Outcome("", notice = (e.message ?: "The AI call failed.") + " Your text was left as it was.")
            }
        }

        if (!style.usesAI) return Outcome(plain)
        val call = ai ?: return Outcome(plain, notice = "Add an API key to use ${style.label}. Typed your plain words.")
        return try {
            val system = AIPrompt.system(style, vocabulary, customInstructions)
            val out = AIPrompt.sanitize(call(system, AIPrompt.user(plain.trim(), context, appName, today.takeIf { style == WritingStyle.FLOWCHART || style == WritingStyle.AUTO }?.invoke())), style)
            if (out.isEmpty()) return Outcome(plain)
            val diagram = (style == WritingStyle.FLOWCHART || style == WritingStyle.AUTO) && AIPrompt.isMermaid(out)
            Outcome(withSpacing(out, style), diagram = diagram)
        } catch (e: Exception) {
            Outcome(plain, notice = (e.message ?: "The AI call failed.") + " Typed your plain words.")
        }
    }

    /**
     * Short styles flow into a sentence, so they get a trailing space;
     * block styles (lists, emails, diagrams) and multi-line results don't.
     */
    private fun withSpacing(text: String, style: WritingStyle): String =
        if (style.isBlock || text.contains('\n') || !options.trailingSpace) text else "$text "
}
