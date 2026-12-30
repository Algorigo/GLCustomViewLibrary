package com.algorigo.glcustomviewlibrary.seat

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A perspective camera that circles [center] and shows all [points] at every angle, without changing the scale.
 *
 * The eye stays outside the sphere around the points, so all of them are in front of the camera.
 */
internal class OrbitCamera(private val center: Vec3, points: List<Vec3>) {

    private val distance = points.maxOf { (it - center).length() } / sin(HALF_VIEW_ANGLE)

    // Largest slopes at which any point can appear. Turning keeps the distance of a point from the vertical axis, so
    // it never gets further to the side than that; upwards only the distance from the centre is a limit.
    private val horizontalSlope = points.maxOf { slope(it - center, hypot(it.x - center.x, it.z - center.z)) }
    private val verticalSlope = points.maxOf { slope(it - center, (it - center).length()) }

    var eye: Vec3 = center
        private set
    private var right = center
    private var up = center
    private var forward = center
    private var centerX = 0f
    private var centerY = 0f
    private var scale = 0f

    /** Angles in degrees; both 0 looks straight at the front of the seat. */
    fun update(yaw: Float, pitch: Float, width: Int, height: Int) {
        val yawRadians = Math.toRadians(yaw.toDouble()).toFloat()
        val pitchRadians = Math.toRadians(pitch.toDouble()).toFloat()
        val sinYaw = sin(yawRadians)
        val cosYaw = cos(yawRadians)
        val sinPitch = sin(pitchRadians)
        val cosPitch = cos(pitchRadians)
        forward = Vec3(-sinYaw * cosPitch, -sinPitch, -cosYaw * cosPitch)
        right = Vec3(cosYaw, 0f, -sinYaw)
        up = Vec3(-sinYaw * sinPitch, cosPitch, -cosYaw * sinPitch)
        eye = center - forward * distance
        centerX = width / 2f
        centerY = height / 2f
        scale = min(width / horizontalSlope, height / verticalSlope) / 2f
    }

    /** Writes the view position of the point to [out] at [index] and [index] + 1. */
    fun project(x: Float, y: Float, z: Float, out: FloatArray, index: Int) {
        val dx = x - eye.x
        val dy = y - eye.y
        val dz = z - eye.z
        val depth = dx * forward.x + dy * forward.y + dz * forward.z
        out[index] = centerX + (dx * right.x + dy * right.y + dz * right.z) / depth * scale
        out[index + 1] = centerY - (dx * up.x + dy * up.y + dz * up.z) / depth * scale
    }

    /** Upper limit of sideways offset / depth for a point that moves at most [reach] sideways. */
    private fun slope(offset: Vec3, reach: Float): Float {
        val radius = offset.length()
        // Where a line from the eye touches the sphere that the point moves on.
        val touching = radius * sqrt(1 - (radius / distance) * (radius / distance))
        val sideways = min(reach, touching)
        return sideways / (distance - sqrt(abs(radius * radius - sideways * sideways)))
    }

    private companion object {
        const val HALF_VIEW_ANGLE = 0.26f // about 15 degrees
    }
}
