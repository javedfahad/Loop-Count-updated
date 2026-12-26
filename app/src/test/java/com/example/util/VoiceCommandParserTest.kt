package com.example.util

import android.net.TestUri
import com.example.model.AudioTrack
import com.example.model.UserFolder
import com.example.playback.FolderLoopMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    private fun track(id: Long, title: String, artist: String = "Artist") = AudioTrack(
        id = id,
        uri = TestUri("track_$id"),
        title = title,
        artist = artist,
        album = "Album",
        durationMs = 180_000L,
        folderName = "Music"
    )

    @Test
    fun `parses direct playback commands`() {
        assertEquals(VoiceCommand.Playback(VoicePlaybackAction.PAUSE), VoiceCommandParser.parse("Pause"))
        assertEquals(VoiceCommand.Playback(VoicePlaybackAction.STOP), VoiceCommandParser.parse("stop music"))
        assertEquals(VoiceCommand.Playback(VoicePlaybackAction.PLAY), VoiceCommandParser.parse("resume"))
        assertEquals(VoiceCommand.Playback(VoicePlaybackAction.NEXT), VoiceCommandParser.parse("next song"))
        assertEquals(VoiceCommand.Playback(VoicePlaybackAction.PREVIOUS), VoiceCommandParser.parse("previous track"))
        assertEquals(
            VoiceCommand.Playback(VoicePlaybackAction.STOP_AFTER_FINISH),
            VoiceCommandParser.parse("stop after finish")
        )
    }

    @Test
    fun `parses repeat current track commands with digits and words`() {
        assertEquals(
            VoiceCommand.RepeatCurrent(count = 13, stopAfterFinish = true),
            VoiceCommandParser.parse("repeat 13 times and stop")
        )
        assertEquals(
            VoiceCommand.RepeatCurrent(count = 13, stopAfterFinish = false),
            VoiceCommandParser.parse("repeat thirteen times")
        )
        assertEquals(
            VoiceCommand.RepeatCurrent(count = 2, stopAfterFinish = false),
            VoiceCommandParser.parse("loop twice")
        )
    }

    @Test
    fun `parses play specific track with optional repeat count`() {
        val withRepeat = VoiceCommandParser.parse("play acoustic melody repeat 13 times and stop")
        assertTrue(withRepeat is VoiceCommand.PlayTrack)
        withRepeat as VoiceCommand.PlayTrack
        assertEquals("acoustic melody", withRepeat.query)
        assertEquals(13, withRepeat.repeatCount)
        assertTrue(withRepeat.stopAfterFinish)

        val simple = VoiceCommandParser.parse("play lo-fi focus")
        assertEquals(
            VoiceCommand.PlayTrack(query = "lo-fi focus", repeatCount = null, stopAfterFinish = false),
            simple
        )
    }

    @Test
    fun `parses folder commands with ambiguous and explicit loop modes`() {
        assertEquals(
            VoiceCommand.FolderCommand(folderQuery = "gym", loopCount = null, explicitMode = null),
            VoiceCommandParser.parse("open folder gym")
        )
        assertEquals(
            VoiceCommand.FolderCommand(folderQuery = "gym", loopCount = 3, explicitMode = null),
            VoiceCommandParser.parse("open folder gym and loop 3 times")
        )
        assertEquals(
            VoiceCommand.FolderCommand(
                folderQuery = "gym",
                loopCount = 3,
                explicitMode = FolderLoopMode.ONE_BY_ONE
            ),
            VoiceCommandParser.parse("open folder gym loop each song 3 times")
        )
        assertEquals(
            VoiceCommand.FolderCommand(
                folderQuery = "gym",
                loopCount = 3,
                explicitMode = FolderLoopMode.LOOP_ALL
            ),
            VoiceCommandParser.parse("open folder gym loop all songs 3 times")
        )
    }

    @Test
    fun `parses plain text as search fallback`() {
        assertEquals(VoiceCommand.Search("chill beats"), VoiceCommandParser.parse("Chill Beats"))
        assertEquals(VoiceCommand.Search(""), VoiceCommandParser.parse("   "))
    }

    @Test
    fun `fuzzy matching finds best track and best folder`() {
        val tracks = listOf(
            track(1, "Acoustic Melody", "Studio"),
            track(2, "Morning Sun", "Sky")
        )
        assertEquals(tracks[0], VoiceCommandParser.findBestTrack("acoustic", tracks))
        assertEquals(tracks[1], VoiceCommandParser.findBestTrack("sky", tracks))
        assertNull(VoiceCommandParser.findBestTrack("nonexistent xyz", tracks))

        val folders = listOf(
            UserFolder(id = 1, name = "Gym Pump"),
            UserFolder(id = 2, name = "Sleep Sounds")
        )
        assertEquals(folders[0], VoiceCommandParser.findBestFolder("gym", folders))
        assertEquals(folders[1], VoiceCommandParser.findBestFolder("sleep sounds", folders))
        assertNull(VoiceCommandParser.findBestFolder("podcast", folders))
    }
}
