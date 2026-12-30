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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
    val effectiveDelay = when (TouchEffectState.currentMode) {
        TouchEffectMode.STATIC -> 0L
        TouchEffectMode.SNAP -> minOf(delayMs, 95L)
        TouchEffectMode.GLOW -> minOf(delayMs, 110L)
        TouchEffectMode.PULSE -> minOf(delayMs, 155L)
        TouchEffectMode.ICE -> minOf(delayMs, 210L)
        TouchEffectMode.FROST -> minOf(delayMs, 220L)
        TouchEffectMode.CRACK -> minOf(delayMs, 230L)
        TouchEffectMode.JIGGLE -> delayMs
    }
    if (effectiveDelay <= 0L) {
        action()
        return
    }
    launch {
        delay(effectiveDelay)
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
    enableGlassFlash: Boolean = true,
    effectGroup: String = ActiveTouchEffectTracker.GROUP_DEFAULT,
    effectToken: Any? = null,
    activateOnDown: Boolean = true
): Modifier = composed {
    val effectMode = LocalTouchEffect.current
    if (effectMode == TouchEffectMode.STATIC) return@composed this
    val scope = rememberCoroutineScope()
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val tiltAnim = remember { Animatable(0f) }
    val glowAnim = remember { Animatable(0f) }
    val sweepAnim = remember { Animatable(0f) }
    val ringProgress = remember { Animatable(0f) }
    val frostShimmer = remember { Animatable(0f) }
    var tapParity by remember { mutableIntStateOf(0) }
    var lastTapOffset by remember { mutableStateOf(Offset.Unspecified) }
    val internalToken = remember { Any() }
    val instanceToken = effectToken ?: internalToken
    val isPersistentMode = effectMode.isPersistentOverlay
    val isPersistentActive = isPersistentMode && ActiveTouchEffectTracker.isActive(instanceToken)
    val activationTime = if (isPersistentActive) ActiveTouchEffectTracker.activationTimeMs(instanceToken) else 0L
    val frostCache = remember(effectMode) { if (effectMode == TouchEffectMode.FROST) FrostOverlayCache() else null }
    val iceCache = remember(effectMode) { if (effectMode == TouchEffectMode.ICE) IceOverlayCache() else null }
    val crackCache = remember(effectMode) { if (effectMode == TouchEffectMode.CRACK) CrackOverlayCache() else null }
    var scaleJob by remember { mutableStateOf<Job?>(null) }
    var overlayJob by remember { mutableStateOf<Job?>(null) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val isTwin = LocalTwinColor.current.enabled

    DisposableEffect(instanceToken) {
        onDispose {
            scaleJob?.cancel()
            overlayJob?.cancel()
            ActiveTouchEffectTracker.clearIfMatch(instanceToken)
        }
    }

    LaunchedEffect(isPersistentActive, activationTime, effectMode) {
        if (!isPersistentMode) {
            // Clean up any leftover persistent overlay when switching modes
            ActiveTouchEffectTracker.clearIfMatch(instanceToken)
            scaleJob?.cancel()
            overlayJob?.cancel()
            glowAnim.snapTo(0f)
            ringProgress.snapTo(0f)
            frostShimmer.snapTo(0f)
            return@LaunchedEffect
        }
        if (isPersistentActive) {
            // Auto-return Ice, Frost, and Crack smoothly back to normal after 15 seconds
            launch {
                val elapsed = (android.os.SystemClock.uptimeMillis() - activationTime).coerceAtLeast(0L)
                val remaining = (ActiveTouchEffectTracker.AUTO_CLEAR_MS - elapsed).coerceAtLeast(0L)
                if (remaining > 0L) delay(remaining)
                ActiveTouchEffectTracker.clearIfMatch(instanceToken)
            }
            // Ensure programmatic activations (e.g., flipping the Switch inside Stop card) also animate in
            if (glowAnim.value < 0.35f) {
                val startP = when (effectMode) {
                    TouchEffectMode.CRACK -> 0.25f
                    TouchEffectMode.ICE -> 0.16f
                    TouchEffectMode.FROST -> 0.04f
                    else -> 0.15f
                }
                val growMs = when (effectMode) {
                    TouchEffectMode.CRACK -> 170
                    TouchEffectMode.ICE -> 260
                    TouchEffectMode.FROST -> 720
                    else -> 340
                }
                ringProgress.snapTo(startP)
                glowAnim.snapTo(0.35f)
                launch {
                    ringProgress.animateTo(1f, tween(durationMillis = growMs, easing = FastOutSlowInEasing))
                }
                launch {
                    glowAnim.animateTo(1f, tween(durationMillis = 72, easing = FastOutSlowInEasing))
                }
            }
            if (effectMode == TouchEffectMode.FROST) {
                frostShimmer.snapTo(0f)
                frostShimmer.animateTo(
                    targetValue = (2.0 * Math.PI).toFloat(),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 3200, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    )
                )
            }
        } else if (glowAnim.value > 0.01f) {
            glowAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
            ringProgress.snapTo(0f)
            frostShimmer.snapTo(0f)
        }
    }

    // When scaleDown == 1f, callers run their own custom spring and only want the glass/glow flash.
    val doScale = scaleDown < 0.995f && effectMode != TouchEffectMode.GLOW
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
                val resolvedCenter = if (lastTapOffset != Offset.Unspecified) {
                    Offset(
                        x = lastTapOffset.x.coerceIn(0f, size.width),
                        y = lastTapOffset.y.coerceIn(0f, size.height)
                    )
                } else {
                    Offset(size.width / 2f, size.height / 2f)
                }

                when (effectMode) {
                    TouchEffectMode.ICE -> {
                        if (iceCache != null) {
                            drawIceOverlay(
                                center = resolvedCenter,
                                progress = ringProgress.value,
                                alpha = glow,
                                tapVariant = tapParity,
                                cornerRadiusPx = cornerRadius.toPx(),
                                cache = iceCache
                            )
                        }
                    }
                    TouchEffectMode.FROST -> {
                        if (frostCache != null) {
                            drawFrostOverlay(
                                center = resolvedCenter,
                                progress = ringProgress.value,
                                alpha = glow,
                                tapVariant = tapParity,
                                cornerRadiusPx = cornerRadius.toPx(),
                                cache = frostCache,
                                shimmerPhase = frostShimmer.value
                            )
                        }
                    }
                    TouchEffectMode.CRACK -> {
                        if (crackCache != null) {
                            drawCrackOverlay(
                                center = resolvedCenter,
                                progress = ringProgress.value,
                                alpha = glow,
                                tapVariant = tapParity,
                                cornerRadiusPx = cornerRadius.toPx(),
                                cache = crackCache
                            )
                        }
                    }
                    else -> {
                        val sweepX = size.width * sweepAnim.value
                        val glowBoost = if (effectMode == TouchEffectMode.GLOW) 1.55f else 1f
                        val effectiveGlow = (glow * glowBoost).coerceAtMost(1.3f)

                        if (effectMode == TouchEffectMode.PULSE) {
                            // Expanding concentric radial pulse halo ring
                            val p = ringProgress.value
                            val maxR = size.maxDimension * 0.65f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.26f * glow * (1f - p * 0.6f)),
                                        (if (isTwin) secondaryColor else Color.White).copy(alpha = 0.20f * glow * (1f - p)),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = (maxR * p).coerceAtLeast(1f)
                                ),
                                radius = (maxR * p).coerceAtLeast(1f),
                                center = Offset(size.width / 2f, size.height / 2f)
                            )
                        }

                        // Liquid glass volumetric refraction sweep
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = (0.34f * effectiveGlow).coerceAtMost(0.68f)),
                                    primaryColor.copy(alpha = (0.26f * effectiveGlow).coerceAtMost(0.55f)),
                                    (if (isTwin) secondaryColor else Color.White).copy(
                                        alpha = ((if (isTwin) 0.26f else 0.16f) * effectiveGlow).coerceAtMost(0.55f)
                                    ),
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
                                    Color.White.copy(alpha = (0.36f * effectiveGlow).coerceAtMost(0.58f)),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.50f
                            ),
                            size = Size(size.width, size.height * 0.50f),
                            cornerRadius = cr
                        )

                        // Luminous rim flash (double-bright in Glow mode)
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    if (isTwin) primaryColor.copy(alpha = (0.78f * effectiveGlow).coerceAtMost(1f))
                                    else Color.White.copy(alpha = (0.72f * effectiveGlow).coerceAtMost(1f)),
                                    primaryColor.copy(alpha = (0.48f * effectiveGlow).coerceAtMost(0.9f)),
                                    if (isTwin) secondaryColor.copy(alpha = (0.78f * effectiveGlow).coerceAtMost(1f))
                                    else Color.White.copy(alpha = (0.50f * effectiveGlow).coerceAtMost(0.9f))
                                )
                            ),
                            cornerRadius = cr,
                            style = Stroke(width = (if (effectMode == TouchEffectMode.GLOW) 2.6.dp else 1.8.dp).toPx())
                        )
                    }
                }
            }
        }
        .pointerInput(scaleDown, effectMode, enableGlassFlash, effectGroup, instanceToken, activateOnDown) {
            awaitEachGesture {
                // Observe on Initial pass so ModalBottomSheet / clickable never swallow press or release
                var downEvent = awaitPointerEvent(PointerEventPass.Initial)
                while (downEvent.changes.none { it.pressed }) {
                    downEvent = awaitPointerEvent(PointerEventPass.Initial)
                }

                lastTapOffset = downEvent.changes.firstOrNull { it.pressed }?.position
                    ?: Offset(size.width / 2f, size.height / 2f)

                if (effectMode.isPersistentOverlay && enableGlassFlash && activateOnDown) {
                    ActiveTouchEffectTracker.activate(instanceToken, effectGroup)
                }

                val aspect = if (size.height > 0) size.width.toFloat() / size.height.toFloat() else 1f
                val isWideRow = aspect > 2.2f

                val dir = if (tapParity++ % 2 == 0) 1f else -1f

                val pressScaleX: Float
                val pressScaleY: Float
                val releaseStretchX: Float
                val releaseStretchY: Float
                val maxTilt: Float
                when (effectMode) {
                    TouchEffectMode.JIGGLE -> {
                        pressScaleX = if (isWideRow) (1f + squeezeDelta * 0.42f).coerceAtMost(1.06f)
                        else 1f + squeezeDelta * 0.72f
                        pressScaleY = if (isWideRow) (1f - squeezeDelta * 1.25f).coerceAtLeast(0.81f)
                        else 1f - squeezeDelta * 0.95f
                        releaseStretchX = if (isWideRow) (1f - squeezeDelta * 0.38f).coerceAtLeast(0.945f)
                        else 1f - squeezeDelta * 0.65f
                        releaseStretchY = if (isWideRow) (1f + squeezeDelta * 1.15f).coerceAtMost(1.16f)
                        else 1f + squeezeDelta * 0.85f
                        maxTilt = if (isWideRow) 2.4f else (4.8f / aspect.coerceAtLeast(1f)).coerceIn(2.0f, 4.8f)
                    }
                    TouchEffectMode.PULSE -> {
                        val dip = if (isWideRow) 0.955f else 0.90f
                        val pop = if (isWideRow) 1.032f else 1.075f
                        pressScaleX = dip
                        pressScaleY = dip
                        releaseStretchX = pop
                        releaseStretchY = pop
                        maxTilt = 0f
                    }
                    TouchEffectMode.SNAP -> {
                        val dip = if (isWideRow) 0.945f else 0.88f
                        val pop = if (isWideRow) 1.028f else 1.055f
                        pressScaleX = dip
                        pressScaleY = dip
                        releaseStretchX = pop
                        releaseStretchY = pop
                        maxTilt = 0f
                    }
                    TouchEffectMode.ICE -> {
                        val dip = if (isWideRow) 0.96f else 0.92f
                        val pop = if (isWideRow) 1.015f else 1.03f
                        pressScaleX = dip
                        pressScaleY = dip
                        releaseStretchX = pop
                        releaseStretchY = pop
                        maxTilt = 0f
                    }
                    TouchEffectMode.FROST -> {
                        val dip = if (isWideRow) 0.968f else 0.935f
                        val pop = if (isWideRow) 1.012f else 1.024f
                        pressScaleX = dip
                        pressScaleY = dip
                        releaseStretchX = pop
                        releaseStretchY = pop
                        maxTilt = 0f
                    }
                    TouchEffectMode.CRACK -> {
                        // Deep hard-press dent feel before crisp tempered-glass snap back
                        val dip = if (isWideRow) 0.905f else 0.83f
                        val pop = if (isWideRow) 1.022f else 1.045f
                        pressScaleX = dip
                        pressScaleY = dip
                        releaseStretchX = pop
                        releaseStretchY = pop
                        maxTilt = if (isWideRow) 0.9f else 1.8f
                    }
                    TouchEffectMode.GLOW, TouchEffectMode.STATIC -> {
                        pressScaleX = 1f
                        pressScaleY = 1f
                        releaseStretchX = 1f
                        releaseStretchY = 1f
                        maxTilt = 0f
                    }
                }

                if (enableGlassFlash && activateOnDown) {
                    overlayJob?.cancel()
                    overlayJob = scope.launch {
                        sweepAnim.snapTo(0f)
                        if (effectMode == TouchEffectMode.PULSE ||
                            effectMode == TouchEffectMode.ICE ||
                            effectMode == TouchEffectMode.FROST ||
                            effectMode == TouchEffectMode.CRACK
                        ) {
                            val startP = when (effectMode) {
                                TouchEffectMode.CRACK -> 0.25f
                                TouchEffectMode.ICE -> 0.16f
                                TouchEffectMode.FROST -> 0.04f
                                else -> 0.15f
                            }
                            val growMs = when (effectMode) {
                                TouchEffectMode.CRACK -> 170
                                TouchEffectMode.ICE -> 260
                                TouchEffectMode.FROST -> 720
                                else -> 340
                            }
                            ringProgress.snapTo(startP)
                            launch {
                                ringProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = growMs, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                        launch {
                            if (effectMode.isPersistentOverlay && glowAnim.value < 0.35f) {
                                glowAnim.snapTo(0.35f)
                            }
                            glowAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = when (effectMode) {
                                        TouchEffectMode.SNAP, TouchEffectMode.CRACK -> 42
                                        TouchEffectMode.ICE, TouchEffectMode.FROST -> 72
                                        else -> 68
                                    },
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                        launch {
                            sweepAnim.animateTo(
                                targetValue = 1.35f,
                                animationSpec = tween(
                                    durationMillis = when (effectMode) {
                                        TouchEffectMode.GLOW -> 420
                                        TouchEffectMode.SNAP -> 195
                                        else -> 320
                                    },
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    }
                }

                scaleJob?.cancel()
                if (doScale) {
                    scaleJob = scope.launch {
                        val pressMs = when (effectMode) {
                            TouchEffectMode.SNAP, TouchEffectMode.CRACK -> 34
                            else -> 60
                        }
                        launch {
                            scaleXAnim.animateTo(
                                targetValue = pressScaleX,
                                animationSpec = tween(durationMillis = pressMs, easing = FastOutSlowInEasing)
                            )
                        }
                        launch {
                            scaleYAnim.animateTo(
                                targetValue = pressScaleY,
                                animationSpec = tween(durationMillis = pressMs, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }

                // Wait until all pointers lift (never cancelled by clickable consuming UP)
                var event = awaitPointerEvent(PointerEventPass.Initial)
                while (event.changes.any { it.pressed }) {
                    event = awaitPointerEvent(PointerEventPass.Initial)
                }

                scaleJob?.cancel()
                scaleJob = scope.launch {
                    if (doScale) {
                        val reboundSpec = when (effectMode) {
                            TouchEffectMode.PULSE -> spring<Float>(dampingRatio = 0.56f, stiffness = 290f)
                            TouchEffectMode.SNAP -> spring<Float>(dampingRatio = 0.50f, stiffness = 980f)
                            TouchEffectMode.ICE -> spring<Float>(dampingRatio = 0.72f, stiffness = 360f)
                            TouchEffectMode.FROST -> spring<Float>(dampingRatio = 0.76f, stiffness = 340f)
                            TouchEffectMode.CRACK -> spring<Float>(dampingRatio = 0.42f, stiffness = 860f)
                            else -> spring<Float>(dampingRatio = 0.24f, stiffness = 500f)
                        }
                        launch {
                            scaleXAnim.snapTo(releaseStretchX)
                            scaleXAnim.animateTo(targetValue = 1f, animationSpec = reboundSpec)
                        }
                        launch {
                            scaleYAnim.snapTo(releaseStretchY)
                            scaleYAnim.animateTo(targetValue = 1f, animationSpec = reboundSpec)
                        }
                        if (maxTilt > 0f) {
                            launch {
                                tiltAnim.snapTo(maxTilt * dir)
                                tiltAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = if (effectMode == TouchEffectMode.CRACK) 0.45f else 0.26f,
                                        stiffness = if (effectMode == TouchEffectMode.CRACK) 780f else 480f
                                    )
                                )
                            }
                        }
                    }
                    if (!effectMode.isPersistentOverlay && enableGlassFlash && activateOnDown) {
                        launch {
                            glowAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = when (effectMode) {
                                        TouchEffectMode.GLOW -> 480
                                        TouchEffectMode.SNAP -> 220
                                        else -> 380
                                    },
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    }
                }
            }
        }
}

/**
 * Triggers a staggered, mode-specific motion & subtle visual sheen on song and folder cards
 * whenever [trigger] increments (> 0) — including taps AND swipes between All Audios ↔ Folders.
 */
fun Modifier.rubberCardJiggle(
    trigger: Int,
    staggerIndex: Int = 0,
    direction: Float = 1f,
    cornerRadius: Dp = 22.dp
): Modifier = composed {
    val effectMode = LocalTouchEffect.current
    if (effectMode == TouchEffectMode.STATIC) return@composed this
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val tiltAnim = remember { Animatable(0f) }
    val shiftXAnim = remember { Animatable(0f) }
    val shiftYAnim = remember { Animatable(0f) }
    val alphaAnim = remember { Animatable(1f) }
    val sheenAnim = remember { Animatable(0f) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val safeDir = if (direction >= 0f) 1f else -1f
    val parityTilt = if (staggerIndex % 2 == 0) safeDir else -safeDir

    LaunchedEffect(trigger, effectMode) {
        if (trigger <= 0) return@LaunchedEffect
        val staggerDelay = (staggerIndex.coerceAtMost(7)) * when (effectMode) {
            TouchEffectMode.SNAP -> 16L
            TouchEffectMode.GLOW -> 22L
            TouchEffectMode.CRACK -> 18L
            TouchEffectMode.FROST -> 26L
            TouchEffectMode.ICE -> 24L
            else -> 28L
        }
        if (staggerDelay > 0L) delay(staggerDelay)

        when (effectMode) {
            TouchEffectMode.JIGGLE -> {
                val rubberSpring = spring<Float>(dampingRatio = 0.25f, stiffness = 460f)
                launch {
                    scaleXAnim.snapTo(1.055f)
                    scaleXAnim.animateTo(1f, rubberSpring)
                }
                launch {
                    scaleYAnim.snapTo(0.84f)
                    scaleYAnim.animateTo(1f, rubberSpring)
                }
                launch {
                    tiltAnim.snapTo(2.4f * parityTilt)
                    tiltAnim.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 420f))
                }
                launch {
                    shiftXAnim.snapTo(16f * safeDir)
                    shiftXAnim.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 430f))
                }
                launch {
                    sheenAnim.snapTo(0.55f)
                    sheenAnim.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.PULSE -> {
                val breathe = spring<Float>(dampingRatio = 0.58f, stiffness = 300f)
                launch {
                    scaleXAnim.snapTo(0.93f)
                    scaleXAnim.animateTo(1f, breathe)
                }
                launch {
                    scaleYAnim.snapTo(0.93f)
                    scaleYAnim.animateTo(1f, breathe)
                }
                launch {
                    alphaAnim.snapTo(0.76f)
                    alphaAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                }
                launch {
                    sheenAnim.snapTo(0.90f)
                    sheenAnim.animateTo(0f, tween(400, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.GLOW -> {
                launch {
                    alphaAnim.snapTo(0.72f)
                    alphaAnim.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
                }
                launch {
                    sheenAnim.snapTo(1f)
                    sheenAnim.animateTo(0f, tween(460, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.SNAP -> {
                val crisp = spring<Float>(dampingRatio = 0.52f, stiffness = 960f)
                launch {
                    scaleXAnim.snapTo(0.95f)
                    scaleXAnim.animateTo(1f, crisp)
                }
                launch {
                    scaleYAnim.snapTo(0.95f)
                    scaleYAnim.animateTo(1f, crisp)
                }
                launch {
                    shiftYAnim.snapTo(18f)
                    shiftYAnim.animateTo(0f, crisp)
                }
                launch {
                    sheenAnim.snapTo(0.82f)
                    sheenAnim.animateTo(0f, tween(210, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.ICE -> {
                // Solid crisp glacier slide & cool faceted flash
                val rigid = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)
                launch {
                    scaleXAnim.snapTo(0.965f)
                    scaleXAnim.animateTo(1f, rigid)
                }
                launch {
                    scaleYAnim.snapTo(0.965f)
                    scaleYAnim.animateTo(1f, rigid)
                }
                launch {
                    shiftXAnim.snapTo(12f * safeDir)
                    shiftXAnim.animateTo(0f, rigid)
                }
                launch {
                    alphaAnim.snapTo(0.74f)
                    alphaAnim.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
                }
                launch {
                    sheenAnim.snapTo(0.95f)
                    sheenAnim.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.FROST -> {
                // Soft drifting arrival with icy-blue rim & pale snowy condensation glint
                val calmDrift = spring<Float>(dampingRatio = 0.84f, stiffness = 260f)
                launch {
                    scaleXAnim.snapTo(0.98f)
                    scaleXAnim.animateTo(1f, calmDrift)
                }
                launch {
                    scaleYAnim.snapTo(0.98f)
                    scaleYAnim.animateTo(1f, calmDrift)
                }
                launch {
                    shiftYAnim.snapTo(10f)
                    shiftYAnim.animateTo(0f, calmDrift)
                }
                launch {
                    alphaAnim.snapTo(0.68f)
                    alphaAnim.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                }
                launch {
                    sheenAnim.snapTo(1f)
                    sheenAnim.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.CRACK -> {
                // Crisp impact recoil with quick silver tempered-glass edge glint
                val impact = spring<Float>(dampingRatio = 0.44f, stiffness = 860f)
                launch {
                    scaleXAnim.snapTo(0.93f)
                    scaleXAnim.animateTo(1f, impact)
                }
                launch {
                    scaleYAnim.snapTo(0.93f)
                    scaleYAnim.animateTo(1f, impact)
                }
                launch {
                    tiltAnim.snapTo(1.2f * parityTilt)
                    tiltAnim.animateTo(0f, spring(dampingRatio = 0.48f, stiffness = 800f))
                }
                launch {
                    shiftYAnim.snapTo(12f)
                    shiftYAnim.animateTo(0f, impact)
                }
                launch {
                    sheenAnim.snapTo(0.92f)
                    sheenAnim.animateTo(0f, tween(290, easing = FastOutSlowInEasing))
                }
            }
            TouchEffectMode.STATIC -> Unit
        }
    }

    this
        .graphicsLayer {
            scaleX = scaleXAnim.value
            scaleY = scaleYAnim.value
            rotationZ = tiltAnim.value
            translationX = shiftXAnim.value
            translationY = shiftYAnim.value
            alpha = alphaAnim.value
        }
        .drawWithContent {
            drawContent()
            val s = sheenAnim.value
            if (s <= 0.01f) return@drawWithContent
            val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            when (effectMode) {
                TouchEffectMode.FROST -> {
                    drawRoundRect(
                        color = Color(0xFF69CEFF).copy(alpha = 0.42f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.50f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                }
                TouchEffectMode.ICE -> {
                    drawRoundRect(
                        color = Color(0xFFCFF2FF).copy(alpha = 0.18f * s),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = Color(0xFF8CD9F5).copy(alpha = 0.58f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 1.9.dp.toPx())
                    )
                }
                TouchEffectMode.CRACK -> {
                    drawRoundRect(
                        color = Color(0xFF05080F).copy(alpha = 0.25f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.65f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 1.0.dp.toPx())
                    )
                }
                TouchEffectMode.GLOW -> {
                    val sweepX = size.width * (1.25f - s * 1.5f)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.26f * s),
                                primaryColor.copy(alpha = 0.24f * s),
                                Color.Transparent
                            ),
                            startX = sweepX - size.width * 0.4f,
                            endX = sweepX + size.width * 0.4f
                        ),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.45f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                TouchEffectMode.PULSE -> {
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.42f * s),
                        cornerRadius = cr,
                        style = Stroke(width = (1.2f + 1.8f * s).dp.toPx())
                    )
                }
                TouchEffectMode.SNAP -> {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.48f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                TouchEffectMode.JIGGLE -> {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f * s),
                        cornerRadius = cr,
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }
                TouchEffectMode.STATIC -> Unit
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
    if (!LocalTwinColor.current.enabled && LocalAccentColor.current == ThemeAccent.NONE) return
    val isStatic = LocalTouchEffect.current == TouchEffectMode.STATIC

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val alphaScale = (if (isDark) 0.14f else 0.10f) * intensity

    // Pre-build radial gradients once centered at Offset.Zero and move them via draw-time translate
    // so every animation frame triggers zero Brush allocations.
    val orbBrushes = remember(primary, secondary, tertiary, alphaScale) {
        Triple(
            Brush.radialGradient(
                colors = listOf(primary.copy(alpha = alphaScale * 1.15f), Color.Transparent),
                center = Offset.Zero,
                radius = 500f
            ),
            Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = alphaScale * 0.95f), Color.Transparent),
                center = Offset.Zero,
                radius = 460f
            ),
            Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = alphaScale * 0.85f), Color.Transparent),
                center = Offset.Zero,
                radius = 430f
            )
        )
    }

    val orb1Offset: Float
    val orb2Offset: Float
    val orb3Offset: Float
    if (isStatic) {
        orb1Offset = 0.25f
        orb2Offset = 0.35f
        orb3Offset = 0.30f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "glass_backdrop_orbs")
        orb1Offset = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb1"
        ).value
        orb2Offset = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb2"
        ).value
        orb3Offset = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb3"
        ).value
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val baseRadius1 = w * 0.62f
        val baseRadius2 = w * 0.56f
        val baseRadius3 = w * 0.52f

        withTransform({
            translate(
                left = w * (0.18f + 0.26f * orb1Offset),
                top = h * (0.14f + 0.18f * orb2Offset)
            )
            scale(scaleX = baseRadius1 / 500f, scaleY = baseRadius1 / 500f, pivot = Offset.Zero)
        }) {
            drawCircle(brush = orbBrushes.first, radius = 500f, center = Offset.Zero)
        }

        withTransform({
            translate(
                left = w * (0.85f - 0.30f * orb2Offset),
                top = h * (0.48f + 0.18f * orb3Offset)
            )
            scale(scaleX = baseRadius2 / 460f, scaleY = baseRadius2 / 460f, pivot = Offset.Zero)
        }) {
            drawCircle(brush = orbBrushes.second, radius = 460f, center = Offset.Zero)
        }

        withTransform({
            translate(
                left = w * (0.30f + 0.35f * orb3Offset),
                top = h * (0.84f - 0.15f * orb1Offset)
            )
            scale(scaleX = baseRadius3 / 430f, scaleY = baseRadius3 / 430f, pivot = Offset.Zero)
        }) {
            drawCircle(brush = orbBrushes.third, radius = 430f, center = Offset.Zero)
        }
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
    if (!enabled || LocalTouchEffect.current == TouchEffectMode.STATIC) return@composed this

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
        val bandAlpha = if (isDark) 0.11f else 0.20f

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
