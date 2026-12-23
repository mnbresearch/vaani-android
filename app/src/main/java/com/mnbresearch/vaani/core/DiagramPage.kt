package com.mnbresearch.vaani.core

import org.json.JSONObject

/**
 * Builds the HTML page that draws a Mermaid diagram in a WebView.
 *
 * Mermaid is loaded from jsDelivr, pinned to one version with a Subresource
 * Integrity hash, so a changed file is refused. A Content Security Policy
 * allows no other network source, and Mermaid runs with
 * `securityLevel: 'strict'`. The diagram code is embedded as a JSON string,
 * so it can't break out of the script.
 */
object DiagramPage {
    const val MERMAID_URL = "https://cdn.jsdelivr.net/npm/mermaid@13.0.0/dist/mermaid.min.js"
    const val MERMAID_SRI = "sha384-TxQHtmX41zT7+Usuq2Lc2q3Scx8O5jnvSSzQp9Gc4i6ikEsihcZ8gi3eLehP3b5F"

    /**
     * The only requests the preview may make: the pinned Mermaid script, and `data:` URLs
     * (the WebView hands the page itself over as one). Nothing else reaches the network.
     */
    fun allowsRequest(url: String): Boolean =
        url == MERMAID_URL || url.startsWith("data:", ignoreCase = true)
    const val CSP = "default-src 'none'; script-src 'unsafe-inline' https://cdn.jsdelivr.net; style-src 'unsafe-inline'; img-src data:;"

    val sample = """
        flowchart TD
          A["Speak your idea"] --> B{"Vaani style"}
          B -->|Auto| C["Picks the form"]
          B -->|Diagram & chart| D["Flowchart, pie, timeline…"]
          C --> E["Typed into your app"]
          D --> E
    """.trimIndent()

    /** Mermaid settings for a look. The Vaani theme uses the app's saffron-to-violet palette. */
    fun config(look: DiagramLook, dark: Boolean): JSONObject {
        val cfg = JSONObject().put("startOnLoad", false).put("securityLevel", "strict")
        val vars = JSONObject().put("fontFamily", Typography.cssStack(look.fontId)).put("fontSize", "15px")
        when (look.theme) {
            DiagramTheme.VAANI -> {
                cfg.put("theme", "base")
                val ink = if (dark) "#F4F1FF" else "#2B2140"
                val bg = if (dark) "#17121F" else "#FFFFFF"
                mapOf(
                    "background" to bg,
                    "primaryColor" to (if (dark) "#3A2A52" else "#FFF1E6"), "primaryBorderColor" to "#F08A3C", "primaryTextColor" to ink,
                    "secondaryColor" to (if (dark) "#2C2340" else "#F1ECFF"), "tertiaryColor" to (if (dark) "#241C33" else "#FFF8F1"),
                    "lineColor" to "#8C6BFF", "textColor" to ink, "titleColor" to ink, "edgeLabelBackground" to bg,
                    "pie1" to "#FF9A3D", "pie2" to "#F25C8A", "pie3" to "#8C6BFF", "pie4" to "#3FB6A8",
                    "pie5" to "#FFC857", "pie6" to "#5B8DEF", "pie7" to "#C774E8",
                    "pieStrokeColor" to bg, "pieOuterStrokeColor" to bg, "pieOuterStrokeWidth" to "3px",
                    "taskBkgColor" to "#FFC79A", "taskBorderColor" to "#F08A3C", "taskTextColor" to "#2B2140",
                    "activeTaskBkgColor" to "#C9B8FF", "activeTaskBorderColor" to "#8C6BFF",
                    "doneTaskBkgColor" to "#BFE6DF", "doneTaskBorderColor" to "#3FB6A8",
                    "sectionBkgColor" to (if (dark) "#2C2340" else "#FFF5EC"), "sectionBkgColor2" to (if (dark) "#241C33" else "#F6F2FF"),
                    "gridColor" to (if (dark) "#3A2F4D" else "#E9E2F5"), "todayLineColor" to "#F25C8A",
                    "cScale0" to "#FF9A3D", "cScale1" to "#F25C8A", "cScale2" to "#8C6BFF", "cScale3" to "#3FB6A8",
                    "cScale4" to "#FFC857", "cScale5" to "#5B8DEF",
                ).forEach { (k, v) -> vars.put(k, v) }
                vars.put("xyChart", JSONObject().put("plotColorPalette", "#FF9A3D, #F25C8A, #8C6BFF, #3FB6A8"))
            }
            DiagramTheme.CLASSIC -> cfg.put("theme", if (dark) "dark" else "default")
            DiagramTheme.DARK -> cfg.put("theme", "dark")
            DiagramTheme.FOREST -> cfg.put("theme", "forest")
            DiagramTheme.NEUTRAL -> cfg.put("theme", "neutral")
        }
        cfg.put("themeVariables", vars)
        if (look.handDrawn) cfg.put("look", "handDrawn")
        return cfg
    }

    fun html(code: String, look: DiagramLook = DiagramLook(), dark: Boolean = false): String {
        // JSONObject.quote escapes "/" too, so "</script>" inside the code stays inert.
        val json = JSONObject.quote(code)
        val pageDark = dark || look.theme == DiagramTheme.DARK
        val bg = if (pageDark) "#1e1e24" else "#ffffff"
        val ink = if (pageDark) "#eeeeee" else "#222222"
        return """
<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="$CSP">
<style>
  body { margin: 0; background: $bg; color: $ink; font: 14px sans-serif; display: flex; align-items: center; justify-content: center; min-height: 100vh; }
  #out { padding: 16px; max-width: 100%; box-sizing: border-box; }
  #out svg { max-width: 100%; height: auto; }
  pre { white-space: pre-wrap; padding: 16px; }
</style>
<script src="$MERMAID_URL" integrity="$MERMAID_SRI" crossorigin="anonymous"></script>
</head><body><div id="out">Drawing…</div>
<script>
  const code = $json;
  (async () => {
    const out = document.getElementById('out');
    if (!window.mermaid) { out.innerHTML = '<pre>Couldn\'t load the diagram renderer (offline?). Use “Copy code” and paste it into any Mermaid editor.</pre>'; return; }
    mermaid.initialize(${config(look, pageDark)});
    try {
      const r = await mermaid.render('vaani', code);
      out.innerHTML = r.svg;
      // Let the diagram fill the screen instead of staying at its natural size.
      const svg = out.querySelector('svg');
      const vb = svg.viewBox && svg.viewBox.baseVal;
      svg.removeAttribute('height'); svg.style.maxWidth = 'none';
      const ratio = vb && vb.width ? vb.height / vb.width : 0.75;
      const w = Math.min(window.innerWidth * 0.94, (window.innerHeight * 0.86) / ratio, vb && vb.width ? vb.width * 2.2 : 900);
      svg.style.width = Math.max(w, 240) + 'px'; svg.style.height = 'auto';
    } catch (e) {
      out.innerHTML = '<pre></pre>';
      out.firstChild.textContent = 'This diagram has a syntax error:\n' + e.message + '\n\n' + code;
    }
  })();
</script></body></html>
""".trimStart()
    }
}
