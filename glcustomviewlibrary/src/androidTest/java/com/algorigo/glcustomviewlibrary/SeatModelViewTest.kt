package com.algorigo.glcustomviewlibrary

import android.graphics.Color
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeatModelViewTest {

    private fun solid(color: Int) = SensorMap(SensorLayout.Grid(4, 4), colorScale = { color }, smoothing = 0, softEdges = false)
    private fun isRed(color: Int) = Color.red(color) > 200 && Color.green(color) < 50
    private fun isGreen(color: Int) = Color.green(color) > 200 && Color.red(color) < 50

    private fun seat() = SeatModelView(targetContext).apply {
        maps = listOf(
            SeatSurfaceMap("cushion", SeatSurface.CUSHION, solid(Color.RED)),
            SeatSurfaceMap("back", SeatSurface.BACKREST, solid(Color.GREEN)),
        )
        layoutAt(500, 700)
        setValues("cushion", FloatArray(16) { 1f })
        setValues("back", FloatArray(16) { 1f })
    }

    @Test
    fun mapsAreVisibleOnlyFromTheirSide() = onMain {
        val view = seat()
        view.yawDegrees = 0f
        view.pitchDegrees = 30f
        view.renderInSoftware().let { image ->
            assertTrue(image.count(::isRed) > 2000 && image.count(::isGreen) > 2000)
        }
        view.yawDegrees = 180f
        assertEquals("backrest map seen from behind", 0, view.renderInSoftware().count(::isGreen))
        view.yawDegrees = 0f
        view.pitchDegrees = -10f
        assertEquals("cushion map seen from below", 0, view.renderInSoftware().count(::isRed))
    }

    @Test
    fun backrestHidesTheCushionMapFromBehind() = onMain {
        val view = seat()
        view.pitchDegrees = 20f
        view.yawDegrees = 0f
        val front = view.renderInSoftware().count(::isRed)
        view.yawDegrees = 180f
        assertTrue(view.renderInSoftware().count(::isRed) < front / 4)
    }

    /** Includes the angles at which a surface is seen exactly from its side. */
    @Test
    fun rendersAtEveryAngle() = onMain {
        val view = seat()
        for (recline in listOf(0f, 15f)) {
            view.model = SeatModel(reclineDegrees = recline)
            for (yaw in -180..180 step 15) for (pitch in -10..80 step 5) {
                view.yawDegrees = yaw.toFloat()
                view.pitchDegrees = pitch.toFloat()
                val image = view.renderInSoftware()
                assertTrue("yaw $yaw pitch $pitch", image.count { Color.alpha(it) > 0 } > 5000)
            }
        }
    }

    @Test
    fun hardwareRenderingShowsBothMaps() {
        withWindow({ SeatModelView(it).apply { maps = seat().maps } }, 500, 700) { view, screenshot ->
            view.setValues("cushion", FloatArray(16) { 1f })
            view.setValues("back", FloatArray(16) { 1f })
            val image = screenshot()
            assertTrue(image.count(::isRed) > 2000 && image.count(::isGreen) > 2000)
        }
    }

    @Test
    fun draggingTurnsTheSeat() = onMain {
        val view = seat()
        val density = view.resources.displayMetrics.density
        val yaw = view.yawDegrees
        val pitch = view.pitchDegrees
        assertTrue(view.touch(MotionEvent.ACTION_DOWN, 100f, 100f))
        view.touch(MotionEvent.ACTION_MOVE, 100f + 40 * density, 100f + 20 * density)
        view.touch(MotionEvent.ACTION_UP, 100f + 40 * density, 100f + 20 * density)
        assertEquals(yaw - 20f, view.yawDegrees, 0.1f)
        assertEquals(pitch + 10f, view.pitchDegrees, 0.1f)

        view.touch(MotionEvent.ACTION_DOWN, 100f, 100f)
        view.touch(MotionEvent.ACTION_MOVE, 100f, 100f + 900 * density)
        assertEquals(80f, view.pitchDegrees, 0f)
        view.resetRotation()
        assertEquals(yaw, view.yawDegrees, 0f)
        assertEquals(pitch, view.pitchDegrees, 0f)

        view.isRotationEnabled = false
        view.touch(MotionEvent.ACTION_DOWN, 100f, 100f)
        view.touch(MotionEvent.ACTION_MOVE, 100f + 40 * density, 100f)
        assertEquals(yaw, view.yawDegrees, 0f)
    }

    @Test
    fun tapsAreClicks() = onMain {
        var clicks = 0
        val view = seat().apply { setOnClickListener { clicks++ } }
        view.touch(MotionEvent.ACTION_DOWN, 100f, 100f)
        view.touch(MotionEvent.ACTION_UP, 101f, 100f)
        assertEquals(1, clicks)
    }

    @Test
    fun disabledSeatDoesNotReact() = onMain {
        var clicks = 0
        val view = seat().apply { setOnClickListener { clicks++ }; isEnabled = false }
        val yaw = view.yawDegrees
        view.touch(MotionEvent.ACTION_DOWN, 100f, 100f)
        view.touch(MotionEvent.ACTION_MOVE, 400f, 100f)
        view.touch(MotionEvent.ACTION_UP, 400f, 100f)
        view.touch(MotionEvent.ACTION_DOWN, 100f, 100f)
        view.touch(MotionEvent.ACTION_UP, 100f, 100f)
        assertEquals(yaw, view.yawDegrees, 0f)
        assertEquals(0, clicks)
    }

    @Test
    fun anglesMustBeFinite() = onMain {
        val view = seat()
        for (angle in listOf(Float.NaN, Float.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { view.yawDegrees = angle }
            assertThrows(IllegalArgumentException::class.java) { view.pitchDegrees = angle }
        }
    }

    /** Without a margin the map covers the whole surface, but must end at its rounded corners. */
    @Test
    fun mapsWithoutMarginStayOnTheSeat() = onMain {
        val view = seat()
        val sensor = solid(Color.RED)
        for (yaw in listOf(0f, 35f, -50f)) {
            view.yawDegrees = yaw
            view.maps = emptyList()
            val seatOnly = view.renderInSoftware()
            view.maps = SeatSurface.values().map { SeatSurfaceMap(it.name, it, sensor, margin = 0f) }
            for (surface in SeatSurface.values()) view.setValues(surface.name, FloatArray(16) { 1f })
            val withMaps = view.renderInSoftware()
            val outside = seatOnly.pixels().indices.count { i ->
                Color.alpha(seatOnly.getPixel(i % 500, i / 500)) == 0 && Color.alpha(withMaps.getPixel(i % 500, i / 500)) > 0
            }
            assertEquals("pixels beside the seat at yaw $yaw", 0, outside)
            assertTrue(withMaps.count(::isRed) > 2000)
        }
    }
}
