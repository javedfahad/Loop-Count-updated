package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ActiveTouchEffectTracker
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalTouchEffect
import com.example.ui.theme.TouchEffectMode
import com.example.ui.theme.animatedGlassShimmer
import com.example.ui.theme.bouncyGlassTouch
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatCountDialog(
    initialCount: Int, // 0 = Off, 1..15, or custom
    initialStopAfterFinish: Boolean,
    onDismiss: () -> Unit,
    onStartRepeat: (count: Int, stopAfterFinish: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var selectedCount by remember { mutableStateOf(initialCount) }
    var isCustom by remember { mutableStateOf(initialCount > 15 && initialCount != Int.MAX_VALUE) }
    var customInputText by remember {
        mutableStateOf(
            if (initialCount > 15 && initialCount != Int.MAX_VALUE) initialCount.toString() else "108"
        )
    }
    var stopAfterFinish by remember { mutableStateOf(initialStopAfterFinish) }
    val stopEffectToken = remember { Any() }
    val effectModeForDialog = LocalTouchEffect.current

    // Drives playful 180-degree spin & bounce on the header icon whenever any option changes
    var headerSpinTrigger by remember { mutableIntStateOf(0) }
    val headerRotation = remember { Animatable(0f) }
    val headerScale = remember { Animatable(1f) }
    LaunchedEffect(headerSpinTrigger) {
        if (headerSpinTrigger > 0) {
            launch {
                headerRotation.animateTo(
                    targetValue = headerRotation.value + 180f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                )
            }
            launch {
                headerScale.snapTo(1.22f)
                headerScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)
                )
            }
        }
    }

    // Drives luminous pulse ring & icon bounce on the "Stop after finish" card when toggled
    var stopPulseTrigger by remember { mutableIntStateOf(0) }
    val stopPulseAnim = remember { Animatable(0f) }
    val stopIconScale = remember { Animatable(1f) }
    LaunchedEffect(stopPulseTrigger) {
        if (stopPulseTrigger > 0) {
            launch {
                stopPulseAnim.snapTo(1f)
                stopPulseAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                )
            }
            launch {
                stopIconScale.snapTo(1.32f)
                stopIconScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.40f, stiffness = Spring.StiffnessMedium)
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassStyle.floatingBarBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedGlassBackdrop(
                modifier = Modifier.matchParentSize(),
                intensity = 0.70f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 6.dp)
                    .verticalScroll(rememberScrollState())
            ) {
            // Header with responsive spinning Repeat icon
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = headerScale.value
                            scaleY = headerScale.value
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = "Repeat Counter",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                rotationZ = headerRotation.value
                            }
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Repeat Counter",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Select repetitions for current audio:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Symmetrical Presets Grid: 4 equal rows of 4 (Off, 1×..15×) + 1 equal 2-column row (Custom | Infinite)
            val presetRows = listOf(
                listOf(0, 1, 2, 3),
                listOf(4, 5, 6, 7),
                listOf(8, 9, 10, 11),
                listOf(12, 13, 14, 15)
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetRows.forEach { rowValues ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowValues.forEach { value ->
                            val isSelected = !isCustom && selectedCount == value
                            val label = if (value == 0) "Off" else "${value}×"
                            val tag = if (value == 0) "repeat_chip_off" else "repeat_chip_$value"
                            BentoSelectionChip(
                                label = label,
                                isSelected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isCustom = false
                                    selectedCount = value
                                    headerSpinTrigger++
                                },
                                modifier = Modifier.weight(1f),
                                testTag = tag
                            )
                        }
                    }
                }

                // Equal-width bottom row for Custom & Infinite (∞)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BentoSelectionChip(
                        label = if (isCustom && customInputText.isNotBlank()) "Custom ($customInputText)" else "Custom",
                        isSelected = isCustom,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isCustom = true
                            headerSpinTrigger++
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "repeat_chip_custom"
                    )

                    val isInfiniteSelected = !isCustom && selectedCount == Int.MAX_VALUE
                    BentoSelectionChip(
                        label = "Infinite (∞)",
                        isSelected = isInfiniteSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isCustom = false
                            selectedCount = Int.MAX_VALUE
                            stopAfterFinish = false
                            ActiveTouchEffectTracker.clearGroup(ActiveTouchEffectTracker.GROUP_REPEAT_STOP)
                            headerSpinTrigger++
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "repeat_chip_infinite"
                    )
                }
            }

            // Custom Input Field with smooth expand/collapse
            AnimatedVisibility(
                visible = isCustom,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = customInputText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 5) {
                                customInputText = input
                            }
                        },
                        label = { Text("Enter repeat count (e.g. 108)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_repeat_text_field"),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(14.dp))

            // Stop after finish toggle with elastic touch, glow pulse & shimmer effect
            val isStopAfterDisabled = !isCustom && selectedCount == Int.MAX_VALUE
            val isStopEffectivelyOn = !isStopAfterDisabled && stopAfterFinish
            val primaryColor = MaterialTheme.colorScheme.primary

            val stopCardBg by animateColorAsState(
                targetValue = when {
                    isStopAfterDisabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    isStopEffectivelyOn -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
                },
                animationSpec = tween(durationMillis = 240),
                label = "stop_card_bg"
            )
            val stopBorderColor by animateColorAsState(
                targetValue = when {
                    isStopAfterDisabled -> Color.Transparent
                    isStopEffectivelyOn -> primaryColor.copy(alpha = 0.72f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                },
                animationSpec = tween(durationMillis = 240),
                label = "stop_border_color"
            )
            val stopIconBg by animateColorAsState(
                targetValue = if (isStopEffectivelyOn) primaryColor
                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isStopAfterDisabled) 0.4f else 0.9f),
                animationSpec = tween(durationMillis = 220),
                label = "stop_icon_bg"
            )
            val stopIconTint by animateColorAsState(
                targetValue = when {
                    isStopAfterDisabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    isStopEffectivelyOn -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(durationMillis = 220),
                label = "stop_icon_tint"
            )

            fun toggleStopAfter() {
                if (!isStopAfterDisabled) {
                    val next = !stopAfterFinish
                    stopAfterFinish = next
                    if (effectModeForDialog.isPersistentOverlay) {
                        if (next) {
                            ActiveTouchEffectTracker.activate(
                                stopEffectToken,
                                ActiveTouchEffectTracker.GROUP_REPEAT_STOP
                            )
                        } else {
                            ActiveTouchEffectTracker.clearGroup(ActiveTouchEffectTracker.GROUP_REPEAT_STOP)
                        }
                    }
                    stopPulseTrigger++
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyGlassTouch(
                        scaleDown = if (isStopAfterDisabled) 1f else 0.93f,
                        cornerRadius = 16.dp,
                        enableGlassFlash = true,
                        effectGroup = ActiveTouchEffectTracker.GROUP_REPEAT_STOP,
                        effectToken = stopEffectToken,
                        activateOnDown = !effectModeForDialog.isPersistentOverlay
                    )
                    .animatedGlassShimmer(enabled = isStopEffectivelyOn, cornerRadius = 16.dp)
                    .drawWithContent {
                        drawContent()
                        val pulse = stopPulseAnim.value
                        if (pulse > 0.01f) {
                            val cr = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.28f * pulse),
                                        Color.White.copy(alpha = 0.22f * pulse),
                                        primaryColor.copy(alpha = 0.28f * pulse)
                                    )
                                ),
                                cornerRadius = cr
                            )
                            drawRoundRect(
                                color = primaryColor.copy(alpha = 0.85f * pulse),
                                cornerRadius = cr,
                                style = Stroke(width = (2.5.dp * pulse).toPx())
                            )
                        }
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isStopAfterDisabled) { toggleStopAfter() }
                    .testTag("stop_after_finish_toggle"),
                color = stopCardBg,
                border = BorderStroke(if (isStopEffectivelyOn) 1.5.dp else 1.dp, stopBorderColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = stopIconScale.value
                                scaleY = stopIconScale.value
                            }
                            .clip(CircleShape)
                            .background(stopIconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.StopCircle,
                            contentDescription = "Stop after finish",
                            tint = stopIconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stop after finish",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isStopAfterDisabled)
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            else
                                MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isStopAfterDisabled)
                                "Disabled for Infinite loop • Stop music manually"
                            else if (selectedCount > 0 || (isCustom && customInputText.isNotBlank()))
                                if (isStopEffectivelyOn) "Will stop right after repetitions finish"
                                else "Stop after all repetitions complete"
                            else
                                "Stop playback after this song finishes",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isStopAfterDisabled)
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Switch(
                        checked = isStopEffectivelyOn,
                        onCheckedChange = { newVal ->
                            if (!isStopAfterDisabled) {
                                stopAfterFinish = newVal
                                if (effectModeForDialog.isPersistentOverlay) {
                                    if (newVal) {
                                        ActiveTouchEffectTracker.activate(
                                            stopEffectToken,
                                            ActiveTouchEffectTracker.GROUP_REPEAT_STOP
                                        )
                                    } else {
                                        ActiveTouchEffectTracker.clearGroup(ActiveTouchEffectTracker.GROUP_REPEAT_STOP)
                                    }
                                }
                                stopPulseTrigger++
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        enabled = !isStopAfterDisabled,
                        modifier = Modifier.bouncyGlassTouch(
                            scaleDown = if (isStopAfterDisabled) 1f else 0.88f,
                            cornerRadius = 20.dp,
                            enableGlassFlash = false,
                            activateOnDown = false
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Actions: Cancel & Apply (both with tactile bounce + glass touch effect)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    },
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 16.dp)
                        .testTag("repeat_cancel_button")
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val finalCount = if (isCustom) {
                            customInputText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        } else {
                            selectedCount
                        }
                        val finalStopAfterFinish = if (finalCount == Int.MAX_VALUE) false else stopAfterFinish
                        onStartRepeat(finalCount, finalStopAfterFinish)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.87f, cornerRadius = 16.dp)
                        .animatedGlassShimmer(enabled = true, cornerRadius = 16.dp)
                        .testTag("repeat_start_button")
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }
        }
        }
    }
}

