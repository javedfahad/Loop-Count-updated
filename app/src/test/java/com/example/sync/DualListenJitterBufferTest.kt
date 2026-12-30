package com.example.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

class DualListenJitterBufferTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun makeFrames(
        trackSeq: Long,
        payload: ByteArray,
        segmentBytes: Long,
        frameSize: Int = 10_000
    ): List<AudioChunkFrame> {
        val frames = mutableListOf<AudioChunkFrame>()
        var offset = 0
        while (offset < payload.size) {
            val len = minOf(frameSize, payload.size - offset)
            val segIdx = (offset / segmentBytes).toInt()
            frames.add(
                AudioChunkFrame(
                    trackSeq = trackSeq,
                    segmentIndex = segIdx,
                    offset = offset.toLong(),
                    totalSize = payload.size.toLong(),
                    isLastInSegment = ((offset + len) % segmentBytes.toInt() == 0) || (offset + len == payload.size),
                    data = payload.copyOfRange(offset, offset + len)
                )
            )
            offset += len
        }
        return frames
    }

    @Test
    fun `jitter buffer reorders out-of-order frames sequentially and drops duplicates`() {
        val total = 100_000
        val payload = Random(42).nextBytes(total)
        val frames = makeFrames(trackSeq = 1L, payload = payload, segmentBytes = 100_000L, frameSize = 10_000)
        val jitter = AdaptiveJitterBuffer(trackSeq = 1L, totalSize = total.toLong(), segmentBytes = 100_000L)

        // Feed frames out of order with duplicates while holding back frame 0 until last
        val emitted = mutableListOf<AudioChunkFrame>()
        var t = 1_000L
        emitted.addAll(jitter.enqueue(frames[2], t)); t += 10L
        emitted.addAll(jitter.enqueue(frames[1], t)); t += 10L
        emitted.addAll(jitter.enqueue(frames[2], t)); t += 10L // duplicate
        emitted.addAll(jitter.enqueue(frames[4], t)); t += 10L
        emitted.addAll(jitter.enqueue(frames[3], t)); t += 10L
        assertTrue("Out-of-order frames must wait briefly for frame 0", emitted.isEmpty())

        // Frame 0 arrives within grace window -> all 0..4 flush in exact sequential order!
        emitted.addAll(jitter.enqueue(frames[0], t)); t += 10L
        assertEquals(listOf(0L, 10_000L, 20_000L, 30_000L, 40_000L), emitted.map { it.offset })

        // Feed remaining frames (5..9) with a duplicate of frame 0
        emitted.addAll(jitter.enqueue(frames[0], t)); t += 10L // duplicate already emitted
        for (i in 5 until frames.size) {
            emitted.addAll(jitter.enqueue(frames[i], t)); t += 10L
        }
        assertEquals(frames.size, emitted.size)
        for (i in emitted.indices) {
            assertEquals(i * 10_000L, emitted[i].offset)
        }
        assertEquals(0, jitter.pendingCount())
    }

    @Test
    fun `jitter buffer expands target buffer adaptively when jitter and slow throughput occur`() {
        val segBytes = 100_000L
        val total = 1_000_000L
        val payload = ByteArray(total.toInt()) { (it % 127).toByte() }
        val frames = makeFrames(trackSeq = 5L, payload = payload, segmentBytes = segBytes, frameSize = 20_000)

        val jitter = AdaptiveJitterBuffer(
            trackSeq = 5L,
            totalSize = total,
            segmentBytes = segBytes,
            estimatedBitrateBytesPerSec = 40_000L
        )
        val baselineInitial = jitter.adaptiveInitialBufferBytes()
        val baselineRebuffer = jitter.adaptiveRebufferBytes()

        // Simulate fluctuating slow Wi-Fi/BT arrivals with large jitter spikes
        var t = 10_000L
        val delays = listOf(10L, 250L, 15L, 320L, 20L, 280L, 10L, 310L, 15L, 290L, 20L, 300L)
        for (i in delays.indices) {
            t += delays[i]
            jitter.enqueue(frames[i], nowMs = t)
        }

        assertTrue("Smoothed jitter should rise above 25ms, got ${jitter.jitterMs}", jitter.jitterMs > 25.0)
        assertTrue(
            "Adaptive initial buffer (${jitter.adaptiveInitialBufferBytes()}) must expand over baseline ($baselineInitial)",
            jitter.adaptiveInitialBufferBytes() > baselineInitial
        )
        assertTrue(
            "Adaptive rebuffer (${jitter.adaptiveRebufferBytes()}) must expand over baseline ($baselineRebuffer)",
            jitter.adaptiveRebufferBytes() > baselineRebuffer
        )
        assertTrue(jitter.adaptiveReorderGraceMs() > AdaptiveJitterBuffer.MIN_REORDER_GRACE_MS)
    }

    @Test
    fun `jitter buffer releases stalled gap after grace period without deadlocking`() {
        val total = 80_000L
        val jitter = AdaptiveJitterBuffer(trackSeq = 2L, totalSize = total, segmentBytes = 80_000L)
        val f1 = AudioChunkFrame(2L, 0, 20_000L, total, false, ByteArray(20_000) { 1 })
        val f2 = AudioChunkFrame(2L, 0, 40_000L, total, false, ByteArray(20_000) { 2 })

        assertTrue(jitter.enqueue(f1, nowMs = 1_000L).isEmpty())
        assertTrue(jitter.enqueue(f2, nowMs = 1_010L).isEmpty())

        // After reorder grace elapses, stalled frames flush sequentially without waiting forever
        val flushed = jitter.flushExpired(nowMs = 1_000L + AdaptiveJitterBuffer.MAX_REORDER_GRACE_MS + 50L)
        assertEquals(listOf(20_000L, 40_000L), flushed.map { it.offset })
        assertEquals(0, jitter.pendingCount())
    }

    @Test
    fun `sync drift filter applies hysteresis proportional smoothing and hard-seek debounce`() {
        val filter = SyncDriftFilter()

        // Small jitter within deadband stays InSync
        assertEquals(SyncDriftController.Action.InSync, filter.evaluateSmoothed(10_000L, 10_070L, isPlaying = true))
        // Exceeding exit threshold starts gentle proportional micro-adjust (< 2.5%)
        val gentle = filter.evaluateSmoothed(10_000L, 10_120L, isPlaying = true)
        assertTrue(gentle is SyncDriftController.Action.MicroAdjust && gentle.multiplier in 1.005f..1.025f)
        // Hysteresis keeps adjusting at 50ms until inside release threshold (35ms)
        val hold = filter.evaluateSmoothed(10_000L, 10_050L, isPlaying = true)
        assertTrue(hold is SyncDriftController.Action.MicroAdjust)
        assertEquals(SyncDriftController.Action.InSync, filter.evaluateSmoothed(10_000L, 10_025L, isPlaying = true))

        // Single Wi-Fi spike (500ms) must NOT hard-seek immediately
        val spike1 = filter.evaluateSmoothed(10_000L, 10_500L, isPlaying = true)
        assertTrue("First large drift sample should soften to MicroAdjust", spike1 is SyncDriftController.Action.MicroAdjust)
        // Second consecutive large drift sample DOES hard-seek
        val spike2 = filter.evaluateSmoothed(10_000L, 10_510L, isPlaying = true)
        assertEquals(SyncDriftController.Action.HardSeek(10_510L), spike2)

        // Extreme jump (>= 1200ms) seeks immediately on first sample
        assertEquals(
            SyncDriftController.Action.HardSeek(15_000L),
            filter.evaluateSmoothed(10_000L, 15_000L, isPlaying = true)
        )
    }

    @Test
    fun `chunk stream buffer uses adaptive rebuffer hysteresis on underrun and preserves bytes`() {
        val total = 160_000
        val payload = Random(20261230).nextBytes(total)
        val file = tempFolder.newFile("dl_underrun_hysteresis.mp3")
        val buffer = ChunkStreamBuffer(
            trackSeq = 11L,
            totalSize = total.toLong(),
            segmentBytes = 80_000L,
            targetStartOffset = 0L,
            backingFile = file
        )
        // Require 40 KB burst after an underrun before resuming reads
        buffer.updateAdaptiveTargets(initialBytes = 80_000L, rebufferBytes = 40_000L)

        val executor = Executors.newFixedThreadPool(2)
        val readChunks = AtomicInteger(0)
        val reconstructed = ByteArray(total)
        val readerDone = CountDownLatch(1)

        executor.execute {
            var pos = 0L
            val tmp = ByteArray(64_000)
            while (pos < total) {
                val n = buffer.readAt(pos, tmp, 0, tmp.size, timeoutMs = 4_000L)
                if (n <= 0) break
                System.arraycopy(tmp, 0, reconstructed, pos.toInt(), n)
                pos += n
                readChunks.incrementAndGet()
            }
            readerDone.countDown()
        }

        // Write slowly in 20 KB packets (reader should wait for 40 KB burst instead of waking at 20 KB)
        executor.execute {
            var off = 0
            while (off < total) {
                val len = minOf(20_000, total - off)
                buffer.writeFrame(
                    AudioChunkFrame(
                        trackSeq = 11L,
                        segmentIndex = off / 80_000,
                        offset = off.toLong(),
                        totalSize = total.toLong(),
                        isLastInSegment = ((off + len) % 80_000 == 0) || (off + len == total),
                        data = payload.copyOfRange(off, off + len)
                    )
                )
                off += len
                Thread.sleep(35)
            }
        }

        assertTrue("Reader must reconstruct full stream cleanly", readerDone.await(5, TimeUnit.SECONDS))
        assertArrayEquals(payload, reconstructed)
        assertTrue("Adaptive hysteresis should coalesce trickle reads", readChunks.get() < 8)

        buffer.closeAndDelete()
        executor.shutdownNow()
    }
}
