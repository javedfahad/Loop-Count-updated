package com.example.viewmodel

import android.app.Application
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LoopCountApp
import com.example.data.repository.AudioRepository
import com.example.data.repository.DeleteResult
import com.example.model.AudioTrack
import com.example.model.DeviceFolder
import com.example.model.UserFolder
import com.example.playback.AudioPlayerManager
import com.example.playback.PlaybackState
import com.example.ui.theme.ThemeAccent
import com.example.ui.theme.ThemeMode
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.util.toProperTitleCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val allTracks: List<AudioTrack> = emptyList(),
    val deviceFolders: List<DeviceFolder> = emptyList(),
    val userFolders: List<UserFolder> = emptyList(),
    val searchQuery: String = "",
    val selectedTab: Int = 0, // 0 = All Tracks, 1 = My Folders, 2 = Device Folders
    val isLoading: Boolean = false,
    val permissionGranted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: ThemeAccent = ThemeAccent.PURPLE,
    val message: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LoopCountApp
    private val repository: AudioRepository = app.repository
    val playerManager: AudioPlayerManager = app.playerManager
    val dualListenManager = app.dualListenManager

    val playbackState: StateFlow<PlaybackState> = playerManager.state
    val dualListenState = dualListenManager.uiState

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _targetScreen = MutableStateFlow<com.example.ui.Screen?>(null)
    val targetScreen: StateFlow<com.example.ui.Screen?> = _targetScreen.asStateFlow()

    private val _widgetSearchTrigger = MutableStateFlow(0)
    val widgetSearchTrigger: StateFlow<Int> = _widgetSearchTrigger.asStateFlow()

    // DISABLED (Voice Commands removed)
    // private val _widgetVoiceTrigger = MutableStateFlow(0)
    // val widgetVoiceTrigger: StateFlow<Int> = _widgetVoiceTrigger.asStateFlow()

    fun navigateToScreen(screen: com.example.ui.Screen) {
        _targetScreen.value = screen
    }

    fun clearTargetScreen() {
        _targetScreen.value = null
    }

    fun clearWidgetSearchTrigger() {
        _widgetSearchTrigger.value = 0
    }

    // DISABLED (Voice Commands removed)
    // fun clearWidgetVoiceTrigger() {
    //     _widgetVoiceTrigger.value = 0
    // }

    fun handleWidgetDestination(destination: com.example.widget.WidgetDestination) {
        when (destination) {
            com.example.widget.WidgetDestination.NOW_PLAYING -> {
                if (playerManager.state.value.currentTrack != null) {
                    _targetScreen.value = com.example.ui.Screen.NOW_PLAYING
                } else {
                    _targetScreen.value = com.example.ui.Screen.HOME
                }
            }
            com.example.widget.WidgetDestination.SEARCH -> {
                selectTab(0)
                _targetScreen.value = com.example.ui.Screen.HOME
                _widgetSearchTrigger.value += 1
            }
            com.example.widget.WidgetDestination.FOLDERS -> {
                selectTab(1)
                _targetScreen.value = com.example.ui.Screen.HOME
            }
            com.example.widget.WidgetDestination.RECORDINGS -> {
                _targetScreen.value = com.example.ui.Screen.RECORDINGS
            }
            // DISABLED (Voice Commands removed)
            // com.example.widget.WidgetDestination.VOICE -> {
            //     selectTab(0)
            //     _targetScreen.value = com.example.ui.Screen.HOME
            //     _widgetVoiceTrigger.value += 1
            // }
        }
    }

    init {
        // Restore from persistent file storage if needed and keep synced
        viewModelScope.launch {
            repository.restoreAndSyncPersistentStorage()
        }

        // Collect custom folders
        viewModelScope.launch {
            repository.getUserFolders().collect { folders ->
                _uiState.update { it.copy(userFolders = folders) }
            }
        }

        // Collect settings
        viewModelScope.launch {
            repository.getSettings().collect { settings ->
                if (settings != null) {
                    val mode = try {
                        ThemeMode.valueOf(settings.themeMode)
                    } catch (e: Exception) {
                        ThemeMode.SYSTEM
                    }
                    val accent = try {
                        ThemeAccent.valueOf(settings.accentColor)
                    } catch (e: Exception) {
                        ThemeAccent.PURPLE
                    }
                    _uiState.update {
                        it.copy(themeMode = mode, accentColor = accent)
                    }
                    com.example.widget.WidgetSnapshotStore.saveTheme(app, mode, accent)
                    com.example.widget.WidgetUpdater.updateAll(app)
                }
            }
        }

        // Initialize tracks and built-in demo tracks immediately
        refreshTracks()
    }

    fun setPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(permissionGranted = granted) }
        if (granted) {
            refreshTracks()
        }
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun refreshTracks(showFeedback: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val tracks = repository.loadDeviceAudioTracks()
                val folders = repository.groupIntoDeviceFolders(tracks)
                _uiState.update {
                    it.copy(
                        allTracks = tracks,
                        deviceFolders = folders,
                        isLoading = false,
                        message = if (showFeedback) {
                            if (tracks.isEmpty()) "Scan completed • No audio files found"
                            else "Library refreshed • ${tracks.size} audio tracks"
                        } else it.message
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        message = "Failed to load audio: ${e.message}"
                    )
                }
            }
        }
    }

    fun setSelectedTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    // --- Search Filtering ---
    fun getFilteredTracks(): List<AudioTrack> {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val all = _uiState.value.allTracks
        if (query.isBlank()) return all
        return all.filter {
            it.title.lowercase().contains(query) ||
            it.artist.lowercase().contains(query) ||
            it.folderName.lowercase().contains(query)
        }
    }

    fun getFilteredUserFolders(): List<UserFolder> {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val all = _uiState.value.userFolders
        if (query.isBlank()) return all
        return all.filter { it.name.lowercase().contains(query) }
    }

    fun getFilteredDeviceFolders(): List<DeviceFolder> {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val all = _uiState.value.deviceFolders
        if (query.isBlank()) return all
        return all.filter { it.name.lowercase().contains(query) }
    }

    // --- Track Contextual Actions ---
    fun playTrack(track: AudioTrack, queue: List<AudioTrack>) {
        playerManager.playTrack(track, queue)
    }

    fun resumeTrack(track: AudioTrack, queue: List<AudioTrack>) {
        playerManager.resumeTrack(track, queue)
    }

    fun setStopAfterCurrentTrack(enabled: Boolean) {
        playerManager.setStopAfterCurrentTrack(enabled)
        _uiState.update { it.copy(message = "Playback will stop after current track finishes") }
    }

    fun renameTrack(track: AudioTrack, newTitle: String) {
        val trimmed = newTitle.toProperTitleCase()
        if (trimmed.isBlank()) return

        // 1. Optimistic UI update
        _uiState.update { state ->
            val updatedTracks = state.allTracks.map {
                if (it.uri == track.uri) it.copy(title = trimmed) else it
            }
            state.copy(
                allTracks = updatedTracks,
                deviceFolders = repository.groupIntoDeviceFolders(updatedTracks),
                message = "Renamed to \"$trimmed\""
            )
        }

        viewModelScope.launch {
            val success = repository.renameTrack(track, trimmed)
            if (success) {
                refreshTracks()
            }
        }
    }

    fun deleteTrack(track: AudioTrack, onConsentRequired: (IntentSender) -> Unit) {
        // If current playing track is deleted, advance or stop
        if (playerManager.state.value.currentTrack?.uri == track.uri) {
            playerManager.pause()
        }

        viewModelScope.launch {
            when (val result = repository.deleteTrack(track)) {
                is DeleteResult.Success -> {
                    // Optimistically remove from state immediately
                    _uiState.update { state ->
                        val remaining = state.allTracks.filter { it.uri != track.uri }
                        state.copy(
                            allTracks = remaining,
                            deviceFolders = repository.groupIntoDeviceFolders(remaining),
                            message = "Deleted \"${track.displayTitle}\""
                        )
                    }
                    refreshTracks()
                }
                is DeleteResult.RequiresUserConsent -> {
                    onConsentRequired(result.intentSender)
                }
                is DeleteResult.Error -> {
                    _uiState.update { it.copy(message = "Deletion failed: ${result.message}") }
                }
            }
        }
    }

    fun onTrackConsentDeleted(track: AudioTrack) {
        viewModelScope.launch {
            if (playerManager.state.value.currentTrack?.uri == track.uri) {
                playerManager.pause()
            }
            repository.cleanupDeletedTrack(track.uri.toString())
            _uiState.update { state ->
                val remaining = state.allTracks.filter { it.uri != track.uri }
                state.copy(
                    allTracks = remaining,
                    deviceFolders = repository.groupIntoDeviceFolders(remaining),
                    message = "Deleted \"${track.displayTitle}\""
                )
            }
            refreshTracks()
        }
    }

    fun deleteMultipleTracks(tracks: List<AudioTrack>, onConsentRequired: (IntentSender) -> Unit) {
        if (tracks.isEmpty()) return
        val currentPlayingUri = playerManager.state.value.currentTrack?.uri
        if (tracks.any { it.uri == currentPlayingUri }) {
            playerManager.pause()
        }

        viewModelScope.launch {
            when (val result = repository.deleteMultipleTracks(tracks)) {
                is DeleteResult.Success -> {
                    val trackUris = tracks.map { it.uri.toString() }.toSet()
                    _uiState.update { state ->
                        val remaining = state.allTracks.filter { !trackUris.contains(it.uri.toString()) }
                        state.copy(
                            allTracks = remaining,
                            deviceFolders = repository.groupIntoDeviceFolders(remaining),
                            message = "Deleted ${tracks.size} tracks"
                        )
                    }
                    refreshTracks()
                }
                is DeleteResult.RequiresUserConsent -> {
                    onConsentRequired(result.intentSender)
                }
                is DeleteResult.Error -> {
                    _uiState.update { it.copy(message = "Deletion failed: ${result.message}") }
                }
            }
        }
    }

    // --- Custom Folder Actions ---
    fun createUserFolder(name: String) {
        val formattedName = name.toProperTitleCase()
        if (formattedName.isBlank()) return
        viewModelScope.launch {
            val id = repository.createUserFolder(formattedName)
            _uiState.update { state ->
                val newFolder = UserFolder(id = id, name = formattedName, tracks = emptyList())
                val updated = if (state.userFolders.any { it.id == id }) state.userFolders else state.userFolders + newFolder
                state.copy(userFolders = updated, message = "Created folder \"$formattedName\"")
            }
        }
    }

    fun createUserFolderWithTracks(name: String, tracks: List<AudioTrack>) {
        createFolderWithMultipleTracks(name, tracks)
    }

    fun createFolderWithMultipleTracks(name: String, tracks: List<AudioTrack>) {
        val formattedName = name.toProperTitleCase()
        if (formattedName.isBlank()) return
        viewModelScope.launch {
            val folderId = repository.createUserFolder(formattedName)
            if (tracks.isNotEmpty()) {
                repository.addTracksToUserFolder(folderId, tracks)
            }
            _uiState.update { state ->
                val newFolder = UserFolder(id = folderId, name = formattedName, tracks = tracks)
                val updated = if (state.userFolders.any { it.id == folderId }) {
                    state.userFolders.map { if (it.id == folderId) it.copy(tracks = tracks) else it }
                } else {
                    state.userFolders + newFolder
                }
                state.copy(
                    userFolders = updated,
                    message = "Created folder \"$formattedName\" with ${tracks.size} tracks"
                )
            }
        }
    }

    fun createUserFolderWithTrack(name: String, track: AudioTrack) {
        val formattedName = name.toProperTitleCase()
        if (formattedName.isBlank()) return
        viewModelScope.launch {
            val folderId = repository.createUserFolder(formattedName)
            repository.addTracksToUserFolder(folderId, listOf(track))
            _uiState.update { state ->
                val newFolder = UserFolder(id = folderId, name = formattedName, tracks = listOf(track))
                val updated = if (state.userFolders.any { it.id == folderId }) {
                    state.userFolders.map { if (it.id == folderId) it.copy(tracks = listOf(track)) else it }
                } else {
                    state.userFolders + newFolder
                }
                state.copy(
                    userFolders = updated,
                    message = "Created folder \"$formattedName\" and added track"
                )
            }
        }
    }

    fun addTrackToFolder(folderId: Long, track: AudioTrack) {
        _uiState.update { state ->
            val updatedFolders = state.userFolders.map { folder ->
                if (folder.id == folderId) {
                    val existingUris = folder.tracks.map { it.uri.toString() }.toSet()
                    val updatedTracks = if (existingUris.contains(track.uri.toString())) {
                        folder.tracks
                    } else {
                        folder.tracks + track
                    }
                    folder.copy(tracks = updatedTracks)
                } else {
                    folder
                }
            }
            state.copy(userFolders = updatedFolders, message = "Added track to folder")
        }
        viewModelScope.launch {
            repository.addTracksToUserFolder(folderId, listOf(track))
        }
    }

    fun renameUserFolder(folderId: Long, newName: String) {
        val formattedName = newName.toProperTitleCase()
        if (formattedName.isBlank()) return
        _uiState.update { state ->
            val updatedFolders = state.userFolders.map {
                if (it.id == folderId) it.copy(name = formattedName) else it
            }
            state.copy(userFolders = updatedFolders, message = "Folder renamed to \"$formattedName\"")
        }
        viewModelScope.launch {
            repository.renameUserFolder(folderId, formattedName)
        }
    }

    fun deleteUserFolder(folderId: Long) {
        _uiState.update { state ->
            state.copy(
                userFolders = state.userFolders.filter { it.id != folderId },
                message = "Folder deleted"
            )
        }
        viewModelScope.launch {
            repository.deleteUserFolder(folderId)
        }
    }

    fun addTracksToFolder(folderId: Long, tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        _uiState.update { state ->
            val updatedFolders = state.userFolders.map { folder ->
                if (folder.id == folderId) {
                    val existingUris = folder.tracks.map { it.uri.toString() }.toSet()
                    val newTracks = tracks.filter { !existingUris.contains(it.uri.toString()) }
                    folder.copy(tracks = folder.tracks + newTracks)
                } else {
                    folder
                }
            }
            state.copy(
                userFolders = updatedFolders,
                message = "Added ${tracks.size} tracks to folder"
            )
        }
        viewModelScope.launch {
            repository.addTracksToUserFolder(folderId, tracks)
        }
    }

    fun removeTrackFromFolder(folderId: Long, trackUri: String) {
        _uiState.update { state ->
            val updatedFolders = state.userFolders.map { folder ->
                if (folder.id == folderId) {
                    folder.copy(tracks = folder.tracks.filter { it.uri.toString() != trackUri })
                } else {
                    folder
                }
            }
            state.copy(userFolders = updatedFolders)
        }
        viewModelScope.launch {
            repository.removeTrackFromUserFolder(folderId, trackUri)
        }
    }

    fun removeMultipleTracksFromFolder(folderId: Long, trackUris: List<String>) {
        val uriSet = trackUris.toSet()
        _uiState.update { state ->
            val updatedFolders = state.userFolders.map { folder ->
                if (folder.id == folderId) {
                    folder.copy(tracks = folder.tracks.filter { !uriSet.contains(it.uri.toString()) })
                } else {
                    folder
                }
            }
            state.copy(
                userFolders = updatedFolders,
                message = "Removed ${trackUris.size} tracks from folder"
            )
        }
        viewModelScope.launch {
            repository.removeMultipleTracksFromUserFolder(folderId, trackUris)
        }
    }

    fun reorderFolderTracks(folderId: Long, reorderedList: List<AudioTrack>) {
        _uiState.update { state ->
            val updatedFolders = state.userFolders.map { folder ->
                if (folder.id == folderId) folder.copy(tracks = reorderedList) else folder
            }
            state.copy(userFolders = updatedFolders)
        }
        viewModelScope.launch {
            repository.updateFolderTrackOrder(folderId, reorderedList)
        }
    }

    fun reorderDeviceFolderTracks(folderName: String, reorderedList: List<AudioTrack>) {
        _uiState.update { state ->
            val updatedDeviceFolders = state.deviceFolders.map { folder ->
                if (folder.name == folderName) folder.copy(tracks = reorderedList) else folder
            }
            state.copy(deviceFolders = updatedDeviceFolders)
        }
        repository.saveDeviceFolderTrackOrder(folderName, reorderedList)
    }

    // --- Play Folder with optional timer and optional shuffle ---
    fun playFolder(folderKey: String? = null, tracks: List<AudioTrack>, timerMinutes: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) {
            _uiState.update { it.copy(message = "This folder has no audio tracks") }
            return
        }
        val playQueue = if (shuffle) tracks.shuffled() else tracks
        if (timerMinutes > 0) {
            playerManager.startFolderTimer(timerMinutes)
            _uiState.update { it.copy(message = if (shuffle) "Playing folder shuffled for $timerMinutes minutes" else "Playing folder for $timerMinutes minutes") }
        } else if (shuffle) {
            _uiState.update { it.copy(message = "Playing folder in random shuffle mode") }
        }
        playerManager.playTrack(playQueue.first(), playQueue, 0L, folderKey = folderKey)
    }

    fun cancelFolderTimer() {
        playerManager.cancelFolderTimer()
        _uiState.update { it.copy(message = "Timer cancelled") }
    }

    fun resumeFolder(folderKey: String, tracks: List<AudioTrack>, timerMinutes: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) {
            _uiState.update { it.copy(message = "This folder has no audio tracks") }
            return
        }
        viewModelScope.launch {
            val history = repository.getFolderPosition(folderKey)
            val trackName = history?.trackTitle?.ifBlank { null }
            if (trackName != null) {
                _uiState.update { it.copy(message = "Resuming \"$trackName\"") }
            } else {
                _uiState.update { it.copy(message = "Resuming folder playback") }
            }
        }
        playerManager.resumeFolder(folderKey, tracks, timerMinutes, shuffle)
    }

    fun playMagicRemix(folderName: String, tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) {
            _uiState.update { it.copy(message = "This folder has no audio tracks for Magic Remix") }
            return
        }
        _uiState.update { it.copy(message = "✨ Magic Remix started! Continuous mashup mode active") }
        playerManager.playMagicRemix(folderName, tracks)
    }

    fun playCustomRange(folderKey: String? = null, orderedQueue: List<AudioTrack>, summaryLabel: String) {
        if (orderedQueue.isEmpty()) {
            _uiState.update { it.copy(message = "No songs selected in range") }
            return
        }
        _uiState.update { it.copy(message = "🎯 Range Play: $summaryLabel") }
        playerManager.playCustomRange(orderedQueue, summaryLabel, folderKey)
    }

    fun startUniversalFolderLoop(
        folderKey: String? = null,
        tracks: List<AudioTrack>,
        mode: com.example.playback.FolderLoopMode,
        loopCount: Int,
        shuffle: Boolean
    ) {
        if (tracks.isEmpty()) {
            _uiState.update { it.copy(message = "This folder has no audio tracks") }
            return
        }
        val msg = when (mode) {
            com.example.playback.FolderLoopMode.ONE_BY_ONE ->
                "Loop One by One: Each song plays $loopCount ${if (loopCount == 1) "time" else "times"}"
            com.example.playback.FolderLoopMode.LOOP_ALL -> {
                val shuffleNote = if (shuffle) " (Shuffled)" else ""
                "Loop All: Whole folder repeats $loopCount ${if (loopCount == 1) "time" else "times"}$shuffleNote"
            }
            com.example.playback.FolderLoopMode.NONE -> return
        }
        _uiState.update { it.copy(message = msg) }
        playerManager.startUniversalFolderLoop(
            tracks = tracks,
            mode = mode,
            loopCount = loopCount,
            shuffle = shuffle,
            folderKey = folderKey
        )
    }

    fun cancelUniversalFolderLoop() {
        playerManager.cancelUniversalFolderLoop()
        _uiState.update { it.copy(message = "Folder loop stopped") }
    }

    suspend fun getSavedTrackPosition(trackUri: String): Long {
        return repository.getSavedPosition(trackUri)
    }

    suspend fun getFolderPosition(folderKey: String): com.example.data.local.FolderPositionEntity? {
        return repository.getFolderPosition(folderKey)
    }

    // --- Settings ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(themeMode = mode) }
            repository.saveSettings(mode.name, _uiState.value.accentColor.name)
            com.example.widget.WidgetSnapshotStore.saveTheme(app, mode, _uiState.value.accentColor)
            com.example.widget.WidgetUpdater.updateAll(app)
        }
    }

    fun setAccentColor(accent: ThemeAccent) {
        viewModelScope.launch {
            _uiState.update { it.copy(accentColor = accent) }
            repository.saveSettings(_uiState.value.themeMode.name, accent.name)
            com.example.widget.WidgetSnapshotStore.saveTheme(app, _uiState.value.themeMode, accent)
            com.example.widget.WidgetUpdater.updateAll(app)
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            app.clearAppCache()
            _uiState.update { it.copy(message = "App cache cleared successfully") }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun playExternalAudio(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = _uiState.value.allTracks.firstOrNull {
                it.uri == uri || it.uri.toString() == uri.toString()
            }
            val trackToPlay = existing ?: resolveExternalTrack(uri)

            withContext(Dispatchers.Main) {
                playerManager.playTrack(trackToPlay, listOf(trackToPlay))
                navigateToScreen(com.example.ui.Screen.NOW_PLAYING)
            }
        }
    }

    private fun resolveExternalTrack(uri: Uri): AudioTrack {
        val context = getApplication<Application>()
        var displayName = "Audio Track"
        var durationMs = 0L
        var artist = "Tuny Music"
        var album = "External Audio"

        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    val name = cursor.getString(nameIndex)
                    if (!name.isNullOrBlank()) {
                        displayName = name
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore query failure
        }

        if (displayName == "Audio Track") {
            uri.lastPathSegment?.let { segment ->
                val clean = segment.substringAfterLast("/")
                if (clean.isNotBlank()) {
                    displayName = clean
                }
            }
        }

        var title = if (displayName.contains(".")) displayName.substringBeforeLast(".") else displayName

        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)

            if (!metaTitle.isNullOrBlank()) title = metaTitle
            if (!metaArtist.isNullOrBlank() && !metaArtist.equals("<unknown>", ignoreCase = true)) {
                artist = metaArtist
            }
            if (!metaAlbum.isNullOrBlank()) album = metaAlbum
            if (!dur.isNullOrBlank()) durationMs = dur.toLongOrNull() ?: 0L

            retriever.release()
        } catch (e: Exception) {
            // Fall back gracefully
        }

        return AudioTrack(
            id = -System.currentTimeMillis(),
            uri = uri,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            folderName = "External"
        )
    }
}
