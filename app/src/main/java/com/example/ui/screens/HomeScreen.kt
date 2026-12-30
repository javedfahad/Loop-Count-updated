package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.app.Activity
import java.util.Locale
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Menu
// DISABLED (Voice Commands removed)
// import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioTrack
import com.example.model.UserFolder
import com.example.playback.AudioPlayerManager
import com.example.playback.FolderLoopMode
import com.example.playback.PlaybackState
import com.example.ui.components.FancySelectionBottomBar
import com.example.ui.components.FolderItemCard
import com.example.ui.components.LiquidRubberTabSwitcher
import com.example.ui.components.LoopifyLogo
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TrackItemCard
import com.example.ui.dialogs.FolderOptionsDialog
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import com.example.ui.dialogs.DualListenLaunchAction
import com.example.ui.dialogs.RepeatCountDialog
import com.example.ui.dialogs.TrackOptionsDialog
// DISABLED (Voice Commands removed)
// import com.example.ui.dialogs.VoiceFolderLoopChoiceDialog
// import com.example.ui.dialogs.VoiceListenDialog
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalAccentColor
import com.example.ui.theme.LocalTouchEffect
import com.example.ui.theme.LocalTwinColor
import com.example.ui.theme.ThemeAccent
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TouchEffectMode
import com.example.ui.theme.TwinColorConfig
import com.example.ui.theme.animatedGlassShimmer
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.rubberCardJiggle
import com.example.ui.theme.runAfterJiggle
import com.example.util.AudioShareHelper
// DISABLED (Voice Commands removed)
// import com.example.util.OfflineVoiceEngine
// import com.example.util.VoiceColorTarget
// import com.example.util.VoiceCommand
// import com.example.util.VoiceCommandParser
// import com.example.util.VoiceDualListenAction
// import com.example.util.VoiceEffectTarget
// import com.example.util.VoiceNavDestination
// import com.example.util.VoicePendingStep
// import com.example.util.VoicePlaybackAction
// import com.example.util.VoiceSegment
// import com.example.util.VoiceSegmentType
// import com.example.util.VoiceSessionManager
// import com.example.util.VoiceSortField
// import com.example.util.VoiceThemeModeTarget
import com.example.util.toProperTitleCase
import kotlinx.coroutines.launch

// DISABLED (Voice Commands removed)
// private data class VoiceFolderLoopRequest(
//     val folder: UserFolder,
//     val loopCount: Int,
//     val folderKey: String
// )

