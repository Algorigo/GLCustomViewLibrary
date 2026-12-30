package com.algorigo.glcustomviewlibrary.heatmap

import com.algorigo.glcustomviewlibrary.SensorMap

/** The heat maps of a view by id. Shared by all views of the library. */
internal class HeatmapLayers(private val onChanged: () -> Unit) {

    // Held while values are stored and while layers are replaced, so that no update ends up in a discarded layer.
    private val lock = Any()

    // Replaced as a whole, so that drawing can read it without waiting.
    @Volatile
    private var layers: Map<String, HeatmapLayer> = emptyMap()

    /** Sets the maps to show. Values are kept for ids whose sensor layout stays the same. */
    fun configure(sensors: List<Pair<String, SensorMap>>) {
        synchronized(lock) { layers = createLayers(sensors, layers) }
        onChanged()
    }

    private fun createLayers(sensors: List<Pair<String, SensorMap>>, previous: Map<String, HeatmapLayer>): Map<String, HeatmapLayer> {
        val next = LinkedHashMap<String, HeatmapLayer>()
        for ((id, sensor) in sensors) {
            require(id !in next) { "Duplicate id \"$id\"" }
            val existing = previous[id]
            next[id] = when {
                existing == null -> HeatmapLayer(sensor)
                existing.rendersLike(sensor) -> existing
                else -> HeatmapLayer(sensor).also { if (existing.hasLayout(sensor)) it.copyValuesFrom(existing) }
            }
        }
        return next
    }

    operator fun get(id: String): HeatmapLayer? = layers[id]

    fun setValues(id: String, values: FloatArray) {
        synchronized(lock) { find(id).setValues(values) }
        onChanged()
    }

    fun setValues(id: String, values: IntArray) {
        synchronized(lock) { find(id).setValues(values) }
        onChanged()
    }

    fun clear() {
        synchronized(lock) { layers.values.forEach { it.clear() } }
        onChanged()
    }

    private fun find(id: String): HeatmapLayer =
        requireNotNull(layers[id]) { "Unknown id \"$id\". Known ids: ${layers.keys}" }
}
