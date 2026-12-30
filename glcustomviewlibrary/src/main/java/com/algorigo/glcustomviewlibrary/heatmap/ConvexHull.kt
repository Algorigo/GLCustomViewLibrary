package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.UnitPoint
import kotlin.math.min
import kotlin.math.sqrt

/** Convex outline of a set of points. Also works for one point or points on a line. */
internal class ConvexHull(points: List<UnitPoint>) {

    private val outline: List<UnitPoint>

    init {
        val sorted = points.distinct().sortedWith(compareBy({ it.x }, { it.y }))
        outline = if (sorted.size < 3) sorted else halfOutline(sorted) + halfOutline(sorted.asReversed())
    }

    /** 0 inside the outline, otherwise the distance to it. */
    fun distanceTo(x: Float, y: Float): Float {
        var inside = outline.size > 2
        var distance = Float.POSITIVE_INFINITY
        for (i in outline.indices) {
            val a = outline[i]
            val b = outline[(i + 1) % outline.size]
            if (turn(a, b, x, y) < 0) inside = false
            distance = min(distance, distanceToSegment(a, b, x, y))
        }
        return if (inside) 0f else distance
    }

    private fun halfOutline(sorted: List<UnitPoint>): List<UnitPoint> {
        val half = ArrayList<UnitPoint>()
        for (point in sorted) {
            while (half.size > 1 && turn(half[half.size - 2], half.last(), point.x, point.y) <= 0) half.removeAt(half.size - 1)
            half.add(point)
        }
        return half.dropLast(1)
    }

    private fun turn(a: UnitPoint, b: UnitPoint, x: Float, y: Float): Float =
        (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x)

    private fun distanceToSegment(a: UnitPoint, b: UnitPoint, x: Float, y: Float): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / lengthSquared).coerceIn(0f, 1f)
        val offsetX = a.x + dx * t - x
        val offsetY = a.y + dy * t - y
        return sqrt(offsetX * offsetX + offsetY * offsetY)
    }
}