enum class SortMode {
    TITLE, ARTIST, DURATION, DATE_ADDED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    tracks: List<AudioTrack>,
    userFolders: List<UserFolder>,
    deviceFolders: Map<String, List<AudioTrack>>,
    playbackState: PlaybackState,
    playerManager: AudioPlayerManager,
    selectedTab: Int = 0,
    onTabSelected: (Int) -> Unit = {},
    isLoading: Boolean = false,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshTracks: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenFolderDetail: (UserFolder) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onRenameTrack: (AudioTrack, String) -> Unit,
    onDeleteTrack: (AudioTrack) -> Unit,
    onDeleteMultipleTracks: ((List<AudioTrack>) -> Unit)? = null,
    onAddTrackToFolder: (Long, AudioTrack) -> Unit = { _, _ -> },
    onAddMultipleTracksToFolder: ((Long, List<AudioTrack>) -> Unit)? = null,
    onCreateFolderWithTrack: (String, AudioTrack) -> Unit = { _, _ -> },
    onCreateFolderWithMultipleTracks: ((String, List<AudioTrack>) -> Unit)? = null,
    onSetEffectMode: (TouchEffectMode) -> Unit = {},
    currentTwinColor: TwinColorConfig = TwinColorConfig(),
    onSetAccentColor: (ThemeAccent) -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetTwinColor: (TwinColorConfig) -> Unit = {},
    onOpenDualListen: (DualListenLaunchAction?) -> Unit = {},
    onReorderFolderTracks: (UserFolder, List<AudioTrack>) -> Unit = { _, _ -> },
    onOpenAppearance: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    widgetSearchTrigger: Int = 0,
    // DISABLED (Voice Commands removed)
    // widgetVoiceTrigger: Int = 0,
    onWidgetSearchHandled: () -> Unit = {},
    // onWidgetVoiceHandled: () -> Unit = {},
    onGoBack: () -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = selectedTab.coerceIn(0, 1), pageCount = { 2 })
    val selectedTabIndex = pagerState.currentPage
    val allAudiosGridState = rememberLazyGridState()
    val foldersGridState = rememberLazyGridState()
    val effectMode = LocalTouchEffect.current
    val isAnimated = effectMode.isAnimated
    var pageJiggleTrigger by remember { mutableIntStateOf(0) }
    var pageJiggleDir by remember { mutableFloatStateOf(1f) }
    var lastJiggledPage by remember { mutableIntStateOf(pagerState.currentPage) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(SortMode.TITLE) }
    var sortDescending by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    // Multi-select state
    var isMultiSelectMode by rememberSaveable { mutableStateOf(false) }
    val selectedTracks = remember { mutableStateListOf<AudioTrack>() }
    val selectedTrackUris by remember {
        derivedStateOf { selectedTracks.mapTo(HashSet(selectedTracks.size)) { it.uri } }
    }

    // Dialog states
    var showBatchAddToFolderDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirmDialog by remember { mutableStateOf(false) }
    // DISABLED (Voice Commands removed)
    // var showVoiceDialog by remember { mutableStateOf(false) }
    // var voiceDialogMessage by remember { mutableStateOf<String?>(null) }
    // var voicePromptText by remember { mutableStateOf<String?>(null) }
    // var pendingVoiceStep by remember { mutableStateOf<VoicePendingStep?>(null) }
    // var wasPlayingBeforeVoice by remember { mutableStateOf(false) }
    // var pendingFolderLoop by remember { mutableStateOf<VoiceFolderLoopRequest?>(null) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // DISABLED (Voice Commands removed): voice engine, permission launcher, and command executor kept commented out in VoiceCommandParser.kt / OfflineVoiceEngine.kt
    /*
    val offlineVoiceEngine = remember(context) { OfflineVoiceEngine(context.applicationContext) }
    val voiceEngineState by offlineVoiceEngine.state.collectAsState()
    val voiceAmplitude by offlineVoiceEngine.amplitude.collectAsState()
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(offlineVoiceEngine) {
        onDispose {
            offlineVoiceEngine.release()
        }
    }

    fun VoiceColorTarget.toThemeAccent(): ThemeAccent = when (this) {
        VoiceColorTarget.PURPLE -> ThemeAccent.PURPLE
        VoiceColorTarget.BLUE -> ThemeAccent.BLUE
        VoiceColorTarget.GREEN -> ThemeAccent.GREEN
        VoiceColorTarget.ROSE -> ThemeAccent.ROSE
        VoiceColorTarget.OCEAN -> ThemeAccent.OCEAN
        VoiceColorTarget.INDIGO -> ThemeAccent.INDIGO
        VoiceColorTarget.MAGENTA -> ThemeAccent.MAGENTA
        VoiceColorTarget.CORAL -> ThemeAccent.CORAL
        VoiceColorTarget.AMBER -> ThemeAccent.AMBER
        VoiceColorTarget.TEAL -> ThemeAccent.TEAL
        VoiceColorTarget.CRIMSON -> ThemeAccent.CRIMSON
        VoiceColorTarget.SLATE -> ThemeAccent.SLATE
        VoiceColorTarget.NEON_LIME -> ThemeAccent.NEON_LIME
        VoiceColorTarget.NEON_PINK -> ThemeAccent.NEON_PINK
        VoiceColorTarget.ELECTRIC_BLUE -> ThemeAccent.ELECTRIC_BLUE
        VoiceColorTarget.CYBER_PURPLE -> ThemeAccent.CYBER_PURPLE
        VoiceColorTarget.NEON_YELLOW -> ThemeAccent.NEON_YELLOW
        VoiceColorTarget.AQUA_MINT -> ThemeAccent.AQUA_MINT
        VoiceColorTarget.SOLAR_FLARE -> ThemeAccent.SOLAR_FLARE
        VoiceColorTarget.LAVENDER -> ThemeAccent.LAVENDER
        VoiceColorTarget.NONE -> ThemeAccent.NONE
    }

    fun changesPlaybackOrNav(cmd: VoiceCommand): Boolean =
        cmd is VoiceCommand.Playback ||
            cmd is VoiceCommand.PlayTrack ||
            cmd is VoiceCommand.ResumeTrack ||
            cmd is VoiceCommand.SeekCurrent ||
            cmd is VoiceCommand.PlaySegmentCurrent ||
            cmd is VoiceCommand.RepeatCurrent ||
            cmd is VoiceCommand.FolderCommand ||
            cmd is VoiceCommand.PlayFolderTrackNumber ||
            cmd is VoiceCommand.DualListen ||
            cmd is VoiceCommand.Navigate

    fun navigateToVoiceDestination(dest: VoiceNavDestination) {
        when (dest) {
            VoiceNavDestination.HOME -> coroutineScope.launch { pagerState.scrollToPage(0) }
            VoiceNavDestination.FOLDERS -> coroutineScope.launch { pagerState.scrollToPage(1) }
            VoiceNavDestination.APPEARANCE, VoiceNavDestination.SETTINGS -> onOpenAppearance()
            VoiceNavDestination.ABOUT -> onOpenAbout()
            VoiceNavDestination.SUPPORT -> onOpenSupport()
            VoiceNavDestination.NOW_PLAYING -> onOpenNowPlaying()
            VoiceNavDestination.BACK -> onGoBack()
        }
    }

    fun executeVoiceCommand(cmd: VoiceCommand) {
        val showToast: (String) -> Unit = { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
        when (cmd) {
            is VoiceCommand.Navigate -> {
                navigateToVoiceDestination(cmd.destination)
            }
            is VoiceCommand.Playback -> {
                when (cmd.action) {
                    VoicePlaybackAction.PLAY -> {
                        if (playbackState.currentTrack != null) {
                            playerManager.play()
                            showToast("Playing")
                        } else if (tracks.isNotEmpty()) {
                            playerManager.playTrack(tracks.first(), tracks)
                            showToast("Playing ${tracks.first().displayTitle}")
                        } else {
                            showToast("No songs found")
                        }
                    }
                    VoicePlaybackAction.PAUSE -> {
                        playerManager.pause()
                        showToast("Paused")
                    }
                    VoicePlaybackAction.STOP -> {
                        playerManager.stop()
                        showToast("Stopped")
                    }
                    VoicePlaybackAction.NEXT -> {
                        playerManager.next()
                        showToast("Next song")
                    }
                    VoicePlaybackAction.PREVIOUS -> {
                        playerManager.previous()
                        showToast("Previous song")
                    }
                    VoicePlaybackAction.STOP_AFTER_FINISH -> {
                        if (playbackState.currentTrack != null) {
                            playerManager.setStopAfterCurrentTrack(true)
                            showToast("Will stop after this song")
                        } else {
                            showToast("No song is playing right now")
                        }
                    }
                }
            }
            is VoiceCommand.RepeatCurrent -> {
                val active = playbackState.currentTrack
                if (active != null) {
                    playerManager.setRepeatCount(cmd.count, cmd.stopAfterFinish)
                    val suffix = if (cmd.stopAfterFinish) " and stop" else ""
                    showToast("Repeating ${cmd.count}x$suffix")
                } else {
                    showToast("Play a song first to repeat it")
                }
            }
            is VoiceCommand.PlaySegmentCurrent -> {
                val active = playbackState.currentTrack
                if (active == null) {
                    showToast("Play a song first or say the song name")
                    return
                }
                val durText = AudioTrack.formatDuration(cmd.segment.durationMs)
                val queue = if (playbackState.queue.isNotEmpty()) playbackState.queue else tracks
                val repeat = cmd.repeatCount ?: 0
                val stopAfter = if (repeat > 0) cmd.stopAfterFinish || true else true
                if (cmd.segment.type == VoiceSegmentType.LAST) {
                    val startMs = if (active.durationMs > 0L) {
                        (active.durationMs - cmd.segment.durationMs).coerceAtLeast(0L)
                    } else 0L
                    playerManager.playTrackSegment(
                        track = active,
                        queue = queue,
                        startPositionMs = startMs,
                        endPositionMs = null,
                        fromEndDurationMs = cmd.segment.durationMs,
                        repeatCount = repeat,
                        stopAfterFinish = stopAfter
                    )
                    val extra = if (repeat > 0) " • ${repeat}x" else ""
                    showToast("Playing ${active.displayTitle} (last $durText$extra)")
                } else {
                    val endMs = if (active.durationMs > 0L) {
                        cmd.segment.durationMs.coerceAtMost(active.durationMs)
                    } else cmd.segment.durationMs
                    playerManager.playTrackSegment(
                        track = active,
                        queue = queue,
                        startPositionMs = 0L,
                        endPositionMs = endMs,
                        repeatCount = repeat,
                        stopAfterFinish = stopAfter
                    )
                    val extra = if (repeat > 0) " • ${repeat}x" else ""
                    showToast("Playing ${active.displayTitle} (first $durText$extra)")
                }
            }
            is VoiceCommand.SeekCurrent -> {
                val active = playbackState.currentTrack
                if (active == null) {
                    showToast("Play a song or book first, or say its name")
                    return
                }
                val dur = if (playbackState.durationMs > 0L) playbackState.durationMs else active.durationMs
                val target = if (dur > 1_000L) {
                    cmd.positionMs.coerceIn(0L, dur - 1_000L)
                } else {
                    cmd.positionMs.coerceAtLeast(0L)
                }
                playerManager.seekTo(target)
                if (!playbackState.isPlaying) {
                    playerManager.play()
                }
                showToast("Playing from ${AudioTrack.formatDuration(target)}")
            }
            is VoiceCommand.ResumeTrack -> {
                val match = VoiceCommandParser.findBestTrack(cmd.query, tracks)
                if (match != null) {
                    playerManager.resumeTrack(match, tracks)
                    showToast("Resuming ${match.displayTitle}")
                } else {
                    searchQuery = cmd.query
                    isSearchActive = true
                    coroutineScope.launch { pagerState.scrollToPage(0) }
                    showToast("No song or book matched \"${cmd.query}\"")
                }
            }
            is VoiceCommand.PlayTrack -> {
                val match = VoiceCommandParser.findBestTrack(cmd.query, tracks)
                if (match != null) {
                    val seg = cmd.segment
                    val explicitStart = cmd.startPositionMs
                    if (seg != null) {
                        val durText = AudioTrack.formatDuration(seg.durationMs)
                        val repeat = cmd.repeatCount ?: 0
                        val stopAfter = if (repeat > 0) cmd.stopAfterFinish || true else true
                        if (seg.type == VoiceSegmentType.LAST) {
                            val startMs = if (match.durationMs > 0L) {
                                (match.durationMs - seg.durationMs).coerceAtLeast(0L)
                            } else 0L
                            playerManager.playTrackSegment(
                                track = match,
                                queue = tracks,
                                startPositionMs = startMs,
                                endPositionMs = null,
                                fromEndDurationMs = seg.durationMs,
                                repeatCount = repeat,
                                stopAfterFinish = stopAfter
                            )
                            val extra = if (repeat > 0) " • ${repeat}x" else ""
                            showToast("Playing ${match.displayTitle} (last $durText$extra)")
                        } else {
                            val endMs = if (match.durationMs > 0L) {
                                seg.durationMs.coerceAtMost(match.durationMs)
                            } else seg.durationMs
                            playerManager.playTrackSegment(
                                track = match,
                                queue = tracks,
                                startPositionMs = 0L,
                                endPositionMs = endMs,
                                repeatCount = repeat,
                                stopAfterFinish = stopAfter
                            )
                            val extra = if (repeat > 0) " • ${repeat}x" else ""
                            showToast("Playing ${match.displayTitle} (first $durText$extra)")
                        }
                    } else if (explicitStart != null) {
                        val startMs = if (match.durationMs > 1_000L) {
                            explicitStart.coerceIn(0L, match.durationMs - 1_000L)
                        } else {
                            explicitStart.coerceAtLeast(0L)
                        }
                        if (cmd.repeatCount != null || cmd.stopAfterFinish) {
                            playerManager.playTrackSegment(
                                track = match,
                                queue = tracks,
                                startPositionMs = startMs,
                                endPositionMs = null,
                                repeatCount = cmd.repeatCount ?: 0,
                                stopAfterFinish = cmd.stopAfterFinish
                            )
                        } else {
                            playerManager.playTrack(match, tracks, startPositionMs = startMs)
                        }
                        val timeText = AudioTrack.formatDuration(startMs)
                        val extra = when {
                            cmd.repeatCount != null && cmd.stopAfterFinish -> " (${cmd.repeatCount}x & stop)"
                            cmd.repeatCount != null -> " (${cmd.repeatCount}x)"
                            cmd.stopAfterFinish -> " (stop after)"
                            else -> ""
                        }
                        showToast("Playing ${match.displayTitle} from $timeText$extra")
                    } else {
                        playerManager.playTrack(match, tracks)
                        if (cmd.repeatCount != null) {
                            playerManager.setRepeatCount(cmd.repeatCount, cmd.stopAfterFinish)
                            val suffix = if (cmd.stopAfterFinish) " & stop" else ""
                            showToast("Playing ${match.displayTitle} (${cmd.repeatCount}x$suffix)")
                        } else if (cmd.stopAfterFinish) {
                            playerManager.setStopAfterCurrentTrack(true)
                            showToast("Playing ${match.displayTitle} (stop after)")
                        } else {
                            showToast("Playing ${match.displayTitle}")
                        }
                    }
                } else {
                    searchQuery = cmd.query
                    isSearchActive = true
                    coroutineScope.launch { pagerState.scrollToPage(0) }
                    showToast("No song matched \"${cmd.query}\"")
                }
            }
            is VoiceCommand.FolderCommand -> {
                if (cmd.folderQuery.isBlank()) {
                    coroutineScope.launch { pagerState.scrollToPage(1) }
                    showToast("Say the folder name to open or loop it")
                    return
                }
                val deviceFolderWrappers = deviceFolders.map { (name, list) ->
                    UserFolder(
                        id = -1L,
                        name = name,
                        createdAt = 0L,
                        tracks = list
                    )
                }
                val matchedUserFolder = VoiceCommandParser.findBestFolder(cmd.folderQuery, userFolders)
                val matchedFolder = matchedUserFolder
                    ?: VoiceCommandParser.findBestFolder(cmd.folderQuery, deviceFolderWrappers)
                if (matchedFolder == null) {
                    searchQuery = cmd.folderQuery
                    isSearchActive = true
                    coroutineScope.launch { pagerState.scrollToPage(1) }
                    showToast("No folder matched \"${cmd.folderQuery}\"")
                    return
                }
                val folderKey = if (matchedFolder.id > 0L) {
                    "user_${matchedFolder.id}"
                } else {
                    "device_${matchedFolder.name}"
                }
                val loopCount = cmd.loopCount
                if (cmd.resumeSaved && matchedFolder.tracks.isNotEmpty()) {
                    playerManager.resumeFolder(folderKey, matchedFolder.tracks)
                    showToast("Resuming folder ${matchedFolder.name}")
                } else if (loopCount == null) {
                    onOpenFolderDetail(matchedFolder)
                    showToast("Opened folder ${matchedFolder.name}")
                } else if (matchedFolder.tracks.isEmpty()) {
                    onOpenFolderDetail(matchedFolder)
                    showToast("Folder ${matchedFolder.name} has no songs")
                } else if (cmd.explicitMode != null) {
                    playerManager.startUniversalFolderLoop(
                        tracks = matchedFolder.tracks,
                        mode = cmd.explicitMode,
                        loopCount = loopCount,
                        shuffle = false,
                        folderKey = folderKey
                    )
                    val modeText = if (cmd.explicitMode == FolderLoopMode.ONE_BY_ONE) {
                        "each song ${loopCount}x"
                    } else {
                        "all songs ${loopCount} rounds"
                    }
                    showToast("Looping ${matchedFolder.name}: $modeText")
                } else {
                    pendingFolderLoop = VoiceFolderLoopRequest(
                        folder = matchedFolder,
                        loopCount = loopCount,
                        folderKey = folderKey
                    )
                }
            }
            is VoiceCommand.SetEffect -> {
                val targetMode = when (cmd.mode) {
                    VoiceEffectTarget.JIGGLE -> TouchEffectMode.JIGGLE
                    VoiceEffectTarget.PULSE -> TouchEffectMode.PULSE
                    VoiceEffectTarget.GLOW -> TouchEffectMode.GLOW
                    VoiceEffectTarget.SNAP -> TouchEffectMode.SNAP
                    VoiceEffectTarget.ICE -> TouchEffectMode.ICE
                    VoiceEffectTarget.FROST -> TouchEffectMode.FROST
                    VoiceEffectTarget.CRACK -> TouchEffectMode.CRACK
                    VoiceEffectTarget.STATIC -> TouchEffectMode.STATIC
                }
                onSetEffectMode(targetMode)
                showToast("Effect changed to ${targetMode.displayName}")
            }
            is VoiceCommand.SetThemeColor -> {
                val accent = cmd.color.toThemeAccent()
                onSetAccentColor(accent)
                val label = if (accent == ThemeAccent.NONE) "Default (None)" else accent.displayName
                showToast("Color changed to $label")
            }
            is VoiceCommand.SetThemeMode -> {
                val mode = when (cmd.mode) {
                    VoiceThemeModeTarget.SYSTEM -> ThemeMode.SYSTEM
                    VoiceThemeModeTarget.LIGHT -> ThemeMode.LIGHT
                    VoiceThemeModeTarget.DARK -> ThemeMode.DARK
                }
                onSetThemeMode(mode)
                showToast("Theme set to ${mode.displayName}")
            }
            is VoiceCommand.SetTwinColor -> {
                val first = cmd.first.toThemeAccent().takeUnless { it == ThemeAccent.NONE } ?: ThemeAccent.PURPLE
                val second = cmd.second.toThemeAccent().takeUnless { it == ThemeAccent.NONE } ?: ThemeAccent.ELECTRIC_BLUE
                onSetTwinColor(TwinColorConfig(enabled = true, firstColor = first, secondColor = second))
                showToast("Twin color set to ${first.displayName} & ${second.displayName}")
            }
            is VoiceCommand.DisableTwinColor -> {
                onSetTwinColor(currentTwinColor.copy(enabled = false))
                showToast("Twin color turned off")
            }
            is VoiceCommand.SwapTwinColors -> {
                if (currentTwinColor.enabled) {
                    onSetTwinColor(
                        currentTwinColor.copy(
                            firstColor = currentTwinColor.secondColor,
                            secondColor = currentTwinColor.firstColor
                        )
                    )
                    showToast("Twin colors swapped")
                } else {
                    showToast("Twin color is currently off")
                }
            }
            is VoiceCommand.DualListen -> {
                val launchAction = when (cmd.action) {
                    VoiceDualListenAction.HOST -> DualListenLaunchAction.HOST
                    VoiceDualListenAction.JOIN -> DualListenLaunchAction.JOIN
                    VoiceDualListenAction.OPEN -> null
                }
                onOpenDualListen(launchAction)
                val desc = when (cmd.action) {
                    VoiceDualListenAction.HOST -> "Opening Dual Listen as Host"
                    VoiceDualListenAction.JOIN -> "Opening Dual Listen to Join"
                    VoiceDualListenAction.OPEN -> "Opening Dual Listen"
                }
                showToast(desc)
            }
            is VoiceCommand.SortCommand -> {
                val mappedField = when (cmd.field) {
                    VoiceSortField.TITLE -> SortMode.TITLE
                    VoiceSortField.ARTIST -> SortMode.ARTIST
                    VoiceSortField.DURATION -> SortMode.DURATION
                    VoiceSortField.DATE_ADDED -> SortMode.DATE_ADDED
                }
                val directionLabel = if (cmd.ascending) "ascending" else "descending"
                val fieldLabel = when (cmd.field) {
                    VoiceSortField.TITLE -> "alphabetical"
                    VoiceSortField.ARTIST -> "artist"
                    VoiceSortField.DURATION -> "length"
                    VoiceSortField.DATE_ADDED -> "date added"
                }
                val fQuery = cmd.folderQuery
                if (!fQuery.isNullOrBlank()) {
                    val deviceFolderWrappers = deviceFolders.map { (name, list) ->
                        UserFolder(id = -1L, name = name, createdAt = 0L, tracks = list)
                    }
                    val targetFolder = VoiceCommandParser.findBestFolder(fQuery, userFolders)
                        ?: VoiceCommandParser.findBestFolder(fQuery, deviceFolderWrappers)
                    if (targetFolder == null) {
                        showToast("No folder matched \"$fQuery\"")
                        return
                    }
                    val sorted = when (cmd.field) {
                        VoiceSortField.TITLE -> if (cmd.ascending) {
                            targetFolder.tracks.sortedBy { it.displayTitle.lowercase() }
                        } else {
                            targetFolder.tracks.sortedByDescending { it.displayTitle.lowercase() }
                        }
                        VoiceSortField.ARTIST -> if (cmd.ascending) {
                            targetFolder.tracks.sortedBy { it.displayArtist.lowercase() }
                        } else {
                            targetFolder.tracks.sortedByDescending { it.displayArtist.lowercase() }
                        }
                        VoiceSortField.DURATION -> if (cmd.ascending) {
                            targetFolder.tracks.sortedBy { it.durationMs }
                        } else {
                            targetFolder.tracks.sortedByDescending { it.durationMs }
                        }
                        VoiceSortField.DATE_ADDED -> if (cmd.ascending) {
                            targetFolder.tracks.sortedBy { it.dateAdded }
                        } else {
                            targetFolder.tracks.sortedByDescending { it.dateAdded }
                        }
                    }
                    onReorderFolderTracks(targetFolder, sorted)
                    onOpenFolderDetail(targetFolder.copy(tracks = sorted))
                    showToast("Sorted ${targetFolder.name} by $fieldLabel ($directionLabel)")
                } else {
                    sortMode = mappedField
                    sortDescending = !cmd.ascending
                    coroutineScope.launch { pagerState.scrollToPage(0) }
                    showToast("Sorted songs by $fieldLabel ($directionLabel)")
                }
            }
            is VoiceCommand.CreateFolder -> {
                val properName = cmd.folderName.toProperTitleCase()
                val tQuery = cmd.trackQuery
                if (!tQuery.isNullOrBlank()) {
                    val match = VoiceCommandParser.findBestTrack(tQuery, tracks)
                    if (match != null) {
                        onCreateFolderWithTrack(properName, match)
                        coroutineScope.launch { pagerState.scrollToPage(1) }
                        showToast("Created \"$properName\" with ${match.displayTitle}")
                    } else {
                        onCreateFolder(properName)
                        coroutineScope.launch { pagerState.scrollToPage(1) }
                        showToast("Created \"$properName\" (no song matched \"$tQuery\")")
                    }
                } else {
                    onCreateFolder(properName)
                    coroutineScope.launch { pagerState.scrollToPage(1) }
                    showToast("Created folder \"$properName\"")
                }
            }
            is VoiceCommand.AddTrackToFolder -> {
                val trackMatch = VoiceCommandParser.findBestTrack(cmd.trackQuery, tracks)
                val folderMatch = VoiceCommandParser.findBestFolder(cmd.folderQuery, userFolders)
                when {
                    trackMatch == null -> showToast("No song matched \"${cmd.trackQuery}\"")
                    folderMatch == null -> {
                        val properName = cmd.folderQuery.toProperTitleCase()
                        onCreateFolderWithTrack(properName, trackMatch)
                        showToast("Created \"$properName\" and added ${trackMatch.displayTitle}")
                    }
                    else -> {
                        onAddTrackToFolder(folderMatch.id, trackMatch)
                        showToast("Added ${trackMatch.displayTitle} to ${folderMatch.name}")
                    }
                }
            }
            is VoiceCommand.CreateFolderFromRange -> {
                val sourceTracks = if (!cmd.sourceFolderQuery.isNullOrBlank()) {
                    val deviceFolderWrappers = deviceFolders.map { (name, list) ->
                        UserFolder(id = -1L, name = name, createdAt = 0L, tracks = list)
                    }
                    val srcFolder = VoiceCommandParser.findBestFolder(cmd.sourceFolderQuery, userFolders)
                        ?: VoiceCommandParser.findBestFolder(cmd.sourceFolderQuery, deviceFolderWrappers)
                    if (srcFolder == null) {
                        showToast("No folder matched \"${cmd.sourceFolderQuery}\"")
                        return
                    }
                    srcFolder.tracks
                } else {
                    tracks
                }
                if (sourceTracks.isEmpty()) {
                    showToast("No songs available for that range")
                    return
                }
                val fromIdx = (cmd.startIndex - 1).coerceIn(0, sourceTracks.lastIndex)
                val toIdx = (cmd.endIndex - 1).coerceIn(fromIdx, sourceTracks.lastIndex)
                val slice = sourceTracks.subList(fromIdx, toIdx + 1).toList()
                val properName = cmd.newFolderName.toProperTitleCase()
                onCreateFolderWithMultipleTracks?.invoke(properName, slice) ?: run {
                    onCreateFolder(properName)
                }
                coroutineScope.launch { pagerState.scrollToPage(1) }
                showToast("Created \"$properName\" with ${slice.size} songs (#${fromIdx + 1}–#${toIdx + 1})")
            }
            is VoiceCommand.PlayFolderTrackNumber -> {
                val targetFolder = if (!cmd.folderQuery.isNullOrBlank()) {
                    val deviceFolderWrappers = deviceFolders.map { (name, list) ->
                        UserFolder(id = -1L, name = name, createdAt = 0L, tracks = list)
                    }
                    VoiceCommandParser.findBestFolder(cmd.folderQuery, userFolders)
                        ?: VoiceCommandParser.findBestFolder(cmd.folderQuery, deviceFolderWrappers)
                } else null
                if (!cmd.folderQuery.isNullOrBlank() && targetFolder == null) {
                    showToast("No folder matched \"${cmd.folderQuery}\"")
                    return
                }
                val list = targetFolder?.tracks ?: tracks
                if (list.isEmpty()) {
                    showToast("That folder has no songs")
                    return
                }
                val idx = cmd.trackNumber - 1
                if (idx !in list.indices) {
                    showToast("Only ${list.size} songs available (asked for #${cmd.trackNumber})")
                    return
                }
                val chosen = list[idx]
                val folderKey = targetFolder?.let {
                    if (it.id > 0L) "user_${it.id}" else "device_${it.name}"
                }
                playerManager.playTrack(chosen, list, startPositionMs = 0L, folderKey = folderKey)
                val where = if (targetFolder != null) " from ${targetFolder.name}" else ""
                showToast("Playing #${cmd.trackNumber}$where: ${chosen.displayTitle}")
            }
            is VoiceCommand.Search -> {
                val query = cmd.query.trim()
                if (query.isEmpty()) {
                    showToast("Did not catch that")
                    return
                }
                searchQuery = query
                isSearchActive = true
                val exactSong = tracks.any {
                    it.displayTitle.contains(query, ignoreCase = true) ||
                        it.displayArtist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true)
                }
                val fuzzySong = if (!exactSong) VoiceCommandParser.findBestTrack(query, tracks) != null else false
                val matchesSong = exactSong || fuzzySong
                val matchesFolder = userFolders.any { it.name.contains(query, ignoreCase = true) } ||
                    deviceFolders.keys.any { it.contains(query, ignoreCase = true) } ||
                    VoiceCommandParser.findBestFolder(query, userFolders) != null ||
                    VoiceCommandParser.findBestFolder(
                        query,
                        deviceFolders.map { (name, list) -> UserFolder(id = -1L, name = name, tracks = list) }
                    ) != null
                if (!matchesSong && matchesFolder) {
                    coroutineScope.launch { pagerState.scrollToPage(1) }
                }
                showToast("Searching \"$query\"")
            }
        }
    }

    fun finishVoiceAndMaybeResume(shouldResume: Boolean, executedCommand: VoiceCommand?) {
        showVoiceDialog = false
        voicePromptText = null
        voiceDialogMessage = null
        pendingVoiceStep = null
        offlineVoiceEngine.cancel()
        if (shouldResume && (executedCommand == null || !changesPlaybackOrNav(executedCommand))) {
            playerManager.play()
        }
    }

    var autoListenStepCounter by remember { mutableIntStateOf(0) }

    fun handleVoiceInputTranscript(rawTranscript: String) {
        val result = VoiceSessionManager.resolveInput(rawTranscript, pendingVoiceStep)
        if (result.nextStep != null) {
            pendingVoiceStep = result.nextStep
            voicePromptText = result.prompt
            voiceDialogMessage = null
            showVoiceDialog = true
            // Automatically open the mic for step 2 if permission is granted
            if (hasMicPermission && rawTranscript.isNotBlank()) {
                autoListenStepCounter++
            }
            return
        }
        val cmd = result.command ?: return
        val shouldResumeAfter = wasPlayingBeforeVoice
        wasPlayingBeforeVoice = false
        executeVoiceCommand(cmd)
        result.navigateAfterCommand?.let { navigateToVoiceDestination(it) }
        finishVoiceAndMaybeResume(shouldResumeAfter, cmd)
    }

    fun startOfflineListeningSession() {
        voiceDialogMessage = null
        offlineVoiceEngine.startListening { transcript ->
            if (transcript.isBlank()) {
                voiceDialogMessage = "I didn't catch that. Tap Speak Again or type your command."
                showVoiceDialog = true
            } else {
                handleVoiceInputTranscript(transcript)
            }
        }
    }

    LaunchedEffect(autoListenStepCounter) {
        if (autoListenStepCounter > 0 && showVoiceDialog && hasMicPermission) {
            startOfflineListeningSession()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        showVoiceDialog = true
        if (granted) {
            voiceDialogMessage = null
            startOfflineListeningSession()
        } else {
            voiceDialogMessage = "Microphone permission is turned off. You can still type any command below."
        }
    }

    fun triggerVoiceInput() {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        pendingVoiceStep = null
        voicePromptText = null
        voiceDialogMessage = null
        // Pause active playback so the offline microphone hears the user clearly
        if (playbackState.isPlaying) {
            wasPlayingBeforeVoice = true
            playerManager.pause()
        } else {
            wasPlayingBeforeVoice = false
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasMicPermission = granted
        showVoiceDialog = true
        if (granted) {
            startOfflineListeningSession()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    */

    LaunchedEffect(selectedTab) {
        if (pagerState.currentPage != selectedTab && (selectedTab == 0 || selectedTab == 1)) {
            pagerState.scrollToPage(selectedTab)
        }
    }

    LaunchedEffect(widgetSearchTrigger) {
        if (widgetSearchTrigger > 0) {
            isSearchActive = true
            onWidgetSearchHandled()
        }
    }

    // DISABLED (Voice Commands removed)
    // LaunchedEffect(widgetVoiceTrigger) {
    //     if (widgetVoiceTrigger > 0) {
    //         triggerVoiceInput()
    //         onWidgetVoiceHandled()
    //     }
    // }

    LaunchedEffect(pagerState.currentPage) {
        onTabSelected(pagerState.currentPage)
        if (pagerState.currentPage != lastJiggledPage) {
            pageJiggleDir = if (pagerState.currentPage > lastJiggledPage) 1f else -1f
            lastJiggledPage = pagerState.currentPage
            com.example.ui.theme.ActiveTouchEffectTracker.clearIfStale(420L)
            if (isAnimated) pageJiggleTrigger += 1
        }
        if (isMultiSelectMode) {
            isMultiSelectMode = false
            selectedTracks.clear()
        }
    }

    // Memoized sorted device folders list to avoid main-thread map iteration on recomposition
    val sortedDeviceFolderList = remember(deviceFolders) {
        deviceFolders.toList().sortedBy { it.first }
    }

    val filteredUserFolders = remember(userFolders, searchQuery) {
        if (searchQuery.isBlank()) userFolders
        else userFolders.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val filteredDeviceFolderList = remember(sortedDeviceFolderList, searchQuery) {
        if (searchQuery.isBlank()) sortedDeviceFolderList
        else sortedDeviceFolderList.filter { (folderName, _) ->
            folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    // Dialog states for single item
    var selectedTrackForOptions by remember { mutableStateOf<AudioTrack?>(null) }
    var trackForRepeatDialog by remember { mutableStateOf<AudioTrack?>(null) }
    var selectedFolderForOptions by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // Name, isUserFolder
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    // Intercept back button when in multi-select mode or search mode
    BackHandler(enabled = isMultiSelectMode || isSearchActive || searchQuery.isNotEmpty()) {
        if (isMultiSelectMode) {
            isMultiSelectMode = false
            selectedTracks.clear()
        } else {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            isSearchActive = false
            searchQuery = ""
        }
    }

    // When swiping tabs, dismiss active search and reset to normal view
    LaunchedEffect(pagerState.currentPage) {
        if (isSearchActive || searchQuery.isNotEmpty()) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            isSearchActive = false
            searchQuery = ""
        }
    }

    val filteredTracks = remember(tracks, searchQuery, sortMode, sortDescending) {
        val trimmedQuery = searchQuery.trim()
        val filtered = if (trimmedQuery.isBlank()) {
            tracks
        } else {
            tracks.filter {
                it.displayTitle.contains(trimmedQuery, ignoreCase = true) ||
                        it.displayArtist.contains(trimmedQuery, ignoreCase = true) ||
                        it.album.contains(trimmedQuery, ignoreCase = true)
            }
        }
        val sorted = when (sortMode) {
            SortMode.TITLE -> filtered.sortedWith(
                compareBy<AudioTrack> { it.displayTitle.lowercase() }
                    .thenBy { it.displayArtist.lowercase() }
                    .thenByDescending { it.id }
            )
            SortMode.ARTIST -> filtered.sortedWith(
                compareBy<AudioTrack> { it.displayArtist.lowercase() }
                    .thenBy { it.displayTitle.lowercase() }
                    .thenByDescending { it.id }
            )
            SortMode.DURATION -> filtered.sortedWith(
                compareByDescending<AudioTrack> { it.durationMs }
                    .thenBy { it.displayTitle.lowercase() }
                    .thenByDescending { it.id }
            )
            SortMode.DATE_ADDED -> filtered.sortedWith(
                compareByDescending<AudioTrack> { it.dateAdded }
                    .thenByDescending { it.id }
                    .thenBy { it.displayTitle.lowercase() }
            )
        }
        val naturallyDescending = sortMode == SortMode.DURATION || sortMode == SortMode.DATE_ADDED
        if (sortDescending == naturallyDescending) sorted else sorted.reversed()
    }

    // Scroll smoothly back to top whenever user changes sort or search
    LaunchedEffect(sortMode) {
        if (filteredTracks.isNotEmpty()) {
            allAudiosGridState.scrollToItem(0)
        }
    }
    LaunchedEffect(searchQuery) {
        if (filteredTracks.isNotEmpty()) {
            allAudiosGridState.scrollToItem(0)
        }
    }

    // Batch Add To Folder Sheet
    if (showBatchAddToFolderDialog) {
        var createNewInBatch by remember { mutableStateOf(false) }
        var batchFolderName by remember { mutableStateOf("") }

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
                                    onCreateFolderWithMultipleTracks?.invoke(batchFolderName.toProperTitleCase(), toAdd) ?: run {
                                        onCreateFolder(batchFolderName.toProperTitleCase())
                                    }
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
                                        onAddMultipleTracksToFolder?.invoke(uf.id, toAdd) ?: run {
                                            toAdd.forEach { onAddTrackToFolder(uf.id, it) }
                                        }
                                        showBatchAddToFolderDialog = false
                                        isMultiSelectMode = false
                                        selectedTracks.clear()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                        TextButton(onClick = { showBatchAddToFolderDialog = false }) {
                            Text("Cancel")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Batch Delete Sheet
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
                    text = "Are you sure you want to delete ${selectedTracks.size} selected songs? This action cannot be undone.",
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
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            val toDelete = selectedTracks.toList()
                            onDeleteMultipleTracks?.invoke(toDelete) ?: run {
                                toDelete.forEach { onDeleteTrack(it) }
                            }
                            showBatchDeleteConfirmDialog = false
                            isMultiSelectMode = false
                            selectedTracks.clear()
                        },
                        modifier = Modifier.testTag("confirm_batch_delete_tracks_btn")
                    ) {
                        Text("Delete Songs", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Create folder sheet
    if (showCreateFolderDialog) {
        ModalBottomSheet(
            onDismissRequest = { showCreateFolderDialog = false },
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
                    text = "New Custom Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder Name") },
                    placeholder = { Text("e.g. Study Loops, Mantras, Workout") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_text_field")
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showCreateFolderDialog = false }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            if (newFolderName.isNotBlank()) {
                                onCreateFolder(newFolderName.toProperTitleCase())
                                newFolderName = ""
                                showCreateFolderDialog = false
                            }
                        },
                        enabled = newFolderName.isNotBlank(),
                        modifier = Modifier.testTag("create_folder_confirm_button")
                    ) {
                        Text("Create", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Track options dialog
    selectedTrackForOptions?.let { track ->
        TrackOptionsDialog(
            track = track,
            userFolders = userFolders,
            onDismiss = { selectedTrackForOptions = null },
            onPlay = {
                playerManager.playTrack(track, filteredTracks, startPositionMs = 0L)
                onOpenNowPlaying()
            },
            onResume = {
                playerManager.resumeTrack(track, filteredTracks)
                onOpenNowPlaying()
            },
            onRepeatOptions = {
                trackForRepeatDialog = track
            },
            onStopAfterThis = {
                val isCurrentPlayingTrack = playbackState.currentTrack?.uri == track.uri
                if (isCurrentPlayingTrack) {
                    playerManager.setStopAfterCurrentTrack(true)
                } else {
                    playerManager.playTrack(track, filteredTracks, startPositionMs = 0L)
                    playerManager.setStopAfterCurrentTrack(true)
                }
            },
            onRename = { newTitle ->
                onRenameTrack(track, newTitle)
            },
            onDelete = {
                onDeleteTrack(track)
            },
            onAddToFolder = { folderId ->
                onAddTrackToFolder(folderId, track)
            },
            onCreateFolderWithTrack = { folderName ->
                onCreateFolderWithTrack(folderName, track)
            },
            onSelectMultiple = {
                isMultiSelectMode = true
                if (!selectedTracks.any { it.uri == track.uri }) {
                    selectedTracks.add(track)
                }
            }
        )
    }

    // Repeat & Stop Count Dialog from 3-dot menu or track selection
    trackForRepeatDialog?.let { track ->
        val isCurrentPlayingTrack = playbackState.currentTrack?.uri == track.uri
        RepeatCountDialog(
            initialCount = if (isCurrentPlayingTrack) playbackState.repeatCountTotal else 0,
            initialStopAfterFinish = if (isCurrentPlayingTrack) playbackState.stopAfterFinish else false,
            onDismiss = { trackForRepeatDialog = null },
            onStartRepeat = { count, stopAfterFinish ->
                if (isCurrentPlayingTrack) {
                    playerManager.setRepeatCount(count, stopAfterFinish)
                } else {
                    playerManager.playTrack(track, filteredTracks, startPositionMs = 0L)
                    playerManager.setRepeatCount(count, stopAfterFinish)
                }
                trackForRepeatDialog = null
            }
        )
    }

    // Folder options dialog
    selectedFolderForOptions?.let { (folderName, isUserFolder) ->
        val userFolderObj = userFolders.find { it.name == folderName }
        val tracksInFolder = if (isUserFolder) {
            userFolderObj?.tracks ?: emptyList()
        } else {
            deviceFolders[folderName] ?: emptyList()
        }
        val folderKey = if (isUserFolder) "user_${userFolderObj?.id}" else "device_$folderName"

        FolderOptionsDialog(
            folderName = folderName,
            isUserFolder = isUserFolder,
            onDismiss = { selectedFolderForOptions = null },
            onPlay = {
                if (tracksInFolder.isNotEmpty()) {
                    playerManager.playTrack(tracksInFolder.first(), tracksInFolder, startPositionMs = 0L, folderKey = folderKey)
                }
            },
            onResume = {
                if (tracksInFolder.isNotEmpty()) {
                    playerManager.resumeFolder(folderKey, tracksInFolder)
                }
            },
            onMagicRemix = {
                if (tracksInFolder.isNotEmpty()) {
                    playerManager.playMagicRemix(folderName, tracksInFolder)
                }
            },
            onPlayFor = { minutes ->
                if (tracksInFolder.isNotEmpty()) {
                    playerManager.playTrack(tracksInFolder.first(), tracksInFolder, startPositionMs = 0L, folderKey = folderKey)
                    playerManager.startFolderTimer(minutes)
                }
            },
            onRename = { newName ->
                userFolderObj?.let { onRenameFolder(it.id, newName) }
            },
            onDelete = {
                userFolderObj?.let { onDeleteFolder(it.id) }
            }
        )
    }

    // DISABLED (Voice Commands removed)
    /*
    if (showVoiceDialog) {
        VoiceListenDialog(
            engineState = voiceEngineState,
            amplitude = voiceAmplitude,
            languageLabel = offlineVoiceEngine.languageMode.displayName,
            promptText = voicePromptText,
            initialMessage = voiceDialogMessage,
            hasMicPermission = hasMicPermission,
            onStartListening = {
                startOfflineListeningSession()
            },
            onStopAndTranscribe = {
                offlineVoiceEngine.stopAndTranscribe()
            },
            onRequestMicPermission = {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onResult = { transcript ->
                handleVoiceInputTranscript(transcript)
            },
            onDismiss = {
                val shouldResume = wasPlayingBeforeVoice
                wasPlayingBeforeVoice = false
                finishVoiceAndMaybeResume(shouldResume = shouldResume, executedCommand = null)
            }
        )
    }

    pendingFolderLoop?.let { request ->
        VoiceFolderLoopChoiceDialog(
            folderName = request.folder.name,
            trackCount = request.folder.tracks.size,
            loopCount = request.loopCount,
            onSelectMode = { mode ->
                playerManager.startUniversalFolderLoop(
                    tracks = request.folder.tracks,
                    mode = mode,
                    loopCount = request.loopCount,
                    shuffle = false,
                    folderKey = request.folderKey
                )
                val label = if (mode == FolderLoopMode.ONE_BY_ONE) {
                    "each song ${request.loopCount}x"
                } else {
                    "all songs ${request.loopCount} rounds"
                }
                Toast.makeText(
                    context,
                    "Looping ${request.folder.name}: $label",
                    Toast.LENGTH_SHORT
                ).show()
                pendingFolderLoop = null
            },
            onDismiss = { pendingFolderLoop = null }
        )
    }
    */

    Scaffold(
        topBar = {
            Column {
                if (isMultiSelectMode) {
                    // Contextual Multi-Select Bar - Clean and focused
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    isMultiSelectMode = false
                                    selectedTracks.clear()
                                },
                                modifier = Modifier.testTag("home_exit_multi_select")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Exit selection mode")
                            }
                        },
                        title = {
                            Text(
                                text = if (selectedTracks.isEmpty()) "Select Songs" else "${selectedTracks.size} Selected",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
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
                                    .testTag("home_top_share_selected_button")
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
                    val activeAccent = LocalAccentColor.current
                    val activeTwin = LocalTwinColor.current
                    val isSingleColor = !activeTwin.enabled && activeAccent != ThemeAccent.NONE
                    val headerTwinBrush = if (activeTwin.enabled) activeTwin.gradientBrush() else null
                    val headerSolidColor = if (isSingleColor) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }

                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 20.dp)
                                    .testTag("nav_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Open navigation drawer",
                                    tint = if (headerTwinBrush != null) Color.White else headerSolidColor,
                                    modifier = if (headerTwinBrush != null) {
                                        Modifier
                                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    brush = headerTwinBrush,
                                                    blendMode = BlendMode.SrcAtop
                                                )
                                            }
                                    } else {
                                        Modifier
                                    }
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LoopifyLogo(size = 30.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Tuny Music",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    style = if (headerTwinBrush != null) {
                                        TextStyle(brush = headerTwinBrush)
                                    } else {
                                        TextStyle(color = headerSolidColor)
                                    },
                                    maxLines = 1
                                )
                            }
                        },
                        actions = {},
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    )
                }

                // Sleek liquid-glass sliding rubber tab switcher (jiggles on BOTH click & swipe!)
                if (!isMultiSelectMode) {
                    LiquidRubberTabSwitcher(
                        pagerState = pagerState,
                        firstLabel = "All Audios",
                        secondLabel = "Folders",
                        onTabReselected = { tab ->
                            if (isAnimated) {
                                pageJiggleDir = if (tab == 1) 1f else -1f
                                pageJiggleTrigger += 1
                            }
                        },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 8.dp)
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                // When music plays, the mini player smoothly slides up ABOVE the bottom dock with comfortable clearance
                AnimatedVisibility(
                    visible = playbackState.currentTrack != null && !isMultiSelectMode,
                    enter = fadeIn(animationSpec = tween(200)) + slideInVertically(
                        animationSpec = tween(200),
                        initialOffsetY = { it }
                    ),
                    exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(
                        animationSpec = tween(150),
                        targetOffsetY = { it }
                    )
                ) {
                    MiniPlayerBar(
                        playbackState = playbackState,
                        onClick = onOpenNowPlaying,
                        onPlayPause = { playerManager.togglePlayPause() },
                        onNext = { playerManager.next() },
                        onClose = { playerManager.dismissPlayer() },
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                // Permanent Bottom Dock when normal, OR Fancy 4-Action Selection Dock during multi-select
                if (!isMultiSelectMode) {
                    BottomOneHandedDock(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        isSearchActive = isSearchActive,
                        onSearchActiveChange = { isSearchActive = it },
                        sortMode = sortMode,
                        onSortModeChange = {
                            sortMode = it
                            sortDescending = (it == SortMode.DURATION || it == SortMode.DATE_ADDED)
                        },
                        isLoading = isLoading,
                        onRefresh = onRefreshTracks,
                        selectedTabIndex = selectedTabIndex,
                        onCreateFolderClick = { showCreateFolderDialog = true },
                        // DISABLED (Voice Commands removed)
                        // onVoiceClick = { triggerVoiceInput() },
                        onEnterMultiSelect = {
                            isMultiSelectMode = true
                            selectedTracks.clear()
                        },
                        modifier = Modifier.navigationBarsPadding()
                    )
                } else {
                    FancySelectionBottomBar(
                        isVisible = isMultiSelectMode,
                        selectedCount = selectedTracks.size,
                        totalCount = filteredTracks.size,
                        onSelectAllToggle = {
                            if (selectedTracks.size == filteredTracks.size) {
                                selectedTracks.clear()
                            } else {
                                selectedTracks.clear()
                                selectedTracks.addAll(filteredTracks)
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
                }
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
                .then(
                    if (com.example.ui.theme.LocalTwinColor.current.enabled) {
                        Modifier.background(
                            com.example.ui.theme.LocalTwinColor.current.softWashBrush(alpha = 0.14f)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(padding)
        ) {
            AnimatedGlassBackdrop()
            val screenWidth = maxWidth
            val gridColumns = when {
                screenWidth >= 840.dp -> 3
                screenWidth >= 600.dp -> 2
                else -> 1
            }

            val slidePrimary = MaterialTheme.colorScheme.primary
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                .coerceIn(-1f, 1f)
                            val absOffset = kotlin.math.abs(pageOffset)
                            when (effectMode) {
                                TouchEffectMode.JIGGLE -> {
                                    scaleX = 1f - (0.045f * absOffset)
                                    scaleY = 1f - (0.03f * absOffset)
                                    rotationZ = pageOffset * 2.2f
                                    alpha = 1f - (0.20f * absOffset)
                                }
                                TouchEffectMode.PULSE -> {
                                    val s = 1f - (0.04f * absOffset)
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = 0f
                                    alpha = 1f - (0.22f * absOffset)
                                }
                                TouchEffectMode.GLOW -> {
                                    scaleX = 1f
                                    scaleY = 1f
                                    rotationZ = 0f
                                    alpha = 1f - (0.34f * absOffset)
                                }
                                TouchEffectMode.SNAP -> {
                                    scaleX = 1f - (0.022f * absOffset)
                                    scaleY = 1f - (0.022f * absOffset)
                                    rotationZ = 0f
                                    alpha = 1f - (0.14f * absOffset)
                                }
                                TouchEffectMode.ICE -> {
                                    // Crisp rigid glacier slide
                                    scaleX = 1f - (0.032f * absOffset)
                                    scaleY = 1f - (0.018f * absOffset)
                                    rotationZ = pageOffset * 0.65f
                                    alpha = 1f - (0.24f * absOffset)
                                }
                                TouchEffectMode.FROST -> {
                                    // Soft billowing drift
                                    val s = 1f - (0.020f * absOffset)
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = 0f
                                    alpha = 1f - (0.30f * absOffset)
                                }
                                TouchEffectMode.CRACK -> {
                                    val s = 1f - (0.042f * absOffset)
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = pageOffset * 1.15f
                                    alpha = 1f - (0.18f * absOffset)
                                }
                                TouchEffectMode.STATIC -> {
                                    scaleX = 1f
                                    scaleY = 1f
                                    rotationZ = 0f
                                    alpha = 1f
                                }
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            if (effectMode == TouchEffectMode.STATIC) return@drawWithContent
                            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                .coerceIn(-1f, 1f)
                            val absOffset = kotlin.math.abs(pageOffset)
                            if (absOffset <= 0.01f) return@drawWithContent
                            val edgeBand = kotlin.math.sin(absOffset * Math.PI).toFloat()
                            if (edgeBand <= 0.01f) return@drawWithContent
                            val edgeW = size.width * 0.14f
                            val isLeftEdge = pageOffset < 0f
                            val startX = if (isLeftEdge) 0f else size.width
                            val endX = if (isLeftEdge) edgeW else size.width - edgeW
                            when (effectMode) {
                                TouchEffectMode.FROST -> {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFF69CEFF).copy(alpha = 0.28f * edgeBand),
                                                Color(0xFFFFFFFF).copy(alpha = 0.14f * edgeBand),
                                                Color.Transparent
                                            ),
                                            startX = startX,
                                            endX = endX
                                        )
                                    )
                                }
                                TouchEffectMode.ICE -> {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFFD5F3FF).copy(alpha = 0.26f * edgeBand),
                                                Color(0xFF8CD9F5).copy(alpha = 0.12f * edgeBand),
                                                Color.Transparent
                                            ),
                                            startX = startX,
                                            endX = endX
                                        )
                                    )
                                }
                                TouchEffectMode.GLOW -> {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                slidePrimary.copy(alpha = 0.26f * edgeBand),
                                                Color.White.copy(alpha = 0.16f * edgeBand),
                                                Color.Transparent
                                            ),
                                            startX = startX,
                                            endX = endX
                                        )
                                    )
                                }
                                TouchEffectMode.PULSE -> {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                slidePrimary.copy(alpha = 0.20f * edgeBand),
                                                Color.Transparent
                                            ),
                                            startX = startX,
                                            endX = endX
                                        )
                                    )
                                }
                                TouchEffectMode.CRACK -> {
                                    val lineX = if (isLeftEdge) 1.5.dp.toPx() else size.width - 1.5.dp.toPx()
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.55f * edgeBand),
                                        start = androidx.compose.ui.geometry.Offset(lineX, 0f),
                                        end = androidx.compose.ui.geometry.Offset(lineX, size.height),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }
                                TouchEffectMode.SNAP -> {
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.08f * edgeBand),
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                                TouchEffectMode.JIGGLE -> Unit
                                TouchEffectMode.STATIC -> Unit
                            }
                        }
                ) {
                if (page == 0) {
                    // All Audios Tab
                    if (filteredTracks.isEmpty()) {
                        if (!hasStoragePermission) {
                            PermissionRequestBanner(
                                onRequestPermission = onRequestPermission,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            )
                        } else {
                            EmptyTracksPlaceholder(
                                isSearching = searchQuery.isNotBlank(),
                                onRefresh = onRefreshTracks,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            state = allAudiosGridState,
                            columns = GridCells.Fixed(gridColumns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!hasStoragePermission) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    CompactPermissionCard(
                                        onRequestPermission = onRequestPermission,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                            }

                            // Subheader controls: Track count and Sort indicator chip
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${filteredTracks.size} songs",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                0.5.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                            )
                                        ) {
                                            Text(
                                                text = when (sortMode) {
                                                    SortMode.TITLE -> "Title A-Z"
                                                    SortMode.ARTIST -> "Artist"
                                                    SortMode.DURATION -> "Duration"
                                                    SortMode.DATE_ADDED -> "Recently Added"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            itemsIndexed(
                                items = filteredTracks,
                                key = { _, track -> "${track.uri}_${track.id}" },
                                contentType = { _, _ -> "track" }
                            ) { index, track ->
                                val isCurrent = playbackState.currentTrack?.uri == track.uri
                                val isSelected = track.uri in selectedTrackUris

                                TrackItemCard(
                                    track = track,
                                    isPlaying = playbackState.isPlaying,
                                    isCurrentTrack = isCurrent,
                                    isSelectionMode = isMultiSelectMode,
                                    isSelected = isSelected,
                                    modifier = Modifier.rubberCardJiggle(
                                        trigger = pageJiggleTrigger,
                                        staggerIndex = index,
                                        direction = pageJiggleDir
                                    ),
                                    onClick = {
                                        if (isMultiSelectMode) {
                                            if (isSelected) {
                                                selectedTracks.removeAll { it.uri == track.uri }
                                                if (selectedTracks.isEmpty()) isMultiSelectMode = false
                                            } else {
                                                selectedTracks.add(track)
                                            }
                                        } else {
                                            if (!isCurrent) {
                                                playerManager.playTrack(track, filteredTracks)
                                            } else if (!playbackState.isPlaying) {
                                                playerManager.play()
                                            }
                                            coroutineScope.runAfterJiggle(delayMs = 155L) {
                                                onOpenNowPlaying()
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        if (!isMultiSelectMode) {
                                            isMultiSelectMode = true
                                            selectedTracks.add(track)
                                        }
                                    },
                                    onOptionsClick = {
                                        coroutineScope.runAfterJiggle(delayMs = 145L) {
                                            selectedTrackForOptions = track
                                        }
                                    },
                                    onSelectionToggle = { checked ->
                                        if (checked) {
                                            if (!selectedTracks.any { it.uri == track.uri }) selectedTracks.add(track)
                                        } else {
                                            selectedTracks.removeAll { it.uri == track.uri }
                                            if (selectedTracks.isEmpty()) isMultiSelectMode = false
                                        }
                                    }
                                )
                            }

                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        }
                    }
                } else {
                    // Folders Tab
                    LazyVerticalGrid(
                        state = foldersGridState,
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Custom Folders Section
                        if (filteredUserFolders.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                val headerTwin = LocalTwinColor.current
                                val headerBrush = remember(headerTwin) {
                                    if (headerTwin.enabled) headerTwin.gradientBrush() else null
                                }
                                Text(
                                    text = "CUSTOM FOLDERS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    style = if (headerBrush != null) {
                                        TextStyle(brush = headerBrush)
                                    } else {
                                        TextStyle(color = MaterialTheme.colorScheme.primary)
                                    },
                                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp, start = 4.dp)
                                )
                            }

                            itemsIndexed(
                                items = filteredUserFolders,
                                key = { _, folder -> "user_${folder.id}" },
                                contentType = { _, _ -> "user_folder" }
                            ) { index, folder ->
                                FolderItemCard(
                                    name = folder.name,
                                    trackCount = folder.tracks.size,
                                    isUserFolder = true,
                                    modifier = Modifier.rubberCardJiggle(
                                        trigger = pageJiggleTrigger,
                                        staggerIndex = index,
                                        direction = pageJiggleDir
                                    ),
                                    onClick = {
                                        coroutineScope.runAfterJiggle(delayMs = 155L) {
                                            onOpenFolderDetail(folder)
                                        }
                                    },
                                    onLongClick = {
                                        selectedFolderForOptions = folder.name to true
                                    },
                                    onOptionsClick = {
                                        coroutineScope.runAfterJiggle(delayMs = 145L) {
                                            selectedFolderForOptions = folder.name to true
                                        }
                                    },
                                    onQuickPlayClick = {
                                        if (folder.tracks.isNotEmpty()) {
                                            playerManager.playTrack(folder.tracks.first(), folder.tracks)
                                        }
                                    }
                                )
                            }
                        }

                        // Device Folders Section
                        if (filteredDeviceFolderList.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                val headerTwin = LocalTwinColor.current
                                val headerBrush = remember(headerTwin) {
                                    if (headerTwin.enabled) headerTwin.gradientBrush() else null
                                }
                                Text(
                                    text = "DEVICE STORAGE FOLDERS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    style = if (headerBrush != null) {
                                        TextStyle(brush = headerBrush)
                                    } else {
                                        TextStyle(color = MaterialTheme.colorScheme.secondary)
                                    },
                                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp, start = 4.dp)
                                )
                            }

                            itemsIndexed(
                                items = filteredDeviceFolderList,
                                key = { _, pair -> "device_${pair.first}" },
                                contentType = { _, _ -> "device_folder" }
                            ) { index, (folderName, folderTracks) ->
                                FolderItemCard(
                                    name = folderName,
                                    trackCount = folderTracks.size,
                                    isUserFolder = false,
                                    modifier = Modifier.rubberCardJiggle(
                                        trigger = pageJiggleTrigger,
                                        staggerIndex = filteredUserFolders.size + index,
                                        direction = pageJiggleDir
                                    ),
                                    onClick = {
                                        val syntheticFolder = UserFolder(
                                            id = -1,
                                            name = folderName,
                                            createdAt = System.currentTimeMillis(),
                                            tracks = folderTracks
                                        )
                                        coroutineScope.runAfterJiggle(delayMs = 155L) {
                                            onOpenFolderDetail(syntheticFolder)
                                        }
                                    },
                                    onLongClick = {
                                        selectedFolderForOptions = folderName to false
                                    },
                                    onOptionsClick = {
                                        coroutineScope.runAfterJiggle(delayMs = 145L) {
                                            selectedFolderForOptions = folderName to false
                                        }
                                    },
                                    onQuickPlayClick = {
                                        if (folderTracks.isNotEmpty()) {
                                            playerManager.playTrack(folderTracks.first(), folderTracks)
                                        }
                                    }
                                )
                            }
                        }

                        if (filteredUserFolders.isEmpty() && filteredDeviceFolderList.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                EmptyFoldersPlaceholder(
                                    isSearching = searchQuery.isNotBlank(),
                                    onCreateFolder = { showCreateFolderDialog = true }
                                )
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(100.dp))
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
fun EmptyTracksPlaceholder(
    isSearching: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSearching) Icons.Default.Search else Icons.Default.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = if (isSearching) "No matching songs" else "No audio tracks found",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = if (isSearching)
                    "Try searching for another artist, song title, or album"
                else
                    "Scan your device storage for audio files or check app permissions",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            if (!isSearching) {
                Button(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Storage")
                }
            }
        }
    }
}

