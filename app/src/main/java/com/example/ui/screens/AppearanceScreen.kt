package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TextButton
import com.example.ui.components.AuroraPulseLogo
import com.example.ui.components.BrandStyle
import com.example.ui.components.ClassicLoopifyLogo
import com.example.ui.components.EnhancedLoopifyLogo
import com.example.ui.components.GoldenVinylLogo
import com.example.ui.components.NewYearLogo
import com.example.util.NewYearSeasonPolicy
import com.example.ui.theme.AnimatedGlassBackdrop
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.ThemeAccent
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TouchEffectMode
import com.example.ui.theme.TwinColorConfig
import com.example.ui.theme.bouncyGlassTouch

private enum class AppearanceSection(val title: String) {
    THEME_MODE("Theme Mode"),
    ACCENT_COLOR("Accent Color"),
    EFFECTS("Effects"),
    LOGO_OPENING("Logo & Opening")
}

private fun effectModeIcon(mode: TouchEffectMode): ImageVector = when (mode) {
    TouchEffectMode.JIGGLE -> Icons.Default.Vibration
    TouchEffectMode.PULSE -> Icons.Default.RadioButtonChecked
    TouchEffectMode.GLOW -> Icons.Default.Flare
    TouchEffectMode.SNAP -> Icons.Default.Bolt
    TouchEffectMode.ICE -> Icons.Default.AcUnit
    TouchEffectMode.FROST -> Icons.Default.Grain
    TouchEffectMode.CRACK -> Icons.Default.BrokenImage
    TouchEffectMode.STATIC -> Icons.Default.RadioButtonUnchecked
}

private fun themeModeIcon(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
    ThemeMode.LIGHT -> Icons.Default.LightMode
    ThemeMode.DARK -> Icons.Default.DarkMode
}

