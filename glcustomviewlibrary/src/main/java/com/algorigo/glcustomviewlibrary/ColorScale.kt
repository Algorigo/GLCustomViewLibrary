package com.algorigo.glcustomviewlibrary

import kotlin.math.roundToInt

/** Maps a pressure between 0 (lowest) and 1 (highest) to an ARGB colour. */
fun interface ColorScale {
    fun colorAt(fraction: Float): Int

    companion object {
        /** Transparent, blue, cyan, yellow, red. */
        val Rainbow: ColorScale = gradient(
            0f to 0x00000081,
            0.071f to 0xFF0000C1.toInt(),
            0.135f to 0xFF0000FF.toInt(),
            0.426f to 0xFF09FFF6.toInt(),
            0.692f to 0xFFFEFC04.toInt(),
            0.967f to 0xFFFD0000.toInt(),
            1f to 0xFFE30000.toInt(),
        )

        /** Transparent, blue, white. Reads well on dark seat images. */
        val BlueWhite: ColorScale = gradient(
            0f to 0x000000FF,
            0.2f to 0xC80010FF.toInt(),
            0.4f to 0xFF2438FF.toInt(),
            0.75f to 0xFFD2D8FF.toInt(),
            1f to 0xFFFFFFFF.toInt(),
        )

        /** Blends linearly between (fraction, ARGB colour) pairs, which must be in ascending order. */
        fun gradient(vararg stops: Pair<Float, Int>): ColorScale {
            require(stops.isNotEmpty()) { "At least one colour is required" }
            val positions = FloatArray(stops.size) { stops[it].first }
            val colors = IntArray(stops.size) { stops[it].second }
            require(positions.all { it in 0f..1f }) { "Positions must be within 0..1: ${positions.asList()}" }
            for (i in 1 until positions.size) {
                require(positions[i] > positions[i - 1]) { "Positions must be ascending: ${positions.asList()}" }
            }
            return Gradient(positions, colors)
        }
    }

    private class Gradient(private val positions: FloatArray, private val colors: IntArray) : ColorScale {
        override fun colorAt(fraction: Float): Int {
            if (fraction <= positions.first()) return colors.first()
            if (fraction >= positions.last()) return colors.last()
            var next = 1
            while (positions[next] < fraction) next++
            val t = (fraction - positions[next - 1]) / (positions[next] - positions[next - 1])
            return blend(colors[next - 1], colors[next], t)
        }

        private fun blend(from: Int, to: Int, t: Float): Int {
            var result = 0
            for (shift in 24 downTo 0 step 8) {
                val a = from ushr shift and 0xFF
                val b = to ushr shift and 0xFF
                result = result or ((a + (b - a) * t).roundToInt() shl shift)
            }
            return result
        }
    }
}
