package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.SensorLayout
import com.algorigo.glcustomviewlibrary.UnitPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScatteredSamplerTest {

    /** Irregular rows with gaps of different sizes, like a seat with missing sensors. */
    private val points = listOf(
        0.2f to 0.2f, 0.5f to 0.15f, 0.8f to 0.2f,
        0.25f to 0.4f, 0.75f to 0.45f,
        0.2f to 0.8f, 0.45f to 0.7f, 0.7f to 0.75f, 0.8f to 0.8f, 0.5f to 0.85f,
    ).map { (x, y) -> UnitPoint(x, y) }

    private fun sample(points: List<UnitPoint>, fade: Float, values: FloatArray): (Float, Float) -> Float {
        val sampler = ScatteredSampler(points, fade)
        val field = FloatArray(sampler.width * sampler.height)
        sampler.sample(values, field)
        return { x, y -> field[(y * sampler.height).toInt().coerceAtMost(63) * sampler.width + (x * sampler.width).toInt().coerceAtMost(63)] }
    }

    @Test
    fun `equal pressure stays even between the sensors`() {
        val at = sample(points, 0.2f, FloatArray(points.size) { 1f })
        for ((x, y) in listOf(0.5f to 0.5f, 0.35f to 0.3f, 0.5f to 0.4f, 0.6f to 0.6f, 0.3f to 0.6f)) {
            assertEquals("$x, $y", 1f, at(x, y), 0.001f)
        }
    }

    @Test
    fun `each sensor dominates its own position`() {
        for (index in points.indices) {
            val at = sample(points, 0.2f, FloatArray(points.size) { if (it == index) 1f else 0f })
            assertTrue("sensor $index", at(points[index].x, points[index].y) > 0.9f)
            val other = points[(index + points.size / 2) % points.size]
            assertTrue("sensor $index", at(other.x, other.y) < 0.1f)
        }
    }

    @Test
    fun `fades out beyond the outermost sensors`() {
        val at = sample(points, 0.1f, FloatArray(points.size) { 1f })
        assertEquals(0f, at(0f, 0f), 0f)
        assertEquals(0f, at(0.99f, 0.5f), 0f)
        assertTrue(at(0.15f, 0.5f) in 0.2f..0.9f)
    }

    @Test
    fun `single sensors and sensors on a line work`() {
        val single = sample(listOf(UnitPoint(0.5f, 0.5f)), 0.2f, floatArrayOf(1f))
        assertTrue(single(0.5f, 0.5f) > 0.9f)
        assertEquals(0f, single(0.9f, 0.5f), 0f)
        val line = List(5) { UnitPoint(0.1f + it * 0.2f, 0.5f) }
        val at = sample(line, 0.2f, FloatArray(5) { 1f })
        assertTrue(at(0.4f, 0.5f) > 0.9f)
        assertEquals(0f, at(0.4f, 0.9f), 0f)
    }

    @Test
    fun `evenly spaced sensors do not produce undefined values`() {
        val ring = List(9) { UnitPoint((it % 3) / 2f, (it / 3) / 2f) }
        val sampler = ScatteredSampler(ring, 0f)
        val field = FloatArray(sampler.width * sampler.height)
        sampler.sample(FloatArray(9) { 1f }, field)
        assertTrue(field.all { it in 0.999f..1.001f })
    }

    @Test
    fun `invalid positions are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { SensorLayout.Scattered(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { SensorLayout.Scattered(listOf(UnitPoint(1.2f, 0f))) }
        assertThrows(IllegalArgumentException::class.java) { SensorLayout.Scattered(listOf(UnitPoint(0f, 0f), UnitPoint(0f, 0f))) }
        assertThrows(IllegalArgumentException::class.java) { SensorLayout.Scattered(points, fadeDistance = -1f) }
    }
}