private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "System Default"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    currentThemeMode: ThemeMode,
    currentAccent: ThemeAccent,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onAccentSelected: (ThemeAccent) -> Unit,
    currentTwinColor: TwinColorConfig = TwinColorConfig(),
    onTwinColorChanged: (TwinColorConfig) -> Unit = {},
    onClearCache: () -> Unit = {},
    currentBrandStyle: BrandStyle = BrandStyle.ENHANCED,
    previewBrandStyle: BrandStyle = currentBrandStyle,
    startOnLogoOpening: Boolean = false,
    onLogoOpeningSectionClosed: () -> Unit = {},
    onBrandStyleSelected: (BrandStyle) -> Unit = {},
    onPreviewBrandStyle: (BrandStyle) -> Unit = {},
    currentEffectMode: TouchEffectMode = TouchEffectMode.STATIC,
    onEffectModeSelected: (TouchEffectMode) -> Unit = {},
    onReplaySplash: (BrandStyle) -> Unit = {},
    onBack: () -> Unit
) {
    var activeSection by remember {
        mutableStateOf<AppearanceSection?>(if (startOnLogoOpening) AppearanceSection.LOGO_OPENING else null)
    }
    var selectedPreviewStyle by remember(previewBrandStyle) { mutableStateOf(previewBrandStyle) }
    var activeTwinSlot by remember { mutableIntStateOf(0) }

    BackHandler(enabled = activeSection != null) {
        if (activeSection == AppearanceSection.LOGO_OPENING) {
            onLogoOpeningSectionClosed()
        }
        activeSection = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeSection?.title ?: "Appearance",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (activeSection != null) {
                                if (activeSection == AppearanceSection.LOGO_OPENING) {
                                    onLogoOpeningSectionClosed()
                                }
                                activeSection = null
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier
                            .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 20.dp)
                            .testTag("appearance_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedGlassBackdrop(intensity = 0.8f)

            AnimatedContent(
                targetState = activeSection,
                transitionSpec = {
                    if (targetState != null && initialState == null) {
                        (slideInHorizontally(tween(220)) { it / 5 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(140)))
                    } else {
                        (slideInHorizontally(tween(220)) { -it / 5 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(140)))
                    }
                },
                label = "appearance_section_transition"
            ) { section ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(modifier = Modifier.height(10.dp))

                    when (section) {
                        null -> {
                            AppearanceSectionLabel(text = "CUSTOMIZE")
                            Spacer(modifier = Modifier.height(10.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                AppearanceCategoryCard(
                                    title = "Theme Mode",
                                    subtitle = themeModeLabel(currentThemeMode),
                                    onClick = { activeSection = AppearanceSection.THEME_MODE },
                                    testTag = "appearance_section_theme",
                                    preview = {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(GlassStyle.accentBrush()),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = themeModeIcon(currentThemeMode),
                                                contentDescription = "Theme Mode",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                )

                                AppearanceCategoryCard(
                                    title = "Accent Color",
                                    subtitle = when {
                                        currentTwinColor.enabled ->
                                            "Twin: ${currentTwinColor.firstColor.displayName} + ${currentTwinColor.secondColor.displayName}"
                                        currentAccent == ThemeAccent.NONE -> "None (neutral)"
                                        else -> currentAccent.displayName
                                    },
                                    onClick = { activeSection = AppearanceSection.ACCENT_COLOR },
                                    testTag = "appearance_section_accent",
                                    preview = {
                                        when {
                                            currentTwinColor.enabled -> {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(currentTwinColor.gradientBrush())
                                                        .border(
                                                            1.dp,
                                                            Color.White.copy(alpha = 0.45f),
                                                            RoundedCornerShape(14.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    TwinOverlapEmblem(size = 22.dp)
                                                }
                                            }
                                            currentAccent == ThemeAccent.NONE -> {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Block,
                                                        contentDescription = "No accent color",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                            else -> {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(currentAccent.primaryColor.copy(alpha = 0.16f))
                                                        .border(
                                                            1.dp,
                                                            currentAccent.primaryColor.copy(alpha = 0.45f),
                                                            RoundedCornerShape(14.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(currentAccent.primaryColor)
                                                            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )

                                AppearanceCategoryCard(
                                    title = "Effects",
                                    subtitle = currentEffectMode.displayName,
                                    onClick = { activeSection = AppearanceSection.EFFECTS },
                                    testTag = "appearance_section_effects",
                                    preview = {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(GlassStyle.accentBrush()),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = effectModeIcon(currentEffectMode),
                                                contentDescription = currentEffectMode.displayName,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                )

                                AppearanceCategoryCard(
                                    title = "Logo & Opening",
                                    subtitle = currentBrandStyle.displayName,
                                    onClick = { activeSection = AppearanceSection.LOGO_OPENING },
                                    testTag = "appearance_section_logo",
                                    preview = {
                                        when (currentBrandStyle) {
                                            BrandStyle.ENHANCED -> EnhancedLoopifyLogo(size = 44.dp)
                                            BrandStyle.CLASSIC -> ClassicLoopifyLogo(size = 44.dp)
                                            BrandStyle.AURORA_PULSE -> AuroraPulseLogo(size = 44.dp)
                                            BrandStyle.GOLDEN_VINYL -> GoldenVinylLogo(size = 44.dp)
                                            BrandStyle.NEW_YEAR -> NewYearLogo(size = 44.dp)
                                        }
                                    }
                                )
                            }
                        }

                        AppearanceSection.THEME_MODE -> {
                            AppearanceSectionLabel(text = "THEME MODE")
                            Spacer(modifier = Modifier.height(10.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ThemeModeCard(
                                    title = "System Default",
                                    subtitle = "Follows phone settings",
                                    icon = Icons.Default.SettingsBrightness,
                                    isSelected = currentThemeMode == ThemeMode.SYSTEM,
                                    onClick = { onThemeModeSelected(ThemeMode.SYSTEM) },
                                    testTag = "theme_mode_system"
                                )
                                ThemeModeCard(
                                    title = "Light",
                                    subtitle = "Bright, clean frosted glass style",
                                    icon = Icons.Default.LightMode,
                                    isSelected = currentThemeMode == ThemeMode.LIGHT,
                                    onClick = { onThemeModeSelected(ThemeMode.LIGHT) },
                                    testTag = "theme_mode_light"
                                )
                                ThemeModeCard(
                                    title = "Dark",
                                    subtitle = "Deep night glass contrast",
                                    icon = Icons.Default.DarkMode,
                                    isSelected = currentThemeMode == ThemeMode.DARK,
                                    onClick = { onThemeModeSelected(ThemeMode.DARK) },
                                    testTag = "theme_mode_dark"
                                )
                            }
                        }

                        AppearanceSection.ACCENT_COLOR -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppearanceSectionLabel(text = "ACCENT COLOR")
                                Text(
                                    text = when {
                                        currentTwinColor.enabled -> "Twin active"
                                        currentAccent == ThemeAccent.NONE -> "No color"
                                        else -> "Pick your color"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            ThemeModeCard(
                                title = "None",
                                subtitle = "No accent color — clean neutral look",
                                icon = Icons.Default.Block,
                                isSelected = !currentTwinColor.enabled && currentAccent == ThemeAccent.NONE,
                                onClick = { onAccentSelected(ThemeAccent.NONE) },
                                testTag = "accent_none"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            TwinColorToggleCard(
                                twinConfig = currentTwinColor,
                                onClick = {
                                    if (currentTwinColor.enabled) {
                                        onTwinColorChanged(currentTwinColor.copy(enabled = false))
                                        onAccentSelected(ThemeAccent.NONE)
                                    } else {
                                        val initialFirst = if (currentAccent != ThemeAccent.NONE) {
                                            currentAccent
                                        } else {
                                            currentTwinColor.firstColor
                                        }
                                        val initialSecond = if (currentTwinColor.secondColor != initialFirst) {
                                            currentTwinColor.secondColor
                                        } else {
                                            ThemeAccent.ELECTRIC_BLUE
                                        }
                                        onTwinColorChanged(
                                            currentTwinColor.copy(
                                                enabled = true,
                                                firstColor = initialFirst,
                                                secondColor = initialSecond
                                            )
                                        )
                                    }
                                },
                                testTag = "accent_twin"
                            )

                            if (currentTwinColor.enabled) {
                                Spacer(modifier = Modifier.height(10.dp))
                                TwinColorEditorCard(
                                    twinConfig = currentTwinColor,
                                    activeSlot = activeTwinSlot,
                                    onSlotSelected = { activeTwinSlot = it },
                                    onSwapColors = {
                                        onTwinColorChanged(
                                            currentTwinColor.copy(
                                                firstColor = currentTwinColor.secondColor,
                                                secondColor = currentTwinColor.firstColor,
                                                mixRatio = (1f - currentTwinColor.safeMixRatio)
                                                    .coerceIn(TwinColorConfig.MIN_MIX_RATIO, TwinColorConfig.MAX_MIX_RATIO)
                                            )
                                        )
                                    },
                                    onMixRatioChanged = { ratio ->
                                        onTwinColorChanged(
                                            currentTwinColor.copy(
                                                mixRatio = TwinColorConfig.sanitizeRatio(ratio)
                                            )
                                        )
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            val accents = ThemeAccent.entries.filter { it != ThemeAccent.NONE }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                accents.chunked(2).forEach { rowAccents ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowAccents.forEach { accent ->
                                            val twinBadge = if (currentTwinColor.enabled) {
                                                when {
                                                    currentTwinColor.firstColor == accent && currentTwinColor.secondColor == accent -> "1•2"
                                                    currentTwinColor.firstColor == accent -> "1"
                                                    currentTwinColor.secondColor == accent -> "2"
                                                    else -> null
                                                }
                                            } else null
                                            val isCardSelected = if (currentTwinColor.enabled) {
                                                twinBadge != null
                                            } else {
                                                currentAccent == accent
                                            }

                                            AccentColorCard(
                                                accent = accent,
                                                isSelected = isCardSelected,
                                                badgeText = twinBadge,
                                                onClick = {
                                                    if (currentTwinColor.enabled) {
                                                        if (activeTwinSlot == 0) {
                                                            onTwinColorChanged(
                                                                currentTwinColor.copy(firstColor = accent)
                                                            )
                                                        } else {
                                                            onTwinColorChanged(
                                                                currentTwinColor.copy(secondColor = accent)
                                                            )
                                                        }
                                                    } else {
                                                        onAccentSelected(accent)
                                                    }
                                                },
                                                testTag = "accent_${accent.name.lowercase()}",
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowAccents.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        AppearanceSection.EFFECTS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppearanceSectionLabel(text = "EFFECTS")
                                Text(
                                    text = "Tap to switch",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TouchEffectMode.entries.forEach { mode ->
                                    ThemeModeCard(
                                        title = mode.displayName,
                                        subtitle = mode.subtitle,
                                        icon = effectModeIcon(mode),
                                        isSelected = currentEffectMode == mode,
                                        onClick = { onEffectModeSelected(mode) },
                                        testTag = "effect_mode_${mode.name.lowercase()}"
                                    )
                                }
                            }
                        }

                        AppearanceSection.LOGO_OPENING -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppearanceSectionLabel(text = "LOGO & OPENING")
                                TextButton(
                                    onClick = { onReplaySplash(selectedPreviewStyle) },
                                    modifier = Modifier
                                        .bouncyGlassTouch(scaleDown = 0.84f, cornerRadius = 14.dp)
                                        .testTag("replay_splash_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Replay ${selectedPreviewStyle.displayName} opening",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Replay",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "Tap a card to choose it for Replay preview, then tap Set to apply it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                NewYearSeasonPolicy.availableStyles().forEach { style ->
                                    BrandStyleCard(
                                        title = style.displayName,
                                        subtitle = style.subtitle,
                                        isActive = currentBrandStyle == style,
                                        isPreviewSelected = selectedPreviewStyle == style,
                                        preview = {
                                            when (style) {
                                                BrandStyle.ENHANCED -> EnhancedLoopifyLogo(size = 44.dp)
                                                BrandStyle.CLASSIC -> ClassicLoopifyLogo(size = 44.dp)
                                                BrandStyle.AURORA_PULSE -> AuroraPulseLogo(size = 44.dp)
                                                BrandStyle.GOLDEN_VINYL -> GoldenVinylLogo(size = 44.dp)
                                                BrandStyle.NEW_YEAR -> NewYearLogo(size = 44.dp)
                                            }
                                        },
                                        onPreviewClick = {
                                            selectedPreviewStyle = style
                                            onPreviewBrandStyle(style)
                                        },
                                        onSetClick = {
                                            selectedPreviewStyle = style
                                            onBrandStyleSelected(style)
                                        },
                                        testTag = "brand_style_${style.name.lowercase()}"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "The new logo and opening apply right away. Your home-screen app icon updates smoothly the next time you leave the app so playback is never interrupted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(36.dp))
                }
                }
            }
        }
    }
}

@Composable
private fun AppearanceCategoryCard(
    title: String,
    subtitle: String,
    preview: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 22.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = GlassStyle.cardBackground(),
        border = GlassStyle.luminousBorder(width = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            preview()
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun TwinOverlapEmblem(size: androidx.compose.ui.unit.Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val r = this.size.minDimension * 0.34f
        val cy = this.size.height / 2f
        val leftCenter = androidx.compose.ui.geometry.Offset(this.size.width * 0.36f, cy)
        val rightCenter = androidx.compose.ui.geometry.Offset(this.size.width * 0.64f, cy)
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())

        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = r,
            center = leftCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.48f),
            radius = r,
            center = rightCenter
        )
        drawCircle(
            color = Color.White,
            radius = r,
            center = leftCenter,
            style = stroke
        )
        drawCircle(
            color = Color.White,
            radius = r,
            center = rightCenter,
            style = stroke
        )
    }
}

@Composable
private fun AppearanceSectionLabel(text: String) {
    val twin = com.example.ui.theme.LocalTwinColor.current
    if (twin.enabled) {
        Text(
            text = text,
            style = androidx.compose.ui.text.TextStyle(
                brush = twin.gradientBrush(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        )
    } else {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ThemeModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String = ""
) {
    val isTwin = com.example.ui.theme.LocalTwinColor.current.enabled
    val accentBrush = GlassStyle.accentBrush()
    val cardBgBrush = if (isSelected && isTwin) GlassStyle.selectedCardBrush() else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.93f, cornerRadius = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (cardBgBrush != null) Color.Transparent else GlassStyle.cardBackground(isSelected = isSelected),
        border = GlassStyle.luminousBorder(
            width = if (isSelected) 1.6.dp else 1.dp,
            isSelected = isSelected
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (cardBgBrush != null) Modifier.background(cardBgBrush) else Modifier)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (isSelected) Modifier.background(accentBrush)
                        else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isSelected) Color.White
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accentBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccentColorCard(
    accent: ThemeAccent,
    isSelected: Boolean,
    onClick: () -> Unit,
    badgeText: String? = null,
    testTag: String = "",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .bouncyGlassTouch(scaleDown = 0.90f, cornerRadius = 18.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) accent.primaryColor.copy(alpha = 0.14f) else GlassStyle.cardBackground(),
        border = androidx.compose.foundation.BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) accent.primaryColor
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.primaryColor)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (badgeText != null) {
                    Text(
                        text = badgeText,
                        fontSize = if (badgeText.length > 1) 9.sp else 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                } else if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = accent.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) accent.primaryColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TwinColorToggleCard(
    twinConfig: TwinColorConfig,
    onClick: () -> Unit,
    testTag: String = ""
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val twinBrush = twinConfig.gradientBrush()
    val cardBgBrush = if (twinConfig.enabled) twinConfig.cardTintBrush(isDark = isDark) else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.92f, cornerRadius = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (cardBgBrush != null) Color.Transparent else GlassStyle.cardBackground(isSelected = twinConfig.enabled),
        border = if (twinConfig.enabled) {
            androidx.compose.foundation.BorderStroke(width = 1.8.dp, brush = twinBrush)
        } else {
            GlassStyle.luminousBorder(width = 1.dp)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (cardBgBrush != null) Modifier.background(cardBgBrush) else Modifier)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(twinBrush)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                TwinOverlapEmblem(size = 22.dp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Twin",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (twinConfig.enabled) {
                        "${twinConfig.firstColor.displayName} ${twinConfig.firstPercent}% + ${twinConfig.secondColor.displayName} ${twinConfig.secondPercent}%"
                    } else {
                        "Blend two colors together across the app"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (twinConfig.enabled) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(twinBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TwinColorEditorCard(
    twinConfig: TwinColorConfig,
    activeSlot: Int,
    onSlotSelected: (Int) -> Unit,
    onSwapColors: () -> Unit,
    onMixRatioChanged: (Float) -> Unit
) {
    val twinBrush = twinConfig.gradientBrush()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GlassStyle.cardBackground(),
        border = androidx.compose.foundation.BorderStroke(width = 1.2.dp, brush = twinBrush),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(twinBrush)
            )
            Text(
                text = "Tap Color 1 or Color 2, then pick a shade below",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TwinSlotChip(
                    label = "Color 1",
                    accent = twinConfig.firstColor,
                    isActive = activeSlot == 0,
                    onClick = { onSlotSelected(0) },
                    testTag = "twin_slot_1",
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSwapColors,
                    modifier = Modifier
                        .bouncyGlassTouch(scaleDown = 0.80f, cornerRadius = 24.dp)
                        .testTag("twin_swap_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap twin colors",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                TwinSlotChip(
                    label = "Color 2",
                    accent = twinConfig.secondColor,
                    isActive = activeSlot == 1,
                    onClick = { onSlotSelected(1) },
                    testTag = "twin_slot_2",
                    modifier = Modifier.weight(1f)
                )
            }

            // Color Mix Ratio slider & quick presets
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Color Mix Ratio",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${twinConfig.firstPercent}% / ${twinConfig.secondPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = twinConfig.blendedColor,
                        modifier = Modifier.testTag("twin_mix_ratio_label")
                    )
                }

                androidx.compose.material3.Slider(
                    value = twinConfig.safeMixRatio,
                    onValueChange = { onMixRatioChanged(it) },
                    valueRange = TwinColorConfig.MIN_MIX_RATIO..TwinColorConfig.MAX_MIX_RATIO,
                    steps = 15,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = twinConfig.blendedColor,
                        activeTrackColor = twinConfig.firstColor.primaryColor,
                        inactiveTrackColor = twinConfig.secondColor.primaryColor.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("twin_mix_ratio_slider")
                )
            }
        }
    }
}

@Composable
private fun TwinSlotChip(
    label: String,
    accent: ThemeAccent,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            accent.primaryColor.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = androidx.compose.foundation.BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) accent.primaryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .height(48.dp)
            .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent.primaryColor)
                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) accent.primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = accent.displayName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BrandStyleCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    isPreviewSelected: Boolean,
    preview: @Composable () -> Unit,
    onPreviewClick: () -> Unit,
    onSetClick: () -> Unit,
    testTag: String = ""
) {
    val isTwin = com.example.ui.theme.LocalTwinColor.current.enabled
    val accentBrush = GlassStyle.accentBrush()
    val highlighted = isActive || isPreviewSelected
    val cardBgBrush = if (highlighted && isTwin) GlassStyle.selectedCardBrush() else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyGlassTouch(scaleDown = 0.94f, cornerRadius = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onPreviewClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (cardBgBrush != null) Color.Transparent else GlassStyle.cardBackground(isSelected = highlighted),
        border = GlassStyle.luminousBorder(
            width = if (isPreviewSelected) 1.8.dp else if (isActive) 1.4.dp else 1.dp,
            isSelected = highlighted
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (cardBgBrush != null) Modifier.background(cardBgBrush) else Modifier)
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            preview()
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPreviewSelected && !isActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Preview",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isActive) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentBrush)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Active style",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Set",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            } else {
                TextButton(
                    onClick = onSetClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .bouncyGlassTouch(scaleDown = 0.88f, cornerRadius = 14.dp)
                        .testTag("${testTag}_set_button")
                ) {
                    Text(
                        text = "Set",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
