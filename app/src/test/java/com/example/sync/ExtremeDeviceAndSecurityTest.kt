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
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.random.Random

/**
 * Extreme stress and security suite comparing:
 *  - Low-power phone behavior (slow CPU/disk, heavy packet jitter, constrained thread pool, rapid cancels)
 *  - Flagship powerful phone behavior (high-speed burst fan-out to 6 listeners, multi-hour audiobook seeks)
 *  - Adversarial / malformed input resilience (path traversal, spoofed sizes, fuzz storms, QR entropy)
 */
class ExtremeDeviceAndSecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `low-power phone survives slow reads heavy jitter and immediate cancel without stalling`() {
        val rng = Random(10101)
        val trackSize = 480_000
        val trackBytes = rng.nextBytes(trackSize)
        val segBytes = SegmentStreamPlanner.computeSegmentBytes(trackSize.toLong(), durationMs = 30_000L)
        val backing = tempFolder.newFile("dl_low_end.mp3")

        val buffer = ChunkStreamBuffer(
            trackSeq = 11L,
            totalSize = trackSize.toLong(),
            segmentBytes = segBytes,
            targetStartOffset = 0L,
            backingFile = backing
        )

        // Simulate low-power CPU with only 1 reader thread and jittery packet delivery
        val exec = Executors.newFixedThreadPool(2)
        val readerDone = CountDownLatch(1)
        val firstReady = CountDownLatch(1)
        val out = ByteArray(trackSize)
        val bytesRead = AtomicLong(0L)

        exec.execute {
            var pos = 0L
            val tinyChunk = ByteArray(4_096) // small read buffer like older Media3 decoders
            while (pos < trackSize) {
                val n = buffer.readAt(pos, tinyChunk, 0, tinyChunk.size, timeoutMs = 6_000L)
                if (n <= 0) break
                System.arraycopy(tinyChunk, 0, out, pos.toInt(), n)
                pos += n
                bytesRead.set(pos)
                if (pos % (32 * 1024) == 0L) Thread.sleep(2) // slow storage/CPU pause
            }
            readerDone.countDown()
        }

        // Send segments slightly out of order after segment 0 to mimic budget Wi-Fi/BT radios
        val planner = SegmentStreamPlanner(trackSize.toLong(), segBytes)
        val orderedSegs = mutableListOf<Int>()
        while (true) {
            orderedSegs.add(planner.nextSegment() ?: break)
        }
        val headerSeg = orderedSegs.removeAt(0)
        val jitteredOrder = listOf(headerSeg) + orderedSegs.shuffled(rng)

