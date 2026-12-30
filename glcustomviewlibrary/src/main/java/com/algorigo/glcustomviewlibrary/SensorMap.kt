package com.algorigo.glcustomviewlibrary

/** A clockwise turn. */
enum class SensorRotation { NONE, CLOCKWISE_90, CLOCKWISE_180, CLOCKWISE_270 }

/**
 * Describes a sensor mat and how its values are turned into colours, independent of where it is drawn.
 *
 * @property mirrored flips the sensor data left to right. Applied before [rotation].
 * @property rotation turns the sensor data clockwise, for mats that are mounted rotated.
 * @property valueRange sensor values shown as the start and end of [colorScale]. Values outside are clamped.
 * @property smoothing number of smoothing passes, 0 to show the plain interpolation.
 * @property softEdges fades the map to zero at its border instead of ending in a hard edge: over the outer half of the
 * outermost sensor cells of a grid, or over 5 % of the mat for scattered sensors.
 */
data class SensorMap(
    val layout: SensorLayout,
    val rotation: SensorRotation = SensorRotation.NONE,
    val mirrored: Boolean = false,
    val valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    val colorScale: ColorScale = ColorScale.Rainbow,
    val smoothing: Int = 2,
    val softEdges: Boolean = true,
) {
    init {
        val start = valueRange.start
        val end = valueRange.endInclusive
        require(start < end && !start.isInfinite() && !end.isInfinite()) { "valueRange must be finite and not empty: $valueRange" }
        require(smoothing >= 0) { "smoothing must not be negative: $smoothing" }
    }
}
