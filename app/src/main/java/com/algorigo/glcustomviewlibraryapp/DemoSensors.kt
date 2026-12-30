package com.algorigo.glcustomviewlibraryapp

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.exp
import kotlin.math.sin

/** Simulated pressure of a person who shifts their weight slowly. */
object DemoSensors {

    const val CUSHION_SIZE = 8
    const val BACKREST_SIZE = 6

    class Reading(val cushion: FloatArray, val backrest: FloatArray)

    fun readings(): Flow<Reading> = flow {
        var time = 0f
        while (true) {
            emit(Reading(grid(CUSHION_SIZE, time, ::cushionPressure), grid(BACKREST_SIZE, time, ::backrestPressure)))
            time += INTERVAL_MS / 1000f
            delay(INTERVAL_MS)
        }
    }

    /** Two legs that run from the backrest to the front edge. x and y are 0..1 with y = 0 at the backrest. */
    private fun cushionPressure(x: Float, y: Float, time: Float): Float {
        val shift = 0.15f * sin(time)
        val hips = 0.35f * spot(x, y, 0.3f, 0.3f, 0.16f) + 0.35f * spot(x, y, 0.7f, 0.3f, 0.16f)
        val left = (0.85f + shift) * spot(x, 0f, 0.25f, 0f, 0.11f)
        val right = (0.85f - shift) * spot(x, 0f, 0.75f, 0f, 0.11f)
        val length = if (y < 0.85f) 1f else 0.3f
        return (left + right) * length + hips
    }

    private fun backrestPressure(x: Float, y: Float, time: Float): Float {
        val lean = 0.3f + 0.15f * sin(time * 0.7f)
        return lean * (spot(x, y, 0.25f, 0.25f, 0.13f) + spot(x, y, 0.75f, 0.25f, 0.13f)) + 0.4f * spot(x, y, 0.5f, 0.8f, 0.2f)
    }

    private fun grid(size: Int, time: Float, pressure: (Float, Float, Float) -> Float) =
        FloatArray(size * size) { pressure((it % size + 0.5f) / size, (it / size + 0.5f) / size, time) }

    private fun spot(x: Float, y: Float, centerX: Float, centerY: Float, size: Float): Float {
        val dx = (x - centerX) / size
        val dy = (y - centerY) / size
        return exp(-(dx * dx + dy * dy) / 2)
    }

    private const val INTERVAL_MS = 50L
}
