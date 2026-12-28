package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AuroraPulseLogo
import com.example.ui.components.GoldenVinylLogo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opening Animation 3: **Aurora Equalizer**
 * Fully responsive via [AdaptiveSplashContainer] with proportional orbiting arcs & sonar rings.
 */
@Composable
fun AuroraPulseSplashScreen(
    onSplashFinished: () -> Unit
) {
    val purple = Color(0xFF9333EA)
    val blue = Color(0xFF3B82F6)
    val cyan = Color(0xFF22D3EE)

    val orbScale = remember { Animatable(0.70f) }
    val orbAlpha = remember { Animatable(0f) }
    val rimProgress = remember { Animatable(0f) }
    val arcSweep = remember { Animatable(0f) }
    val orbitAngle = remember { Animatable(0f) }
    val playScale = remember { Animatable(0.35f) }
    val playAlpha = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.2f) }
    val sonar1 = remember { Animatable(0f) }
    val sonar2 = remember { Animatable(0f) }
    val eq0 = remember { Animatable(0.20f) }
    val eq1 = remember { Animatable(0.20f) }
    val eq2 = remember { Animatable(0.20f) }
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
        launch { orbAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
        launch {
            orbScale.animateTo(1f, spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow))
        }
        launch { rimProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing)) }
        launch { orbitAngle.animateTo(360f, tween(2900, easing = LinearEasing)) }

        delay(160)
        launch { arcSweep.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }

        val eqTargets = listOf(0.55f, 0.90f, 0.60f)
        val eqAnims = listOf(eq0, eq1, eq2)
        eqAnims.forEachIndexed { idx, anim ->
            launch {
                delay(220L + idx * 80L)
                anim.animateTo(1.04f, tween(260, easing = FastOutSlowInEasing))
                anim.animateTo(eqTargets[idx] * 0.7f, tween(160, easing = FastOutSlowInEasing))
                anim.animateTo(eqTargets[idx], spring(dampingRatio = 0.56f, stiffness = 360f))
            }
        }

        launch {
            delay(320)
            sonar1.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
        }
        launch {
            delay(520)
            sonar2.animateTo(1f, tween(1050, easing = FastOutSlowInEasing))
        }

        delay(320)
        launch { playAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
        launch {
            playScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium))
        }
        launch {
            delay(160)
            sheenProgress.snapTo(0f)
            sheenProgress.animateTo(1f, tween(620, easing = LinearEasing))
        }

        delay(360)
        launch { titleAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        launch { titleOffsetY.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }
        delay(140)
        launch { badgeAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
        launch { badgeOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }

        delay(1450)
        finishOnce()
    }

    AdaptiveSplashContainer(
        backgroundColor = Color(0xFF040610),
        onTapToSkip = { finishOnce() },
        backdrop = { metrics ->
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(orbAlpha.value)
            ) {
                val cx = if (metrics.isSideBySide) size.width * 0.34f else size.width / 2f
                val cy = if (metrics.isSideBySide) size.height / 2f else size.height * 0.44f
                val spread = size.minDimension * 0.60f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(purple.copy(alpha = 0.25f), Color.Transparent),
                        center = Offset(cx - spread * 0.34f, cy - spread * 0.14f),
                        radius = spread * 0.90f
                    ),
                    radius = spread * 0.90f,
                    center = Offset(cx - spread * 0.34f, cy - spread * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(blue.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(cx + spread * 0.34f, cy + spread * 0.10f),
                        radius = spread * 0.88f
                    ),
                    radius = spread * 0.88f,
                    center = Offset(cx + spread * 0.34f, cy + spread * 0.10f)
                )
            }
        },
        logoStage = { metrics ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.33f
                val maxExpand = size.minDimension * 0.155f

                if (sonar1.value in 0.01f..0.99f) {
                    val r = baseR + sonar1.value * maxExpand
                    val a = (1f - sonar1.value) * 0.42f
                    drawCircle(
                        color = purple.copy(alpha = a),
                        radius = r,
                        center = c,
                        style = Stroke(width = (size.minDimension * 0.009f).coerceAtLeast(1f))
                    )
                }
                if (sonar2.value in 0.01f..0.99f) {
                    val r = baseR + sonar2.value * (maxExpand * 1.12f)
                    val a = (1f - sonar2.value) * 0.36f
                    drawCircle(
                        color = cyan.copy(alpha = a),
                        radius = r,
                        center = c,
                        style = Stroke(width = (size.minDimension * 0.007f).coerceAtLeast(0.8f))
                    )
                }

                // Dual orbiting purple & blue arcs hugging the logo proportionally
                val orbitR = size.minDimension * 0.365f
                val topLeft = Offset(c.x - orbitR, c.y - orbitR)
                val arcSize = Size(orbitR * 2f, orbitR * 2f)
                val strokeW = (size.minDimension * 0.012f).coerceAtLeast(1.6f)
                rotate(degrees = orbitAngle.value, pivot = c) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(Color.Transparent, purple, Color(0xFFD8B4FE), Color.Transparent),
                            center = c
                        ),
                        startAngle = 0f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        alpha = orbAlpha.value * 0.90f,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(Color.Transparent, blue, cyan, Color.Transparent),
                            center = c
                        ),
                        startAngle = 180f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        alpha = orbAlpha.value * 0.90f,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }

            AuroraPulseLogo(
                size = metrics.logoSize,
                rimProgress = rimProgress.value,
                arcSweepProgress = arcSweep.value,
                eqBars = floatArrayOf(eq0.value, eq1.value, eq2.value),
                playScale = playScale.value,
                playAlpha = playAlpha.value,
                sheenProgress = sheenProgress.value,
                modifier = Modifier
                    .scale(orbScale.value)
                    .alpha(orbAlpha.value)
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
                    color = Color.White.copy(alpha = 0.07f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        Brush.linearGradient(listOf(purple.copy(alpha = 0.55f), blue.copy(alpha = 0.55f), cyan.copy(alpha = 0.50f)))
                    ),
                    modifier = Modifier
                        .offset(y = badgeOffsetY.value.dp)
                        .alpha(badgeAlpha.value)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = metrics.badgeHorizontalPadding,
                            vertical = metrics.badgeVerticalPadding
                        )
                    ) {
                        Text(
                            text = "by ",
                            fontSize = metrics.badgeFontSize,
                            color = Color(0xFFB4C0DC),
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Eert Labs",
                            fontSize = metrics.badgeFontSize,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE0E7FF),
                            letterSpacing = 1.4.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    )
}

