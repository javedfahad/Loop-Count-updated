package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.model.AudioTrack
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle

/**
 * Helper that builds the ordered wrap-around range of (1-based rank, AudioTrack)
 * from [startIndex] to [endIndex] (0-based indices into [tracks]).
 */
fun buildOrderedRangeWithRanks(
    tracks: List<AudioTrack>,
    startIndex: Int,
    endIndex: Int
): List<Pair<Int, AudioTrack>> {
    if (tracks.isEmpty()) return emptyList()
    val safeStart = startIndex.coerceIn(0, tracks.lastIndex)
    val safeEnd = endIndex.coerceIn(0, tracks.lastIndex)

    val result = mutableListOf<Pair<Int, AudioTrack>>()
    if (safeStart <= safeEnd) {
        for (i in safeStart..safeEnd) {
            result.add((i + 1) to tracks[i])
        }
    } else {
        // Wrap around: from startIndex to end of folder, then from #1 to endIndex
        for (i in safeStart until tracks.size) {
            result.add((i + 1) to tracks[i])
        }
        for (i in 0..safeEnd) {
            result.add((i + 1) to tracks[i])
        }
    }
    return result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomRangeDialog(
    folderName: String,
    tracks: List<AudioTrack>,
    onDismiss: () -> Unit,
    onStartRangePlay: (orderedQueue: List<AudioTrack>, summaryLabel: String) -> Unit
) {
    if (tracks.isEmpty()) {
        onDismiss()
        return
    }

    var startIndex by remember { mutableIntStateOf(0) }
    var endIndex by remember { mutableIntStateOf(tracks.lastIndex) }

    var showStartDropdown by remember { mutableStateOf(false) }
    var showEndDropdown by remember { mutableStateOf(false) }
    val jiggleScope = rememberCoroutineScope()

    // Set of 0-based track indices that the user wants to skip
    val skippedIndices = remember { mutableStateListOf<Int>() }

    // Ordered songs from Start Song to End Song (automatically wraps around if Start > End)
    val rangeItems = remember(tracks, startIndex, endIndex) {
        buildOrderedRangeWithRanks(tracks, startIndex, endIndex)
    }

    // Remove any skipped songs that are outside the current range
    LaunchedEffect(startIndex, endIndex) {
        val validIndicesInRange = rangeItems.map { it.first - 1 }.toSet()
        skippedIndices.removeAll { idx -> !validIndicesInRange.contains(idx) }
    }

    val finalPlayableItems = remember(rangeItems, skippedIndices.toList()) {
        val skippedSet = skippedIndices.toSet()
        rangeItems.filter { (rank, _) -> !skippedSet.contains(rank - 1) }
    }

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
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
            // Simple Title
            Text(
                text = "Range Play & Skip",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Choose where to start, where to stop, and any songs to skip",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 1. Simple Start Song & End Song Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Start Song Box
                Box(modifier = Modifier.weight(1f)) {
                    SimpleSongPickerCard(
                        label = "Start Song",
                        rank = startIndex + 1,
                        songTitle = tracks[startIndex].displayTitle,
                        onMinus = {
                            startIndex = if (startIndex > 0) startIndex - 1 else tracks.lastIndex
                        },
                        onPlus = {
                            startIndex = if (startIndex < tracks.lastIndex) startIndex + 1 else 0
                        },
                        onCardClick = { showStartDropdown = true },
                        modifier = Modifier.testTag("range_step_start")
                    )

                    DropdownMenu(
                        expanded = showStartDropdown,
                        onDismissRequest = { showStartDropdown = false },
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        tracks.forEachIndexed { idx, track ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "#${idx + 1}  ${track.displayTitle}",
                                        fontWeight = if (idx == startIndex) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = {
                                    startIndex = idx
                                    showStartDropdown = false
                                }
                            )
                        }
                    }
                }

                // End Song Box
                Box(modifier = Modifier.weight(1f)) {
                    SimpleSongPickerCard(
                        label = "End Song",
                        rank = endIndex + 1,
                        songTitle = tracks[endIndex].displayTitle,
                        onMinus = {
                            endIndex = if (endIndex > 0) endIndex - 1 else tracks.lastIndex
                        },
                        onPlus = {
                            endIndex = if (endIndex < tracks.lastIndex) endIndex + 1 else 0
                        },
                        onCardClick = { showEndDropdown = true },
                        modifier = Modifier.testTag("range_step_end")
                    )

                    DropdownMenu(
                        expanded = showEndDropdown,
                        onDismissRequest = { showEndDropdown = false },
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        tracks.forEachIndexed { idx, track ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "#${idx + 1}  ${track.displayTitle}",
                                        fontWeight = if (idx == endIndex) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = {
                                    endIndex = idx
                                    showEndDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Always-Visible Skip Songs Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Skip Songs (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (skippedIndices.isEmpty()) {
                            "Tap any song below to skip it"
                        } else {
                            "Skipping: ${skippedIndices.map { "#${it + 1}" }.joinToString(", ")}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (skippedIndices.isEmpty())
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else
                            MaterialTheme.colorScheme.error
                    )
                }

                if (skippedIndices.isNotEmpty()) {
                    TextButton(
                        onClick = { skippedIndices.clear() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 12.dp)
                            .testTag("range_clear_skips_button")
                    ) {
                        Text("Clear Skips", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Simple Song List (in exact play order from Start to End) with a clear "Skip" button on every row
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = rangeItems,
                    key = { "range_song_${it.first}_${it.second.uri}" }
                ) { (rank, track) ->
                    val trackIdx = rank - 1
                    val isSkipped = skippedIndices.contains(trackIdx)

                    Surface(
                        onClick = {
                            if (isSkipped) {
                                skippedIndices.remove(trackIdx)
                            } else {
                                skippedIndices.add(trackIdx)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSkipped)
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        else
                            GlassStyle.cardBackground(),
                        border = if (isSkipped) BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                        ) else GlassStyle.luminousBorder(width = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                            .testTag("range_skip_item_$rank")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Rank number (#8, #9, #10, #1...)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSkipped)
                                            MaterialTheme.colorScheme.error
                                        else
                                            MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#$rank",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSkipped)
                                        MaterialTheme.colorScheme.onError
                                    else
                                        MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Song title
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.displayTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (isSkipped) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (isSkipped)
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    else
                                        MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isSkipped -> "Skipped (will not play)"
                                        trackIdx == startIndex && trackIdx == endIndex -> "Start & End song"
                                        trackIdx == startIndex -> "Start song"
                                        trackIdx == endIndex -> "End song"
                                        else -> track.displayArtist
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSkipped)
                                        MaterialTheme.colorScheme.error
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Simple "Skip" Checkbox + Label right on every song
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 6.dp)
                            ) {
                                Text(
                                    text = if (isSkipped) "Skipped" else "Skip",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSkipped)
                                        MaterialTheme.colorScheme.error
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Checkbox(
                                    checked = isSkipped,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!skippedIndices.contains(trackIdx)) skippedIndices.add(trackIdx)
                                        } else {
                                            skippedIndices.remove(trackIdx)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = MaterialTheme.colorScheme.error,
                                        checkmarkColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = 14.dp)
                                        .testTag("range_skip_checkbox_$rank")
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Simple Bottom Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { jiggleScope.runAfterJiggle { onDismiss() } },
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                        .testTag("range_cancel_button")
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = {
                        val queueToPlay = finalPlayableItems.map { it.second }
                        if (queueToPlay.isNotEmpty()) {
                            val skipNote = if (skippedIndices.isEmpty()) "" else ", ${skippedIndices.size} skipped"
                            val summary = "#${startIndex + 1} → #${endIndex + 1} (${queueToPlay.size} songs$skipNote)"
                            jiggleScope.runAfterJiggle {
                                onStartRangePlay(queueToPlay, summary)
                            }
                        }
                    },
                    enabled = finalPlayableItems.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.86f, cornerRadius = 14.dp)
                        .testTag("start_custom_range_play_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Play #${startIndex + 1} to #${endIndex + 1} (${finalPlayableItems.size})",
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
private fun SimpleSongPickerCard(
    label: String,
    rank: Int,
    songTitle: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.1.dp, isHighlighted = true),
        modifier = modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .clickable { onCardClick() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Choose song",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMinus,
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.76f, cornerRadius = 24.dp)
                        .testTag("${label.lowercase().replace(" ", "_")}_minus")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Previous song",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = "#$rank",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                IconButton(
                    onClick = onPlus,
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.76f, cornerRadius = 24.dp)
                        .testTag("${label.lowercase().replace(" ", "_")}_plus")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Next song",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = songTitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
