package com.example.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.AppSettingsEntity
import com.example.data.local.DeletedTrackEntity
import com.example.data.local.FolderEntity
import com.example.data.local.FolderPositionEntity
import com.example.data.local.FolderTrackEntity
import com.example.data.local.LoopCountDao
import com.example.data.local.PersistentStorageManager
import com.example.data.local.TrackCustomNameEntity
import com.example.data.local.TrackPositionEntity
import com.example.model.AudioTrack
import com.example.model.DeviceFolder
import com.example.model.UserFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

class AudioRepository(
    private val context: Context,
    private val dao: LoopCountDao
) {
    private val persistentStorage = PersistentStorageManager(context)

    @Volatile
    var lastLoadedTracks: List<AudioTrack> = emptyList()
        private set

    suspend fun restoreAndSyncPersistentStorage() = withContext(Dispatchers.IO) {
        try {
            // 1. Sync User Folders
            val dbFolders = dao.getAllFoldersSync()
            if (dbFolders.isEmpty()) {
                val backupFolders = persistentStorage.loadFolders()
                if (backupFolders.isNotEmpty()) {
                    for (folder in backupFolders) {
                        val folderId = dao.insertFolder(FolderEntity(id = if (folder.id > 0) folder.id else 0L, name = folder.name, createdAt = folder.createdAt))
                        val entities = folder.tracks.mapIndexed { idx, tr ->
                            FolderTrackEntity(
                                folderId = folderId,
                                trackUri = tr.uri.toString(),
                                trackId = tr.id,
                                orderIndex = idx,
                                trackTitle = tr.title,
                                trackArtist = tr.artist,
                                trackDurationMs = tr.durationMs,
                                trackAlbum = tr.album,
                                albumId = tr.albumId,
                                dateAdded = tr.dateAdded
                            )
                        }
                        dao.insertFolderTracks(entities)
                    }
                }
            } else {
                syncFoldersToPersistentFile()
            }

            // 2. Sync Folder Resume Positions
            val dbFolderPositions = dao.getAllFolderPositionsSync()
            if (dbFolderPositions.isEmpty()) {
                val backupFolderPositions = persistentStorage.loadFolderPositions()
                for (pos in backupFolderPositions) {
                    dao.saveFolderPosition(pos)
                }
            } else {
                val map = dbFolderPositions.associateBy { it.folderKey }
                persistentStorage.saveFolderPositions(map)
            }

            // 3. Sync Track Positions
            val dbTrackPositions = dao.getAllTrackPositionsSync()
            if (dbTrackPositions.isEmpty()) {
                val backupTrackPositions = persistentStorage.loadTrackPositions()
                for ((uri, pos) in backupTrackPositions) {
                    dao.saveTrackPosition(TrackPositionEntity(trackUri = uri, positionMs = pos))
                }
            } else {
                val map = dbTrackPositions.associate { it.trackUri to it.positionMs }
                persistentStorage.saveTrackPositions(map)
            }

            // 4. Sync Custom Track Names
            val dbCustomNames = dao.getAllCustomTrackNamesSync()
            if (dbCustomNames.isEmpty()) {
                val backupNames = persistentStorage.loadCustomNames()
                for ((uri, name) in backupNames) {
                    dao.saveCustomTrackName(TrackCustomNameEntity(trackUri = uri, customTitle = name))
                }
            } else {
                val map = dbCustomNames.associate { it.trackUri to it.customTitle }
                persistentStorage.saveCustomNames(map)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun syncFoldersToPersistentFile() {
        try {
            val entities = dao.getAllFoldersSync()
            val userFolders = entities.map { entity ->
                val tracks = dao.getTracksForFolderSync(entity.id)
                UserFolder(
                    id = entity.id,
                    name = entity.name,
                    createdAt = entity.createdAt,
                    tracks = tracks.map { ft ->
                        AudioTrack(
                            id = ft.trackId,
                            uri = Uri.parse(ft.trackUri),
                            title = ft.trackTitle,
                            artist = ft.trackArtist,
                            album = ft.trackAlbum,
                            durationMs = ft.trackDurationMs,
                            folderName = entity.name,
                            albumId = ft.albumId,
                            dateAdded = ft.dateAdded
                        )
                    }
                )
            }
            persistentStorage.saveFolders(userFolders)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun syncFolderPositionsToPersistentFile() {
        try {
            val positions = dao.getAllFolderPositionsSync().associateBy { it.folderKey }
            persistentStorage.saveFolderPositions(positions)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun syncTrackPositionsToPersistentFile() {
        try {
            val positions = dao.getAllTrackPositionsSync().associate { it.trackUri to it.positionMs }
            persistentStorage.saveTrackPositions(positions)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun syncCustomNamesToPersistentFile() {
        try {
            val names = dao.getAllCustomTrackNamesSync().associate { it.trackUri to it.customTitle }
            persistentStorage.saveCustomNames(names)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    // --- Load Audio Tracks from MediaStore & Known Public Recording Folders ---
    suspend fun loadDeviceAudioTracks(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val trackList = mutableListOf<AudioTrack>()
        val seenIds = HashSet<Long>()
        val seenPaths = HashSet<String>()
        val seenSignatures = HashSet<String>()
        val deletedUris = try {
            dao.getDeletedTrackUrisSync().toSet()
        } catch (e: Exception) {
            emptySet()
        }
        val customNames = try {
            dao.getAllCustomTrackNamesSync().associate { it.trackUri to it.customTitle }
        } catch (e: Exception) {
            emptyMap()
        }

        fun registerSeen(id: Long?, rawAbsPath: String, folderName: String, fileName: String, sizeBytes: Long) {
            if (id != null && id > 0L) seenIds.add(id)
            val normalizedPath = normalizePathKey(rawAbsPath)
            if (normalizedPath.isNotEmpty()) seenPaths.add(normalizedPath)
            if (fileName.isNotBlank() && sizeBytes > 0L) {
                seenSignatures.add("${folderName.lowercase()}|${fileName.lowercase()}|$sizeBytes")
            }
        }

        fun isAlreadySeen(id: Long?, rawAbsPath: String, folderName: String, fileName: String, sizeBytes: Long): Boolean {
            if (id != null && id > 0L && id in seenIds) return true
            val normalizedPath = normalizePathKey(rawAbsPath)
            if (normalizedPath.isNotEmpty() && normalizedPath in seenPaths) return true
            if (fileName.isNotBlank() && sizeBytes > 0L) {
                if ("${folderName.lowercase()}|${fileName.lowercase()}|$sizeBytes" in seenSignatures) return true
            }
            return false
        }

        // Pass 1: MediaStore.Audio (includes rows where DURATION is NULL or 0 — common for .amr/.3gp/.m4a call recordings)
        val audioProjection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(MediaStore.Audio.Media.IS_RECORDING)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} >= 500 OR ${MediaStore.Audio.Media.DURATION} IS NULL OR ${MediaStore.Audio.Media.DURATION} = 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            val cursor = queryMediaStoreSafe(
                uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection = audioProjection,
                selection = selection,
                sortOrder = sortOrder
            )

            cursor?.use {
                val idCol = it.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val displayNameCol = it.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = it.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durationCol = it.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val albumIdCol = it.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val sizeCol = it.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateAddedCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val dataCol = it.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val isRecordingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    it.getColumnIndex(MediaStore.Audio.Media.IS_RECORDING)
                } else -1

                while (it.moveToNext()) {
                    if (idCol == -1) continue
                    val id = it.getLong(idCol)
                    val duration = if (durationCol != -1 && !it.isNull(durationCol)) it.getLong(durationCol) else 0L
                    if (duration in 1L..499L) continue // skip ultra-short UI blips (< 0.5s)

                    val rawTitle = if (titleCol != -1) it.getString(titleCol) ?: "" else ""
                    val rawDisplayName = if (displayNameCol != -1) it.getString(displayNameCol) ?: "" else ""
                    val rawArtist = if (artistCol != -1) it.getString(artistCol) ?: "" else ""
                    val rawAlbum = if (albumCol != -1) it.getString(albumCol) ?: "" else ""
                    val albumId = if (albumIdCol != -1 && !it.isNull(albumIdCol)) it.getLong(albumIdCol) else 0L
                    val sizeBytes = if (sizeCol != -1 && !it.isNull(sizeCol)) it.getLong(sizeCol) else 0L
                    val rawDateAdded = if (dateAddedCol != -1 && !it.isNull(dateAddedCol)) it.getLong(dateAddedCol) else 0L
                    val rawDateModified = if (dateModifiedCol != -1 && !it.isNull(dateModifiedCol)) it.getLong(dateModifiedCol) else 0L
                    val rawDataPath = if (dataCol != -1) it.getString(dataCol) ?: "" else ""
                    val rawRelPath = if (relPathCol != -1) it.getString(relPathCol) ?: "" else ""
                    val isMediaStoreRecording = isRecordingCol != -1 && !it.isNull(isRecordingCol) && it.getInt(isRecordingCol) == 1

                    val dateAdded = resolveBestDate(rawDateAdded, rawDateModified, id)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    if (deletedUris.contains(contentUri.toString())) {
                        continue
                    }

                    val bestPath = when {
                        rawDataPath.isNotBlank() -> rawDataPath
                        rawRelPath.isNotBlank() -> rawRelPath
                        else -> ""
                    }
                    val folderSourcePath = if (rawDataPath.isNotBlank()) {
                        File(rawDataPath).parent ?: rawRelPath.ifBlank { rawDataPath }
                    } else {
                        rawRelPath
                    }
                    val folderName = extractFolderName(folderSourcePath)
                    val fileName = rawDisplayName.ifBlank {
                        if (rawDataPath.isNotBlank()) File(rawDataPath).name else ""
                    }

                    val defaultTitle = when {
                        rawTitle.isNotBlank() -> rawTitle
                        fileName.isNotBlank() -> stripAudioExtension(fileName)
                        else -> "Audio $id"
                    }
                    val title = customNames[contentUri.toString()] ?: defaultTitle
                    val artist = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "Unknown Artist"
                    } else {
                        rawArtist
                    }

                    registerSeen(id, rawDataPath, folderName, fileName, sizeBytes)
                    trackList.add(
                        AudioTrack(
                            id = id,
                            uri = contentUri,
                            title = title,
                            artist = artist,
                            album = rawAlbum,
                            durationMs = duration,
                            folderName = folderName,
                            albumId = albumId,
                            dateAdded = dateAdded,
                            relativePath = bestPath,
                            fileName = fileName,
                            isMediaStoreRecording = isMediaStoreRecording
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Pass 2: MediaStore.Files fallback for call/voice recordings indexed as non-audio MIME types or MEDIA_TYPE_NONE/VIDEO (e.g., .amr, .awb, .3gp, .3ga, .opus)
        scanMediaStoreFilesForRecordings(
            trackList = trackList,
            deletedUris = deletedUris,
            customNames = customNames,
            isAlreadySeen = ::isAlreadySeen,
            registerSeen = ::registerSeen
        )

        // Pass 3: Safe direct scan of well-known public OEM & 3P recording directories (catches unindexed files or .nomedia folders where OS allows access)
        scanKnownRecordingDirectories(
            trackList = trackList,
            deletedUris = deletedUris,
            customNames = customNames,
            isAlreadySeen = ::isAlreadySeen,
            registerSeen = ::registerSeen
        )

        // Include built-in demo tracks if not explicitly deleted
        try {
            val demoTracks = DemoAudioGenerator.getOrGenerateDemoTracks(context)
            val nonDeletedDemos = demoTracks.filter { !deletedUris.contains(it.uri.toString()) }
                .map { demo ->
                    val customTitle = customNames[demo.uri.toString()]
                    if (customTitle != null) demo.copy(title = customTitle) else demo
                }
            trackList.addAll(0, nonDeletedDemos)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        lastLoadedTracks = trackList
        trackList
    }

    private fun queryMediaStoreSafe(
        uri: Uri,
        projection: Array<String>,
        selection: String?,
        sortOrder: String?
    ) = try {
        context.contentResolver.query(uri, projection, selection, null, sortOrder)
    } catch (_: IllegalArgumentException) {
        // Fallback without optional columns (e.g., IS_RECORDING / DURATION / DATA) on exotic OEM ROMs
        val coreColumns = projection.filterNot { col ->
            col == "is_recording" || col == MediaStore.Audio.Media.RELATIVE_PATH
        }.toTypedArray()
        try {
            context.contentResolver.query(uri, coreColumns, null, null, sortOrder)
        } catch (_: Exception) {
            null
        }
    } catch (_: Exception) {
        null
    }

    private fun scanMediaStoreFilesForRecordings(
        trackList: MutableList<AudioTrack>,
        deletedUris: Set<String>,
        customNames: Map<String, String>,
        isAlreadySeen: (Long?, String, String, String, Long) -> Boolean,
        registerSeen: (Long?, String, String, String, Long) -> Unit
    ) {
        val filesUri = MediaStore.Files.getContentUri("external")
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.TITLE)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            add(MediaStore.Files.FileColumns.SIZE)
            add(MediaStore.Files.FileColumns.DATE_ADDED)
            add(MediaStore.Files.FileColumns.DATE_MODIFIED)
            add(MediaStore.Files.FileColumns.MIME_TYPE)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            add(MediaStore.Files.FileColumns.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Files.FileColumns.RELATIVE_PATH)
                add(MediaStore.MediaColumns.DURATION)
            }
        }.toTypedArray()

        val extClauses = FILES_AUDIO_EXTENSIONS.joinToString(" OR ") {
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%$it'"
        }
        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE 'audio/%' OR $extClauses"

        try {
            val cursor = queryMediaStoreSafe(
                uri = filesUri,
                projection = projection,
                selection = selection,
                sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )
            cursor?.use {
                val idCol = it.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val titleCol = it.getColumnIndex(MediaStore.Files.FileColumns.TITLE)
                val displayNameCol = it.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = it.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val dateAddedCol = it.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                val dateModifiedCol = it.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = it.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val mediaTypeCol = it.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val dataCol = it.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else -1
                val durationCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.MediaColumns.DURATION)
                } else -1

                while (it.moveToNext()) {
                    if (idCol == -1) continue
                    val id = it.getLong(idCol)
                    val duration = if (durationCol != -1 && !it.isNull(durationCol)) it.getLong(durationCol) else 0L
                    if (duration in 1L..499L) continue

                    val sizeBytes = if (sizeCol != -1 && !it.isNull(sizeCol)) it.getLong(sizeCol) else 0L
                    if (sizeBytes in 1L..256L) continue // skip tiny empty stub files

                    val rawDisplayName = if (displayNameCol != -1) it.getString(displayNameCol) ?: "" else ""
                    val rawDataPath = if (dataCol != -1) it.getString(dataCol) ?: "" else ""
                    val rawRelPath = if (relPathCol != -1) it.getString(relPathCol) ?: "" else ""
                    val mimeType = if (mimeCol != -1) (it.getString(mimeCol) ?: "").lowercase() else ""
                    val mediaType = if (mediaTypeCol != -1 && !it.isNull(mediaTypeCol)) {
                        it.getInt(mediaTypeCol)
                    } else MediaStore.Files.FileColumns.MEDIA_TYPE_NONE

                    val fileName = rawDisplayName.ifBlank {
                        if (rawDataPath.isNotBlank()) File(rawDataPath).name else ""
                    }
                    val bestPath = if (rawDataPath.isNotBlank()) rawDataPath else rawRelPath
                    if (!isAudioCandidate(fileName, bestPath, mimeType)) continue

                    val folderSourcePath = if (rawDataPath.isNotBlank()) {
                        File(rawDataPath).parent ?: rawRelPath.ifBlank { rawDataPath }
                    } else {
                        rawRelPath
                    }
                    val folderName = extractFolderName(folderSourcePath)
                    if (isAlreadySeen(id, rawDataPath, folderName, fileName, sizeBytes)) continue

                    val targetUriBase = if (mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO) {
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    } else {
                        filesUri
                    }
                    val contentUri = ContentUris.withAppendedId(targetUriBase, id)
                    if (deletedUris.contains(contentUri.toString())) continue

                    val rawTitle = if (titleCol != -1) it.getString(titleCol) ?: "" else ""
                    val rawDateAdded = if (dateAddedCol != -1 && !it.isNull(dateAddedCol)) it.getLong(dateAddedCol) else 0L
                    val rawDateModified = if (dateModifiedCol != -1 && !it.isNull(dateModifiedCol)) it.getLong(dateModifiedCol) else 0L
                    val dateAdded = resolveBestDate(rawDateAdded, rawDateModified, id)

                    val defaultTitle = when {
                        rawTitle.isNotBlank() -> rawTitle
                        fileName.isNotBlank() -> stripAudioExtension(fileName)
                        else -> "Recording $id"
                    }
                    val title = customNames[contentUri.toString()] ?: defaultTitle

                    registerSeen(id, rawDataPath, folderName, fileName, sizeBytes)
                    trackList.add(
                        AudioTrack(
                            id = id,
                            uri = contentUri,
                            title = title,
                            artist = "Unknown Artist",
                            album = "",
                            durationMs = duration,
                            folderName = folderName,
                            albumId = 0L,
                            dateAdded = dateAdded,
                            relativePath = bestPath,
                            fileName = fileName,
                            isMediaStoreRecording = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun scanKnownRecordingDirectories(
        trackList: MutableList<AudioTrack>,
        deletedUris: Set<String>,
        customNames: Map<String, String>,
        isAlreadySeen: (Long?, String, String, String, Long) -> Boolean,
        registerSeen: (Long?, String, String, String, Long) -> Unit
    ) {
        val storageRoots = LinkedHashSet<File>()
        try {
            Environment.getExternalStorageDirectory()?.let { root ->
                if (root.exists()) storageRoots.add(root)
            }
        } catch (_: Exception) {
        }
        try {
            context.getExternalFilesDirs(null)?.forEach { appDir ->
                // Climb from <volume>/Android/data/<pkg>/files up to <volume>
                var cursor = appDir
                repeat(4) { cursor = cursor?.parentFile }
                if (cursor != null && cursor!!.exists()) {
                    storageRoots.add(cursor!!)
                }
            }
        } catch (_: Exception) {
        }

        val visitedDirs = HashSet<String>()
        var syntheticId = -1L

        fun walkDir(dir: File, rootCanonicalPrefix: String, depth: Int) {
            if (depth > 4) return
            val canonical = try { dir.canonicalPath } catch (_: Exception) { return }
            val canonicalWithSep = canonical + File.separator
            if (canonical != rootCanonicalPrefix.trimEnd(File.separatorChar) && !canonicalWithSep.startsWith(rootCanonicalPrefix)) {
                return
            }
            if (!visitedDirs.add(canonical)) return
            val entries = try { dir.listFiles() } catch (_: Exception) { null } ?: return

            for (entry in entries) {
                if (entry.isDirectory) {
                    if (!entry.name.startsWith(".")) {
                        walkDir(entry, rootCanonicalPrefix, depth + 1)
                    }
                    continue
                }
                if (!entry.isFile || entry.length() <= 256L) continue
                val entryCanonical = try { entry.canonicalPath } catch (_: Exception) { continue }
                if (!entryCanonical.startsWith(rootCanonicalPrefix)) continue
                val fileName = entry.name
                val absPath = entry.absolutePath
                if (!isAudioCandidate(fileName, absPath, mimeType = "")) continue

                val folderName = extractFolderName(entry.parent ?: "")
                val sizeBytes = entry.length()
                if (isAlreadySeen(null, absPath, folderName, fileName, sizeBytes)) continue

                val fileUri = Uri.fromFile(entry)
                if (deletedUris.contains(fileUri.toString())) continue

                val defaultTitle = stripAudioExtension(fileName).ifBlank { fileName }
                val title = customNames[fileUri.toString()] ?: defaultTitle
                val dateAddedSec = (entry.lastModified() / 1000L).coerceAtLeast(0L)
                val id = absPath.hashCode().toLong().let { if (it == 0L) syntheticId-- else -kotlin.math.abs(it) }

                registerSeen(null, absPath, folderName, fileName, sizeBytes)
                trackList.add(
                    AudioTrack(
                        id = id,
                        uri = fileUri,
                        title = title,
                        artist = "Unknown Artist",
                        album = "",
                        durationMs = 0L,
                        folderName = folderName,
                        albumId = 0L,
                        dateAdded = dateAddedSec,
                        relativePath = absPath,
                        fileName = fileName,
                        isMediaStoreRecording = false
                    )
                )
            }
        }

        for (root in storageRoots) {
            val rootCanonical = try { root.canonicalPath } catch (_: Exception) { continue }
            val rootPrefix = if (rootCanonical.endsWith(File.separator)) rootCanonical else rootCanonical + File.separator
            for (relDir in KNOWN_RECORDING_DIRS) {
                val target = File(root, relDir)
                if (target.exists() && target.isDirectory) {
                    try {
                        walkDir(target, rootPrefix, 0)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun resolveBestDate(rawDateAdded: Long, rawDateModified: Long, fallbackId: Long): Long {
        return when {
            rawDateAdded > 0 && rawDateModified > 0 -> maxOf(rawDateAdded, rawDateModified)
            rawDateAdded > 0 -> rawDateAdded
            rawDateModified > 0 -> rawDateModified
            else -> fallbackId.coerceAtLeast(0L)
        }
    }

    private fun normalizePathKey(path: String): String {
        if (path.isBlank()) return ""
        return path.replace('\\', '/').trim().lowercase()
    }

    private fun stripAudioExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) fileName.substring(0, dot) else fileName
    }

    private fun isAudioCandidate(fileName: String, fullPath: String, mimeType: String): Boolean {
        val lowerName = fileName.lowercase()
        val lowerPath = fullPath.replace('\\', '/').lowercase()
        if (mimeType.startsWith("audio/")) return true
        if (STRICT_AUDIO_EXTENSIONS.any { lowerName.endsWith(it) }) return true
        if (lowerName.endsWith(".3gp") || lowerName.endsWith(".3gpp")) {
            val combined = "$lowerPath $lowerName"
            return RECORDING_CONTAINER_CUES.any { combined.contains(it) }
        }
        return false
    }

    private fun extractFolderName(path: String): String {
        if (path.isBlank()) return "Internal Storage"
        val normalized = path.replace('\\', '/').trimEnd('/')
        val lastSlash = normalized.lastIndexOf('/')
        val lastSegment = if (lastSlash >= 0) normalized.substring(lastSlash + 1) else normalized
        val looksLikeFile = STRICT_AUDIO_EXTENSIONS.any { lastSegment.lowercase().endsWith(it) } ||
            lastSegment.lowercase().endsWith(".3gp") ||
            lastSegment.lowercase().endsWith(".3gpp")
        if (looksLikeFile && lastSlash > 0) {
            val parent = normalized.substring(0, lastSlash).trimEnd('/')
            val parentSlash = parent.lastIndexOf('/')
            return if (parentSlash >= 0) parent.substring(parentSlash + 1) else parent.ifBlank { "Music" }
        }
        return lastSegment.ifBlank { "Music" }
    }

    companion object {
        private val STRICT_AUDIO_EXTENSIONS = listOf(
            ".mp3", ".m4a", ".aac", ".amr", ".awb", ".3ga", ".wav", ".ogg",
            ".oga", ".opus", ".flac", ".wma", ".mka", ".caf", ".spx", ".m4r", ".m4b"
        )
        private val FILES_AUDIO_EXTENSIONS = STRICT_AUDIO_EXTENSIONS + listOf(".3gp", ".3gpp")
        private val RECORDING_CONTAINER_CUES = listOf(
            "call", "rec", "record", "voice", "phone", "sound", "audio",
            "acr", "cube", "talker", "boldbeast", "bcr", "truecaller",
            "incoming", "outgoing", "ptt", "memo", "miui", "coloros"
        )
        private val KNOWN_RECORDING_DIRS = listOf(
            "Recordings",
            "Music/Recordings",
            "Sounds",
            "Call",
            "Calls",
            "CallRecord",
            "CallRecords",
            "CallRecordings",
            "Call Recording",
            "Call Recordings",
            "Record",
            "PhoneRecord",
            "PhoneRecords",
            "MIUI/sound_recorder",
            "ColorOS/Recordings",
            "CubeCallRecorder",
            "Recorder",
            "AudioRecorder",
            "VoiceRecorder",
            "SoundRecorder",
            "Audio",
            "MyRecordings",
            "ACR",
            "ACRCalls",
            "ACRPhone",
            "Boldbeast",
            "CallU",
            "TalkerACR",
            "Truecaller",
            "BCR",
            "WhatsApp/Media/WhatsApp Voice Notes",
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes",
            "WhatsApp/Media/WhatsApp Audio",
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio",
            "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Voice Notes",
            "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Audio",
            "Telegram/Telegram Audio",
            "Telegram/Telegram Documents"
        )
    }

    private val deviceFolderOrderPrefs by lazy {
        context.getSharedPreferences("tuny_device_folder_order", Context.MODE_PRIVATE)
    }

    fun saveDeviceFolderTrackOrder(folderName: String, tracks: List<AudioTrack>) {
        val jsonArray = JSONArray()
        tracks.forEach { jsonArray.put(it.uri.toString()) }
        deviceFolderOrderPrefs.edit()
            .putString(folderName, jsonArray.toString())
            .apply()
    }

    private fun applySavedDeviceFolderOrder(folderName: String, tracks: List<AudioTrack>): List<AudioTrack> {
        val raw = deviceFolderOrderPrefs.getString(folderName, null) ?: return tracks
        return try {
            val jsonArray = JSONArray(raw)
            val orderMap = HashMap<String, Int>(jsonArray.length())
            for (i in 0 until jsonArray.length()) {
                orderMap[jsonArray.getString(i)] = i
            }
            if (orderMap.isEmpty()) return tracks
            tracks.sortedWith(compareBy<AudioTrack> { orderMap[it.uri.toString()] ?: Int.MAX_VALUE })
        } catch (_: Exception) {
            tracks
        }
    }

    fun groupIntoDeviceFolders(tracks: List<AudioTrack>): List<DeviceFolder> {
        return tracks.groupBy { it.folderName }
            .map { (folderName, trackList) ->
                val ordered = applySavedDeviceFolderOrder(folderName, trackList)
                DeviceFolder(
                    name = folderName,
                    path = ordered.firstOrNull()?.relativePath ?: folderName,
                    trackCount = ordered.size,
                    tracks = ordered
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    // --- User Custom Folders & Persistent Ordering ---
    fun getUserFolders(): Flow<List<UserFolder>> {
        return combine(
            dao.getAllFolders(),
            dao.getAllFolderTracks()
        ) { folderEntities, trackEntities ->
            val tracksByFolder = trackEntities.groupBy { it.folderId }
            folderEntities.map { entity ->
                val folderTracks = tracksByFolder[entity.id] ?: emptyList()
                UserFolder(
                    id = entity.id,
                    name = entity.name,
                    createdAt = entity.createdAt,
                    tracks = folderTracks.map { ft ->
                        AudioTrack(
                            id = ft.trackId,
                            uri = Uri.parse(ft.trackUri),
                            title = ft.trackTitle,
                            artist = ft.trackArtist,
                            album = ft.trackAlbum,
                            durationMs = ft.trackDurationMs,
                            folderName = entity.name,
                            albumId = ft.albumId,
                            dateAdded = ft.dateAdded
                        )
                    }
                )
            }
        }
    }

    fun getFolderTracksFlow(folderId: Long): Flow<List<AudioTrack>> {
        return dao.getTracksForFolder(folderId).map { entities ->
            entities.map { ft ->
                AudioTrack(
                    id = ft.trackId,
                    uri = Uri.parse(ft.trackUri),
                    title = ft.trackTitle,
                    artist = ft.trackArtist,
                    album = ft.trackAlbum,
                    durationMs = ft.trackDurationMs,
                    folderName = "",
                    albumId = ft.albumId,
                    dateAdded = ft.dateAdded
                )
            }
        }
    }

    suspend fun createUserFolder(name: String): Long = withContext(Dispatchers.IO) {
        val id = dao.insertFolder(FolderEntity(name = name.trim()))
        syncFoldersToPersistentFile()
        id
    }

    suspend fun renameUserFolder(folderId: Long, newName: String) = withContext(Dispatchers.IO) {
        val folder = dao.getFolderById(folderId)
        if (folder != null) {
            dao.updateFolder(folder.copy(name = newName.trim()))
            syncFoldersToPersistentFile()
        }
    }

    suspend fun deleteUserFolder(folderId: Long) = withContext(Dispatchers.IO) {
        dao.clearFolderTracks(folderId)
        dao.deleteFolder(folderId)
        syncFoldersToPersistentFile()
    }

    suspend fun addTracksToUserFolder(folderId: Long, tracks: List<AudioTrack>) = withContext(Dispatchers.IO) {
        val existing = dao.getTracksForFolderSync(folderId)
        var nextIndex = existing.size
        val entities = tracks.map { track ->
            FolderTrackEntity(
                folderId = folderId,
                trackUri = track.uri.toString(),
                trackId = track.id,
                orderIndex = nextIndex++,
                trackTitle = track.title,
                trackArtist = track.artist,
                trackDurationMs = track.durationMs,
                trackAlbum = track.album,
                albumId = track.albumId,
                dateAdded = track.dateAdded
            )
        }
        dao.insertFolderTracks(entities)
        syncFoldersToPersistentFile()
    }

    suspend fun removeTrackFromUserFolder(folderId: Long, trackUri: String) = withContext(Dispatchers.IO) {
        dao.deleteTrackFromFolder(folderId, trackUri)
        // Re-index remaining tracks
        val remaining = dao.getTracksForFolderSync(folderId)
        dao.updateFolderTrackOrder(folderId, remaining)
        syncFoldersToPersistentFile()
    }

    suspend fun updateFolderTrackOrder(folderId: Long, tracks: List<AudioTrack>) = withContext(Dispatchers.IO) {
        val entities = tracks.mapIndexed { index, track ->
            FolderTrackEntity(
                folderId = folderId,
                trackUri = track.uri.toString(),
                trackId = track.id,
                orderIndex = index,
                trackTitle = track.title,
                trackArtist = track.artist,
                trackDurationMs = track.durationMs,
                trackAlbum = track.album,
                albumId = track.albumId,
                dateAdded = track.dateAdded
            )
        }
        dao.updateFolderTrackOrder(folderId, entities)
        syncFoldersToPersistentFile()
    }

    // --- Track Playback Positions (Resume Feature) ---
    suspend fun saveTrackPosition(trackUri: String, positionMs: Long) = withContext(Dispatchers.IO) {
        dao.saveTrackPosition(
            TrackPositionEntity(
                trackUri = trackUri,
                positionMs = positionMs,
                updatedAt = System.currentTimeMillis()
            )
        )
        syncTrackPositionsToPersistentFile()
    }

    suspend fun getSavedPosition(trackUri: String): Long = withContext(Dispatchers.IO) {
        val dbPos = dao.getTrackPosition(trackUri)
        if (dbPos != null && dbPos > 0) {
            dbPos
        } else {
            val map = persistentStorage.loadTrackPositions()
            map[trackUri] ?: 0L
        }
    }

    // --- Folder Playback Positions (Resume Folder Feature) ---
    suspend fun saveFolderPosition(folderKey: String, trackUri: String, trackTitle: String, positionMs: Long) = withContext(Dispatchers.IO) {
        if (folderKey.isNotBlank() && trackUri.isNotBlank()) {
            dao.saveFolderPosition(
                FolderPositionEntity(
                    folderKey = folderKey,
                    trackUri = trackUri,
                    trackTitle = trackTitle,
                    positionMs = positionMs,
                    updatedAt = System.currentTimeMillis()
                )
            )
            syncFolderPositionsToPersistentFile()
        }
    }

    suspend fun getFolderPosition(folderKey: String): FolderPositionEntity? = withContext(Dispatchers.IO) {
        if (folderKey.isBlank()) return@withContext null
        val dbPos = dao.getFolderPosition(folderKey)
        if (dbPos != null) {
            dbPos
        } else {
            val list = persistentStorage.loadFolderPositions()
            list.find { it.folderKey == folderKey }
        }
    }

    suspend fun deleteFolderPosition(folderKey: String) = withContext(Dispatchers.IO) {
        dao.deleteFolderPosition(folderKey)
        syncFolderPositionsToPersistentFile()
    }

    // --- Rename Track ---
    suspend fun renameTrack(track: AudioTrack, newTitle: String): Boolean = withContext(Dispatchers.IO) {
        val trimmedTitle = newTitle.trim()
        if (trimmedTitle.isBlank()) return@withContext false

        try {
            // 1. Save custom title in local Room Database so it persists forever
            dao.saveCustomTrackName(
                TrackCustomNameEntity(
                    trackUri = track.uri.toString(),
                    customTitle = trimmedTitle
                )
            )
            syncCustomNamesToPersistentFile()

            // 2. Update folder track items in user folders
            dao.updateTrackTitleInFolders(track.uri.toString(), trimmedTitle)
            syncFoldersToPersistentFile()

            // 3. Attempt to update MediaStore if applicable (no crash if scoped storage restricts)
            if (track.uri.scheme == "content") {
                try {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.Audio.Media.TITLE, trimmedTitle)
                    }
                    context.contentResolver.update(track.uri, contentValues, null, null)
                } catch (e: Exception) {
                    // Ignored on Android 10+ scoped storage - Room custom name handles it perfectly
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // --- Delete Track ---
    suspend fun cleanupDeletedTrack(trackUri: String) = withContext(Dispatchers.IO) {
        try {
            dao.markTrackDeleted(DeletedTrackEntity(trackUri = trackUri))
            dao.removeTrackFromAllFolders(trackUri)
            dao.deleteTrackPosition(trackUri)
            dao.deleteCustomTrackName(trackUri)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun removeMultipleTracksFromUserFolder(folderId: Long, trackUris: List<String>) = withContext(Dispatchers.IO) {
        for (uri in trackUris) {
            dao.deleteTrackFromFolder(folderId, uri)
        }
        val remaining = dao.getTracksForFolderSync(folderId)
        dao.updateFolderTrackOrder(folderId, remaining)
        syncFoldersToPersistentFile()
    }

    suspend fun deleteMultipleTracks(tracks: List<AudioTrack>): DeleteResult = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext DeleteResult.Success

        val fileTracks = tracks.filter { it.uri.scheme == "file" }
        val contentTracks = tracks.filter { it.uri.scheme == "content" }

        // 1. Delete all file tracks directly
        for (ft in fileTracks) {
            val file = ft.uri.path?.let { File(it) }
            if (file != null && file.exists()) {
                file.delete()
            }
            cleanupDeletedTrack(ft.uri.toString())
        }

        if (contentTracks.isEmpty()) {
            return@withContext DeleteResult.Success
        }

        // 2. Delete content tracks via MediaStore
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intentSender = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    contentTracks.map { it.uri }
                ).intentSender
                return@withContext DeleteResult.RequiresUserConsent(intentSender)
            } catch (e: Exception) {
                // Fallback to individual deletes
            }
        }

        for (ct in contentTracks) {
            try {
                context.contentResolver.delete(ct.uri, null, null)
            } catch (e: Exception) {
                // Ignore
            }
            cleanupDeletedTrack(ct.uri.toString())
        }

        DeleteResult.Success
    }

    suspend fun deleteTrack(track: AudioTrack): DeleteResult = withContext(Dispatchers.IO) {
        val trackUriStr = track.uri.toString()
        try {
            // If it's a file:// URI (like demo tracks or local app files)
            if (track.uri.scheme == "file") {
                val file = track.uri.path?.let { File(it) }
                if (file != null && file.exists()) {
                    file.delete()
                }
                cleanupDeletedTrack(trackUriStr)
                return@withContext DeleteResult.Success
            }

            // For MediaStore content:// URIs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    val intentSender = MediaStore.createDeleteRequest(
                        context.contentResolver,
                        listOf(track.uri)
                    ).intentSender
                    return@withContext DeleteResult.RequiresUserConsent(intentSender)
                } catch (e: Exception) {
                    // Fallback to direct delete below
                }
            }

            val rows = context.contentResolver.delete(track.uri, null, null)
            if (rows > 0) {
                cleanupDeletedTrack(trackUriStr)
                DeleteResult.Success
            } else {
                cleanupDeletedTrack(trackUriStr)
                DeleteResult.Success
            }
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                DeleteResult.RequiresUserConsent(e.userAction.actionIntent.intentSender)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    val intentSender = MediaStore.createDeleteRequest(
                        context.contentResolver,
                        listOf(track.uri)
                    ).intentSender
                    DeleteResult.RequiresUserConsent(intentSender)
                } catch (ex: Exception) {
                    cleanupDeletedTrack(trackUriStr)
                    DeleteResult.Success
                }
            } else {
                cleanupDeletedTrack(trackUriStr)
                DeleteResult.Success
            }
        } catch (e: Exception) {
            cleanupDeletedTrack(trackUriStr)
            DeleteResult.Success
        }
    }

    // --- Settings ---
    fun getSettings(): Flow<AppSettingsEntity?> = dao.getSettings()

    suspend fun saveSettings(themeMode: String, accentColor: String) = withContext(Dispatchers.IO) {
        dao.saveSettings(
            AppSettingsEntity(
                id = 1,
                themeMode = themeMode,
                accentColor = accentColor
            )
        )
    }
}

sealed class DeleteResult {
    object Success : DeleteResult()
    data class RequiresUserConsent(val intentSender: IntentSender) : DeleteResult()
    data class Error(val message: String) : DeleteResult()
}
