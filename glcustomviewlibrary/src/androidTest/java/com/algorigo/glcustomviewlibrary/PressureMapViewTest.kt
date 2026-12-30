package com.algorigo.glcustomviewlibrary

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.view.MotionEvent
import android.widget.ImageView.ScaleType
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.algorigo.glcustomviewlibrary.surface.toCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PressureMapViewTest {

    private val markerCorners = floatArrayOf(90f, 60f, 260f, 110f, 230f, 340f, 40f, 300f)
    private val markerQuad = Quad.fromPixels(300, 400, 90f, 60f, 260f, 110f, 230f, 340f, 40f, 300f)
    private val solid = SensorMap(SensorLayout.Grid(4, 4), colorScale = { Color.RED }, smoothing = 0, softEdges = false)

    private fun viewWithMarker(context: Context, scaleType: ScaleType = ScaleType.FIT_CENTER) = PressureMapView(context).apply {
        setImageDrawable(BitmapDrawable(resources, pictureWithMarker(300, 400, markerCorners)))
        this.scaleType = scaleType
        regions = listOf(PressureRegion("seat", markerQuad, solid))
    }

    @Test
    fun heatMapCoversMarkerForEveryScaleTypeSizeAndPadding() = onMain {
        for (scaleType in ScaleType.values().filter { it != ScaleType.MATRIX }) {
            for ((width, height) in listOf(600 to 300, 300 to 700, 500 to 500)) for (padding in listOf(0, 37)) {
                val view = viewWithMarker(targetContext, scaleType)
                view.setPadding(padding, padding / 2, 0, padding)
                view.cropToPadding = padding > 0
                view.layoutAt(width, height)
                val before = view.renderInSoftware()
                view.setValues("seat", FloatArray(16) { 1f })
                assertCoversMarker("$scaleType ${width}x$height padding $padding", before, view.renderInSoftware())
            }
        }
    }

    @Test
    fun heatMapFollowsCustomMatrixAndResizing() = onMain {
        val view = viewWithMarker(targetContext, ScaleType.MATRIX)
        view.imageMatrix = android.graphics.Matrix().apply { setRotate(20f); postScale(0.9f, 1.2f); postTranslate(130f, 10f) }
        for ((width, height) in listOf(500 to 600, 420 to 480)) {
            view.clearValues()
            view.layoutAt(width, height)
            val before = view.renderInSoftware()
            view.setValues("seat", FloatArray(16) { 1f })
            assertCoversMarker("matrix ${width}x$height", before, view.renderInSoftware())
        }
    }

    @Test
    fun hardwareRenderingCoversMarker() {
        for (scaleType in listOf(ScaleType.FIT_CENTER, ScaleType.CENTER_CROP, ScaleType.FIT_XY)) {
            withWindow({ viewWithMarker(it, scaleType) }, 700, 450) { view, screenshot ->
                val before = screenshot()
                view.setValues("seat", FloatArray(16) { 1f })
                assertCoversMarker("hardware $scaleType", before, screenshot())
            }
        }
    }

    @Test
    fun hardwareRenderingShowsEveryUpdate() {
        val gray = SensorMap(SensorLayout.Grid(4, 4), colorScale = { f -> Color.rgb((f * 255).toInt(), 0, 0) }, smoothing = 0, softEdges = false)
        withWindow({ PressureMapView(it).apply { regions = listOf(PressureRegion("seat", Quad.FULL, gray)) } }, 200, 200) { view, screenshot ->
            for (value in listOf(0.2f, 0.8f, 0.4f, 1f)) {
                view.setValues("seat", FloatArray(16) { value })
                assertEquals(value * 255, Color.red(screenshot().getPixel(100, 100)).toFloat(), 6f)
            }
        }
    }

    @Test
    fun worksWithoutImageAndWithImagesWithoutSize() = onMain {
        for (drawable in listOf(null, ColorDrawable(Color.BLACK))) {
            val view = PressureMapView(targetContext).apply {
                setImageDrawable(drawable)
                setPadding(10, 20, 30, 40)
                regions = listOf(PressureRegion("seat", Quad.of(0f, 0f, 0.5f, 0f, 0.5f, 1f, 0f, 1f), solid))
                layoutAt(240, 360)
                setValues("seat", FloatArray(16) { 1f })
            }
            val image = view.renderInSoftware()
            assertTrue(isRed(image.getPixel(14, 24)) && isRed(image.getPixel(106, 315)))
            assertFalse(isRed(image.getPixel(114, 100)) || isRed(image.getPixel(5, 100)) || isRed(image.getPixel(50, 325)))
        }
    }

    /** Compares with mirroring and turning the numbers by hand. */
    @Test
    fun rotationAndMirroringMatchTurningTheData() = onMain {
        val rows = listOf(listOf(0.1f, 0.4f, 0.7f), listOf(0.25f, 0.55f, 1f))
        val gray = ColorScale { f -> Color.rgb((f * 255 + 0.5f).toInt(), 0, 0) }
        for (mirrored in listOf(false, true)) for (rotation in SensorRotation.values()) {
            var shown = if (mirrored) rows.map { it.reversed() } else rows
            repeat(rotation.ordinal) { shown = shown[0].indices.map { column -> shown.map { it[column] }.reversed() } }

            val sensor = SensorMap(SensorLayout.Grid(2, 3), rotation, mirrored, colorScale = gray, smoothing = 0, softEdges = false)
            val image = PressureMapView(targetContext).run {
                regions = listOf(PressureRegion("seat", Quad.FULL, sensor))
                layoutAt(600, 600)
                setValues("seat", rows.flatten().toFloatArray())
                renderInSoftware()
            }
            for (row in shown.indices) for (column in shown[0].indices) {
                val x = (600 * (column + 0.5f) / shown[0].size).toInt()
                val y = (600 * (row + 0.5f) / shown.size).toInt()
                assertEquals("$rotation mirrored=$mirrored $row,$column", shown[row][column] * 255, Color.red(image.getPixel(x, y)).toFloat(), 5f)
            }
        }
    }

    @Test
    fun draggingACornerMovesOnlyThatCorner() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(600, 400); isEditingEnabled = true }
        val edited = mutableListOf<PressureRegion>()
        view.onRegionEdited = { edited += it }
        // FIT_CENTER in 600x400 shows the 300x400 image unscaled, 150 pixels from the left.
        assertTrue(view.touch(MotionEvent.ACTION_DOWN, 150f + 230 + 5, 340f - 4))
        view.touch(MotionEvent.ACTION_MOVE, 150f + 230 + 25, 340f - 44)
        view.touch(MotionEvent.ACTION_UP, 150f + 230 + 25, 340f - 44)

        assertEquals(1, edited.size)
        val quad = view.regions.single().shape as Quad
        assertEquals(quad, edited.last().shape)
        assertEquals(250f / 300, quad.bottomRight.x, 1e-3f)
        assertEquals(300f / 400, quad.bottomRight.y, 1e-3f)
        for ((expected, actual) in listOf(markerQuad.topLeft to quad.topLeft, markerQuad.topRight to quad.topRight, markerQuad.bottomLeft to quad.bottomLeft)) {
            assertTrue(abs(expected.x - actual.x) < 1e-4f && abs(expected.y - actual.y) < 1e-4f)
        }
    }

    @Test
    fun foldingDragIsIgnoredAndDragContinues() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(600, 400); isEditingEnabled = true }
        view.touch(MotionEvent.ACTION_DOWN, 380f, 340f)
        view.touch(MotionEvent.ACTION_MOVE, 200f, 50f)
        assertEquals(markerQuad, view.regions.single().shape)
        view.touch(MotionEvent.ACTION_MOVE, 390f, 350f)
        assertEquals(240f / 300, (view.regions.single().shape as Quad).bottomRight.x, 1e-3f)
    }

    @Test
    fun draggingInsideMovesTheWholeRegion() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(600, 400); isEditingEnabled = true }
        view.touch(MotionEvent.ACTION_DOWN, 300f, 200f)
        view.touch(MotionEvent.ACTION_MOVE, 330f, 180f)
        val moved = view.regions.single().shape.controlPoints.toCoordinates()
        markerQuad.controlPoints.toCoordinates().forEachIndexed { i, start ->
            assertEquals(start + if (i % 2 == 0) 0.1f else -0.05f, moved[i], 1e-3f)
        }
    }

    @Test
    fun cornersOutsideTheViewStayReachable() = onMain {
        val view = PressureMapView(targetContext).apply {
            regions = listOf(PressureRegion("seat", Quad.of(-0.5f, 0f, 1f, 0f, 1f, 1f, -0.5f, 1f), solid))
            layoutAt(400, 400)
            isEditingEnabled = true
        }
        assertTrue(view.touch(MotionEvent.ACTION_DOWN, 2f, 398f))
        view.touch(MotionEvent.ACTION_MOVE, 102f, 398f)
        assertEquals(-0.25f, (view.regions.single().shape as Quad).bottomLeft.x, 1e-3f)
    }

    @Test
    fun touchesAreLeftAloneWhenNotEditing() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(600, 400) }
        assertFalse(view.touch(MotionEvent.ACTION_DOWN, 380f, 340f))
        view.isEditingEnabled = true
        assertFalse(view.touch(MotionEvent.ACTION_DOWN, 20f, 380f))
        assertEquals(markerQuad, view.regions.single().shape)
    }

    @Test
    fun valuesSurviveRepositioningButNotANewLayout() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(300, 400); setValues("seat", FloatArray(16) { 1f }) }
        val region = view.regions.single()
        fun redPixels() = view.renderInSoftware().count(::isRed)

        view.updateRegion(region.copy(shape = Quad.FULL))
        assertTrue(redPixels() > 119_000)
        view.updateRegion(region.copy(shape = Quad.FULL, sensor = solid.copy(colorScale = { Color.RED }, rotation = SensorRotation.CLOCKWISE_90)))
        assertTrue(redPixels() > 119_000)
        view.updateRegion(region.copy(sensor = solid.copy(layout = SensorLayout.Grid(2, 8))))
        assertEquals(0, redPixels())
        view.setValues("seat", FloatArray(16) { 1f })
        assertNotEquals(0, redPixels())
        view.clearValues()
        assertEquals(0, redPixels())
    }

    @Test
    fun wrongUseIsReported() = onMain {
        val view = viewWithMarker(targetContext)
        assertThrows(IllegalArgumentException::class.java) { view.setValues("seat", FloatArray(15)) }
        assertThrows(IllegalArgumentException::class.java) { view.setValues("back", FloatArray(16)) }
        val region = view.regions.single()
        assertThrows(IllegalArgumentException::class.java) { view.regions = listOf(region, region) }
        assertEquals(listOf(region), view.regions)
        assertThrows(IllegalArgumentException::class.java) { view.updateRegion(region.copy(id = "back")) }
    }

    /** Every update has the same value for all sensors, so a mixture of two updates would show as different colours. */
    @Test
    fun updatesFromAnotherThreadAreNeverMixed() = onMain {
        val gray = ColorScale { f -> Color.rgb((f * 255 + 0.5f).toInt(), 0, 0) }
        val sensor = SensorMap(SensorLayout.Grid(64, 64), colorScale = gray, smoothing = 0, softEdges = false)
        val view = PressureMapView(targetContext).apply {
            regions = listOf(PressureRegion("seat", Quad.FULL, sensor))
            layoutAt(64, 64)
        }
        view.setValues("seat", FloatArray(4096))
        val running = AtomicBoolean(true)
        val values = FloatArray(4096)
        val sender = thread {
            var update = 0
            while (running.get()) { values.fill((update++ % 5) / 4f); view.setValues("seat", values) }
        }
        val seen = mutableSetOf<Int>()
        try {
            repeat(400) {
                val colors = view.renderInSoftware().pixels().toSet()
                assertEquals("colours in one picture", 1, colors.size)
                seen += colors
            }
        } finally {
            running.set(false)
            sender.join()
        }
        assertTrue("updates arrive while drawing: $seen", seen.size > 1)
    }

    /** The last update must be shown, also if the region is changed at the same moment. */
    @Test
    fun updatesAreNotLostWhileRegionsChange() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(60, 80) }
        val region = view.regions.single()
        repeat(300) { round ->
            view.setValues("seat", FloatArray(16))
            val sender = thread { view.setValues("seat", FloatArray(16) { 1f }) }
            repeat(3) { view.updateRegion(region.copy(sensor = solid.copy(colorScale = NewScale()))) }
            sender.join()
            assertTrue("round $round", view.renderInSoftware().count(::isRed) > 50)
        }
    }

    /** Never equal to another one, so that using it always replaces the internal layer. */
    private class NewScale : ColorScale {
        override fun colorAt(fraction: Float) = if (fraction > 0.5f) Color.RED else Color.TRANSPARENT
    }

    @Test
    fun arraysCanBeReusedAfterSetValues() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(300, 400) }
        val sensor = solid.copy(colorScale = { f -> if (f > 0.5f) Color.RED else Color.TRANSPARENT })
        view.updateRegion(view.regions.single().copy(sensor = sensor))
        val raw = IntArray(16) { 1 }
        view.setValues("seat", raw)
        raw.fill(0)
        assertTrue(view.renderInSoftware().count(::isRed) > 2000)
    }

    @Test
    fun editingWorksWhenTheViewIsScrolled() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(600, 400); isEditingEnabled = true; scrollTo(100, 30) }
        assertFalse("where the corner was before scrolling", view.touch(MotionEvent.ACTION_DOWN, 380f + 60, 340f))
        assertTrue(view.touch(MotionEvent.ACTION_DOWN, 380f - 100, 340f - 30))
        view.touch(MotionEvent.ACTION_MOVE, 380f - 100 + 15, 340f - 30)
        assertEquals(245f / 300, (view.regions.single().shape as Quad).bottomRight.x, 1e-3f)
    }

    @Test
    fun cancelledAndDisabledTouchesDoNotEdit() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(600, 400); isEditingEnabled = true }
        view.touch(MotionEvent.ACTION_DOWN, 380f, 340f)
        view.touch(MotionEvent.ACTION_CANCEL, 380f, 340f)
        view.touch(MotionEvent.ACTION_MOVE, 390f, 340f)
        assertEquals(markerQuad, view.regions.single().shape)
        view.isEnabled = false
        view.touch(MotionEvent.ACTION_DOWN, 380f, 340f)
        view.touch(MotionEvent.ACTION_MOVE, 390f, 340f)
        assertEquals(markerQuad, view.regions.single().shape)
    }

    /** With a transparent view, the image must not shine through an opaque map. */
    @Test
    fun imageAndMapsAreFadedAsOne() =
        withWindow({ viewWithMarker(it, ScaleType.FIT_XY).apply { alpha = 0.5f } }, 300, 400) { view, screenshot ->
            view.setValues("seat", FloatArray(16) { 1f })
            val color = screenshot().getPixel(150, 200)
            val background = screenshot().getPixel(5, 5) // the black part of the picture at half opacity
            assertEquals("green of the picture below the map", Color.green(background).toFloat(), Color.green(color).toFloat(), 3f)
            assertTrue(Color.red(color) > Color.red(background) + 100)
        }

    @Test
    fun drawsNothingWithoutSizeOrValues() = onMain {
        val view = viewWithMarker(targetContext).apply { layoutAt(300, 400) }
        assertEquals(0, view.renderInSoftware().count(::isRed))
        view.setValues("seat", FloatArray(16) { 1f })
        view.setPadding(150, 200, 150, 200)
        view.layoutAt(300, 400)
        view.isEditingEnabled = true
        view.renderInSoftware()
        view.touch(MotionEvent.ACTION_DOWN, 150f, 200f)
        view.touch(MotionEvent.ACTION_MOVE, 10f, 20f)
        assertEquals(markerQuad, view.regions.single().shape)
    }
}
