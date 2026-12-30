package com.algorigo.glcustomviewlibrary

/**
 * Where a sensor mat appears in the seat image: a flat [Quad] or a [CurvedSurface].
 *
 * All positions are image coordinates (0..1, y pointing down) and describe the outer edge of the mat.
 */
sealed interface SurfaceShape {

    /** The points that define the shape, and that the alignment editor lets the user drag. */
    val controlPoints: List<UnitPoint>

    /** Kotlin code that recreates this shape, e.g. to paste a position found with the alignment editor. */
    fun toCode(): String

    /**
     * A curved surface at the same place with the given number of control points, as a start for following the
     * curves of a seat or for adding detail. Existing points only stay exactly where they are if new ones are added
     * between them, e.g. from 4 to 7 per side.
     *
     * @throws IllegalArgumentException for fewer than 2 x 2 points, or if this surface is twisted so strongly that the
     * additional points would fold over each other.
     */
    fun toCurvedSurface(columns: Int = 4, rows: Int = 4): CurvedSurface
}
