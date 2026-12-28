package com.example.ui.dialogs

import android.app.Activity
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import com.example.util.VoiceRecognizerHelper
import com.example.util.VoiceRecognizerHelper.EngineMode
import kotlinx.coroutines.delay

@Composable
fun VoiceListenDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val inAppAvailable = remember { VoiceRecognizerHelper.isInAppRecognitionAvailable(context) }
    val systemActivityAvailable = remember { VoiceRecognizerHelper.isSystemActivityAvailable(context) }

    var engineMode by remember { mutableStateOf(EngineMode.DEFAULT_SERVICE) }
    var activeEngineLabel by remember { mutableStateOf<String?>(null) }
    var recognizerInstance by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var engineGeneration by remember { mutableIntStateOf(0) }
    var sessionToken by remember { mutableIntStateOf(0) }

    var isReady by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var keepListening by remember { mutableStateOf(inAppAvailable) }
    var includeExplicitLanguage by remember { mutableStateOf(true) }
    var fullTranscript by remember { mutableStateOf("") }
    var partialText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }

    var restartDelayMs by remember { mutableStateOf<Long?>(null) }
    var fatalRetries by remember { mutableIntStateOf(0) }
    var quietTimeouts by remember { mutableIntStateOf(0) }
    var delivered by remember { mutableStateOf(false) }
    var activeSessionStartMs by remember { mutableStateOf(0L) }

    val combinedTranscript = remember(fullTranscript, partialText) {
        buildString {
            if (fullTranscript.isNotBlank()) append(fullTranscript.trim())
            if (partialText.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append(partialText.trim())
            }
        }
    }

    fun commitPartialIfAny() {
        val pending = partialText.trim()
        if (pending.isNotEmpty()) {
            fullTranscript = if (fullTranscript.isBlank()) pending else "$fullTranscript $pending"
            partialText = ""
        }
    }

    fun stopActiveListening(clearKeep: Boolean) {
        if (clearKeep) keepListening = false
        restartDelayMs = null
        sessionToken += 1
        isListening = false
        isReady = false
        rmsLevel = 0f
        commitPartialIfAny()
        runCatching { recognizerInstance?.cancel() }
    }

    fun submitTranscript() {
        val text = combinedTranscript.trim()
        if (text.isNotEmpty() && !delivered) {
            delivered = true
            stopActiveListening(clearKeep = true)
            onResult(text)
        }
    }

    fun appendChunk(chunk: String) {
        val cleaned = chunk.trim()
        if (cleaned.isEmpty()) return
        val lower = cleaned.lowercase()
        if (lower in setOf("cancel", "never mind", "close voice", "stop listening and close")) {
            stopActiveListening(clearKeep = true)
            onDismiss()
            return
        }
        val runSuffixRegex = Regex("""\s+(?:done|run command|execute|finish listening)$""")
        val shouldRunImmediately = lower in setOf("done", "run command", "execute", "finish listening") ||
            runSuffixRegex.containsMatchIn(lower)
        val trimmedChunk = cleaned.replace(
            Regex("""\s+(?:done|run command|execute|finish listening)$""", RegexOption.IGNORE_CASE),
            ""
        ).trim()
        if (trimmedChunk.isNotEmpty() &&
            trimmedChunk.lowercase() !in setOf("done", "run command", "execute", "finish listening")
        ) {
            fullTranscript = if (fullTranscript.isBlank()) trimmedChunk else "$fullTranscript $trimmedChunk"
        }
        partialText = ""
        if (shouldRunImmediately && fullTranscript.isNotBlank()) {
            submitTranscript()
        }
    }

    val fallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val matches = activityResult.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val top = matches?.firstOrNull()?.trim().orEmpty()
            if (top.isNotEmpty()) {
                errorMessage = null
                appendChunk(top)
                return@rememberLauncherForActivityResult
            }
        }
        if (fullTranscript.isBlank()) {
            errorMessage = "Tap Mic or System Mic to try again."
        }
        isListening = false
    }

    fun launchSystemSpeechFallback() {
        stopActiveListening(clearKeep = true)
        errorMessage = null
        runCatching {
            fallbackLauncher.launch(VoiceRecognizerHelper.buildSystemDialogIntent())
        }.onFailure {
            errorMessage = "No voice recognition app found. You can type your command below."
            isListening = false
        }
    }

    fun startNewSession(forceRecreateEngine: Boolean = false, nextMode: EngineMode? = null) {
        if (delivered || !inAppAvailable) return
        commitPartialIfAny()
        errorMessage = null
        keepListening = true
        restartDelayMs = null
        if (nextMode != null && nextMode != engineMode) {
            engineMode = nextMode
            engineGeneration += 1
            return
        }
        if (forceRecreateEngine) {
            engineGeneration += 1
            return
        }
        val recognizer = recognizerInstance
        if (recognizer == null) {
            engineGeneration += 1
            return
        }
        val currentToken = sessionToken + 1
        sessionToken = currentToken
        activeSessionStartMs = System.currentTimeMillis()
        isListening = true
        isReady = false
        rmsLevel = 0f
        val intent = VoiceRecognizerHelper.buildRecognizerIntent(
            context = context,
            includeExplicitLanguage = includeExplicitLanguage,
            preferOffline = engineMode == EngineMode.ON_DEVICE
        )
        runCatching {
            recognizer.startListening(intent)
        }.onFailure {
            isListening = false
            isReady = false
            if (fatalRetries < 2) {
                fatalRetries += 1
                restartDelayMs = 450L
            } else {
                keepListening = false
                errorMessage = "Could not start microphone. Tap System Mic below."
            }
        }
    }

    // Create & manage a reusable SpeechRecognizer instance per engine generation
    DisposableEffect(engineGeneration, inAppAvailable) {
        if (!inAppAvailable || delivered) {
            if (!inAppAvailable && systemActivityAvailable) {
                errorMessage = "Tap System Mic below to speak your command."
            } else if (!inAppAvailable) {
                errorMessage = "No voice service installed. You can type your command below."
            }
            return@DisposableEffect onDispose {}
        }

        val pair = VoiceRecognizerHelper.createRecognizer(context, engineMode)
        if (pair == null) {
            keepListening = false
            isListening = false
            errorMessage = "Voice service unavailable. Tap System Mic below."
            return@DisposableEffect onDispose {}
        }

        val (recognizer, actualMode) = pair
        recognizerInstance = recognizer
        activeEngineLabel = when (actualMode) {
            EngineMode.ON_DEVICE -> "Offline on-device mic"
            EngineMode.EXPLICIT_SERVICE -> "System speech service"
            EngineMode.DEFAULT_SERVICE -> null
        }

        val currentToken = sessionToken + 1
        sessionToken = currentToken

        recognizer.setRecognitionListener(object : RecognitionListener {
            private fun isStale(): Boolean = delivered || currentToken != sessionToken

            override fun onReadyForSpeech(params: Bundle?) {
                if (isStale()) return
                isReady = true
                isListening = true
                errorMessage = null
            }

            override fun onBeginningOfSpeech() {
                if (isStale()) return
                isReady = true
                isListening = true
                quietTimeouts = 0
                fatalRetries = 0
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (isStale()) return
                rmsLevel = VoiceRecognizerHelper.normalizeRms(rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                if (isStale()) return
                isListening = false
                rmsLevel = 0f
            }

            override fun onError(error: Int) {
                if (isStale()) return
                isListening = false
                isReady = false
                rmsLevel = 0f
                commitPartialIfAny()

                val quickFailure = (System.currentTimeMillis() - activeSessionStartMs) < 1_000L

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        if (keepListening && quietTimeouts < 6) {
                            quietTimeouts += 1
                            restartDelayMs = 320L
                        } else {
                            keepListening = false
                            errorMessage = VoiceRecognizerHelper.describeError(error)
                        }
                    }
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                        if (includeExplicitLanguage && fatalRetries < 2) {
                            includeExplicitLanguage = false
                            fatalRetries += 1
                            restartDelayMs = 300L
                        } else {
                            keepListening = false
                            errorMessage = VoiceRecognizerHelper.describeError(error)
                        }
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> {
                        if (actualMode != EngineMode.ON_DEVICE &&
                            VoiceRecognizerHelper.isOnDeviceAvailable(context) &&
                            fatalRetries < 2
                        ) {
                            fatalRetries += 1
                            engineMode = EngineMode.ON_DEVICE
                            engineGeneration += 1
                        } else {
                            keepListening = false
                            errorMessage = VoiceRecognizerHelper.describeError(error)
                        }
                    }
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
                    SpeechRecognizer.ERROR_AUDIO -> {
                        if (fatalRetries < 2 && (actualMode == EngineMode.DEFAULT_SERVICE || !quickFailure)) {
                            fatalRetries += 1
                            val next = if (actualMode == EngineMode.DEFAULT_SERVICE) {
                                EngineMode.EXPLICIT_SERVICE
                            } else {
                                actualMode
                            }
                            engineMode = next
                            restartDelayMs = 500L
                        } else {
                            keepListening = false
                            errorMessage = VoiceRecognizerHelper.describeError(error)
                        }
                    }
                    else -> {
                        keepListening = false
                        errorMessage = VoiceRecognizerHelper.describeError(error)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (isStale()) return
                isListening = false
                isReady = false
                rmsLevel = 0f
                fatalRetries = 0
                quietTimeouts = 0

                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (spoken.isNotEmpty()) {
                    partialText = ""
                    appendChunk(spoken)
                } else {
                    commitPartialIfAny()
                }

                if (!delivered && keepListening) {
                    restartDelayMs = 280L
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isStale()) return
                val preview = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (preview.isNotEmpty()) {
                    partialText = preview
                    quietTimeouts = 0
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        // Start listening immediately when this recognizer instance comes alive
        if (keepListening) {
            activeSessionStartMs = System.currentTimeMillis()
            isListening = true
            isReady = false
            val intent = VoiceRecognizerHelper.buildRecognizerIntent(
                context = context,
                includeExplicitLanguage = includeExplicitLanguage,
                preferOffline = actualMode == EngineMode.ON_DEVICE
            )
            runCatching {
                recognizer.startListening(intent)
            }.onFailure {
                isListening = false
                keepListening = false
                errorMessage = "Could not start microphone. Tap System Mic below."
            }
        }

        onDispose {
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
            if (recognizerInstance === recognizer) {
                recognizerInstance = null
            }
        }
    }

    // Backoff restart loop for seamless continuous listening
    LaunchedEffect(restartDelayMs, keepListening, delivered) {
        val waitMs = restartDelayMs
        if (waitMs != null && keepListening && !delivered && inAppAvailable) {
            delay(waitMs)
            if (keepListening && !delivered && restartDelayMs == waitMs) {
                restartDelayMs = null
                startNewSession(forceRecreateEngine = fatalRetries > 0)
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "voice_mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_pulse_scale"
    )
    val animatedRms by animateFloatAsState(
        targetValue = if (isListening) rmsLevel else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "voice_rms_level"
    )

    Dialog(
        onDismissRequest = {
            stopActiveListening(clearKeep = true)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = true)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = GlassStyle.floatingBarBackground(),
            border = GlassStyle.luminousBorder(width = 1.2.dp, isHighlighted = true),
            tonalElevation = 12.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_listen_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Voice Command",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "BETA",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            stopActiveListening(clearKeep = true)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("voice_dialog_close_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close voice command dialog",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Interactive Mic Orb
                val orbActive = isListening || (keepListening && restartDelayMs != null)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(94.dp)
                ) {
                    if (orbActive) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .graphicsLayer {
                                    val boost = pulseScale + (animatedRms * 0.25f)
                                    scaleX = boost
                                    scaleY = boost
                                    alpha = (0.28f + animatedRms * 0.25f).coerceAtMost(0.55f)
                                }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Surface(
                        onClick = {
                            fatalRetries = 0
                            quietTimeouts = 0
                            if (inAppAvailable) {
                                if (orbActive) {
                                    stopActiveListening(clearKeep = true)
                                } else {
                                    startNewSession(forceRecreateEngine = errorMessage != null)
                                }
                            } else {
                                launchSystemSpeechFallback()
                            }
                        },
                        shape = CircleShape,
                        color = if (orbActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier
                            .size(66.dp)
                            .bouncyGlassTouch(scaleDown = 0.86f, cornerRadius = 33.dp)
                            .testTag("voice_dialog_mic_orb")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (errorMessage != null && !orbActive) {
                                    Icons.Default.MicOff
                                } else {
                                    Icons.Default.Mic
                                },
                                contentDescription = if (orbActive) "Pause listening" else "Start listening",
                                tint = if (orbActive) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // Live RMS Audio Level Bars (proves the mic is hearing your voice)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(22.dp)
                ) {
                    val weights = listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f)
                    weights.forEach { weight ->
                        val barFraction = if (orbActive && isReady) {
                            (0.22f + animatedRms * weight * 0.78f).coerceIn(0.2f, 1f)
                        } else {
                            0.18f
                        }
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height((20f * barFraction).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (orbActive) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f + barFraction * 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                    }
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val statusText = when {
                    errorMessage != null -> errorMessage.orEmpty()
                    orbActive && !isReady -> "Starting microphone…"
                    orbActive && combinedTranscript.isNotEmpty() -> "Listening… tap Run when finished"
                    orbActive -> "Listening… speak clearly"
                    combinedTranscript.isNotEmpty() -> "Ready — tap Run or Mic to add more"
                    else -> "Paused — tap Mic to speak"
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (errorMessage != null || orbActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (errorMessage != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center
                )

                activeEngineLabel?.let { engineLabel ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = engineLabel,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Editable transcript box (review, fix words, or type directly)
                OutlinedTextField(
                    value = combinedTranscript,
                    onValueChange = { typed ->
                        fullTranscript = typed
                        partialText = ""
                    },
                    placeholder = {
                        Text(
                            text = "Your spoken command appears here (or type it)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_transcript_input")
                )

                if (systemActivityAvailable) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { launchSystemSpeechFallback() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_system_mic_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (errorMessage != null) "Use System Mic (Recommended)" else "Switch to System Mic",
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Try saying:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• \"Change effect from jiggle to frost\"",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• \"Open dual listen as host\" or \"join\"",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• \"Put songs 1 to 9 from gym in new folder xyz\"",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• \"Play [song] last 2 min\" / \"Resume [song]\"",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            if (fullTranscript.isNotBlank() || partialText.isNotBlank()) {
                                fullTranscript = ""
                                partialText = ""
                                fatalRetries = 0
                                quietTimeouts = 0
                                if (inAppAvailable) startNewSession(forceRecreateEngine = false)
                            } else {
                                stopActiveListening(clearKeep = true)
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_dialog_cancel_btn")
                    ) {
                        Text(
                            text = if (combinedTranscript.isNotEmpty()) "Clear" else "Cancel",
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = {
                            if (combinedTranscript.isNotBlank()) {
                                submitTranscript()
                            } else if (inAppAvailable) {
                                fatalRetries = 0
                                quietTimeouts = 0
                                startNewSession(forceRecreateEngine = errorMessage != null)
                            } else {
                                launchSystemSpeechFallback()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 14.dp)
                            .testTag("voice_dialog_retry_btn")
                    ) {
                        Icon(
                            imageVector = if (combinedTranscript.isNotBlank()) Icons.Default.Check else Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (combinedTranscript.isNotBlank()) "Done • Run" else "Listen",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
