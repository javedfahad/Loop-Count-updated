// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.util
//
// import com.example.model.AudioTrack
// import com.example.model.UserFolder
// import com.example.playback.FolderLoopMode
// import java.text.Normalizer
// import kotlin.math.max
// import kotlin.math.min
//
// enum class VoicePlaybackAction {
//     PLAY,
//     PAUSE,
//     STOP,
//     NEXT,
//     PREVIOUS,
//     STOP_AFTER_FINISH
// }
//
// enum class VoiceSegmentType {
//     LAST,
//     FIRST
// }
//
// data class VoiceSegment(
//     val type: VoiceSegmentType,
//     val durationMs: Long
// )
//
// enum class VoiceNavDestination {
//     HOME,
//     FOLDERS,
//     APPEARANCE,
//     SETTINGS,
//     ABOUT,
//     SUPPORT,
//     NOW_PLAYING,
//     BACK
// }
//
// sealed class VoiceCommand {
//     data class Playback(val action: VoicePlaybackAction) : VoiceCommand()
//
//     data class RepeatCurrent(
//         val count: Int,
//         val stopAfterFinish: Boolean
//     ) : VoiceCommand()
//
//     data class PlaySegmentCurrent(
//         val segment: VoiceSegment,
//         val repeatCount: Int?,
//         val stopAfterFinish: Boolean
//     ) : VoiceCommand()
//
//     data class SeekCurrent(
//         val positionMs: Long
//     ) : VoiceCommand()
//
//     data class ResumeTrack(
//         val query: String
//     ) : VoiceCommand()
//
//     data class PlayTrack(
//         val query: String,
//         val repeatCount: Int?,
//         val stopAfterFinish: Boolean,
//         val segment: VoiceSegment? = null,
//         val startPositionMs: Long? = null
//     ) : VoiceCommand()
//
//     data class FolderCommand(
//         val folderQuery: String,
//         val loopCount: Int?,
//         val explicitMode: FolderLoopMode?,
//         val resumeSaved: Boolean = false
//     ) : VoiceCommand()
//
//     data class SetEffect(val mode: VoiceEffectTarget) : VoiceCommand()
//
//     data class SetThemeColor(val color: VoiceColorTarget) : VoiceCommand()
//
//     data class SetThemeMode(val mode: VoiceThemeModeTarget) : VoiceCommand()
//
//     data class SetTwinColor(
//         val first: VoiceColorTarget,
//         val second: VoiceColorTarget
//     ) : VoiceCommand()
//
//     data object DisableTwinColor : VoiceCommand()
//
//     data object SwapTwinColors : VoiceCommand()
//
//     data class DualListen(val action: VoiceDualListenAction) : VoiceCommand()
//
//     data class SortCommand(
//         val field: VoiceSortField,
//         val ascending: Boolean,
//         val folderQuery: String?
//     ) : VoiceCommand()
//
//     data class CreateFolder(
//         val folderName: String,
//         val trackQuery: String? = null
//     ) : VoiceCommand()
//
//     data class AddTrackToFolder(
//         val trackQuery: String,
//         val folderQuery: String
//     ) : VoiceCommand()
//
//     data class CreateFolderFromRange(
//         val sourceFolderQuery: String?,
//         val startIndex: Int,
//         val endIndex: Int,
//         val newFolderName: String
//     ) : VoiceCommand()
//
//     data class PlayFolderTrackNumber(
//         val folderQuery: String?,
//         val trackNumber: Int
//     ) : VoiceCommand()
//
//     data class Navigate(val destination: VoiceNavDestination) : VoiceCommand()
//
//     data class Search(val query: String) : VoiceCommand()
// }
//
// /**
//  * Pure-Kotlin parser & spelling-tolerant matcher for spoken commands.
//  * Zero network calls, zero extra APK bloat.
//  */
// object VoiceCommandParser {
//
//     private val WORD_NUMBERS = mapOf(
//         "zero" to 0,
//         "one" to 1, "once" to 1,
//         "two" to 2, "twice" to 2,
//         "three" to 3, "thrice" to 3,
//         "four" to 4, "for" to 4,
//         "five" to 5,
//         "six" to 6,
//         "seven" to 7,
//         "eight" to 8,
//         "nine" to 9,
//         "ten" to 10,
//         "eleven" to 11,
//         "twelve" to 12,
//         "thirteen" to 13,
//         "fourteen" to 14,
//         "fifteen" to 15,
//         "sixteen" to 16,
//         "seventeen" to 17,
//         "eighteen" to 18,
//         "nineteen" to 19,
//         "twenty" to 20,
//         "thirty" to 30,
//         "forty" to 40,
//         "fifty" to 50,
//         "sixty" to 60,
//         "seventy" to 70,
//         "eighty" to 80,
//         "ninety" to 90,
//         "hundred" to 100
//     )
//
//     private val REPEAT_COUNT_PATTERNS = listOf(
//         Regex("""\b(?:repeat|loop)\s+(?:it\s+|this\s+|song\s+|track\s+)?(\d{1,3})\s*(?:time|times|x)?\b"""),
//         Regex("""\bplay\s+(?:it\s+|this\s+|song\s+|track\s+)?(\d{1,3})\s*(?:time|times|x)\b"""),
//         Regex("""\b(\d{1,3})\s*(?:time|times|x|rounds?)\b"""),
//         Regex("""\b(?:repeat|loop)\s+(?:it\s+|this\s+|song\s+)?(once|twice|thrice)\b"""),
//         Regex("""\b(once|twice|thrice)\b""")
//     )
//
//     private val SEGMENT_REGEX = Regex(
//         """\b(last|final|ending|end|first|starting|start|opening)\s+(?:(\d{1,3})\s*(hours?|hrs?|h))?\s*(?:and\s+)?(?:(\d{1,3})\s*(minutes?|mins?|m))?\s*(?:and\s+)?(?:(\d{1,3})\s*(seconds?|secs?|s))?\b"""
//     )
//
//     private val ONE_BY_ONE_REGEX = Regex(
//         """\b(?:each\s+song|every\s+song|one\s+by\s+one|per\s+song|individual(?:ly)?|then\s+(?:go\s+)?next)\b"""
//     )
//     private val LOOP_ALL_REGEX = Regex(
//         """\b(?:all\s+songs?|whole\s+folder|entire\s+folder|folder\s+all|together|rounds?)\b"""
//     )
//     private val STOP_AFTER_REGEX = Regex(
//         """\b(?:and\s+stop|then\s+stop|stop\s+after(?:\s+finish|\s+this\s+song|\s+it)?|auto\s*stop)\b"""
//     )
//     private val FOLDER_WORD_REGEX = Regex("""\bfolder\b""")
//     private val DIACRITICS_REGEX = Regex("""\p{M}+""")
//     private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]""")
//     private val SPACES_REGEX = Regex("""\s+""")
//
//     private val RESUME_PHRASE_REGEX = Regex(
//         """\b(?:from\s+where\s+i\s+(?:stopped|left\s+off|paused)|where\s+i\s+(?:stopped|left\s+off|paused)|from\s+last\s+time|last\s+position|saved\s+position|where\s+it\s+stopped)\b"""
//     )
//
//     private val START_TIMESTAMP_REGEX = Regex(
//         """\b(?:from|at|jump\s+to|skip\s+to|go\s+to|seek\s+to|start(?:ing)?\s+at|start(?:ing)?\s+from)\s+(?:the\s+)?(?:(\d{1,3})\s*(hours?|hrs?|h))?\s*(?:and\s+)?(?:(\d{1,3})\s*(minutes?|mins?|m))?\s*(?:and\s+)?(?:(\d{1,3})\s*(seconds?|secs?|s))?\b"""
//     )
//
//     fun parse(rawTranscript: String): VoiceCommand {
//         val withExpandedTimestamps = expandColonTimestamps(rawTranscript.trim().lowercase())
//         val cleaned = withExpandedTimestamps
//             .replace(Regex("""[^\p{L}\p{N}\s'-]"""), " ")
//             .replace(SPACES_REGEX, " ")
//             .trim()
//
//         if (cleaned.isEmpty()) return VoiceCommand.Search("")
//
//         val normalized = preprocessDurationPhrases(replaceNumberWords(cleaned))
//
//         // 1. Direct short playback controls
//         when (normalized) {
//             "pause", "pause song", "pause music", "pause audio" ->
//                 return VoiceCommand.Playback(VoicePlaybackAction.PAUSE)
//             "stop", "stop song", "stop music", "stop audio", "stop playing" ->
//                 return VoiceCommand.Playback(VoicePlaybackAction.STOP)
//             "play", "resume", "resume song", "resume music", "continue" ->
//                 return VoiceCommand.Playback(VoicePlaybackAction.PLAY)
//             "next", "next song", "next track", "skip", "skip song" ->
//                 return VoiceCommand.Playback(VoicePlaybackAction.NEXT)
//             "previous", "previous song", "previous track", "prev", "last song", "go back" ->
//                 return VoiceCommand.Playback(VoicePlaybackAction.PREVIOUS)
//             "stop after finish", "stop after this song", "stop after song" ->
//                 return VoiceCommand.Playback(VoicePlaybackAction.STOP_AFTER_FINISH)
//         }
//
//         // 1.5 App-control commands (effects, dual listen, sort, create folder, range copy, play #N from folder)
//         VoiceActionParsers.parseAppAction(normalized)?.let { return it }
//
//         val hasResumePhrase = RESUME_PHRASE_REGEX.containsMatchIn(normalized)
//         val startsWithResumeVerb = normalized.startsWith("resume ") || normalized.startsWith("continue ")
//         val stopAfterFinish = STOP_AFTER_REGEX.containsMatchIn(normalized)
//
//         // Strip resume phrase first so "from last time" isn't confused with "last N min" or "from timestamp"
//         val afterResumeStrip = if (hasResumePhrase) {
//             normalized.replace(RESUME_PHRASE_REGEX, " ").replace(SPACES_REGEX, " ").trim()
//         } else {
//             normalized
//         }
//
//         // Check for explicit start timestamp ("from 2 hours 15 minutes", "jump to 1:30:00", "skip to 45 minutes")
//         val timestampExtraction = if (!hasResumePhrase) extractStartTimestamp(afterResumeStrip) else null
//         val afterTimestampStrip = timestampExtraction?.remaining ?: afterResumeStrip
//         val startPositionMs = timestampExtraction?.positionMs
//
//         val segmentExtraction = if (!hasResumePhrase && startPositionMs == null) {
//             extractSegment(afterTimestampStrip)
//         } else null
//         val textWithoutTiming = segmentExtraction?.remaining ?: afterTimestampStrip
//         val segment = segmentExtraction?.segment
//
//         val repeatCount = extractRepeatCount(textWithoutTiming)
//         val hasLoopIntent = repeatCount != null ||
//             textWithoutTiming.contains("repeat") ||
//             textWithoutTiming.contains("loop")
//         val explicitFolderMode = when {
//             ONE_BY_ONE_REGEX.containsMatchIn(textWithoutTiming) -> FolderLoopMode.ONE_BY_ONE
//             LOOP_ALL_REGEX.containsMatchIn(textWithoutTiming) -> FolderLoopMode.LOOP_ALL
//             else -> null
//         }
//
//         // 2. Folder commands (e.g., "open folder gym loop 3 times", "resume folder audiobook")
//         if (FOLDER_WORD_REGEX.containsMatchIn(textWithoutTiming)) {
//             val folderQuery = extractFolderName(textWithoutTiming)
//             return VoiceCommand.FolderCommand(
//                 folderQuery = folderQuery,
//                 loopCount = repeatCount ?: if (hasLoopIntent) 3 else null,
//                 explicitMode = explicitFolderMode,
//                 resumeSaved = (hasResumePhrase || startsWithResumeVerb) && !hasLoopIntent
//             )
//         }
//
//         val stripped = stripCommandNoise(textWithoutTiming)
//
//         // 3. Resume a specific song/book at its saved position ("resume atomic habits", "play book where I stopped")
//         if ((hasResumePhrase || startsWithResumeVerb) && repeatCount == null && segment == null && startPositionMs == null) {
//             return if (stripped.isBlank() || stripped in setOf("this", "it", "song", "track", "music", "audio", "book", "audiobook")) {
//                 VoiceCommand.Playback(VoicePlaybackAction.PLAY)
//             } else {
//                 VoiceCommand.ResumeTrack(query = stripped)
//             }
//         }
//
//         // 4. Seek currently loaded track/book to an exact timestamp ("play from 2 hours 15 minutes", "jump to 1:30:00")
//         if (startPositionMs != null && (stripped.isBlank() || stripped in setOf("this", "it", "song", "track", "music", "audio", "book", "audiobook"))) {
//             return VoiceCommand.SeekCurrent(positionMs = startPositionMs)
//         }
//
//         // 5. Segment on current track (e.g., "play last 2 minutes", "last 30 seconds repeat 3 times and stop")
//         if (segment != null && (stripped.isBlank() || stripped in setOf("this", "it", "song", "track", "music", "audio", "book", "audiobook"))) {
//             return VoiceCommand.PlaySegmentCurrent(
//                 segment = segment,
//                 repeatCount = repeatCount?.coerceIn(1, 999),
//                 stopAfterFinish = stopAfterFinish
//             )
//         }
//
//         // 6. Repeat current track (e.g., "repeat 13 times and stop", "loop 5 times")
//         if (repeatCount != null && (stripped.isBlank() || stripped in setOf("this", "it", "song", "track", "music", "audio"))) {
//             return VoiceCommand.RepeatCurrent(
//                 count = repeatCount.coerceIn(1, 999),
//                 stopAfterFinish = stopAfterFinish
//             )
//         }
//
//         // 7. Play a specific song/book (+ optional start timestamp, segment, repeat count & stop after finish)
//         val startsWithPlayOrOpen = normalized.startsWith("play ") ||
//             normalized.startsWith("start ") ||
//             normalized.startsWith("listen ") ||
//             normalized.startsWith("open ")
//         if ((startsWithPlayOrOpen || repeatCount != null || segment != null || startPositionMs != null) && stripped.isNotBlank()) {
//             return VoiceCommand.PlayTrack(
//                 query = stripped,
//                 repeatCount = repeatCount?.coerceIn(1, 999),
//                 stopAfterFinish = stopAfterFinish,
//                 segment = segment,
//                 startPositionMs = startPositionMs
//             )
//         }
//
//         // 8. Fallback: plain search text
//         return VoiceCommand.Search(cleaned)
//     }
//
//     fun findBestTrack(query: String, tracks: List<AudioTrack>): AudioTrack? {
//         val q = normalizeMatchText(query)
//         if (q.isEmpty() || tracks.isEmpty()) return null
//
//         var bestTrack: AudioTrack? = null
//         var bestScore = 0
//
//         for (track in tracks) {
//             val titleScore = scoreTextMatch(q, track.displayTitle)
//             val artistScore = (scoreTextMatch(q, track.displayArtist) * 85) / 100
//             val score = max(titleScore, artistScore)
//             if (score > bestScore) {
//                 bestScore = score
//                 bestTrack = track
//             }
//         }
//         return if (bestScore >= 52) bestTrack else null
//     }
//
//     fun filterTracksFuzzy(query: String, tracks: List<AudioTrack>): List<AudioTrack> {
//         val q = normalizeMatchText(query)
//         if (q.isEmpty() || tracks.isEmpty()) return tracks
//         return tracks.mapNotNull { track ->
//             val score = max(
//                 scoreTextMatch(q, track.displayTitle),
//                 (scoreTextMatch(q, track.displayArtist) * 85) / 100
//             )
//             if (score >= 52) track to score else null
//         }.sortedByDescending { it.second }.map { it.first }
//     }
//
//     fun findBestFolder(query: String, folders: List<UserFolder>): UserFolder? {
//         val q = normalizeMatchText(query)
//         if (q.isEmpty() || folders.isEmpty()) return null
//
//         var bestFolder: UserFolder? = null
//         var bestScore = 0
//
//         for (folder in folders) {
//             val score = scoreTextMatch(q, folder.name)
//             if (score > bestScore) {
//                 bestScore = score
//                 bestFolder = folder
//             }
//         }
//         return if (bestScore >= 52) bestFolder else null
//     }
//
//     /**
//      * Scores how well a spoken/typed query matches a candidate title or folder name (0..100).
//      * Combines exact, substring, token overlap, Levenshtein edit similarity, and phonetic skeleton matching
//      * so transliteration/spelling variants (e.g., "baqra", "baqarh", "baqarah") match accurately.
//      */
//     internal fun scoreTextMatch(rawQuery: String, rawCandidate: String): Int {
//         val q = normalizeMatchText(rawQuery)
//         val c = normalizeMatchText(rawCandidate)
//         if (q.isEmpty() || c.isEmpty()) return 0
//
//         if (c == q) return 100
//         if (c.startsWith(q)) return 94
//         if (c.contains(q)) return 88
//
//         // Compact spaceless match handles e.g. "lofi" vs "lo fi", "al baqarah" vs "albaqarah"
//         val qCompact = q.replace(" ", "")
//         val cCompact = c.replace(" ", "")
//         if (qCompact.length >= 3 && cCompact.contains(qCompact)) return 86
//
//         val qTokens = q.split(' ').filter { it.length >= 2 }
//         val cTokens = c.split(' ').filter { it.length >= 2 }
//         if (qTokens.isEmpty() || cTokens.isEmpty()) return 0
//
//         var totalTokenScore = 0.0
//         var strongMatches = 0
//         for (qt in qTokens) {
//             var bestTokenScore = 0.0
//             for (ct in cTokens) {
//                 val s = scoreSingleToken(qt, ct)
//                 if (s > bestTokenScore) bestTokenScore = s
//             }
//             totalTokenScore += bestTokenScore
//             if (bestTokenScore >= 0.65) strongMatches++
//         }
//
//         // Check compact phonetic match for joined words (e.g. "surahbaqra" vs "surah al baqarah")
//         if (qCompact.length >= 4 && strongMatches == 0) {
//             val qSkel = phoneticSkeleton(qCompact)
//             val cSkel = phoneticSkeleton(cCompact)
//             if (qSkel.length >= 3 && cSkel.contains(qSkel)) {
//                 return 74
//             }
//         }
//
//         if (strongMatches == 0) return 0
//         val avg = totalTokenScore / qTokens.size
//         // Boost single-word partial queries like "baqra" inside "surah al baqarah"
//         return (avg * 86.0).toInt().coerceIn(0, 86)
//     }
//
//     private fun scoreSingleToken(qToken: String, cToken: String): Double {
//         if (qToken == cToken) return 1.0
//         if (qToken.length >= 3 && cToken.startsWith(qToken)) return 0.90
//         if (qToken.length >= 3 && cToken.contains(qToken)) return 0.84
//         if (cToken.length >= 3 && qToken.contains(cToken)) return 0.78
//
//         val qSkel = phoneticSkeleton(qToken)
//         val cSkel = phoneticSkeleton(cToken)
//         if (qSkel.length >= 2 && qSkel == cSkel) {
//             val lenRatio = min(qToken.length, cToken.length).toDouble() / max(qToken.length, cToken.length)
//             if (lenRatio >= 0.5) return 0.88
//         }
//
//         if (qToken.length >= 3 && cToken.length >= 3) {
//             val dist = levenshtein(qToken, cToken)
//             val maxLen = max(qToken.length, cToken.length)
//             val sim = 1.0 - dist.toDouble() / maxLen.toDouble()
//             if (sim >= 0.60) {
//                 return 0.80 * sim
//             }
//         }
//
//         if (qSkel.length >= 3 && cSkel.length >= 3) {
//             val skelDist = levenshtein(qSkel, cSkel)
//             if (skelDist <= 1 && max(qSkel.length, cSkel.length) >= 3) {
//                 val lenRatio = min(qToken.length, cToken.length).toDouble() / max(qToken.length, cToken.length)
//                 if (lenRatio >= 0.55) return 0.72
//             }
//         }
//
//         return 0.0
//     }
//
//     /**
//      * Converts a word into a simplified consonant skeleton to bridge common transliteration spellings.
//      * e.g., "baqarah" -> "bkr", "baqra" -> "bkr", "baqarh" -> "bkr", "yaseen" -> "ysn", "yasin" -> "ysn".
//      */
//     internal fun phoneticSkeleton(word: String): String {
//         if (word.isEmpty()) return ""
//         var s = word.lowercase()
//             .replace("ph", "f")
//             .replace("kh", "k")
//             .replace("gh", "g")
//             .replace("sh", "s")
//             .replace("th", "t")
//             .replace("dh", "d")
//             .replace("zh", "z")
//             .replace("qu", "k")
//             .replace("q", "k")
//             .replace("c", "k")
//             .replace("w", "v")
//             .replace("z", "s")
//
//         // Collapse doubled letters
//         val dedup = StringBuilder(s.length)
//         for (ch in s) {
//             if (dedup.isEmpty() || dedup.last() != ch) {
//                 dedup.append(ch)
//             }
//         }
//         s = dedup.toString()
//
//         // Strip trailing silent h
//         if (s.length > 2 && s.endsWith('h')) {
//             s = s.dropLast(1)
//         }
//
//         // Remove vowels and interior h while preserving the first character
//         val vowels = setOf('a', 'e', 'i', 'o', 'u')
//         val out = StringBuilder(s.length)
//         for (i in s.indices) {
//             val ch = s[i]
//             if (i == 0) {
//                 out.append(ch)
//             } else if (ch !in vowels && ch != 'h') {
//                 out.append(ch)
//             }
//         }
//
//         // Collapse duplicates created after vowel removal
//         val finalSkel = StringBuilder(out.length)
//         for (ch in out) {
//             if (finalSkel.isEmpty() || finalSkel.last() != ch) {
//                 finalSkel.append(ch)
//             }
//         }
//         return finalSkel.toString()
//     }
//
//     private fun levenshtein(a: String, b: String): Int {
//         if (a == b) return 0
//         if (a.isEmpty()) return b.length
//         if (b.isEmpty()) return a.length
//
//         var prev = IntArray(b.length + 1) { it }
//         var curr = IntArray(b.length + 1)
//
//         for (i in 1..a.length) {
//             curr[0] = i
//             val ca = a[i - 1]
//             for (j in 1..b.length) {
//                 val cost = if (ca == b[j - 1]) 0 else 1
//                 curr[j] = min(
//                     min(curr[j - 1] + 1, prev[j] + 1),
//                     prev[j - 1] + cost
//                 )
//             }
//             val tmp = prev
//             prev = curr
//             curr = tmp
//         }
//         return prev[b.length]
//     }
//
//     private data class SegmentExtraction(
//         val segment: VoiceSegment,
//         val remaining: String
//     )
//
//     private data class TimestampExtraction(
//         val positionMs: Long,
//         val remaining: String
//     )
//
//     private fun expandColonTimestamps(input: String): String {
//         return input
//             .replace(Regex("""\b(\d{1,2}):(\d{1,2}):(\d{1,2})\b""")) { match ->
//                 val h = match.groupValues[1]
//                 val m = match.groupValues[2]
//                 val s = match.groupValues[3]
//                 "$h hours $m minutes $s seconds"
//             }
//             .replace(Regex("""\b(\d{1,3}):(\d{1,2})\b""")) { match ->
//                 val m = match.groupValues[1]
//                 val s = match.groupValues[2]
//                 "$m minutes $s seconds"
//             }
//     }
//
//     private fun preprocessDurationPhrases(input: String): String {
//         return input
//             .replace(Regex("""\b(\d{1,2})\s+and\s+(?:a\s+)?half\s+hours?\b""")) { "${it.groupValues[1]} hours 30 minutes" }
//             .replace(Regex("""\bhalf\s+(?:a\s+|an\s+)?hour\b"""), "30 minutes")
//             .replace(Regex("""\bquarter\s+(?:of\s+an\s+|an?\s+)?hour\b"""), "15 minutes")
//             .replace(Regex("""\bhalf\s+(?:a\s+|an\s+)?minute\b"""), "30 seconds")
//             .replace(Regex("""\bcouple\s+(?:of\s+)?minutes?\b"""), "2 minutes")
//             .replace(Regex("""\b(?:a|an)\s+minute\b"""), "1 minute")
//             .replace(Regex("""\b(?:a|an)\s+hour\b"""), "1 hour")
//             .replace(Regex("""\b(?:a|an)\s+second\b"""), "1 second")
//     }
//
//     private fun extractStartTimestamp(normalized: String): TimestampExtraction? {
//         for (match in START_TIMESTAMP_REGEX.findAll(normalized)) {
//             val hours = match.groupValues[1].toLongOrNull() ?: 0L
//             val minutes = match.groupValues[3].toLongOrNull() ?: 0L
//             val seconds = match.groupValues[5].toLongOrNull() ?: 0L
//
//             val totalMs = (hours * 3600L + minutes * 60L + seconds) * 1000L
//             if (totalMs <= 0L) continue
//
//             val remaining = normalized
//                 .removeRange(match.range)
//                 .replace(Regex("""\b(?:of|the|from|at|to)\b"""), " ")
//                 .replace(SPACES_REGEX, " ")
//                 .trim()
//
//             return TimestampExtraction(
//                 positionMs = totalMs,
//                 remaining = remaining
//             )
//         }
//         return null
//     }
//
//     private fun extractSegment(normalized: String): SegmentExtraction? {
//         for (match in SEGMENT_REGEX.findAll(normalized)) {
//             val keyword = match.groupValues[1]
//             val hours = match.groupValues[2].toLongOrNull() ?: 0L
//             val minutes = match.groupValues[4].toLongOrNull() ?: 0L
//             val seconds = match.groupValues[6].toLongOrNull() ?: 0L
//
//             val totalMs = (hours * 3600L + minutes * 60L + seconds) * 1000L
//             if (totalMs <= 0L) continue
//
//             val type = when (keyword) {
//                 "last", "final", "ending", "end" -> VoiceSegmentType.LAST
//                 else -> VoiceSegmentType.FIRST
//             }
//
//             val remaining = normalized
//                 .removeRange(match.range)
//                 .replace(Regex("""\b(?:of|the|from)\b"""), " ")
//                 .replace(SPACES_REGEX, " ")
//                 .trim()
//
//             return SegmentExtraction(
//                 segment = VoiceSegment(type = type, durationMs = totalMs),
//                 remaining = remaining
//             )
//         }
//         return null
//     }
//
//     private fun extractRepeatCount(normalized: String): Int? {
//         for (pattern in REPEAT_COUNT_PATTERNS) {
//             val match = pattern.find(normalized) ?: continue
//             val token = match.groupValues.getOrNull(1) ?: continue
//             val parsed = token.toIntOrNull() ?: WORD_NUMBERS[token]
//             if (parsed != null && parsed in 1..999) {
//                 return parsed
//             }
//         }
//         return null
//     }
//
//     private fun extractFolderName(normalized: String): String {
//         return normalized
//             .replace(STOP_AFTER_REGEX, " ")
//             .replace(ONE_BY_ONE_REGEX, " ")
//             .replace(LOOP_ALL_REGEX, " ")
//             .replace(Regex("""\b(?:open|play|resume|continue|start|put|set|in|into|the|my|this|that|song|songs|track|tracks|music|audio|book|audiobook|on|to|with|repeat|loop|for|go|next|then|and|please)\b"""), " ")
//             .replace(Regex("""\b\d{1,3}\s*(?:time|times|x|rounds?)?\b"""), " ")
//             .replace(Regex("""\b(?:once|twice|thrice|times?|rounds?)\b"""), " ")
//             .replace(Regex("""\bfolder\b"""), " ")
//             .replace(SPACES_REGEX, " ")
//             .trim()
//     }
//
//     private fun stripCommandNoise(normalized: String): String {
//         return normalized
//             .replace(STOP_AFTER_REGEX, " ")
//             .replace(ONE_BY_ONE_REGEX, " ")
//             .replace(LOOP_ALL_REGEX, " ")
//             .replace(Regex("""\b(?:repeat|loop)\s+(?:it\s+|this\s+|song\s+|track\s+)?\d{1,3}\s*(?:time|times|x)?\b"""), " ")
//             .replace(Regex("""\b\d{1,3}\s*(?:time|times|x|rounds?)\b"""), " ")
//             .replace(Regex("""\b(?:once|twice|thrice)\b"""), " ")
//             .replace(Regex("""\b(?:play|resume|continue|start|listen|to|open|put|set|repeat|loop|song|track|music|audio|book|audiobook|jump|skip|seek|go|and|then|stop|after|finish|it|this|that|the|my|on|in|at|for|of|from|please)\b"""), " ")
//             .replace(SPACES_REGEX, " ")
//             .trim()
//     }
//
//     private fun replaceNumberWords(input: String): String {
//         val words = input.split(' ')
//         val out = mutableListOf<String>()
//         var i = 0
//         while (i < words.size) {
//             val w = words[i]
//             // Avoid rewriting English preposition "for" into "4" unless followed by "time/times"
//             if (w == "for") {
//                 val next = words.getOrNull(i + 1)
//                 if (next == "time" || next == "times") {
//                     out.add("4")
//                 } else {
//                     out.add(w)
//                 }
//                 i++
//                 continue
//             }
//             val num = WORD_NUMBERS[w]
//             if (num != null && w !in setOf("once", "twice", "thrice")) {
//                 val next = words.getOrNull(i + 1)
//                 val nextNum = if (next != null && next !in setOf("for", "once", "twice", "thrice")) {
//                     WORD_NUMBERS[next]
//                 } else null
//                 if (num in listOf(20, 30, 40, 50, 60, 70, 80, 90) && nextNum != null && nextNum in 1..9) {
//                     out.add((num + nextNum).toString())
//                     i += 2
//                     continue
//                 }
//                 out.add(num.toString())
//             } else {
//                 out.add(w)
//             }
//             i++
//         }
//         return out.joinToString(" ")
//     }
//
//     private fun normalizeMatchText(text: String): String {
//         val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
//         return DIACRITICS_REGEX.replace(decomposed, "")
//             .lowercase()
//             .replace(NON_ALNUM_REGEX, " ")
//             .replace(SPACES_REGEX, " ")
//             .trim()
//     }
// }
