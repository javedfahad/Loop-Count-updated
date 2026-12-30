package com.example.sync

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.ArrayDeque
import java.util.TreeMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.abs

/**
 * A single sub-packet belonging to a 5-second audio segment.
 * Every encoded packet stays strictly under Nearby Connections' 32 KB BYTES limit
 * so playback commands (PLAY, PAUSE, SEEK, STOP, TRACK) never stall behind big files.
 */
data class AudioChunkFrame(
    val trackSeq: Long,
    val segmentIndex: Int,
    val offset: Long,
    val totalSize: Long,
    val isLastInSegment: Boolean,
    val data: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioChunkFrame) return false
        return trackSeq == other.trackSeq &&
            segmentIndex == other.segmentIndex &&
            offset == other.offset &&
            totalSize == other.totalSize &&
            isLastInSegment == other.isLastInSegment &&
            data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = trackSeq.hashCode()
        result = 31 * result + segmentIndex
        result = 31 * result + offset.hashCode()
        result = 31 * result + totalSize.hashCode()
        result = 31 * result + isLastInSegment.hashCode()
        result = 31 * result + data.contentHashCode()
        return result
    }
}

/**
 * Compact binary framing codec for Dual Listen chunked audio packets.
 * Wire header (34 bytes):
 *   [magic 'D','L' (2B)][version=1 (1B)][flags (1B)][trackSeq (8B)]
 *   [segmentIndex (4B)][offset (8B)][totalSize (8B)][dataLen (2B)] + data
 */
object AudioChunkCodec {
    private const val MAGIC_0: Byte = 'D'.code.toByte()
    private const val MAGIC_1: Byte = 'L'.code.toByte()
    private const val VERSION: Byte = 1
    private const val FLAG_LAST_IN_SEGMENT: Int = 1

    const val HEADER_SIZE: Int = 34
    const val MAX_DATA_BYTES: Int = 22_000 // safely below Nearby's 32,768-byte BYTES limit
    const val MAX_TRACK_SIZE_BYTES: Long = 2L * 1024L * 1024L * 1024L // 2 GB cap (supports multi-hour audiobooks)

    fun isAudioChunkPacket(bytes: ByteArray): Boolean {
        return bytes.size >= HEADER_SIZE &&
            bytes[0] == MAGIC_0 &&
            bytes[1] == MAGIC_1 &&
            bytes[2] == VERSION
    }

    fun encode(frame: AudioChunkFrame): ByteArray {
        require(frame.trackSeq >= 0L) { "trackSeq must be >= 0" }
        require(frame.segmentIndex >= 0) { "segmentIndex must be >= 0" }
        require(frame.offset >= 0L) { "offset must be >= 0" }
        require(frame.totalSize in 1L..MAX_TRACK_SIZE_BYTES) { "Invalid totalSize: ${frame.totalSize}" }
        require(frame.data.size in 1..MAX_DATA_BYTES) { "Frame data out of bounds: ${frame.data.size}" }
        require(frame.offset + frame.data.size <= frame.totalSize) { "Frame exceeds totalSize" }

        val buf = ByteBuffer.allocate(HEADER_SIZE + frame.data.size)
        buf.put(MAGIC_0)
        buf.put(MAGIC_1)
        buf.put(VERSION)
        buf.put((if (frame.isLastInSegment) FLAG_LAST_IN_SEGMENT else 0).toByte())
        buf.putLong(frame.trackSeq)
        buf.putInt(frame.segmentIndex)
        buf.putLong(frame.offset)
        buf.putLong(frame.totalSize)
        buf.putShort(frame.data.size.toShort())
        buf.put(frame.data)
        return buf.array()
    }

