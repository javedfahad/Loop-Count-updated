package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import android.widget.Toast
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VoiceChat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioTrack
import com.example.playback.PlaybackState
import com.example.ui.components.MiniPlayerBar
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalTwinColor
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle
import com.example.util.AudioShareHelper
import com.example.util.RecordingAppGroup
import com.example.util.RecordingItem
import com.example.util.RecordingSourceApp
import com.example.util.RecordingsClassifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsScreen(
    tracks: List<AudioTrack>,
    playbackState: PlaybackState,
    onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCloseMiniPlayer: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    userMarkedSongUris: Set<String> = emptySet(),
    onMarkAsSong: (AudioTrack) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appGroups = remember(tracks, userMarkedSongUris) {
        RecordingsClassifier.groupRecordings(tracks, userMarkedSongUris = userMarkedSongUris)
    }
    var selectedAppId by remember { mutableStateOf<String?>(null) }
    val selectedGroup = remember(appGroups, selectedAppId) {
        selectedAppId?.let { id -> appGroups.firstOrNull { it.app.id == id } }
    }

    // Back inside an app view returns to the apps grid; otherwise returns Home
    BackHandler {
        if (selectedGroup != null) {
            selectedAppId = null
        } else {
            onBack()
        }
    }

    val twinColor = LocalTwinColor.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = if (twinColor.enabled) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedGlassBackdrop()
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = selectedGroup?.app?.displayName ?: "Recordings",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedGroup != null) {
                                    "${selectedGroup.totalCount} ${if (selectedGroup.totalCount == 1) "recording" else "recordings"} • Grouped by date"
                                } else {
                                    val total = appGroups.sumOf { it.totalCount }
                                    if (appGroups.isEmpty()) {
                                        "Voice notes & calls by app"
                                    } else {
                                        "${appGroups.size} ${if (appGroups.size == 1) "app" else "apps"} • $total saved"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (selectedGroup != null) selectedAppId = null else onBack()
                            },
                            modifier = Modifier
                                .bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = 20.dp)
                                .testTag("recordings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (selectedGroup != null) "Back to recording apps" else "Back"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 20.dp)
                                .testTag("recordings_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh recordings"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            bottomBar = {
                if (playbackState.currentTrack != null) {
                    Box(modifier = Modifier.navigationBarsPadding()) {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            onClick = onOpenNowPlaying,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onClose = onCloseMiniPlayer
                        )
                    }
                }
            },
            containerColor = Color.Transparent
        ) { padding ->
            AnimatedContent(
                targetState = selectedGroup,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "recordings_level_transition",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) { activeGroup ->
                if (activeGroup == null) {
                    if (appGroups.isEmpty()) {
                        RecordingsEmptyState(
                            onRefresh = onRefresh
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 152.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("recordings_app_grid")
                        ) {
                            items(appGroups, key = { it.app.id }) { group ->
                                RecordingAppCard(
                                    group = group,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    isTwinEnabled = twinColor.enabled,
                                    onClick = {
                                        scope.runAfterJiggle(delayMs = 120L) {
                                            selectedAppId = group.app.id
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    val appTracks = remember(activeGroup) { activeGroup.allTracks }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("recordings_detail_list")
                    ) {
                        item(key = "play_all_header") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    primaryColor.copy(alpha = 0.14f),
                                                    secondaryColor.copy(alpha = if (twinColor.enabled) 0.14f else 0.05f)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(
                                                            primaryColor,
                                                            if (twinColor.enabled) secondaryColor else primaryColor.copy(alpha = 0.72f)
                                                        )
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = appIcon(activeGroup.app),
                                                contentDescription = activeGroup.app.displayName,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = activeGroup.app.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Original names • ${activeGroup.dateSections.size} ${if (activeGroup.dateSections.size == 1) "date" else "dates"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            appTracks.firstOrNull()?.let { first ->
                                                onPlayTrack(first, appTracks)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primaryColor,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 14.dp)
                                            .testTag("recordings_play_all_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Play All",
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        activeGroup.dateSections.forEach { section ->
                            item(key = "date_${activeGroup.app.id}_${section.label}") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = primaryColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = section.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryColor
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (twinColor.enabled) {
                                            secondaryColor.copy(alpha = 0.2f)
                                        } else {
                                            primaryColor.copy(alpha = 0.14f)
                                        }
                                    ) {
                                        Text(
                                            text = section.items.size.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (twinColor.enabled) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                primaryColor
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            items(
                                items = section.items,
                                key = { "${activeGroup.app.id}_${it.track.id}_${it.track.uri}" },
                                contentType = { "recording_track" }
                            ) { item ->
                                val isCurrent = playbackState.currentTrack?.uri == item.track.uri
                                RecordingTrackCard(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && playbackState.isPlaying,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    isTwinEnabled = twinColor.enabled,
                                    onPlay = { onPlayTrack(item.track, appTracks) },
                                    onMoveToSongs = {
                                        onMarkAsSong(item.track)
                                        Toast.makeText(
                                            context,
                                            "Moved \"${item.track.displayTitle}\" to Songs",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onShare = { AudioShareHelper.shareTracks(context, listOf(item.track)) }
                                )
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingAppCard(
    group: RecordingAppGroup,
    primaryColor: Color,
    secondaryColor: Color,
    isTwinEnabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 22.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("recording_app_card_${group.app.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.12f),
                            if (isTwinEnabled) secondaryColor.copy(alpha = 0.10f) else Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    primaryColor,
                                    if (isTwinEnabled) secondaryColor else primaryColor.copy(alpha = 0.68f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = appIcon(group.app),
                        contentDescription = group.app.displayName,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = primaryColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = group.totalCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = group.app.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${group.totalCount} ${if (group.totalCount == 1) "recording" else "recordings"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Latest: ${group.latestDateLabel}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isTwinEnabled) secondaryColor else primaryColor.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecordingTrackCard(
    item: RecordingItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    isTwinEnabled: Boolean,
    onPlay: () -> Unit,
    onMoveToSongs: () -> Unit,
    onShare: () -> Unit
) {
    val timeText = remember(item.timestampMs) { RecordingsClassifier.formatTime(item.timestampMs) }
    val metaParts = remember(timeText, item.track.formattedDuration, item.track.folderName) {
        buildList {
            if (timeText.isNotEmpty()) add(timeText)
            add(item.track.formattedDuration)
            if (item.track.folderName.isNotBlank()) add(item.track.folderName)
        }.joinToString(" • ")
    }
    val rowBrush = remember(isCurrent, primaryColor, secondaryColor, isTwinEnabled) {
        if (isCurrent) {
            Brush.horizontalGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.16f),
                    if (isTwinEnabled) secondaryColor.copy(alpha = 0.14f) else Color.Transparent
                )
            )
        } else {
            Brush.horizontalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = if (isCurrent) 1.3.dp else 1.dp, isHighlighted = isCurrent),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 18.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .testTag("recording_track_card_${item.track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowBrush)
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) primaryColor else primaryColor.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Playing" else "Play recording",
                    tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary else primaryColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                val activeTwin = com.example.ui.theme.LocalTwinColor.current
                val titleTwinBrush = remember(activeTwin) {
                    if (activeTwin.enabled) activeTwin.gradientBrush() else null
                }
                Text(
                    text = item.track.displayTitle,
                    style = if (titleTwinBrush != null) {
                        MaterialTheme.typography.bodyMedium.copy(brush = titleTwinBrush)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(
                            color = if (isCurrent) primaryColor else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = metaParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onMoveToSongs,
                modifier = Modifier.testTag("recording_move_to_songs_btn_${item.track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = "Move to Songs",
                    tint = primaryColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onShare,
                modifier = Modifier.testTag("recording_share_btn_${item.track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share recording",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun RecordingsEmptyState(
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = GlassStyle.cardBackground(),
            border = GlassStyle.luminousBorder(width = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "No recordings found",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "No recordings detected yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Voice notes and call recordings saved in accessible folders (WhatsApp, Telegram, imo, Voice Recorder, Call Recordings) will automatically appear here grouped by app and date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 14.dp)
                        .testTag("recordings_empty_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Scan Again", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun appIcon(app: RecordingSourceApp): ImageVector = when (app) {
    RecordingSourceApp.WHATSAPP, RecordingSourceApp.WHATSAPP_BUSINESS -> Icons.AutoMirrored.Filled.Chat
    RecordingSourceApp.TELEGRAM -> Icons.AutoMirrored.Filled.Send
    RecordingSourceApp.IMO -> Icons.Default.VoiceChat
    RecordingSourceApp.CALL_RECORDER -> Icons.Default.Call
    RecordingSourceApp.VOICE_RECORDER -> Icons.Default.Mic
    RecordingSourceApp.DISCORD -> Icons.Default.HeadsetMic
    else -> Icons.Default.GraphicEq
}
