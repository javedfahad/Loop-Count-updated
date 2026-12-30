// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.util
//
// import android.net.TestUri
// import com.example.model.AudioTrack
// import com.example.model.UserFolder
// import com.example.playback.FolderLoopMode
// import org.junit.Assert.assertEquals
// import org.junit.Assert.assertNull
// import org.junit.Assert.assertTrue
// import org.junit.Test
//
// class VoiceCommandParserTest {
//
//     private fun track(id: Long, title: String, artist: String = "Artist") = AudioTrack(
//         id = id,
//         uri = TestUri("track_$id"),
//         title = title,
//         artist = artist,
//         album = "Album",
//         durationMs = 180_000L,
//         folderName = "Music"
//     )
//
//     @Test
//     fun `parses direct playback commands`() {
//         assertEquals(VoiceCommand.Playback(VoicePlaybackAction.PAUSE), VoiceCommandParser.parse("Pause"))
//         assertEquals(VoiceCommand.Playback(VoicePlaybackAction.STOP), VoiceCommandParser.parse("stop music"))
//         assertEquals(VoiceCommand.Playback(VoicePlaybackAction.PLAY), VoiceCommandParser.parse("resume"))
//         assertEquals(VoiceCommand.Playback(VoicePlaybackAction.NEXT), VoiceCommandParser.parse("next song"))
//         assertEquals(VoiceCommand.Playback(VoicePlaybackAction.PREVIOUS), VoiceCommandParser.parse("previous track"))
//         assertEquals(
//             VoiceCommand.Playback(VoicePlaybackAction.STOP_AFTER_FINISH),
//             VoiceCommandParser.parse("stop after finish")
//         )
//     }
//
//     @Test
//     fun `parses repeat current track commands with digits and words`() {
//         assertEquals(
//             VoiceCommand.RepeatCurrent(count = 13, stopAfterFinish = true),
//             VoiceCommandParser.parse("repeat 13 times and stop")
//         )
//         assertEquals(
//             VoiceCommand.RepeatCurrent(count = 13, stopAfterFinish = false),
//             VoiceCommandParser.parse("repeat thirteen times")
//         )
//         assertEquals(
//             VoiceCommand.RepeatCurrent(count = 2, stopAfterFinish = false),
//             VoiceCommandParser.parse("loop twice")
//         )
//     }
//
//     @Test
//     fun `parses play specific track with optional repeat count`() {
//         val withRepeat = VoiceCommandParser.parse("play acoustic melody repeat 13 times and stop")
//         assertTrue(withRepeat is VoiceCommand.PlayTrack)
//         withRepeat as VoiceCommand.PlayTrack
//         assertEquals("acoustic melody", withRepeat.query)
//         assertEquals(13, withRepeat.repeatCount)
//         assertTrue(withRepeat.stopAfterFinish)
//
//         val simple = VoiceCommandParser.parse("play lo-fi focus")
//         assertEquals(
//             VoiceCommand.PlayTrack(query = "lo-fi focus", repeatCount = null, stopAfterFinish = false),
//             simple
//         )
//     }
//
//     @Test
//     fun `parses folder commands with ambiguous and explicit loop modes`() {
//         assertEquals(
//             VoiceCommand.FolderCommand(folderQuery = "gym", loopCount = null, explicitMode = null),
//             VoiceCommandParser.parse("open folder gym")
//         )
//         assertEquals(
//             VoiceCommand.FolderCommand(folderQuery = "gym", loopCount = 3, explicitMode = null),
//             VoiceCommandParser.parse("open folder gym and loop 3 times")
//         )
//         assertEquals(
//             VoiceCommand.FolderCommand(
//                 folderQuery = "gym",
//                 loopCount = 3,
//                 explicitMode = FolderLoopMode.ONE_BY_ONE
//             ),
//             VoiceCommandParser.parse("open folder gym loop each song 3 times")
//         )
//         assertEquals(
//             VoiceCommand.FolderCommand(
//                 folderQuery = "gym",
//                 loopCount = 3,
//                 explicitMode = FolderLoopMode.LOOP_ALL
//             ),
//             VoiceCommandParser.parse("open folder gym loop all songs 3 times")
//         )
//     }
//
//     @Test
//     fun `parses plain text as search fallback`() {
//         assertEquals(VoiceCommand.Search("chill beats"), VoiceCommandParser.parse("Chill Beats"))
//         assertEquals(VoiceCommand.Search(""), VoiceCommandParser.parse("   "))
//     }
//
//     @Test
//     fun `fuzzy matching finds best track and best folder`() {
//         val tracks = listOf(
//             track(1, "Acoustic Melody", "Studio"),
//             track(2, "Morning Sun", "Sky")
//         )
//         assertEquals(tracks[0], VoiceCommandParser.findBestTrack("acoustic", tracks))
//         assertEquals(tracks[1], VoiceCommandParser.findBestTrack("sky", tracks))
//         assertNull(VoiceCommandParser.findBestTrack("nonexistent xyz", tracks))
//
//         val folders = listOf(
//             UserFolder(id = 1, name = "Gym Pump"),
//             UserFolder(id = 2, name = "Sleep Sounds")
//         )
//         assertEquals(folders[0], VoiceCommandParser.findBestFolder("gym", folders))
//         assertEquals(folders[1], VoiceCommandParser.findBestFolder("sleep sounds", folders))
//         assertNull(VoiceCommandParser.findBestFolder("podcast", folders))
//     }
//
//     @Test
//     fun `fuzzy matching handles spelling and transliteration differences`() {
//         val tracks = listOf(
//             track(1, "Surah Al Baqarah", "Mishary"),
//             track(2, "Surah Yaseen", "Mishary"),
//             track(3, "Surah Ar Rehman", "Abdul Basit"),
//             track(4, "Lo-Fi Focus", "Studio")
//         )
//
//         assertEquals(tracks[0], VoiceCommandParser.findBestTrack("baqra", tracks))
//         assertEquals(tracks[0], VoiceCommandParser.findBestTrack("baqarh", tracks))
//         assertEquals(tracks[0], VoiceCommandParser.findBestTrack("bakra", tracks))
//         assertEquals(tracks[1], VoiceCommandParser.findBestTrack("yasin", tracks))
//         assertEquals(tracks[2], VoiceCommandParser.findBestTrack("rahman", tracks))
//         assertEquals(tracks[3], VoiceCommandParser.findBestTrack("lofi", tracks))
//
//         val fuzzyList = VoiceCommandParser.filterTracksFuzzy("baqra", tracks)
//         assertEquals(listOf(tracks[0]), fuzzyList)
//     }
//
//     @Test
//     fun `parses last and first N minutes or seconds voice commands`() {
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "baqarh",
//                 repeatCount = null,
//                 stopAfterFinish = false,
//                 segment = VoiceSegment(VoiceSegmentType.LAST, 120_000L)
//             ),
//             VoiceCommandParser.parse("play baqarh last two minute")
//         )
//
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "baqra",
//                 repeatCount = 3,
//                 stopAfterFinish = true,
//                 segment = VoiceSegment(VoiceSegmentType.LAST, 120_000L)
//             ),
//             VoiceCommandParser.parse("play last two minutes of baqra repeat 3 times and stop")
//         )
//
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "baqra",
//                 repeatCount = null,
//                 stopAfterFinish = false,
//                 segment = VoiceSegment(VoiceSegmentType.FIRST, 120_000L)
//             ),
//             VoiceCommandParser.parse("play baqra first 2 minutes")
//         )
//
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "baqra",
//                 repeatCount = null,
//                 stopAfterFinish = false,
//                 segment = VoiceSegment(VoiceSegmentType.LAST, 120_000L)
//             ),
//             VoiceCommandParser.parse("start baqra last 2 minutes")
//         )
//
//         assertEquals(
//             VoiceCommand.PlaySegmentCurrent(
//                 segment = VoiceSegment(VoiceSegmentType.LAST, 30_000L),
//                 repeatCount = null,
//                 stopAfterFinish = false
//             ),
//             VoiceCommandParser.parse("play last 30 seconds")
//         )
//
//         // Ensure "last song" still means Previous Track
//         assertEquals(
//             VoiceCommand.Playback(VoicePlaybackAction.PREVIOUS),
//             VoiceCommandParser.parse("last song")
//         )
//     }
//
//     @Test
//     fun `parses exact timestamp jump and resume commands for long audiobooks`() {
//         val twoHoursFifteenMin = (2L * 3600L + 15L * 60L) * 1000L
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "atomic habits",
//                 repeatCount = null,
//                 stopAfterFinish = false,
//                 segment = null,
//                 startPositionMs = twoHoursFifteenMin
//             ),
//             VoiceCommandParser.parse("play atomic habits from 2 hours 15 minutes")
//         )
//
//         val oneHourThirty = (1L * 3600L + 30L * 60L) * 1000L
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "atomic habits",
//                 repeatCount = null,
//                 stopAfterFinish = false,
//                 segment = null,
//                 startPositionMs = oneHourThirty
//             ),
//             VoiceCommandParser.parse("play atomic habits from 1:30:00")
//         )
//
//         val fortyFiveTwenty = (45L * 60L + 20L) * 1000L
//         assertEquals(
//             VoiceCommand.PlayTrack(
//                 query = "surah baqarah",
//                 repeatCount = null,
//                 stopAfterFinish = false,
//                 segment = null,
//                 startPositionMs = fortyFiveTwenty
//             ),
//             VoiceCommandParser.parse("play surah baqarah from 45:20")
//         )
//
//         assertEquals(
//             VoiceCommand.SeekCurrent(positionMs = (2L * 3600L + 10L * 60L) * 1000L),
//             VoiceCommandParser.parse("play from two hours ten minutes")
//         )
//
//         assertEquals(
//             VoiceCommand.SeekCurrent(positionMs = oneHourThirty),
//             VoiceCommandParser.parse("jump to 1:30:00")
//         )
//
//         assertEquals(
//             VoiceCommand.SeekCurrent(positionMs = 30L * 60L * 1000L),
//             VoiceCommandParser.parse("skip to half an hour")
//         )
//
//         assertEquals(
//             VoiceCommand.SeekCurrent(positionMs = (2L * 3600L + 30L * 60L) * 1000L),
//             VoiceCommandParser.parse("play from two and a half hours")
//         )
//
//         assertEquals(
//             VoiceCommand.ResumeTrack(query = "atomic habits"),
//             VoiceCommandParser.parse("resume atomic habits")
//         )
//
//         assertEquals(
//             VoiceCommand.ResumeTrack(query = "atomic habits"),
//             VoiceCommandParser.parse("play atomic habits where i stopped")
//         )
//
//         assertEquals(
//             VoiceCommand.ResumeTrack(query = "atomic habits"),
//             VoiceCommandParser.parse("play atomic habits from last time")
//         )
//
//         assertEquals(
//             VoiceCommand.FolderCommand(
//                 folderQuery = "audiobooks",
//                 loopCount = null,
//                 explicitMode = null,
//                 resumeSaved = true
//             ),
//             VoiceCommandParser.parse("resume folder audiobooks")
//         )
//
//         assertEquals(
//             VoiceCommand.Playback(VoicePlaybackAction.PLAY),
//             VoiceCommandParser.parse("resume")
//         )
//     }
//
//     @Test
//     fun `parses app control voice commands for effects dual listen sorting and folders`() {
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.STATIC),
//             VoiceCommandParser.parse("change effect from jiggle to static")
//         )
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.STATIC),
//             VoiceCommandParser.parse("change effect from jiggle to staic")
//         )
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.GLOW),
//             VoiceCommandParser.parse("set effect to glow")
//         )
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.FROST),
//             VoiceCommandParser.parse("change effect to forst")
//         )
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.ICE),
//             VoiceCommandParser.parse("switch effect from jiggle to ice")
//         )
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.CRACK),
//             VoiceCommandParser.parse("set effect to crack")
//         )
//         assertEquals(
//             VoiceCommand.SetEffect(VoiceEffectTarget.CRACK),
//             VoiceCommandParser.parse("change effect to hard press")
//         )
//
//         assertEquals(
//             VoiceCommand.DualListen(VoiceDualListenAction.HOST),
//             VoiceCommandParser.parse("open dual listen run as host")
//         )
//         assertEquals(
//             VoiceCommand.DualListen(VoiceDualListenAction.JOIN),
//             VoiceCommandParser.parse("open dula lisent join")
//         )
//         assertEquals(
//             VoiceCommand.DualListen(VoiceDualListenAction.OPEN),
//             VoiceCommandParser.parse("open dual listen")
//         )
//
//         assertEquals(
//             VoiceCommand.SortCommand(VoiceSortField.DURATION, ascending = true, folderQuery = "gym"),
//             VoiceCommandParser.parse("in folder gym from song length arrange ascending")
//         )
//         assertEquals(
//             VoiceCommand.SortCommand(VoiceSortField.DURATION, ascending = false, folderQuery = "gym"),
//             VoiceCommandParser.parse("sort folder gym by length descending")
//         )
//         assertEquals(
//             VoiceCommand.SortCommand(VoiceSortField.TITLE, ascending = true, folderQuery = "study"),
//             VoiceCommandParser.parse("arrange folder study alphabetical order")
//         )
//
//         assertEquals(
//             VoiceCommand.CreateFolder(folderName = "study", trackQuery = "baqra"),
//             VoiceCommandParser.parse("make new folder study and put baqra in it")
//         )
//         assertEquals(
//             VoiceCommand.CreateFolder(folderName = "morning", trackQuery = null),
//             VoiceCommandParser.parse("create new folder morning")
//         )
//
//         assertEquals(
//             VoiceCommand.AddTrackToFolder(trackQuery = "baqra", folderQuery = "gym"),
//             VoiceCommandParser.parse("put baqra in folder gym")
//         )
//
//         assertEquals(
//             VoiceCommand.CreateFolderFromRange(
//                 sourceFolderQuery = "gym",
//                 startIndex = 1,
//                 endIndex = 9,
//                 newFolderName = "xyz"
//             ),
//             VoiceCommandParser.parse("put songs 1 to 9 from gym folder in new folder xyz")
//         )
//
//         assertEquals(
//             VoiceCommand.PlayFolderTrackNumber(folderQuery = "gym", trackNumber = 8),
//             VoiceCommandParser.parse("play song from folder gym from 8 number")
//         )
//         assertEquals(
//             VoiceCommand.PlayFolderTrackNumber(folderQuery = "gym", trackNumber = 8),
//             VoiceCommandParser.parse("play song 8 from folder gym")
//         )
//     }
//
//     @Test
//     fun `parses color theme mode twin color and song-first create folder commands`() {
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.CRIMSON),
//             VoiceCommandParser.parse("change colour to red")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.OCEAN),
//             VoiceCommandParser.parse("change color from purple to ocean blue")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.OCEAN),
//             VoiceCommandParser.parse("set theme color to blue")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.BLUE),
//             VoiceCommandParser.parse("change color to cyan")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.ELECTRIC_BLUE),
//             VoiceCommandParser.parse("change colour to electric blue")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.PURPLE),
//             VoiceCommandParser.parse("change theme to purple")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.NONE),
//             VoiceCommandParser.parse("reset color to default")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeColor(VoiceColorTarget.NONE),
//             VoiceCommandParser.parse("no color")
//         )
//
//         assertEquals(
//             VoiceCommand.SetThemeMode(VoiceThemeModeTarget.DARK),
//             VoiceCommandParser.parse("dark mode")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeMode(VoiceThemeModeTarget.LIGHT),
//             VoiceCommandParser.parse("switch theme to light")
//         )
//         assertEquals(
//             VoiceCommand.SetThemeMode(VoiceThemeModeTarget.SYSTEM),
//             VoiceCommandParser.parse("system theme")
//         )
//
//         assertEquals(
//             VoiceCommand.SetTwinColor(VoiceColorTarget.PURPLE, VoiceColorTarget.BLUE),
//             VoiceCommandParser.parse("twin color purple and cyan")
//         )
//         assertEquals(
//             VoiceCommand.SetTwinColor(VoiceColorTarget.CRIMSON, VoiceColorTarget.ELECTRIC_BLUE),
//             VoiceCommandParser.parse("dual colour red and electric blue")
//         )
//         assertEquals(
//             VoiceCommand.DisableTwinColor,
//             VoiceCommandParser.parse("turn off twin color")
//         )
//         assertEquals(
//             VoiceCommand.SwapTwinColors,
//             VoiceCommandParser.parse("swap colors")
//         )
//
//         // Ensure song titles containing color words stay PlayTrack
//         assertEquals(
//             VoiceCommand.PlayTrack(query = "blue", repeatCount = null, stopAfterFinish = false),
//             VoiceCommandParser.parse("play blue")
//         )
//
//         // Song-first create folder phrasing
//         assertEquals(
//             VoiceCommand.CreateFolder(folderName = "study", trackQuery = "xyz"),
//             VoiceCommandParser.parse("put that xyz song and create folder study")
//         )
//         assertEquals(
//             VoiceCommand.CreateFolder(folderName = "favorites", trackQuery = "baqra"),
//             VoiceCommandParser.parse("put baqra and make new folder favorites")
//         )
//     }
// }
