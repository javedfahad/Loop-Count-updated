package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Stores Twin Color dual-accent configuration for blending two colors across
 * the app's theme, borders, tabs, glass flashes, and ambient backdrop.
 */
@Immutable
data class TwinColorConfig(
    val enabled: Boolean = false,
    val firstColor: ThemeAccent = ThemeAccent.PURPLE,
    val secondColor: ThemeAccent = ThemeAccent.ELECTRIC_BLUE
) {
    val blendedColor: Color
        get() = lerp(firstColor.primaryColor, secondColor.primaryColor, 0.5f)

    fun gradientBrush(alpha: Float = 1f): Brush = Brush.horizontalGradient(
        colors = listOf(
            firstColor.primaryColor.copy(alpha = alpha),
            secondColor.primaryColor.copy(alpha = alpha)
        )
    )

    fun cardTintBrush(isDark: Boolean): Brush {
        val alpha = if (isDark) 0.34f else 0.24f
        return Brush.horizontalGradient(
            colors = listOf(
                firstColor.primaryColor.copy(alpha = alpha),
                secondColor.primaryColor.copy(alpha = alpha)
            )
        )
    }

    fun softWashBrush(alpha: Float = 0.14f): Brush = Brush.horizontalGradient(
        colors = listOf(
            firstColor.primaryColor.copy(alpha = alpha),
            secondColor.primaryColor.copy(alpha = alpha * 0.85f),
            Color.Transparent
        )
    )
}

val LocalTwinColor = staticCompositionLocalOf { TwinColorConfig() }

object TwinColorPreferences {
    private const val PREFS_NAME = "tuny_twin_color_prefs"
    private const val KEY_ENABLED = "twin_enabled"
    private const val KEY_FIRST = "twin_first"
    private const val KEY_SECOND = "twin_second"

    fun load(context: Context): TwinColorConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val first = parseAccent(prefs.getString(KEY_FIRST, null), ThemeAccent.PURPLE)
        val second = parseAccent(prefs.getString(KEY_SECOND, null), ThemeAccent.ELECTRIC_BLUE)
        return TwinColorConfig(
            enabled = enabled,
            firstColor = first,
            secondColor = second
        )
    }

    fun save(context: Context, config: TwinColorConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_FIRST, config.firstColor.name)
            .putString(KEY_SECOND, config.secondColor.name)
            .apply()
    }

    private fun parseAccent(raw: String?, fallback: ThemeAccent): ThemeAccent {
        if (raw.isNullOrBlank()) return fallback
        return try {
            val parsed = ThemeAccent.valueOf(raw)
            if (parsed == ThemeAccent.NONE) fallback else parsed
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
