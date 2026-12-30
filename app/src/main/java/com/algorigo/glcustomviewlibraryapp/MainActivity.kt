package com.algorigo.glcustomviewlibraryapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.algorigo.glcustomviewlibraryapp.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        drawBehindSystemBars()
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()

        binding.imageSeatButton.opens<ImageSeatActivity>()
        binding.seatModelButton.opens<SeatModelActivity>()
        binding.scatteredSensorsButton.opens<ScatteredSensorsActivity>()
    }

    private inline fun <reified T : Activity> View.opens() =
        setOnClickListener { startActivity(Intent(this@MainActivity, T::class.java)) }
}
