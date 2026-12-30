package com.algorigo.glcustomviewlibraryapp

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.getSystemService
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModel
import com.algorigo.glcustomviewlibrary.ColorScale
import com.algorigo.glcustomviewlibrary.CurvedSurface
import com.algorigo.glcustomviewlibrary.PressureRegion
import com.algorigo.glcustomviewlibrary.Quad
import com.algorigo.glcustomviewlibrary.SensorLayout
import com.algorigo.glcustomviewlibrary.SensorMap
import com.algorigo.glcustomviewlibrary.SensorRotation
import com.algorigo.glcustomviewlibrary.SurfaceShape
import com.algorigo.glcustomviewlibraryapp.databinding.ActivityImageSeatBinding

/** Heat maps on a seat image, including the editor to find their position. */
class ImageSeatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImageSeatBinding
    private val edits: SeatEdits by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        drawBehindSystemBars()
        super.onCreate(savedInstanceState)
        binding = ActivityImageSeatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()

        binding.pressureMap.regions = edits.regions
        collectWhileStarted(DemoSensors.readings()) {
            binding.pressureMap.setValues(CUSHION, it.cushion)
            binding.pressureMap.setValues(BACKREST, it.backrest)
        }
        setUpEditor()
    }

    private fun setUpEditor() {
        val editor = binding.editor
        editor.editCheckBox.setOnCheckedChangeListener { _, checked ->
            binding.pressureMap.isEditingEnabled = checked
            editor.editControls.isVisible = checked
        }
        binding.pressureMap.onRegionEdited = {
            edits.selectedId = it.id
            onEdited()
        }
        editor.addPointsButton.setOnClickListener {
            try {
                change { it.copy(shape = withMorePoints(it.shape)) }
            } catch (_: IllegalArgumentException) {
                // More points would fold a strongly twisted surface.
                Toast.makeText(this, R.string.surface_twisted, Toast.LENGTH_SHORT).show()
            }
        }
        editor.rotateButton.setOnClickListener {
            change { it.copy(sensor = it.sensor.copy(rotation = it.sensor.rotation.next())) }
        }
        editor.mirrorButton.setOnClickListener { change { it.copy(sensor = it.sensor.copy(mirrored = !it.sensor.mirrored)) } }
        editor.copyButton.setOnClickListener {
            val code = selectedRegion().shape.toCode()
            Log.i(TAG, code)
            getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(TAG, code))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }
        showState()
    }

    private fun change(edit: (PressureRegion) -> PressureRegion) {
        binding.pressureMap.updateRegion(edit(selectedRegion()))
        onEdited()
    }

    private fun onEdited() {
        edits.regions = binding.pressureMap.regions
        showState()
    }

    private fun withMorePoints(shape: SurfaceShape) = when (shape) {
        is Quad -> shape.toCurvedSurface()
        is CurvedSurface ->
            // One new point between two existing ones, so that those stay where they are.
            shape.toCurvedSurface((shape.columns * 2 - 1).coerceAtMost(MAX_POINTS), (shape.rows * 2 - 1).coerceAtMost(MAX_POINTS))
    }

    private fun SensorRotation.next() = SensorRotation.entries[(ordinal + 1) % SensorRotation.entries.size]

    private fun showState() {
        val region = selectedRegion()
        binding.editor.stateText.text =
            getString(R.string.edit_state, region.id, region.shape.controlPoints.size, region.sensor.rotation, region.sensor.mirrored)
    }

    private fun selectedRegion() = edits.regions.first { it.id == edits.selectedId }

    private companion object {
        const val TAG = "SurfaceShape"
        const val MAX_POINTS = 7
    }
}

/** Keeps edited positions when the screen is turned. */
class SeatEdits : ViewModel() {
    var regions = listOf(
        PressureRegion(BACKREST, SeatImage.BACKREST, sensor(DemoSensors.BACKREST_SIZE)),
        PressureRegion(CUSHION, SeatImage.CUSHION, sensor(DemoSensors.CUSHION_SIZE)),
    )
    var selectedId = CUSHION

    private fun sensor(size: Int) = SensorMap(SensorLayout.Grid(size, size), colorScale = ColorScale.BlueWhite)
}

private const val CUSHION = "cushion"
private const val BACKREST = "backrest"

/** Positions in `drawable/seat.xml`, which is 340 x 480. */
object SeatImage {
    /** The seating area is flat: four corners are enough. */
    val CUSHION = Quad.fromPixels(340, 480, 146f, 319f, 270f, 348f, 170f, 397f, 46f, 353f)

    /** The backrest has raised sides and a curved outline. */
    val BACKREST = CurvedSurface.fromPixels(
        340, 480, 4, 4,
        166f, 142f, 198f, 124f, 230f, 119f, 260f, 119f,
        137f, 200f, 178f, 186f, 228f, 180f, 273f, 176f,
        129f, 254f, 172f, 250f, 224f, 246f, 268f, 248f,
        148f, 308f, 184f, 318f, 224f, 328f, 262f, 334f,
    )
}