/**
 * Opening Animation 4: **Golden Vinyl**
 * Fully responsive via [AdaptiveSplashContainer] with proportional warm spotlight & ripples.
 */
@Composable
fun GoldenVinylSplashScreen(
    onSplashFinished: () -> Unit
) {
    val goldBright = Color(0xFFFEF08A)
    val gold = Color(0xFFF59E0B)
    val goldDeep = Color(0xFFB45309)

    val discScale = remember { Animatable(0.74f) }
    val discAlpha = remember { Animatable(0f) }
    val discRotation = remember { Animatable(-210f) }
    val rimProgress = remember { Animatable(0f) }
    val labelScale = remember { Animatable(0.45f) }
    val tonearmProgress = remember { Animatable(0f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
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
        launch { discAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
        launch {
            discScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
        }
        launch { discRotation.animateTo(0f, tween(1550, easing = FastOutSlowInEasing)) }
        launch { rimProgress.animateTo(1f, tween(740, easing = FastOutSlowInEasing)) }

        delay(240)
        launch {
            labelScale.animateTo(1f, spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium))
        }

        delay(320)
        launch {
            tonearmProgress.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
        }
        launch {
            delay(180)
            ripple1.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
        }
        launch {
            delay(380)
            ripple2.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
        }

        delay(260)
        launch { titleAlpha.animateTo(1f, tween(440, easing = FastOutSlowInEasing)) }
        launch { titleOffsetY.animateTo(0f, tween(460, easing = FastOutSlowInEasing)) }
        delay(140)
        launch { badgeAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
        launch { badgeOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }

        delay(1450)
        finishOnce()
    }

    AdaptiveSplashContainer(
        backgroundColor = Color(0xFF070504),
        onTapToSkip = { finishOnce() },
        backdrop = { metrics ->
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(discAlpha.value)
            ) {
                val cx = if (metrics.isSideBySide) size.width * 0.34f else size.width / 2f
                val cy = if (metrics.isSideBySide) size.height / 2f else size.height * 0.44f
                val spread = size.minDimension * 0.58f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(gold.copy(alpha = 0.22f), goldDeep.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = spread
                    ),
                    radius = spread,
                    center = Offset(cx, cy)
                )
            }
        },
        logoStage = { metrics ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.305f
                val maxExpand = size.minDimension * 0.17f
                if (ripple1.value in 0.01f..0.99f) {
                    val r = baseR + ripple1.value * maxExpand
                    val a = (1f - ripple1.value) * 0.42f
                    drawCircle(
                        color = goldBright.copy(alpha = a),
                        radius = r,
                        center = c,
                        style = Stroke(width = (size.minDimension * 0.0085f).coerceAtLeast(1f))
                    )
                }
                if (ripple2.value in 0.01f..0.99f) {
                    val r = baseR + ripple2.value * (maxExpand * 1.12f)
                    val a = (1f - ripple2.value) * 0.30f
                    drawCircle(
                        color = gold.copy(alpha = a),
                        radius = r,
                        center = c,
                        style = Stroke(width = (size.minDimension * 0.0065f).coerceAtLeast(0.8f))
                    )
                }
            }

            GoldenVinylLogo(
                size = metrics.logoSize,
                discRotation = discRotation.value,
                rimProgress = rimProgress.value,
                labelScale = labelScale.value,
                tonearmProgress = tonearmProgress.value,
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
                    color = Color(0xFFFFFBEB),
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
                    color = gold.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        Brush.linearGradient(listOf(goldBright.copy(alpha = 0.55f), gold.copy(alpha = 0.48f), goldDeep.copy(alpha = 0.45f)))
                    ),
                    modifier = Modifier
                        .offset(y = badgeOffsetY.value.dp)
                        .alpha(badgeAlpha.value)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = metrics.badgeHorizontalPadding,
                            vertical = metrics.badgeVerticalPadding
                        )
                    ) {
                        Text(
                            text = "by ",
                            fontSize = metrics.badgeFontSize,
                            color = Color(0xFFD6C7A9),
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Eert Labs",
                            fontSize = metrics.badgeFontSize,
                            fontWeight = FontWeight.Bold,
                            color = goldBright,
                            letterSpacing = 1.4.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    )
}
