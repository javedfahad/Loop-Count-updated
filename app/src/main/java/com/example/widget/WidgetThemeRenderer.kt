package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.ThemeAccent
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TwinColorConfig
import com.example.ui.theme.TwinColorPreferences
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders crisp rounded frosted-glass gradient backdrops (honoring exact Twin Color blends
 * and custom mix ratio) plus rounded album art bitmaps for RemoteViews.
 */
object WidgetThemeRenderer {
    private val artCache = object : LruCache<String, Bitmap>(12) {}

    data class ResolvedWidgetPalette(
        val isDark: Boolean,
        val isTwin: Boolean,
        val isMonochrome: Boolean,
        val startColor: Int,
        val endColor: Int,
        val mixRatio: Float,
        val textPrimary: Int,
        val textSecondary: Int,
        val iconTint: Int
    )

    fun resolvePalette(context: Context): ResolvedWidgetPalette {
        val themeMode = WidgetSnapshotStore.loadThemeMode(context)
        val accent = WidgetSnapshotStore.loadAccentColor(context)
        val twin = TwinColorPreferences.load(context)

        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
        val isTwin = twin.enabled
        val isMonochrome = !isTwin && accent == ThemeAccent.NONE

        val (startColor, endColor) = when {
            isTwin -> {
                val c1 = twin.firstColor.primaryColor.toArgb()
                val c2 = twin.secondColor.primaryColor.toArgb()
                if (isDark) {
                    blendColor(c1, Color.rgb(12, 13, 24), 0.34f) to
                        blendColor(c2, Color.rgb(12, 13, 24), 0.38f)
                } else {
                    blendColor(c1, Color.rgb(25, 29, 48), 0.14f) to
                        blendColor(c2, Color.rgb(25, 29, 48), 0.22f)
                }
            }
            isMonochrome -> {
                if (isDark) {
                    Color.rgb(34, 35, 41) to Color.rgb(18, 18, 22)
                } else {
                    Color.rgb(48, 52, 62) to Color.rgb(28, 31, 39)
                }
            }
            else -> {
                val c = accent.primaryColor.toArgb()
                if (isDark) {
                    blendColor(c, Color.rgb(11, 13, 24), 0.28f) to
                        blendColor(c, Color.rgb(8, 10, 20), 0.62f)
                } else {
                    blendColor(c, Color.rgb(20, 24, 42), 0.12f) to
                        blendColor(c, Color.rgb(18, 22, 38), 0.36f)
                }
            }
        }

        // Rich frosted-glass widgets keep luminous white typography crisp over tinted surfaces
        // in both dark and light modes, standing out boldly over any home screen wallpaper.
        return ResolvedWidgetPalette(
            isDark = isDark,
            isTwin = isTwin,
            isMonochrome = isMonochrome,
            startColor = startColor,
            endColor = endColor,
            mixRatio = if (isTwin) twin.safeMixRatio else TwinColorConfig.DEFAULT_MIX_RATIO,
            textPrimary = Color.WHITE,
            textSecondary = Color.argb(214, 255, 255, 255),
            iconTint = Color.WHITE
        )
    }

    fun renderBackdrop(
        palette: ResolvedWidgetPalette,
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float
    ): Bitmap {
        val w = widthPx.coerceIn(120, 900)
        val h = heightPx.coerceIn(64, 900)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())

        val (stopStart, stopEnd) = WidgetPresentationHelper.computeMixStops(palette.mixRatio)

        // Base Twin Color / Accent gradient fill
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (palette.isTwin) {
                LinearGradient(
                    0f, 0f, w.toFloat(), h * 0.38f,
                    intArrayOf(palette.startColor, palette.startColor, palette.endColor, palette.endColor),
                    floatArrayOf(0f, stopStart, stopEnd, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    palette.startColor,
                    palette.endColor,
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, bgPaint)

        // Top specular glass sheen
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.55f,
                Color.argb(if (palette.isDark) 44 else 56, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, sheenPaint)

        // Subtle lower vignette for crisp button contrast
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.45f, 0f, h.toFloat(),
                Color.TRANSPARENT,
                Color.argb(64, 0, 0, 0),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, vignettePaint)

        // Luminous 360-degree glass border
        val strokeWidth = max(1.5f, min(w, h) * 0.01f).coerceAtMost(3.2f)
        val inset = strokeWidth / 2f
        val borderRect = RectF(inset, inset, w - inset, h - inset)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.argb(128, 255, 255, 255),
                Color.argb(46, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(borderRect, cornerRadiusPx - inset, cornerRadiusPx - inset, borderPaint)

        return bitmap
    }

    fun renderArtworkOrPlaceholder(
        context: Context,
        artUriString: String?,
        palette: ResolvedWidgetPalette,
        sizePx: Int,
        cornerRadiusPx: Float
    ): Bitmap {
        val targetSize = sizePx.coerceIn(72, 512)
        val cacheKey = "${artUriString ?: "none"}_${targetSize}_${cornerRadiusPx.roundToInt()}_${palette.startColor}_${palette.endColor}"
        artCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        val sourceBitmap = if (!artUriString.isNullOrBlank()) {
            decodeSampledUri(context, artUriString, targetSize)
        } else {
            null
        }

        val result = if (sourceBitmap != null) {
            roundCenterCrop(sourceBitmap, targetSize, cornerRadiusPx).also {
                if (sourceBitmap != it && !sourceBitmap.isRecycled) {
                    sourceBitmap.recycle()
                }
            }
        } else {
            renderPlaceholderArtwork(context, palette, targetSize, cornerRadiusPx)
        }

        artCache.put(cacheKey, result)
        return result
    }

    private fun decodeSampledUri(context: Context, uriString: String, reqSize: Int): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            val scheme = uri.scheme?.lowercase()
            val authority = uri.authority?.lowercase()
            if (scheme != "content" || authority != "media") return null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sample = 1
            while ((boundsOpts.outWidth / sample) > reqSize * 2 && (boundsOpts.outHeight / sample) > reqSize * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun roundCenterCrop(src: Bitmap, size: Int, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = max(size.toFloat() / src.width.toFloat(), size.toFloat() / src.height.toFloat())
        val dx = (size - src.width * scale) * 0.5f
        val dy = (size - src.height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)

        // Subtle inner rim
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(65, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(1f, 1f, size - 1f, size - 1f), radius - 1f, radius - 1f, borderPaint)
        return out
    }

    private fun renderPlaceholderArtwork(
        context: Context,
        palette: ResolvedWidgetPalette,
        size: Int,
        radius: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                blendColor(palette.startColor, Color.WHITE, 0.25f),
                blendColor(palette.endColor, Color.BLACK, 0.28f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bg)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(72, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(1f, 1f, size - 1f, size - 1f), radius - 1f, radius - 1f, border)

        val noteDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_widget_note)?.mutate()
        noteDrawable?.setTint(Color.argb(235, 255, 255, 255))
        val iconSize = (size * 0.44f).roundToInt()
        val left = (size - iconSize) / 2
        val top = (size - iconSize) / 2
        noteDrawable?.setBounds(left, top, left + iconSize, top + iconSize)
        noteDrawable?.draw(canvas)
        return out
    }

    private fun blendColor(c1: Int, c2: Int, ratioC2: Float): Int {
        val t = ratioC2.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (Color.red(c1) * inv + Color.red(c2) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * t).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
