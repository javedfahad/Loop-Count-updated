package com.example.playback

import com.example.model.AudioTrack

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
    val customRangeSummary: String? = null
) {
    val isRepeatActive: Boolean
        get() = repeatCountTotal > 0

    val isInfiniteRepeat: Boolean
        get() = repeatCountTotal == Int.MAX_VALUE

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
