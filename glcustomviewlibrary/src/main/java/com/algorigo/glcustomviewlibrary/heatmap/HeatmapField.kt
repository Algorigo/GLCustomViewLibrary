package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.SensorMap
import kotlin.math.max
import kotlin.math.min

/**
 * Turns sensor values into ARGB pixels: normalise, interpolate, smooth, fade the edges, look up the colour.
 * Everything that depends only on the [SensorMap] is computed once; [render] does not allocate.
 */
internal class HeatmapField(sensor: SensorMap) {

    private val sampler = FieldSampler.create(sensor.layout)
    val width: Int = sampler.width
    val height: Int = sampler.height
    val pixels = IntArray(width * height)

    private val rangeStart = sensor.valueRange.start
    private val rangeSize = sensor.valueRange.endInclusive - sensor.valueRange.start
    private val smoothing = sensor.smoothing
    private val normalized = FloatArray(sensor.layout.sensorCount)
    private val field = FloatArray(width * height)
    private val scratch = FloatArray(width * height)
    private val edgeX = edgeFactors(width, if (sensor.softEdges) sampler.edgeX else 0f)
    private val edgeY = edgeFactors(height, if (sensor.softEdges) sampler.edgeY else 0f)
    private val colors = IntArray(COLORS) { sensor.colorScale.colorAt(it / (COLORS - 1f)) }

    fun render(values: FloatArray) {
        for (i in normalized.indices) {
            val fraction = (values[i] - rangeStart) / rangeSize
            // Written so that NaN ends up as 0.
            normalized[i] = if (fraction > 0f) min(fraction, 1f) else 0f
        }
        sampler.sample(normalized, field)
        repeat(smoothing) { smooth() }
        var index = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[index] = colors[(field[index] * edgeX[x] * edgeY[y] * (COLORS - 1) + 0.5f).toInt().coerceIn(0, COLORS - 1)]
                index++
            }
        }
    }

    /** 3x3 box blur; cells at the border average the neighbours that exist. */
    private fun smooth() {
        for (y in 0 until height) {
            val first = y * width
            val last = first + width - 1
            if (width == 1) {
                scratch[first] = field[first]
                continue
            }
            scratch[first] = (field[first] + field[first + 1]) / 2
            for (i in first + 1 until last) scratch[i] = (field[i - 1] + field[i] + field[i + 1]) / 3
            scratch[last] = (field[last - 1] + field[last]) / 2
        }
        // Row by row as well: going down the columns is several times slower for large fields.
        for (y in 0 until height) {
            val start = y * width
            val end = start + width
            when {
                height == 1 -> for (i in start until end) field[i] = scratch[i]
                y == 0 -> for (i in start until end) field[i] = (scratch[i] + scratch[i + width]) / 2
                y == height - 1 -> for (i in start until end) field[i] = (scratch[i - width] + scratch[i]) / 2
                else -> for (i in start until end) field[i] = (scratch[i - width] + scratch[i] + scratch[i + width]) / 3
            }
        }
    }

    /** Rises from 0 in the outermost cell to 1 in the last cell within [edge], which is relative to the mat size. */
    private fun edgeFactors(size: Int, edge: Float): FloatArray {
        if (edge == 0f) return FloatArray(size) { 1f }
        val fadingCells = max(1f, edge * size - 1)
        return FloatArray(size) { min(1f, min(it, size - 1 - it) / fadingCells) }
    }

    private companion object {
        const val COLORS = 256
    }
}
