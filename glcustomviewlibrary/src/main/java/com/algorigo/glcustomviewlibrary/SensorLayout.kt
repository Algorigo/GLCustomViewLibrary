package com.algorigo.glcustomviewlibrary

/** How the sensors are arranged on their mat, seen in the orientation in which the values are delivered. */
sealed interface SensorLayout {
    /** Number of values expected per update. */
    val sensorCount: Int

    /** A regular grid. Values are row by row: the first row from left to right, then the second row, and so on. */
    data class Grid(val rows: Int, val columns: Int) : SensorLayout {
        init {
            require(rows > 0 && columns > 0) { "A grid needs at least one row and one column: $rows x $columns" }
        }

        override val sensorCount: Int get() = rows * columns
    }

    /**
     * Sensors at arbitrary positions on the mat (0..1). Values are in the order of [points].
     *
     * The area between the sensors is interpolated. Outside the outermost sensors the map fades to zero over
     * [fadeDistance] (relative to the mat size).
     */
    class Scattered(points: List<UnitPoint>, val fadeDistance: Float = 0.2f) : SensorLayout {

        // A copy: later changes to the caller's list must not bypass the checks below.
        val points: List<UnitPoint> = points.toList()

        init {
            require(points.isNotEmpty()) { "At least one sensor position is required" }
            require(points.all { it.x in 0f..1f && it.y in 0f..1f }) { "Sensor positions must be within 0..1: $points" }
            require(points.toSet().size == points.size) { "Sensor positions must be distinct: $points" }
            require(fadeDistance >= 0f && fadeDistance <= 1f) { "fadeDistance must be within 0..1: $fadeDistance" }
        }

        override val sensorCount: Int get() = points.size

        override fun equals(other: Any?): Boolean =
            other is Scattered && points == other.points && fadeDistance == other.fadeDistance

        override fun hashCode(): Int = 31 * points.hashCode() + fadeDistance.hashCode()

        override fun toString(): String = "Scattered(points=$points, fadeDistance=$fadeDistance)"
    }
}
