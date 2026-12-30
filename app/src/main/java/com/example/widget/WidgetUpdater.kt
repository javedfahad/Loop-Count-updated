package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.playback.PlaybackState

/**
 * Central coordinator that builds RemoteViews for all 5 Tuny Music home screen widgets,
 * pushes playback & Twin Color theme updates, counts active widgets, and handles
 * Android 8+ one-tap pinning.
 */
object WidgetUpdater {

    fun updateFromState(context: Context, state: PlaybackState) {
        val snapshot = WidgetPresentationHelper.fromPlaybackState(state)
        WidgetSnapshotStore.saveSnapshot(context, snapshot)
        updateAll(context, snapshot)
    }

    fun updateAll(context: Context, snapshot: WidgetSnapshot = WidgetSnapshotStore.loadSnapshot(context)) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val palette = WidgetThemeRenderer.resolvePalette(appContext)

        TunyWidgetType.entries.forEach { type ->
            val component = ComponentName(appContext, providerClassFor(type))
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val views = buildRemoteViews(appContext, type, snapshot, palette)
                ids.forEach { id ->
                    try {
                        manager.updateAppWidget(id, views)
                    } catch (_: Exception) {
                        // Ignore stale launcher widget IDs
                    }
                }
            }
        }
    }

    fun updateType(
        context: Context,
        type: TunyWidgetType,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val snapshot = WidgetSnapshotStore.loadSnapshot(appContext)
        val palette = WidgetThemeRenderer.resolvePalette(appContext)
        val views = buildRemoteViews(appContext, type, snapshot, palette)
        appWidgetIds.forEach { id ->
            try {
                manager.updateAppWidget(id, views)
            } catch (_: Exception) {
            }
        }
    }

    fun countPlacedWidgets(context: Context): Int {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return 0
        return TunyWidgetType.entries.sumOf { type ->
            manager.getAppWidgetIds(ComponentName(appContext, providerClassFor(type))).size
        }
    }

    /**
     * Requests the launcher to pin a widget onto the home screen (Android 8.0+).
     * Returns true if the request was accepted by the launcher.
     */
    fun requestPin(context: Context, type: TunyWidgetType): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        return try {
            val component = ComponentName(appContext, providerClassFor(type))
            val preview = buildRemoteViews(
                appContext,
                type,
                WidgetSnapshotStore.loadSnapshot(appContext),
                WidgetThemeRenderer.resolvePalette(appContext)
            )
            val extras = android.os.Bundle().apply {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview)
            }
            manager.requestPinAppWidget(component, extras, null)
        } catch (_: Exception) {
            false
        }
    }

    fun providerClassFor(type: TunyWidgetType): Class<*> = when (type) {
        TunyWidgetType.CAPSULE -> CapsuleWidgetProvider::class.java
        TunyWidgetType.SEARCH_PLAY -> SearchPlayWidgetProvider::class.java
        TunyWidgetType.SHORTCUTS -> ShortcutsWidgetProvider::class.java
        TunyWidgetType.MEDIUM -> MediumWidgetProvider::class.java
        TunyWidgetType.LARGE -> LargeWidgetProvider::class.java
    }

    private fun buildRemoteViews(
        context: Context,
        type: TunyWidgetType,
        snapshot: WidgetSnapshot,
        palette: WidgetThemeRenderer.ResolvedWidgetPalette
    ): RemoteViews {
        val layoutRes = when (type) {
            TunyWidgetType.CAPSULE -> R.layout.widget_capsule
            TunyWidgetType.SEARCH_PLAY -> R.layout.widget_search_play
            TunyWidgetType.SHORTCUTS -> R.layout.widget_shortcuts
            TunyWidgetType.MEDIUM -> R.layout.widget_medium
            TunyWidgetType.LARGE -> R.layout.widget_large
        }
        val views = RemoteViews(context.packageName, layoutRes)

        val (bgW, bgH, bgRadius, artSize, artRadius) = when (type) {
            TunyWidgetType.CAPSULE -> WidgetDims(480, 128, 64f, 96, 48f)
            TunyWidgetType.SEARCH_PLAY -> WidgetDims(560, 260, 44f, 120, 26f)
            TunyWidgetType.SHORTCUTS -> WidgetDims(560, 260, 44f, 112, 24f)
            TunyWidgetType.MEDIUM -> WidgetDims(560, 260, 44f, 200, 32f)
            TunyWidgetType.LARGE -> WidgetDims(560, 560, 52f, 480, 36f)
        }

        val backdrop = WidgetThemeRenderer.renderBackdrop(palette, bgW, bgH, bgRadius)
        views.setImageViewBitmap(R.id.widget_bg, backdrop)

        val artwork = WidgetThemeRenderer.renderArtworkOrPlaceholder(
            context = context,
            artUriString = snapshot.albumArtUri,
            palette = palette,
            sizePx = artSize,
            cornerRadiusPx = artRadius
        )
        views.setImageViewBitmap(R.id.widget_art, artwork)

        // Title & subtitle
        views.setTextViewText(R.id.widget_title, snapshot.title)
        views.setTextViewText(R.id.widget_subtitle, snapshot.subtitle)
        views.setTextColor(R.id.widget_title, palette.textPrimary)
        views.setTextColor(R.id.widget_subtitle, palette.textSecondary)

        // Play / Pause & Next
        val playIcon = if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        views.setImageViewResource(R.id.widget_btn_play_pause, playIcon)
        views.setOnClickPendingIntent(
            R.id.widget_btn_play_pause,
            actionPendingIntent(context, WidgetActionReceiver.ACTION_PLAY_PAUSE, 100 + type.ordinal * 10)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_next,
            actionPendingIntent(context, WidgetActionReceiver.ACTION_NEXT, 101 + type.ordinal * 10)
        )

        // Common tap-to-open area
        val openAppIntent = launchPendingIntent(
            context,
            WidgetDestination.NOW_PLAYING,
            200 + type.ordinal * 10
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_art, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_text_area, openAppIntent)

        // Per-style controls
        when (type) {
            TunyWidgetType.CAPSULE -> {
                // Minimal pill — art, title, play/pause, next already wired
            }

            TunyWidgetType.SEARCH_PLAY -> {
                views.setOnClickPendingIntent(
                    R.id.widget_btn_prev,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_PREV, 102 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_search_bar,
                    launchPendingIntent(context, WidgetDestination.SEARCH, 202 + type.ordinal * 10)
                )
                // DISABLED (Voice Commands removed)
                // views.setOnClickPendingIntent(
                //     R.id.widget_btn_voice_inline,
                //     launchPendingIntent(context, WidgetDestination.VOICE, 203 + type.ordinal * 10)
                // )
            }

            TunyWidgetType.SHORTCUTS -> {
                views.setOnClickPendingIntent(
                    R.id.widget_btn_prev,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_PREV, 102 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_shortcut_folders,
                    launchPendingIntent(context, WidgetDestination.FOLDERS, 202 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_shortcut_recordings,
                    launchPendingIntent(context, WidgetDestination.RECORDINGS, 203 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_shortcut_search,
                    launchPendingIntent(context, WidgetDestination.SEARCH, 204 + type.ordinal * 10)
                )
                // DISABLED (Voice Commands removed)
                // views.setOnClickPendingIntent(
                //     R.id.widget_shortcut_voice,
                //     launchPendingIntent(context, WidgetDestination.VOICE, 204 + type.ordinal * 10)
                // )
                views.setOnClickPendingIntent(
                    R.id.widget_shortcut_repeat,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_REPEAT, 103 + type.ordinal * 10)
                )
            }

            TunyWidgetType.MEDIUM -> {
                views.setTextViewText(R.id.widget_badge, snapshot.loopBadgeLabel)
                views.setTextViewText(R.id.widget_btn_speed, snapshot.speedLabel)
                views.setOnClickPendingIntent(
                    R.id.widget_btn_prev,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_PREV, 102 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_repeat,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_REPEAT, 103 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_speed,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_SPEED, 104 + type.ordinal * 10)
                )
            }

            TunyWidgetType.LARGE -> {
                views.setTextViewText(R.id.widget_badge, snapshot.loopBadgeLabel)
                views.setTextViewText(R.id.widget_btn_speed, snapshot.speedLabel)
                views.setOnClickPendingIntent(
                    R.id.widget_btn_prev,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_PREV, 102 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_repeat,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_REPEAT, 103 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_speed,
                    actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_SPEED, 104 + type.ordinal * 10)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_search_corner,
                    launchPendingIntent(context, WidgetDestination.SEARCH, 202 + type.ordinal * 10)
                )
            }
        }

        return views
    }

    private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun launchPendingIntent(
        context: Context,
        destination: WidgetDestination,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WidgetPresentationHelper.EXTRA_WIDGET_DESTINATION, destination.key)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private data class WidgetDims(
        val bgW: Int,
        val bgH: Int,
        val bgRadius: Float,
        val artSize: Int,
        val artRadius: Float
    )
}
