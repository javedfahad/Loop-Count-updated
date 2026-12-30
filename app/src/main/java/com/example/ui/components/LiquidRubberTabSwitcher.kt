package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalTouchEffect
import com.example.ui.theme.LocalTwinColor
import com.example.ui.theme.TouchEffectMode
import com.example.ui.theme.animatedGlassShimmer
import com.example.ui.theme.bouncyGlassTouch
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Liquid-glass segmented tab bar synced continuously with a 2-page [PagerState].
 * Evaluates swipe offsets inside layout/layer/draw phases to avoid per-frame recompositions,
 * and gives EVERY [TouchEffectMode] its own smooth, distinct reaction on taps AND swipes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidRubberTabSwitcher(
    pagerState: PagerState,
    firstLabel: String = "All Audios",
    secondLabel: String = "Folders",
    onTabReselected: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val effectMode = LocalTouchEffect.current
    val pillScaleX = remember { Animatable(1f) }
    val pillScaleY = remember { Animatable(1f) }
    val pillTilt = remember { Animatable(0f) }
    val barScaleX = remember { Animatable(1f) }
    val barScaleY = remember { Animatable(1f) }
    val leftLabelScale = remember { Animatable(1f) }
    val rightLabelScale = remember { Animatable(1f) }
    val transitionFlash = remember { Animatable(0f) }
    var lastPage by remember { mutableIntStateOf(pagerState.currentPage) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary

    fun triggerTabEffect(targetPage: Int) {
        if (effectMode == TouchEffectMode.STATIC) return
        val dir = if (targetPage == 1) 1f else -1f
        activeJob?.cancel()
        activeJob = scope.launch {
            when (effectMode) {
                TouchEffectMode.JIGGLE -> {
                    val bouncy = spring<Float>(dampingRatio = 0.25f, stiffness = 460f)
                    val labelBounce = spring<Float>(dampingRatio = 0.28f, stiffness = 500f)
                    launch { pillScaleX.snapTo(1.13f); pillScaleX.animateTo(1f, bouncy) }
                    launch { pillScaleY.snapTo(0.84f); pillScaleY.animateTo(1f, bouncy) }
                    launch { pillTilt.snapTo(dir * 2.4f); pillTilt.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 420f)) }
                    launch { barScaleX.snapTo(1.022f); barScaleX.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 440f)) }
                    launch { barScaleY.snapTo(0.94f); barScaleY.animateTo(1f, spring(dampingRatio = 0.30f, stiffness = 440f)) }
                    launch { leftLabelScale.snapTo(if (targetPage == 0) 1.18f else 0.90f); leftLabelScale.animateTo(1f, labelBounce) }
                    launch { rightLabelScale.snapTo(if (targetPage == 1) 1.18f else 0.90f); rightLabelScale.animateTo(1f, labelBounce) }
                    launch { transitionFlash.snapTo(0.65f); transitionFlash.animateTo(0f, tween(320, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.PULSE -> {
                    val breathe = spring<Float>(dampingRatio = 0.56f, stiffness = 290f)
                    launch { pillScaleX.snapTo(1.07f); pillScaleX.animateTo(1f, breathe) }
                    launch { pillScaleY.snapTo(1.07f); pillScaleY.animateTo(1f, breathe) }
                    launch { leftLabelScale.snapTo(if (targetPage == 0) 1.10f else 0.94f); leftLabelScale.animateTo(1f, breathe) }
                    launch { rightLabelScale.snapTo(if (targetPage == 1) 1.10f else 0.94f); rightLabelScale.animateTo(1f, breathe) }
                    launch { transitionFlash.snapTo(1f); transitionFlash.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.GLOW -> {
                    // Pure luminous light sweep — zero wobble!
                    launch { pillScaleX.snapTo(1f); pillScaleY.snapTo(1f); pillTilt.snapTo(0f) }
                    launch { transitionFlash.snapTo(1f); transitionFlash.animateTo(0f, tween(500, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.SNAP -> {
                    val crisp = spring<Float>(dampingRatio = 0.52f, stiffness = 980f)
                    launch { pillScaleX.snapTo(0.93f); pillScaleX.animateTo(1f, crisp) }
                    launch { pillScaleY.snapTo(0.93f); pillScaleY.animateTo(1f, crisp) }
                    launch { leftLabelScale.snapTo(if (targetPage == 0) 1.12f else 0.94f); leftLabelScale.animateTo(1f, crisp) }
                    launch { rightLabelScale.snapTo(if (targetPage == 1) 1.12f else 0.94f); rightLabelScale.animateTo(1f, crisp) }
                    launch { transitionFlash.snapTo(0.90f); transitionFlash.animateTo(0f, tween(210, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.ICE -> {
                    // Solid rigid glacier snap & bright icy sheen
                    val rigid = spring<Float>(dampingRatio = 0.70f, stiffness = 430f)
                    launch { pillScaleX.snapTo(0.955f); pillScaleX.animateTo(1f, rigid) }
                    launch { pillScaleY.snapTo(0.955f); pillScaleY.animateTo(1f, rigid) }
                    launch { leftLabelScale.snapTo(if (targetPage == 0) 1.07f else 0.96f); leftLabelScale.animateTo(1f, rigid) }
                    launch { rightLabelScale.snapTo(if (targetPage == 1) 1.07f else 0.96f); rightLabelScale.animateTo(1f, rigid) }
                    launch { transitionFlash.snapTo(1f); transitionFlash.animateTo(0f, tween(440, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.FROST -> {
                    // Soft billowing arrival with electric icy-blue rim & pale snowy condensation glow
                    val drift = spring<Float>(dampingRatio = 0.84f, stiffness = 270f)
                    launch { pillScaleX.snapTo(0.975f); pillScaleX.animateTo(1f, drift) }
                    launch { pillScaleY.snapTo(0.975f); pillScaleY.animateTo(1f, drift) }
                    launch { barScaleY.snapTo(0.985f); barScaleY.animateTo(1f, drift) }
                    launch { leftLabelScale.snapTo(if (targetPage == 0) 1.06f else 0.97f); leftLabelScale.animateTo(1f, drift) }
                    launch { rightLabelScale.snapTo(if (targetPage == 1) 1.06f else 0.97f); rightLabelScale.animateTo(1f, drift) }
                    launch { transitionFlash.snapTo(1f); transitionFlash.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.CRACK -> {
                    val impact = spring<Float>(dampingRatio = 0.44f, stiffness = 860f)
                    launch { pillScaleX.snapTo(0.90f); pillScaleX.animateTo(1f, impact) }
                    launch { pillScaleY.snapTo(0.90f); pillScaleY.animateTo(1f, impact) }
                    launch { pillTilt.snapTo(dir * 1.4f); pillTilt.animateTo(0f, spring(dampingRatio = 0.46f, stiffness = 780f)) }
                    launch { leftLabelScale.snapTo(if (targetPage == 0) 1.14f else 0.92f); leftLabelScale.animateTo(1f, impact) }
                    launch { rightLabelScale.snapTo(if (targetPage == 1) 1.14f else 0.92f); rightLabelScale.animateTo(1f, impact) }
                    launch { transitionFlash.snapTo(0.95f); transitionFlash.animateTo(0f, tween(300, easing = FastOutSlowInEasing)) }
                }
                TouchEffectMode.STATIC -> Unit
            }
        }
    }

    // Fire the active tab effect whenever the page changes — whether from a tap OR a swipe!
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastPage) {
            lastPage = pagerState.currentPage
            triggerTabEffect(pagerState.currentPage)
        }
    }

    // Derived boolean so label colors only recompose when crossing the halfway mark (not every pixel!)
    val isRightHalf by remember(pagerState) {
        derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction) >= 0.5f
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = barScaleX.value
                scaleY = barScaleY.value
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(4.dp)
        ) {
            val spacing = 6.dp
            val tabWidth = ((maxWidth - spacing) / 2f).coerceAtLeast(0.dp)
            val density = LocalDensity.current
            val travelPx = with(density) { (tabWidth + spacing).toPx() }

            // Continuous liquid-glass sliding pill synced in offset/layer/draw phases (zero recompositions!)
            val twinConfig = LocalTwinColor.current
            val activePillBrush = if (twinConfig.enabled) twinConfig.gradientBrush() else null
            Box(
                modifier = Modifier
                    .width(tabWidth)
                    .fillMaxHeight()
                    .offset {
                        val p = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                        IntOffset(x = (p * travelPx).roundToInt(), y = 0)
                    }
                    .graphicsLayer {
                        val p = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                        val dragWave = sin(p * PI).toFloat()
                        val offsetFrac = pagerState.currentPageOffsetFraction.coerceIn(-0.5f, 0.5f)
                        val dragStretchX = when (effectMode) {
                            TouchEffectMode.JIGGLE -> 1f + 0.11f * dragWave
                            TouchEffectMode.PULSE -> 1f + 0.055f * dragWave
                            TouchEffectMode.SNAP -> 1f - 0.045f * dragWave
                            TouchEffectMode.ICE -> 1f + 0.025f * dragWave
                            TouchEffectMode.FROST -> 1f + 0.035f * dragWave
                            TouchEffectMode.CRACK -> 1f - 0.05f * dragWave
                            TouchEffectMode.GLOW, TouchEffectMode.STATIC -> 1f
                        }
                        val dragSquashY = when (effectMode) {
                            TouchEffectMode.JIGGLE -> 1f - 0.12f * dragWave
                            TouchEffectMode.PULSE -> 1f + 0.055f * dragWave
                            TouchEffectMode.SNAP -> 1f - 0.045f * dragWave
                            TouchEffectMode.ICE -> 1f - 0.015f * dragWave
                            TouchEffectMode.FROST -> 1f + 0.028f * dragWave
                            TouchEffectMode.CRACK -> 1f - 0.05f * dragWave
                            TouchEffectMode.GLOW, TouchEffectMode.STATIC -> 1f
                        }
                        val dragTilt = when (effectMode) {
                            TouchEffectMode.JIGGLE -> offsetFrac * 3.8f
                            TouchEffectMode.CRACK -> offsetFrac * 1.6f
                            TouchEffectMode.ICE -> offsetFrac * 0.9f
                            else -> 0f
                        }
                        scaleX = pillScaleX.value * dragStretchX
                        scaleY = pillScaleY.value * dragSquashY
                        rotationZ = pillTilt.value + dragTilt
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (activePillBrush != null) {
                            Modifier.background(activePillBrush)
                        } else {
                            Modifier.background(primaryColor)
                        }
                    )
                    .drawWithContent {
                        drawContent()
                        val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        // Broad, smooth glossy white highlight spanning the full pill
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.30f),
                                0.58f to Color.White.copy(alpha = 0.14f),
                                1f to Color.White.copy(alpha = 0.03f)
                            ),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.34f),
                            cornerRadius = cr,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        if (effectMode == TouchEffectMode.STATIC) return@drawWithContent
                        val p = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                        val dragWave = sin(p * PI).toFloat()
                        val strength = maxOf(transitionFlash.value, dragWave * 0.85f)
                        if (strength <= 0.02f) return@drawWithContent
                        when (effectMode) {
                            TouchEffectMode.GLOW -> {
                                val sx = size.width * (1.25f - strength * 1.5f)
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.45f * strength),
                                            Color.Transparent
                                        ),
                                        startX = sx - size.width * 0.45f,
                                        endX = sx + size.width * 0.45f
                                    ),
                                    cornerRadius = cr
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.70f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 2.0.dp.toPx())
                                )
                            }
                            TouchEffectMode.FROST -> {
                                drawRoundRect(
                                    color = Color(0xFF69CEFF).copy(alpha = 0.55f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 3.0.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.78f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.2.dp.toPx())
                                )
                            }
                            TouchEffectMode.ICE -> {
                                drawRoundRect(
                                    color = Color(0xFFD5F3FF).copy(alpha = 0.28f * strength),
                                    cornerRadius = cr
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.70f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.8.dp.toPx())
                                )
                            }
                            TouchEffectMode.CRACK -> {
                                drawRoundRect(
                                    color = Color(0xFF05080F).copy(alpha = 0.36f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 2.4.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.80f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.1.dp.toPx())
                                )
                            }
                            TouchEffectMode.PULSE -> {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.52f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = (1.2f + 1.8f * strength).dp.toPx())
                                )
                            }
                            TouchEffectMode.SNAP -> {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.62f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }
                            TouchEffectMode.JIGGLE -> {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.35f * strength),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.3.dp.toPx())
                                )
                            }
                            TouchEffectMode.STATIC -> Unit
                        }
                    }
                    .animatedGlassShimmer(enabled = true, cornerRadius = 14.dp)
            ) {}

            // Interactive tab labels sitting above the gliding pill
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                val allSelected = pagerState.currentPage == 0
                val leftColor by animateColorAsState(
                    targetValue = if (!isRightHalf) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(160),
                    label = "tab_left_color"
                )
                val rightColor by animateColorAsState(
                    targetValue = if (isRightHalf) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(160),
                    label = "tab_right_color"
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            triggerTabEffect(0)
                            if (pagerState.currentPage != 0) {
                                scope.launch { pagerState.animateScrollToPage(0) }
                            } else {
                                onTabReselected(0)
                            }
                        }
                        .testTag("tab_all_audios")
                ) {
                    Text(
                        text = firstLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                        color = leftColor,
                        modifier = Modifier.graphicsLayer {
                            scaleX = leftLabelScale.value
                            scaleY = leftLabelScale.value
                        }
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            triggerTabEffect(1)
                            if (pagerState.currentPage != 1) {
                                scope.launch { pagerState.animateScrollToPage(1) }
                            } else {
                                onTabReselected(1)
                            }
                        }
                        .testTag("tab_folders")
                ) {
                    Text(
                        text = secondLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (!allSelected) FontWeight.Bold else FontWeight.Medium,
                        color = rightColor,
                        modifier = Modifier.graphicsLayer {
                            scaleX = rightLabelScale.value
                            scaleY = rightLabelScale.value
                        }
                    )
                }
            }
        }
    }
}
