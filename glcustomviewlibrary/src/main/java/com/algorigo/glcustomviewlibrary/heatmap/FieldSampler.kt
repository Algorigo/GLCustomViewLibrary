package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.SensorLayout

/** Interpolates sensor values onto a fixed raster of cells that covers the whole mat. */
internal interface FieldSampler {
    val width: Int
    val height: Int

    /** Writes [width] * [height] cells, row by row. */
    fun sample(values: FloatArray, field: FloatArray)

    /** Width of the soft edge along x and y, relative to the mat size. */
    val edgeX: Float
    val edgeY: Float

    companion object {
        /** Enough cells for smooth contours. The GPU blends between cells when the map is drawn larger. */
        const val TARGET_SIZE = 64

        fun create(layout: SensorLayout): FieldSampler = when (layout) {
            is SensorLayout.Grid -> GridSampler(layout.rows, layout.columns)
            is SensorLayout.Scattered -> ScatteredSampler(layout.points, layout.fadeDistance)
        }
    }
}
