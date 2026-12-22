package com.mnbresearch.vaani.settings

import android.content.Context
import com.mnbresearch.vaani.core.DiagramLook
import com.mnbresearch.vaani.core.DiagramTheme
import com.mnbresearch.vaani.core.ProcessingOptions
import com.mnbresearch.vaani.core.ProviderConfig
import com.mnbresearch.vaani.core.ProviderKind
import com.mnbresearch.vaani.core.Replacement
import com.mnbresearch.vaani.core.Snippet
import com.mnbresearch.vaani.core.TextProcessor
import com.mnbresearch.vaani.core.Typography
import com.mnbresearch.vaani.core.WritingStyle

enum class SpeechSource(val id: String, val label: String) {
    ON_DEVICE("device", "On this phone"),
    AI_PROVIDER("provider", "AI provider (sends audio)");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: ON_DEVICE
    }
}

/** Every setting except the API key, which lives in [KeyVault]. */
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("vaani_settings", Context.MODE_PRIVATE)

    var style: WritingStyle
        get() = WritingStyle.fromId(p.getString("style", null))
        set(v) = p.edit().putString("style", v.id).apply()

    var speechSource: SpeechSource
        get() = SpeechSource.fromId(p.getString("speech", null))
        set(v) = p.edit().putString("speech", v.id).apply()

    /** BCP-47 tag such as "en-IN" or "hi-IN". Blank means the phone's language. */
    var language: String
        get() = p.getString("language", "") ?: ""
        set(v) = p.edit().putString("language", v.trim()).apply()

    var provider: ProviderKind
        get() = ProviderKind.fromId(p.getString("provider", null))
        set(v) = p.edit().putString("provider", v.id).apply()

    var baseUrl by str("baseUrl")
    var model by str("model")
    var transcriptionModel by str("sttModel")
    var vocabulary by str("vocabulary")
    var customInstructions by str("custom")
    var replacements by str("replacements")
    var snippets by str("snippets")

    var removeFillers by bool("fillers", true)
    var voiceCommands by bool("commands", true)
    var trailingSpace by bool("trailingSpace", true)
    /** Send up to 1,200 characters before the cursor with AI styles. Off by default. */
    var useContext by bool("context", false)
    var notchIndicator by bool("notch", true)
    var haptics by bool("haptics", true)

    // Look. Missing or unknown values (older settings) fall back to the defaults.
    /** Font for the keyboard and the island. Doesn't affect the text typed into other apps. */
    var uiFont: String
        get() = Typography.resolve(p.getString("uiFont", null)).id
        set(v) = p.edit().putString("uiFont", v).apply()
    var diagramFont: String
        get() = Typography.resolve(p.getString("diagramFont", null)).id
        set(v) = p.edit().putString("diagramFont", v).apply()
    var diagramTheme: DiagramTheme
        get() = DiagramTheme.fromId(p.getString("diagramTheme", null))
        set(v) = p.edit().putString("diagramTheme", v.id).apply()
    var handDrawn by bool("handDrawn", false)
    /** Last diagram typed, for the keyboard's Preview button. */
    var lastDiagram by str("lastDiagram")

    fun diagramLook() = DiagramLook(diagramTheme, diagramFont, handDrawn)

    fun processing() = ProcessingOptions(
        removeFillers = removeFillers,
        voiceCommands = voiceCommands,
        trailingSpace = trailingSpace,
        replacements = TextProcessor.parsePairs(replacements).map { Replacement(it.first, it.second) },
        snippets = TextProcessor.parsePairs(snippets).map { Snippet(it.first, it.second) },
    )

    fun vocabularyList() = vocabulary.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun providerConfig(apiKey: String) = ProviderConfig.of(provider, apiKey, baseUrl, model, transcriptionModel)

    private fun str(key: String) = object : kotlin.properties.ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>) = p.getString(key, "") ?: ""
        override fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: String) =
            p.edit().putString(key, value).apply()
    }

    private fun bool(key: String, default: Boolean) = object : kotlin.properties.ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>) = p.getBoolean(key, default)
        override fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: Boolean) =
            p.edit().putBoolean(key, value).apply()
    }
}
