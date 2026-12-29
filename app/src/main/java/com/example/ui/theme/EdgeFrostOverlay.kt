package com.example.ui.theme

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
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

private val CrestWhite = Color(0xFFFFFFFF)
private val SnowWhite = Color(0xFFEAF7FF)
private val FrostPale = Color(0xFFB5E6FF)
private val FrostSky = Color(0xFF54C2FF)
private val FrostBlue = Color(0xFF1F93EB)
private val FrostDeep = Color(0xFF0A5CA8)

/**
 * Reusable geometry & brush cache for [drawFrostOverlay].
 * Precomputes rounded-rect perimeter points, deeply uneven multi-harmonic cloud wave envelopes,
 * corner puffs, and sparkle coordinates so animation stays silky smooth with zero per-frame allocations.
 */
internal class FrostOverlayCache {
    private var cachedWidth: Float = -1f
    private var cachedHeight: Float = -1f
    private var cachedCorner: Float = -1f
    private var cachedVariant: Int = Int.MIN_VALUE
    private var cachedDensity: Float = -1f
    private var cachedTapX: Float = -1f
    private var cachedTapY: Float = -1f
    private var cachedProgressQ: Int = -1

    var sampleCount: Int = 0
        private set
    var safeCorner: Float = 0f
        private set
    var baseTopDepth: Float = 0f
        private set
    var baseSideDepth: Float = 0f
        private set

    private var perimX = FloatArray(0)
    private var perimY = FloatArray(0)
    private var normX = FloatArray(0)
    private var normY = FloatArray(0)
    private var localMaxDepth = FloatArray(0)
    private var factorOuter = FloatArray(0)
    private var factorMid = FloatArray(0)
    private var factorInner = FloatArray(0)
    private var distFromTap = FloatArray(0)

    private var wavePtX = FloatArray(0)
    private var wavePtY = FloatArray(0)

    val clipPath = Path()
    val outerWave = Path()
    val midWave = Path()
    val innerRimWave = Path()
    val outerFrame = Path()
    val midFrame = Path()
    val innerFrame = Path()

    var puffCount: Int = 0
        private set
    var puffEdgeX = FloatArray(0)
        private set
    var puffEdgeY = FloatArray(0)
        private set
    var puffNormX = FloatArray(0)
        private set
    var puffNormY = FloatArray(0)
        private set
    var puffTargetDepth = FloatArray(0)
        private set
    var puffTapDist = FloatArray(0)
        private set
    var puffRadius = FloatArray(0)
        private set

    var sparkleCount: Int = 0
        private set
    var sparkleEdgeX = FloatArray(0)
        private set
    var sparkleEdgeY = FloatArray(0)
        private set
    var sparkleNormX = FloatArray(0)
        private set
    var sparkleNormY = FloatArray(0)
        private set
    var sparkleTargetDepth = FloatArray(0)
        private set
    var sparkleTapDist = FloatArray(0)
        private set
    var sparkleRadius = FloatArray(0)
        private set
    var sparklePhaseOffset = FloatArray(0)
        private set

    var outerBandBrush: Brush? = null
        private set
    var midBandBrush: Brush? = null
        private set
    var borderBrush: Brush? = null
        private set

