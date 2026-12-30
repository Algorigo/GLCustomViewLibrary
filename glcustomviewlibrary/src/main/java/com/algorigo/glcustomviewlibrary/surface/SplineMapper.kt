package com.algorigo.glcustomviewlibrary.surface

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A smooth surface through a grid of control points, given as x, y pairs row by row.
 *
 * Between two neighbouring points the position follows a cubic curve. For evenly spaced points it is a Catmull-Rom
 * curve. Seats also have narrow raised sides next to a wide middle; there, the tangents are limited so that the long
 * distance on one side of a point does not make the surface swing out and fold over itself on the short side.
 */
internal class SplineMapper(private val columns: Int, private val rows: Int, private val points: FloatArray) : SurfaceMapper {

    private val columnPoints = FloatArray(4 * 2)

    override fun map(u: Float, v: Float, out: FloatArray, index: Int) {
        val column = segment(u, columns)
        val row = segment(v, rows)
        // The curve down the mat needs up to one row on each side of its segment.
        val firstRow = (row - 1).coerceAtLeast(0)
        val lastRow = (row + 2).coerceAtMost(rows - 1)
        for (i in firstRow..lastRow) {
            interpolate(points, i * columns, column, columns, fraction(u, column, columns), columnPoints, (i - firstRow) * 2)
        }
        interpolate(columnPoints, 0, row - firstRow, lastRow - firstRow + 1, fraction(v, row, rows), out, index)
    }

    private fun segment(position: Float, count: Int) =
        (position.coerceIn(0f, 1f) * (count - 1)).toInt().coerceAtMost(count - 2)

    private fun fraction(position: Float, segment: Int, count: Int) = position.coerceIn(0f, 1f) * (count - 1) - segment

    /** Position at [t] between point [segment] and the next one of the [count] points that begin at [offset]. */
    private fun interpolate(from: FloatArray, offset: Int, segment: Int, count: Int, t: Float, out: FloatArray, index: Int) {
        val start = (offset + segment) * 2
        val end = start + 2
        val stepX = from[end] - from[start]
        val stepY = from[end + 1] - from[start + 1]

        val hasPrevious = segment > 0
        val hasNext = segment < count - 2
        val previousX = if (hasPrevious) from[start] - from[start - 2] else 0f
        val previousY = if (hasPrevious) from[start + 1] - from[start - 1] else 0f
        val nextX = if (hasNext) from[end + 2] - from[end] else 0f
        val nextY = if (hasNext) from[end + 3] - from[end + 1] else 0f

        var startX = stepX
        var startY = stepY
        var endX = stepX
        var endY = stepY
        if (hasPrevious) {
            val scale = innerScale(previousX, previousY, stepX, stepY)
            startX = (previousX + stepX) * scale
            startY = (previousY + stepY) * scale
        } else if (hasNext) {
            val similarity = similarity(length(nextX, nextY), length(stepX, stepY))
            startX = outerTangent(stepX, nextX, similarity)
            startY = outerTangent(stepY, nextY, similarity)
        }
        if (hasNext) {
            val scale = innerScale(stepX, stepY, nextX, nextY)
            endX = (stepX + nextX) * scale
            endY = (stepY + nextY) * scale
        } else if (hasPrevious) {
            val similarity = similarity(length(previousX, previousY), length(stepX, stepY))
            endX = outerTangent(stepX, previousX, similarity)
            endY = outerTangent(stepY, previousY, similarity)
        }

        val t2 = t * t
        val t3 = t2 * t
        val towardsEnd = 3 * t2 - 2 * t3
        val startWeight = t3 - 2 * t2 + t
        val endWeight = t3 - t2
        out[index] = from[start] + stepX * towardsEnd + startX * startWeight + endX * endWeight
        out[index + 1] = from[start + 1] + stepY * towardsEnd + startY * startWeight + endY * endWeight
    }

    /**
     * The tangent at a point between the steps a and b is their sum times this scale: half of it for similar steps
     * (Catmull-Rom), less if one is much shorter than the other, and still less if the curve also turns there.
     */
    private fun innerScale(aX: Float, aY: Float, bX: Float, bY: Float): Float {
        val a = length(aX, aY)
        val b = length(bX, bY)
        val sum = length(aX + bX, aY + bY)
        if (a == 0f || b == 0f || sum == 0f) return 0f
        val evenness = similarity(max(a, b), min(a, b))
        val straightness = max(0f, (aX * bX + aY * bY) / (a * b))
        val limit = MAX_RATIO * (evenness + (1 - evenness) * straightness * straightness)
        return min(0.5f, limit * min(a, b) / sum)
    }

    /**
     * The tangent at the end of the mat. The curve continues the way it bends next to it, unless the [neighbour] step
     * is so much longer that it says little about the bend here; then the curve ends almost straight.
     */
    private fun outerTangent(step: Float, neighbour: Float, similarity: Float): Float {
        val shortened = similarity * neighbour
        val weight = similarity * similarity * similarity * similarity
        return 1.5f * step - 0.5f * (weight * shortened + (1 - weight) * step)
    }

    /** 1 if [longer] is up to [MAX_RATIO] times as long as [shorter], and less the longer it is. */
    private fun similarity(longer: Float, shorter: Float) =
        if (longer <= MAX_RATIO * shorter) 1f else MAX_RATIO * shorter / longer

    private fun length(x: Float, y: Float) = sqrt(x * x + y * y)

    private companion object {
        const val MAX_RATIO = 1.25f
    }
}
