package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.ColorScale
import com.algorigo.glcustomviewlibrary.SensorLayout
import com.algorigo.glcustomviewlibrary.SensorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapFieldTest {

    /** Stores the fraction in the blue channel, so that pixels can be read as 0..255. */
    private val measuring = ColorScale { (it * 255 + 0.5f).toInt() }

    private fun sensor(layout: SensorLayout, smoothing: Int = 0, softEdges: Boolean = false, range: ClosedFloatingPointRange<Float> = 0f..1f) =
        SensorMap(layout, colorScale = measuring, smoothing = smoothing, softEdges = softEdges, valueRange = range)

    private fun HeatmapField.at(x: Float, y: Float) = pixels[(y * height).toInt() * width + (x * width).toInt()]

    @Test
    fun `grid values are row by row with sensors at the cell centres`() {
        val field = HeatmapField(sensor(SensorLayout.Grid(rows = 2, columns = 3)))
        field.render(floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f))
        val expected = listOf(0, 51, 102, 153, 204, 255)
        for (row in 0 until 2) for (column in 0 until 3) {
            assertEquals(expected[row * 3 + column].toFloat(), field.at((column + 0.5f) / 3, (row + 0.5f) / 2).toFloat(), 4f)
        }
        // Halfway between the first two sensors of the first row.
        assertEquals(25.5f, field.at(1f / 3, 0.25f).toFloat(), 4f)
    }

    @Test
    fun `soft edges reach zero at the border and keep the outermost sensors`() {
        for (size in listOf(1, 4, 6, 8, 16, 33, 48, 64)) {
            val field = HeatmapField(sensor(SensorLayout.Grid(size, size), softEdges = true))
            field.render(FloatArray(size * size) { 1f })
            for (across in listOf(0.5f, 0.3f)) for (border in listOf(0f, 0.9999f)) {
                assertEquals("$size", 0, field.at(border, across))
                assertEquals("$size", 0, field.at(across, border))
            }
            // The GPU blends the cells on both sides of the sensor.
            val sensor = 0.5f / size
            for (offset in listOf(-0.001f, 0.001f)) assertEquals("$size", 255, field.at(sensor + offset, 0.5f + offset))
        }
    }

    /** Long and thin mats: the soft edge must not swallow the few sensors across. */
    @Test
    fun `soft edges keep every sensor of thin grids`() {
        for ((rows, columns) in listOf(1 to 100, 100 to 1, 4 to 100, 100 to 3, 1 to 64, 2 to 300)) {
            val field = HeatmapField(sensor(SensorLayout.Grid(rows, columns), softEdges = true))
            field.render(FloatArray(rows * columns) { 1f })
            for (index in 0 until minOf(rows, columns)) {
                val across = (index + 0.5f) / minOf(rows, columns)
                for (offset in listOf(-0.001f, 0.001f)) {
                    val shown = if (rows < columns) field.at(0.5f, across + offset) else field.at(across + offset, 0.5f)
                    assertEquals("$rows x $columns, $index", 255, shown)
                }
            }
        }
    }

    @Test
    fun `smoothing keeps even areas and lowers peaks`() {
        val layout = SensorLayout.Grid(8, 8)
        val even = HeatmapField(sensor(layout, smoothing = 3)).apply { render(FloatArray(64) { 0.6f }) }
        assertTrue(even.pixels.all { it == 153 })
        val peak = FloatArray(64).also { it[27] = 1f }
        val plain = HeatmapField(sensor(layout)).apply { render(peak) }
        val smooth = HeatmapField(sensor(layout, smoothing = 4)).apply { render(peak) }
        assertTrue(smooth.pixels.max() < plain.pixels.max())
    }

    /** A 1 x 2 grid has a known step between its two halves; the same grid turned must give the turned result. */
    @Test
    fun `smoothing works the same way along both axes`() {
        for (count in listOf(2, 3, 8)) {
            val values = FloatArray(count) { if (it % 2 == 0) 1f else 0.2f }
            val row = HeatmapField(sensor(SensorLayout.Grid(1, count), smoothing = 3)).apply { render(values) }
            val column = HeatmapField(sensor(SensorLayout.Grid(count, 1), smoothing = 3)).apply { render(values) }
            for (y in 0 until row.height) for (x in 0 until row.width) {
                assertEquals(row.pixels[y * row.width + x].toFloat(), column.pixels[x * column.width + y].toFloat(), 1f)
            }
        }
    }

    @Test
    fun `raw values are mapped to the value range, clamped, and NaN counts as lowest`() {
        val field = HeatmapField(sensor(SensorLayout.Grid(1, 1), range = 1000f..3000f))
        for ((value, expected) in listOf(1000f to 0, 2000f to 128, 3000f to 255, 9999f to 255, -5f to 0, Float.NaN to 0)) {
            field.render(floatArrayOf(value))
            assertTrue("$value", field.pixels.all { it == expected })
        }
    }

    @Test
    fun `thin and large grids work`() {
        for (layout in listOf(SensorLayout.Grid(1, 8), SensorLayout.Grid(8, 1), SensorLayout.Grid(57, 57), SensorLayout.Grid(200, 90))) {
            val field = HeatmapField(sensor(layout, smoothing = 2))
            field.render(FloatArray(layout.sensorCount) { 1f })
            assertEquals(field.width * field.height, field.pixels.size)
            assertTrue("$layout", field.pixels.all { it == 255 })
        }
    }

    @Test
    fun `rendering replaces the previous values completely`() {
        val field = HeatmapField(sensor(SensorLayout.Grid(4, 4), smoothing = 2))
        field.render(FloatArray(16) { 1f })
        field.render(FloatArray(16))
        assertTrue(field.pixels.all { it == 0 })
    }

    @Test
    fun `invalid settings are rejected`() {
        val grid = SensorLayout.Grid(2, 2)
        assertThrows(IllegalArgumentException::class.java) { SensorLayout.Grid(0, 3) }
        assertThrows(IllegalArgumentException::class.java) { SensorMap(grid, valueRange = 1f..1f) }
        assertThrows(IllegalArgumentException::class.java) { SensorMap(grid, valueRange = Float.NaN..1f) }
        assertThrows(IllegalArgumentException::class.java) { SensorMap(grid, smoothing = -1) }
    }
}
