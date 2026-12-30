package com.algorigo.glcustomviewlibrary

/**
 * Proportions of the seat drawn by [SeatModelView]. Only the ratios matter; the seat is always scaled to fit the view.
 *
 * @property reclineDegrees how far the backrest leans back from upright.
 */
data class SeatModel(
    val cushionWidth: Float = 1f,
    val cushionDepth: Float = 1f,
    val cushionThickness: Float = 0.24f,
    val backrestWidth: Float = 1f,
    val backrestHeight: Float = 1.3f,
    val backrestThickness: Float = 0.2f,
    val reclineDegrees: Float = 15f,
    val hasHeadrest: Boolean = true,
) {
    init {
        val sizes = listOf(cushionWidth, cushionDepth, cushionThickness, backrestWidth, backrestHeight, backrestThickness)
        require(sizes.all { it > 0f && !it.isInfinite() }) { "Sizes must be positive: $this" }
        require(reclineDegrees in 0f..MAX_RECLINE) { "reclineDegrees must be within 0..$MAX_RECLINE: $reclineDegrees" }
    }

    private companion object {
        const val MAX_RECLINE = 80f
    }
}

/** The surfaces of a [SeatModel] that can show a heat map. Values are laid out as seen by someone facing the seat. */
enum class SeatSurface {
    /** The seating area. The top of the map is at the backrest. */
    CUSHION,

    /** The front of the backrest. */
    BACKREST,
}

/**
 * A sensor mat on a surface of the seat in a [SeatModelView].
 *
 * @property id names the map in [SeatModelView.setValues].
 * @property margin free space on each side of the mat, relative to the size of the surface.
 */
data class SeatSurfaceMap(
    val id: String,
    val surface: SeatSurface,
    val sensor: SensorMap,
    val margin: Float = 0.1f,
) {
    init {
        require(margin >= 0f && margin < 0.5f) { "margin must be at least 0 and below 0.5: $margin" }
    }
}
