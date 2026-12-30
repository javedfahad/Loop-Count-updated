package com.example.sync

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.example.model.AudioTrack
import com.example.playback.AudioPlayerManager
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Offline Dual Listen powered by Google Nearby Connections (P2P_STAR).
 *
 * Host taps Host -> shows QR code & advertises nearby automatically.
 * Listener taps Join or Scan QR -> connects directly over Nearby Connections
 * with no hotspot switch, no Wi-Fi Settings, and no internet needed.
 */
class DualListenManager(
    private val context: Context,
    private val playerManager: AudioPlayerManager
) {
    companion object {
        private const val TAG = "DualListen"
        const val SERVICE_ID = "com.aistudio.tunymusic.kxmptz.DUAL_LISTEN_V2"
        private val STRATEGY = Strategy.P2P_STAR
        private const val CACHE_DIR_NAME = "dual_listen"
        private const val CHUNK_FLUSH_INTERVAL_MS = 60L
        private const val POST_START_SETTLE_MS = 1_200L
        private const val MAX_PENDING_CHUNK_PACKETS = 256
        private const val MAX_PENDING_REQUESTS = 12
        private const val CHUNK_REQUEST_COOLDOWN_MS = 350L
        private const val PING_COOLDOWN_MS = 500L

        fun requiredPermissions(): Array<String> = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
            else -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }

        fun hasRequiredPermissions(context: Context): Boolean {
            return requiredPermissions().all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        }

        fun hasBluetoothHardware(context: Context): Boolean {
            return try {
                val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                btManager?.adapter != null
            } catch (_: Exception) {
                false
            }
        }

        fun isBluetoothEnabled(context: Context): Boolean {
            return try {
                val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val adapter = btManager?.adapter ?: return false
                adapter.isEnabled
            } catch (_: SecurityException) {
                true
            } catch (_: Exception) {
                true
            }
        }

        fun isWifiEnabled(context: Context): Boolean {
            return try {
                val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                wifiManager?.isWifiEnabled ?: true
            } catch (_: Exception) {
                true
            }
        }

        private fun isLocationEnabled(context: Context): Boolean {
            return try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
                    ?: return true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    lm.isLocationEnabled
                } else {
                    @Suppress("DEPRECATION")
                    lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                        lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
                }
            } catch (_: Exception) {
                true
            }
        }
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connectionsClient: ConnectionsClient by lazy {
        Nearby.getConnectionsClient(appContext)
    }

    private val _uiState = MutableStateFlow(
        DualListenUiState(deviceName = buildDeviceName())
    )
    val uiState: StateFlow<DualListenUiState> = _uiState.asStateFlow()

    private val clockEstimator = ClockSyncEstimator()
    private val driftFilter = SyncDriftFilter()
    private val seqGuard = TrackSequenceGuard()
    private val pingCounter = AtomicLong(0L)

    // Host tracking
    private var hostCurrentTrack: AudioTrack? = null
    private var hostCurrentSeq: Long = 0L
    private var hostHeartbeatJob: Job? = null
    private var hostStreamJob: Job? = null
    private var hostStreamPlanner: SegmentStreamPlanner? = null
    private var pendingHostKickDisconnectJob: Job? = null
    private val openHostPfds = ConcurrentHashMap<Long, ParcelFileDescriptor>()
    private val pendingHostFileEndpoints = ConcurrentHashMap<Long, MutableSet<String>>()
    private val lastChunkRequestByEndpoint = ConcurrentHashMap<String, Long>()
    private val lastPingByEndpoint = ConcurrentHashMap<String, Long>()

    // Listener tracking & off-main-thread chunk jitter-buffer pipeline
    private val streamStateLock = Any()
    private val chunkIntakeChannel = Channel<ByteArray>(
        capacity = MAX_PENDING_CHUNK_PACKETS,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private var chunkProcessorJob: Job? = null
    @Volatile private var connectedHostEndpointId: String? = null
    private var listenerPingJob: Job? = null
    private val pendingMetaByPayloadId = ConcurrentHashMap<Long, SyncMessage.TrackMeta>()
    private val completedFileByPayloadId = ConcurrentHashMap<Long, Payload>()
    private val completedFileIds = ConcurrentHashMap.newKeySet<Long>()
    @Volatile private var activeMeta: SyncMessage.TrackMeta? = null
    @Volatile private var activeTrackSeq: Long = 0L
    @Volatile private var activeLocalAudioFile: File? = null
    @Volatile private var activeChunkBuffer: ChunkStreamBuffer? = null
    @Volatile private var activeJitterBuffer: AdaptiveJitterBuffer? = null
    @Volatile private var lastPlaybackUpdate: SyncMessage.PlaybackUpdate? = null
    @Volatile private var isLocalStreamPrepared: Boolean = false
    @Volatile private var streamStartedAtMs: Long = 0L
    private var lastProgressEmitMs: Long = 0L
    private var lastProgressEmitValue: Float = -1f
    private var targetHostEndpointOnConnect: String? = null

    private val dualListenCacheDir: File
        get() = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }

    init {
        // Hook playback events from the host's AudioPlayerManager
        playerManager.onSyncEvent = { event, positionMs, track ->
            handleLocalPlayerEvent(event, positionMs, track)
        }
        // Clean stale temp files from any prior interrupted session
        scope.launch(Dispatchers.IO) { clearCacheFiles() }
        // Start background chunk decode + adaptive jitter buffer + disk write worker
        startChunkProcessor()
    }

    private fun buildDeviceName(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return DualListenPolicy.trimPeerName(
            if (model.isNotBlank()) model else "Android Phone"
        )
    }

    private var activeSessionCode: String = ""
    private var pendingQrTargetCode: String? = null
    private var pendingQrTargetName: String? = null

    private fun isPlayServicesReady(): Boolean {
        val code = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
        return code == ConnectionResult.SUCCESS
    }

    // -------------------------------------------------------------------------
    // Public Actions
    // -------------------------------------------------------------------------

    fun reportPermissionDenied() {
        _uiState.update {
            it.copy(
                errorMessage = "Please allow Nearby access so phones can find each other."
            )
        }
    }

    private enum class RadioState {
        READY,
        NO_BLUETOOTH_HARDWARE,
        BLUETOOTH_OFF,
        WIFI_OFF
    }

    private fun checkRadioState(): RadioState {
        if (!hasBluetoothHardware(appContext)) return RadioState.NO_BLUETOOTH_HARDWARE
        if (!isBluetoothEnabled(appContext)) return RadioState.BLUETOOTH_OFF
        if (!isWifiEnabled(appContext)) return RadioState.WIFI_OFF
        return RadioState.READY
    }

    private fun radioErrorMessage(state: RadioState): String = when (state) {
        RadioState.NO_BLUETOOTH_HARDWARE ->
            "Bluetooth isn't available on this device. Dual Listen works on real phones with Bluetooth & Wi-Fi."
        RadioState.BLUETOOTH_OFF ->
            "Please turn on Bluetooth & Wi-Fi to connect nearby."
        RadioState.WIFI_OFF ->
            "Please turn on Wi-Fi & Bluetooth to connect nearby."
        RadioState.READY ->
            "Please turn on Bluetooth & Wi-Fi to connect nearby."
    }

    private fun failRadioUnavailable(state: RadioState) {
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = null
        _uiState.update {
            it.copy(
                status = DualListenStatus.ERROR,
                errorMessage = radioErrorMessage(state)
            )
        }
    }

    fun startHosting() {
        if (!hasRequiredPermissions(appContext)) {
            reportPermissionDenied()
            return
        }
        if (!isPlayServicesReady()) {
            _uiState.update {
                it.copy(
                    status = DualListenStatus.ERROR,
                    errorMessage = "Google Play Services is needed to connect nearby."
                )
            }
            return
        }
        val radioState = checkRadioState()
        if (radioState != RadioState.READY) {
            Log.w(TAG, "startHosting skipped: radio state=$radioState")
            failRadioUnavailable(radioState)
            return
        }

        stopAllInternal(keepError = false)
        val deviceName = buildDeviceName()
        val sessionCode = QrPairingCodec.generateSessionCode(5)
        activeSessionCode = sessionCode
        val qrPayload = QrPairingCodec.encodeQrPayload(deviceName, sessionCode)

        seqGuard.reset()
        hostCurrentSeq = 0L
        hostCurrentTrack = playerManager.state.value.currentTrack

        _uiState.value = DualListenUiState(
            role = DualListenRole.HOST,
            status = DualListenStatus.HOSTING,
            deviceName = deviceName,
            sessionCode = sessionCode,
            qrPayload = qrPayload,
            currentTrackTitle = hostCurrentTrack?.displayTitle,
            currentTrackArtist = hostCurrentTrack?.displayArtist,
            isHostPlaying = playerManager.state.value.isPlaying
        )

        val advertisedName = QrPairingCodec.formatHostAdvertisedName(deviceName, sessionCode)
        attemptStartAdvertising(advertisedName, sessionCode, allowRetry = true)
        startHostHeartbeat()
    }

    private fun attemptStartAdvertising(
        advertisedName: String,
        sessionCode: String,
        allowRetry: Boolean
    ) {
        val options = AdvertisingOptions.Builder()
            .setStrategy(STRATEGY)
            .build()

        connectionsClient.startAdvertising(
            advertisedName,
            SERVICE_ID,
            connectionLifecycleCallback,
            options
        ).addOnFailureListener { e ->
            // Ignore stale callbacks from a cancelled session
            if (activeSessionCode != sessionCode || _uiState.value.role != DualListenRole.HOST) {
                return@addOnFailureListener
            }
            val statusCode = (e as? ApiException)?.statusCode
            if (statusCode == ConnectionsStatusCodes.STATUS_RADIO_ERROR && allowRetry && checkRadioState() == RadioState.READY) {
                Log.w(TAG, "startAdvertising hit transient radio error (8007); retrying once")
                scope.launch {
                    delay(300L)
                    if (activeSessionCode == sessionCode && _uiState.value.role == DualListenRole.HOST) {
                        attemptStartAdvertising(advertisedName, sessionCode, allowRetry = false)
                    }
                }
                return@addOnFailureListener
            }

            hostHeartbeatJob?.cancel()
            hostHeartbeatJob = null
            if (statusCode == ConnectionsStatusCodes.STATUS_RADIO_ERROR) {
                Log.w(TAG, "startAdvertising unavailable: radio off or unsupported (8007)")
            } else {
                Log.w(TAG, "startAdvertising failed: ${e.message}")
            }
            _uiState.update {
                it.copy(
                    status = DualListenStatus.ERROR,
                    errorMessage = friendlyError(e, "Could not start hosting. Check Bluetooth & Wi-Fi.")
                )
            }
        }
    }

    fun startScanning() {
        if (!hasRequiredPermissions(appContext)) {
            reportPermissionDenied()
            return
        }
        if (!isPlayServicesReady()) {
            _uiState.update {
                it.copy(
                    status = DualListenStatus.ERROR,
                    errorMessage = "Google Play Services is needed to connect nearby."
                )
            }
            return
        }
        val radioState = checkRadioState()
        if (radioState != RadioState.READY) {
            Log.w(TAG, "startScanning skipped: radio state=$radioState")
            failRadioUnavailable(radioState)
            return
        }

        stopAllInternal(keepError = false)
        val deviceName = buildDeviceName()
        clockEstimator.reset()
        seqGuard.reset()

        _uiState.value = DualListenUiState(
            role = DualListenRole.LISTENER,
            status = DualListenStatus.SCANNING,
            deviceName = deviceName
        )

        attemptStartDiscovery(allowRetry = true)
    }

    private fun attemptStartDiscovery(allowRetry: Boolean) {
        val options = DiscoveryOptions.Builder()
            .setStrategy(STRATEGY)
            .build()

        connectionsClient.startDiscovery(
            SERVICE_ID,
            discoveryCallback,
            options
        ).addOnFailureListener { e ->
            if (_uiState.value.role != DualListenRole.LISTENER) {
                return@addOnFailureListener
            }
            val statusCode = (e as? ApiException)?.statusCode
            if (statusCode == ConnectionsStatusCodes.STATUS_RADIO_ERROR && allowRetry && checkRadioState() == RadioState.READY) {
                Log.w(TAG, "startDiscovery hit transient radio error (8007); retrying once")
                scope.launch {
                    delay(300L)
                    if (_uiState.value.role == DualListenRole.LISTENER) {
                        attemptStartDiscovery(allowRetry = false)
                    }
                }
                return@addOnFailureListener
            }

            if (statusCode == ConnectionsStatusCodes.STATUS_RADIO_ERROR) {
                Log.w(TAG, "startDiscovery unavailable: radio off or unsupported (8007)")
            } else {
                Log.w(TAG, "startDiscovery failed: ${e.message}")
            }
            _uiState.update {
                it.copy(
                    status = DualListenStatus.ERROR,
                    errorMessage = friendlyError(e, "Could not search nearby. Check Bluetooth & Wi-Fi.")
                )
            }
        }
    }

    /**
     * Scans a Host's Dual Listen QR code and automatically finds + connects directly
     * to that host over Nearby Connections without manual hotspot or Wi-Fi setup.
     */
    fun joinByQrCode(rawQr: String): Boolean {
        val parsed = QrPairingCodec.decodeQrPayload(rawQr)
        if (parsed == null) {
            _uiState.update {
                it.copy(errorMessage = "That QR code isn't from Tuny Music Dual Listen.")
            }
            return false
        }
        if (!hasRequiredPermissions(appContext)) {
            reportPermissionDenied()
            return false
        }
        if (!isPlayServicesReady()) {
            _uiState.update {
                it.copy(errorMessage = "Google Play Services is needed to connect nearby.")
            }
            return false
        }

        pendingQrTargetCode = parsed.sessionCode
        pendingQrTargetName = parsed.hostName

        // If already scanning and the host is already discovered, connect immediately!
        val currentState = _uiState.value
        val existingMatch = currentState.discoveredHosts.find {
            it.sessionCode.equals(parsed.sessionCode, ignoreCase = true)
        }
        if (currentState.role == DualListenRole.LISTENER && existingMatch != null) {
            _uiState.update {
                it.copy(
                    targetQrCode = parsed.sessionCode,
                    hostName = parsed.hostName,
                    errorMessage = null
                )
            }
            connectToHost(existingMatch, qrSessionCode = parsed.sessionCode)
            return true
        }

        // Start fresh discovery filtered to auto-connect on matching QR code
        val needStartDiscovery = currentState.role != DualListenRole.LISTENER ||
            currentState.status != DualListenStatus.SCANNING
        if (needStartDiscovery) {
            val radioState = checkRadioState()
            if (radioState != RadioState.READY) {
                Log.w(TAG, "joinByQrCode skipped: radio state=$radioState")
                failRadioUnavailable(radioState)
                return false
            }
            stopAllInternal(keepError = false)
            pendingQrTargetCode = parsed.sessionCode
            pendingQrTargetName = parsed.hostName
            clockEstimator.reset()
            seqGuard.reset()
            _uiState.value = DualListenUiState(
                role = DualListenRole.LISTENER,
                status = DualListenStatus.SCANNING,
                deviceName = buildDeviceName(),
                hostName = parsed.hostName,
                targetQrCode = parsed.sessionCode
            )
            attemptStartDiscovery(allowRetry = true)
        } else {
            _uiState.update {
                it.copy(
                    targetQrCode = parsed.sessionCode,
                    hostName = parsed.hostName,
                    errorMessage = null
                )
            }
        }
        return true
    }

    fun connectToHost(peer: NearbyPeer, qrSessionCode: String? = null) {
        if (_uiState.value.role != DualListenRole.LISTENER) return
        targetHostEndpointOnConnect = peer.endpointId
        val matchedCode = qrSessionCode ?: pendingQrTargetCode?.takeIf {
            it.equals(peer.sessionCode, ignoreCase = true)
        }
        _uiState.update {
            it.copy(
                status = DualListenStatus.CONNECTING,
                hostName = peer.name,
                errorMessage = null
            )
        }
        connectionsClient.stopDiscovery()
        val requestName = QrPairingCodec.formatListenerRequestName(
            _uiState.value.deviceName.ifBlank { buildDeviceName() },
            matchedCode
        )
        connectionsClient.requestConnection(
            requestName,
            peer.endpointId,
            connectionLifecycleCallback
        ).addOnFailureListener { e ->
            Log.e(TAG, "requestConnection failed", e)
            targetHostEndpointOnConnect = null
            _uiState.update {
                it.copy(
                    status = DualListenStatus.SCANNING,
                    hostName = "",
                    targetQrCode = null,
                    errorMessage = friendlyError(e, "Could not connect to ${peer.name}. Try again.")
                )
            }
            // Resume scanning automatically
            val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
            connectionsClient.startDiscovery(SERVICE_ID, discoveryCallback, options)
        }
    }

    fun acceptPendingRequest(endpointId: String) {
        val state = _uiState.value
        if (state.role != DualListenRole.HOST) return
        if (!DualListenPolicy.canAcceptListener(state.connectedListeners.size)) {
            declinePendingRequest(endpointId)
            _uiState.update { it.copy(errorMessage = "Max 6 listeners reached") }
            return
        }
        connectionsClient.acceptConnection(endpointId, payloadCallback)
            .addOnFailureListener { e ->
                Log.e(TAG, "acceptConnection failed", e)
                removePendingRequest(endpointId)
            }
    }

    fun declinePendingRequest(endpointId: String) {
        connectionsClient.rejectConnection(endpointId)
        removePendingRequest(endpointId)
    }

    fun kickListener(endpointId: String) {
        if (_uiState.value.role != DualListenRole.HOST) return
        sendMessage(endpointId, SyncMessage.Kick("Removed by host"))
        scope.launch {
            delay(150L)
            connectionsClient.disconnectFromEndpoint(endpointId)
            onEndpointDisconnected(endpointId)
        }
    }

    fun stop() {
        val state = _uiState.value
        val wasHost = state.role == DualListenRole.HOST
        val wasListener = state.role == DualListenRole.LISTENER
        val listenersToNotify = if (wasHost) state.connectedListeners.map { it.endpointId } else emptyList()
        if (listenersToNotify.isNotEmpty()) {
            try {
                connectionsClient.sendPayload(
                    listenersToNotify,
                    Payload.fromBytes(DualListenCodec.encode(SyncMessage.Kick("Host ended the session")))
                )
            } catch (_: Exception) {}
            stopAllInternal(keepError = false, delayEndpointDisconnectMs = 150L)
        } else {
            stopAllInternal(keepError = false)
        }
        if (wasListener) {
            clearListenerStreamPlayback()
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // -------------------------------------------------------------------------
    // Nearby Discovery & Lifecycle Callbacks
    // -------------------------------------------------------------------------

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (_uiState.value.role != DualListenRole.LISTENER) return
            val (displayName, sessionCode) = QrPairingCodec.parseHostAdvertisedName(info.endpointName)
            val peer = NearbyPeer(endpointId, displayName, sessionCode)
            _uiState.update { state ->
                val updated = state.discoveredHosts
                    .filterNot { it.endpointId == endpointId } + peer
                state.copy(discoveredHosts = updated)
            }
            // Direct QR auto-connect: immediately link if this host matches the scanned QR code!
            val targetCode = pendingQrTargetCode
            if (!targetCode.isNullOrBlank() &&
                _uiState.value.status == DualListenStatus.SCANNING &&
                sessionCode.equals(targetCode, ignoreCase = true)
            ) {
                connectToHost(peer, qrSessionCode = targetCode)
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _uiState.update { state ->
                state.copy(discoveredHosts = state.discoveredHosts.filterNot { it.endpointId == endpointId })
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val state = _uiState.value

            if (state.role == DualListenRole.HOST) {
                val (listenerName, qrCodeFromListener) = QrPairingCodec.parseListenerRequestName(info.endpointName)
                if (!DualListenPolicy.canAcceptListener(state.connectedListeners.size) ||
                    (state.pendingRequests.size >= MAX_PENDING_REQUESTS && state.pendingRequests.none { it.endpointId == endpointId })
                ) {
                    connectionsClient.rejectConnection(endpointId)
                    return
                }
                val req = PendingRequest(
                    endpointId = endpointId,
                    name = listenerName,
                    authDigits = info.authenticationDigits
                )
                _uiState.update { s ->
                    val list = s.pendingRequests.filterNot { it.endpointId == endpointId } + req
                    s.copy(pendingRequests = list, errorMessage = null)
                }
                // Auto-accept when listener scanned this host's exact QR code!
                if (activeSessionCode.isNotBlank() &&
                    !qrCodeFromListener.isNullOrBlank() &&
                    qrCodeFromListener.equals(activeSessionCode, ignoreCase = true)
                ) {
                    connectionsClient.acceptConnection(endpointId, payloadCallback)
                        .addOnFailureListener { e ->
                            Log.e(TAG, "Auto-accept QR connection failed", e)
                            removePendingRequest(endpointId)
                        }
                }
            } else if (state.role == DualListenRole.LISTENER) {
                val (hostDisplayName, _) = QrPairingCodec.parseHostAdvertisedName(info.endpointName)
                _uiState.update {
                    it.copy(
                        status = DualListenStatus.WAITING_APPROVAL,
                        hostName = hostDisplayName,
                        errorMessage = null
                    )
                }
                connectionsClient.acceptConnection(endpointId, payloadCallback)
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Listener acceptConnection failed", e)
                        _uiState.update {
                            it.copy(
                                status = DualListenStatus.SCANNING,
                                hostName = "",
                                targetQrCode = null,
                                errorMessage = friendlyError(e, "Connection failed. Please try again.")
                            )
                        }
                    }
            } else {
                connectionsClient.rejectConnection(endpointId)
            }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            val state = _uiState.value
            val statusCode = resolution.status.statusCode

            if (statusCode == ConnectionsStatusCodes.STATUS_OK) {
                if (state.role == DualListenRole.HOST) {
                    val req = state.pendingRequests.find { it.endpointId == endpointId }
                    val name = req?.name ?: "Friend"
                    _uiState.update { s ->
                        val updatedPending = s.pendingRequests.filterNot { it.endpointId == endpointId }
                        val updatedListeners = s.connectedListeners.filterNot { it.endpointId == endpointId } +
                            ConnectedListener(endpointId, name)
                        s.copy(
                            status = DualListenStatus.CONNECTED,
                            pendingRequests = updatedPending,
                            connectedListeners = updatedListeners,
                            errorMessage = null
                        )
                    }
                    // Immediately push current song to the newly joined listener!
                    sendCurrentTrackToEndpoint(endpointId)
                } else if (state.role == DualListenRole.LISTENER) {
                    connectedHostEndpointId = endpointId
                    targetHostEndpointOnConnect = null
                    _uiState.update {
                        it.copy(
                            status = DualListenStatus.CONNECTED,
                            errorMessage = null
                        )
                    }
                    startListenerPingLoop()
                }
            } else {
                val msg = when (statusCode) {
                    ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> "Declined"
                    else -> "Couldn't connect"
                }
                if (state.role == DualListenRole.HOST) {
                    removePendingRequest(endpointId)
                } else if (state.role == DualListenRole.LISTENER) {
                    targetHostEndpointOnConnect = null
                    _uiState.update {
                        it.copy(
                            status = DualListenStatus.SCANNING,
                            hostName = "",
                            errorMessage = msg
                        )
                    }
                    val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
                    connectionsClient.startDiscovery(SERVICE_ID, discoveryCallback, options)
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            onEndpointDisconnected(endpointId)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val state = _uiState.value
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val bytes = payload.asBytes() ?: return
                    if (AudioChunkCodec.isAudioChunkPacket(bytes)) {
                        if (state.role == DualListenRole.LISTENER && isConnectedHost(endpointId)) {
                            // Never decode, lock, or write audio chunks on the Main UI thread.
                            chunkIntakeChannel.trySend(bytes)
                        }
                        return
                    }
                    val msg = DualListenCodec.decode(bytes) ?: return
                    handleIncomingMessage(endpointId, msg)
                }
                Payload.Type.FILE -> {
                    if (state.role == DualListenRole.LISTENER && isConnectedHost(endpointId)) {
                        // Track incoming file; transfer completes in onPayloadTransferUpdate
                        completedFileByPayloadId[payload.id] = payload
                    } else {
                        try { payload.asFile()?.asJavaFile()?.delete() } catch (_: Exception) {}
                    }
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            val state = _uiState.value

            // Close host's ParcelFileDescriptor only after ALL recipient listeners finish
            if (state.role == DualListenRole.HOST && update.status != PayloadTransferUpdate.Status.IN_PROGRESS) {
                val remaining = pendingHostFileEndpoints[update.payloadId]
                val shouldClose = if (remaining != null) {
                    synchronized(remaining) {
                        remaining.remove(endpointId)
                        remaining.isEmpty()
                    }
                } else true
                if (shouldClose) {
                    pendingHostFileEndpoints.remove(update.payloadId)
                    openHostPfds.remove(update.payloadId)?.let { pfd ->
                        try { pfd.close() } catch (_: Exception) {}
                    }
                }
                return
            }

            if (state.role != DualListenRole.LISTENER || !isConnectedHost(endpointId)) return

            val meta = pendingMetaByPayloadId[update.payloadId]
            when (update.status) {
                PayloadTransferUpdate.Status.IN_PROGRESS -> {
                    if (meta != null && seqGuard.isCurrent(meta.trackSeq) && update.totalBytes > 0) {
                        val frac = (update.bytesTransferred.toFloat() / update.totalBytes.toFloat()).coerceIn(0f, 1f)
                        _uiState.update { it.copy(transferProgress = frac) }
                    }
                }
                PayloadTransferUpdate.Status.SUCCESS -> {
                    completedFileIds.add(update.payloadId)
                    val filePayload = completedFileByPayloadId[update.payloadId]
                    if (filePayload != null && meta != null) {
                        completedFileByPayloadId.remove(update.payloadId)
                        completedFileIds.remove(update.payloadId)
                        pendingMetaByPayloadId.remove(update.payloadId)
                        handleReceivedAudioFile(meta, filePayload)
                    }
                }
                PayloadTransferUpdate.Status.FAILURE,
                PayloadTransferUpdate.Status.CANCELED -> {
                    completedFileIds.remove(update.payloadId)
                    pendingMetaByPayloadId.remove(update.payloadId)
                    completedFileByPayloadId.remove(update.payloadId)?.asFile()?.asJavaFile()?.delete()
                    if (meta != null && seqGuard.isCurrent(meta.trackSeq)) {
                        _uiState.update { it.copy(transferProgress = null) }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Host Playback Broadcasting
    // -------------------------------------------------------------------------

    private fun handleLocalPlayerEvent(event: String, positionMs: Long, track: AudioTrack?) {
        val state = _uiState.value
        if (state.role != DualListenRole.HOST) return

        when (event) {
            "TRACK" -> {
                if (track == null || track.id < 0L) return
                hostCurrentTrack = track
                hostCurrentSeq = seqGuard.nextHostSeq()
                _uiState.update {
                    it.copy(
                        currentTrackTitle = track.displayTitle,
                        currentTrackArtist = track.displayArtist,
                        isHostPlaying = true,
                        connectedListeners = it.connectedListeners.map { l -> l.copy(isReady = false) }
                    )
                }
                val endpoints = state.connectedListeners.map { it.endpointId }
                if (endpoints.isNotEmpty()) {
                    broadcastTrackToEndpoints(endpoints, track, hostCurrentSeq, positionMs, isPlaying = true)
                }
            }
            "PLAY" -> {
                val t = track ?: hostCurrentTrack
                val trackChanged = t != null && t.id >= 0L && (t.uri != hostCurrentTrack?.uri || hostCurrentSeq == 0L)
                _uiState.update {
                    it.copy(
                        currentTrackTitle = t?.displayTitle ?: it.currentTrackTitle,
                        currentTrackArtist = t?.displayArtist ?: it.currentTrackArtist,
                        isHostPlaying = true
                    )
                }
                if (trackChanged && t != null) {
                    hostCurrentTrack = t
                    hostCurrentSeq = seqGuard.nextHostSeq()
                    broadcastTrackToEndpoints(
                        state.connectedListeners.map { it.endpointId },
                        t,
                        hostCurrentSeq,
                        positionMs,
                        isPlaying = true
                    )
                } else if (hostCurrentSeq > 0L) {
                    broadcastPlaybackUpdate(DualListenCodec.ACTION_PLAY, positionMs, isPlaying = true)
                }
            }
            "PAUSE" -> {
                _uiState.update { it.copy(isHostPlaying = false) }
                if (hostCurrentSeq > 0L) {
                    broadcastPlaybackUpdate(DualListenCodec.ACTION_PAUSE, positionMs, isPlaying = false)
                }
            }
            "SEEK" -> {
                if (hostCurrentSeq > 0L) {
                    val currentDur = hostCurrentTrack?.durationMs ?: playerManager.state.value.durationMs
                    hostStreamPlanner?.prioritizePosition(positionMs, currentDur, windowSegments = 2)
                    broadcastPlaybackUpdate(
                        DualListenCodec.ACTION_SEEK,
                        positionMs,
                        isPlaying = playerManager.state.value.isPlaying
                    )
                }
            }
            "STOP" -> {
                _uiState.update { it.copy(isHostPlaying = false) }
                if (hostCurrentSeq > 0L) {
                    broadcastPlaybackUpdate(DualListenCodec.ACTION_STOP, 0L, isPlaying = false)
                }
            }
        }
    }

    private fun sendCurrentTrackToEndpoint(endpointId: String) {
        val ps = playerManager.state.value
        val track = ps.currentTrack ?: hostCurrentTrack ?: return
        if (track.id < 0L) return
        if (hostCurrentTrack?.uri != track.uri || hostCurrentSeq == 0L) {
            hostCurrentTrack = track
            hostCurrentSeq = seqGuard.nextHostSeq()
        }
        _uiState.update {
            it.copy(
                currentTrackTitle = track.displayTitle,
                currentTrackArtist = track.displayArtist,
                isHostPlaying = ps.isPlaying
            )
        }
        broadcastTrackToEndpoints(listOf(endpointId), track, hostCurrentSeq, playerManager.getExactPositionMs(), ps.isPlaying)
    }

    private fun broadcastTrackToEndpoints(
        endpoints: List<String>,
        track: AudioTrack,
        seq: Long,
        positionMs: Long,
        isPlaying: Boolean
    ) {
        if (endpoints.isEmpty()) return
        val speed = playerManager.state.value.playbackSpeed
        hostStreamJob?.cancel()
        hostStreamPlanner = null

        hostStreamJob = scope.launch(Dispatchers.IO) {
            var pfd: ParcelFileDescriptor? = null
            var fileInputStream: FileInputStream? = null
            var raf: java.io.RandomAccessFile? = null
            var channel: FileChannel? = null
            var tempHostCacheFile: File? = null
            try {
                val directFile = if (track.uri.scheme == "file") {
                    track.uri.path?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
                } else {
                    null
                }

                var fileSize = 0L
                val ext = resolveExtension(track.uri)

                if (directFile != null) {
                    fileSize = directFile.length().coerceAtLeast(0L)
                    if (fileSize > AudioChunkCodec.MAX_TRACK_SIZE_BYTES) {
                        postHostError("This audio file is too large to share (max 2 GB).")
                        return@launch
                    }
                    if (fileSize <= 0L) {
                        postHostError("Could not read this audio file to stream.")
                        return@launch
                    }
                    raf = java.io.RandomAccessFile(directFile, "r")
                    channel = raf.channel
                } else {
                    pfd = appContext.contentResolver.openFileDescriptor(track.uri, "r")
                    if (pfd == null) {
                        postHostError("Could not open this audio file to stream.")
                        return@launch
                    }
                    fileSize = resolveTrackSize(track.uri, pfd)
                    if (fileSize > AudioChunkCodec.MAX_TRACK_SIZE_BYTES) {
                        postHostError("This audio file is too large to share (max 2 GB).")
                        return@launch
                    }

                    // Prefer zero-copy positional FileChannel reads so playback starts immediately
                    // instead of copying an entire song or 4-hour audiobook into cache first.
                    val directChannel = try {
                        val fis = FileInputStream(pfd.fileDescriptor)
                        val ch = fis.channel
                        val probe = ByteBuffer.allocate(1)
                        val probed = ch.read(probe, 0L)
                        if (probed >= 0) {
                            fileInputStream = fis
                            if (fileSize <= 0L) {
                                fileSize = try { ch.size().coerceAtLeast(0L) } catch (_: Exception) { 0L }
                            }
                            ch
                        } else {
                            try { fis.close() } catch (_: Exception) {}
                            null
                        }
                    } catch (_: Exception) {
                        null
                    }

                    if (directChannel != null && fileSize > 0L) {
                        channel = directChannel
                    } else {
                        // Fallback only for non-seekable streams or providers with unknown size.
                        try { fileInputStream?.close() } catch (_: Exception) {}
                        fileInputStream = null
                        val cacheCopy = File(dualListenCacheDir, "host_src_$seq.$ext")
                        tempHostCacheFile = cacheCopy
                        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                            FileOutputStream(cacheCopy).use { out ->
                                input.copyTo(out, bufferSize = 64 * 1024)
                            }
                        }
                        pfd = null
                        fileSize = cacheCopy.length().coerceAtLeast(0L)
                        if (fileSize <= 0L) {
                            postHostError("Could not read this audio file to stream.")
                            return@launch
                        }
                        if (fileSize > AudioChunkCodec.MAX_TRACK_SIZE_BYTES) {
                            postHostError("This audio file is too large to share (max 2 GB).")
                            return@launch
                        }
                        raf = java.io.RandomAccessFile(cacheCopy, "r")
                        channel = raf.channel
                    }
                }

                if (fileSize <= 0L || fileSize > AudioChunkCodec.MAX_TRACK_SIZE_BYTES) {
                    postHostError("This audio file is too large to share (max 2 GB).")
                    return@launch
                }

                val activeChannel = channel ?: return@launch
                val segmentBytes = SegmentStreamPlanner.computeSegmentBytes(fileSize, track.durationMs)
                val targetStartOffset = SegmentStreamPlanner.estimateOffsetForPosition(
                    positionMs = positionMs,
                    durationMs = track.durationMs,
                    totalSize = fileSize
                )

                val planner = SegmentStreamPlanner(totalSize = fileSize, segmentBytes = segmentBytes)
                if (targetStartOffset > 0L) {
                    planner.prioritizeByteOffset(targetStartOffset, windowSegments = 2)
                }
                hostStreamPlanner = planner

                // Send TrackMeta right as the readable source is ready so chunk packets follow immediately.
                val meta = SyncMessage.TrackMeta(
                    trackSeq = seq,
                    title = track.displayTitle,
                    artist = track.displayArtist,
                    durationMs = track.durationMs,
                    fileExt = ext,
                    fileSize = fileSize,
                    filePayloadId = seq,
                    positionMs = positionMs,
                    isPlaying = isPlaying,
                    speed = speed,
                    sentAtHostMs = System.currentTimeMillis(),
                    segmentBytes = segmentBytes,
                    streamMode = true,
                    targetStartOffset = targetStartOffset
                )
                connectionsClient.sendPayload(endpoints, Payload.fromBytes(DualListenCodec.encode(meta)))

                val frameBuf = ByteArray(AudioChunkCodec.MAX_DATA_BYTES)
                var segmentsSent = 0

                while (isActive && seq == hostCurrentSeq) {
                    val segIdx = planner.nextSegment() ?: break
                    val activeRecipients = _uiState.value.connectedListeners.map { it.endpointId }
                    if (activeRecipients.isEmpty()) break

                    val segStart = planner.segmentStartOffset(segIdx)
                    val segEnd = planner.segmentEndOffset(segIdx)
                    var cursor = segStart

                    while (cursor < segEnd && isActive && seq == hostCurrentSeq) {
                        val toRead = minOf(AudioChunkCodec.MAX_DATA_BYTES.toLong(), segEnd - cursor).toInt()
                        val readBuf = ByteBuffer.wrap(frameBuf, 0, toRead)
                        val read = activeChannel.read(readBuf, cursor)
                        if (read <= 0) break

                        val data = if (read == frameBuf.size) frameBuf.copyOf() else frameBuf.copyOf(read)
                        val isLastInSeg = (cursor + read) >= segEnd
                        val frame = AudioChunkFrame(
                            trackSeq = seq,
                            segmentIndex = segIdx,
                            offset = cursor,
                            totalSize = fileSize,
                            isLastInSegment = isLastInSeg,
                            data = data
                        )
                        connectionsClient.sendPayload(
                            activeRecipients,
                            Payload.fromBytes(AudioChunkCodec.encode(frame))
                        )
                        cursor += read

                        // Burst first chunk (and initial target chunk) at full speed;
                        // pace background frames gently so PLAY/PAUSE/SEEK/TRACK never stall.
                        if (segmentsSent >= if (targetStartOffset > 0L) 2 else 1) {
                            delay(SegmentStreamPlanner.BACKGROUND_FRAME_PACE_MS)
                        }
                    }
                    segmentsSent++
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed streaming track chunks to listeners", e)
                postHostError("Could not stream this audio file.")
            } finally {
                try { channel?.close() } catch (_: Exception) {}
                try { fileInputStream?.close() } catch (_: Exception) {}
                try { raf?.close() } catch (_: Exception) {}
                try { pfd?.close() } catch (_: Exception) {}
                try { tempHostCacheFile?.delete() } catch (_: Exception) {}
            }
        }
    }

    private fun resolveTrackSize(uri: Uri, pfd: ParcelFileDescriptor): Long {
        val stat = pfd.statSize
        if (stat > 0L) return stat
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx).coerceAtLeast(0L) else 0L
                } else {
                    0L
                }
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun postHostError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    private fun broadcastPlaybackUpdate(action: String, positionMs: Long, isPlaying: Boolean) {
        val endpoints = _uiState.value.connectedListeners.map { it.endpointId }
        if (endpoints.isEmpty()) return
        val msg = SyncMessage.PlaybackUpdate(
            trackSeq = hostCurrentSeq,
            action = action,
            positionMs = positionMs,
            isPlaying = isPlaying,
            speed = playerManager.state.value.playbackSpeed,
            sentAtHostMs = System.currentTimeMillis()
        )
        connectionsClient.sendPayload(endpoints, Payload.fromBytes(DualListenCodec.encode(msg)))
    }

    private fun startHostHeartbeat() {
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = scope.launch {
            while (isActive && _uiState.value.role == DualListenRole.HOST) {
                delay(1500L)
                val ps = playerManager.state.value
                val readyEndpoints = _uiState.value.connectedListeners
                    .filter { it.isReady }
                    .map { it.endpointId }
                if (readyEndpoints.isNotEmpty() && hostCurrentSeq > 0L) {
                    val action = if (ps.isPlaying) DualListenCodec.ACTION_PLAY else DualListenCodec.ACTION_PAUSE
                    val msg = SyncMessage.PlaybackUpdate(
                        trackSeq = hostCurrentSeq,
                        action = action,
                        positionMs = playerManager.getExactPositionMs(),
                        isPlaying = ps.isPlaying,
                        speed = ps.playbackSpeed,
                        sentAtHostMs = System.currentTimeMillis()
                    )
                    connectionsClient.sendPayload(
                        readyEndpoints,
                        Payload.fromBytes(DualListenCodec.encode(msg))
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Incoming Message Handling
    // -------------------------------------------------------------------------

    private fun isConnectedHost(endpointId: String): Boolean {
        val hostId = connectedHostEndpointId
        return !hostId.isNullOrEmpty() && hostId == endpointId
    }

    private fun isConnectedListener(endpointId: String): Boolean {
        return _uiState.value.connectedListeners.any { it.endpointId == endpointId }
    }

    private fun isInsideCacheDir(file: File): Boolean {
        return try {
            val root = dualListenCacheDir.canonicalPath + File.separator
            file.canonicalPath.startsWith(root)
        } catch (_: Exception) {
            false
        }
    }

    private fun handleIncomingMessage(endpointId: String, msg: SyncMessage) {
        when (msg) {
            is SyncMessage.Ping -> {
                if (_uiState.value.role == DualListenRole.HOST && isConnectedListener(endpointId)) {
                    val now = System.currentTimeMillis()
                    val last = lastPingByEndpoint[endpointId] ?: 0L
                    if (now - last < PING_COOLDOWN_MS) return
                    lastPingByEndpoint[endpointId] = now
                    sendMessage(
                        endpointId,
                        SyncMessage.Pong(
                            pingId = msg.pingId,
                            clientSentMs = msg.clientSentMs,
                            hostReceivedMs = now
                        )
                    )
                }
            }
            is SyncMessage.Pong -> {
                if (_uiState.value.role == DualListenRole.LISTENER && isConnectedHost(endpointId)) {
                    clockEstimator.recordPong(msg.clientSentMs, msg.hostReceivedMs, System.currentTimeMillis())
                }
            }
            is SyncMessage.ListenerReady -> {
                if (_uiState.value.role == DualListenRole.HOST &&
                    isConnectedListener(endpointId) &&
                    msg.trackSeq == hostCurrentSeq
                ) {
                    _uiState.update { state ->
                        state.copy(
                            connectedListeners = state.connectedListeners.map { l ->
                                if (l.endpointId == endpointId) l.copy(isReady = true) else l
                            }
                        )
                    }
                    // Send a fresh timestamp immediately so the listener snaps right into lockstep
                    val ps = playerManager.state.value
                    sendMessage(
                        endpointId,
                        SyncMessage.PlaybackUpdate(
                            trackSeq = hostCurrentSeq,
                            action = if (ps.isPlaying) DualListenCodec.ACTION_PLAY else DualListenCodec.ACTION_PAUSE,
                            positionMs = playerManager.getExactPositionMs(),
                            isPlaying = ps.isPlaying,
                            speed = ps.playbackSpeed,
                            sentAtHostMs = System.currentTimeMillis()
                        )
                    )
                }
            }
            is SyncMessage.TrackMeta -> {
                if (_uiState.value.role != DualListenRole.LISTENER || !isConnectedHost(endpointId)) return
                if (!seqGuard.acceptIncoming(msg.trackSeq)) return

                // Immediately cancel & clean up any previous song buffer so mid-song switches are instant.
                val previousBuffer = synchronized(streamStateLock) {
                    val old = activeChunkBuffer
                    activeChunkBuffer = null
                    activeJitterBuffer?.reset()
                    activeJitterBuffer = null
                    activeMeta = msg
                    activeTrackSeq = msg.trackSeq
                    isLocalStreamPrepared = false
                    streamStartedAtMs = 0L
                    lastProgressEmitMs = 0L
                    lastProgressEmitValue = -1f
                    driftFilter.reset()
                    old
                }
                previousBuffer?.closeAndDelete()
                lastPlaybackUpdate = SyncMessage.PlaybackUpdate(
                    trackSeq = msg.trackSeq,
                    action = if (msg.isPlaying) DualListenCodec.ACTION_PLAY else DualListenCodec.ACTION_PAUSE,
                    positionMs = msg.positionMs,
                    isPlaying = msg.isPlaying,
                    speed = msg.speed,
                    sentAtHostMs = msg.sentAtHostMs
                )

                _uiState.update {
                    it.copy(
                        currentTrackTitle = msg.title,
                        currentTrackArtist = msg.artist,
                        isHostPlaying = msg.isPlaying,
                        transferProgress = 0f
                    )
                }

                if (msg.streamMode && msg.fileSize > 0L) {
                    if (msg.fileSize > AudioChunkCodec.MAX_TRACK_SIZE_BYTES) {
                        _uiState.update {
                            it.copy(
                                transferProgress = null,
                                errorMessage = "Host track is too large to stream (max 2 GB)."
                            )
                        }
                        return
                    }
                    val usableBytes = try { dualListenCacheDir.usableSpace } catch (_: Exception) { Long.MAX_VALUE }
                    val requiredBytes = msg.fileSize + (16L * 1024L * 1024L)
                    if (usableBytes in 0L until requiredBytes) {
                        _uiState.update {
                            it.copy(
                                transferProgress = null,
                                errorMessage = "Not enough storage on this phone to play this track."
                            )
                        }
                        return
                    }
                    val rawSeg = if (msg.segmentBytes > 0L) {
                        msg.segmentBytes
                    } else {
                        SegmentStreamPlanner.computeSegmentBytes(msg.fileSize, msg.durationMs)
                    }
                    val segBytes = rawSeg
                        .coerceIn(SegmentStreamPlanner.MIN_SEGMENT_BYTES, SegmentStreamPlanner.MAX_SEGMENT_BYTES)
                        .coerceAtMost(msg.fileSize)
                    val estimatedBitrateBps = if (msg.durationMs > 0L) {
                        ((msg.fileSize.toDouble() * 1000.0) / msg.durationMs.toDouble()).toLong()
                    } else {
                        0L
                    }
                    val targetFile = File(
                        dualListenCacheDir,
                        DualListenPolicy.safeCacheFileName(msg.trackSeq, msg.fileExt)
                    )
                    if (!isInsideCacheDir(targetFile)) return
                    activeLocalAudioFile = targetFile
                    try {
                        val newBuffer = ChunkStreamBuffer(
                            trackSeq = msg.trackSeq,
                            totalSize = msg.fileSize,
                            segmentBytes = segBytes,
                            targetStartOffset = msg.targetStartOffset.coerceIn(0L, (msg.fileSize - 1L).coerceAtLeast(0L)),
                            backingFile = targetFile
                        )
                        val newJitter = AdaptiveJitterBuffer(
                            trackSeq = msg.trackSeq,
                            totalSize = msg.fileSize,
                            segmentBytes = segBytes,
                            estimatedBitrateBytesPerSec = estimatedBitrateBps
                        )
                        synchronized(streamStateLock) {
                            if (activeTrackSeq == msg.trackSeq) {
                                activeChunkBuffer = newBuffer
                                activeJitterBuffer = newJitter
                            } else {
                                newBuffer.closeAndDelete()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed preparing stream buffer for ${msg.fileSize} bytes", e)
                        activeLocalAudioFile = null
                        _uiState.update {
                            it.copy(
                                transferProgress = null,
                                errorMessage = "Not enough storage to play this track."
                            )
                        }
                    }
                    return
                }

                // Legacy Payload.Type.FILE fallback for older peers (bounded to protect low-RAM phones)
                if (pendingMetaByPayloadId.size >= 12) {
                    pendingMetaByPayloadId.keys.firstOrNull()?.let { pendingMetaByPayloadId.remove(it) }
                }
                pendingMetaByPayloadId[msg.filePayloadId] = msg
                if (completedFileIds.contains(msg.filePayloadId)) {
                    val alreadyHere = completedFileByPayloadId.remove(msg.filePayloadId)
                    if (alreadyHere != null) {
                        completedFileIds.remove(msg.filePayloadId)
                        pendingMetaByPayloadId.remove(msg.filePayloadId)
                        handleReceivedAudioFile(msg, alreadyHere)
                    }
                }
            }
            is SyncMessage.PlaybackUpdate -> {
                if (_uiState.value.role != DualListenRole.LISTENER || !isConnectedHost(endpointId)) return
                if (!seqGuard.isCurrent(msg.trackSeq)) return

                lastPlaybackUpdate = msg
                _uiState.update { it.copy(isHostPlaying = msg.isPlaying) }
                if (isLocalStreamPrepared) {
                    applyPlaybackUpdate(msg)
                }
            }
            is SyncMessage.ChunkRequest -> {
                if (_uiState.value.role == DualListenRole.HOST &&
                    isConnectedListener(endpointId) &&
                    msg.trackSeq == hostCurrentSeq
                ) {
                    val planner = hostStreamPlanner ?: return
                    if (msg.byteOffset !in 0L until planner.totalSize) return
                    val now = System.currentTimeMillis()
                    val last = lastChunkRequestByEndpoint[endpointId] ?: 0L
                    if (now - last < CHUNK_REQUEST_COOLDOWN_MS) return
                    lastChunkRequestByEndpoint[endpointId] = now
                    planner.prioritizeByteOffset(msg.byteOffset, windowSegments = 2)
                }
            }
            is SyncMessage.Kick -> {
                if (_uiState.value.role == DualListenRole.LISTENER && isConnectedHost(endpointId)) {
                    val reason = msg.reason.ifBlank { "Disconnected" }
                    stopAllInternal(keepError = false)
                    clearListenerStreamPlayback()
                    _uiState.update { it.copy(errorMessage = reason) }
                }
            }
        }
    }

    private fun startChunkProcessor() {
        chunkProcessorJob?.cancel()
        chunkProcessorJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val rawBytes = withTimeoutOrNull(CHUNK_FLUSH_INTERVAL_MS) {
                    chunkIntakeChannel.receive()
                }
                if (rawBytes == null) {
                    flushExpiredJitterFrames()
                    continue
                }
                val frame = AudioChunkCodec.decode(rawBytes) ?: continue
                processIncomingChunkFrameOnIo(frame)
            }
        }
    }

    private suspend fun flushExpiredJitterFrames() {
        val (buffer, jitter, meta) = synchronized(streamStateLock) {
            val b = activeChunkBuffer ?: return
            val j = activeJitterBuffer ?: return
            val m = activeMeta ?: return
            if (b.trackSeq != activeTrackSeq) return
            Triple(b, j, m)
        }
        val expired = jitter.flushExpired()
        if (expired.isEmpty()) return
        var wroteAny = false
        for (f in expired) {
            if (buffer.writeFrame(f)) wroteAny = true
        }
        if (wroteAny) {
            maybeStartOrUpdateStreamProgress(buffer, jitter, meta)
        }
    }

    private suspend fun processIncomingChunkFrameOnIo(frame: AudioChunkFrame) {
        val (buffer, jitter, meta) = synchronized(streamStateLock) {
            if (frame.trackSeq != activeTrackSeq) return
            val b = activeChunkBuffer ?: return
            val j = activeJitterBuffer ?: return
            val m = activeMeta ?: return
            if (b.trackSeq != frame.trackSeq) return
            Triple(b, j, m)
        }

        val readyFrames = jitter.enqueue(frame)
        buffer.updateAdaptiveTargets(
            initialBytes = jitter.adaptiveInitialBufferBytes(),
            rebufferBytes = jitter.adaptiveRebufferBytes()
        )
        if (readyFrames.isEmpty()) return

        var wroteAny = false
        for (ready in readyFrames) {
            if (ready.trackSeq != activeTrackSeq) return
            if (buffer.writeFrame(ready)) {
                wroteAny = true
            }
        }
        if (wroteAny) {
            maybeStartOrUpdateStreamProgress(buffer, jitter, meta)
        }
    }

    private suspend fun maybeStartOrUpdateStreamProgress(
        buffer: ChunkStreamBuffer,
        jitter: AdaptiveJitterBuffer,
        meta: SyncMessage.TrackMeta
    ) {
        if (isLocalStreamPrepared) return

        val initProgress = buffer.initialBufferProgress()
        val now = System.currentTimeMillis()
        if (initProgress >= 1f || abs(initProgress - lastProgressEmitValue) >= 0.02f || (now - lastProgressEmitMs) >= 80L) {
            lastProgressEmitValue = initProgress
            lastProgressEmitMs = now
            _uiState.update { it.copy(transferProgress = initProgress) }
        }

        if (!buffer.isInitialBufferReady()) return

        val shouldStart = synchronized(streamStateLock) {
            if (isLocalStreamPrepared || activeTrackSeq != meta.trackSeq || activeChunkBuffer !== buffer) {
                false
            } else {
                isLocalStreamPrepared = true
                true
            }
        }
        if (!shouldStart) return

        val latest = lastPlaybackUpdate
        val startPlaying = latest?.isPlaying ?: meta.isPlaying
        val speed = latest?.speed ?: meta.speed
        val reportedPos = latest?.positionMs ?: meta.positionMs
        val sentAt = latest?.sentAtHostMs ?: meta.sentAtHostMs
        val startPos = SyncDriftController.computeExpectedHostPosition(
            reportedPositionMs = reportedPos,
            sentAtHostMs = sentAt,
            currentHostNowMs = clockEstimator.hostNowMs(System.currentTimeMillis()),
            isPlaying = startPlaying,
            speed = speed,
            durationMs = meta.durationMs
        )

        val hostId = connectedHostEndpointId
        val factory = ProgressiveChunkDataSource.Factory(
            buffer = buffer,
            onMissingRange = { missingSeq, missingOffset ->
                hostId?.let { id ->
                    sendMessage(id, SyncMessage.ChunkRequest(missingSeq, missingOffset))
                }
            }
        )

        withContext(Dispatchers.Main) {
            val stillValid = synchronized(streamStateLock) {
                activeTrackSeq == meta.trackSeq && activeChunkBuffer === buffer
            }
            if (!stillValid) return@withContext

            driftFilter.reset()
            streamStartedAtMs = System.currentTimeMillis()
            playerManager.setPlaybackSpeed(speed)
            playerManager.playRemoteChunkStream(
                dataSourceFactory = factory,
                streamId = "${meta.trackSeq}",
                title = meta.title,
                artist = meta.artist,
                durationMs = meta.durationMs,
                startPositionMs = startPos,
                autoPlay = startPlaying
            )
            _uiState.update { it.copy(transferProgress = null, isHostPlaying = startPlaying) }

            hostId?.let { id ->
                sendMessage(id, SyncMessage.ListenerReady(meta.trackSeq))
            }
        }
    }

    private fun handleReceivedAudioFile(meta: SyncMessage.TrackMeta, payload: Payload) {
        if (!seqGuard.isCurrent(meta.trackSeq)) {
            try { payload.asFile()?.asJavaFile()?.delete() } catch (_: Exception) {}
            return
        }

        scope.launch(Dispatchers.IO) {
            try {
                val targetFile = File(dualListenCacheDir, DualListenPolicy.safeCacheFileName(meta.trackSeq, meta.fileExt))
                if (!isInsideCacheDir(targetFile)) {
                    try { payload.asFile()?.asJavaFile()?.delete() } catch (_: Exception) {}
                    return@launch
                }
                val pfd = payload.asFile()?.asParcelFileDescriptor()
                val sourceFile = payload.asFile()?.asJavaFile()

                if (pfd != null) {
                    ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                        FileOutputStream(targetFile).use { output ->
                            input.copyTo(output, bufferSize = 32 * 1024)
                        }
                    }
                } else if (sourceFile != null && sourceFile.exists()) {
                    sourceFile.copyTo(targetFile, overwrite = true)
                    sourceFile.delete()
                } else {
                    withContext(Dispatchers.Main) {
                        _uiState.update { it.copy(transferProgress = null, errorMessage = "Audio transfer failed") }
                    }
                    return@launch
                }

                // Clean previous track temp file
                val previousFile = activeLocalAudioFile
                activeLocalAudioFile = targetFile
                if (previousFile != null && previousFile.absolutePath != targetFile.absolutePath) {
                    try { previousFile.delete() } catch (_: Exception) {}
                }

                withContext(Dispatchers.Main) {
                    if (!seqGuard.isCurrent(meta.trackSeq)) {
                        try { targetFile.delete() } catch (_: Exception) {}
                        return@withContext
                    }

                    val latest = lastPlaybackUpdate
                    val startPlaying = latest?.isPlaying ?: meta.isPlaying
                    val speed = latest?.speed ?: meta.speed
                    val reportedPos = latest?.positionMs ?: meta.positionMs
                    val sentAt = latest?.sentAtHostMs ?: meta.sentAtHostMs
                    val startPos = SyncDriftController.computeExpectedHostPosition(
                        reportedPositionMs = reportedPos,
                        sentAtHostMs = sentAt,
                        currentHostNowMs = clockEstimator.hostNowMs(System.currentTimeMillis()),
                        isPlaying = startPlaying,
                        speed = speed,
                        durationMs = meta.durationMs
                    )

                    playerManager.setPlaybackSpeed(speed)
                    playerManager.playRemoteStream(
                        streamUrl = Uri.fromFile(targetFile).toString(),
                        title = meta.title,
                        artist = meta.artist,
                        durationMs = meta.durationMs,
                        startPositionMs = startPos,
                        autoPlay = startPlaying
                    )
                    isLocalStreamPrepared = true
                    _uiState.update { it.copy(transferProgress = null, isHostPlaying = startPlaying) }

                    connectedHostEndpointId?.let { hostId ->
                        sendMessage(hostId, SyncMessage.ListenerReady(meta.trackSeq))
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed preparing received audio", e)
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(transferProgress = null, errorMessage = "Audio error") }
                }
            }
        }
    }

    private fun applyPlaybackUpdate(update: SyncMessage.PlaybackUpdate) {
        val ps = playerManager.state.value
        val duration = activeMeta?.durationMs ?: ps.durationMs
        val hostNow = clockEstimator.hostNowMs(System.currentTimeMillis())
        val expectedPos = SyncDriftController.computeExpectedHostPosition(
            reportedPositionMs = update.positionMs,
            sentAtHostMs = update.sentAtHostMs,
            currentHostNowMs = hostNow,
            isPlaying = update.isPlaying,
            speed = update.speed,
            durationMs = duration
        )

        if (update.action == DualListenCodec.ACTION_STOP) {
            driftFilter.reset()
            playerManager.resetMicroSyncCorrection()
            playerManager.stopRemote()
            return
        }

        if (ps.playbackSpeed != update.speed) {
            playerManager.setPlaybackSpeed(update.speed)
        }

        val sinceStart = System.currentTimeMillis() - streamStartedAtMs
        val inStartSettle = streamStartedAtMs > 0L && sinceStart in 0L..POST_START_SETTLE_MS

        if (update.isPlaying && !ps.isPlaying) {
            // Avoid wiping ExoPlayer's buffer with a redundant seek while starting up or rebuffering.
            if (update.action != DualListenCodec.ACTION_SEEK && (inStartSettle || playerManager.isCurrentlyBuffering())) {
                return
            }
            driftFilter.reset()
            streamStartedAtMs = System.currentTimeMillis()
            playerManager.seekToRemote(expectedPos)
            playerManager.resetMicroSyncCorrection()
            playerManager.setRemotePlaying(true)
            return
        }
        if (!update.isPlaying && ps.isPlaying) {
            driftFilter.reset()
            playerManager.resetMicroSyncCorrection()
            playerManager.setRemotePlaying(false)
            playerManager.seekToRemote(expectedPos)
            return
        }

        if (update.action == DualListenCodec.ACTION_SEEK) {
            driftFilter.reset()
            streamStartedAtMs = System.currentTimeMillis()
            playerManager.resetMicroSyncCorrection()
            playerManager.seekToRemote(expectedPos)
            return
        }

        // Don't interrupt buffering or initial decode settle window with heartbeat drift tweaks.
        if (update.isPlaying && (playerManager.isCurrentlyBuffering() || inStartSettle)) {
            return
        }

        val localPosMs = playerManager.getExactPositionMs()
        when (val action = driftFilter.evaluateSmoothed(localPosMs, expectedPos, update.isPlaying)) {
            SyncDriftController.Action.InSync -> playerManager.resetMicroSyncCorrection()
            is SyncDriftController.Action.MicroAdjust -> playerManager.applyMicroSyncCorrection(action.multiplier)
            is SyncDriftController.Action.HardSeek -> {
                playerManager.resetMicroSyncCorrection()
                streamStartedAtMs = System.currentTimeMillis()
                playerManager.seekToRemote(action.targetPositionMs)
            }
        }
    }

    private fun startListenerPingLoop() {
        listenerPingJob?.cancel()
        listenerPingJob = scope.launch {
            while (isActive && _uiState.value.role == DualListenRole.LISTENER && connectedHostEndpointId != null) {
                val hostId = connectedHostEndpointId ?: break
                sendMessage(
                    hostId,
                    SyncMessage.Ping(
                        pingId = pingCounter.incrementAndGet(),
                        clientSentMs = System.currentTimeMillis()
                    )
                )
                delay(3000L)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Cleanup & Helpers
    // -------------------------------------------------------------------------

    private fun onEndpointDisconnected(endpointId: String) {
        val state = _uiState.value
        if (state.role == DualListenRole.HOST) {
            lastChunkRequestByEndpoint.remove(endpointId)
            lastPingByEndpoint.remove(endpointId)
            _uiState.update { s ->
                val remaining = s.connectedListeners.filterNot { it.endpointId == endpointId }
                val pending = s.pendingRequests.filterNot { it.endpointId == endpointId }
                s.copy(
                    connectedListeners = remaining,
                    pendingRequests = pending,
                    status = if (remaining.isEmpty()) DualListenStatus.HOSTING else DualListenStatus.CONNECTED
                )
            }
        } else if (state.role == DualListenRole.LISTENER && endpointId == connectedHostEndpointId) {
            stopAllInternal(keepError = false)
            clearListenerStreamPlayback()
            _uiState.update { it.copy(errorMessage = "Host disconnected") }
        }
    }

    private fun removePendingRequest(endpointId: String) {
        _uiState.update { s ->
            s.copy(pendingRequests = s.pendingRequests.filterNot { it.endpointId == endpointId })
        }
    }

    private fun sendMessage(endpointId: String, message: SyncMessage) {
        try {
            connectionsClient.sendPayload(endpointId, Payload.fromBytes(DualListenCodec.encode(message)))
        } catch (e: Exception) {
            Log.e(TAG, "sendMessage failed", e)
        }
    }

    private fun clearListenerStreamPlayback() {
        val ps = playerManager.state.value
        if (ps.isDualListenStream || ps.currentTrack?.uri?.scheme == "tunydl" || ps.currentTrack?.id == -99999L) {
            playerManager.dismissPlayer()
        }
    }

    private fun stopAllInternal(keepError: Boolean, delayEndpointDisconnectMs: Long = 0L) {
        pendingHostKickDisconnectJob?.cancel()
        pendingHostKickDisconnectJob = null
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = null
        hostStreamJob?.cancel()
        hostStreamJob = null
        hostStreamPlanner = null
        listenerPingJob?.cancel()
        listenerPingJob = null
        val oldBuffer = synchronized(streamStateLock) {
            val prev = activeChunkBuffer
            activeChunkBuffer = null
            activeJitterBuffer?.reset()
            activeJitterBuffer = null
            activeTrackSeq = 0L
            isLocalStreamPrepared = false
            activeMeta = null
            streamStartedAtMs = 0L
            lastProgressEmitMs = 0L
            lastProgressEmitValue = -1f
            driftFilter.reset()
            prev
        }
        oldBuffer?.closeAndDelete()
        // Drain any stale chunk packets waiting in the background intake channel
        while (chunkIntakeChannel.tryReceive().isSuccess) {
            // discard
        }
        connectedHostEndpointId = null
        targetHostEndpointOnConnect = null
        pendingQrTargetCode = null
        pendingQrTargetName = null
        activeSessionCode = ""
        lastPlaybackUpdate = null
        pendingMetaByPayloadId.clear()
        completedFileByPayloadId.clear()
        completedFileIds.clear()
        pendingHostFileEndpoints.clear()
        lastChunkRequestByEndpoint.clear()
        lastPingByEndpoint.clear()
        openHostPfds.values.forEach { pfd ->
            try { pfd.close() } catch (_: Exception) {}
        }
        openHostPfds.clear()
        clockEstimator.reset()
        seqGuard.reset()

        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
        } catch (_: Exception) {}

        if (delayEndpointDisconnectMs > 0L) {
            pendingHostKickDisconnectJob = scope.launch {
                delay(delayEndpointDisconnectMs)
                try {
                    connectionsClient.stopAllEndpoints()
                } catch (_: Exception) {}
            }
        } else {
            try {
                connectionsClient.stopAllEndpoints()
            } catch (_: Exception) {}
        }

        scope.launch(Dispatchers.IO) { clearCacheFiles() }

        val prevError = if (keepError) _uiState.value.errorMessage else null
        _uiState.value = DualListenUiState(
            deviceName = buildDeviceName(),
            errorMessage = prevError
        )
    }

    private fun clearCacheFiles() {
        try {
            activeLocalAudioFile = null
            val dir = File(appContext.cacheDir, CACHE_DIR_NAME)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Exception) {}
    }

    private fun resolveExtension(uri: Uri): String {
        return try {
            val mime = appContext.contentResolver.getType(uri)
            val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            if (!fromMime.isNullOrBlank()) {
                DualListenCodec.sanitizeExtension(fromMime)
            } else {
                val rawExt = uri.lastPathSegment?.substringAfterLast('.', "mp3").orEmpty()
                DualListenCodec.sanitizeExtension(rawExt)
            }
        } catch (_: Exception) {
            "mp3"
        }
    }

    private fun friendlyError(e: Exception, fallback: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !isLocationEnabled(appContext)) {
            return "On older Android, turn on Location so Bluetooth & Wi-Fi can find nearby phones—your location is never used or saved."
        }
        if (e is ApiException) {
            return when (e.statusCode) {
                ConnectionsStatusCodes.STATUS_RADIO_ERROR -> "Please turn on Bluetooth & Wi-Fi to connect."
                ConnectionsStatusCodes.MISSING_PERMISSION_NEARBY_WIFI_DEVICES,
                ConnectionsStatusCodes.MISSING_PERMISSION_BLUETOOTH_SCAN,
                ConnectionsStatusCodes.MISSING_PERMISSION_BLUETOOTH_ADVERTISE,
                ConnectionsStatusCodes.MISSING_PERMISSION_BLUETOOTH_CONNECT,
                ConnectionsStatusCodes.MISSING_PERMISSION_ACCESS_FINE_LOCATION -> "Please allow Nearby access first."
                else -> fallback
            }
        }
        return fallback
    }
}
