package com.algorigo.glcustomviewlibrary.heatmap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.algorigo.glcustomviewlibrary.CurvedSurface
import com.algorigo.glcustomviewlibrary.SensorMap
import com.algorigo.glcustomviewlibrary.surface.mapper

/** Bends a heat map along a [CurvedSurface]. The mesh is only rebuilt when the surface, its place or the orientation changes. */
internal class CurvedPlacement {

    private val mesh = FloatArray((CELLS + 1) * (CELLS + 1) * 2)
    private val corners = FloatArray(8)
    private var points = FloatArray(0)
    private var surface: CurvedSurface? = null
    private var orientation = -1

    /**
     * @param viewPoints control points of [surface] on the canvas, to notice when the image is placed differently.
     * @param toView converts image positions (x, y pairs) in place to positions on the canvas.
     */
    fun update(surface: CurvedSurface, viewPoints: FloatArray, toView: (FloatArray) -> Unit, sensor: SensorMap) {
        val newOrientation = sensor.rotation.ordinal * 2 + if (sensor.mirrored) 1 else 0
        if (newOrientation == orientation && surface == this.surface && viewPoints.contentEquals(points)) return
        orientation = newOrientation
        this.surface = surface
        points = viewPoints.copyOf()

        val mapper = surface.mapper()
        orientCorners(UNIT_SQUARE, sensor.rotation, sensor.mirrored, corners)
        var index = 0
        for (row in 0..CELLS) {
            val t = row / CELLS.toFloat()
            for (column in 0..CELLS) {
                val s = column / CELLS.toFloat()
                mapper.map(
                    corners[0] + (corners[2] - corners[0]) * s + (corners[6] - corners[0]) * t,
                    corners[1] + (corners[3] - corners[1]) * s + (corners[7] - corners[1]) * t,
                    mesh, index,
                )
                index += 2
            }
        }
        toView(mesh)
    }

    fun draw(canvas: Canvas, bitmap: Bitmap, paint: Paint) =
        canvas.drawBitmapMesh(bitmap, CELLS, CELLS, mesh, 0, null, 0, paint)

    private companion object {
        const val CELLS = 32
        val UNIT_SQUARE = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
    }
}
