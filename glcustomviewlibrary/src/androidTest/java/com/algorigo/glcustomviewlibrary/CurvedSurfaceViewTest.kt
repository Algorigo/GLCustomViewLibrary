package com.algorigo.glcustomviewlibrary

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import android.widget.ImageView.ScaleType
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/** The picture shows a mat that bulges to all sides, painted from a formula that the library does not know. */
@RunWith(AndroidJUnit4::class)
class CurvedSurfaceViewTest {

    private val solid = SensorMap(SensorLayout.Grid(4, 4), colorScale = { Color.RED }, smoothing = 0, softEdges = false)

    /** Pixel position in the 300 x 400 picture. */
    private fun bulge(u: Float, v: Float): Pair<Float, Float> {
        val x = 150 + (u - 0.5f) * (160 + 90 * sin(PI.toFloat() * v)) + 12 * sin(PI.toFloat() * v)
        val y = 60 + 260 * v + (v - 0.4f) * 50 * sin(PI.toFloat() * u)
        return x to y
    }

    private val outline = (0 until 400).flatMap {
        val t = it % 100 / 100f
        when (it / 100) { 0 -> bulge(t, 0f); 1 -> bulge(1f, t); 2 -> bulge(1 - t, 1f); else -> bulge(0f, 1 - t) }.toList()
    }.toFloatArray()

    private val surface = CurvedSurface.fromPixels(
        300, 400, 5, 5, *(0 until 25).flatMap { bulge(it % 5 / 4f, it / 5 / 4f).toList() }.toFloatArray(),
    )

    private fun view(context: Context, sensor: SensorMap = solid) = PressureMapView(context).apply {
        setImageDrawable(BitmapDrawable(resources, pictureWithMarker(300, 400, outline)))
        scaleType = ScaleType.FIT_CENTER
        regions = listOf(PressureRegion("seat", surface, sensor))
    }

    @Test
    fun heatMapCoversTheCurvedMarker() = onMain {
        for ((width, height) in listOf(600 to 400, 300 to 700, 900 to 1200)) {
            val view = view(targetContext)
            view.layoutAt(width, height)
            val before = view.renderInSoftware()
            view.setValues("seat", FloatArray(16) { 1f })
            assertCoversMarker("${width}x$height", before, view.renderInSoftware())
        }
    }

    @Test
    fun hardwareRenderingCoversTheCurvedMarkerAndShowsUpdates() =
        withWindow(::view, 700, 900) { view, screenshot ->
            val before = screenshot()
            view.setValues("seat", FloatArray(16) { 1f })
            assertCoversMarker("hardware", before, screenshot())
            view.clearValues()
            assertEquals(0, screenshot().count(::isRed))
        }

    /** Each sensor must appear at the place that the formula gives for it, for every way to mount the mat. */
    @Test
    fun sensorsAppearAtTheirPlaceOnTheSurface() = onMain {
        val scale = ColorScale { f -> if (f > 0.7f) Color.RED else Color.TRANSPARENT }
        for (mirrored in listOf(false, true)) for (rotation in SensorRotation.values()) for (sensorIndex in listOf(1, 5, 11)) {
            val sensor = SensorMap(SensorLayout.Grid(4, 4), rotation, mirrored, colorScale = scale, smoothing = 0, softEdges = false)
            val view = view(targetContext, sensor).apply { layoutAt(300, 400) }
            view.setValues("seat", FloatArray(16) { if (it == sensorIndex) 1f else 0f })

            var column = sensorIndex % 4
            var row = sensorIndex / 4
            if (mirrored) column = 3 - column
            repeat(rotation.ordinal) { val turned = 3 - row; row = column; column = turned }
            val u = (column + 0.5f) / 4
            val v = (row + 0.5f) / 4

            // Values fall linearly towards the next sensor, so the red spot ends 0.075 away from the sensor.
            val image = view.renderInSoftware()
            fun redAt(u: Float, v: Float) = bulge(u, v).let { (x, y) -> isRed(image.getPixel(x.toInt(), y.toInt())) }
            val label = "$rotation mirrored=$mirrored sensor $sensorIndex"
            for ((du, dv) in listOf(0f to 0f, 0.05f to 0f, -0.05f to 0f, 0f to 0.05f, 0f to -0.05f)) {
                assertTrue("$label is shown at $u + $du, $v + $dv", redAt(u + du, v + dv))
            }
            // Towards the middle of the mat, because the outermost sensors extend to its edge.
            val inwardsU = if (u < 0.5f) 0.1f else -0.1f
            val inwardsV = if (v < 0.5f) 0.1f else -0.1f
            assertFalse("$label ends beside $u", redAt(u + inwardsU, v))
            assertFalse("$label ends beside $v", redAt(u, v + inwardsV))
        }
    }

