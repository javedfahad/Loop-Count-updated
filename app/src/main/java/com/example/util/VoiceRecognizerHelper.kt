package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/**
 * Helper for creating reliable Android [SpeechRecognizer] instances and intents
 * across OEM devices (Android 8–15+), including Google Speech Services, on-device
 * recognition, and system-activity fallback discovery.
 */
object VoiceRecognizerHelper {

    private const val TAG = "VoiceRecognizerHelper"

    enum class EngineMode {
        DEFAULT_SERVICE,
        EXPLICIT_SERVICE,
        ON_DEVICE
    }

    /**
     * Checks whether the system has any activity capable of handling
     * [RecognizerIntent.ACTION_RECOGNIZE_SPEECH] as a fallback dialog.
     */
    fun isSystemActivityAvailable(context: Context): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }
        return activities.isNotEmpty()
    }

    /**
     * Checks if Android 12+ on-device speech recognition is available.
     */
    fun isOnDeviceAvailable(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }
                .getOrDefault(false)
    }

    /**
     * Checks if any in-app recognition engine can likely be created.
     */
    fun isInAppRecognitionAvailable(context: Context): Boolean {
        if (runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            return true
        }
        if (isOnDeviceAvailable(context)) {
            return true
        }
        return findPreferredServiceComponent(context) != null
    }

    /**
     * Resolves an explicit [RecognitionService] component when the platform default
     * is missing or fails to bind (common on Samsung/Xiaomi/OnePlus Android 11–14).
     */
    fun findPreferredServiceComponent(context: Context): ComponentName? {
        val intent = Intent(RecognitionService.SERVICE_INTERFACE)
        val services = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentServices(intent, 0)
            }
        }.getOrNull().orEmpty()

        if (services.isEmpty()) return null

        val preferredOrder = listOf(
            "com.google.android.tts",
            "com.google.android.as",
            "com.google.android.googlequicksearchbox",
            "com.samsung.android.bixby.agent"
        )

        val picked = preferredOrder.firstNotNullOfOrNull { pkg ->
            services.firstOrNull { it.serviceInfo?.packageName == pkg }
        } ?: services.firstOrNull()

        val info = picked?.serviceInfo ?: return null
        return ComponentName(info.packageName, info.name)
    }

    /**
     * Creates a [SpeechRecognizer] using the requested [EngineMode], falling back
     * safely if the primary creation fails.
     */
    fun createRecognizer(
        context: Context,
        mode: EngineMode
    ): Pair<SpeechRecognizer, EngineMode>? {
        val appContext = context.applicationContext ?: context
        val order = when (mode) {
            EngineMode.DEFAULT_SERVICE -> listOf(
                EngineMode.DEFAULT_SERVICE,
                EngineMode.EXPLICIT_SERVICE,
                EngineMode.ON_DEVICE
            )
            EngineMode.EXPLICIT_SERVICE -> listOf(
                EngineMode.EXPLICIT_SERVICE,
                EngineMode.DEFAULT_SERVICE,
                EngineMode.ON_DEVICE
            )
            EngineMode.ON_DEVICE -> listOf(
                EngineMode.ON_DEVICE,
                EngineMode.DEFAULT_SERVICE,
                EngineMode.EXPLICIT_SERVICE
            )
        }

        for (candidate in order) {
            val created = when (candidate) {
                EngineMode.DEFAULT_SERVICE -> runCatching {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }.getOrElse {
                    runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
                }
                EngineMode.EXPLICIT_SERVICE -> {
                    val component = findPreferredServiceComponent(context)
                    if (component != null) {
                        runCatching {
                            SpeechRecognizer.createSpeechRecognizer(context, component)
                        }.getOrNull()
                    } else {
                        null
                    }
                }
                EngineMode.ON_DEVICE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isOnDeviceAvailable(context)) {
                        runCatching {
                            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                        }.getOrNull()
                    } else {
                        null
                    }
                }
            }
            if (created != null) {
                return created to candidate
            }
        }
        Log.w(TAG, "No SpeechRecognizer engine could be created on this device.")
        return null
    }

    /**
     * Builds the intent passed to [SpeechRecognizer.startListening].
     *
     * Avoids `EXTRA_PROMPT` (Activity-only) and overly aggressive silence-length
     * overrides that cause instant `ERROR_NO_MATCH` / `ERROR_SERVER` on several OEMs.
     */
    fun buildRecognizerIntent(
        context: Context,
        includeExplicitLanguage: Boolean,
        preferOffline: Boolean
    ): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            if (includeExplicitLanguage) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            }
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
    }

    /**
     * Builds the intent for launching the system's standalone voice input dialog
     * (`ActivityResultContracts.StartActivityForResult`).
     */
    fun buildSystemDialogIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your Tuny Music command")
        }
    }

    /**
     * Maps every [SpeechRecognizer] error code (including Android 12–13 codes) to
     * an actionable user message.
     */
    fun describeError(code: Int): String {
        return when (code) {
            SpeechRecognizer.ERROR_AUDIO ->
                "Microphone could not capture audio. Close other mic apps and tap retry."
            SpeechRecognizer.ERROR_CLIENT ->
                "Voice service reset. Tap Mic or try System Mic below."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone permission is required. Enable it in App Settings."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Network unavailable. Try System Mic or offline speech pack."
            SpeechRecognizer.ERROR_NO_MATCH ->
                "Did not catch any words. Speak clearly near the mic."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "Voice service is busy. Wait a moment and tap Mic."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "Listening paused — tap Mic to keep speaking."
            SpeechRecognizer.ERROR_SERVER ->
                "Voice service error. Tap System Mic below to speak."
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ->
                "Too many voice requests. Pause a moment and retry."
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                "Voice service disconnected. Tap Mic to reconnect."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "Language pack missing — retrying with device default."
            else -> "Could not start voice input (code $code). Try System Mic below."
        }
    }

    /**
     * Converts Android RMS decibel readings (roughly -2..10 dB) into a smooth 0..1 level.
     */
    fun normalizeRms(rmsdB: Float): Float {
        if (rmsdB.isNaN() || rmsdB.isInfinite()) return 0f
        return ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
    }
}
