package com.algorigo.glcustomviewlibraryapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.algorigo.glcustomviewlibrary.PressureRegion
import com.algorigo.glcustomviewlibrary.SensorLayout
import com.algorigo.glcustomviewlibrary.SensorMap
import com.algorigo.glcustomviewlibrary.UnitPoint
import com.algorigo.glcustomviewlibraryapp.databinding.ActivityScatteredSensorsBinding
import kotlinx.coroutines.flow.map

/** A cushion whose sensors do not form a grid: only their positions are needed. */
class ScatteredSensorsActivity : AppCompatActivity() {

    private val positions = listOf(
        UnitPoint(0.2f, 0.15f), UnitPoint(0.4f, 0.1f), UnitPoint(0.6f, 0.1f), UnitPoint(0.8f, 0.15f),
        UnitPoint(0.15f, 0.35f), UnitPoint(0.35f, 0.35f), UnitPoint(0.65f, 0.35f), UnitPoint(0.85f, 0.35f),
        UnitPoint(0.25f, 0.6f), UnitPoint(0.5f, 0.55f), UnitPoint(0.75f, 0.6f),
        UnitPoint(0.2f, 0.85f), UnitPoint(0.35f, 0.88f), UnitPoint(0.65f, 0.88f), UnitPoint(0.8f, 0.85f),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        drawBehindSystemBars()
        super.onCreate(savedInstanceState)
        val binding = ActivityScatteredSensorsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()

        val sensor = SensorMap(SensorLayout.Scattered(positions))
        binding.pressureMap.regions = listOf(PressureRegion("cushion", SeatImage.CUSHION, sensor))
        val values = DemoSensors.readings().map { reading ->
            FloatArray(positions.size) { index -> reading.cushion.near(positions[index]) }
        }
        collectWhileStarted(values) { binding.pressureMap.setValues("cushion", it) }
    }

    private fun FloatArray.near(position: UnitPoint): Float {
        val size = DemoSensors.CUSHION_SIZE
        return this[(position.y * size).toInt() * size + (position.x * size).toInt()]
    }
}
