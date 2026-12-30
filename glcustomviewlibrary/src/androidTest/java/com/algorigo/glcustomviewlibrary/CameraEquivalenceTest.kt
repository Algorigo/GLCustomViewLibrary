package com.algorigo.glcustomviewlibrary

import android.opengl.Matrix
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.algorigo.glcustomviewlibrary.surface.QuadMapper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Version 1 placed maps with a 3D camera (look-at, frustum, centre and two axis vectors). Shows that a [Quad]
 * with the four projected corners reproduces the position of every other point of such a map.
 */
@RunWith(AndroidJUnit4::class)
class CameraEquivalenceTest {

    @Test
    fun fourCornersReplaceTheCamera() {
        val view = FloatArray(16).also { Matrix.setLookAtM(it, 0, 50f, 60f, 90f, -15f, -15f, -13f, -13f, 15f, -15f) }
        val projection = FloatArray(16).also { Matrix.frustumM(it, 0, -0.3f, 0.06f, -0.1f, 0.27f, 1f, 200f) }
        val camera = FloatArray(16).also { Matrix.multiplyMM(it, 0, projection, 0, view, 0) }

        /** x and y from 0 to 1 across the map, result in view coordinates from 0 to 1. */
        fun project(x: Float, y: Float): FloatArray {
            val a = x * 2 - 1
            val b = 1 - y * 2
            val point = floatArrayOf(-12f - 6f * a - 0.3f * b, 5f + 0.5f * a - 1.5f * b, 20f + 0.7f * a - 8f * b, 1f)
            val out = FloatArray(4).also { Matrix.multiplyMV(it, 0, camera, 0, point, 0) }
            return floatArrayOf((out[0] / out[3] + 1) / 2, (1 - out[1] / out[3]) / 2)
        }

        val corners = project(0f, 0f) + project(1f, 0f) + project(1f, 1f) + project(0f, 1f)
        val mapper = QuadMapper(corners)
        for (row in 0..10) for (column in 0..10) {
            val expected = project(column / 10f, row / 10f)
            val actual = FloatArray(2).also { mapper.map(column / 10f, row / 10f, it, 0) }
            assertEquals(expected[0], actual[0], 5e-5f)
            assertEquals(expected[1], actual[1], 5e-5f)
        }
    }
}