        exec.execute {
            for (segIdx in jitteredOrder) {
                var off = planner.segmentStartOffset(segIdx)
                val end = planner.segmentEndOffset(segIdx)
                while (off < end) {
                    val len = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), end - off).toInt()
                    val frame = AudioChunkFrame(
                        trackSeq = 11L,
                        segmentIndex = segIdx,
                        offset = off,
                        totalSize = trackSize.toLong(),
                        isLastInSegment = off + len >= end,
                        data = trackBytes.copyOfRange(off.toInt(), off.toInt() + len)
                    )
                    assertTrue(buffer.writeFrame(frame))
                    if (buffer.isInitialBufferReady()) firstReady.countDown()
                    off += len
                    if (rng.nextInt(10) == 0) Thread.sleep(5) // micro jitter stall
                }
            }
        }

        assertTrue("Low-power phone must still start once first chunk arrives", firstReady.await(5, TimeUnit.SECONDS))
        assertTrue("Low-power phone must finish reconstructing full track", readerDone.await(15, TimeUnit.SECONDS))
        assertEquals(trackSize.toLong(), bytesRead.get())
        assertArrayEquals(trackBytes, out)

        // Heavy clock jitter simulation (old phone sleeping / radio spikes)
        val clock = ClockSyncEstimator(maxSamples = 8)
        val trueOffset = 650L
        val rtts = listOf(120L, 1_800L, 95L, 2_400L, 110L, 6_500L, 100L, 105L)
        rtts.forEachIndexed { idx, rtt ->
            val sent = 10_000L + idx * 3_000L
            clock.recordPong(sent, sent + (rtt / 2L) + trueOffset, sent + rtt)
        }
        assertTrue(
            "Clock estimator must reject 6.5s spike and stay near $trueOffset (got ${clock.estimatedOffsetMs})",
            abs(clock.estimatedOffsetMs - trueOffset) <= 15L
        )

        buffer.closeAndDelete()
        assertFalse(backing.exists())
        exec.shutdownNow()
    }

    @Test
    fun `flagship phone fans out burst packets to 6 listeners with zero corruption`() {
        val rng = Random(20262026)
        val songSize = 1_200_000 // 1.2 MB high-bitrate track burst
        val song = rng.nextBytes(songSize)
        val segBytes = SegmentStreamPlanner.computeSegmentBytes(songSize.toLong(), 60_000L)
        val planner = SegmentStreamPlanner(songSize.toLong(), segBytes)

        val buffers = (1..DualListenPolicy.MAX_LISTENERS).map { idx ->
            ChunkStreamBuffer(
                trackSeq = 99L,
                totalSize = songSize.toLong(),
                segmentBytes = segBytes,
                targetStartOffset = 0L,
                backingFile = tempFolder.newFile("dl_flagship_$idx.flac")
            )
        }

        val readyCount = AtomicInteger(0)
        val readyMarked = BooleanArray(buffers.size)

        // High-speed burst delivery (no sleep) across 6 listeners
        val startNs = System.nanoTime()
        while (true) {
            val seg = planner.nextSegment() ?: break
            var cursor = planner.segmentStartOffset(seg)
            val end = planner.segmentEndOffset(seg)
            while (cursor < end) {
                val len = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), end - cursor).toInt()
                val encoded = AudioChunkCodec.encode(
                    AudioChunkFrame(
                        trackSeq = 99L,
                        segmentIndex = seg,
                        offset = cursor,
                        totalSize = songSize.toLong(),
                        isLastInSegment = cursor + len >= end,
                        data = song.copyOfRange(cursor.toInt(), cursor.toInt() + len)
                    )
                )
                val decoded = AudioChunkCodec.decode(encoded)!!
                buffers.forEachIndexed { idx, buf ->
                    assertTrue(buf.writeFrame(decoded))
                    if (!readyMarked[idx] && buf.isInitialBufferReady()) {
                        readyMarked[idx] = true
                        readyCount.incrementAndGet()
                    }
                }
                cursor += len
            }
        }
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
        assertTrue("Flagship fan-out took too long: ${elapsedMs}ms", elapsedMs < 10_000L)
        assertEquals(DualListenPolicy.MAX_LISTENERS, readyCount.get())

        buffers.forEachIndexed { idx, buf ->
            assertTrue(buf.isComplete())
            val rebuilt = ByteArray(songSize)
            var pos = 0L
            val tmp = ByteArray(64 * 1024)
            while (pos < songSize) {
                val n = buf.readAt(pos, tmp, 0, tmp.size, timeoutMs = 1_000L)
                assertTrue(n > 0)
                System.arraycopy(tmp, 0, rebuilt, pos.toInt(), n)
                pos += n
            }
            assertArrayEquals("Corrupted listener $idx", song, rebuilt)
            buf.closeAndDelete()
            assertFalse(buf.backingFile.exists())
        }
    }

    @Test
    fun `adversarial packets traversal names oversized claims and fuzz are strictly rejected`() {
        // 1. Path traversal / null-byte / shell-char extension sanitization
        val nastyExts = listOf(
            "../../../etc/passwd",
            "mp3\u0000exe",
            "..\\..\\windows\\system32\\cmd.exe",
            "flac;rm -rf /",
            "a".repeat(500)
        )
        for (ext in nastyExts) {
            val fileName = DualListenPolicy.safeCacheFileName(7L, ext)
            assertFalse("Slash leaked in $fileName", fileName.contains("/"))
            assertFalse("Backslash leaked in $fileName", fileName.contains("\\"))
            assertFalse("Dotdot leaked in $fileName", fileName.contains(".."))
            assertFalse("Null byte leaked in $fileName", fileName.contains('\u0000'))
            assertTrue("File name must stay short and confined: $fileName", fileName.length <= 32)
        }

        // 2. Oversized binary frame claims (> 2 GB) rejected safely
        val headerBuf = java.nio.ByteBuffer.allocate(AudioChunkCodec.HEADER_SIZE + 10)
        headerBuf.put('D'.code.toByte())
        headerBuf.put('L'.code.toByte())
        headerBuf.put(1.toByte())
        headerBuf.put(0.toByte())
        headerBuf.putLong(1L) // trackSeq
        headerBuf.putInt(0) // segIdx
        headerBuf.putLong(0L) // offset
        headerBuf.putLong(AudioChunkCodec.MAX_TRACK_SIZE_BYTES + 1L) // illegal > 2GB size
        headerBuf.putShort(10.toShort())
        headerBuf.put(ByteArray(10))
        assertNull(AudioChunkCodec.decode(headerBuf.array()))

        // 3. Offset overflow check (offset + dataLen > totalSize)
        val overflowBuf = java.nio.ByteBuffer.allocate(AudioChunkCodec.HEADER_SIZE + 10)
        overflowBuf.put('D'.code.toByte())
        overflowBuf.put('L'.code.toByte())
        overflowBuf.put(1.toByte())
        overflowBuf.put(0.toByte())
        overflowBuf.putLong(1L)
        overflowBuf.putInt(0)
        overflowBuf.putLong(95L)
        overflowBuf.putLong(100L)
        overflowBuf.putShort(10.toShort())
        overflowBuf.put(ByteArray(10))
        assertNull(AudioChunkCodec.decode(overflowBuf.array()))

        // 4. 2,000 random binary fuzz packets across both codecs must never crash
        val rng = Random(999_111)
        repeat(2_000) {
            val payload = rng.nextBytes(rng.nextInt(0, 256))
            DualListenCodec.decode(payload)
            AudioChunkCodec.decode(payload)
        }

        // 5. SecureRandom session code uniqueness check (no trivial collisions across 500 draws)
        val codes = (1..500).map { QrPairingCodec.generateSessionCode(5) }.toSet()
        assertTrue("Expected high entropy session codes, got ${codes.size}/500 unique", codes.size >= 490)
        assertTrue(codes.all { it.length == 5 && it.all { ch -> ch.isLetterOrDigit() } })

        // 6. Malformed TrackMeta JSON clamping
        val badMetaJson = """{"t":"TRACK_META","seq":5,"title":"${"A".repeat(400)}","ext":"../../sh","size":-50,"spd":999.0,"sm":true,"seg":999999999999}"""
        val decoded = DualListenCodec.decode(badMetaJson.toByteArray()) as? SyncMessage.TrackMeta
        assertNotNull(decoded)
        assertEquals(200, decoded!!.title.length)
        assertFalse(decoded.fileExt.contains("/"))
        assertEquals(0L, decoded.fileSize)
        assertEquals(4.0f, decoded.speed, 0.001f)
    }

    @Test
    fun `disconnect mid-stream cleans up temp files immediately for both low and high end devices`() {
        val backing = File(tempFolder.root, "dl_track_77.mp3")
        val buffer = ChunkStreamBuffer(
            trackSeq = 77L,
            totalSize = 350L * 1024L * 1024L, // 4-hour audiobook
            segmentBytes = SegmentStreamPlanner.MAX_SEGMENT_BYTES,
            targetStartOffset = 100L * 1024L * 1024L,
            backingFile = backing
        )
        assertTrue(backing.exists())

        val exec = Executors.newSingleThreadExecutor()
        val unblocked = CountDownLatch(1)
        exec.execute {
            val tmp = ByteArray(4096)
            val r = buffer.readAt(100L * 1024L * 1024L, tmp, 0, tmp.size, timeoutMs = 15_000L)
            if (r == -1) unblocked.countDown()
        }
        Thread.sleep(50)
        // Simulate host or joiner pressing leave immediately mid-audiobook
        buffer.closeAndDelete()
        assertTrue("Reader must unblock immediately on leave", unblocked.await(500, TimeUnit.MILLISECONDS))
        assertFalse("Temp audiobook file must be deleted on leave", backing.exists())
        exec.shutdownNow()
    }

    @Test
    fun `jitter buffer coalescing range dedup and oversized control rejection protect memory`() {
        val total = 120_000L
        val jitter = AdaptiveJitterBuffer(trackSeq = 12L, totalSize = total, segmentBytes = 120_000L)
        val f0 = AudioChunkFrame(12L, 0, 0L, total, false, ByteArray(40_000) { 1 })
        val f1 = AudioChunkFrame(12L, 0, 40_000L, total, false, ByteArray(40_000) { 2 })
        val subReplay = AudioChunkFrame(12L, 0, 10_000L, total, false, ByteArray(20_000) { 9 }) // entirely inside emitted [0, 40000)
        val dupF1 = AudioChunkFrame(12L, 0, 40_000L, total, false, ByteArray(40_000) { 2 })

        assertEquals(1, jitter.enqueue(f0, 1_000L).size)
        assertEquals(1, jitter.enqueue(f1, 1_010L).size)
        // Replayed sub-range inside already-emitted bytes must be silently dropped
        assertTrue(jitter.enqueue(subReplay, 1_020L).isEmpty())
        assertTrue(jitter.enqueue(dupF1, 1_030L).isEmpty())
        assertEquals(0, jitter.pendingCount())

        // Oversized JSON control packet (> 16 KB) must be rejected
        val hugeJson = """{"t":"KICK","r":"${"X".repeat(20_000)}"}"""
        assertNull(DualListenCodec.decode(hugeJson.toByteArray()))

        // Incoming non-audio payloads disguised as generic stream must be rejected
        assertFalse(
            com.example.util.SupportedAudioFormats.isAllowedIncomingAudio(
                intentMimeType = "application/octet-stream",
                resolverMimeType = null,
                displayNameOrPath = "invoice.apk"
            )
        )
        assertFalse(
            com.example.util.SupportedAudioFormats.isAllowedIncomingAudio(
                intentMimeType = "video/mp4",
                resolverMimeType = "video/mp4",
                displayNameOrPath = "clip.mp3"
            )
        )
        assertTrue(
            com.example.util.SupportedAudioFormats.isAllowedIncomingAudio(
                intentMimeType = "application/octet-stream",
                resolverMimeType = null,
                displayNameOrPath = "call_recording.m4a"
            )
        )
    }
}
