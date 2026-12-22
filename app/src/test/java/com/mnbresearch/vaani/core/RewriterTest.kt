package com.mnbresearch.vaani.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RewriterTest {
    @Test fun exactNeverCallsTheAI() {
        var calls = 0
        val r = Rewriter({ _, _ -> calls++; "nope" })
        assertEquals(Outcome("So the report is ready. "), r.run("um so the report is ready.", WritingStyle.EXACT))
        assertEquals(0, calls)
    }

    @Test fun aiStyleUsesTheRewriteAndSanitizesIt() {
        var system = ""; var user = ""
        val r = Rewriter({ s, u -> system = s; user = u; "Here's the text:\n\"ngl the report is ready fr\"" },
            vocabulary = listOf("MNB"))
        val out = r.run("the report is ready", WritingStyle.GEN_Z, context = "earlier")
        assertEquals("ngl the report is ready fr ", out.text)
        assertNull(out.notice)
        assertTrue(system.contains("Gen Z texting voice"))
        assertTrue(system.contains("MNB"))
        assertTrue(user.contains("<transcript>\nThe report is ready\n</transcript>"))
        assertTrue(user.contains("earlier"))
    }

    @Test fun aiFailureTypesThePlainWords() {
        val r = Rewriter({ _, _ -> throw AIError.Http(503, "down") })
        val out = r.run("please review it by friday", WritingStyle.PROFESSIONAL)
        assertEquals("Please review it by friday ", out.text)
        assertNotNull(out.notice)
        assertTrue(out.notice!!.contains("503"))
    }

    @Test fun noKeyTypesThePlainWords() {
        val out = Rewriter(null).run("hello", WritingStyle.EMAIL)
        assertEquals("Hello ", out.text)
        assertTrue(out.notice!!.contains("API key"))
    }

    @Test fun emptyAIReplyFallsBackToPlainWords() {
        assertEquals("Hello ", Rewriter({ _, _ -> "EMPTY" }).run("hello", WritingStyle.CLEAN).text)
    }

    @Test fun flowchartGetsNoTrailingSpace() {
        val out = Rewriter({ _, _ -> "flowchart TD\n  A --> B" }).run("first a then b", WritingStyle.FLOWCHART)
        assertEquals("flowchart TD\n  A --> B", out.text)
    }

    @Test fun editModeReplacesSelection() {
        var user = ""
        val out = Rewriter({ _, u -> user = u; "Short." }).run("make this shorter", WritingStyle.EXACT, selection = "A very long sentence.")
        assertEquals(Outcome("Short.", replacesSelection = true), out)
        assertTrue(user.contains("<instruction>\nMake this shorter\n</instruction>"))
        assertTrue(user.contains("<selection>\nA very long sentence.\n</selection>"))
    }

    @Test fun editModeFailureNeverTypesTheInstruction() {
        val out = Rewriter({ _, _ -> throw RuntimeException("offline") }).run("make this shorter", WritingStyle.CLEAN, selection = "Keep me")
        assertEquals("", out.text)
        assertTrue(out.notice!!.contains("left as it was"))
    }

    @Test fun silenceTypesNothing() {
        assertEquals(Outcome(""), Rewriter({ _, _ -> "x" }).run("  um  ", WritingStyle.GEN_Z))
    }
}
