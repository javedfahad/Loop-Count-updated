package com.example.ui.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
internal data class SplashMetrics(
    val logoSize: Dp,
    val stageSize: Dp,
    val titleFontSize: TextUnit,
    val badgeFontSize: TextUnit,
    val badgeHorizontalPadding: Dp,
    val badgeVerticalPadding: Dp,
    val spacingBetweenLogoAndText: Dp,
    val spacingBetweenTitleAndBadge: Dp,
    val isSideBySide: Boolean,
    val maxWidth: Dp,
    val maxHeight: Dp
)

/**
 * Computes fully proportional splash geometry from the live window bounds so every
 * logo & opening animation renders crisp and centered on:
 * - Small phones & narrow split-screen panes
 * - Passport-size & book-style foldables (folded & unfolded, ~1:1 ratios)
 * - Landscape phones & short multitasking windows (switches to side-by-side Row)
 * - Tablets of any size & desktop/freeform windows
 */
@Composable
internal fun AdaptiveSplashContainer(
    backgroundColor: Color,
    onTapToSkip: () -> Unit,
    backdrop: @Composable BoxScope.(SplashMetrics) -> Unit = {},
    logoStage: @Composable BoxScope.(SplashMetrics) -> Unit,
    brandText: @Composable (SplashMetrics, Alignment.Horizontal) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onTapToSkip
            ),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val w = maxWidth
            val h = maxHeight
            val minSide = if (w < h) w else h

            // Switch to side-by-side layout on short wide windows (landscape phones, split-screen)
            val isSideBySide = h < 360.dp && w > h * 1.18f

            val logoSize = if (isSideBySide) {
                (h * 0.44f).coerceIn(52.dp, 136.dp)
            } else {
                (minSide * 0.32f).coerceIn(58.dp, 184.dp)
            }
            val stageSize = logoSize * 1.66f

            val titleSp = if (isSideBySide) {
                (h.value * 0.115f).coerceIn(19f, 32f).sp
            } else {
                (minSide.value * 0.088f).coerceIn(19f, 44f).sp
            }
            val badgeSp = (titleSp.value * 0.35f).coerceIn(9f, 14f).sp
            val gapLogoText = if (isSideBySide) {
                (w * 0.032f).coerceIn(10.dp, 28.dp)
            } else {
                (h * 0.015f).coerceIn(6.dp, 18.dp)
            }
            val gapTitleBadge = (minSide * 0.024f).coerceIn(6.dp, 14.dp)

            val metrics = SplashMetrics(
                logoSize = logoSize,
                stageSize = stageSize,
                titleFontSize = titleSp,
                badgeFontSize = badgeSp,
                badgeHorizontalPadding = (badgeSp.value * 1.3f).dp.coerceIn(10.dp, 20.dp),
                badgeVerticalPadding = (badgeSp.value * 0.48f).dp.coerceIn(4.dp, 8.dp),
                spacingBetweenLogoAndText = gapLogoText,
                spacingBetweenTitleAndBadge = gapTitleBadge,
                isSideBySide = isSideBySide,
                maxWidth = w,
                maxHeight = h
            )

            // Edge-to-edge backdrop spans behind notches & system bars (no black sidebars)
            backdrop(metrics)

            // Safe foreground layout keeps logo & text clear of punch-holes, hinges, and system bars
            val safePaddingH = (w * 0.05f).coerceIn(12.dp, 40.dp)
            val safePaddingV = (h * 0.04f).coerceIn(10.dp, 32.dp)

            if (isSideBySide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = safePaddingH, vertical = safePaddingV),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(stageSize),
                        contentAlignment = Alignment.Center
                    ) {
                        logoStage(metrics)
                    }
                    Spacer(modifier = Modifier.width(gapLogoText))
                    brandText(metrics, Alignment.Start)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = safePaddingH, vertical = safePaddingV),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(stageSize),
                        contentAlignment = Alignment.Center
                    ) {
                        logoStage(metrics)
                    }
                    Spacer(modifier = Modifier.height(gapLogoText))
                    brandText(metrics, Alignment.CenterHorizontally)
                }
            }
        }
    }
}
