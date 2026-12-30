// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.util
//
// enum class VoiceEffectTarget {
//     JIGGLE,
//     PULSE,
//     GLOW,
//     SNAP,
//     ICE,
//     FROST,
//     CRACK,
//     STATIC
// }
//
// enum class VoiceDualListenAction {
//     OPEN,
//     HOST,
//     JOIN
// }
//
// enum class VoiceSortField {
//     TITLE,
//     ARTIST,
//     DURATION,
//     DATE_ADDED
// }
//
// enum class VoiceColorTarget {
//     PURPLE,
//     BLUE,
//     GREEN,
//     ROSE,
//     OCEAN,
//     INDIGO,
//     MAGENTA,
//     CORAL,
//     AMBER,
//     TEAL,
//     CRIMSON,
//     SLATE,
//     NEON_LIME,
//     NEON_PINK,
//     ELECTRIC_BLUE,
//     CYBER_PURPLE,
//     NEON_YELLOW,
//     AQUA_MINT,
//     SOLAR_FLARE,
//     LAVENDER,
//     NONE
// }
//
// enum class VoiceThemeModeTarget {
//     SYSTEM,
//     LIGHT,
//     DARK
// }
//
// /**
//  * Pure-Kotlin sub-parsers for app-control voice commands:
//  * - Touch effects ("change effect from jiggle to static")
//  * - Theme colors, light/dark/system mode, and twin colors ("change colour to ocean blue")
//  * - Dual Listen ("open dual listen as host" / "join")
//  * - Sorting ("sort folder gym by length ascending" / "alphabetically")
//  * - Creating folders, adding songs, copying song ranges 1..9 into a new folder
//  * - Playing a specific song number from a folder ("play song 8 from folder gym")
//  */
// internal object VoiceActionParsers {
//
//     private val SPACES = Regex("""\s+""")
//
//     private val ORDINALS = mapOf(
//         "first" to 1, "1st" to 1,
//         "second" to 2, "2nd" to 2,
//         "third" to 3, "3rd" to 3,
//         "fourth" to 4, "4th" to 4,
//         "fifth" to 5, "5th" to 5,
//         "sixth" to 6, "6th" to 6,
//         "seventh" to 7, "7th" to 7,
//         "eighth" to 8, "8th" to 8,
//         "ninth" to 9, "9th" to 9,
//         "tenth" to 10, "10th" to 10,
//         "eleventh" to 11, "11th" to 11,
//         "twelfth" to 12, "12th" to 12
//     )
//
//     private val EFFECT_KEYWORD_REGEX = Regex("""\b(?:effects?|efects?|animation|motion)\b""")
//     private val COLOR_KEYWORD_REGEX = Regex("""\b(?:colours?|colors?|colurs?|clours?|accents?|themes?|theems?|theams?|tint)\b""")
//     private val TWIN_COLOR_KEYWORD_REGEX = Regex("""\b(?:twin|dual|double|two)\s+(?:colours?|colors?|colurs?|clours?|accents?)\b""")
//     private val THEME_MODE_KEYWORD_REGEX = Regex("""\b(?:mode|themes?|theems?|theams?|appearance|background)\b""")
//     private val DUAL_LISTEN_REGEX = Regex(
//         """\b(?:dual|duel|dula|doul|do)\s+(?:listen|lisent|listening|listin|sync)\b|\blisten\s+together\b"""
//     )
//     private val SORT_KEYWORD_REGEX = Regex("""\b(?:sort|arrange|arrenge|order|organize)\b""")
//
//     private val RANGE_REGEX = Regex(
//         """\b(?:songs?|tracks?|numbers?|no\.?)?\s*(\d{1,3})\s*(?:to|through|thru|till|until|-)\s*(\d{1,3})\b"""
//     )
//
//     private val NEW_FOLDER_NAME_REGEX = Regex(
//         """\b(?:new\s+folder|folder\s+(?:called|named|name))\s+(?:called\s+|named\s+|name\s+)?(.+)$"""
//     )
//
//     private val CREATE_FOLDER_REGEX = Regex(
//         """\b(?:make|create|build)\s+(?:a\s+)?(?:new\s+)?folder\s+(?:called\s+|named\s+|name\s+)?(.+)$"""
//     )
//
//     private val PUT_THEN_CREATE_FOLDER_REGEX = Regex(
//         """\b(?:select|pick|choose|put|add|include)\s+(.+?)\s+(?:and|then|into|in)\s+(?:make|create|build)\s+(?:a\s+)?(?:new\s+)?folder\s+(?:called\s+|named\s+|name\s+)?(.+)$"""
//     )
//
//     private val ADD_TO_FOLDER_REGEX = Regex(
//         """\b(?:put|add|copy|move)\s+(.+?)\s+(?:in|into|to)\s+(?:the\s+|my\s+)?(?:folder\s+)?(.+)$"""
//     )
//
//     fun parseAppAction(normalized: String): VoiceCommand? {
//         parseEffectCommand(normalized)?.let { return it }
//         parseTwinColorCommand(normalized)?.let { return it }
//         parseThemeModeCommand(normalized)?.let { return it }
//         parseAccentColorCommand(normalized)?.let { return it }
//         parseDualListenCommand(normalized)?.let { return it }
//         parseNavigationCommand(normalized)?.let { return it }
//         parseSortCommand(normalized)?.let { return it }
//         parseCreateFolderFromRange(normalized)?.let { return it }
//         parseCreateFolder(normalized)?.let { return it }
//         parsePlayFolderTrackNumber(normalized)?.let { return it }
//         parseAddTrackToFolder(normalized)?.let { return it }
//         return null
//     }
//
//     private fun parseNavigationCommand(normalized: String): VoiceCommand.Navigate? {
//         return when (normalized) {
//             "open appearance", "appearance", "go to appearance", "show appearance",
//             "open colours", "open colors", "open themes", "open effects" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.APPEARANCE)
//             "open settings", "settings", "go to settings", "show settings" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.SETTINGS)
//             "open about", "about", "go to about", "show about" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.ABOUT)
//             "open support", "support", "go to support" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.SUPPORT)
//             "open folders", "show folders", "go to folders", "my folders", "folders" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.FOLDERS)
//             "open home", "go home", "home", "show all songs", "all songs", "open songs", "songs" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.HOME)
//             "open now playing", "now playing", "open player", "show player", "full player" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.NOW_PLAYING)
//             "back", "close" ->
//                 VoiceCommand.Navigate(VoiceNavDestination.BACK)
//             else -> null
//         }
//     }
//
//     private fun parseEffectCommand(normalized: String): VoiceCommand.SetEffect? {
//         if (!EFFECT_KEYWORD_REGEX.containsMatchIn(normalized)) return null
//         // When user says "change effect from jiggle to static", always inspect the part AFTER "to"
//         val targetSlice = if (normalized.contains(" to ")) {
//             normalized.substringAfterLast(" to ")
//         } else {
//             normalized
//         }
//         val mode = matchEffectName(targetSlice) ?: matchEffectName(normalized) ?: return null
//         return VoiceCommand.SetEffect(mode)
//     }
//
//     private fun parseTwinColorCommand(normalized: String): VoiceCommand? {
//         val isSwap = Regex("""\b(?:swap|flip|reverse|switch)\s+(?:the\s+)?(?:twin\s+|dual\s+)?(?:colours?|colors?|colurs?)\b""")
//             .containsMatchIn(normalized)
//         if (isSwap) return VoiceCommand.SwapTwinColors
//
//         if (!TWIN_COLOR_KEYWORD_REGEX.containsMatchIn(normalized)) return null
//
//         val isDisable = Regex("""\b(?:off|disable|remove|turn\s+off|clear|stop|single|normal|none)\b""")
//             .containsMatchIn(normalized)
//         val matched = findAllAccentColors(normalized).filter { it != VoiceColorTarget.NONE }
//         if (matched.size >= 2) {
//             return VoiceCommand.SetTwinColor(first = matched[0], second = matched[1])
//         }
//         if (isDisable) {
//             return VoiceCommand.DisableTwinColor
//         }
//         return null
//     }
//
//     private fun parseThemeModeCommand(normalized: String): VoiceCommand.SetThemeMode? {
//         val hasModeKeyword = THEME_MODE_KEYWORD_REGEX.containsMatchIn(normalized)
//         val isExactMode = normalized in setOf(
//             "dark", "light", "system", "night mode", "day mode",
//             "dark mode", "light mode", "system mode", "auto mode",
//             "dark theme", "light theme", "system theme", "default theme", "auto theme"
//         )
//         if (!hasModeKeyword && !isExactMode) return null
//
//         // If user says "change theme to purple", let parseAccentColorCommand handle it
//         val targetSlice = if (normalized.contains(" to ")) {
//             normalized.substringAfterLast(" to ")
//         } else {
//             normalized
//         }
//
//         val mode = when {
//             Regex("""\b(?:dark|night|black)\b""").containsMatchIn(targetSlice) &&
//                 !Regex("""\b(?:blue|green|red|purple|pink|orange|yellow|teal|cyan|indigo|violet|rose)\b""").containsMatchIn(targetSlice) ->
//                 VoiceThemeModeTarget.DARK
//             Regex("""\b(?:light|bright|white|day)\b""").containsMatchIn(targetSlice) &&
//                 !Regex("""\b(?:blue|green|red|purple|pink|orange|yellow|teal|cyan|indigo|violet|rose)\b""").containsMatchIn(targetSlice) ->
//                 VoiceThemeModeTarget.LIGHT
//             Regex("""\b(?:system|auto|automatic|phone\s+default|device\s+default)\b""").containsMatchIn(targetSlice) ->
//                 VoiceThemeModeTarget.SYSTEM
//             Regex("""\bdefault\s+theme\b|\btheme\s+(?:to\s+)?default\b""").containsMatchIn(normalized) ->
//                 VoiceThemeModeTarget.SYSTEM
//             else -> null
//         } ?: return null
//
//         return VoiceCommand.SetThemeMode(mode)
//     }
//
//     private fun parseAccentColorCommand(normalized: String): VoiceCommand.SetThemeColor? {
//         if (!COLOR_KEYWORD_REGEX.containsMatchIn(normalized)) return null
//         // When user says "change color from purple to red", inspect the part AFTER "to"
//         val targetSlice = if (normalized.contains(" to ")) {
//             normalized.substringAfterLast(" to ")
//         } else {
//             normalized
//         }
//         val color = matchAccentColor(targetSlice) ?: matchAccentColor(normalized) ?: return null
//         return VoiceCommand.SetThemeColor(color)
//     }
//
//     private val ACCENT_MATCHERS: List<Pair<Regex, VoiceColorTarget>> = listOf(
//         Regex("""\belectric\s+blue\b""") to VoiceColorTarget.ELECTRIC_BLUE,
//         Regex("""\bocean\s+blue\b|\bocean\b""") to VoiceColorTarget.OCEAN,
//         Regex("""\bneon\s+cyan\b|\bcyan\b|\bsky\s+blue\b|\blight\s+blue\b|\bice\s+blue\b""") to VoiceColorTarget.BLUE,
//         Regex("""\bneon\s+lime\b|\blime\b""") to VoiceColorTarget.NEON_LIME,
//         Regex("""\bneon\s+pink\b|\bhot\s+pink\b|\bpink\b""") to VoiceColorTarget.NEON_PINK,
//         Regex("""\bneon\s+yellow\b|\byellow\b""") to VoiceColorTarget.NEON_YELLOW,
//         Regex("""\bcyber\s+(?:violet|purple)\b|\bviolet\b""") to VoiceColorTarget.CYBER_PURPLE,
//         Regex("""\bsolar\s+flare\b|\bsolar\b""") to VoiceColorTarget.SOLAR_FLARE,
//         Regex("""\baqua\s+mint\b|\baqua\b""") to VoiceColorTarget.AQUA_MINT,
//         Regex("""\bmint\s+teal\b|\bteal\b|\bmint\b""") to VoiceColorTarget.TEAL,
//         Regex("""\bsoft\s+lavender\b|\blavender\b|\blight\s+purple\b""") to VoiceColorTarget.LAVENDER,
//         Regex("""\bstudio\s+purple\b|\bpurple\b|\bpurpel\b|\bprple\b""") to VoiceColorTarget.PURPLE,
//         Regex("""\bsunset\s+rose\b|\brose\b""") to VoiceColorTarget.ROSE,
//         Regex("""\bcoral\s+orange\b|\bcoral\b|\borange\b|\borang\b""") to VoiceColorTarget.CORAL,
//         Regex("""\bgolden\s+amber\b|\bamber\b|\bgold\b|\bgolden\b""") to VoiceColorTarget.AMBER,
//         Regex("""\bberry\s+magenta\b|\bmagenta\b|\bberry\b""") to VoiceColorTarget.MAGENTA,
//         Regex("""\bcosmic\s+indigo\b|\bindigo\b""") to VoiceColorTarget.INDIGO,
//         Regex("""\bruby\s+red\b|\bruby\b|\bcrimson\b|\bred\b""") to VoiceColorTarget.CRIMSON,
//         Regex("""\bgraphite\s+slate\b|\bslate\b|\bgraphite\b|\bgrey\b|\bgray\b|\bsilver\b""") to VoiceColorTarget.SLATE,
//         Regex("""\bemerald\b|\bgreen\b|\bgren\b""") to VoiceColorTarget.GREEN,
//         Regex("""\bblue\b|\bblu\b""") to VoiceColorTarget.OCEAN,
//         Regex("""\b(?:no\s+(?:colour|color)|none|off|reset|clear|plain|default|normal)\b""") to VoiceColorTarget.NONE
//     )
//
//     private fun matchAccentColor(text: String): VoiceColorTarget? {
//         for ((regex, target) in ACCENT_MATCHERS) {
//             if (regex.containsMatchIn(text)) return target
//         }
//         return null
//     }
//
//     private fun findAllAccentColors(text: String): List<VoiceColorTarget> {
//         data class Hit(val start: Int, val end: Int, val target: VoiceColorTarget)
//         val hits = mutableListOf<Hit>()
//         for ((regex, target) in ACCENT_MATCHERS) {
//             if (target == VoiceColorTarget.NONE) continue
//             for (m in regex.findAll(text)) {
//                 val overlaps = hits.any { m.range.first <= it.end && m.range.last >= it.start }
//                 if (!overlaps) {
//                     hits.add(Hit(m.range.first, m.range.last, target))
//                 }
//             }
//         }
//         return hits.sortedBy { it.start }.map { it.target }.distinct()
//     }
//
//     private fun matchEffectName(text: String): VoiceEffectTarget? {
//         return when {
//             Regex("""\b(?:static|staic|statik|off|none|disable|normal|plain|still)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.STATIC
//             Regex("""\b(?:jiggle|jigle|jingle|giggle|bounce|bouncy|rubber|wobble)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.JIGGLE
//             Regex("""\b(?:pulse|puls|pulses|breathing|zoom)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.PULSE
//             Regex("""\b(?:glow|glo|shine|shimmer|light)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.GLOW
//             Regex("""\b(?:snap\s*pop|snap|snappy|pop)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.SNAP
//             Regex("""\b(?:ice|icy|frozen|glacier)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.ICE
//             Regex("""\b(?:frost|forst|frosted|frosty|snow|snowflake|crystal)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.FROST
//             Regex("""\b(?:crack|crak|cracked|cracks|shatter|shattered|broken|break|hard\s*press)\b""").containsMatchIn(text) ->
//                 VoiceEffectTarget.CRACK
//             else -> null
//         }
//     }
//
//     private fun parseDualListenCommand(normalized: String): VoiceCommand.DualListen? {
//         if (!DUAL_LISTEN_REGEX.containsMatchIn(normalized)) return null
//         val action = when {
//             Regex("""\b(?:host|hosting|server|create|sender|share)\b""").containsMatchIn(normalized) ->
//                 VoiceDualListenAction.HOST
//             Regex("""\b(?:join|joining|scan|connect|listener|receiver|find|client)\b""").containsMatchIn(normalized) ->
//                 VoiceDualListenAction.JOIN
//             else -> VoiceDualListenAction.OPEN
//         }
//         return VoiceCommand.DualListen(action)
//     }
//
//     private fun parseSortCommand(normalized: String): VoiceCommand.SortCommand? {
//         if (!SORT_KEYWORD_REGEX.containsMatchIn(normalized)) return null
//
//         val isDesc = Regex(
//             """\b(?:descending|decending|desc|longest|long\s+to\s+short|big\s+to\s+small|high\s+to\s+low|z\s+to\s+a|reverse|newest|latest)\b"""
//         ).containsMatchIn(normalized)
//         val isAsc = Regex(
//             """\b(?:ascending|assending|asc|shortest|short\s+to\s+long|small\s+to\s+big|low\s+to\s+high|a\s+to\s+z|oldest)\b"""
//         ).containsMatchIn(normalized)
//
//         val field = when {
//             Regex("""\b(?:length|lenth|duration|time|long|longest|short|shortest)\b""").containsMatchIn(normalized) ->
//                 VoiceSortField.DURATION
//             Regex("""\b(?:artist|artists|singer|singers)\b""").containsMatchIn(normalized) ->
//                 VoiceSortField.ARTIST
//             Regex("""\b(?:date|recent|recently|added|newest|oldest|latest)\b""").containsMatchIn(normalized) ->
//                 VoiceSortField.DATE_ADDED
//             Regex("""\b(?:alphabet|alphabetical|alphabetically|alpha\s*batic|apla\s*batic|abc|a\s+to\s+z|z\s+to\s+a|name|names|title|titles)\b""").containsMatchIn(normalized) ->
//                 VoiceSortField.TITLE
//             else -> return null
//         }
//
//         val ascending = when {
//             isDesc -> false
//             isAsc -> true
//             field == VoiceSortField.DATE_ADDED -> false
//             else -> true
//         }
//
//         val folderQuery = if (normalized.contains("folder")) {
//             extractFolderReference(normalized)
//         } else {
//             null
//         }
//
//         return VoiceCommand.SortCommand(
//             field = field,
//             ascending = ascending,
//             folderQuery = folderQuery?.takeIf { it.isNotBlank() }
//         )
//     }
//
//     private fun parseCreateFolderFromRange(normalized: String): VoiceCommand.CreateFolderFromRange? {
//         if (!normalized.contains("new folder") && !normalized.contains("folder name") && !normalized.contains("folder called") && !normalized.contains("folder named")) {
//             return null
//         }
//         val rangeMatch = RANGE_REGEX.find(normalized) ?: return null
//         val n1 = rangeMatch.groupValues[1].toIntOrNull() ?: return null
//         val n2 = rangeMatch.groupValues[2].toIntOrNull() ?: return null
//         if (n1 <= 0 || n2 <= 0) return null
//
//         val newFolderMatch = NEW_FOLDER_NAME_REGEX.find(normalized) ?: return null
//         val rawNewName = newFolderMatch.groupValues[1]
//             .replace(Regex("""\b(?:and\s+)?(?:put|set|give|call|make|with)\s+(?:folder\s+)?name\b"""), " ")
//             .replace(Regex("""\b(?:folder|name|called|named|it|please)\b"""), " ")
//             .replace(SPACES, " ")
//             .trim()
//         if (rawNewName.isBlank()) return null
//
//         // Extract optional source folder mentioned before "in new folder ..."
//         val beforeNewFolder = normalized.substring(0, newFolderMatch.range.first)
//         val sourceFolder = if (beforeNewFolder.contains("folder") || beforeNewFolder.contains("from ")) {
//             val fromMatch = Regex("""\bfrom\s+(?:the\s+|my\s+)?(?:folder\s+)?(.+?)(?=\s+(?:in|into|to|put|copy|move|songs?|tracks?)\b|$)""")
//                 .find(beforeNewFolder)
//             val candidate = fromMatch?.groupValues?.getOrNull(1)
//                 ?: Regex("""\bfolder\s+(.+?)(?=\s+(?:in|into|to|put|copy|move|songs?|tracks?)\b|$)""")
//                     .find(beforeNewFolder)?.groupValues?.getOrNull(1)
//             candidate?.let { cleanFolderLabel(it) }?.takeIf { it.isNotBlank() }
//         } else {
//             null
//         }
//
//         val startIdx = minOf(n1, n2)
//         val endIdx = maxOf(n1, n2)
//         return VoiceCommand.CreateFolderFromRange(
//             sourceFolderQuery = sourceFolder,
//             startIndex = startIdx,
//             endIndex = endIdx,
//             newFolderName = rawNewName
//         )
//     }
//
//     private fun parseCreateFolder(normalized: String): VoiceCommand.CreateFolder? {
//         // Support song-first phrasing: "put that xyz song and create folder study"
//         PUT_THEN_CREATE_FOLDER_REGEX.find(normalized)?.let { putFirst ->
//             val rawTrack = putFirst.groupValues[1]
//                 .replace(Regex("""\b(?:the|my|that|this|song|track|music|audio|in\s+it|into\s+it|please)\b"""), " ")
//                 .replace(SPACES, " ")
//                 .trim()
//             val rawFolder = cleanFolderLabel(putFirst.groupValues[2])
//                 .replace(Regex("""\b(?:name|called|named)\b"""), " ")
//                 .replace(SPACES, " ")
//                 .trim()
//             if (rawFolder.isNotBlank() && !RANGE_REGEX.containsMatchIn(rawTrack)) {
//                 return VoiceCommand.CreateFolder(
//                     folderName = rawFolder,
//                     trackQuery = rawTrack.takeIf { it.isNotBlank() }
//                 )
//             }
//         }
//
//         val match = CREATE_FOLDER_REGEX.find(normalized) ?: return null
//         val tail = match.groupValues[1].trim()
//         if (tail.isBlank()) return null
//
//         // Check if user also asked to put a specific song into the new folder:
//         // e.g. "make new folder study and put baqra in it"
//         val putSplit = Regex("""\s+(?:and\s+)?(?:put|add|include)\s+(.+?)(?:\s+(?:in|into|to)\s+(?:it|that|the\s+folder|folder|this))?$""")
//             .find(tail)
//         val rawFolderName = if (putSplit != null) {
//             tail.substring(0, putSplit.range.first)
//         } else {
//             tail
//         }
//         val trackQuery = putSplit?.groupValues?.getOrNull(1)
//             ?.replace(Regex("""\b(?:that\s+song|that|this|the|my|song|track|music|audio|please)\b"""), " ")
//             ?.replace(SPACES, " ")
//             ?.trim()
//             ?.takeIf { it.isNotBlank() }
//
//         val cleanedFolderName = cleanFolderLabel(rawFolderName)
//             .replace(Regex("""\b(?:name|called|named)\b"""), " ")
//             .replace(SPACES, " ")
//             .trim()
//         if (cleanedFolderName.isBlank()) return null
//
//         return VoiceCommand.CreateFolder(
//             folderName = cleanedFolderName,
//             trackQuery = trackQuery
//         )
//     }
//
//     private fun parseAddTrackToFolder(normalized: String): VoiceCommand.AddTrackToFolder? {
//         if (!normalized.contains("folder")) return null
//         if (normalized.contains("new folder")) return null
//         val match = ADD_TO_FOLDER_REGEX.find(normalized) ?: return null
//         val rawTrack = match.groupValues[1]
//             .replace(Regex("""\b(?:the|my|that|this|song|track|music|audio|please)\b"""), " ")
//             .replace(SPACES, " ")
//             .trim()
//         val rawFolder = cleanFolderLabel(match.groupValues[2])
//         if (rawTrack.isBlank() || rawFolder.isBlank()) return null
//         // Avoid mis-parsing pure range expressions handled earlier
//         if (RANGE_REGEX.containsMatchIn(rawTrack)) return null
//         return VoiceCommand.AddTrackToFolder(trackQuery = rawTrack, folderQuery = rawFolder)
//     }
//
//     private fun parsePlayFolderTrackNumber(normalized: String): VoiceCommand.PlayFolderTrackNumber? {
//         val hasPlayVerb = Regex("""\b(?:play|start|open)\b""").containsMatchIn(normalized)
//         if (!hasPlayVerb) {
//             return null
//         }
//         if (normalized.contains("minute") || normalized.contains("second") || normalized.contains("hour") || normalized.contains("times") || normalized.contains("repeat") || normalized.contains("loop")) {
//             return null
//         }
//
//         // Convert simple ordinals to digits for number detection
//         var text = normalized
//         for ((ord, num) in ORDINALS) {
//             text = text.replace(Regex("""\b$ord\b"""), num.toString())
//         }
//
//         val numMatch = Regex("""\b(?:song|track|number|no\.?)\s+(\d{1,4})\b""").find(text)
//             ?: Regex("""\b(\d{1,4})\s*(?:number|song|track)\b""").find(text)
//             ?: Regex("""\bfrom\s+(\d{1,4})\b""").find(text)
//             ?: return null
//
//         val trackNum = numMatch.groupValues[1].toIntOrNull() ?: return null
//         if (trackNum <= 0) return null
//
//         val folderQuery = if (text.contains("folder")) {
//             val withoutNumber = text.removeRange(numMatch.range)
//             extractFolderReference(withoutNumber).takeIf { it.isNotBlank() }
//         } else {
//             null
//         }
//         // Only treat as folder-track-number when a folder is mentioned or "number"/"no." is explicitly used
//         val explicitTrackNum = normalized.contains("number") || normalized.contains("no.") || folderQuery != null
//         if (!explicitTrackNum) return null
//
//         return VoiceCommand.PlayFolderTrackNumber(
//             folderQuery = folderQuery,
//             trackNumber = trackNum
//         )
//     }
//
//     private fun extractFolderReference(text: String): String {
//         val afterFolder = Regex("""\bfolder\s+(.+?)(?=\s+(?:by|in|with|arrange|arrenge|sort|order|length|lenth|duration|alphabet(?:ical(?:ly)?)?|alpha\s*batic|apla\s*batic|name|title|artist|date|ascending|assending|descending|decending|number|song|track|from|please)\b|$)""")
//             .find(text)?.groupValues?.getOrNull(1)
//             ?.let { cleanFolderLabel(it) }
//         if (!afterFolder.isNullOrBlank()) return afterFolder
//
//         val beforeFolder = Regex("""\b(?:in|from|into|of|open|play)\s+(?:the\s+|my\s+)?([a-z0-9\s]+?)\s+folder\b""")
//             .find(text)?.groupValues?.getOrNull(1)
//             ?.let { cleanFolderLabel(it) }
//         if (!beforeFolder.isNullOrBlank()) return beforeFolder
//
//         return ""
//     }
//
//     private fun cleanFolderLabel(raw: String): String {
//         return raw
//             .replace(Regex("""\b(?:folder|new|the|my|this|that|in|into|from|to|put|add|copy|move|play|open|song|songs|track|tracks|please)\b"""), " ")
//             .replace(SPACES, " ")
//             .trim()
//     }
// }
