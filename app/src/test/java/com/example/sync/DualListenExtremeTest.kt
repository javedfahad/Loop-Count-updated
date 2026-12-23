package com.example.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class DualListenExtremeTest {

    @Test
    fun `codec round trips all message types accurately including unicode and clamping`() {
        val meta = SyncMessage.TrackMeta(
            trackSeq = 42L,
            title = "🎄 Silent Night (Remaster) 日本語",
            artist = "Classic Choir",
            durationMs = 245_000L,
            fileExt = ".FLAC",
            fileSize = 18_500_000L,
            filePayloadId = 98765432101L,
            positionMs = 12_345L,
            isPlaying = true,
            speed = 9.5f, // must clamp to 4.0f
            sentAtHostMs = 1_765_000_000_000L
        )
        val decodedMeta = DualListenCodec.decode(DualListenCodec.encode(meta)) as SyncMessage.TrackMeta
        assertEquals(42L, decodedMeta.trackSeq)
        assertEquals("🎄 Silent Night (Remaster) 日本語", decodedMeta.title)
        assertEquals("Classic Choir", decodedMeta.artist)
        assertEquals(245_000L, decodedMeta.durationMs)
        assertEquals("flac", decodedMeta.fileExt)
        assertEquals(18_500_000L, decodedMeta.fileSize)
        assertEquals(98765432101L, decodedMeta.filePayloadId)
        assertEquals(12_345L, decodedMeta.positionMs)
        assertTrue(decodedMeta.isPlaying)
        assertEquals(4.0f, decodedMeta.speed, 0.001f)
        assertEquals(1_765_000_000_000L, decodedMeta.sentAtHostMs)

        val update = SyncMessage.PlaybackUpdate(
            trackSeq = 42L,
            action = DualListenCodec.ACTION_SEEK,
            positionMs = 99_000L,
            isPlaying = false,
            speed = 0.1f, // must clamp to 0.5f
            sentAtHostMs = 1_765_000_005_000L
        )
        val decodedUpdate = DualListenCodec.decode(DualListenCodec.encode(update)) as SyncMessage.PlaybackUpdate
        assertEquals(update.trackSeq, decodedUpdate.trackSeq)
        assertEquals(DualListenCodec.ACTION_SEEK, decodedUpdate.action)
        assertEquals(99_000L, decodedUpdate.positionMs)
        assertFalse(decodedUpdate.isPlaying)
        assertEquals(0.5f, decodedUpdate.speed, 0.001f)

        val ping = SyncMessage.Ping(pingId = 7L, clientSentMs = 10_000L)
        val decodedPing = DualListenCodec.decode(DualListenCodec.encode(ping)) as SyncMessage.Ping
        assertEquals(ping, decodedPing)

        val pong = SyncMessage.Pong(pingId = 7L, clientSentMs = 10_000L, hostReceivedMs = 10_520L)
        val decodedPong = DualListenCodec.decode(DualListenCodec.encode(pong)) as SyncMessage.Pong
        assertEquals(pong, decodedPong)

        val ready = SyncMessage.ListenerReady(trackSeq = 42L)
        val decodedReady = DualListenCodec.decode(DualListenCodec.encode(ready)) as SyncMessage.ListenerReady
        assertEquals(ready, decodedReady)

        val kick = SyncMessage.Kick(reason = "Removed by host")
        val decodedKick = DualListenCodec.decode(DualListenCodec.encode(kick)) as SyncMessage.Kick
        assertEquals(kick, decodedKick)
    }

    @Test
    fun `codec rejects corrupt truncated oversized and malicious packets safely`() {
        val badPayloads = listOf(
            ByteArray(0),
            ByteArray(20_000) { 'A'.code.toByte() },
            "not json".toByteArray(),
            "{}".toByteArray(),
            """{"t":"UNKNOWN"}""".toByteArray(),
            """{"t":"TRACK_META","seq":-1}""".toByteArray(),
            """{"t":"PLAYBACK","seq":1,"act":"DELETE_EVERYTHING"}""".toByteArray(),
            """{"t":"PING","id":-5}""".toByteArray(),
            """{"t":"PONG"}""".toByteArray(),
            """{"t":"READY","seq":-10}""".toByteArray()
        )
        for (bad in badPayloads) {
            assertNull("Must reject invalid payload", DualListenCodec.decode(bad))
        }

        // 500 random garbage fuzz payloads must never throw
        val rng = Random(20261225)
        repeat(500) {
            val size = rng.nextInt(0, 512)
            val noise = rng.nextBytes(size)
            DualListenCodec.decode(noise)
        }

        // Oversized title/artist capped cleanly
        val huge = SyncMessage.TrackMeta(
            trackSeq = 1L,
            title = "X".repeat(2000),
            artist = "Y".repeat(2000),
            durationMs = 1000L,
            fileExt = "../../../mp3;rm -rf",
            fileSize = 100L,
            filePayloadId = 1L,
            positionMs = 0L,
            isPlaying = true,
            speed = 1.0f,
            sentAtHostMs = 1L
        )
        val decodedHuge = DualListenCodec.decode(DualListenCodec.encode(huge)) as SyncMessage.TrackMeta
        assertEquals(200, decodedHuge.title.length)
        assertEquals(200, decodedHuge.artist.length)
        assertFalse(decodedHuge.fileExt.contains("/"))
        assertFalse(decodedHuge.fileExt.contains("."))
    }

    @Test
    fun `cache file naming sanitizes path traversal and odd characters`() {
        val name1 = DualListenPolicy.safeCacheFileName(5L, "../../../etc/passwd")
        assertFalse(name1.contains("/"))
        assertFalse(name1.contains(".."))
        assertTrue(name1.startsWith("dl_track_5."))

        assertEquals("dl_track_0.mp3", DualListenPolicy.safeCacheFileName(-99L, ""))
        assertEquals("dl_track_12.m4a", DualListenPolicy.safeCacheFileName(12L, ".M4A"))
        assertEquals("Friend", DualListenPolicy.trimPeerName("   \n  "))
        assertEquals(28, DualListenPolicy.trimPeerName("A".repeat(80)).length)
        assertFalse(DualListenPolicy.trimPeerName("My\nPhone").contains("\n"))
    }

    @Test
    fun `clock sync estimator converges accurately under heavy jitter and rejects outliers`() {
        val estimator = ClockSyncEstimator(maxSamples = 8)
        val trueOffsetMs = 1_450L // host clock is 1.45s ahead of listener

        // Feed normal low-RTT samples mixed with big Wi-Fi spikes
        val rtts = listOf(18L, 22L, 900L, 16L, 20L, 1200L, 14L, 24L)
        var t = 100_000L
        for (rtt in rtts) {
            val clientSent = t
            val hostReceived = t + (rtt / 2L) + trueOffsetMs
            val clientReceived = t + rtt
            estimator.recordPong(clientSent, hostReceived, clientReceived)
            t += 3_000L
        }

        // Median of lowest-RTT half should be spot-on
        assertTrue(
            "Expected offset near $trueOffsetMs but got ${estimator.estimatedOffsetMs}",
            abs(estimator.estimatedOffsetMs - trueOffsetMs) <= 2L
        )

        // Bogus 12-second sleep spike must be ignored completely
        val beforeSpike = estimator.estimatedOffsetMs
        estimator.recordPong(clientSentMs = 200_000L, hostReceivedMs = 999_999L, clientReceivedMs = 212_000L)
        assertEquals(beforeSpike, estimator.estimatedOffsetMs)

        // Negative offset (listener clock ahead of host by 800ms)
        estimator.reset()
        estimator.recordPong(clientSentMs = 50_000L, hostReceivedMs = 49_210L, clientReceivedMs = 50_020L)
        assertEquals(-800L, estimator.estimatedOffsetMs)
        assertEquals(49_200L, estimator.hostNowMs(50_000L))
    }

    @Test
    fun `clock sync estimator handles 10000 consecutive samples with zero drift`() {
        val estimator = ClockSyncEstimator(maxSamples = 8)
        val rng = Random(77)
        val trueOffset = -320L
        repeat(10_000) { i ->
            val rtt = if (i % 7 == 0) rng.nextLong(200L, 600L) else rng.nextLong(10L, 30L)
            val sent = 1_000_000L + i * 3_000L
            val hostRecv = sent + (rtt / 2L) + trueOffset
            estimator.recordPong(sent, hostRecv, sent + rtt)
        }
        assertTrue(abs(estimator.estimatedOffsetMs - trueOffset) <= 5L)
    }

    @Test
    fun `drift controller evaluates in-sync micro-adjust hard-seek and clamping accurately`() {
        // Exact / near lockstep
        assertEquals(
            SyncDriftController.Action.InSync,
            SyncDriftController.evaluate(localPositionMs = 10_000L, expectedHostPositionMs = 10_040L, isPlaying = true)
        )
        assertEquals(
            SyncDriftController.Action.InSync,
            SyncDriftController.evaluate(localPositionMs = 10_040L, expectedHostPositionMs = 10_000L, isPlaying = true)
        )

        // Behind by 140ms -> gently speed up
        val speedUp = SyncDriftController.evaluate(10_000L, 10_140L, isPlaying = true)
        assertTrue(speedUp is SyncDriftController.Action.MicroAdjust && speedUp.multiplier > 1.0f)

        // Ahead by 140ms -> gently slow down
        val slowDown = SyncDriftController.evaluate(10_140L, 10_000L, isPlaying = true)
        assertTrue(slowDown is SyncDriftController.Action.MicroAdjust && slowDown.multiplier < 1.0f)

        // Large lag >= 380ms -> hard seek immediately
        val hardSeek = SyncDriftController.evaluate(10_000L, 10_900L, isPlaying = true)
        assertEquals(SyncDriftController.Action.HardSeek(10_900L), hardSeek)

        // Paused tolerance
        assertEquals(
            SyncDriftController.Action.InSync,
            SyncDriftController.evaluate(5_000L, 5_100L, isPlaying = false)
        )
        assertEquals(
            SyncDriftController.Action.HardSeek(8_000L),
            SyncDriftController.evaluate(5_000L, 8_000L, isPlaying = false)
        )

        // Projected position respects speed and clamps to track duration
        val projected2x = SyncDriftController.computeExpectedHostPosition(
            reportedPositionMs = 10_000L,
            sentAtHostMs = 50_000L,
            currentHostNowMs = 51_000L,
            isPlaying = true,
            speed = 2.0f,
            durationMs = 120_000L
        )
        assertEquals(12_000L, projected2x)

        val clamped = SyncDriftController.computeExpectedHostPosition(
            reportedPositionMs = 119_500L,
            sentAtHostMs = 50_000L,
            currentHostNowMs = 55_000L,
            isPlaying = true,
            speed = 4.0f,
            durationMs = 120_000L
        )
        assertEquals(120_000L, clamped)
    }

    @Test
    fun `track sequence guard survives 1000-track rapid skip storm and out-of-order arrivals`() {
        val guard = TrackSequenceGuard()
        val seqs = (1..1000).map { guard.nextHostSeq() }
        assertEquals(1000L, seqs.last())
        assertEquals(seqs.distinct().size, 1000)

        val listenerGuard = TrackSequenceGuard()
        assertTrue(listenerGuard.acceptIncoming(5L))
        assertFalse(listenerGuard.acceptIncoming(3L)) // stale packet rejected
        assertFalse(listenerGuard.acceptIncoming(4L)) // stale packet rejected
        assertTrue(listenerGuard.isCurrent(5L))
        assertTrue(listenerGuard.acceptIncoming(5L))  // re-send of current seq allowed
        assertTrue(listenerGuard.acceptIncoming(20L)) // jump forward allowed
        assertFalse(listenerGuard.isCurrent(5L))
        assertTrue(listenerGuard.isCurrent(20L))

        listenerGuard.reset()
        assertEquals(0L, listenerGuard.latestSeq)
    }

    @Test
    fun `policy enforces max 6 listeners and ui state flags are exact`() {
        assertEquals(6, DualListenPolicy.MAX_LISTENERS)
        for (i in 0..5) {
            assertTrue("Should accept listener #${i + 1}", DualListenPolicy.canAcceptListener(i))
        }
        for (i in 6..100) {
            assertFalse("Must reject listener #${i + 1}", DualListenPolicy.canAcceptListener(i))
        }

        val idle = DualListenUiState()
        assertFalse(idle.isActive)
        assertFalse(idle.isConnected)

        val hostingEmpty = DualListenUiState(role = DualListenRole.HOST, status = DualListenStatus.HOSTING)
        assertTrue(hostingEmpty.isActive)
        assertFalse(hostingEmpty.isConnected)

        val hostingWithFriend = hostingEmpty.copy(
            status = DualListenStatus.CONNECTED,
            connectedListeners = listOf(ConnectedListener("ep1", "Pixel"))
        )
        assertTrue(hostingWithFriend.isConnected)

        val listenerConnected = DualListenUiState(
            role = DualListenRole.LISTENER,
            status = DualListenStatus.CONNECTED,
            hostName = "Host Phone"
        )
        assertNotNull(listenerConnected.hostName)
        assertTrue(listenerConnected.isActive)
        assertTrue(listenerConnected.isConnected)
    }

    @Test
    fun `qr pairing codec round trips and rejects non-tuny or corrupt codes`() {
        val code = QrPairingCodec.generateSessionCode(5)
        assertEquals(5, code.length)

        val payload = QrPairingCodec.encodeQrPayload("Fahad's|Pixel:9", code)
        val parsed = QrPairingCodec.decodeQrPayload(payload)
        assertNotNull(parsed)
        assertEquals(code, parsed?.sessionCode)
        assertFalse(parsed!!.hostName.contains("|"))

        // Reject unrelated QR codes & bad inputs
        assertNull(QrPairingCodec.decodeQrPayload("https://example.com"))
        assertNull(QrPairingCodec.decodeQrPayload(""))
        assertNull(QrPairingCodec.decodeQrPayload("TUNYDL:AB|TooShortCode"))
        assertNull(QrPairingCodec.decodeQrPayload("TUNYDL:ABCDE"))
        assertNull(QrPairingCodec.decodeQrPayload(null))

        // Host advertised name round trip
        val advertised = QrPairingCodec.formatHostAdvertisedName("Samsung S24", code)
        val (hostName, hostCode) = QrPairingCodec.parseHostAdvertisedName(advertised)
        assertEquals("Samsung S24", hostName)
        assertEquals(code, hostCode)

        // Plain host name without session code still parses safely
        val (plainName, plainCode) = QrPairingCodec.parseHostAdvertisedName("Old Phone")
        assertEquals("Old Phone", plainName)
        assertEquals("", plainCode)

        // Listener QR auth marker round trip
        val qrReq = QrPairingCodec.formatListenerRequestName("Ali's Phone", code)
        val (reqName, reqCode) = QrPairingCodec.parseListenerRequestName(qrReq)
        assertEquals("Ali's Phone", reqName)
        assertEquals(code, reqCode)

        // Manual listener request has null QR code
        val manualReq = QrPairingCodec.formatListenerRequestName("Sara", null)
        val (manualName, manualCode) = QrPairingCodec.parseListenerRequestName(manualReq)
        assertEquals("Sara", manualName)
        assertNull(manualCode)
    }
}