    fun decode(bytes: ByteArray): AudioChunkFrame? {
        if (!isAudioChunkPacket(bytes)) return null
        if (bytes.size > HEADER_SIZE + MAX_DATA_BYTES) return null
        return try {
            val buf = ByteBuffer.wrap(bytes)
            buf.get() // magic 0
            buf.get() // magic 1
            buf.get() // version
            val flags = buf.get().toInt() and 0xFF
            val trackSeq = buf.getLong()
            val segmentIndex = buf.getInt()
            val offset = buf.getLong()
            val totalSize = buf.getLong()
            val dataLen = buf.getShort().toInt() and 0xFFFF

            if (trackSeq < 0L || segmentIndex < 0 || offset < 0L) return null
            if (totalSize !in 1L..MAX_TRACK_SIZE_BYTES) return null
            if (dataLen !in 1..MAX_DATA_BYTES) return null
            if (bytes.size != HEADER_SIZE + dataLen) return null
            if (offset + dataLen > totalSize) return null

            val data = ByteArray(dataLen)
            buf.get(data)
            AudioChunkFrame(
                trackSeq = trackSeq,
                segmentIndex = segmentIndex,
                offset = offset,
                totalSize = totalSize,
                isLastInSegment = (flags and FLAG_LAST_IN_SEGMENT) != 0,
                data = data
            )
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Thread-safe coalescing byte-range interval tracker supporting out-of-order
 * and duplicate chunk arrivals with exact coverage checks.
 */
class ByteRangeSet {
    private data class Range(val start: Long, val end: Long)

    private val lock = ReentrantLock()
    private val ranges = mutableListOf<Range>()

    fun add(start: Long, end: Long) {
        if (end <= start) return
        lock.withLock {
            var newStart = start
            var newEnd = end
            val merged = mutableListOf<Range>()
            var inserted = false

            for (r in ranges) {
                when {
                    r.end < newStart -> merged.add(r)
                    r.start > newEnd -> {
                        if (!inserted) {
                            merged.add(Range(newStart, newEnd))
                            inserted = true
                        }
                        merged.add(r)
                    }
                    else -> {
                        newStart = minOf(newStart, r.start)
                        newEnd = maxOf(newEnd, r.end)
                    }
                }
            }
            if (!inserted) {
                merged.add(Range(newStart, newEnd))
            }
            ranges.clear()
            ranges.addAll(merged)
        }
    }

    /** Returns the contiguous end offset reachable starting at [offset], or [offset] if missing. */
    fun contiguousEndFrom(offset: Long): Long {
        lock.withLock {
            for (r in ranges) {
                if (r.start <= offset && offset < r.end) {
                    return r.end
                }
            }
            return offset
        }
    }

    fun hasContiguous(start: Long, length: Long): Boolean {
        if (length <= 0L) return true
        return contiguousEndFrom(start) >= start + length
    }

    fun totalBytesCovered(): Long {
        lock.withLock {
            var sum = 0L
            for (r in ranges) {
                sum += (r.end - r.start)
            }
            return sum
        }
    }

    fun clear() {
        lock.withLock {
            ranges.clear()
        }
    }
}

/**
 * Splits any audio track into ~5-second segments and schedules which segment
 * should be transmitted next. Always ensures segment 0 (container header + first 5s)
 * goes first, and lets mid-song joins or seeks jump straight to the active position.
 */
class SegmentStreamPlanner(
    val totalSize: Long,
    val segmentBytes: Long
) {
    val segmentCount: Int = if (totalSize <= 0L || segmentBytes <= 0L) {
        0
    } else {
        ((totalSize + segmentBytes - 1L) / segmentBytes).toInt()
    }

    private val lock = ReentrantLock()
    private val sentOrQueued = BooleanArray(segmentCount)
    private val queued = BooleanArray(segmentCount)
    private val priorityQueue = ArrayDeque<Int>()
    private var nextSequential = 0

    init {
        if (segmentCount > 0) {
            enqueuePriorityInternal(0)
        }
    }

    fun segmentStartOffset(index: Int): Long {
        if (index <= 0) return 0L
        return (index.toLong() * segmentBytes).coerceAtMost(totalSize)
    }

    fun segmentEndOffset(index: Int): Long {
        if (index < 0) return 0L
        return (((index + 1).toLong()) * segmentBytes).coerceAtMost(totalSize)
    }

    fun segmentIndexForOffset(byteOffset: Long): Int {
        if (segmentCount == 0) return 0
        val safe = byteOffset.coerceIn(0L, (totalSize - 1L).coerceAtLeast(0L))
        return (safe / segmentBytes).toInt().coerceIn(0, segmentCount - 1)
    }

    /** Boosts up to [windowSegments] (~10s default) starting at [byteOffset] ahead of sequential fill. */
    fun prioritizeByteOffset(byteOffset: Long, windowSegments: Int = 2) {
        if (segmentCount == 0) return
        lock.withLock {
            val startIdx = segmentIndexForOffset(byteOffset)
            // Push in reverse so startIdx is popped first
            val endIdx = (startIdx + windowSegments - 1).coerceAtMost(segmentCount - 1)
            for (idx in endIdx downTo startIdx) {
                enqueuePriorityFrontInternal(idx)
            }
            // Keep container header segment 0 strictly first if it hasn't gone out yet
            if (!sentOrQueued[0]) {
                priorityQueue.remove(0)
                queued[0] = true
                priorityQueue.addFirst(0)
            }
        }
    }

    fun prioritizePosition(positionMs: Long, durationMs: Long, windowSegments: Int = 2) {
        val offset = estimateOffsetForPosition(positionMs, durationMs, totalSize)
        prioritizeByteOffset(offset, windowSegments)
    }

    fun nextSegment(): Int? {
        lock.withLock {
            while (priorityQueue.isNotEmpty()) {
                val idx = priorityQueue.removeFirst()
                queued[idx] = false
                if (!sentOrQueued[idx]) {
                    sentOrQueued[idx] = true
                    return idx
                }
            }
            while (nextSequential < segmentCount) {
                val idx = nextSequential++
                if (!sentOrQueued[idx]) {
                    sentOrQueued[idx] = true
                    return idx
                }
            }
            return null
        }
    }

    fun remainingCount(): Int {
        lock.withLock {
            var remaining = 0
            for (sent in sentOrQueued) {
                if (!sent) remaining++
            }
            return remaining
        }
    }

    private fun enqueuePriorityInternal(idx: Int) {
        if (idx !in 0 until segmentCount || sentOrQueued[idx] || queued[idx]) return
        queued[idx] = true
        priorityQueue.addLast(idx)
    }

    private fun enqueuePriorityFrontInternal(idx: Int) {
        if (idx !in 0 until segmentCount || sentOrQueued[idx]) return
        if (queued[idx]) {
            priorityQueue.remove(idx)
        }
        queued[idx] = true
        priorityQueue.addFirst(idx)
    }

    companion object {
        const val SEGMENT_DURATION_SECONDS = 5L
        const val MIN_SEGMENT_BYTES = 64L * 1024L      // 64 KB floor (ensures MP3/M4A header fits in chunk 0)
        const val MAX_SEGMENT_BYTES = 256L * 1024L     // 256 KB ceiling (snappy start even on big FLACs & audiobooks)
        const val DEFAULT_SEGMENT_BYTES = 128L * 1024L // safe fallback when duration is unknown
        const val BACKGROUND_FRAME_PACE_MS = 8L        // lets instant PLAY/PAUSE/TRACK jump right through

        /** Calculates byte size corresponding to ~5 seconds of audio for the given track. */
        fun computeSegmentBytes(fileSize: Long, durationMs: Long): Long {
            if (fileSize <= 0L) return DEFAULT_SEGMENT_BYTES
            if (fileSize <= MIN_SEGMENT_BYTES) return fileSize
            if (durationMs <= 0L) return DEFAULT_SEGMENT_BYTES.coerceAtMost(fileSize)

            val durationSec = (durationMs.toDouble() / 1000.0).coerceAtLeast(1.0)
            val bytesPerSec = fileSize.toDouble() / durationSec
            val target = (bytesPerSec * SEGMENT_DURATION_SECONDS).toLong()
            return target.coerceIn(MIN_SEGMENT_BYTES, MAX_SEGMENT_BYTES).coerceAtMost(fileSize)
        }

        fun estimateOffsetForPosition(positionMs: Long, durationMs: Long, totalSize: Long): Long {
            if (totalSize <= 0L || durationMs <= 0L || positionMs <= 0L) return 0L
            val ratio = (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0)
            return (ratio * totalSize.toDouble()).toLong().coerceIn(0L, (totalSize - 1L).coerceAtLeast(0L))
        }
    }
}

/**
 * Thread-safe adaptive jitter buffer for incoming [AudioChunkFrame] packets.
 *
 * - Reorders out-of-order frames sequentially by byte offset and drops duplicates.
 * - Estimates RFC 3550 EWMA inter-arrival jitter and smoothed throughput (bytes/sec).
 * - Dynamically scales pre-buffer & rebuffer depth when network conditions fluctuate.
 * - Releases stalled head frames after an adaptive grace window so playback never deadlocks.
 */
class AdaptiveJitterBuffer(
    private val trackSeq: Long,
    private val totalSize: Long,
    private val segmentBytes: Long,
    private val estimatedBitrateBytesPerSec: Long = 0L,
    private val maxPendingFrames: Int = 64
) {
    private data class QueuedFrame(
        val frame: AudioChunkFrame,
        val enqueuedAtMs: Long
    )

    private val lock = ReentrantLock()
    private val pendingByOffset = TreeMap<Long, QueuedFrame>()
    private val seenRanges = ByteRangeSet()

    private var expectedNextOffset: Long? = null
    private var lastArrivalMs: Long = 0L
    private var lastInterArrivalMs: Double = 0.0
    private var smoothedJitterMs: Double = 0.0
    private var smoothedThroughputBps: Double = 0.0
    private var windowBytes: Long = 0L
    private var windowStartMs: Long = 0L

    /** Current smoothed RFC 3550 packet inter-arrival jitter in milliseconds. */
    val jitterMs: Double
        get() = lock.withLock { smoothedJitterMs }

    /** Current smoothed arrival throughput in bytes/sec (0 if not enough samples yet). */
    val throughputBytesPerSec: Double
        get() = lock.withLock { smoothedThroughputBps }

    /** Adaptive target bytes to buffer before starting playback. */
    fun adaptiveInitialBufferBytes(): Long = lock.withLock {
        computeTargetBytesLocked(multiplierBase = 1.0, maxSegments = 2.0)
    }

    /** Adaptive target runway bytes to accumulate after an underrun before resuming reads. */
    fun adaptiveRebufferBytes(): Long = lock.withLock {
        computeTargetBytesLocked(multiplierBase = 0.65, maxSegments = 1.5)
    }

    /** Adaptive reorder grace window before releasing past a missing packet gap. */
    fun adaptiveReorderGraceMs(): Long = lock.withLock {
        val dynamic = (50.0 + smoothedJitterMs * 2.5).toLong()
        dynamic.coerceIn(MIN_REORDER_GRACE_MS, MAX_REORDER_GRACE_MS)
    }

    /** Recommended proactive prefetch runway ahead of the player's read cursor. */
    fun prefetchRunwayBytes(): Long = lock.withLock {
        val rebuffer = computeTargetBytesLocked(multiplierBase = 1.25, maxSegments = 2.5)
        rebuffer.coerceAtLeast(segmentBytes.coerceAtLeast(AudioChunkCodec.MAX_DATA_BYTES.toLong()))
    }

    /**
     * Inserts an incoming frame, updates jitter/throughput metrics, and returns
     * all frames that are ready to be written sequentially in byte order.
     */
    fun enqueue(frame: AudioChunkFrame, nowMs: Long = System.currentTimeMillis()): List<AudioChunkFrame> {
        if (frame.trackSeq != trackSeq || frame.totalSize != totalSize) return emptyList()
        if (frame.data.isEmpty() || frame.offset < 0L || frame.offset + frame.data.size > totalSize) {
            return emptyList()
        }

        lock.withLock {
            // Update RFC 3550 EWMA jitter & throughput estimate
            if (lastArrivalMs > 0L) {
                val deltaMs = (nowMs - lastArrivalMs).coerceAtLeast(0L).toDouble()
                if (deltaMs <= 2_500.0) {
                    if (lastInterArrivalMs > 0.0) {
                        val variation = abs(deltaMs - lastInterArrivalMs)
                        smoothedJitterMs += (variation - smoothedJitterMs) / 8.0
                    }
                    lastInterArrivalMs = deltaMs
                }
            }
            lastArrivalMs = nowMs

            if (windowStartMs == 0L) {
                windowStartMs = nowMs
            }
            windowBytes += frame.data.size.toLong()
            val windowElapsedMs = nowMs - windowStartMs
            if (windowElapsedMs >= THROUGHPUT_WINDOW_MS) {
                val sampleBps = (windowBytes.toDouble() * 1000.0) / windowElapsedMs.toDouble()
                smoothedThroughputBps = if (smoothedThroughputBps <= 0.0) {
                    sampleBps
                } else {
                    smoothedThroughputBps * 0.65 + sampleBps * 0.35
                }
                windowBytes = 0L
                windowStartMs = nowMs
            }

            // Drop exact duplicates already emitted or already queued
            if (seenRanges.hasContiguous(frame.offset, frame.data.size.toLong()) || pendingByOffset.containsKey(frame.offset)) {
                return drainReadyLocked(nowMs)
            }

            val expected = expectedNextOffset
            val segmentStart = (frame.segmentIndex.toLong() * segmentBytes.coerceAtLeast(1L)).coerceIn(0L, totalSize)
            // Segment jumps (e.g., header -> mid-song target segment or user seek) bypass
            // reordering against the old segment cursor so playback starts immediately.
            val isJump = expected != null && abs(frame.offset - expected) > segmentBytes.coerceAtLeast(1L)
            if (isJump) {
                val flushed = mutableListOf<AudioChunkFrame>()
                while (pendingByOffset.isNotEmpty()) {
                    val entry = pendingByOffset.pollFirstEntry() ?: break
                    val f = entry.value.frame
                    seenRanges.add(f.offset, f.offset + f.data.size)
                    flushed.add(f)
                }
                expectedNextOffset = segmentStart
                pendingByOffset[frame.offset] = QueuedFrame(frame, nowMs)
                flushed.addAll(drainReadyLocked(nowMs))
                return flushed
            }

            if (expected == null) {
                expectedNextOffset = segmentStart
            }
            pendingByOffset[frame.offset] = QueuedFrame(frame, nowMs)
            return drainReadyLocked(nowMs)
        }
    }

    /** Drains any queued frames that are now ready or past their reorder grace deadline. */
    fun flushExpired(nowMs: Long = System.currentTimeMillis()): List<AudioChunkFrame> = lock.withLock {
        drainReadyLocked(nowMs)
    }

    /** Releases all remaining queued frames in ascending offset order. */
    fun flushAll(): List<AudioChunkFrame> = lock.withLock {
        val out = ArrayList<AudioChunkFrame>(pendingByOffset.size)
        while (pendingByOffset.isNotEmpty()) {
            val entry = pendingByOffset.pollFirstEntry() ?: break
            val f = entry.value.frame
            seenRanges.add(f.offset, f.offset + f.data.size)
            out.add(f)
            expectedNextOffset = f.offset + f.data.size
        }
        out
    }

    fun pendingCount(): Int = lock.withLock { pendingByOffset.size }

    fun reset() = lock.withLock {
        pendingByOffset.clear()
        seenRanges.clear()
        expectedNextOffset = null
        lastArrivalMs = 0L
        lastInterArrivalMs = 0.0
        smoothedJitterMs = 0.0
        smoothedThroughputBps = 0.0
        windowBytes = 0L
        windowStartMs = 0L
    }

    private fun drainReadyLocked(nowMs: Long): List<AudioChunkFrame> {
        if (pendingByOffset.isEmpty()) return emptyList()
        val ready = mutableListOf<AudioChunkFrame>()
        val graceMs = (50.0 + smoothedJitterMs * 2.5).toLong()
            .coerceIn(MIN_REORDER_GRACE_MS, MAX_REORDER_GRACE_MS)

        while (pendingByOffset.isNotEmpty()) {
            val firstEntry = pendingByOffset.firstEntry() ?: break
            val queued = firstEntry.value
            val f = queued.frame
            val expected = expectedNextOffset

            val isSequential = expected == null || f.offset <= expected
            val waitedMs = (nowMs - queued.enqueuedAtMs).coerceAtLeast(0L)
            val graceExpired = waitedMs >= graceMs
            val queueFull = pendingByOffset.size >= maxPendingFrames

            if (isSequential || graceExpired || queueFull) {
                pendingByOffset.pollFirstEntry()
                seenRanges.add(f.offset, f.offset + f.data.size)
                ready.add(f)
                val nextEnd = f.offset + f.data.size
                expectedNextOffset = if (expected == null || isSequential || nextEnd > expected) {
                    nextEnd
                } else {
                    expected
                }
            } else {
                break
            }
        }
        return ready
    }

    private fun computeTargetBytesLocked(multiplierBase: Double, maxSegments: Double): Long {
        if (totalSize <= 0L) return 0L
        val safeSeg = segmentBytes.coerceAtLeast(AudioChunkCodec.MAX_DATA_BYTES.toLong())
        var factor = multiplierBase

        // Increase headroom smoothly when inter-arrival jitter rises above 25ms
        if (smoothedJitterMs > 25.0) {
            val jitterBoost = ((smoothedJitterMs - 25.0) / 100.0).coerceIn(0.0, 0.85)
            factor += jitterBoost
        }

        // Increase headroom when throughput drops close to or below playback bitrate
        if (estimatedBitrateBytesPerSec > 0L && smoothedThroughputBps > 0.0) {
            val ratio = smoothedThroughputBps / estimatedBitrateBytesPerSec.toDouble()
            if (ratio < 2.0) {
                val slowBoost = ((2.0 - ratio) * 0.5).coerceIn(0.0, 0.75)
                factor += slowBoost
            }
        }

        val capped = factor.coerceIn(0.4, maxSegments)
        val rawTarget = (safeSeg.toDouble() * capped).toLong()
        return rawTarget.coerceIn(
            minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), totalSize),
            minOf((safeSeg.toDouble() * maxSegments).toLong(), totalSize)
        )
    }

    companion object {
        const val MIN_REORDER_GRACE_MS = 45L
        const val MAX_REORDER_GRACE_MS = 180L
        private const val THROUGHPUT_WINDOW_MS = 400L
    }
}

/**
 * Thread-safe progressive backing buffer for a single Dual Listen track.
 * Listener writes incoming segment frames using a positional write [FileChannel]
 * while ExoPlayer reads concurrently through a separate read-only [FileChannel],
 * preventing seek-cursor contention and minimizing micro-stutters.
 * Cancelling unblocks waiting readers immediately so song switches never stall.
 */
class ChunkStreamBuffer(
    val trackSeq: Long,
    val totalSize: Long,
    val segmentBytes: Long,
    val targetStartOffset: Long,
    val backingFile: File
) {
    private val lock = ReentrantLock()
    private val dataChanged = lock.newCondition()
    private val rangeSet = ByteRangeSet()

    @Volatile
    private var cancelled: Boolean = false

    @Volatile
    private var closed: Boolean = false

    @Volatile
    private var adaptiveInitialBytes: Long = minOf(segmentBytes.coerceAtLeast(1L), totalSize)

    @Volatile
    private var adaptiveRebufferBytes: Long = minOf((segmentBytes * 0.65).toLong().coerceAtLeast(1L), totalSize)

    @Volatile
    private var inUnderrunState: Boolean = false

    private var writerRaf: RandomAccessFile? = null
    private var writerChannel: FileChannel? = null
    private var readerRaf: RandomAccessFile? = null
    private var readerChannel: FileChannel? = null

    private val baseHeaderBytes: Long = minOf(segmentBytes.coerceAtLeast(1L), totalSize)
    private val requiredTargetStart: Long = targetStartOffset.coerceIn(0L, (totalSize - 1L).coerceAtLeast(0L))
    private val requiredTargetEnd: Long = minOf(requiredTargetStart + segmentBytes.coerceAtLeast(1L), totalSize)

    init {
        backingFile.parentFile?.mkdirs()
        if (backingFile.exists()) backingFile.delete()
        val wRaf = RandomAccessFile(backingFile, "rw").apply {
            if (totalSize > 0L) {
                setLength(totalSize)
            }
        }
        val rRaf = RandomAccessFile(backingFile, "r")
        writerRaf = wRaf
        writerChannel = wRaf.channel
        readerRaf = rRaf
        readerChannel = rRaf.channel
    }

    /** Updates adaptive buffering thresholds from the live [AdaptiveJitterBuffer]. */
    fun updateAdaptiveTargets(initialBytes: Long, rebufferBytes: Long) {
        if (totalSize <= 0L) return
        adaptiveInitialBytes = initialBytes.coerceIn(baseHeaderBytes.coerceAtMost(totalSize), totalSize)
        adaptiveRebufferBytes = rebufferBytes.coerceIn(
            minOf(16L * 1024L, totalSize),
            totalSize
        )
    }

    /** Writes a verified chunk frame using positional FileChannel I/O and wakes waiting readers. */
    fun writeFrame(frame: AudioChunkFrame): Boolean {
        if (frame.trackSeq != trackSeq || frame.totalSize != totalSize) return false
        val ch = lock.withLock {
            if (cancelled || closed) return false
            if (frame.offset + frame.data.size > totalSize) return false
            writerChannel ?: return false
        }

        // Write bytes positionally off the read lock so ExoPlayer reads never stall on disk writes.
        return try {
            val src = ByteBuffer.wrap(frame.data)
            var writePos = frame.offset
            while (src.hasRemaining()) {
                val written = ch.write(src, writePos)
                if (written <= 0) break
                writePos += written
            }
            lock.withLock {
                if (cancelled || closed) return false
                rangeSet.add(frame.offset, frame.offset + frame.data.size)
                dataChanged.signalAll()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * True once the initial chunk (and adaptive headroom when jitter is elevated,
     * plus target seek chunk if starting mid-song) is buffered sequentially.
     */
    fun isInitialBufferReady(): Boolean {
        if (cancelled || totalSize <= 0L) return false
        val headerNeed = if (requiredTargetStart <= 0L) {
            adaptiveInitialBytes.coerceIn(baseHeaderBytes, totalSize)
        } else {
            baseHeaderBytes
        }
        val headerReady = rangeSet.hasContiguous(0L, headerNeed)
        if (!headerReady) return false
        if (requiredTargetStart <= 0L) return true
        val targetNeed = minOf(
            adaptiveInitialBytes.coerceAtLeast(requiredTargetEnd - requiredTargetStart),
            totalSize - requiredTargetStart
        )
        return rangeSet.hasContiguous(requiredTargetStart, targetNeed)
    }

    /** 0f..1f progress toward the initial ready threshold. */
    fun initialBufferProgress(): Float {
        if (totalSize <= 0L) return 1f
        val headerNeed = if (requiredTargetStart <= 0L) {
            adaptiveInitialBytes.coerceIn(baseHeaderBytes, totalSize)
        } else {
            baseHeaderBytes
        }
        val headerCovered = (rangeSet.contiguousEndFrom(0L)).coerceAtMost(headerNeed)
        if (requiredTargetStart <= 0L) {
            return (headerCovered.toFloat() / headerNeed.toFloat()).coerceIn(0f, 1f)
        }
        val targetNeed = minOf(
            adaptiveInitialBytes.coerceAtLeast(requiredTargetEnd - requiredTargetStart),
            totalSize - requiredTargetStart
        ).coerceAtLeast(1L)
        val targetCovered = (rangeSet.contiguousEndFrom(requiredTargetStart) - requiredTargetStart)
            .coerceIn(0L, targetNeed)
        val totalNeeded = (headerNeed + targetNeed).toFloat()
        return ((headerCovered + targetCovered).toFloat() / totalNeeded).coerceIn(0f, 1f)
    }

    fun totalBytesReceived(): Long = rangeSet.totalBytesCovered()

    /** Contiguous buffered bytes ahead of [offset]. */
    fun bufferedAheadBytes(offset: Long): Long {
        if (offset >= totalSize) return 0L
        return (rangeSet.contiguousEndFrom(offset) - offset).coerceAtLeast(0L)
    }

    /** Exact end offset of contiguous bytes starting from [offset]. */
    fun contiguousEndFrom(offset: Long): Long = rangeSet.contiguousEndFrom(offset)

    fun isComplete(): Boolean = totalSize > 0L && rangeSet.hasContiguous(0L, totalSize)

    fun hasRangeAt(offset: Long, minBytes: Long = 1L): Boolean {
        if (offset >= totalSize) return true
        val need = minOf(minBytes, totalSize - offset)
        return rangeSet.hasContiguous(offset, need)
    }

    /**
     * Reads up to [length] contiguous bytes starting at [offset].
     * Uses adaptive rebuffer hysteresis after an underrun so playback resumes smoothly
     * instead of micro-stuttering on every tiny packet arrival.
     * Blocks until data is available, EOF is reached, [timeoutMs] expires (returning 0),
     * or the buffer is cancelled/closed (returning -1).
     */
    fun readAt(
        offset: Long,
        dest: ByteArray,
        destOffset: Int,
        length: Int,
        timeoutMs: Long = 8_000L
    ): Int {
        if (length == 0) return 0
        if (offset >= totalSize) return -1

        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        val rebufferGraceNs = TimeUnit.MILLISECONDS.toNanos(minOf(timeoutMs / 2L, 1_200L).coerceAtLeast(150L))
        val remainingTrack = totalSize - offset
        var underrunStartNs = 0L

        val availToRead: Int = lock.withLock {
            while (!cancelled && !closed) {
                val availEnd = rangeSet.contiguousEndFrom(offset)
                val availBytes = availEnd - offset
                if (availBytes > 0L) {
                    // During underrun recovery, wait briefly for a healthy adaptive burst
                    // so ExoPlayer doesn't repeatedly stutter on tiny 1-packet arrivals.
                    if (inUnderrunState) {
                        val rebufferGoal = minOf(adaptiveRebufferBytes, remainingTrack)
                        val waitedNs = if (underrunStartNs > 0L) System.nanoTime() - underrunStartNs else rebufferGraceNs
                        if (availBytes >= rebufferGoal || availEnd >= totalSize || waitedNs >= rebufferGraceNs) {
                            inUnderrunState = false
                            return@withLock minOf(length.toLong(), availBytes, remainingTrack).toInt()
                        }
                        val remainingWait = minOf(deadlineNs - System.nanoTime(), rebufferGraceNs - waitedNs)
                        if (remainingWait <= 0L) {
                            inUnderrunState = false
                            return@withLock minOf(length.toLong(), availBytes, remainingTrack).toInt()
                        }
                        try {
                            dataChanged.awaitNanos(remainingWait)
                        } catch (_: InterruptedException) {
                            return -1
                        }
                        continue
                    }
                    return@withLock minOf(length.toLong(), availBytes, remainingTrack).toInt()
                }

                // Entered buffer underrun — enable hysteresis before resuming
                if (!inUnderrunState) {
                    inUnderrunState = true
                    underrunStartNs = System.nanoTime()
                }

                val remainingNs = deadlineNs - System.nanoTime()
                if (remainingNs <= 0L) return 0
                try {
                    dataChanged.awaitNanos(remainingNs)
                } catch (_: InterruptedException) {
                    return -1
                }
            }
            return -1
        }

        val ch = lock.withLock {
            if (cancelled || closed) return -1
            readerChannel ?: return -1
        }

        return try {
            val dst = ByteBuffer.wrap(dest, destOffset, availToRead)
            var totalRead = 0
            var readPos = offset
            while (dst.hasRemaining()) {
                val n = ch.read(dst, readPos)
                if (n <= 0) break
                totalRead += n
                readPos += n
            }
            if (totalRead > 0) totalRead else -1
        } catch (_: Exception) {
            -1
        }
    }

    fun cancel() {
        lock.withLock {
            cancelled = true
            dataChanged.signalAll()
        }
    }

    fun closeAndDelete() {
        lock.withLock {
            cancelled = true
            closed = true
            dataChanged.signalAll()
            try {
                readerChannel?.close()
            } catch (_: Exception) {
            }
            try {
                readerRaf?.close()
            } catch (_: Exception) {
            }
            try {
                writerChannel?.close()
            } catch (_: Exception) {
            }
            try {
                writerRaf?.close()
            } catch (_: Exception) {
            }
            readerChannel = null
            readerRaf = null
            writerChannel = null
            writerRaf = null
            rangeSet.clear()
        }
        try {
            if (backingFile.exists()) backingFile.delete()
        } catch (_: Exception) {
        }
    }
}
