package com.example.sync

import org.json.JSONObject
import kotlin.math.abs

enum class DualListenRole {
    NONE,
    HOST,
    LISTENER
}

enum class DualListenStatus {
    IDLE,
    HOSTING,
    SCANNING,
    CONNECTING,
    WAITING_APPROVAL,
    CONNECTED,
    ERROR
}

data class NearbyPeer(
    val endpointId: String,
    val name: String,
    val sessionCode: String = ""
)

data class PendingRequest(
    val endpointId: String,
    val name: String,
    val authDigits: String = ""
)

data class ConnectedListener(
    val endpointId: String,
    val name: String,
    val isReady: Boolean = false
)

data class DualListenUiState(
    val role: DualListenRole = DualListenRole.NONE,
    val status: DualListenStatus = DualListenStatus.IDLE,
    val deviceName: String = "",
    val hostName: String = "",
    val sessionCode: String = "",
    val qrPayload: String = "",
    val targetQrCode: String? = null,
    val discoveredHosts: List<NearbyPeer> = emptyList(),
    val pendingRequests: List<PendingRequest> = emptyList(),
    val connectedListeners: List<ConnectedListener> = emptyList(),
    val currentTrackTitle: String? = null,
    val currentTrackArtist: String? = null,
    val isHostPlaying: Boolean = false,
    val transferProgress: Float? = null, // 0f..1f while receiving track, null otherwise
    val errorMessage: String? = null
) {
    val isActive: Boolean
        get() = status == DualListenStatus.HOSTING ||
            status == DualListenStatus.CONNECTED ||
            status == DualListenStatus.WAITING_APPROVAL ||
            status == DualListenStatus.CONNECTING

    val isConnected: Boolean
        get() = (role == DualListenRole.HOST && connectedListeners.isNotEmpty()) ||
            (role == DualListenRole.LISTENER && status == DualListenStatus.CONNECTED)
}

sealed class SyncMessage {
    data class TrackMeta(
        val trackSeq: Long,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val fileExt: String,
        val fileSize: Long,
        val filePayloadId: Long,
        val positionMs: Long,
        val isPlaying: Boolean,
        val speed: Float,
        val sentAtHostMs: Long,
        val segmentBytes: Long = 0L,
        val streamMode: Boolean = false,
        val targetStartOffset: Long = 0L
    ) : SyncMessage()

    data class PlaybackUpdate(
        val trackSeq: Long,
        val action: String, // PLAY, PAUSE, SEEK, STOP, SPEED
        val positionMs: Long,
        val isPlaying: Boolean,
        val speed: Float,
        val sentAtHostMs: Long
    ) : SyncMessage()

    data class Ping(
        val pingId: Long,
        val clientSentMs: Long
    ) : SyncMessage()

    data class Pong(
        val pingId: Long,
        val clientSentMs: Long,
        val hostReceivedMs: Long
    ) : SyncMessage()

    data class ListenerReady(
        val trackSeq: Long
    ) : SyncMessage()

    data class Kick(
        val reason: String
    ) : SyncMessage()

    data class ChunkRequest(
        val trackSeq: Long,
        val byteOffset: Long
    ) : SyncMessage()
}

/**
 * Pure-Kotlin JSON wire codec for Dual Listen control packets.
 * Never throws on corrupt, truncated, or unexpected payloads.
 */
object DualListenCodec {
    const val TYPE_TRACK_META = "TRACK_META"
    const val TYPE_PLAYBACK = "PLAYBACK"
    const val TYPE_PING = "PING"
    const val TYPE_PONG = "PONG"
    const val TYPE_READY = "READY"
    const val TYPE_KICK = "KICK"
    const val TYPE_CHUNK_REQ = "CHUNK_REQ"

    const val ACTION_PLAY = "PLAY"
    const val ACTION_PAUSE = "PAUSE"
    const val ACTION_SEEK = "SEEK"
    const val ACTION_STOP = "STOP"
    const val ACTION_SPEED = "SPEED"

    private const val MAX_TEXT_LEN = 200
    private val VALID_ACTIONS = setOf(ACTION_PLAY, ACTION_PAUSE, ACTION_SEEK, ACTION_STOP, ACTION_SPEED)

