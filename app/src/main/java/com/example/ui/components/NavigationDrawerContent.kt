package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.LocalAccentColor
import com.example.ui.theme.LocalTwinColor
import com.example.ui.theme.ThemeAccent
import com.example.ui.theme.bouncyGlassTouch
import com.example.ui.theme.runAfterJiggle

@Composable
fun NavigationDrawerContent(
    onOpenDualListen: () -> Unit,
    onNavigateToRecordings: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToWidgets: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(20.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Brand Header Bento Box
            val activeAccent = LocalAccentColor.current
            val activeTwin = LocalTwinColor.current
            val isSingleColor = !activeTwin.enabled && activeAccent != ThemeAccent.NONE
            val headerTwinBrush = if (activeTwin.enabled) activeTwin.gradientBrush() else null
            val headerSolidColor = if (isSingleColor) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassStyle.cardBackground(isHighlighted = true),
                border = GlassStyle.luminousBorder(width = 1.2.dp, isHighlighted = true),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoopifyLogo(
                        size = 46.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Tuny Music",
                            style = if (headerTwinBrush != null) {
                                MaterialTheme.typography.titleMedium.copy(brush = headerTwinBrush)
                            } else {
                                MaterialTheme.typography.titleMedium.copy(color = headerSolidColor)
                            },
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Precision Looper",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(12.dp))

            // Navigation Items (Alphabetical A → Z)
            DrawerNavItem(
                icon = Icons.Default.Info,
                title = "About Tuny Music",
                subtitle = "Version & Feature Guide",
                onClick = {
                    onCloseDrawer()
                    onNavigateToAbout()
                },
                testTag = "drawer_item_about"
            )

            Spacer(modifier = Modifier.height(6.dp))

            DrawerNavItem(
                icon = Icons.Default.Palette,
                title = "Appearance",
                subtitle = "Themes & Accent colors",
                onClick = {
                    onCloseDrawer()
                    onNavigateToAppearance()
                },
                testTag = "drawer_item_appearance"
            )

            // Direct-release only items (hidden automatically when DIRECT_RELEASE = false for Play Store)
            if (BuildConfig.DIRECT_RELEASE) {
                Spacer(modifier = Modifier.height(6.dp))

                DrawerNavItem(
                    icon = Icons.Default.SystemUpdate,
                    title = "Check for Update",
                    subtitle = "Website • v${BuildConfig.VERSION_NAME}",
                    iconTint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        onCloseDrawer()
                        onCheckForUpdate()
                    },
                    testTag = "drawer_item_check_update"
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            DrawerNavItem(
                icon = Icons.Default.Headphones,
                title = "Dual Listen",
                subtitle = "Listen together nearby",
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = {
                    onCloseDrawer()
                    onOpenDualListen()
                },
                testTag = "drawer_item_dual_listen"
            )

            Spacer(modifier = Modifier.height(6.dp))

            DrawerNavItem(
                icon = Icons.Default.Mic,
                title = "Recordings",
                subtitle = "WhatsApp, Telegram, imo & more",
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = {
                    onCloseDrawer()
                    onNavigateToRecordings()
                },
                testTag = "drawer_item_recordings"
            )

            if (BuildConfig.DIRECT_RELEASE) {
                Spacer(modifier = Modifier.height(6.dp))

                DrawerNavItem(
                    icon = Icons.Default.Favorite,
                    title = "Support Tuny Music",
                    subtitle = "Keep this independent project alive",
                    iconTint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        onCloseDrawer()
                        onNavigateToSupport()
                    },
                    testTag = "drawer_item_support"
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            DrawerNavItem(
                icon = Icons.Default.Widgets,
                title = "Widgets",
                subtitle = "Home screen players & shortcuts",
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = {
                    onCloseDrawer()
                    onNavigateToWidgets()
                },
                testTag = "drawer_item_widgets"
            )

            Spacer(modifier = Modifier.weight(1f))

            // Footer
            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    text = "Tuny Music v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "© 2026 EERT LAB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DrawerNavItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    testTag: String = ""
) {
    val scope = rememberCoroutineScope()
    val activeTwin = LocalTwinColor.current
    val itemTwinBrush = remember(activeTwin) {
        if (activeTwin.enabled) activeTwin.gradientBrush() else null
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.89f, cornerRadius = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = { scope.runAfterJiggle(delayMs = 150L, action = onClick) })
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (itemTwinBrush != null) Color.White else iconTint,
                    modifier = Modifier
                        .size(20.dp)
                        .then(
                            if (itemTwinBrush != null) {
                                Modifier
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = itemTwinBrush,
                                            blendMode = BlendMode.SrcAtop
                                        )
                                    }
                            } else {
                                Modifier
                            }
                        )
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = if (itemTwinBrush != null) {
                        MaterialTheme.typography.bodyLarge.copy(brush = itemTwinBrush)
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                    },
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
