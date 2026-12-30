package com.example.ui.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.playback.FolderLoopMode
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.animatedGlassShimmer
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle

private const val MAX_LOOP_COUNT = 9999

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalFolderLoopDialog(
    folderName: String,
    trackCount: Int,
    initialShuffle: Boolean,
    isLoopCurrentlyActive: Boolean,
    activeMode: FolderLoopMode,
    activeTargetCount: Int,
    onDismiss: () -> Unit,
    onStopLoop: () -> Unit,
    onStartLoop: (mode: FolderLoopMode, loopCount: Int, shuffle: Boolean) -> Unit
) {
    var selectedMode by remember {
        mutableStateOf(
            if (isLoopCurrentlyActive && activeMode != FolderLoopMode.NONE) activeMode
            else FolderLoopMode.ONE_BY_ONE
        )
    }
    val initialCount = if (isLoopCurrentlyActive && activeTargetCount > 0) activeTargetCount else 3
    var countText by remember { mutableStateOf(initialCount.toString()) }
    var loopAllShuffle by remember { mutableStateOf(initialShuffle) }
    val jiggleScope = rememberCoroutineScope()

    val parsedCount = countText.toIntOrNull()?.coerceIn(1, MAX_LOOP_COUNT)
    val effectiveCount = parsedCount ?: 1
    val isCountValid = parsedCount != null && parsedCount >= 1
    val isOneByOne = selectedMode == FolderLoopMode.ONE_BY_ONE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassStyle.floatingBarBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            Color.Transparent,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                        )
                    )
                )
        ) {
            AnimatedGlassBackdrop(
                modifier = Modifier.matchParentSize(),
                intensity = 0.8f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
            // Title
            Text(
                text = "Universal Folder Loop",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$folderName • $trackCount ${if (trackCount == 1) "song" else "songs"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Step 1: Compact Mode Buttons (One by One | Loop All)
            Text(
                text = "Choose Loop Mode",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactLoopModeButton(
                    title = "One by One",
                    subtitle = "No shuffle",
                    icon = Icons.Default.RepeatOne,
                    selected = isOneByOne,
                    onClick = { selectedMode = FolderLoopMode.ONE_BY_ONE },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_loop_mode_one_by_one")
                )

                CompactLoopModeButton(
                    title = "Loop All",
                    subtitle = "Shuffle OK",
                    icon = Icons.Default.Repeat,
                    selected = !isOneByOne,
                    onClick = { selectedMode = FolderLoopMode.LOOP_ALL },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_loop_mode_loop_all")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Step 2: How Many Times? (Tap number to type directly, or use - / +)
            Text(
                text = if (isOneByOne) "Play each song how many times?" else "Repeat whole folder how many times?",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GlassStyle.cardBackground(),
                border = GlassStyle.luminousBorder(width = 1.1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            val next = (effectiveCount - 1).coerceAtLeast(1)
                            countText = next.toString()
                        },
                        enabled = effectiveCount > 1,
                        modifier = Modifier
                            .size(48.dp)
                            .bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = 24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .testTag("folder_loop_count_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease count",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    // Directly editable number box — tap to type any number like 100
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .widthIn(min = 96.dp, max = 140.dp)
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                BasicTextField(
                                    value = countText,
                                    onValueChange = { raw ->
                                        val digitsOnly = raw.filter { it.isDigit() }.take(4)
                                        val cleaned = digitsOnly.trimStart('0').ifEmpty {
                                            if (digitsOnly.isNotEmpty()) "0" else ""
                                        }
                                        countText = cleaned
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    textStyle = TextStyle(
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("folder_loop_count_input"),
                                    decorationBox = { innerTextField ->
                                        Box(contentAlignment = Alignment.Center) {
                                            if (countText.isEmpty()) {
                                                Text(
                                                    text = "1",
                                                    fontSize = 24.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = if (isOneByOne) {
                                "Tap number to type • times per song"
                            } else {
                                "Tap number to type • full folder rounds"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            val next = (effectiveCount + 1).coerceAtMost(MAX_LOOP_COUNT)
                            countText = next.toString()
                        },
                        enabled = effectiveCount < MAX_LOOP_COUNT,
                        modifier = Modifier
                            .size(48.dp)
                            .bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = 24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .testTag("folder_loop_count_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase count",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Step 3: Shuffle Row (Enabled for Loop All, Locked Off for One by One)
            Surface(
                onClick = { if (!isOneByOne) loopAllShuffle = !loopAllShuffle },
                enabled = !isOneByOne,
                shape = RoundedCornerShape(16.dp),
                color = if (isOneByOne) {
                    GlassStyle.cardBackground().copy(alpha = 0.45f)
                } else {
                    GlassStyle.cardBackground(isHighlighted = loopAllShuffle)
                },
                border = GlassStyle.luminousBorder(
                    width = if (!isOneByOne && loopAllShuffle) 1.3.dp else 1.dp,
                    isHighlighted = !isOneByOne && loopAllShuffle
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyGlassTouch(
                        scaleDown = if (isOneByOne) 1f else 0.89f,
                        cornerRadius = 16.dp,
                        enableGlassFlash = !isOneByOne
                    )
                    .testTag("folder_loop_shuffle_row")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = when {
                            isOneByOne -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            loopAllShuffle -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shuffle Songs",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOneByOne) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isOneByOne) {
                                "Not available in One-by-One mode"
                            } else if (loopAllShuffle) {
                                "Plays all songs in random order each round"
                            } else {
                                "Tap to shuffle songs during Loop All"
                            },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = if (isOneByOne) false else loopAllShuffle,
                        onCheckedChange = { if (!isOneByOne) loopAllShuffle = it },
                        enabled = !isOneByOne,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .bouncyGlassTouch(
                                scaleDown = if (isOneByOne) 1f else 0.80f,
                                cornerRadius = 18.dp,
                                enableGlassFlash = !isOneByOne
                            )
                            .testTag("folder_loop_shuffle_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Simple Summary Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GlassStyle.cardBackground(isHighlighted = true),
                border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
                modifier = Modifier.fillMaxWidth()
            ) {
                val displayCount = parsedCount ?: 0
                val summaryText = if (!isCountValid) {
                    "Enter a number (1 or more) to start looping."
                } else if (isOneByOne) {
                    "Song 1 plays ${displayCount}x, then Song 2 plays ${displayCount}x, and stops after song #$trackCount finishes ${displayCount}x."
                } else {
                    val shufflePhrase = if (loopAllShuffle) " (shuffled each round)" else " in order"
                    "All $trackCount songs play$shufflePhrase as 1 round, repeating $displayCount ${if (displayCount == 1) "time" else "times"}, then stops."
                }
                Text(
                    text = summaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLoopCurrentlyActive) {
                    TextButton(
                        onClick = {
                            jiggleScope.runAfterJiggle {
                                onStopLoop()
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                            .testTag("folder_loop_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop Loop", fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(
                        onClick = { jiggleScope.runAfterJiggle { onDismiss() } },
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                            .testTag("folder_loop_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }

                Button(
                    onClick = {
                        val finalCount = parsedCount ?: return@Button
                        val modeToStart = selectedMode
                        val shuffleToUse = if (isOneByOne) false else loopAllShuffle
                        jiggleScope.runAfterJiggle {
                            onStartLoop(modeToStart, finalCount, shuffleToUse)
                            onDismiss()
                        }
                    },
                    enabled = isCountValid,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.86f, cornerRadius = 14.dp)
                        .testTag("folder_loop_start_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCountValid) {
                            if (isOneByOne) "Start One by One (${parsedCount}x)" else "Start Loop All (${parsedCount}x)"
                        } else {
                            "Start Loop"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CompactLoopModeButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            GlassStyle.cardBackground()
        },
        label = "compact_loop_mode_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        label = "compact_loop_mode_content"
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "compact_loop_mode_sub"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = GlassStyle.luminousBorder(
            width = if (selected) 1.4.dp else 1.dp,
            isHighlighted = selected
        ),
        modifier = modifier
            .height(54.dp)
            .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
            .animatedGlassShimmer(enabled = selected, cornerRadius = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
