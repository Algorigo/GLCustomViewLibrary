package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.UnitPoint
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Interpolates between the nearest sensors, weighted by distance (modified Shepard interpolation).
 *
 * The weights are normalised, so equal values give an even area between the sensors. Outside the convex hull of the
 * sensors the result fades out over [fadeDistance].
 */
internal class ScatteredSampler(points: List<UnitPoint>, private val fadeDistance: Float) : FieldSampler {

    override val width: Int = FieldSampler.TARGET_SIZE
    override val height: Int = FieldSampler.TARGET_SIZE
    override val edgeX: Float = SOFT_EDGE
    override val edgeY: Float = SOFT_EDGE

    private val neighbours = min(points.size, MAX_NEIGHBOURS)
    private val sensors = IntArray(width * height * neighbours)
    private val weights = FloatArray(width * height * neighbours)

    init {
        val hull = ConvexHull(points)
        // One more than needed: its distance is where the influence of the others ends.
        val nearest = NearestSensors(points, min(points.size, neighbours + 1))
        var offset = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val cellX = (x + 0.5f) / width
                val cellY = (y + 0.5f) / height
                nearest.find(cellX, cellY)
                storeWeights(nearest, offset, fade(hull.distanceTo(cellX, cellY)))
                offset += neighbours
            }
        }
    }

    override fun sample(values: FloatArray, field: FloatArray) {
        var offset = 0
        for (cell in 0 until width * height) {
            var sum = 0f
            for (i in 0 until neighbours) {
                sum += values[sensors[offset]] * weights[offset]
                offset++
            }
            field[cell] = sum
        }
    }

    private fun fade(distance: Float): Float = when {
        distance <= 0f -> 1f
        distance >= fadeDistance -> 0f
        else -> 1f - distance / fadeDistance
    }

    private fun storeWeights(nearest: NearestSensors, offset: Int, fade: Float) {
        val limit = if (nearest.count > neighbours) nearest.distances[neighbours] else Float.POSITIVE_INFINITY
        var total = 0f
        for (i in 0 until neighbours) {
            sensors[offset + i] = nearest.indices[i]
            val distance = nearest.distances[i].coerceAtLeast(MIN_DISTANCE)
            val influence = if (limit.isInfinite()) 1f / distance else (limit - distance) / (limit * distance)
            // The tiny constant keeps a defined result when all neighbours are equally far away.
            val weight = influence.coerceAtLeast(0f).let { it * it } + MIN_WEIGHT
            weights[offset + i] = weight
            total += weight
        }
        for (i in 0 until neighbours) weights[offset + i] *= fade / total
    }

    /** Keeps the closest sensors sorted by distance. */
    private class NearestSensors(private val points: List<UnitPoint>, val count: Int) {
        val indices = IntArray(count)
        val distances = FloatArray(count)

        fun find(x: Float, y: Float) {
            distances.fill(Float.POSITIVE_INFINITY)
            for (index in points.indices) {
                val dx = points[index].x - x
                val dy = points[index].y - y
                val distance = sqrt(dx * dx + dy * dy)
                var slot = count - 1
                if (distance >= distances[slot]) continue
                while (slot > 0 && distances[slot - 1] > distance) {
                    distances[slot] = distances[slot - 1]
                    indices[slot] = indices[slot - 1]
                    slot--
                }
                distances[slot] = distance
                indices[slot] = index
            }
        }
    }

    private companion object {
        const val MAX_NEIGHBOURS = 8
        const val SOFT_EDGE = 0.05f
        const val MIN_DISTANCE = 1e-4f
        const val MIN_WEIGHT = 1e-6f
    }
}
