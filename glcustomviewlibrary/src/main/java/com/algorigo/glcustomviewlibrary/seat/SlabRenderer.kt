package com.algorigo.glcustomviewlibrary.seat

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Draws one slab at a time: its visible sides, then the front or back face, whichever is seen. */
internal class SlabRenderer(density: Float) {

    val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val sides = Path()
    private val edges = Path()

    /** Outline of the face that was drawn last. */
    val face = Path()
    private var front = FloatArray(0)
    private var back = FloatArray(0)
    private var sideVisible = BooleanArray(0)

    /** Returns whether the front face is visible. */
    fun draw(canvas: Canvas, slab: Slab, camera: OrbitCamera): Boolean {
        val count = slab.front.size
        if (sideVisible.size != count) {
            front = FloatArray(count * 2)
            back = FloatArray(count * 2)
            sideVisible = BooleanArray(count)
        }
        for (i in 0 until count) {
            project(slab.front[i], camera, front, i)
            project(slab.back[i], camera, back, i)
            sideVisible[i] = isFacing(slab.sideNormals[i], slab.front[i], camera.eye)
        }
        buildSides(count)
        canvas.drawPath(sides, sidePaint)
        canvas.drawPath(edges, outlinePaint)

        val frontVisible = isFacing(slab.normal, slab.center, camera.eye)
        val backVisible = !frontVisible && !isFacing(slab.normal, slab.back[0], camera.eye)
        if (frontVisible || backVisible) {
            buildFace(if (frontVisible) front else back, count)
            canvas.drawPath(face, facePaint)
            canvas.drawPath(face, outlinePaint)
        }
        return frontVisible
    }

    private fun buildSides(count: Int) {
        sides.rewind()
        edges.rewind()
        for (i in 0 until count) {
            val next = (i + 1) % count
            if (sideVisible[i]) {
                sides.moveTo(front[i * 2], front[i * 2 + 1])
                sides.lineTo(front[next * 2], front[next * 2 + 1])
                sides.lineTo(back[next * 2], back[next * 2 + 1])
                sides.lineTo(back[i * 2], back[i * 2 + 1])
                sides.close()
                edges.moveTo(front[i * 2], front[i * 2 + 1])
                edges.lineTo(front[next * 2], front[next * 2 + 1])
                edges.moveTo(back[i * 2], back[i * 2 + 1])
                edges.lineTo(back[next * 2], back[next * 2 + 1])
            }
            if (sideVisible[i] != sideVisible[next]) {
                edges.moveTo(front[next * 2], front[next * 2 + 1])
                edges.lineTo(back[next * 2], back[next * 2 + 1])
            }
        }
    }

    private fun buildFace(points: FloatArray, count: Int) {
        face.rewind()
        face.moveTo(points[0], points[1])
        for (i in 1 until count) face.lineTo(points[i * 2], points[i * 2 + 1])
        face.close()
    }

    private fun project(point: Vec3, camera: OrbitCamera, out: FloatArray, index: Int) =
        camera.project(point.x, point.y, point.z, out, index * 2)

    /** Depends on the direction from the surface to the eye, not on the viewing direction, because of the perspective. */
    private fun isFacing(normal: Vec3, point: Vec3, eye: Vec3): Boolean =
        normal.x * (eye.x - point.x) + normal.y * (eye.y - point.y) + normal.z * (eye.z - point.z) > 0f
}
