package com.mnbresearch.vaani.core

/**
 * How the dictated text should come out. [EXACT] never leaves the phone;
 * every other style sends the transcript (text only) to the AI provider the
 * user configured. The wording matches the macOS app, so a style behaves the
 * same on both.
 */
enum class WritingStyle(val id: String, val label: String, val emoji: String, val blurb: String) {
    EXACT("exact", "Exact (on-device only)", "🎙️",
        "Your words as spoken, with fillers removed. Nothing leaves the phone."),
    CLEAN("clean", "Clean", "✨",
        "Fixes grammar, spelling and punctuation. Keeps your words and tone."),
    PROFESSIONAL("professional", "Professional", "👔",
        "Clear and polished, for work email and documents."),
    FRIENDLY("friendly", "Friendly", "😊",
        "Warm and relaxed, for chat."),
    GEN_Z("genZ", "Gen Z", "💅",
        "Casual internet voice: lowercase, “ngl”, “lowkey”, “fr”. Same facts."),
    HINGLISH("hinglish", "Hinglish", "🇮🇳",
        "Hindi and English mixed, written in Roman letters, the way you'd text."),
    ENGLISH("english", "Translate to English", "🌐",
        "Translates Hindi, Hinglish or any language into natural English."),
    BULLETS("bullets", "Bullet points", "•",
        "Turns what you said into a tidy bulleted list."),
    EMAIL("email", "Email", "✉️",
        "A complete email with greeting, paragraphs and sign-off."),
    PROMPT("prompt", "AI prompt", "🤖",
        "A clear, structured prompt for ChatGPT, Claude or a coding agent."),
    FLOWCHART("flowchart", "Flowchart", "🔀",
        "Describe a process; get Mermaid flowchart code.");

    val usesAI: Boolean get() = this != EXACT

    /** Short name for the keyboard's style chip. */
    val shortLabel: String
        get() = when (this) {
            EXACT -> "Exact"
            ENGLISH -> "English"
            BULLETS -> "Bullets"
            PROMPT -> "Prompt"
            else -> label
        }

    /** The part of the instructions specific to this style. */
    val instruction: String
        get() = when (this) {
            EXACT, CLEAN ->
                "Lightly clean it up: fix spelling, grammar and punctuation, remove filler words and false starts. Keep the speaker's own words, order, tone and language. Do not rephrase beyond that."
            PROFESSIONAL ->
                "Rewrite it as clear, concise, professional writing suitable for work email or documents. Keep every fact, name, number and request."
            FRIENDLY ->
                "Rewrite it in a warm, friendly, conversational tone for chat. Keep every fact, name, number and request."
            GEN_Z ->
                "Rewrite it in a casual Gen Z texting voice: mostly lowercase, short sentences, and natural slang where it fits " +
                    "(for example \"ngl\", \"lowkey\", \"fr\", \"no cap\", \"it's giving\", \"vibe\", \"bet\"). Don't force slang into every sentence, " +
                    "and use at most two emoji. Keep every fact, name, number, date and request exactly; the meaning must not change."
            HINGLISH ->
                "Rewrite it in natural Hinglish: Hindi and English mixed the way people text in India, written entirely in Roman (Latin) letters, never Devanagari. Keep every fact, name and number."
            ENGLISH ->
                "Translate it into natural, fluent English. If it is already English, just clean it up. Keep every fact, name and number."
            BULLETS ->
                "Turn it into a concise bulleted list using \"- \" at the start of each line. One idea per bullet. Keep every fact, name and number. No heading unless the speaker gave one."
            EMAIL ->
                "Turn it into a complete, well-formatted email: a greeting line, short paragraphs and a sign-off. If the speaker named the recipient or themselves, use those names; otherwise use a neutral greeting and no name. Do not add a subject line. Keep every fact and request."
            PROMPT ->
                "Turn it into a clear, well-structured prompt for an AI assistant or coding agent: state the goal first, then context, constraints and the expected output, using short sections or bullets where helpful. Keep every requirement the speaker gave and add none."
            FLOWCHART ->
                "The speaker is describing a process. Output ONLY Mermaid flowchart code, starting with \"flowchart TD\". " +
                    "Use short node labels in double quotes, e.g. A[\"Receive invoice\"] --> B{\"Approved?\"}. Use {} for decisions " +
                    "with labelled edges like -->|Yes|. Include only steps the speaker described. No code fences, no explanation."
        }

    companion object {
        fun fromId(id: String?): WritingStyle = entries.firstOrNull { it.id == id } ?: EXACT
    }
}
