package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lets the user switch anytime between the enhanced crisp logo/opening
 * and the saved original classic logo/opening.
 */
enum class BrandStyle(
    val displayName: String,
    val subtitle: String
) {
    ENHANCED(
        displayName = "Crisp & Animated",
        subtitle = "Enhanced details, glow & opening animation"
    ),
    CLASSIC(
        displayName = "Classic Original",
        subtitle = "Saved previous logo & simple opening"
    ),
    AURORA_PULSE(
        displayName = "Aurora Equalizer",
        subtitle = "Purple & blue circle emblem with equalizer accents"
    ),
    GOLDEN_VINYL(
        displayName = "Golden Vinyl",
        subtitle = "Spinning hi-fi record with brushed gold tonearm"
    ),
    NEW_YEAR(
        displayName = "New Year 2027",
        subtitle = "Festive gold & starburst emblem • Auto-resets after Jan 7"
    )
}

val LocalBrandStyle = staticCompositionLocalOf { BrandStyle.ENHANCED }

object BrandPreferences {
    private const val PREFS_NAME = "tuny_branding_prefs"
    private const val KEY_BRAND_STYLE = "brand_style"
    private const val KEY_NY2027_USER_OVERRIDDEN = "ny2027_user_overridden"

    /**
     * Loads the user's underlying non-seasonal brand style preference.
     */
    fun loadNormalStyle(context: Context): BrandStyle {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_BRAND_STYLE, BrandStyle.ENHANCED.name)
        val parsed = try {
            BrandStyle.valueOf(raw ?: BrandStyle.ENHANCED.name)
        } catch (_: IllegalArgumentException) {
            BrandStyle.ENHANCED
        }
        return if (parsed == BrandStyle.NEW_YEAR) BrandStyle.ENHANCED else parsed
    }

    /**
     * Loads the effective brand style, defaulting to [BrandStyle.NEW_YEAR] through Jan 7, 2027
     * (for both fresh installs and upgrades) unless the user explicitly chose another style,
     * and automatically reverting to [loadNormalStyle] after Jan 7, 2027.
     */
    fun load(context: Context): BrandStyle {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val normalStyle = loadNormalStyle(context)
        val userOverrode = prefs.getBoolean(KEY_NY2027_USER_OVERRIDDEN, false)
        return com.example.util.NewYearSeasonPolicy.resolveEffectiveStyle(
            savedNormalStyle = normalStyle,
            userOverrodeNewYear = userOverrode
        )
    }

    fun save(context: Context, style: BrandStyle) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (style == BrandStyle.NEW_YEAR) {
            // Keep the user's previous normal style intact so Jan 8 reverts smoothly
            editor.putBoolean(KEY_NY2027_USER_OVERRIDDEN, false)
        } else {
            editor.putString(KEY_BRAND_STYLE, style.name)
            if (com.example.util.NewYearSeasonPolicy.isNewYearActive()) {
                editor.putBoolean(KEY_NY2027_USER_OVERRIDDEN, true)
            }
        }
        editor.apply()
    }
}

/**
 * Saved backup copy of the original Tuny Music Logo Emblem.
 * Kept verbatim so the app can always switch back to the classic look.
 */
@Composable
fun ClassicLoopifyLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    colorPink: Color = Color(0xFFFF2A6D),
    colorPurple: Color = Color(0xFF7928CA),
    colorCyan: Color = Color(0xFF00DFD8)
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // 1. Base Dark Disc
            drawCircle(
                color = Color(0xFF140A26),
                radius = w * 0.49f,
                center = Offset(cx, cy)
            )

            // 2. Subtle Concentric Inner Groove Ring
            drawCircle(
                color = Color(0xFF1E0F38),
                radius = w * 0.36f,
                center = Offset(cx, cy)
            )

            // Inner Central Depth Core
            drawCircle(
                color = Color(0xFF0F051D),
                radius = w * 0.26f,
                center = Offset(cx, cy)
            )

            // 3. Left Acoustic Sound Bracket (Pink to Purple)
            val strokeW = (w * 0.082f).coerceAtLeast(3f)
            val arcRadius = w * 0.38f
            val arcRect = Size(arcRadius * 2f, arcRadius * 2f)
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)

            drawArc(
                brush = Brush.verticalGradient(
                    colors = listOf(colorPink, colorPurple),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                ),
                startAngle = 125f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcRect,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // 4. Right Acoustic Sound Bracket (Purple to Cyan)
            drawArc(
                brush = Brush.verticalGradient(
                    colors = listOf(colorPurple, colorCyan),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                ),
                startAngle = 305f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcRect,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // 5. Center Play Triangle (Cyan / Turquoise Gradient)
            val playWidth = w * 0.26f
            val playHeight = playWidth * 1.15f
            val leftX = cx - playWidth * 0.40f
            val rightX = cx + playWidth * 0.60f
            val topY = cy - playHeight * 0.50f
            val bottomY = cy + playHeight * 0.50f

            val playPath = Path().apply {
                moveTo(leftX, topY)
                lineTo(rightX, cy)
                lineTo(leftX, bottomY)
                close()
            }

            drawPath(
                path = playPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFA5F3FC),
                        colorCyan,
                        Color(0xFF00B4D8)
                    ),
                    start = Offset(leftX, topY),
                    end = Offset(rightX, bottomY)
                )
            )
        }
    }
}
