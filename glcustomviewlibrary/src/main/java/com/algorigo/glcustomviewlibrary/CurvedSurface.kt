package com.algorigo.glcustomviewlibrary

import com.algorigo.glcustomviewlibrary.surface.controlPointsOf
import com.algorigo.glcustomviewlibrary.surface.formatCoordinates
import com.algorigo.glcustomviewlibrary.surface.mapper
import com.algorigo.glcustomviewlibrary.surface.toCoordinates
import com.algorigo.glcustomviewlibrary.surface.toUnitPoints
import kotlin.math.abs

/**
 * A sensor mat that follows a curved surface, such as a seat with raised sides, or one whose outline has no straight
 * edges.
 *
 * Imagine a grid drawn on the mat: [controlPoints] are the places where its lines cross in the image, row by row from
 * the top left. The outer points form the outline. The mat is bent smoothly through all points; where they are closer
 * together the surface turns away from the viewer.
 *
 * Start with [Quad.toCurvedSurface] and drag the points in the alignment editor. For a rounded seat, keep the corners of
 * the grid on the outline: a corner that is moved far inside the line between its two neighbours makes the map overlap
 * its own outline there.
 *
 * @throws IllegalArgumentException if the number of points is wrong, or if the grid is folded over itself.
 */
class CurvedSurface(val columns: Int, val rows: Int, controlPoints: List<UnitPoint>) : SurfaceShape {

    // A copy: later changes to the caller's list must not bypass the checks below.
    override val controlPoints: List<UnitPoint> = controlPoints.toList()

    init {
        require(columns >= 2 && rows >= 2) { "At least 2 x 2 control points are required: $columns x $rows" }
        require(controlPoints.size == columns * rows) {
            "Expected ${columns * rows} control points for $columns columns and $rows rows, got ${controlPoints.size}"
        }
        require(isUnfolded(controlPoints.toCoordinates(), columns, rows)) {
            "Control points must form a grid that is not folded, row by row from the top left: $controlPoints"
        }
    }

    override fun equals(other: Any?): Boolean =
        other is CurvedSurface && columns == other.columns && rows == other.rows && controlPoints == other.controlPoints

    override fun hashCode(): Int = 31 * columns + controlPoints.hashCode()

    override fun toString(): String = "CurvedSurface(columns=$columns, rows=$rows, controlPoints=$controlPoints)"

    override fun toCode(): String = controlPoints.chunked(columns)
        .joinToString(",\n    ", "CurvedSurface.of(\n    columns = $columns, rows = $rows,\n    ", ",\n)") { formatCoordinates(it) }

    override fun toCurvedSurface(columns: Int, rows: Int): CurvedSurface =
        if (columns == this.columns && rows == this.rows) {
            this
        } else {
            CurvedSurface(columns, rows, controlPointsOf(mapper(), columns, rows))
        }

    companion object {
        /** Creates a surface from image coordinates (0..1): x and y of each control point, row by row. */
        fun of(columns: Int, rows: Int, vararg coordinates: Float): CurvedSurface =
            CurvedSurface(columns, rows, coordinates.toUnitPoints(1, 1))

        /** Creates a surface from pixel positions read in an image editor: x and y of each control point, row by row. */
        fun fromPixels(imageWidth: Int, imageHeight: Int, columns: Int, rows: Int, vararg coordinates: Float): CurvedSurface =
            CurvedSurface(columns, rows, coordinates.toUnitPoints(imageWidth, imageHeight))

        /**
         * Every cell between four neighbouring points has an area, and none is turned over or twisted. Cells may have
         * a corner that points inwards, which rounded seats need.
         */
        internal fun isUnfolded(points: FloatArray, columns: Int, rows: Int): Boolean {
            if (points.any { it.isNaN() || it.isInfinite() }) return false
            var direction = 0f
            for (row in 0 until rows - 1) for (column in 0 until columns - 1) {
                val topLeft = row * columns + column
                val topRight = topLeft + 1
                val bottomLeft = topLeft + columns
                val bottomRight = bottomLeft + 1
                val area = turn(points, topLeft, topRight, bottomRight) + turn(points, bottomRight, bottomLeft, topLeft)
                if (abs(area) < MIN_AREA || area * direction < 0) return false
                direction = area
                // One corner that turns the other way is a dent, two are a twisted cell.
                var dents = 0
                if (turn(points, topLeft, topRight, bottomRight) * area < 0) dents++
                if (turn(points, topRight, bottomRight, bottomLeft) * area < 0) dents++
                if (turn(points, bottomRight, bottomLeft, topLeft) * area < 0) dents++
                if (turn(points, bottomLeft, topLeft, topRight) * area < 0) dents++
                if (dents > 1) return false
            }
            return true
        }

        /** Twice the signed area of the triangle a, b, c. */
        private fun turn(points: FloatArray, a: Int, b: Int, c: Int): Float =
            (points[b * 2] - points[a * 2]) * (points[c * 2 + 1] - points[b * 2 + 1]) -
                (points[b * 2 + 1] - points[a * 2 + 1]) * (points[c * 2] - points[b * 2])

        private const val MIN_AREA = 1e-7f
    }
}
