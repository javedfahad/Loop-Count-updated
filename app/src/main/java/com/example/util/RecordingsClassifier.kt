package com.example.util

import com.example.model.AudioTrack
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class RecordingSourceApp(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    WHATSAPP_BUSINESS("whatsapp_business", "WhatsApp Business", "Business voice notes"),
    WHATSAPP("whatsapp", "WhatsApp", "Voice notes & audio"),
    TELEGRAM("telegram", "Telegram", "Voice & audio clips"),
    IMO("imo", "imo", "Voice notes & chats"),
    SIGNAL("signal", "Signal", "Private voice notes"),
    VIBER("viber", "Viber", "Voice messages"),
    MESSENGER("messenger", "Messenger", "Chat voice clips"),
    DISCORD("discord", "Discord", "Voice clips"),
    INSTAGRAM("instagram", "Instagram", "Voice messages"),
    SNAPCHAT("snapchat", "Snapchat", "Voice notes"),
    WECHAT("wechat", "WeChat", "Voice messages"),
    CALL_RECORDER("call_recorder", "Call Recordings", "Recorded phone calls"),
    VOICE_RECORDER("voice_recorder", "Voice Recorder", "Mic & sound recorders"),
    OTHER_RECORDINGS("other_recordings", "Other Recordings", "Saved voice clips")
}

data class RecordingItem(
    val track: AudioTrack,
    val sourceApp: RecordingSourceApp,
    val savedDate: LocalDate?,
    val timestampMs: Long
)

data class RecordingDateSection(
    val date: LocalDate?,
    val label: String,
    val items: List<RecordingItem>
)

data class RecordingAppGroup(
    val app: RecordingSourceApp,
    val totalCount: Int,
    val latestTimestampMs: Long,
    val latestDateLabel: String,
    val dateSections: List<RecordingDateSection>
) {
    val allTracks: List<AudioTrack>
        get() = dateSections.flatMap { section -> section.items.map { it.track } }
}

/**
 * Pure-Kotlin detector and date grouper for voice recordings saved by messaging,
 * calling, and recorder apps anywhere inside MediaStore-accessible storage.
 * Even a single matching recording creates a dedicated app group.
 */
object RecordingsClassifier {