    private fun ensureStaticGeometry(
        w: Float,
        h: Float,
        cornerRadiusPx: Float,
        tapVariant: Int,
        density: Float
    ) {
        val corner = min(cornerRadiusPx, min(w, h) * 0.49f)
        val sameSize = abs(cachedWidth - w) < 0.5f &&
            abs(cachedHeight - h) < 0.5f &&
            abs(cachedCorner - corner) < 0.5f &&
            abs(cachedDensity - density) < 0.01f
        if (sameSize && cachedVariant == tapVariant) return

        cachedWidth = w
        cachedHeight = h
        cachedCorner = corner
        cachedVariant = tapVariant
        cachedDensity = density
        cachedTapX = -1f
        cachedTapY = -1f
        cachedProgressQ = -1

        safeCorner = corner
        val dp = density.coerceAtLeast(1f)
        val minDim = min(w, h)
        val isCompactCircle = (max(w, h) / minDim.coerceAtLeast(1f)) < 1.35f

        // Smooth edge depth limits that scale naturally from tiny circle icons to wide song cards.
        // Never clamped to a flat fixed inner rectangle!
        baseTopDepth = if (isCompactCircle) {
            min(minDim * 0.25f, 12f * dp)
        } else {
            min(h * 0.30f, 21f * dp)
        }
        baseSideDepth = if (isCompactCircle) {
            baseTopDepth
        } else {
            // Allow fuller puffy frost clouds nestled inside rounded left/right ends
            min(min(w * 0.14f, h * 0.34f), 26f * dp)
        }

        val perimeter = 2f * (w + h)
        val count = (perimeter / (6.5f * dp)).toInt().coerceIn(56, 140)
        sampleCount = count

        if (perimX.size != count) {
            perimX = FloatArray(count)
            perimY = FloatArray(count)
            normX = FloatArray(count)
            normY = FloatArray(count)
            localMaxDepth = FloatArray(count)
            factorOuter = FloatArray(count)
            factorMid = FloatArray(count)
            factorInner = FloatArray(count)
            distFromTap = FloatArray(count)
            wavePtX = FloatArray(count)
            wavePtY = FloatArray(count)
        }

        val straightW = max(0f, w - 2f * corner)
        val straightH = max(0f, h - 2f * corner)
        val arcLen = 0.5f * PI.toFloat() * corner
        val totalLen = (2f * straightW + 2f * straightH + 4f * arcLen).coerceAtLeast(1f)

        val seedA = (tapVariant * 1.71f) % (2f * PI.toFloat())
        val seedB = (tapVariant * 2.93f + 1.1f) % (2f * PI.toFloat())
        val seedC = (tapVariant * 0.87f + 2.4f) % (2f * PI.toFloat())
        val seedD = (tapVariant * 3.41f + 0.6f) % (2f * PI.toFloat())

        // Integer harmonic counts so t=0 and t=1 wrap seamlessly around the rounded border
        val h1 = max(2, (perimeter / (155f * dp)).toInt().coerceIn(2, 6))
        val h2 = max(5, (perimeter / (72f * dp)).toInt().coerceIn(5, 13))
        val h3 = max(9, (perimeter / (38f * dp)).toInt().coerceIn(9, 22))
        val h4 = max(14, (perimeter / (22f * dp)).toInt().coerceIn(14, 34))

        fun evalPerim(t: Float, out: FloatArray) {
            var d = ((t % 1f) + 1f) % 1f * totalLen
            if (d <= straightW) {
                out[0] = corner + d; out[1] = 0f; out[2] = 0f; out[3] = 1f; return
            }
            d -= straightW
            if (d <= arcLen && corner > 0.01f) {
                val a = -PI.toFloat() / 2f + (d / corner)
                val ca = cos(a); val sa = sin(a)
                out[0] = w - corner + ca * corner; out[1] = corner + sa * corner
                out[2] = -ca; out[3] = -sa; return
            }
            d -= arcLen
            if (d <= straightH) {
                out[0] = w; out[1] = corner + d; out[2] = -1f; out[3] = 0f; return
            }
            d -= straightH
            if (d <= arcLen && corner > 0.01f) {
                val a = d / corner
                val ca = cos(a); val sa = sin(a)
                out[0] = w - corner + ca * corner; out[1] = h - corner + sa * corner
                out[2] = -ca; out[3] = -sa; return
            }
            d -= arcLen
            if (d <= straightW) {
                out[0] = w - corner - d; out[1] = h; out[2] = 0f; out[3] = -1f; return
            }
            d -= straightW
            if (d <= arcLen && corner > 0.01f) {
                val a = PI.toFloat() / 2f + (d / corner)
                val ca = cos(a); val sa = sin(a)
                out[0] = corner + ca * corner; out[1] = h - corner + sa * corner
                out[2] = -ca; out[3] = -sa; return
            }
            d -= arcLen
            if (d <= straightH) {
                out[0] = 0f; out[1] = h - corner - d; out[2] = 1f; out[3] = 0f; return
            }
            d -= straightH
            val a = PI.toFloat() + (if (corner > 0.01f) d / corner else 0f)
            val ca = cos(a); val sa = sin(a)
            out[0] = corner + ca * corner; out[1] = corner + sa * corner
            out[2] = -ca; out[3] = -sa
        }

        // Strongly uneven, cloud-like organic frost envelope in [0.16 .. 1.05]:
        // big billowing puffs alternate naturally with shallow crystalline dips!
        fun unevenCloudFactor(theta: Float, shift: Float): Float {
            val w1 = 0.5f + 0.5f * sin(theta * h1 + seedA + shift)
            val w2 = 0.5f + 0.5f * cos(theta * h2 - seedB + shift * 1.4f)
            val w3 = 0.5f + 0.5f * sin(theta * h3 + seedC - shift * 0.9f)
            val w4 = 0.5f + 0.5f * cos(theta * h4 - seedD + shift * 1.9f)
            // Squaring the slow blend creates pronounced deep cloud mounds and crisp shallow coves
            val mound = w1 * 0.42f + w2 * 0.30f + w3 * 0.18f + w4 * 0.10f
            val sculpted = mound * mound * 1.18f + 0.14f
            // Small pseudo-random irregular ridge bumps so neighboring lobes never match
            val puffPeak = (w2 * w3) * 0.42f
            return (sculpted + puffPeak).coerceIn(0.16f, 1.08f)
        }

        fun smoothEdgeDepth(nx: Float, ny: Float): Float {
            val ax = abs(nx)
            val ay = abs(ny)
            val denom = (ax + ay).coerceAtLeast(0.001f)
            val blendX = ax / denom
            val cornerBoost = 1f + (2f * ax * ay) * 0.28f
            return (baseTopDepth * (1f - blendX) + baseSideDepth * blendX) * cornerBoost
        }

        val tmp = FloatArray(4)
        for (i in 0 until count) {
            val t = i.toFloat() / count.toFloat()
            evalPerim(t, tmp)
            perimX[i] = tmp[0]
            perimY[i] = tmp[1]
            normX[i] = tmp[2]
            normY[i] = tmp[3]
            localMaxDepth[i] = smoothEdgeDepth(tmp[2], tmp[3])
            val theta = t * 2f * PI.toFloat()
            factorOuter[i] = unevenCloudFactor(theta, 0.0f)
            factorMid[i] = unevenCloudFactor(theta, 0.85f)
            factorInner[i] = unevenCloudFactor(theta, 1.75f)
        }

        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(
                rect = Rect(Offset.Zero, Size(w, h)),
                cornerRadius = CornerRadius(corner, corner)
            )
        )

