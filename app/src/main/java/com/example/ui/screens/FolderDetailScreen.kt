package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import android.widget.Toast
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.model.AudioTrack
import com.example.model.UserFolder
import com.example.playback.FolderLoopMode
import com.example.playback.PlaybackState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.components.FancySelectionBottomBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TrackArtwork
import com.example.ui.dialogs.CustomRangeDialog
import com.example.ui.dialogs.FolderTimerDialog
import com.example.ui.dialogs.TrackOptionsDialog
import com.example.ui.dialogs.UniversalFolderLoopDialog
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.animatedGlassShimmer
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle
import com.example.util.AudioShareHelper
import com.example.util.toProperTitleCase

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FolderDetailScreen(
    folder: UserFolder,
    allTracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    playbackState: PlaybackState? = null,
    onOpenNowPlaying: (() -> Unit)? = null,
    onPlayPause: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onCloseMiniPlayer: (() -> Unit)? = null,
    onBack: () -> Unit,
    onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayFolder: (List<AudioTrack>, Int, Boolean) -> Unit,
    onCancelTimer: (() -> Unit)? = null,
    onResumeFolder: ((List<AudioTrack>) -> Unit)? = null,
    onMagicRemix: ((List<AudioTrack>) -> Unit)? = null,
    onPlayCustomRange: ((List<AudioTrack>, String) -> Unit)? = null,
    onStartUniversalFolderLoop: ((List<AudioTrack>, FolderLoopMode, Int, Boolean) -> Unit)? = null,
    onCancelUniversalFolderLoop: (() -> Unit)? = null,
    onToggleActiveShuffle: (() -> Boolean)? = null,
    onReorder: (List<AudioTrack>) -> Unit,
    onAddTracks: (List<AudioTrack>) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onRemoveMultipleTracks: ((List<String>) -> Unit)? = null,
    onDeleteTracks: ((List<AudioTrack>) -> Unit)? = null,
    onDeleteFolder: ((Long) -> Unit)? = null,
    onRenameFolder: ((Long, String) -> Unit)? = null,
    userFolders: List<UserFolder> = emptyList(),
    onAddMultipleTracksToFolder: ((Long, List<AudioTrack>) -> Unit)? = null,
    onCreateFolderWithMultipleTracks: ((String, List<AudioTrack>) -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currentFolderKey = remember(folder.id, folder.name) {
        if (folder.id > 0) "user_${folder.id}" else "device_${folder.name}"
    }
    val isUniversalLoopActiveForThisFolder = playbackState?.isFolderLoopActive == true &&
            (playbackState.folderLoopFolderKey == null || playbackState.folderLoopFolderKey == currentFolderKey)
    val isOneByOneActiveHere = isUniversalLoopActiveForThisFolder &&
            playbackState?.folderLoopMode == FolderLoopMode.ONE_BY_ONE
    val isLoopAllActiveHere = isUniversalLoopActiveForThisFolder &&
            playbackState?.folderLoopMode == FolderLoopMode.LOOP_ALL

    var showAddTracksDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    var showUniversalLoopDialog by remember { mutableStateOf(false) }
    var showFolderFeaturesSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showBatchAddToFolderDialog by remember { mutableStateOf(false) }
    var batchFolderName by remember { mutableStateOf("") }
    var createNewInBatch by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInputText by remember { mutableStateOf(folder.name) }
    var showMenu by remember { mutableStateOf(false) }
    var isShuffleSelected by remember { mutableStateOf(false) }

    // Keep folder shuffle button synced with active Universal Folder Loop state
    LaunchedEffect(playbackState?.folderLoopMode, playbackState?.isShuffle, isUniversalLoopActiveForThisFolder) {
        if (isOneByOneActiveHere) {
            isShuffleSelected = false
        } else if (isLoopAllActiveHere) {
            isShuffleSelected = playbackState?.isShuffle == true
        }
    }

    // Multi-select state
    var isMultiSelectMode by remember { mutableStateOf(false) }
    val selectedTracks = remember { mutableStateListOf<AudioTrack>() }

    // Local tracks list state for instant UI reordering and sync (never resets mid-drag)
    var localTracks by remember(folder.id, folder.name) { mutableStateOf(folder.tracks) }
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val dragScope = rememberCoroutineScope()

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var didReorderDuringDrag by remember { mutableStateOf(false) }
    var autoScrollJob by remember { mutableStateOf<Job?>(null) }

    val currentLocalTracks by rememberUpdatedState(localTracks)
    val currentOnReorder by rememberUpdatedState(onReorder)

    DisposableEffect(Unit) {
        onDispose {
            autoScrollJob?.cancel()
            autoScrollJob = null
        }
    }

    LaunchedEffect(folder.id, folder.name, folder.tracks, draggingKey) {
        if (draggingKey == null) {
            localTracks = folder.tracks
        }
    }

    LaunchedEffect(folder.name) {
        renameInputText = folder.name
    }

    if (showTimerDialog) {
        FolderTimerDialog(
            folderName = folder.name,
            isTimerActive = playbackState?.isFolderTimerActive == true,
            remainingTimeText = playbackState?.folderTimerFormattedRemaining ?: "",
            onDismiss = { showTimerDialog = false },
            onCancelTimer = {
                showTimerDialog = false
                onCancelTimer?.invoke()
            },
            onConfirm = { minutes ->
                showTimerDialog = false
                onPlayFolder(localTracks, minutes, isShuffleSelected)
            }
        )
    }

    if (showCustomRangeDialog) {
        CustomRangeDialog(
            folderName = folder.name,
            tracks = localTracks,
            onDismiss = { showCustomRangeDialog = false },
            onStartRangePlay = { orderedQueue, summaryLabel ->
                showCustomRangeDialog = false
                onPlayCustomRange?.invoke(orderedQueue, summaryLabel)
            }
        )
    }

    if (showUniversalLoopDialog && localTracks.isNotEmpty()) {
        UniversalFolderLoopDialog(
            folderName = folder.name,
            trackCount = localTracks.size,
            initialShuffle = isShuffleSelected,
            isLoopCurrentlyActive = isUniversalLoopActiveForThisFolder,
            activeMode = playbackState?.folderLoopMode ?: FolderLoopMode.NONE,
            activeTargetCount = playbackState?.folderLoopTargetCount ?: 3,
            onDismiss = { showUniversalLoopDialog = false },
            onStopLoop = { onCancelUniversalFolderLoop?.invoke() },
            onStartLoop = { mode, loopCount, shuffle ->
                isShuffleSelected = if (mode == FolderLoopMode.LOOP_ALL) shuffle else false
                onStartUniversalFolderLoop?.invoke(localTracks, mode, loopCount, shuffle)
            }
        )
    }

    if (showFolderFeaturesSheet) {
        val isTimerActive = playbackState?.isFolderTimerActive == true
        val isRemixActiveForThisFolder = playbackState?.isMagicRemixActive == true &&
                (playbackState.magicFolderName == folder.name || playbackState.magicFolderName == null)
        val effectiveShuffleUi = !isOneByOneActiveHere && isShuffleSelected

        ModalBottomSheet(
            onDismissRequest = { showFolderFeaturesSheet = false },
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
                    intensity = 0.85f
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                Text(
                    text = "Folder Features",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${folder.name} • ${localTracks.size} ${if (localTracks.size == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                // 1. Play
                FolderFeatureMenuRow(
                    icon = Icons.Default.PlayArrow,
                    title = "Play",
                    subtitle = if (effectiveShuffleUi) "Play folder from start (Shuffled)" else "Play folder from start",
                    onClick = {
                        showFolderFeaturesSheet = false
                        onPlayFolder(localTracks, 0, effectiveShuffleUi)
                    },
                    modifier = Modifier.testTag("folder_feature_play")
                )

                // 2. Resume
                FolderFeatureMenuRow(
                    icon = Icons.Default.Replay,
                    title = "Resume",
                    subtitle = "Continue where you left off",
                    onClick = {
                        showFolderFeaturesSheet = false
                        onResumeFolder?.invoke(localTracks)
                    },
                    modifier = Modifier.testTag("folder_feature_resume")
                )

                // 3. Sleep Timer
                FolderFeatureMenuRow(
                    icon = Icons.Default.Timer,
                    title = if (isTimerActive) "Cancel Sleep Timer" else "Sleep Timer",
                    subtitle = if (isTimerActive) {
                        "Active: ${playbackState?.folderTimerFormattedRemaining} • Tap to stop"
                    } else {
                        "Play folder for set minutes with soft fade-out"
                    },
                    badgeText = if (isTimerActive) playbackState?.folderTimerFormattedRemaining else null,
                    isHighlighted = isTimerActive,
                    onClick = {
                        showFolderFeaturesSheet = false
                        if (isTimerActive) {
                            onCancelTimer?.invoke()
                        } else {
                            showTimerDialog = true
                        }
                    },
                    modifier = Modifier.testTag("folder_feature_timer")
                )

                // 4. Shuffle
                FolderFeatureMenuRow(
                    icon = Icons.Default.Shuffle,
                    title = "Shuffle",
                    subtitle = when {
                        isOneByOneActiveHere -> "Not available during One-by-One Loop"
                        effectiveShuffleUi -> "Songs will play in random order"
                        else -> "Play songs in normal order"
                    },
                    badgeText = when {
                        isOneByOneActiveHere -> "Off"
                        effectiveShuffleUi -> "ON"
                        else -> "OFF"
                    },
                    isHighlighted = effectiveShuffleUi,
                    onClick = {
                        if (isOneByOneActiveHere) {
                            Toast.makeText(
                                context,
                                "Shuffle is not available in One-by-One Loop",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else if (isLoopAllActiveHere) {
                            val toggled = onToggleActiveShuffle?.invoke() ?: false
                            if (toggled) {
                                val newVal = !isShuffleSelected
                                isShuffleSelected = newVal
                                Toast.makeText(
                                    context,
                                    if (newVal) "Loop All Shuffle ON" else "Loop All Shuffle OFF",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            isShuffleSelected = !isShuffleSelected
                            Toast.makeText(
                                context,
                                if (isShuffleSelected) "Folder Shuffle ON" else "Folder Shuffle OFF",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.testTag("folder_feature_shuffle")
                )

                // 5. Universal Folder Loop
                FolderFeatureMenuRow(
                    icon = if (isOneByOneActiveHere) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    title = "Universal Folder Loop",
                    subtitle = if (isUniversalLoopActiveForThisFolder) {
                        playbackState?.folderLoopShortLabel ?: "Active"
                    } else {
                        "Loop One by One or Loop All rounds"
                    },
                    badgeText = if (isUniversalLoopActiveForThisFolder) "Active" else null,
                    isHighlighted = isUniversalLoopActiveForThisFolder,
                    onClick = {
                        showFolderFeaturesSheet = false
                        showUniversalLoopDialog = true
                    },
                    modifier = Modifier.testTag("folder_feature_universal_loop")
                )

                // 6. Range Play & Skip
                FolderFeatureMenuRow(
                    icon = Icons.Default.PlaylistPlay,
                    title = "Range Play & Skip",
                    subtitle = playbackState?.customRangeSummary ?: "Choose start song, end song & skip songs",
                    badgeText = if (playbackState?.customRangeSummary != null) "Active" else null,
                    isHighlighted = playbackState?.customRangeSummary != null,
                    onClick = {
                        showFolderFeaturesSheet = false
                        showCustomRangeDialog = true
                    },
                    modifier = Modifier.testTag("folder_feature_range_play")
                )

                // 7. Magic Remix
                FolderFeatureMenuRow(
                    icon = Icons.Default.AutoAwesome,
                    title = "Magic Remix",
                    subtitle = if (isRemixActiveForThisFolder) {
                        "Active • Cut #${playbackState?.magicTransitionCount ?: 1} • Tap for next cut"
                    } else {
                        "Continuous mashup highlights from this folder"
                    },
                    badgeText = "Beta",
                    isHighlighted = isRemixActiveForThisFolder,
                    onClick = {
                        showFolderFeaturesSheet = false
                        if (isRemixActiveForThisFolder) {
                            onNext?.invoke()
                        } else {
                            onMagicRemix?.invoke(localTracks)
                        }
                    },
                    modifier = Modifier.testTag("folder_feature_magic_remix")
                )

                Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        ModalBottomSheet(
            onDismissRequest = { showDeleteConfirmDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Delete Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Delete \"${folder.name}\"? This removes the folder list from Tuny Music. Your original audio files on the device will not be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showDeleteConfirmDialog = false }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            showDeleteConfirmDialog = false
                            onDeleteFolder?.invoke(folder.id)
                            onBack()
                        },
                        modifier = Modifier.testTag("confirm_delete_folder_button")
                    ) {
                        Text("Delete Folder", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showBatchDeleteConfirmDialog) {
        ModalBottomSheet(
            onDismissRequest = { showBatchDeleteConfirmDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Delete ${selectedTracks.size} Songs",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (folder.id > 0) "Remove these ${selectedTracks.size} songs from \"${folder.name}\" or delete permanently?"
                    else "Are you sure you want to delete ${selectedTracks.size} selected songs from your device?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showBatchDeleteConfirmDialog = false }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (folder.id > 0) {
                        TextButton(
                            onClick = {
                                val uris = selectedTracks.map { it.uri.toString() }
                                val uriSet = uris.toSet()
                                localTracks = localTracks.filter { !uriSet.contains(it.uri.toString()) }
                                onRemoveMultipleTracks?.invoke(uris) ?: run {
                                    uris.forEach { onRemoveTrack(it) }
                                }
                                selectedTracks.clear()
                                isMultiSelectMode = false
                                showBatchDeleteConfirmDialog = false
                            }
                        ) {
                            Text("Remove from Folder")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    TextButton(
                        onClick = {
                            val toDelete = selectedTracks.toList()
                            onDeleteTracks?.invoke(toDelete)
                            selectedTracks.clear()
                            isMultiSelectMode = false
                            showBatchDeleteConfirmDialog = false
                        },
                        modifier = Modifier.testTag("confirm_batch_delete_button")
                    ) {
                        Text("Delete Permanently", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showRenameDialog) {
        ModalBottomSheet(
            onDismissRequest = { showRenameDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Rename Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = renameInputText,
                    onValueChange = { renameInputText = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            if (renameInputText.isNotBlank()) {
                                onRenameFolder?.invoke(folder.id, renameInputText.toProperTitleCase())
                                showRenameDialog = false
                            }
                        },
                        enabled = renameInputText.isNotBlank()
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showAddTracksDialog) {
        AddTracksToFolderDialog(
            allTracks = allTracks,
            existingUris = localTracks.map { it.uri.toString() }.toSet(),
            onDismiss = { showAddTracksDialog = false },
            onConfirm = { selected ->
                showAddTracksDialog = false
                if (selected.isNotEmpty()) {
                    localTracks = localTracks + selected
                    onAddTracks(selected)
                }
            }
        )
    }

    if (showBatchAddToFolderDialog) {
        ModalBottomSheet(
            onDismissRequest = {
                showBatchAddToFolderDialog = false
                createNewInBatch = false
                batchFolderName = ""
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Add ${selectedTracks.size} Songs to Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (createNewInBatch) {
                    OutlinedTextField(
                        value = batchFolderName,
                        onValueChange = { batchFolderName = it },
                        label = { Text("New Folder Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { createNewInBatch = false }) {
                            Text("Back")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        TextButton(
                            onClick = {
                                if (batchFolderName.isNotBlank()) {
                                    val toAdd = selectedTracks.toList()
                                    onCreateFolderWithMultipleTracks?.invoke(batchFolderName.toProperTitleCase(), toAdd)
                                    showBatchAddToFolderDialog = false
                                    isMultiSelectMode = false
                                    selectedTracks.clear()
                                }
                            },
                            enabled = batchFolderName.isNotBlank()
                        ) {
                            Text("Create & Add", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text("Select a folder or create a new one:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { createNewInBatch = true }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("+ Create New Folder", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        items(userFolders.size) { idx ->
                            val uf = userFolders[idx]
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val toAdd = selectedTracks.toList()
                                        onAddMultipleTracksToFolder?.invoke(uf.id, toAdd)
                                        showBatchAddToFolderDialog = false
                                        isMultiSelectMode = false
                                        selectedTracks.clear()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(uf.name, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text("${uf.tracks.size} tracks", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            showBatchAddToFolderDialog = false
                            createNewInBatch = false
                            batchFolderName = ""
                        }) {
                            Text("Cancel")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    Scaffold(
        topBar = {
            if (isMultiSelectMode) {
                // Multi-select top bar - Clean and focused
                TopAppBar(
                    title = {
                        Text(
                            text = if (selectedTracks.isEmpty()) "Select Songs" else "${selectedTracks.size} Selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                isMultiSelectMode = false
                                selectedTracks.clear()
                            },
                            modifier = Modifier.testTag("exit_multi_select_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Exit selection mode")
                        }
                    },
                    actions = {
                        FilledTonalButton(
                            onClick = {
                                AudioShareHelper.shareTracks(context, selectedTracks.toList())
                            },
                            enabled = selectedTracks.isNotEmpty(),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.4f)
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .height(36.dp)
                                .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 18.dp)
                                .testTag("folder_detail_top_share_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share selected songs",
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (folder.id > 0) "${localTracks.size} tracks • Custom Folder" else "${localTracks.size} tracks • Device Folder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 20.dp)
                                .testTag("folder_detail_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 20.dp)
                                .testTag("folder_detail_more_menu")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More folder options"
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Universal Folder Loop") },
                                leadingIcon = {
                                    Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    if (localTracks.isNotEmpty()) showUniversalLoopDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Range Play & Skip") },
                                leadingIcon = {
                                    Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    showCustomRangeDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Magic Remix")
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                "Beta",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    onMagicRemix?.invoke(localTracks)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Resume where you left") },
                                leadingIcon = {
                                    Icon(Icons.Default.Replay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    onResumeFolder?.invoke(localTracks)
                                }
                            )
                            if (localTracks.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Select Songs") },
                                    leadingIcon = {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = {
                                        showMenu = false
                                        isMultiSelectMode = true
                                        selectedTracks.clear()
                                    }
                                )
                            }
                            if (folder.id > 0) {
                                DropdownMenuItem(
                                    text = { Text("Rename Folder") },
                                    leadingIcon = {
                                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        renameInputText = folder.name
                                        showRenameDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirmDialog = true
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        floatingActionButton = {
            if (folder.id > 0 && !isMultiSelectMode) {
                FloatingActionButton(
                    onClick = { showAddTracksDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 28.dp)
                        .testTag("folder_detail_add_tracks_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add or create tracks"
                    )
                }
            }
        },
        bottomBar = {
            if (isMultiSelectMode) {
                FancySelectionBottomBar(
                    isVisible = isMultiSelectMode,
                    selectedCount = selectedTracks.size,
                    totalCount = localTracks.size,
                    onSelectAllToggle = {
                        if (selectedTracks.size == localTracks.size) {
                            selectedTracks.clear()
                        } else {
                            selectedTracks.clear()
                            selectedTracks.addAll(localTracks)
                        }
                    },
                    onPutInFolder = {
                        if (selectedTracks.isNotEmpty()) {
                            showBatchAddToFolderDialog = true
                        }
                    },
                    onDelete = {
                        if (selectedTracks.isNotEmpty()) {
                            showBatchDeleteConfirmDialog = true
                        }
                    },
                    onDismiss = {
                        isMultiSelectMode = false
                        selectedTracks.clear()
                    }
                )
            } else if (playbackState?.currentTrack != null && onOpenNowPlaying != null && onPlayPause != null && onNext != null) {
                MiniPlayerBar(
                    playbackState = playbackState,
                    onClick = onOpenNowPlaying,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onClose = { onCloseMiniPlayer?.invoke() },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 6.dp)
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            AnimatedGlassBackdrop()
            val screenWidth = maxWidth
            val gridColumns = when {
                screenWidth >= 840.dp -> 3
                screenWidth >= 540.dp -> 2
                else -> 1
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Action Banner Frosted Glass Card (Hidden during multi-select to keep focus clean)
                if (!isMultiSelectMode) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = GlassStyle.cardBackground(),
                        border = GlassStyle.luminousBorder(width = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Play All Button
                            Button(
                                onClick = { onPlayFolder(localTracks, 0, isShuffleSelected) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .bouncyGlassTouch(scaleDown = 0.85f, cornerRadius = 12.dp)
                                    .testTag("folder_detail_play_all"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                enabled = localTracks.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    "Play",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }

                            // 2. Resume Button
                            FilledTonalButton(
                                onClick = { onResumeFolder?.invoke(localTracks) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .bouncyGlassTouch(scaleDown = 0.85f, cornerRadius = 12.dp)
                                    .testTag("folder_detail_resume"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                enabled = localTracks.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Default.Replay,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    "Resume",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }

                            // 3. Play For (Timer) Button — Tapping again while active cancels the timer!
                            val isTimerActive = playbackState?.isFolderTimerActive == true
                            if (isTimerActive) {
                                FilledTonalButton(
                                    onClick = { onCancelTimer?.invoke() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .bouncyGlassTouch(scaleDown = 0.85f, cornerRadius = 12.dp)
                                        .testTag("folder_detail_play_for"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Cancel timer",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = playbackState?.folderTimerFormattedRemaining ?: "Cancel",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = { showTimerDialog = true },
                                    enabled = localTracks.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = GlassStyle.cardBackground(),
                                    border = GlassStyle.luminousBorder(width = 1.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .bouncyGlassTouch(scaleDown = 0.85f, cornerRadius = 12.dp)
                                        .testTag("folder_detail_play_for")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Timer,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            "Timer",
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // 4. 3-Dot Folder Features Button (Frosted Glass button opening all folder features)
                            val hasSpecialActiveMode = isUniversalLoopActiveForThisFolder ||
                                    (!isOneByOneActiveHere && isShuffleSelected) ||
                                    playbackState?.customRangeSummary != null ||
                                    (playbackState?.isMagicRemixActive == true &&
                                            (playbackState.magicFolderName == folder.name || playbackState.magicFolderName == null))

                            Surface(
                                onClick = { showFolderFeaturesSheet = true },
                                enabled = localTracks.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                color = GlassStyle.cardBackground(isHighlighted = hasSpecialActiveMode),
                                border = GlassStyle.luminousBorder(
                                    width = if (hasSpecialActiveMode) 1.3.dp else 1.dp,
                                    isHighlighted = hasSpecialActiveMode
                                ),
                                modifier = Modifier
                                    .size(42.dp)
                                    .bouncyGlassTouch(scaleDown = 0.85f, cornerRadius = 12.dp)
                                    .animatedGlassShimmer(enabled = hasSpecialActiveMode, cornerRadius = 12.dp)
                                    .testTag("folder_detail_features_menu")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "All folder features",
                                        tint = if (hasSpecialActiveMode) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Compact active status pill ONLY when a special mode (Loop / Range / Remix) is currently running
                    if (localTracks.isNotEmpty()) {
                        val isRemixActiveForThisFolder = playbackState?.isMagicRemixActive == true &&
                                (playbackState.magicFolderName == folder.name || playbackState.magicFolderName == null)
                        val activeRangeSummary = playbackState?.customRangeSummary

                        if (isUniversalLoopActiveForThisFolder) {
                            Surface(
                                onClick = { showUniversalLoopDialog = true },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .height(38.dp)
                                    .testTag("folder_detail_universal_loop_active_pill")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 12.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isOneByOneActiveHere) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = playbackState?.folderLoopShortLabel ?: "Universal Folder Loop",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onCancelUniversalFolderLoop?.invoke() },
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("folder_detail_universal_loop_stop")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Stop Universal Folder Loop",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        } else if (activeRangeSummary != null) {
                            Surface(
                                onClick = { showCustomRangeDialog = true },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Range Play: $activeRangeSummary",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (isRemixActiveForThisFolder) {
                            Surface(
                                onClick = { onNext?.invoke() },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Magic Remix • Cut #${playbackState?.magicTransitionCount ?: 1} • Tap for Next",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (localTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No tracks in this folder",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap + at the top or bottom to add songs to this folder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { showAddTracksDialog = true },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Songs")
                            }
                        }
                    }
                } else {
                    val currentGridColumns by rememberUpdatedState(gridColumns)

                    fun stopAutoScroll() {
                        autoScrollJob?.cancel()
                        autoScrollJob = null
                    }

                    fun trySwapWithDragged(trackKey: String) {
                        val tracks = currentLocalTracks
                        val fromIdx = tracks.indexOfFirst { it.uri.toString() == trackKey }
                        if (fromIdx < 0) return

                        val visible = gridState.layoutInfo.visibleItemsInfo
                        val dragInfo = visible.firstOrNull { it.key == trackKey } ?: return

                        val dragCenterX = dragInfo.offset.x + dragInfo.size.width / 2f + dragOffsetX
                        val dragCenterY = dragInfo.offset.y + dragInfo.size.height / 2f + dragOffsetY

                        val targetInfo = if (currentGridColumns == 1) {
                            // Find the crossed neighbor cleanly with center-threshold checks to prevent jitter
                            visible.firstOrNull { info ->
                                val keyStr = info.key as? String ?: return@firstOrNull false
                                if (keyStr == trackKey) return@firstOrNull false
                                val targetCenterY = info.offset.y + info.size.height / 2f
                                val goingDown = info.offset.y > dragInfo.offset.y && dragCenterY > targetCenterY
                                val goingUp = info.offset.y < dragInfo.offset.y && dragCenterY < targetCenterY
                                goingDown || goingUp
                            }
                        } else {
                            visible.firstOrNull { info ->
                                val keyStr = info.key as? String ?: return@firstOrNull false
                                if (keyStr == trackKey) return@firstOrNull false
                                dragCenterX >= info.offset.x &&
                                    dragCenterX <= info.offset.x + info.size.width &&
                                    dragCenterY >= info.offset.y &&
                                    dragCenterY <= info.offset.y + info.size.height
                            }
                        } ?: return

                        val targetKey = targetInfo.key as? String ?: return
                        val toIdx = tracks.indexOfFirst { it.uri.toString() == targetKey }
                        if (toIdx != -1 && toIdx != fromIdx) {
                            val firstIdx = gridState.firstVisibleItemIndex
                            val firstOffset = gridState.firstVisibleItemScrollOffset
                            val mutable = tracks.toMutableList()
                            val moved = mutable.removeAt(fromIdx)
                            mutable.add(toIdx, moved)
                            dragOffsetX -= (targetInfo.offset.x - dragInfo.offset.x)
                            dragOffsetY -= (targetInfo.offset.y - dragInfo.offset.y)
                            localTracks = mutable
                            didReorderDuringDrag = true
                            // Prevent LazyGrid from anchoring the old first item key and shifting the list
                            if (firstIdx == 0 && (fromIdx < currentGridColumns || toIdx < currentGridColumns)) {
                                dragScope.launch {
                                    gridState.scrollToItem(0, firstOffset)
                                }
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    fun updateEdgeAutoScroll(trackKey: String) {
                        val dragInfo = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == trackKey }
                        if (dragInfo == null) {
                            stopAutoScroll()
                            return
                        }
                        val topMargin = with(density) { 80.dp.toPx() }
                        val bottomMargin = with(density) { 150.dp.toPx() }
                        val dragCenterY = dragInfo.offset.y + dragInfo.size.height / 2f + dragOffsetY
                        val vpStart = gridState.layoutInfo.viewportStartOffset + topMargin
                        val vpEnd = gridState.layoutInfo.viewportEndOffset - bottomMargin

                        val speed = when {
                            dragCenterY < vpStart -> -((vpStart - dragCenterY) / 5f).coerceIn(4f, 24f)
                            dragCenterY > vpEnd -> ((dragCenterY - vpEnd) / 5f).coerceIn(4f, 24f)
                            else -> 0f
                        }

                        if (speed == 0f) {
                            stopAutoScroll()
                            return
                        }

                        if (autoScrollJob?.isActive != true) {
                            autoScrollJob = dragScope.launch {
                                while (draggingKey == trackKey) {
                                    val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == trackKey }
                                        ?: break
                                    val curY = info.offset.y + info.size.height / 2f + dragOffsetY
                                    val step = when {
                                        curY < vpStart -> -((vpStart - curY) / 5f).coerceIn(4f, 24f)
                                        curY > vpEnd -> ((curY - vpEnd) / 5f).coerceIn(4f, 24f)
                                        else -> 0f
                                    }
                                    if (step == 0f) break
                                    val consumed = gridState.scrollBy(step)
                                    if (consumed == 0f) break
                                    dragOffsetY += consumed
                                    trySwapWithDragged(trackKey)
                                    delay(16L)
                                }
                            }
                        }
                    }

                    fun finishDrag() {
                        stopAutoScroll()
                        val shouldSave = didReorderDuringDrag
                        val finalOrder = currentLocalTracks
                        draggingKey = null
                        dragOffsetX = 0f
                        dragOffsetY = 0f
                        didReorderDuringDrag = false
                        if (shouldSave) {
                            currentOnReorder(finalOrder)
                        }
                    }

                    // Generous bottom content padding so the bottom player never overlaps the last items!
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 140.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = localTracks,
                            key = { _, item -> item.uri.toString() },
                            contentType = { _, _ -> "folder_track" }
                        ) { index, track ->
                            val trackKey = track.uri.toString()
                            val isCurrent = currentTrack?.uri == track.uri
                            val isSelected = selectedTracks.any { it.uri == track.uri }
                            val isDragging = draggingKey == trackKey

                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.035f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "drag_scale"
                            )
                            val dragElevation by animateDpAsState(
                                targetValue = if (isDragging) 14.dp else 0.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                label = "drag_elevation"
                            )

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .animateItem(
                                        placementSpec = if (isDragging) null else spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                    .graphicsLayer {
                                        translationX = if (isDragging) dragOffsetX else 0f
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = dragScale
                                        scaleY = dragScale
                                        shadowElevation = dragElevation.toPx()
                                        shape = RoundedCornerShape(20.dp)
                                        clip = false
                                    }
                                    .pointerInput(trackKey, isMultiSelectMode) {
                                        if (!isMultiSelectMode) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggingKey = trackKey
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                    didReorderDuringDrag = false
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetX += dragAmount.x
                                                    dragOffsetY += dragAmount.y
                                                    trySwapWithDragged(trackKey)
                                                    updateEdgeAutoScroll(trackKey)
                                                },
                                                onDragEnd = { finishDrag() },
                                                onDragCancel = { finishDrag() }
                                            )
                                        }
                                    }
                                    .then(
                                        if (!isDragging) {
                                            Modifier.bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 20.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .animatedGlassShimmer(enabled = isCurrent && isPlaying && !isDragging, cornerRadius = 20.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        if (draggingKey != null) return@clickable
                                        if (isMultiSelectMode) {
                                            if (isSelected) {
                                                selectedTracks.removeAll { it.uri == track.uri }
                                                if (selectedTracks.isEmpty()) isMultiSelectMode = false
                                            } else {
                                                selectedTracks.add(track)
                                            }
                                        } else {
                                            if (!isCurrent) {
                                                onPlayTrack(track, localTracks)
                                            } else if (!isPlaying) {
                                                onPlayPause?.invoke()
                                            }
                                            onOpenNowPlaying?.invoke()
                                        }
                                    }
                                    .testTag("folder_track_${track.id}"),
                                shape = RoundedCornerShape(20.dp),
                                color = if (isDragging) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
                                } else {
                                    GlassStyle.cardBackground(
                                        isSelected = isSelected,
                                        isHighlighted = isCurrent
                                    )
                                },
                                border = GlassStyle.luminousBorder(
                                    width = when {
                                        isDragging -> 2.dp
                                        isSelected || isCurrent -> 1.5.dp
                                        else -> 1.dp
                                    },
                                    isSelected = isSelected || isDragging,
                                    isHighlighted = isCurrent
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // In multi-select mode, show Checkbox
                                    if (isMultiSelectMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    if (!selectedTracks.any { it.uri == track.uri }) selectedTracks.add(track)
                                                } else {
                                                    selectedTracks.removeAll { it.uri == track.uri }
                                                    if (selectedTracks.isEmpty()) isMultiSelectMode = false
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                    } else {
                                        // Rank number badge (#1, #2, #3...) + Artwork thumbnail
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isCurrent || isDragging)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                            modifier = Modifier.padding(end = 8.dp)
                                        ) {
                                            Text(
                                                text = "#${index + 1}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isCurrent || isDragging)
                                                    MaterialTheme.colorScheme.onPrimary
                                                else
                                                    MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }

                                        TrackArtwork(
                                            track = track,
                                            isPlaying = isCurrent && playbackState?.isPlaying == true,
                                            shape = RoundedCornerShape(10.dp),
                                            iconSize = 18.dp,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }

                                    // Track title & artist
                                    Column(modifier = Modifier.weight(1f)) {
                                        val activeTwin = com.example.ui.theme.LocalTwinColor.current
                                        val titleTwinBrush = remember(activeTwin) {
                                            if (activeTwin.enabled) activeTwin.gradientBrush() else null
                                        }
                                        Text(
                                            text = track.displayTitle,
                                            style = if (titleTwinBrush != null) {
                                                MaterialTheme.typography.bodyMedium.copy(brush = titleTwinBrush)
                                            } else {
                                                MaterialTheme.typography.bodyMedium.copy(
                                                    color = if (isCurrent || isDragging) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            },
                                            fontWeight = if (isCurrent || isDragging) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.displayArtist} • ${track.formattedDuration}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Clean drag grip handle + remove button (replaces up/down arrows)
                                    if (!isMultiSelectMode) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .pointerInput(trackKey) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            draggingKey = trackKey
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                            didReorderDuringDrag = false
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetX += dragAmount.x
                                                            dragOffsetY += dragAmount.y
                                                            trySwapWithDragged(trackKey)
                                                            updateEdgeAutoScroll(trackKey)
                                                        },
                                                        onDragEnd = { finishDrag() },
                                                        onDragCancel = { finishDrag() }
                                                    )
                                                }
                                                .testTag("drag_handle_${track.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DragIndicator,
                                                contentDescription = "Drag to reorder",
                                                tint = if (isDragging) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        // Delete from folder
                                        IconButton(
                                            onClick = {
                                                localTracks = localTracks.filter { it.uri != track.uri }
                                                onRemoveTrack(track.uri.toString())
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Remove from folder",
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.72f),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            // Extra space so user can scroll above mini-player
                            Spacer(modifier = Modifier.height(100.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTracksToFolderDialog(
    allTracks: List<AudioTrack>,
    existingUris: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<AudioTrack>) -> Unit
) {
    val selectedTracks = remember { mutableStateListOf<AudioTrack>() }
    var searchQuery by remember { mutableStateOf("") }

    val availableTracks = remember(allTracks, existingUris) {
        allTracks.filter { !existingUris.contains(it.uri.toString()) }
    }

    val filteredList = remember(availableTracks, searchQuery) {
        if (searchQuery.isBlank()) availableTracks
        else availableTracks.filter {
            it.displayTitle.contains(searchQuery, ignoreCase = true) ||
                    it.displayArtist.contains(searchQuery, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Text("Add Songs to Folder", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search songs...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filteredList.size} available",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        if (selectedTracks.size == filteredList.size) {
                            selectedTracks.clear()
                        } else {
                            selectedTracks.clear()
                            selectedTracks.addAll(filteredList)
                        }
                    }
                ) {
                    Text(if (selectedTracks.size == filteredList.size) "Deselect All" else "Select All")
                }
            }

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching songs" else "All songs are already in this folder",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredList.size) { i ->
                        val track = filteredList[i]
                        val isSelected = selectedTracks.any { it.uri == track.uri }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (isSelected) selectedTracks.removeAll { it.uri == track.uri }
                                    else selectedTracks.add(track)
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (!selectedTracks.any { it.uri == track.uri }) selectedTracks.add(track)
                                    } else {
                                        selectedTracks.removeAll { it.uri == track.uri }
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val pickerTwin = com.example.ui.theme.LocalTwinColor.current
                                val pickerTwinBrush = remember(pickerTwin) {
                                    if (pickerTwin.enabled) pickerTwin.gradientBrush() else null
                                }
                                Text(
                                    text = track.displayTitle,
                                    style = if (pickerTwinBrush != null) {
                                        MaterialTheme.typography.bodyMedium.copy(brush = pickerTwinBrush)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.displayArtist} • ${track.formattedDuration}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(
                    onClick = { onConfirm(selectedTracks.toList()) },
                    enabled = selectedTracks.isNotEmpty()
                ) {
                    Text("Add (${selectedTracks.size})", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FolderFeatureMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    isHighlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowScope = rememberCoroutineScope()
    var isPendingClick by remember { mutableStateOf(false) }
    Surface(
        onClick = {
            if (!isPendingClick) {
                isPendingClick = true
                rowScope.runAfterJiggle(delayMs = 190L) {
                    isPendingClick = false
                    onClick()
                }
            }
        },
        shape = RoundedCornerShape(18.dp),
        color = GlassStyle.cardBackground(isHighlighted = isHighlighted),
        border = GlassStyle.luminousBorder(
            width = if (isHighlighted) 1.4.dp else 1.1.dp,
            isHighlighted = isHighlighted
        ),
        modifier = modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 18.dp)
            .animatedGlassShimmer(enabled = isHighlighted, cornerRadius = 18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isHighlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isHighlighted) Color.White.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isHighlighted) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badgeText != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isHighlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    },
                    border = GlassStyle.luminousBorder(width = 0.8.dp, isHighlighted = isHighlighted)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isHighlighted) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
