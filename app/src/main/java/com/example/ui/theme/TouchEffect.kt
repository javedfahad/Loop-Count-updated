package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * App-wide interaction & motion effect preset controlled from Appearance -> Effects.
 * Add new enum entries here to make new motion styles available automatically.
 */
enum class TouchEffectMode(
    val displayName: String,
    val subtitle: String
) {
    JIGGLE(
        displayName = "Jiggle",
        subtitle = "Playful rubber bounce, stretch & glass flash everywhere"
    ),
    PULSE(
        displayName = "Pulse",
        subtitle = "Smooth breathing zoom & glowing ripple ring on tap"
    ),
    GLOW(
        displayName = "Glow",
        subtitle = "Bright liquid-glass light sweep with zero wobble"
    ),
    SNAP(
        displayName = "Snap Pop",
        subtitle = "Fast, crisp button pop & sharp card lift"
    ),
    FROST(
        displayName = "Frost",
        subtitle = "Freezes pressed button in hard ice until next tap"
    ),
    CRACK(
        displayName = "Crack",
        subtitle = "Hard-press glass cracks that stay until next tap"
    ),
    STATIC(
        displayName = "Static",
        subtitle = "Clean, instant taps & swipes with no wobble"
    );

    val isAnimated: Boolean
        get() = this != STATIC

    val isPersistentOverlay: Boolean
        get() = this == FROST || this == CRACK
}

val LocalTouchEffect = staticCompositionLocalOf { TouchEffectMode.STATIC }

/**
 * Tracks the single currently frozen (Frost) or shattered (Crack) control across the app.
 * The effect stays locked on that button/card until the user taps another control
 * or the screen/tab containing it closes.
 */
object ActiveTouchEffectTracker {
    var activeId: Any? by mutableStateOf(null)
        private set
    private var activeTimestampMs: Long = 0L

    fun activate(token: Any) {
        activeId = token
        activeTimestampMs = android.os.SystemClock.uptimeMillis()
    }

    fun clearIfMatch(token: Any) {
        if (activeId === token) {
            activeId = null
        }
    }

    fun clearIfStale(maxAgeMs: Long = 400L) {
        if (activeId == null) return
        val age = android.os.SystemClock.uptimeMillis() - activeTimestampMs
        if (age > maxAgeMs) {
            activeId = null
        }
    }

    fun clear() {
        activeId = null
    }
}

/**
 * Lightweight mirror of the active [TouchEffectMode] for non-Composable helpers
 * like [kotlinx.coroutines.CoroutineScope.runAfterJiggle].
 */
object TouchEffectState {
    @Volatile
    var currentMode: TouchEffectMode = TouchEffectMode.STATIC

    val isJiggleEnabled: Boolean
        get() = currentMode == TouchEffectMode.JIGGLE
}

object EffectPreferences {
    private const val PREFS_NAME = "tuny_effect_prefs"
    private const val KEY_TOUCH_EFFECT_MODE = "touch_effect_mode"

    fun load(context: Context): TouchEffectMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TOUCH_EFFECT_MODE, null)
        if (raw != null) {
            return try {
                TouchEffectMode.valueOf(raw)
            } catch (_: IllegalArgumentException) {
                TouchEffectMode.STATIC
            }
        }
        val initialMode = if (isUpdatedFromOlderVersion(context)) {
            TouchEffectMode.JIGGLE
        } else {
            TouchEffectMode.STATIC
        }
        save(context, initialMode)
        return initialMode
    }

    fun save(context: Context, mode: TouchEffectMode) {
        TouchEffectState.currentMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOUCH_EFFECT_MODE, mode.name)
            .apply()
    }

    private fun isUpdatedFromOlderVersion(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.lastUpdateTime > info.firstInstallTime
        } catch (_: Exception) {
            false
        }
    }
}
