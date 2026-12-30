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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AudioTrack
import com.example.model.UserFolder
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle
import com.example.util.toProperTitleCase

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsDialog(
    track: AudioTrack,
    userFolders: List<UserFolder> = emptyList(),
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onResume: () -> Unit,
    onStopAfterThis: () -> Unit = {},
    onRepeatOptions: (() -> Unit)? = null,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onAddToFolder: ((Long) -> Unit)? = null,
    onCreateFolderWithTrack: ((String) -> Unit)? = null,
    onSelectMultiple: (() -> Unit)? = null
) {
    var isRenaming by remember { mutableStateOf(false) }
    var isConfirmingDelete by remember { mutableStateOf(false) }
    var isPickingFolder by remember { mutableStateOf(false) }
    var isCreatingFolder by remember { mutableStateOf(false) }
    var isSettingRingtone by remember { mutableStateOf(false) }
    var newFolderText by remember { mutableStateOf("") }
    var renameText by remember { mutableStateOf(track.displayTitle) }
    val jiggleScope = rememberCoroutineScope()

    if (isSettingRingtone) {
        RingtoneDialog(
            track = track,
            onDismiss = {
                isSettingRingtone = false
                onDismiss()
            }
        )
        return
    }

    if (isCreatingFolder) {
        ModalBottomSheet(
            onDismissRequest = { isCreatingFolder = false },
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
                    text = "New Custom Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = newFolderText,
                    onValueChange = { newFolderText = it },
                    label = { Text("Folder Name") },
                    placeholder = { Text("e.g. Focus Loops, Favorites") },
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
                        onClick = { isCreatingFolder = false },
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            if (newFolderText.isNotBlank()) {
                                onCreateFolderWithTrack?.invoke(newFolderText.toProperTitleCase())
                                isCreatingFolder = false
                                isPickingFolder = false
                                onDismiss()
                            }
                        },
                        enabled = newFolderText.isNotBlank(),
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                    ) {
                        Text("Create & Add", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        return
    }

    if (isPickingFolder) {
        ModalBottomSheet(
            onDismissRequest = { isPickingFolder = false },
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
                    text = "Add Track to Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Create New Folder Option
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GlassStyle.cardBackground(isHighlighted = true),
                    border = GlassStyle.luminousBorder(width = 1.dp, isHighlighted = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { isCreatingFolder = true }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "+ Create New Folder",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    }
                }

                if (userFolders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(modifier = Modifier.height(240.dp)) {
                        items(userFolders) { folder ->
                            val alreadyIn = folder.tracks.any { it.uri == track.uri }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !alreadyIn) {
                                        onAddToFolder?.invoke(folder.id)
                                        isPickingFolder = false
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderSpecial,
                                    contentDescription = null,
                                    tint = if (alreadyIn) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        fontWeight = FontWeight.Medium,
                                        color = if (alreadyIn) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (alreadyIn) "Already in folder" else "${folder.tracks.size} tracks",
                                        fontSize = 12.sp,
                                        color = if (alreadyIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { isPickingFolder = false },
                        modifier = Modifier.bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                    ) {
                        Text("Cancel")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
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
                    text = "Rename Audio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_text_field")
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { isRenaming = false }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            onRename(renameText.toProperTitleCase())
                            isRenaming = false
                            onDismiss()
                        },
                        modifier = Modifier.testTag("rename_confirm_button")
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
                    text = "Delete Audio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Are you sure you want to permanently delete \"${track.displayTitle}\" from your device? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { isConfirmingDelete = false }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            isConfirmingDelete = false
                            onDelete()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("delete_confirm_button")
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
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.displayArtist} • ${track.formattedDuration}",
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
                    title = "Play",
                    onClick = {
                        onPlay()
                        onDismiss()
                    },
                    testTag = "option_play"
                )

                OptionMenuItem(
                    icon = Icons.Default.Replay,
                    title = "Resume where you left",
                    subtitle = "Continue from saved playback position",
                    onClick = {
                        onResume()
                        onDismiss()
                    },
                    testTag = "option_resume"
                )

                OptionMenuItem(
                    icon = Icons.Default.Repeat,
                    title = "Repeat & Stop Options...",
                    onClick = {
                        onDismiss()
                        onRepeatOptions?.invoke()
                    },
                    testTag = "option_repeat_settings"
                )

                if (onSelectMultiple != null) {
                    OptionMenuItem(
                        icon = Icons.Default.Checklist,
                        title = "Select Multiple Songs",
                        subtitle = "Select multiple songs to batch share, folder, or delete",
                        onClick = {
                            onDismiss()
                            onSelectMultiple()
                        },
                        testTag = "option_select_multiple"
                    )
                }

                OptionMenuItem(
                    icon = Icons.Default.CreateNewFolder,
                    title = "Add to Folder...",
                    onClick = {
                        isPickingFolder = true
                    },
                    testTag = "option_add_to_folder"
                )

                OptionMenuItem(
                    painter = painterResource(id = R.drawable.ic_set_ringtone),
                    title = "Set as Ringtone...",
                    subtitle = "Trim start & stop seconds for phone tone",
                    onClick = {
                        isSettingRingtone = true
                    },
                    testTag = "option_set_as_ringtone"
                )

                OptionMenuItem(
                    icon = Icons.Default.DriveFileRenameOutline,
                    title = "Rename",
                    onClick = {
                        isRenaming = true
                    },
                    testTag = "option_rename"
                )

                OptionMenuItem(
                    icon = Icons.Default.Delete,
                    title = "Delete",
                    titleColor = MaterialTheme.colorScheme.error,
                    iconTint = MaterialTheme.colorScheme.error,
                    onClick = {
                        isConfirmingDelete = true
                    },
                    testTag = "option_delete"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                // Cancel Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp, bottom = 0.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { jiggleScope.runAfterJiggle { onDismiss() } },
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                            .testTag("option_cancel"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun OptionMenuItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    painter: Painter? = null,
    subtitle: String? = null,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    testTag: String = ""
) {
    val isDestructive = titleColor == MaterialTheme.colorScheme.error
    val itemScope = rememberCoroutineScope()
    var isPendingClick by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                if (!isPendingClick) {
                    isPendingClick = true
                    itemScope.runAfterJiggle(delayMs = 190L) {
                        isPendingClick = false
                        onClick()
                    }
                }
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDestructive) MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        else iconTint.copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (painter != null) {
                    Icon(
                        painter = painter,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = titleColor
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
