package com.example.ui.theme

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders a realistic **hard-frozen ice** encasement over the pressed component:
 * - Translucent frosted glacier slab glaze covering the entire control
 * - Flash-freeze crystalline nucleus spreading outward from the exact tap point
 * - Jagged rime-ice crust creeping inward from all four borders and corners
 * - Sharp diagonal ice-cube facet sheen planes (solid glossy refraction)
 * - Fine internal stress-fracture veins & trapped frozen air bubbles
 * - Thick 3D ice bevel border (deep glacier shadow + icy cyan + crisp white highlight)
 */
internal fun DrawScope.drawFrostOverlay(
    center: Offset,
    progress: Float,
    alpha: Float,
    tapVariant: Int,
    cornerRadiusPx: Float
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.01f) return
    val p = progress.coerceIn(0.08f, 1f)

    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    val maxSpan = maxOf(
        hypot(center.x, center.y),
        hypot(w - center.x, center.y),
        hypot(center.x, h - center.y),
        hypot(w - center.x, h - center.y)
    ).coerceAtLeast(36.dp.toPx())

    val freezeRadius = (maxSpan * (0.22f + 0.88f * p)).coerceAtLeast(1f)
    val rimCrustMax = min(min(w, h) * 0.28f, 18.dp.toPx())
    val safeCorner = min(cornerRadiusPx, min(w, h) * 0.5f)

    val iceHighlight = Color(0xFFF6FCFF)
    val icePale = Color(0xFFD5F3FF)
    val iceGlacier = Color(0xFF8CD9F5)
    val iceDeep = Color(0xFF3E9DC9)
    val iceShadow = Color(0xFF145278)

    val clip = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(Offset.Zero, size),
                cornerRadius = CornerRadius(safeCorner, safeCorner)
            )
        )
    }

    clipPath(clip) {
        // 1. Solid semi-opaque frozen ice slab body (keeps label legible behind cloudy ice)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    iceHighlight.copy(alpha = 0.42f * safeAlpha * (0.35f + 0.65f * p)),
                    icePale.copy(alpha = 0.34f * safeAlpha * (0.35f + 0.65f * p)),
                    iceGlacier.copy(alpha = 0.38f * safeAlpha * (0.35f + 0.65f * p)),
                    iceDeep.copy(alpha = 0.30f * safeAlpha * (0.35f + 0.65f * p))
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // 2. Flash-freeze dense milky crust radiating from exact finger touch point
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    iceHighlight.copy(alpha = 0.62f * safeAlpha),
                    icePale.copy(alpha = 0.38f * safeAlpha),
                    iceGlacier.copy(alpha = 0.16f * safeAlpha),
                    Color.Transparent
                ),
                center = center,
                radius = freezeRadius
            ),
            radius = freezeRadius,
            center = center
        )

        // 3. Sharp diagonal faceted ice-cube specular sheen bands (hard solid glass/ice look)
        val bandShift = ((tapVariant % 3) - 1) * w * 0.06f
        val sheen1 = Path().apply {
            moveTo(w * 0.06f + bandShift, 0f)
            lineTo(w * 0.30f + bandShift, 0f)
            lineTo(w * 0.08f + bandShift, h)
            lineTo(-w * 0.06f + bandShift, h)
            close()
        }
        drawPath(
            path = sheen1,
            brush = Brush.linearGradient(
                colors = listOf(
                    iceHighlight.copy(alpha = 0.48f * safeAlpha * p),
                    iceHighlight.copy(alpha = 0.12f * safeAlpha * p)
                ),
                start = Offset(0f, 0f),
                end = Offset(0f, h)
            )
        )
        val sheen2 = Path().apply {
            moveTo(w * 0.46f + bandShift, 0f)
            lineTo(w * 0.60f + bandShift, 0f)
            lineTo(w * 0.36f + bandShift, h)
            lineTo(w * 0.24f + bandShift, h)
            close()
        }
        drawPath(
            path = sheen2,
            color = iceHighlight.copy(alpha = 0.22f * safeAlpha * p)
        )

        // Subtle lower dark glacier shelf for 3D frozen block thickness
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    iceShadow.copy(alpha = 0.22f * safeAlpha * p)
                ),
                startY = h * 0.58f,
                endY = h
            )
        )

        // 4. Jagged rime-ice crust creeping inward around all 4 edges & corners
        val edgeGrow = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
        if (edgeGrow > 0.02f) {
            val stepPx = max(9.dp.toPx(), min(w, h) * 0.22f)
            val cols = (w / stepPx).toInt().coerceIn(5, 28)
            val rows = (h / stepPx).toInt().coerceIn(3, 14)

            val frostCrustPath = Path()
            // Top rime fringe
            frostCrustPath.moveTo(0f, 0f)
            frostCrustPath.lineTo(w, 0f)
            for (i in cols downTo 0) {
                val x = w * (i.toFloat() / cols.toFloat())
                val noise = (((i * 37 + tapVariant * 19) % 100) / 100f)
                val endBoost = if (i <= 1 || i >= cols - 1) 1.35f else 1f
                val depth = rimCrustMax * (0.36f + 0.64f * noise) * endBoost * edgeGrow
                frostCrustPath.lineTo(x, depth)
            }
            frostCrustPath.close()

            // Bottom rime fringe
            frostCrustPath.moveTo(0f, h)
            frostCrustPath.lineTo(w, h)
            for (i in cols downTo 0) {
                val x = w * (i.toFloat() / cols.toFloat())
                val noise = (((i * 53 + tapVariant * 29 + 17) % 100) / 100f)
                val endBoost = if (i <= 1 || i >= cols - 1) 1.35f else 1f
                val depth = rimCrustMax * (0.34f + 0.66f * noise) * endBoost * edgeGrow
                frostCrustPath.lineTo(x, h - depth)
            }
            frostCrustPath.close()

            // Left rime fringe
            frostCrustPath.moveTo(0f, 0f)
            frostCrustPath.lineTo(0f, h)
            for (i in rows downTo 0) {
                val y = h * (i.toFloat() / rows.toFloat())
                val noise = (((i * 41 + tapVariant * 13 + 9) % 100) / 100f)
                val depth = rimCrustMax * (0.42f + 0.72f * noise) * edgeGrow
                frostCrustPath.lineTo(depth, y)
            }
            frostCrustPath.close()

            // Right rime fringe
            frostCrustPath.moveTo(w, 0f)
            frostCrustPath.lineTo(w, h)
            for (i in rows downTo 0) {
                val y = h * (i.toFloat() / rows.toFloat())
                val noise = (((i * 47 + tapVariant * 23 + 31) % 100) / 100f)
                val depth = rimCrustMax * (0.42f + 0.72f * noise) * edgeGrow
                frostCrustPath.lineTo(w - depth, y)
            }
            frostCrustPath.close()

            drawPath(
                path = frostCrustPath,
                color = iceHighlight.copy(alpha = 0.56f * safeAlpha)
            )
            drawPath(
                path = frostCrustPath,
                color = iceGlacier.copy(alpha = 0.68f * safeAlpha),
                style = Stroke(width = 1.0.dp.toPx(), join = StrokeJoin.Miter)
            )
        }

        // 5. Internal sharp ice stress veins & crystalline needles radiating from tap point
        val veinCount = 10
        val veinShadowPath = Path()
        val veinBrightPath = Path()
        val baseAngle = (tapVariant % 7) * 0.27f

        for (i in 0 until veinCount) {
            val jitter = ((((i * 29 + tapVariant * 17) % 100) / 100f) - 0.5f) * 0.28f
            val angle = baseAngle + i * (2f * PI.toFloat() / veinCount) + jitter
            val lenFactor = 0.30f + (((i * 43 + tapVariant * 11) % 58) / 100f)
            val reach = min(maxSpan * 0.72f, max(size.minDimension * 0.95f, 44.dp.toPx())) * lenFactor * p
            val segs = 3
            var cur = center
            veinBrightPath.moveTo(cur.x, cur.y)
            veinShadowPath.moveTo(cur.x + 0.8f, cur.y + 0.9f)
            for (s in 1..segs) {
                val frac = s.toFloat() / segs
                val perp = angle + (PI.toFloat() / 2f)
                val jag = ((((i * 19 + s * 31 + tapVariant * 7) % 100) / 100f) - 0.5f) * reach * 0.20f
                val next = Offset(
                    center.x + cos(angle) * (reach * frac) + cos(perp) * jag,
                    center.y + sin(angle) * (reach * frac) + sin(perp) * jag
                )
                veinBrightPath.lineTo(next.x, next.y)
                veinShadowPath.lineTo(next.x + 0.8f, next.y + 0.9f)

                // Tiny angled crystalline spur off major needles
                if (s == 2 && i % 2 == 0) {
                    val sa = angle + if (i % 4 == 0) 0.68f else -0.64f
                    val sl = reach * 0.26f
                    val spur = Offset(cur.x + cos(sa) * sl, cur.y + sin(sa) * sl)
                    veinBrightPath.moveTo(cur.x, cur.y)
                    veinBrightPath.lineTo(spur.x, spur.y)
                    veinBrightPath.moveTo(next.x, next.y)
                }
                cur = next
            }
        }

        drawPath(
            path = veinShadowPath,
            color = iceShadow.copy(alpha = 0.34f * safeAlpha),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
        drawPath(
            path = veinBrightPath,
            color = iceHighlight.copy(alpha = 0.90f * safeAlpha),
            style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )

        // 6. Trapped frozen air bubbles & sharp ice crystal sparkles inside the slab
        for (b in 0 until 14) {
            val bxFrac = (((b * 73 + tapVariant * 31) % 92) + 4) / 100f
            val byFrac = (((b * 41 + tapVariant * 59) % 86) + 7) / 100f
            val bx = w * bxFrac
            val by = h * byFrac
            val bubbleR = (if (b % 4 == 0) 2.3.dp else if (b % 2 == 0) 1.5.dp else 1.0.dp).toPx()
            drawCircle(
                color = iceHighlight.copy(alpha = (0.48f + (b % 3) * 0.14f) * safeAlpha * p),
                radius = bubbleR,
                center = Offset(bx, by)
            )
            if (b % 4 == 0) {
                drawCircle(
                    color = iceShadow.copy(alpha = 0.25f * safeAlpha * p),
                    radius = bubbleR + 0.6.dp.toPx(),
                    center = Offset(bx, by),
                    style = Stroke(width = 0.6.dp.toPx())
                )
            }
        }

        // Sharp white freeze-origin core mark right under the finger
        drawCircle(
            color = iceHighlight.copy(alpha = 0.88f * safeAlpha),
            radius = 3.2.dp.toPx(),
            center = center
        )
        drawCircle(
            color = iceGlacier.copy(alpha = 0.72f * safeAlpha),
            radius = 7.5.dp.toPx(),
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
    }

    // 7. Thick 3D frozen-ice bevel border (deep glacier shadow + cyan + crisp specular white)
    drawRoundRect(
        color = iceShadow.copy(alpha = 0.58f * safeAlpha),
        cornerRadius = CornerRadius(safeCorner, safeCorner),
        style = Stroke(width = 3.2.dp.toPx())
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                iceHighlight.copy(alpha = 0.96f * safeAlpha),
                icePale.copy(alpha = 0.85f * safeAlpha),
                iceGlacier.copy(alpha = 0.82f * safeAlpha),
                iceHighlight.copy(alpha = 0.92f * safeAlpha)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        cornerRadius = CornerRadius(safeCorner, safeCorner),
        style = Stroke(width = 2.0.dp.toPx())
    )
}

