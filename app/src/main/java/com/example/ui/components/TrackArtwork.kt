package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.AudioTrack
import kotlin.math.abs

/**
 * Loads artwork from MediaStore or embedded ID3 tags, falling back to a custom vinyl sleeve cover.
 */
@Composable
fun TrackArtwork(
    track: AudioTrack?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    iconSize: Dp = 24.dp,
    showDetailsOnFallback: Boolean = false
) {
    val context = LocalContext.current
    val imageUri = remember(track?.id, track?.albumId) { track?.albumArtUri }
    var isImageLoaded by remember(imageUri) { mutableStateOf(false) }

    val gradientColors = remember(track?.title, track?.artist) {
        getTrackGradientColors(track?.title ?: "", track?.artist ?: "")
    }
    val gradientBrush = remember(gradientColors) {
        Brush.linearGradient(gradientColors)
    }
    val decodeSize = if (showDetailsOnFallback) 512 else 128
    val imageRequest = remember(context, imageUri, decodeSize) {
        imageUri?.let {
            ImageRequest.Builder(context)
                .data(it)
                .crossfade(180)
                .size(decodeSize)
                .allowHardware(true)
                .build()
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(gradientBrush),
        contentAlignment = Alignment.Center
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = track?.displayTitle ?: "Album Art",
                contentScale = ContentScale.Crop,
                onSuccess = { isImageLoaded = true },
                onError = { isImageLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Stylized Fallback Artwork Canvas (when no image exists or loading failed)
        if (imageUri == null || !isImageLoaded) {
            VinylSleeveArtwork(
                track = track,
                gradientColors = gradientColors,
                isPlaying = isPlaying,
                iconSize = iconSize,
                showDetails = showDetailsOnFallback
            )
        }
    }
}

/**
 * Large Album Art Component specifically for the NowPlaying screen.
 */
@Composable
fun NowPlayingArtworkCard(
    track: AudioTrack?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    // Only run the ambient pulse animation while actively playing to save GPU/battery when paused.
    val pulseScale = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "artwork_ambient")
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.022f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "artwork_pulse"
        ).value
    } else {
        1f
    }
    val glowPrimary = MaterialTheme.colorScheme.primary
    val glowTertiary = MaterialTheme.colorScheme.tertiary
    val glowBrush = remember(glowPrimary, glowTertiary) {
        Brush.radialGradient(
            listOf(
                glowPrimary.copy(alpha = 0.7f),
                glowTertiary.copy(alpha = 0.3f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Ambient soft color glow behind artwork when playing
        if (isPlaying) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .graphicsLayer {
                        scaleX = pulseScale * 1.08f
                        scaleY = pulseScale * 1.08f
                        alpha = 0.32f
                    }
                    .clip(RoundedCornerShape(32.dp))
                    .background(glowBrush)
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = if (isPlaying) pulseScale else 1f
                    scaleY = if (isPlaying) pulseScale else 1f
                }
                .clip(RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = if (isPlaying) 16.dp else 6.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
            )
        ) {
            TrackArtwork(
                track = track,
                isPlaying = isPlaying,
                shape = RoundedCornerShape(28.dp),
                iconSize = 64.dp,
                showDetailsOnFallback = true,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun VinylSleeveArtwork(
    track: AudioTrack?,
    gradientColors: List<Color>,
    isPlaying: Boolean,
    iconSize: Dp,
    showDetails: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Decorative vinyl groove rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerOffset = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = (size.minDimension / 2f) * 0.9f

            // Outer ring
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = maxRadius,
                center = centerOffset,
                style = Stroke(width = 1.5f)
            )
            // Mid ring
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = maxRadius * 0.7f,
                center = centerOffset,
                style = Stroke(width = 1.2f)
            )
            // Inner ring
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = maxRadius * 0.45f,
                center = centerOffset,
                style = Stroke(width = 1.0f)
            )
        }

        if (showDetails && track != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                        contentDescription = "Track Art",
                        tint = Color.White,
                        modifier = Modifier.size(iconSize * 0.55f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = track.displayTitle,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = track.displayArtist,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Icon(
                imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                contentDescription = "Track Art",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Deterministically generates a rich 2-color gradient based on string hash
 */
private fun getTrackGradientColors(title: String, artist: String): List<Color> {
    val hash = abs((title + artist).hashCode())
    val palettes = listOf(
        listOf(Color(0xFF6200EE), Color(0xFF03DAC6)),
        listOf(Color(0xFFE91E63), Color(0xFFFF9800)),
        listOf(Color(0xFF3F51B5), Color(0xFF00BCD4)),
        listOf(Color(0xFF009688), Color(0xFF4CAF50)),
        listOf(Color(0xFF673AB7), Color(0xFFE91E63)),
        listOf(Color(0xFF1E88E5), Color(0xFF26A69A)),
        listOf(Color(0xFFFF5722), Color(0xFFFFC107)),
        listOf(Color(0xFF8E24AA), Color(0xFF3949AB)),
        listOf(Color(0xFF0288D1), Color(0xFF26C6DA)),
        listOf(Color(0xFFD81B60), Color(0xFF8E24AA))
    )
    return palettes[hash % palettes.size]
}
