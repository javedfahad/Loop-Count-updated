package com.example.util

import com.example.model.AudioTrack
import com.example.model.UserFolder
import com.example.playback.FolderLoopMode

enum class VoicePlaybackAction {
    PLAY,
    PAUSE,
    STOP,
    NEXT,
    PREVIOUS,
    STOP_AFTER_FINISH
}

sealed class VoiceCommand {
    data class Playback(val action: VoicePlaybackAction) : VoiceCommand()

    data class RepeatCurrent(
        val count: Int,
        val stopAfterFinish: Boolean
    ) : VoiceCommand()

    data class PlayTrack(
        val query: String,
        val repeatCount: Int?,
        val stopAfterFinish: Boolean
    ) : VoiceCommand()

    data class FolderCommand(
        val folderQuery: String,
        val loopCount: Int?,
        val explicitMode: FolderLoopMode?
    ) : VoiceCommand()

    data class Search(val query: String) : VoiceCommand()
}

/**
 * Pure-Kotlin parser for spoken commands typed or dictated into the Search Bar.
 * Zero network calls, zero extra APK bloat.
 */
object VoiceCommandParser {

    private val WORD_NUMBERS = mapOf(
        "zero" to 0,
        "one" to 1, "once" to 1,
        "two" to 2, "twice" to 2,
        "three" to 3, "thrice" to 3,
        "four" to 4, "for" to 4,
        "five" to 5,
        "six" to 6,
        "seven" to 7,
        "eight" to 8,
        "nine" to 9,
        "ten" to 10,
        "eleven" to 11,
        "twelve" to 12,
        "thirteen" to 13,
        "fourteen" to 14,
        "fifteen" to 15,
        "sixteen" to 16,
        "seventeen" to 17,
        "eighteen" to 18,
        "nineteen" to 19,
        "twenty" to 20,
        "thirty" to 30,
        "forty" to 40,
        "fifty" to 50,
        "sixty" to 60,
        "seventy" to 70,
        "eighty" to 80,
        "ninety" to 90,
        "hundred" to 100
    )

    private val REPEAT_COUNT_PATTERNS = listOf(
        Regex("""\b(?:repeat|loop|play)\s+(?:it\s+|this\s+|song\s+|track\s+)?(\d{1,3})\s*(?:time|times|x)?\b"""),
        Regex("""\b(\d{1,3})\s*(?:time|times|x|rounds?)\b"""),
        Regex("""\b(?:repeat|loop)\s+(?:it\s+|this\s+|song\s+)?(once|twice|thrice)\b"""),
        Regex("""\b(once|twice|thrice)\b""")
    )

    private val ONE_BY_ONE_REGEX = Regex(
        """\b(?:each\s+song|every\s+song|one\s+by\s+one|per\s+song|individual(?:ly)?|then\s+(?:go\s+)?next)\b"""
    )
    private val LOOP_ALL_REGEX = Regex(
        """\b(?:all\s+songs?|whole\s+folder|entire\s+folder|folder\s+all|together|rounds?)\b"""
    )
    private val STOP_AFTER_REGEX = Regex(
        """\b(?:and\s+stop|then\s+stop|stop\s+after(?:\s+finish|\s+this\s+song|\s+it)?|auto\s*stop)\b"""
    )
    private val FOLDER_WORD_REGEX = Regex("""\bfolder\b""")