    /** A wide seat with narrow raised sides. */
    private val narrowSides = CurvedSurface.of(
        4, 2,
        0.15f, 0.15f, 0.22f, 0.25f, 0.78f, 0.25f, 0.85f, 0.15f,
        0.15f, 0.9f, 0.22f, 0.8f, 0.78f, 0.8f, 0.85f, 0.9f,
    )

    /**
     * Stretched unevenly by FIT_XY. The same picture drawn unscaled and then
     * stretched is the ground truth.
     */
    @Test
    fun unevenStretchingKeepsTheMapOnTheImage() = onMain {
        fun render(width: Int, height: Int) = PressureMapView(targetContext).run {
            setImageDrawable(BitmapDrawable(resources, Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)))
            scaleType = ScaleType.FIT_XY
            regions = listOf(PressureRegion("seat", narrowSides, solid))
            layoutAt(width, height)
            setValues("seat", FloatArray(16) { 1f })
            renderInSoftware()
        }
        val square = render(400, 400).pixels().let { pixels -> BooleanArray(pixels.size) { isRed(pixels[it]) } }
        assertTrue(square.count { it } > 20_000)
        for ((width, height) in listOf(1200 to 400, 400 to 1200)) {
            val stretched = render(width, height)
            for (y in 0 until 400) for (x in 0 until 400) {
                val shown = isRed(stretched.getPixel(x * width / 400, y * height / 400))
                if (shown != square[y * 400 + x] && !nearMarkerEdge(square, 400, 400, x, y)) {
                    fail("$width x $height at $x, $y: expected ${!shown}, got $shown")
                }
            }
        }
    }

    /** The outline that the editor shows must be where the map is drawn, also when stretched. */
    @Test
    fun editorOutlineMatchesTheMap() = onMain {
        for (shape in listOf(surface, narrowSides)) {
            val view = PressureMapView(targetContext).apply {
                regions = listOf(PressureRegion("seat", shape, solid))
                layoutAt(1200, 500)
                setValues("seat", FloatArray(16) { 1f })
            }
            val map = view.renderInSoftware()
            view.clearValues()
            view.isEditingEnabled = true
            val outline = view.renderInSoftware()
            val awayFromHandles = 12 * view.resources.displayMetrics.density
            var checked = 0
            for (y in 0 until 500 step 3) {
                val red = (0 until 1200).filter { isRed(map.getPixel(it, y)) }
                if (red.isEmpty()) continue
                for (x in listOf(red.first(), red.last())) {
                    if (shape.controlPoints.any { hypot(it.x * 1200 - x, it.y * 500 - y) < awayFromHandles }) continue
                    checked++
                    assertTrue("$shape: $x, $y", (x - 6..x + 6).any { Color.alpha(outline.getPixel(it, y)) > 200 })
                }
            }
            assertTrue("checked $checked", checked > 40)
        }
    }

    /** A trimmed copy of the image can put all control points at the same place in the view, but not the curve. */
    @Test
    fun replacingImageAndRegionTogetherUpdatesTheMap() = onMain {
        fun seatIn(imageHeight: Int, top: Float) = CurvedSurface.fromPixels(
            400, imageHeight, 4, 2,
            50f, 150f - top, 75f, 200f - top, 325f, 200f - top, 350f, 150f - top,
            50f, 300f - top, 75f, 275f - top, 325f, 275f - top, 350f, 300f - top,
        )
        fun PressureMapView.show(imageHeight: Int, top: Float) {
            setImageDrawable(BitmapDrawable(resources, Bitmap.createBitmap(400, imageHeight, Bitmap.Config.ARGB_8888)))
            regions = listOf(PressureRegion("seat", seatIn(imageHeight, top), solid))
        }
        fun newView() = PressureMapView(targetContext).apply { scaleType = ScaleType.CENTER }

        val view = newView().apply { show(400, 0f); layoutAt(400, 400); setValues("seat", FloatArray(16) { 1f }) }
        view.renderInSoftware()
        view.show(200, 100f)
        view.layoutAt(400, 400)
        val expected = newView().apply { show(200, 100f); layoutAt(400, 400); setValues("seat", FloatArray(16) { 1f }) }
        assertTrue(view.renderInSoftware().sameAs(expected.renderInSoftware()))
    }

    private companion object {
        /** Points that are not dragged are converted to pixels and back. */
        const val ROUNDING = 1e-6f
    }

    /** The handles are so close that each could claim every touch between them. */
    @Test
    fun aSmallRegionWithManyPointsCanStillBeMoved() = onMain {
        val density = targetContext.resources.displayMetrics.density
        val spacing = 38 * density
        val size = (spacing * 6).toInt()
        fun newView() = PressureMapView(targetContext).apply {
            regions = listOf(PressureRegion("seat", Quad.of(0.25f, 0.25f, 0.75f, 0.25f, 0.75f, 0.75f, 0.25f, 0.75f).toCurvedSurface(), solid))
            layoutAt(size, size)
            isEditingEnabled = true
        }
        fun movedPoints(x: Float, y: Float): Int {
            val view = newView()
            val before = view.regions.single().shape.controlPoints
            assertTrue(view.touch(MotionEvent.ACTION_DOWN, x, y))
            view.touch(MotionEvent.ACTION_MOVE, x + 8, y + 5)
            return view.regions.single().shape.controlPoints.zip(before).count { (a, b) -> hypot(a.x - b.x, a.y - b.y) > ROUNDING }
        }
        val first = size * 0.25f
        for (row in 0..2) for (column in 0..2) {
            assertEquals("cell $column, $row", 16, movedPoints(first + (column + 0.5f) * spacing, first + (row + 0.5f) * spacing))
        }
        for (row in 0..3) for (column in 0..3) {
            assertEquals("point $column, $row", 1, movedPoints(first + column * spacing + 5 * density, first + row * spacing))
        }
        assertEquals("beside the corner, outside the region", 1, movedPoints(first - 18 * density, first - 18 * density))
    }

    /** A backrest right above a cushion: touches in the cushion must not reach for handles of the backrest. */
    @Test
    fun neighbouringRegionsDoNotTakeEachOthersTouches() = onMain {
        val density = targetContext.resources.displayMetrics.density
        val spacing = 38 * density
        val size = (spacing * 6).toInt()
        val backrest = Quad.of(0.25f, 0.05f, 0.75f, 0.05f, 0.75f, 0.23f, 0.25f, 0.23f)
        val cushion = Quad.of(0.25f, 0.25f, 0.75f, 0.25f, 0.75f, 0.75f, 0.25f, 0.75f).toCurvedSurface()
        for (upper in listOf(backrest, backrest.toCurvedSurface(3, 2))) for (order in listOf(1, -1)) {
            val regions = listOf(PressureRegion("backrest", upper, solid), PressureRegion("cushion", cushion, solid)).sortedBy { it.id.length * order }
            fun drag(x: Float, y: Float): Pair<Int, Int> {
                val view = PressureMapView(targetContext).apply { this.regions = regions; layoutAt(size, size); isEditingEnabled = true }
                assertTrue(view.touch(MotionEvent.ACTION_DOWN, x, y))
                view.touch(MotionEvent.ACTION_MOVE, x + 8, y + 5)
                fun moved(id: String, before: SurfaceShape) =
                    view.regions.first { it.id == id }.shape.controlPoints.zip(before.controlPoints)
                        .count { (a, b) -> hypot(a.x - b.x, a.y - b.y) > ROUNDING }
                return moved("backrest", upper) to moved("cushion", cushion)
            }
            for (column in 0..2) {
                // Up to the middle of the cell, where a handle of the backrest is within a finger's width.
                val x = size * 0.25f + (column + 0.5f) * spacing
                for (y in listOf(0.3f, 0.5f)) assertEquals("cell $column", 0 to 16, drag(x, size * 0.25f + y * spacing))
            }
            assertEquals("corner of the cushion", 0 to 1, drag(size * 0.25f + 2 * density, size * 0.25f + 6 * density))
            assertEquals("corner of the backrest", 1 to 0, drag(size * 0.25f, size * 0.23f - 4 * density))
        }
    }

    @Test
    fun draggingAnInnerPointBendsOnlyTheSurface() = onMain {
        val view = view(targetContext).apply { layoutAt(300, 400); isEditingEnabled = true }
        val (x, y) = bulge(0.5f, 0.5f)
        assertTrue(view.touch(MotionEvent.ACTION_DOWN, x, y))
        view.touch(MotionEvent.ACTION_MOVE, x + 15, y - 20)
        view.touch(MotionEvent.ACTION_UP, x + 15, y - 20)
        val edited = view.regions.single().shape as CurvedSurface
        edited.controlPoints.forEachIndexed { i, point ->
            val moved = if (i == 12) 1 else 0
            assertEquals("x of $i", surface.controlPoints[i].x + moved * 15f / 300, point.x, 1e-3f)
            assertEquals("y of $i", surface.controlPoints[i].y - moved * 20f / 400, point.y, 1e-3f)
        }
    }

    /** Touches between the points move everything, also in the part that bulges out over the straight line. */
    @Test
    fun draggingTheBulgeMovesTheWholeSurface() = onMain {
        val density = targetContext.resources.displayMetrics.density
        val factor = (60 * density / 50).toInt().coerceAtLeast(2) // far enough apart to touch between the points
        val view = view(targetContext).apply { layoutAt(300 * factor, 400 * factor); isEditingEnabled = true }
        val (x, y) = bulge(0.02f, 0.375f)
        assertTrue(view.touch(MotionEvent.ACTION_DOWN, x * factor, y * factor))
        view.touch(MotionEvent.ACTION_MOVE, (x + 9) * factor, y * factor)
        view.regions.single().shape.controlPoints.forEachIndexed { i, point ->
            assertEquals("x of $i", surface.controlPoints[i].x + 9f / 300, point.x, 1e-3f)
        }
        view.touch(MotionEvent.ACTION_UP, 0f, 0f)
        assertFalse(view.touch(MotionEvent.ACTION_DOWN, 10f * factor, 10f * factor))
    }

    @Test
    fun valuesSurviveTurningAQuadIntoACurvedSurface() = onMain {
        val view = view(targetContext).apply { layoutAt(300, 400) }
        val quad = Quad.of(0.2f, 0.2f, 0.8f, 0.2f, 0.8f, 0.8f, 0.2f, 0.8f)
        view.updateRegion(PressureRegion("seat", quad, solid))
        view.setValues("seat", FloatArray(16) { 1f })
        val flat = view.renderInSoftware().count(::isRed)
        view.updateRegion(PressureRegion("seat", quad.toCurvedSurface(), solid))
        assertEquals(flat.toDouble(), view.renderInSoftware().count(::isRed).toDouble(), flat * 0.02)
    }
}
