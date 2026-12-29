package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportedAudioFormatsTest {

    @Test
    fun `accepts all common audio and audiobook formats`() {
        val cases = listOf(
            "song.mp3", "TRACK.MP3", "book.m4b", "voice.opus", "audio.oga",
            "recording.amr", "call.3ga", "studio.flac", "master.aiff", "rip.alac",
            "track.mka", "clip.weba", "old.wma", "surround.ac3", "hi.dsf", "tune.midi"
        )
        for (name in cases) {
            assertTrue("Expected $name to be accepted", SupportedAudioFormats.isAllowedIncomingAudio(null, null, name))
            assertTrue(
                "Expected octet-stream $name to be accepted",
                SupportedAudioFormats.isAllowedIncomingAudio("application/octet-stream", null, name)
            )
        }
    }

    @Test
    fun `accepts audio and non-audio-prefix audio mime types`() {
        assertTrue(SupportedAudioFormats.isAllowedIncomingAudio("audio/opus", null, "unknown"))
        assertTrue(SupportedAudioFormats.isAllowedIncomingAudio("audio/mpeg", null, null))
        assertTrue(SupportedAudioFormats.isAllowedIncomingAudio("application/ogg", null, "track"))
        assertTrue(SupportedAudioFormats.isAllowedIncomingAudio("application/x-flac", null, "track"))
        assertTrue(SupportedAudioFormats.isAllowedIncomingAudio("application/x-m4b", null, "book"))
    }

    @Test
    fun `rejects video and non-audio files`() {
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("video/mp4", null, "clip.mp4"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("video/webm", null, "clip.webm"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("video/x-matroska", null, "movie.mkv"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("application/octet-stream", null, "clip.mp4"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("application/octet-stream", null, "doc.pdf"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("application/octet-stream", null, "app.apk"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio(null, null, "movie.mkv"))
        assertFalse(SupportedAudioFormats.isAllowedIncomingAudio("image/jpeg", null, "cover.jpg"))
    }

    @Test
    fun `resolves accurate mime types for sharing`() {
        assertEquals("audio/opus", SupportedAudioFormats.resolveAudioMimeType(null, "note.opus"))
        assertEquals("audio/mp4", SupportedAudioFormats.resolveAudioMimeType(null, "audiobook.m4b"))
        assertEquals("audio/flac", SupportedAudioFormats.resolveAudioMimeType("application/octet-stream", "song.flac"))
        assertEquals("audio/amr", SupportedAudioFormats.resolveAudioMimeType(null, "voice.amr"))
        assertEquals("audio/mpeg", SupportedAudioFormats.resolveAudioMimeType("audio/mpeg", "song.mp3"))
        assertEquals("audio/*", SupportedAudioFormats.resolveAudioMimeType(null, "noext"))
    }
}
