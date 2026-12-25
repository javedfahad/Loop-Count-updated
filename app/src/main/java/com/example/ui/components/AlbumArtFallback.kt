package com.example.ui.components

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import java.io.InputStream

/**
 * Loads fallback cover art without blindly invoking [MediaMetadataRetriever.getEmbeddedPicture],
 * which logs native `E/MediaMetadataRetrieverJNI: Call to getEmbeddedPicture failed` errors on
 * tracks that simply contain no embedded artwork (such as WAV files or untagged MP3s).
 *
 * Returns a [android.graphics.Bitmap], a [ByteArray], or `null` when no cover image exists.
 */
internal fun loadFallbackArtwork(context: Context, trackUri: Uri): Any? {
    if (shouldSkipArtworkLookup(trackUri)) return null

    // Android 10+ MediaProvider serves embedded/cached thumbnails without JNI error spam.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        trackUri.scheme == "content" &&
        trackUri.authority == "media"
    ) {
        try {
            return context.contentResolver.loadThumbnail(trackUri, Size(768, 768), null)
        } catch (_: Exception) {
            // No MediaProvider thumbnail available; continue to header check below.
        }
    }

    // Only call MediaMetadataRetriever.embeddedPicture when container headers confirm art exists.
    if (!hasEmbeddedPictureHeader(context, trackUri)) return null

    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, trackUri)
        retriever.embeddedPicture
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

private fun shouldSkipArtworkLookup(uri: Uri): Boolean {
    if (uri.scheme == "android.resource") return true
    val raw = uri.toString().lowercase()
    if (raw.contains("demo_audios")) return true
    val extSource = (uri.lastPathSegment ?: uri.path ?: raw).lowercase()
    val ext = extSource.substringAfterLast('.', missingDelimiterValue = "")
    return ext in setOf("wav", "wave", "pcm", "raw", "amr", "mid", "midi")
}

private fun hasEmbeddedPictureHeader(context: Context, uri: Uri): Boolean {
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val magic = ByteArray(12)
            val read = readFully(input, magic, 0, magic.size)
            if (read < 4) return false

            when {
                // MP3 / AAC / AIFF with ID3v2 header
                magic[0] == 'I'.code.toByte() &&
                    magic[1] == 'D'.code.toByte() &&
                    magic[2] == '3'.code.toByte() &&
                    read >= 10 -> hasId3v2PictureFrame(input, magic)

                // FLAC metadata blocks (type 6 == PICTURE)
                magic[0] == 'f'.code.toByte() &&
                    magic[1] == 'L'.code.toByte() &&
                    magic[2] == 'a'.code.toByte() &&
                    magic[3] == 'C'.code.toByte() -> hasFlacPictureBlock(input, magic, read)

                // M4A / MP4 (ftyp box)
                read >= 8 &&
                    magic[4] == 'f'.code.toByte() &&
                    magic[5] == 't'.code.toByte() &&
                    magic[6] == 'y'.code.toByte() &&
                    magic[7] == 'p'.code.toByte() -> containsAsciiMarker(input, "covr", maxBytes = 512 * 1024)

                // OGG / Opus Vorbis comments
                magic[0] == 'O'.code.toByte() &&
                    magic[1] == 'g'.code.toByte() &&
                    magic[2] == 'g'.code.toByte() &&
                    magic[3] == 'S'.code.toByte() -> containsAsciiMarker(
                    input,
                    "METADATA_BLOCK_PICTURE",
                    maxBytes = 128 * 1024
                )

                else -> false
            }
        } ?: false
    } catch (_: Exception) {
        false
    }
}

