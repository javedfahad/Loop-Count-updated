// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.ui.dialogs
//
// import androidx.compose.animation.core.animateFloatAsState
// import androidx.compose.animation.core.tween
// import androidx.compose.foundation.background
// import androidx.compose.foundation.layout.Arrangement
// import androidx.compose.foundation.layout.Box
// import androidx.compose.foundation.layout.Column
// import androidx.compose.foundation.layout.Row
// import androidx.compose.foundation.layout.Spacer
// import androidx.compose.foundation.layout.fillMaxWidth
// import androidx.compose.foundation.layout.height
// import androidx.compose.foundation.layout.padding
// import androidx.compose.foundation.layout.size
// import androidx.compose.foundation.layout.width
// import androidx.compose.foundation.rememberScrollState
// import androidx.compose.foundation.shape.CircleShape
// import androidx.compose.foundation.shape.RoundedCornerShape
// import androidx.compose.foundation.verticalScroll
// import androidx.compose.material.icons.Icons
// import androidx.compose.material.icons.filled.Check
// import androidx.compose.material.icons.filled.Close
// import androidx.compose.material.icons.filled.Mic
// import androidx.compose.material.icons.filled.Stop
// import androidx.compose.material3.Button
// import androidx.compose.material3.ButtonDefaults
// import androidx.compose.material3.CircularProgressIndicator
// import androidx.compose.material3.Icon
// import androidx.compose.material3.IconButton
// import androidx.compose.material3.MaterialTheme
// import androidx.compose.material3.OutlinedButton
// import androidx.compose.material3.OutlinedTextField
// import androidx.compose.material3.Surface
// import androidx.compose.material3.Text
// import androidx.compose.material3.TextButton
// import androidx.compose.runtime.Composable
// import androidx.compose.runtime.getValue
// import androidx.compose.runtime.mutableStateOf
// import androidx.compose.runtime.remember
// import androidx.compose.runtime.setValue
// import androidx.compose.ui.Alignment
// import androidx.compose.ui.Modifier
// import androidx.compose.ui.draw.clip
// import androidx.compose.ui.platform.testTag
// import androidx.compose.ui.text.font.FontWeight
// import androidx.compose.ui.text.style.TextAlign
// import androidx.compose.ui.unit.dp
// import androidx.compose.ui.unit.sp
// import androidx.compose.ui.window.Dialog
// import androidx.compose.ui.window.DialogProperties
// import com.example.ui.theme.GlassStyle
// import com.example.ui.theme.bouncyGlassTouch
// import com.example.util.VoiceEngineState
// import kotlin.math.abs
//
// /**
//  * Tuny Music offline voice command sheet powered by sherpa-onnx.
//  * Zero Google services, zero internet, zero audio saved or uploaded.
//  */
// @Composable
// fun VoiceListenDialog(
//     engineState: VoiceEngineState = VoiceEngineState.Idle,
//     amplitude: Float = 0f,
//     languageLabel: String = "English",
//     promptText: String? = null,
//     initialMessage: String? = null,
//     hasMicPermission: Boolean = true,
//     onStartListening: () -> Unit = {},
//     onStopAndTranscribe: () -> Unit = {},
//     onRequestMicPermission: () -> Unit = {},
//     onResult: (String) -> Unit,
//     onDismiss: () -> Unit
// ) {
//     var commandText by remember { mutableStateOf("") }
//
//     val isListening = engineState is VoiceEngineState.Listening
//     val isLoading = engineState is VoiceEngineState.LoadingModel
//     val isProcessing = engineState is VoiceEngineState.Processing
//     val errorMessage = (engineState as? VoiceEngineState.Error)?.message
//
//     val barWeights = remember { floatArrayOf(0.45f, 0.72f, 1.0f, 0.86f, 0.62f, 0.94f, 0.76f, 0.50f) }
//
//     Dialog(
//         onDismissRequest = onDismiss,
//         properties = DialogProperties(usePlatformDefaultWidth = true)
//     ) {
//         Surface(
//             shape = RoundedCornerShape(26.dp),
//             color = GlassStyle.floatingBarBackground(),
//             border = GlassStyle.luminousBorder(width = 1.2.dp, isHighlighted = isListening),
//             tonalElevation = 12.dp,
//             shadowElevation = 16.dp,
//             modifier = Modifier
//                 .fillMaxWidth()
//                 .testTag("voice_listen_dialog")
//         ) {
//             Column(
//                 modifier = Modifier
//                     .fillMaxWidth()
//                     .verticalScroll(rememberScrollState())
//                     .padding(horizontal = 20.dp, vertical = 18.dp),
//                 horizontalAlignment = Alignment.CenterHorizontally
//             ) {
//                 Row(
//                     modifier = Modifier.fillMaxWidth(),
//                     horizontalArrangement = Arrangement.SpaceBetween,
//                     verticalAlignment = Alignment.CenterVertically
//                 ) {
//                     Row(
//                         verticalAlignment = Alignment.CenterVertically,
//                         horizontalArrangement = Arrangement.spacedBy(8.dp)
//                     ) {
//                         Text(
//                             text = "Tuny Voice",
//                             style = MaterialTheme.typography.titleMedium,
//                             fontWeight = FontWeight.Bold,
//                             color = MaterialTheme.colorScheme.onSurface
//                         )
//                         Surface(
//                             shape = RoundedCornerShape(50),
//                             color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
//                         ) {
//                             Text(
//                                 text = "Offline • $languageLabel",
//                                 style = MaterialTheme.typography.labelSmall,
//                                 fontWeight = FontWeight.SemiBold,
//                                 color = MaterialTheme.colorScheme.onPrimaryContainer,
//                                 modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
//                             )
//                         }
//                     }
//                     IconButton(
//                         onClick = onDismiss,
//                         modifier = Modifier.testTag("voice_dialog_close_icon")
//                     ) {
//                         Icon(
//                             imageVector = Icons.Default.Close,
//                             contentDescription = "Close voice command dialog",
//                             tint = MaterialTheme.colorScheme.onSurfaceVariant
//                         )
//                     }
//                 }
//
//                 Spacer(modifier = Modifier.height(8.dp))
//
//                 // Multi-step follow-up banner (when waiting for step 2)
//                 if (!promptText.isNullOrBlank()) {
//                     Surface(
//                         shape = RoundedCornerShape(14.dp),
//                         color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
//                         modifier = Modifier
//                             .fillMaxWidth()
//                             .testTag("voice_followup_prompt")
//                     ) {
//                         Text(
//                             text = promptText,
//                             style = MaterialTheme.typography.bodySmall,
//                             fontWeight = FontWeight.SemiBold,
//                             color = MaterialTheme.colorScheme.onSecondaryContainer,
//                             textAlign = TextAlign.Center,
//                             modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
//                         )
//                     }
//                     Spacer(modifier = Modifier.height(10.dp))
//                 }
//
//                 // Live offline waveform & status indicator
//                 Surface(
//                     shape = RoundedCornerShape(18.dp),
//                     color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.52f),
//                     modifier = Modifier.fillMaxWidth()
//                 ) {
//                     Column(
//                         modifier = Modifier
//                             .fillMaxWidth()
//                             .padding(horizontal = 14.dp, vertical = 14.dp),
//                         horizontalAlignment = Alignment.CenterHorizontally,
//                         verticalArrangement = Arrangement.spacedBy(8.dp)
//                     ) {
//                         when {
//                             isLoading || isProcessing -> {
//                                 CircularProgressIndicator(
//                                     modifier = Modifier.size(30.dp),
//                                     strokeWidth = 3.dp,
//                                     color = MaterialTheme.colorScheme.primary
//                                 )
//                                 Text(
//                                     text = if (isLoading) "Starting offline engine..." else "Understanding...",
//                                     style = MaterialTheme.typography.bodySmall,
//                                     fontWeight = FontWeight.Medium,
//                                     color = MaterialTheme.colorScheme.onSurface
//                                 )
//                             }
//                             isListening -> {
//                                 Row(
//                                     horizontalArrangement = Arrangement.spacedBy(6.dp),
//                                     verticalAlignment = Alignment.CenterVertically,
//                                     modifier = Modifier.height(34.dp)
//                                 ) {
//                                     barWeights.forEachIndexed { index, weight ->
//                                         val phaseBoost = if (index % 2 == 0) 0.12f else -0.06f
//                                         val rawHeight = (0.18f + (amplitude.coerceIn(0f, 1f) * weight) + abs(phaseBoost) * amplitude)
//                                             .coerceIn(0.18f, 1.0f)
//                                         val animatedFraction by animateFloatAsState(
//                                             targetValue = rawHeight,
//                                             animationSpec = tween(durationMillis = 90),
//                                             label = "wave_bar_$index"
//                                         )
//                                         Box(
//                                             modifier = Modifier
//                                                 .width(6.dp)
//                                                 .height((34f * animatedFraction).dp)
//                                                 .clip(CircleShape)
//                                                 .background(MaterialTheme.colorScheme.primary)
//                                         )
//                                     }
//                                 }
//                                 Text(
//                                     text = "Listening... speak your command",
//                                     style = MaterialTheme.typography.bodySmall,
//                                     fontWeight = FontWeight.SemiBold,
//                                     color = MaterialTheme.colorScheme.primary
//                                 )
//                             }
//                             else -> {
//                                 val statusLine = errorMessage
//                                     ?: initialMessage
//                                     ?: if (!hasMicPermission) {
//                                         "Allow microphone access for hands-free offline voice, or type a command below."
//                                     } else {
//                                         "Tap Speak and say any command"
//                                     }
//                                 Icon(
//                                     imageVector = Icons.Default.Mic,
//                                     contentDescription = "Offline microphone",
//                                     tint = if (errorMessage != null) {
//                                         MaterialTheme.colorScheme.error
//                                     } else {
//                                         MaterialTheme.colorScheme.primary
//                                     },
//                                     modifier = Modifier.size(28.dp)
//                                 )
//                                 Text(
//                                     text = statusLine,
//                                     style = MaterialTheme.typography.bodySmall,
//                                     color = if (errorMessage != null) {
//                                         MaterialTheme.colorScheme.error
//                                     } else {
//                                         MaterialTheme.colorScheme.onSurfaceVariant
//                                     },
//                                     textAlign = TextAlign.Center
//                                 )
//                             }
//                         }
//
//                         // Primary mic action row
//                         if (isListening) {
//                             Button(
//                                 onClick = onStopAndTranscribe,
//                                 shape = RoundedCornerShape(14.dp),
//                                 colors = ButtonDefaults.buttonColors(
//                                     containerColor = MaterialTheme.colorScheme.primary,
//                                     contentColor = MaterialTheme.colorScheme.onPrimary
//                                 ),
//                                 modifier = Modifier
//                                     .fillMaxWidth()
//                                     .height(48.dp)
//                                     .bouncyGlassTouch(scaleDown = 0.92f, cornerRadius = 14.dp)
//                                     .testTag("voice_done_listening_btn")
//                             ) {
//                                 Icon(
//                                     imageVector = Icons.Default.Stop,
//                                     contentDescription = null,
//                                     modifier = Modifier.size(18.dp)
//                                 )
//                                 Spacer(modifier = Modifier.width(6.dp))
//                                 Text(
//                                     text = "Done",
//                                     fontWeight = FontWeight.SemiBold,
//                                     maxLines = 1
//                                 )
//                             }
//                         } else if (!isLoading && !isProcessing) {
//                             OutlinedButton(
//                                 onClick = {
//                                     if (hasMicPermission) onStartListening() else onRequestMicPermission()
//                                 },
//                                 shape = RoundedCornerShape(14.dp),
//                                 modifier = Modifier
//                                     .fillMaxWidth()
//                                     .height(48.dp)
//                                     .testTag("voice_speak_again_btn")
//                             ) {
//                                 Icon(
//                                     imageVector = Icons.Default.Mic,
//                                     contentDescription = null,
//                                     modifier = Modifier.size(18.dp)
//                                 )
//                                 Spacer(modifier = Modifier.width(8.dp))
//                                 Text(
//                                     text = if (!hasMicPermission) {
//                                         "Allow Mic"
//                                     } else if (promptText != null || initialMessage != null || errorMessage != null) {
//                                         "Speak Again"
//                                     } else {
//                                         "Speak"
//                                     },
//                                     fontWeight = FontWeight.SemiBold,
//                                     maxLines = 1
//                                 )
//                             }
//                         }
//                     }
//                 }
//
//                 Spacer(modifier = Modifier.height(10.dp))
//
//                 // Editable fallback text command box
//                 OutlinedTextField(
//                     value = commandText,
//                     onValueChange = { commandText = it },
//                     placeholder = {
//                         Text(
//                             text = "Or type / edit a command...",
//                             style = MaterialTheme.typography.bodySmall,
//                             color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
//                         )
//                     },
//                     shape = RoundedCornerShape(14.dp),
//                     minLines = 1,
//                     maxLines = 3,
//                     modifier = Modifier
//                         .fillMaxWidth()
//                         .testTag("voice_transcript_input")
//                 )
//
//                 Spacer(modifier = Modifier.height(10.dp))
//
//                 Surface(
//                     shape = RoundedCornerShape(14.dp),
//                     color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
//                     modifier = Modifier.fillMaxWidth()
//                 ) {
//                     Column(
//                         modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
//                         verticalArrangement = Arrangement.spacedBy(2.dp)
//                     ) {
//                         Text(
//                             text = "Try saying:",
//                             style = MaterialTheme.typography.labelSmall,
//                             fontWeight = FontWeight.Bold,
//                             color = MaterialTheme.colorScheme.primary
//                         )
//                         Text(
//                             text = "• \"Play baqura\" / \"In gym folder play song 5\"",
//                             fontSize = 11.5.sp,
//                             color = MaterialTheme.colorScheme.onSurfaceVariant
//                         )
//                         Text(
//                             text = "• \"Select baqura and create a folder\"",
//                             fontSize = 11.5.sp,
//                             color = MaterialTheme.colorScheme.onSurfaceVariant
//                         )
//                         Text(
//                             text = "• \"Change colour\" → then say \"Blue\"",
//                             fontSize = 11.5.sp,
//                             color = MaterialTheme.colorScheme.onSurfaceVariant
//                         )
//                         Text(
//                             text = "• \"Change effect break to ice\" / \"Open settings\"",
//                             fontSize = 11.5.sp,
//                             color = MaterialTheme.colorScheme.onSurfaceVariant
//                         )
//                     }
//                 }
//
//                 Spacer(modifier = Modifier.height(10.dp))
//
//                 Row(
//                     modifier = Modifier.fillMaxWidth(),
//                     horizontalArrangement = Arrangement.spacedBy(8.dp),
//                     verticalAlignment = Alignment.CenterVertically
//                 ) {
//                     TextButton(
//                         onClick = onDismiss,
//                         modifier = Modifier
//                             .weight(1f)
//                             .height(48.dp)
//                             .testTag("voice_dialog_cancel_btn")
//                     ) {
//                         Text(text = "Cancel", maxLines = 1)
//                     }
//
//                     Button(
//                         onClick = {
//                             val trimmed = commandText.trim()
//                             if (trimmed.isNotEmpty()) {
//                                 commandText = ""
//                                 onResult(trimmed)
//                             }
//                         },
//                         enabled = commandText.isNotBlank() && !isProcessing,
//                         shape = RoundedCornerShape(14.dp),
//                         colors = ButtonDefaults.buttonColors(
//                             containerColor = MaterialTheme.colorScheme.primary,
//                             contentColor = MaterialTheme.colorScheme.onPrimary
//                         ),
//                         modifier = Modifier
//                             .weight(1.25f)
//                             .height(48.dp)
//                             .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 14.dp)
//                             .testTag("voice_dialog_retry_btn")
//                     ) {
//                         Icon(
//                             imageVector = Icons.Default.Check,
//                             contentDescription = null,
//                             modifier = Modifier.size(18.dp)
//                         )
//                         Spacer(modifier = Modifier.width(6.dp))
//                         Text(
//                             text = "Run",
//                             fontWeight = FontWeight.SemiBold,
//                             maxLines = 1
//                         )
//                     }
//                 }
//
//                 Spacer(modifier = Modifier.height(6.dp))
//                 Text(
//                     text = "100% on-device • Never records or uploads audio",
//                     style = MaterialTheme.typography.labelSmall,
//                     color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
//                     textAlign = TextAlign.Center
//                 )
//             }
//         }
//     }
// }
