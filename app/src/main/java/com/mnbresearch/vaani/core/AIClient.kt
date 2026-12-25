package com.mnbresearch.vaani.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID

/** Which API shape a provider speaks. */
enum class ProviderKind(val id: String, val label: String, val defaultBaseUrl: String,
                        val defaultModel: String, val defaultTranscriptionModel: String) {
    /** xAI Grok: Responses API (`POST /v1/responses`) and `POST /v1/stt`. */
    XAI("xai", "xAI Grok", "https://api.grok.com/v1", "grok-4.3", "grok-voice-transcribe-2.0"),

    /** Anything that speaks Chat Completions and `/audio/transcriptions`: OpenAI, Groq, Ollama, LM Studio… */
    OPENAI_COMPATIBLE("openai", "OpenAI-compatible (OpenAI, Groq, Ollama…)",
        "https://api.groq.com/openai/v1", "openai/gpt-oss-120b", "whisper-large-v3");

    companion object {
        fun fromId(id: String?): ProviderKind = entries.firstOrNull { it.id == id } ?: XAI
    }
}

data class ProviderConfig(
    val kind: ProviderKind,
    val apiKey: String,
    val baseUrl: String = kind.defaultBaseUrl,
    val model: String = kind.defaultModel,
    val transcriptionModel: String = kind.defaultTranscriptionModel,
    val timeoutMillis: Int = 20_000,
) {
    companion object {
        /** Blank fields fall back to the provider's defaults. */
        fun of(kind: ProviderKind, apiKey: String, baseUrl: String?, model: String?, transcriptionModel: String?) =
            ProviderConfig(
                kind = kind, apiKey = apiKey,
                baseUrl = baseUrl?.trim().takeUnless { it.isNullOrEmpty() } ?: kind.defaultBaseUrl,
                model = model?.trim().takeUnless { it.isNullOrEmpty() } ?: kind.defaultModel,
                transcriptionModel = transcriptionModel?.trim().takeUnless { it.isNullOrEmpty() } ?: kind.defaultTranscriptionModel,
            )
    }
}

sealed class AIError(message: String) : Exception(message) {
    object MissingKey : AIError("Add an API key in Vaani settings → AI.")
    object BadResponse : AIError("The AI provider sent a reply Vaani couldn't read.")
    object BadUrl : AIError("The API base URL in Vaani settings isn't valid (it must use https).")
    class Timeout(seconds: Int) : AIError("The AI provider didn't answer within $seconds seconds. A faster model may help (for Gemini, a \"flash-lite\" model).")
    class Http(val code: Int, val detail: String) : AIError(
        when (code) {
            401, 403 -> "The API key was rejected ($code). Check it in Vaani settings → AI."
            429 -> "The AI provider is rate-limiting or out of credit (429)."
            else -> "The AI provider returned $code" + if (detail.isEmpty()) "" else ": $detail"
        }
    )
}

/** One HTTP request. Kept tiny so tests can swap in a fake transport. */
data class HttpRequest(val url: String, val headers: Map<String, String>, val body: ByteArray, val timeoutMillis: Int)
data class HttpResponse(val code: Int, val body: ByteArray)

fun interface HttpTransport {
    fun post(request: HttpRequest): HttpResponse
}

