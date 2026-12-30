package com.example.playback

import android.net.TestUri
import com.example.BuildConfig
import com.example.model.AudioTrack
import com.example.ui.dialogs.buildOrderedRangeWithRanks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NewFeaturesExtremeTest {

    private fun fakeTracks(count: Int): List<AudioTrack> = (1..count).map { i ->
        AudioTrack(
            id = i.toLong(),
            uri = TestUri("track_$i"),
            title = "Song $i",
            artist = "Artist $i",
            album = "Album",
            durationMs = 180_000L,
            folderName = "TestFolder"
        )
    }

    @Test
    fun `universal folder loop one-by-one plays each song 3 times then stops after final song`() {
        val tracks = fakeTracks(10)
        val (queue, effectiveShuffle) = FolderLoopEngine.buildInitialQueue(
            originalTracks = tracks,
            mode = FolderLoopMode.ONE_BY_ONE,
            requestedShuffle = true // must be ignored & forced false
        )
        assertFalse("Shuffle MUST be disabled in ONE_BY_ONE mode", effectiveShuffle)
        assertEquals(tracks.map { it.id }, queue.map { it.id })

        val playedIds = mutableListOf<Long>()
        var currentQueue = queue
        var idx = 0
        var count = 1
        val target = 3

        while (true) {
            playedIds.add(currentQueue[idx].id)
            when (
                val step = FolderLoopEngine.onTrackEnded(
                    mode = FolderLoopMode.ONE_BY_ONE,
                    queue = currentQueue,
                    queueIndex = idx,
                    currentCount = count,
                    targetCount = target,
                    isShuffle = effectiveShuffle,
                    originalTracks = tracks
                )
            ) {
                is FolderLoopEngine.NextStep.ReplayCurrent -> {
                    count = step.newCount
                }
                is FolderLoopEngine.NextStep.PlayTrack -> {
                    currentQueue = step.queue
                    idx = step.queueIndex
                    count = step.newCount
                }
                FolderLoopEngine.NextStep.StopComplete -> break
            }
        }

        val expected = (1L..10L).flatMap { id -> listOf(id, id, id) }
        assertEquals(30, playedIds.size)
        assertEquals(expected, playedIds)
    }

    @Test
    fun `universal folder loop one-by-one extreme stress 50 songs x 100 times equals 5000 exact plays`() {
        val tracks = fakeTracks(50)
        val (queue, effectiveShuffle) = FolderLoopEngine.buildInitialQueue(tracks, FolderLoopMode.ONE_BY_ONE, false)
        assertFalse(effectiveShuffle)

        var currentQueue = queue
        var idx = 0
        var count = 1
        var totalPlays = 0

        while (true) {
            totalPlays++
            val expectedSongId = ((totalPlays - 1) / 100 + 1).toLong()
            assertEquals(expectedSongId, currentQueue[idx].id)

            when (
                val step = FolderLoopEngine.onTrackEnded(
                    mode = FolderLoopMode.ONE_BY_ONE,
                    queue = currentQueue,
                    queueIndex = idx,
                    currentCount = count,
                    targetCount = 100,
                    isShuffle = false,
                    originalTracks = tracks
                )
            ) {
                is FolderLoopEngine.NextStep.ReplayCurrent -> count = step.newCount
                is FolderLoopEngine.NextStep.PlayTrack -> {
                    currentQueue = step.queue
                    idx = step.queueIndex
                    count = step.newCount
                }
                FolderLoopEngine.NextStep.StopComplete -> break
            }
        }

        assertEquals(5000, totalPlays)
    }

    @Test
    fun `universal folder loop one-by-one blocks mid-playback shuffle toggle`() {
        val tracks = fakeTracks(5)
        val result = FolderLoopEngine.toggleShuffleForFolderLoop(
            mode = FolderLoopMode.ONE_BY_ONE,
            currentlyShuffled = false,
            queue = tracks,
            queueIndex = 2,
            originalTracks = tracks
        )
        assertNull("Shuffle toggle MUST be blocked in ONE_BY_ONE mode", result)
    }

    @Test
    fun `universal folder loop all plays 4 full rounds in order then stops`() {
        val tracks = fakeTracks(5)
        val (queue, effectiveShuffle) = FolderLoopEngine.buildInitialQueue(tracks, FolderLoopMode.LOOP_ALL, false)
        assertFalse(effectiveShuffle)

        val playedIds = mutableListOf<Long>()
        var currentQueue = queue
        var idx = 0
        var round = 1

        while (true) {
            playedIds.add(currentQueue[idx].id)
            when (
                val step = FolderLoopEngine.onTrackEnded(
                    mode = FolderLoopMode.LOOP_ALL,
                    queue = currentQueue,
                    queueIndex = idx,
                    currentCount = round,
                    targetCount = 4,
                    isShuffle = false,
                    originalTracks = tracks
                )
            ) {
                is FolderLoopEngine.NextStep.ReplayCurrent -> round = step.newCount
                is FolderLoopEngine.NextStep.PlayTrack -> {
                    currentQueue = step.queue
                    idx = step.queueIndex
                    round = step.newCount
                }
                FolderLoopEngine.NextStep.StopComplete -> break
            }
        }

        val expected = List(4) { listOf(1L, 2L, 3L, 4L, 5L) }.flatten()
        assertEquals(20, playedIds.size)
        assertEquals(expected, playedIds)
    }

    @Test
    fun `universal folder loop all extreme stress 10 songs x 100 rounds shuffled plays every song once per round without boundary duplicates`() {
        val tracks = fakeTracks(10)
        val seeded = Random(42)
        val (queue, effectiveShuffle) = FolderLoopEngine.buildInitialQueue(
            originalTracks = tracks,
            mode = FolderLoopMode.LOOP_ALL,
            requestedShuffle = true,
            random = seeded
        )
        assertTrue(effectiveShuffle)

        var currentQueue = queue
        var idx = 0
        var round = 1
        var lastPlayedId: Long? = null
        val roundPlays = mutableMapOf<Int, MutableList<Long>>()

        while (true) {
            val currentId = currentQueue[idx].id
            if (lastPlayedId != null) {
                assertNotEquals("Should avoid back-to-back duplicate across round boundary", lastPlayedId, currentId)
            }
            roundPlays.getOrPut(round) { mutableListOf() }.add(currentId)
            lastPlayedId = currentId

            when (
                val step = FolderLoopEngine.onTrackEnded(
                    mode = FolderLoopMode.LOOP_ALL,
                    queue = currentQueue,
                    queueIndex = idx,
                    currentCount = round,
                    targetCount = 100,
                    isShuffle = true,
                    originalTracks = tracks,
                    random = seeded
                )
            ) {
                is FolderLoopEngine.NextStep.ReplayCurrent -> round = step.newCount
                is FolderLoopEngine.NextStep.PlayTrack -> {
                    currentQueue = step.queue
                    idx = step.queueIndex
                    round = step.newCount
                }
                FolderLoopEngine.NextStep.StopComplete -> break
            }
        }

        assertEquals(100, roundPlays.size)
        val expectedSet = (1L..10L).toSet()
        for (r in 1..100) {
            val plays = roundPlays[r]!!
            assertEquals("Round $r must contain all 10 tracks", 10, plays.size)
            assertEquals("Round $r must have zero duplicates", expectedSet, plays.toSet())
        }
    }

    @Test
    fun `universal folder loop all supports single-song folder for 100 rounds`() {
        val tracks = fakeTracks(1)
        val (queue, _) = FolderLoopEngine.buildInitialQueue(tracks, FolderLoopMode.LOOP_ALL, true)
        var round = 1
        var plays = 0

        while (true) {
            plays++
            when (
                val step = FolderLoopEngine.onTrackEnded(
                    mode = FolderLoopMode.LOOP_ALL,
                    queue = queue,
                    queueIndex = 0,
                    currentCount = round,
                    targetCount = 100,
                    isShuffle = true,
                    originalTracks = tracks
                )
            ) {
                is FolderLoopEngine.NextStep.ReplayCurrent -> round = step.newCount
                is FolderLoopEngine.NextStep.PlayTrack -> round = step.newCount
                FolderLoopEngine.NextStep.StopComplete -> break
            }
        }
        assertEquals(100, plays)
    }

    @Test
    fun `universal folder loop all mid-round shuffle toggle preserves already played tracks and keeps round complete`() {
        val tracks = fakeTracks(8)
        // Suppose we already played index 0, 1, 2 (songs 1, 2, 3) and toggle Shuffle ON mid-round
        val toggledOn = FolderLoopEngine.toggleShuffleForFolderLoop(
            mode = FolderLoopMode.LOOP_ALL,
            currentlyShuffled = false,
            queue = tracks,
            queueIndex = 2,
            originalTracks = tracks,
            random = Random(99)
        )!!
        assertTrue(toggledOn.first)
        val newQueue = toggledOn.second
        assertEquals(listOf(1L, 2L, 3L), newQueue.take(3).map { it.id })
        assertEquals((1L..8L).toSet(), newQueue.map { it.id }.toSet())

        // Now toggle Shuffle OFF mid-round -> remaining 5 tracks return to original ascending order
        val toggledOff = FolderLoopEngine.toggleShuffleForFolderLoop(
            mode = FolderLoopMode.LOOP_ALL,
            currentlyShuffled = true,
            queue = newQueue,
            queueIndex = 2,
            originalTracks = tracks
        )!!
        assertFalse(toggledOff.first)
        assertEquals((1L..8L).toList(), toggledOff.second.map { it.id })
    }

    @Test
    fun `range play wrap-around #8 to #6 with skips works accurately`() {
        val tracks = fakeTracks(10)
        val range = buildOrderedRangeWithRanks(tracks, startIndex = 7, endIndex = 5)
        assertEquals(listOf(8, 9, 10, 1, 2, 3, 4, 5, 6), range.map { it.first })

        val skippedIndices = setOf(9, 1) // skip #10 and #2
        val playable = range.filter { (rank, _) -> !skippedIndices.contains(rank - 1) }
        assertEquals(listOf(8, 9, 1, 3, 4, 5, 6), playable.map { it.first })
    }

    @Test
    fun `range play forward #13 to #22 skipping #17 and #18 in 25-song folder`() {
        val tracks = fakeTracks(25)
        val range = buildOrderedRangeWithRanks(tracks, startIndex = 12, endIndex = 21)
        val skippedIndices = setOf(16, 17) // #17 and #18
        val playable = range.filter { (rank, _) -> !skippedIndices.contains(rank - 1) }
        assertEquals(listOf(13, 14, 15, 16, 19, 20, 21, 22), playable.map { it.first })
    }

    @Test
    fun `range play extreme 1000-song folder circular wrap-around #995 to #5`() {
        val tracks = fakeTracks(1000)
        val range = buildOrderedRangeWithRanks(tracks, startIndex = 994, endIndex = 4)
        assertEquals(listOf(995, 996, 997, 998, 999, 1000, 1, 2, 3, 4, 5), range.map { it.first })
    }

    @Test
    fun `playback state labels and version build config are accurate`() {
        val tracks = fakeTracks(5)
        val oneByOneState = PlaybackState(
            queue = tracks,
            queueIndex = 1,
            folderLoopMode = FolderLoopMode.ONE_BY_ONE,
            folderLoopTargetCount = 3,
            folderLoopCurrentCount = 2
        )
        assertTrue(oneByOneState.isFolderLoopActive)
        assertEquals("One by One • #2/5 • 2/3x", oneByOneState.folderLoopShortLabel)

        val loopAllState = PlaybackState(
            queue = tracks,
            queueIndex = 0,
            isShuffle = true,
            folderLoopMode = FolderLoopMode.LOOP_ALL,
            folderLoopTargetCount = 4,
            folderLoopCurrentCount = 2
        )
        assertEquals("Loop All • Round 2/4 • Shuffle", loopAllState.folderLoopShortLabel)

        assertEquals(17, BuildConfig.VERSION_CODE)
        assertEquals("2.5.1", BuildConfig.VERSION_NAME)
        assertTrue(BuildConfig.BUILD_DATE.isNotBlank())
    }
}
