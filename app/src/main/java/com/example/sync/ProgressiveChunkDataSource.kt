package com.example.sync

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.IOException

/**
 * Media3 DataSource backed by [ChunkStreamBuffer] so ExoPlayer starts playing
 * as soon as the first 5-second segment arrives while remaining segments stream
 * in the background. Supports instant cancellation on mid-song track changes.
 */
@UnstableApi
class ProgressiveChunkDataSource(
    private val buffer: ChunkStreamBuffer,
    private val onMissingRange: ((trackSeq: Long, byteOffset: Long) -> Unit)? = null
) : BaseDataSource(/* isNetwork = */ false) {

    private var uri: Uri? = null
    private var readPosition: Long = 0L
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var opened: Boolean = false
    private var lastPrefetchRequestMs: Long = 0L
    private var lastPrefetchRequestOffset: Long = -1L

    private val prefetchRunwayBytes: Long
        get() = maxOf(buffer.segmentBytes * 2L, 128L * 1024L)

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        if (dataSpec.position > buffer.totalSize) {
            throw IOException("Seek offset ${dataSpec.position} beyond stream size ${buffer.totalSize}")
        }

        readPosition = dataSpec.position
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length, buffer.totalSize - readPosition)
        } else {
            buffer.totalSize - readPosition
        }

        // If ExoPlayer seeks into an un-buffered section, ask the host to prioritize it immediately.
        if (bytesRemaining > 0L && !buffer.hasRangeAt(readPosition, minBytes = 16 * 1024L)) {
            maybeRequestMissingRange(readPosition, force = true)
        }

        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val maxToRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesRemaining).toInt()
        }

        // Proactively ask host for the next unbuffered frontier before ExoPlayer runs dry.
        val frontier = buffer.contiguousEndFrom(readPosition)
        if (frontier < buffer.totalSize && (frontier - readPosition) < prefetchRunwayBytes) {
            maybeRequestMissingRange(frontier, force = false)
        }

        // Wait gently for network chunk arrival while keeping track switches instant via cancel().
        var retries = 0
        while (retries < MAX_WAIT_RETRIES) {
            val read = buffer.readAt(readPosition, target, offset, maxToRead, timeoutMs = READ_TIMEOUT_MS)
            if (read > 0) {
                readPosition += read
                if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
                    bytesRemaining -= read
                }
                bytesTransferred(read)
                return read
            }
            if (read < 0) {
                return C.RESULT_END_OF_INPUT
            }
            // Timed out waiting on a missing range: ask host again for this exact offset.
            maybeRequestMissingRange(readPosition, force = true)
            retries++
        }
        return C.RESULT_END_OF_INPUT
    }

    private fun maybeRequestMissingRange(byteOffset: Long, force: Boolean) {
        val callback = onMissingRange ?: return
        val now = System.currentTimeMillis()
        val sameOffset = lastPrefetchRequestOffset == byteOffset
        val elapsed = now - lastPrefetchRequestMs
        if (!force && elapsed < PREFETCH_COOLDOWN_MS) return
        if (sameOffset && elapsed < SAME_OFFSET_COOLDOWN_MS) return
        lastPrefetchRequestMs = now
        lastPrefetchRequestOffset = byteOffset
        callback(buffer.trackSeq, byteOffset)
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val buffer: ChunkStreamBuffer,
        private val onMissingRange: ((trackSeq: Long, byteOffset: Long) -> Unit)? = null
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = ProgressiveChunkDataSource(buffer, onMissingRange)
    }

    companion object {
        private const val READ_TIMEOUT_MS = 2_500L
        private const val MAX_WAIT_RETRIES = 10
        private const val PREFETCH_COOLDOWN_MS = 1_200L
        private const val SAME_OFFSET_COOLDOWN_MS = 900L
    }
}
