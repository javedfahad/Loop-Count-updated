package com.example.ui.dialogs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateState
import com.example.util.RemoteAppVersion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var state by remember { mutableStateOf<AppUpdateState>(AppUpdateState.Checking) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    fun startCheck() {
        downloadJob?.cancel()
        state = AppUpdateState.Checking
        scope.launch {
            state = AppUpdateManager.checkForUpdate()
        }
    }

    fun startDownload(release: RemoteAppVersion) {
        downloadJob?.cancel()
        state = AppUpdateState.Downloading(
            release = release,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = release.sizeBytes
        )
        downloadJob = scope.launch {
            val result = AppUpdateManager.downloadAndVerifyUpdate(
                context = context,
                release = release,
                onProgress = { progressState ->
                    state = progressState
                }
            )
            state = result
            if (result is AppUpdateState.ReadyToInstall) {
                val launched = AppUpdateManager.launchInstaller(context, result.apkFile)
                if (!launched) {
                    state = AppUpdateState.Error(
                        "Couldn't launch Android's update prompt. Tap Install to try again.",
                        release = release
                    )
                }
            }
        }
    }

    // Automatically check eertlab.in when opened
    LaunchedEffect(Unit) {
        startCheck()
    }

    // Re-check install permission when returning from Android's "Install unknown apps" Settings page
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = state
                if (current is AppUpdateState.NeedsInstallPermission &&
                    AppUpdateManager.canInstallPackages(context)
                ) {
                    state = AppUpdateState.ReadyToInstall(
                        release = current.release,
                        apkFile = current.apkFile
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            downloadJob?.cancel()
        }
    }

    val closeWithJiggle: () -> Unit = {
        downloadJob?.cancel()
        scope.runAfterJiggle { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = {
            downloadJob?.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = GlassStyle.floatingBarBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "App Update",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Software Update",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Website • Current v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = closeWithJiggle,
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 20.dp)
                        .testTag("update_dialog_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "update_dialog_state"
            ) { current ->
                when (current) {
                    is AppUpdateState.Idle,
                    is AppUpdateState.Checking -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = GlassStyle.cardBackground(),
                            border = GlassStyle.luminousBorder(width = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Checking website for updates...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Your custom folders & settings are never erased.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    is AppUpdateState.UpToDate -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Up to date",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "You're up to date!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tuny Music v${current.currentVersion} is the latest version on our website.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { scope.runAfterJiggle { startCheck() } },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                        .testTag("update_check_again_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = GlassStyle.luminousBorder(width = 1.dp)
                                ) {
                                    Text("Check Again", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = closeWithJiggle,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                        .testTag("update_done_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Done", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is AppUpdateState.UpdateAvailable -> {
                        val release = current.release
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "New Version Available",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = buildString {
                                                    append("v${BuildConfig.VERSION_NAME} → v${release.versionName}")
                                                    if (release.sizeLabel.isNotBlank()) append(" • ${release.sizeLabel}")
                                                    if (release.releaseDate.isNotBlank()) append(" • ${release.releaseDate}")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }

                                    if (release.changelog.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = "What's new",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = release.changelog,
                                            style = MaterialTheme.typography.bodySmall,
                                            lineHeight = 19.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))
                                    SafeUpdateBadge()
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = closeWithJiggle,
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(50.dp)
                                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                        .testTag("update_later_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = GlassStyle.luminousBorder(width = 1.dp)
                                ) {
                                    Text("Later", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = { scope.runAfterJiggle { startDownload(release) } },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(50.dp)
                                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                        .testTag("update_download_install_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Download & Update", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is AppUpdateState.Downloading -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp)
                                ) {
                                    val percent = if (current.progress >= 0f) {
                                        (current.progress * 100f).toInt().coerceIn(0, 100)
                                    } else {
                                        -1
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Downloading v${current.release.versionName}...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (percent >= 0) {
                                            Text(
                                                text = "$percent%",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    if (current.progress >= 0f) {
                                        LinearProgressIndicator(
                                            progress = { current.progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            strokeCap = StrokeCap.Round
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            strokeCap = StrokeCap.Round
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val progressLabel = buildString {
                                        append(AppUpdateManager.formatMb(current.downloadedBytes).ifBlank { "0.0 MB" })
                                        if (current.totalBytes > 0L) {
                                            append(" / ${AppUpdateManager.formatMb(current.totalBytes)}")
                                        }
                                        append(" • Keeping all folders safe")
                                    }
                                    Text(
                                        text = progressLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = closeWithJiggle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                    .testTag("update_cancel_download_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = GlassStyle.luminousBorder(width = 1.dp)
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    is AppUpdateState.NeedsInstallPermission -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = "One-Time Permission Needed",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tuny Music v${current.release.versionName} is downloaded and verified! Turn on \"Allow from this source\" so Android can install updates directly inside the app.",
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 19.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    SafeUpdateBadge()
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    scope.runAfterJiggle {
                                        AppUpdateManager.openInstallPermissionSettings(context)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                    .testTag("update_allow_install_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text("Allow App Installs", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AppUpdateState.ReadyToInstall -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = "Ready to Install v${current.release.versionName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tap Install Update below and confirm Android's update popup. Your app will update in place.",
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 19.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    SafeUpdateBadge()
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    scope.runAfterJiggle {
                                        val ok = AppUpdateManager.launchInstaller(context, current.apkFile)
                                        if (!ok) {
                                            state = AppUpdateState.Error(
                                                "Couldn't open the update installer. Please try again.",
                                                release = current.release
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                    .testTag("update_install_now_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text("Install Update", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AppUpdateState.Error -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = GlassStyle.cardBackground(),
                                border = GlassStyle.luminousBorder(width = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Update error",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Update Check Failed",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = current.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = closeWithJiggle,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                        .testTag("update_error_close_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = GlassStyle.luminousBorder(width = 1.dp)
                                ) {
                                    Text("Close", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = {
                                        scope.runAfterJiggle {
                                            val release = current.release
                                            if (release != null) startDownload(release) else startCheck()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                                        .testTag("update_retry_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeUpdateBadge() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Your custom folders, song order, and settings stay intact.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
