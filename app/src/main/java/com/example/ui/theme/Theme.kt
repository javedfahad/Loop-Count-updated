package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val DeepBackground = Color(0xFF0A0B14)
val SurfaceDark = Color(0xFF151828)
val SurfaceVariantDark = Color(0xFF20253A)
val ElectricViolet = Color(0xFF8B5CF6)
val NeonCyan = Color(0xFF06B6D4)
val SunsetPink = Color(0xFFEC4899)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val AccentGreen = Color(0xFF10B981)

@Composable
fun TunyMusicTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: ThemeAccent = ThemeAccent.PURPLE,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val primary = accentColor.primaryColor
    val lightPrimaryContainer = accentColor.lightContainerColor

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.24f),
            onPrimaryContainer = Color.White,
            secondary = NeonCyan,
            onSecondary = Color.Black,
            secondaryContainer = Color(0xFF164E63).copy(alpha = 0.7f),
            onSecondaryContainer = Color(0xFFA5F3FC),
            tertiary = SunsetPink,
            onTertiary = Color.White,
            background = DeepBackground,
            onBackground = TextPrimary,
            surface = SurfaceDark,
            onSurface = TextPrimary,
            surfaceVariant = SurfaceVariantDark,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = Color(0xFF0E101C),
            surfaceContainerLow = Color(0xFF141829),
            surfaceContainer = Color(0xFF191E32),
            surfaceContainerHigh = Color(0xFF20263F),
            surfaceContainerHighest = Color(0xFF282F4D),
            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF334155)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = lightPrimaryContainer,
            onPrimaryContainer = BentoTextPrimaryLight,
            secondary = NeonCyan,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F7FA),
            onSecondaryContainer = Color(0xFF006064),
            tertiary = SunsetPink,
            onTertiary = Color.White,
            background = Color(0xFFF4F6FB),
            onBackground = BentoTextPrimaryLight,
            surface = Color(0xFFFFFFFF),
            onSurface = BentoTextPrimaryLight,
            surfaceVariant = Color(0xFFE6ECF7),
            onSurfaceVariant = BentoTextSecondaryLight,
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF1F5FC),
            surfaceContainer = Color(0xFFEBF0FA),
            surfaceContainerHigh = Color(0xFFE3EAF6),
            surfaceContainerHighest = Color(0xFFDCE4F2),
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFFCBD5E1)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

/**
 * Reusable Glassmorphism styling tokens that adapt seamlessly to Light and Dark themes.
 * Ensures crisp, 360-degree visible borders and distinct frosted surfaces in both Light and Dark mode.
 */
object GlassStyle {
    @Composable
    fun cardBackground(
        isSelected: Boolean = false,
        isHighlighted: Boolean = false
    ): Color {
        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.background.red < 0.2f
        return when {
            isSelected -> scheme.primaryContainer.copy(alpha = if (isDark) 0.52f else 0.78f)
            isHighlighted -> if (isDark) {
                scheme.surfaceContainerHighest.copy(alpha = 0.82f)
            } else {
                scheme.primaryContainer.copy(alpha = 0.45f)
            }
            else -> if (isDark) {
                scheme.surfaceContainerLow.copy(alpha = 0.78f)
            } else {
                scheme.surfaceContainerLow.copy(alpha = 0.92f)
            }
        }
    }

    @Composable
    fun floatingBarBackground(): Color {
        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.background.red < 0.2f
        return if (isDark) {
            scheme.surfaceContainerHigh.copy(alpha = 0.90f)
        } else {
            scheme.surface.copy(alpha = 0.96f)
        }
    }

    @Composable
    fun luminousBorder(
        width: Dp = 1.dp,
        isSelected: Boolean = false,
        isHighlighted: Boolean = false
    ): BorderStroke {
        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.background.red < 0.2f
        val topHighlight = when {
            isSelected -> scheme.primary
            isHighlighted -> scheme.primary.copy(alpha = 0.75f)
            isDark -> Color.White.copy(alpha = 0.18f)
            else -> scheme.primary.copy(alpha = 0.28f)
        }
        val bottomEdge = when {
            isSelected -> scheme.primary.copy(alpha = 0.65f)
            isHighlighted -> scheme.primary.copy(alpha = 0.38f)
            isDark -> scheme.outline.copy(alpha = 0.28f)
            else -> scheme.outline.copy(alpha = 0.36f)
        }
        return BorderStroke(
            width = width,
            brush = Brush.linearGradient(
                colors = listOf(topHighlight, bottomEdge)
            )
        )
    }
}
