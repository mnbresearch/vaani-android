package com.mnbresearch.vaani.ime

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import com.mnbresearch.vaani.core.Box
import com.mnbresearch.vaani.core.CutoutGeometry

/**
 * The floating island at the top of the screen. It needs the "Display over
 * other apps" permission; without it nothing is drawn here and the keyboard's
 * own island is the only indicator. It never takes touches or focus.
 */
class NotchOverlay(service: Context) {
    // The keyboard's own context is tied to the input-method window type. An overlay window
    // needs a context made for its own type, or Android flags the mismatch.
    private val context: Context = if (Build.VERSION.SDK_INT >= 31) {
        val display = service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        service.createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    } else service
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: IslandView? = null

    val permitted: Boolean get() = Settings.canDrawOverlays(context)

    fun show(status: String, detail: String, fontFamily: String) {
        if (!permitted) return
        val v = view ?: attach() ?: return
        v.fontFamily = fontFamily
        v.mode = IslandView.Mode.LISTENING
        v.status = status
        v.detail = detail
        v.animate().cancel()
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start()
    }

    fun update(mode: IslandView.Mode, status: String, detail: String = "") {
        val v = view ?: return
        v.mode = mode
        v.status = status
        v.detail = detail
    }

    fun level(level: Float) { view?.setLevel(level) }

    /** Shrinks back into the camera, after [delayMs]. */
    fun hide(delayMs: Long = 0) {
        val v = view ?: return
        v.animate().cancel()
        v.animate().setStartDelay(delayMs).alpha(0f).scaleX(0.35f).scaleY(0.6f).setDuration(200)
            .withEndAction { detach() }.start()
    }

    fun detach() {
        val v = view ?: return
        view = null
        try { wm.removeView(v) } catch (_: Exception) {}
    }

    private fun attach(): IslandView? {
        val density = context.resources.displayMetrics.density
        val (screenWidth, cutouts, statusBar) = measure()
        val place = CutoutGeometry.place(screenWidth, cutouts, density, statusBar)

        val v = IslandView(context).apply {
            hangsFromTop = place.hugsCutout
            gapWidth = place.gap.toFloat()
            alpha = 0f
            scaleX = 0.35f
            scaleY = 0.6f
            pivotX = place.width / 2f
            pivotY = 0f
        }
        val lp = WindowManager.LayoutParams(
            place.width, place.height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = place.x
            y = place.y
            title = "Vaani listening indicator"
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        return try {
            wm.addView(v, lp)
            view = v
            v
        } catch (e: Exception) {
            null
        }
    }

    /** Screen width, the top cutout rectangles (from [android.view.DisplayCutout]) and the status bar height. */
    private fun measure(): Triple<Int, List<Box>, Int> {
        val res = context.resources
        val sbId = res.getIdentifier("status_bar_height", "dimen", "android")
        var statusBar = if (sbId > 0) res.getDimensionPixelSize(sbId) else (24 * res.displayMetrics.density).toInt()
        if (Build.VERSION.SDK_INT >= 30) {
            val m = wm.currentWindowMetrics
            val insets = m.windowInsets
            statusBar = insets.getInsets(WindowInsets.Type.statusBars()).top.takeIf { it > 0 } ?: statusBar
            val rects = insets.displayCutout?.boundingRects.orEmpty()
                .map { Box(it.left, it.top, it.right, it.bottom) }
            return Triple(m.bounds.width(), rects, statusBar)
        }
        val width = res.displayMetrics.widthPixels
        if (Build.VERSION.SDK_INT >= 29) {
            @Suppress("DEPRECATION")
            val cut = wm.defaultDisplay.cutout
            return Triple(width, cut?.boundingRects.orEmpty().map { Box(it.left, it.top, it.right, it.bottom) }, statusBar)
        }
        return Triple(width, emptyList(), statusBar)
    }
}
