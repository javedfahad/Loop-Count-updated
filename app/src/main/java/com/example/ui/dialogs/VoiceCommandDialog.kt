package com.example.ui.dialogs

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.playback.FolderLoopMode
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import kotlinx.coroutines.delay
import java.util.Locale

private fun buildSpeechIntent(languageTag: String): Intent {
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your full command, then tap Run")
        // Generous silence thresholds so long multi-part commands are not cut off mid-sentence
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 6_000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4_000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3_500L)
    }
}

private fun describeSpeechError(code: Int): String {
    return when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone could not record audio."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network issue while listening. Tap mic to continue."
        SpeechRecognizer.ERROR_NO_MATCH -> "Did not catch that. Keep speaking or tap mic."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice service is busy. Tap mic to retry."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Paused listening. Tap mic to add more."
        SpeechRecognizer.ERROR_SERVER -> "Voice service returned an error."
        else -> "Could not start voice input. Tap mic to retry."
    }
}

@Composable
fun VoiceListenDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val localeTag = remember { Locale.getDefault().toLanguageTag() }
    val recognitionAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }

    var isListening by remember { mutableStateOf(false) }
    var keepListening by remember { mutableStateOf(true) }
    var fullTranscript by remember { mutableStateOf("") }
    var partialText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var sessionCounter by remember { mutableIntStateOf(0) }
    var restartPending by remember { mutableStateOf(false) }
    var delivered by remember { mutableStateOf(false) }

    val combinedTranscript = remember(fullTranscript, partialText) {
        buildString {
            if (fullTranscript.isNotBlank()) append(fullTranscript.trim())
            if (partialText.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append(partialText.trim())
            }
        }
    }

    fun submitTranscript() {
        val text = combinedTranscript.trim()
        if (text.isNotEmpty() && !delivered) {
            delivered = true
            keepListening = false
            restartPending = false
            onResult(text)
        }
    }

    fun appendChunk(chunk: String) {
        val cleaned = chunk.trim()
        if (cleaned.isEmpty()) return
        val lower = cleaned.lowercase()
        if (lower == "cancel" || lower == "never mind" || lower == "close voice") {
            keepListening = false
            restartPending = false
            onDismiss()
            return
        }
        val runSuffixRegex = Regex("""\s+(?:done|run command|execute|finish listening)$""")
        val shouldRunImmediately = lower in setOf("done", "run command", "execute", "finish listening") ||
            runSuffixRegex.containsMatchIn(lower)
        val trimmedChunk = cleaned.replace(Regex("""\s+(?:done|run command|execute|finish listening)$""", RegexOption.IGNORE_CASE), "").trim()
        if (trimmedChunk.isNotEmpty() && trimmedChunk.lowercase() !in setOf("done", "run command", "execute", "finish listening")) {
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
                appendChunk(top)
                return@rememberLauncherForActivityResult
            }
        }
        errorMessage = "Tap mic to add more, or tap Run when ready."
        isListening = false
    }

    fun launchSystemSpeechFallback() {
        runCatching {
            fallbackLauncher.launch(buildSpeechIntent(localeTag))
        }.onFailure {
            errorMessage = "No voice recognition app found on this device."
            isListening = false
        }
    }

    // Smooth auto-restart loop so Android's internal silence timeout never cuts off long commands
    LaunchedEffect(restartPending, keepListening, delivered) {
        if (restartPending && keepListening && !delivered && recognitionAvailable) {
            delay(220L)
            if (keepListening && !delivered) {
                restartPending = false
                sessionCounter += 1
            }
        }
    }

    DisposableEffect(sessionCounter, recognitionAvailable, keepListening) {
        if (!keepListening || delivered) {
            isListening = false
            return@DisposableEffect onDispose {}
        }
        if (!recognitionAvailable) {
            errorMessage = "Tap the mic orb to speak, then tap Run."
            isListening = false
            return@DisposableEffect onDispose {}
        }

        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (recognizer == null) {
            errorMessage = "Could not open voice recognizer. Tap mic to retry."
            isListening = false
            return@DisposableEffect onDispose {}
        }

        partialText = ""
        errorMessage = null
        isListening = true

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                errorMessage = null
            }

            override fun onBeginningOfSpeech() {
                isListening = true
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                if (delivered) return
                val isQuietTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (isQuietTimeout && keepListening) {
                    // Keep listening seamlessly so the user can think or pause mid-command
                    restartPending = true
                } else {
                    errorMessage = describeSpeechError(error)
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                if (delivered) return
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotEmpty()) {
                    appendChunk(spoken)
                }
                if (!delivered && keepListening) {
                    // Continue listening until the user taps Run / Done or says "done"
                    restartPending = true
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val preview = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (preview.isNotEmpty()) {
                    partialText = preview
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        runCatching {
            recognizer.startListening(buildSpeechIntent(localeTag))
        }.onFailure {
            isListening = false
            errorMessage = "Could not start microphone. Tap mic to retry."
        }

        onDispose {
            runCatching { recognizer.stopListening() }
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "voice_mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_pulse_scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_pulse_alpha"
    )

    Dialog(
        onDismissRequest = {
            keepListening = false
            restartPending = false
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
                    .padding(horizontal = 22.dp, vertical = 20.dp),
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
                            keepListening = false
                            restartPending = false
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

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(96.dp)
                ) {
                    if (isListening || (keepListening && restartPending)) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .graphicsLayer {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                    alpha = pulseAlpha
                                }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Surface(
                        onClick = {
                            if (recognitionAvailable) {
                                errorMessage = null
                                keepListening = true
                                restartPending = false
                                sessionCounter += 1
                            } else {
                                launchSystemSpeechFallback()
                            }
                        },
                        shape = CircleShape,
                        color = if (isListening || (keepListening && restartPending)) {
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
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Keep speaking command",
                                tint = if (isListening || (keepListening && restartPending)) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val statusTitle = when {
                    errorMessage != null -> errorMessage ?: ""
                    combinedTranscript.isNotEmpty() -> "\"$combinedTranscript\""
                    isListening || keepListening -> "Listening… speak freely"
                    else -> "Paused"
                }

                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (combinedTranscript.isNotEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (errorMessage != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Stays open until you tap Run or say \"done\"",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Try saying:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• \"Change effect from jiggle to static\"",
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
                            text = "• \"Sort folder gym by length descending\"",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• \"Play song 8 from folder gym\" / \"Play [song] last 2 min\"",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                                errorMessage = null
                                keepListening = true
                                restartPending = false
                                sessionCounter += 1
                            } else {
                                keepListening = false
                                restartPending = false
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
                            } else if (recognitionAvailable) {
                                errorMessage = null
                                keepListening = true
                                restartPending = false
                                sessionCounter += 1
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

@Composable
fun VoiceFolderLoopChoiceDialog(
    folderName: String,
    trackCount: Int,
    loopCount: Int,
    onSelectMode: (FolderLoopMode) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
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
                .testTag("voice_folder_loop_choice_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "How should \"$folderName\" loop?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$trackCount ${if (trackCount == 1) "song" else "songs"} • $loopCount ${if (loopCount == 1) "time" else "times"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = { onSelectMode(FolderLoopMode.LOOP_ALL) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = GlassStyle.luminousBorder(width = 1.1.dp, isHighlighted = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 16.dp)
                        .testTag("voice_folder_loop_all_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All songs together",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Play whole folder for $loopCount ${if (loopCount == 1) "round" else "rounds"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                Surface(
                    onClick = { onSelectMode(FolderLoopMode.ONE_BY_ONE) },
                    shape = RoundedCornerShape(16.dp),
                    color = GlassStyle.cardBackground(),
                    border = GlassStyle.luminousBorder(width = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 16.dp)
                        .testTag("voice_folder_loop_one_by_one_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RepeatOne,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Each song ${loopCount}x, then next",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Repeat every song ${loopCount}x before moving on",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.End)
                        .height(48.dp)
                        .testTag("voice_folder_loop_cancel_btn")
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}
