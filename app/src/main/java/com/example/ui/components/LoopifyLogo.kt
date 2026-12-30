package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * The official Tuny Music Logo Emblem.
 * Automatically switches between the enhanced crisp high-detail design and
 * the saved classic original based on [LocalBrandStyle].
 */
@Composable
fun LoopifyLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    animated: Boolean = false,
    colorPink: Color = Color(0xFFFF3D7F),
    colorPurple: Color = Color(0xFF7C3AED),
    colorCyan: Color = Color(0xFF00F0E0)
) {
    when (LocalBrandStyle.current) {
        BrandStyle.CLASSIC -> ClassicLoopifyLogo(
            modifier = modifier,
            size = size
        )
        BrandStyle.ENHANCED -> EnhancedLoopifyLogo(
            modifier = modifier,
            size = size,
            colorPink = colorPink,
            colorPurple = colorPurple,
            colorCyan = colorCyan
        )
        BrandStyle.AURORA_PULSE -> AuroraPulseLogo(
            modifier = modifier,
            size = size
        )
        BrandStyle.GOLDEN_VINYL -> GoldenVinylLogo(
            modifier = modifier,
            size = size
        )
        BrandStyle.NEW_YEAR -> NewYearLogo(
            modifier = modifier,
            size = size
        )
    }
}

/**
 * High-detail, crisp version of the exact Tuny Music emblem:
 * - Sculptural radial dark obsidian disc with luminous outer visibility rim
 * - Concentric vinyl micro-grooves & machined inner stage recess
 * - Bold dual-gradient acoustic brackets with outer glow, crest highlight & echo waves
 * - Rounded-vertex luminous cyan playhead triangle with contact shadow & specular edge
 *
 * Also supports choreographed progress parameters so SplashScreen animates the
 * exact same vector emblem with zero visual mismatch.
 */
