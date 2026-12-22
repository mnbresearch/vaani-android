package com.mnbresearch.vaani.core

import java.util.regex.Matcher
import java.util.regex.Pattern

/** Whenever [spoken] is heard as a whole phrase, write [written] instead. */
data class Replacement(val spoken: String, val written: String)

/** Saying "insert <trigger>" types [text]. */
data class Snippet(val trigger: String, val text: String)

data class ProcessingOptions(
    val removeFillers: Boolean = true,
    val voiceCommands: Boolean = true,
    val trailingSpace: Boolean = true,
    val replacements: List<Replacement> = emptyList(),
    val snippets: List<Snippet> = emptyList(),
)

/**
 * Turns a raw transcript into the text that gets typed. Pure Kotlin, no
 * Android classes, so it runs in plain JVM unit tests.
 *
 * Order matters and is fixed:
 * 1. "scratch that" deletes the sentence before it,
 * 2. snippets expand,
 * 3. replacements apply,
 * 4. fillers go,
 * 5. spoken commands ("new line", "comma") become characters,
 * 6. spacing and capitalisation are tidied.
 */
object TextProcessor {
    private val fillers = listOf("um", "umm", "uh", "uhh", "uh-huh", "erm", "er", "hmm", "mm")

    /** Longest phrases first, so "new paragraph" wins over "new". */
    private val commands = listOf(
        "new paragraph" to "\n\n", "next paragraph" to "\n\n",
        "new line" to "\n", "next line" to "\n",
        "open bracket" to "(", "close bracket" to ")",
        "question mark" to "?", "exclamation mark" to "!", "exclamation point" to "!",
        "full stop" to ".", "comma" to ",", "colon" to ":", "semicolon" to ";",
    )

    private val scratch = Pattern.compile("[,.!?]?\\s*\\bscratch that\\b[,.!?]?", Pattern.CASE_INSENSITIVE)
    private val fillerRe: Pattern = run {
        val alt = fillers.joinToString("|") { Pattern.quote(it) }
        Pattern.compile("(?<![\\p{L}\\p{N}'-])(?:$alt)(?![\\p{L}\\p{N}'-])[,.]?\\s*",
            Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)
    }

    private val tidyRules = listOf(
        "[ \\t]+" to " ",                          // runs of spaces
        " +([,.;:!?)])" to "$1",                   // no space before punctuation
        "([(]) +" to "$1",                         // no space after an opening bracket
        " *\\n *" to "\n",                         // no spaces around line breaks
        "([,;:])(?=[\\p{L}\\p{N}])" to "$1 ",      // a space after commas etc.
        "([.!?])(?=\\p{Lu})" to "$1 ",             // and after sentence ends before a capital
        "([,.;:])[,.;:]+" to "$1",                 // doubled punctuation left by removals
        "^[,.;: ]+" to "",                         // leading punctuation
    ).map { (p, r) -> Pattern.compile(p) to r }

    fun process(raw: String, options: ProcessingOptions = ProcessingOptions()): String {
        var s = raw.trim()
        if (s.isEmpty()) return ""
        if (options.voiceCommands) s = scratchThat(s)
        for (snip in options.snippets) {
            if (snip.trigger.isNotBlank()) s = replacePhrase("insert " + snip.trigger.trim(), snip.text, s)
        }
        for (r in options.replacements) {
            if (r.spoken.isNotBlank()) s = replacePhrase(r.spoken.trim(), r.written, s)
        }
        if (options.removeFillers) s = fillerRe.matcher(s).replaceAll("")
        if (options.voiceCommands) {
            // Everything but "(" attaches to the word before it, so the space before is absorbed.
            for ((spoken, written) in commands) s = replacePhrase(spoken, written, s, absorbPunctuation = true, absorbSpaceBefore = written != "(")
        }
        s = tidy(s)
        if (options.trailingSpace && s.isNotEmpty() && !s.endsWith("\n")) s += " "
        return s
    }

    /** "Send it Monday. Scratch that. Send it Friday." -> "Send it Friday." */
    internal fun scratchThat(input: String): String {
        var text = input
        while (true) {
            val m = scratch.matcher(text)
            if (!m.find()) break
            val before = text.substring(0, m.start()).trim { it == ' ' || it == '\t' }
            val after = text.substring(m.end())
            // Drop the last sentence of `before`.
            val searchIn = before.dropLast(1)
            val idx = searchIn.indexOfLast { it in ".!?\n" }
            val keep = if (idx >= 0) before.substring(0, idx + 1) else ""
            text = "$keep $after"
        }
        return text
    }

    /**
     * Whole-phrase, case-insensitive replacement that ignores the punctuation
     * the speech engine may have put inside the phrase.
     */
    internal fun replacePhrase(phrase: String, replacement: String, s: String,
                               absorbPunctuation: Boolean = false, absorbSpaceBefore: Boolean = absorbPunctuation): String {
        val words = phrase.split(' ').filter { it.isNotEmpty() }.map { Pattern.quote(it) }
        if (words.isEmpty()) return s
        val body = words.joinToString("[\\s,]+")
        val lead = if (absorbSpaceBefore) "\\s*" else ""
        val tail = if (absorbPunctuation) "[,.]?" else ""
        val re = Pattern.compile("$lead(?<![\\p{L}\\p{N}])$body(?![\\p{L}\\p{N}])$tail",
            Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)
        return re.matcher(s).replaceAll(Matcher.quoteReplacement(replacement))
    }

    /** Spaces, punctuation and capitals. */
    internal fun tidy(s: String): String {
        var t = s
        for ((p, r) in tidyRules) t = p.matcher(t).replaceAll(r)
        return capitalise(t.trim { it == ' ' || it == '\t' })
    }

    /** Capital letter at the start and after . ! ? or a line break. */
    internal fun capitalise(s: String): String {
        val out = StringBuilder(s.length)
        var upNext = true
        for (ch in s) {
            if (upNext && ch.isLetter()) {
                out.append(ch.uppercase())
                upNext = false
                continue
            }
            out.append(ch)
            if (ch in ".!?\n") upNext = true
            else if (!ch.isWhitespace()) upNext = false
        }
        return out.toString()
    }

    /** Parses "spoken = written" lines from the settings screen. */
    fun parsePairs(text: String): List<Pair<String, String>> =
        text.lines().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i <= 0) return@mapNotNull null
            val k = line.substring(0, i).trim()
            val v = line.substring(i + 1).trim().replace("\\n", "\n")
            if (k.isEmpty()) null else k to v
        }
}
