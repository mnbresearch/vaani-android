package com.mnbresearch.vaani.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import com.mnbresearch.vaani.core.DiagramPage
import com.mnbresearch.vaani.core.DiagramTheme
import com.mnbresearch.vaani.core.Typography
import com.mnbresearch.vaani.diagram.DiagramActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import com.mnbresearch.vaani.core.AIClient
import com.mnbresearch.vaani.core.ProviderKind
import com.mnbresearch.vaani.core.WritingStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        val vault = KeyVault(this)
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                var look by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = look) { look = false }
                Surface(Modifier.fillMaxSize()) {
                    if (look) LookScreen(prefs) { look = false } else SettingsScreen(prefs, vault) { look = true }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(prefs: Prefs, vault: KeyVault, openLook: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Re-read system state whenever the screen comes back from the system settings.
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val imm = ctx.getSystemService(InputMethodManager::class.java)
    val enabled = remember(tick) { imm.enabledInputMethodList.any { it.packageName == ctx.packageName } }
    val selected = remember(tick) {
        val current = if (Build.VERSION.SDK_INT >= 34) imm.currentInputMethodInfo?.packageName else null
        current == ctx.packageName ||
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.startsWith(ctx.packageName + "/") == true
    }
    val micGranted = remember(tick) { ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED }
    val overlayGranted = remember(tick) { Settings.canDrawOverlays(ctx) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Vaani", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Private voice typing. Hold the mic on the Vaani keyboard, speak, and let go.",
            style = MaterialTheme.typography.bodyMedium)

        Section("Set up") {
            Step("1. Turn on the Vaani keyboard", enabled, "Open") {
                ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
            Step("2. Switch to it", selected, "Choose") { imm.showInputMethodPicker() }
            Step("3. Allow the microphone", micGranted, "Allow") { askMic.launch(Manifest.permission.RECORD_AUDIO) }
            Step("4. Island at the top of the screen (optional)", overlayGranted, "Allow") {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)))
            }
            Text("Step 4 uses “Display over other apps” to draw the listening pill under the camera. " +
                "Without it, the keyboard shows its own indicator.", style = MaterialTheme.typography.bodySmall)
            var notch by remember { mutableStateOf(prefs.notchIndicator) }
            Toggle("Show the island at the top", notch) { notch = it; prefs.notchIndicator = it }
            var try1 by remember { mutableStateOf("") }
            OutlinedTextField(try1, { try1 = it }, Modifier.fillMaxWidth(), label = { Text("Try it here") }, minLines = 2)
        }

        var hasKey by remember { mutableStateOf(vault.hasKey()) }
        StyleSection(prefs, hasKey)
        SpeechSection(prefs)
        AISection(prefs, vault, hasKey) { hasKey = it }
        WritingSection(prefs)

        Section("Look") {
            Text("Fonts for the keyboard and the island, and how diagrams are drawn.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = openLook) { Text("Open Look") }
        }

        Section("Privacy") {
            Text("What leaves your phone depends only on what you turn on:", style = MaterialTheme.typography.bodyMedium)
            Bullet("Exact style + on-device speech: nothing is sent by Vaani.")
            Bullet("An AI style: the transcript text, to the provider you chose.")
            Bullet("Edit Mode: also the text you selected.")
            Bullet("Use the text before the cursor: also up to 1,200 characters of it.")
            Bullet("Speech to text → AI provider: your audio, to that provider.")
            Text("Vaani has no analytics, no account and no server of its own. Audio is never saved. " +
                "Voice input is turned off in password fields.", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StyleSection(prefs: Prefs, hasKey: Boolean) {
    var style by remember { mutableStateOf(prefs.style) }
    Section("Style") {
        if (!hasKey) Text("Styles other than Exact need an API key (see AI below).", style = MaterialTheme.typography.bodySmall)
        for (s in WritingStyle.entries) {
            Row(Modifier.fillMaxWidth().clickable { style = s; prefs.style = s }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = style == s, onClick = { style = s; prefs.style = s })
                Column(Modifier.padding(start = 4.dp)) {
                    Text("${s.emoji}  ${s.label}", fontWeight = FontWeight.Medium)
                    Text(s.blurb, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeechSection(prefs: Prefs) {
    var source by remember { mutableStateOf(prefs.speechSource) }
    var lang by remember { mutableStateOf(prefs.language) }
    Section("Speech to text") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in SpeechSource.entries) FilterChip(source == s, { source = s; prefs.speechSource = s }, { Text(s.label) })
        }
        Text(
            if (source == SpeechSource.ON_DEVICE)
                "Uses the phone's speech recogniser and asks it to work offline. Whether it really stays on the phone depends on the recogniser and on the language pack being downloaded; check your phone's speech settings."
            else "Records audio while you hold the mic and sends it to your AI provider's speech-to-text. Can help with Hindi and Hinglish. Needs an API key.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(lang, { lang = it; prefs.language = it }, Modifier.fillMaxWidth(),
            label = { Text("Language, e.g. en-IN or hi-IN (blank = phone language)") }, singleLine = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AISection(prefs: Prefs, vault: KeyVault, hasKey: Boolean, onKeyChange: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var provider by remember { mutableStateOf(prefs.provider) }
    var key by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf(prefs.baseUrl) }
    var model by remember { mutableStateOf(prefs.model) }
    var stt by remember { mutableStateOf(prefs.transcriptionModel) }
    var result by remember { mutableStateOf("") }
    Section("AI (optional, your own key)") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in ProviderKind.entries) FilterChip(provider == p, { provider = p; prefs.provider = p },
                { Text(if (p == ProviderKind.XAI) "xAI Grok" else "OpenAI-compatible") })
        }
        Text(if (hasKey) "A key is saved, encrypted with a key held in the Android Keystore." else "No key saved.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("API key") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vault.save(key); key = ""; onKeyChange(vault.hasKey()); result = "Saved." }, enabled = key.isNotBlank()) { Text("Save") }
            OutlinedButton(onClick = { vault.clear(); onKeyChange(false); result = "Key removed." }, enabled = hasKey) { Text("Remove") }
            OutlinedButton(onClick = {
                result = "Testing…"
                scope.launch {
                    result = withContext(Dispatchers.IO) {
                        try {
                            val reply = AIClient(prefs.providerConfig(vault.load()))
                                .complete("Reply with the single word OK.", "Connection test.")
                            "Connected. The model replied: " + reply.trim().take(40)
                        } catch (e: Exception) { e.message ?: "The test failed." }
                    }
                }
            }, enabled = hasKey) { Text("Test") }
        }
        if (result.isNotEmpty()) Text(result, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(model, { model = it; prefs.model = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Model (default ${provider.defaultModel})") })
        OutlinedTextField(baseUrl, { baseUrl = it; prefs.baseUrl = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("API base URL (default ${provider.defaultBaseUrl})") })
        OutlinedTextField(stt, { stt = it; prefs.transcriptionModel = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Speech model (default ${provider.defaultTranscriptionModel})") })
        Text("If the AI call fails, Vaani types your plain words instead.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WritingSection(prefs: Prefs) {
    var fillers by remember { mutableStateOf(prefs.removeFillers) }
    var commands by remember { mutableStateOf(prefs.voiceCommands) }
    var space by remember { mutableStateOf(prefs.trailingSpace) }
    var context by remember { mutableStateOf(prefs.useContext) }
    var haptics by remember { mutableStateOf(prefs.haptics) }
    var vocab by remember { mutableStateOf(prefs.vocabulary) }
    var custom by remember { mutableStateOf(prefs.customInstructions) }
    var repl by remember { mutableStateOf(prefs.replacements) }
    var snip by remember { mutableStateOf(prefs.snippets) }
    Section("Writing") {
        Toggle("Remove “um”, “uh” and similar", fillers) { fillers = it; prefs.removeFillers = it }
        Toggle("Spoken commands (“new line”, “comma”, “scratch that”)", commands) { commands = it; prefs.voiceCommands = it }
        Toggle("Add a space after each dictation", space) { space = it; prefs.trailingSpace = it }
        Toggle("AI styles: use the text before the cursor (sends it)", context) { context = it; prefs.useContext = it }
        Toggle("Vibrate on key press", haptics) { haptics = it; prefs.haptics = it }
        OutlinedTextField(vocab, { vocab = it; prefs.vocabulary = it }, Modifier.fillMaxWidth(),
            label = { Text("Vocabulary: names and terms, comma separated") })
        OutlinedTextField(repl, { repl = it; prefs.replacements = it }, Modifier.fillMaxWidth(), minLines = 2,
            label = { Text("Replacements, one per line: nyaya ai = NyayaAI") })
        OutlinedTextField(snip, { snip = it; prefs.snippets = it }, Modifier.fillMaxWidth(), minLines = 2,
            label = { Text("Snippets: signature = Best,\\nYour name") })
        OutlinedTextField(custom, { custom = it; prefs.customInstructions = it }, Modifier.fillMaxWidth(), minLines = 2,
            label = { Text("Your own instructions for AI styles") })
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Step(label: String, done: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (done) "✓" else "○", color = if (done) Color(0xFF14B8A6) else Color.Gray, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Text(label, Modifier.weight(1f))
        if (!done) OutlinedButton(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(value, onChange)
    }
}

@Composable
private fun Bullet(text: String) {
    Text("•  $text", style = MaterialTheme.typography.bodyMedium)
}

/** Look: Vaani's own fonts and the diagram style. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LookScreen(prefs: Prefs, back: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var uiFont by remember { mutableStateOf(prefs.uiFont) }
    var diagramFont by remember { mutableStateOf(prefs.diagramFont) }
    var theme by remember { mutableStateOf(prefs.diagramTheme) }
    var handDrawn by remember { mutableStateOf(prefs.handDrawn) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = back) { Text("‹ Back") }
            Spacer(Modifier.width(12.dp))
            Text("Look", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Section("Keyboard and island font") {
            Text("Used for Vaani's keys, style chips and the listening island. A keyboard sends plain text, " +
                "so this can't change the font of the text inside other apps; that app's own font is used.",
                style = MaterialTheme.typography.bodySmall)
            FontPicker(uiFont) { uiFont = it; prefs.uiFont = it }
        }
        Section("Diagrams") {
            Text("Theme", fontWeight = FontWeight.Medium)
            for (t in DiagramTheme.entries) {
                Row(Modifier.fillMaxWidth().clickable { theme = t; prefs.diagramTheme = t }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(theme == t, { theme = t; prefs.diagramTheme = t })
                    Text(t.label)
                }
            }
            Toggle("Hand-drawn look", handDrawn) { handDrawn = it; prefs.handDrawn = it }
            Text("Font", fontWeight = FontWeight.Medium)
            FontPicker(diagramFont) { diagramFont = it; prefs.diagramFont = it }
            Text("The preview downloads the Mermaid renderer from jsDelivr, pinned by version and integrity hash. " +
                "The diagram itself is drawn on the phone and isn't sent anywhere.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { DiagramActivity.open(ctx, prefs.lastDiagram.ifBlank { DiagramPage.sample }) }) {
                Text(if (prefs.lastDiagram.isBlank()) "Preview a sample" else "Preview your last diagram")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** The fonts that ship with Android, each shown in its own face. */
@Composable
private fun FontPicker(selected: String, onPick: (String) -> Unit) {
    for (f in Typography.curated) {
        val family = remember(f.id) { FontFamily(Font(DeviceFontFamilyName(f.id))) }
        Row(Modifier.fillMaxWidth().clickable { onPick(f.id) }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected == f.id, { onPick(f.id) })
            Text(f.label, fontFamily = family, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
