package com.example.ui.theme

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val IceHighlight = Color(0xFFF6FCFF)
private val IcePale = Color(0xFFD5F3FF)
private val IceGlacier = Color(0xFF8CD9F5)
private val IceDeep = Color(0xFF3E9DC9)
private val IceShadow = Color(0xFF145278)

private val DeepShadow = Color(0xFF05080F)
private val FissureCore = Color(0xFF0C1422)
private val SilverEdge = Color(0xFFEBF4FF)
private val CrispWhite = Color.White

/**
 * Reusable geometry & brush cache for [drawIceOverlay].
 */
internal class IceOverlayCache {
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedCorner = -1f
    private var cachedCenterX = -1f
    private var cachedCenterY = -1f
    private var cachedVariant = Int.MIN_VALUE
    private var cachedDensity = -1f
    private var cachedProgressQ = -1

    var safeCorner = 0f
        private set
    var maxSpan = 1f
        private set

    val clipPath = Path()
    val sheen1Path = Path()
    val sheen2Path = Path()
    val frostCrustPath = Path()
    val veinShadowPath = Path()
    val veinBrightPath = Path()

    var slabBrush: Brush? = null
        private set
    var sheen1Brush: Brush? = null
        private set
    var shelfBrush: Brush? = null
        private set
    var borderBrush: Brush? = null
        private set

    val bubbleX = FloatArray(14)
    val bubbleY = FloatArray(14)
    val bubbleR = FloatArray(14)
    val bubbleAlphaBase = FloatArray(14)

    fun prepare(
        w: Float,
        h: Float,
        center: Offset,
        cornerRadiusPx: Float,
        tapVariant: Int,
        density: Float,
        progress: Float
    ) {
        val corner = min(cornerRadiusPx, min(w, h) * 0.5f)
        val dp = density.coerceAtLeast(1f)
        val sameStatic = abs(cachedWidth - w) < 0.5f &&
            abs(cachedHeight - h) < 0.5f &&
            abs(cachedCorner - corner) < 0.5f &&
            abs(cachedDensity - density) < 0.01f &&
            cachedVariant == tapVariant
        val sameCenter = abs(cachedCenterX - center.x) < 1.5f &&
            abs(cachedCenterY - center.y) < 1.5f

        if (!sameStatic) {
            cachedWidth = w
            cachedHeight = h
            cachedCorner = corner
            cachedDensity = density
            cachedVariant = tapVariant
            cachedProgressQ = -1
            safeCorner = corner

            clipPath.reset()
            clipPath.addRoundRect(
                RoundRect(
                    rect = Rect(Offset.Zero, Size(w, h)),
                    cornerRadius = CornerRadius(corner, corner)
                )
            )

            val bandShift = ((tapVariant % 3) - 1) * w * 0.06f
            sheen1Path.reset()
            sheen1Path.moveTo(w * 0.06f + bandShift, 0f)
            sheen1Path.lineTo(w * 0.30f + bandShift, 0f)
            sheen1Path.lineTo(w * 0.08f + bandShift, h)
            sheen1Path.lineTo(-w * 0.06f + bandShift, h)
            sheen1Path.close()

            sheen2Path.reset()
            sheen2Path.moveTo(w * 0.46f + bandShift, 0f)
            sheen2Path.lineTo(w * 0.60f + bandShift, 0f)
            sheen2Path.lineTo(w * 0.36f + bandShift, h)
            sheen2Path.lineTo(w * 0.24f + bandShift, h)
            sheen2Path.close()

            slabBrush = Brush.linearGradient(
                colors = listOf(IceHighlight, IcePale, IceGlacier, IceDeep),
                start = Offset.Zero,
                end = Offset(w, h)
            )
            sheen1Brush = Brush.linearGradient(
                colors = listOf(IceHighlight.copy(alpha = 0.48f), IceHighlight.copy(alpha = 0.12f)),
                start = Offset.Zero,
                end = Offset(0f, h)
            )
            shelfBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, IceShadow.copy(alpha = 0.22f)),
                startY = h * 0.58f,
                endY = h
            )
            borderBrush = Brush.linearGradient(
                colors = listOf(IceHighlight, IcePale, IceGlacier, IceHighlight),
                start = Offset.Zero,
                end = Offset(w, h)
            )

