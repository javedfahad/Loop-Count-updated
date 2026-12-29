package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.MainApp
import com.example.ui.theme.TunyMusicTheme
import com.example.ui.theme.TwinColorPreferences
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    private val deleteConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.refreshTracks()
        }
    }

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val audioGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions[Manifest.permission.READ_MEDIA_AUDIO] == true
        } else {
            permissions[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        if (audioGranted) {
            viewModel.setPermissionGranted(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        checkAndRequestPermissions()

        handleWidgetIntent(intent)
        handleAudioIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            var twinColor by remember { mutableStateOf(TwinColorPreferences.load(this)) }
            TunyMusicTheme(
                themeMode = uiState.themeMode,
                accentColor = uiState.accentColor,
                twinColor = twinColor
            ) {
                MainApp(
                    viewModel = viewModel,
                    twinColor = twinColor,
                    onTwinColorChanged = { updated ->
                        twinColor = updated
                        TwinColorPreferences.save(this, updated)
                        com.example.widget.WidgetUpdater.updateAll(this)
                    },
                    onRequestPermissions = { checkAndRequestPermissions() },
                    onDeleteConsentRequired = { intentSender ->
                        deleteConsentLauncher.launch(
                            IntentSenderRequest.Builder(intentSender).build()
                        )
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
        handleAudioIntent(intent)
    }

    private fun handleWidgetIntent(incomingIntent: Intent?) {
        val raw = incomingIntent?.getStringExtra(
            com.example.widget.WidgetPresentationHelper.EXTRA_WIDGET_DESTINATION
        ) ?: return
        val destination = com.example.widget.WidgetDestination.fromKey(raw) ?: return
        incomingIntent.removeExtra(com.example.widget.WidgetPresentationHelper.EXTRA_WIDGET_DESTINATION)
        viewModel.handleWidgetDestination(destination)
    }

    private fun handleAudioIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return
        val action = incomingIntent.action
        val uri: Uri? = when (action) {
            Intent.ACTION_VIEW -> incomingIntent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    incomingIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    incomingIntent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> incomingIntent.data
        }

        if (uri != null) {
            val scheme = uri.scheme?.lowercase()
            if (scheme != "content" && scheme != "file") return
            if (scheme == "content" && uri.authority == "$packageName.fileprovider") return
            if (scheme == "file") {
                val rawPath = uri.path ?: return
                val canonical = runCatching { java.io.File(rawPath).canonicalPath }.getOrNull() ?: return
                val blockedRoots = listOfNotNull(
                    runCatching { dataDir.canonicalPath }.getOrNull(),
                    runCatching { filesDir.canonicalPath }.getOrNull(),
                    runCatching { cacheDir.canonicalPath }.getOrNull()
                )
                if (blockedRoots.any { root -> canonical == root || canonical.startsWith(root + java.io.File.separator) }) {
                    return
                }
            }
            val resolverMime = runCatching { contentResolver.getType(uri) }.getOrNull()
            val displayName = runCatching {
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment
            if (!com.example.util.SupportedAudioFormats.isAllowedIncomingAudio(
                    intentMimeType = incomingIntent.type,
                    resolverMimeType = resolverMime,
                    displayNameOrPath = displayName
                )
            ) {
                return
            }
            try {
                if (scheme == "content") {
                    if ((incomingIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
            } catch (e: Exception) {
                // Ignore if not persistable
            }
            viewModel.playExternalAudio(uri)
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                viewModel.setPermissionGranted(true)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            } else {
                viewModel.setPermissionGranted(true)
            }
        }

        if (permissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(permissions.toTypedArray())
        }
    }

    override fun onResume() {
        super.onResume()
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        if (hasPermission && !viewModel.uiState.value.permissionGranted) {
            viewModel.setPermissionGranted(true)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            com.example.util.AppIconSwitcher.applyPendingIcon(
                context = this,
                fallbackStyle = com.example.ui.components.BrandPreferences.load(this)
            )
        }
    }
}
