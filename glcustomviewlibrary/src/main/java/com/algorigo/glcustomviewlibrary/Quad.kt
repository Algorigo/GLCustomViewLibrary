package com.algorigo.glcustomviewlibrary

import com.algorigo.glcustomviewlibrary.surface.controlPointsOf
import com.algorigo.glcustomviewlibrary.surface.formatCoordinates
import com.algorigo.glcustomviewlibrary.surface.mapper
import com.algorigo.glcustomviewlibrary.surface.toCoordinates
import com.algorigo.glcustomviewlibrary.surface.toUnitPoints
import kotlin.math.abs

/**
 * A flat sensor mat, given by its four corners in the image.
 *
 * Any perspective view of a flat mat is such a quad, so no camera or axis settings are needed. Corners may lie outside
 * the image, but they must form a convex shape.
 *
 * @throws IllegalArgumentException if the corners are not finite or do not form a convex quadrilateral.
 */
data class Quad(
    val topLeft: UnitPoint,
    val topRight: UnitPoint,
    val bottomRight: UnitPoint,
    val bottomLeft: UnitPoint,
) : SurfaceShape {

    /** Clockwise from the top left. */
    override val controlPoints: List<UnitPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)

    init {
        require(isConvex(controlPoints.toCoordinates())) {
            "Corners must form a convex quadrilateral in order around the mat: $this"
        }
    }

    override fun toCode(): String = "Quad.of(${formatCoordinates(controlPoints)})"

    override fun toCurvedSurface(columns: Int, rows: Int): CurvedSurface =
        CurvedSurface(columns, rows, controlPointsOf(mapper(), columns, rows))

    companion object {
        /** The whole image. */
        val FULL: Quad = of(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

        /** Creates a quad from image coordinates (0..1). */
        fun of(
            topLeftX: Float, topLeftY: Float,
            topRightX: Float, topRightY: Float,
            bottomRightX: Float, bottomRightY: Float,
            bottomLeftX: Float, bottomLeftY: Float,
        ): Quad = Quad(
            UnitPoint(topLeftX, topLeftY),
            UnitPoint(topRightX, topRightY),
            UnitPoint(bottomRightX, bottomRightY),
            UnitPoint(bottomLeftX, bottomLeftY),
        )

        /** Creates a quad from pixel positions read in an image editor. Sizes and positions must use the same image. */
        fun fromPixels(
            imageWidth: Int, imageHeight: Int,
            topLeftX: Float, topLeftY: Float,
            topRightX: Float, topRightY: Float,
            bottomRightX: Float, bottomRightY: Float,
            bottomLeftX: Float, bottomLeftY: Float,
        ): Quad {
            val corners = floatArrayOf(
                topLeftX, topLeftY, topRightX, topRightY, bottomRightX, bottomRightY, bottomLeftX, bottomLeftY,
            ).toUnitPoints(imageWidth, imageHeight)
            return Quad(corners[0], corners[1], corners[2], corners[3])
        }

        /** Four turns in the same direction, none of them flat. Either winding is fine: the mat may appear mirrored. */
        internal fun isConvex(corners: FloatArray): Boolean {
            if (corners.any { it.isNaN() || it.isInfinite() }) return false
            var direction = 0f
            for (i in 0 until 4) {
                val a = i * 2
                val b = (i + 1) % 4 * 2
                val c = (i + 2) % 4 * 2
                val cross = (corners[b] - corners[a]) * (corners[c + 1] - corners[b + 1]) -
                    (corners[b + 1] - corners[a + 1]) * (corners[c] - corners[b])
                if (abs(cross) < MIN_CROSS || cross * direction < 0) return false
                direction = cross
            }
            return true
        }

        private const val MIN_CROSS = 1e-6f
    }
}
