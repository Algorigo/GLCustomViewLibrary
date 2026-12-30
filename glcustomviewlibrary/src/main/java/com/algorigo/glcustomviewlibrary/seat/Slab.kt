package com.algorigo.glcustomviewlibrary.seat

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A board with rounded corners: a convex outline on the front face, extended backwards by [thickness].
 *
 * @param center middle of the front face.
 * @param right direction to the right on the front face, unit length.
 * @param up direction upwards on the front face, unit length, perpendicular to [right].
 */
internal class Slab(
    val center: Vec3,
    private val right: Vec3,
    private val up: Vec3,
    val width: Float,
    val height: Float,
    val thickness: Float,
    cornerRadius: Float,
) {
    /** Points out of the front face. */
    val normal = Vec3(
        right.y * up.z - right.z * up.y,
        right.z * up.x - right.x * up.z,
        right.x * up.y - right.y * up.x,
    )

    /** Outline of the front and back face, clockwise from the top left as seen from the front. */
    val front: List<Vec3>
    val back: List<Vec3>

    /** Outward direction of the side between outline point i and i + 1. */
    val sideNormals: List<Vec3>

    init {
        val outline = roundedRectangle(cornerRadius)
        front = outline.map { (x, y) -> pointOnFront(x, y) }
        back = front.map { it - normal * thickness }
        sideNormals = front.indices.map { i ->
            val edge = front[(i + 1) % front.size] - front[i]
            // Clockwise outline: the outside is to the left of each edge.
            right * -edge.dot(up) + up * edge.dot(right)
        }
    }

    /** Position on the front face; x and y are measured from its centre. */
    fun pointOnFront(x: Float, y: Float): Vec3 = center + right * x + up * y

    private fun roundedRectangle(radius: Float): List<Pair<Float, Float>> {
        val x = width / 2 - radius
        val y = height / 2 - radius
        val corners = listOf(-x to y, x to y, x to -y, -x to -y)
        return corners.flatMapIndexed { corner, (centerX, centerY) ->
            (0..CORNER_SEGMENTS).map { step ->
                val angle = PI.toFloat() * (1f - (corner + step / CORNER_SEGMENTS.toFloat()) / 2f)
                centerX + cos(angle) * radius to centerY + sin(angle) * radius
            }
        }
    }

    private companion object {
        const val CORNER_SEGMENTS = 5
    }
}
