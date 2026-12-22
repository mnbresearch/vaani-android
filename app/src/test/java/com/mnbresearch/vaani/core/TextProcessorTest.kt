package com.mnbresearch.vaani.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TextProcessorTest {
    private val noSpace = ProcessingOptions(trailingSpace = false)
    private fun p(s: String, o: ProcessingOptions = noSpace) = TextProcessor.process(s, o)

    @Test fun removesFillersButNotWordsThatContainThem() {
        assertEquals("So I think, we should ship it.", p("um so I think, uh, we should ship it."))
        assertEquals("Let's go.", p("Hmm. Let's go."))
        assertEquals("The umbrella and the hummus are here", p("the umbrella and the hummus are here"))
        assertEquals("", p("er... um"))
    }

    @Test fun spokenCommandsBecomeCharacters() {
        assertEquals("Hello, world.", p("hello comma world full stop"))
        assertEquals("Dear team,\n\nThanks for the update.\nMridul",
            p("Dear team, new paragraph thanks for the update. new line Mridul"))
        assertEquals("Is it ready?", p("is it ready question mark"))
        assertEquals("Call (me) now", p("call open bracket me close bracket now"))
    }

    @Test fun scratchThatDeletesThePreviousSentence() {
        assertEquals("Send it on Friday.", p("Send it on Monday. Scratch that. Send it on Friday."))
        assertEquals("Call me. Send it Friday.", p("Call me. Send it Monday, scratch that, send it Friday."))
    }

    @Test fun replacementsAreWholePhraseAndCaseInsensitive() {
        val o = noSpace.copy(replacements = listOf(
            Replacement("m n b research", "MNB Research"), Replacement("nyaya ai", "NyayaAI")))
        assertEquals("I work at MNB Research on NyayaAI.", p("I work at M N B Research on Nyaya AI.", o))
        assertEquals("Summnb research", p("summnb research", o))
    }

    @Test fun replacementWithSpecialCharactersIsLiteral() {
        val o = noSpace.copy(replacements = listOf(Replacement("dollar sign", "$1 \\n")))
        assertEquals("Type $1 \\n", p("type dollar sign", o))
    }

    @Test fun snippetsExpand() {
        val o = noSpace.copy(snippets = listOf(Snippet("signature", "Best,\nMridul")))
        assertEquals("Thanks for the call. Best,\nMridul", p("Thanks for the call. insert signature", o))
    }

    @Test fun trailingSpaceAndEmptyInput() {
        assertEquals("Hello ", TextProcessor.process("hello"))
        assertEquals("Hello\n", TextProcessor.process("hello new line"))
        assertEquals("", TextProcessor.process("   "))
    }

    @Test fun featuresCanBeSwitchedOff() {
        val o = noSpace.copy(removeFillers = false, voiceCommands = false)
        assertEquals("Um send a comma", p("um send a comma", o))
    }

    @Test fun worksWithHindiInRomanAndDevanagari() {
        assertEquals("Kal milte hain, theek hai?", p("um kal milte hain comma theek hai question mark"))
        assertEquals("नमस्ते दोस्तों", p("नमस्ते दोस्तों"))
    }

    @Test fun parsesSettingsPairs() {
        val pairs = TextProcessor.parsePairs("nyaya ai = NyayaAI\n\nbroken line\nsignature = Best,\\nMe\n = empty")
        assertEquals(listOf("nyaya ai" to "NyayaAI", "signature" to "Best,\nMe"), pairs)
    }
}
