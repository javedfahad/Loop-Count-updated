package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException

data class RemoteAppVersion(
    val versionCode: Int,
    val versionName: String,
    val releaseDate: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sizeLabel: String,
    val sha256: String,
    val changelog: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class UpdateAvailable(val release: RemoteAppVersion) : AppUpdateState
    data class Downloading(
        val release: RemoteAppVersion,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class NeedsInstallPermission(
        val release: RemoteAppVersion,
        val apkFile: File
    ) : AppUpdateState
    data class ReadyToInstall(
        val release: RemoteAppVersion,
        val apkFile: File
    ) : AppUpdateState
    data class Error(val message: String, val release: RemoteAppVersion? = null) : AppUpdateState
}

/**
 * Handles checking https://eertlab.in/version.json, downloading the updated APK
 * inside the app, verifying package integrity, and launching Android's standard
 * in-place update prompt so user folders, tracks, and preferences stay intact.
 */
object AppUpdateManager {

    private const val VERSION_CHECK_URL = "https://eertlab.in/version.json"
    private val ALLOWED_HOSTS = setOf("eertlab.in", "www.eertlab.in")
    private const val MAX_REDIRECTS = 3
    private const val MAX_VERSION_JSON_BYTES = 64 * 1024 // 64 KB cap
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L // 150 MB safety cap
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val UPDATES_SUBDIR = "updates"
    private const val UPDATE_APK_NAME = "tuny-music-update.apk"

    private fun isTrustedHttpsUrl(urlString: String): Boolean {
        return try {
            val url = URL(urlString)
            val port = url.port
            url.protocol.equals("https", ignoreCase = true) &&
                ALLOWED_HOSTS.contains(url.host.lowercase()) &&
                url.userInfo == null &&
                (port == -1 || port == 443)
        } catch (_: Exception) {
            false
        }
    }

    private fun openTrustedConnection(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS + 1) {
            if (!isTrustedHttpsUrl(currentUrl)) {
                throw SecurityException("Update URL is not from our trusted HTTPS website.")
            }
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json, application/vnd.android.package-archive, */*")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("User-Agent", "TunyMusic/${BuildConfig.VERSION_NAME} (Android)")
                useCaches = false
            }
            val code = connection.responseCode
            if (!isTrustedHttpsUrl(connection.url.toString())) {
                connection.disconnect()
                throw SecurityException("Update connection left our trusted HTTPS website.")
            }
            if (code in setOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Update server returned an empty redirect.")
                }
                val resolved = URL(URL(currentUrl), location).toString()
                currentUrl = resolved
            } else {
                return connection
            }
        }
        throw IllegalStateException("Too many redirects while contacting the website.")
    }

    suspend fun checkForUpdate(): AppUpdateState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = openTrustedConnection(VERSION_CHECK_URL)
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext AppUpdateState.Error(
                    "Couldn't check for updates right now (server returned $code). Please try again later."
                )
            }

            val body = connection.inputStream.buffered().use { input ->
                val buffer = ByteArray(4096)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_VERSION_JSON_BYTES) {
                        throw IllegalStateException("Update info response was unexpectedly large.")
                    }
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }

            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", -1)
            val remoteName = json.optString("versionName", "").trim()
            val apkUrl = json.optString("apkUrl", "https://eertlab.in/tunymusic.apk").trim()
            val releaseDate = json.optString("releaseDate", "").trim()
            val sizeBytes = json.optLong("sizeBytes", 0L).coerceAtLeast(0L)
            val sizeLabel = json.optString("sizeLabel", "").trim()
                .ifBlank { if (sizeBytes > 0L) formatMb(sizeBytes) else "" }
            val sha256 = json.optString("sha256", "").trim().lowercase()
            val changelog = json.optString("changelog", "").trim()

            if (remoteCode <= 0 || remoteName.isBlank()) {
                return@withContext AppUpdateState.Error(
                    "Update info from the website is incomplete. Please try again later."
                )
            }
            if (!isTrustedHttpsUrl(apkUrl)) {
                return@withContext AppUpdateState.Error(
                    "Update download link could not be verified."
                )
            }
            if (!sha256.matches(Regex("^[0-9a-f]{64}$"))) {
                return@withContext AppUpdateState.Error(
                    "Update checksum could not be verified. Please try again later."
                )
            }

            val release = RemoteAppVersion(
                versionCode = remoteCode,
                versionName = remoteName,
                releaseDate = releaseDate,
                apkUrl = apkUrl,
                sizeBytes = sizeBytes,
                sizeLabel = sizeLabel,
                sha256 = sha256,
                changelog = changelog
            )

            if (remoteCode > BuildConfig.VERSION_CODE) {
                AppUpdateState.UpdateAvailable(release)
            } else {
                AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendly = when {
                e.message?.contains("Unable to resolve host", ignoreCase = true) == true ||
                    e is java.net.UnknownHostException ->
                    "No internet connection. Connect to Wi-Fi or mobile data and try again."
                e is java.net.SocketTimeoutException ->
                    "Connection to the website timed out. Please try again."
                e is SecurityException ->
                    "Could not verify secure update source."
                else ->
                    "Couldn't check for updates right now. Please try again in a moment."
            }
            AppUpdateState.Error(friendly)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadAndVerifyUpdate(
        context: Context,
        release: RemoteAppVersion,
        onProgress: (AppUpdateState.Downloading) -> Unit
    ): AppUpdateState = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply {
            if (!exists()) mkdirs()
        }
        val partFile = File(updatesDir, "$UPDATE_APK_NAME.part")
        val finalFile = File(updatesDir, UPDATE_APK_NAME)
        partFile.delete()
        finalFile.delete()

        var connection: HttpURLConnection? = null
        try {
            connection = openTrustedConnection(release.apkUrl)
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext AppUpdateState.Error(
                    "Couldn't download update (server returned $code).",
                    release = release
                )
            }

            val headerLength = connection.contentLengthLong
            val totalBytes = when {
                headerLength > 0L -> headerLength
                release.sizeBytes > 0L -> release.sizeBytes
                else -> -1L
            }
            if (totalBytes > MAX_APK_BYTES) {
                return@withContext AppUpdateState.Error(
                    "Update file size exceeded safety limit.",
                    release = release
                )
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastEmitMs = 0L

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (!currentCoroutineContext().isActive) {
                            throw CancellationException("Download cancelled")
                        }
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read

                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalStateException("Update file exceeded maximum allowed size.")
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmitMs = now
                            val progress = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            onProgress(
                                AppUpdateState.Downloading(
                                    release = release,
                                    progress = progress,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L || (headerLength > 0L && downloaded != headerLength)) {
                partFile.delete()
                return@withContext AppUpdateState.Error(
                    "Download was interrupted before finishing. Please try again.",
                    release = release
                )
            }

            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (release.sha256.isEmpty() || !actualHash.equals(release.sha256, ignoreCase = true)) {
                partFile.delete()
                return@withContext AppUpdateState.Error(
                    "Downloaded file didn't match the official checksum and was removed for safety.",
                    release = release
                )
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            // Confirm the APK package name and version before opening the installer.
            if (!isValidMatchingUpdateApk(context, finalFile, release.versionCode)) {
                finalFile.delete()
                return@withContext AppUpdateState.Error(
                    "Downloaded APK doesn't match Tuny Music or isn't newer than your current version.",
                    release = release
                )
            }

            if (canInstallPackages(context)) {
                AppUpdateState.ReadyToInstall(release = release, apkFile = finalFile)
            } else {
                AppUpdateState.NeedsInstallPermission(release = release, apkFile = finalFile)
            }
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (e: Exception) {
            partFile.delete()
            finalFile.delete()
            val message = when (e) {
                is java.net.UnknownHostException ->
                    "Lost internet connection while downloading. Please try again."
                is java.net.SocketTimeoutException ->
                    "Download timed out. Please try again on a steadier connection."
                else ->
                    "Update download failed. Please try again."
            }
            AppUpdateState.Error(message, release = release)
        } finally {
            connection?.disconnect()
        }
    }

    private fun isValidMatchingUpdateApk(
        context: Context,
        apkFile: File,
        expectedMinVersionCode: Int
    ): Boolean {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            } ?: return false

            val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }

            val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode.toLong()
            }
            if (archiveInfo.packageName != context.packageName ||
                archiveVersionCode <= BuildConfig.VERSION_CODE.toLong() ||
                archiveVersionCode < expectedMinVersionCode.toLong()
            ) {
                return false
            }

            val archiveCerts = extractSignerDigests(archiveInfo)
            val installedCerts = extractSignerDigests(installedInfo)
            archiveCerts.isNotEmpty() && archiveCerts == installedCerts
        } catch (_: Exception) {
            false
        }
    }

    private fun extractSignerDigests(info: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()
        val md = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            md.reset()
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Opens Android's standard in-place Update confirmation sheet over Tuny Music.
     * Returns true if the installer intent started cleanly.
     */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return try {
            val updatesDir = File(context.cacheDir, UPDATES_SUBDIR)
            val updatesCanonical = updatesDir.canonicalPath + File.separator
            if (!apkFile.canonicalPath.startsWith(updatesCanonical)) {
                return false
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearCachedUpdates(context: Context) {
        val dir = File(context.cacheDir, UPDATES_SUBDIR)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    fun formatMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    @Suppress("unused")
    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
