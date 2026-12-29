package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.model.AudioTrack
import java.io.File

/**
 * Universal Android System Share helper ("Share via App").
 * Opens Android's native share sheet so users can send one or multiple audio files
 * directly to WhatsApp, Gmail, Telegram, Bluetooth, Quick Share, Discord, Drive, etc.
 */
object AudioShareHelper {

    fun shareTracks(context: Context, tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) {
            Toast.makeText(context, "Select at least one song to share", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val shareableUris = ArrayList<Uri>()
            for (track in tracks) {
                resolveShareableUri(context, track)?.let { shareableUris.add(it) }
            }

            if (shareableUris.isEmpty()) {
                Toast.makeText(context, "Could not prepare selected audio files for sharing", Toast.LENGTH_SHORT).show()
                return
            }

            val shareIntent = if (shareableUris.size == 1) {
                val singleUri = shareableUris.first()
                val mimeType = resolveMimeType(context, singleUri)
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, singleUri)
                    putExtra(Intent.EXTRA_SUBJECT, tracks.first().displayTitle)
                    clipData = ClipData.newUri(context.contentResolver, tracks.first().displayTitle, singleUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val clip = ClipData.newUri(context.contentResolver, "Shared Songs", shareableUris.first()).apply {
                    for (i in 1 until shareableUris.size) {
                        addItem(ClipData.Item(shareableUris[i]))
                    }
                }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "audio/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareableUris)
                    putExtra(Intent.EXTRA_SUBJECT, "${shareableUris.size} songs from Tuny Music")
                    clipData = clip
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooserTitle = if (shareableUris.size == 1) {
                "Share \"${tracks.first().displayTitle}\""
            } else {
                "Share ${shareableUris.size} songs"
            }

            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(
                context,
                "Unable to open share menu: ${e.localizedMessage ?: "Unknown error"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun resolveShareableUri(context: Context, track: AudioTrack): Uri? {
        val rawUri = track.uri
        return when (rawUri.scheme?.lowercase()) {
            "content" -> rawUri
            "file" -> {
                val path = rawUri.path ?: return null
                val file = File(path)
                if (!file.exists()) return null
                val authority = "${context.packageName}.fileprovider"
                try {
                    FileProvider.getUriForFile(context, authority, file)
                } catch (_: IllegalArgumentException) {
                    // File is outside configured FileProvider paths: copy to cache/shared_audio safely
                    val sharedDir = File(context.cacheDir, "shared_audio").apply { mkdirs() }
                    val ext = file.extension
                        .lowercase()
                        .filter { it.isLetterOrDigit() }
                        .take(8)
                        .ifBlank { "mp3" }
                    val safeName = track.displayTitle
                        .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                        .trim()
                        .take(80)
                        .ifBlank { "audio_${track.id}" }
                    val cachedCopy = File(sharedDir, "$safeName.$ext")
                    val dirCanonical = sharedDir.canonicalPath + File.separator
                    if (!cachedCopy.canonicalPath.startsWith(dirCanonical)) {
                        return null
                    }
                    file.copyTo(cachedCopy, overwrite = true)
                    FileProvider.getUriForFile(context, authority, cachedCopy)
                }
            }
            else -> null
        }
    }

    private fun resolveMimeType(context: Context, uri: Uri): String {
        val detected = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        return if (!detected.isNullOrBlank() && detected.startsWith("audio/")) {
            detected
        } else {
            "audio/*"
        }
    }
}
