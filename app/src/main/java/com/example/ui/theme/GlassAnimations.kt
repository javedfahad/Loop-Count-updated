package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lets a button's rubber jiggle + liquid glass flash visibly play before a
 * bottom sheet dismisses or navigates away.
 */
fun CoroutineScope.runAfterJiggle(
    delayMs: Long = 185L,
    action: () -> Unit
) {
    launch {
        delay(delayMs)
        action()
    }
}

/**
 * Global Liquid Glass + Rubber Jiggle touch effect used across buttons, tabs,
 * cards, icon buttons, option rows, and back arrows throughout Tuny Music.
 *
 * Observes gestures on [PointerEventPass.Initial] without consuming events so
 * it works reliably inside ModalBottomSheets, LazyColumns, ScrollViews, Buttons,
 * IconButtons, and Surfaces with zero conflicts.
 */
fun Modifier.bouncyGlassTouch(
    scaleDown: Float = 0.92f,
    cornerRadius: Dp = 22.dp,
    enableGlassFlash: Boolean = true
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val tiltAnim = remember { Animatable(0f) }
    val glowAnim = remember { Animatable(0f) }
    val sweepAnim = remember { Animatable(0f) }
    var tapParity by remember { mutableIntStateOf(0) }
    val primaryColor = MaterialTheme.colorScheme.primary

    // When scaleDown == 1f, callers run their own custom rubber spring and only want the glass flash.
    val doRubber = scaleDown < 0.995f
    val squeezeDelta = (1f - scaleDown).coerceIn(0.06f, 0.22f)

    this
        .graphicsLayer {
            scaleX = scaleXAnim.value
            scaleY = scaleYAnim.value
            rotationZ = tiltAnim.value
        }
        .drawWithContent {
            drawContent()
            val glow = glowAnim.value
            if (enableGlassFlash && glow > 0.01f) {
                val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                val sweepX = size.width * sweepAnim.value

                // Liquid glass volumetric refraction sweep
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.34f * glow),
                            primaryColor.copy(alpha = 0.26f * glow),
                            Color.White.copy(alpha = 0.16f * glow),
                            Color.Transparent
                        ),
                        start = Offset(sweepX - size.width * 0.55f, 0f),
                        end = Offset(sweepX + size.width * 0.45f, size.height)
                    ),
                    cornerRadius = cr
                )

                // Soft top specular meniscus gloss highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f * glow),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.50f
                    ),
                    size = Size(size.width, size.height * 0.50f),
                    cornerRadius = cr
                )

                // Luminous rim flash
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f * glow),
                            primaryColor.copy(alpha = 0.48f * glow),
                            Color.White.copy(alpha = 0.50f * glow)
                        )
                    ),
                    cornerRadius = cr,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }
        .pointerInput(scaleDown) {
            awaitEachGesture {
                // Observe on Initial pass so ModalBottomSheet / clickable never swallow press or release
                var downEvent = awaitPointerEvent(PointerEventPass.Initial)
                while (downEvent.changes.none { it.pressed }) {
                    downEvent = awaitPointerEvent(PointerEventPass.Initial)
                }

                val aspect = if (size.height > 0) size.width.toFloat() / size.height.toFloat() else 1f
                val isWideRow = aspect > 2.2f

                // Wide cards get a crisp vertical squash + safe horizontal bulge so edges stay clean;
                // compact buttons/icons get a lively all-around rubber wobble.
                val pressScaleX = if (isWideRow) (1f + squeezeDelta * 0.35f).coerceAtMost(1.045f)
                else 1f + squeezeDelta * 0.72f
                val pressScaleY = if (isWideRow) (1f - squeezeDelta * 1.15f).coerceAtLeast(0.84f)
                else 1f - squeezeDelta * 0.95f
                val releaseStretchX = if (isWideRow) (1f - squeezeDelta * 0.32f).coerceAtLeast(0.955f)
                else 1f - squeezeDelta * 0.65f
                val releaseStretchY = if (isWideRow) (1f + squeezeDelta * 1.05f).coerceAtMost(1.14f)
                else 1f + squeezeDelta * 0.85f
                val maxTilt = if (isWideRow) 1.6f else (4.8f / aspect.coerceAtLeast(1f)).coerceIn(2.0f, 4.8f)
                val dir = if (tapParity++ % 2 == 0) 1f else -1f

                scope.launch {
                    sweepAnim.snapTo(0f)
                    launch {
                        glowAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing)
                        )
                    }
                    launch {
                        sweepAnim.animateTo(
                            targetValue = 1.35f,
                            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
                        )
                    }
                    if (doRubber) {
                        launch {
                            scaleXAnim.animateTo(
                                targetValue = pressScaleX,
                                animationSpec = tween(durationMillis = 55, easing = FastOutSlowInEasing)
                            )
                        }
                        launch {
                            scaleYAnim.animateTo(
                                targetValue = pressScaleY,
                                animationSpec = tween(durationMillis = 55, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }

                // Wait until all pointers lift (never cancelled by clickable consuming UP)
                var event = awaitPointerEvent(PointerEventPass.Initial)
                while (event.changes.any { it.pressed }) {
                    event = awaitPointerEvent(PointerEventPass.Initial)
                }

                scope.launch {
                    if (doRubber) {
                        // Elastic jelly release bounce with fast unmistakable oscillations
                        launch {
                            scaleXAnim.snapTo(releaseStretchX)
                            scaleXAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.24f,
                                    stiffness = 500f
                                )
                            )
                        }
                        launch {
                            scaleYAnim.snapTo(releaseStretchY)
                            scaleYAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.24f,
                                    stiffness = 500f
                                )
                            )
                        }
                        launch {
                            tiltAnim.snapTo(maxTilt * dir)
                            tiltAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.26f,
                                    stiffness = 480f
                                )
                            )
                        }
                    }
                    launch {
                        glowAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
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
    if (LocalAccentColor.current == ThemeAccent.NONE) return
    val infiniteTransition = rememberInfiniteTransition(label = "glass_backdrop_orbs")

    val orb1Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb1"
    )
    val orb2Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb2"
    )
    val orb3Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb3"
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val alphaScale = (if (isDark) 0.14f else 0.10f) * intensity

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = alphaScale * 1.15f),
                    Color.Transparent
                ),
                center = Offset(
                    x = w * (0.18f + 0.26f * orb1Offset),
                    y = h * (0.14f + 0.18f * orb2Offset)
                ),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(
                x = w * (0.18f + 0.26f * orb1Offset),
                y = h * (0.14f + 0.18f * orb2Offset)
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = alphaScale * 0.95f),
                    Color.Transparent
                ),
                center = Offset(
                    x = w * (0.85f - 0.30f * orb2Offset),
                    y = h * (0.48f + 0.18f * orb3Offset)
                ),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(
                x = w * (0.85f - 0.30f * orb2Offset),
                y = h * (0.48f + 0.18f * orb3Offset)
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = alphaScale * 0.85f),
                    Color.Transparent
                ),
                center = Offset(
                    x = w * (0.30f + 0.35f * orb3Offset),
                    y = h * (0.84f - 0.15f * orb1Offset)
                ),
                radius = w * 0.52f
            ),
            radius = w * 0.52f,
            center = Offset(
                x = w * (0.30f + 0.35f * orb3Offset),
                y = h * (0.84f - 0.15f * orb1Offset)
            )
        )
    }
}

/**
 * Adds a sleek diagonal frosted light sheen gliding across highlighted active cards
 * (like the currently playing track card, active Repeat pill, or active folder mode).
 */
fun Modifier.animatedGlassShimmer(
    enabled: Boolean = true,
    cornerRadius: Dp = 20.dp
): Modifier = composed {
    if (!enabled) return@composed this

    val infiniteTransition = rememberInfiniteTransition(label = "glass_shimmer")
    val progress by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_progress"
    )
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f

    this.drawWithContent {
        drawContent()
        val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
        val startX = size.width * progress
        val bandAlpha = if (isDark) 0.14f else 0.24f

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = bandAlpha),
                    Color.Transparent
                ),
                start = Offset(startX - size.width * 0.25f, 0f),
                end = Offset(startX + size.width * 0.25f, size.height)
            ),
            cornerRadius = cr
        )
    }
}