    fun parse(rawTranscript: String): VoiceCommand {
        val cleaned = rawTranscript
            .trim()
            .lowercase()
            .replace(Regex("""[^\p{L}\p{N}\s'-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleaned.isEmpty()) return VoiceCommand.Search("")

        val normalized = replaceNumberWords(cleaned)

        // 1. Direct short playback controls
        when (normalized) {
            "pause", "pause song", "pause music", "pause audio" ->
                return VoiceCommand.Playback(VoicePlaybackAction.PAUSE)
            "stop", "stop song", "stop music", "stop audio", "stop playing" ->
                return VoiceCommand.Playback(VoicePlaybackAction.STOP)
            "play", "resume", "resume song", "resume music", "continue" ->
                return VoiceCommand.Playback(VoicePlaybackAction.PLAY)
            "next", "next song", "next track", "skip", "skip song" ->
                return VoiceCommand.Playback(VoicePlaybackAction.NEXT)
            "previous", "previous song", "previous track", "prev", "last song", "go back" ->
                return VoiceCommand.Playback(VoicePlaybackAction.PREVIOUS)
            "stop after finish", "stop after this song", "stop after song" ->
                return VoiceCommand.Playback(VoicePlaybackAction.STOP_AFTER_FINISH)
        }

        val stopAfterFinish = STOP_AFTER_REGEX.containsMatchIn(normalized)
        val repeatCount = extractRepeatCount(normalized)
        val hasLoopIntent = repeatCount != null ||
            normalized.contains("repeat") ||
            normalized.contains("loop")
        val explicitFolderMode = when {
            ONE_BY_ONE_REGEX.containsMatchIn(normalized) -> FolderLoopMode.ONE_BY_ONE
            LOOP_ALL_REGEX.containsMatchIn(normalized) -> FolderLoopMode.LOOP_ALL
            else -> null
        }

        // 2. Folder commands (e.g., "open folder gym loop 3 times", "folder gym repeat each song 3 times")
        if (FOLDER_WORD_REGEX.containsMatchIn(normalized)) {
            val folderQuery = extractFolderName(normalized)
            return VoiceCommand.FolderCommand(
                folderQuery = folderQuery,
                loopCount = repeatCount ?: if (hasLoopIntent) 3 else null,
                explicitMode = explicitFolderMode
            )
        }

        // 3. Repeat current track (e.g., "repeat 13 times and stop", "loop 5 times")
        val stripped = stripCommandNoise(normalized)
        if (repeatCount != null && (stripped.isBlank() || stripped in setOf("this", "it", "song", "track", "music", "audio"))) {
            return VoiceCommand.RepeatCurrent(
                count = repeatCount.coerceIn(1, 999),
                stopAfterFinish = stopAfterFinish
            )
        }

        // 4. Play a specific song (+ optional repeat count & stop after finish)
        val startsWithPlayOrOpen = normalized.startsWith("play ") ||
            normalized.startsWith("start ") ||
            normalized.startsWith("listen ") ||
            normalized.startsWith("open ")
        if ((startsWithPlayOrOpen || repeatCount != null) && stripped.isNotBlank()) {
            return VoiceCommand.PlayTrack(
                query = stripped,
                repeatCount = repeatCount?.coerceIn(1, 999),
                stopAfterFinish = stopAfterFinish
            )
        }

        // 5. Fallback: plain search text
        return VoiceCommand.Search(cleaned)
    }

    fun findBestTrack(query: String, tracks: List<AudioTrack>): AudioTrack? {
        val q = normalizeMatchText(query)
        if (q.isEmpty() || tracks.isEmpty()) return null
        val qTokens = q.split(' ').filter { it.length >= 2 }

        var bestTrack: AudioTrack? = null
        var bestScore = 0

        for (track in tracks) {
            val title = normalizeMatchText(track.displayTitle)
            val artist = normalizeMatchText(track.displayArtist)
            val score = when {
                title == q -> 100
                title.startsWith(q) -> 85
                title.contains(q) -> 70
                artist == q -> 60
                artist.contains(q) -> 45
                qTokens.isNotEmpty() -> {
                    val matched = qTokens.count { token -> title.contains(token) || artist.contains(token) }
                    if (matched == 0) 0 else (matched * 35) / qTokens.size
                }
                else -> 0
            }
            if (score > bestScore) {
                bestScore = score
                bestTrack = track
            }
        }
        return if (bestScore >= 20) bestTrack else null
    }

    fun findBestFolder(query: String, folders: List<UserFolder>): UserFolder? {
        val q = normalizeMatchText(query)
        if (q.isEmpty() || folders.isEmpty()) return null
        val qTokens = q.split(' ').filter { it.length >= 2 }

        var bestFolder: UserFolder? = null
        var bestScore = 0

        for (folder in folders) {
            val name = normalizeMatchText(folder.name)
            val score = when {
                name == q -> 100
                name.startsWith(q) -> 85
                name.contains(q) -> 70
                qTokens.isNotEmpty() -> {
                    val matched = qTokens.count { token -> name.contains(token) }
                    if (matched == 0) 0 else (matched * 40) / qTokens.size
                }
                else -> 0
            }
            if (score > bestScore) {
                bestScore = score
                bestFolder = folder
            }
        }
        return if (bestScore >= 20) bestFolder else null
    }

    private fun extractRepeatCount(normalized: String): Int? {
        for (pattern in REPEAT_COUNT_PATTERNS) {
            val match = pattern.find(normalized) ?: continue
            val token = match.groupValues.getOrNull(1) ?: continue
            val parsed = token.toIntOrNull() ?: WORD_NUMBERS[token]
            if (parsed != null && parsed in 1..999) {
                return parsed
            }
        }
        return null
    }

    private fun extractFolderName(normalized: String): String {
        val cleaned = normalized
            .replace(STOP_AFTER_REGEX, " ")
            .replace(ONE_BY_ONE_REGEX, " ")
            .replace(LOOP_ALL_REGEX, " ")
            .replace(Regex("""\b(?:open|play|start|put|set|in|into|the|my|this|that|song|songs|track|tracks|music|audio|on|to|with|repeat|loop|for|go|next|then|and|please)\b"""), " ")
            .replace(Regex("""\b\d{1,3}\s*(?:time|times|x|rounds?)?\b"""), " ")
            .replace(Regex("""\b(?:once|twice|thrice|times?|rounds?)\b"""), " ")
            .replace(Regex("""\bfolder\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned
    }

    private fun stripCommandNoise(normalized: String): String {
        return normalized
            .replace(STOP_AFTER_REGEX, " ")
            .replace(ONE_BY_ONE_REGEX, " ")
            .replace(LOOP_ALL_REGEX, " ")
            .replace(Regex("""\b(?:repeat|loop)\s+(?:it\s+|this\s+|song\s+|track\s+)?\d{1,3}\s*(?:time|times|x)?\b"""), " ")
            .replace(Regex("""\b\d{1,3}\s*(?:time|times|x|rounds?)\b"""), " ")
            .replace(Regex("""\b(?:once|twice|thrice)\b"""), " ")
            .replace(Regex("""\b(?:play|start|listen|to|open|put|set|repeat|loop|song|track|music|audio|and|then|stop|after|finish|it|this|the|my|on|in|for|please)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun replaceNumberWords(input: String): String {
        val words = input.split(' ')
        val out = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            val w = words[i]
            // Avoid rewriting English preposition "for" into "4" unless followed by "time/times"
            if (w == "for") {
                val next = words.getOrNull(i + 1)
                if (next == "time" || next == "times") {
                    out.add("4")
                } else {
                    out.add(w)
                }
                i++
                continue
            }
            val num = WORD_NUMBERS[w]
            if (num != null && w !in setOf("once", "twice", "thrice")) {
                // Combine compound tens like "twenty five" -> "25"
                val next = words.getOrNull(i + 1)
                val nextNum = if (next != null && next !in setOf("for", "once", "twice", "thrice")) {
                    WORD_NUMBERS[next]
                } else null
                if (num in listOf(20, 30, 40, 50, 60, 70, 80, 90) && nextNum != null && nextNum in 1..9) {
                    out.add((num + nextNum).toString())
                    i += 2
                    continue
                }
                out.add(num.toString())
            } else {
                out.add(w)
            }
            i++
        }
        return out.joinToString(" ")
    }

    private fun normalizeMatchText(text: String): String {
        return text.lowercase()
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