@Composable
fun EmptyFoldersPlaceholder(
    isSearching: Boolean,
    onCreateFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Text(
                text = if (isSearching) "No matching folders" else "No custom folders yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = if (isSearching)
                    "Check folder name spelling or clear search"
                else
                    "Create custom folders to organize your favorite repeat loops and playlists",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            if (!isSearching) {
                Button(
                    onClick = onCreateFolder,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Folder")
                }
            }
        }
    }
}

@Composable
fun PermissionRequestBanner(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Audio Permission Required",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Grant audio access to load music from your device storage, or use built-in demo loops.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Grant Permission", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun CompactPermissionCard(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Permission needed for full library",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRequestPermission) {
                Text("Grant", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RotatingRefreshIconButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "refresh_rotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_angle"
    )

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(44.dp)
            .testTag("refresh_icon_button")
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = "Refresh library",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer {
                rotationZ = if (isLoading) rotation else 0f
            }
        )
    }
}

@Composable
fun BottomOneHandedDock(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSearchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    sortMode: SortMode,
    onSortModeChange: (SortMode) -> Unit,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    selectedTabIndex: Int,
    onCreateFolderClick: () -> Unit,
    // DISABLED (Voice Commands removed)
    // onVoiceClick: () -> Unit = {},
    onEnterMultiSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = GlassStyle.floatingBarBackground(),
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
        border = GlassStyle.luminousBorder(width = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isSearchActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = if (selectedTabIndex == 0) "Search songs or artists..." else "Search folders...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // DISABLED (Voice Commands removed)
                                /*
                                IconButton(
                                    onClick = onVoiceClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_command_button_active")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Voice command (Beta)",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            text = "BETA",
                                            fontSize = 7.sp,
                                            lineHeight = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.4.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                }
                                */
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear search",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        keyboardController?.hide()
                                        focusManager.clearFocus(force = true)
                                        onSearchActiveChange(false)
                                        onSearchQueryChange("")
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close search",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                        }),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchFocusRequester)
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.key == Key.Back && keyEvent.type == KeyEventType.KeyUp) {
                                    keyboardController?.hide()
                                    focusManager.clearFocus(force = true)
                                    onSearchActiveChange(false)
                                    onSearchQueryChange("")
                                    true
                                } else false
                            }
                            .testTag("search_text_field")
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { onSearchActiveChange(true) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .bouncyGlassTouch(scaleDown = 0.92f, cornerRadius = 18.dp)
                            .testTag("search_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (searchQuery.isNotEmpty()) searchQuery else if (selectedTabIndex == 0) "Search audio files..." else "Search folders...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (searchQuery.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            // DISABLED (Voice Commands removed)
                            /*
                            IconButton(
                                onClick = onVoiceClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 22.dp)
                                    .testTag("voice_command_button")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Voice command (Beta)",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "BETA",
                                        fontSize = 7.sp,
                                        lineHeight = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.4.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            */
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier
                                .size(44.dp)
                                .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 22.dp)
                                .clip(CircleShape)
                                .testTag("sort_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SortByAlpha,
                                contentDescription = "Sort tracks",
                                tint = if (sortMode != SortMode.TITLE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort by Title") },
                                trailingIcon = {
                                    if (sortMode == SortMode.TITLE) Icon(
                                        Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onSortModeChange(SortMode.TITLE)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort by Artist") },
                                trailingIcon = {
                                    if (sortMode == SortMode.ARTIST) Icon(
                                        Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onSortModeChange(SortMode.ARTIST)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort by Duration") },
                                trailingIcon = {
                                    if (sortMode == SortMode.DURATION) Icon(
                                        Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onSortModeChange(SortMode.DURATION)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort by Recently Added") },
                                trailingIcon = {
                                    if (sortMode == SortMode.DATE_ADDED) Icon(
                                        Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onSortModeChange(SortMode.DATE_ADDED)
                                    showSortMenu = false
                                }
                            )
                        }
                    }

                    RotatingRefreshIconButton(
                        isLoading = isLoading,
                        onClick = onRefresh
                    )



                    if (selectedTabIndex == 1) {
                        IconButton(
                            onClick = onCreateFolderClick,
                            modifier = Modifier
                                .size(44.dp)
                                .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 22.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                )
                                .testTag("create_folder_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = "Create new folder",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
