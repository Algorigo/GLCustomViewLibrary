package com.algorigo.glcustomviewlibrary.surface

import com.algorigo.glcustomviewlibrary.CurvedSurface
import com.algorigo.glcustomviewlibrary.Quad
import com.algorigo.glcustomviewlibrary.SurfaceShape
import com.algorigo.glcustomviewlibrary.UnitPoint
import java.util.Locale

/** Finds positions on a mat: (0, 0) is its top left and (1, 1) its bottom right corner as it is shown. */
internal fun interface SurfaceMapper {
    /** Writes x and y to [out] at [index] and [index] + 1. */
    fun map(u: Float, v: Float, out: FloatArray, index: Int)
}

/**
 * Finds positions in the image (0..1). Convert the results to view pixels, not the control points: a curve through
 * points that are stretched differently in x and y is not the stretched curve.
 */
internal fun SurfaceShape.mapper(): SurfaceMapper = when (this) {
    is Quad -> QuadMapper(controlPoints.toCoordinates())
    is CurvedSurface -> SplineMapper(columns, rows, controlPoints.toCoordinates())
}

/** The same shape with other control points, or null if they are not valid for it. */
internal fun SurfaceShape.withControlPoints(points: FloatArray): SurfaceShape? = when (this) {
    is Quad -> if (Quad.isConvex(points)) {
        points.toUnitPoints(1, 1).let { Quad(it[0], it[1], it[2], it[3]) }
    } else {
        null
    }
    is CurvedSurface -> if (CurvedSurface.isUnfolded(points, columns, rows)) {
        CurvedSurface(columns, rows, points.toUnitPoints(1, 1))
    } else {
        null
    }
}

/** Evenly spaced points on the mat, row by row. */
internal fun controlPointsOf(mapper: SurfaceMapper, columns: Int, rows: Int): List<UnitPoint> {
    require(columns >= 2 && rows >= 2) { "At least 2 x 2 control points are required: $columns x $rows" }
    val out = FloatArray(2)
    return List(columns * rows) {
        mapper.map(it % columns / (columns - 1f), it / columns / (rows - 1f), out, 0)
        UnitPoint(out[0], out[1])
    }
}

internal fun List<UnitPoint>.toCoordinates(): FloatArray =
    FloatArray(size * 2) { if (it % 2 == 0) this[it / 2].x else this[it / 2].y }

internal fun FloatArray.toUnitPoints(imageWidth: Int, imageHeight: Int): List<UnitPoint> {
    require(imageWidth > 0 && imageHeight > 0) { "Image size must be positive: ${imageWidth}x$imageHeight" }
    require(size % 2 == 0) { "Expected pairs of x and y, got $size numbers" }
    return List(size / 2) { UnitPoint(this[it * 2] / imageWidth, this[it * 2 + 1] / imageHeight) }
}

internal fun formatCoordinates(points: List<UnitPoint>): String =
    points.joinToString(", ") { String.format(Locale.ROOT, "%.4ff, %.4ff", it.x, it.y) }
