package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.repository.AudioRepository
import com.example.model.AudioTrack
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AudioPlayerManager(
    private val context: Context,
    private val repository: AudioRepository
) {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var exoPlayer: ExoPlayer? = null
    private var positionUpdateJob: Job? = null
    private var activeFolderKey: String? = null
    private var magicTracksList: List<AudioTrack> = emptyList()
    private var magicLastTrackUri: String? = null
    private var universalLoopOriginalTracks: List<AudioTrack> = emptyList()
    private var segmentStartMs: Long = 0L
    private var segmentEndMs: Long? = null
    private var pendingSegmentFromEndMs: Long? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val wakeLock: PowerManager.WakeLock? by lazy {
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TunyMusic:AudioPlaybackWakeLock")?.apply {
                setReferenceCounted(false)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(6 * 60 * 60 * 1000L) // Safe 6-hour max timeout
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    // Real-time listener for Bluetooth Dual Offline Synchronization
    var onSyncEvent: ((event: String, positionMs: Long, track: AudioTrack?) -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                acquireWakeLock()
                startPositionTracker()
            } else {
                releaseWakeLock()
                saveCurrentTrackPosition()
            }
            // Real-time synchronization broadcast hook
            val pos = exoPlayer?.currentPosition ?: _state.value.currentPositionMs
            val track = _state.value.currentTrack
            if (isPlaying) {
                onSyncEvent?.invoke("PLAY", pos, track)
            } else {
                onSyncEvent?.invoke("PAUSE", pos, track)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            durationMs = exoPlayer?.duration?.coerceAtLeast(0L) ?: it.durationMs
                        )
                    }
                }
                Player.STATE_ENDED -> {
                    handleTrackEndedNaturally()
                }
                Player.STATE_IDLE -> {
                    _state.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // When media item transitions naturally or manually
            if (mediaItem != null) {
                val currentTrack = _state.value.currentTrack
                _state.update {
                    it.copy(
                        durationMs = exoPlayer?.duration?.coerceAtLeast(0L) ?: currentTrack?.durationMs ?: 0L,
                        currentPositionMs = 0L
                    )
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            android.util.Log.e("AudioPlayerManager", "ExoPlayer playback error: ${error.message}", error)
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            releaseWakeLock()
        }
    }

    init {
        initPlayer()
    }

    private var forwardingPlayer: ForwardingPlayer? = null

    private fun initPlayer() {
        if (exoPlayer == null) {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build()

            val basePlayer = ExoPlayer.Builder(context)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build().apply {
                    addListener(playerListener)
                }
            exoPlayer = basePlayer

            forwardingPlayer = object : ForwardingPlayer(basePlayer) {
                override fun play() {
                    this@AudioPlayerManager.play()
                }

                override fun pause() {
                    this@AudioPlayerManager.pause()
                }

                override fun getAvailableCommands(): Player.Commands {
                    return super.getAvailableCommands().buildUpon()
                        .add(Player.COMMAND_PLAY_PAUSE)
                        .add(Player.COMMAND_SEEK_TO_NEXT)
                        .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                        .build()
                }

                override fun isCommandAvailable(command: @Player.Command Int): Boolean {
                    return when (command) {
                        Player.COMMAND_PLAY_PAUSE,
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM -> true
                        else -> super.isCommandAvailable(command)
                    }
                }

                override fun hasNextMediaItem(): Boolean = true
                override fun hasPreviousMediaItem(): Boolean = true

                override fun seekToNext() {
                    this@AudioPlayerManager.next()
                }

                override fun seekToNextMediaItem() {
                    this@AudioPlayerManager.next()
                }

                override fun seekToPrevious() {
                    this@AudioPlayerManager.previous()
                }

                override fun seekToPreviousMediaItem() {
                    this@AudioPlayerManager.previous()
                }
            }
        }
    }

    fun getPlayer(): Player? = forwardingPlayer ?: exoPlayer

    fun updateMediaMetadata() {
        val player = exoPlayer ?: return
        val currentTrack = _state.value.currentTrack ?: return
        val mediaItem = buildMediaItem(currentTrack)
        try {
            if (player.mediaItemCount > 0) {
                player.replaceMediaItem(0, mediaItem)
            }
        } catch (e: Exception) {
            // Safe fallback
        }
    }

    private fun startPositionTracker() {
        positionUpdateJob?.cancel()
        positionUpdateJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                exoPlayer?.let { player ->
                    if (player.isPlaying) {
                        val pos = player.currentPosition.coerceAtLeast(0L)
                        val dur = player.duration.coerceAtLeast(0L)

                        // If a "last N min/sec" voice command started before track duration was known, jump as soon as ExoPlayer reports duration
                        val pendingFromEnd = pendingSegmentFromEndMs
                        if (pendingFromEnd != null && dur > 0L) {
                            pendingSegmentFromEndMs = null
                            val jumpTo = (dur - pendingFromEnd).coerceAtLeast(0L)
                            segmentStartMs = jumpTo
                            player.seekTo(jumpTo)
                            _state.update {
                                it.copy(
                                    currentPositionMs = jumpTo,
                                    durationMs = dur
                                )
                            }
                            delay(250L)
                            continue
                        }

                        _state.update {
                            it.copy(
                                currentPositionMs = pos,
                                durationMs = if (dur > 0) dur else it.durationMs
                            )
                        }

                        // Stop/repeat cleanly at the end of a "first N min/sec" voice segment
                        val endBound = segmentEndMs
                        if (endBound != null && pos >= endBound) {
                            handleTrackEndedNaturally()
                            delay(250L)
                            continue
                        }

                        // Save position every ~1 second (4 ticks * 250ms)
                        tickCount++
                        if (tickCount % 4 == 0) {
                            saveCurrentTrackPosition()
                        }

                        // Check folder timer & smooth sleep fade-out on the final song
                        val currentState = _state.value
                        if (currentState.isFolderTimerActive) {
                            val elapsed = (System.currentTimeMillis() - currentState.folderTimerStartTime).coerceAtLeast(0L)
                            val remainingTimerMs = (currentState.folderTimerDurationMs - elapsed).coerceAtLeast(0L)
                            val isExpired = remainingTimerMs <= 0L || currentState.folderTimerExpired

                            // How much time is left in the current song?
                            val trackDur = if (dur > 0L) dur else currentState.durationMs
                            val trackRemainingMs = if (trackDur > pos) (trackDur - pos) else 0L

                            // When this current song finishes, how much timer will be left?
                            // If <= 90,000ms (1m 30s) will be left when this song ends, this song is the FINAL song!
                            val timerRemainingAtSongEnd = remainingTimerMs - trackRemainingMs
                            val isThisFinalSong = isExpired || (trackDur > 0L && timerRemainingAtSongEnd <= 90_000L)
                            val fadeWindowMs = 20_000L

                            if (isThisFinalSong && trackDur > fadeWindowMs && trackRemainingMs in 1L..fadeWindowMs) {
                                // Smoothly ramp volume down over the final 20 seconds of the final song
                                val fadeRatio = (trackRemainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.04f, 1.0f)
                                val smoothVol = (fadeRatio * fadeRatio).coerceIn(0.04f, 1.0f)
                                if (!currentState.isMagicRemixActive) {
                                    player.volume = smoothVol
                                }
                                _state.update {
                                    it.copy(
                                        folderTimerRemainingMs = remainingTimerMs,
                                        folderTimerExpired = isExpired,
                                        isFolderTimerFadingOut = true
                                    )
                                }
                            } else {
                                if (!currentState.isMagicRemixActive && player.volume < 1.0f) {
                                    player.volume = 1.0f
                                }
                                _state.update {
                                    it.copy(
                                        folderTimerRemainingMs = remainingTimerMs,
                                        folderTimerExpired = isExpired,
                                        isFolderTimerFadingOut = false
                                    )
                                }
                            }
                        }

                        // Magic Remix Dynamic Slicing & Smooth Crossfade
                        if (currentState.isMagicRemixActive) {
                            val sliceElapsed = (System.currentTimeMillis() - currentState.magicSliceStartTimeMs).coerceAtLeast(0L)
                            _state.update { it.copy(magicSliceElapsedMs = sliceElapsed) }

                            val totalSlice = currentState.magicSliceDurationMs
                            if (totalSlice > 0) {
                                if (sliceElapsed < 800L) {
                                    // Fade in at start of slice (0.4f -> 1.0f)
                                    val fadeRatio = (sliceElapsed / 800f).coerceIn(0f, 1f)
                                    val vol = 0.4f + (0.6f * fadeRatio)
                                    exoPlayer?.volume = vol
                                } else if (sliceElapsed >= totalSlice - 1200L) {
                                    // Fade out at end of slice (1.0f -> 0.35f)
                                    val fadeOutRemaining = (totalSlice - sliceElapsed).coerceAtLeast(0L)
                                    val fadeRatio = (fadeOutRemaining / 1200f).coerceIn(0f, 1f)
                                    val vol = 0.35f + (0.65f * fadeRatio)
                                    exoPlayer?.volume = vol
                                } else {
                                    exoPlayer?.volume = 1.0f
                                }

                                if (sliceElapsed >= totalSlice) {
                                    exoPlayer?.volume = 1.0f
                                    nextMagicSlice()
                                }
                            }
                        }
                    }
                }
                delay(250)
            }
        }
    }

    fun saveCurrentTrackPosition() {
        val currentTrack = _state.value.currentTrack ?: return
        if (currentTrack.id < 0 || _state.value.isDualListenStream) return
        val pos = exoPlayer?.currentPosition ?: return
        if (pos >= 0L) {
            val fKey = activeFolderKey
            scope.launch(Dispatchers.IO) {
                repository.saveTrackPosition(currentTrack.uri.toString(), pos)
                if (!fKey.isNullOrBlank()) {
                    repository.saveFolderPosition(
                        folderKey = fKey,
                        trackUri = currentTrack.uri.toString(),
                        trackTitle = currentTrack.displayTitle,
                        positionMs = pos
                    )
                }
            }
        }
    }

    // --- Core Playback Methods ---

    fun ensureServiceStarted() {
        if (MediaPlaybackService.isRunning) return
        val serviceIntent = Intent(context, MediaPlaybackService::class.java)
        try {
            context.startService(serviceIntent)
        } catch (e: Exception) {
            // Ignore if service start is restricted by background execution limits
        }
    }

    fun playTrack(
        track: AudioTrack,
        queue: List<AudioTrack> = listOf(track),
        startPositionMs: Long = 0L,
        folderKey: String? = null,
        isInternalMagicCall: Boolean = false,
        preserveCustomRange: Boolean = false,
        preserveFolderLoop: Boolean = false,
        preserveSegment: Boolean = false
    ) {
        if (!preserveSegment) {
            segmentStartMs = 0L
            segmentEndMs = null
            pendingSegmentFromEndMs = null
        }
        if (folderKey != null) {
            activeFolderKey = folderKey
        }
        if (!isInternalMagicCall) {
            if (!preserveFolderLoop) {
                universalLoopOriginalTracks = emptyList()
            }
            _state.update {
                it.copy(
                    isMagicRemixActive = false,
                    isDualListenStream = false,
                    customRangeSummary = if (preserveCustomRange) it.customRangeSummary else null,
                    folderLoopMode = if (preserveFolderLoop) it.folderLoopMode else FolderLoopMode.NONE,
                    folderLoopFolderKey = if (preserveFolderLoop) it.folderLoopFolderKey else null,
                    folderLoopTargetCount = if (preserveFolderLoop) it.folderLoopTargetCount else 0,
                    folderLoopCurrentCount = if (preserveFolderLoop) it.folderLoopCurrentCount else 0
                )
            }
            exoPlayer?.volume = 1.0f
        }
        val player = exoPlayer ?: return
        val queueIndex = queue.indexOfFirst { it.uri == track.uri }.let { if (it >= 0) it else 0 }

        _state.update {
            it.copy(
                currentTrack = track,
                queue = queue,
                queueIndex = queueIndex,
                currentPositionMs = startPositionMs,
                durationMs = track.durationMs
            )
        }

        ensureServiceStarted()

        try {
            val mediaItem = buildMediaItem(track)
            player.setMediaItem(mediaItem)
            player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
            player.prepare()
            if (startPositionMs > 0) {
                player.seekTo(startPositionMs)
            }
            player.play()
            onSyncEvent?.invoke("TRACK", startPositionMs, track)
        } catch (e: Exception) {
            android.util.Log.e("AudioPlayerManager", "Failed to start playback for track ${track.title}: ${e.message}", e)
        }
    }

    /**
     * Plays a specific time segment of a track (e.g., voice command "play last 2 minutes" or "play first 2 minutes").
     * When [fromEndDurationMs] is provided and track duration is not yet known, jumps automatically once ExoPlayer reports duration.
     */
    fun playTrackSegment(
        track: AudioTrack,
        queue: List<AudioTrack> = listOf(track),
        startPositionMs: Long,
        endPositionMs: Long? = null,
        fromEndDurationMs: Long? = null,
        repeatCount: Int = 0,
        stopAfterFinish: Boolean = true
    ) {
        val safeStart = startPositionMs.coerceAtLeast(0L)
        val safeEnd = endPositionMs?.coerceAtLeast(safeStart + 500L)
        val safeRepeat = repeatCount.coerceAtLeast(0)
        val safeStop = if (safeRepeat == Int.MAX_VALUE) false else stopAfterFinish

        segmentStartMs = safeStart
        segmentEndMs = safeEnd
        pendingSegmentFromEndMs = if (fromEndDurationMs != null && track.durationMs <= 0L) {
            fromEndDurationMs.coerceAtLeast(0L)
        } else {
            null
        }

        _state.update {
            it.copy(
                repeatCountTotal = safeRepeat,
                remainingCount = safeRepeat,
                stopAfterFinish = safeStop
            )
        }

        playTrack(
            track = track,
            queue = queue,
            startPositionMs = safeStart,
            preserveSegment = true
        )
        updateMediaMetadata()
    }

    /**
     * Plays a custom user-selected range of songs (supporting circular wrap-around like #8 -> #6
     * and custom skipped songs) in exact sequence and stops automatically after the final song.
     */
    fun playCustomRange(
        orderedQueue: List<AudioTrack>,
        summaryLabel: String,
        folderKey: String? = null
    ) {
        if (orderedQueue.isEmpty()) return
        if (folderKey != null) {
            activeFolderKey = folderKey
        }
        universalLoopOriginalTracks = emptyList()
        exoPlayer?.volume = 1.0f
        _state.update {
            it.copy(
                isShuffle = false,
                repeatCountTotal = 0,
                remainingCount = 0,
                stopAfterFinish = false,
                isFolderTimerActive = false,
                isFolderTimerFadingOut = false,
                folderTimerExpired = false,
                isMagicRemixActive = false,
                isDualListenStream = false,
                customRangeSummary = summaryLabel,
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0
            )
        }
        playTrack(
            track = orderedQueue.first(),
            queue = orderedQueue,
            startPositionMs = 0L,
            folderKey = folderKey,
            preserveCustomRange = true
        )
    }

    /**
     * Starts Universal Folder Loop:
     * - [FolderLoopMode.ONE_BY_ONE]: Plays each song [loopCount] times in order (shuffle disabled),
     *   then advances to the next song, and stops after the final song finishes its [loopCount]-th play.
     * - [FolderLoopMode.LOOP_ALL]: Plays the entire folder from start to finish as 1 round, repeating
     *   for [loopCount] full rounds (shuffle allowed), then stops cleanly.
     */
    fun startUniversalFolderLoop(
        tracks: List<AudioTrack>,
        mode: FolderLoopMode,
        loopCount: Int,
        shuffle: Boolean,
        folderKey: String? = null
    ) {
        if (tracks.isEmpty() || mode == FolderLoopMode.NONE || loopCount <= 0) return
        if (folderKey != null) {
            activeFolderKey = folderKey
        }
        universalLoopOriginalTracks = tracks
        val (initialQueue, effectiveShuffle) = FolderLoopEngine.buildInitialQueue(
            originalTracks = tracks,
            mode = mode,
            requestedShuffle = shuffle
        )
        exoPlayer?.volume = 1.0f

        _state.update {
            it.copy(
                isShuffle = effectiveShuffle,
                repeatCountTotal = 0,
                remainingCount = 0,
                stopAfterFinish = false,
                isFolderTimerActive = false,
                isFolderTimerFadingOut = false,
                folderTimerExpired = false,
                isMagicRemixActive = false,
                isDualListenStream = false,
                customRangeSummary = null,
                folderLoopMode = mode,
                folderLoopFolderKey = folderKey,
                folderLoopTargetCount = loopCount,
                folderLoopCurrentCount = 1
            )
        }

        playTrack(
            track = initialQueue.first(),
            queue = initialQueue,
            startPositionMs = 0L,
            folderKey = folderKey,
            preserveFolderLoop = true
        )
    }

    fun cancelUniversalFolderLoop() {
        universalLoopOriginalTracks = emptyList()
        _state.update {
            it.copy(
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0
            )
        }
        updateMediaMetadata()
    }

    /**
     * Plays a temporary live audio stream from the Host phone during an offline Dual Listen party.
     * Audio is buffered and decoded directly in memory by ExoPlayer; no file is saved to device storage.
     */
    fun playRemoteStream(
        streamUrl: String,
        title: String,
        artist: String,
        durationMs: Long,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        val player = exoPlayer ?: return
        val streamTrack = AudioTrack(
            id = -99999L,
            uri = Uri.parse(streamUrl),
            title = title,
            artist = artist,
            album = "Dual Listen Party",
            durationMs = durationMs,
            folderName = "Dual Listen"
        )

        universalLoopOriginalTracks = emptyList()
        _state.update {
            it.copy(
                currentTrack = streamTrack,
                queue = listOf(streamTrack),
                queueIndex = 0,
                currentPositionMs = startPositionMs,
                durationMs = durationMs,
                isDualListenStream = true,
                isMagicRemixActive = false,
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0
            )
        }

        ensureServiceStarted()

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(streamUrl))
            .setMediaId("dual_listen_stream_${System.currentTimeMillis()}")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle("Dual Listen Live Stream")
                    .build()
            )
            .build()

        player.setMediaItem(mediaItem)
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        player.prepare()
        if (startPositionMs > 0) {
            player.seekTo(startPositionMs)
        }
        if (autoPlay) {
            player.play()
        } else {
            player.pause()
        }
    }

    /**
     * Plays a Dual Listen track directly from an active [DataSource.Factory]
     * (e.g. [com.example.sync.ProgressiveChunkDataSource]) so playback begins as soon
     * as the first 5-second chunk arrives while the rest streams in the background.
     */
    fun playRemoteChunkStream(
        dataSourceFactory: DataSource.Factory,
        streamId: String,
        title: String,
        artist: String,
        durationMs: Long,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        val player = exoPlayer ?: return
        val streamTrack = AudioTrack(
            id = -99999L,
            uri = Uri.parse("tunydl://stream/$streamId"),
            title = title,
            artist = artist,
            album = "Dual Listen Party",
            durationMs = durationMs,
            folderName = "Dual Listen"
        )

        universalLoopOriginalTracks = emptyList()
        _state.update {
            it.copy(
                currentTrack = streamTrack,
                queue = listOf(streamTrack),
                queueIndex = 0,
                currentPositionMs = startPositionMs,
                durationMs = durationMs,
                isDualListenStream = true,
                isMagicRemixActive = false,
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0
            )
        }

        ensureServiceStarted()

        val mediaItem = MediaItem.Builder()
            .setUri(streamTrack.uri)
            .setMediaId("dual_listen_chunk_$streamId")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle("Dual Listen Live Stream")
                    .build()
            )
            .build()

        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(mediaItem)

        player.setMediaSource(mediaSource)
        val targetSpeed = _state.value.playbackSpeed
        if (kotlin.math.abs(player.playbackParameters.speed - targetSpeed) >= 0.002f) {
            player.playbackParameters = PlaybackParameters(targetSpeed)
        }
        player.prepare()
        if (startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.playWhenReady = autoPlay
    }

    /** Exact live ExoPlayer position for low-jitter Dual Listen sync (read-only; safe for Host & Listener). */
    fun getExactPositionMs(): Long =
        exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _state.value.currentPositionMs

    /** True while ExoPlayer is actively buffering audio samples. */
    fun isCurrentlyBuffering(): Boolean =
        exoPlayer?.playbackState == Player.STATE_BUFFERING

    /** Idempotent remote play/pause without bouncing events back to the host. */
    fun setRemotePlaying(shouldPlay: Boolean) {
        val player = exoPlayer ?: return
        player.playWhenReady = shouldPlay
        if (shouldPlay) {
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            if (!player.isPlaying) {
                player.play()
            }
        } else {
            if (player.isPlaying) {
                player.pause()
            }
        }
    }

    /** Remote seek without triggering host sync broadcast callbacks. */
    fun seekToRemote(positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(safePos)
        _state.update { it.copy(currentPositionMs = safePos) }
    }

    /** Stops and resets playback on a remote listener cleanly. */
    fun stopRemote() {
        exoPlayer?.playWhenReady = false
        exoPlayer?.pause()
        exoPlayer?.seekTo(0L)
        _state.update { it.copy(isPlaying = false, currentPositionMs = 0L) }
    }

    // --- MAGIC REMIX (Continuous Non-Stop DJ Mashup Engine) ---

    fun playMagicRemix(
        folderName: String,
        tracks: List<AudioTrack>
    ) {
        if (tracks.isEmpty()) return
        magicTracksList = tracks
        val randomTrack = tracks.random()
        magicLastTrackUri = randomTrack.uri.toString()

        val (sliceDuration, startPos) = calculateSliceParameters(randomTrack)

        universalLoopOriginalTracks = emptyList()
        _state.update {
            it.copy(
                isMagicRemixActive = true,
                magicFolderName = folderName,
                magicSliceDurationMs = sliceDuration,
                magicSliceStartTimeMs = System.currentTimeMillis(),
                magicSliceElapsedMs = 0L,
                magicTransitionCount = 1,
                repeatCountTotal = 0,
                remainingCount = 0,
                stopAfterFinish = false,
                isFolderTimerActive = false,
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0
            )
        }

        playTrack(
            track = randomTrack,
            queue = tracks,
            startPositionMs = startPos,
            folderKey = folderName,
            isInternalMagicCall = true
        )
    }

    fun stopMagicRemix() {
        _state.update { it.copy(isMagicRemixActive = false) }
        exoPlayer?.volume = 1.0f
    }

    fun getMagicTracks(): List<AudioTrack> = magicTracksList

    private fun nextMagicSlice() {
        if (!_state.value.isMagicRemixActive || magicTracksList.isEmpty()) return

        // Pick next random track (preferring a different track if more than 1)
        val candidateTracks = if (magicTracksList.size > 1) {
            magicTracksList.filter { it.uri.toString() != magicLastTrackUri }
        } else {
            magicTracksList
        }
        val nextTrack = (candidateTracks.ifEmpty { magicTracksList }).random()
        magicLastTrackUri = nextTrack.uri.toString()

        val (sliceDuration, startPos) = calculateSliceParameters(nextTrack)

        _state.update {
            it.copy(
                magicSliceDurationMs = sliceDuration,
                magicSliceStartTimeMs = System.currentTimeMillis(),
                magicSliceElapsedMs = 0L,
                magicTransitionCount = it.magicTransitionCount + 1
            )
        }

        playTrack(
            track = nextTrack,
            queue = magicTracksList,
            startPositionMs = startPos,
            folderKey = _state.value.magicFolderName,
            isInternalMagicCall = true
        )
    }

    private fun calculateSliceParameters(track: AudioTrack): Pair<Long, Long> {
        // Random slice duration: short teaser (~10-15s), hook (~20-32s), verse (~35-46s), groove (~50-60s)
        val sliceDurMs = when (kotlin.random.Random.nextInt(4)) {
            0 -> kotlin.random.Random.nextLong(10_000L, 16_000L)
            1 -> kotlin.random.Random.nextLong(20_000L, 33_000L)
            2 -> kotlin.random.Random.nextLong(35_000L, 46_000L)
            else -> kotlin.random.Random.nextLong(50_000L, 62_000L)
        }

        val trackDur = track.durationMs
        val effectiveSlice = if (trackDur > 0) sliceDurMs.coerceAtMost(trackDur) else sliceDurMs

        val startPos = if (trackDur > effectiveSlice + 15_000L) {
            val minStart = (trackDur * 0.10f).toLong().coerceAtLeast(5_000L)
            val maxStart = (trackDur - effectiveSlice - 4_000L).coerceAtLeast(minStart)
            if (maxStart > minStart) {
                kotlin.random.Random.nextLong(minStart, maxStart)
            } else {
                minStart
            }
        } else if (trackDur > effectiveSlice) {
            kotlin.random.Random.nextLong(0L, trackDur - effectiveSlice)
        } else {
            0L
        }

        return Pair(effectiveSlice, startPos)
    }

    fun resumeTrack(
        track: AudioTrack,
        queue: List<AudioTrack> = listOf(track),
        folderKey: String? = null
    ) {
        scope.launch {
            val savedPos = repository.getSavedPosition(track.uri.toString())
            playTrack(track, queue, startPositionMs = savedPos, folderKey = folderKey)
        }
    }

    fun resumeFolder(
        folderKey: String,
        tracks: List<AudioTrack>,
        timerMinutes: Int = 0,
        shuffle: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        scope.launch {
            activeFolderKey = folderKey
            val savedHistory = repository.getFolderPosition(folderKey)
            val trackToPlay = if (savedHistory != null) {
                tracks.find { it.uri.toString() == savedHistory.trackUri } ?: tracks.first()
            } else {
                tracks.first()
            }
            val startPos = if (savedHistory != null && savedHistory.trackUri == trackToPlay.uri.toString()) {
                savedHistory.positionMs
            } else {
                repository.getSavedPosition(trackToPlay.uri.toString())
            }

            val playQueue = if (shuffle) {
                val shuffled = tracks.shuffled().toMutableList()
                shuffled.remove(trackToPlay)
                shuffled.add(0, trackToPlay)
                shuffled
            } else {
                tracks
            }

            if (timerMinutes > 0) {
                startFolderTimer(timerMinutes)
            }

            playTrack(trackToPlay, playQueue, startPositionMs = startPos, folderKey = folderKey)
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun pause() {
        saveCurrentTrackPosition()
        exoPlayer?.pause()
        val pos = exoPlayer?.currentPosition ?: _state.value.currentPositionMs
        onSyncEvent?.invoke("PAUSE", pos, _state.value.currentTrack)
    }

    fun play() {
        ensureServiceStarted()
        val player = exoPlayer ?: return
        val current = _state.value.currentTrack
        if (player.mediaItemCount == 0 && current != null) {
            val mediaItem = buildMediaItem(current)
            player.setMediaItem(mediaItem)
            val savedPos = _state.value.currentPositionMs
            if (savedPos > 0) {
                player.seekTo(savedPos)
            }
        }
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        } else if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
        }
        player.play()
        val pos = player.currentPosition
        onSyncEvent?.invoke("PLAY", pos, _state.value.currentTrack)
    }

    fun stop() {
        saveCurrentTrackPosition()
        exoPlayer?.stop()
        exoPlayer?.volume = 1.0f
        universalLoopOriginalTracks = emptyList()
        segmentStartMs = 0L
        segmentEndMs = null
        pendingSegmentFromEndMs = null
        _state.update {
            it.copy(
                isPlaying = false,
                isFolderTimerActive = false,
                folderTimerExpired = false,
                isMagicRemixActive = false,
                isDualListenStream = false,
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0,
                currentPositionMs = 0L
            )
        }
        onSyncEvent?.invoke("STOP", 0L, null)
    }

    /**
     * Completely stops playback, clears the active track and queue from memory and ExoPlayer,
     * stops the foreground notification service, and removes the mini player from the screen.
     */
    fun dismissPlayer() {
        saveCurrentTrackPosition()
        exoPlayer?.pause()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        exoPlayer?.volume = 1.0f
        segmentStartMs = 0L
        segmentEndMs = null
        pendingSegmentFromEndMs = null
        releaseWakeLock()
        positionUpdateJob?.cancel()
        universalLoopOriginalTracks = emptyList()
        _state.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                queueIndex = -1,
                isPlaying = false,
                currentPositionMs = 0L,
                durationMs = 0L,
                isFolderTimerActive = false,
                folderTimerExpired = false,
                isMagicRemixActive = false,
                isDualListenStream = false,
                folderLoopMode = FolderLoopMode.NONE,
                folderLoopFolderKey = null,
                folderLoopTargetCount = 0,
                folderLoopCurrentCount = 0
            )
        }
        onSyncEvent?.invoke("STOP", 0L, null)
        try {
            val serviceIntent = Intent(context, MediaPlaybackService::class.java)
            context.stopService(serviceIntent)
        } catch (_: Exception) {}
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(currentPositionMs = positionMs) }
        saveCurrentTrackPosition()
        onSyncEvent?.invoke("SEEK", positionMs, _state.value.currentTrack)
    }

    fun seekForward10() {
        val player = exoPlayer ?: return
        val current = player.currentPosition
        val target = (current + 10_000L).coerceAtMost(player.duration.coerceAtLeast(0L))
        player.seekTo(target)
        _state.update { it.copy(currentPositionMs = target) }
        saveCurrentTrackPosition()
        onSyncEvent?.invoke("SEEK", target, _state.value.currentTrack)
    }

    fun seekBackward10() {
        val player = exoPlayer ?: return
        val current = player.currentPosition
        val target = (current - 10_000L).coerceAtLeast(0L)
        player.seekTo(target)
        _state.update { it.copy(currentPositionMs = target) }
        saveCurrentTrackPosition()
        onSyncEvent?.invoke("SEEK", target, _state.value.currentTrack)
    }

    fun next() {
        val currentState = _state.value
        if (currentState.isMagicRemixActive) {
            exoPlayer?.volume = 1.0f
            nextMagicSlice()
            return
        }

        val queue = currentState.queue
        if (queue.isNotEmpty()) {
            var nextIndex = currentState.queueIndex + 1
            if (nextIndex >= queue.size) {
                nextIndex = 0 // loop queue
            }
            val nextTrack = queue.getOrNull(nextIndex)
            if (nextTrack != null && (queue.size > 1 || nextTrack.uri != currentState.currentTrack?.uri)) {
                if (currentState.folderLoopMode == FolderLoopMode.ONE_BY_ONE) {
                    _state.update { it.copy(folderLoopCurrentCount = 1) }
                }
                playTrack(nextTrack, queue, 0L, preserveCustomRange = true, preserveFolderLoop = true)
                return
            }
        }

        // If queue only has 1 track or is empty, load all available device audio tracks
        scope.launch {
            val allTracks = repository.loadDeviceAudioTracks()
            if (allTracks.isNotEmpty()) {
                val curIndex = allTracks.indexOfFirst { it.uri == currentState.currentTrack?.uri }
                val nextIndex = if (curIndex >= 0 && curIndex + 1 < allTracks.size) curIndex + 1 else 0
                val nextTrack = allTracks[nextIndex]
                playTrack(nextTrack, allTracks, 0L)
            } else if (queue.isNotEmpty()) {
                // Repeat the single track
                val singleTrack = queue.first()
                playTrack(singleTrack, queue, 0L)
            }
        }
    }

    fun previous() {
        val currentState = _state.value
        if (currentState.isMagicRemixActive) {
            exoPlayer?.volume = 1.0f
            nextMagicSlice()
            return
        }

        val player = exoPlayer ?: return
        val currentPos = player.currentPosition
        // If played more than 3 seconds, previous restarts the current song
        if (currentPos > 3000L) {
            player.seekTo(0)
            _state.update { it.copy(currentPositionMs = 0L) }
            return
        }

        val queue = currentState.queue
        if (queue.isNotEmpty()) {
            var prevIndex = currentState.queueIndex - 1
            if (prevIndex < 0) {
                prevIndex = queue.size - 1
            }
            val prevTrack = queue.getOrNull(prevIndex)
            if (prevTrack != null && (queue.size > 1 || prevTrack.uri != currentState.currentTrack?.uri)) {
                if (currentState.folderLoopMode == FolderLoopMode.ONE_BY_ONE) {
                    _state.update { it.copy(folderLoopCurrentCount = 1) }
                }
                playTrack(prevTrack, queue, 0L, preserveCustomRange = true, preserveFolderLoop = true)
                return
            }
        }

        // If queue only has 1 track or is empty, load device tracks
        scope.launch {
            val allTracks = repository.loadDeviceAudioTracks()
            if (allTracks.isNotEmpty()) {
                val curIndex = allTracks.indexOfFirst { it.uri == currentState.currentTrack?.uri }
                val prevIndex = if (curIndex > 0) curIndex - 1 else allTracks.size - 1
                val prevTrack = allTracks[prevIndex]
                playTrack(prevTrack, allTracks, 0L)
            } else if (queue.isNotEmpty()) {
                playTrack(queue.first(), queue, 0L)
            }
        }
    }

    fun toggleShuffle(): Boolean {
        val current = _state.value
        // Shuffle is strictly disabled during One-by-One Folder Loop
        if (current.folderLoopMode == FolderLoopMode.ONE_BY_ONE) {
            return false
        }

        _state.update { state ->
            val newShuffle = !state.isShuffle
            val currentTrack = state.currentTrack

            val newQueue = if (state.folderLoopMode == FolderLoopMode.LOOP_ALL && state.queue.isNotEmpty() && state.queueIndex >= 0) {
                FolderLoopEngine.toggleShuffleForFolderLoop(
                    mode = state.folderLoopMode,
                    currentlyShuffled = state.isShuffle,
                    queue = state.queue,
                    queueIndex = state.queueIndex,
                    originalTracks = universalLoopOriginalTracks
                )?.second ?: state.queue
            } else if (newShuffle) {
                val shuffled = state.queue.shuffled().toMutableList()
                if (currentTrack != null) {
                    shuffled.remove(currentTrack)
                    shuffled.add(0, currentTrack)
                }
                shuffled
            } else {
                state.queue
            }

            state.copy(
                isShuffle = newShuffle,
                queue = newQueue,
                queueIndex = currentTrack?.let { t -> newQueue.indexOfFirst { q -> q.uri == t.uri } } ?: 0
            )
        }
        updateMediaMetadata()
        return true
    }

    /**
     * Set playback speed (1x, 2x, 3x, 4x, etc.)
     * Uses ExoPlayer's PlaybackParameters to dynamically alter playback speed in real-time.
     */
    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 4.0f)
        _state.update { it.copy(playbackSpeed = safeSpeed) }
        exoPlayer?.let { player ->
            if (kotlin.math.abs(player.playbackParameters.speed - safeSpeed) >= 0.002f) {
                player.playbackParameters = PlaybackParameters(safeSpeed)
            }
        }
    }

    /**
     * Imperceptible speed adjustment for Dual Listen phase-lock synchronization.
     * Skips redundant PlaybackParameters writes so SonicAudioProcessor never clicks or resets.
     */
    fun applyMicroSyncCorrection(multiplier: Float) {
        val baseSpeed = _state.value.playbackSpeed
        val target = (baseSpeed * multiplier).coerceIn(0.5f, 4.0f)
        exoPlayer?.let { player ->
            if (kotlin.math.abs(player.playbackParameters.speed - target) >= 0.002f) {
                player.playbackParameters = PlaybackParameters(target)
            }
        }
    }

    /**
     * Restores normal playback speed once phase-lock is achieved.
     * Skips redundant PlaybackParameters writes so playback stays glitch-free.
     */
    fun resetMicroSyncCorrection() {
        val baseSpeed = _state.value.playbackSpeed
        exoPlayer?.let { player ->
            if (kotlin.math.abs(player.playbackParameters.speed - baseSpeed) >= 0.002f) {
                player.playbackParameters = PlaybackParameters(baseSpeed)
            }
        }
    }

    /**
     * Cycle through requested speeds: 1x -> 2x -> 3x -> 4x -> 1x
     */
    fun cyclePlaybackSpeed() {
        val nextSpeed = when (_state.value.playbackSpeed) {
            1.0f -> 2.0f
            2.0f -> 3.0f
            3.0f -> 4.0f
            else -> 1.0f
        }
        setPlaybackSpeed(nextSpeed)
    }

    // --- REPEAT COUNT & STOP LOGIC (CRITICAL) ---

    /**
     * Set Repeat Count and Stop After Finish
     * count = 0 means OFF
     * count > 0 (1..15, 108, etc.) means exactly count full repetitions
     * Start at: remainingCount = count (e.g. 11)
     */
    fun setRepeatCount(count: Int, stopAfterFinish: Boolean) {
        val safeCount = count.coerceAtLeast(0)
        val safeStopAfterFinish = if (safeCount == Int.MAX_VALUE) false else stopAfterFinish
        if (safeCount > 0) {
            universalLoopOriginalTracks = emptyList()
            segmentStartMs = 0L
            segmentEndMs = null
            pendingSegmentFromEndMs = null
        }
        _state.update {
            it.copy(
                repeatCountTotal = safeCount,
                remainingCount = safeCount,
                stopAfterFinish = safeStopAfterFinish,
                folderLoopMode = if (safeCount > 0) FolderLoopMode.NONE else it.folderLoopMode,
                folderLoopFolderKey = if (safeCount > 0) null else it.folderLoopFolderKey,
                folderLoopTargetCount = if (safeCount > 0) 0 else it.folderLoopTargetCount,
                folderLoopCurrentCount = if (safeCount > 0) 0 else it.folderLoopCurrentCount
            )
        }
        updateMediaMetadata()
        // During playback, applying any custom repeat or stop setting restarts the song from the beginning
        exoPlayer?.let { player ->
            if (player.mediaItemCount > 0) {
                player.seekTo(0)
                if (!player.isPlaying) {
                    player.play()
                }
            }
        }
        _state.update { it.copy(currentPositionMs = 0L) }
    }

    fun setStopAfterCurrentTrack(enabled: Boolean) {
        if (enabled && _state.value.isInfiniteRepeat) return
        _state.update { it.copy(stopAfterFinish = enabled) }
        updateMediaMetadata()
        if (enabled) {
            // During playback, applying any custom repeat or stop setting restarts the song from the beginning
            exoPlayer?.let { player ->
                if (player.mediaItemCount > 0) {
                    player.seekTo(0)
                    if (!player.isPlaying) {
                        player.play()
                    }
                }
            }
            _state.update { it.copy(currentPositionMs = 0L) }
        }
    }

    /**
     * Invoked strictly when the audio reaches STATE_ENDED naturally.
     */
    private fun handleTrackEndedNaturally() {
        val currentState = _state.value
        val player = exoPlayer ?: return

        // 1. Check folder timer when a song finishes naturally
        if (currentState.isFolderTimerActive) {
            val elapsed = (System.currentTimeMillis() - currentState.folderTimerStartTime).coerceAtLeast(0L)
            val remainingTimerMs = (currentState.folderTimerDurationMs - elapsed).coerceAtLeast(0L)

            // If timer is already over OR 1 min 30 sec (90,000ms) or less is left:
            // Do NOT start a new song — stop right here after this song finished!
            if (remainingTimerMs <= 90_000L || currentState.folderTimerExpired) {
                player.pause()
                player.seekTo(0)
                player.volume = 1.0f
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isFolderTimerActive = false,
                        isFolderTimerFadingOut = false,
                        folderTimerRemainingMs = 0L,
                        folderTimerExpired = false
                    )
                }
                updateMediaMetadata()
                return
            }

            // More than 1 min 30 sec remains on the timer:
            // Play the next song in the folder, or loop back to the first song if the folder reached the end!
            player.volume = 1.0f
            val queue = currentState.queue
            if (queue.isNotEmpty()) {
                val nextIndex = currentState.queueIndex + 1
                if (nextIndex < queue.size) {
                    playTrack(queue[nextIndex], queue, 0L, folderKey = activeFolderKey)
                } else {
                    // Loop folder from the first song (even if the folder has only 1 or 2 songs!)
                    val firstTrack = queue.first()
                    if (queue.size == 1) {
                        player.seekTo(0)
                        player.play()
                    } else {
                        playTrack(firstTrack, queue, 0L, folderKey = activeFolderKey)
                    }
                }
                return
            }
        }

        // 1.5 Check Universal Folder Loop (One-by-One or Loop All)
        if (currentState.isFolderLoopActive) {
            when (
                val step = FolderLoopEngine.onTrackEnded(
                    mode = currentState.folderLoopMode,
                    queue = currentState.queue,
                    queueIndex = currentState.queueIndex,
                    currentCount = currentState.folderLoopCurrentCount,
                    targetCount = currentState.folderLoopTargetCount,
                    isShuffle = currentState.isShuffle,
                    originalTracks = universalLoopOriginalTracks
                )
            ) {
                is FolderLoopEngine.NextStep.ReplayCurrent -> {
                    _state.update { it.copy(folderLoopCurrentCount = step.newCount) }
                    updateMediaMetadata()
                    player.seekTo(0)
                    player.play()
                    return
                }
                is FolderLoopEngine.NextStep.PlayTrack -> {
                    _state.update { it.copy(folderLoopCurrentCount = step.newCount) }
                    playTrack(
                        track = step.track,
                        queue = step.queue,
                        startPositionMs = 0L,
                        folderKey = activeFolderKey,
                        preserveFolderLoop = true
                    )
                    return
                }
                FolderLoopEngine.NextStep.StopComplete -> {
                    universalLoopOriginalTracks = emptyList()
                    player.pause()
                    player.seekTo(0)
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            folderLoopMode = FolderLoopMode.NONE,
                            folderLoopFolderKey = null,
                            folderLoopTargetCount = 0,
                            folderLoopCurrentCount = 0
                        )
                    }
                    updateMediaMetadata()
                    return
                }
            }
        }

        // 2. Check Repeat Count
        val replayStartMs = segmentStartMs
        if (currentState.repeatCountTotal > 0) {
            // Infinite repeat mode: repeat continuously without a countdown
            if (currentState.repeatCountTotal == Int.MAX_VALUE) {
                updateMediaMetadata()
                player.seekTo(replayStartMs)
                player.play()
                return
            }

            val currentRemaining = currentState.remainingCount
            val nextRemaining = currentRemaining - 1

            if (nextRemaining > 0) {
                // More repetitions remain -> update remaining and replay current track/segment
                _state.update { it.copy(remainingCount = nextRemaining) }
                updateMediaMetadata()
                player.seekTo(replayStartMs)
                player.play()
                return
            } else {
                // All repetitions completed! Reset remaining count to 0 and repeatCountTotal to 0
                _state.update {
                    it.copy(
                        repeatCountTotal = 0,
                        remainingCount = 0
                    )
                }
                updateMediaMetadata()

                // Check if user ALSO selected "Stop After Finish"
                if (currentState.stopAfterFinish) {
                    // STOP after repeat sequence completes!
                    player.pause()
                    player.seekTo(replayStartMs)
                    segmentStartMs = 0L
                    segmentEndMs = null
                    pendingSegmentFromEndMs = null
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            stopAfterFinish = false,
                            currentPositionMs = replayStartMs
                        )
                    }
                    updateMediaMetadata()
                    return
                } else {
                    // Repeat sequence finished, but Stop is NOT enabled -> proceed to next song in queue/library!
                    segmentStartMs = 0L
                    segmentEndMs = null
                    pendingSegmentFromEndMs = null
                    val queue = currentState.queue
                    if (queue.isNotEmpty()) {
                        val nextIndex = currentState.queueIndex + 1
                        if (nextIndex < queue.size) {
                            val nextTrack = queue[nextIndex]
                            playTrack(nextTrack, queue, 0L, preserveCustomRange = true)
                            return
                        }
                    }
                    // If queue ended, loop queue or load next device track
                    next()
                    return
                }
            }
        }

        // 3. Repeat is OFF: Check Stop After Finish
        if (currentState.stopAfterFinish) {
            // Stop after this single playback/segment naturally finishes!
            player.pause()
            player.seekTo(replayStartMs)
            segmentStartMs = 0L
            segmentEndMs = null
            pendingSegmentFromEndMs = null
            _state.update {
                it.copy(
                    isPlaying = false,
                    stopAfterFinish = false,
                    currentPositionMs = replayStartMs
                )
            }
            updateMediaMetadata()
            return
        }

        // 4. Normal sequential playback (Repeat OFF, Stop OFF)
        val queue = currentState.queue
        if (queue.isNotEmpty()) {
            val nextIndex = currentState.queueIndex + 1
            if (nextIndex < queue.size) {
                val nextTrack = queue[nextIndex]
                playTrack(nextTrack, queue, 0L, folderKey = activeFolderKey, preserveCustomRange = true)
            } else {
                // End of queue (or end of Custom Range) -> stop cleanly!
                player.pause()
                player.seekTo(0)
                _state.update { it.copy(isPlaying = false, customRangeSummary = null) }
                updateMediaMetadata()
            }
        }
    }

    // --- Folder "Play for..." Timer ---

    fun startFolderTimer(durationMinutes: Int) {
        val durationMs = durationMinutes * 60 * 1000L
        exoPlayer?.volume = 1.0f
        _state.update {
            it.copy(
                folderTimerDurationMs = durationMs,
                folderTimerRemainingMs = durationMs,
                folderTimerStartTime = System.currentTimeMillis(),
                isFolderTimerActive = true,
                isFolderTimerFadingOut = false,
                folderTimerExpired = false
            )
        }
        updateMediaMetadata()
    }

    fun cancelFolderTimer() {
        exoPlayer?.volume = 1.0f
        _state.update {
            it.copy(
                isFolderTimerActive = false,
                isFolderTimerFadingOut = false,
                folderTimerRemainingMs = 0L,
                folderTimerExpired = false
            )
        }
        updateMediaMetadata()
    }

    private fun buildMediaItem(track: AudioTrack): MediaItem {
        val currentState = _state.value
        val loopSubtitle = when {
            currentState.isDualListenStream -> "📻 Dual Listen • Live from Host"
            currentState.isMagicRemixActive -> "✨ Magic Remix • ${currentState.magicFolderName ?: "Folder"}"
            currentState.isFolderLoopActive -> "🔁 ${currentState.folderLoopShortLabel}"
            currentState.customRangeSummary != null -> "🎯 Range Play • ${currentState.customRangeSummary}"
            currentState.isInfiniteRepeat -> "Infinite Loop (∞)"
            currentState.isRepeatActive -> "Remaining: ${currentState.remainingCount}"
            currentState.stopAfterFinish -> "Stop after this track"
            currentState.isFolderTimerActive -> "Timer active"
            else -> track.displayArtist
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.displayTitle)
            .setArtist(track.displayArtist)
            .setSubtitle(loopSubtitle)
            .setDescription(loopSubtitle)
            .setAlbumTitle(track.album.ifBlank { "Tuny Music" })
            .setDisplayTitle(track.displayTitle)
            .setArtworkUri(track.albumArtUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.uri.toString())
            .setUri(track.uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun release() {
        releaseWakeLock()
        positionUpdateJob?.cancel()
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
    }
}
