package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.roundToInt

/**
 * Stores Twin Color dual-accent configuration for blending two colors across
 * the app's theme, borders, tabs, glass flashes, and ambient backdrop.
 * [mixRatio] is Color 1's share of the blend (`0.1f..0.9f`, default `0.5f` for 50/50).
 */
@Immutable
data class TwinColorConfig(
    val enabled: Boolean = false,
    val firstColor: ThemeAccent = ThemeAccent.PURPLE,
    val secondColor: ThemeAccent = ThemeAccent.ELECTRIC_BLUE,
    val mixRatio: Float = DEFAULT_MIX_RATIO
) {
    val safeMixRatio: Float
        get() = sanitizeRatio(mixRatio)

    val firstPercent: Int
        get() = (safeMixRatio * 100f).roundToInt().coerceIn(10, 90)

    val secondPercent: Int
        get() = 100 - firstPercent

    /**
     * Weighted color blend: when [safeMixRatio] is 0.8 (80% Color 1 / 20% Color 2),
     * lerps 0.2 from Color 1 toward Color 2.
     */
    val blendedColor: Color
        get() = lerp(firstColor.primaryColor, secondColor.primaryColor, 1f - safeMixRatio)

    fun gradientBrush(alpha: Float = 1f): Brush {
        val c1 = firstColor.primaryColor.copy(alpha = alpha)
        val c2 = secondColor.primaryColor.copy(alpha = alpha)
        val split = safeMixRatio
        val stopStart = (split - GRADIENT_FEATHER).coerceIn(0.01f, 0.96f)
        val stopEnd = (split + GRADIENT_FEATHER).coerceIn(stopStart + 0.02f, 0.99f)
        return Brush.horizontalGradient(
            0f to c1,
            stopStart to c1,
            stopEnd to c2,
            1f to c2
        )
    }

    fun cardTintBrush(isDark: Boolean): Brush {
        val alpha = if (isDark) 0.34f else 0.24f
        return gradientBrush(alpha = alpha)
    }

    fun softWashBrush(alpha: Float = 0.14f): Brush {
        val c1 = firstColor.primaryColor.copy(alpha = alpha)
        val c2 = secondColor.primaryColor.copy(alpha = alpha * 0.85f)
        val split = safeMixRatio.coerceIn(0.15f, 0.85f)
        return Brush.horizontalGradient(
            0f to c1,
            split to c2,
            1f to Color.Transparent
        )
    }

    companion object {
        const val MIN_MIX_RATIO = 0.1f
        const val MAX_MIX_RATIO = 0.9f
        const val DEFAULT_MIX_RATIO = 0.5f
        private const val GRADIENT_FEATHER = 0.14f

        fun sanitizeRatio(raw: Float): Float =
            if (raw.isFinite()) raw.coerceIn(MIN_MIX_RATIO, MAX_MIX_RATIO) else DEFAULT_MIX_RATIO
    }
}

val LocalTwinColor = staticCompositionLocalOf { TwinColorConfig() }

object TwinColorPreferences {
    private const val PREFS_NAME = "tuny_twin_color_prefs"
    private const val KEY_ENABLED = "twin_enabled"
    private const val KEY_FIRST = "twin_first"
    private const val KEY_SECOND = "twin_second"
    private const val KEY_MIX_RATIO = "twin_mix_ratio"

    fun load(context: Context): TwinColorConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val first = parseAccent(prefs.getString(KEY_FIRST, null), ThemeAccent.PURPLE)
        val second = parseAccent(prefs.getString(KEY_SECOND, null), ThemeAccent.ELECTRIC_BLUE)
        val mixRatio = TwinColorConfig.sanitizeRatio(
            prefs.getFloat(KEY_MIX_RATIO, TwinColorConfig.DEFAULT_MIX_RATIO)
        )
        return TwinColorConfig(
            enabled = enabled,
            firstColor = first,
            secondColor = second,
            mixRatio = mixRatio
        )
    }

    fun save(context: Context, config: TwinColorConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_FIRST, config.firstColor.name)
            .putString(KEY_SECOND, config.secondColor.name)
            .putFloat(KEY_MIX_RATIO, config.safeMixRatio)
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
