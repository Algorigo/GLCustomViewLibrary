package com.algorigo.glcustomviewlibrary.seat

import kotlin.math.sqrt

/** x points to the right of someone facing the seat, y up and z from the backrest towards the front of the seat. */
internal data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(factor: Float) = Vec3(x * factor, y * factor, z * factor)
    fun dot(other: Vec3) = x * other.x + y * other.y + z * other.z
    fun length() = sqrt(dot(this))
}
