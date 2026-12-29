package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.LoopCountDatabase
import com.example.data.repository.AudioRepository
import com.example.playback.AudioPlayerManager
import com.example.widget.WidgetPresentationHelper
import com.example.widget.WidgetSnapshotStore
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

class LoopCountApp : Application(), ImageLoaderFactory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: LoopCountDatabase by lazy {
        LoopCountDatabase.getDatabase(this)
    }

    val repository: AudioRepository by lazy {
        AudioRepository(this, database.dao())
    }

    val playerManager: AudioPlayerManager by lazy {
        AudioPlayerManager(this, repository)
    }

    val dualListenManager: com.example.sync.DualListenManager by lazy {
        com.example.sync.DualListenManager(this, playerManager)
    }

    companion object {
        lateinit var instance: LoopCountApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Keep home screen widgets synced with playback state without redrawing on position ticks
        appScope.launch {
            playerManager.state
                .map { state -> WidgetPresentationHelper.fromPlaybackState(state) }
                .distinctUntilChanged()
                .collect { snapshot ->
                    WidgetSnapshotStore.saveSnapshot(this@LoopCountApp, snapshot)
                    WidgetUpdater.updateAll(this@LoopCountApp, snapshot)
                }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15) // Limit memory cache to 15% of available app memory
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(20L * 1024 * 1024) // 20 MB max disk cache
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    /**
     * Cleans up temporary caches and trims memory.
     */
    fun clearAppCache() {
        try {
            val imageCacheDir = File(cacheDir, "image_cache")
            if (imageCacheDir.exists()) {
                imageCacheDir.deleteRecursively()
            }
            cacheDir.listFiles()?.forEach { file ->
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

