package com.algorigo.glcustomviewlibrary.surface

/** Perspective mapping of the unit square to a convex quad (x, y pairs clockwise from the top left). */
internal class QuadMapper(corners: FloatArray) : SurfaceMapper {

    private val originX = corners[0]
    private val originY = corners[1]
    private val xu: Float
    private val xv: Float
    private val yu: Float
    private val yv: Float
    private val wu: Float
    private val wv: Float

    init {
        val rightX = corners[2] - corners[4]
        val rightY = corners[3] - corners[5]
        val bottomX = corners[6] - corners[4]
        val bottomY = corners[7] - corners[5]
        // Zero for a parallelogram, which has no perspective.
        val skewX = corners[0] - corners[2] + corners[4] - corners[6]
        val skewY = corners[1] - corners[3] + corners[5] - corners[7]
        val area = rightX * bottomY - rightY * bottomX
        wu = (skewX * bottomY - skewY * bottomX) / area
        wv = (rightX * skewY - rightY * skewX) / area
        xu = corners[2] - corners[0] + wu * corners[2]
        xv = corners[6] - corners[0] + wv * corners[6]
        yu = corners[3] - corners[1] + wu * corners[3]
        yv = corners[7] - corners[1] + wv * corners[7]
    }

    override fun map(u: Float, v: Float, out: FloatArray, index: Int) {
        val w = wu * u + wv * v + 1
        out[index] = (xu * u + xv * v + originX) / w
        out[index + 1] = (yu * u + yv * v + originY) / w
    }
}