@Composable
fun EnhancedLoopifyLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    colorPink: Color = Color(0xFFFF3D7F),
    colorPurple: Color = Color(0xFF7C3AED),
    colorCyan: Color = Color(0xFF00F0E0),
    rimProgress: Float = 1f,
    arcSweepProgress: Float = 1f,
    innerWaveAlpha: Float = 1f,
    playScale: Float = 1f,
    playAlpha: Float = 1f,
    sheenProgress: Float = -1f
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val center = Offset(cx, cy)
            val isCompact = w < 110f // Keep micro-lines subtle/clean on tiny 30dp badges

            // 1. Base sculptural dark obsidian disc (lit from top-left)
            val discRadius = w * 0.486f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2B184B),
                        Color(0xFF170B2E),
                        Color(0xFF090314)
                    ),
                    center = Offset(cx - w * 0.14f, cy - h * 0.18f),
                    radius = discRadius * 1.45f
                ),
                radius = discRadius,
                center = center
            )

            // 2. Subtle concentric vinyl micro-grooves (precision audio disc detail)
            if (!isCompact) {
                val grooveRatios = floatArrayOf(0.445f, 0.415f, 0.342f, 0.312f)
                val grooveStroke = (w * 0.0045f).coerceAtLeast(1f)
                grooveRatios.forEachIndexed { idx, ratio ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.075f else 0.045f),
                        radius = w * ratio,
                        center = center,
                        style = Stroke(width = grooveStroke)
                    )
                }
            }

            // 3. Elevated mid groove ring for layered depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF251344),
                        Color(0xFF160B2B)
                    ),
                    center = Offset(cx - w * 0.06f, cy - h * 0.08f),
                    radius = w * 0.42f
                ),
                radius = w * 0.362f,
                center = center
            )

            // 4. Inner recessed acoustic core stage
            val coreRadius = w * 0.258f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF130829),
                        Color(0xFF080213)
                    ),
                    center = Offset(cx + w * 0.03f, cy + h * 0.03f),
                    radius = coreRadius * 1.25f
                ),
                radius = coreRadius,
                center = center
            )

            // Crisp machined core bevel rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        colorPink.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.14f),
                        colorCyan.copy(alpha = 0.32f)
                    ),
                    start = Offset(cx - coreRadius, cy - coreRadius),
                    end = Offset(cx + coreRadius, cy + coreRadius)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = (w * 0.008f).coerceAtLeast(1.1f))
            )

            // 5. Left & Right Acoustic Sound Brackets (animated sweep outward from center)
            val clampedSweep = arcSweepProgress.coerceIn(0f, 1f)
            if (clampedSweep > 0.005f) {
                val strokeW = (w * 0.094f).coerceAtLeast(3.2f)
                val arcRadius = w * 0.378f
                val arcRect = Size(arcRadius * 2f, arcRadius * 2f)
                val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)

                val totalSweep = 112f * clampedSweep
                val leftStart = 180f - totalSweep / 2f
                val rightStart = 360f - totalSweep / 2f

                val leftBrush = Brush.verticalGradient(
                    colors = listOf(colorPink, Color(0xFFC026D3), colorPurple),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                )
                val rightBrush = Brush.verticalGradient(
                    colors = listOf(colorPurple, Color(0xFF0EA5E9), colorCyan),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                )

                // Soft colored outer glow under-strokes for high visibility on dark backgrounds
                drawArc(
                    brush = leftBrush,
                    startAngle = leftStart,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcRect,
                    alpha = 0.28f,
                    style = Stroke(width = strokeW * 1.72f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = rightBrush,
                    startAngle = rightStart,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcRect,
                    alpha = 0.28f,
                    style = Stroke(width = strokeW * 1.72f, cap = StrokeCap.Round)
                )

                // Bold crisp main acoustic bracket arcs
                drawArc(
                    brush = leftBrush,
                    startAngle = leftStart,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcRect,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = rightBrush,
                    startAngle = rightStart,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcRect,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Razor-crisp bright crest highlight inside each bracket
                val crestRadius = arcRadius
                val crestRect = Size(crestRadius * 2f, crestRadius * 2f)
                val crestTopLeft = Offset(cx - crestRadius, cy - crestRadius)
                val crestSweep = (totalSweep - 14f).coerceAtLeast(0f)
                if (crestSweep > 2f) {
                    drawArc(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFFB3CE).copy(alpha = 0.58f),
                                Color.White.copy(alpha = 0.16f),
                                Color(0xFFC4B5FD).copy(alpha = 0.42f)
                            ),
                            startY = cy - crestRadius,
                            endY = cy + crestRadius
                        ),
                        startAngle = 180f - crestSweep / 2f,
                        sweepAngle = crestSweep,
                        useCenter = false,
                        topLeft = crestTopLeft,
                        size = crestRect,
                        style = Stroke(width = (strokeW * 0.24f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFC4B5FD).copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.18f),
                                Color(0xFFCFFAFE).copy(alpha = 0.62f)
                            ),
                            startY = cy - crestRadius,
                            endY = cy + crestRadius
                        ),
                        startAngle = 360f - crestSweep / 2f,
                        sweepAngle = crestSweep,
                        useCenter = false,
                        topLeft = crestTopLeft,
                        size = crestRect,
                        style = Stroke(width = (strokeW * 0.24f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                }

                // Secondary inner precision acoustic wave arcs for refined detail
                val echoAlpha = (innerWaveAlpha * clampedSweep).coerceIn(0f, 1f)
                if (echoAlpha > 0.05f && !isCompact) {
                    val echoRadius = w * 0.296f
                    val echoRect = Size(echoRadius * 2f, echoRadius * 2f)
                    val echoTopLeft = Offset(cx - echoRadius, cy - echoRadius)
                    val echoStroke = (w * 0.022f).coerceAtLeast(1.4f)
                    val echoSweep = 66f * clampedSweep
                    drawArc(
                        brush = leftBrush,
                        startAngle = 180f - echoSweep / 2f,
                        sweepAngle = echoSweep,
                        useCenter = false,
                        topLeft = echoTopLeft,
                        size = echoRect,
                        alpha = 0.50f * echoAlpha,
                        style = Stroke(width = echoStroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = rightBrush,
                        startAngle = 360f - echoSweep / 2f,
                        sweepAngle = echoSweep,
                        useCenter = false,
                        topLeft = echoTopLeft,
                        size = echoRect,
                        alpha = 0.50f * echoAlpha,
                        style = Stroke(width = echoStroke, cap = StrokeCap.Round)
                    )
                }
            }

            // 6. Crisp Rounded-Vertex Center Play Triangle
            val clampedPlayAlpha = playAlpha.coerceIn(0f, 1f)
            if (clampedPlayAlpha > 0.01f && playScale > 0.01f) {
                scale(scale = playScale, pivot = Offset(cx, cy)) {
                    val playWidth = w * 0.265f
                    val playHeight = playWidth * 1.16f
                    // Slight optical shift right so triangle looks visually centered
                    val leftX = cx - playWidth * 0.38f
                    val rightX = cx + playWidth * 0.62f
                    val topY = cy - playHeight * 0.50f
                    val bottomY = cy + playHeight * 0.50f

                    val p1 = Offset(leftX, topY)
                    val p2 = Offset(rightX, cy)
                    val p3 = Offset(leftX, bottomY)
                    val cornerRadius = w * 0.032f

                    val playPath = buildRoundedTrianglePath(p1, p2, p3, cornerRadius)

                    // Soft dark drop shadow for crisp separation from core
                    val shadowPath = buildRoundedTrianglePath(
                        p1 + Offset(0f, w * 0.018f),
                        p2 + Offset(0f, w * 0.018f),
                        p3 + Offset(0f, w * 0.018f),
                        cornerRadius
                    )
                    drawPath(
                        path = shadowPath,
                        color = Color.Black.copy(alpha = 0.55f * clampedPlayAlpha)
                    )

                    // Subtle electric cyan glow behind play triangle
                    drawPath(
                        path = playPath,
                        color = colorCyan.copy(alpha = 0.28f * clampedPlayAlpha),
                        style = Stroke(
                            width = (w * 0.055f).coerceAtLeast(2f),
                            join = StrokeJoin.Round,
                            cap = StrokeCap.Round
                        )
                    )

                    // Vivid 3D cyan-turquoise fill
                    drawPath(
                        path = playPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE0F9FF),
                                colorCyan,
                                Color(0xFF009ED6)
                            ),
                            start = Offset(leftX, topY),
                            end = Offset(rightX, bottomY)
                        ),
                        alpha = clampedPlayAlpha
                    )

                    // Razor-thin specular inner edge highlight
                    drawPath(
                        path = playPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.65f * clampedPlayAlpha),
                                Color.White.copy(alpha = 0.08f * clampedPlayAlpha),
                                Color(0xFF00F0E0).copy(alpha = 0.35f * clampedPlayAlpha)
                            ),
                            start = Offset(leftX, topY),
                            end = Offset(rightX, bottomY)
                        ),
                        style = Stroke(
                            width = (w * 0.011f).coerceAtLeast(1f),
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // 7. Optional one-shot diagonal glass sheen sweep (Splash animation)
            if (sheenProgress in 0f..1f) {
                val clipCircle = Path().apply {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = cx - discRadius,
                            top = cy - discRadius,
                            right = cx + discRadius,
                            bottom = cy + discRadius
                        )
                    )
                }
                clipPath(clipCircle) {
                    val bandOffset = -w * 0.8f + sheenProgress * w * 2.6f
                    val bandWidth = w * 0.28f
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            start = Offset(bandOffset - bandWidth, cy),
                            end = Offset(bandOffset + bandWidth, cy)
                        ),
                        start = Offset(bandOffset - w * 0.35f, h * 1.1f),
                        end = Offset(bandOffset + w * 0.35f, -h * 0.1f),
                        strokeWidth = bandWidth * 1.4f
                    )
                }
            }

            // 8. Luminous outer visibility rim (keeps logo ultra-sharp on dark AND light surfaces)
            val clampedRim = rimProgress.coerceIn(0f, 1f)
            if (clampedRim > 0.01f) {
                val rimStroke = (w * 0.022f).coerceAtLeast(1.4f)
                val rimRadius = discRadius - rimStroke * 0.5f
                val rimRect = Size(rimRadius * 2f, rimRadius * 2f)
                val rimTopLeft = Offset(cx - rimRadius, cy - rimRadius)
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            colorCyan.copy(alpha = 0.85f),
                            colorPink.copy(alpha = 0.82f),
                            colorPurple.copy(alpha = 0.85f),
                            colorCyan.copy(alpha = 0.85f)
                        ),
                        center = center
                    ),
                    startAngle = -135f,
                    sweepAngle = 360f * clampedRim,
                    useCenter = false,
                    topLeft = rimTopLeft,
                    size = rimRect,
                    style = Stroke(width = rimStroke, cap = StrokeCap.Round)
                )

                // Crisp top-left glass catch-light arc
                if (!isCompact && clampedRim > 0.7f) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.36f * ((clampedRim - 0.7f) / 0.3f)),
                        startAngle = 198f,
                        sweepAngle = 76f,
                        useCenter = false,
                        topLeft = rimTopLeft,
                        size = rimRect,
                        style = Stroke(width = (rimStroke * 0.55f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

/**
 * Builds a clean rounded-vertex triangle path using quadratic Bezier corners
 * for razor-sharp rendering without needle-like miter spikes.
 */
private fun buildRoundedTrianglePath(
    p1: Offset,
    p2: Offset,
    p3: Offset,
    radius: Float
): Path {
    fun moveToward(from: Offset, to: Offset, dist: Float): Offset {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val clamped = dist.coerceAtMost(len * 0.4f)
        return Offset(from.x + dx / len * clamped, from.y + dy / len * clamped)
    }

    val p1Start = moveToward(p1, p3, radius)
    val p1End = moveToward(p1, p2, radius)
    val p2Start = moveToward(p2, p1, radius)
    val p2End = moveToward(p2, p3, radius)
    val p3Start = moveToward(p3, p2, radius)
    val p3End = moveToward(p3, p1, radius)

    return Path().apply {
        moveTo(p1Start.x, p1Start.y)
        quadraticTo(p1.x, p1.y, p1End.x, p1End.y)
        lineTo(p2Start.x, p2Start.y)
        quadraticTo(p2.x, p2.y, p2End.x, p2End.y)
        lineTo(p3Start.x, p3Start.y)
        quadraticTo(p3.x, p3.y, p3End.x, p3End.y)
        close()
    }
}

/**
 * Official Tuny Music Logo.
 */
@Composable
fun TunyMusicLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    animated: Boolean = false
) {
    LoopifyLogo(
        modifier = modifier,
        size = size,
        animated = animated
    )
}
