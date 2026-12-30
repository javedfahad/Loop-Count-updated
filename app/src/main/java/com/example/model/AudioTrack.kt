package com.example.model

import android.content.ContentUris
import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class AudioTrack(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val folderName: String,
    val albumId: Long = 0L,
    val dateAdded: Long = 0L,
    val relativePath: String = "",
    val fileName: String = "",
    val isMediaStoreRecording: Boolean = false
) {
    val displayArtist: String
        get() = if (artist.isBlank() || artist.equals("<unknown>", ignoreCase = true)) "Unknown Artist" else artist

    val displayTitle: String
        get() = if (title.isBlank()) "Untitled Audio" else title

    val formattedDuration: String
        get() = formatDuration(durationMs)

    val albumArtUri: Uri?
        get() = if (albumId > 0) {
            ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
        } else {
            null
        }

    companion object {
        fun formatDuration(ms: Long): String {
            if (ms <= 0) return "00:00"
            val totalSeconds = ms / 1000
            val minutes = totalSeconds / 60
            val remainingSeconds = totalSeconds % 60
            val hours = minutes / 60
            return if (hours > 0) {
                val remainingMinutes = minutes % 60
                String.format("%d:%02d:%02d", hours, remainingMinutes, remainingSeconds)
            } else {
                String.format("%02d:%02d", minutes, remainingSeconds)
            }
        }
    }
}

@Immutable
data class DeviceFolder(
    val name: String,
    val path: String,
    val trackCount: Int,
    val tracks: List<AudioTrack> = emptyList()
)

@Immutable
data class UserFolder(
    val id: Long,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val tracks: List<AudioTrack> = emptyList()
)
