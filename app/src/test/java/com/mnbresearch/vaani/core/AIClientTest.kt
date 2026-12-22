package com.mnbresearch.vaani.core

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** A fake HTTP layer: records what was sent and replies with a canned response. */
private class FakeTransport(var code: Int = 200, var reply: String = "{}") : HttpTransport {
    val sent = mutableListOf<HttpRequest>()
    override fun post(request: HttpRequest): HttpResponse {
        sent += request
        return HttpResponse(code, reply.toByteArray())
    }
    val last get() = sent.last()
    val lastJson get() = JSONObject(String(last.body))
}

class AIClientTest {
    private fun xai(t: HttpTransport, key: String = "test-key") = AIClient(ProviderConfig(ProviderKind.XAI, key), t)
    private fun openai(t: HttpTransport) = AIClient(ProviderConfig(ProviderKind.OPENAI_COMPATIBLE, "test-key"), t)

    @Test fun xaiDefaults() {
        val c = ProviderConfig.of(ProviderKind.XAI, "k", "", " ", null)
        assertEquals("https://api.grok.com/v1", c.baseUrl)
        assertEquals("grok-4.3", c.model)
        assertEquals("grok-voice-transcribe-2.0", c.transcriptionModel)
        assertEquals("grok-4.7", ProviderConfig.of(ProviderKind.XAI, "k", null, " grok-4.7 ", null).model)
    }

    @Test fun xaiUsesTheResponsesApi() {
        val t = FakeTransport(reply = """{"output":[{"type":"reasoning"},{"type":"message","content":[{"type":"output_text","text":"Hi "},{"type":"output_text","text":"there"}]}]}""")
        val out = xai(t).complete("SYS", "USER")
        assertEquals("Hi there", out)
        assertEquals("https://api.grok.com/v1/responses", t.last.url)
        assertEquals("Bearer test-key", t.last.headers["Authorization"])
        assertEquals("application/json", t.last.headers["Content-Type"])
        val body = t.lastJson
        assertEquals("grok-4.3", body.getString("model"))
        assertFalse(body.getBoolean("store"))
        val input = body.getJSONArray("input")
        assertEquals("system", input.getJSONObject(0).getString("role"))
        assertEquals("SYS", input.getJSONObject(0).getString("content"))
        assertEquals("USER", input.getJSONObject(1).getString("content"))
    }

    @Test fun openAICompatibleUsesChatCompletions() {
        val t = FakeTransport(reply = """{"choices":[{"message":{"role":"assistant","content":"Done."}}]}""")
        assertEquals("Done.", openai(t).complete("S", "U"))
        assertEquals("https://api.groq.com/openai/v1/chat/completions", t.last.url)
        val body = t.lastJson
        assertEquals("llama-3.3-70b-versatile", body.getString("model"))
        assertEquals(0.3, body.getDouble("temperature"), 1e-9)
        assertEquals(2, body.getJSONArray("messages").length())
    }

    @Test fun extractTextHandlesEachShape() {
        assertEquals("direct", AIClient.extractText("""{"output_text":"direct"}"""))
        assertEquals("t", AIClient.extractText("""{"output":[{"content":[{"type":"text","text":"t"}]}]}"""))
        assertNull(AIClient.extractText("""{"output":[]}"""))
        assertNull(AIClient.extractText("not json"))
    }

    @Test fun missingKeyNeverTouchesTheNetwork() {
        val t = FakeTransport()
        try { xai(t, key = " ").complete("s", "u"); fail() } catch (e: AIError.MissingKey) {}
        try { xai(t, key = "").transcribe(ByteArray(4), "en"); fail() } catch (e: AIError.MissingKey) {}
        assertTrue(t.sent.isEmpty())
    }

