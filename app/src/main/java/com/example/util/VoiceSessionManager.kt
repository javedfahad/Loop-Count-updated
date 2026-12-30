// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.util
//
// /**
//  * Tracks a pending follow-up question in multi-step voice commands.
//  * Example: user says "change colour" -> [VoicePendingStep.ChooseColor] -> user says "blue" -> applies Ocean Blue.
//  */
// sealed class VoicePendingStep {
//     data object ChooseColor : VoicePendingStep()
//     data object ChooseEffect : VoicePendingStep()
//     data object ChooseThemeMode : VoicePendingStep()
//     data class ChooseFolderName(val trackQuery: String? = null) : VoicePendingStep()
//     data class ChooseSortField(val folderQuery: String? = null) : VoicePendingStep()
// }
//
// data class VoiceSessionResult(
//     val command: VoiceCommand? = null,
//     val nextStep: VoicePendingStep? = null,
//     val prompt: String? = null,
//     val navigateAfterCommand: VoiceNavDestination? = null
// )
//
// /**
//  * Pure-Kotlin elastic multi-step state machine for offline voice commands.
//  * Handles incomplete utterances (e.g. "change colour", "change effect", "select baqura and create a folder",
//  * "in gym folder arrange it") and resolves short follow-up replies cleanly.
//  */
// object VoiceSessionManager {
//
//     private val SPACES = Regex("""\s+""")
//
//     private val COLOR_PROMPT_REGEX = Regex(
//         """\b(?:change|switch|set|pick|choose|update)\s+(?:the\s+|my\s+)?(?:app\s+)?(?:colours?|colors?|colurs?|clours?|accents?|tint)\b"""
//     )
//     private val EFFECT_PROMPT_REGEX = Regex(
//         """\b(?:change|switch|set|pick|choose|update)\s+(?:the\s+|my\s+)?(?:touch\s+)?(?:effects?|efects?|animation|motion)\b"""
//     )
//     private val THEME_PROMPT_REGEX = Regex(
//         """\b(?:change|switch|set|pick|choose|update)\s+(?:the\s+|my\s+)?(?:app\s+)?(?:themes?|theems?|theams?|mode|appearance)\b"""
//     )
//     private val SELECT_AND_CREATE_NO_NAME_REGEX = Regex(
//         """\b(?:select|put|add|include|pick|choose)\s+(.+?)\s+(?:and|then)\s+(?:make|create|build)\s+(?:a\s+)?(?:new\s+)?folder\s*$"""
//     )
//     private val CREATE_FOLDER_NO_NAME_REGEX = Regex(
//         """^(?:please\s+)?(?:make|create|build)\s+(?:a\s+)?(?:new\s+)?folder\s*$"""
//     )
//     private val ARRANGE_PROMPT_REGEX = Regex(
//         """\b(?:sort|arrange|arrenge|order|organize)\b"""
//     )
//
//     fun resolveInput(rawTranscript: String, pending: VoicePendingStep?): VoiceSessionResult {
//         val cleaned = rawTranscript.trim()
//             .lowercase()
//             .replace(Regex("""[^\p{L}\p{N}\s'-]"""), " ")
//             .replace(SPACES, " ")
//             .trim()
//
//         if (cleaned.isEmpty()) {
//             return VoiceSessionResult(
//                 nextStep = pending,
//                 prompt = pendingPrompt(pending) ?: "I didn't hear a command. Please try again."
//             )
//         }
//
//         // 1. If we are waiting for step 2, resolve short replies first
//         if (pending != null) {
//             resolvePendingStep(cleaned, pending)?.let { return it }
//         }
//
//         // 2. Try parsing as a full standalone command first
//         val parsed = VoiceCommandParser.parse(rawTranscript)
//         val isFolderFallbackForIncomplete = parsed is VoiceCommand.FolderCommand &&
//             (ARRANGE_PROMPT_REGEX.containsMatchIn(cleaned) ||
//                 SELECT_AND_CREATE_NO_NAME_REGEX.containsMatchIn(cleaned) ||
//                 CREATE_FOLDER_NO_NAME_REGEX.containsMatchIn(cleaned))
//         val isPlayTrackFallbackForIncomplete = parsed is VoiceCommand.PlayTrack &&
//             (COLOR_PROMPT_REGEX.containsMatchIn(cleaned) ||
//                 EFFECT_PROMPT_REGEX.containsMatchIn(cleaned) ||
//                 THEME_PROMPT_REGEX.containsMatchIn(cleaned))
//         if (parsed !is VoiceCommand.Search && !isFolderFallbackForIncomplete && !isPlayTrackFallbackForIncomplete) {
//             return VoiceSessionResult(command = parsed)
//         }
//
//         // 3. Elastic multi-step triggers when the utterance was incomplete
//         detectFollowUpTrigger(cleaned)?.let { return it }
//
//         // 4. Default fallback
//         return VoiceSessionResult(command = parsed)
//     }
//
//     private fun resolvePendingStep(cleaned: String, pending: VoicePendingStep): VoiceSessionResult? {
//         return when (pending) {
//             is VoicePendingStep.ChooseColor -> {
//                 val color = matchShortColor(cleaned)
//                 if (color != null) {
//                     VoiceSessionResult(
//                         command = VoiceCommand.SetThemeColor(color),
//                         navigateAfterCommand = VoiceNavDestination.APPEARANCE
//                     )
//                 } else {
//                     // Allow switching to a full command if the user changed their mind
//                     val full = VoiceCommandParser.parse(cleaned)
//                     if (full !is VoiceCommand.Search) {
//                         VoiceSessionResult(command = full)
//                     } else {
//                         VoiceSessionResult(
//                             nextStep = VoicePendingStep.ChooseColor,
//                             prompt = "Say a color like Blue, Purple, Green, Rose, Neon Pink, or None."
//                         )
//                     }
//                 }
//             }
//
//             is VoicePendingStep.ChooseEffect -> {
//                 val effect = matchShortEffect(cleaned)
//                 if (effect != null) {
//                     VoiceSessionResult(
//                         command = VoiceCommand.SetEffect(effect),
//                         navigateAfterCommand = VoiceNavDestination.APPEARANCE
//                     )
//                 } else {
//                     val full = VoiceCommandParser.parse(cleaned)
//                     if (full !is VoiceCommand.Search) {
//                         VoiceSessionResult(command = full)
//                     } else {
//                         VoiceSessionResult(
//                             nextStep = VoicePendingStep.ChooseEffect,
//                             prompt = "Say an effect like Ice, Frost, Crack, Jiggle, Pulse, Glow, Snap, or Static."
//                         )
//                     }
//                 }
//             }
//
//             is VoicePendingStep.ChooseThemeMode -> {
//                 val mode = when {
//                     Regex("""\b(?:dark|night|black)\b""").containsMatchIn(cleaned) -> VoiceThemeModeTarget.DARK
//                     Regex("""\b(?:light|bright|white|day)\b""").containsMatchIn(cleaned) -> VoiceThemeModeTarget.LIGHT
//                     Regex("""\b(?:system|auto|automatic|default)\b""").containsMatchIn(cleaned) -> VoiceThemeModeTarget.SYSTEM
//                     else -> null
//                 }
//                 if (mode != null) {
//                     VoiceSessionResult(
//                         command = VoiceCommand.SetThemeMode(mode),
//                         navigateAfterCommand = VoiceNavDestination.APPEARANCE
//                     )
//                 } else {
//                     val full = VoiceCommandParser.parse(cleaned)
//                     if (full !is VoiceCommand.Search) {
//                         VoiceSessionResult(command = full)
//                     } else {
//                         VoiceSessionResult(
//                             nextStep = VoicePendingStep.ChooseThemeMode,
//                             prompt = "Say Dark, Light, or System theme."
//                         )
//                     }
//                 }
//             }
//
//             is VoicePendingStep.ChooseFolderName -> {
//                 val folderName = cleaned
//                     .replace(Regex("""^(?:call\s+it|name\s+it|named?|called|folder\s+name|folder|the)\s+"""), "")
//                     .replace(Regex("""\b(?:please|folder)\b"""), " ")
//                     .replace(SPACES, " ")
//                     .trim()
//                 if (folderName.isNotEmpty() && folderName !in setOf("cancel", "stop", "never mind", "no")) {
//                     VoiceSessionResult(
//                         command = VoiceCommand.CreateFolder(
//                             folderName = folderName,
//                             trackQuery = pending.trackQuery
//                         )
//                     )
//                 } else {
//                     null
//                 }
//             }
//
//             is VoicePendingStep.ChooseSortField -> {
//                 val isDesc = Regex("""\b(?:descending|decending|desc|longest|long\s+to\s+short|z\s+to\s+a|newest|latest|reverse)\b""")
//                     .containsMatchIn(cleaned)
//                 val isAsc = Regex("""\b(?:ascending|assending|asc|shortest|short\s+to\s+long|a\s+to\s+z|oldest)\b""")
//                     .containsMatchIn(cleaned)
//                 val field = when {
//                     Regex("""\b(?:length|lenth|duration|time|long|longest|short|shortest)\b""").containsMatchIn(cleaned) ->
//                         VoiceSortField.DURATION
//                     Regex("""\b(?:artist|artists|singer|singers)\b""").containsMatchIn(cleaned) ->
//                         VoiceSortField.ARTIST
//                     Regex("""\b(?:date|recent|recently|added|newest|oldest|latest)\b""").containsMatchIn(cleaned) ->
//                         VoiceSortField.DATE_ADDED
//                     Regex("""\b(?:name|names|title|titles|alphabet|alphabetical|alphabetically|abc|a\s+to\s+z|z\s+to\s+a)\b""").containsMatchIn(cleaned) ->
//                         VoiceSortField.TITLE
//                     else -> null
//                 }
//                 if (field != null) {
//                     val ascending = when {
//                         isDesc -> false
//                         isAsc -> true
//                         field == VoiceSortField.DATE_ADDED -> false
//                         else -> true
//                     }
//                     VoiceSessionResult(
//                         command = VoiceCommand.SortCommand(
//                             field = field,
//                             ascending = ascending,
//                             folderQuery = pending.folderQuery
//                         )
//                     )
//                 } else {
//                     VoiceSessionResult(
//                         nextStep = pending,
//                         prompt = "How should I arrange it? Say Name, Artist, Length, or Date."
//                     )
//                 }
//             }
//         }
//     }
//
//     private fun detectFollowUpTrigger(cleaned: String): VoiceSessionResult? {
//         if (COLOR_PROMPT_REGEX.containsMatchIn(cleaned)) {
//             return VoiceSessionResult(
//                 nextStep = VoicePendingStep.ChooseColor,
//                 prompt = "Which color? Say Blue, Purple, Green, Rose, Neon Pink, Coral, or None."
//             )
//         }
//         if (EFFECT_PROMPT_REGEX.containsMatchIn(cleaned)) {
//             return VoiceSessionResult(
//                 nextStep = VoicePendingStep.ChooseEffect,
//                 prompt = "Which effect? Say Ice, Frost, Crack, Jiggle, Pulse, Glow, Snap, or Static."
//             )
//         }
//         if (THEME_PROMPT_REGEX.containsMatchIn(cleaned)) {
//             return VoiceSessionResult(
//                 nextStep = VoicePendingStep.ChooseThemeMode,
//                 prompt = "Which theme? Say Dark, Light, or System."
//             )
//         }
//
//         SELECT_AND_CREATE_NO_NAME_REGEX.find(cleaned)?.let { match ->
//             val trackQuery = match.groupValues[1]
//                 .replace(Regex("""\b(?:the|my|that|this|song|track|music|audio|please)\b"""), " ")
//                 .replace(SPACES, " ")
//                 .trim()
//                 .takeIf { it.isNotBlank() }
//             val label = trackQuery?.let { " with \"$it\"" } ?: ""
//             return VoiceSessionResult(
//                 nextStep = VoicePendingStep.ChooseFolderName(trackQuery = trackQuery),
//                 prompt = "What should I name the new folder$label?"
//             )
//         }
//
//         if (CREATE_FOLDER_NO_NAME_REGEX.containsMatchIn(cleaned)) {
//             return VoiceSessionResult(
//                 nextStep = VoicePendingStep.ChooseFolderName(trackQuery = null),
//                 prompt = "What should I name the new folder?"
//             )
//         }
//
//         if (ARRANGE_PROMPT_REGEX.containsMatchIn(cleaned)) {
//             val folderQuery = extractFolderHint(cleaned)
//             val label = folderQuery?.let { " \"$it\"" } ?: ""
//             return VoiceSessionResult(
//                 nextStep = VoicePendingStep.ChooseSortField(folderQuery = folderQuery),
//                 prompt = "How should I arrange$label? Say Name, Artist, Length, or Date."
//             )
//         }
//
//         return null
//     }
//
//     private fun extractFolderHint(cleaned: String): String? {
//         if (!cleaned.contains("folder")) return null
//         val noise = Regex("""\b(?:in|from|the|my|this|that|arrange|arrenge|sort|order|organize|it|please|folder)\b""")
//         val after = Regex("""\bfolder\s+([a-z0-9\s]+?)(?=\s+(?:arrange|arrenge|sort|order|organize|it|please)\b|$)""")
//             .find(cleaned)?.groupValues?.getOrNull(1)
//             ?.replace(noise, " ")
//             ?.replace(SPACES, " ")
//             ?.trim()
//             ?.takeIf { it.isNotBlank() }
//         if (after != null) return after
//
//         return Regex("""\b(?:in|from|the|my)?\s*([a-z0-9\s]+?)\s+folder\b""")
//             .find(cleaned)?.groupValues?.getOrNull(1)
//             ?.replace(noise, " ")
//             ?.replace(SPACES, " ")
//             ?.trim()
//             ?.takeIf { it.isNotBlank() }
//     }
//
//     private fun matchShortColor(text: String): VoiceColorTarget? =
//         (VoiceCommandParser.parse("change colour to $text") as? VoiceCommand.SetThemeColor)?.color
//
//     private fun matchShortEffect(text: String): VoiceEffectTarget? =
//         (VoiceCommandParser.parse("change effect to $text") as? VoiceCommand.SetEffect)?.mode
//
//     private fun pendingPrompt(pending: VoicePendingStep?): String? = when (pending) {
//         is VoicePendingStep.ChooseColor -> "Which color? Say Blue, Purple, Green, Rose, or None."
//         is VoicePendingStep.ChooseEffect -> "Which effect? Say Ice, Frost, Crack, Jiggle, Pulse, Glow, Snap, or Static."
//         is VoicePendingStep.ChooseThemeMode -> "Which theme? Say Dark, Light, or System."
//         is VoicePendingStep.ChooseFolderName -> "What should I name the new folder?"
//         is VoicePendingStep.ChooseSortField -> "How should I arrange it? Say Name, Artist, Length, or Date."
//         null -> null
//     }
// }
