package com.example.playback

import com.example.model.AudioTrack

enum class FolderLoopMode {
    NONE,
    ONE_BY_ONE,
    LOOP_ALL
}

data class PlaybackState(
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isBuffering: Boolean = false,
    val queue: List<AudioTrack> = emptyList(),
    val queueIndex: Int = -1,
    val isShuffle: Boolean = false,
    val playbackSpeed: Float = 1.0f, // 1.0f, 2.0f, 3.0f, 4.0f

    // Repeat Count Feature
    val repeatCountTotal: Int = 0, // 0 = Off, >0 = Total selected (e.g. 1..15, 108)
    val remainingCount: Int = 0,   // Number of complete repetitions remaining
    val stopAfterFinish: Boolean = false, // Stop after current track or repeat sequence finishes

    // Folder Play For Timer + Gentle Sleep Fade-Out
    val folderTimerDurationMs: Long = 0L,
    val folderTimerStartTime: Long = 0L,
    val folderTimerRemainingMs: Long = 0L,
    val isFolderTimerActive: Boolean = false,
    val isFolderTimerFadingOut: Boolean = false,
    val folderTimerExpired: Boolean = false,

    // Magic Remix Mode
    val isMagicRemixActive: Boolean = false,
    val magicFolderName: String? = null,
    val magicSliceDurationMs: Long = 0L,
    val magicSliceStartTimeMs: Long = 0L,
    val magicSliceElapsedMs: Long = 0L,
    val magicTransitionCount: Int = 0,

    // Dual Listen Live Stream Mode
    val isDualListenStream: Boolean = false,

    // Range Play & Skip Mode summary (e.g. "#8 → #6 (9 songs)")
    val customRangeSummary: String? = null,

    // Universal Folder Loop (One-by-One or Loop All)
    val folderLoopMode: FolderLoopMode = FolderLoopMode.NONE,
    val folderLoopFolderKey: String? = null,
    val folderLoopTargetCount: Int = 0,
    val folderLoopCurrentCount: Int = 0
) {
    val isRepeatActive: Boolean
        get() = repeatCountTotal > 0

    val isInfiniteRepeat: Boolean
        get() = repeatCountTotal == Int.MAX_VALUE

    val isFolderLoopActive: Boolean
        get() = folderLoopMode != FolderLoopMode.NONE && folderLoopTargetCount > 0

    val folderLoopShortLabel: String
        get() = when (folderLoopMode) {
            FolderLoopMode.ONE_BY_ONE -> {
                val trackNum = if (queue.isNotEmpty() && queueIndex >= 0) queueIndex + 1 else 1
                "One by One • #$trackNum/${queue.size.coerceAtLeast(1)} • ${folderLoopCurrentCount}/${folderLoopTargetCount}x"
            }
            FolderLoopMode.LOOP_ALL -> {
                val shuffleTag = if (isShuffle) " • Shuffle" else ""
                "Loop All • Round $folderLoopCurrentCount/$folderLoopTargetCount$shuffleTag"
            }
            FolderLoopMode.NONE -> ""
        }

    val repeatDisplayLabel: String
        get() = when {
            repeatCountTotal <= 0 -> "Off"
            repeatCountTotal == Int.MAX_VALUE -> "Infinite (∞)"
            repeatCountTotal == 1 -> "1 Time"
            else -> "$repeatCountTotal Times"
        }

    val folderTimerFormattedRemaining: String
        get() {
            if (!isFolderTimerActive) return "0:00"
            if (folderTimerRemainingMs <= 0L || folderTimerExpired) return "Final song"
            val totalSec = ((folderTimerRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            return if (mins >= 60L) {
                val hrs = mins / 60L
                val remMins = mins % 60L
                String.format("%dh %02dm", hrs, remMins)
            } else {
                String.format("%d:%02d", mins, secs)
            }
        }

    val magicSliceRemainingSeconds: Int
        get() {
            if (!isMagicRemixActive || magicSliceDurationMs <= 0) return 0
            val rem = (magicSliceDurationMs - magicSliceElapsedMs).coerceAtLeast(0L)
            return (rem / 1000L).toInt()
        }

    val magicSliceProgress: Float
        get() {
            if (!isMagicRemixActive || magicSliceDurationMs <= 0) return 0f
            return (magicSliceElapsedMs.toFloat() / magicSliceDurationMs.toFloat()).coerceIn(0f, 1f)
        }
}
