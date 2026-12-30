package com.algorigo.glcustomviewlibrary.alignment

import android.graphics.Matrix
import android.widget.ImageView
import com.algorigo.glcustomviewlibrary.SurfaceShape
import com.algorigo.glcustomviewlibrary.UnitPoint
import com.algorigo.glcustomviewlibrary.surface.SurfaceMapper
import com.algorigo.glcustomviewlibrary.surface.mapper

/**
 * Converts between image coordinates (0..1) and view pixels, exactly as the [ImageView] itself places its drawable.
 * That covers every scale type, padding and view size. Without a drawable the padded content area is used instead.
 */
internal class ImageFrame(private val view: ImageView) {

    private val inverse = Matrix()

    /** The part of the canvas that is visible in the view. Differs from the view size when the view is scrolled. */
    val visibleX: ClosedFloatingPointRange<Float> get() = view.scrollX.toFloat()..(view.scrollX + view.width).toFloat()
    val visibleY: ClosedFloatingPointRange<Float> get() = view.scrollY.toFloat()..(view.scrollY + view.height).toFloat()

    /** Writes the view positions of [points] to [out] as x, y pairs. */
    fun toView(points: List<UnitPoint>, out: FloatArray) {
        for (i in points.indices) {
            out[i * 2] = points[i].x
            out[i * 2 + 1] = points[i].y
        }
        toView(out)
    }

    /** Converts image positions (x, y pairs) in place. */
    fun toView(points: FloatArray) {
        val bounds = view.drawable?.bounds
        val left = bounds?.left ?: 0
        val top = bounds?.top ?: 0
        val width = bounds?.width() ?: contentWidth()
        val height = bounds?.height() ?: contentHeight()
        for (i in points.indices step 2) {
            points[i] = left + points[i] * width
            points[i + 1] = top + points[i + 1] * height
        }
        if (bounds != null) view.imageMatrix.mapPoints(points)
        offset(points, view.paddingLeft.toFloat(), view.paddingTop.toFloat())
    }

    /** Finds the view position of any point on the mat. */
    fun mapperFor(shape: SurfaceShape): SurfaceMapper {
        val inImage = shape.mapper()
        val position = FloatArray(2)
        return SurfaceMapper { u, v, out, index ->
            inImage.map(u, v, position, 0)
            toView(position)
            position.copyInto(out, index)
        }
    }

    /** Converts [points] in place. Returns false while the image has no visible size. */
    fun toImage(points: FloatArray): Boolean {
        val bounds = view.drawable?.bounds
        val width = bounds?.width() ?: contentWidth()
        val height = bounds?.height() ?: contentHeight()
        if (width <= 0 || height <= 0) return false
        offset(points, -view.paddingLeft.toFloat(), -view.paddingTop.toFloat())
        if (bounds != null) {
            if (!view.imageMatrix.invert(inverse)) return false
            inverse.mapPoints(points)
            offset(points, -bounds.left.toFloat(), -bounds.top.toFloat())
        }
        for (i in points.indices step 2) {
            points[i] /= width
            points[i + 1] /= height
        }
        return true
    }

    private fun contentWidth() = view.width - view.paddingLeft - view.paddingRight

    private fun contentHeight() = view.height - view.paddingTop - view.paddingBottom

    private fun offset(points: FloatArray, dx: Float, dy: Float) {
        for (i in points.indices step 2) {
            points[i] += dx
            points[i + 1] += dy
        }
    }
}