    fun encode(message: SyncMessage): ByteArray {
        val json = JSONObject()
        when (message) {
            is SyncMessage.TrackMeta -> {
                json.put("t", TYPE_TRACK_META)
                json.put("seq", message.trackSeq)
                json.put("title", message.title.take(MAX_TEXT_LEN))
                json.put("artist", message.artist.take(MAX_TEXT_LEN))
                json.put("dur", message.durationMs.coerceAtLeast(0L))
                json.put("ext", sanitizeExtension(message.fileExt))
                json.put("size", message.fileSize.coerceAtLeast(0L))
                json.put("pid", message.filePayloadId)
                json.put("pos", message.positionMs.coerceAtLeast(0L))
                json.put("play", message.isPlaying)
                json.put("spd", message.speed.coerceIn(0.5f, 4.0f).toDouble())
                json.put("ts", message.sentAtHostMs)
                if (message.streamMode) {
                    json.put("sm", true)
                    json.put("seg", message.segmentBytes.coerceAtLeast(0L))
                    json.put("tso", message.targetStartOffset.coerceAtLeast(0L))
                }
            }
            is SyncMessage.PlaybackUpdate -> {
                json.put("t", TYPE_PLAYBACK)
                json.put("seq", message.trackSeq)
                json.put("act", if (message.action in VALID_ACTIONS) message.action else ACTION_PAUSE)
                json.put("pos", message.positionMs.coerceAtLeast(0L))
                json.put("play", message.isPlaying)
                json.put("spd", message.speed.coerceIn(0.5f, 4.0f).toDouble())
                json.put("ts", message.sentAtHostMs)
            }
            is SyncMessage.Ping -> {
                json.put("t", TYPE_PING)
                json.put("id", message.pingId)
                json.put("cts", message.clientSentMs)
            }
            is SyncMessage.Pong -> {
                json.put("t", TYPE_PONG)
                json.put("id", message.pingId)
                json.put("cts", message.clientSentMs)
                json.put("hts", message.hostReceivedMs)
            }
            is SyncMessage.ListenerReady -> {
                json.put("t", TYPE_READY)
                json.put("seq", message.trackSeq)
            }
            is SyncMessage.Kick -> {
                json.put("t", TYPE_KICK)
                json.put("r", message.reason.take(MAX_TEXT_LEN))
            }
            is SyncMessage.ChunkRequest -> {
                json.put("t", TYPE_CHUNK_REQ)
                json.put("seq", message.trackSeq.coerceAtLeast(0L))
                json.put("off", message.byteOffset.coerceAtLeast(0L))
            }
        }
        return json.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): SyncMessage? {
        if (bytes.isEmpty() || bytes.size > 16_384) return null
        return try {
            val json = JSONObject(String(bytes, Charsets.UTF_8))
            when (json.optString("t", "")) {
                TYPE_TRACK_META -> {
                    val seq = json.optLong("seq", -1L)
                    if (seq < 0L) return null
                    SyncMessage.TrackMeta(
                        trackSeq = seq,
                        title = json.optString("title", "Song").ifBlank { "Song" }.take(MAX_TEXT_LEN),
                        artist = json.optString("artist", "Host").take(MAX_TEXT_LEN),
                        durationMs = json.optLong("dur", 0L).coerceAtLeast(0L),
                        fileExt = sanitizeExtension(json.optString("ext", "mp3")),
                        fileSize = json.optLong("size", 0L).coerceAtLeast(0L),
                        filePayloadId = json.optLong("pid", 0L),
                        positionMs = json.optLong("pos", 0L).coerceAtLeast(0L),
                        isPlaying = json.optBoolean("play", false),
                        speed = json.optDouble("spd", 1.0).toFloat().coerceIn(0.5f, 4.0f),
                        sentAtHostMs = json.optLong("ts", 0L),
                        segmentBytes = json.optLong("seg", 0L).coerceAtLeast(0L),
                        streamMode = json.optBoolean("sm", false),
                        targetStartOffset = json.optLong("tso", 0L).coerceAtLeast(0L)
                    )
                }
                TYPE_PLAYBACK -> {
                    val seq = json.optLong("seq", -1L)
                    val act = json.optString("act", "")
                    if (seq < 0L || act !in VALID_ACTIONS) return null
                    SyncMessage.PlaybackUpdate(
                        trackSeq = seq,
                        action = act,
                        positionMs = json.optLong("pos", 0L).coerceAtLeast(0L),
                        isPlaying = json.optBoolean("play", false),
                        speed = json.optDouble("spd", 1.0).toFloat().coerceIn(0.5f, 4.0f),
                        sentAtHostMs = json.optLong("ts", 0L)
                    )
                }
                TYPE_PING -> {
                    val id = json.optLong("id", -1L)
                    if (id < 0L) return null
                    SyncMessage.Ping(
                        pingId = id,
                        clientSentMs = json.optLong("cts", 0L)
                    )
                }
                TYPE_PONG -> {
                    val id = json.optLong("id", -1L)
                    if (id < 0L) return null
                    SyncMessage.Pong(
                        pingId = id,
                        clientSentMs = json.optLong("cts", 0L),
                        hostReceivedMs = json.optLong("hts", 0L)
                    )
                }
                TYPE_READY -> {
                    val seq = json.optLong("seq", -1L)
                    if (seq < 0L) return null
                    SyncMessage.ListenerReady(trackSeq = seq)
                }
                TYPE_KICK -> SyncMessage.Kick(
                    reason = json.optString("r", "Disconnected").take(MAX_TEXT_LEN)
                )
                TYPE_CHUNK_REQ -> {
                    val seq = json.optLong("seq", -1L)
                    val off = json.optLong("off", -1L)
                    if (seq < 0L || off < 0L) return null
                    SyncMessage.ChunkRequest(trackSeq = seq, byteOffset = off)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun sanitizeExtension(ext: String): String {
        val cleaned = ext.lowercase().trim().trimStart('.').filter { it.isLetterOrDigit() }.take(8)
        return if (cleaned.isEmpty()) "mp3" else cleaned
    }
}

/**
 * NTP-style rolling clock-offset estimator between Host and Listener clocks.
 * Keeps the lowest-RTT samples so Wi-Fi jitter spikes never throw off playback sync.
 */
class ClockSyncEstimator(private val maxSamples: Int = 8) {
    private data class Sample(val offsetMs: Long, val rttMs: Long)

    private val samples = ArrayDeque<Sample>()
    var estimatedOffsetMs: Long = 0L // hostMs ≈ clientMs + estimatedOffsetMs
        private set

    fun recordPong(clientSentMs: Long, hostReceivedMs: Long, clientReceivedMs: Long) {
        val rtt = (clientReceivedMs - clientSentMs).coerceAtLeast(0L)
        if (rtt > 5_000L) return // ignore bogus timeout/sleep spikes
        val midpoint = clientSentMs + (rtt / 2L)
        val offset = hostReceivedMs - midpoint

        if (samples.size >= maxSamples) {
            samples.removeFirst()
        }
        samples.addLast(Sample(offsetMs = offset, rttMs = rtt))

        // Take median offset of the cleanest (lowest-RTT) half of samples
        val bestHalf = samples.sortedBy { it.rttMs }.take(((samples.size + 1) / 2).coerceAtLeast(1))
        val sortedOffsets = bestHalf.map { it.offsetMs }.sorted()
        estimatedOffsetMs = sortedOffsets[sortedOffsets.size / 2]
    }

    fun hostNowMs(clientNowMs: Long): Long = clientNowMs + estimatedOffsetMs

    fun reset() {
        samples.clear()
        estimatedOffsetMs = 0L
    }
}

/**
 * Decides how a Listener corrects playback drift against the Host.
 */
object SyncDriftController {
    const val IN_SYNC_THRESHOLD_MS = 70L
    const val IN_SYNC_EXIT_MS = 85L
    const val IN_SYNC_RELEASE_MS = 35L
    const val HARD_SEEK_THRESHOLD_MS = 380L
    const val EXTREME_SEEK_THRESHOLD_MS = 1_200L

    sealed class Action {
        data object InSync : Action()
        data class MicroAdjust(val multiplier: Float) : Action()
        data class HardSeek(val targetPositionMs: Long) : Action()
    }

    fun computeExpectedHostPosition(
        reportedPositionMs: Long,
        sentAtHostMs: Long,
        currentHostNowMs: Long,
        isPlaying: Boolean,
        speed: Float,
        durationMs: Long
    ): Long {
        if (!isPlaying || sentAtHostMs <= 0L) {
            return clampPosition(reportedPositionMs, durationMs)
        }
        val elapsedMs = (currentHostNowMs - sentAtHostMs).coerceIn(0L, 15_000L)
        val projected = reportedPositionMs + (elapsedMs * speed.coerceIn(0.5f, 4.0f)).toLong()
        return clampPosition(projected, durationMs)
    }

    fun evaluate(localPositionMs: Long, expectedHostPositionMs: Long, isPlaying: Boolean): Action {
        if (!isPlaying) {
            return if (abs(localPositionMs - expectedHostPositionMs) > 150L) {
                Action.HardSeek(expectedHostPositionMs.coerceAtLeast(0L))
            } else {
                Action.InSync
            }
        }
        val diff = expectedHostPositionMs - localPositionMs // positive => listener is behind
        val absDiff = abs(diff)
        return when {
            absDiff <= IN_SYNC_THRESHOLD_MS -> Action.InSync
            absDiff >= HARD_SEEK_THRESHOLD_MS -> Action.HardSeek(expectedHostPositionMs.coerceAtLeast(0L))
            else -> Action.MicroAdjust(computeSmoothMultiplier(diff))
        }
    }

    internal fun computeSmoothMultiplier(diffMs: Long): Float {
        // Gentle proportional rate tweak (0.8% .. 2.2%) instead of abrupt 3.5% jumps.
        val magnitude = (abs(diffMs).toFloat() / 320f).coerceIn(0f, 1f)
        val delta = 0.008f + (0.014f * magnitude)
        return if (diffMs > 0L) 1.0f + delta else 1.0f - delta
    }

    private fun clampPosition(posMs: Long, durationMs: Long): Long {
        val safePos = posMs.coerceAtLeast(0L)
        return if (durationMs > 0L) safePos.coerceAtMost(durationMs) else safePos
    }
}

/**
 * Stateful listener-side drift filter adding hysteresis and hard-seek debouncing
 * so transient Wi-Fi/BT jitter spikes never cause audible seeks or speed oscillation.
 */
class SyncDriftFilter {
    private var isAdjusting: Boolean = false
    private var consecutiveLargeDrift: Int = 0

    fun evaluateSmoothed(
        localPositionMs: Long,
        expectedHostPositionMs: Long,
        isPlaying: Boolean
    ): SyncDriftController.Action {
        if (!isPlaying) {
            isAdjusting = false
            consecutiveLargeDrift = 0
            return SyncDriftController.evaluate(localPositionMs, expectedHostPositionMs, isPlaying = false)
        }

        val diff = expectedHostPositionMs - localPositionMs
        val absDiff = abs(diff)

        // Immediate hard seek only for genuinely huge jumps (e.g., missed host seek/stall).
        if (absDiff >= SyncDriftController.EXTREME_SEEK_THRESHOLD_MS) {
            reset()
            return SyncDriftController.Action.HardSeek(expectedHostPositionMs.coerceAtLeast(0L))
        }

        // Require 2 consecutive large-drift samples before issuing a mid-song hard seek.
        if (absDiff >= SyncDriftController.HARD_SEEK_THRESHOLD_MS) {
            consecutiveLargeDrift += 1
            if (consecutiveLargeDrift >= 2) {
                reset()
                return SyncDriftController.Action.HardSeek(expectedHostPositionMs.coerceAtLeast(0L))
            }
            isAdjusting = true
            return SyncDriftController.Action.MicroAdjust(SyncDriftController.computeSmoothMultiplier(diff))
        }

        consecutiveLargeDrift = 0
        val threshold = if (isAdjusting) {
            SyncDriftController.IN_SYNC_RELEASE_MS
        } else {
            SyncDriftController.IN_SYNC_EXIT_MS
        }
        return if (absDiff <= threshold) {
            isAdjusting = false
            SyncDriftController.Action.InSync
        } else {
            isAdjusting = true
            SyncDriftController.Action.MicroAdjust(SyncDriftController.computeSmoothMultiplier(diff))
        }
    }

    fun reset() {
        isAdjusting = false
        consecutiveLargeDrift = 0
    }
}

/**
 * Guards against stale or out-of-order track metadata/file payloads during rapid skipping.
 */
class TrackSequenceGuard {
    var latestSeq: Long = 0L
        private set

    fun nextHostSeq(): Long {
        latestSeq += 1L
        return latestSeq
    }

    fun acceptIncoming(seq: Long): Boolean {
        if (seq < latestSeq) return false
        latestSeq = seq
        return true
    }

    fun isCurrent(seq: Long): Boolean = seq == latestSeq

    fun reset() {
        latestSeq = 0L
    }
}

/**
 * Manages a safe ceiling on simultaneous listeners (Nearby P2P_STAR optimal fan-out).
 */
object DualListenPolicy {
    const val MAX_LISTENERS = 6

    fun canAcceptListener(currentConnected: Int): Boolean = currentConnected < MAX_LISTENERS

    fun safeCacheFileName(trackSeq: Long, ext: String): String {
        val cleanExt = DualListenCodec.sanitizeExtension(ext)
        val safeSeq = trackSeq.coerceAtLeast(0L)
        return "dl_track_${safeSeq}.$cleanExt"
    }

    fun trimPeerName(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
            .replace("\n", " ")
            .replace("|", " ")
            .take(28)
        return cleaned.ifBlank { "Friend" }
    }
}

data class QrPairingInfo(
    val hostName: String,
    val sessionCode: String
)

/**
 * Compact, human-safe QR pairing helper for direct Nearby Connections auto-connect.
 * Format: `tunymusic://dl?h=<url-safe name>&c=<4-6 char code>`
 */
object QrPairingCodec {
    private const val PREFIX = "TUNYDL:"
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val QR_AUTH_MARKER = "QR:"
    private val secureRandom = java.security.SecureRandom()

    fun generateSessionCode(length: Int = 5): String {
        val safeLen = length.coerceIn(4, 8)
        return buildString(safeLen) {
            repeat(safeLen) {
                val idx = secureRandom.nextInt(CODE_ALPHABET.length)
                append(CODE_ALPHABET[idx])
            }
        }
    }

    fun encodeQrPayload(hostName: String, sessionCode: String): String {
        val cleanName = DualListenPolicy.trimPeerName(hostName).replace(":", " ").take(24)
        val cleanCode = sanitizeCode(sessionCode)
        return "$PREFIX$cleanCode|$cleanName"
    }

    fun decodeQrPayload(raw: String?): QrPairingInfo? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (!trimmed.startsWith(PREFIX, ignoreCase = true)) return null
        val body = trimmed.substring(PREFIX.length)
        val sepIdx = body.indexOf('|')
        if (sepIdx <= 0) return null
        val code = sanitizeCode(body.substring(0, sepIdx))
        if (code.length < 4) return null
        val name = DualListenPolicy.trimPeerName(body.substring(sepIdx + 1))
        return QrPairingInfo(hostName = name, sessionCode = code)
    }

    fun formatHostAdvertisedName(hostName: String, sessionCode: String): String {
        val cleanName = DualListenPolicy.trimPeerName(hostName).take(22)
        return "$cleanName|${sanitizeCode(sessionCode)}"
    }

    fun parseHostAdvertisedName(raw: String?): Pair<String, String> {
        val safe = raw?.trim().orEmpty()
        val idx = safe.lastIndexOf('|')
        if (idx <= 0 || idx == safe.lastIndex) {
            return DualListenPolicy.trimPeerName(safe) to ""
        }
        val name = DualListenPolicy.trimPeerName(safe.substring(0, idx))
        val code = sanitizeCode(safe.substring(idx + 1))
        return name to code
    }

    fun formatListenerRequestName(listenerName: String, matchedCode: String?): String {
        val cleanName = DualListenPolicy.trimPeerName(listenerName).take(20)
        return if (!matchedCode.isNullOrBlank()) {
            "$cleanName|$QR_AUTH_MARKER${sanitizeCode(matchedCode)}"
        } else {
            cleanName
        }
    }

    fun parseListenerRequestName(raw: String?): Pair<String, String?> {
        val safe = raw?.trim().orEmpty()
        val idx = safe.lastIndexOf("|$QR_AUTH_MARKER")
        if (idx <= 0) {
            return DualListenPolicy.trimPeerName(safe) to null
        }
        val name = DualListenPolicy.trimPeerName(safe.substring(0, idx))
        val code = sanitizeCode(safe.substring(idx + 1 + QR_AUTH_MARKER.length))
        return name to code.takeIf { it.length >= 4 }
    }

    fun sanitizeCode(raw: String): String {
        return raw.uppercase().filter { it.isLetterOrDigit() }.take(8)
    }
}
