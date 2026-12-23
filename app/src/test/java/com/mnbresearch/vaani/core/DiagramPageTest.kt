package com.mnbresearch.vaani.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagramPageTest {
    @Test fun pageIsPinnedAndLockedDown() {
        val html = DiagramPage.html("pie\n\"A\" : 1")
        assertTrue(html.contains("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; script-src 'unsafe-inline' https://cdn.jsdelivr.net;"))
        assertTrue(html.contains("src=\"https://cdn.jsdelivr.net/npm/mermaid@13.0.0/dist/mermaid.min.js\""))
        assertTrue(html.contains("integrity=\"sha384-TxQHtmX41zT7+Usuq2Lc2q3Scx8O5jnvSSzQp9Gc4i6ikEsihcZ8gi3eLehP3b5F\""))
        assertTrue(html.contains("crossorigin=\"anonymous\""))
        assertTrue(html.contains("\"securityLevel\":\"strict\""))
        assertFalse(html.contains("connect-src"))
    }

    @Test fun onlyThePinnedScriptAndThePageItselfMayLoad() {
        assertTrue(DiagramPage.allowsRequest(DiagramPage.MERMAID_URL))
        assertTrue(DiagramPage.allowsRequest("data:text/html;charset=utf-8;base64,PGh0bWw+"))
        assertFalse(DiagramPage.allowsRequest("https://cdn.jsdelivr.net/npm/mermaid@latest/dist/mermaid.min.js"))
        assertFalse(DiagramPage.allowsRequest("https://vaani.local/favicon.ico"))
        assertFalse(DiagramPage.allowsRequest("https://example.com/?leak=1"))
        assertFalse(DiagramPage.allowsRequest("file:///sdcard/secret.txt"))
    }

    @Test fun diagramCodeCannotEscapeTheScript() {
        val evil = "flowchart TD\nA[\"</script><script>alert(1)</script>\"] --> B"
        val html = DiagramPage.html(evil)
        assertFalse(html.contains("</script><script>alert(1)"))
        assertTrue(html.contains("<\\/script>"))
        // Only the page's own two closing script tags remain.
        assertEquals(2, Regex("</script>").findAll(html).count())
    }

    @Test fun themesAndLook() {
        val vaani = DiagramPage.config(DiagramLook(), dark = false)
        assertEquals("base", vaani.getString("theme"))
        val vars = vaani.getJSONObject("themeVariables")
        assertEquals("#FF9A3D", vars.getString("pie1"))
        assertEquals("#FFFFFF", vars.getString("background"))
        assertEquals("#17121F", DiagramPage.config(DiagramLook(), dark = true).getJSONObject("themeVariables").getString("background"))
        assertEquals("system-ui, sans-serif", vars.getString("fontFamily"))
        assertFalse(vaani.has("look"))
        assertEquals("default", DiagramPage.config(DiagramLook(DiagramTheme.CLASSIC), false).getString("theme"))
        assertEquals("dark", DiagramPage.config(DiagramLook(DiagramTheme.CLASSIC), true).getString("theme"))
        assertEquals("forest", DiagramPage.config(DiagramLook(DiagramTheme.FOREST), false).getString("theme"))
        assertEquals("neutral", DiagramPage.config(DiagramLook(DiagramTheme.NEUTRAL), false).getString("theme"))
        val hand = DiagramPage.config(DiagramLook(DiagramTheme.DARK, "serif", handDrawn = true), false)
        assertEquals("handDrawn", hand.getString("look"))
        assertEquals("serif", hand.getJSONObject("themeVariables").getString("fontFamily"))
        assertTrue(DiagramPage.html("pie\n\"A\" : 1", DiagramLook(DiagramTheme.DARK)).contains("background: #1e1e24"))
        assertTrue(AIPrompt.isMermaid(DiagramPage.sample))
    }
}

class TypographyTest {
    @Test fun curatedFontsAreAndroidFamiliesWithSafeCss() {
        val ids = Typography.curated.map { it.id }
        assertEquals(ids.toSet().size, ids.size)
        assertEquals(Typography.DEFAULT, ids.first())
        for (c in Typography.curated) {
            assertTrue(c.id, c.id.matches(Regex("[a-z-]+")))
            assertFalse(c.css, c.css.contains(Regex("[;<>\"{}\\\\]")))
        }
    }

    @Test fun unknownOrOldValuesFallBack() {
        assertEquals(Typography.DEFAULT, Typography.resolve(null).id)
        assertEquals(Typography.DEFAULT, Typography.resolve("system-rounded").id) // a Mac id
        assertEquals("system-ui, sans-serif", Typography.cssStack("'; } body { color: red"))
        assertEquals("serif", Typography.cssStack("serif"))
        assertEquals(DiagramTheme.VAANI, DiagramTheme.fromId(null))
        assertEquals(DiagramTheme.VAANI, DiagramTheme.fromId("sepia"))
        assertEquals(DiagramTheme.FOREST, DiagramTheme.fromId("forest"))
    }
}
