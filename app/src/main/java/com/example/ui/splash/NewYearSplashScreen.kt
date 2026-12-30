package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.NewYearLogo
import com.example.ui.components.drawFourPointStar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
private data class SparkParticle(
    val angleRad: Float,
    val distanceFactor: Float,
    val radiusFactor: Float,
    val color: Color,
    val isStar: Boolean,
    val phaseOffset: Float
)

/**
 * Seasonal **New Year 2027** opening animation.
 *
 * Uses [AdaptiveSplashContainer] so it renders crisp across phones, foldables,
 * tablets, and split-screen multitasking windows, with instant tap-to-skip.
 */
@Composable
fun NewYearSplashScreen(
    onSplashFinished: () -> Unit
) {
    val gold = Color(0xFFFFD76A)
    val warmWhiteGold = Color(0xFFFFF7D6)
    val rosePink = Color(0xFFFF3D7F)
    val cyan = Color(0xFF00F0E0)
    val royalViolet = Color(0xFF6B21A8)

    val discScale = remember { Animatable(0.68f) }
    val discAlpha = remember { Animatable(0f) }
    val rimProgress = remember { Animatable(0f) }
    val arcSweep = remember { Animatable(0f) }
    val innerWaveAlpha = remember { Animatable(0f) }
    val playScale = remember { Animatable(0.32f) }
    val playAlpha = remember { Animatable(0f) }
    val innerSparkles = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.2f) }
    val burstProgress = remember { Animatable(0f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
    val glowAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.84f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(16f) }
    val greetingAlpha = remember { Animatable(0f) }
    val greetingOffsetY = remember { Animatable(12f) }
    val bylineAlpha = remember { Animatable(0f) }

    val particles = remember {
        val palette = listOf(gold, warmWhiteGold, rosePink, cyan)
        List(18) { idx ->
            val deg = (idx * 20f) + if (idx % 2 == 0) 6f else -5f
            SparkParticle(
                angleRad = (deg * PI / 180.0).toFloat(),
                distanceFactor = 0.24f + ((idx * 37) % 100) / 100f * 0.25f,
                radiusFactor = 0.012f + ((idx * 19) % 100) / 100f * 0.016f,
                color = palette[idx % palette.size],
                isStar = idx % 3 == 0,
                phaseOffset = ((idx * 23) % 100) / 100f * 0.18f
            )
        }
    }

    var finished by remember { mutableStateOf(false) }
    fun finishOnce() {
        if (!finished) {
            finished = true
            onSplashFinished()
        }
    }

    LaunchedEffect(Unit) {
        launch { glowAlpha.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch { discAlpha.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
        launch {
            discScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.64f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch { rimProgress.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }

        delay(160)
        launch { arcSweep.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        launch {
            delay(170)
            innerWaveAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            delay(110)
            ripple1.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
        }
        launch {
            delay(280)
            ripple2.animateTo(1f, tween(1050, easing = FastOutSlowInEasing))
        }

        delay(260)
        launch { playAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
        launch {
            playScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.54f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            innerSparkles.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            burstProgress.animateTo(1f, tween(1450, easing = FastOutSlowInEasing))
        }
        launch {
            delay(120)
            sheenProgress.snapTo(0f)
            sheenProgress.animateTo(1f, tween(640, easing = LinearEasing))
        }

        delay(150)
        launch { titleAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
        launch { titleOffsetY.animateTo(0f, tween(440, easing = FastOutSlowInEasing)) }
        delay(120)
        launch { greetingAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        launch { greetingOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
        delay(100)
        launch { bylineAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) }

        launch {
            glowScale.animateTo(1.14f, tween(700, easing = FastOutSlowInEasing))
            glowScale.animateTo(1.0f, tween(650, easing = FastOutSlowInEasing))
        }

        delay(1400)
        finishOnce()
    }

    AdaptiveSplashContainer(
        backgroundColor = Color(0xFF04020D),
        onTapToSkip = { finishOnce() },
        backdrop = { metrics ->
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(glowAlpha.value)
            ) {
                val cx = if (metrics.isSideBySide) size.width * 0.34f else size.width / 2f
                val cy = if (metrics.isSideBySide) size.height / 2f else size.height * 0.43f
                val spread = (size.minDimension * 0.60f) * glowScale.value

                // Deep royal-plum centerpiece aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(royalViolet.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = spread
                    ),
                    radius = spread,
                    center = Offset(cx, cy)
                )
                // Warm champagne-gold celebration bloom upper-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(gold.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(cx + spread * 0.30f, cy - spread * 0.24f),
                        radius = spread * 0.66f
                    ),
                    radius = spread * 0.66f,
                    center = Offset(cx + spread * 0.30f, cy - spread * 0.24f)
                )
                // Festive rose-magenta glow left
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rosePink.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(cx - spread * 0.36f, cy - spread * 0.08f),
                        radius = spread * 0.62f
                    ),
                    radius = spread * 0.62f,
                    center = Offset(cx - spread * 0.36f, cy - spread * 0.08f)
                )
                // Crisp ice-cyan accent lower-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cyan.copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(cx + spread * 0.32f, cy + spread * 0.26f),
                        radius = spread * 0.62f
                    ),
                    radius = spread * 0.62f,
                    center = Offset(cx + spread * 0.32f, cy + spread * 0.26f)
                )
            }
        },
        logoStage = { metrics ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.30f
                val maxExpand = size.minDimension * 0.195f

                // Concentric champagne-gold firework shockwaves
                if (ripple1.value in 0.01f..0.99f) {
                    val r = baseR + ripple1.value * maxExpand
                    val a = (1f - ripple1.value) * 0.56f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                gold.copy(alpha = a),
                                rosePink.copy(alpha = a * 0.85f),
                                warmWhiteGold.copy(alpha = a),
                                cyan.copy(alpha = a * 0.85f),
                                gold.copy(alpha = a)
                            ),
                            center = c
                        ),
                        radius = r,
                        center = c,
                        style = Stroke(width = (size.minDimension * 0.011f * (1f - ripple1.value * 0.45f)).coerceAtLeast(1f))
                    )
                }
                if (ripple2.value in 0.01f..0.99f) {
                    val r = baseR + ripple2.value * (maxExpand * 1.15f)
                    val a = (1f - ripple2.value) * 0.38f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                cyan.copy(alpha = a),
                                gold.copy(alpha = a),
                                rosePink.copy(alpha = a * 0.85f),
                                cyan.copy(alpha = a)
                            ),
                            center = c
                        ),
                        radius = r,
                        center = c,
                        style = Stroke(width = (size.minDimension * 0.008f * (1f - ripple2.value * 0.45f)).coerceAtLeast(0.8f))
                    )
                }

                // Graceful outward New Year starburst & confetti burst
                val bp = burstProgress.value
                if (bp in 0.01f..1f) {
                    particles.forEach { p ->
                        val localP = ((bp - p.phaseOffset) / (1f - p.phaseOffset)).coerceIn(0f, 1f)
                        if (localP <= 0f) return@forEach
                        val dist = baseR * 0.92f + size.minDimension * p.distanceFactor * localP
                        // Subtle upward celebratory float at tail of burst
                        val px = c.x + cos(p.angleRad) * dist
                        val py = c.y + sin(p.angleRad) * dist - (size.minDimension * 0.025f * localP * localP)
                        val fadeIn = (localP / 0.18f).coerceIn(0f, 1f)
                        val fadeOut = ((1f - localP) / 0.35f).coerceIn(0f, 1f)
                        val alpha = (fadeIn * fadeOut * 0.95f).coerceIn(0f, 1f)
                        val pr = size.minDimension * p.radiusFactor * (0.65f + 0.35f * fadeIn)
                        if (p.isStar) {
                            drawFourPointStar(
                                center = Offset(px, py),
                                radius = pr * 1.45f,
                                color = p.color.copy(alpha = alpha)
                            )
                        } else {
                            drawCircle(
                                color = p.color.copy(alpha = alpha),
                                radius = pr * 0.72f,
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }

            NewYearLogo(
                size = metrics.logoSize,
                rimProgress = rimProgress.value,
                arcSweepProgress = arcSweep.value,
                innerWaveAlpha = innerWaveAlpha.value,
                playScale = playScale.value,
                playAlpha = playAlpha.value,
                sparkleProgress = innerSparkles.value,
                sheenProgress = sheenProgress.value,
                modifier = Modifier
                    .scale(discScale.value)
                    .alpha(discAlpha.value)
            )
        },
        brandText = { metrics, alignment ->
            Column(horizontalAlignment = alignment) {
                Text(
                    text = "Tuny Music",
                    fontSize = metrics.titleFontSize,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset(y = titleOffsetY.value.dp)
                        .alpha(titleAlpha.value)
                )
                Spacer(modifier = Modifier.height(metrics.spacingBetweenTitleAndBadge))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = gold.copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                gold.copy(alpha = 0.72f),
                                rosePink.copy(alpha = 0.56f),
                                cyan.copy(alpha = 0.58f)
                            )
                        )
                    ),
                    modifier = Modifier
                        .offset(y = greetingOffsetY.value.dp)
                        .alpha(greetingAlpha.value)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = metrics.badgeHorizontalPadding,
                            vertical = metrics.badgeVerticalPadding
                        )
                    ) {
                        Canvas(modifier = Modifier.size(10.dp)) {
                            drawFourPointStar(
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension * 0.48f,
                                color = warmWhiteGold
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "HAPPY NEW YEAR  •  2027",
                            fontSize = metrics.badgeFontSize,
                            fontWeight = FontWeight.Bold,
                            color = warmWhiteGold,
                            letterSpacing = 1.2.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Canvas(modifier = Modifier.size(10.dp)) {
                            drawFourPointStar(
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension * 0.48f,
                                color = gold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "by Eert Labs",
                    fontSize = (metrics.badgeFontSize.value * 0.92f).sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFB8B4CC),
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    modifier = Modifier.alpha(bylineAlpha.value * 0.85f)
                )
            }
        }
    )
}