/**
 * Renders a realistic **tempered-glass shatter** pattern etched from the exact tap point:
 * - Crushed-glass dark impact bruise + pulverized bright center flecks
 * - 9 jagged full-reach fracture rays extending across the button to its edges
 * - Triple-layer etched depth (deep shadow + dark fissure core + gleaming white bevel)
 *   so cracks look razor-sharp on BOTH dark and light themes
 * - Secondary splinters, natural broken spiderweb rings, and tilted light-catching shards
 */
internal fun DrawScope.drawCrackOverlay(
    center: Offset,
    progress: Float,
    alpha: Float,
    tapVariant: Int,
    cornerRadiusPx: Float
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.01f) return
    val p = progress.coerceIn(0.18f, 1f)

    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    val maxSpan = maxOf(
        hypot(center.x, center.y),
        hypot(w - center.x, center.y),
        hypot(center.x, h - center.y),
        hypot(w - center.x, h - center.y)
    ).coerceAtLeast(42.dp.toPx())

    val crackReach = maxSpan * (0.48f + 0.56f * p)
    val shadowOffset = Offset(1.0.dp.toPx(), 1.2.dp.toPx())
    val highlightOffset = Offset(-0.45.dp.toPx(), -0.45.dp.toPx())

    val deepShadow = Color(0xFF05080F)
    val fissureCore = Color(0xFF0C1422)
    val silverEdge = Color(0xFFEBF4FF)
    val crispWhite = Color.White
    val safeCorner = min(cornerRadiusPx, min(w, h) * 0.5f)

    val baseJitter = ((tapVariant % 13) * 0.29f)
    val rayCount = 9
    val rayAngles = FloatArray(rayCount)
    val rayLengths = FloatArray(rayCount)
    val rayNodes = Array(rayCount) { emptyList<Offset>() }

    for (i in 0 until rayCount) {
        val hash = ((i * 53 + tapVariant * 29) % 100) / 100f
        val angleJitter = (hash - 0.5f) * 0.30f
        val angle = baseJitter + i * (2f * PI.toFloat() / rayCount) + angleJitter
        val lenFactor = 0.68f + (((i * 31 + tapVariant * 17) % 36) / 100f)
        rayAngles[i] = angle
        rayLengths[i] = crackReach * lenFactor

        // 4-segment realistic jagged fracture polyline reaching all the way to edges
        val segments = 4
        val pts = ArrayList<Offset>(segments + 1)
        pts.add(center)
        for (s in 1..segments) {
            val frac = s.toFloat() / segments.toFloat()
            val segHash = (((i * 23 + s * 41 + tapVariant * 19) % 100) / 100f) - 0.5f
            val perpAngle = angle + (PI.toFloat() / 2f)
            val jag = segHash * crackReach * (0.14f * frac)
            val dist = rayLengths[i] * frac
            pts.add(
                Offset(
                    center.x + cos(angle) * dist + cos(perpAngle) * jag,
                    center.y + sin(angle) * dist + sin(perpAngle) * jag
                )
            )
        }
        rayNodes[i] = pts
    }

    val clip = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(Offset.Zero, size),
                cornerRadius = CornerRadius(safeCorner, safeCorner)
            )
        )
    }

    clipPath(clip) {
        // 1. Dark hard-press impact bruise beneath the shattered center
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    deepShadow.copy(alpha = 0.44f * safeAlpha),
                    crispWhite.copy(alpha = 0.14f * safeAlpha),
                    Color.Transparent
                ),
                center = center,
                radius = min(maxSpan * 0.42f, 38.dp.toPx()).coerceAtLeast(1f)
            ),
            radius = min(maxSpan * 0.42f, 38.dp.toPx()).coerceAtLeast(1f),
            center = center
        )

        // 2. Subtle tilted glass-shard reflections catching light around the impact core
        for (k in 0 until rayCount) {
            if ((k + tapVariant) % 2 != 0) continue
            val a = rayNodes[k][1]
            val b = rayNodes[(k + 1) % rayCount][1]
            val shard = Path().apply {
                moveTo(center.x, center.y)
                lineTo(a.x, a.y)
                lineTo(b.x, b.y)
                close()
            }
            drawPath(
                path = shard,
                color = if (k % 4 == 0) {
                    crispWhite.copy(alpha = 0.18f * safeAlpha)
                } else {
                    silverEdge.copy(alpha = 0.10f * safeAlpha)
                }
            )
        }

        // 3. Build unified fracture paths for triple-pass etched glass rendering
        val shadowPath = Path()
        val corePath = Path()
        val highlightPath = Path()

        fun addSegment(start: Offset, end: Offset) {
            shadowPath.moveTo(start.x + shadowOffset.x, start.y + shadowOffset.y)
            shadowPath.lineTo(end.x + shadowOffset.x, end.y + shadowOffset.y)
            corePath.moveTo(start.x, start.y)
            corePath.lineTo(end.x, end.y)
            highlightPath.moveTo(start.x + highlightOffset.x, start.y + highlightOffset.y)
            highlightPath.lineTo(end.x + highlightOffset.x, end.y + highlightOffset.y)
        }

        for (i in 0 until rayCount) {
            val pts = rayNodes[i]
            for (s in 0 until pts.size - 1) {
                addSegment(pts[s], pts[s + 1])
            }

            // Secondary forked side splinters off mid-segments for realistic shatter density
            if (i % 2 == 0) {
                val forkOrigin = pts[1]
                val forkAngle = rayAngles[i] + if ((i + tapVariant) % 4 == 0) 0.56f else -0.52f
                val forkLen = rayLengths[i] * 0.34f * p
                val forkEnd = Offset(
                    forkOrigin.x + cos(forkAngle) * forkLen,
                    forkOrigin.y + sin(forkAngle) * forkLen
                )
                addSegment(forkOrigin, forkEnd)
            }
            if (i % 3 == 1 && p > 0.55f) {
                val forkOrigin = pts[2]
                val forkAngle = rayAngles[i] + if (i % 2 == 0) -0.48f else 0.48f
                val forkLen = rayLengths[i] * 0.25f * p
                val forkEnd = Offset(
                    forkOrigin.x + cos(forkAngle) * forkLen,
                    forkOrigin.y + sin(forkAngle) * forkLen
                )
                addSegment(forkOrigin, forkEnd)
            }
        }

        // Natural broken spiderweb cross-cracks connecting adjacent rays (2 rings)
        for (level in intArrayOf(1, 2)) {
            if (level == 2 && p < 0.42f) continue
            for (i in 0 until rayCount) {
                if (level == 2 && (i + tapVariant) % 3 == 0) continue
                addSegment(rayNodes[i][level], rayNodes[(i + 1) % rayCount][level])
            }
        }

        // Pass A: deep etched glass cavity shadow underneath
        drawPath(
            path = shadowPath,
            color = deepShadow.copy(alpha = 0.62f * safeAlpha),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
        // Pass B: dark razor fissure core (visible on light & white buttons too!)
        drawPath(
            path = corePath,
            color = fissureCore.copy(alpha = 0.78f * safeAlpha),
            style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
        // Pass C: bright silver-white fracture bevel highlight catching screen light
        drawPath(
            path = highlightPath,
            color = crispWhite.copy(alpha = 0.96f * safeAlpha),
            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )

        // 4. Expanding faint shockwave ring only during the initial impact animation
        if (p < 0.96f) {
            drawCircle(
                color = crispWhite.copy(alpha = 0.48f * safeAlpha * (1f - p)),
                radius = (crackReach * (0.14f + 0.86f * p)).coerceAtLeast(1f),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // 5. Crushed pulverized-glass impact nucleus right where the finger struck
        drawCircle(
            color = deepShadow.copy(alpha = 0.65f * safeAlpha),
            radius = 4.6.dp.toPx(),
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
        drawCircle(
            color = crispWhite.copy(alpha = 0.96f * safeAlpha),
            radius = 2.8.dp.toPx(),
            center = center
        )
        // Tiny micro glass crumbs around the nucleus
        for (c in 0 until 6) {
            val ca = baseJitter + c * (PI.toFloat() / 3f) + 0.3f
            val cr = (5.0f + (c % 3) * 2.2f).dp.toPx()
            drawCircle(
                color = if (c % 2 == 0) crispWhite.copy(alpha = 0.85f * safeAlpha) else fissureCore.copy(alpha = 0.55f * safeAlpha),
                radius = 1.0.dp.toPx(),
                center = Offset(center.x + cos(ca) * cr, center.y + sin(ca) * cr)
            )
        }
    }

    // 6. Sharp tempered-glass stress hairline around the cracked button perimeter
    drawRoundRect(
        color = deepShadow.copy(alpha = 0.42f * safeAlpha),
        cornerRadius = CornerRadius(safeCorner, safeCorner),
        style = Stroke(width = 2.2.dp.toPx())
    )
    drawRoundRect(
        color = crispWhite.copy(alpha = 0.62f * safeAlpha),
        cornerRadius = CornerRadius(safeCorner, safeCorner),
        style = Stroke(width = 1.1.dp.toPx())
    )
}
