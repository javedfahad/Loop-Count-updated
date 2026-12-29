package com.example.widget

import android.content.Context
import com.example.ui.theme.ThemeAccent
import com.example.ui.theme.ThemeMode

/**
 * Persists the latest playback snapshot and theme mode/accent in SharedPreferences
 * so home screen widgets always show real track info and match the user's exact colors
 * immediately—even after process death or device reboot.
 */
object WidgetSnapshotStore {
    private const val PREFS_NAME = "tuny_widget_snapshot_prefs"
    private const val KEY_HAS_TRACK = "has_track"
    private const val KEY_TITLE = "title"
    private const val KEY_SUBTITLE = "subtitle"
    private const val KEY_ART_URI = "art_uri"
    private const val KEY_PLAYING = "is_playing"
    private const val KEY_REPEAT_TOTAL = "repeat_total"
    private const val KEY_REPEAT_REM = "repeat_rem"
    private const val KEY_STOP_AFTER = "stop_after"
    private const val KEY_FOLDER_LOOP = "folder_loop"
    private const val KEY_FOLDER_LOOP_LABEL = "folder_loop_label"
    private const val KEY_TIMER_ACTIVE = "timer_active"
    private const val KEY_TIMER_LABEL = "timer_label"
    private const val KEY_MAGIC = "magic_active"
    private const val KEY_SPEED = "playback_speed"

    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_COLOR = "accent_color"

    fun saveSnapshot(context: Context, snapshot: WidgetSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_TRACK, snapshot.hasTrack)
            .putString(KEY_TITLE, snapshot.title)
            .putString(KEY_SUBTITLE, snapshot.subtitle)
            .putString(KEY_ART_URI, snapshot.albumArtUri)
            .putBoolean(KEY_PLAYING, snapshot.isPlaying)
            .putInt(KEY_REPEAT_TOTAL, snapshot.repeatCountTotal)
            .putInt(KEY_REPEAT_REM, snapshot.remainingCount)
            .putBoolean(KEY_STOP_AFTER, snapshot.stopAfterFinish)
            .putBoolean(KEY_FOLDER_LOOP, snapshot.folderLoopActive)
            .putString(KEY_FOLDER_LOOP_LABEL, snapshot.folderLoopLabel)
            .putBoolean(KEY_TIMER_ACTIVE, snapshot.timerActive)
            .putString(KEY_TIMER_LABEL, snapshot.timerLabel)
            .putBoolean(KEY_MAGIC, snapshot.magicRemixActive)
            .putFloat(KEY_SPEED, snapshot.playbackSpeed)
            .apply()
    }

    fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSnapshot(
            hasTrack = prefs.getBoolean(KEY_HAS_TRACK, false),
            title = prefs.getString(KEY_TITLE, "Tuny Music") ?: "Tuny Music",
            subtitle = prefs.getString(KEY_SUBTITLE, "Tap to start listening") ?: "Tap to start listening",
            albumArtUri = prefs.getString(KEY_ART_URI, null),
            isPlaying = prefs.getBoolean(KEY_PLAYING, false),
            repeatCountTotal = prefs.getInt(KEY_REPEAT_TOTAL, 0),
            remainingCount = prefs.getInt(KEY_REPEAT_REM, 0),
            stopAfterFinish = prefs.getBoolean(KEY_STOP_AFTER, false),
            folderLoopActive = prefs.getBoolean(KEY_FOLDER_LOOP, false),
            folderLoopLabel = prefs.getString(KEY_FOLDER_LOOP_LABEL, "") ?: "",
            timerActive = prefs.getBoolean(KEY_TIMER_ACTIVE, false),
            timerLabel = prefs.getString(KEY_TIMER_LABEL, "") ?: "",
            magicRemixActive = prefs.getBoolean(KEY_MAGIC, false),
            playbackSpeed = prefs.getFloat(KEY_SPEED, 1.0f)
        )
    }

    fun saveTheme(context: Context, themeMode: ThemeMode, accentColor: ThemeAccent) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, themeMode.name)
            .putString(KEY_ACCENT_COLOR, accentColor.name)
            .apply()
    }

    fun loadThemeMode(context: Context): ThemeMode {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return try {
            ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name)
        } catch (_: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }
    }

    fun loadAccentColor(context: Context): ThemeAccent {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACCENT_COLOR, ThemeAccent.PURPLE.name)
        return try {
            ThemeAccent.valueOf(raw ?: ThemeAccent.PURPLE.name)
        } catch (_: IllegalArgumentException) {
            ThemeAccent.PURPLE
        }
    }
}
