package com.orbit.island.core

import android.content.Context
import android.os.Build
import android.view.DisplayCutout
import android.view.WindowManager

data class CutoutMetrics(
    val hasCutout: Boolean = false,
    val centerXpx: Int = 0,
    val topPx: Int = 0,
    val heightPx: Int = 0,
    val widthPx: Int = 0,
    val statusBarHeightPx: Int = 0,
    val screenWidthPx: Int = 1080,
    val isLandscape: Boolean = false
)

/**
 * Computes exact DisplayCutout and One UI status-bar safe metrics
 * tailored for Samsung Galaxy S23 (punch-hole centered at top).
 */
object CutoutHelper {
    fun measure(context: Context): CutoutMetrics {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = context.resources.displayMetrics.density
        val isLandscape = context.resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE

        val statusBarHeight = getStatusBarHeightPx(context)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            val bounds = metrics.bounds
            val cutout: DisplayCutout? = metrics.windowInsets.displayCutout
            val rect = cutout?.boundingRectTop
            if (rect != null && rect.width() > 0 && rect.height() > 0) {
                CutoutMetrics(
                    hasCutout = true,
                    centerXpx = rect.centerX() - (bounds.width() / 2),
                    topPx = rect.top,
                    heightPx = rect.height(),
                    widthPx = rect.width(),
                    statusBarHeightPx = statusBarHeight,
                    screenWidthPx = bounds.width(),
                    isLandscape = isLandscape
                )
            } else {
                CutoutMetrics(
                    hasCutout = false,
                    centerXpx = 0,
                    topPx = (8 * density).toInt(),
                    heightPx = (24 * density).toInt(),
                    widthPx = (24 * density).toInt(),
                    statusBarHeightPx = statusBarHeight,
                    screenWidthPx = bounds.width(),
                    isLandscape = isLandscape
                )
            }
        } else {
            val dm = context.resources.displayMetrics
            CutoutMetrics(
                hasCutout = false,
                centerXpx = 0,
                topPx = (8 * density).toInt(),
                heightPx = (24 * density).toInt(),
                widthPx = (24 * density).toInt(),
                statusBarHeightPx = statusBarHeight,
                screenWidthPx = dm.widthPixels,
                isLandscape = isLandscape
            )
        }
    }

    private fun getStatusBarHeightPx(context: Context): Int {
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) context.resources.getDimensionPixelSize(resId)
        else (32 * context.resources.displayMetrics.density).toInt()
    }
}