        // Precompute irregular shoreline cloud puffs
        val pCount = (perimeter / (24f * dp)).toInt().coerceIn(10, 26)
        puffCount = pCount
        if (puffEdgeX.size != pCount) {
            puffEdgeX = FloatArray(pCount)
            puffEdgeY = FloatArray(pCount)
            puffNormX = FloatArray(pCount)
            puffNormY = FloatArray(pCount)
            puffTargetDepth = FloatArray(pCount)
            puffTapDist = FloatArray(pCount)
            puffRadius = FloatArray(pCount)
        }
        for (i in 0 until pCount) {
            val jitter = (((i * 37 + tapVariant * 19) % 100) - 50) / 100f * (0.45f / pCount)
            val t = ((i.toFloat() / pCount.toFloat()) + jitter + 1f) % 1f
            evalPerim(t, tmp)
            puffEdgeX[i] = tmp[0]
            puffEdgeY[i] = tmp[1]
            puffNormX[i] = tmp[2]
            puffNormY[i] = tmp[3]
            val edgeMax = smoothEdgeDepth(tmp[2], tmp[3])
            val factor = unevenCloudFactor(t * 2f * PI.toFloat(), 0.25f)
            puffTargetDepth[i] = edgeMax * factor * 0.76f
            puffRadius[i] = (edgeMax * (0.34f + ((i * 41 + tapVariant * 13) % 45) / 100f))
                .coerceAtLeast(3.5f * dp)
        }