    private val WA_DATE_REGEX = Regex("""\b(?:ptt|aud)[-_]?(\d{4})(\d{2})(\d{2})[-_]wa\d+""", RegexOption.IGNORE_CASE)
    private val COMPACT_DATE_REGEX = Regex("""\b(20\d{2})(\d{2})(\d{2})[-_]?(\d{2})(\d{2})?\b""")
    private val DASH_DATE_REGEX = Regex("""\b(20\d{2})[-_](0[1-9]|1[0-2])[-_](0[1-9]|[12]\d|3[01])\b""")
    private val WORD_SEPARATOR_REGEX = Regex("""[/\\_\-\.\s]+""")

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.getDefault())
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())

    /**
     * Detects which app a recording belongs to by inspecting its relative path, folder name,
     * title, and URI. Returns null for regular music tracks so songs don't clutter Recordings.
     */
    fun classify(track: AudioTrack): RecordingSourceApp? {
        val rawPath = track.relativePath.lowercase(Locale.ROOT)
        val rawFolder = track.folderName.lowercase(Locale.ROOT)
        val rawTitle = track.title.lowercase(Locale.ROOT)
        val rawUri = track.uri.toString().lowercase(Locale.ROOT)
        val combined = "$rawPath $rawFolder $rawTitle"
        val tokens = combined.split(WORD_SEPARATOR_REGEX).filter { it.isNotBlank() }.toSet()

        return when {
            // WhatsApp Business must be checked before WhatsApp
            containsAny(combined, "whatsapp business", "com.whatsapp.w4b", "whatsappbusiness") ->
                RecordingSourceApp.WHATSAPP_BUSINESS

            containsAny(combined, "whatsapp", "com.whatsapp") ||
                WA_DATE_REGEX.containsMatchIn(rawTitle) ||
                WA_DATE_REGEX.containsMatchIn(rawUri) ->
                RecordingSourceApp.WHATSAPP

            containsAny(combined, "telegram", "org.telegram") ||
                "telegram" in tokens ->
                RecordingSourceApp.TELEGRAM

            "imo" in tokens ||
                containsAny(combined, "com.imo", "imo voice", "imo audio", "imo record", "imo_voice", "imo_audio") ->
                RecordingSourceApp.IMO

            containsAny(combined, "org.thoughtcrime.securesms", "signal voice", "signal audio") ||
                ("signal" in tokens && hasRecordingCue(combined, tokens)) ->
                RecordingSourceApp.SIGNAL

            containsAny(combined, "com.viber", "viber") ->
                RecordingSourceApp.VIBER

            containsAny(combined, "com.facebook.orca", "facebook messenger") ||
                ("messenger" in tokens && hasRecordingCue(combined, tokens)) ->
                RecordingSourceApp.MESSENGER

            containsAny(combined, "com.discord", "discord") ->
                RecordingSourceApp.DISCORD

            containsAny(combined, "com.instagram", "instagram") && hasRecordingCue(combined, tokens) ->
                RecordingSourceApp.INSTAGRAM

            containsAny(combined, "com.snapchat", "snapchat") && hasRecordingCue(combined, tokens) ->
                RecordingSourceApp.SNAPCHAT

            containsAny(combined, "wechat", "micromsg", "tencent") ->
                RecordingSourceApp.WECHAT

            isCallRecording(rawPath, rawFolder, rawTitle, tokens) ->
                RecordingSourceApp.CALL_RECORDER

            isVoiceRecorder(rawPath, rawFolder, rawTitle, tokens) ->
                RecordingSourceApp.VOICE_RECORDER

            hasStrongGenericVoiceCue(rawTitle, rawPath) ->
                RecordingSourceApp.OTHER_RECORDINGS

            else -> null
        }
    }

    fun isRecording(track: AudioTrack): Boolean = classify(track) != null

    /**
     * Returns only regular music/audio tracks, strictly excluding all detected recordings
     * so they appear exclusively in the Recordings section.
     */
    fun filterLibraryTracks(tracks: List<AudioTrack>): List<AudioTrack> =
        tracks.filter { !isRecording(it) }

    /**
     * Groups all detected recordings by source app, and inside each app groups them by saved date
     * (newest first). Every app with at least 1 recording is included.
     */
    fun groupRecordings(
        tracks: List<AudioTrack>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<RecordingAppGroup> {
        val byApp = LinkedHashMap<RecordingSourceApp, MutableList<RecordingItem>>()

        for (track in tracks) {
            val app = classify(track) ?: continue
            val timestampMs = resolveTimestampMs(track, zoneId)
            val savedDate = if (timestampMs > 0L) {
                Instant.ofEpochMilli(timestampMs).atZone(zoneId).toLocalDate()
            } else {
                null
            }
            byApp.getOrPut(app) { mutableListOf() }.add(
                RecordingItem(
                    track = track,
                    sourceApp = app,
                    savedDate = savedDate,
                    timestampMs = timestampMs
                )
            )
        }

        return byApp.entries.map { (app, items) ->
            val sortedItems = items.sortedWith(
                compareByDescending<RecordingItem> { it.timestampMs }
                    .thenBy { it.track.displayTitle.lowercase(Locale.ROOT) }
            )
            val groupedByDate = sortedItems.groupBy { it.savedDate }
            val dateSections = groupedByDate.entries
                .sortedWith(
                    compareByDescending<Map.Entry<LocalDate?, List<RecordingItem>>> {
                        it.key?.toEpochDay() ?: Long.MIN_VALUE
                    }
                )
                .map { (date, dateItems) ->
                    RecordingDateSection(
                        date = date,
                        label = formatDateLabel(date, today),
                        items = dateItems
                    )
                }
            val latestItem = sortedItems.firstOrNull()
            RecordingAppGroup(
                app = app,
                totalCount = sortedItems.size,
                latestTimestampMs = latestItem?.timestampMs ?: 0L,
                latestDateLabel = formatDateLabel(latestItem?.savedDate, today),
                dateSections = dateSections
            )
        }.sortedWith(
            compareByDescending<RecordingAppGroup> { it.latestTimestampMs }
                .thenBy { it.app.displayName.lowercase(Locale.ROOT) }
        )
    }

    fun formatDateLabel(date: LocalDate?, today: LocalDate = LocalDate.now()): String {
        if (date == null) return "Unknown Date"
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> date.format(DATE_FORMATTER)
        }
    }

    fun formatTime(timestampMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        if (timestampMs <= 0L) return ""
        return Instant.ofEpochMilli(timestampMs).atZone(zoneId).toLocalTime().format(TIME_FORMATTER)
    }

    /**
     * Resolves the saved timestamp in epoch milliseconds.
     * MediaStore dateAdded is usually in seconds, while some models/tests pass milliseconds.
     * Falls back to date patterns inside WhatsApp/recorder filenames if dateAdded is missing.
     */
    internal fun resolveTimestampMs(
        track: AudioTrack,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val raw = track.dateAdded
        if (raw > 0L) {
            return if (raw > 10_000_000_000L) raw else raw * 1000L
        }
        val title = track.title
        WA_DATE_REGEX.find(title)?.let { m ->
            return safeDateToMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3], zoneId)
        }
        DASH_DATE_REGEX.find(title)?.let { m ->
            return safeDateToMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3], zoneId)
        }
        COMPACT_DATE_REGEX.find(title)?.let { m ->
            return safeDateToMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3], zoneId)
        }
        return 0L
    }

    private fun safeDateToMillis(year: String, month: String, day: String, zoneId: ZoneId): Long {
        return runCatching {
            val localDate = LocalDate.of(year.toInt(), month.toInt(), day.toInt())
            localDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        }.getOrDefault(0L)
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }

    private fun hasRecordingCue(combined: String, tokens: Set<String>): Boolean =
        "voice" in tokens || "record" in tokens || "recording" in tokens || "recordings" in tokens ||
            "ptt" in tokens || "note" in tokens || "notes" in tokens ||
            containsAny(combined, "voice note", "voice message", "audio note", "recorded")

    private fun isCallRecording(
        rawPath: String,
        rawFolder: String,
        rawTitle: String,
        tokens: Set<String>
    ): Boolean {
        return containsAny(rawPath, "call recording", "call_rec", "callrecord", "cube acr", "calllog", "/calls/") ||
            containsAny(rawFolder, "call recording", "call_rec", "callrecord", "calls") ||
            containsAny(rawTitle, "call recording", "call_rec", "callrecord", "cubeacr") ||
            ("call" in tokens && ("rec" in tokens || "recording" in tokens || "recordings" in tokens))
    }

    private fun isVoiceRecorder(
        rawPath: String,
        rawFolder: String,
        rawTitle: String,
        tokens: Set<String>
    ): Boolean {
        return containsAny(
            rawPath,
            "voice recorder", "sound recorder", "recordings/", "mi sound",
            "easy voice", "samsung voice", "pixel recorder", "voice memo",
            "voicememo", "voice notes", "audio_rec", "sound_recorder", "voice_recorder",
            "miui/sound_recorder", "sounds/"
        ) ||
            rawFolder in setOf("recordings", "recording", "voice recorder", "sound recorder", "sound_recorder", "sounds", "voice notes", "voicememos", "voice memos", "recorder") ||
            rawTitle.startsWith("voice_") ||
            rawTitle.startsWith("rec_") ||
            rawTitle.startsWith("recording_") ||
            rawTitle.startsWith("recording ")
    }

    private fun hasStrongGenericVoiceCue(rawTitle: String, rawPath: String): Boolean {
        return rawTitle.startsWith("ptt-") ||
            rawTitle.startsWith("ptt_") ||
            rawTitle.startsWith("aud-") && rawTitle.contains("-wa") ||
            rawPath.contains("/voice notes/") ||
            rawPath.contains("/voicenotes/")
    }
}
