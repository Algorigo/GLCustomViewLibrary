package com.algorigo.glcustomviewlibrary.heatmap

import kotlin.math.abs

/** Half a square pixel. Smaller corner triangles cannot be mapped reliably and would not be visible anyway. */
private const val MIN_CORNER_AREA = 0.5f

/** Whether every corner of the quad spans a visible area and all corners turn the same way. */
internal fun isDrawable(corners: FloatArray): Boolean {
    var direction = 0f
    for (i in 0 until 4) {
        val a = i * 2
        val b = (i + 1) % 4 * 2
        val c = (i + 2) % 4 * 2
        val area = ((corners[b] - corners[a]) * (corners[c + 1] - corners[b + 1]) -
            (corners[b + 1] - corners[a + 1]) * (corners[c] - corners[b])) / 2
        // Negated so that NaN is rejected as well.
        if (!(abs(area) >= MIN_CORNER_AREA) || area * direction < 0f) return false
        direction = area
    }
    return true
}
