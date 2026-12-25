package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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

val LocalAccentColor = staticCompositionLocalOf { ThemeAccent.PURPLE }

@Composable
fun TunyMusicTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: ThemeAccent = ThemeAccent.PURPLE,
    twinColor: TwinColorConfig = TwinColorConfig(),
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val isTwin = twinColor.enabled
    val isNoColor = !isTwin && accentColor == ThemeAccent.NONE
    val primary = if (isTwin) twinColor.firstColor.primaryColor else accentColor.primaryColor
    val lightPrimaryContainer = if (isTwin) {
        twinColor.firstColor.lightContainerColor
    } else {
        accentColor.lightContainerColor
    }
    val secondaryAccent = if (isTwin) twinColor.secondColor.primaryColor else NeonCyan
    val tertiaryAccent = if (isTwin) twinColor.blendedColor else SunsetPink

    val colorScheme = if (isNoColor) {
        if (isDark) {
            darkColorScheme(
                primary = Color(0xFFE5E7EB),
                onPrimary = Color(0xFF111315),
                primaryContainer = Color(0xFF2E3035),
                onPrimaryContainer = Color(0xFFF3F4F6),
                secondary = Color(0xFFA1A1AA),
                onSecondary = Color(0xFF111315),
                secondaryContainer = Color(0xFF27272A),
                onSecondaryContainer = Color(0xFFE4E4E7),
                tertiary = Color(0xFF71717A),
                onTertiary = Color.White,
                background = Color(0xFF0C0C0E),
                onBackground = Color(0xFFF4F4F5),
                surface = Color(0xFF161618),
                onSurface = Color(0xFFF4F4F5),
                surfaceVariant = Color(0xFF222226),
                onSurfaceVariant = Color(0xFFA1A1AA),
                surfaceContainerLowest = Color(0xFF0E0E10),
                surfaceContainerLow = Color(0xFF141417),
                surfaceContainer = Color(0xFF1A1A1E),
                surfaceContainerHigh = Color(0xFF202025),
                surfaceContainerHighest = Color(0xFF27272D),
                outline = Color(0xFF52525B),
                outlineVariant = Color(0xFF3F3F46)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF18181B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE4E4E7),
                onPrimaryContainer = Color(0xFF18181B),
                secondary = Color(0xFF52525B),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE4E4E7),
                onSecondaryContainer = Color(0xFF27272A),
                tertiary = Color(0xFF71717A),
                onTertiary = Color.White,
                background = Color(0xFFF4F4F5),
                onBackground = Color(0xFF18181B),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF18181B),
                surfaceVariant = Color(0xFFE4E4E7),
                onSurfaceVariant = Color(0xFF52525B),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFFF4F4F5),
                surfaceContainer = Color(0xFFECECEE),
                surfaceContainerHigh = Color(0xFFE4E4E7),
                surfaceContainerHighest = Color(0xFFD4D4D8),
                outline = Color(0xFFA1A1AA),
                outlineVariant = Color(0xFFD4D4D8)
            )
        }
    } else if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = (if (isTwin) twinColor.blendedColor else primary).copy(alpha = 0.28f),
            onPrimaryContainer = Color.White,
            secondary = secondaryAccent,
            onSecondary = if (isTwin) Color.White else Color.Black,
            secondaryContainer = if (isTwin) {
                secondaryAccent.copy(alpha = 0.24f)
            } else {
                Color(0xFF164E63).copy(alpha = 0.7f)
            },
            onSecondaryContainer = if (isTwin) Color.White else Color(0xFFA5F3FC),
            tertiary = tertiaryAccent,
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
            primaryContainer = if (isTwin) twinColor.blendedColor.copy(alpha = 0.22f) else lightPrimaryContainer,
            onPrimaryContainer = BentoTextPrimaryLight,
            secondary = secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = if (isTwin) {
                twinColor.secondColor.lightContainerColor
            } else {
                Color(0xFFE0F7FA)
            },
            onSecondaryContainer = if (isTwin) BentoTextPrimaryLight else Color(0xFF006064),
            tertiary = tertiaryAccent,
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

    CompositionLocalProvider(
        LocalAccentColor provides accentColor,
        LocalTwinColor provides twinColor
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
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
        val isTwin = LocalTwinColor.current.enabled
        val topHighlight = when {
            isSelected -> scheme.primary
            isHighlighted -> scheme.primary.copy(alpha = if (isTwin) 0.85f else 0.75f)
            isTwin -> scheme.primary.copy(alpha = if (isDark) 0.34f else 0.32f)
            isDark -> Color.White.copy(alpha = 0.18f)
            else -> scheme.primary.copy(alpha = 0.28f)
        }
        val bottomEdge = when {
            isSelected -> if (isTwin) scheme.secondary else scheme.primary.copy(alpha = 0.65f)
            isHighlighted -> if (isTwin) scheme.secondary.copy(alpha = 0.72f) else scheme.primary.copy(alpha = 0.38f)
            isTwin -> scheme.secondary.copy(alpha = if (isDark) 0.36f else 0.32f)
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

    @Composable
    fun accentBrush(alpha: Float = 1f): Brush {
        val twin = LocalTwinColor.current
        return if (twin.enabled) {
            twin.gradientBrush(alpha)
        } else {
            SolidColor(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
        }
    }

    @Composable
    fun selectedCardBrush(): Brush {
        val twin = LocalTwinColor.current
        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.background.red < 0.2f
        return if (twin.enabled) {
            twin.cardTintBrush(isDark = isDark)
        } else {
            SolidColor(cardBackground(isSelected = true))
        }
    }
}
