package com.algorigo.glcustomviewlibrary

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal val targetContext: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

/** Runs [action] on the main thread. Failures are passed on instead of crashing the process. */
internal fun onMain(action: () -> Unit) {
    var result = Result.success(Unit)
    InstrumentationRegistry.getInstrumentation().runOnMainSync { result = runCatching(action) }
    result.getOrThrow()
}

internal fun View.layoutAt(width: Int, height: Int) {
    measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
    layout(0, 0, width, height)
}

internal fun View.renderInSoftware(): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

internal fun View.touch(action: Int, x: Float, y: Float): Boolean {
    val event = MotionEvent.obtain(0L, 0L, action, x, y, 0)
    return try { dispatchTouchEvent(event) } finally { event.recycle() }
}

internal fun Bitmap.pixels(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

internal fun Bitmap.count(predicate: (Int) -> Boolean): Int = pixels().count(predicate)

/** A black picture with a filled green quad at known pixel positions: the ground truth for alignment tests. */
internal fun pictureWithMarker(width: Int, height: Int, corners: FloatArray): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
        val path = Path().apply {
            moveTo(corners[0], corners[1])
            for (i in 2 until corners.size step 2) lineTo(corners[i], corners[i + 1])
            close()
        }
        Canvas(bitmap).apply {
            drawColor(Color.BLACK)
            drawPath(path, Paint().apply { color = Color.GREEN })
        }
    }

/** The heat map must cover the marker as the image view itself drew it, and nothing else. */
internal fun assertCoversMarker(label: String, before: Bitmap, after: Bitmap) {
    val width = before.width
    val height = before.height
    val marker = before.pixels().let { pixels -> BooleanArray(pixels.size) { isGreen(pixels[it]) } }
    val covered = after.pixels()
    for (y in 0 until height) for (x in 0 until width) {
        val inside = marker[y * width + x]
        if (inside != isRed(covered[y * width + x]) && !nearMarkerEdge(marker, width, height, x, y)) {
            fail("$label at $x, $y: marker=$inside, heat map=${!inside}")
        }
    }
    assertTrue("$label shows the marker", marker.count { it } > 2000)
}

/** Edges are blended by scaling and anti-aliasing, so a band of 3 pixels is not compared. */
internal fun nearMarkerEdge(marker: BooleanArray, width: Int, height: Int, x: Int, y: Int): Boolean =
    (-3..3).any { dy ->
        (-3..3).any { dx ->
            marker[(y + dy).coerceIn(0, height - 1) * width + (x + dx).coerceIn(0, width - 1)] != marker[y * width + x]
        }
    }

internal fun isGreen(color: Int) = Color.green(color) > 128 && Color.red(color) < 128
internal fun isRed(color: Int) = Color.red(color) > 128 && Color.green(color) < 128

/** Shows a view of the given size in a window and hands screenshots of what the GPU rendered to [test]. */
internal fun <V : View> withWindow(create: (Context) -> V, width: Int, height: Int, test: (V, () -> Bitmap) -> Unit) {
    ActivityScenario.launch(HostActivity::class.java).use { scenario ->
        lateinit var view: V
        lateinit var activity: HostActivity
        scenario.onActivity {
            activity = it
            view = create(it)
            it.setContentView(view, ViewGroup.LayoutParams(width, height))
        }
        test(view) {
            val drawn = CountDownLatch(2)
            onMain {
                view.invalidate()
                view.postOnAnimation { drawn.countDown(); view.postOnAnimation { drawn.countDown() } }
            }
            check(drawn.await(5, TimeUnit.SECONDS))
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            val location = IntArray(2)
            onMain { view.getLocationInWindow(location) }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val area = Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
            val copied = CountDownLatch(1)
            var result = -1
            PixelCopy.request(activity.window, area, bitmap, { result = it; copied.countDown() }, Handler(Looper.getMainLooper()))
            check(copied.await(5, TimeUnit.SECONDS) && result == PixelCopy.SUCCESS) { "PixelCopy failed: $result" }
            bitmap
        }
    }
}
