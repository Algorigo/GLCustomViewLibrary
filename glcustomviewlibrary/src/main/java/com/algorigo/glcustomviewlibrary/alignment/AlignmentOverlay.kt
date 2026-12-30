package com.algorigo.glcustomviewlibrary.alignment

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.algorigo.glcustomviewlibrary.CurvedSurface
import com.algorigo.glcustomviewlibrary.PressureRegion
import com.algorigo.glcustomviewlibrary.Quad
import com.algorigo.glcustomviewlibrary.SensorMap
import com.algorigo.glcustomviewlibrary.heatmap.orientCorners
import com.algorigo.glcustomviewlibrary.surface.SurfaceMapper

/** The outline of the mat as x, y pairs, once around from the top left. */
internal fun outlineOf(mapper: SurfaceMapper): FloatArray {
    val outline = FloatArray(4 * OUTLINE_STEPS * 2)
    for (step in 0 until OUTLINE_STEPS) {
        val t = step / OUTLINE_STEPS.toFloat()
        mapper.map(t, 0f, outline, step * 2)
        mapper.map(1f, t, outline, (OUTLINE_STEPS + step) * 2)
        mapper.map(1 - t, 1f, outline, (2 * OUTLINE_STEPS + step) * 2)
        mapper.map(0f, 1 - t, outline, (3 * OUTLINE_STEPS + step) * 2)
    }
    return outline
}

private const val OUTLINE_STEPS = 24

/**
 * Shows the outline of a region with a grid that lies on its surface, and a handle for each control point. The dot
 * marks the first sensor and the arrow runs along the first sensor row, which makes wrong rotation or mirroring visible.
 */
internal class AlignmentOverlay(density: Float) {

    private val handleRadius = 8f * density
    private val firstSensorRadius = 5f * density
    private val gridPaint = strokePaint(1f * density, 0x99FFFFFF.toInt())
    private val outlinePaint = strokePaint(2f * density, 0xFFFFC107.toInt())
    private val arrowPaint = strokePaint(3f * density, 0xFF00E676.toInt())
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val path = Path()
    private val position = FloatArray(2)
    private val sensorCorners = FloatArray(8)

    fun draw(canvas: Canvas, region: PressureRegion, points: FloatArray, frame: ImageFrame) {
        val mapper = frame.mapperFor(region.shape)
        drawGrid(canvas, region, mapper)
        drawOutline(canvas, mapper)
        drawFirstRow(canvas, region.sensor, mapper)
        for (i in points.indices step 2) {
            // Points outside the view keep a reachable handle at its edge.
            val x = points[i].coerceIn(frame.visibleX)
            val y = points[i + 1].coerceIn(frame.visibleY)
            fillPaint.color = HANDLE_FILL
            canvas.drawCircle(x, y, handleRadius, fillPaint)
            canvas.drawCircle(x, y, handleRadius, outlinePaint)
        }
    }

    private fun drawGrid(canvas: Canvas, region: PressureRegion, mapper: SurfaceMapper) {
        // The lines of a curved surface run through its control points.
        val (columns, rows) = when (val shape = region.shape) {
            is Quad -> QUAD_GRID to QUAD_GRID
            is CurvedSurface -> shape.columns - 1 to shape.rows - 1
        }
        path.rewind()
        for (column in 1 until columns) addLine(mapper, column / columns.toFloat(), 0f, column / columns.toFloat(), 1f)
        for (row in 1 until rows) addLine(mapper, 0f, row / rows.toFloat(), 1f, row / rows.toFloat())
        canvas.drawPath(path, gridPaint)
    }

    private fun drawOutline(canvas: Canvas, mapper: SurfaceMapper) {
        val outline = outlineOf(mapper)
        path.rewind()
        path.moveTo(outline[0], outline[1])
        for (i in 2 until outline.size step 2) path.lineTo(outline[i], outline[i + 1])
        path.close()
        canvas.drawPath(path, outlinePaint)
    }

    private fun drawFirstRow(canvas: Canvas, sensor: SensorMap, mapper: SurfaceMapper) {
        orientCorners(UNIT_SQUARE, sensor.rotation, sensor.mirrored, sensorCorners)
        path.rewind()
        for (i in ARROW_LINES.indices step 4) {
            addLine(
                mapper,
                shownX(ARROW_LINES[i], ARROW_LINES[i + 1]), shownY(ARROW_LINES[i], ARROW_LINES[i + 1]),
                shownX(ARROW_LINES[i + 2], ARROW_LINES[i + 3]), shownY(ARROW_LINES[i + 2], ARROW_LINES[i + 3]),
            )
        }
        canvas.drawPath(path, arrowPaint)
        mapper.map(shownX(ARROW_LINES[0], ARROW_LINES[1]), shownY(ARROW_LINES[0], ARROW_LINES[1]), position, 0)
        fillPaint.color = arrowPaint.color
        canvas.drawCircle(position[0], position[1], firstSensorRadius, fillPaint)
    }

    /** Where a position in the sensor data is shown on the mat. */
    private fun shownX(column: Float, row: Float) =
        sensorCorners[0] + (sensorCorners[2] - sensorCorners[0]) * column + (sensorCorners[6] - sensorCorners[0]) * row

    private fun shownY(column: Float, row: Float) =
        sensorCorners[1] + (sensorCorners[3] - sensorCorners[1]) * column + (sensorCorners[7] - sensorCorners[1]) * row

    private fun addLine(mapper: SurfaceMapper, startU: Float, startV: Float, endU: Float, endV: Float) {
        for (step in 0..LINE_STEPS) {
            val t = step / LINE_STEPS.toFloat()
            mapper.map(startU + (endU - startU) * t, startV + (endV - startV) * t, position, 0)
            if (step == 0) path.moveTo(position[0], position[1]) else path.lineTo(position[0], position[1])
        }
    }

    private fun strokePaint(width: Float, argb: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = width
        color = argb
    }

    private companion object {
        const val HANDLE_FILL = 0x99000000.toInt()
        const val QUAD_GRID = 4
        const val LINE_STEPS = 24
        val UNIT_SQUARE = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

        /** Start and end of each line in sensor data coordinates, beginning near the first sensor. */
        val ARROW_LINES = floatArrayOf(
            0.12f, 0.12f, 0.6f, 0.12f,
            0.6f, 0.12f, 0.52f, 0.06f,
            0.6f, 0.12f, 0.52f, 0.18f,
        )
    }
}
