package com.mnbresearch.vaani.diagram

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.mnbresearch.vaani.core.AIPrompt
import com.mnbresearch.vaani.core.DiagramPage
import com.mnbresearch.vaani.settings.Prefs
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Shows a Mermaid diagram the user dictated, with Copy code, Share SVG and
 * Save SVG. The diagram is drawn inside this screen; the only network request
 * is the pinned Mermaid script from jsDelivr.
 */
class DiagramActivity : ComponentActivity() {
    private var web: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val code = intent.getStringExtra(EXTRA_CODE).orEmpty().ifBlank { DiagramPage.sample }
        val look = Prefs(this).diagramLook()
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val html = DiagramPage.html(code, look, dark)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Screen(code, html) }
            }
        }
    }

    override fun onDestroy() {
        web?.destroy()
        web = null
        super.onDestroy()
    }

    @Composable
    private fun Screen(code: String, html: String) {
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
            if (uri != null) withSvg { svg -> writeTo(uri, svg) }
        }
        val title = remember(code) { "Vaani · " + (AIPrompt.diagramKind(code) ?: "Diagram") }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Text(title, Modifier.padding(16.dp, 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { copy(code) }) { Text("Copy code") }
                OutlinedButton(onClick = { withSvg(::share) }) { Text("Share SVG") }
                OutlinedButton(onClick = { save.launch("diagram.svg") }) { Text("Save SVG") }
            }
            AndroidView(
                factory = { ctx -> makeWebView(ctx).also { it.loadDataWithBaseURL(BASE_URL, html, "text/html", "utf-8", null) } },
                modifier = Modifier.fillMaxSize().padding(top = 8.dp).clipToBounds(),
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled") // Mermaid needs JavaScript; the page is our own and the CSP blocks other sources.
    private fun makeWebView(ctx: Context): WebView = WebView(ctx).apply {
        settings.javaScriptEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.domStorageEnabled = false
        settings.setGeolocationEnabled(false)
        settings.javaScriptCanOpenWindowsAutomatically = false
        // Wide charts (Gantt, timelines) are fitted to the screen width; let people pinch to read them.
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        webViewClient = object : WebViewClient() {
            // No navigation away from the diagram.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

            // Belt and braces with the CSP: only the pinned Mermaid file may load.
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val url = request.url.toString()
                if (DiagramPage.allowsRequest(url)) return null
                return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            }
        }
        web = this
    }

    private fun copy(code: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Mermaid diagram", code))
        Toast.makeText(this, "Mermaid code copied", Toast.LENGTH_SHORT).show()
    }

    /** Reads the drawn SVG out of the page. */
    private fun withSvg(use: (String) -> Unit) {
        val w = web ?: return
        w.evaluateJavascript("(function(){var s=document.querySelector('#out svg');return s?s.outerHTML:null;})()") { result ->
            val svg = try { JSONArray("[$result]").optString(0, "") } catch (e: Exception) { "" }
            if (svg.isBlank() || svg == "null") Toast.makeText(this, "The diagram isn't drawn yet.", Toast.LENGTH_SHORT).show()
            else use(svg)
        }
    }

    private fun share(svg: String) {
        val dir = File(cacheDir, "diagrams").apply { mkdirs() }
        val file = File(dir, "diagram.svg").apply { writeText(svg) }
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/svg+xml").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, "Share diagram"))
    }

    private fun writeTo(uri: Uri, svg: String) {
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(svg.toByteArray()) }
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't save the file.", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_CODE = "code"
        private const val BASE_URL = "https://vaani.local/"

        fun open(context: Context, code: String?) {
            context.startActivity(Intent(context, DiagramActivity::class.java)
                .putExtra(EXTRA_CODE, code)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