        // Precompute fine sparkling frost crystals glinting along the irregular rim
        val sCount = (perimeter / (22f * dp)).toInt().coerceIn(10, 28)
        sparkleCount = sCount
        if (sparkleEdgeX.size != sCount) {
            sparkleEdgeX = FloatArray(sCount)
            sparkleEdgeY = FloatArray(sCount)
            sparkleNormX = FloatArray(sCount)
            sparkleNormY = FloatArray(sCount)
            sparkleTargetDepth = FloatArray(sCount)
            sparkleTapDist = FloatArray(sCount)
            sparkleRadius = FloatArray(sCount)
            sparklePhaseOffset = FloatArray(sCount)
        }
        for (s in 0 until sCount) {
            val t = ((s * 0.173f) + (tapVariant * 0.091f) + ((s * s) % 13) * 0.017f) % 1f
            evalPerim(t, tmp)
            sparkleEdgeX[s] = tmp[0]
            sparkleEdgeY[s] = tmp[1]
            sparkleNormX[s] = tmp[2]
            sparkleNormY[s] = tmp[3]
            val edgeMax = smoothEdgeDepth(tmp[2], tmp[3])
            val env = unevenCloudFactor(t * 2f * PI.toFloat(), 0.1f)
            val depthFrac = 0.18f + (((s * 43 + tapVariant * 17) % 78) / 100f)
            sparkleTargetDepth[s] = edgeMax * env * depthFrac
            sparkleRadius[s] = (if (s % 4 == 0) 1.55f else 0.9f) * dp
            sparklePhaseOffset[s] = s * 0.95f
        }

        outerBandBrush = Brush.verticalGradient(
            colors = listOf(FrostSky, FrostBlue, FrostSky),
            startY = 0f,
            endY = h
        )
        midBandBrush = Brush.horizontalGradient(
            colors = listOf(FrostPale, FrostSky, FrostPale),
            startX = 0f,
            endX = w
        )
        borderBrush = Brush.linearGradient(
            colors = listOf(FrostPale, FrostSky, FrostBlue, FrostPale),
            start = Offset.Zero,
            end = Offset(w, h)
        )
    }

    private fun updateTapDistances(w: Float, h: Float, tapX: Float, tapY: Float) {
        if (abs(cachedTapX - tapX) < 3f && abs(cachedTapY - tapY) < 3f) return
        cachedTapX = tapX
        cachedTapY = tapY
        cachedProgressQ = -1

        var maxDist = 1f
        for (i in 0 until sampleCount) {
            val d = hypot(perimX[i] - tapX, perimY[i] - tapY)
            distFromTap[i] = d
            if (d > maxDist) maxDist = d
        }
        val invMax = 1f / maxDist
        for (i in 0 until sampleCount) {
            distFromTap[i] *= invMax
        }
        for (i in 0 until puffCount) {
            puffTapDist[i] = (hypot(puffEdgeX[i] - tapX, puffEdgeY[i] - tapY) * invMax).coerceIn(0f, 1f)
        }
        for (s in 0 until sparkleCount) {
            sparkleTapDist[s] = (hypot(sparkleEdgeX[s] - tapX, sparkleEdgeY[s] - tapY) * invMax).coerceIn(0f, 1f)
        }
    }

    /**
     * Smooth ease-out reveal factor [0..1] for a perimeter point at normalized distance [dist]
     * from the finger tap point, creating a real racing frost-spread animation!
     */
    private fun revealAt(dist: Float, progress: Float): Float {
        if (progress >= 0.99f) return 1f
        val front = progress * 1.48f
        val local = ((front - dist * 0.85f) / 0.62f).coerceIn(0f, 1f)
        // Smoothstep curve for organic blooming frost growth
        return local * local * (3f - 2f * local)
    }

    private fun buildWaveInto(
        target: Path,
        frameTarget: Path,
        factors: FloatArray,
        depthScale: Float,
        progress: Float,
        w: Float,
        h: Float
    ) {
        val count = sampleCount
        val padX = w * 0.015f
        val padY = h * 0.02f
        val maxClampX = w - padX
        val maxClampY = h - padY
        // Keep safe inward limit relative to midpoint so opposite edges never cross on small icons
        val halfLimitX = w * 0.42f
        val halfLimitY = h * 0.40f

        for (i in 0 until count) {
            val reveal = revealAt(distFromTap[i], progress)
            val rawDepth = localMaxDepth[i] * depthScale * factors[i] * reveal
            val dx = (normX[i] * rawDepth).coerceIn(-halfLimitX, halfLimitX)
            val dy = (normY[i] * rawDepth).coerceIn(-halfLimitY, halfLimitY)
            wavePtX[i] = (perimX[i] + dx).coerceIn(padX, maxClampX)
            wavePtY[i] = (perimY[i] + dy).coerceIn(padY, maxClampY)
        }

        target.reset()
        val last = count - 1
        target.moveTo(
            (wavePtX[last] + wavePtX[0]) * 0.5f,
            (wavePtY[last] + wavePtY[0]) * 0.5f
        )
        for (i in 0 until count) {
            val next = if (i == last) 0 else i + 1
            val cx = wavePtX[i]
            val cy = wavePtY[i]
            target.quadraticTo(
                cx,
                cy,
                (cx + wavePtX[next]) * 0.5f,
                (cy + wavePtY[next]) * 0.5f
            )
        }
        target.close()

        frameTarget.reset()
        frameTarget.fillType = PathFillType.EvenOdd
        frameTarget.addPath(clipPath)
        frameTarget.addPath(target)
    }

    fun prepare(
        w: Float,
        h: Float,
        center: Offset,
        cornerRadiusPx: Float,
        tapVariant: Int,
        density: Float,
        progress: Float
    ) {
        ensureStaticGeometry(w, h, cornerRadiusPx, tapVariant, density)
        updateTapDistances(w, h, center.x, center.y)
        val quantized = (progress.coerceIn(0.02f, 1f) * 64f).toInt()
        if (quantized == cachedProgressQ) return
        cachedProgressQ = quantized

        val p = quantized / 64f
        buildWaveInto(outerWave, outerFrame, factorOuter, 1.0f, p, w, h)
        buildWaveInto(midWave, midFrame, factorMid, 0.72f, p, w, h)
        buildWaveInto(innerRimWave, innerFrame, factorInner, 0.42f, p, w, h)
    }
}

