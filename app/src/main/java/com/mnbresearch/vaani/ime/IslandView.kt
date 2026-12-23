package com.mnbresearch.vaani.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/**
 * The black "island": a pill with a live gradient level meter on the left
 * and the status on the right. The same view is used inside the keyboard and,
 * when the user allows it, floating under the camera cutout.
 *
 * [gapWidth] leaves the middle clear, so on a phone with a hole-punch camera
 * the meter sits to the left of the camera and the words to the right.
 */
class IslandView(context: Context) : View(context) {
    enum class Mode { IDLE, LISTENING, WORKING, DONE, ERROR }

    var mode = Mode.IDLE
        set(v) { field = v; invalidate() }
    var status = ""
        set(v) { field = v; invalidate() }
    var detail = ""
        set(v) { field = v; invalidate() }
    var gapWidth = 0f
        set(v) { field = v; invalidate() }
    /** One of Android's font family names, e.g. "serif"; see [com.mnbresearch.vaani.core.Typography]. */
    var fontFamily = "sans-serif"
        set(v) {
            field = v
            text.typeface = Typeface.create(v, Typeface.BOLD)
            sub.typeface = Typeface.create(v, Typeface.NORMAL)
            invalidate()
        }
    /** Square bottom corners only, so the floating pill looks like it hangs from the top edge. */
    var hangsFromTop = false

    // Not called `density`: TextPaint has its own `density` field (1.0), which would shadow it inside apply {}.
    private val dip = resources.displayMetrics.density
    private val bars = 9
    private val history = FloatArray(bars)
    private var target = 0f
    private var smooth = 0f
    private var lastPush = 0L

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 13.5f * dip
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 255, 255, 255)
        textSize = 11.5f * dip
    }
    private val rect = RectF()

    /** Gradient used by the bars: teal → violet → pink. */
    private val palette = intArrayOf(Color.rgb(45, 212, 191), Color.rgb(129, 140, 248), Color.rgb(236, 72, 153))

    fun setLevel(level: Float) { target = level.coerceIn(0f, 1f) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        barPaint.shader = LinearGradient(0f, h.toFloat(), 0f, 0f, palette, null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, r, r, bg)
        if (hangsFromTop) canvas.drawRect(0f, 0f, w, r, bg)

        val now = SystemClock.uptimeMillis()
        val pad = r * 0.9f
        val leftEnd = if (gapWidth > 0) (w - gapWidth) / 2 - 6 * dip else w * 0.36f
        val rightStart = if (gapWidth > 0) (w + gapWidth) / 2 + 6 * dip else leftEnd + 10 * dip

        // Meter.
        smooth += (target - smooth) * 0.35f
        if (now - lastPush > 55) {
            System.arraycopy(history, 1, history, 0, bars - 1)
            history[bars - 1] = smooth
            lastPush = now
        }
        val meterW = (leftEnd - pad).coerceAtLeast(0f)
        val slot = meterW / bars
        val barW = slot * 0.55f
        val maxH = h * 0.58f
        for (i in 0 until bars) {
            val x = pad + i * slot + (slot - barW) / 2
            val v = when (mode) {
                Mode.LISTENING -> 0.12f + 0.88f * history[i] * (0.75f + 0.25f * sin(now / 140.0 + i).toFloat())
                Mode.WORKING -> 0.25f + 0.25f * (1 + sin(now / 180.0 - i * 0.6).toFloat()) / 2
                else -> 0.12f
            }
            val bh = (maxH * v).coerceAtLeast(barW)
            barPaint.alpha = if (mode == Mode.IDLE) 110 else 255
            canvas.drawRoundRect(x, (h - bh) / 2, x + barW, (h + bh) / 2, barW / 2, barW / 2, barPaint)
        }

        // Status: a small coloured dot, the words, and a detail line if there's room.
        val dotR = 3.5f * dip
        dotPaint.color = when (mode) {
            Mode.LISTENING -> Color.rgb(239, 68, 68)
            Mode.WORKING -> Color.rgb(129, 140, 248)
            Mode.DONE -> Color.rgb(45, 212, 191)
            Mode.ERROR -> Color.rgb(251, 146, 60)
            Mode.IDLE -> Color.argb(120, 255, 255, 255)
        }
        if (mode == Mode.LISTENING) dotPaint.alpha = (160 + 95 * sin(now / 260.0 * PI).toFloat()).toInt().coerceIn(0, 255)
        val dotX = rightStart + dotR
        canvas.drawCircle(dotX, h / 2, dotR, dotPaint)
        val textX = dotX + dotR + 7 * dip
        val room = (w - pad - textX).coerceAtLeast(0f)
        val hasDetail = detail.isNotEmpty() && h > 34 * dip
        val main = TextUtils.ellipsize(status, text, room, TextUtils.TruncateAt.END).toString()
        if (hasDetail) {
            canvas.drawText(main, textX, h / 2 - 1.5f * dip, text)
            val d = TextUtils.ellipsize(detail, sub, room, TextUtils.TruncateAt.END).toString()
            canvas.drawText(d, textX, h / 2 + sub.textSize, sub)
        } else {
            canvas.drawText(main, textX, h / 2 + text.textSize * 0.36f, text)
        }

        if (mode == Mode.LISTENING || mode == Mode.WORKING || smooth > 0.01f) postInvalidateOnAnimation()
    }
}
