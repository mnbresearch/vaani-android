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
    AUTO("auto", "Auto (Vaani decides)", "🪄",
        "Reads what you said and the app you're in, then picks: clean text, a list, an email, or a workflow, timeline, pie chart or mind map."),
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
    /** Kept as "flowchart" so settings saved by older versions still load. */
    FLOWCHART("flowchart", "Diagram & chart", "📊",
        "Describe a process, numbers, a plan or ideas; get the right chart (flowchart, pie, bar, timeline, Gantt, mind map, sequence…) as Mermaid code, with a preview.");

    val usesAI: Boolean get() = this != EXACT

    /** Short name for the keyboard's style chip. */
    val shortLabel: String
        get() = when (this) {
            EXACT -> "Exact"
            ENGLISH -> "English"
            BULLETS -> "Bullets"
            PROMPT -> "Prompt"
            AUTO -> "Auto"
            FLOWCHART -> "Chart"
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
            FLOWCHART -> "Turn it into ONE Mermaid diagram. " + DIAGRAM_GUIDE
            AUTO -> """
                Decide what form the speaker needs, then produce it:
                - A process, workflow, decision or steps with branches -> ONE Mermaid diagram (see below).
                - Numbers that are shares of a whole, values to compare, events over time, a schedule with dates, a conversation between parties, or a brainstorm of related ideas -> ONE Mermaid diagram (see below).
                - Several separate items or tasks -> a bulleted list with "- ".
                - A message to someone in an email app, or that opens with a greeting and asks something -> a complete email with greeting, short paragraphs and sign-off (no subject line, no invented names).
                - Anything else -> the same words, cleaned up: fix spelling, grammar and punctuation, keep the speaker's tone and language.
                If the speaker explicitly asks for a form ("make a pie chart", "as bullets", "write an email"), use that form.
                Only make a diagram when the speaker clearly described something diagram-shaped; when unsure, write clean text.
                Diagram rules: 
            """.trimIndent() + DIAGRAM_GUIDE
        }

    /** Block styles stand on their own lines, so they get no trailing space. */
    val isBlock: Boolean get() = this == BULLETS || this == EMAIL || this == PROMPT || this == FLOWCHART

    companion object {
        /**
         * Which Mermaid diagram fits which kind of content, and the syntax
         * rules that keep it renderable. Never invent numbers or steps.
         */
        val DIAGRAM_GUIDE = """
            Pick the type that fits the content, unless the speaker named one:
            process / workflow / decisions -> "flowchart TD" (nodes like A["Receive invoice"] --> B{"Approved?"}, edges -->|Yes|);
            shares of a whole or percentages -> "pie" (pie title X, then "Label" : number);
            comparing values across categories -> "xychart-beta", exactly like:
              xychart-beta
                  title "Sales by quarter"
                  x-axis [Q1, Q2, Q3]
                  y-axis "Units" 0 --> 100
                  bar [40, 65, 90]
              (the bar line holds only numbers, in x-axis order; the y-axis starts at 0 and ends at or above the largest value);
            events in order over time -> "timeline" (title, then "period : event");
            a plan with dates or durations -> "gantt", exactly like:
              gantt
                  title Website rebuild
                  dateFormat YYYY-MM-DD
                  section Design
                  Wireframes :t1, <start date>, 7d
                  Visual design :t2, after t1, 10d
              (every task has an id; "after" uses an id, never a task name; task names are not quoted; <start date> is the date the speaker said, written YYYY-MM-DD; when they gave no year, use the year from <today>, or the next year if that date has already passed; if no start date was said, start on <today>);
            messages between people or systems -> "sequenceDiagram" (A->>B: text);
            ideas around one topic -> "mindmap" (root((Topic)) with indented children);
            states something moves through -> "stateDiagram-v2".
            Output ONLY the Mermaid code, starting with the diagram keyword. Quote labels that contain punctuation. Use only facts and numbers the speaker said; never invent values, dates or steps. No code fences, no explanation.
        """.trimIndent()

        /** Unknown or missing ids (older or hand-edited settings) fall back to Exact. */
        fun fromId(id: String?): WritingStyle = entries.firstOrNull { it.id == id } ?: EXACT
    }
}
