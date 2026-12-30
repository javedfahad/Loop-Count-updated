package com.example.ui

import android.content.IntentSender
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.BuildConfig
import com.example.model.AudioTrack
import com.example.model.UserFolder
import com.example.ui.components.BrandPreferences
import com.example.ui.components.LocalBrandStyle
import com.example.ui.components.NavigationDrawerContent
import com.example.ui.dialogs.AppUpdateDialog
import com.example.ui.dialogs.DualListenBottomSheet
import com.example.ui.dialogs.DualListenLaunchAction
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SupportLoopifyScreen
import com.example.ui.screens.WidgetsScreen
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.EffectPreferences
import com.example.ui.theme.LocalTouchEffect
import com.example.ui.theme.TouchEffectState
import com.example.ui.theme.TwinColorConfig
import com.example.util.RecordingOverridePreferences
import com.example.util.RecordingsClassifier
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch

enum class Screen {
    SPLASH,
    HOME,
    FOLDER_DETAIL,
    RECORDINGS,
    APPEARANCE,
    ABOUT,
    SUPPORT,
    WIDGETS,
    NOW_PLAYING
}

@Composable
fun MainApp(
    viewModel: MainViewModel,
    twinColor: TwinColorConfig = TwinColorConfig(),
    onTwinColorChanged: (TwinColorConfig) -> Unit = {},
    onRequestPermissions: () -> Unit = {},
    onDeleteConsentRequired: (IntentSender) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val uiState by viewModel.uiState.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val dualListenState by viewModel.dualListenState.collectAsState()

    var currentScreen by remember { mutableStateOf(Screen.SPLASH) }
    var previousScreenBeforeNowPlaying by remember { mutableStateOf(Screen.HOME) }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }
    var selectedDeviceFolderName by remember { mutableStateOf<String?>(null) }
    var showDualListenSheet by remember { mutableStateOf(false) }
    var dualListenLaunchAction by remember { mutableStateOf<DualListenLaunchAction?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var brandStyle by remember { mutableStateOf(BrandPreferences.load(context)) }
    var previewSplashBrandStyle by remember { mutableStateOf<com.example.ui.components.BrandStyle?>(null) }
    var returnToAppearanceAfterSplash by remember { mutableStateOf(false) }
    var startOnLogoOpening by remember { mutableStateOf(false) }
    var touchEffectMode by remember {
        mutableStateOf(
            EffectPreferences.load(context).also { TouchEffectState.currentMode = it }
        )
    }

    val targetScreen by viewModel.targetScreen.collectAsState()
    val widgetSearchTrigger by viewModel.widgetSearchTrigger.collectAsState()
    // DISABLED (Voice Commands removed)
    // val widgetVoiceTrigger by viewModel.widgetVoiceTrigger.collectAsState()
    LaunchedEffect(targetScreen) {
        targetScreen?.let {
            if (it == Screen.NOW_PLAYING && currentScreen != Screen.NOW_PLAYING && currentScreen != Screen.SPLASH) {
                previousScreenBeforeNowPlaying = currentScreen
            }
            currentScreen = it
            viewModel.clearTargetScreen()
        }
    }

    // Display feedback toast messages from viewModel
    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    // User overrides for songs saved inside recorder/messaging folders
    var userMarkedSongUris by remember {
        mutableStateOf(RecordingOverridePreferences.loadSongUris(context))
    }

    // Strictly separate voice/call recordings into the Recordings section only
    val libraryTracks = remember(uiState.allTracks, userMarkedSongUris) {
        RecordingsClassifier.filterLibraryTracks(uiState.allTracks, userMarkedSongUris)
    }
    val libraryDeviceFolders = remember(uiState.deviceFolders, userMarkedSongUris) {
        uiState.deviceFolders.mapNotNull { folder ->
            val filtered = RecordingsClassifier.filterLibraryTracks(folder.tracks, userMarkedSongUris)
            if (filtered.isEmpty()) null else folder.copy(tracks = filtered, trackCount = filtered.size)
        }
    }
    val libraryUserFolders = remember(uiState.userFolders, userMarkedSongUris) {
        uiState.userFolders.map { folder ->
            folder.copy(tracks = RecordingsClassifier.filterLibraryTracks(folder.tracks, userMarkedSongUris))
        }
    }

    val activeUserFolder = remember(libraryUserFolders, libraryDeviceFolders, selectedFolderId, selectedDeviceFolderName) {
        val folderId = selectedFolderId
        if (folderId != null && folderId > 0L) {
            libraryUserFolders.find { it.id == folderId } ?: UserFolder(
                id = folderId,
                name = "Folder"
            )
        } else {
            val devName = selectedDeviceFolderName
            val devFolder = libraryDeviceFolders.find { it.name == devName }
            if (devFolder != null) {
                UserFolder(
                    id = -1L,
                    name = devFolder.name,
                    tracks = devFolder.tracks
                )
            } else {
                UserFolder(
                    id = folderId ?: 0L,
                    name = devName ?: "Folder"
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        com.example.util.AppIconSwitcher.scheduleBrandIcon(brandStyle)
    }

    LaunchedEffect(currentScreen, touchEffectMode) {
        com.example.ui.theme.ActiveTouchEffectTracker.clear()
    }

    CompositionLocalProvider(
        LocalBrandStyle provides brandStyle,
        LocalTouchEffect provides touchEffectMode
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(
                    animationSpec = androidx.compose.animation.core.tween(190)
                ) + androidx.compose.animation.scaleIn(
                    initialScale = 0.978f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                    )
                )) togetherWith (androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(135)
                ) + androidx.compose.animation.scaleOut(
                    targetScale = 0.99f,
                    animationSpec = androidx.compose.animation.core.tween(135)
                ))
            },
            label = "screen_transition"
        ) { screen ->
            when (screen) {
                Screen.SPLASH -> {
                    if (returnToAppearanceAfterSplash) {
                        BackHandler {
                            returnToAppearanceAfterSplash = false
                            startOnLogoOpening = true
                            currentScreen = Screen.APPEARANCE
                        }
                    }
                    SplashScreen(
                        brandStyle = previewSplashBrandStyle ?: brandStyle,
                        onSplashFinished = {
                            if (returnToAppearanceAfterSplash) {
                                returnToAppearanceAfterSplash = false
                                startOnLogoOpening = true
                                currentScreen = Screen.APPEARANCE
                            } else {
                                previewSplashBrandStyle = null
                                currentScreen = Screen.HOME
                            }
                        }
                    )
                }

                Screen.HOME -> {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = drawerState.isOpen,
                        drawerContent = {
                            NavigationDrawerContent(
                                onOpenDualListen = {
                                    scope.launch { drawerState.close() }
                                    showDualListenSheet = true
                                },
                                onNavigateToRecordings = {
                                    scope.launch { drawerState.close() }
                                    currentScreen = Screen.RECORDINGS
                                },
                                onNavigateToSupport = {
                                    scope.launch { drawerState.close() }
                                    currentScreen = Screen.SUPPORT
                                },
                                onNavigateToAppearance = {
                                    scope.launch { drawerState.close() }
                                    currentScreen = Screen.APPEARANCE
                                },
                                onNavigateToAbout = {
                                    scope.launch { drawerState.close() }
                                    currentScreen = Screen.ABOUT
                                },
                                onNavigateToWidgets = {
                                    scope.launch { drawerState.close() }
                                    currentScreen = Screen.WIDGETS
                                },
                                onCheckForUpdate = {
                                    scope.launch { drawerState.close() }
                                    showUpdateDialog = true
                                },
                                onCloseDrawer = {
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    ) {
                        val deviceFoldersMap = remember(libraryDeviceFolders) {
                            libraryDeviceFolders.associate { it.name to it.tracks }
                        }
                        HomeScreen(
                            tracks = libraryTracks,
                            userFolders = libraryUserFolders,
                            deviceFolders = deviceFoldersMap,
                            playbackState = playbackState,
                            playerManager = viewModel.playerManager,
                            selectedTab = uiState.selectedTab,
                            onTabSelected = { viewModel.selectTab(it) },
                            isLoading = uiState.isLoading,
                            hasStoragePermission = uiState.permissionGranted,
                            onRequestPermission = onRequestPermissions,
                            onRefreshTracks = { viewModel.refreshTracks(showFeedback = true) },
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenNowPlaying = {
                                previousScreenBeforeNowPlaying = Screen.HOME
                                currentScreen = Screen.NOW_PLAYING
                            },
                            onOpenFolderDetail = { folder ->
                                if (folder.id > 0L) {
                                    selectedFolderId = folder.id
                                    selectedDeviceFolderName = null
                                } else {
                                    selectedFolderId = -1L
                                    selectedDeviceFolderName = folder.name
                                }
                                currentScreen = Screen.FOLDER_DETAIL
                            },
                            onCreateFolder = { name -> viewModel.createUserFolder(name) },
                            onRenameFolder = { id, name -> viewModel.renameUserFolder(id, name) },
                            onDeleteFolder = { id -> viewModel.deleteUserFolder(id) },
                            onRenameTrack = { track, newTitle -> viewModel.renameTrack(track, newTitle) },
                            onDeleteTrack = { track -> viewModel.deleteTrack(track, onDeleteConsentRequired) },
                            onDeleteMultipleTracks = { tracks -> viewModel.deleteMultipleTracks(tracks, onDeleteConsentRequired) },
                            onAddTrackToFolder = { folderId, track -> viewModel.addTrackToFolder(folderId, track) },
                            onAddMultipleTracksToFolder = { folderId, tracks -> viewModel.addTracksToFolder(folderId, tracks) },
                            onCreateFolderWithTrack = { name, track -> viewModel.createUserFolderWithTrack(name, track) },
                            onCreateFolderWithMultipleTracks = { name, tracks -> viewModel.createFolderWithMultipleTracks(name, tracks) },
                            onSetEffectMode = { selected ->
                                touchEffectMode = selected
                                EffectPreferences.save(context, selected)
                            },
                            currentTwinColor = twinColor,
                            onSetAccentColor = { selected ->
                                if (twinColor.enabled) {
                                    onTwinColorChanged(twinColor.copy(enabled = false))
                                }
                                viewModel.setAccentColor(selected)
                            },
                            onSetThemeMode = { mode ->
                                viewModel.setThemeMode(mode)
                            },
                            onSetTwinColor = onTwinColorChanged,
                            onOpenDualListen = { action ->
                                dualListenLaunchAction = action
                                showDualListenSheet = true
                            },
                            onReorderFolderTracks = { folder, reordered ->
                                if (folder.id > 0L) {
                                    viewModel.reorderFolderTracks(folder.id, reordered)
                                } else {
                                    viewModel.reorderDeviceFolderTracks(folder.name, reordered)
                                }
                            },
                            onOpenAppearance = { currentScreen = Screen.APPEARANCE },
                            onOpenAbout = { currentScreen = Screen.ABOUT },
                            onOpenSupport = { currentScreen = Screen.SUPPORT },
                            widgetSearchTrigger = widgetSearchTrigger,
                            // DISABLED (Voice Commands removed)
                            // widgetVoiceTrigger = widgetVoiceTrigger,
                            onWidgetSearchHandled = { viewModel.clearWidgetSearchTrigger() }
                            // onWidgetVoiceHandled = { viewModel.clearWidgetVoiceTrigger() }
                        )
                    }
                }

                Screen.FOLDER_DETAIL -> {
                    BackHandler {
                        currentScreen = Screen.HOME
                    }
                    FolderDetailScreen(
                        folder = activeUserFolder,
                        allTracks = libraryTracks,
                        currentTrack = playbackState.currentTrack,
                        isPlaying = playbackState.isPlaying,
                        playbackState = playbackState,
                        onOpenNowPlaying = {
                            previousScreenBeforeNowPlaying = Screen.FOLDER_DETAIL
                            currentScreen = Screen.NOW_PLAYING
                        },
                        onPlayPause = { viewModel.playerManager.togglePlayPause() },
                        onNext = { viewModel.playerManager.next() },
                        onCloseMiniPlayer = { viewModel.playerManager.dismissPlayer() },
                        onBack = { currentScreen = Screen.HOME },
                        onPlayTrack = { track, queue -> viewModel.playTrack(track, queue) },
                        onPlayFolder = { tracks, timerMinutes, shuffle ->
                            viewModel.playFolder(
                                folderKey = if (activeUserFolder.id > 0) "user_${activeUserFolder.id}" else "device_${activeUserFolder.name}",
                                tracks = tracks,
                                timerMinutes = timerMinutes,
                                shuffle = shuffle
                            )
                        },
                        onCancelTimer = {
                            viewModel.cancelFolderTimer()
                        },
                        onResumeFolder = { tracks ->
                            viewModel.resumeFolder(
                                folderKey = if (activeUserFolder.id > 0) "user_${activeUserFolder.id}" else "device_${activeUserFolder.name}",
                                tracks = tracks
                            )
                        },
                        onMagicRemix = { tracks ->
                            viewModel.playMagicRemix(
                                folderName = activeUserFolder.name,
                                tracks = tracks
                            )
                        },
                        onPlayCustomRange = { orderedQueue, summaryLabel ->
                            viewModel.playCustomRange(
                                folderKey = if (activeUserFolder.id > 0) "user_${activeUserFolder.id}" else "device_${activeUserFolder.name}",
                                orderedQueue = orderedQueue,
                                summaryLabel = summaryLabel
                            )
                        },
                        onStartUniversalFolderLoop = { tracks, mode, loopCount, shuffle ->
                            viewModel.startUniversalFolderLoop(
                                folderKey = if (activeUserFolder.id > 0) "user_${activeUserFolder.id}" else "device_${activeUserFolder.name}",
                                tracks = tracks,
                                mode = mode,
                                loopCount = loopCount,
                                shuffle = shuffle
                            )
                        },
                        onCancelUniversalFolderLoop = {
                            viewModel.cancelUniversalFolderLoop()
                        },
                        onToggleActiveShuffle = {
                            viewModel.playerManager.toggleShuffle()
                        },
                        onReorder = { reordered ->
                            if (activeUserFolder.id > 0) {
                                viewModel.reorderFolderTracks(activeUserFolder.id, reordered)
                            } else {
                                viewModel.reorderDeviceFolderTracks(activeUserFolder.name, reordered)
                            }
                        },
                        onAddTracks = { tracks ->
                            if (activeUserFolder.id > 0) {
                                viewModel.addTracksToFolder(activeUserFolder.id, tracks)
                            }
                        },
                        onRemoveTrack = { trackUri ->
                            if (activeUserFolder.id > 0) {
                                viewModel.removeTrackFromFolder(activeUserFolder.id, trackUri)
                            }
                        },
                        onRemoveMultipleTracks = { uris ->
                            if (activeUserFolder.id > 0) {
                                viewModel.removeMultipleTracksFromFolder(activeUserFolder.id, uris)
                            }
                        },
                        onDeleteTracks = { tracks ->
                            viewModel.deleteMultipleTracks(tracks, onDeleteConsentRequired)
                        },
                        onDeleteFolder = { folderId ->
                            viewModel.deleteUserFolder(folderId)
                            currentScreen = Screen.HOME
                        },
                        onRenameFolder = { folderId, name ->
                            viewModel.renameUserFolder(folderId, name)
                        },
                        userFolders = libraryUserFolders,
                        onAddMultipleTracksToFolder = { folderId, tracks ->
                            viewModel.addTracksToFolder(folderId, tracks)
                        },
                        onCreateFolderWithMultipleTracks = { name, tracks ->
                            viewModel.createFolderWithMultipleTracks(name, tracks)
                        }
                    )
                }

                Screen.RECORDINGS -> {
                    RecordingsScreen(
                        tracks = uiState.allTracks,
                        playbackState = playbackState,
                        onPlayTrack = { track, queue -> viewModel.playTrack(track, queue) },
                        onPlayPause = { viewModel.playerManager.togglePlayPause() },
                        onNext = { viewModel.playerManager.next() },
                        onCloseMiniPlayer = { viewModel.playerManager.dismissPlayer() },
                        onOpenNowPlaying = {
                            previousScreenBeforeNowPlaying = Screen.RECORDINGS
                            currentScreen = Screen.NOW_PLAYING
                        },
                        onRefresh = { viewModel.refreshTracks(showFeedback = true) },
                        onBack = { currentScreen = Screen.HOME },
                        userMarkedSongUris = userMarkedSongUris,
                        onMarkAsSong = { track ->
                            userMarkedSongUris = RecordingOverridePreferences.markAsSong(
                                context,
                                track.uri.toString()
                            )
                        }
                    )
                }

                Screen.APPEARANCE -> {
                    BackHandler {
                        previewSplashBrandStyle = null
                        startOnLogoOpening = false
                        currentScreen = Screen.HOME
                    }
                    AppearanceScreen(
                        currentThemeMode = uiState.themeMode,
                        currentAccent = uiState.accentColor,
                        onThemeModeSelected = { viewModel.setThemeMode(it) },
                        onAccentSelected = { selected ->
                            if (twinColor.enabled) {
                                onTwinColorChanged(twinColor.copy(enabled = false))
                            }
                            viewModel.setAccentColor(selected)
                        },
                        currentTwinColor = twinColor,
                        onTwinColorChanged = onTwinColorChanged,
                        onClearCache = { viewModel.clearAppCache() },
                        currentBrandStyle = brandStyle,
                        previewBrandStyle = previewSplashBrandStyle ?: brandStyle,
                        startOnLogoOpening = startOnLogoOpening,
                        onLogoOpeningSectionClosed = { startOnLogoOpening = false },
                        onBrandStyleSelected = { selected ->
                            brandStyle = selected
                            previewSplashBrandStyle = selected
                            BrandPreferences.save(context, selected)
                            com.example.util.AppIconSwitcher.scheduleBrandIcon(selected)
                            Toast.makeText(
                                context,
                                "${selected.displayName} set • App icon updates when you leave",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onPreviewBrandStyle = { selected ->
                            previewSplashBrandStyle = selected
                        },
                        currentEffectMode = touchEffectMode,
                        onEffectModeSelected = { selected ->
                            touchEffectMode = selected
                            EffectPreferences.save(context, selected)
                        },
                        onReplaySplash = { styleToPreview ->
                            previewSplashBrandStyle = styleToPreview
                            returnToAppearanceAfterSplash = true
                            startOnLogoOpening = true
                            currentScreen = Screen.SPLASH
                        },
                        onBack = {
                            previewSplashBrandStyle = null
                            startOnLogoOpening = false
                            currentScreen = Screen.HOME
                        }
                    )
                }

                Screen.ABOUT -> {
                    BackHandler {
                        currentScreen = Screen.HOME
                    }
                    AboutScreen(
                        onBack = { currentScreen = Screen.HOME }
                    )
                }

                Screen.SUPPORT -> {
                    BackHandler {
                        currentScreen = Screen.HOME
                    }
                    SupportLoopifyScreen(
                        onBack = { currentScreen = Screen.HOME }
                    )
                }

                Screen.WIDGETS -> {
                    WidgetsScreen(
                        playbackState = playbackState,
                        onBack = { currentScreen = Screen.HOME }
                    )
                }

                Screen.NOW_PLAYING -> {
                    BackHandler {
                        currentScreen = previousScreenBeforeNowPlaying
                    }
                    NowPlayingScreen(
                        playbackState = playbackState,
                        playerManager = viewModel.playerManager,
                        isDualListenConnected = dualListenState.isConnected,
                        onOpenDualListen = { showDualListenSheet = true },
                        onBack = {
                            currentScreen = previousScreenBeforeNowPlaying
                        }
                    )
                }
            }
        }

        if (showDualListenSheet) {
            DualListenBottomSheet(
                dualListenManager = viewModel.dualListenManager,
                initialAction = dualListenLaunchAction,
                onDismiss = {
                    showDualListenSheet = false
                    dualListenLaunchAction = null
                }
            )
        }

        if (showUpdateDialog && BuildConfig.DIRECT_RELEASE) {
            AppUpdateDialog(
                onDismiss = { showUpdateDialog = false }
            )
        }
        }
    }
}
