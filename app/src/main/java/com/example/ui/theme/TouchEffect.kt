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
    ICE(
        displayName = "Ice",
        subtitle = "Freezes pressed button in hard ice until next tap"
    ),
    FROST(
        displayName = "Frost",
        subtitle = "Crystalline frost creeps in from the edges until next tap"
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
        get() = this == ICE || this == FROST || this == CRACK
}

val LocalTouchEffect = staticCompositionLocalOf { TouchEffectMode.STATIC }

/**
 * Tracks currently active persistent touch effects (Ice, Frost, Crack) across the app.
 * - Normal controls share [GROUP_DEFAULT] (tapping a new control clears the previous one).
 * - Inside Repeat options, [GROUP_REPEAT_NUMBER] and [GROUP_REPEAT_STOP] can stay active
 *   together so both the selected repeat count and the Stop toggle show the effect at once.
 * - Every active effect automatically returns to normal after [AUTO_CLEAR_MS] (15 seconds).
 */
object ActiveTouchEffectTracker {
    const val AUTO_CLEAR_MS: Long = 15_000L
    const val GROUP_DEFAULT: String = "default"
    const val GROUP_REPEAT_NUMBER: String = "repeat_number"
    const val GROUP_REPEAT_STOP: String = "repeat_stop"

    private data class ActiveEntry(val token: Any, val timestampMs: Long)

    private val activeEntries = androidx.compose.runtime.mutableStateMapOf<String, ActiveEntry>()

    val activeId: Any?
        get() = activeEntries[GROUP_DEFAULT]?.token ?: activeEntries.values.firstOrNull()?.token

    fun activate(token: Any, group: String = GROUP_DEFAULT) {
        val now = android.os.SystemClock.uptimeMillis()
        if (group == GROUP_DEFAULT) {
            activeEntries.clear()
            activeEntries[GROUP_DEFAULT] = ActiveEntry(token, now)
        } else {
            activeEntries.remove(GROUP_DEFAULT)
            activeEntries[group] = ActiveEntry(token, now)
        }
    }

    fun isActive(token: Any): Boolean =
        activeEntries.values.any { it.token === token }

    fun activationTimeMs(token: Any): Long =
        activeEntries.values.firstOrNull { it.token === token }?.timestampMs ?: 0L

    fun clearGroup(group: String) {
        activeEntries.remove(group)
    }

    fun clearIfMatch(token: Any) {
        val keysToRemove = activeEntries.entries
            .filter { it.value.token === token }
            .map { it.key }
        keysToRemove.forEach { activeEntries.remove(it) }
    }

    fun clearIfStale(maxAgeMs: Long = 400L) {
        if (activeEntries.isEmpty()) return
        val now = android.os.SystemClock.uptimeMillis()
        val staleKeys = activeEntries.entries
            .filter { (now - it.value.timestampMs) > maxAgeMs }
            .map { it.key }
        staleKeys.forEach { activeEntries.remove(it) }
    }

    fun clear() {
        activeEntries.clear()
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
