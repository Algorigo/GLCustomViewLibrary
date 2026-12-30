package com.algorigo.glcustomviewlibraryapp

import android.graphics.Color
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** The sample is always dark, so the system bars need light icons in the light system theme too. */
fun ComponentActivity.drawBehindSystemBars() {
    val style = SystemBarStyle.dark(Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}

/** Keeps the content clear of the status bar, navigation bar and display cutout. */
fun View.padForSystemBars() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
}

/** Collects the flow while the screen is visible. */
fun <T> ComponentActivity.collectWhileStarted(flow: Flow<T>, onValue: (T) -> Unit) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) { flow.collect { onValue(it) } }
    }
}