            for (b in 0 until 14) {
                bubbleX[b] = w * ((((b * 73 + tapVariant * 31) % 92) + 4) / 100f)
                bubbleY[b] = h * ((((b * 41 + tapVariant * 59) % 86) + 7) / 100f)
                bubbleR[b] = (if (b % 4 == 0) 2.3f else if (b % 2 == 0) 1.5f else 1.0f) * dp
                bubbleAlphaBase[b] = 0.48f + (b % 3) * 0.14f
            }
        }

        if (!sameCenter || !sameStatic) {
            cachedCenterX = center.x
            cachedCenterY = center.y
            cachedProgressQ = -1
            maxSpan = maxOf(
                hypot(center.x, center.y),
                hypot(w - center.x, center.y),
                hypot(center.x, h - center.y),
                hypot(w - center.x, h - center.y)
            ).coerceAtLeast(36f * dp)
        }

        val pq = (progress.coerceIn(0.08f, 1f) * 48f).toInt()
        if (pq == cachedProgressQ) return
        cachedProgressQ = pq
        val p = pq / 48f

        val rimCrustMax = min(min(w, h) * 0.28f, 18f * dp)
        val edgeGrow = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
        frostCrustPath.reset()
        if (edgeGrow > 0.02f) {
            val stepPx = max(9f * dp, min(w, h) * 0.22f)
            val cols = (w / stepPx).toInt().coerceIn(5, 24)
            val rows = (h / stepPx).toInt().coerceIn(3, 12)

            frostCrustPath.moveTo(0f, 0f)
            frostCrustPath.lineTo(w, 0f)
            for (i in cols downTo 0) {
                val x = w * (i.toFloat() / cols.toFloat())
                val noise = (((i * 37 + tapVariant * 19) % 100) / 100f)
                val endBoost = if (i <= 1 || i >= cols - 1) 1.35f else 1f
                frostCrustPath.lineTo(x, rimCrustMax * (0.36f + 0.64f * noise) * endBoost * edgeGrow)
            }
            frostCrustPath.close()

            frostCrustPath.moveTo(0f, h)
            frostCrustPath.lineTo(w, h)
            for (i in cols downTo 0) {
                val x = w * (i.toFloat() / cols.toFloat())
                val noise = (((i * 53 + tapVariant * 29 + 17) % 100) / 100f)
                val endBoost = if (i <= 1 || i >= cols - 1) 1.35f else 1f
                frostCrustPath.lineTo(x, h - rimCrustMax * (0.34f + 0.66f * noise) * endBoost * edgeGrow)
            }
            frostCrustPath.close()

            frostCrustPath.moveTo(0f, 0f)
            frostCrustPath.lineTo(0f, h)
            for (i in rows downTo 0) {
                val y = h * (i.toFloat() / rows.toFloat())
                val noise = (((i * 41 + tapVariant * 13 + 9) % 100) / 100f)
                frostCrustPath.lineTo(rimCrustMax * (0.42f + 0.72f * noise) * edgeGrow, y)
            }
            frostCrustPath.close()

            frostCrustPath.moveTo(w, 0f)
            frostCrustPath.lineTo(w, h)
            for (i in rows downTo 0) {
                val y = h * (i.toFloat() / rows.toFloat())
                val noise = (((i * 47 + tapVariant * 23 + 31) % 100) / 100f)
                frostCrustPath.lineTo(w - rimCrustMax * (0.42f + 0.72f * noise) * edgeGrow, y)
            }
            frostCrustPath.close()
        }

        // Rebuild internal crystalline veins into reusable paths
        veinShadowPath.reset()
        veinBrightPath.reset()
        val veinCount = 10
        val baseAngle = (tapVariant % 7) * 0.27f
        val baseReach = min(maxSpan * 0.72f, max(min(w, h) * 0.95f, 44f * dp))
        for (i in 0 until veinCount) {
            val jitter = ((((i * 29 + tapVariant * 17) % 100) / 100f) - 0.5f) * 0.28f
            val angle = baseAngle + i * (2f * PI.toFloat() / veinCount) + jitter
            val lenFactor = 0.30f + (((i * 43 + tapVariant * 11) % 58) / 100f)
            val reach = baseReach * lenFactor * p
            val ca = cos(angle)
            val sa = sin(angle)
            val perp = angle + (PI.toFloat() / 2f)
            val cp = cos(perp)
            val sp = sin(perp)
            var curX = center.x
            var curY = center.y
            veinBrightPath.moveTo(curX, curY)
            veinShadowPath.moveTo(curX + 0.8f, curY + 0.9f)
            for (s in 1..3) {
                val frac = s / 3f
                val jag = ((((i * 19 + s * 31 + tapVariant * 7) % 100) / 100f) - 0.5f) * reach * 0.20f
                val nextX = center.x + ca * (reach * frac) + cp * jag
                val nextY = center.y + sa * (reach * frac) + sp * jag
                veinBrightPath.lineTo(nextX, nextY)
                veinShadowPath.lineTo(nextX + 0.8f, nextY + 0.9f)
                if (s == 2 && i % 2 == 0) {
                    val spurAngle = angle + if (i % 4 == 0) 0.68f else -0.64f
                    val sl = reach * 0.26f
                    veinBrightPath.moveTo(curX, curY)
                    veinBrightPath.lineTo(curX + cos(spurAngle) * sl, curY + sin(spurAngle) * sl)
                    veinBrightPath.moveTo(nextX, nextY)
                }
                curX = nextX
                curY = nextY
            }
        }
    }
}

