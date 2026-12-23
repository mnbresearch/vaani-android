package com.mnbresearch.vaani.core

/** A rectangle in screen pixels. Plain so it can be unit-tested off-device. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
    val centerX get() = (left + right) / 2
}

/** Where the listening pill goes. [x] and [y] are its top-left corner. */
/** [gap] is the clear space left in the middle for the camera (0 when there's none). */
data class PillPlacement(val x: Int, val y: Int, val width: Int, val height: Int, val hugsCutout: Boolean, val gap: Int = 0)

object CutoutGeometry {
    /**
     * Places the pill so it grows out of the camera cutout at the top of the
     * screen. With no top cutout (or one that isn't a small camera hole near
     * the middle), the pill hangs from the top centre instead.
     *
     * @param cutouts bounding rectangles from `DisplayCutout.boundingRects`.
     * @param statusBarHeight height of the status bar, used when there's no cutout.
     */
    fun place(screenWidth: Int, cutouts: List<Box>, density: Float, statusBarHeight: Int): PillPlacement {
        fun dp(v: Int) = (v * density).toInt()
        val width = minOf(dp(240), screenWidth - dp(24))
        val height = dp(40)
        val top = topCamera(screenWidth, cutouts, density, statusBarHeight)
        if (top == null) {
            val y = maxOf(0, statusBarHeight / 2 - height / 2) + dp(2)
            return PillPlacement((screenWidth - width) / 2, y, width, height, hugsCutout = false)
        }
        // Wide enough to wrap the camera with room for the meter and the status either side.
        val w = minOf(maxOf(dp(300), top.width + dp(280)), screenWidth - dp(16))
        // Hangs from the top edge and reaches a little below the camera.
        val h = maxOf(height, top.bottom + dp(6))
        val x = (top.centerX - w / 2).coerceIn(dp(8), screenWidth - dp(8) - w)
        return PillPlacement(x, 0, w, h, hugsCutout = true, gap = top.width + dp(8))
    }

    /**
     * The camera cutout at the top of the screen, if any: a cutout that sits
     * within the status bar and is narrower than half the screen. Side
     * cutouts (landscape) and full-width bars are ignored.
     */
    fun topCamera(screenWidth: Int, cutouts: List<Box>, density: Float, statusBarHeight: Int): Box? {
        val limit = maxOf(statusBarHeight, (48 * density).toInt())
        return cutouts
            .filter { it.top < limit && it.width in 1 until screenWidth / 2 }
            .minByOrNull { Math.abs(it.centerX - screenWidth / 2) }
    }
}
