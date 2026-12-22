package com.mnbresearch.vaani.core

/**
 * Fonts Vaani can use for its own screens: the keyboard, the island and
 * diagram previews. Each id is one of Android's built-in font family names,
 * which every phone resolves to a font it ships with (the exact design can
 * differ between phone makers). No font files are bundled.
 *
 * A keyboard sends plain text, so these fonts never change how the text
 * looks inside other apps.
 */
object Typography {
    data class Choice(val id: String, val label: String, val css: String)

    const val DEFAULT = "sans-serif"

    val curated = listOf(
        Choice("sans-serif", "Sans (phone default)", "system-ui, sans-serif"),
        Choice("sans-serif-medium", "Sans medium", "system-ui, sans-serif"),
        Choice("sans-serif-condensed", "Sans condensed", "'sans-serif-condensed', system-ui, sans-serif"),
        Choice("serif", "Serif", "serif"),
        Choice("monospace", "Monospace", "monospace"),
        Choice("serif-monospace", "Typewriter", "'serif-monospace', monospace"),
        Choice("casual", "Casual", "'casual', cursive, sans-serif"),
        Choice("cursive", "Cursive", "cursive"),
        Choice("sans-serif-smallcaps", "Small caps", "'sans-serif-smallcaps', sans-serif"),
    )

    /** Unknown ids (older or hand-edited settings) fall back to the default. */
    fun resolve(id: String?): Choice = curated.firstOrNull { it.id == id } ?: curated.first()

    /** A CSS font-family list for the diagram preview. Only curated ids are ever used. */
    fun cssStack(id: String?): String = resolve(id).css
}

/** How diagrams are drawn in the preview. */
enum class DiagramTheme(val id: String, val label: String) {
    VAANI("vaani", "Vaani (saffron and violet)"),
    CLASSIC("classic", "Classic"),
    DARK("dark", "Dark"),
    FOREST("forest", "Forest"),
    NEUTRAL("neutral", "Neutral");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: VAANI
    }
}

/** The look of a diagram preview. */
data class DiagramLook(
    val theme: DiagramTheme = DiagramTheme.VAANI,
    val fontId: String = Typography.DEFAULT,
    val handDrawn: Boolean = false,
)
