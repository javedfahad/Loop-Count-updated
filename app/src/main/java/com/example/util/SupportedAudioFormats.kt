package com.example.util

import java.util.Locale

/**
 * Single source of truth for incoming and outgoing AUDIO-ONLY formats supported by Tuny Music.
 * Video containers and MIME types (such as mp4, mkv, webm, mov, avi, and video MIME types) are intentionally excluded.
 */
object SupportedAudioFormats {

    val AUDIO_EXTENSIONS: Set<String> = setOf(
        // Core & lossless
        "mp3", "mp2", "mp1", "wav", "wave", "flac", "alac", "ape", "wv", "tta",
        "aiff", "aif", "aifc", "au", "snd", "caf", "dsf", "dff",
        // AAC / Apple / Audiobooks
        "m4a", "m4b", "m4p", "m4r", "aac", "adts",
        // Ogg / Opus / Web audio
        "ogg", "oga", "opus", "spx", "weba", "mka",
        // Voice recordings / legacy / broadcast
        "amr", "awb", "3ga", "3gp", "3gpp", "wma", "ra", "mpc", "ac3", "eac3", "dts",
        // MIDI / ringtone sequences
        "mid", "midi", "xmf", "mxmf", "rtttl", "rtx", "ota", "imy"
    )

    val AUDIO_MIME_TYPES: Set<String> = setOf(
        "application/ogg",
        "application/x-ogg",
        "application/opus",
        "application/x-opus",
        "application/flac",
        "application/x-flac",
        "application/itunes",
        "application/x-m4a",
        "application/x-m4b",
        "application/x-wav",
        "application/x-wma",
        "application/vnd.ms-wma"
    )

    private val BLOCKED_MIME_PREFIXES = listOf("video/", "image/", "text/", "font/")
    private val BLOCKED_EXACT_MIMES = setOf(
        "application/pdf",
        "application/zip",
        "application/x-zip-compressed",
        "application/vnd.android.package-archive",
        "application/json",
        "application/xml",
        "application/octet-stream"
    )

    private val EXTENSION_TO_MIME: Map<String, String> = mapOf(
        "mp3" to "audio/mpeg",
        "mp2" to "audio/mpeg",
        "mp1" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "m4b" to "audio/mp4",
        "m4p" to "audio/mp4",
        "m4r" to "audio/mp4",
        "aac" to "audio/aac",
        "adts" to "audio/aac",
        "wav" to "audio/wav",
        "wave" to "audio/wav",
        "flac" to "audio/flac",
        "alac" to "audio/alac",
        "ape" to "audio/x-ape",
        "wv" to "audio/x-wavpack",
        "tta" to "audio/x-tta",
        "aiff" to "audio/aiff",
        "aif" to "audio/aiff",
        "aifc" to "audio/aiff",
        "au" to "audio/basic",
        "snd" to "audio/basic",
        "caf" to "audio/x-caf",
        "dsf" to "audio/x-dsf",
        "dff" to "audio/x-dff",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "opus" to "audio/opus",
        "spx" to "audio/ogg",
        "weba" to "audio/webm",
        "mka" to "audio/x-matroska",
        "amr" to "audio/amr",
        "awb" to "audio/amr-wb",
        "3ga" to "audio/3gpp",
        "3gp" to "audio/3gpp",
        "3gpp" to "audio/3gpp",
        "wma" to "audio/x-ms-wma",
        "ra" to "audio/x-pn-realaudio",
        "mpc" to "audio/x-musepack",
        "ac3" to "audio/ac3",
        "eac3" to "audio/eac3",
        "dts" to "audio/vnd.dts",
        "mid" to "audio/midi",
        "midi" to "audio/midi",
        "xmf" to "audio/midi",
        "mxmf" to "audio/midi",
        "rtttl" to "audio/midi",
        "rtx" to "audio/midi",
        "ota" to "audio/midi",
        "imy" to "audio/midi"
    )

    fun extractExtension(nameOrPath: String?): String {
        if (nameOrPath.isNullOrBlank()) return ""
        val clean = nameOrPath.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val dotIndex = clean.lastIndexOf('.')
        if (dotIndex < 0 || dotIndex == clean.lastIndex) return ""
        return clean.substring(dotIndex + 1).lowercase(Locale.ROOT).trim()
    }

    fun isSupportedAudioExtension(ext: String): Boolean =
        ext.lowercase(Locale.ROOT).trim().trimStart('.') in AUDIO_EXTENSIONS

    /**
     * Validates that an incoming VIEW/SEND intent represents an audio-only item.
     * Rejects video, image, text, APKs, PDFs, and non-audio extensions even when
     * delivered as application/octet-stream by browsers or chat apps.
     */
    fun isAllowedIncomingAudio(
        intentMimeType: String?,
        resolverMimeType: String?,
        displayNameOrPath: String?
    ): Boolean {
        val ext = extractExtension(displayNameOrPath)
        val mime = (resolverMimeType?.takeIf { it.isNotBlank() } ?: intentMimeType)
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()

        // Always reject explicit non-audio types like video/mp4, video/webm, image, etc.
        if (BLOCKED_MIME_PREFIXES.any { mime.startsWith(it) }) {
            return false
        }

        // Accept clear audio MIME types directly
        if (mime.startsWith("audio/") || mime in AUDIO_MIME_TYPES) {
            return true
        }

        // For generic/unknown MIME types (e.g. application/octet-stream from Chrome/Telegram/WhatsApp),
        // require a recognized audio-only file extension
        if (mime in BLOCKED_EXACT_MIMES) {
            return ext.isNotEmpty() && isSupportedAudioExtension(ext)
        }

        if (ext.isNotEmpty()) {
            return isSupportedAudioExtension(ext)
        }

        // Unknown MIME and no extension (rare content:// audio providers routed via audio filter):
        // allow only when MIME wasn't explicitly set to another non-audio type
        return mime.isEmpty() || mime == "*/*"
    }

    /**
     * Resolves an accurate audio MIME type for sharing, falling back to audio wildcard.
     */
    fun resolveAudioMimeType(detectedMime: String?, nameOrPath: String?): String {
        val clean = detectedMime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.startsWith("audio/") || clean in AUDIO_MIME_TYPES) {
            return clean
        }
        val ext = extractExtension(nameOrPath)
        return EXTENSION_TO_MIME[ext] ?: "audio/*"
    }
}
