package com.algorigo.glcustomviewlibrary.seat

import com.algorigo.glcustomviewlibrary.SeatModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatGeometryTest {

    private val models = listOf(
        SeatModel(reclineDegrees = 0f),
        SeatModel(reclineDegrees = 20f),
        SeatModel(reclineDegrees = 80f),
        SeatModel(cushionWidth = 2f, cushionDepth = 0.5f, cushionThickness = 0.8f, backrestWidth = 0.6f, reclineDegrees = 45f),
        SeatModel(backrestThickness = 0.7f, hasHeadrest = false),
    )

    /** Compares the drawing order with the part that a ray from the eye really hits first. */
    @Test
    fun `nearer parts are drawn later at every angle`() {
        var overlaps = 0
        for (model in models) {
            val geometry = SeatGeometry(model)
            val slabs = listOfNotNull(geometry.cushion, geometry.backrest, geometry.headrest)
            val targets = slabs.flatMap { slab -> listOf(slab.front, slab.back).flatMap { face -> face.map { slab.center + (it - slab.center) * 0.97f } } }
            forEachAngle { yaw, pitch ->
                val eye = cameraFor(geometry, yaw, pitch).eye
                val order = geometry.drawOrder(eye)
                assertEquals(slabs.toSet(), order.toSet())
                for (target in targets) {
                    val hits = slabs.mapNotNull { slab -> distanceTo(slab, eye, target - eye)?.let { slab to it } }
                    if (hits.size < 2) continue
                    overlaps++
                    assertSame("$model yaw=$yaw pitch=$pitch", hits.minBy { it.second }.first, hits.maxBy { order.indexOf(it.first) }.first)
                }
            }
        }
        assertTrue("The test must see overlapping parts", overlaps > 1000)
    }

    @Test
    fun `the whole seat stays inside the view at every angle`() {
        val out = FloatArray(2)
        for (model in models) {
            val geometry = SeatGeometry(model)
            val points = listOfNotNull(geometry.cushion, geometry.backrest, geometry.headrest).flatMap { it.front + it.back }
            for ((width, height) in listOf(1080 to 1920, 1200 to 500, 300 to 2000)) forEachAngle { yaw, pitch ->
                val camera = cameraFor(geometry, yaw, pitch, width, height)
                for (point in points) {
                    camera.project(point.x, point.y, point.z, out, 0)
                    assertTrue("${out.asList()}", out[0] in -0.5f..width + 0.5f && out[1] in -0.5f..height + 0.5f)
                }
            }
        }
    }

    @Test
    fun `directions match the documentation`() {
        val geometry = SeatGeometry(SeatModel())
        assertEquals(1f, geometry.cushion.normal.y, 1e-6f)
        assertTrue(geometry.backrest.normal.z > 0.9f)

        val front = project(geometry, 0f, 10f, Vec3(0.5f, 0f, 1f))
        assertTrue("right of the seat is on the right", front[0] > 500f)
        val above = project(geometry, 0f, 10f, geometry.backrest.front[8])
        assertTrue("the backrest is above the cushion", above[1] < front[1])
        // The near side follows a finger that moves right (yaw decreases) and down (pitch increases).
        val near = Vec3(0f, geometry.center.y, geometry.center.z + 0.5f)
        assertTrue(project(geometry, -10f, 0f, near)[0] > project(geometry, 0f, 0f, near)[0])
        assertTrue(project(geometry, 0f, 10f, near)[1] > project(geometry, 0f, 0f, near)[1])
    }

    @Test
    fun `invalid proportions are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { SeatModel(cushionWidth = 0f) }
        assertThrows(IllegalArgumentException::class.java) { SeatModel(reclineDegrees = -5f) }
        assertThrows(IllegalArgumentException::class.java) { SeatModel(backrestHeight = Float.NaN) }
    }

    private fun project(geometry: SeatGeometry, yaw: Float, pitch: Float, point: Vec3): FloatArray =
        FloatArray(2).also { cameraFor(geometry, yaw, pitch).project(point.x, point.y, point.z, it, 0) }

    private fun cameraFor(geometry: SeatGeometry, yaw: Float, pitch: Float, width: Int = 1000, height: Int = 1000) =
        OrbitCamera(geometry.center, geometry.points).apply { update(yaw, pitch, width, height) }

    private fun forEachAngle(check: (Float, Float) -> Unit) {
        for (yaw in -180 until 180 step 5) for (pitch in -10..80 step 10) check(yaw.toFloat(), pitch.toFloat())
    }

    /** Where a ray enters the slab, as a multiple of [direction], or null if it misses. */
    private fun distanceTo(slab: Slab, eye: Vec3, direction: Vec3): Float? {
        var enter = 0f
        var leave = Float.POSITIVE_INFINITY
        fun clip(normal: Vec3, point: Vec3) {
            val towards = normal.dot(direction)
            val distance = normal.dot(point - eye)
            when {
                towards < 0f -> enter = maxOf(enter, distance / towards)
                towards > 0f -> leave = minOf(leave, distance / towards)
                distance < 0f -> leave = -1f
            }
        }
        clip(slab.normal, slab.front[0])
        clip(slab.normal * -1f, slab.back[0])
        slab.sideNormals.forEachIndexed { i, normal -> clip(normal, slab.front[i]) }
        return if (enter < leave - 1e-5f) enter else null
    }
}
