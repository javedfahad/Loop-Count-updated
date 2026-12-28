package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Liquid-glass segmented tab bar synced continuously with a 2-page [PagerState].
 * Glides, stretches, and fires a rubber jiggle on BOTH tab taps and horizontal swipes.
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
    var lastPage by remember { mutableIntStateOf(pagerState.currentPage) }

    fun triggerRubberJiggle(targetPage: Int) {
        val dir = if (targetPage == 1) 1f else -1f
        when (effectMode) {
            TouchEffectMode.STATIC, TouchEffectMode.GLOW -> return
            TouchEffectMode.JIGGLE -> {
                val bouncy = spring<Float>(dampingRatio = 0.25f, stiffness = 460f)
                val labelBounce = spring<Float>(dampingRatio = 0.28f, stiffness = 500f)

                scope.launch {
                    pillScaleX.snapTo(1.13f)
                    pillScaleX.animateTo(1f, bouncy)
                }
                scope.launch {
                    pillScaleY.snapTo(0.84f)
                    pillScaleY.animateTo(1f, bouncy)
                }
                scope.launch {
                    pillTilt.snapTo(dir * 2.4f)
                    pillTilt.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 420f))
                }
                scope.launch {
                    barScaleX.snapTo(1.022f)
                    barScaleX.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 440f))
                }
                scope.launch {
                    barScaleY.snapTo(0.94f)
                    barScaleY.animateTo(1f, spring(dampingRatio = 0.30f, stiffness = 440f))
                }
                scope.launch {
                    leftLabelScale.snapTo(if (targetPage == 0) 1.18f else 0.90f)
                    leftLabelScale.animateTo(1f, labelBounce)
                }
                scope.launch {
                    rightLabelScale.snapTo(if (targetPage == 1) 1.18f else 0.90f)
                    rightLabelScale.animateTo(1f, labelBounce)
                }
            }
            TouchEffectMode.PULSE -> {
                val breathe = spring<Float>(dampingRatio = 0.56f, stiffness = 290f)
                scope.launch {
                    pillScaleX.snapTo(1.07f)
                    pillScaleX.animateTo(1f, breathe)
                }
                scope.launch {
                    pillScaleY.snapTo(1.07f)
                    pillScaleY.animateTo(1f, breathe)
                }
                scope.launch {
                    leftLabelScale.snapTo(if (targetPage == 0) 1.10f else 0.94f)
                    leftLabelScale.animateTo(1f, breathe)
                }
                scope.launch {
                    rightLabelScale.snapTo(if (targetPage == 1) 1.10f else 0.94f)
                    rightLabelScale.animateTo(1f, breathe)
                }
            }
            TouchEffectMode.SNAP -> {
                val crisp = spring<Float>(dampingRatio = 0.52f, stiffness = 980f)
                scope.launch {
                    pillScaleX.snapTo(0.93f)
                    pillScaleX.animateTo(1f, crisp)
                }
                scope.launch {
                    pillScaleY.snapTo(0.93f)
                    pillScaleY.animateTo(1f, crisp)
                }
                scope.launch {
                    leftLabelScale.snapTo(if (targetPage == 0) 1.12f else 0.94f)
                    leftLabelScale.animateTo(1f, crisp)
                }
                scope.launch {
                    rightLabelScale.snapTo(if (targetPage == 1) 1.12f else 0.94f)
                    rightLabelScale.animateTo(1f, crisp)
                }
            }
            TouchEffectMode.FROST -> {
                val chill = spring<Float>(dampingRatio = 0.72f, stiffness = 360f)
                scope.launch {
                    pillScaleX.snapTo(0.96f)
                    pillScaleX.animateTo(1f, chill)
                }
                scope.launch {
                    pillScaleY.snapTo(0.96f)
                    pillScaleY.animateTo(1f, chill)
                }
                scope.launch {
                    leftLabelScale.snapTo(if (targetPage == 0) 1.07f else 0.96f)
                    leftLabelScale.animateTo(1f, chill)
                }
                scope.launch {
                    rightLabelScale.snapTo(if (targetPage == 1) 1.07f else 0.96f)
                    rightLabelScale.animateTo(1f, chill)
                }
            }
            TouchEffectMode.CRACK -> {
                val impact = spring<Float>(dampingRatio = 0.44f, stiffness = 860f)
                scope.launch {
                    pillScaleX.snapTo(0.90f)
                    pillScaleX.animateTo(1f, impact)
                }
                scope.launch {
                    pillScaleY.snapTo(0.90f)
                    pillScaleY.animateTo(1f, impact)
                }
                scope.launch {
                    pillTilt.snapTo(dir * 1.4f)
                    pillTilt.animateTo(0f, spring(dampingRatio = 0.46f, stiffness = 780f))
                }
                scope.launch {
                    leftLabelScale.snapTo(if (targetPage == 0) 1.14f else 0.92f)
                    leftLabelScale.animateTo(1f, impact)
                }
                scope.launch {
                    rightLabelScale.snapTo(if (targetPage == 1) 1.14f else 0.92f)
                    rightLabelScale.animateTo(1f, impact)
                }
            }
        }
    }

    // Fire the active tab effect whenever the page changes — whether from a tap OR a swipe!
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastPage) {
            lastPage = pagerState.currentPage
            triggerRubberJiggle(pagerState.currentPage)
        }
    }

    val rawProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
    // Smooth rubber stretch peaking halfway across a swipe (sin(0..PI)) — adapted per mode
    val dragWave = sin(rawProgress * PI).toFloat()
    val dragStretchX = when (effectMode) {
        TouchEffectMode.JIGGLE -> 1f + 0.11f * dragWave
        TouchEffectMode.PULSE -> 1f + 0.05f * dragWave
        TouchEffectMode.SNAP -> 1f - 0.04f * dragWave
        TouchEffectMode.FROST -> 1f + 0.02f * dragWave
        TouchEffectMode.CRACK -> 1f - 0.05f * dragWave
        TouchEffectMode.GLOW, TouchEffectMode.STATIC -> 1f
    }
    val dragSquashY = when (effectMode) {
        TouchEffectMode.JIGGLE -> 1f - 0.12f * dragWave
        TouchEffectMode.PULSE -> 1f + 0.05f * dragWave
        TouchEffectMode.SNAP -> 1f - 0.04f * dragWave
        TouchEffectMode.FROST -> 1f + 0.02f * dragWave
        TouchEffectMode.CRACK -> 1f - 0.05f * dragWave
        TouchEffectMode.GLOW, TouchEffectMode.STATIC -> 1f
    }
    val dragTilt = if (effectMode == TouchEffectMode.JIGGLE) {
        pagerState.currentPageOffsetFraction.coerceIn(-0.5f, 0.5f) * 3.8f
    } else {
        0f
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

            // Continuous liquid-glass sliding rubber pill synced to swipe & click
            val twinConfig = LocalTwinColor.current
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (twinConfig.enabled) Color.Transparent else MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .width(tabWidth)
                    .fillMaxHeight()
                    .offset {
                        IntOffset(x = (rawProgress * travelPx).roundToInt(), y = 0)
                    }
                    .graphicsLayer {
                        scaleX = pillScaleX.value * dragStretchX
                        scaleY = pillScaleY.value * dragSquashY
                        rotationZ = pillTilt.value + dragTilt
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (twinConfig.enabled) {
                            Modifier.background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        twinConfig.firstColor.primaryColor,
                                        twinConfig.secondColor.primaryColor
                                    )
                                )
                            )
                        } else {
                            Modifier
                        }
                    )
                    .animatedGlassShimmer(enabled = true, cornerRadius = 14.dp)
            ) {}

            // Interactive tab labels sitting above the gliding pill
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                val allSelected = pagerState.currentPage == 0
                val leftColor by animateColorAsState(
                    targetValue = if (rawProgress < 0.5f) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(160),
                    label = "tab_left_color"
                )
                val rightColor by animateColorAsState(
                    targetValue = if (rawProgress >= 0.5f) {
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
                            triggerRubberJiggle(0)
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
                            triggerRubberJiggle(1)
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
