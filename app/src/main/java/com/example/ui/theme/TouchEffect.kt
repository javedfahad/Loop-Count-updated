package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * App-wide interaction & motion effect preset controlled from Appearance -> Effects.
 * Add new enum entries here to make new motion styles available automatically.
 */
enum class TouchEffectMode(
    val displayName: String,
    val subtitle: String
) {
    JIGGLE(
        displayName = "Jiggle",
        subtitle = "Playful rubber bounce, stretch & glass flash everywhere"
    ),
    PULSE(
        displayName = "Pulse",
        subtitle = "Smooth breathing zoom & glowing ripple ring on tap"
    ),
    GLOW(
        displayName = "Glow",
        subtitle = "Bright liquid-glass light sweep with zero wobble"
    ),
    SNAP(
        displayName = "Snap Pop",
        subtitle = "Fast, crisp button pop & sharp card lift"
    ),
    STATIC(
        displayName = "Static",
        subtitle = "Clean, instant taps & swipes with no wobble"
    );

    val isAnimated: Boolean
        get() = this != STATIC
}

val LocalTouchEffect = staticCompositionLocalOf { TouchEffectMode.JIGGLE }

/**
 * Lightweight mirror of the active [TouchEffectMode] for non-Composable helpers
 * like [kotlinx.coroutines.CoroutineScope.runAfterJiggle].
 */
object TouchEffectState {
    @Volatile
    var currentMode: TouchEffectMode = TouchEffectMode.JIGGLE

    val isJiggleEnabled: Boolean
        get() = currentMode == TouchEffectMode.JIGGLE
}

object EffectPreferences {
    private const val PREFS_NAME = "tuny_effect_prefs"
    private const val KEY_TOUCH_EFFECT_MODE = "touch_effect_mode"

    fun load(context: Context): TouchEffectMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TOUCH_EFFECT_MODE, TouchEffectMode.JIGGLE.name)
        return try {
            TouchEffectMode.valueOf(raw ?: TouchEffectMode.JIGGLE.name)
        } catch (_: IllegalArgumentException) {
            TouchEffectMode.JIGGLE
        }
    }

    fun save(context: Context, mode: TouchEffectMode) {
        TouchEffectState.currentMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOUCH_EFFECT_MODE, mode.name)
            .apply()
    }
}
