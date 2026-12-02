package com.jci2027.lead360.engine

import android.content.Context
import android.graphics.*
import com.jci2027.lead360.model.TemplateModel
import com.jci2027.lead360.network.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.min

/**
 * Native Android High-Res Dynamic Flyer Compositor (100% iOS Parity)
 * - Supports 1:1 Square (1080x1080) and 4:5 Story (1080x1350) aspect ratios
 * - Honors backend layer color, align, bold, fontSize, shape, and borders
 * - Renders default fallback overlays when a template has zero configured layers
 * - Includes remote bitmap downloader and 360x360 Monogram Initials Avatar generator
 */
class AndroidFlyerRenderer(private val context: Context) {

    fun compositeDynamicFlyer(
        template: TemplateModel,
        baseBitmap: Bitmap,
        chapterLogoBitmap: Bitmap?,
        presidentPhotoBitmap: Bitmap?,
        fieldValues: Map<String, String>,
        targetAspectRatio: String = "1:1"
    ): Bitmap {
        val baseWidth = template.dimensions?.width ?: baseBitmap.width.coerceAtLeast(1080)
        val width = baseWidth.coerceAtLeast(600)
        val height = if (targetAspectRatio == "4:5") {
            (width * 1.25f).toInt()
        } else {
            (template.dimensions?.height ?: baseBitmap.height.coerceAtLeast(1080)).coerceAtLeast(600)
        }

        val resultBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultBitmap)

        // 1. Draw Base Flyer (center-crop fill so 4:5 never stretches)
        drawCenterCropBitmap(canvas, baseBitmap, RectF(0f, 0f, width.toFloat(), height.toFloat()))

        val layers = template.layers
        if (layers.isNullOrEmpty()) {
            renderDefaultFlyerOverlays(
                canvas = canvas,
                width = width.toFloat(),
                height = height.toFloat(),
                chapterLogoBitmap = chapterLogoBitmap,
                presidentPhotoBitmap = presidentPhotoBitmap,
                fieldValues = fieldValues
            )
            return resultBitmap
        }