    @Test fun plainHttpIsRefusedExceptToThisDevice() {
        assertNull(AIClient.endpoint("http://example.com/v1", "/responses"))
        assertNull(AIClient.endpoint("not a url", "/responses"))
        assertEquals("http://localhost:11434/v1/chat/completions", AIClient.endpoint("http://localhost:11434/v1/", "/chat/completions"))
        val t = FakeTransport()
        val c = AIClient(ProviderConfig(ProviderKind.OPENAI_COMPATIBLE, "k", baseUrl = "http://example.com/v1"), t)
        try { c.complete("s", "u"); fail() } catch (e: AIError.BadUrl) {}
        assertTrue(t.sent.isEmpty())
    }

    @Test fun httpErrorsCarryAReadableMessage() {
        val t = FakeTransport(401, """{"error":{"message":"bad key"}}""")
        try { xai(t).complete("s", "u"); fail() } catch (e: AIError.Http) {
            assertEquals(401, e.code)
            assertTrue(e.message!!.contains("rejected"))
        }
        t.code = 500; t.reply = """{"error":"server sad"}"""
        try { xai(t).complete("s", "u"); fail() } catch (e: AIError.Http) {
            assertEquals("The AI provider returned 500: server sad", e.message)
        }
        t.code = 429; t.reply = ""
        try { xai(t).complete("s", "u"); fail() } catch (e: AIError.Http) { assertTrue(e.message!!.contains("429")) }
        t.code = 200; t.reply = """{"nothing":true}"""
        try { xai(t).complete("s", "u"); fail() } catch (e: AIError.BadResponse) {}
    }

    @Test fun xaiSpeechToTextSendsMultipartWithFileLast() {
        val t = FakeTransport(reply = """{"text":"  namaste duniya \n"}""")
        val wav = byteArrayOf(1, 2, 3, 4)
        assertEquals("namaste duniya", xai(t).transcribe(wav, "hi"))
        assertEquals("https://api.grok.com/v1/stt", t.last.url)
        val ct = t.last.headers["Content-Type"]!!
        assertTrue(ct.startsWith("multipart/form-data; boundary="))
        val boundary = ct.substringAfter("boundary=")
        val body = String(t.last.body, Charsets.ISO_8859_1)
        assertTrue(body.contains("name=\"model\"\r\n\r\ngrok-voice-transcribe-2.0\r\n"))
        assertTrue(body.contains("name=\"language\"\r\n\r\nhi\r\n"))
        assertFalse(body.contains("response_format"))
        // The file is the last part.
        val fileAt = body.indexOf("name=\"file\"; filename=\"speech.wav\"")
        assertTrue(fileAt > body.indexOf("name=\"model\""))
        assertTrue(fileAt > body.indexOf("name=\"language\""))
        assertTrue(body.endsWith("\r\n--$boundary--\r\n"))
        assertEquals(-1, body.indexOf("Content-Disposition", fileAt))
    }

    @Test fun openAITranscriptionPath() {
        val t = FakeTransport(reply = """{"text":"hello"}""")
        assertEquals("hello", openai(t).transcribe(ByteArray(2), null))
        assertEquals("https://api.groq.com/openai/v1/audio/transcriptions", t.last.url)
        val body = String(t.last.body, Charsets.ISO_8859_1)
        assertTrue(body.contains("whisper-large-v3"))
        assertTrue(body.contains("name=\"response_format\"\r\n\r\njson"))
        assertFalse(body.contains("name=\"language\""))
    }

    @Test fun multipartKeepsFileBytesExact() {
        val file = byteArrayOf(0, -1, 13, 10, 127)
        val body = AIClient.multipart(listOf("a" to "b"), "file", "x.wav", "audio/wav", file, "B")
        val head = "--B\r\nContent-Disposition: form-data; name=\"a\"\r\n\r\nb\r\n--B\r\nContent-Disposition: form-data; name=\"file\"; filename=\"x.wav\"\r\nContent-Type: audio/wav\r\n\r\n".toByteArray()
        assertArrayEquals(head + file + "\r\n--B--\r\n".toByteArray(), body)
    }
}
