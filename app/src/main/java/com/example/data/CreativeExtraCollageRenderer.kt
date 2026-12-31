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

/**
 * Renders additional double, triple, and quad collage frames:
 * side-by-side duo, stacked vertical duo, 35 mm twin film strip,
 * asymmetric editorial trio, and symmetrical 2×2 gallery grid.
 */
internal object CreativeExtraCollageRenderer {

    private val FILM_AMBER = Color.rgb(232, 168, 72)

    private fun inkColorForCard(config: CreativeFrameConfig, lightCard: Boolean): Int {
        return if (!lightCard || CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)) {
            Color.rgb(238, 234, 226)
        } else {
            Color.rgb(42, 40, 38)
        }
    }

    private fun drawLightCardBase(
        context: Context,
        canvas: Canvas,
        cardRect: RectF,
        cornerRadius: Float,
        config: CreativeFrameConfig,
    ): Boolean {
        val cardW = cardRect.width()
        val path = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        CreativeFrameRenderer.drawCardDropShadow(canvas, path, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = path,
            bounds = cardRect,
            tintColor = Color.argb(14, 230, 224, 212),
            brightenBoost = 0.04f,
        )
        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (cardW * 0.002f).coerceAtLeast(1f)
            color = if (isDark) Color.argb(44, 255, 255, 255) else Color.argb(34, 40, 38, 36)
        }
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)
        return isDark
    }

    private fun slotConfigFor(index: Int, config: CreativeFrameConfig): CreativeFrameConfig {
        return if (index == 0) config else config.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f)
    }

    private fun drawFooterCaption(
        context: Context,
        canvas: Canvas,
        cardRect: RectF,
        apertureBottom: Float,
        cardW: Float,
        sidePad: Float,
        config: CreativeFrameConfig,
        color: Int,
        fallbackToSample: Boolean = false,
    ) {
        val text = config.caption.trim().ifEmpty {
            if (fallbackToSample) config.template.sampleCaption else ""
        }
        if (text.isEmpty()) return
        val footerRect = RectF(
            cardRect.left + sidePad,
            apertureBottom + cardRect.height() * 0.01f,
            cardRect.right - sidePad,
            cardRect.bottom - cardRect.height() * 0.02f,
        )
        CreativeFrameRenderer.drawFrameCaption(
            context = context,
            canvas = canvas,
            rect = footerRect,
            text = text.take(44),
            font = config.captionFont,
            color = color,
            cardW = cardW * 0.85f,
        )
    }

    fun drawSideBySideDuo(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val isDark = drawLightCardBase(context, canvas, cardRect, cardW * 0.01f, config)

        val padX = cardW * 0.048f
        val topPad = cardH * 0.062f
        val footerH = cardH * 0.16f
        val gap = cardW * 0.028f
        val cellW = (cardW - padX * 2f - gap) * 0.5f
        val cellBottom = cardRect.bottom - footerH

        for (i in 0 until 2) {
            val left = cardRect.left + padX + i * (cellW + gap)
            val aperture = RectF(left, cardRect.top + topPad, left + cellW, cellBottom)
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = photos[i % photos.size],
                aperture = aperture,
                config = slotConfigFor(i, config),
                cornerRadius = cardW * 0.004f,
            )
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)
        }

        drawFooterCaption(
            context = context,
            canvas = canvas,
            cardRect = cardRect,
            apertureBottom = cellBottom,
            cardW = cardW,
            sidePad = padX,
            config = config,
            color = inkColorForCard(config, lightCard = true),
        )
    }

    fun drawVerticalDuo(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val isDark = drawLightCardBase(context, canvas, cardRect, cardW * 0.012f, config)

        val padX = cardW * 0.064f
        val topPad = cardH * 0.045f
        val footerH = cardH * 0.115f
        val gap = cardH * 0.024f
        val cellH = (cardH - topPad - footerH - gap) * 0.5f

        for (i in 0 until 2) {
            val top = cardRect.top + topPad + i * (cellH + gap)
            val aperture = RectF(
                cardRect.left + padX,
                top,
                cardRect.right - padX,
                top + cellH,
            )
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = photos[i % photos.size],
                aperture = aperture,
                config = slotConfigFor(i, config),
                cornerRadius = cardW * 0.005f,
            )
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)
        }

        drawFooterCaption(
            context = context,
            canvas = canvas,
            cardRect = cardRect,
            apertureBottom = cardRect.bottom - footerH,
            cardW = cardW,
            sidePad = padX,
            config = config,
            color = inkColorForCard(config, lightCard = true),
        )
    }

    fun drawFilmDuo35mm(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cornerR = cardW * 0.014f
        val path = Path().apply {
            addRoundRect(cardRect, cornerR, cornerR, Path.Direction.CW)
        }

        CreativeFrameRenderer.drawCardDropShadow(canvas, path, cardW)
        CreativeFrameRenderer.fillDarkMatteCardStock(context, canvas, path, cardRect)

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = true)
        val filmInk = if (isDark) FILM_AMBER else Color.rgb(122, 68, 22)

        // Subtle celluloid gloss across film base
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Color.argb(18, 255, 236, 204)),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, sheenPaint)

        // Sprocket holes running down left & right rails
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.rgb(232, 228, 220) else Color.argb(180, 32, 30, 34)
        }
        val holeCount = 10
        val holeW = cardW * 0.044f
        val holeH = cardH * 0.048f
        val holeStep = cardH / holeCount
        val leftHoleX = cardRect.left + cardW * 0.032f
        val rightHoleX = cardRect.right - cardW * 0.032f - holeW
        val holeR = holeW * 0.24f
        for (i in 0 until holeCount) {
            val hy = cardRect.top + i * holeStep + (holeStep - holeH) * 0.5f
            canvas.drawRoundRect(leftHoleX, hy, leftHoleX + holeW, hy + holeH, holeR, holeR, holePaint)
            canvas.drawRoundRect(rightHoleX, hy, rightHoleX + holeW, hy + holeH, holeR, holeR, holePaint)
        }

        val railPad = cardW * 0.115f
        val topPad = cardH * 0.068f
        val bottomPad = cardH * 0.095f
        val gap = cardH * 0.062f
        val cellH = (cardH - topPad - bottomPad - gap) * 0.5f

        val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = filmInk
            textSize = (cardW * 0.025f).coerceAtLeast(8.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.09f
        }
        val frameNumbers = listOf("01A   ▸   35MM", "02A   ▸   35MM")
        for (i in 0 until 2) {
            val top = cardRect.top + topPad + i * (cellH + gap)
            val aperture = RectF(
                cardRect.left + railPad,
                top,
                cardRect.right - railPad,
                top + cellH,
            )
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = photos[i % photos.size],
                aperture = aperture,
                config = slotConfigFor(i, config),
                cornerRadius = cardW * 0.004f,
            )
            canvas.drawText(
                frameNumbers[i],
                aperture.left + cardW * 0.01f,
                aperture.bottom + cardH * 0.028f,
                amberPaint,
            )
        }

        // Top rebate code
        val topCodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = filmInk
            textSize = (cardW * 0.023f).coerceAtLeast(8f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("TWIN STRIP  •  400 ISO", cardRect.centerX(), cardRect.top + cardH * 0.044f, topCodePaint)

        val customCaption = config.caption.trim()
        if (customCaption.isNotEmpty()) {
            val captionRect = RectF(
                cardRect.left + railPad,
                cardRect.bottom - cardH * 0.064f,
                cardRect.right - railPad,
                cardRect.bottom - cardH * 0.014f,
            )
            CreativeFrameRenderer.drawFrameCaption(
                context = context,
                canvas = canvas,
                rect = captionRect,
                text = customCaption.take(36),
                font = config.captionFont,
                color = filmInk,
                cardW = cardW * 0.72f,
            )
        }
    }

    fun drawEditorialTrio(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val isDark = drawLightCardBase(context, canvas, cardRect, cardW * 0.009f, config)

        val padX = cardW * 0.05f
        val topPad = cardH * 0.058f
        val footerH = cardH * 0.155f
        val gap = cardW * 0.024f
        val contentW = cardW - padX * 2f
        val contentH = cardH - topPad - footerH
        val heroW = (contentW - gap) * 0.56f
        val sideW = contentW - gap - heroW
        val sideH = (contentH - gap) * 0.5f

        val heroAperture = RectF(
            cardRect.left + padX,
            cardRect.top + topPad,
            cardRect.left + padX + heroW,
            cardRect.top + topPad + contentH,
        )
        val topRightAperture = RectF(
            heroAperture.right + gap,
            heroAperture.top,
            cardRect.right - padX,
            heroAperture.top + sideH,
        )
        val bottomRightAperture = RectF(
            heroAperture.right + gap,
            topRightAperture.bottom + gap,
            cardRect.right - padX,
            heroAperture.bottom,
        )

        listOf(heroAperture, topRightAperture, bottomRightAperture).forEachIndexed { idx, ap ->
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = photos[idx % photos.size],
                aperture = ap,
                config = slotConfigFor(idx, config),
                cornerRadius = cardW * 0.004f,
            )
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, ap, cardW, isDarkCard = isDark)
        }

        drawFooterCaption(
            context = context,
            canvas = canvas,
            cardRect = cardRect,
            apertureBottom = heroAperture.bottom,
            cardW = cardW,
            sidePad = padX,
            config = config,
            color = inkColorForCard(config, lightCard = true),
        )
    }

    fun drawGalleryGrid2x2(
        context: Context,
        canvas: Canvas,
        photos: List<Bitmap>,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val isDark = drawLightCardBase(context, canvas, cardRect, cardW * 0.01f, config)

        val padX = cardW * 0.056f
        val topPad = cardH * 0.056f
        val footerH = cardH * 0.145f
        val gap = cardW * 0.028f
        val cellW = (cardW - padX * 2f - gap) * 0.5f
        val cellH = (cardH - topPad - footerH - gap) * 0.5f

        for (idx in 0 until 4) {
            val col = idx % 2
            val row = idx / 2
            val left = cardRect.left + padX + col * (cellW + gap)
            val top = cardRect.top + topPad + row * (cellH + gap)
            val aperture = RectF(left, top, left + cellW, top + cellH)
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = photos[idx % photos.size],
                aperture = aperture,
                config = slotConfigFor(idx, config),
                cornerRadius = cardW * 0.004f,
            )
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)
        }

        drawFooterCaption(
            context = context,
            canvas = canvas,
            cardRect = cardRect,
            apertureBottom = cardRect.bottom - footerH,
            cardW = cardW,
            sidePad = padX,
            config = config,
            color = inkColorForCard(config, lightCard = true),
        )
    }
}
