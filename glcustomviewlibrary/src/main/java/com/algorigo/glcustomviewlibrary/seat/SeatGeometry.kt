package com.algorigo.glcustomviewlibrary.seat

import com.algorigo.glcustomviewlibrary.SeatModel
import com.algorigo.glcustomviewlibrary.SeatSurface
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The three-dimensional shape of a [SeatModel].
 *
 * The backrest starts at the rear top edge of the cushion and lies completely behind it, so the plane z = 0 separates
 * the cushion from the backrest and headrest. [drawOrder] relies on that.
 */
internal class SeatGeometry(private val model: SeatModel) {

    private val rightwards = Vec3(1f, 0f, 0f)
    private val alongBackrest: Vec3

    val cushion: Slab
    val backrest: Slab
    val headrest: Slab?

    /** All corners of the seat and the point it turns around. */
    val points: List<Vec3>
    val center: Vec3

    private val cushionFirst: List<Slab>
    private val cushionFirstHeadBeforeBack: List<Slab>
    private val cushionLast: List<Slab>
    private val cushionLastHeadBeforeBack: List<Slab>

    init {
        val recline = Math.toRadians(model.reclineDegrees.toDouble()).toFloat()
        alongBackrest = Vec3(0f, cos(recline), -sin(recline))
        cushion = Slab(
            center = Vec3(0f, 0f, model.cushionDepth / 2),
            right = rightwards,
            up = Vec3(0f, 0f, -1f),
            width = model.cushionWidth,
            height = model.cushionDepth,
            thickness = model.cushionThickness,
            cornerRadius = min(model.cushionWidth, model.cushionDepth) * CORNER_RADIUS,
        )
        backrest = Slab(
            center = alongBackrest * (model.backrestHeight / 2),
            right = rightwards,
            up = alongBackrest,
            width = model.backrestWidth,
            height = model.backrestHeight,
            thickness = model.backrestThickness,
            cornerRadius = min(model.backrestWidth, model.backrestHeight) * CORNER_RADIUS,
        )
        headrest = if (model.hasHeadrest) createHeadrest() else null

        val head = listOfNotNull(headrest)
        cushionFirst = listOf(cushion, backrest) + head
        cushionFirstHeadBeforeBack = listOf(cushion) + head + backrest
        cushionLast = listOf(backrest) + head + cushion
        cushionLastHeadBeforeBack = head + backrest + cushion

        points = cushionFirst.flatMap { it.front + it.back }
        center = Vec3(
            0f,
            (points.minOf { it.y } + points.maxOf { it.y }) / 2,
            (points.minOf { it.z } + points.maxOf { it.z }) / 2,
        )
    }

    /** The parts from back to front as seen from [eye]. Parts never overlap a part that is drawn before them wrongly. */
    fun drawOrder(eye: Vec3): List<Slab> {
        val inFrontOfBackrest = eye.z > 0f
        val aboveBackrest = eye.dot(alongBackrest) > model.backrestHeight
        return when {
            inFrontOfBackrest -> if (aboveBackrest) cushionLast else cushionLastHeadBeforeBack
            else -> if (aboveBackrest) cushionFirst else cushionFirstHeadBeforeBack
        }
    }

    fun slabOf(surface: SeatSurface): Slab = when (surface) {
        SeatSurface.CUSHION -> cushion
        SeatSurface.BACKREST -> backrest
    }

    private fun createHeadrest(): Slab {
        val width = model.backrestWidth * HEADREST_WIDTH
        val height = width * HEADREST_ASPECT
        val thickness = model.backrestThickness * HEADREST_THICKNESS
        val inset = backrest.normal * ((model.backrestThickness - thickness) / 2)
        return Slab(
            center = alongBackrest * (model.backrestHeight * (1 + HEADREST_GAP) + height / 2) - inset,
            right = rightwards,
            up = alongBackrest,
            width = width,
            height = height,
            thickness = thickness,
            cornerRadius = height * HEADREST_CORNER_RADIUS,
        )
    }

    private companion object {
        const val CORNER_RADIUS = 0.14f
        const val HEADREST_WIDTH = 0.42f
        const val HEADREST_ASPECT = 0.7f
        const val HEADREST_THICKNESS = 0.8f
        const val HEADREST_GAP = 0.02f
        const val HEADREST_CORNER_RADIUS = 0.3f
    }
}
