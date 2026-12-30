package com.algorigo.glcustomviewlibrary

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.algorigo.glcustomviewlibrary.heatmap.HeatmapLayers
import com.algorigo.glcustomviewlibrary.seat.OrbitCamera
import com.algorigo.glcustomviewlibrary.seat.SeatGeometry
import com.algorigo.glcustomviewlibrary.seat.Slab
import com.algorigo.glcustomviewlibrary.seat.SlabRenderer
import com.algorigo.glcustomviewlibrary.seat.Vec3
import kotlin.math.abs

/**
 * Shows pressure heat maps on a simple three-dimensional seat that can be turned with a finger.
 *
 * The seat is drawn by the view itself from a [SeatModel]. To show maps on your own seat image, which cannot be
 * turned, use [PressureMapView].
 *
 * ```
 * view.maps = listOf(
 *     SeatSurfaceMap("cushion", SeatSurface.CUSHION, SensorMap(SensorLayout.Grid(8, 8))),
 * )
 * view.setValues("cushion", values)
 * ```
 */
class SeatModelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val layers = HeatmapLayers(::postInvalidateOnAnimation)
    private val renderer = SlabRenderer(density)
    private var geometry = SeatGeometry(SeatModel())
    private var camera = OrbitCamera(geometry.center, geometry.points)
    private var placedMaps: List<PlacedMap> = emptyList()
    private val corners = FloatArray(8)

    /** Proportions of the seat. */
    var model: SeatModel = SeatModel()
        set(value) {
            field = value
            geometry = SeatGeometry(value)
            camera = OrbitCamera(geometry.center, geometry.points)
            placeMaps()
            invalidate()
        }

    /**
     * The sensor mats on the seat. Values are kept while the sensor layout of an id stays the same.
     *
     * @throws IllegalArgumentException if two maps have the same id.
     */
    var maps: List<SeatSurfaceMap> = emptyList()
        set(value) {
            val copy = value.toList()
            layers.configure(copy.map { it.id to it.sensor })
            field = copy
            placeMaps()
        }

    /** Horizontal viewing angle. 0 looks at the front, positive values move around towards the right of the view. */
    var yawDegrees: Float = DEFAULT_YAW
        set(value) {
            require(!value.isNaN() && !value.isInfinite()) { "yawDegrees must be finite: $value" }
            field = value % 360f
            invalidate()
        }

    /** Vertical viewing angle. 0 looks from the side, larger values from above. Kept within -10..80. */
    var pitchDegrees: Float = DEFAULT_PITCH
        set(value) {
            require(!value.isNaN() && !value.isInfinite()) { "pitchDegrees must be finite: $value" }
            field = value.coerceIn(MIN_PITCH, MAX_PITCH)
            invalidate()
        }

    /** Whether dragging turns the seat. */
    var isRotationEnabled: Boolean = true
        set(value) {
            field = value
            dragPointer = MotionEvent.INVALID_POINTER_ID
        }

    var seatColor: Int = 0xFF242424.toInt()
        set(value) {
            field = value
            applyColors()
        }

    var outlineColor: Int = 0xFF5A5A5A.toInt()
        set(value) {
            field = value
            applyColors()
        }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var dragPointer = MotionEvent.INVALID_POINTER_ID
    private var dragStarted = false
    private var lastX = 0f
    private var lastY = 0f

    init {
        applyColors()
    }

    /** See [PressureMapView.setValues]. */
    fun setValues(mapId: String, values: FloatArray) = layers.setValues(mapId, values)

    /** See [PressureMapView.setValues]. */
    fun setValues(mapId: String, values: IntArray) = layers.setValues(mapId, values)

    /** Hides all heat maps until new values arrive. */
    fun clearValues() = layers.clear()

    /** Returns to the initial viewing angle. */
    fun resetRotation() {
        yawDegrees = DEFAULT_YAW
        pitchDegrees = DEFAULT_PITCH
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val contentWidth = width - paddingLeft - paddingRight
        val contentHeight = height - paddingTop - paddingBottom
        if (contentWidth <= 0 || contentHeight <= 0) return
        camera.update(yawDegrees, pitchDegrees, contentWidth, contentHeight)
        val saved = canvas.save()
        canvas.translate(paddingLeft.toFloat(), paddingTop.toFloat())
        val order = geometry.drawOrder(camera.eye)
        for (i in order.indices) {
            // The maps belong to their slab: whatever is drawn later may cover them.
            if (renderer.draw(canvas, order[i], camera)) drawMaps(canvas, order[i])
        }
        canvas.restoreToCount(saved)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || !isRotationEnabled) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragStarted = false
                follow(event, 0)
            }
            MotionEvent.ACTION_MOVE -> drag(event)
            MotionEvent.ACTION_POINTER_UP ->
                if (event.getPointerId(event.actionIndex) == dragPointer) follow(event, if (event.actionIndex == 0) 1 else 0)
            MotionEvent.ACTION_UP -> {
                if (!dragStarted) performClick()
                dragPointer = MotionEvent.INVALID_POINTER_ID
            }
            MotionEvent.ACTION_CANCEL -> dragPointer = MotionEvent.INVALID_POINTER_ID
        }
        return true
    }

    // Tells accessibility services that taps are handled here.
    override fun performClick(): Boolean = super.performClick()

    private fun drag(event: MotionEvent) {
        val pointer = event.findPointerIndex(dragPointer)
        if (pointer < 0) return
        val dx = event.getX(pointer) - lastX
        val dy = event.getY(pointer) - lastY
        if (!dragStarted) {
            if (abs(dx) < touchSlop && abs(dy) < touchSlop) return
            dragStarted = true
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        // The near side of the seat follows the finger.
        yawDegrees -= dx / density * DEGREES_PER_DP
        pitchDegrees += dy / density * DEGREES_PER_DP
        follow(event, pointer)
    }

    private fun follow(event: MotionEvent, pointer: Int) {
        dragPointer = event.getPointerId(pointer)
        lastX = event.getX(pointer)
        lastY = event.getY(pointer)
    }

    private fun drawMaps(canvas: Canvas, slab: Slab) {
        for (i in placedMaps.indices) {
            val placed = placedMaps[i]
            if (placed.slab !== slab) continue
            for (corner in 0 until 4) {
                val point = placed.corners[corner]
                camera.project(point.x, point.y, point.z, corners, corner * 2)
            }
            val layer = layers[placed.map.id] ?: continue
            if (placed.map.margin < ROUNDED_CORNER_MARGIN) {
                val saved = canvas.save()
                canvas.clipPath(renderer.face)
                layer.drawQuad(canvas, corners, placed.map.sensor)
                canvas.restoreToCount(saved)
            } else {
                layer.drawQuad(canvas, corners, placed.map.sensor)
            }
        }
    }

    private fun placeMaps() {
        placedMaps = maps.map { map ->
            val slab = geometry.slabOf(map.surface)
            val x = slab.width * (0.5f - map.margin)
            val y = slab.height * (0.5f - map.margin)
            PlacedMap(
                map, slab,
                listOf(slab.pointOnFront(-x, y), slab.pointOnFront(x, y), slab.pointOnFront(x, -y), slab.pointOnFront(-x, -y)),
            )
        }
    }

    private fun applyColors() {
        renderer.facePaint.color = seatColor
        renderer.sidePaint.color = darker(seatColor)
        renderer.outlinePaint.color = outlineColor
        invalidate()
    }

    private fun darker(color: Int): Int {
        var result = color and 0xFF000000.toInt()
        for (shift in 0..16 step 8) result = result or ((color ushr shift and 0xFF) * 7 / 10 shl shift)
        return result
    }

    /** A map with its corners on the seat, clockwise from the top left. */
    private class PlacedMap(val map: SeatSurfaceMap, val slab: Slab, val corners: List<Vec3>)

    private companion object {
        const val DEFAULT_YAW = 35f
        const val DEFAULT_PITCH = 25f
        const val MIN_PITCH = -10f
        const val MAX_PITCH = 80f
        const val DEGREES_PER_DP = 0.5f

        /** Maps with a smaller margin reach over the rounded corners of the seat. */
        const val ROUNDED_CORNER_MARGIN = 0.05f
    }
}