/** The real transport, on [HttpURLConnection]. Blocking: call it off the main thread. */
object UrlConnectionTransport : HttpTransport {
    override fun post(request: HttpRequest): HttpResponse {
        val conn = URL(request.url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = request.timeoutMillis
            conn.readTimeout = request.timeoutMillis
            conn.doOutput = true
            conn.useCaches = false
            request.headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.setFixedLengthStreamingMode(request.body.size)
            conn.outputStream.use { it.write(request.body) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            return HttpResponse(code, bytes)
        } catch (e: java.net.SocketTimeoutException) {
            throw AIError.Timeout(request.timeoutMillis / 1000)
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Talks to the provider. Only this class makes network requests, and only
 * when the user has picked an AI style or cloud speech-to-text. Methods are
 * blocking; call them from a background dispatcher.
 */
class AIClient(val config: ProviderConfig, private val transport: HttpTransport = UrlConnectionTransport) {

    fun complete(system: String, user: String): String {
        if (config.apiKey.isBlank()) throw AIError.MissingKey
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", user))
        val (path, body) = when (config.kind) {
            ProviderKind.XAI -> "/responses" to JSONObject()
                .put("model", config.model).put("store", false).put("input", messages)
            ProviderKind.OPENAI_COMPATIBLE -> "/chat/completions" to JSONObject()
                .put("model", config.model).put("temperature", 0.3).put("messages", messages)
        }
        val data = send(path, "application/json", body.toString().toByteArray(Charsets.UTF_8))
        return extractText(String(data, Charsets.UTF_8)) ?: throw AIError.BadResponse
    }

    fun transcribe(wav: ByteArray, language: String?): String {
        if (config.apiKey.isBlank()) throw AIError.MissingKey
        val path = if (config.kind == ProviderKind.XAI) "/stt" else "/audio/transcriptions"
        val fields = mutableListOf("model" to config.transcriptionModel)
        if (!language.isNullOrEmpty()) fields += "language" to language
        if (config.kind == ProviderKind.OPENAI_COMPATIBLE) fields += "response_format" to "json"
        val boundary = "vaani-" + UUID.randomUUID()
        val body = multipart(fields, "file", "speech.wav", "audio/wav", wav, boundary)
        val data = send(path, "multipart/form-data; boundary=$boundary", body)
        val text = try {
            val o = JSONObject(String(data, Charsets.UTF_8))
            if (o.opt("text") is String) o.getString("text") else null
        } catch (e: Exception) { null }
        return text?.trim() ?: throw AIError.BadResponse
    }

    private fun send(path: String, contentType: String, body: ByteArray): ByteArray {
        val url = endpoint(config.baseUrl, path) ?: throw AIError.BadUrl
        val resp = transport.post(
            HttpRequest(
                url = url,
                headers = mapOf("Authorization" to "Bearer ${config.apiKey}", "Content-Type" to contentType),
                body = body,
                timeoutMillis = config.timeoutMillis,
            )
        )
        if (resp.code !in 200..299) throw AIError.Http(resp.code, errorMessage(String(resp.body, Charsets.UTF_8)).take(200))
        return resp.body
    }

    companion object {
        /** Joins base URL and path. Only https, or plain http to this device for a local server. */
        fun endpoint(baseUrl: String, path: String): String? {
            val base = baseUrl.trim().trimEnd('/')
            val uri = try { URI(base + path) } catch (e: Exception) { return null }
            val host = uri.host ?: return null
            val ok = uri.scheme == "https" || (uri.scheme == "http" && host in setOf("localhost", "127.0.0.1"))
            return if (ok) uri.toString() else null
        }

        /** Pulls the reply text out of a Responses API or Chat Completions reply. */
        fun extractText(json: String): String? {
            val o = try { JSONObject(json) } catch (e: Exception) { return null }
            if (o.has("output_text") && o.get("output_text") is String) return o.getString("output_text")
            o.optJSONArray("output")?.let { output ->
                val parts = StringBuilder()
                var found = false
                for (i in 0 until output.length()) {
                    val item = output.optJSONObject(i) ?: continue
                    if (item.optString("type", "message") != "message") continue
                    val content = item.optJSONArray("content") ?: continue
                    for (j in 0 until content.length()) {
                        val part = content.optJSONObject(j) ?: continue
                        val type = part.optString("type", "output_text")
                        if (type != "output_text" && type != "text") continue
                        if (part.has("text")) { parts.append(part.getString("text")); found = true }
                    }
                }
                if (found) return parts.toString()
            }
            val msg = o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            if (msg != null && msg.has("content") && msg.get("content") is String) return msg.getString("content")
            return null
        }

        fun errorMessage(body: String): String = try {
            val o = JSONObject(body)
            when (val e = o.opt("error")) {
                is JSONObject -> e.optString("message", "")
                is String -> e
                else -> ""
            }
        } catch (e: Exception) { "" }

        /** multipart/form-data with the file as the last part (xAI requires that). */
        fun multipart(fields: List<Pair<String, String>>, fileField: String, fileName: String,
                      mime: String, file: ByteArray, boundary: String): ByteArray {
            val out = ByteArrayOutputStream()
            fun add(s: String) = out.write(s.toByteArray(Charsets.UTF_8))
            for ((k, v) in fields) add("--$boundary\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n")
            add("--$boundary\r\nContent-Disposition: form-data; name=\"$fileField\"; filename=\"$fileName\"\r\nContent-Type: $mime\r\n\r\n")
            out.write(file)
            add("\r\n--$boundary--\r\n")
            return out.toByteArray()
        }
    }
}
