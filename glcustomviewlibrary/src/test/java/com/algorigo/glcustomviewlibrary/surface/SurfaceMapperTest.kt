package com.algorigo.glcustomviewlibrary.surface

import com.algorigo.glcustomviewlibrary.CurvedSurface
import com.algorigo.glcustomviewlibrary.Quad
import com.algorigo.glcustomviewlibrary.UnitPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class SurfaceMapperTest {

    private val steps = (0..20).map { it / 20f }

    private fun SurfaceMapper.at(u: Float, v: Float) = FloatArray(2).also { map(u, v, it, 0) }.let { UnitPoint(it[0], it[1]) }

    private fun assertNear(label: String, expected: UnitPoint, actual: UnitPoint, tolerance: Float) =
        assertTrue("$label: expected $expected, got $actual", hypot(expected.x - actual.x, expected.y - actual.y) <= tolerance)

    @Test
    fun `quad corners and the crossing of the diagonals stay in place`() {
        val quad = Quad.of(0.2f, 0.1f, 0.9f, 0.2f, 0.8f, 0.9f, 0f, 0.7f)
        val mapper = quad.mapper()
        assertNear("top left", quad.topLeft, mapper.at(0f, 0f), 1e-5f)
        assertNear("top right", quad.topRight, mapper.at(1f, 0f), 1e-5f)
        assertNear("bottom right", quad.bottomRight, mapper.at(1f, 1f), 1e-5f)
        assertNear("bottom left", quad.bottomLeft, mapper.at(0f, 1f), 1e-5f)

        // In perspective, the middle of the mat is where the diagonals cross.
        val middle = mapper.at(0.5f, 0.5f)
        for ((a, b) in listOf(quad.topLeft to quad.bottomRight, quad.topRight to quad.bottomLeft)) {
            assertEquals(0f, (b.x - a.x) * (middle.y - a.y) - (b.y - a.y) * (middle.x - a.x), 1e-5f)
        }
    }

    @Test
    fun `spline runs through every control point`() {
        for ((columns, rows) in listOf(2 to 2, 2 to 5, 3 to 3, 6 to 4)) {
            val points = List(columns * rows) {
                val column = it % columns
                val row = it / columns
                UnitPoint((column + 0.2f * sin(row * 2f)) / columns, (row + 0.2f * sin(column * 3f)) / rows)
            }
            val mapper = SplineMapper(columns, rows, points.toCoordinates())
            points.forEachIndexed { i, point ->
                assertNear("$columns x $rows, $i", point, mapper.at(i % columns / (columns - 1f), i / columns / (rows - 1f)), 1e-5f)
            }
        }
    }

    @Test
    fun `evenly spaced control points give an even surface`() {
        for ((columns, rows) in listOf(2 to 2, 3 to 5, 4 to 4)) {
            val points = List(columns * rows) { UnitPoint(it % columns / (columns - 1f), it / columns / (rows - 1f)) }
            val mapper = SplineMapper(columns, rows, points.toCoordinates())
            for (u in steps) for (v in steps) assertNear("$columns x $rows", UnitPoint(u, v), mapper.at(u, v), 1e-5f)
        }
    }

    /** Narrow raised sides next to a wide seat, and other very uneven spacings. */
    @Test
    fun `unevenly spaced points do not make the surface swing back`() {
        val spacings = listOf(
            listOf(0f, 0.1f, 0.9f, 1f), listOf(0f, 0.5f, 0.55f, 1f), listOf(0f, 0.02f, 1f),
            listOf(0f, 0.01f, 0.5f, 0.51f, 0.99f, 1f), listOf(0f, 0.9f, 0.95f, 1f),
        )
        for (x in spacings) for (y in spacings) {
            val points = y.flatMap { v -> x.map { u -> UnitPoint(u, v) } }
            val surface = CurvedSurface(x.size, y.size, points)
            val mapper = surface.mapper()
            for (across in steps) {
                var previous = UnitPoint(-1e-6f, -1e-6f)
                for (i in 0..400) {
                    val point = UnitPoint(mapper.at(i / 400f, across).x, mapper.at(across, i / 400f).y)
                    assertTrue("$x $y $i: $previous $point", point.x >= previous.x - 1e-6f && point.y >= previous.y - 1e-6f)
                    assertTrue("$x $y $i: $point", point.x <= 1.000001f && point.y <= 1.000001f)
                    previous = point
                }
            }
            for (count in 2..9) surface.toCurvedSurface(count, count)
        }
    }

    /** Seats with narrow raised sides that are seen at an angle: the surface must not spill over its own edge. */
    @Test
    fun `slanted narrow sides do not make the surface overlap itself`() {
        val count = 33
        for (width in listOf(0.02f, 0.04f, 0.07f, 0.12f)) {
            for (top in listOf(-0.15f, -0.1f, -0.05f, 0.05f, 0.1f, 0.15f)) for (bottom in listOf(-0.1f, 0f, 0.1f)) {
                val across = CurvedSurface.of(
                    4, 2,
                    0.15f, 0.2f, 0.15f + width, 0.2f + top, 0.85f - width, 0.2f + top, 0.85f, 0.2f,
                    0.15f, 0.85f, 0.15f + width, 0.85f + bottom, 0.85f - width, 0.85f + bottom, 0.85f, 0.85f,
                )
                // The same shape with columns and rows exchanged.
                val along = CurvedSurface(2, 4, List(8) { across.controlPoints[it % 2 * 4 + it / 2] }.map { UnitPoint(it.y, it.x) })
                for (surface in listOf(across, along)) {
                    val points = controlPointsOf(surface.mapper(), count, count).toCoordinates()
                    assertTrue("$surface", CurvedSurface.isUnfolded(points, count, count))
                }
            }
        }
    }

    /** Every point is moved by up to 0.3 of the distance to its neighbours, in any direction. */
    @Test
    fun `irregular surfaces can be given more points`() {
        val random = Random(7)
        var surfaces = 0
        while (surfaces < 2000) {
            val columns = random.nextInt(2, 7)
            val rows = random.nextInt(2, 7)
            val points = List(columns * rows) {
                UnitPoint(
                    (it % columns + 0.6f * (random.nextFloat() - 0.5f)) / (columns - 1),
                    (it / columns + 0.6f * (random.nextFloat() - 0.5f)) / (rows - 1),
                )
            }
            surfaces++
            val surface = CurvedSurface(columns, rows, points)
            for (extra in 1..2) surface.toCurvedSurface(columns + extra, rows + extra)
        }
    }

    @Test
    fun `later changes to the caller's list have no effect`() {
        val points = Quad.FULL.toCurvedSurface(3, 3).controlPoints.toMutableList()
        val surface = CurvedSurface(3, 3, points)
        val copy = CurvedSurface(3, 3, points)
        assertEquals(surface, copy)
        assertEquals(surface.hashCode(), copy.hashCode())
        points[4] = UnitPoint(9f, 9f)
        assertEquals(UnitPoint(0.5f, 0.5f), surface.controlPoints[4])
        assertNotEquals(surface, Quad.FULL.toCurvedSurface(4, 4))
    }

    @Test
    fun `five points per side follow a bulging outline closely`() {
        fun bulge(u: Float, v: Float) = UnitPoint(
            0.5f + (u - 0.5f) * (0.6f + 0.2f * sin(PI.toFloat() * v)),
            0.1f + 0.7f * v + 0.1f * sin(PI.toFloat() * u),
        )
        val points = List(25) { bulge(it % 5 / 4f, it / 5 / 4f) }
        val mapper = SplineMapper(5, 5, points.toCoordinates())
        for (u in steps) for (v in steps) assertNear("$u, $v", bulge(u, v), mapper.at(u, v), 0.004f)
    }

    /** The far edge is less than half as wide as the near edge. More points follow such a strong perspective better. */
    @Test
    fun `converting a quad keeps its perspective`() {
        val quad = Quad.of(0.3f, 0.1f, 0.7f, 0.1f, 0.95f, 0.9f, 0.05f, 0.9f)
        val flat = quad.mapper()
        for ((count, tolerance) in listOf(4 to 0.014f, 6 to 0.0045f)) {
            val curved = quad.toCurvedSurface(count, count)
            val mapper = curved.mapper()
            for (u in steps) for (v in steps) assertNear("$count: $u, $v", flat.at(u, v), mapper.at(u, v), tolerance)
        }
    }

    @Test
    fun `adding control points keeps the shape`() {
        val surface = CurvedSurface(3, 3, listOf(
            UnitPoint(0.1f, 0.1f), UnitPoint(0.5f, 0f), UnitPoint(0.9f, 0.1f),
            UnitPoint(0f, 0.5f), UnitPoint(0.5f, 0.5f), UnitPoint(1f, 0.5f),
            UnitPoint(0.1f, 0.9f), UnitPoint(0.5f, 1f), UnitPoint(0.9f, 0.9f),
        ))
        val before = surface.mapper()
        val detailed = surface.toCurvedSurface(6, 5)
        assertEquals(30, detailed.controlPoints.size)
        val after = detailed.mapper()
        for (u in steps) for (v in steps) assertNear("$u, $v", before.at(u, v), after.at(u, v), 0.01f)
        assertSame(surface, surface.toCurvedSurface(3, 3))
    }

    /** Narrow raised sides that were fitted before. */
    @Test
    fun `points added in between keep the existing ones`() {
        val surface = CurvedSurface.of(
            4, 2,
            0.15f, 0.15f, 0.22f, 0.25f, 0.78f, 0.25f, 0.85f, 0.15f,
            0.15f, 0.9f, 0.22f, 0.8f, 0.78f, 0.8f, 0.85f, 0.9f,
        )
        val detailed = surface.toCurvedSurface(7, 3)
        surface.controlPoints.forEachIndexed { i, point ->
            assertNear("$i", point, detailed.controlPoints[i / 4 * 2 * 7 + i % 4 * 2], 1e-6f)
        }
        // The outline between the points must hardly move either.
        val before = List(401) { surface.mapper().at(it / 400f, 0f) }
        val after = List(401) { detailed.mapper().at(it / 400f, 0f) }
        for (point in before) {
            val distance = after.minOf { hypot(it.x - point.x, it.y - point.y) }
            assertTrue("$point moved by $distance", distance < 0.003f)
        }
    }

    @Test
    fun `grids that are folded or incomplete are rejected`() {
        val grid = Quad.FULL.toCurvedSurface(3, 3)
        val folded = grid.controlPoints.toMutableList().also { it[4] = UnitPoint(1.4f, 0.5f) }
        val notFinite = grid.controlPoints.toMutableList().also { it[4] = UnitPoint(Float.NaN, 0.5f) }
        assertThrows(IllegalArgumentException::class.java) { CurvedSurface(3, 3, folded) }
        assertThrows(IllegalArgumentException::class.java) { CurvedSurface(3, 3, notFinite) }
        assertThrows(IllegalArgumentException::class.java) { CurvedSurface(3, 3, grid.controlPoints.drop(1)) }
        assertThrows(IllegalArgumentException::class.java) { CurvedSurface(3, 3, List(9) { UnitPoint(0.5f, 0.5f) }) }
        assertThrows(IllegalArgumentException::class.java) { Quad.FULL.toCurvedSurface(1, 3) }
        assertThrows(IllegalArgumentException::class.java) { CurvedSurface.of(2, 2, 0f, 0f, 1f) }
    }

    @Test
    fun `corners may bend inwards`() {
        val grid = Quad.FULL.toCurvedSurface(3, 3)
        CurvedSurface(3, 3, grid.controlPoints.toMutableList().also { it[0] = UnitPoint(0.3f, 0.3f) })
    }

    /** A round seat, with the corners of the mat on the circle as well. */
    @Test
    fun `the map of a round seat stays in the circle`() {
        for (count in 4..7) {
            val points = List(count * count) {
                val x = it % count * 2f / (count - 1) - 1
                val y = it / count * 2f / (count - 1) - 1
                UnitPoint(0.5f + 0.5f * x * sqrt(1 - y * y / 2), 0.5f + 0.5f * y * sqrt(1 - x * x / 2))
            }
            val mapper = CurvedSurface(count, count, points).mapper()
            for (i in 0..100) for (j in 0..100) {
                val point = mapper.at(i / 100f, j / 100f)
                val radius = hypot(point.x - 0.5f, point.y - 0.5f)
                assertTrue("$count: $i, $j at $radius", radius < 0.51f)
                if (i % 100 == 0 || j % 100 == 0) assertTrue("$count: $i, $j at $radius", radius > 0.49f)
            }
        }
    }

    @Test
    fun `code and pixel positions describe the same surface`() {
        val surface = CurvedSurface.fromPixels(200, 100, 2, 2, 0f, 0f, 200f, 10f, 20f, 90f, 180f, 100f)
        assertEquals(CurvedSurface.of(2, 2, 0f, 0f, 1f, 0.1f, 0.1f, 0.9f, 0.9f, 1f), surface)
        assertEquals(
            """
            CurvedSurface.of(
                columns = 2, rows = 2,
                0.0000f, 0.0000f, 1.0000f, 0.1000f,
                0.1000f, 0.9000f, 0.9000f, 1.0000f,
            )
            """.trimIndent(),
            surface.toCode(),
        )
    }
}
