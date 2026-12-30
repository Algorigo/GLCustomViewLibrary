package com.algorigo.glcustomviewlibrary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorScaleTest {

    /** Colours of the 1.2.0 default palette (ColorMapperDefault) at 0 %, 5 %, ... 100 %. */
    private val previousDefault = longArrayOf(
        0x00000081, 0xB40000AD, 0xFF0000E2, 0xFF000CFF, 0xFF003AFF, 0xFF0068FF, 0xFF0095FF, 0xFF00C1FF, 0xFF00F1FF,
        0xFF22FFDB, 0xFF49FFB4, 0xFF7AFF83, 0xFFA5FF58, 0xFFD6FF27, 0xFFFCFD01, 0xFFFFC700, 0xFFFF9B00, 0xFFFF7200,
        0xFFFF4000, 0xFFFF0E00, 0xFFE30000,
    ).map { it.toInt() }

    @Test
    fun `rainbow keeps the look of the previous default palette`() {
        previousDefault.forEachIndexed { step, expected ->
            val actual = ColorScale.Rainbow.colorAt(step / 20f)
            for (shift in 0..24 step 8) {
                val difference = abs((expected ushr shift and 0xFF) - (actual ushr shift and 0xFF))
                assertTrue("${step * 5} %: ${expected.toUInt().toString(16)} ${actual.toUInt().toString(16)}", difference <= 14)
            }
        }
    }

    @Test
    fun `gradient blends all channels and clamps`() {
        val scale = ColorScale.gradient(0.25f to 0x00000000, 0.75f to 0xFF804020.toInt())
        assertEquals(0x00000000, scale.colorAt(0f))
        assertEquals(0x80402010.toInt(), scale.colorAt(0.5f))
        assertEquals(0xFF804020.toInt(), scale.colorAt(0.9f))
    }

    @Test
    fun `idle areas are invisible`() {
        assertEquals(0, ColorScale.Rainbow.colorAt(0f) ushr 24)
        assertEquals(0, ColorScale.BlueWhite.colorAt(0f) ushr 24)
    }

    @Test
    fun `invalid stops are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { ColorScale.gradient() }
        assertThrows(IllegalArgumentException::class.java) { ColorScale.gradient(0.5f to 0, 0.5f to 1) }
        assertThrows(IllegalArgumentException::class.java) { ColorScale.gradient(0f to 0, 1.5f to 1) }
    }
}
