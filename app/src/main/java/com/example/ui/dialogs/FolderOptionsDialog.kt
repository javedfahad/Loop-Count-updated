package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle
import com.example.util.toProperTitleCase

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderOptionsDialog(
    folderName: String,
    isUserFolder: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onResume: () -> Unit = onPlay,
    resumeSubtitle: String? = null,
    onMagicRemix: (() -> Unit)? = null,
    onPlayFor: (Int) -> Unit, // in minutes
    onRename: (String) -> Unit,
    onDelete: () -> Unit
) {
    var showTimerDialog by remember { mutableStateOf(false) }
    var isRenaming by remember { mutableStateOf(false) }
    var isConfirmingDelete by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(folderName) }
    val jiggleScope = rememberCoroutineScope()

    if (showTimerDialog) {
        FolderTimerDialog(
            folderName = folderName,
            onDismiss = { showTimerDialog = false },
            onConfirm = { minutes ->
                showTimerDialog = false
                onPlayFor(minutes)
                onDismiss()
            }
        )
        return
    }

    if (isRenaming) {
        ModalBottomSheet(
            onDismissRequest = { isRenaming = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Rename Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { jiggleScope.runAfterJiggle { isRenaming = false } },
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 14.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            val newName = renameText.toProperTitleCase()
                            jiggleScope.runAfterJiggle {
                                onRename(newName)
                                isRenaming = false
                                onDismiss()
                            }
                        },
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 14.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        return
    }

    if (isConfirmingDelete) {
        ModalBottomSheet(
            onDismissRequest = { isConfirmingDelete = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Delete Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Delete \"$folderName\"? This removes the custom folder list from Tuny Music. Your original audio files on the device will not be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { jiggleScope.runAfterJiggle { isConfirmingDelete = false } },
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 14.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            jiggleScope.runAfterJiggle {
                                isConfirmingDelete = false
                                onDelete()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 14.dp)
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        return
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassStyle.floatingBarBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedGlassBackdrop(
                modifier = Modifier.matchParentSize(),
                intensity = 0.72f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header with compact icon badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folderName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isUserFolder) "Custom Folder" else "Device Storage Folder",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(4.dp))

                // Menu items
                OptionMenuItem(
                    icon = Icons.Default.PlayArrow,
                    title = "Play from start",
                    onClick = {
                        onPlay()
                        onDismiss()
                    },
                    testTag = "folder_opt_play"
                )

                OptionMenuItem(
                    icon = Icons.Default.Replay,
                    title = "Resume where you left",
                    subtitle = resumeSubtitle ?: "Starts from last played track & position",
                    onClick = {
                        onResume()
                        onDismiss()
                    },
                    testTag = "folder_opt_resume"
                )

                if (onMagicRemix != null) {
                    OptionMenuItem(
                        icon = Icons.Default.AutoAwesome,
                        title = "Magic Remix (Beta) ✨",
                        subtitle = "Experimental (In Development) • Non-stop DJ mashup",
                        onClick = {
                            onMagicRemix()
                            onDismiss()
                        },
                        testTag = "folder_opt_magic_remix"
                    )
                }

                OptionMenuItem(
                    icon = Icons.Default.Timer,
                    title = "Play for...",
                    onClick = {
                        showTimerDialog = true
                    },
                    testTag = "folder_opt_play_for"
                )

                if (isUserFolder) {
                    OptionMenuItem(
                        icon = Icons.Default.DriveFileRenameOutline,
                        title = "Rename",
                        onClick = { isRenaming = true },
                        testTag = "folder_opt_rename"
                    )

                    OptionMenuItem(
                        icon = Icons.Default.Delete,
                        title = "Delete",
                        titleColor = MaterialTheme.colorScheme.error,
                        iconTint = MaterialTheme.colorScheme.error,
                        onClick = { isConfirmingDelete = true },
                        testTag = "folder_opt_delete"
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp, bottom = 0.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { jiggleScope.runAfterJiggle { onDismiss() } },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderTimerDialog(
    folderName: String,
    isTimerActive: Boolean = false,
    remainingTimeText: String = "",
    onDismiss: () -> Unit,
    onCancelTimer: (() -> Unit)? = null,
    onConfirm: (Int) -> Unit // minutes
) {
    var selectedOption by remember { mutableStateOf(30) } // default 30 min
    var isCustom by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("45") }
    val jiggleScope = rememberCoroutineScope()

    val presetOptions = listOf(
        15 to "15 minutes",
        30 to "30 minutes",
        60 to "1 hour",
        120 to "2 hours"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassStyle.floatingBarBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) }
    ) {
        val activeTwin = com.example.ui.theme.LocalTwinColor.current
        val titleTwinBrush = remember(activeTwin) {
            if (activeTwin.enabled) activeTwin.gradientBrush() else null
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedGlassBackdrop(
                modifier = Modifier.matchParentSize(),
                intensity = 0.78f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Play Folder for...",
                    style = if (titleTwinBrush != null) {
                        MaterialTheme.typography.titleLarge.copy(brush = titleTwinBrush)
                    } else {
                        MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                    },
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Folder loops continuously while time remains. Current song always finishes completely with a gentle fade-out (no new song starts if 1m 30s or less is left).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isTimerActive && onCancelTimer != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        onClick = { jiggleScope.runAfterJiggle { onCancelTimer() } },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                            .testTag("folder_timer_cancel_active")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (remainingTimeText.isNotBlank()) "Timer Active ($remainingTimeText left)" else "Timer Active",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Cancel Timer",
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presetOptions.forEach { (mins, label) ->
                        val isSelected = !isCustom && selectedOption == mins
                        Surface(
                            onClick = {
                                isCustom = false
                                selectedOption = mins
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = GlassStyle.cardBackground(isSelected = isSelected),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = GlassStyle.luminousBorder(
                                width = if (isSelected) 1.3.dp else 1.dp,
                                isSelected = isSelected
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                                .testTag("folder_timer_preset_$mins")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        isCustom = false
                                        selectedOption = mins
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = MaterialTheme.colorScheme.primary,
                                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = 20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Custom option
                    Surface(
                        onClick = { isCustom = true },
                        shape = RoundedCornerShape(14.dp),
                        color = GlassStyle.cardBackground(isSelected = isCustom),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = GlassStyle.luminousBorder(
                            width = if (isCustom) 1.3.dp else 1.dp,
                            isSelected = isCustom
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                            .testTag("folder_timer_custom_option")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isCustom,
                                onClick = { isCustom = true },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MaterialTheme.colorScheme.primary,
                                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.bouncyGlassTouch(scaleDown = 0.78f, cornerRadius = 20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Custom minutes",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isCustom) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (isCustom) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customText,
                        onValueChange = {
                            if (it.all { char -> char.isDigit() }) {
                                customText = it
                            }
                        },
                        label = { Text("Minutes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { jiggleScope.runAfterJiggle { onDismiss() } },
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 14.dp)
                            .testTag("folder_timer_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            val minutes = if (isCustom) {
                                customText.toIntOrNull()?.coerceAtLeast(1) ?: 30
                            } else {
                                selectedOption
                            }
                            jiggleScope.runAfterJiggle { onConfirm(minutes) }
                        },
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.82f, cornerRadius = 14.dp)
                            .testTag("folder_timer_start_button")
                    ) {
                        Text("Start Timer", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
