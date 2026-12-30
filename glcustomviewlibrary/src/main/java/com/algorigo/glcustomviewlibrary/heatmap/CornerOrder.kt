package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.SensorRotation

/**
 * Reorders the corners of a quad (x, y pairs clockwise from the top left) so that they start at the corner where the
 * first sensor is shown, followed by the end of the first sensor row, the last sensor and the start of the last row.
 */
internal fun orientCorners(corners: FloatArray, rotation: SensorRotation, mirrored: Boolean, out: FloatArray) {
    for (sensorCorner in 0 until 4) {
        val unrotated = if (mirrored) sensorCorner xor 1 else sensorCorner
        val shown = (unrotated + rotation.ordinal) % 4
        out[sensorCorner * 2] = corners[shown * 2]
        out[sensorCorner * 2 + 1] = corners[shown * 2 + 1]
    }
}