/**
 * Renders the **Frost** edge-bloom effect inspired by cold condensation & rime frost
 * racing unevenly around the rounded border from the tap point while keeping the center crystal clear.
 *
 * @param progress Freeze-in spread progress [0f..1f] (races outward from [center] and blooms inward).
 * @param shimmerPhase Continuous phase [0..2π] for gentle living rim glow & sparkling crystals while frozen.
 */
internal fun DrawScope.drawFrostOverlay(
    center: Offset,
    progress: Float,
    alpha: Float,
    tapVariant: Int,
    cornerRadiusPx: Float,
    cache: FrostOverlayCache = FrostOverlayCache(),
    shimmerPhase: Float = 0f
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.01f) return
    val p = progress.coerceIn(0.02f, 1f)

    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    cache.prepare(w, h, center, cornerRadiusPx, tapVariant, density, p)

    val safeCorner = cache.safeCorner
    val cr = CornerRadius(safeCorner, safeCorner)
    val breath = 0.88f + 0.12f * sin(shimmerPhase)

    clipPath(cache.clipPath) {
        // 1. Expanding icy cold mist bloom radiating from tap point during freeze-in
        val flashFade = if (p < 0.85f) 1f else (1f - (p - 0.85f) / 0.15f * 0.55f)
        val tapGlowR = (max(w, h) * (0.18f + 0.55f * p)).coerceAtLeast(18.dp.toPx())
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    FrostSky.copy(alpha = 0.18f * safeAlpha * flashFade),
                    FrostBlue.copy(alpha = 0.08f * safeAlpha * flashFade),
                    Color.Transparent
                ),
                center = center,
                radius = tapGlowR
            ),
            radius = tapGlowR,
            center = center
        )

        // 2. Soft feathered outer icy-blue haze behind the uneven white frost shoreline
        drawPath(
            path = cache.outerWave,
            color = FrostBlue.copy(alpha = 0.22f * safeAlpha * breath),
            style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = cache.outerWave,
            color = FrostSky.copy(alpha = 0.34f * safeAlpha * breath),
            style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // 3. Stratum A: Translucent sky-blue frost mist creeping unevenly inward from border
        cache.outerBandBrush?.let {
            drawPath(path = cache.outerFrame, brush = it, alpha = 0.44f * safeAlpha)
        }

        // 4. Stratum B: Denser feathery pale-blue cloud layer closer to the edges
        cache.midBandBrush?.let {
            drawPath(path = cache.midFrame, brush = it, alpha = 0.50f * safeAlpha)
        }

        // 5. Stratum C: Crisp icy-white rim accumulation right along the border
        drawPath(
            path = cache.innerFrame,
            color = FrostDeep.copy(alpha = 0.26f * safeAlpha)
        )
        drawPath(
            path = cache.innerFrame,
            color = SnowWhite.copy(alpha = 0.34f * safeAlpha)
        )

        // 6. Soft billowing frost cloud puffs nestled along the uneven shoreline (zero RadialGradient allocs)
        val puffCount = cache.puffCount
        for (i in 0 until puffCount) {
            val front = p * 1.48f
            val local = if (p >= 0.99f) 1f else ((front - cache.puffTapDist[i] * 0.85f) / 0.62f).coerceIn(0f, 1f)
            if (local <= 0.05f) continue
            val eased = local * local * (3f - 2f * local)
            val d = cache.puffTargetDepth[i] * eased
            val px = cache.puffEdgeX[i] + cache.puffNormX[i] * d
            val py = cache.puffEdgeY[i] + cache.puffNormY[i] * d
            val pr = cache.puffRadius[i] * (0.45f + 0.55f * eased)
            val pa = safeAlpha * eased
            drawCircle(
                color = FrostPale.copy(alpha = 0.14f * pa),
                radius = pr,
                center = Offset(px, py)
            )
            drawCircle(
                color = CrestWhite.copy(alpha = 0.24f * pa),
                radius = pr * 0.52f,
                center = Offset(px, py)
            )
        }

        // 7. Signature glowing snowy-white wave crest tracing the uneven frost shoreline
        drawPath(
            path = cache.outerWave,
            color = FrostPale.copy(alpha = 0.50f * safeAlpha * breath),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = cache.outerWave,
            color = CrestWhite.copy(alpha = (0.88f + 0.10f * sin(shimmerPhase * 1.5f)) * safeAlpha),
            style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = cache.midWave,
            color = SnowWhite.copy(alpha = 0.58f * safeAlpha),
            style = Stroke(width = 0.95.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // 8. Fine sparkling crystalline frost dust that twinkles gently while frozen
        val sparkleCount = cache.sparkleCount
        for (s in 0 until sparkleCount) {
            val front = p * 1.48f
            val local = if (p >= 0.99f) 1f else ((front - cache.sparkleTapDist[s] * 0.85f) / 0.55f).coerceIn(0f, 1f)
            if (local <= 0.1f) continue
            val d = cache.sparkleTargetDepth[s] * local
            val sx = cache.sparkleEdgeX[s] + cache.sparkleNormX[s] * d
            val sy = cache.sparkleEdgeY[s] + cache.sparkleNormY[s] * d
            val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(shimmerPhase * 2f + cache.sparklePhaseOffset[s]))
            val sr = cache.sparkleRadius[s] * (0.75f + 0.35f * twinkle)
            drawCircle(
                color = CrestWhite.copy(alpha = (0.72f * twinkle) * safeAlpha * local),
                radius = sr,
                center = Offset(sx, sy)
            )
        }
    }

    // 9. Crisp glowing electric icy-blue outer frame border (subtly breathing while frozen)
    drawRoundRect(
        color = FrostBlue.copy(alpha = 0.52f * safeAlpha * breath),
        cornerRadius = cr,
        style = Stroke(width = 3.4.dp.toPx())
    )
    cache.borderBrush?.let {
        drawRoundRect(
            brush = it,
            alpha = (0.86f + 0.12f * sin(shimmerPhase)) * safeAlpha,
            cornerRadius = cr,
            style = Stroke(width = 1.9.dp.toPx())
        )
    }
    drawRoundRect(
        color = CrestWhite.copy(alpha = 0.72f * safeAlpha),
        cornerRadius = cr,
        style = Stroke(width = 0.75.dp.toPx())
    )
}
