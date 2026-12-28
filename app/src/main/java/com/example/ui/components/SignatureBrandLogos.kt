package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.min

/**
 * Brand Logo 3: **Aurora Equalizer**
 * Keeps the iconic circular Tuny Music emblem (curved sound brackets + center play triangle)
 * reimagined in deep midnight sapphire with purple & electric blue aurora glow and
 * subtle equalizer pulse bars nested beside the sound brackets.
 */
@Composable
fun AuroraPulseLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    rimProgress: Float = 1f,
    arcSweepProgress: Float = 1f,
    eqBars: FloatArray = floatArrayOf(0.55f, 0.90f, 0.60f),
    playScale: Float = 1f,
    playAlpha: Float = 1f,
    sheenProgress: Float = -1f
) {
    val violetBright = Color(0xFFD8B4FE)
    val purple = Color(0xFF9333EA)
    val violet = Color(0xFF6D28D9)
    val royalBlue = Color(0xFF3B82F6)
    val skyBlue = Color(0xFF38BDF8)
    val cyan = Color(0xFF22D3EE)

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
            val discRadius = w * 0.486f
            val isCompact = w < 110f

            // 1. Deep midnight sapphire radial disc (matching our signature circular disc silhouette)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1E2B66),
                        Color(0xFF0E163B),
                        Color(0xFF050817)
                    ),
                    center = Offset(cx - w * 0.14f, cy - h * 0.16f),
                    radius = discRadius * 1.48f
                ),
                radius = discRadius,
                center = center
            )

            // Subtle internal purple (left) & electric blue (right) aurora pools
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(purple.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx - w * 0.26f, cy),
                    radius = discRadius * 0.85f
                ),
                radius = discRadius,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(royalBlue.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx + w * 0.26f, cy),
                    radius = discRadius * 0.85f
                ),
                radius = discRadius,
                center = center
            )

            // 2. Concentric vinyl micro-grooves
            if (!isCompact) {
                val grooveRatios = floatArrayOf(0.445f, 0.415f, 0.342f, 0.312f)
                val grooveStroke = (w * 0.0045f).coerceAtLeast(1f)
                grooveRatios.forEachIndexed { idx, ratio ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.08f else 0.045f),
                        radius = w * ratio,
                        center = center,
                        style = Stroke(width = grooveStroke)
                    )
                }
            }

            // 3. Elevated mid ring & machined inner core recess
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF192356), Color(0xFF0D1333)),
                    center = Offset(cx - w * 0.06f, cy - h * 0.08f),
                    radius = w * 0.42f
                ),
                radius = w * 0.362f,
                center = center
            )

            val coreRadius = w * 0.258f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0F163D), Color(0xFF06091A)),
                    center = Offset(cx + w * 0.03f, cy + h * 0.03f),
                    radius = coreRadius * 1.25f
                ),
                radius = coreRadius,
                center = center
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        violetBright.copy(alpha = 0.32f),
                        Color.White.copy(alpha = 0.14f),
                        skyBlue.copy(alpha = 0.35f)
                    ),
                    start = Offset(cx - coreRadius, cy - coreRadius),
                    end = Offset(cx + coreRadius, cy + coreRadius)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = (w * 0.009f).coerceAtLeast(1.1f))
            )

            // 4. Left (Purple) & Right (Blue/Cyan) iconic curved acoustic brackets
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
                    colors = listOf(violetBright, purple, violet),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                )
                val rightBrush = Brush.verticalGradient(
                    colors = listOf(royalBlue, skyBlue, cyan),
                    startY = cy - arcRadius,
                    endY = cy + arcRadius
                )

                // Soft glowing halos behind brackets
                drawArc(
                    brush = leftBrush,
                    startAngle = leftStart,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcRect,
                    alpha = 0.32f,
                    style = Stroke(width = strokeW * 1.75f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = rightBrush,
                    startAngle = rightStart,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcRect,
                    alpha = 0.32f,
                    style = Stroke(width = strokeW * 1.75f, cap = StrokeCap.Round)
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

                // Crisp inner crest specular lines
                val crestSweep = (totalSweep - 14f).coerceAtLeast(0f)
                if (crestSweep > 2f) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.44f),
                        startAngle = 180f - crestSweep / 2f,
                        sweepAngle = crestSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRect,
                        style = Stroke(width = (strokeW * 0.22f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.44f),
                        startAngle = 360f - crestSweep / 2f,
                        sweepAngle = crestSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRect,
                        style = Stroke(width = (strokeW * 0.22f).coerceAtLeast(1f), cap = StrokeCap.Round)
                    )
                }

                // Subtle flanking equalizer pulse ticks nestled cleanly inside the brackets
                val eqBarW = (w * 0.020f).coerceAtLeast(1.3f)
                val eqSpacing = w * 0.030f
                val maxTickH = w * 0.16f
                val leftInnerX = cx - w * 0.242f
                val rightInnerX = cx + w * 0.242f
                for (i in 0 until 3) {
                    val level = eqBars.getOrElse(i) { 0.6f }.coerceIn(0.18f, 1.05f)
                    val th = maxTickH * level * clampedSweep
                    val topY = cy - th / 2f
                    val dx = (i - 1) * eqSpacing * 0.68f
                    if (!isCompact || i == 1) {
                        // Left purple eq tick (mirrored inward)
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(violetBright, purple)),
                            topLeft = Offset(leftInnerX + dx - eqBarW / 2f, topY),
                            size = Size(eqBarW, th),
                            cornerRadius = CornerRadius(eqBarW / 2f, eqBarW / 2f),
                            alpha = 0.72f
                        )
                        // Right blue/cyan eq tick
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(skyBlue, royalBlue)),
                            topLeft = Offset(rightInnerX - dx - eqBarW / 2f, topY),
                            size = Size(eqBarW, th),
                            cornerRadius = CornerRadius(eqBarW / 2f, eqBarW / 2f),
                            alpha = 0.72f
                        )
                    }
                }
            }

            // 5. Signature rounded-vertex Center Play Triangle (Ice-White -> Sky Blue -> Cyan)
            val clampedPlayAlpha = playAlpha.coerceIn(0f, 1f)
            if (clampedPlayAlpha > 0.01f && playScale > 0.01f) {
                val playWidth = w * 0.265f * playScale
                val playHeight = playWidth * 1.16f
                val leftX = cx - playWidth * 0.38f
                val rightX = cx + playWidth * 0.62f
                val topY = cy - playHeight * 0.50f
                val bottomY = cy + playHeight * 0.50f

                val p1 = Offset(leftX, topY)
                val p2 = Offset(rightX, cy)
                val p3 = Offset(leftX, bottomY)
                val cornerR = w * 0.032f * playScale

                val playPath = buildRoundedTrianglePathLocal(p1, p2, p3, cornerR)
                val shadowPath = buildRoundedTrianglePathLocal(
                    p1 + Offset(0f, w * 0.018f),
                    p2 + Offset(0f, w * 0.018f),
                    p3 + Offset(0f, w * 0.018f),
                    cornerR
                )
                drawPath(
                    path = shadowPath,
                    color = Color.Black.copy(alpha = 0.55f * clampedPlayAlpha)
                )
                drawPath(
                    path = playPath,
                    color = skyBlue.copy(alpha = 0.30f * clampedPlayAlpha),
                    style = Stroke(
                        width = (w * 0.052f).coerceAtLeast(2f),
                        join = StrokeJoin.Round,
                        cap = StrokeCap.Round
                    )
                )
                drawPath(
                    path = playPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF3E8FF), skyBlue, royalBlue),
                        start = Offset(leftX, topY),
                        end = Offset(rightX, bottomY)
                    ),
                    alpha = clampedPlayAlpha
                )
                drawPath(
                    path = playPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f * clampedPlayAlpha),
                            Color.White.copy(alpha = 0.12f * clampedPlayAlpha),
                            cyan.copy(alpha = 0.42f * clampedPlayAlpha)
                        ),
                        start = Offset(leftX, topY),
                        end = Offset(rightX, bottomY)
                    ),
                    style = Stroke(width = (w * 0.011f).coerceAtLeast(1f), join = StrokeJoin.Round)
                )
            }

            // 6. Optional diagonal glass sheen sweep (Splash animation)
            if (sheenProgress in 0f..1f) {
                val clipCircle = Path().apply {
                    addOval(Rect(cx - discRadius, cy - discRadius, cx + discRadius, cy + discRadius))
                }
                clipPath(clipCircle) {
                    val bandOffset = -w * 0.8f + sheenProgress * w * 2.6f
                    val bandWidth = w * 0.28f
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.26f),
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

            // 7. Luminous purple-blue-cyan outer rim trace
            val clampedRim = rimProgress.coerceIn(0f, 1f)
            if (clampedRim > 0.01f) {
                val rimStroke = (w * 0.025f).coerceAtLeast(1.5f)
                val rimR = discRadius - rimStroke * 0.5f
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(cyan, royalBlue, purple, violetBright, royalBlue, cyan),
                        center = center
                    ),
                    startAngle = -120f,
                    sweepAngle = 360f * clampedRim,
                    useCenter = false,
                    topLeft = Offset(cx - rimR, cy - rimR),
                    size = Size(rimR * 2f, rimR * 2f),
                    style = Stroke(width = rimStroke, cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Brand Logo 4: **Golden Vinyl**
 * Warm obsidian-espresso hi-fi vinyl disc with anisotropic champagne-gold sheen wedges,
 * concentric pressed grooves, amber-gold center label with obsidian play triangle,
 * and a precision brushed-gold tonearm accent.
 */
@Composable
fun GoldenVinylLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    discRotation: Float = 0f,
    rimProgress: Float = 1f,
    labelScale: Float = 1f,
    tonearmProgress: Float = 1f
) {
    val goldBright = Color(0xFFFEF08A)
    val gold = Color(0xFFF59E0B)
    val goldDeep = Color(0xFFB45309)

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
            val discRadius = w * 0.486f
            val isCompact = w < 110f

            // Rotating vinyl platter layer
            rotate(degrees = discRotation, pivot = center) {
                // 1. Deep espresso-obsidian vinyl record body
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF231B16),
                            Color(0xFF120E0B),
                            Color(0xFF080605)
                        ),
                        center = Offset(cx - w * 0.12f, cy - h * 0.12f),
                        radius = discRadius * 1.45f
                    ),
                    radius = discRadius,
                    center = center
                )

                // 2. Twin diagonal anisotropic light-sheen wedges (authentic vinyl record reflection)
                val discClip = Path().apply {
                    addOval(Rect(cx - discRadius, cy - discRadius, cx + discRadius, cy + discRadius))
                }
                clipPath(discClip) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                goldBright.copy(alpha = 0.24f),
                                Color.Transparent,
                                Color.Transparent,
                                gold.copy(alpha = 0.20f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = true,
                        topLeft = Offset(cx - discRadius, cy - discRadius),
                        size = Size(discRadius * 2f, discRadius * 2f)
                    )
                }

                // 3. Concentric pressed vinyl grooves
                val grooveRatios = if (isCompact) {
                    floatArrayOf(0.41f, 0.34f)
                } else {
                    floatArrayOf(0.445f, 0.412f, 0.379f, 0.346f, 0.313f, 0.282f)
                }
                val grooveStroke = (w * 0.006f).coerceAtLeast(1f)
                grooveRatios.forEachIndexed { idx, ratio ->
                    drawCircle(
                        color = if (idx % 2 == 0) {
                            goldBright.copy(alpha = 0.14f)
                        } else {
                            Color.White.copy(alpha = 0.07f)
                        },
                        radius = w * ratio,
                        center = center,
                        style = Stroke(width = grooveStroke)
                    )
                }
            }

            // 4. Warm brushed-gold center record label
            val clampedLabelScale = labelScale.coerceIn(0f, 1.15f)
            if (clampedLabelScale > 0.01f) {
                val labelRadius = w * 0.228f * clampedLabelScale
                // Soft outer dark recess groove around label
                drawCircle(
                    color = Color.Black.copy(alpha = 0.65f),
                    radius = labelRadius + (w * 0.018f),
                    center = center
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(goldBright, gold, goldDeep),
                        start = Offset(cx - labelRadius, cy - labelRadius),
                        end = Offset(cx + labelRadius, cy + labelRadius)
                    ),
                    radius = labelRadius,
                    center = center
                )
                // Crisp inner engraved ring on label
                if (!isCompact) {
                    drawCircle(
                        color = Color(0xFF451A03).copy(alpha = 0.38f),
                        radius = labelRadius * 0.84f,
                        center = center,
                        style = Stroke(width = (w * 0.007f).coerceAtLeast(1f))
                    )
                }

                // Rounded obsidian Play triangle centered on the gold label
                val playW = labelRadius * 0.86f
                val playH = playW * 1.10f
                val leftX = cx - playW * 0.36f
                val rightX = cx + playW * 0.64f
                val topY = cy - playH * 0.50f
                val bottomY = cy + playH * 0.50f
                val triPath = buildRoundedTrianglePathLocal(
                    Offset(leftX, topY),
                    Offset(rightX, cy),
                    Offset(leftX, bottomY),
                    labelRadius * 0.14f
                )
                drawPath(
                    path = triPath,
                    color = Color(0xFF140D08)
                )
                drawPath(
                    path = triPath,
                    color = goldBright.copy(alpha = 0.45f),
                    style = Stroke(width = (w * 0.008f).coerceAtLeast(0.8f), join = StrokeJoin.Round)
                )
            }

            // 5. Stylized brushed-gold turntable tonearm resting over the upper-right rim
            val clampedArm = tonearmProgress.coerceIn(0f, 1f)
            if (clampedArm > 0.02f) {
                val pivot = Offset(cx + w * 0.34f, cy - h * 0.32f)
                val needleRestAngle = 22f * clampedArm
                rotate(degrees = needleRestAngle - 22f, pivot = pivot) {
                    val armEnd = Offset(cx + w * 0.255f, cy + h * 0.03f)
                    val armStroke = (w * 0.032f).coerceAtLeast(1.8f)

                    // Tonearm shadow
                    drawLine(
                        color = Color.Black.copy(alpha = 0.55f),
                        start = pivot + Offset(1f, 2f),
                        end = armEnd + Offset(1f, 2f),
                        strokeWidth = armStroke * 1.25f,
                        cap = StrokeCap.Round
                    )
                    // Metallic champagne-gold arm bar
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(goldBright, gold, goldDeep),
                            start = pivot,
                            end = armEnd
                        ),
                        start = pivot,
                        end = armEnd,
                        strokeWidth = armStroke,
                        cap = StrokeCap.Round
                    )
                    // Headshell cartridge tip
                    val tip = armEnd + Offset(-w * 0.028f, h * 0.055f)
                    drawLine(
                        color = goldBright,
                        start = armEnd,
                        end = tip,
                        strokeWidth = armStroke * 1.15f,
                        cap = StrokeCap.Round
                    )
                    // Gimbal pivot cap
                    drawCircle(
                        color = goldDeep,
                        radius = (w * 0.052f).coerceAtLeast(2.6f),
                        center = pivot
                    )
                    drawCircle(
                        color = goldBright,
                        radius = (w * 0.026f).coerceAtLeast(1.4f),
                        center = pivot
                    )
                }
            }

            // 6. Brushed-gold outer rim trace
            val clampedRim = rimProgress.coerceIn(0f, 1f)
            if (clampedRim > 0.01f) {
                val rimStroke = (w * 0.025f).coerceAtLeast(1.5f)
                val rimR = discRadius - rimStroke * 0.5f
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(goldBright, gold, goldDeep, gold, goldBright),
                        center = center
                    ),
                    startAngle = -120f,
                    sweepAngle = 360f * clampedRim,
                    useCenter = false,
                    topLeft = Offset(cx - rimR, cy - rimR),
                    size = Size(rimR * 2f, rimR * 2f),
                    style = Stroke(width = rimStroke, cap = StrokeCap.Round)
                )
            }
        }
    }
}

private fun buildRoundedTrianglePathLocal(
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
