package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.R

/**
 * Renders EXIF Gallery Cards and multi-photo Creative Collages (Flat-lay 2/3/4 Polaroids,
 * 4-frame Photo Booth strip, and 35 mm Contact Sheet) reusing the paper, shadow, tape,
 * and tone primitives from [CreativeFrameRenderer].
 */
internal object CreativeCollageRenderer {

    private val TYPEWRITER_COLOR = Color.rgb(42, 42, 46)
    private val SUBTLE_MUTED_COLOR = Color.rgb(112, 112, 120)
    private val FILM_AMBER = Color.rgb(232, 168, 72)

    fun drawExifGalleryCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cardRadius = cardW * 0.008f
        val cardPath = Path().apply {
            addRoundRect(cardRect, cardRadius, cardRadius, Path.Direction.CW)
        }

        CreativeFrameRenderer.drawCardDropShadow(canvas, cardPath, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = cardPath,
            bounds = cardRect,
            tintColor = Color.argb(12, 224, 218, 206),
            brightenBoost = 0.055f,
        )

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)

        // Museum hairline border for crisp separation on white or dark backdrops
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (cardW * 0.0022f).coerceAtLeast(1f)
            color = if (isDark) Color.argb(46, 255, 255, 255) else Color.argb(38, 40, 38, 36)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, borderPaint)

        // Clean gallery photo aperture
        val sidePad = cardW * 0.072f
        val topPad = cardH * 0.062f
        val footerHeight = cardH * 0.215f
        val aperture = RectF(
            cardRect.left + sidePad,
            cardRect.top + topPad,
            cardRect.right - sidePad,
            cardRect.bottom - footerHeight,
        )
        CreativeFrameRenderer.drawCroppedPhotoInAperture(
            canvas = canvas,
            photo = photo,
            aperture = aperture,
            config = config,
            cornerRadius = cardW * 0.004f,
        )
        CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)

        // Thin museum divider dot / rule
        val footerTop = aperture.bottom
        val footerMidY = footerTop + (cardRect.bottom - footerTop) * 0.44f
        val centerX = cardRect.centerX()

        val monoFont = CreativeFrameRenderer.getFontTypeface(
            context = context,
            resId = R.font.jetbrains_mono,
            fallback = Typeface.MONOSPACE,
        )
        val exif = config.exifInfo
        val cameraText = (exif?.formattedCameraLine() ?: "GALLERY EDITION").uppercase()
        val settingsText = exif?.formattedSettingsLine() ?: "NO EXIF DATA"
        val customCaption = config.caption.trim()

        // Subtle signature Leica-inspired crimson accent dot centered above camera label
        val dotY = footerTop + (footerMidY - footerTop) * 0.38f
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                exif?.hasAnyTag == true -> Color.rgb(198, 48, 44)
                isDark -> Color.argb(120, 224, 220, 214)
                else -> Color.argb(95, 60, 60, 66)
            }
        }
        canvas.drawCircle(centerX, dotY, (cardW * 0.0078f).coerceAtLeast(2f), dotPaint)

        val camPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.rgb(238, 234, 226) else TYPEWRITER_COLOR
            textSize = (cardW * 0.036f).coerceAtLeast(10f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText(cameraText.take(30), centerX, footerMidY + cardH * 0.012f, camPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.rgb(186, 182, 174) else SUBTLE_MUTED_COLOR
            textSize = (cardW * 0.0245f).coerceAtLeast(8f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }
        val line2Y = footerMidY + cardH * 0.048f
        canvas.drawText(settingsText, centerX, line2Y, metaPaint)

        val bottomNote = when {
            customCaption.isNotEmpty() -> customCaption
            !exif?.dateTaken.isNullOrBlank() -> exif!!.dateTaken!!
            else -> ""
        }
        if (bottomNote.isNotEmpty()) {
            val noteRect = RectF(
                cardRect.left + cardW * 0.08f,
                line2Y + cardH * 0.014f,
                cardRect.right - cardW * 0.08f,
                cardRect.bottom - cardH * 0.018f,
            )
            CreativeFrameRenderer.drawFrameCaption(
                context = context,
                canvas = canvas,
                rect = noteRect,
                text = bottomNote.take(40),
                font = config.captionFont,
                color = if (isDark) Color.argb(220, 228, 224, 214) else Color.argb(195, 76, 74, 70),
                cardW = cardW * 0.68f,
            )
        }
    }

    fun drawFlatLayCollage(
        context: Context,
        canvas: Canvas,
        width: Float,
        height: Float,
        photos: List<Bitmap>,
        config: CreativeFrameConfig,
    ) {
        val slots = when (config.template) {
            CreativeFrameTemplate.COLLAGE_FLATLAY_DUO -> listOf(
                MiniPolaroidSlot(cx = 0.34f, cy = 0.42f, relW = 0.56f, angle = -6.5f, tapeAngle = -24f, tapeLeft = true, seed = 101),
                MiniPolaroidSlot(cx = 0.65f, cy = 0.57f, relW = 0.56f, angle = 5.4f, tapeAngle = 22f, tapeLeft = false, seed = 202),
            )
            CreativeFrameTemplate.COLLAGE_DOUBLE_POLAROID_ROW -> listOf(
                MiniPolaroidSlot(cx = 0.30f, cy = 0.50f, relW = 0.54f, angle = -3.8f, tapeAngle = -14f, tapeLeft = true, seed = 501),
                MiniPolaroidSlot(cx = 0.70f, cy = 0.51f, relW = 0.54f, angle = 3.2f, tapeAngle = 15f, tapeLeft = false, seed = 502),
            )
            CreativeFrameTemplate.COLLAGE_FLATLAY_TRIO -> listOf(
                MiniPolaroidSlot(cx = 0.32f, cy = 0.31f, relW = 0.49f, angle = -7.2f, tapeAngle = -20f, tapeLeft = true, seed = 301),
                MiniPolaroidSlot(cx = 0.68f, cy = 0.37f, relW = 0.47f, angle = 6.2f, tapeAngle = 24f, tapeLeft = false, seed = 302),
                MiniPolaroidSlot(cx = 0.49f, cy = 0.69f, relW = 0.52f, angle = -2.4f, tapeAngle = 14f, tapeLeft = true, seed = 303),
            )
            else -> listOf(
                MiniPolaroidSlot(cx = 0.30f, cy = 0.28f, relW = 0.45f, angle = -5.8f, tapeAngle = -24f, tapeLeft = true, seed = 401),
                MiniPolaroidSlot(cx = 0.69f, cy = 0.30f, relW = 0.45f, angle = 4.9f, tapeAngle = 20f, tapeLeft = false, seed = 402),
                MiniPolaroidSlot(cx = 0.31f, cy = 0.69f, relW = 0.45f, angle = 3.8f, tapeAngle = -16f, tapeLeft = true, seed = 403),
                MiniPolaroidSlot(cx = 0.69f, cy = 0.70f, relW = 0.45f, angle = -4.6f, tapeAngle = 18f, tapeLeft = false, seed = 404),
            )
        }

        val scaleMult = config.cardScale.coerceIn(0.76f, 1.06f)
        val minDim = minOf(width, height)
        val baseCardAspect = 0.83f
        val caption = config.caption.trim()

        slots.forEachIndexed { index, slot ->
            val slotPhoto = photos[index % photos.size]
            val cardW = minDim * slot.relW * scaleMult
            val cardH = cardW / baseCardAspect
            val cx = width * slot.cx
            val cy = height * slot.cy
            val rect = RectF(cx - cardW * 0.5f, cy - cardH * 0.5f, cx + cardW * 0.5f, cy + cardH * 0.5f)
            val cornerR = cardW * 0.012f
            val path = Path().apply { addRoundRect(rect, cornerR, cornerR, Path.Direction.CW) }

            canvas.save()
            canvas.rotate(slot.angle + config.cardTiltDegrees * 0.45f, cx, cy)
            CreativeFrameRenderer.drawCardDropShadow(canvas, path, cardW)
            CreativeFrameRenderer.fillLightPaperStock(
                context = context,
                canvas = canvas,
                path = path,
                bounds = rect,
                tintColor = Color.argb(18, 232, 224, 206),
                brightenBoost = 0.035f,
            )

            val pad = cardW * 0.062f
            val aperture = RectF(
                rect.left + pad,
                rect.top + pad,
                rect.right - pad,
                rect.bottom - cardH * 0.21f,
            )
            // Only apply pan/zoom on the first photo slot so users adjust composition predictably
            val slotConfig = if (index == 0) config else config.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f)
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = slotPhoto,
                aperture = aperture,
                config = slotConfig,
                cornerRadius = cardW * 0.005f,
            )
            val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)

            // Subtle masking tape anchoring each polaroid onto the flat-lay backdrop
            val tapeX = if (slot.tapeLeft) rect.left + cardW * 0.22f else rect.right - cardW * 0.22f
            CreativeFrameRenderer.drawMaskingTapeStrip(
                canvas = canvas,
                centerX = tapeX,
                centerY = rect.top + cardH * 0.02f,
                length = cardW * 0.34f,
                thickness = cardW * 0.082f,
                angleDeg = slot.tapeAngle,
                tintColor = Color.argb(198, 234, 212, 168),
                seed = slot.seed,
            )

            // Put user caption on the final foreground card for cohesive storytelling
            if (index == slots.lastIndex && caption.isNotEmpty()) {
                val chinRect = RectF(rect.left + pad, aperture.bottom, rect.right - pad, rect.bottom - cardH * 0.02f)
                CreativeFrameRenderer.drawFrameCaption(
                    context = context,
                    canvas = canvas,
                    rect = chinRect,
                    text = caption,
                    font = config.captionFont,
                    color = if (isDark) Color.rgb(236, 232, 224) else Color.rgb(44, 42, 39),
                    cardW = cardW,
                )
            }
            canvas.restore()
        }
    }

    fun drawPhotoBoothStrip(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cornerR = cardW * 0.018f
        val path = Path().apply { addRoundRect(cardRect, cornerR, cornerR, Path.Direction.CW) }

        CreativeFrameRenderer.drawCardDropShadow(canvas, path, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = path,
            bounds = cardRect,
            tintColor = Color.argb(16, 230, 224, 212),
            brightenBoost = 0.04f,
        )

        val sidePad = cardW * 0.085f
        val topPad = cardW * 0.095f
        val bottomFooter = cardH * 0.095f
        val gap = cardW * 0.055f
        val slotCount = 4
        val availH = (cardH - topPad - bottomFooter - gap * (slotCount - 1)).coerceAtLeast(40f)
        val slotH = availH / slotCount

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        for (i in 0 until slotCount) {
            val slotTop = cardRect.top + topPad + i * (slotH + gap)
            val aperture = RectF(
                cardRect.left + sidePad,
                slotTop,
                cardRect.right - sidePad,
                slotTop + slotH,
            )
            val slotPhoto = photos[i % photos.size]
            val slotConfig = if (i == 0) config else config.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f)
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = slotPhoto,
                aperture = aperture,
                config = slotConfig,
                cornerRadius = cardW * 0.008f,
            )
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)
        }

        val label = config.caption.trim().ifEmpty { config.template.sampleCaption }
        if (label.isNotEmpty()) {
            val footerRect = RectF(
                cardRect.left + sidePad,
                cardRect.bottom - bottomFooter,
                cardRect.right - sidePad,
                cardRect.bottom - cardH * 0.015f,
            )
            CreativeFrameRenderer.drawFrameCaption(
                context = context,
                canvas = canvas,
                rect = footerRect,
                text = label,
                font = config.captionFont,
                color = if (isDark) Color.rgb(236, 232, 224) else TYPEWRITER_COLOR,
                cardW = cardW,
            )
        }
    }

    fun drawContactSheet35mm(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cornerR = cardW * 0.012f
        val path = Path().apply { addRoundRect(cardRect, cornerR, cornerR, Path.Direction.CW) }

        CreativeFrameRenderer.drawCardDropShadow(canvas, path, cardW)
        CreativeFrameRenderer.fillDarkMatteCardStock(context, canvas, path, cardRect)

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = true)
        val filmInk = if (isDark) FILM_AMBER else Color.rgb(122, 68, 22)

        // Subtle celluloid sheen along top edge
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Color.argb(18, 255, 240, 210)),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, sheenPaint)

        // Sprocket holes along top and bottom film edges
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.rgb(232, 228, 220) else Color.argb(180, 32, 30, 34)
        }
        val holeCount = 12
        val holeW = cardW * 0.042f
        val holeH = cardH * 0.026f
        val holeStep = cardW / holeCount
        val topHoleY = cardRect.top + cardH * 0.030f
        val botHoleY = cardRect.bottom - cardH * 0.030f - holeH
        val holeR = holeH * 0.24f
        for (i in 0 until holeCount) {
            val hx = cardRect.left + i * holeStep + (holeStep - holeW) * 0.5f
            canvas.drawRoundRect(hx, topHoleY, hx + holeW, topHoleY + holeH, holeR, holeR, holePaint)
            canvas.drawRoundRect(hx, botHoleY, hx + holeW, botHoleY + holeH, holeR, holeR, holePaint)
        }

        // 2×2 film frame grid inside sprocket bands
        val padX = cardW * 0.055f
        val gridTop = cardRect.top + cardH * 0.125f
        val gridBottom = cardRect.bottom - cardH * 0.125f
        val gapX = cardW * 0.042f
        val gapY = cardH * 0.068f
        val cellW = (cardW - padX * 2f - gapX) * 0.5f
        val cellH = (gridBottom - gridTop - gapY) * 0.5f

        val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = filmInk
            textSize = (cardW * 0.022f).coerceAtLeast(8f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val frameCodes = listOf("01A", "02A", "03A", "04A")
        for (idx in 0 until 4) {
            val col = idx % 2
            val row = idx / 2
            val left = cardRect.left + padX + col * (cellW + gapX)
            val top = gridTop + row * (cellH + gapY)
            val aperture = RectF(left, top, left + cellW, top + cellH)
            val slotPhoto = photos[idx % photos.size]
            val slotConfig = if (idx == 0) config else config.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f)
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = slotPhoto,
                aperture = aperture,
                config = slotConfig,
                cornerRadius = 0f,
            )
            // Amber frame index right below each negative cell
            canvas.drawText(frameCodes[idx], left + cellW * 0.02f, top + cellH + cardH * 0.024f, amberPaint)
        }

        // Edge film rebate marking along top & bottom rebate rails
        val topLabel = "KODAK PORTRA 400   •   35MM FILM"
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = filmInk
            textSize = (cardW * 0.021f).coerceAtLeast(7.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText(topLabel, cardRect.centerX(), cardRect.top + cardH * 0.092f, headerPaint)

        val bottomLabel = config.caption.trim().ifEmpty { config.template.sampleCaption }
        if (bottomLabel.isNotEmpty()) {
            val captionRect = RectF(
                cardRect.left + padX,
                gridBottom + cardH * 0.024f,
                cardRect.right - padX,
                botHoleY - cardH * 0.008f,
            )
            CreativeFrameRenderer.drawFrameCaption(
                context = context,
                canvas = canvas,
                rect = captionRect,
                text = bottomLabel.take(40),
                font = config.captionFont,
                color = filmInk,
                cardW = cardW * 0.68f,
            )
        }
    }

    private data class MiniPolaroidSlot(
        val cx: Float,
        val cy: Float,
        val relW: Float,
        val angle: Float,
        val tapeAngle: Float,
        val tapeLeft: Boolean,
        val seed: Int,
    )
}
