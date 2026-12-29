package com.example.sync

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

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
 * Thread-safe progressive backing buffer for a single Dual Listen track.
 * Listener writes incoming 5-second segment frames at their exact byte offsets
 * while ExoPlayer reads continuously from offset 0 (or any seek offset).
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

    private var raf: RandomAccessFile? = null

    private val requiredHeaderBytes: Long = minOf(segmentBytes.coerceAtLeast(1L), totalSize)
    private val requiredTargetStart: Long = targetStartOffset.coerceIn(0L, (totalSize - 1L).coerceAtLeast(0L))
    private val requiredTargetEnd: Long = minOf(requiredTargetStart + segmentBytes.coerceAtLeast(1L), totalSize)

    init {
        backingFile.parentFile?.mkdirs()
        if (backingFile.exists()) backingFile.delete()
        raf = RandomAccessFile(backingFile, "rw").apply {
            if (totalSize > 0L) {
                setLength(totalSize)
            }
        }
    }

    /** Writes a verified chunk frame to disk at its exact offset and wakes waiting readers. */
    fun writeFrame(frame: AudioChunkFrame): Boolean {
        if (frame.trackSeq != trackSeq || frame.totalSize != totalSize) return false
        lock.withLock {
            if (cancelled || closed) return false
            val file = raf ?: return false
            if (frame.offset + frame.data.size > totalSize) return false
            file.seek(frame.offset)
            file.write(frame.data)
            rangeSet.add(frame.offset, frame.offset + frame.data.size)
            dataChanged.signalAll()
            return true
        }
    }

    /** True once the initial 5-second chunk (and target seek chunk if starting mid-song) is buffered. */
    fun isInitialBufferReady(): Boolean {
        if (cancelled || totalSize <= 0L) return false
        val headerReady = rangeSet.hasContiguous(0L, requiredHeaderBytes)
        if (!headerReady) return false
        if (requiredTargetStart <= 0L) return true
        return rangeSet.hasContiguous(requiredTargetStart, requiredTargetEnd - requiredTargetStart)
    }

    /** 0f..1f progress toward the initial 5-second ready threshold. */
    fun initialBufferProgress(): Float {
        if (totalSize <= 0L) return 1f
        val headerCovered = (rangeSet.contiguousEndFrom(0L)).coerceAtMost(requiredHeaderBytes)
        if (requiredTargetStart <= 0L) {
            return (headerCovered.toFloat() / requiredHeaderBytes.toFloat()).coerceIn(0f, 1f)
        }
        val targetLen = (requiredTargetEnd - requiredTargetStart).coerceAtLeast(1L)
        val targetCovered = (rangeSet.contiguousEndFrom(requiredTargetStart) - requiredTargetStart)
            .coerceIn(0L, targetLen)
        val totalNeeded = (requiredHeaderBytes + targetLen).toFloat()
        return ((headerCovered + targetCovered).toFloat() / totalNeeded).coerceIn(0f, 1f)
    }

    fun totalBytesReceived(): Long = rangeSet.totalBytesCovered()

    fun isComplete(): Boolean = totalSize > 0L && rangeSet.hasContiguous(0L, totalSize)

    fun hasRangeAt(offset: Long, minBytes: Long = 1L): Boolean {
        if (offset >= totalSize) return true
        val need = minOf(minBytes, totalSize - offset)
        return rangeSet.hasContiguous(offset, need)
    }

    /**
     * Reads up to [length] contiguous bytes starting at [offset].
     * Blocks until at least 1 byte is available at [offset], EOF is reached,
     * [timeoutMs] expires (returning 0), or the buffer is cancelled/closed (returning -1).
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
        lock.withLock {
            while (!cancelled && !closed) {
                val availEnd = rangeSet.contiguousEndFrom(offset)
                if (availEnd > offset) {
                    val file = raf ?: return -1
                    val toRead = minOf(length.toLong(), availEnd - offset, totalSize - offset).toInt()
                    file.seek(offset)
                    val read = file.read(dest, destOffset, toRead)
                    return if (read > 0) read else -1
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
                raf?.close()
            } catch (_: Exception) {
            }
            raf = null
            rangeSet.clear()
        }
        try {
            if (backingFile.exists()) backingFile.delete()
        } catch (_: Exception) {
        }
    }
}
