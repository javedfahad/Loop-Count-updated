package com.example.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * Extreme stress tests for Dual Listen 5-second chunked streaming,
 * instant separate command lane, out-of-order reassembly, rapid skip storms,
 * mid-song seeks, and multi-listener lockstep sync.
 */
class DualListenStreamingExtremeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `audio chunk codec round trips and stays strictly under Nearby 32KB limit`() {
        val rng = Random(2026)
        val data = rng.nextBytes(AudioChunkCodec.MAX_DATA_BYTES)
        val frame = AudioChunkFrame(
            trackSeq = 999_999L,
            segmentIndex = 42,
            offset = 1_234_567L,
            totalSize = 9_876_543L,
            isLastInSegment = true,
            data = data
        )

        val encoded = AudioChunkCodec.encode(frame)
        assertTrue(
            "Encoded packet (${encoded.size}B) must stay well under Nearby 32KB limit",
            encoded.size < 32_768
        )
        assertTrue(AudioChunkCodec.isAudioChunkPacket(encoded))

        val decoded = AudioChunkCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(frame, decoded)

        // JSON control packets must never be misclassified as audio chunks
        val ctrlBytes = DualListenCodec.encode(
            SyncMessage.PlaybackUpdate(
                trackSeq = 1L,
                action = DualListenCodec.ACTION_PAUSE,
                positionMs = 5_000L,
                isPlaying = false,
                speed = 1.0f,
                sentAtHostMs = 1_000L
            )
        )
        assertFalse(AudioChunkCodec.isAudioChunkPacket(ctrlBytes))
        assertNull(AudioChunkCodec.decode(ctrlBytes))
    }

    @Test
    fun `audio chunk codec rejects corrupt truncated oversized and fuzz packets safely`() {
        val valid = AudioChunkCodec.encode(
            AudioChunkFrame(
                trackSeq = 1L,
                segmentIndex = 0,
                offset = 0L,
                totalSize = 1000L,
                isLastInSegment = false,
                data = ByteArray(100) { 7 }
            )
        )

        // Truncated by 1 byte
        assertNull(AudioChunkCodec.decode(valid.copyOf(valid.size - 1)))
        // Extended by 1 byte (length mismatch)
        assertNull(AudioChunkCodec.decode(valid + byteArrayOf(0)))
        // Wrong version byte
        val badVer = valid.copyOf().also { it[2] = 99 }
        assertNull(AudioChunkCodec.decode(badVer))
        // Empty
        assertNull(AudioChunkCodec.decode(ByteArray(0)))

        // 1,000 random binary fuzz packets must never crash
        val rng = Random(4242)
        repeat(1_000) {
            val bytes = rng.nextBytes(rng.nextInt(0, 128))
            AudioChunkCodec.decode(bytes)
        }
    }

    @Test
    fun `track meta streaming fields and chunk request round trip safely`() {
        val meta = SyncMessage.TrackMeta(
            trackSeq = 7L,
            title = "Midnight City",
            artist = "M83",
            durationMs = 243_000L,
            fileExt = "mp3",
            fileSize = 5_800_000L,
            filePayloadId = 7L,
            positionMs = 45_000L,
            isPlaying = true,
            speed = 1.0f,
            sentAtHostMs = 1_765_000_000_000L,
            segmentBytes = 119_341L,
            streamMode = true,
            targetStartOffset = 1_074_074L
        )
        val decodedMeta = DualListenCodec.decode(DualListenCodec.encode(meta)) as SyncMessage.TrackMeta
        assertTrue(decodedMeta.streamMode)
        assertEquals(119_341L, decodedMeta.segmentBytes)
        assertEquals(1_074_074L, decodedMeta.targetStartOffset)

        val chunkReq = SyncMessage.ChunkRequest(trackSeq = 7L, byteOffset = 2_400_000L)
        val decodedReq = DualListenCodec.decode(DualListenCodec.encode(chunkReq)) as SyncMessage.ChunkRequest
        assertEquals(chunkReq, decodedReq)

        assertNull(DualListenCodec.decode("""{"t":"CHUNK_REQ","seq":-1,"off":100}""".toByteArray()))
        assertNull(DualListenCodec.decode("""{"t":"CHUNK_REQ","seq":1,"off":-5}""".toByteArray()))
    }

    @Test
    fun `byte range set coalesces 10000 out-of-order overlapping and duplicate ranges`() {
        val total = 10_000L
        val set = ByteRangeSet()
        val rng = Random(9001)

        // Insert shuffled overlapping windows + duplicates
        val windows = (0 until total step 10).map { start -> start to minOf(start + 15L, total) }.shuffled(rng)
        for ((s, e) in windows) {
            set.add(s, e)
            if (rng.nextBoolean()) set.add(s, e) // duplicate
        }

        assertEquals(total, set.totalBytesCovered())
        assertEquals(total, set.contiguousEndFrom(0L))
        assertTrue(set.hasContiguous(0L, total))

        // Stress test disjoint gap detection
        set.clear()
        set.add(0L, 500L)
        set.add(700L, 1200L)
        assertEquals(500L, set.contiguousEndFrom(0L))
        assertFalse(set.hasContiguous(0L, 600L))
        assertEquals(1000L, set.totalBytesCovered())

        // Bridge the gap -> single contiguous span
        set.add(450L, 750L)
        assertEquals(1200L, set.contiguousEndFrom(0L))
        assertEquals(1200L, set.totalBytesCovered())
    }

    @Test
    fun `segment planner computes exact 5-second sizing prioritizes header and seek jumps`() {
        // Tiny 2-second loop (< 64KB) -> single segment
        val tiny = SegmentStreamPlanner.computeSegmentBytes(fileSize = 32_000L, durationMs = 2_000L)
        assertEquals(32_000L, tiny)

        // Typical 4 MB, 4-minute MP3 (~17 KB/s -> ~85 KB per 5 seconds)
        val mp3Seg = SegmentStreamPlanner.computeSegmentBytes(fileSize = 4_000_000L, durationMs = 240_000L)
        assertTrue("MP3 5s chunk should be ~83KB, got $mp3Seg", mp3Seg in 75_000L..95_000L)

        // Huge 40 MB, 3-minute FLAC -> capped at MAX_SEGMENT_BYTES for snappy first playback
        val flacSeg = SegmentStreamPlanner.computeSegmentBytes(fileSize = 40_000_000L, durationMs = 180_000L)
        assertEquals(SegmentStreamPlanner.MAX_SEGMENT_BYTES, flacSeg)

        // Mid-song seek priority: segment 0 (header) MUST go first, then jumped 5s window
        val planner = SegmentStreamPlanner(totalSize = 2_000_000L, segmentBytes = 100_000L)
        planner.prioritizePosition(positionMs = 120_000L, durationMs = 200_000L, windowSegments = 2)

        assertEquals(0, planner.nextSegment())  // container header always first
        assertEquals(12, planner.nextSegment()) // jumped 5s chunk at 60%
        assertEquals(13, planner.nextSegment()) // next 5s buffer chunk

        // Drain all remaining -> every single segment delivered exactly once
        val seen = mutableSetOf(0, 12, 13)
        while (true) {
            val next = planner.nextSegment() ?: break
            assertTrue("Duplicate segment index $next", seen.add(next))
        }
        assertEquals(20, seen.size)
        assertEquals(0, planner.remainingCount())
    }

    @Test
    fun `chunk stream buffer streams concurrently unblocks on cancel and deletes temp file`() {
        val rng = Random(31415)
        val fullTrack = rng.nextBytes(320_000)
        val segBytes = 80_000L
        val file = tempFolder.newFile("dl_stream_concurrent.mp3")

        val buffer = ChunkStreamBuffer(
            trackSeq = 1L,
            totalSize = fullTrack.size.toLong(),
            segmentBytes = segBytes,
            targetStartOffset = 0L,
            backingFile = file
        )

        val executor = Executors.newFixedThreadPool(2)
        val firstChunkPlayed = CountDownLatch(1)
        val readerDone = CountDownLatch(1)
        val readResult = ByteArray(fullTrack.size)

        // Reader simulates ExoPlayer consuming bytes live as packets arrive
        executor.execute {
            var pos = 0L
            val tmp = ByteArray(16_384)
            while (pos < fullTrack.size) {
                val n = buffer.readAt(pos, tmp, 0, tmp.size, timeoutMs = 5_000L)
                if (n <= 0) break
                System.arraycopy(tmp, 0, readResult, pos.toInt(), n)
                pos += n
            }
            readerDone.countDown()
        }

        // Writer sends 22KB frames in 5-second segments
        executor.execute {
            var offset = 0
            while (offset < fullTrack.size) {
                val len = minOf(AudioChunkCodec.MAX_DATA_BYTES, fullTrack.size - offset)
                val segIdx = (offset / segBytes).toInt()
                val frame = AudioChunkFrame(
                    trackSeq = 1L,
                    segmentIndex = segIdx,
                    offset = offset.toLong(),
                    totalSize = fullTrack.size.toLong(),
                    isLastInSegment = ((offset + len) % segBytes.toInt() == 0) || (offset + len == fullTrack.size),
                    data = fullTrack.copyOfRange(offset, offset + len)
                )
                assertTrue(buffer.writeFrame(frame))
                if (buffer.isInitialBufferReady()) {
                    firstChunkPlayed.countDown()
                }
                offset += len
                Thread.sleep(3)
            }
        }

        assertTrue("First 5s chunk must become ready before full file finishes", firstChunkPlayed.await(3, TimeUnit.SECONDS))
        assertTrue("Reader must finish assembling full track", readerDone.await(5, TimeUnit.SECONDS))
        assertTrue(buffer.isComplete())
        assertArrayEquals(fullTrack, readResult)

        // Cancellation test: waiting reader on missing bytes MUST unblock instantly (< 250ms)
        val cancelFile = tempFolder.newFile("dl_stream_cancel.mp3")
        val cancelBuffer = ChunkStreamBuffer(
            trackSeq = 2L,
            totalSize = 500_000L,
            segmentBytes = 100_000L,
            targetStartOffset = 0L,
            backingFile = cancelFile
        )
        val unblocked = CountDownLatch(1)
        executor.execute {
            val out = ByteArray(1024)
            val res = cancelBuffer.readAt(200_000L, out, 0, out.size, timeoutMs = 10_000L)
            if (res == -1) unblocked.countDown()
        }
        Thread.sleep(40)
        cancelBuffer.closeAndDelete()
        assertTrue("Cancelling stream on song switch must unblock reader immediately", unblocked.await(500, TimeUnit.MILLISECONDS))
        assertFalse("Temp backing file must be deleted on close", cancelFile.exists())

        buffer.closeAndDelete()
        assertFalse(file.exists())
        executor.shutdownNow()
    }

    @Test
    fun `extreme simulation - 6 listeners stream start pause resume seek and survive 20-track skip storm`() {
        val rng = Random(20261225)
        val songSize = 600_000
        val segBytes = 100_000L // 5-second segments

        data class SimListener(
            val id: String,
            val guard: TrackSequenceGuard = TrackSequenceGuard(),
            var isPlaying: Boolean = false,
            var positionMs: Long = 0L,
            var activeBuffer: ChunkStreamBuffer? = null,
            val startedEarlyCount: AtomicInteger = AtomicInteger(0)
        ) {
            fun receiveMeta(meta: SyncMessage.TrackMeta) {
                if (!guard.acceptIncoming(meta.trackSeq)) return
                activeBuffer?.closeAndDelete()
                activeBuffer = ChunkStreamBuffer(
                    trackSeq = meta.trackSeq,
                    totalSize = meta.fileSize,
                    segmentBytes = meta.segmentBytes,
                    targetStartOffset = meta.targetStartOffset,
                    backingFile = java.io.File.createTempFile("dl_sim_${id}_${meta.trackSeq}_", ".mp3")
                )
                isPlaying = false // waits for initial 5s chunk
            }

            fun receiveFrame(frame: AudioChunkFrame) {
                if (!guard.isCurrent(frame.trackSeq)) return
                val buf = activeBuffer ?: return
                if (!buf.writeFrame(frame)) return
                if (!isPlaying && buf.isInitialBufferReady() && !buf.isComplete()) {
                    isPlaying = true
                    startedEarlyCount.incrementAndGet()
                }
            }

            fun receiveCommand(cmd: SyncMessage.PlaybackUpdate) {
                if (!guard.isCurrent(cmd.trackSeq)) return
                when (cmd.action) {
                    DualListenCodec.ACTION_PAUSE, DualListenCodec.ACTION_STOP -> {
                        isPlaying = false
                        positionMs = if (cmd.action == DualListenCodec.ACTION_STOP) 0L else cmd.positionMs
                    }
                    DualListenCodec.ACTION_PLAY -> {
                        isPlaying = true
                        positionMs = cmd.positionMs
                    }
                    DualListenCodec.ACTION_SEEK -> {
                        positionMs = cmd.positionMs
                        isPlaying = cmd.isPlaying
                    }
                }
            }

            fun cleanup() {
                activeBuffer?.closeAndDelete()
                activeBuffer = null
            }
        }

        val listeners = (1..6).map { SimListener("friend_$it") }
        val hostGuard = TrackSequenceGuard()
        val songs = (1..20).map { rng.nextBytes(songSize) }

        // 1. Rapid 20-song skip storm mid-stream: only final song (#20) must be active & complete
        var finalSeq = 0L
        for (i in 0 until 19) {
            val seq = hostGuard.nextHostSeq()
            val meta = SyncMessage.TrackMeta(
                trackSeq = seq, title = "Song ${i + 1}", artist = "Host",
                durationMs = 30_000L, fileExt = "mp3", fileSize = songSize.toLong(),
                filePayloadId = seq, positionMs = 0L, isPlaying = true, speed = 1f,
                sentAtHostMs = 1_000L + i * 50L, segmentBytes = segBytes, streamMode = true
            )
            listeners.forEach { it.receiveMeta(meta) }
            // Send only 1 partial frame from abandoned song
            val partial = AudioChunkCodec.decode(
                AudioChunkCodec.encode(
                    AudioChunkFrame(seq, 0, 0L, songSize.toLong(), false, songs[i].copyOfRange(0, 10_000))
                )
            )!!
            listeners.forEach { it.receiveFrame(partial) }
        }

        // 2. Now host starts Song #20
        finalSeq = hostGuard.nextHostSeq()
        val finalSong = songs.last()
        val finalMeta = SyncMessage.TrackMeta(
            trackSeq = finalSeq, title = "Final Song", artist = "Host",
            durationMs = 30_000L, fileExt = "mp3", fileSize = songSize.toLong(),
            filePayloadId = finalSeq, positionMs = 0L, isPlaying = true, speed = 1f,
            sentAtHostMs = 5_000L, segmentBytes = segBytes, streamMode = true
        )
        val encodedMeta = DualListenCodec.decode(DualListenCodec.encode(finalMeta)) as SyncMessage.TrackMeta
        listeners.forEach { it.receiveMeta(encodedMeta) }

        // Deliver ONLY the first 5-second chunk (100 KB out of 600 KB)
        val planner = SegmentStreamPlanner(songSize.toLong(), segBytes)
        val firstSeg = planner.nextSegment()!!
        var off = planner.segmentStartOffset(firstSeg)
        val firstEnd = planner.segmentEndOffset(firstSeg)
        while (off < firstEnd) {
            val len = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), firstEnd - off).toInt()
            val encoded = AudioChunkCodec.encode(
                AudioChunkFrame(finalSeq, firstSeg, off, songSize.toLong(), off + len >= firstEnd, finalSong.copyOfRange(off.toInt(), off.toInt() + len))
            )
            val decoded = AudioChunkCodec.decode(encoded)!!
            listeners.forEach { it.receiveFrame(decoded) }
            off += len
        }

        // ALL 6 listeners MUST already be playing while 83% of the song hasn't arrived yet!
        for (l in listeners) {
            assertTrue("Listener ${l.id} must start playing right after first 5s chunk", l.isPlaying)
            assertFalse("Song must still be streaming in background", l.activeBuffer!!.isComplete())
            assertEquals(1, l.startedEarlyCount.get())
        }

        // 3. Host hits PAUSE mid-stream -> ALL 6 stop IMMEDIATELY before remaining 500 KB arrives
        val pauseCmd = DualListenCodec.decode(
            DualListenCodec.encode(
                SyncMessage.PlaybackUpdate(finalSeq, DualListenCodec.ACTION_PAUSE, 3_200L, false, 1f, 8_200L)
            )
        ) as SyncMessage.PlaybackUpdate
        listeners.forEach {
            it.receiveCommand(pauseCmd)
            it.receiveCommand(pauseCmd) // duplicate PAUSE must stay paused!
        }
        assertTrue(listeners.all { !it.isPlaying && it.positionMs == 3_200L })

        // 4. Stale frame from old Song #1 arrives late -> MUST be silently ignored
        val staleFrame = AudioChunkFrame(1L, 0, 0L, songSize.toLong(), true, ByteArray(1024) { 0x7F })
        listeners.forEach { it.receiveFrame(staleFrame) }
        assertTrue(listeners.all { !it.isPlaying })

        // 5. Host hits PLAY + rapid SEEK forward to 20s -> ALL 6 resume & jump together immediately
        val playCmd = SyncMessage.PlaybackUpdate(finalSeq, DualListenCodec.ACTION_PLAY, 3_200L, true, 1f, 9_500L)
        listeners.forEach {
            it.receiveCommand(playCmd)
            it.receiveCommand(playCmd) // duplicate PLAY must stay playing!
        }
        assertTrue(listeners.all { it.isPlaying })

        val seekCmd = SyncMessage.PlaybackUpdate(finalSeq, DualListenCodec.ACTION_SEEK, 20_000L, true, 1f, 10_000L)
        planner.prioritizePosition(20_000L, 30_000L, windowSegments = 2)
        listeners.forEach { it.receiveCommand(seekCmd) }
        assertTrue(listeners.all { it.isPlaying && it.positionMs == 20_000L })

        // 6. Deliver remaining segments (out-of-order due to seek priority!) -> byte-for-byte identical track!
        while (true) {
            val seg = planner.nextSegment() ?: break
            var c = planner.segmentStartOffset(seg)
            val end = planner.segmentEndOffset(seg)
            while (c < end) {
                val len = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), end - c).toInt()
                val encoded = AudioChunkCodec.encode(
                    AudioChunkFrame(finalSeq, seg, c, songSize.toLong(), c + len >= end, finalSong.copyOfRange(c.toInt(), c.toInt() + len))
                )
                val decoded = AudioChunkCodec.decode(encoded)!!
                listeners.forEach { it.receiveFrame(decoded) }
                c += len
            }
        }

        for (l in listeners) {
            val buf = l.activeBuffer!!
            assertTrue("Listener ${l.id} must have complete track", buf.isComplete())
            val reconstructed = ByteArray(songSize)
            var pos = 0L
            val chunk = ByteArray(32_768)
            while (pos < songSize) {
                val read = buf.readAt(pos, chunk, 0, chunk.size, timeoutMs = 1_000L)
                assertTrue(read > 0)
                System.arraycopy(chunk, 0, reconstructed, pos.toInt(), read)
                pos += read
            }
            assertArrayEquals("Listener ${l.id} audio bytes corrupted!", finalSong, reconstructed)
            l.cleanup()
        }
    }

    @Test
    fun `mid-song join requires both header chunk 0 and target 5-second chunk before playing`() {
        val totalSize = 500_000L
        val segBytes = 100_000L
        val targetOffset = 300_000L // friend joins at 60% of the song
        val file = tempFolder.newFile("dl_mid_join.mp3")
        val buffer = ChunkStreamBuffer(
            trackSeq = 9L,
            totalSize = totalSize,
            segmentBytes = segBytes,
            targetStartOffset = targetOffset,
            backingFile = file
        )

        // Writing only header segment 0 is not yet enough for mid-song playback
        var off = 0L
        while (off < segBytes) {
            val len = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), segBytes - off).toInt()
            buffer.writeFrame(AudioChunkFrame(9L, 0, off, totalSize, off + len >= segBytes, ByteArray(len) { 1 }))
            off += len
        }
        assertFalse("Must wait for target 5s segment at 60% before playing", buffer.isInitialBufferReady())
        assertTrue(buffer.initialBufferProgress() in 0.45f..0.55f)

        // Once the target 5-second segment arrives, playback begins immediately (with 60% still downloading)
        off = targetOffset
        val targetEnd = targetOffset + segBytes
        while (off < targetEnd) {
            val len = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), targetEnd - off).toInt()
            buffer.writeFrame(AudioChunkFrame(9L, 3, off, totalSize, off + len >= targetEnd, ByteArray(len) { 2 }))
            off += len
        }
        assertTrue("Ready to play immediately once header + target 5s segment arrive", buffer.isInitialBufferReady())
        assertFalse("Rest of track continues streaming in background", buffer.isComplete())
        assertEquals(1.0f, buffer.initialBufferProgress(), 0.001f)

        buffer.closeAndDelete()
        assertFalse(file.exists())
    }

    @Test
    fun `four hour audiobook streams past old 200MB limit and prioritizes mid-book seeks`() {
        val fourHourMs = 4L * 60L * 60L * 1000L // 14,400,000 ms
        val audiobookBytes = 350L * 1024L * 1024L // ~350 MB (well above legacy 200 MB cap)
        assertTrue(audiobookBytes <= AudioChunkCodec.MAX_TRACK_SIZE_BYTES)

        val segBytes = SegmentStreamPlanner.computeSegmentBytes(audiobookBytes, fourHourMs)
        assertTrue(
            "Audiobook 5s segment ($segBytes B) must fit inside [MIN_SEGMENT_BYTES, MAX_SEGMENT_BYTES]",
            segBytes in SegmentStreamPlanner.MIN_SEGMENT_BYTES..SegmentStreamPlanner.MAX_SEGMENT_BYTES
        )

        val planner = SegmentStreamPlanner(totalSize = audiobookBytes, segmentBytes = segBytes)
        val midpointMs = fourHourMs / 2L
        planner.prioritizePosition(positionMs = midpointMs, durationMs = fourHourMs, windowSegments = 2)

        assertEquals(0, planner.nextSegment())
        val midSeg = planner.segmentIndexForOffset(
            SegmentStreamPlanner.estimateOffsetForPosition(midpointMs, fourHourMs, audiobookBytes)
        )
        assertEquals(midSeg, planner.nextSegment())

        val midOffset = planner.segmentStartOffset(midSeg)
        val frame = AudioChunkFrame(
            trackSeq = 42L,
            segmentIndex = midSeg,
            offset = midOffset,
            totalSize = audiobookBytes,
            isLastInSegment = false,
            data = ByteArray(AudioChunkCodec.MAX_DATA_BYTES) { 0x3A }
        )
        val encoded = AudioChunkCodec.encode(frame)
        assertTrue(encoded.size < 32_768)
        val decoded = AudioChunkCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(frame, decoded)
    }
}
