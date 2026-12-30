package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalTwinColor
import com.example.ui.theme.bouncyGlassTouch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderItemCard(
    name: String,
    trackCount: Int,
    isUserFolder: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOptionsClick: () -> Unit,
    onQuickPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val activeTwin = LocalTwinColor.current
    val twinBrush = remember(activeTwin) {
        if (activeTwin.enabled) activeTwin.gradientBrush() else null
    }
    val twinBorderBrush = remember(activeTwin) {
        if (activeTwin.enabled) activeTwin.gradientBrush(alpha = 0.55f) else null
    }
    val accentTint = if (isUserFolder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val secondaryTint = if (isUserFolder) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val isTwinEnabled = activeTwin.enabled
    val rowBrush = remember(accentTint, secondaryTint, isTwinEnabled) {
        Brush.horizontalGradient(
            colors = if (isTwinEnabled) {
                listOf(accentTint.copy(alpha = 0.14f), secondaryTint.copy(alpha = 0.10f))
            } else {
                listOf(accentTint.copy(alpha = 0.10f), Color.Transparent)
            }
        )
    }
    val iconBrush = remember(accentTint, secondaryTint, isTwinEnabled) {
        Brush.linearGradient(
            colors = if (isTwinEnabled) {
                listOf(accentTint.copy(alpha = 0.24f), secondaryTint.copy(alpha = 0.20f))
            } else {
                listOf(accentTint.copy(alpha = 0.25f), accentTint.copy(alpha = 0.12f))
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.86f, cornerRadius = 22.dp)
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("folder_item_$name"),
        shape = RoundedCornerShape(22.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowBrush)
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconBrush)
                    .then(
                        if (twinBorderBrush != null) {
                            Modifier.border(
                                width = 1.dp,
                                brush = twinBorderBrush,
                                shape = RoundedCornerShape(16.dp)
                            )
                        } else {
                            Modifier.border(
                                width = 1.dp,
                                color = accentTint.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isUserFolder) Icons.Default.FolderSpecial else Icons.Default.Folder,
                    contentDescription = "Folder",
                    tint = if (twinBrush != null) Color.White else accentTint,
                    modifier = Modifier
                        .size(24.dp)
                        .then(
                            if (twinBrush != null) {
                                Modifier
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(brush = twinBrush, blendMode = BlendMode.SrcAtop)
                                    }
                            } else {
                                Modifier
                            }
                        )
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = name,
                    style = if (twinBrush != null) {
                        MaterialTheme.typography.bodyLarge.copy(brush = twinBrush)
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .border(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "$trackCount ${if (trackCount == 1) "track" else "tracks"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Play Button (full 48dp touch target with inner frosted circle)
            IconButton(
                onClick = onQuickPlayClick,
                modifier = Modifier
                    .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 24.dp)
                    .testTag("folder_play_$name")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isTwinEnabled) iconBrush
                            else Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .then(
                            if (twinBorderBrush != null) {
                                Modifier.border(width = 1.dp, brush = twinBorderBrush, shape = CircleShape)
                            } else {
                                Modifier.border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play folder",
                        tint = if (twinBrush != null) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .then(
                                if (twinBrush != null) {
                                    Modifier
                                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                        .drawWithContent {
                                            drawContent()
                                            drawRect(brush = twinBrush, blendMode = BlendMode.SrcAtop)
                                        }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }

            // More Options (full 48dp touch target with inner frosted circle)
            IconButton(
                onClick = onOptionsClick,
                modifier = Modifier
                    .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 24.dp)
                    .testTag("folder_options_$name")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Folder options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
