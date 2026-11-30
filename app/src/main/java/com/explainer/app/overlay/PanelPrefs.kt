package com.explainer.app.overlay

import android.content.Context
import androidx.core.content.edit

/** Panel height (fraction of the screen height), shared by the floating window and the text-selection panel. */
object PanelPrefs {
    const val MIN_FRACTION = 0.25f
    const val MAX_FRACTION = 1f
    private const val DEFAULT_FRACTION = 0.55f

    private fun prefs(c: Context) = c.getSharedPreferences("bubble", Context.MODE_PRIVATE)

    fun heightFraction(c: Context): Float =
        prefs(c).getFloat("panel_fraction", DEFAULT_FRACTION).coerceIn(MIN_FRACTION, MAX_FRACTION)

    fun setHeightFraction(c: Context, value: Float) =
        prefs(c).edit { putFloat("panel_fraction", value.coerceIn(MIN_FRACTION, MAX_FRACTION)) }
}
