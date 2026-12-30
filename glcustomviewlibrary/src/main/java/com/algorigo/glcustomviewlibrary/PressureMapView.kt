package com.algorigo.glcustomviewlibrary

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.ImageView
import com.algorigo.glcustomviewlibrary.alignment.AlignmentEditor
import com.algorigo.glcustomviewlibrary.alignment.ImageFrame
import com.algorigo.glcustomviewlibrary.heatmap.HeatmapLayers

/**
 * Shows a seat image with pressure heat maps on top.
 *
 * Set the image like on any [ImageView], then describe with [regions] where each sensor mat appears in it. The maps
 * follow the image for every view size, padding and scale type.
 *
 * ```
 * view.setImageResource(R.drawable.seat)
 * view.regions = listOf(
 *     PressureRegion("cushion", Quad.fromPixels(800, 1200, ...), SensorMap(SensorLayout.Grid(8, 8))),
 * )
 * view.setValues("cushion", values)
 * ```
 *
 * For seats with raised sides or a curved outline use a [CurvedSurface] instead of a [Quad]. To find the position, set
 * [isEditingEnabled], drag the points into place on the device and copy [SurfaceShape.toCode].
 */
class PressureMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ImageView(context, attrs, defStyleAttr) {

    private val layers = HeatmapLayers(::postInvalidateOnAnimation)
    private val frame = ImageFrame(this)
    private val toView: (FloatArray) -> Unit = frame::toView
    private val editor = AlignmentEditor(frame, resources.displayMetrics.density, ::onRegionDragged)

    /** View positions of the control points of each region. */
    private var viewPoints: List<FloatArray> = emptyList()

    /**
     * The sensor mats, drawn in this order. Changing the position or orientation of a region keeps its values; they
     * are only dropped when its sensor layout changes.
     *
     * @throws IllegalArgumentException if two regions have the same id.
     */
    var regions: List<PressureRegion> = emptyList()
        set(value) {
            val copy = value.toList()
            layers.configure(copy.map { it.id to it.sensor })
            viewPoints = copy.map { FloatArray(it.shape.controlPoints.size * 2) }
            field = copy
        }

    /** Shows handles to drag the control points of each region, or a whole region, with a finger. */
    var isEditingEnabled: Boolean = false
        set(value) {
            field = value
            editor.cancel()
            invalidate()
        }

    /** Called while the user drags a region, with its new position. */
    var onRegionEdited: ((PressureRegion) -> Unit)? = null

    /** Replaces the region with the same id. */
    fun updateRegion(region: PressureRegion) {
        require(regions.any { it.id == region.id }) { "Unknown id \"${region.id}\". Known ids: ${regions.map { it.id }}" }
        regions = regions.map { if (it.id == region.id) region else it }
    }

    /**
     * Shows new sensor values. The array is copied and may be reused. Can be called from any thread and at any rate;
     * only the latest values of each frame are processed.
     *
     * @throws IllegalArgumentException if there is no such region or the number of values does not match its layout.
     */
    fun setValues(regionId: String, values: FloatArray) = layers.setValues(regionId, values)

    /** See [setValues]. Set [SensorMap.valueRange] to the range of the raw sensor values. */
    fun setValues(regionId: String, values: IntArray) = layers.setValues(regionId, values)

    /** Hides all heat maps until new values arrive. */
    fun clearValues() = layers.clear()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val saved = canvas.save()
        if (cropToPadding) {
            canvas.clipRect(
                scrollX + paddingLeft, scrollY + paddingTop,
                scrollX + width - paddingRight, scrollY + height - paddingBottom,
            )
        }
        for (i in regions.indices) {
            val region = regions[i]
            frame.toView(region.shape.controlPoints, viewPoints[i])
            layers[region.id]?.draw(canvas, region.shape, viewPoints[i], toView, region.sensor)
        }
        canvas.restoreToCount(saved)
        if (isEditingEnabled) editor.draw(canvas, regions)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || !isEditingEnabled || !editor.onTouchEvent(event, regions)) return super.onTouchEvent(event)
        parent?.requestDisallowInterceptTouchEvent(true)
        return true
    }

    // An ImageView without a background reports false. The maps cover the image, so both must be blended as one.
    override fun hasOverlappingRendering(): Boolean = true

    private fun onRegionDragged(region: PressureRegion) {
        updateRegion(region)
        onRegionEdited?.invoke(region)
    }
}