@Composable
private fun BentoSelectionChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(durationMillis = 190),
        label = "chip_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 190),
        label = "chip_text"
    )

    // Touch effect state adapting to all Appearance -> Effects presets
    val effectMode = LocalTouchEffect.current
    var jiggleTrigger by remember { mutableIntStateOf(0) }
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val tiltAnim = remember { Animatable(0f) }

    LaunchedEffect(jiggleTrigger, effectMode) {
        if (effectMode == TouchEffectMode.STATIC) {
            scaleXAnim.snapTo(1f)
            scaleYAnim.snapTo(1f)
            tiltAnim.snapTo(0f)
            return@LaunchedEffect
        }
        if (jiggleTrigger > 0) {
            val tiltDir = if (jiggleTrigger % 2 == 0) 1f else -1f
            when (effectMode) {
                TouchEffectMode.JIGGLE -> {
                    launch {
                        scaleXAnim.snapTo(1.22f)
                        scaleXAnim.animateTo(
                            targetValue = if (isSelected) 1.04f else 1f,
                            animationSpec = spring(dampingRatio = 0.26f, stiffness = 480f)
                        )
                    }
                    launch {
                        scaleYAnim.snapTo(0.76f)
                        scaleYAnim.animateTo(
                            targetValue = if (isSelected) 1.04f else 1f,
                            animationSpec = spring(dampingRatio = 0.26f, stiffness = 480f)
                        )
                    }
                    launch {
                        tiltAnim.snapTo(5.5f * tiltDir)
                        tiltAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.28f, stiffness = 460f)
                        )
                    }
                }
                TouchEffectMode.PULSE -> {
                    val spec = spring<Float>(dampingRatio = 0.56f, stiffness = 290f)
                    launch {
                        scaleXAnim.snapTo(1.11f)
                        scaleXAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    launch {
                        scaleYAnim.snapTo(1.11f)
                        scaleYAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    tiltAnim.snapTo(0f)
                }
                TouchEffectMode.GLOW -> {
                    // Pure luminous glass flash with zero wobble (handled by bouncyGlassTouch)
                    scaleXAnim.snapTo(1f)
                    scaleYAnim.snapTo(1f)
                    tiltAnim.snapTo(0f)
                }
                TouchEffectMode.SNAP -> {
                    val spec = spring<Float>(dampingRatio = 0.52f, stiffness = 980f)
                    launch {
                        scaleXAnim.snapTo(0.90f)
                        scaleXAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    launch {
                        scaleYAnim.snapTo(0.90f)
                        scaleYAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    tiltAnim.snapTo(0f)
                }
                TouchEffectMode.ICE -> {
                    val spec = spring<Float>(dampingRatio = 0.68f, stiffness = 430f)
                    launch {
                        scaleXAnim.snapTo(0.93f)
                        scaleXAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    launch {
                        scaleYAnim.snapTo(0.93f)
                        scaleYAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    tiltAnim.snapTo(0f)
                }
                TouchEffectMode.FROST -> {
                    val spec = spring<Float>(dampingRatio = 0.84f, stiffness = 270f)
                    launch {
                        scaleXAnim.snapTo(0.96f)
                        scaleXAnim.animateTo(if (isSelected) 1.025f else 1f, spec)
                    }
                    launch {
                        scaleYAnim.snapTo(0.96f)
                        scaleYAnim.animateTo(if (isSelected) 1.025f else 1f, spec)
                    }
                    tiltAnim.snapTo(0f)
                }
                TouchEffectMode.CRACK -> {
                    val spec = spring<Float>(dampingRatio = 0.44f, stiffness = 860f)
                    launch {
                        scaleXAnim.snapTo(0.84f)
                        scaleXAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    launch {
                        scaleYAnim.snapTo(0.84f)
                        scaleYAnim.animateTo(if (isSelected) 1.03f else 1f, spec)
                    }
                    launch {
                        tiltAnim.snapTo(2.4f * tiltDir)
                        tiltAnim.animateTo(0f, spring(dampingRatio = 0.46f, stiffness = 780f))
                    }
                }
                TouchEffectMode.STATIC -> Unit
            }
        }
    }

    // Smoothly settle resting scale when selection changes from another chip
    LaunchedEffect(isSelected, effectMode) {
        if (effectMode == TouchEffectMode.STATIC || effectMode == TouchEffectMode.GLOW) {
            scaleXAnim.snapTo(1f)
            scaleYAnim.snapTo(1f)
        } else if (jiggleTrigger == 0 || !isSelected) {
            val target = if (isSelected) 1.03f else 1f
            launch { scaleXAnim.animateTo(target, spring(dampingRatio = 0.45f, stiffness = 380f)) }
            launch { scaleYAnim.animateTo(target, spring(dampingRatio = 0.45f, stiffness = 380f)) }
        }
    }

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scaleXAnim.value
                scaleY = scaleYAnim.value
                rotationZ = tiltAnim.value
            }
            .bouncyGlassTouch(
                scaleDown = 1f,
                cornerRadius = 12.dp,
                enableGlassFlash = true,
                effectGroup = ActiveTouchEffectTracker.GROUP_REPEAT_NUMBER
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                if (effectMode.isAnimated) jiggleTrigger++
                onClick()
            }
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isSelected) 1.4.dp else 1.dp,
            color = if (isSelected) Color.White.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
