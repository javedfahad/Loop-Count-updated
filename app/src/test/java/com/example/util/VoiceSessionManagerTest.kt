// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.util
//
// import android.net.TestUri
// import com.example.model.AudioTrack
// import org.junit.Assert.assertEquals
// import org.junit.Assert.assertNotNull
// import org.junit.Assert.assertNull
// import org.junit.Assert.assertTrue
// import org.junit.Test
//
// class VoiceSessionManagerTest {
//
//     private fun track(id: Long, title: String, artist: String = "Artist") = AudioTrack(
//         id = id,
//         uri = TestUri("track_$id"),
//         title = title,
//         artist = artist,
//         album = "Album",
//         durationMs = 300_000L,
//         folderName = "Music"
//     )
//
//     @Test
//     fun `multi-step change colour then blue opens appearance and applies ocean blue`() {
//         val step1 = VoiceSessionManager.resolveInput("Change colour", null)
//         assertEquals(VoicePendingStep.ChooseColor, step1.nextStep)
//         assertNotNull(step1.prompt)
//         assertNull(step1.command)
//
//         val step2 = VoiceSessionManager.resolveInput("Blue", step1.nextStep)
//         assertEquals(VoiceCommand.SetThemeColor(VoiceColorTarget.OCEAN), step2.command)
//         assertEquals(VoiceNavDestination.APPEARANCE, step2.navigateAfterCommand)
//         assertNull(step2.nextStep)
//     }
//
//     @Test
//     fun `multi-step change effect then ice applies ice and opens appearance`() {
//         val step1 = VoiceSessionManager.resolveInput("change effect", null)
//         assertEquals(VoicePendingStep.ChooseEffect, step1.nextStep)
//
//         val step2 = VoiceSessionManager.resolveInput("ice", step1.nextStep)
//         assertEquals(VoiceCommand.SetEffect(VoiceEffectTarget.ICE), step2.command)
//         assertEquals(VoiceNavDestination.APPEARANCE, step2.navigateAfterCommand)
//     }
//
//     @Test
//     fun `multi-step change theme then dark applies dark mode`() {
//         val step1 = VoiceSessionManager.resolveInput("change theme", null)
//         assertEquals(VoicePendingStep.ChooseThemeMode, step1.nextStep)
//
//         val step2 = VoiceSessionManager.resolveInput("dark", step1.nextStep)
//         assertEquals(VoiceCommand.SetThemeMode(VoiceThemeModeTarget.DARK), step2.command)
//         assertEquals(VoiceNavDestination.APPEARANCE, step2.navigateAfterCommand)
//     }
//
//     @Test
//     fun `multi-step select song and create folder asks for folder name then creates it`() {
//         val step1 = VoiceSessionManager.resolveInput("select baqura and create a folder", null)
//         assertEquals(VoicePendingStep.ChooseFolderName("baqura"), step1.nextStep)
//
//         val step2 = VoiceSessionManager.resolveInput("call it study", step1.nextStep)
//         assertEquals(
//             VoiceCommand.CreateFolder(folderName = "study", trackQuery = "baqura"),
//             step2.command
//         )
//     }
//
//     @Test
//     fun `multi-step create a folder asks name then creates empty folder`() {
//         val step1 = VoiceSessionManager.resolveInput("create a folder", null)
//         assertEquals(VoicePendingStep.ChooseFolderName(null), step1.nextStep)
//
//         val step2 = VoiceSessionManager.resolveInput("morning", step1.nextStep)
//         assertEquals(VoiceCommand.CreateFolder(folderName = "morning", trackQuery = null), step2.command)
//     }
//
//     @Test
//     fun `multi-step in folder arrange it asks sort field then sorts folder`() {
//         val step1 = VoiceSessionManager.resolveInput("in gym folder arrange it", null)
//         assertEquals(VoicePendingStep.ChooseSortField("gym"), step1.nextStep)
//
//         val step2 = VoiceSessionManager.resolveInput("by length longest", step1.nextStep)
//         assertEquals(
//             VoiceCommand.SortCommand(
//                 field = VoiceSortField.DURATION,
//                 ascending = false,
//                 folderQuery = "gym"
//             ),
//             step2.command
//         )
//     }
//
//     @Test
//     fun `one-shot select song and create named folder parses directly`() {
//         val result = VoiceSessionManager.resolveInput("select baqura song and create folder study", null)
//         assertEquals(
//             VoiceCommand.CreateFolder(folderName = "study", trackQuery = "baqura"),
//             result.command
//         )
//     }
//
//     @Test
//     fun `play baqura matches surah al baqarah via phonetic fuzzy matching`() {
//         val library = listOf(
//             track(1, "Morning Lofi"),
//             track(2, "Surah Al-Baqarah", "Mishary")
//         )
//         val result = VoiceSessionManager.resolveInput("play baqura", null)
//         assertTrue(result.command is VoiceCommand.PlayTrack)
//         val play = result.command as VoiceCommand.PlayTrack
//         assertEquals(library[1], VoiceCommandParser.findBestTrack(play.query, library))
//     }
//
//     @Test
//     fun `in folder play song from fifth number parses cleanly`() {
//         val result = VoiceSessionManager.resolveInput("in gym folder play song from fifth number", null)
//         assertEquals(
//             VoiceCommand.PlayFolderTrackNumber(folderQuery = "gym", trackNumber = 5),
//             result.command
//         )
//     }
//
//     @Test
//     fun `change effect break to ice selects ice`() {
//         val result = VoiceSessionManager.resolveInput("change effect break to ice", null)
//         assertEquals(VoiceCommand.SetEffect(VoiceEffectTarget.ICE), result.command)
//     }
//
//     @Test
//     fun `navigation commands parse to expected destinations`() {
//         assertEquals(
//             VoiceCommand.Navigate(VoiceNavDestination.SETTINGS),
//             VoiceSessionManager.resolveInput("open settings", null).command
//         )
//         assertEquals(
//             VoiceCommand.Navigate(VoiceNavDestination.APPEARANCE),
//             VoiceSessionManager.resolveInput("open appearance", null).command
//         )
//         assertEquals(
//             VoiceCommand.Navigate(VoiceNavDestination.FOLDERS),
//             VoiceSessionManager.resolveInput("open folders", null).command
//         )
//         assertEquals(
//             VoiceCommand.Navigate(VoiceNavDestination.HOME),
//             VoiceSessionManager.resolveInput("go home", null).command
//         )
//         assertEquals(
//             VoiceCommand.Navigate(VoiceNavDestination.ABOUT),
//             VoiceSessionManager.resolveInput("open about", null).command
//         )
//     }
//
//     @Test
//     fun `autoThreads scales safely from low-end to flagship devices`() {
//         assertEquals(1, OfflineVoiceEngine.autoThreads(cores = 2))
//         assertEquals(2, OfflineVoiceEngine.autoThreads(cores = 4))
//         assertEquals(2, OfflineVoiceEngine.autoThreads(cores = 6))
//         assertEquals(4, OfflineVoiceEngine.autoThreads(cores = 8))
//     }
// }
