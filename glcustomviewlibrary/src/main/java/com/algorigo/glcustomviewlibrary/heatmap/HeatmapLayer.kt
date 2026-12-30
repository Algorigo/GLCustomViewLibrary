package com.algorigo.glcustomviewlibrary.heatmap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.algorigo.glcustomviewlibrary.CurvedSurface
import com.algorigo.glcustomviewlibrary.Quad
import com.algorigo.glcustomviewlibrary.SensorMap
import com.algorigo.glcustomviewlibrary.SurfaceShape

/**
 * One heat map. Values may arrive on any thread; they are turned into pixels on the drawing thread, at most once per
 * drawn frame, however many updates came in between.
 */
internal class HeatmapLayer(private val sensor: SensorMap) {

    private val lock = Any()
    private val pending = FloatArray(sensor.layout.sensorCount)
    private var hasValues = false
    private var changed = false

    private val field = HeatmapField(sensor)
    private val values = FloatArray(sensor.layout.sensorCount)
    private val bitmap = Bitmap.createBitmap(field.width, field.height, Bitmap.Config.ARGB_8888)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val bitmapCorners = floatArrayOf(
        0f, 0f, field.width.toFloat(), 0f, field.width.toFloat(), field.height.toFloat(), 0f, field.height.toFloat(),
    )
    private val target = FloatArray(8)
    private val oriented = FloatArray(8)
    private var matrixIsValid = false
    private val curve by lazy(LazyThreadSafetyMode.NONE) { CurvedPlacement() }

    fun setValues(newValues: FloatArray) = update(newValues.size) { newValues.copyInto(pending) }

    fun setValues(newValues: IntArray) = update(newValues.size) {
        for (i in newValues.indices) pending[i] = newValues[i].toFloat()
    }

    fun clear() = synchronized(lock) { hasValues = false }

    /** Takes over the values of a layer with the same sensor layout. */
    fun copyValuesFrom(other: HeatmapLayer) {
        val copy = synchronized(other.lock) { if (other.hasValues) other.pending.copyOf() else null }
        if (copy != null) setValues(copy)
    }

    fun hasLayout(other: SensorMap): Boolean = sensor.layout == other.layout

    /** Whether this layer renders [other] identically, apart from its orientation. */
    fun rendersLike(other: SensorMap): Boolean =
        sensor.copy(rotation = other.rotation, mirrored = other.mirrored) == other

    /**
     * Draws the map onto [shape], whose control points are at [points] (x, y pairs) on the canvas.
     * [toView] converts any other image positions in place.
     */
    fun draw(canvas: Canvas, shape: SurfaceShape, points: FloatArray, toView: (FloatArray) -> Unit, orientation: SensorMap) = when (shape) {
        is Quad -> drawQuad(canvas, points, orientation)
        is CurvedSurface -> if (updateBitmap()) {
            curve.update(shape, points, toView, orientation)
            curve.draw(canvas, bitmap, paint)
        } else {
            Unit
        }
    }

    /**
     * Draws the map into the quad [corners] (x, y pairs clockwise from the top left).
     * A quad without a visible area is skipped.
     */
    fun drawQuad(canvas: Canvas, corners: FloatArray, orientation: SensorMap) {
        if (!updateMatrix(corners, orientation) || !updateBitmap()) return
        canvas.drawBitmap(bitmap, matrix, paint)
    }

    private inline fun update(count: Int, copyValues: () -> Unit) {
        require(count == pending.size) { "Expected ${pending.size} values for ${sensor.layout}, got $count" }
        synchronized(lock) {
            copyValues()
            hasValues = true
            changed = true
        }
    }

    private fun updateBitmap(): Boolean {
        synchronized(lock) {
            if (!hasValues) return false
            if (!changed) return true
            pending.copyInto(values)
            changed = false
        }
        field.render(values)
        bitmap.setPixels(field.pixels, 0, field.width, 0, 0, field.width, field.height)
        return true
    }

    private fun updateMatrix(corners: FloatArray, orientation: SensorMap): Boolean {
        orientCorners(corners, orientation.rotation, orientation.mirrored, oriented)
        if (!oriented.contentEquals(target)) {
            oriented.copyInto(target)
            matrixIsValid = isDrawable(target) && matrix.setPolyToPoly(bitmapCorners, 0, target, 0, 4)
        }
        return matrixIsValid
    }
}
