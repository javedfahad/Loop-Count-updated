package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Wraps the active [LoopifyLogo] with a smooth, continuous dual-orbit **purple & blue**
 * circling halo animation designed for the About and Support hero headers.
 */
@Composable
fun OrbitalLogoFrame(
    modifier: Modifier = Modifier,
    logoSize: Dp = 80.dp,
    ringPadding: Dp = 28.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orbital_logo_transition")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit_angle"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit_angle"
    )

    val purple = Color(0xFF9333EA)
    val purpleSoft = Color(0xFFD8B4FE)
    val blue = Color(0xFF2563EB)
    val skyBlue = Color(0xFF38BDF8)

    val totalSize = logoSize + ringPadding

    Box(
        modifier = modifier.size(totalSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(totalSize)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val center = Offset(cx, cy)

            val outerR = (w * 0.455f).coerceAtLeast(1f)
            val innerR = (w * 0.398f).coerceAtLeast(1f)
            val outerStroke = (w * 0.027f).coerceAtLeast(1.6f)
            val innerStroke = (w * 0.014f).coerceAtLeast(1.0f)
            val outerTopLeft = Offset(cx - outerR, cy - outerR)
            val outerSize = Size(outerR * 2f, outerR * 2f)
            val innerTopLeft = Offset(cx - innerR, cy - innerR)
            val innerSize = Size(innerR * 2f, innerR * 2f)

            // Soft purple (left) and blue (right) ambient aura pools behind the logo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(purple.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(cx - outerR * 0.38f, cy),
                    radius = outerR * 0.95f
                ),
                radius = outerR * 0.95f,
                center = Offset(cx - outerR * 0.38f, cy)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(skyBlue.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(cx + outerR * 0.38f, cy),
                    radius = outerR * 0.95f
                ),
                radius = outerR * 0.95f,
                center = Offset(cx + outerR * 0.38f, cy)
            )

            // Faint circular track ring for clean grounding on both light & dark themes
            drawCircle(
                color = purple.copy(alpha = 0.14f),
                radius = outerR,
                center = center,
                style = Stroke(width = (w * 0.011f).coerceAtLeast(1f))
            )

            // Main outer dual-orbit ring: Purple arc (left/top) & Blue arc (right/bottom)
            rotate(degrees = outerAngle, pivot = center) {
                // Soft glow under-strokes
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, purple.copy(alpha = 0.34f), purpleSoft.copy(alpha = 0.40f), Color.Transparent),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 132f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = outerStroke * 2.5f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, blue.copy(alpha = 0.34f), skyBlue.copy(alpha = 0.40f), Color.Transparent),
                        center = center
                    ),
                    startAngle = 180f,
                    sweepAngle = 132f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = outerStroke * 2.5f, cap = StrokeCap.Round)
                )

                // Crisp primary orbiting purple arc
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(purple.copy(alpha = 0.04f), purple, purpleSoft),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 132f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                )

                // Crisp primary orbiting blue arc (opposite side)
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(blue.copy(alpha = 0.04f), blue, skyBlue),
                        center = center
                    ),
                    startAngle = 180f,
                    sweepAngle = 132f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                )

                // Bright comet head beads scaled proportionally at the leading tips
                val haloR = (w * 0.055f).coerceAtLeast(3.2f)
                val coreR = (w * 0.028f).coerceAtLeast(1.8f)
                val glintR = (w * 0.014f).coerceAtLeast(1.0f)

                val purpleRad = (132f * PI.toFloat()) / 180f
                val purpleHead = Offset(cx + cos(purpleRad) * outerR, cy + sin(purpleRad) * outerR)
                drawCircle(color = purple.copy(alpha = 0.42f), radius = haloR, center = purpleHead)
                drawCircle(color = purpleSoft, radius = coreR, center = purpleHead)
                drawCircle(color = Color.White, radius = glintR, center = purpleHead)

                val blueRad = ((180f + 132f) * PI.toFloat()) / 180f
                val blueHead = Offset(cx + cos(blueRad) * outerR, cy + sin(blueRad) * outerR)
                drawCircle(color = blue.copy(alpha = 0.42f), radius = haloR, center = blueHead)
                drawCircle(color = skyBlue, radius = coreR, center = blueHead)
                drawCircle(color = Color.White, radius = glintR, center = blueHead)
            }

            // Delicate counter-rotating inner purple & blue accent arcs
            rotate(degrees = innerAngle, pivot = center) {
                drawArc(
                    color = blue.copy(alpha = 0.55f),
                    startAngle = 30f,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = purple.copy(alpha = 0.55f),
                    startAngle = 210f,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                )
            }
        }

        LoopifyLogo(
            size = logoSize,
            animated = false
        )
    }
}
