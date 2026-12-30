package com.example.widget

import com.example.playback.FolderLoopMode
import com.example.playback.PlaybackState
import kotlin.math.roundToInt

enum class TunyWidgetType(
    val id: String,
    val title: String,
    val description: String,
    val sizeLabel: String
) {
    CAPSULE(
        id = "capsule",
        title = "Capsule Player",
        description = "Minimal rounded pill for instant play, pause, and skip",
        sizeLabel = "3 × 1"
    ),
    SEARCH_PLAY(
        id = "search_play",
        title = "Search & Play",
        description = "Playback controls plus instant one-tap library search",
        sizeLabel = "4 × 2"
    ),
    SHORTCUTS(
        id = "shortcuts",
        title = "Quick Shortcuts",
        description = "Player with one-tap launchers for Folders, Recordings, Search & Loop",
        sizeLabel = "4 × 2"
    ),
    MEDIUM(
        id = "medium",
        title = "Medium Looper",
        description = "Square artwork, live loop status badge, repeat cycle & speed toggle",
        sizeLabel = "4 × 2"
    ),
    LARGE(
        id = "large",
        title = "Large Showcase",
        description = "Bold full-width cover art with frosted control dock & loop chip",
        sizeLabel = "4 × 4"
    )
}

enum class WidgetDestination(val key: String) {
    NOW_PLAYING("now_playing"),
    SEARCH("search"),
    FOLDERS("folders"),
    RECORDINGS("recordings");
    // DISABLED (Voice Commands removed)
    // VOICE("voice");

    companion object {
        fun fromKey(raw: String?): WidgetDestination? =
            entries.firstOrNull { it.key == raw }
    }
}

data class WidgetSnapshot(
    val hasTrack: Boolean = false,
    val title: String = "Tuny Music",
    val subtitle: String = "Tap to start listening",
    val albumArtUri: String? = null,
    val isPlaying: Boolean = false,
    val repeatCountTotal: Int = 0,
    val remainingCount: Int = 0,
    val stopAfterFinish: Boolean = false,
    val folderLoopActive: Boolean = false,
    val folderLoopLabel: String = "",
    val timerActive: Boolean = false,
    val timerLabel: String = "",
    val magicRemixActive: Boolean = false,
    val playbackSpeed: Float = 1.0f
) {
    val speedLabel: String
        get() = WidgetPresentationHelper.formatSpeed(playbackSpeed)

    val loopBadgeLabel: String
        get() = WidgetPresentationHelper.formatLoopBadge(this)

    val isLoopHighlighted: Boolean
        get() = repeatCountTotal > 0 || folderLoopActive || stopAfterFinish || magicRemixActive || timerActive
}

object WidgetPresentationHelper {
    const val EXTRA_WIDGET_DESTINATION = "com.example.widget.EXTRA_DESTINATION"

    /**
     * Cycles repeat count cleanly right from a home screen widget tap:
     * Off (0) -> 3x -> 5x -> Infinite (Int.MAX_VALUE) -> Off (0).
     */
    fun nextRepeatCount(currentTotal: Int): Int = when {
        currentTotal <= 0 -> 3
        currentTotal in 1..3 -> 5
        currentTotal == Int.MAX_VALUE -> 0
        else -> Int.MAX_VALUE
    }

    /**
     * Cycles playback speed matching AudioPlayerManager (1x -> 2x -> 3x -> 4x -> 1x).
     */
    fun nextSpeed(currentSpeed: Float): Float = when (currentSpeed.roundToInt()) {
        1 -> 2.0f
        2 -> 3.0f
        3 -> 4.0f
        else -> 1.0f
    }

    fun formatSpeed(speed: Float): String {
        val rounded = speed.roundToInt()
        return if (kotlin.math.abs(speed - rounded) < 0.05f) {
            "${rounded.coerceIn(1, 4)}x"
        } else {
            String.format(java.util.Locale.US, "%.1fx", speed)
        }
    }

    fun formatLoopBadge(snapshot: WidgetSnapshot): String = when {
        snapshot.magicRemixActive -> "Magic Remix"
        snapshot.folderLoopActive && snapshot.folderLoopLabel.isNotBlank() -> snapshot.folderLoopLabel
        snapshot.timerActive && snapshot.timerLabel.isNotBlank() -> "Timer ${snapshot.timerLabel}"
        snapshot.repeatCountTotal == Int.MAX_VALUE -> "∞ Loop"
        snapshot.repeatCountTotal > 0 -> {
            val rem = snapshot.remainingCount.coerceAtLeast(1)
            "${rem}x Left"
        }
        snapshot.stopAfterFinish -> "Stop After"
        snapshot.isPlaying -> "Playing"
        snapshot.hasTrack -> "Paused"
        else -> "Tuny Music"
    }

    fun formatSubtitle(state: PlaybackState): String {
        val track = state.currentTrack ?: return "Tap to start listening"
        return when {
            state.isMagicRemixActive -> "Magic Remix • ${state.magicFolderName ?: "Folder"}"
            state.isFolderLoopActive -> state.folderLoopShortLabel
            state.isInfiniteRepeat -> "∞ Loop • ${track.displayArtist}"
            state.isRepeatActive -> "${state.remainingCount.coerceAtLeast(1)}x left • ${track.displayArtist}"
            state.isFolderTimerActive -> "Timer ${state.folderTimerFormattedRemaining} • ${track.displayArtist}"
            state.stopAfterFinish -> "Stops after • ${track.displayArtist}"
            else -> track.displayArtist
        }
    }

    fun fromPlaybackState(state: PlaybackState): WidgetSnapshot {
        val track = state.currentTrack ?: return WidgetSnapshot(
            hasTrack = false,
            playbackSpeed = state.playbackSpeed
        )
        val shortFolderLoop = when (state.folderLoopMode) {
            FolderLoopMode.ONE_BY_ONE -> "1-by-1 • ${state.folderLoopCurrentCount}/${state.folderLoopTargetCount}x"
            FolderLoopMode.LOOP_ALL -> "Loop All • ${state.folderLoopCurrentCount}/${state.folderLoopTargetCount}"
            FolderLoopMode.NONE -> ""
        }
        return WidgetSnapshot(
            hasTrack = true,
            title = track.displayTitle,
            subtitle = formatSubtitle(state),
            albumArtUri = track.albumArtUri?.toString(),
            isPlaying = state.isPlaying,
            repeatCountTotal = state.repeatCountTotal,
            remainingCount = state.remainingCount,
            stopAfterFinish = state.stopAfterFinish,
            folderLoopActive = state.isFolderLoopActive,
            folderLoopLabel = shortFolderLoop,
            timerActive = state.isFolderTimerActive,
            timerLabel = state.folderTimerFormattedRemaining,
            magicRemixActive = state.isMagicRemixActive,
            playbackSpeed = state.playbackSpeed
        )
    }

    /**
     * Computes clean horizontal gradient stops for the Twin Color mix ratio bitmap.
     */
    fun computeMixStops(mixRatio: Float): Pair<Float, Float> {
        val safe = if (mixRatio.isFinite()) mixRatio.coerceIn(0.1f, 0.9f) else 0.5f
        val feather = 0.16f
        val start = (safe - feather).coerceIn(0.01f, 0.94f)
        val end = (safe + feather).coerceIn(start + 0.04f, 0.99f)
        return start to end
    }
}
