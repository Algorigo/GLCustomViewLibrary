package com.algorigo.glcustomviewlibrary.heatmap

import kotlin.math.max

/** Bilinear interpolation between sensors that sit at the centres of equally sized cells. */
internal class GridSampler(rows: Int, private val columns: Int) : FieldSampler {

    private val horizontal = Axis(columns, cellsPerSensor(columns, max(rows, columns)))
    private val vertical = Axis(rows, cellsPerSensor(rows, max(rows, columns)))

    override val width: Int = horizontal.first.size
    override val height: Int = vertical.first.size
    override val edgeX: Float = 0.5f / columns
    override val edgeY: Float = 0.5f / rows

    override fun sample(values: FloatArray, field: FloatArray) {
        var index = 0
        for (y in 0 until height) {
            val upper = vertical.first[y] * columns
            val lower = vertical.second[y] * columns
            val ty = vertical.weight[y]
            for (x in 0 until width) {
                val left = horizontal.first[x]
                val right = horizontal.second[x]
                val tx = horizontal.weight[x]
                val top = values[upper + left] + (values[upper + right] - values[upper + left]) * tx
                val bottom = values[lower + left] + (values[lower + right] - values[lower + left]) * tx
                field[index++] = top + (bottom - top) * ty
            }
        }
    }

    private fun cellsPerSensor(sensorsOnAxis: Int, sensorsOnLongerAxis: Int) = max(
        FieldSampler.TARGET_SIZE / sensorsOnLongerAxis,
        if (sensorsOnAxis <= FieldSampler.TARGET_SIZE) MIN_CELLS else MIN_CELLS_MANY_SENSORS,
    )

    private companion object {
        /** With four cells the soft edge ends before the outermost sensors, so they keep their full value. */
        const val MIN_CELLS = 4

        /** Saves work on an axis with so many sensors that the outermost one hardly matters. */
        const val MIN_CELLS_MANY_SENSORS = 2
    }

    /** The two sensors around each cell of one axis and the weight of the second one. */
    private class Axis(sensors: Int, cellsPerSensor: Int) {
        val first = IntArray(sensors * cellsPerSensor)
        val second = IntArray(sensors * cellsPerSensor)
        val weight = FloatArray(sensors * cellsPerSensor)

        init {
            for (cell in first.indices) {
                val position = ((cell + 0.5f) / cellsPerSensor - 0.5f).coerceIn(0f, sensors - 1f)
                first[cell] = position.toInt()
                second[cell] = (first[cell] + 1).coerceAtMost(sensors - 1)
                weight[cell] = position - first[cell]
            }
        }
    }
}
