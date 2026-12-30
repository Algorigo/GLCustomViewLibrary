package com.algorigo.glcustomviewlibraryapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.algorigo.glcustomviewlibrary.ColorScale
import com.algorigo.glcustomviewlibrary.SeatSurface
import com.algorigo.glcustomviewlibrary.SeatSurfaceMap
import com.algorigo.glcustomviewlibrary.SensorLayout
import com.algorigo.glcustomviewlibrary.SensorMap
import com.algorigo.glcustomviewlibraryapp.databinding.ActivitySeatModelBinding

/** Heat maps on the built-in seat, which can be turned with a finger. */
class SeatModelActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        drawBehindSystemBars()
        super.onCreate(savedInstanceState)
        val binding = ActivitySeatModelBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()

        binding.seatModel.maps = listOf(
            SeatSurfaceMap("cushion", SeatSurface.CUSHION, sensor(DemoSensors.CUSHION_SIZE)),
            SeatSurfaceMap("backrest", SeatSurface.BACKREST, sensor(DemoSensors.BACKREST_SIZE)),
        )
        collectWhileStarted(DemoSensors.readings()) {
            binding.seatModel.setValues("cushion", it.cushion)
            binding.seatModel.setValues("backrest", it.backrest)
        }
        binding.resetButton.setOnClickListener { binding.seatModel.resetRotation() }
    }

    private fun sensor(size: Int) = SensorMap(SensorLayout.Grid(size, size), colorScale = ColorScale.BlueWhite)
}