/**
 * Reusable geometry & brush cache for [drawCrackOverlay].
 */
internal class CrackOverlayCache {
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedCorner = -1f
    private var cachedCenterX = -1f
    private var cachedCenterY = -1f
    private var cachedVariant = Int.MIN_VALUE
    private var cachedDensity = -1f
    private var cachedProgressQ = -1

    var safeCorner = 0f
        private set
    var maxSpan = 1f
        private set
    var crackReach = 1f
        private set

    val clipPath = Path()
    val shardWhitePath = Path()
    val shardSilverPath = Path()
    val shadowPath = Path()
    val corePath = Path()
    val highlightPath = Path()

    val crumbX = FloatArray(6)
    val crumbY = FloatArray(6)

    private val rayCount = 9
    private val rayAngles = FloatArray(rayCount)
    private val rayLengths = FloatArray(rayCount)
    private val nodeX = FloatArray(rayCount * 5)
    private val nodeY = FloatArray(rayCount * 5)

    fun prepare(
        w: Float,
        h: Float,
        center: Offset,
        cornerRadiusPx: Float,
        tapVariant: Int,
        density: Float,
        progress: Float
    ) {
        val corner = min(cornerRadiusPx, min(w, h) * 0.5f)
        val dp = density.coerceAtLeast(1f)
        val sameStatic = abs(cachedWidth - w) < 0.5f &&
            abs(cachedHeight - h) < 0.5f &&
            abs(cachedCorner - corner) < 0.5f &&
            abs(cachedDensity - density) < 0.01f &&
            cachedVariant == tapVariant
        val sameCenter = abs(cachedCenterX - center.x) < 1.5f &&
            abs(cachedCenterY - center.y) < 1.5f

        if (!sameStatic) {
            cachedWidth = w
            cachedHeight = h
            cachedCorner = corner
            cachedDensity = density
            cachedVariant = tapVariant
            cachedProgressQ = -1
            safeCorner = corner

            clipPath.reset()
            clipPath.addRoundRect(
                RoundRect(
                    rect = Rect(Offset.Zero, Size(w, h)),
                    cornerRadius = CornerRadius(corner, corner)
                )
            )
        }

        if (!sameCenter || !sameStatic) {
            cachedCenterX = center.x
            cachedCenterY = center.y
            cachedProgressQ = -1
            maxSpan = maxOf(
                hypot(center.x, center.y),
                hypot(w - center.x, center.y),
                hypot(center.x, h - center.y),
                hypot(w - center.x, h - center.y)
            ).coerceAtLeast(42f * dp)

            val baseJitter = (tapVariant % 13) * 0.29f
            for (c in 0 until 6) {
                val ca = baseJitter + c * (PI.toFloat() / 3f) + 0.3f
                val cr = (5.0f + (c % 3) * 2.2f) * dp
                crumbX[c] = center.x + cos(ca) * cr
                crumbY[c] = center.y + sin(ca) * cr
            }
        }

        val pq = (progress.coerceIn(0.18f, 1f) * 48f).toInt()
        if (pq == cachedProgressQ) return
        cachedProgressQ = pq
        val p = pq / 48f

        crackReach = maxSpan * (0.48f + 0.56f * p)
        val shadowOx = 1.0f * dp
        val shadowOy = 1.2f * dp
        val hiOx = -0.45f * dp
        val hiOy = -0.45f * dp
        val baseJitter = (tapVariant % 13) * 0.29f

        for (i in 0 until rayCount) {
            val hash = ((i * 53 + tapVariant * 29) % 100) / 100f
            val angle = baseJitter + i * (2f * PI.toFloat() / rayCount) + (hash - 0.5f) * 0.30f
            val lenFactor = 0.68f + (((i * 31 + tapVariant * 17) % 36) / 100f)
            rayAngles[i] = angle
            rayLengths[i] = crackReach * lenFactor

            val ca = cos(angle)
            val sa = sin(angle)
            val perpAngle = angle + (PI.toFloat() / 2f)
            val cp = cos(perpAngle)
            val sp = sin(perpAngle)
            val baseIdx = i * 5
            nodeX[baseIdx] = center.x
            nodeY[baseIdx] = center.y
            for (s in 1..4) {
                val frac = s / 4f
                val segHash = (((i * 23 + s * 41 + tapVariant * 19) % 100) / 100f) - 0.5f
                val jag = segHash * crackReach * (0.14f * frac)
                val dist = rayLengths[i] * frac
                nodeX[baseIdx + s] = center.x + ca * dist + cp * jag
                nodeY[baseIdx + s] = center.y + sa * dist + sp * jag
            }
        }

        shardWhitePath.reset()
        shardSilverPath.reset()
        for (k in 0 until rayCount) {
            if ((k + tapVariant) % 2 != 0) continue
            val ax = nodeX[k * 5 + 1]
            val ay = nodeY[k * 5 + 1]
            val next = (k + 1) % rayCount
            val bx = nodeX[next * 5 + 1]
            val by = nodeY[next * 5 + 1]
            val target = if (k % 4 == 0) shardWhitePath else shardSilverPath
            target.moveTo(center.x, center.y)
            target.lineTo(ax, ay)
            target.lineTo(bx, by)
            target.close()
        }

        shadowPath.reset()
        corePath.reset()
        highlightPath.reset()

        fun addSeg(sx: Float, sy: Float, ex: Float, ey: Float) {
            shadowPath.moveTo(sx + shadowOx, sy + shadowOy)
            shadowPath.lineTo(ex + shadowOx, ey + shadowOy)
            corePath.moveTo(sx, sy)
            corePath.lineTo(ex, ey)
            highlightPath.moveTo(sx + hiOx, sy + hiOy)
            highlightPath.lineTo(ex + hiOx, ey + hiOy)
        }

        for (i in 0 until rayCount) {
            val baseIdx = i * 5
            for (s in 0 until 4) {
                addSeg(nodeX[baseIdx + s], nodeY[baseIdx + s], nodeX[baseIdx + s + 1], nodeY[baseIdx + s + 1])
            }
            if (i % 2 == 0) {
                val fx = nodeX[baseIdx + 1]
                val fy = nodeY[baseIdx + 1]
                val forkAngle = rayAngles[i] + if ((i + tapVariant) % 4 == 0) 0.56f else -0.52f
                val forkLen = rayLengths[i] * 0.34f * p
                addSeg(fx, fy, fx + cos(forkAngle) * forkLen, fy + sin(forkAngle) * forkLen)
            }
            if (i % 3 == 1 && p > 0.55f) {
                val fx = nodeX[baseIdx + 2]
                val fy = nodeY[baseIdx + 2]
                val forkAngle = rayAngles[i] + if (i % 2 == 0) -0.48f else 0.48f
                val forkLen = rayLengths[i] * 0.25f * p
                addSeg(fx, fy, fx + cos(forkAngle) * forkLen, fy + sin(forkAngle) * forkLen)
            }
        }

        for (level in 1..2) {
            if (level == 2 && p < 0.42f) continue
            for (i in 0 until rayCount) {
                if (level == 2 && (i + tapVariant) % 3 == 0) continue
                val next = (i + 1) % rayCount
                addSeg(nodeX[i * 5 + level], nodeY[i * 5 + level], nodeX[next * 5 + level], nodeY[next * 5 + level])
            }
        }
    }
}

