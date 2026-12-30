package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.AudioTrack
import com.example.playback.AudioPlayerManager
import com.example.playback.PlaybackState
import com.example.ui.dialogs.RepeatCountDialog
import com.example.ui.dialogs.RingtoneDialog
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalTouchEffect
import com.example.ui.theme.SunsetPink
import com.example.ui.theme.TouchEffectMode
import com.example.ui.theme.animatedGlassShimmer
import com.example.ui.theme.bouncyGlassTouch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    playerManager: AudioPlayerManager,
    isDualListenConnected: Boolean = false,
    onOpenDualListen: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler {
        onBack()
    }

    val context = LocalContext.current
    val track = playbackState.currentTrack
    val isPlaying = playbackState.isPlaying
    val currentPos = playbackState.currentPositionMs
    val totalDuration = if (playbackState.durationMs > 0) playbackState.durationMs else (track?.durationMs ?: 0L)

    var showRepeatDialog by remember { mutableStateOf(false) }
    var showRingtoneDialog by remember { mutableStateOf(false) }

    // User sliding progress state
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragValue by remember { mutableFloatStateOf(0f) }

    val sliderProgress = if (isDraggingSlider) {
        sliderDragValue
    } else {
        if (totalDuration > 0) (currentPos.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f) else 0f
    }

    val displayPosMs = if (isDraggingSlider) {
        (sliderDragValue * totalDuration).toLong()
    } else {
        currentPos
    }

    if (showRepeatDialog) {
        RepeatCountDialog(
            initialCount = playbackState.repeatCountTotal,
            initialStopAfterFinish = playbackState.stopAfterFinish,
            onDismiss = { showRepeatDialog = false },
            onStartRepeat = { count, stopAfter ->
                playerManager.setRepeatCount(count, stopAfter)
                showRepeatDialog = false
            }
        )
    }

    if (showRingtoneDialog && track != null) {
        RingtoneDialog(
            track = track,
            onDismiss = { showRingtoneDialog = false },
            onRingtoneSetSuccess = {
                showRingtoneDialog = false
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("now_playing_screen")
    ) {
        AnimatedGlassBackdrop(intensity = 0.85f)

        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isTwoPane = screenWidth >= 600.dp || (screenWidth > screenHeight && screenWidth > 500.dp)

        val heightScale = (screenHeight / 760.dp).coerceIn(0.75f, 1.12f)
        val widthScale = (screenWidth / 390.dp).coerceIn(0.82f, 1.20f)
        val scale = kotlin.math.min(heightScale, widthScale)

        // Normal, balanced middle artwork size (155dp - 192dp) — never oversized
        val targetArtWidth = screenWidth * 0.48f
        val targetArtHeight = screenHeight * 0.24f
        val computedArtSize: Dp = min(targetArtWidth, targetArtHeight)
        val artSize = computedArtSize.coerceIn(148.dp, 192.dp)

        val horizontalPadding = (20.dp * widthScale).coerceIn(16.dp, 28.dp)

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Clean Top Bar with glass back button, NOW PLAYING badge, and Dual Listen button
            TopBar(
                onBack = onBack,
                isDualListenConnected = isDualListenConnected,
                onOpenDualListen = onOpenDualListen,
                scale = scale,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 6.dp * scale)
            )

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = 6.dp * scale),
                    horizontalArrangement = Arrangement.spacedBy(24.dp * scale),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AlbumArtCard(
                            track = track,
                            isPlaying = isPlaying,
                            size = min(artSize * 1.1f, screenHeight * 0.55f),
                            scale = scale
                        )

                        Spacer(modifier = Modifier.height(16.dp * scale))

                        SongTitleArtistBlock(
                            title = track?.displayTitle ?: "No Track Playing",
                            artist = track?.displayArtist ?: "Tuny Music",
                            scale = scale
                        )

                        if (playbackState.isMagicRemixActive) {
                            Spacer(modifier = Modifier.height(8.dp * scale))
                            MagicRemixBadge(
                                remainingSeconds = playbackState.magicSliceRemainingSeconds,
                                onStop = { playerManager.stopMagicRemix() },
                                scale = scale
                            )
                        } else if (playbackState.isFolderLoopActive) {
                            Spacer(modifier = Modifier.height(8.dp * scale))
                            UniversalFolderLoopBadge(
                                label = playbackState.folderLoopShortLabel,
                                isOneByOne = playbackState.folderLoopMode == com.example.playback.FolderLoopMode.ONE_BY_ONE,
                                onStop = {
                                    playerManager.cancelUniversalFolderLoop()
                                    Toast.makeText(context, "Folder loop stopped", Toast.LENGTH_SHORT).show()
                                },
                                scale = scale
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val isShuffleAllowed = playbackState.folderLoopMode != com.example.playback.FolderLoopMode.ONE_BY_ONE
                        RingtoneShufflePill(
                            isShuffle = playbackState.isShuffle && isShuffleAllowed,
                            isShuffleAllowed = isShuffleAllowed,
                            onToggleShuffle = {
                                if (!isShuffleAllowed) {
                                    Toast.makeText(
                                        context,
                                        "Shuffle is not available in One-by-One Loop",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else if (playerManager.toggleShuffle()) {
                                    val isNowShuffle = !playbackState.isShuffle
                                    Toast.makeText(
                                        context,
                                        if (isNowShuffle) "Shuffle ON" else "Shuffle OFF",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onOpenRingtone = {
                                if (track != null) {
                                    showRingtoneDialog = true
                                } else {
                                    Toast.makeText(context, "No track selected", Toast.LENGTH_SHORT).show()
                                }
                            },
                            scale = scale,
                            modifier = Modifier.widthIn(max = 420.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp * scale))

                        SpeedPill(
                            currentSpeed = playbackState.playbackSpeed,
                            onSelectSpeed = { speed ->
                                playerManager.setPlaybackSpeed(speed)
                            },
                            scale = scale,
                            modifier = Modifier.widthIn(max = 280.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp * scale))

                        RepeatCard(
                            playbackState = playbackState,
                            onClick = { showRepeatDialog = true },
                            scale = scale,
                            modifier = Modifier.widthIn(max = 440.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp * scale))

                        CustomSeekbar(
                            progress = sliderProgress,
                            currentPosMs = displayPosMs,
                            totalDurationMs = totalDuration,
                            onSeekProgress = {
                                isDraggingSlider = true
                                sliderDragValue = it
                            },
                            onSeekFinished = {
                                val targetMs = (sliderDragValue * totalDuration).toLong()
                                playerManager.seekTo(targetMs)
                                isDraggingSlider = false
                            },
                            scale = scale,
                            modifier = Modifier.widthIn(max = 440.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp * scale))

                        CurvedControlsRow(
                            isPlaying = isPlaying,
                            onReplay10 = { playerManager.seekBackward10() },
                            onPrevious = { playerManager.previous() },
                            onTogglePlayPause = { playerManager.togglePlayPause() },
                            onNext = { playerManager.next() },
                            onForward10 = { playerManager.seekForward10() },
                            scale = scale,
                            modifier = Modifier.widthIn(max = 440.dp)
                        )
                    }
                }
            } else {
                // Single-screen portrait layout: well-proportioned and centered
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Upper section: Normal-sized Album Art + Song Title & Artist
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Spacer(modifier = Modifier.height(6.dp * scale))

                        AlbumArtCard(
                            track = track,
                            isPlaying = isPlaying,
                            size = artSize,
                            scale = scale
                        )

                        Spacer(modifier = Modifier.height(16.dp * scale))

                        SongTitleArtistBlock(
                            title = track?.displayTitle ?: "No Track Playing",
                            artist = track?.displayArtist ?: "Tuny Music",
                            scale = scale
                        )

                        if (playbackState.isMagicRemixActive) {
                            Spacer(modifier = Modifier.height(8.dp * scale))
                            MagicRemixBadge(
                                remainingSeconds = playbackState.magicSliceRemainingSeconds,
                                onStop = { playerManager.stopMagicRemix() },
                                scale = scale
                            )
                        } else if (playbackState.isFolderLoopActive) {
                            Spacer(modifier = Modifier.height(8.dp * scale))
                            UniversalFolderLoopBadge(
                                label = playbackState.folderLoopShortLabel,
                                isOneByOne = playbackState.folderLoopMode == com.example.playback.FolderLoopMode.ONE_BY_ONE,
                                onStop = {
                                    playerManager.cancelUniversalFolderLoop()
                                    Toast.makeText(context, "Folder loop stopped", Toast.LENGTH_SHORT).show()
                                },
                                scale = scale
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp * scale))

                    // Middle section: Frosted Glass Pills & Repeat Count Card
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp * scale),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isShuffleAllowed = playbackState.folderLoopMode != com.example.playback.FolderLoopMode.ONE_BY_ONE
                        RingtoneShufflePill(
                            isShuffle = playbackState.isShuffle && isShuffleAllowed,
                            isShuffleAllowed = isShuffleAllowed,
                            onToggleShuffle = {
                                if (!isShuffleAllowed) {
                                    Toast.makeText(
                                        context,
                                        "Shuffle is not available in One-by-One Loop",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else if (playerManager.toggleShuffle()) {
                                    val isNowShuffle = !playbackState.isShuffle
                                    Toast.makeText(
                                        context,
                                        if (isNowShuffle) "Shuffle ON" else "Shuffle OFF",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onOpenRingtone = {
                                if (track != null) {
                                    showRingtoneDialog = true
                                } else {
                                    Toast.makeText(context, "No track selected", Toast.LENGTH_SHORT).show()
                                }
                            },
                            scale = scale,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp)
                        )

                        SpeedPill(
                            currentSpeed = playbackState.playbackSpeed,
                            onSelectSpeed = { speed ->
                                playerManager.setPlaybackSpeed(speed)
                            },
                            scale = scale,
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .widthIn(max = 260.dp)
                        )

                        RepeatCard(
                            playbackState = playbackState,
                            onClick = { showRepeatDialog = true },
                            scale = scale,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp * scale))

                    // Bottom section: Seekbar + Curved Transport Controls Dock
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp * scale),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp * scale)
                    ) {
                        CustomSeekbar(
                            progress = sliderProgress,
                            currentPosMs = displayPosMs,
                            totalDurationMs = totalDuration,
                            onSeekProgress = {
                                isDraggingSlider = true
                                sliderDragValue = it
                            },
                            onSeekFinished = {
                                val targetMs = (sliderDragValue * totalDuration).toLong()
                                playerManager.seekTo(targetMs)
                                isDraggingSlider = false
                            },
                            scale = scale,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                        )

                        CurvedControlsRow(
                            isPlaying = isPlaying,
                            onReplay10 = { playerManager.seekBackward10() },
                            onPrevious = { playerManager.previous() },
                            onTogglePlayPause = { playerManager.togglePlayPause() },
                            onNext = { playerManager.next() },
                            onForward10 = { playerManager.seekForward10() },
                            scale = scale,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                        )
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 1. Top Bar
// -----------------------------------------------------------------------------
@Composable
private fun TopBar(
    onBack: () -> Unit,
    isDualListenConnected: Boolean,
    onOpenDualListen: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val btnSize = (42.dp * scale).coerceIn(38.dp, 46.dp)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = GlassStyle.cardBackground(),
            border = GlassStyle.luminousBorder(width = 1.dp),
            modifier = Modifier
                .size(btnSize)
                .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 22.dp)
                .testTag("now_playing_back")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Dismiss Now Playing",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size((24.dp * scale).coerceIn(20.dp, 28.dp))
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = GlassStyle.cardBackground(),
            border = GlassStyle.luminousBorder(width = 1.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Equalizer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "NOW PLAYING",
                    fontSize = ((11f * scale).coerceIn(10f, 12.5f)).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        IconButton(
            onClick = onOpenDualListen,
            modifier = Modifier.testTag("now_playing_dual_listen_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = GlassStyle.cardBackground(),
                    border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = isDualListenConnected),
                    modifier = Modifier.size(btnSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Dual Listen",
                            tint = if (isDualListenConnected) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size((20.dp * scale).coerceIn(18.dp, 22.dp))
                        )
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 2. Album Art Card (Compact, Normal Size, Rich Unwashed Gradient)
// -----------------------------------------------------------------------------
@Composable
private fun AlbumArtCard(
    track: AudioTrack?,
    isPlaying: Boolean,
    size: Dp,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cornerRadius = (28.dp * scale).coerceIn(22.dp, 32.dp)
    val effectMode = LocalTouchEffect.current

    val imageUri = remember(track?.id, track?.albumId) { track?.albumArtUri }
    var isUriImageLoaded by remember(track?.uri, imageUri) { mutableStateOf(false) }
    var uriImageFailed by remember(track?.uri, imageUri) { mutableStateOf(false) }
    var fallbackArtwork by remember(track?.uri) { mutableStateOf<Any?>(null) }
    var isEmbeddedLoaded by remember(track?.uri) { mutableStateOf(false) }

    // Fallback to MediaProvider thumbnail or confirmed embedded cover art without JNI error spam
    LaunchedEffect(track?.uri, imageUri, uriImageFailed) {
        val trackUri = track?.uri
        if (trackUri != null && (imageUri == null || uriImageFailed)) {
            fallbackArtwork = withContext(Dispatchers.IO) {
                com.example.ui.components.loadFallbackArtwork(context, trackUri)
            }
        }
    }

    val hasArtwork = isUriImageLoaded || isEmbeddedLoaded

    val pausedScale = when (effectMode) {
        TouchEffectMode.STATIC -> 1.0f
        TouchEffectMode.GLOW -> 0.985f
        TouchEffectMode.FROST, TouchEffectMode.ICE -> 0.965f
        TouchEffectMode.SNAP -> 0.955f
        TouchEffectMode.CRACK -> 0.945f
        TouchEffectMode.PULSE, TouchEffectMode.JIGGLE -> 0.95f
    }
    val playingScaleSpec = when (effectMode) {
        TouchEffectMode.JIGGLE -> spring<Float>(dampingRatio = 0.42f, stiffness = 300f)
        TouchEffectMode.PULSE -> spring<Float>(dampingRatio = 0.58f, stiffness = 240f)
        TouchEffectMode.SNAP -> spring<Float>(dampingRatio = 0.52f, stiffness = 780f)
        TouchEffectMode.ICE -> spring<Float>(dampingRatio = 0.72f, stiffness = 340f)
        TouchEffectMode.FROST -> spring<Float>(dampingRatio = 0.84f, stiffness = 220f)
        TouchEffectMode.CRACK -> spring<Float>(dampingRatio = 0.46f, stiffness = 680f)
        TouchEffectMode.GLOW, TouchEffectMode.STATIC -> spring<Float>(dampingRatio = 0.88f, stiffness = 260f)
    }

    val playingScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else pausedScale,
        animationSpec = playingScaleSpec,
        label = "art_playing_bounce"
    )

    val ringTarget = when (effectMode) {
        TouchEffectMode.PULSE -> 1.08f
        TouchEffectMode.JIGGLE -> 1.06f
        TouchEffectMode.GLOW -> 1.045f
        TouchEffectMode.FROST -> 1.04f
        TouchEffectMode.ICE -> 1.03f
        TouchEffectMode.SNAP -> 1.035f
        TouchEffectMode.CRACK -> 1.025f
        TouchEffectMode.STATIC -> 1.0f
    }
    val ringDurationMs = when (effectMode) {
        TouchEffectMode.PULSE -> 1900
        TouchEffectMode.SNAP -> 1500
        TouchEffectMode.FROST -> 2800
        TouchEffectMode.ICE -> 2600
        TouchEffectMode.GLOW -> 2400
        else -> 2200
    }
    val infiniteTransition = rememberInfiniteTransition(label = "art_ring_pulse")
    val ringPulse by infiniteTransition.animateFloat(
        initialValue = if (effectMode == TouchEffectMode.STATIC) 1f else 0.95f,
        targetValue = ringTarget,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ringDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )
    val activeRingPulse = if (isPlaying && effectMode.isAnimated) ringPulse else 1f

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    // Deep rich mid-tone so the artwork card NEVER fades into white in Light Mode
    val deepStudioMid = Color(0xFF3B1D70)

    Box(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = playingScale
                scaleY = playingScale
            }
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(cornerRadius),
                spotColor = primaryColor.copy(alpha = 0.45f)
            )
            .bouncyGlassTouch(scaleDown = 0.91f, cornerRadius = cornerRadius)
            .animatedGlassShimmer(enabled = isPlaying, cornerRadius = cornerRadius)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        primaryColor,
                        deepStudioMid,
                        tertiaryColor.copy(alpha = 0.92f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset.Infinite
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.18f)
                    )
                ),
                shape = RoundedCornerShape(cornerRadius)
            )
            .testTag("now_playing_artwork"),
        contentAlignment = Alignment.Center
    ) {
        // 1. Song cover image from MediaStore album art URI
        if (imageUri != null && !uriImageFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageUri)
                    .crossfade(true)
                    .size(768)
                    .allowHardware(true)
                    .build(),
                contentDescription = track?.displayTitle ?: "Album Art",
                contentScale = ContentScale.Crop,
                onSuccess = {
                    isUriImageLoaded = true
                    uriImageFailed = false
                },
                onError = {
                    isUriImageLoaded = false
                    uriImageFailed = true
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Fallback embedded / MediaProvider cover art inside the audio file itself
        if (!isUriImageLoaded && fallbackArtwork != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(fallbackArtwork)
                    .crossfade(true)
                    .size(768)
                    .allowHardware(true)
                    .build(),
                contentDescription = track?.displayTitle ?: "Album Art",
                contentScale = ContentScale.Crop,
                onSuccess = { isEmbeddedLoaded = true },
                onError = { isEmbeddedLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Same pulsing concentric ring effect over artwork (softened slightly when showing a real image)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerOffset = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = (this.size.width / 2f) * 0.84f * activeRingPulse
            val alphaScale = if (hasArtwork) 0.55f else 1f

            drawCircle(
                color = Color.White.copy(alpha = 0.16f * alphaScale),
                radius = maxRadius,
                center = centerOffset,
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f * alphaScale),
                radius = maxRadius * 0.72f,
                center = centerOffset,
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f * alphaScale),
                radius = maxRadius * 0.48f,
                center = centerOffset,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // 4. Center music-note / equalizer logo ONLY when the song has no cover image
        if (!hasArtwork) {
            val circleSize = (64.dp * scale).coerceIn(52.dp, 74.dp)
            Box(
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.20f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Equalizer else Icons.Default.MusicNote,
                    contentDescription = track?.displayTitle ?: "Music Art",
                    tint = Color.White,
                    modifier = Modifier.size(circleSize * 0.52f)
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 3. Song Title & Artist Block
// -----------------------------------------------------------------------------
@Composable
private fun SongTitleArtistBlock(
    title: String,
    artist: String,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val activeTwin = com.example.ui.theme.LocalTwinColor.current
        Text(
            text = title,
            style = if (activeTwin.enabled) {
                MaterialTheme.typography.titleLarge.copy(brush = activeTwin.gradientBrush())
            } else {
                MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onBackground)
            },
            fontWeight = FontWeight.Bold,
            fontSize = ((20f * scale).coerceIn(17.5f, 23f)).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("now_playing_title")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = artist,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = ((13.5f * scale).coerceIn(12f, 15f)).sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("now_playing_artist")
        )
    }
}

// -----------------------------------------------------------------------------
// 4. One Rounded Glass Pill with Two Buttons: Ringtone | Shuffle
// -----------------------------------------------------------------------------
@Composable
private fun RingtoneShufflePill(
    isShuffle: Boolean,
    isShuffleAllowed: Boolean = true,
    onToggleShuffle: () -> Unit,
    onOpenRingtone: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val pillHeight = (44.dp * scale).coerceIn(40.dp, 48.dp)
    val corner = (22.dp * scale).coerceIn(20.dp, 24.dp)

    Surface(
        shape = RoundedCornerShape(corner),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.2.dp),
        shadowElevation = 2.dp,
        modifier = modifier.height(pillHeight)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PressableRow(
                onClick = onOpenRingtone,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("now_playing_ringtone_capsule")
            ) {
                Icon(
                    imageVector = Icons.Default.RingVolume,
                    contentDescription = "Set Ringtone",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size((17.dp * scale).coerceIn(15.dp, 19.dp))
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "Ringtone",
                    fontSize = ((13f * scale).coerceIn(11.5f, 14.5f)).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight(0.58f)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.32f))
            )

            PressableRow(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (isShuffle && isShuffleAllowed) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else Color.Transparent
                    )
                    .testTag("now_playing_shuffle_capsule")
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = when {
                        !isShuffleAllowed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        isShuffle -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size((17.dp * scale).coerceIn(15.dp, 19.dp))
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = when {
                        !isShuffleAllowed -> "Shuffle Off"
                        isShuffle -> "Shuffle ON"
                        else -> "Shuffle"
                    },
                    fontSize = ((13f * scale).coerceIn(11.5f, 14.5f)).sp,
                    fontWeight = if (isShuffle && isShuffleAllowed) FontWeight.Bold else FontWeight.SemiBold,
                    color = when {
                        !isShuffleAllowed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        isShuffle -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 5. Small Frosted Glass Pill with Speed Options: 2x 3x 4x
// -----------------------------------------------------------------------------
@Composable
private fun SpeedPill(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val speedOptions = listOf(2.0f, 3.0f, 4.0f)
    val pillHeight = (38.dp * scale).coerceIn(34.dp, 42.dp)
    val corner = (19.dp * scale).coerceIn(17.dp, 21.dp)

    Surface(
        shape = RoundedCornerShape(corner),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.2.dp),
        shadowElevation = 2.dp,
        modifier = modifier.height(pillHeight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            speedOptions.forEach { speed ->
                val isSelected = (currentSpeed == speed)
                val label = "${speed.toInt()}x"

                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = spring(),
                    label = "speed_press"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = corner)
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(RoundedCornerShape(corner))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.Transparent
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            onSelectSpeed(speed)
                        }
                        .testTag("speed_chip_$label"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = ((12.5f * scale).coerceIn(11.5f, 14f)).sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 6. Repeat Count Glass Card
// -----------------------------------------------------------------------------
@Composable
private fun RepeatCard(
    playbackState: PlaybackState,
    onClick: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val corner = (20.dp * scale).coerceIn(16.dp, 22.dp)
    val circleSize = (40.dp * scale).coerceIn(34.dp, 44.dp)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(),
        label = "repeat_card_press"
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = GlassStyle.cardBackground(isHighlighted = playbackState.isRepeatActive),
        border = GlassStyle.luminousBorder(
            width = if (playbackState.isRepeatActive) 1.5.dp else 1.2.dp,
            isHighlighted = playbackState.isRepeatActive
        ),
        shadowElevation = 2.dp,
        modifier = modifier
            .bouncyGlassTouch(scaleDown = 0.91f, cornerRadius = corner)
            .animatedGlassShimmer(enabled = playbackState.isRepeatActive, cornerRadius = corner)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(corner))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() }
            .testTag("now_playing_repeat_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = (14.dp * scale).coerceIn(12.dp, 18.dp),
                    vertical = (10.dp * scale).coerceIn(8.dp, 13.dp)
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(
                        if (playbackState.isRepeatActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playbackState.repeatCountTotal == 1) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(circleSize * 0.52f)
                )
            }

            Spacer(modifier = Modifier.width((12.dp * scale).coerceIn(8.dp, 14.dp)))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REPEAT COUNT",
                    fontSize = ((10.5f * scale).coerceIn(9.5f, 12f)).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        !playbackState.isRepeatActive -> "Off"
                        playbackState.isInfiniteRepeat -> "Infinite (∞)"
                        playbackState.repeatCountTotal == 1 -> "1 Time (Rem: ${playbackState.remainingCount})"
                        else -> "${playbackState.repeatCountTotal} Times (Rem: ${playbackState.remainingCount})"
                    },
                    fontSize = ((13f * scale).coerceIn(11.5f, 14.5f)).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (playbackState.isRepeatActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Text(
                    text = if (playbackState.isRepeatActive) "Change" else "Set repeat",
                    fontSize = ((11.5f * scale).coerceIn(10.5f, 12.5f)).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 7. Custom Seekbar (High-Contrast Track in Both Light & Dark Mode)
// -----------------------------------------------------------------------------
@Composable
private fun CustomSeekbar(
    progress: Float,
    currentPosMs: Long,
    totalDurationMs: Long,
    onSeekProgress: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val activeTrackColor = MaterialTheme.colorScheme.primary
    // High-contrast inactive track so the full bar is clearly visible in Light & Dark modes
    val inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val thumbColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier.testTag("now_playing_slider")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((28.dp * scale).coerceIn(24.dp, 32.dp))
                .pointerInput(totalDurationMs) {
                    detectTapGestures { offset ->
                        val newProgress = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeekProgress(newProgress)
                        onSeekFinished()
                    }
                }
                .pointerInput(totalDurationMs) {
                    detectDragGestures(
                        onDrag = { change, _ ->
                            change.consume()
                            val newProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                            onSeekProgress(newProgress)
                        },
                        onDragEnd = {
                            onSeekFinished()
                        },
                        onDragCancel = {
                            onSeekFinished()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((18.dp * scale).coerceIn(16.dp, 22.dp))
            ) {
                val trackHeight = 4.dp.toPx()
                val centerY = size.height / 2f
                val clampedProgress = progress.coerceIn(0f, 1f)
                val thumbX = clampedProgress * size.width

                drawRoundRect(
                    color = inactiveTrackColor,
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                )

                if (thumbX > 0f) {
                    drawRoundRect(
                        color = activeTrackColor,
                        topLeft = Offset(0f, centerY - trackHeight / 2f),
                        size = Size(thumbX, trackHeight),
                        cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                    )
                }

                // Glowing circular thumb with inner white core
                val outerRadius = 7.dp.toPx()
                drawCircle(
                    color = thumbColor.copy(alpha = 0.25f),
                    radius = outerRadius * 1.45f,
                    center = Offset(thumbX, centerY)
                )
                drawCircle(
                    color = thumbColor,
                    radius = outerRadius,
                    center = Offset(thumbX, centerY)
                )
                drawCircle(
                    color = Color.White,
                    radius = outerRadius * 0.42f,
                    center = Offset(thumbX, centerY)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = AudioTrack.formatDuration(currentPosMs),
                fontSize = ((12f * scale).coerceIn(11f, 13.5f)).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = AudioTrack.formatDuration(totalDurationMs),
                fontSize = ((12f * scale).coerceIn(11f, 13.5f)).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 8. Frosted Glass Controls Row
// -----------------------------------------------------------------------------
@Composable
private fun CurvedControlsRow(
    isPlaying: Boolean,
    onReplay10: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onForward10: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val corner = (24.dp * scale).coerceIn(20.dp, 28.dp)

    Surface(
        shape = RoundedCornerShape(corner),
        color = GlassStyle.floatingBarBackground(),
        border = GlassStyle.luminousBorder(width = 1.2.dp, isHighlighted = isPlaying),
        shadowElevation = 6.dp,
        modifier = modifier.testTag("now_playing_curved_controls")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = (12.dp * scale).coerceIn(8.dp, 16.dp),
                    vertical = (8.dp * scale).coerceIn(6.dp, 12.dp)
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControlIconButton(
                onClick = onReplay10,
                icon = Icons.Default.FastRewind,
                contentDescription = "Rewind 10 seconds",
                iconSize = (22.dp * scale).coerceIn(20.dp, 26.dp),
                buttonSize = (42.dp * scale).coerceIn(38.dp, 46.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                testTag = "now_playing_rewind10"
            )

            ControlIconButton(
                onClick = onPrevious,
                icon = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                iconSize = (28.dp * scale).coerceIn(24.dp, 32.dp),
                buttonSize = (44.dp * scale).coerceIn(40.dp, 48.dp),
                tint = MaterialTheme.colorScheme.onSurface,
                testTag = "now_playing_prev"
            )

            val playButtonSize = (58.dp * scale).coerceIn(52.dp, 64.dp)
            val playInteractionSource = remember { MutableInteractionSource() }
            val isPlayPressed by playInteractionSource.collectIsPressedAsState()
            val playPressScale by animateFloatAsState(
                targetValue = if (isPlayPressed) 0.92f else 1f,
                animationSpec = spring(),
                label = "play_press"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(playButtonSize + 8.dp)
                    .graphicsLayer {
                        scaleX = playPressScale
                        scaleY = playPressScale
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            spotColor = MaterialTheme.colorScheme.primary
                        )
                        .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = playButtonSize / 2)
                        .clip(CircleShape)
                        .background(GlassStyle.accentBrush())
                        .clickable(
                            interactionSource = playInteractionSource,
                            indication = null
                        ) { onTogglePlayPause() }
                        .testTag("now_playing_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(playButtonSize * 0.56f)
                    )
                }
            }

            ControlIconButton(
                onClick = onNext,
                icon = Icons.Default.SkipNext,
                contentDescription = "Next",
                iconSize = (28.dp * scale).coerceIn(24.dp, 32.dp),
                buttonSize = (44.dp * scale).coerceIn(40.dp, 48.dp),
                tint = MaterialTheme.colorScheme.onSurface,
                testTag = "now_playing_next"
            )

            ControlIconButton(
                onClick = onForward10,
                icon = Icons.Default.FastForward,
                contentDescription = "Forward 10 seconds",
                iconSize = (22.dp * scale).coerceIn(20.dp, 26.dp),
                buttonSize = (42.dp * scale).coerceIn(38.dp, 46.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                testTag = "now_playing_forward10"
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Helper UI Components
// -----------------------------------------------------------------------------
@Composable
private fun ControlIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    iconSize: Dp,
    buttonSize: Dp,
    tint: Color,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(),
        label = "ctrl_press"
    )

    Box(
        modifier = Modifier
            .size(buttonSize)
            .bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = buttonSize / 2)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PressableRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(),
        label = "pill_press"
    )

    Row(
        modifier = modifier
            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 20.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        content()
    }
}

@Composable
private fun MagicRemixBadge(
    remainingSeconds: Int,
    onStop: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = SunsetPink.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, SunsetPink.copy(alpha = 0.4f)),
        modifier = modifier
            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 16.dp)
            .clickable { onStop() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp * scale, vertical = 4.dp * scale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = SunsetPink,
                modifier = Modifier.size(13.dp * scale)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "✨ Magic Remix (${remainingSeconds}s) • Stop",
                fontSize = ((11f * scale).coerceIn(10f, 12f)).sp,
                fontWeight = FontWeight.SemiBold,
                color = SunsetPink
            )
        }
    }
}

@Composable
private fun UniversalFolderLoopBadge(
    label: String,
    isOneByOne: Boolean,
    onStop: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 16.dp)
            .clickable { onStop() }
            .testTag("now_playing_folder_loop_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp * scale, vertical = 5.dp * scale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isOneByOne) Icons.Default.RepeatOne else Icons.Default.Repeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp * scale)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$label • Stop",
                fontSize = ((11f * scale).coerceIn(10f, 12f)).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
