package com.example.playback

import com.example.model.AudioTrack
import kotlin.random.Random

/**
 * Pure, deterministic state transition engine for Universal Folder Loop
 * (One-by-One and Loop All with Shuffle support/enforcement).
 */
object FolderLoopEngine {

    sealed class NextStep {
        data class ReplayCurrent(val newCount: Int) : NextStep()
        data class PlayTrack(
            val track: AudioTrack,
            val queue: List<AudioTrack>,
            val queueIndex: Int,
            val newCount: Int
        ) : NextStep()
        data object StopComplete : NextStep()
    }

    /**
     * Builds the initial queue when starting Universal Folder Loop.
     * Enforces that Shuffle is ALWAYS disabled in ONE_BY_ONE mode.
     */
    fun buildInitialQueue(
        originalTracks: List<AudioTrack>,
        mode: FolderLoopMode,
        requestedShuffle: Boolean,
        random: Random = Random.Default
    ): Pair<List<AudioTrack>, Boolean> {
        val effectiveShuffle = if (mode == FolderLoopMode.LOOP_ALL) requestedShuffle else false
        val queue = if (effectiveShuffle) originalTracks.shuffled(random) else originalTracks
        return queue to effectiveShuffle
    }

    /**
     * Computes what happens when the current track ends naturally under Universal Folder Loop.
     */
    fun onTrackEnded(
        mode: FolderLoopMode,
        queue: List<AudioTrack>,
        queueIndex: Int,
        currentCount: Int,
        targetCount: Int,
        isShuffle: Boolean,
        originalTracks: List<AudioTrack>,
        random: Random = Random.Default
    ): NextStep {
        if (queue.isEmpty() || targetCount <= 0 || mode == FolderLoopMode.NONE) {
            return NextStep.StopComplete
        }

        return when (mode) {
            FolderLoopMode.ONE_BY_ONE -> {
                if (currentCount < targetCount) {
                    NextStep.ReplayCurrent(newCount = currentCount + 1)
                } else {
                    val nextIndex = queueIndex + 1
                    if (nextIndex < queue.size) {
                        NextStep.PlayTrack(
                            track = queue[nextIndex],
                            queue = queue,
                            queueIndex = nextIndex,
                            newCount = 1
                        )
                    } else {
                        NextStep.StopComplete
                    }
                }
            }

            FolderLoopMode.LOOP_ALL -> {
                val nextIndex = queueIndex + 1
                if (nextIndex < queue.size) {
                    NextStep.PlayTrack(
                        track = queue[nextIndex],
                        queue = queue,
                        queueIndex = nextIndex,
                        newCount = currentCount
                    )
                } else if (currentCount < targetCount) {
                    val nextRound = currentCount + 1
                    val baseTracks = originalTracks.ifEmpty { queue }
                    val nextQueue = if (isShuffle) {
                        val shuffled = baseTracks.shuffled(random).toMutableList()
                        val lastTrack = queue.getOrNull(queueIndex)
                        if (shuffled.size > 1 && lastTrack != null && shuffled.first().id == lastTrack.id && shuffled.first().title == lastTrack.title) {
                            val swapIdx = random.nextInt(1, shuffled.size)
                            val first = shuffled[0]
                            shuffled[0] = shuffled[swapIdx]
                            shuffled[swapIdx] = first
                        }
                        shuffled
                    } else {
                        baseTracks
                    }

                    if (nextQueue.size == 1) {
                        NextStep.ReplayCurrent(newCount = nextRound)
                    } else {
                        NextStep.PlayTrack(
                            track = nextQueue.first(),
                            queue = nextQueue,
                            queueIndex = 0,
                            newCount = nextRound
                        )
                    }
                } else {
                    NextStep.StopComplete
                }
            }

            FolderLoopMode.NONE -> NextStep.StopComplete
        }
    }

    /**
     * Toggles shuffle during an active Loop All round while keeping already-played
     * songs in place so every song in the folder still plays exactly once in the round.
     * Returns null if shuffle toggle is blocked (e.g., ONE_BY_ONE mode).
     */
    fun toggleShuffleForFolderLoop(
        mode: FolderLoopMode,
        currentlyShuffled: Boolean,
        queue: List<AudioTrack>,
        queueIndex: Int,
        originalTracks: List<AudioTrack>,
        random: Random = Random.Default
    ): Pair<Boolean, List<AudioTrack>>? {
        if (mode == FolderLoopMode.ONE_BY_ONE) return null
        val newShuffle = !currentlyShuffled
        if (queue.isEmpty() || queueIndex !in queue.indices) {
            return newShuffle to queue
        }
        val alreadyPlayed = queue.take(queueIndex + 1)
        val remaining = queue.drop(queueIndex + 1)
        val updatedRemaining = if (newShuffle) {
            remaining.shuffled(random)
        } else {
            val remainingIds = remaining.map { it.id }.toSet()
            val ordered = originalTracks.filter { it.id in remainingIds }
            if (ordered.size == remaining.size) ordered else remaining
        }
        return newShuffle to (alreadyPlayed + updatedRemaining)
    }
}