/**
 * Renders a realistic **hard-frozen ice** encasement over the pressed component.
 */
internal fun DrawScope.drawIceOverlay(
    center: Offset,
    progress: Float,
    alpha: Float,
    tapVariant: Int,
    cornerRadiusPx: Float,
    cache: IceOverlayCache = IceOverlayCache()
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.01f) return
    val p = progress.coerceIn(0.08f, 1f)

    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    cache.prepare(w, h, center, cornerRadiusPx, tapVariant, density, p)
    val freezeRadius = (cache.maxSpan * (0.22f + 0.88f * p)).coerceAtLeast(1f)
    val cr = CornerRadius(cache.safeCorner, cache.safeCorner)
    val ramp = 0.35f + 0.65f * p

    clipPath(cache.clipPath) {
        // 1. Solid semi-opaque frozen ice slab body
        cache.slabBrush?.let {
            drawRect(brush = it, alpha = 0.38f * safeAlpha * ramp)
        }

        // 2. Flash-freeze dense milky crust radiating from exact finger touch point
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    IceHighlight.copy(alpha = 0.62f * safeAlpha),
                    IcePale.copy(alpha = 0.38f * safeAlpha),
                    IceGlacier.copy(alpha = 0.16f * safeAlpha),
                    Color.Transparent
                ),
                center = center,
                radius = freezeRadius
            ),
            radius = freezeRadius,
            center = center
        )

        // 3. Sharp diagonal faceted ice-cube specular sheen bands
        cache.sheen1Brush?.let {
            drawPath(path = cache.sheen1Path, brush = it, alpha = safeAlpha * p)
        }
        drawPath(
            path = cache.sheen2Path,
            color = IceHighlight.copy(alpha = 0.22f * safeAlpha * p)
        )
        cache.shelfBrush?.let {
            drawRect(brush = it, alpha = safeAlpha * p)
        }

        // 4. Jagged rime-ice crust creeping inward around all 4 edges & corners
        if (p > 0.14f) {
            drawPath(
                path = cache.frostCrustPath,
                color = IceHighlight.copy(alpha = 0.56f * safeAlpha)
            )
            drawPath(
                path = cache.frostCrustPath,
                color = IceGlacier.copy(alpha = 0.68f * safeAlpha),
                style = Stroke(width = 1.0.dp.toPx(), join = StrokeJoin.Miter)
            )
        }

        // 5. Internal sharp ice stress veins & crystalline needles
        drawPath(
            path = cache.veinShadowPath,
            color = IceShadow.copy(alpha = 0.34f * safeAlpha),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
        drawPath(
            path = cache.veinBrightPath,
            color = IceHighlight.copy(alpha = 0.90f * safeAlpha),
            style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )

        // 6. Trapped frozen air bubbles inside the slab
        val bubbleFade = safeAlpha * p
        for (b in 0 until 14) {
            val pt = Offset(cache.bubbleX[b], cache.bubbleY[b])
            val br = cache.bubbleR[b]
            drawCircle(
                color = IceHighlight.copy(alpha = cache.bubbleAlphaBase[b] * bubbleFade),
                radius = br,
                center = pt
            )
            if (b % 4 == 0) {
                drawCircle(
                    color = IceShadow.copy(alpha = 0.25f * bubbleFade),
                    radius = br + 0.6.dp.toPx(),
                    center = pt,
                    style = Stroke(width = 0.6.dp.toPx())
                )
            }
        }

        // Sharp white freeze-origin core mark right under the finger
        drawCircle(
            color = IceHighlight.copy(alpha = 0.88f * safeAlpha),
            radius = 3.2.dp.toPx(),
            center = center
        )
        drawCircle(
            color = IceGlacier.copy(alpha = 0.72f * safeAlpha),
            radius = 7.5.dp.toPx(),
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
    }

    // 7. Thick 3D frozen-ice bevel border
    drawRoundRect(
        color = IceShadow.copy(alpha = 0.58f * safeAlpha),
        cornerRadius = cr,
        style = Stroke(width = 3.2.dp.toPx())
    )
    cache.borderBrush?.let {
        drawRoundRect(
            brush = it,
            alpha = 0.90f * safeAlpha,
            cornerRadius = cr,
            style = Stroke(width = 2.0.dp.toPx())
        )
    }
}

