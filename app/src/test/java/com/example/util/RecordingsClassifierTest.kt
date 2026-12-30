package com.example.util

import android.net.TestUri
import com.example.model.AudioTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RecordingsClassifierTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 29)

    private fun track(
        id: Long,
        title: String,
        folderName: String = "Download",
        relativePath: String = "Download/",
        dateAdded: Long = 0L
    ) = AudioTrack(
        id = id,
        uri = TestUri("rec_$id"),
        title = title,
        artist = "Unknown Artist",
        album = "",
        durationMs = 45_000L,
        folderName = folderName,
        dateAdded = dateAdded,
        relativePath = relativePath
    )

    @Test
    fun `detects apps regardless of folder location`() {
        assertEquals(
            RecordingSourceApp.WHATSAPP,
            RecordingsClassifier.classify(track(1, "PTT-20261228-WA0002", folderName = "Download", relativePath = "Download/"))
        )
        assertEquals(
            RecordingSourceApp.WHATSAPP_BUSINESS,
            RecordingsClassifier.classify(track(2, "AUD-20261228-WA0009", folderName = "WhatsApp Business Audio", relativePath = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/"))
        )
        assertEquals(
            RecordingSourceApp.TELEGRAM,
            RecordingsClassifier.classify(track(3, "voice_clip", folderName = "Telegram Audio", relativePath = "Telegram/Telegram Audio/"))
        )
        assertEquals(
            RecordingSourceApp.IMO,
            RecordingsClassifier.classify(track(4, "imo voice note", folderName = "RandomFolder", relativePath = "Music/RandomFolder/"))
        )
        assertEquals(
            RecordingSourceApp.CALL_RECORDER,
            RecordingsClassifier.classify(track(5, "Mom Call Recording", folderName = "Calls", relativePath = "Recordings/Call/"))
        )
        assertEquals(
            RecordingSourceApp.VOICE_RECORDER,
            RecordingsClassifier.classify(track(6, "Note 1", folderName = "Voice Recorder", relativePath = "Recordings/Voice Recorder/"))
        )
    }

    @Test
    fun `ignores regular music tracks`() {
        assertNull(RecordingsClassifier.classify(track(10, "Surah Al-Baqarah", folderName = "Quran", relativePath = "Music/Quran/")))
        assertNull(RecordingsClassifier.classify(track(11, "Acoustic Melody", folderName = "Music", relativePath = "Music/")))
    }

    @Test
    fun `creates group even for single recording and groups by date newest first`() {
        val todaySec = today.atTime(10, 30).atZone(zone).toEpochSecond()
        val yesterdaySec = today.minusDays(1).atTime(18, 0).atZone(zone).toEpochSecond()
        val olderSec = LocalDate.of(2026, 12, 20).atTime(9, 15).atZone(zone).toEpochSecond()

        val tracks = listOf(
            track(1, "PTT-20261229-WA0001", relativePath = "Android/media/com.whatsapp/", dateAdded = todaySec),
            track(2, "PTT-20261228-WA0004", relativePath = "Android/media/com.whatsapp/", dateAdded = yesterdaySec),
            track(3, "PTT-20261220-WA0002", relativePath = "Android/media/com.whatsapp/", dateAdded = olderSec),
            // Single imo clip anywhere in Downloads
            track(4, "imo_chat_note", folderName = "Download", relativePath = "Download/", dateAdded = yesterdaySec),
            // Regular song excluded
            track(5, "Morning Lofi", folderName = "Music", relativePath = "Music/", dateAdded = todaySec)
        )

        val groups = RecordingsClassifier.groupRecordings(tracks, today = today, zoneId = zone)
        assertEquals(2, groups.size)

        // WhatsApp has newest recording so comes first
        val wa = groups[0]
        assertEquals(RecordingSourceApp.WHATSAPP, wa.app)
        assertEquals(3, wa.totalCount)
        assertEquals("Today", wa.latestDateLabel)
        assertEquals(listOf("Today", "Yesterday", "Dec 20, 2026"), wa.dateSections.map { it.label })

        // Even 1 imo recording gets its own group
        val imo = groups[1]
        assertEquals(RecordingSourceApp.IMO, imo.app)
        assertEquals(1, imo.totalCount)
        assertEquals("Yesterday", imo.latestDateLabel)
    }

    @Test
    fun `falls back to whatsapp filename date when dateAdded is missing`() {
        val wa = track(99, "PTT-20261225-WA0007", relativePath = "Download/", dateAdded = 0L)
        val groups = RecordingsClassifier.groupRecordings(listOf(wa), today = today, zoneId = zone)
        assertEquals(1, groups.size)
        assertEquals("Dec 25, 2026", groups[0].dateSections.first().label)
        assertTrue(groups[0].latestTimestampMs > 0L)
    }

    @Test
    fun `handles millisecond timestamps cleanly`() {
        val ms = today.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
        val item = track(100, "Telegram note", relativePath = "Telegram/", dateAdded = ms)
        assertEquals(ms, RecordingsClassifier.resolveTimestampMs(item, zone))
    }

    @Test
    fun `strictly separates recordings from library tracks and folders`() {
        val mixed = listOf(
            track(1, "Acoustic Melody", folderName = "Download", relativePath = "Download/"),
            track(2, "PTT-20261229-WA0001", folderName = "Download", relativePath = "Download/"),
            track(3, "voice_note", folderName = "Telegram Audio", relativePath = "Telegram/Telegram Audio/"),
            track(4, "Surah Al-Baqarah", folderName = "Quran", relativePath = "Music/Quran/")
        )

        val libraryOnly = RecordingsClassifier.filterLibraryTracks(mixed)
        assertEquals(listOf("Acoustic Melody", "Surah Al-Baqarah"), libraryOnly.map { it.title })

        val recordingsGroups = RecordingsClassifier.groupRecordings(mixed, today = today, zoneId = zone)
        assertEquals(2, recordingsGroups.size)
        assertEquals(
            setOf(RecordingSourceApp.WHATSAPP, RecordingSourceApp.TELEGRAM),
            recordingsGroups.map { it.app }.toSet()
        )
    }

    @Test
    fun `keeps real songs with music metadata out of recordings`() {
        val whatsappSong = AudioTrack(
            id = 201,
            uri = TestUri("song_201"),
            title = "Al-Mulk",
            artist = "Abdulrahman Alsudaes",
            album = "Quran Recitation",
            durationMs = 319_000L,
            folderName = "WhatsApp Audio",
            relativePath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio/"
        )
        val recorderFolderSong = AudioTrack(
            id = 202,
            uri = TestUri("song_202"),
            title = "Midnight Melody",
            artist = "Lo-Fi Artist",
            album = "",
            durationMs = 210_000L,
            folderName = "Recordings",
            relativePath = "Recordings/"
        )
        val soundsSong = track(203, "Morning Breeze", folderName = "Sounds", relativePath = "Sounds/")
        val imoWordInTitleSong = track(204, "Imo Love", folderName = "Music", relativePath = "Music/")

        assertNull(RecordingsClassifier.classify(whatsappSong))
        assertNull(RecordingsClassifier.classify(recorderFolderSong))
        assertNull(RecordingsClassifier.classify(soundsSong))
        assertNull(RecordingsClassifier.classify(imoWordInTitleSong))

        // Explicit voice notes stay in Recordings even if tagged
        val taggedVoiceNote = whatsappSong.copy(
            id = 205,
            uri = TestUri("ptt_205"),
            title = "PTT-20261229-WA0005",
            relativePath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/"
        )
        assertEquals(RecordingSourceApp.WHATSAPP, RecordingsClassifier.classify(taggedVoiceNote))
    }

    @Test
    fun `respects user override to move recording back to songs`() {
        val untaggedInRecorder = track(301, "My Song", folderName = "Recordings", relativePath = "Recordings/")
        assertEquals(RecordingSourceApp.VOICE_RECORDER, RecordingsClassifier.classify(untaggedInRecorder))

        val overrides = setOf(untaggedInRecorder.uri.toString())
        assertNull(RecordingsClassifier.classify(untaggedInRecorder, userMarkedSongUris = overrides))
        assertEquals(
            listOf(untaggedInRecorder),
            RecordingsClassifier.filterLibraryTracks(listOf(untaggedInRecorder), userMarkedSongUris = overrides)
        )
    }

    @Test
    fun `detects call recordings across all major OEMs and third party apps`() {
        val cases = listOf(
            // Samsung with contact name in artist tag and zero duration
            AudioTrack(
                id = 401,
                uri = TestUri("call_401"),
                title = "Dad",
                artist = "Dad",
                album = "Call",
                durationMs = 0L,
                folderName = "Call",
                relativePath = "Recordings/Call/",
                fileName = "Call recording Dad_261229_140512.m4a"
            ),
            // Xiaomi / Redmi / HyperOS
            AudioTrack(
                id = 402,
                uri = TestUri("call_402"),
                title = "00923001234567",
                artist = "Unknown Artist",
                album = "",
                durationMs = 0L,
                folderName = "call_rec",
                relativePath = "/storage/emulated/0/MIUI/sound_recorder/call_rec/00923001234567(00923001234567)_20261229.mp3",
                fileName = "00923001234567(00923001234567)_20261229.mp3"
            ),
            // Oppo / Realme / OnePlus (ColorOS)
            AudioTrack(
                id = 403,
                uri = TestUri("call_403"),
                title = "Mom",
                artist = "Unknown Artist",
                album = "",
                durationMs = 62_000L,
                folderName = "Call Recordings",
                relativePath = "Music/Recordings/Call Recordings/",
                fileName = "Call@Mom.amr"
            ),
            // Huawei / Honor
            AudioTrack(
                id = 404,
                uri = TestUri("call_404"),
                title = "Mom_20261229",
                artist = "Unknown Artist",
                album = "",
                durationMs = 0L,
                folderName = "CallRecord",
                relativePath = "Sounds/CallRecord/",
                fileName = "Mom_20261229.amr"
            ),
            // Infinix / Tecno / Itel
            AudioTrack(
                id = 405,
                uri = TestUri("call_405"),
                title = "Call_20261229",
                artist = "Unknown Artist",
                album = "",
                durationMs = 0L,
                folderName = "PhoneRecord",
                relativePath = "PhoneRecord/",
                fileName = "Call_20261229.3gp"
            ),
            // Vivo / iQOO
            AudioTrack(
                id = 406,
                uri = TestUri("call_406"),
                title = "Dad_20261229",
                artist = "Unknown Artist",
                album = "",
                durationMs = 30_000L,
                folderName = "Call",
                relativePath = "Record/Call/",
                fileName = "Dad_20261229.m4a"
            ),
            // Third-party call recorders
            track(407, "All", folderName = "All", relativePath = "CubeCallRecorder/All/"),
            track(408, "Clip", folderName = "ACRCalls", relativePath = "ACRCalls/"),
            track(409, "Clip", folderName = "Boldbeast", relativePath = "Boldbeast/"),
            track(410, "Clip", folderName = "Talker", relativePath = "Talker/"),
            track(411, "Clip", folderName = "BCR", relativePath = "BCR/"),
            track(412, "Clip", folderName = "Truecaller", relativePath = "Truecaller/"),
            // Contact phone number inside generic Recordings folder
            AudioTrack(
                id = 413,
                uri = TestUri("call_413"),
                title = "Mom",
                artist = "Unknown Artist",
                album = "",
                durationMs = 20_000L,
                folderName = "Recordings",
                relativePath = "Recordings/",
                fileName = "Mom(+919876543210)_20261229.m4a"
            ),
            // Clue strictly in DISPLAY_NAME while TITLE is generic
            AudioTrack(
                id = 414,
                uri = TestUri("call_414"),
                title = "Audio 42",
                artist = "Unknown Artist",
                album = "",
                durationMs = 0L,
                folderName = "Download",
                relativePath = "Download/",
                fileName = "Call recording Dad_20261229_140512.m4a"
            )
        )

        for (case in cases) {
            assertEquals(
                "Expected CALL_RECORDER for ${case.relativePath} / ${case.fileName} / ${case.title}",
                RecordingSourceApp.CALL_RECORDER,
                RecordingsClassifier.classify(case)
            )
        }
    }

    @Test
    fun `parses date from fileName when title has no date and detects MediaStore recording flag`() {
        val callWithFileDate = AudioTrack(
            id = 501,
            uri = TestUri("call_501"),
            title = "Dad",
            artist = "Unknown Artist",
            album = "",
            durationMs = 0L,
            folderName = "Call",
            relativePath = "Recordings/Call/",
            fileName = "Call recording Dad_20261224_140512.m4a",
            dateAdded = 0L
        )
        val groups = RecordingsClassifier.groupRecordings(listOf(callWithFileDate), today = today, zoneId = zone)
        assertEquals(1, groups.size)
        assertEquals(RecordingSourceApp.CALL_RECORDER, groups[0].app)
        assertEquals("Dec 24, 2026", groups[0].dateSections.first().label)

        val flagOnly = AudioTrack(
            id = 502,
            uri = TestUri("rec_502"),
            title = "Memo",
            artist = "Unknown Artist",
            album = "",
            durationMs = 15_000L,
            folderName = "CustomFolder",
            relativePath = "CustomFolder/",
            isMediaStoreRecording = true
        )
        assertEquals(RecordingSourceApp.VOICE_RECORDER, RecordingsClassifier.classify(flagOnly))
    }

    @Test
    fun `does not confuse songs with call in title or timestamped voice notes`() {
        assertNull(
            RecordingsClassifier.classify(
                track(601, "Call Me Maybe", folderName = "Music", relativePath = "Music/")
            )
        )
        val timestampedMemo = AudioTrack(
            id = 602,
            uri = TestUri("memo_602"),
            title = "20261229_140512",
            artist = "Unknown Artist",
            album = "",
            durationMs = 12_000L,
            folderName = "Recordings",
            relativePath = "Recordings/",
            fileName = "20261229_140512.m4a"
        )
        assertEquals(RecordingSourceApp.VOICE_RECORDER, RecordingsClassifier.classify(timestampedMemo))
        assertEquals(
            RecordingSourceApp.VOICE_RECORDER,
            RecordingsClassifier.classify(track(603, "Meeting", folderName = "Record", relativePath = "Record/"))
        )
        assertEquals(
            RecordingSourceApp.VOICE_RECORDER,
            RecordingsClassifier.classify(track(604, "Note", folderName = "AudioRecorder", relativePath = "AudioRecorder/"))
        )
        assertEquals(
            RecordingSourceApp.VOICE_RECORDER,
            RecordingsClassifier.classify(track(605, "Note", folderName = "Smart Recorder", relativePath = "Smart Recorder/"))
        )
    }
}
