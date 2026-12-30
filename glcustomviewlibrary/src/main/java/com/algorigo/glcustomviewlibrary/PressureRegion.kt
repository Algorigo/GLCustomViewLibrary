package com.algorigo.glcustomviewlibrary

/**
 * A sensor mat placed on the seat image of a [PressureMapView].
 *
 * @property id names the region in [PressureMapView.setValues].
 * @property shape where the mat appears in the image.
 */
data class PressureRegion(val id: String, val shape: SurfaceShape, val sensor: SensorMap)