        // 2. Iterate through configured layers
        layers.forEach { layer ->
            val zoneType = (layer.type ?: layer.key ?: "custom_text").lowercase()

            // Support both percentage (0-100) and absolute pixel coordinates from backend
            val x = if (layer.xPercent > 0f) (layer.xPercent / 100f) * width else layer.x
            val y = if (layer.yPercent > 0f) (layer.yPercent / 100f) * height else layer.y
            val w = if (layer.wPercent > 0f) (layer.wPercent / 100f) * width else (if (layer.width > 0f) layer.width else 300f)
            val h = if (layer.hPercent > 0f) (layer.hPercent / 100f) * height else (if (layer.height > 0f) layer.height else 80f)

            val shape = (layer.shape ?: if (zoneType.contains("photo")) "circle" else "rectangle").lowercase()
            val borderWidth = layer.borderWidth ?: if (zoneType.contains("photo")) 4 else 0
            val borderColorInt = parseHexColor(layer.borderColor, Color.WHITE)

            when {
                // CHAPTER LOGO / CO-HOST LOGO
                zoneType.contains("logo") -> {
                    chapterLogoBitmap?.let { logo ->
                        if (shape == "circle") {
                            drawCircleBitmap(canvas, logo, x, y, min(w, h), borderWidth, borderColorInt)
                        } else {
                            drawAspectFitBitmap(canvas, logo, RectF(x, y, x + w, y + h))
                        }
                    }
                }

                // PRESIDENT PHOTO / MEMBER PHOTO / SPEAKER PHOTO
                zoneType.contains("photo") || zoneType.contains("president_photo") || zoneType.contains("speaker") -> {
                    presidentPhotoBitmap?.let { photo ->
                        if (shape == "circle") {
                            drawCircleBitmap(canvas, photo, x, y, min(w, h), borderWidth, borderColorInt)
                        } else {
                            val destRect = RectF(x, y, x + w, y + h)
                            drawCenterCropBitmap(canvas, photo, destRect)
                            if (borderWidth > 0) {
                                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    style = Paint.Style.STROKE
                                    strokeWidth = borderWidth.toFloat()
                                    color = borderColorInt
                                }
                                val half = borderWidth / 2f
                                canvas.drawRect(
                                    RectF(destRect.left + half, destRect.top + half, destRect.right - half, destRect.bottom - half),
                                    strokePaint
                                )
                            }
                        }
                    }
                }

                // TEXT FIELDS
                else -> {
                    val labelKey = layer.label?.lowercase()?.trim() ?: ""
                    val text = fieldValues[zoneType]
                        ?: fieldValues[labelKey]
                        ?: layer.label
                        ?: ""
                    if (text.isNotBlank()) {
                        val baseFontSize = (layer.fontSize ?: 24).toFloat()
                        val scaledFontSize = if (width >= 1000) baseFontSize * 1.05f else baseFontSize * 0.9f
                        drawWrappedText(
                            canvas = canvas,
                            text = text,
                            x = x,
                            y = y,
                            maxWidth = w,
                            maxHeight = h,
                            textColor = parseHexColor(layer.textColor, Color.WHITE),
                            fontSize = scaledFontSize,
                            align = layer.textAlign ?: "left",
                            isBold = layer.isBold,
                            hasShadow = layer.hasShadow != false
                        )
                    }
                }
            }
        }

        return resultBitmap
    }

    /**
     * Zero-layer fallback overlay matching iOS renderDefaultFlyerOverlays
     */
    private fun renderDefaultFlyerOverlays(
        canvas: Canvas,
        width: Float,
        height: Float,
        chapterLogoBitmap: Bitmap?,
        presidentPhotoBitmap: Bitmap?,
        fieldValues: Map<String, String>
    ) {
        // Chapter logo top-left
        chapterLogoBitmap?.let { logo ->
            drawAspectFitBitmap(canvas, logo, RectF(60f, 60f, 280f, 150f))
        }

        // President photo top-right if provided
        presidentPhotoBitmap?.let { photo ->
            drawCircleBitmap(canvas, photo, width - 220f, 60f, 160f, 6, Color.WHITE)
        }

        // Bottom gradient scrim for readability
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, height - 340f, 0f, height,
                Color.TRANSPARENT, Color.argb(210, 9, 19, 34),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, height - 340f, width, height, scrimPaint)

        val dateTime = fieldValues["date_time"] ?: fieldValues["date"] ?: ""
        val venue = fieldValues["venue"] ?: fieldValues["location"] ?: ""
        val chiefGuest = fieldValues["chief_guest"] ?: fieldValues["speaker"] ?: ""
        val president = fieldValues["president_name"] ?: "Chapter President"
        val chapter = fieldValues["chapter_name"] ?: "JCI Chapter"

        if (dateTime.isNotBlank()) {
            drawWrappedText(canvas, dateTime, 60f, height - 230f, width - 120f, 45f, Color.parseColor("#FACC15"), 28f, "left", true, true)
        }
        if (venue.isNotBlank()) {
            drawWrappedText(canvas, venue, 60f, height - 180f, width - 120f, 45f, Color.WHITE, 26f, "left", false, true)
        }
        if (chiefGuest.isNotBlank()) {
            drawWrappedText(canvas, "Chief Guest: $chiefGuest", 60f, height - 130f, width - 120f, 45f, Color.parseColor("#93C5FD"), 24f, "left", false, true)
        }
        drawWrappedText(canvas, "JC $president • President 2027 • $chapter", 60f, height - 75f, width - 120f, 45f, Color.WHITE, 24f, "left", true, true)
    }

    private fun drawCenterCropBitmap(canvas: Canvas, src: Bitmap, dest: RectF) {
        if (src.width <= 0 || src.height <= 0 || dest.width() <= 0f || dest.height() <= 0f) return
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val destRatio = dest.width() / dest.height()
        val srcRect = if (srcRatio > destRatio) {
            val newW = (src.height * destRatio).toInt()
            val left = (src.width - newW) / 2
            Rect(left, 0, left + newW, src.height)
        } else {
            val newH = (src.width / destRatio).toInt()
            val top = (src.height - newH) / 2
            Rect(0, top, src.width, top + newH)
        }
        canvas.drawBitmap(src, srcRect, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawAspectFitBitmap(canvas: Canvas, src: Bitmap, dest: RectF) {
        if (src.width <= 0 || src.height <= 0 || dest.width() <= 0f || dest.height() <= 0f) return
        val scale = min(dest.width() / src.width.toFloat(), dest.height() / src.height.toFloat())
        val drawW = src.width * scale
        val drawH = src.height * scale
        val left = dest.left + (dest.width() - drawW) / 2f
        val top = dest.top + (dest.height() - drawH) / 2f
        canvas.drawBitmap(src, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawCircleBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        x: Float,
        y: Float,
        size: Float,
        borderWidth: Int,
        borderColor: Int
    ) {
        val intSize = size.toInt()
        if (intSize <= 0) return

        val radius = size / 2f
        val cx = x + radius
        val cy = y + radius

        val clipPath = Path().apply {
            addCircle(cx, cy, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        drawCenterCropBitmap(canvas, bitmap, RectF(x, y, x + size, y + size))
        canvas.restore()

        if (borderWidth > 0) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = borderWidth.toFloat()
                color = borderColor
            }
            val insetRadius = (radius - borderWidth / 2f).coerceAtLeast(1f)
            canvas.drawCircle(cx, cy, insetRadius, borderPaint)
        }
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        maxHeight: Float,
        textColor: Int,
        fontSize: Float,
        align: String,
        isBold: Boolean,
        hasShadow: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = fontSize
            typeface = if (isBold) {
                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            } else {
                Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            if (hasShadow) {
                setShadowLayer(4f, 1.5f, 1.5f, Color.argb(215, 0, 0, 0))
            }
            textAlign = when (align.lowercase()) {
                "center" -> Paint.Align.CENTER
                "right" -> Paint.Align.RIGHT
                else -> Paint.Align.LEFT
            }
        }

        val anchorX = when (align.lowercase()) {
            "center" -> x + (maxWidth / 2f)
            "right" -> x + maxWidth
            else -> x
        }

        val paragraphs = text.split("\n")
        var currentY = y + fontSize
        val lineHeight = fontSize * 1.28f

        for (para in paragraphs) {
            val words = para.split(" ")
            var line = ""
            for (word in words) {
                val testLine = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(testLine) > maxWidth && line.isNotEmpty()) {
                    canvas.drawText(line, anchorX, currentY, paint)
                    line = word
                    currentY += lineHeight
                    if (currentY > y + maxHeight + lineHeight * 0.5f) return
                } else {
                    line = testLine
                }
            }
            if (line.isNotEmpty() && currentY <= y + maxHeight + lineHeight) {
                canvas.drawText(line, anchorX, currentY, paint)
                currentY += lineHeight
            }
        }
    }

    private fun parseHexColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(hex.trim())
        } catch (_: Exception) {
            fallback
        }
    }

    fun saveBitmapToCache(bitmap: Bitmap, filename: String = "jci_flyer.png"): File {
        val file = File(context.cacheDir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    companion object {
        /**
         * Downloads a bitmap from a relative or absolute server URL (mirrors iOSFlyerRenderer.downloadImage)
         */
        suspend fun downloadBitmap(urlOrPath: String?): Bitmap? = withContext(Dispatchers.IO) {
            val fullUrl = ApiClient.resolveUrl(urlOrPath) ?: return@withContext null
            try {
                val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    doInput = true
                    connect()
                }
                if (conn.responseCode in 200..299) {
                    val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    conn.disconnect()
                    bmp
                } else {
                    conn.disconnect()
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Generates a 360x360 Monogram Initials Avatar for members without a portrait
         * Exact match with iOS CelebrationFlyersView.generateInitialsAvatar:
         * - #0D408C circle, 8px #FACC14 gold border, centered white 120px bold 2-letter initials
         */
        fun generateInitialsAvatar(name: String): Bitmap {
            val size = 360
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val cx = size / 2f
            val cy = size / 2f
            val radius = size / 2f

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0D408C")
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, radius, bgPaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FACC14")
                style = Paint.Style.STROKE
                strokeWidth = 8f
            }
            canvas.drawCircle(cx, cy, radius - 4f, ringPaint)

            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val initials = when {
                parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}"
                parts.size == 1 -> parts.first().take(2)
                else -> "JC"
            }.uppercase()

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 120f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = textPaint.fontMetrics
            val textY = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(initials, cx, textY, textPaint)
            return bmp
        }
    }
}
