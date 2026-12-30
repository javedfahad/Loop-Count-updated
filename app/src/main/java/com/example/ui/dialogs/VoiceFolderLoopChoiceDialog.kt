// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.ui.dialogs
//
// import androidx.compose.foundation.background
// import androidx.compose.foundation.layout.Arrangement
// import androidx.compose.foundation.layout.Box
// import androidx.compose.foundation.layout.Column
// import androidx.compose.foundation.layout.Row
// import androidx.compose.foundation.layout.fillMaxWidth
// import androidx.compose.foundation.layout.height
// import androidx.compose.foundation.layout.padding
// import androidx.compose.foundation.layout.size
// import androidx.compose.foundation.shape.CircleShape
// import androidx.compose.foundation.shape.RoundedCornerShape
// import androidx.compose.material.icons.Icons
// import androidx.compose.material.icons.filled.Repeat
// import androidx.compose.material.icons.filled.RepeatOne
// import androidx.compose.material3.Icon
// import androidx.compose.material3.MaterialTheme
// import androidx.compose.material3.Surface
// import androidx.compose.material3.Text
// import androidx.compose.material3.TextButton
// import androidx.compose.runtime.Composable
// import androidx.compose.ui.Alignment
// import androidx.compose.ui.Modifier
// import androidx.compose.ui.draw.clip
// import androidx.compose.ui.platform.testTag
// import androidx.compose.ui.text.font.FontWeight
// import androidx.compose.ui.unit.dp
// import androidx.compose.ui.window.Dialog
// import androidx.compose.ui.window.DialogProperties
// import com.example.playback.FolderLoopMode
// import com.example.ui.theme.GlassStyle
// import com.example.ui.theme.bouncyGlassTouch
//
// @Composable
// fun VoiceFolderLoopChoiceDialog(
//     folderName: String,
//     trackCount: Int,
//     loopCount: Int,
//     onSelectMode: (FolderLoopMode) -> Unit,
//     onDismiss: () -> Unit
// ) {
//     Dialog(
//         onDismissRequest = onDismiss,
//         properties = DialogProperties(usePlatformDefaultWidth = true)
//     ) {
//         Surface(
//             shape = RoundedCornerShape(26.dp),
//             color = GlassStyle.floatingBarBackground(),
//             border = GlassStyle.luminousBorder(width = 1.2.dp, isHighlighted = true),
//             tonalElevation = 12.dp,
//             shadowElevation = 16.dp,
//             modifier = Modifier
//                 .fillMaxWidth()
//                 .testTag("voice_folder_loop_choice_dialog")
//         ) {
//             Column(
//                 modifier = Modifier
//                     .fillMaxWidth()
//                     .padding(horizontal = 20.dp, vertical = 20.dp),
//                 verticalArrangement = Arrangement.spacedBy(12.dp)
//             ) {
//                 Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
//                     Text(
//                         text = "How should \"$folderName\" loop?",
//                         style = MaterialTheme.typography.titleMedium,
//                         fontWeight = FontWeight.Bold,
//                         color = MaterialTheme.colorScheme.onSurface
//                     )
//                     Text(
//                         text = "$trackCount ${if (trackCount == 1) "song" else "songs"} • $loopCount ${if (loopCount == 1) "time" else "times"}",
//                         style = MaterialTheme.typography.bodySmall,
//                         color = MaterialTheme.colorScheme.onSurfaceVariant
//                     )
//                 }
//
//                 Surface(
//                     onClick = { onSelectMode(FolderLoopMode.LOOP_ALL) },
//                     shape = RoundedCornerShape(16.dp),
//                     color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
//                     border = GlassStyle.luminousBorder(width = 1.1.dp, isHighlighted = true),
//                     modifier = Modifier
//                         .fillMaxWidth()
//                         .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 16.dp)
//                         .testTag("voice_folder_loop_all_btn")
//                 ) {
//                     Row(
//                         modifier = Modifier
//                             .fillMaxWidth()
//                             .padding(horizontal = 14.dp, vertical = 14.dp),
//                         verticalAlignment = Alignment.CenterVertically,
//                         horizontalArrangement = Arrangement.spacedBy(12.dp)
//                     ) {
//                         Box(
//                             contentAlignment = Alignment.Center,
//                             modifier = Modifier
//                                 .size(40.dp)
//                                 .clip(CircleShape)
//                                 .background(MaterialTheme.colorScheme.primary)
//                         ) {
//                             Icon(
//                                 imageVector = Icons.Default.Repeat,
//                                 contentDescription = null,
//                                 tint = MaterialTheme.colorScheme.onPrimary,
//                                 modifier = Modifier.size(22.dp)
//                             )
//                         }
//                         Column(modifier = Modifier.weight(1f)) {
//                             Text(
//                                 text = "All songs together",
//                                 style = MaterialTheme.typography.bodyLarge,
//                                 fontWeight = FontWeight.Bold,
//                                 color = MaterialTheme.colorScheme.onPrimaryContainer
//                             )
//                             Text(
//                                 text = "Play whole folder for $loopCount ${if (loopCount == 1) "round" else "rounds"}",
//                                 style = MaterialTheme.typography.bodySmall,
//                                 color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
//                             )
//                         }
//                     }
//                 }
//
//                 Surface(
//                     onClick = { onSelectMode(FolderLoopMode.ONE_BY_ONE) },
//                     shape = RoundedCornerShape(16.dp),
//                     color = GlassStyle.cardBackground(),
//                     border = GlassStyle.luminousBorder(width = 1.dp),
//                     modifier = Modifier
//                         .fillMaxWidth()
//                         .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 16.dp)
//                         .testTag("voice_folder_loop_one_by_one_btn")
//                 ) {
//                     Row(
//                         modifier = Modifier
//                             .fillMaxWidth()
//                             .padding(horizontal = 14.dp, vertical = 14.dp),
//                         verticalAlignment = Alignment.CenterVertically,
//                         horizontalArrangement = Arrangement.spacedBy(12.dp)
//                     ) {
//                         Box(
//                             contentAlignment = Alignment.Center,
//                             modifier = Modifier
//                                 .size(40.dp)
//                                 .clip(CircleShape)
//                                 .background(MaterialTheme.colorScheme.secondaryContainer)
//                         ) {
//                             Icon(
//                                 imageVector = Icons.Default.RepeatOne,
//                                 contentDescription = null,
//                                 tint = MaterialTheme.colorScheme.onSecondaryContainer,
//                                 modifier = Modifier.size(22.dp)
//                             )
//                         }
//                         Column(modifier = Modifier.weight(1f)) {
//                             Text(
//                                 text = "Each song ${loopCount}x, then next",
//                                 style = MaterialTheme.typography.bodyLarge,
//                                 fontWeight = FontWeight.Bold,
//                                 color = MaterialTheme.colorScheme.onSurface
//                             )
//                             Text(
//                                 text = "Repeat every song ${loopCount}x before moving on",
//                                 style = MaterialTheme.typography.bodySmall,
//                                 color = MaterialTheme.colorScheme.onSurfaceVariant
//                             )
//                         }
//                     }
//                 }
//
//                 TextButton(
//                     onClick = onDismiss,
//                     modifier = Modifier
//                         .align(Alignment.End)
//                         .height(48.dp)
//                         .testTag("voice_folder_loop_cancel_btn")
//                 ) {
//                     Text("Cancel")
//                 }
//             }
//         }
//     }
// }