/**
 * Renders a realistic **tempered-glass shatter** pattern etched from the exact tap point.
 */
internal fun DrawScope.drawCrackOverlay(
    center: Offset,
    progress: Float,
    alpha: Float,
    tapVariant: Int,
    cornerRadiusPx: Float,
    cache: CrackOverlayCache = CrackOverlayCache()
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.01f) return
    val p = progress.coerceIn(0.18f, 1f)

    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    cache.prepare(w, h, center, cornerRadiusPx, tapVariant, density, p)
    val cr = CornerRadius(cache.safeCorner, cache.safeCorner)
    val bruiseR = min(cache.maxSpan * 0.42f, 38.dp.toPx()).coerceAtLeast(1f)

    clipPath(cache.clipPath) {
        // 1. Dark hard-press impact bruise beneath the shattered center
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    DeepShadow.copy(alpha = 0.44f * safeAlpha),
                    CrispWhite.copy(alpha = 0.14f * safeAlpha),
                    Color.Transparent
                ),
                center = center,
                radius = bruiseR
            ),
            radius = bruiseR,
            center = center
        )

        // 2. Subtle tilted glass-shard reflections catching light around the impact core
        drawPath(path = cache.shardWhitePath, color = CrispWhite.copy(alpha = 0.18f * safeAlpha))
        drawPath(path = cache.shardSilverPath, color = SilverEdge.copy(alpha = 0.10f * safeAlpha))

        // 3. Triple-pass etched glass fracture rendering
        drawPath(
            path = cache.shadowPath,
            color = DeepShadow.copy(alpha = 0.62f * safeAlpha),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
        drawPath(
            path = cache.corePath,
            color = FissureCore.copy(alpha = 0.78f * safeAlpha),
            style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
        drawPath(
            path = cache.highlightPath,
            color = CrispWhite.copy(alpha = 0.96f * safeAlpha),
            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )

        // 4. Expanding faint shockwave ring during initial impact animation
        if (p < 0.96f) {
            drawCircle(
                color = CrispWhite.copy(alpha = 0.48f * safeAlpha * (1f - p)),
                radius = (cache.crackReach * (0.14f + 0.86f * p)).coerceAtLeast(1f),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // 5. Crushed pulverized-glass impact nucleus
        drawCircle(
            color = DeepShadow.copy(alpha = 0.65f * safeAlpha),
            radius = 4.6.dp.toPx(),
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
        drawCircle(
            color = CrispWhite.copy(alpha = 0.96f * safeAlpha),
            radius = 2.8.dp.toPx(),
            center = center
        )
        val crumbR = 1.0.dp.toPx()
        for (c in 0 until 6) {
            drawCircle(
                color = if (c % 2 == 0) {
                    CrispWhite.copy(alpha = 0.85f * safeAlpha)
                } else {
                    FissureCore.copy(alpha = 0.55f * safeAlpha)
                },
                radius = crumbR,
                center = Offset(cache.crumbX[c], cache.crumbY[c])
            )
        }
    }

    // 6. Sharp tempered-glass stress hairline around the cracked button perimeter
    drawRoundRect(
        color = DeepShadow.copy(alpha = 0.42f * safeAlpha),
        cornerRadius = cr,
        style = Stroke(width = 2.2.dp.toPx())
    )
    drawRoundRect(
        color = CrispWhite.copy(alpha = 0.62f * safeAlpha),
        cornerRadius = cr,
        style = Stroke(width = 1.1.dp.toPx())
    )
}
