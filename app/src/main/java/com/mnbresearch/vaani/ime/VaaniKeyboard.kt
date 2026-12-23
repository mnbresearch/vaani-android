package com.mnbresearch.vaani.ime

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.mnbresearch.vaani.core.AIClient
import com.mnbresearch.vaani.core.Outcome
import com.mnbresearch.vaani.core.Rewriter
import com.mnbresearch.vaani.core.AIPrompt
import com.mnbresearch.vaani.core.WritingStyle
import com.mnbresearch.vaani.diagram.DiagramActivity
import android.graphics.Typeface
import com.mnbresearch.vaani.settings.KeyVault
import com.mnbresearch.vaani.settings.Prefs
import com.mnbresearch.vaani.settings.SettingsActivity
import com.mnbresearch.vaani.settings.SpeechSource
import com.mnbresearch.vaani.speech.CloudSession
import com.mnbresearch.vaani.speech.DictationListener
import com.mnbresearch.vaani.speech.DictationSession
import com.mnbresearch.vaani.speech.OnDeviceSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Vaani as an Android keyboard. Hold the mic to talk, let go to type.
 * A quick tap starts hands-free listening; tap again to stop.
 */
class VaaniKeyboard : InputMethodService() {
    private lateinit var prefs: Prefs
    private lateinit var vault: KeyVault
    private lateinit var overlay: NotchOverlay
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    private var island: IslandView? = null
    private var mic: TextView? = null
    private var chips: LinearLayout? = null
    private var session: DictationSession? = null
    private var pressedAt = 0L
    private var handsFree = false
    private var busy = false
    private var passwordField = false
    /** Diagram just typed; tapping the island opens its preview. */
    private var pendingDiagram: String? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        vault = KeyVault(this)
        overlay = NotchOverlay(this)
    }

    override fun onDestroy() {
        session?.cancel()
        overlay.detach()
        scope.cancel()
        super.onDestroy()
    }

    // layout

    override fun onCreateInputView(): View {
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(18, 18, 20))
            setPadding(dp(8), dp(8), dp(8), dp(10))
        }
        // From Android 15 the system draws the navigation bar (back, keyboard switcher) on top of
        // the keyboard's own window, so keep the bottom row clear of it.
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bottom = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION") insets.systemWindowInsetBottom
            }
            v.setPadding(dp(8), dp(8), dp(8), dp(10) + bottom)
            insets
        }

        island = IslandView(this).also {
            it.contentDescription = "Vaani status"
            it.setOnClickListener { pendingDiagram?.let { code -> DiagramActivity.open(this, code) } }
            root.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)))
        }

        val scroller = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scroller.addView(chips)
        root.addView(scroller, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(8) })

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(key("🌐", "Switch keyboard") { switchKeyboard() }, weight(1f, dp(56)))
        row.addView(key("⚙", "Vaani settings") { openSettings() }, weight(1f, dp(56)))
        mic = TextView(this).apply {
            text = "🎙"
            textSize = 30f
            gravity = Gravity.CENTER
            contentDescription = "Hold to talk"
            background = pill(Color.rgb(99, 102, 241), dp(36).toFloat())
            setOnTouchListener(::onMicTouch)
        }
        row.addView(mic, weight(2.2f, dp(72)))
        row.addView(repeatingKey("⌫", "Delete") { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }, weight(1f, dp(56)))
        row.addView(key("⏎", "Enter") { enter() }, weight(1f, dp(56)))
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottom.addView(key(",", "Comma") { commit(",") }, weight(1f, dp(46)))
        bottom.addView(key("space", "Space") { commit(" ") }, weight(4f, dp(46)))
        bottom.addView(key(".", "Full stop") { commit(".") }, weight(1f, dp(46)))
        bottom.addView(key("?", "Question mark") { commit("?") }, weight(1f, dp(46)))
        root.addView(bottom, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        applyFont()
        refreshChips()
        showIdle()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        passwordField = info?.let { isPassword(it.inputType) } ?: false
        pendingDiagram = null
        applyFont()
        refreshChips()
        showIdle()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        session?.cancel()
        session = null
        handsFree = false
        overlay.hide()
        super.onFinishInputView(finishingInput)
    }

    private fun weight(w: Float, h: Int) = LinearLayout.LayoutParams(0, h, w).apply {
        val m = (3 * resources.displayMetrics.density).toInt()
        setMargins(m, 0, m, 0)
    }

    private fun pill(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private val keyViews = mutableListOf<TextView>()

    /** The Look font applies to Vaani's own keys and island only, never to text in other apps. */
    private fun applyFont() {
        val family = prefs.uiFont
        island?.fontFamily = family
        val tf = Typeface.create(family, Typeface.NORMAL)
        keyViews.forEach { it.typeface = tf }
    }

    private fun key(label: String, description: String, action: () -> Unit) = TextView(this).apply {
        keyViews += this
        typeface = Typeface.create(prefs.uiFont, Typeface.NORMAL)
        text = label
        textSize = if (label.length > 2) 15f else 20f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        contentDescription = description
        background = pill(Color.rgb(44, 44, 50), 12 * resources.displayMetrics.density)
        setOnClickListener { buzz(it); action() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun repeatingKey(label: String, description: String, action: () -> Unit) = key(label, description, action).apply {
        val repeat = object : Runnable { override fun run() { action(); main.postDelayed(this, 60) } }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { buzz(v); action(); main.postDelayed(repeat, 450) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> main.removeCallbacks(repeat)
            }
            true
        }
    }

    private fun refreshChips() {
        val row = chips ?: return
        row.removeAllViews()
        val d = resources.displayMetrics.density
        val current = prefs.style
        val hasKey = vault.hasKey()
        for (style in WritingStyle.entries) {
            val selected = style == current
            row.addView(TextView(this).apply {
                text = "${style.emoji} ${style.shortLabel}"
                typeface = Typeface.create(prefs.uiFont, Typeface.NORMAL)
                textSize = 13f
                setTextColor(if (selected) Color.BLACK else Color.WHITE)
                alpha = if (style.usesAI && !hasKey) 0.45f else 1f
                gravity = Gravity.CENTER
                setPadding((12 * d).toInt(), 0, (12 * d).toInt(), 0)
                background = pill(if (selected) Color.WHITE else Color.rgb(44, 44, 50), 18 * d)
                contentDescription = "${style.label}${if (selected) ", selected" else ""}"
                setOnClickListener {
                    buzz(it)
                    prefs.style = style
                    refreshChips()
                    if (style.usesAI && !hasKey) flash(IslandView.Mode.ERROR, "Needs an API key", "Tap ⚙ to add one")
                    else showIdle()
                }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                marginEnd = (6 * d).toInt()
            })
        }
    }

    // talking

    @SuppressLint("ClickableViewAccessibility")
    private fun onMicTouch(v: View, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (handsFree) { handsFree = false; buzz(v); stop(); return true }
                if (busy || session != null) return true
                pressedAt = SystemClock.uptimeMillis()
                buzz(v)
                begin()
            }
            MotionEvent.ACTION_UP -> {
                if (session == null) return true
                if (SystemClock.uptimeMillis() - pressedAt < TAP_MS) {
                    handsFree = true
                    island?.detail = "Hands-free · tap the mic to stop"
                    overlay.update(IslandView.Mode.LISTENING, "Hands-free", "Tap the mic to stop")
                } else stop()
            }
            MotionEvent.ACTION_CANCEL -> { session?.cancel(); session = null; handsFree = false; showIdle(); overlay.hide() }
        }
        return true
    }

    private fun begin() {
        if (passwordField) { flash(IslandView.Mode.ERROR, "Voice is off in password fields"); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            flash(IslandView.Mode.ERROR, "Microphone access needed", "Opening Vaani…")
            openSettings()
            return
        }
        val listener = object : DictationListener {
            override fun onLevel(level: Float) { island?.setLevel(level); overlay.level(level) }
            override fun onPartial(text: String) { island?.detail = text.takeLast(80) }
            override fun onFinal(text: String) { session = null; handsFree = false; deliver(text) }
            override fun onError(message: String) {
                session = null; handsFree = false
                flash(IslandView.Mode.ERROR, message)
                overlay.hide()
            }
        }
        pendingDiagram = null
        val s: DictationSession = if (prefs.speechSource == SpeechSource.AI_PROVIDER) {
            val key = vault.load()
            if (key.isEmpty()) { flash(IslandView.Mode.ERROR, "Cloud speech needs an API key", "Tap ⚙ to add one"); return }
            CloudSession(AIClient(prefs.providerConfig(key)), prefs.language, listener)
        } else OnDeviceSession(this, prefs.language, listener)
        session = s
        val style = prefs.style
        island?.apply { mode = IslandView.Mode.LISTENING; status = "Listening"; detail = "${style.emoji} ${style.label}" }
        if (prefs.notchIndicator) overlay.show("Listening", "${style.emoji} ${style.shortLabel}", prefs.uiFont)
        s.start()
    }

    private fun stop() {
        session?.finish()
        island?.apply { mode = IslandView.Mode.WORKING; status = "Writing…"; detail = "" }
        overlay.update(IslandView.Mode.WORKING, "Writing…")
    }

    private fun deliver(transcript: String) {
        val ic = currentInputConnection
        if (transcript.isBlank() || ic == null) {
            flash(IslandView.Mode.IDLE, "Didn't catch that")
            overlay.hide()
            return
        }
        val style = prefs.style
        val key = vault.load()
        val client = if (key.isNotEmpty()) AIClient(prefs.providerConfig(key)) else null
        val selection = if (client != null) ic.getSelectedText(0)?.toString()?.takeIf { it.isNotEmpty() } else null
        val context = if (client != null && style.usesAI && prefs.useContext && !passwordField)
            ic.getTextBeforeCursor(1200, 0)?.toString() else null
        val appName = if (client != null && style.usesAI && selection == null) targetAppName() else null
        val rewriter = Rewriter(client?.let { c -> { sys: String, user: String -> c.complete(sys, user) } },
            prefs.processing(), prefs.vocabularyList(), prefs.customInstructions)
        busy = true
        if (selection != null || style.usesAI) {
            island?.apply { mode = IslandView.Mode.WORKING; status = if (selection != null) "Editing…" else "Writing ${style.shortLabel}…" }
            overlay.update(IslandView.Mode.WORKING, if (selection != null) "Editing…" else "Writing…", style.shortLabel)
        }
        scope.launch {
            val out: Outcome = withContext(Dispatchers.IO) { rewriter.run(transcript, style, selection, context, appName) }
            busy = false
            if (out.text.isNotEmpty()) type(out)
            if (out.diagram) {
                pendingDiagram = out.text
                prefs.lastDiagram = out.text
                val kind = AIPrompt.diagramKind(out.text) ?: "Diagram"
                flash(IslandView.Mode.DONE, "$kind typed", "Tap here to preview it", 9000)
                overlay.update(IslandView.Mode.DONE, kind)
                overlay.hide(700)
            } else if (out.notice != null) {
                flash(IslandView.Mode.ERROR, out.notice)
                overlay.update(IslandView.Mode.ERROR, "Plain text", out.notice)
                overlay.hide(1800)
            } else {
                flash(IslandView.Mode.DONE, "Done", "${style.emoji} ${style.label}", 900)
                overlay.update(IslandView.Mode.DONE, "Done")
                overlay.hide(500)
            }
        }
    }

    /** Types the result, adding a space first if it would otherwise run into the previous word. */
    private fun type(out: Outcome) {
        val ic = currentInputConnection ?: return
        var text = out.text
        if (!out.replacesSelection) {
            val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            if (before.isNotEmpty() && !before[0].isWhitespace() && text.first().isLetterOrDigit()) text = " $text"
        }
        ic.beginBatchEdit()
        ic.commitText(text, 1)
        ic.endBatchEdit()
    }

    // small actions

    private fun commit(s: String) { currentInputConnection?.commitText(s, 1) }

    private fun enter() {
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    private fun switchKeyboard() {
        if (Build.VERSION.SDK_INT >= 28 && switchToNextInputMethod(false)) return
        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun buzz(v: View) {
        if (prefs.haptics) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun showIdle() {
        val i = island ?: return
        val style = prefs.style
        i.mode = IslandView.Mode.IDLE
        i.status = if (passwordField) "Voice is off here" else "Hold to talk"
        i.detail = "${style.emoji} ${style.label}"
    }

    private val backToIdle = Runnable { if (session == null && !busy) { pendingDiagram = null; showIdle() } }

    /**
     * The app being typed into, for the Auto style (an email app suggests an
     * email). Android may hide other apps' names from keyboards; then the
     * package name is used.
     */
    private fun targetAppName(): String? {
        val pkg = currentInputEditorInfo?.packageName ?: return null
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { pkg }
    }

    private fun flash(mode: IslandView.Mode, status: String, detail: String = "", ms: Long = 2600) {
        island?.apply { this.mode = mode; this.status = status; this.detail = detail }
        main.removeCallbacks(backToIdle)
        main.postDelayed(backToIdle, ms)
    }

    private fun isPassword(type: Int): Boolean {
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        return (cls == InputType.TYPE_CLASS_TEXT && variation in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        )) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    }

    private companion object {
        const val TAP_MS = 250L
    }
}
