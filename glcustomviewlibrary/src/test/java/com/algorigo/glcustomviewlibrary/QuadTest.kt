package com.algorigo.glcustomviewlibrary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.Locale

class QuadTest {

    @Test
    fun `pixel positions are divided by the image size`() {
        val quad = Quad.fromPixels(200, 400, 20f, 40f, 180f, 80f, 160f, 360f, 40f, 320f)
        assertEquals(Quad.of(0.1f, 0.1f, 0.9f, 0.2f, 0.8f, 0.9f, 0.2f, 0.8f), quad)
    }

    @Test
    fun `mirrored quads and corners outside the image are allowed`() {
        Quad.of(1f, 0f, 0f, 0f, 0f, 1f, 1f, 1f)
        Quad.of(-0.2f, -0.1f, 1.3f, 0f, 1f, 1f, 0f, 1.4f)
    }

    @Test
    fun `shapes that cannot be a flat mat are rejected`() {
        val crossed = floatArrayOf(0f, 0f, 1f, 1f, 1f, 0f, 0f, 1f)
        val dented = floatArrayOf(0f, 0f, 1f, 0f, 0.2f, 0.2f, 0f, 1f)
        val flat = floatArrayOf(0f, 0f, 0.5f, 0f, 1f, 0f, 0f, 1f)
        val point = FloatArray(8) { 0.5f }
        val notFinite = floatArrayOf(0f, 0f, 1f, 0f, Float.NaN, 1f, 0f, 1f)
        val infinite = floatArrayOf(0f, 0f, 1f, 0f, Float.POSITIVE_INFINITY, 1f, 0f, 1f)
        for (corners in listOf(crossed, dented, flat, point, notFinite, infinite)) {
            assertThrows(IllegalArgumentException::class.java) {
                Quad.of(corners[0], corners[1], corners[2], corners[3], corners[4], corners[5], corners[6], corners[7])
            }
        }
    }

    @Test
    fun `code uses decimal points in every locale`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals(
                "Quad.of(0.1000f, 0.2000f, 0.9000f, 0.2500f, 0.8000f, 0.9000f, 0.1235f, 0.8000f)",
                Quad.of(0.1f, 0.2f, 0.9f, 0.25f, 0.8f, 0.9f, 0.12346f, 0.8f).toCode(),
            )
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `invalid image size is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { Quad.fromPixels(0, 10, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f) }
    }
}
