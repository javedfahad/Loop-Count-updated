package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Attaches an unmistakable, responsive elastic bouncy effect + luminous glass shimmer flash
 * to ANY UI element when touched or tapped.
 *
 * Uses `awaitFirstDown(requireUnconsumed = false)` so it works on top of Buttons, IconButtons,
 * Surfaces, and combinedClickable cards without consuming or blocking their click handlers.
 */
fun Modifier.bouncyGlassTouch(
    scaleDown: Float = 0.92f,
    cornerRadius: Dp = 22.dp,
    enableGlassFlash: Boolean = true
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    val glowAnim = remember { Animatable(0f) }
    val sweepAnim = remember { Animatable(0f) }
    val primaryColor = MaterialTheme.colorScheme.primary

    this
        .graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
        .drawWithContent {
            drawContent()
            val glow = glowAnim.value
            if (enableGlassFlash && glow > 0.01f) {
                val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                val sweepX = size.width * sweepAnim.value

                // Luminous frosted glass touch flash + diagonal specular sweep
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f * glow),
                            primaryColor.copy(alpha = 0.22f * glow),
                            Color.White.copy(alpha = 0.10f * glow)
                        ),
                        start = Offset(sweepX - size.width * 0.4f, 0f),
                        end = Offset(sweepX + size.width * 0.4f, size.height)
                    ),
                    cornerRadius = cr
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f * glow),
                    cornerRadius = cr,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }
        .pointerInput(scaleDown) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                scope.launch {
                    sweepAnim.snapTo(0f)
                    launch {
                        glowAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing)
                        )
                    }
                    launch {
                        sweepAnim.animateTo(
                            targetValue = 1.2f,
                            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                        )
                    }
                    scaleAnim.animateTo(
                        targetValue = scaleDown,
                        animationSpec = tween(durationMillis = 75, easing = FastOutSlowInEasing)
                    )
                }

                val upEvent = waitForUpOrCancellation()
                scope.launch {
                    // If it was a super quick tap, ensure the compression is briefly visible before springing out
                    if (upEvent != null && scaleAnim.value > scaleDown + 0.025f) {
                        scaleAnim.animateTo(
                            targetValue = scaleDown,
                            animationSpec = tween(durationMillis = 55, easing = FastOutSlowInEasing)
                        )
                    }
                    // Elastic spring rebound with visible bouncy overshoot
                    launch {
                        scaleAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.40f, // Visible elastic bounce
                                stiffness = 360f
                            )
                        )
                    }
                    launch {
                        glowAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }
        }
}

/**
 * Continuous living glass ambient backdrop with softly drifting luminous orbs
 * so frosted glass cards visibly refract moving light behind them.
 */
@Composable
fun AnimatedGlassBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "glass_backdrop_orbs")

    val orb1Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb1_drift"
    )

    val orb2Progress by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb2_drift"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Top-left / center drifting primary glass orb
        val orb1Center = Offset(
            x = w * (0.18f + 0.55f * orb1Progress),
            y = h * (0.10f + 0.16f * orb2Progress)
        )
        val orb1Radius = (w * 0.68f) * pulseScale
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.20f * intensity),
                    primaryColor.copy(alpha = 0.06f * intensity),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = orb1Radius
            ),
            radius = orb1Radius,
            center = orb1Center
        )

        // Mid-right drifting cyan/secondary glass orb
        val orb2Center = Offset(
            x = w * (0.82f - 0.50f * orb1Progress),
            y = h * (0.48f + 0.22f * orb1Progress)
        )
        val orb2Radius = (w * 0.62f) * (2f - pulseScale)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = 0.15f * intensity),
                    tertiaryColor.copy(alpha = 0.05f * intensity),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = orb2Radius
            ),
            radius = orb2Radius,
            center = orb2Center
        )

        // Bottom ambient rose/primary glow behind bottom dock & mini-player
        val orb3Center = Offset(
            x = w * (0.35f + 0.30f * orb2Progress),
            y = h * 0.86f
        )
        val orb3Radius = w * 0.65f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiaryColor.copy(alpha = 0.13f * intensity),
                    primaryColor.copy(alpha = 0.05f * intensity),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = orb3Radius
            ),
            radius = orb3Radius,
            center = orb3Center
        )
    }
}

/**
 * Continuous diagonal glass shimmer sweep for active/playing glass surfaces.
 */
fun Modifier.animatedGlassShimmer(
    enabled: Boolean = true,
    cornerRadius: Dp = 22.dp
): Modifier = composed {
    if (!enabled) return@composed this

    val infiniteTransition = rememberInfiniteTransition(label = "glass_shimmer")
    val shimmerProgress by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep"
    )

    this.drawWithContent {
        drawContent()
        val bandCenter = size.width * shimmerProgress
        val bandWidth = size.width * 0.35f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                start = Offset(bandCenter - bandWidth, 0f),
                end = Offset(bandCenter + bandWidth, size.height)
            ),
            cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
        )
    }
}
