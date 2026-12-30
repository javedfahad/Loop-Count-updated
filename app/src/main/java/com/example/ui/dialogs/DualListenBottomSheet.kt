package com.example.ui.dialogs

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.sync.ConnectedListener
import com.example.sync.DualListenManager
import com.example.sync.DualListenRole
import com.example.sync.DualListenStatus
import com.example.sync.DualListenUiState
import com.example.sync.NearbyPeer
import com.example.sync.PendingRequest
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import com.example.util.NetworkUtils

enum class DualListenLaunchAction {
    HOST,
    JOIN
}

private enum class PendingPermissionAction {
    HOST,
    JOIN,
    SCAN_QR
}

/**
 * Clean, balanced Frosted Glass bottom sheet for offline Dual Listen.
 * Supports BOTH instant QR code scan-to-connect and tap-a-host nearby discovery
 * without opening Hotspot/Wi-Fi Settings or leaving the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DualListenBottomSheet(
    dualListenManager: DualListenManager,
    initialAction: DualListenLaunchAction? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state by dualListenManager.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val lifecycleOwner = LocalLifecycleOwner.current

    var pendingAction by remember { mutableStateOf<PendingPermissionAction?>(null) }
    var pendingWirelessAction by remember { mutableStateOf<PendingPermissionAction?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }

    var isWifiOn by remember { mutableStateOf(DualListenManager.isWifiEnabled(context)) }
    var isBluetoothOn by remember { mutableStateOf(DualListenManager.isBluetoothEnabled(context)) }

    fun refreshWirelessState() {
        isWifiOn = DualListenManager.isWifiEnabled(context)
        isBluetoothOn = DualListenManager.isBluetoothEnabled(context)
    }

    DisposableEffect(context, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshWirelessState()
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshWirelessState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        refreshWirelessState()
    }

    fun openWifiToggle() {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Intent(Settings.Panel.ACTION_WIFI))
            }
            add(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        for (intent in candidates) {
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
    }

    fun openBluetoothToggle() {
        try {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    fun executeAction(action: PendingPermissionAction) {
        when (action) {
            PendingPermissionAction.HOST -> dualListenManager.startHosting()
            PendingPermissionAction.JOIN -> dualListenManager.startScanning()
            PendingPermissionAction.SCAN_QR -> showQrScanner = true
        }
    }

    fun continueWithWirelessCheck(action: PendingPermissionAction) {
        refreshWirelessState()
        val hasBtHardware = DualListenManager.hasBluetoothHardware(context)
        if (!hasBtHardware) {
            // Let DualListenManager show the friendly no-hardware message
            executeAction(action)
            return
        }
        if (isWifiOn && isBluetoothOn) {
            pendingWirelessAction = null
            executeAction(action)
        } else {
            dualListenManager.clearError()
            pendingWirelessAction = action
        }
    }

    // Automatically proceed as soon as both Wi-Fi and Bluetooth are turned on
    LaunchedEffect(pendingWirelessAction, isWifiOn, isBluetoothOn) {
        val action = pendingWirelessAction
        if (action != null && isWifiOn && isBluetoothOn) {
            pendingWirelessAction = null
            executeAction(action)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.isNotEmpty() && grants.values.all { it }
        val action = pendingAction
        pendingAction = null
        if (allGranted && action != null) {
            continueWithWirelessCheck(action)
        } else if (!allGranted) {
            dualListenManager.reportPermissionDenied()
        }
    }

    fun runWithNearbyPermissions(action: PendingPermissionAction) {
        if (DualListenManager.hasRequiredPermissions(context)) {
            continueWithWirelessCheck(action)
        } else {
            pendingAction = action
            permissionsLauncher.launch(DualListenManager.requiredPermissions())
        }
    }

    var launchActionConsumed by remember(initialAction) { mutableStateOf(false) }
    LaunchedEffect(initialAction) {
        if (initialAction != null && !launchActionConsumed && state.status == DualListenStatus.IDLE) {
            launchActionConsumed = true
            val mapped = when (initialAction) {
                DualListenLaunchAction.HOST -> PendingPermissionAction.HOST
                DualListenLaunchAction.JOIN -> PendingPermissionAction.JOIN
            }
            runWithNearbyPermissions(mapped)
        }
    }

    if (showQrScanner) {
        DualListenQrScannerDialog(
            onQrScanned = { rawQr ->
                showQrScanner = false
                dualListenManager.joinByQrCode(rawQr)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassStyle.floatingBarBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = state.isConnected),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.role == DualListenRole.HOST) {
                                    Icons.Default.Podcasts
                                } else {
                                    Icons.Default.Headphones
                                },
                                contentDescription = "Dual Listen",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Dual Listen",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (state.role) {
                                DualListenRole.HOST -> "Hosting nearby • Up to 6 friends"
                                DualListenRole.LISTENER -> "Listening with host"
                                DualListenRole.NONE -> "Listen together nearby — no internet needed"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dual_listen_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Friendly error banner
            AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f),
                    border = GlassStyle.luminousBorder(width = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clickable { dualListenManager.clearError() }
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (pendingWirelessAction != null) {
                WirelessSetupCard(
                    isWifiOn = isWifiOn,
                    isBluetoothOn = isBluetoothOn,
                    onTurnOnWifi = { openWifiToggle() },
                    onTurnOnBluetooth = { openBluetoothToggle() },
                    onCancel = { pendingWirelessAction = null }
                )
            } else {
                when (state.role) {
                    DualListenRole.NONE -> {
                        IdleChoiceContent(
                            onHost = { runWithNearbyPermissions(PendingPermissionAction.HOST) },
                            onJoin = { runWithNearbyPermissions(PendingPermissionAction.JOIN) },
                            onScanQr = { runWithNearbyPermissions(PendingPermissionAction.SCAN_QR) }
                        )
                    }
                    DualListenRole.HOST -> {
                        HostContent(
                            state = state,
                            onAccept = { dualListenManager.acceptPendingRequest(it) },
                            onDecline = { dualListenManager.declinePendingRequest(it) },
                            onKick = { dualListenManager.kickListener(it) },
                            onStop = { dualListenManager.stop() }
                        )
                    }
                    DualListenRole.LISTENER -> {
                        ListenerContent(
                            state = state,
                            onSelectHost = { dualListenManager.connectToHost(it) },
                            onScanQr = { runWithNearbyPermissions(PendingPermissionAction.SCAN_QR) },
                            onLeave = { dualListenManager.stop() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdleChoiceContent(
    onHost: () -> Unit,
    onJoin: () -> Unit,
    onScanQr: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onHost,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primary,
            border = GlassStyle.luminousBorder(width = 1.dp, isSelected = true),
            modifier = Modifier
                .weight(1f)
                .height(118.dp)
                .bouncyGlassTouch(scaleDown = 0.95f, cornerRadius = 22.dp)
                .testTag("dual_listen_host_btn")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Podcasts,
                    contentDescription = "Host",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Host",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = "Share QR & play",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }
        }

        Surface(
            onClick = onJoin,
            shape = RoundedCornerShape(22.dp),
            color = GlassStyle.cardBackground(),
            border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
            modifier = Modifier
                .weight(1f)
                .height(118.dp)
                .bouncyGlassTouch(scaleDown = 0.95f, cornerRadius = 22.dp)
                .testTag("dual_listen_join_btn")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = "Join",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Join",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Find a host nearby",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Direct 1-tap Scan QR button
    Surface(
        onClick = onScanQr,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .bouncyGlassTouch(scaleDown = 0.96f, cornerRadius = 18.dp)
            .testTag("dual_listen_idle_scan_qr_btn")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.QrCodeScanner,
                contentDescription = "Scan QR Code",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Scan QR to Join Directly",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "Keep Bluetooth & Wi-Fi on. No hotspot setup needed.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun HostContent(
    state: DualListenUiState,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onKick: (String) -> Unit,
    onStop: () -> Unit
) {
    val statusLabel = when {
        state.connectedListeners.size == 1 -> "1 friend connected"
        state.connectedListeners.size > 1 -> "${state.connectedListeners.size} friends connected"
        state.status == DualListenStatus.ERROR -> "Not active"
        else -> "Waiting for friends…"
    }

    StatusPill(
        label = statusLabel,
        isConnected = state.connectedListeners.isNotEmpty(),
        isPulsing = state.connectedListeners.isEmpty() && state.status == DualListenStatus.HOSTING
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Friends can scan this QR code or tap \"${state.deviceName}\" to join.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    // Host QR code card for instant 1-scan auto-connect
    val qrBitmap: Bitmap? = remember(state.qrPayload) {
        if (state.qrPayload.isBlank()) null
        else try {
            NetworkUtils.generateQrCodeBitmap(state.qrPayload, 520)
        } catch (_: Exception) {
            null
        }
    }

    if (qrBitmap != null) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GlassStyle.cardBackground(),
            border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
            modifier = Modifier.testTag("dual_listen_host_qr_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    modifier = Modifier.size(184.dp)
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Host QR Code",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Scan to join directly",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    if (!state.currentTrackTitle.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(14.dp))
        NowPlayingMiniCard(
            title = state.currentTrackTitle,
            artist = state.currentTrackArtist.orEmpty(),
            statusLabel = if (state.isHostPlaying) "Now sharing" else "Paused",
            isPlaying = state.isHostPlaying,
            transferProgress = null
        )
    }

    if (state.pendingRequests.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel(text = "Join Requests")
        Spacer(modifier = Modifier.height(6.dp))
        state.pendingRequests.forEach { req ->
            PendingRequestRow(
                request = req,
                onAccept = { onAccept(req.endpointId) },
                onDecline = { onDecline(req.endpointId) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (state.connectedListeners.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel(text = "Connected (${state.connectedListeners.size}/6)")
        Spacer(modifier = Modifier.height(6.dp))
        state.connectedListeners.forEach { listener ->
            ListenerRow(
                listener = listener,
                onKick = { onKick(listener.endpointId) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    Spacer(modifier = Modifier.height(18.dp))
    Button(
        onClick = onStop,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("dual_listen_stop_btn")
    ) {
        Text(text = "Stop Hosting", fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
private fun ListenerContent(
    state: DualListenUiState,
    onSelectHost: (NearbyPeer) -> Unit,
    onScanQr: () -> Unit,
    onLeave: () -> Unit
) {
    when (state.status) {
        DualListenStatus.SCANNING -> {
            StatusPill(
                label = if (!state.targetQrCode.isNullOrBlank()) {
                    "Looking for ${state.hostName.ifBlank { "host" }}…"
                } else {
                    "Looking for nearby hosts…"
                },
                isConnected = false,
                isPulsing = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tap a host below or scan their QR code to connect directly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onScanQr,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("dual_listen_scan_qr_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "Scan QR",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Scan QR Code", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (state.discoveredHosts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PulsingRadarIcon()
                }
            } else {
                SectionLabel(text = "Nearby Hosts")
                Spacer(modifier = Modifier.height(6.dp))
                state.discoveredHosts.forEach { host ->
                    Surface(
                        onClick = { onSelectHost(host) },
                        shape = RoundedCornerShape(18.dp),
                        color = GlassStyle.cardBackground(),
                        border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyGlassTouch(scaleDown = 0.96f, cornerRadius = 18.dp)
                            .testTag("dual_listen_peer_${host.endpointId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Podcasts,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = host.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Join",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
        DualListenStatus.CONNECTING,
        DualListenStatus.WAITING_APPROVAL -> {
            StatusPill(
                label = if (state.hostName.isNotBlank()) "Connecting to ${state.hostName}…" else "Connecting…",
                isConnected = false,
                isPulsing = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (state.status == DualListenStatus.WAITING_APPROVAL) {
                    "Joining host — waiting to link phones."
                } else {
                    "Setting up a direct connection…"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )
        }
        DualListenStatus.CONNECTED -> {
            StatusPill(
                label = "Connected to ${state.hostName.ifBlank { "Host" }}",
                isConnected = true,
                isPulsing = false
            )
            Spacer(modifier = Modifier.height(14.dp))
            NowPlayingMiniCard(
                title = state.currentTrackTitle ?: "Waiting for host to play…",
                artist = state.currentTrackArtist.orEmpty(),
                statusLabel = when {
                    state.transferProgress != null -> "Syncing song ${(state.transferProgress * 100).toInt()}%"
                    state.isHostPlaying -> "Playing in sync"
                    else -> "Host paused"
                },
                isPlaying = state.isHostPlaying,
                transferProgress = state.transferProgress
            )
        }
        else -> {
            StatusPill(label = "Disconnected", isConnected = false, isPulsing = false)
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onScanQr,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "Scan QR",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan QR Code", fontWeight = FontWeight.Bold)
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    TextButton(
        onClick = onLeave,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("dual_listen_leave_btn")
    ) {
        Text(
            text = if (state.status == DualListenStatus.CONNECTED) "Leave Session" else "Cancel",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StatusPill(
    label: String,
    isConnected: Boolean,
    isPulsing: Boolean
) {
    val infinite = rememberInfiniteTransition(label = "dl_pulse")
    val alpha by infinite.animateFloat(
        initialValue = if (isPulsing) 0.4f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "dl_dot_alpha"
    )
    val dotColor = when {
        isConnected -> Color(0xFF22C55E)
        isPulsing -> MaterialTheme.colorScheme.primary.copy(alpha = alpha)
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = CircleShape,
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = isConnected)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PulsingRadarIcon() {
    val infinite = rememberInfiniteTransition(label = "radar")
    val scale by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "radar_scale"
    )
    Icon(
        imageVector = Icons.Default.Radar,
        contentDescription = "Searching",
        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
        modifier = Modifier
            .size(44.dp)
            .scale(scale)
    )
}

@Composable
private fun PendingRequestRow(
    request: PendingRequest,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Wants to join",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecline,
                    modifier = Modifier.testTag("dual_listen_decline_${request.endpointId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Decline",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                IconButton(
                    onClick = onAccept,
                    modifier = Modifier.testTag("dual_listen_accept_${request.endpointId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Accept",
                        tint = Color(0xFF22C55E)
                    )
                }
            }
        }
    }
}

@Composable
private fun ListenerRow(
    listener: ConnectedListener,
    onKick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = null,
                    tint = Color(0xFF22C55E),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = listener.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onKick,
                modifier = Modifier.testTag("dual_listen_kick_${listener.endpointId}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingMiniCard(
    title: String,
    artist: String,
    statusLabel: String,
    isPlaying: Boolean,
    transferProgress: Float?
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = listOf(statusLabel, artist).filter { it.isNotBlank() }.joinToString(" • ")
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (transferProgress != null) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { transferProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WirelessSetupCard(
    isWifiOn: Boolean,
    isBluetoothOn: Boolean,
    onTurnOnWifi: () -> Unit,
    onTurnOnBluetooth: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Turn on wireless services",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Dual Listen connects phones directly — no internet or hotspot needed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        WirelessToggleRow(
            icon = Icons.Default.Wifi,
            title = "Turn on Wi-Fi",
            subtitle = "For connecting to other devices",
            isOn = isWifiOn,
            onTurnOn = onTurnOnWifi,
            buttonTestTag = "dual_listen_wifi_turn_on_btn"
        )

        WirelessToggleRow(
            icon = Icons.Default.Bluetooth,
            title = "Bluetooth",
            subtitle = "For discovering nearby devices",
            isOn = isBluetoothOn,
            onTurnOn = onTurnOnBluetooth,
            buttonTestTag = "dual_listen_bt_turn_on_btn"
        )

        TextButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dual_listen_wireless_cancel_btn")
        ) {
            Text(
                text = "Cancel",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WirelessToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isOn: Boolean,
    onTurnOn: () -> Unit,
    buttonTestTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GlassStyle.cardBackground(isSelected = isOn),
        border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = isOn),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isOn) Color(0xFF22C55E).copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isOn) Color(0xFF22C55E) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isOn) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "On",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Button(
                    onClick = onTurnOn,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .bouncyGlassTouch(scaleDown = 0.92f, cornerRadius = 12.dp)
                        .testTag(buttonTestTag)
                ) {
                    Text(
                        text = "Turn on",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

