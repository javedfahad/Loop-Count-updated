package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BrandStyle
import com.example.ui.components.EnhancedLoopifyLogo
import com.example.ui.components.LocalBrandStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opening Splash Screen:
 * Automatically renders [ClassicSplashScreen] if the user selects the saved classic style.
 * In Enhanced style, choreographs a crisp, fluid entrance of the actual Tuny Music logo:
 * ambient aura bloom -> disc arrival -> outer rim trace -> symmetrical sound bracket draw-in
 * -> acoustic ripple waves -> play triangle spring pop + diagonal light sheen ->
 * "Tuny Music" + "by Eert Labs" reveal.
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    if (LocalBrandStyle.current == BrandStyle.CLASSIC) {
        ClassicSplashScreen(onSplashFinished = onSplashFinished)
        return
    }

    val discScale = remember { Animatable(0.72f) }
    val discAlpha = remember { Animatable(0f) }
    val rimProgress = remember { Animatable(0f) }
    val arcSweep = remember { Animatable(0f) }
    val innerWaveAlpha = remember { Animatable(0f) }
    val playScale = remember { Animatable(0.35f) }
    val playAlpha = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.2f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
    val glowAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.85f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(16f) }
    val badgeAlpha = remember { Animatable(0f) }
    val badgeOffsetY = remember { Animatable(12f) }

    var finished by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!finished) {
            finished = true
            onSplashFinished()
        }
    }

    LaunchedEffect(Unit) {
        // Stage 1: Atmospheric glow & crisp disc spring arrival
        launch {
            glowAlpha.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        launch {
            discAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            discScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            rimProgress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }

        // Stage 2: Sound brackets sweep symmetrically outward + ripples expand
        delay(180)
        launch {
            arcSweep.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180)
            innerWaveAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
        launch {
            delay(140)
            ripple1.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
        }
        launch {
            delay(320)
            ripple2.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
        }

        // Stage 3: Center play triangle snaps into place + glass sheen glides across
        delay(300)
        launch {
            playAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        }
        launch {
            playScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.56f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            delay(120)
            sheenProgress.snapTo(0f)
            sheenProgress.animateTo(1f, tween(620, easing = LinearEasing))
        }

        // Stage 4: Brand wordmark + "by Eert Labs" pill settle smoothly
        delay(160)
        launch {
            titleAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, tween(460, easing = FastOutSlowInEasing))
        }
        delay(140)
        launch {
            badgeAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
        }
        launch {
            badgeOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }

        // Gentle breathing halo beat before entering Home
        launch {
            glowScale.animateTo(1.12f, tween(700, easing = FastOutSlowInEasing))
            glowScale.animateTo(1.0f, tween(650, easing = FastOutSlowInEasing))
        }

        delay(1350)
        finishOnce()
    }

    val pink = Color(0xFFFF3D7F)
    val violet = Color(0xFF7C3AED)
    val cyan = Color(0xFF00F0E0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05020A))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                finishOnce()
            },
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient studio aura pools behind the emblem
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .alpha(glowAlpha.value)
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f - 48.dp.toPx()
            val spread = (size.minDimension * 0.52f) * glowScale.value

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        violet.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = spread
                ),
                radius = spread,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        pink.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx - spread * 0.36f, cy - spread * 0.12f),
                    radius = spread * 0.72f
                ),
                radius = spread * 0.72f,
                center = Offset(cx - spread * 0.36f, cy - spread * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        cyan.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = Offset(cx + spread * 0.36f, cy + spread * 0.14f),
                    radius = spread * 0.70f
                ),
                radius = spread * 0.70f,
                center = Offset(cx + spread * 0.36f, cy + spread * 0.14f)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Logo stage with live expanding acoustic ripple rings
            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val baseR = 64.dp.toPx()
                    val maxExpand = 44.dp.toPx()

                    if (ripple1.value in 0.01f..0.99f) {
                        val r = baseR + ripple1.value * maxExpand
                        val a = (1f - ripple1.value) * 0.45f
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    pink.copy(alpha = a),
                                    violet.copy(alpha = a * 0.8f),
                                    cyan.copy(alpha = a),
                                    pink.copy(alpha = a)
                                ),
                                center = c
                            ),
                            radius = r,
                            center = c,
                            style = Stroke(width = (2.2f * (1f - ripple1.value * 0.5f)).dp.toPx())
                        )
                    }
                    if (ripple2.value in 0.01f..0.99f) {
                        val r = baseR + ripple2.value * (maxExpand * 1.18f)
                        val a = (1f - ripple2.value) * 0.32f
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    cyan.copy(alpha = a),
                                    violet.copy(alpha = a * 0.8f),
                                    pink.copy(alpha = a),
                                    cyan.copy(alpha = a)
                                ),
                                center = c
                            ),
                            radius = r,
                            center = c,
                            style = Stroke(width = (1.6f * (1f - ripple2.value * 0.5f)).dp.toPx())
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .scale(discScale.value)
                        .alpha(discAlpha.value),
                    contentAlignment = Alignment.Center
                ) {
                    EnhancedLoopifyLogo(
                        size = 132.dp,
                        rimProgress = rimProgress.value,
                        arcSweepProgress = arcSweep.value,
                        innerWaveAlpha = innerWaveAlpha.value,
                        playScale = playScale.value,
                        playAlpha = playAlpha.value,
                        sheenProgress = sheenProgress.value
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Wordmark: "Tuny Music"
            Text(
                text = "Tuny Music",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = (-0.5).sp,
                modifier = Modifier
                    .offset(y = titleOffsetY.value.dp)
                    .alpha(titleAlpha.value)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Subtle glass brand pill: "by Eert Labs"
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.07f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            pink.copy(alpha = 0.42f),
                            violet.copy(alpha = 0.42f),
                            cyan.copy(alpha = 0.42f)
                        )
                    )
                ),
                modifier = Modifier
                    .offset(y = badgeOffsetY.value.dp)
                    .alpha(badgeAlpha.value)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "by ",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFFB4B9C9),
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "Eert Labs",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD8D6FF),
                        letterSpacing = 1.4.sp
                    )
                }
            }
        }
    }
}
