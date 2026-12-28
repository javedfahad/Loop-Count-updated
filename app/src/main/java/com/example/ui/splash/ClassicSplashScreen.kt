package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ClassicLoopifyLogo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Saved classic opening Splash Screen — adapted with [AdaptiveSplashContainer]
 * so it scales cleanly on any phone, foldable, tablet, or split-screen window.
 */
@Composable
fun ClassicSplashScreen(
    onSplashFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.9f) }
    val logoAlpha = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(0f) }

    var finished by remember { mutableStateOf(false) }
    fun finishOnce() {
        if (!finished) {
            finished = true
            onSplashFinished()
        }
    }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, animationSpec = tween(400, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, animationSpec = tween(400, easing = FastOutSlowInEasing)) }
        delay(150)
        launch { contentAlpha.animateTo(1f, animationSpec = tween(350, easing = FastOutSlowInEasing)) }
        delay(950)
        finishOnce()
    }

    AdaptiveSplashContainer(
        backgroundColor = Color.Black,
        onTapToSkip = { finishOnce() },
        logoStage = { metrics ->
            ClassicLoopifyLogo(
                size = metrics.logoSize,
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            )
        },
        brandText = { metrics, alignment ->
            Column(horizontalAlignment = alignment) {
                Text(
                    text = "Tuny Music",
                    fontSize = metrics.titleFontSize,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alpha(contentAlpha.value)
                )
                Spacer(modifier = Modifier.height(metrics.spacingBetweenTitleAndBadge))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.35f)),
                    modifier = Modifier.alpha(contentAlpha.value)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = metrics.badgeHorizontalPadding,
                            vertical = metrics.badgeVerticalPadding
                        )
                    ) {
                        Text(
                            text = "by ",
                            fontSize = metrics.badgeFontSize,
                            fontWeight = FontWeight.Normal,
                            color = Color(0xFF9CA3AF),
                            letterSpacing = 0.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Eert Labs",
                            fontSize = metrics.badgeFontSize,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFA5B4FC),
                            letterSpacing = 1.2.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    )
}
