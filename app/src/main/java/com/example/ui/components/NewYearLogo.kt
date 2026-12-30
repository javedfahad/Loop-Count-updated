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
import androidx.compose.ui.geometry.Rect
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
 * Festive New Year 2027 edition of Tuny Music's exact circular emblem.
 * Mirrors `ic_launcher_foreground_newyear.xml` 1:1 and supports choreographed
 * progress parameters so [com.example.ui.splash.NewYearSplashScreen] animates
 * the exact same circular logo with zero visual jump.
 */
@Composable
fun NewYearLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    rimProgress: Float = 1f,
    arcSweepProgress: Float = 1f,
    innerWaveAlpha: Float = 1f,
    playScale: Float = 1f,
    playAlpha: Float = 1f,
    sparkleProgress: Float = 1f,
    sheenProgress: Float = -1f
) {
    val gold = Color(0xFFFFD76A)
    val warmWhiteGold = Color(0xFFFFF7D6)
    val amber = Color(0xFFF59E0B)
    val rosePink = Color(0xFFFF3D7F)
    val orangeGold = Color(0xFFFF9F43)
    val cyan = Color(0xFF00F0E0)
    val iceCyan = Color(0xFF7CEBFF)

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
            val isCompact = w < 110f

            // 1. Base celebratory midnight-royal disc
            val discRadius = w * 0.486f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF3A1D5C),
                        Color(0xFF1A0C33),
                        Color(0xFF090315)
                    ),
                    center = Offset(cx - w * 0.14f, cy - h * 0.18f),
                    radius = discRadius * 1.45f
                ),
                radius = discRadius,
                center = center
            )

            // Warm champagne-gold corner sheen inside disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        gold.copy(alpha = 0.19f),
                        rosePink.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(cx + w * 0.22f, cy - h * 0.24f),
                    radius = discRadius * 0.95f
                ),
                radius = discRadius,
                center = center
            )

            // 2. Crisp concentric vinyl micro-grooves
            if (!isCompact) {
                val grooveRatios = floatArrayOf(0.445f, 0.415f, 0.342f, 0.312f)
                val grooveStroke = (w * 0.0045f).coerceAtLeast(1f)
                grooveRatios.forEachIndexed { idx, ratio ->
                    drawCircle(
                        color = if (idx == 0) gold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f),
                        radius = w * ratio,
                        center = center,
                        style = Stroke(width = grooveStroke)
                    )
                }
            }

            // 3. Elevated mid groove ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2E1650), Color(0xFF150A2B)),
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
                    colors = listOf(Color(0xFF1B0C34), Color(0xFF070212)),
                    center = Offset(cx + w * 0.03f, cy + h * 0.03f),
                    radius = coreRadius * 1.25f
                ),
                radius = coreRadius,
                center = center
            )

            // Crisp machined champagne-gold core bevel rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        rosePink.copy(alpha = 0.48f),
                        gold.copy(alpha = 0.65f),
                        cyan.copy(alpha = 0.48f)
                    ),
                    start = Offset(cx - coreRadius, cy - coreRadius),
                    end = Offset(cx + coreRadius, cy + coreRadius)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = (w * 0.009f).coerceAtLeast(1.1f))
            )

            // 5. Left & Right Festive Acoustic Sound Brackets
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
                    colors = listOf(rosePink, orangeGold, gold),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                )
                val rightBrush = Brush.verticalGradient(
                    colors = listOf(gold, warmWhiteGold, iceCyan, cyan),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                )

                // Soft glowing halos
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

                // Main bold acoustic bracket strokes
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

                // Bright specular crest highlights
                val crestSweep = (totalSweep - 14f).coerceAtLeast(0f)
                if (crestSweep > 2f) {
                    drawArc(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFFD0E0).copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.24f),
                                warmWhiteGold.copy(alpha = 0.62f)
                            ),
                            startY = cy - arcRadius,
                            endY = cy + arcRadius
                        ),
                        startAngle = 180f - crestSweep / 2f,
                        sweepAngle = crestSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRect,
                        style = Stroke(width = (strokeW * 0.24f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                warmWhiteGold.copy(alpha = 0.72f),
                                Color.White.copy(alpha = 0.28f),
                                Color(0xFFCFFAFE).copy(alpha = 0.65f)
                            ),
                            startY = cy - arcRadius,
                            endY = cy + arcRadius
                        ),
                        startAngle = 360f - crestSweep / 2f,
                        sweepAngle = crestSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRect,
                        style = Stroke(width = (strokeW * 0.24f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                }

                // Secondary inner golden echo arcs
                val echoAlpha = (innerWaveAlpha * clampedSweep).coerceIn(0f, 1f)
                if (echoAlpha > 0.05f && !isCompact) {
                    val echoRadius = w * 0.296f
                    val echoRect = Size(echoRadius * 2f, echoRadius * 2f)
                    val echoTopLeft = Offset(cx - echoRadius, cy - echoRadius)
                    val echoStroke = (w * 0.022f).coerceAtLeast(1.4f)
                    val echoSweep = 66f * clampedSweep
                    drawArc(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFFF6EA1), gold),
                            startY = cy - echoRadius,
                            endY = cy + echoRadius
                        ),
                        startAngle = 180f - echoSweep / 2f,
                        sweepAngle = echoSweep,
                        useCenter = false,
                        topLeft = echoTopLeft,
                        size = echoRect,
                        alpha = 0.60f * echoAlpha,
                        style = Stroke(width = echoStroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.verticalGradient(
                            colors = listOf(gold, cyan),
                            startY = cy - echoRadius,
                            endY = cy + echoRadius
                        ),
                        startAngle = 360f - echoSweep / 2f,
                        sweepAngle = echoSweep,
                        useCenter = false,
                        topLeft = echoTopLeft,
                        size = echoRect,
                        alpha = 0.60f * echoAlpha,
                        style = Stroke(width = echoStroke, cap = StrokeCap.Round)
                    )
                }
            }

            // 6. Crisp Rounded-Vertex Luminous Champagne-Gold Playhead Triangle
            val clampedPlayAlpha = playAlpha.coerceIn(0f, 1f)
            if (clampedPlayAlpha > 0.01f && playScale > 0.01f) {
                scale(scale = playScale, pivot = center) {
                    val playWidth = w * 0.265f
                    val playHeight = playWidth * 1.16f
                    val leftX = cx - playWidth * 0.38f
                    val rightX = cx + playWidth * 0.62f
                    val topY = cy - playHeight * 0.50f
                    val bottomY = cy + playHeight * 0.50f

                    val p1 = Offset(leftX, topY)
                    val p2 = Offset(rightX, cy)
                    val p3 = Offset(leftX, bottomY)
                    val cornerRadius = w * 0.032f

                    val playPath = buildNewYearRoundedTriangle(p1, p2, p3, cornerRadius)
                    val shadowPath = buildNewYearRoundedTriangle(
                        p1 + Offset(0f, w * 0.018f),
                        p2 + Offset(0f, w * 0.018f),
                        p3 + Offset(0f, w * 0.018f),
                        cornerRadius
                    )

                    drawPath(
                        path = shadowPath,
                        color = Color.Black.copy(alpha = 0.60f * clampedPlayAlpha)
                    )

                    // Warm gold outer glow behind playhead
                    drawPath(
                        path = playPath,
                        color = gold.copy(alpha = 0.34f * clampedPlayAlpha),
                        style = Stroke(
                            width = (w * 0.056f).coerceAtLeast(2f),
                            join = StrokeJoin.Round,
                            cap = StrokeCap.Round
                        )
                    )

                    // Rich luminous champagne-gold gradient fill
                    drawPath(
                        path = playPath,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFFF9E2), gold, amber),
                            start = Offset(leftX, topY),
                            end = Offset(rightX, bottomY)
                        ),
                        alpha = clampedPlayAlpha
                    )

                    // Thin specular edge highlight
                    drawPath(
                        path = playPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.85f * clampedPlayAlpha),
                                Color.White.copy(alpha = 0.16f * clampedPlayAlpha),
                                gold.copy(alpha = 0.45f * clampedPlayAlpha)
                            ),
                            start = Offset(leftX, topY),
                            end = Offset(rightX, bottomY)
                        ),
                        style = Stroke(
                            width = (w * 0.012f).coerceAtLeast(1f),
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // 7. Crisp 4-point starburst sparkles & micro stardust dots (strictly inside disc)
            val sp = sparkleProgress.coerceIn(0f, 1f)
            if (sp > 0.01f) {
                drawFourPointStar(
                    center = Offset(cx + w * 0.258f, cy - h * 0.335f),
                    radius = w * 0.062f * sp,
                    color = warmWhiteGold.copy(alpha = sp)
                )
                drawFourPointStar(
                    center = Offset(cx, cy - h * 0.382f),
                    radius = w * 0.039f * sp,
                    color = gold.copy(alpha = 0.92f * sp)
                )
                drawFourPointStar(
                    center = Offset(cx - w * 0.252f, cy + h * 0.328f),
                    radius = w * 0.042f * sp,
                    color = Color(0xFFBFFBFF).copy(alpha = sp)
                )

                if (!isCompact) {
                    val dotScale = sp
                    drawCircle(Color(0xFFFF82B2).copy(alpha = dotScale), radius = w * 0.016f, center = Offset(cx - w * 0.130f, cy - h * 0.362f))
                    drawCircle(Color(0xFF6CF6EC).copy(alpha = dotScale), radius = w * 0.014f, center = Offset(cx + w * 0.130f, cy - h * 0.366f))
                    drawCircle(gold.copy(alpha = dotScale), radius = w * 0.014f, center = Offset(cx - w * 0.112f, cy + h * 0.360f))
                    drawCircle(warmWhiteGold.copy(alpha = dotScale), radius = w * 0.016f, center = Offset(cx + w * 0.102f, cy + h * 0.362f))
                    drawCircle(Color(0xFFFF82B2).copy(alpha = dotScale), radius = w * 0.013f, center = Offset(cx, cy + h * 0.380f))
                }
            }

            // 8. Optional diagonal golden glass sheen sweep (Splash animation)
            if (sheenProgress in 0f..1f) {
                val clipCircle = Path().apply {
                    addOval(
                        Rect(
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
                                warmWhiteGold.copy(alpha = 0.28f),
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

            // 9. Luminous festive outer circular rim (gold -> rose -> cyan)
            val clampedRim = rimProgress.coerceIn(0f, 1f)
            if (clampedRim > 0.01f) {
                val rimStroke = (w * 0.025f).coerceAtLeast(1.5f)
                val rimRadius = discRadius - rimStroke * 0.5f
                val rimRect = Size(rimRadius * 2f, rimRadius * 2f)
                val rimTopLeft = Offset(cx - rimRadius, cy - rimRadius)
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            gold.copy(alpha = 0.96f),
                            rosePink.copy(alpha = 0.90f),
                            warmWhiteGold.copy(alpha = 0.95f),
                            cyan.copy(alpha = 0.90f),
                            gold.copy(alpha = 0.96f)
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

                if (!isCompact && clampedRim > 0.7f) {
                    drawArc(
                        color = warmWhiteGold.copy(alpha = 0.52f * ((clampedRim - 0.7f) / 0.3f)),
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

internal fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0.2f) return
    val inner = radius * 0.24f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun buildNewYearRoundedTriangle(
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