private fun hasId3v2PictureFrame(input: InputStream, header: ByteArray): Boolean {
    val majorVersion = header[3].toInt() and 0xFF
    if (majorVersion !in 2..4) return false
    val flags = header[5].toInt() and 0xFF
    val tagSize = readSynchsafeInt(header, 6)
    if (tagSize <= 0) return false

    val frameHeaderSize = if (majorVersion == 2) 6 else 10
    var bytesRemaining = tagSize.coerceAtMost(2 * 1024 * 1024)

    // First 2 bytes after the 10-byte ID3 header were already read into header[10..11].
    var prefix = byteArrayOf(header[10], header[11])
    var prefixPos = 0

    fun readBytes(target: ByteArray, length: Int): Int {
        var copied = 0
        while (copied < length && prefixPos < prefix.size) {
            target[copied++] = prefix[prefixPos++]
        }
        if (copied < length) {
            copied += readFully(input, target, copied, length - copied)
        }
        return copied
    }

    fun skipBytes(count: Int): Boolean {
        var toSkip = count
        while (toSkip > 0 && prefixPos < prefix.size) {
            prefixPos++
            toSkip--
        }
        while (toSkip > 0) {
            val skipped = input.skip(toSkip.toLong())
            if (skipped > 0) {
                toSkip -= skipped.toInt()
            } else {
                val b = input.read()
                if (b < 0) return false
                toSkip--
            }
        }
        return true
    }

    // Skip extended header if present (ID3v2.3 / v2.4 bit 6).
    if (majorVersion >= 3 && (flags and 0x40) != 0) {
        val extSizeBuf = ByteArray(4)
        if (readBytes(extSizeBuf, 4) < 4) return false
        val extSize = if (majorVersion == 4) readSynchsafeInt(extSizeBuf, 0) else readBigEndianInt(extSizeBuf, 0)
        val extraToSkip = if (majorVersion == 4) extSize - 4 else extSize
        if (extraToSkip < 0 || !skipBytes(extraToSkip)) return false
        bytesRemaining -= (4 + extraToSkip)
    }

    val frameBuf = ByteArray(frameHeaderSize)
    var framesChecked = 0
    while (bytesRemaining >= frameHeaderSize && framesChecked < 256) {
        if (readBytes(frameBuf, frameHeaderSize) < frameHeaderSize) return false
        bytesRemaining -= frameHeaderSize
        framesChecked++

        // Padding reached — no more frames.
        if (frameBuf[0] == 0.toByte()) return false

        val frameSize = when (majorVersion) {
            2 -> ((frameBuf[3].toInt() and 0xFF) shl 16) or
                ((frameBuf[4].toInt() and 0xFF) shl 8) or
                (frameBuf[5].toInt() and 0xFF)
            3 -> readBigEndianInt(frameBuf, 4)
            else -> readSynchsafeInt(frameBuf, 4)
        }
        if (frameSize < 0) return false

        val isPictureFrame = if (majorVersion == 2) {
            frameBuf[0] == 'P'.code.toByte() &&
                frameBuf[1] == 'I'.code.toByte() &&
                frameBuf[2] == 'C'.code.toByte()
        } else {
            frameBuf[0] == 'A'.code.toByte() &&
                frameBuf[1] == 'P'.code.toByte() &&
                frameBuf[2] == 'I'.code.toByte() &&
                frameBuf[3] == 'C'.code.toByte()
        }
        if (isPictureFrame && frameSize > 0) return true

        if (frameSize > bytesRemaining || !skipBytes(frameSize)) return false
        bytesRemaining -= frameSize
    }
    return false
}

private fun hasFlacPictureBlock(input: InputStream, magic: ByteArray, magicRead: Int): Boolean {
    // Bytes 4..magicRead-1 already contain the start of the first metadata block header.
    var prefixPos = 4
    val hdr = ByteArray(4)
    var blocksChecked = 0

    while (blocksChecked < 64) {
        var copied = 0
        while (copied < 4 && prefixPos < magicRead) {
            hdr[copied++] = magic[prefixPos++]
        }
        if (copied < 4) {
            copied += readFully(input, hdr, copied, 4 - copied)
        }
        if (copied < 4) return false

        val isLast = (hdr[0].toInt() and 0x80) != 0
        val blockType = hdr[0].toInt() and 0x7F
        val length = ((hdr[1].toInt() and 0xFF) shl 16) or
            ((hdr[2].toInt() and 0xFF) shl 8) or
            (hdr[3].toInt() and 0xFF)

        if (blockType == 6 && length > 0) return true
        if (isLast) return false

        var toSkip = length
        while (toSkip > 0 && prefixPos < magicRead) {
            prefixPos++
            toSkip--
        }
        while (toSkip > 0) {
            val skipped = input.skip(toSkip.toLong())
            if (skipped > 0) {
                toSkip -= skipped.toInt()
            } else {
                if (input.read() < 0) return false
                toSkip--
            }
        }
        blocksChecked++
    }
    return false
}

private fun containsAsciiMarker(input: InputStream, marker: String, maxBytes: Int): Boolean {
    val needle = marker.toByteArray(Charsets.US_ASCII)
    val buffer = ByteArray(8192)
    var totalRead = 0
    var matchIndex = 0
    while (totalRead < maxBytes) {
        val toRead = minOf(buffer.size, maxBytes - totalRead)
        val count = input.read(buffer, 0, toRead)
        if (count <= 0) break
        totalRead += count
        for (i in 0 until count) {
            val b = buffer[i]
            if (b == needle[matchIndex]) {
                matchIndex++
                if (matchIndex == needle.size) return true
            } else {
                matchIndex = if (b == needle[0]) 1 else 0
            }
        }
    }
    return false
}

private fun readFully(input: InputStream, target: ByteArray, offset: Int, length: Int): Int {
    var total = 0
    while (total < length) {
        val read = input.read(target, offset + total, length - total)
        if (read <= 0) break
        total += read
    }
    return total
}

private fun readSynchsafeInt(bytes: ByteArray, offset: Int): Int {
    return ((bytes[offset].toInt() and 0x7F) shl 21) or
        ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
        ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
        (bytes[offset + 3].toInt() and 0x7F)
}

private fun readBigEndianInt(bytes: ByteArray, offset: Int): Int {
    return ((bytes[offset].toInt() and 0xFF) shl 24) or
        ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
        ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
        (bytes[offset + 3].toInt() and 0xFF)
}
