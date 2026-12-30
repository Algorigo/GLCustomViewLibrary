package com.algorigo.glcustomviewlibrary.alignment

import android.graphics.Canvas
import android.view.MotionEvent
import com.algorigo.glcustomviewlibrary.PressureRegion
import com.algorigo.glcustomviewlibrary.surface.withControlPoints
import kotlin.math.hypot
import kotlin.math.min

/**
 * Lets the user drag the control points of a region, or the whole region, to match the image.
 *
 * @param onDragged receives the region at its new position.
 */
internal class AlignmentEditor(
    private val frame: ImageFrame,
    density: Float,
    private val onDragged: (PressureRegion) -> Unit,
) {
    private val overlay = AlignmentOverlay(density)
    private val touchRadius = TOUCH_RADIUS_DP * density
    private val minTouchRadius = MIN_TOUCH_RADIUS_DP * density
    private val foreignTouchRadius = FOREIGN_TOUCH_RADIUS_DP * density
    private var drag: Drag? = null

    fun draw(canvas: Canvas, regions: List<PressureRegion>) {
        for (region in regions) overlay.draw(canvas, region, viewPoints(region), frame)
    }

    /** Returns whether the event belongs to a drag. */
    fun onTouchEvent(event: MotionEvent, regions: List<PressureRegion>): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> drag = startDrag(event, regions)
            MotionEvent.ACTION_MOVE -> drag?.let { move(it, event, regions) }
            MotionEvent.ACTION_POINTER_UP ->
                if (event.getPointerId(event.actionIndex) == drag?.pointerId) drag = null
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return (drag != null).also { drag = null }
        }
        return drag != null
    }

    fun cancel() {
        drag = null
    }

    private fun startDrag(event: MotionEvent, regions: List<PressureRegion>): Drag? {
        val x = event.x + frame.visibleX.start
        val y = event.y + frame.visibleY.start
        val touched = regions.filter { isInside(it, x, y) }
        var closest = touchRadius
        var found: Drag? = null
        // Later regions are drawn on top, so they win when two points are equally close.
        for (region in regions) {
            val points = viewPoints(region)
            val handles = handlesOf(points)
            for (point in region.shape.controlPoints.indices) {
                val distance = hypot(handles[point * 2] - x, handles[point * 2 + 1] - y)
                val reach = when {
                    touched.isEmpty() -> touchRadius
                    // Dense handles leave room between them, where the whole region can be grabbed.
                    region in touched -> reachBetweenHandles(handles, point)
                    // A touch inside a region is meant for that region, unless it is on the handle of another one.
                    else -> foreignTouchRadius
                }
                if (distance <= reach && distance <= closest) {
                    closest = distance
                    found = Drag(region.id, points, point, event)
                }
            }
        }
        if (found != null) return found
        return touched.lastOrNull()?.let { Drag(it.id, viewPoints(it), WHOLE_REGION, event) }
    }

    private fun move(drag: Drag, event: MotionEvent, regions: List<PressureRegion>) {
        val pointer = event.findPointerIndex(drag.pointerId)
        val region = regions.find { it.id == drag.regionId }
        if (pointer < 0 || region == null || region.shape.controlPoints.size * 2 != drag.startPoints.size) return
        val dx = event.getX(pointer) - drag.startX
        val dy = event.getY(pointer) - drag.startY
        val moved = drag.startPoints.copyOf()
        for (point in region.shape.controlPoints.indices) {
            if (drag.point == point || drag.point == WHOLE_REGION) {
                moved[point * 2] += dx
                moved[point * 2 + 1] += dy
            }
        }
        if (!frame.toImage(moved)) return
        // Positions that would fold the region are ignored; the drag continues from there.
        val shape = region.shape.withControlPoints(moved) ?: return
        if (shape != region.shape) onDragged(region.copy(shape = shape))
    }

    private fun viewPoints(region: PressureRegion): FloatArray {
        val points = region.shape.controlPoints
        return FloatArray(points.size * 2).also { frame.toView(points, it) }
    }

    /** Where the handles are drawn: points outside the view have theirs at its edge. */
    private fun handlesOf(viewPoints: FloatArray) = FloatArray(viewPoints.size) {
        viewPoints[it].coerceIn(if (it % 2 == 0) frame.visibleX else frame.visibleY)
    }

    private fun reachBetweenHandles(handles: FloatArray, point: Int): Float {
        var nearest = Float.MAX_VALUE
        for (other in handles.indices step 2) {
            if (other == point * 2) continue
            nearest = min(nearest, hypot(handles[other] - handles[point * 2], handles[other + 1] - handles[point * 2 + 1]))
        }
        return (nearest * REACH_TO_NEIGHBOUR).coerceIn(minTouchRadius, touchRadius)
    }

    /** Counts how often a line from the point to the right crosses the outline. */
    private fun isInside(region: PressureRegion, x: Float, y: Float): Boolean {
        val outline = outlineOf(frame.mapperFor(region.shape))
        var inside = false
        var previous = outline.size - 2
        for (current in outline.indices step 2) {
            val currentY = outline[current + 1]
            val previousY = outline[previous + 1]
            if ((currentY > y) != (previousY > y)) {
                val crossing = outline[current] + (y - currentY) / (previousY - currentY) * (outline[previous] - outline[current])
                if (x < crossing) inside = !inside
            }
            previous = current
        }
        return inside
    }

    /** @property startPoints view positions of all control points when the drag began. */
    private class Drag(val regionId: String, val startPoints: FloatArray, val point: Int, event: MotionEvent) {
        val pointerId = event.getPointerId(0)
        val startX = event.x
        val startY = event.y
    }

    private companion object {
        const val TOUCH_RADIUS_DP = 28f
        const val MIN_TOUCH_RADIUS_DP = 8f
        const val FOREIGN_TOUCH_RADIUS_DP = 12f
        const val REACH_TO_NEIGHBOUR = 0.45f
        const val WHOLE_REGION = -1
    }
}
