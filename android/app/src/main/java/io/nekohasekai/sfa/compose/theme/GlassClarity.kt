package io.nekohasekai.sfa.compose.theme

import android.content.Context
import androidx.compose.runtime.mutableFloatStateOf
import io.nekohasekai.sfa.Application

/**
 * How clear KOne's glass is, the user's own setting: 0 is a solid pane, 1 is little more than its
 * rim, and the middle is each pane's designed tint. Kept in plain preferences beside the theme, and
 * read while drawing, so the slider changes every pane on screen without recomposing anything.
 */
object GlassClarity {
    const val DEFAULT = 0.5f

    /** A pane's tint at 0: nearly solid, so the city is only a hint behind it. */
    private const val SOLID = 0.94f

    /** The share of a pane's designed tint that is left at 1. */
    private const val CLEAREST = 0.12f

    private const val KEY = "glass_clarity"
    private val prefs by lazy { Application.application.getSharedPreferences("kone_appearance", Context.MODE_PRIVATE) }
    private val state by lazy { mutableFloatStateOf(prefs.getFloat(KEY, DEFAULT).coerceIn(0f, 1f)) }

    /** Changes every clear pane at once; [save] keeps it. */
    var value: Float
        get() = state.floatValue
        set(value) {
            state.floatValue = value.coerceIn(0f, 1f)
        }

    /** Writes the setting down, once the finger lets go rather than on every step of a drag. */
    fun save() = prefs.edit().putFloat(KEY, value).apply()

    /** A pane's tint at the current setting, from its designed [base]. */
    fun tint(base: Float): Float {
        val clarity = value
        return if (clarity <= 0.5f) {
            SOLID + (base - SOLID) * (clarity / 0.5f)
        } else {
            base * (1f - (clarity - 0.5f) / 0.5f * (1f - CLEAREST))
        }
    }
}
