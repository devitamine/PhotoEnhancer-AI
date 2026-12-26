package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders the 5 new retro & editorial creative frame templates (Instax Mini, Vinyl LP Sleeve,
 * Cinema/Concert Ticket Stub, Magazine Cover, 35mm Slide Mount) plus the vintage glowing
 * quartz analog film-camera date stamp.
 */
internal object CreativeRetroFrameRenderer {

    fun drawInstaxMiniCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cornerRadius = cardW * 0.032f
        val cardPath = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }

        CreativeFrameRenderer.drawCardDropShadow(canvas, cardPath, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = cardPath,
            bounds = cardRect,
            tintColor = Color.argb(18, 255, 252, 248),
            brightenBoost = 0.09f,
        )

        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.003f)
            color = Color.argb(115, 255, 255, 255)
        }
        canvas.drawPath(cardPath, edge)

        val sidePad = cardW * 0.078f
        val topPad = cardH * 0.064f
        val bottomChin = cardH * 0.215f
        val aperture = RectF(
            cardRect.left + sidePad,
            cardRect.top + topPad,
            cardRect.right - sidePad,
            cardRect.bottom - bottomChin,
        )
        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        CreativeFrameRenderer.drawCroppedPhotoInAperture(canvas, photo, aperture, config, cornerRadius = cardW * 0.008f)
        CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)

        if (config.caption.isNotBlank()) {
            val chinRect = RectF(
                aperture.left,
                aperture.bottom + cardH * 0.016f,
                aperture.right,
                cardRect.bottom - cardH * 0.025f,
            )
            val ink = if (isDark) Color.rgb(236, 232, 224) else Color.rgb(38, 36, 40)
            CreativeFrameRenderer.drawFrameCaption(context, canvas, chinRect, config.caption, config.captionFont, ink, cardW * 1.08f)
        }
    }

    fun drawVinylLpSleeveCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        // Square 12" album sleeve on the left ~76% with grooved glossy black LP disc sliding out the right
        val sleeveSize = min(cardH, cardW * 0.78f)
        val sleeveRect = RectF(
            cardRect.left,
            cardRect.centerY() - sleeveSize * 0.5f,
            cardRect.left + sleeveSize,
            cardRect.centerY() + sleeveSize * 0.5f,
        )
        val discRadius = sleeveSize * 0.468f
        val discCx = min(cardRect.right - discRadius, sleeveRect.right + sleeveSize * 0.02f - discRadius * 0.14f)
        val discCy = sleeveRect.centerY()

        // 1. Grooved black vinyl LP record peeking out behind the sleeve
        val discPath = Path().apply { addCircle(discCx, discCy, discRadius, Path.Direction.CW) }
        CreativeFrameRenderer.drawCardDropShadow(canvas, discPath, cardW * 0.78f)

        val vinylBase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = SweepGradient(
                discCx, discCy,
                intArrayOf(
                    Color.rgb(16, 16, 20),
                    Color.rgb(42, 44, 52),
                    Color.rgb(12, 12, 15),
                    Color.rgb(18, 18, 22),
                    Color.rgb(54, 56, 66),
                    Color.rgb(14, 14, 17),
                    Color.rgb(16, 16, 20),
                ),
                null,
            )
        }
        canvas.drawCircle(discCx, discCy, discRadius, vinylBase)

        // Concentric micro-grooves
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(0.7f, discRadius * 0.0045f)
        }
        var r = discRadius * 0.36f
        var idx = 0
        while (r < discRadius * 0.96f) {
            groovePaint.color = if (idx % 3 == 0) Color.argb(38, 255, 255, 255) else Color.argb(46, 0, 0, 0)
            canvas.drawCircle(discCx, discCy, r, groovePaint)
            r += discRadius * 0.022f
            idx++
        }

        // Warm amber-crimson center record label
        val labelR = discRadius * 0.33f
        val labelColor = config.frameColorArgb?.toInt() ?: Color.rgb(198, 72, 48)
        canvas.drawCircle(discCx, discCy, labelR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = labelColor })
        canvas.drawCircle(
            discCx, discCy, labelR * 0.86f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, labelR * 0.04f)
                color = Color.argb(115, 255, 244, 224)
            },
        )
        // Spindle hole
        canvas.drawCircle(discCx, discCy, labelR * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 16, 18) })
        // Glossy rim specular on vinyl
        canvas.drawCircle(
            discCx, discCy, discRadius * 0.985f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, discRadius * 0.01f)
                color = Color.argb(72, 255, 255, 255)
            },
        )

        // 2. Cardboard 12" album sleeve resting over left edge of disc
        val sleevePath = Path().apply {
            addRoundRect(sleeveRect, sleeveSize * 0.012f, sleeveSize * 0.012f, Path.Direction.CW)
        }
        CreativeFrameRenderer.drawCardDropShadow(canvas, sleevePath, sleeveSize)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = sleevePath,
            bounds = sleeveRect,
            tintColor = Color.argb(24, 248, 242, 232),
            brightenBoost = 0.06f,
        )

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        val pad = sleeveSize * 0.052f
        val footerH = if (config.caption.isNotBlank()) sleeveSize * 0.145f else sleeveSize * 0.068f
        val aperture = RectF(
            sleeveRect.left + pad,
            sleeveRect.top + pad,
            sleeveRect.right - pad,
            sleeveRect.bottom - footerH,
        )
        CreativeFrameRenderer.drawCroppedPhotoInAperture(canvas, photo, aperture, config, cornerRadius = 0f)
        CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, sleeveSize, isDarkCard = isDark)

        // Subtle vertical spine wear crease on left side of cardboard sleeve
        val creaseX = sleeveRect.left + sleeveSize * 0.028f
        canvas.drawLine(
            creaseX, sleeveRect.top + sleeveSize * 0.01f,
            creaseX, sleeveRect.bottom - sleeveSize * 0.01f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(if (isDark) 52 else 34, 255, 255, 255)
                strokeWidth = max(1f, sleeveSize * 0.004f)
            },
        )

        if (config.caption.isNotBlank()) {
            val capRect = RectF(aperture.left, aperture.bottom + sleeveSize * 0.012f, aperture.right, sleeveRect.bottom - sleeveSize * 0.018f)
            val ink = if (isDark) Color.rgb(236, 230, 218) else Color.rgb(32, 30, 34)
            CreativeFrameRenderer.drawFrameCaption(context, canvas, capRect, config.caption, config.captionFont, ink, sleeveSize * 0.88f)
        }
    }

    fun drawCinemaTicketStubCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val notchR = min(cardW, cardH) * 0.056f
        val perfX = cardRect.right - cardW * 0.165f
        val cornerR = cardW * 0.020f

        val ticketPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRoundRect(cardRect, cornerR, cornerR, Path.Direction.CW)
            // Classic semicircular side notches on left, right, and perforation seam
            addCircle(cardRect.left, cardRect.centerY(), notchR, Path.Direction.CW)
            addCircle(cardRect.right, cardRect.centerY(), notchR, Path.Direction.CW)
            addCircle(perfX, cardRect.top, notchR * 0.62f, Path.Direction.CW)
            addCircle(perfX, cardRect.bottom, notchR * 0.62f, Path.Direction.CW)
        }

        CreativeFrameRenderer.drawCardDropShadow(canvas, ticketPath, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = ticketPath,
            bounds = cardRect,
            tintColor = Color.argb(66, 236, 214, 172),
            brightenBoost = 0.01f,
        )

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        val ink = if (isDark) Color.rgb(242, 232, 210) else Color.rgb(42, 30, 24)
        val accentRed = if (isDark) Color.rgb(240, 128, 92) else Color.rgb(178, 48, 38)

        // Subtle inner double hairline border
        val innerBorder = RectF(cardRect.left + cardW * 0.026f, cardRect.top + cardH * 0.036f, perfX - cardW * 0.018f, cardRect.bottom - cardH * 0.036f)
        canvas.drawRect(
            innerBorder,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, cardW * 0.0032f)
                color = accentRed
            },
        )

        // Perforated vertical tear line
        val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.0032f)
            color = if (isDark) Color.argb(120, 255, 248, 232) else Color.argb(115, 72, 54, 42)
        }
        var py = cardRect.top + notchR * 0.9f
        while (py < cardRect.bottom - notchR * 0.9f) {
            canvas.drawLine(perfX, py, perfX, min(py + cardH * 0.025f, cardRect.bottom - notchR * 0.9f), dashP)
            py += cardH * 0.044f
        }

        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = accentRed
            textSize = max(9f, cardH * 0.036f)
            letterSpacing = 0.16f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("★  ADMIT ONE  •  2026  ★", innerBorder.centerX(), innerBorder.top + cardH * 0.056f, headerPaint)

        // Photo aperture inside main ticket body
        val apPadX = cardW * 0.036f
        val aperture = RectF(
            innerBorder.left + apPadX,
            innerBorder.top + cardH * 0.078f,
            innerBorder.right - apPadX,
            innerBorder.bottom - (if (config.caption.isNotBlank()) cardH * 0.145f else cardH * 0.068f),
        )
        CreativeFrameRenderer.drawCroppedPhotoInAperture(canvas, photo, aperture, config, cornerRadius = 0f)
        CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW * 0.85f, isDarkCard = isDark)

        // Bottom caption / serial line
        if (config.caption.isNotBlank()) {
            val capRect = RectF(aperture.left, aperture.bottom + cardH * 0.012f, aperture.right, innerBorder.bottom - cardH * 0.016f)
            CreativeFrameRenderer.drawFrameCaption(context, canvas, capRect, config.caption, config.captionFont, ink, cardW * 0.78f)
        } else {
            val serialP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = mono
                color = ink
                alpha = 180
                textSize = max(8f, cardH * 0.028f)
                letterSpacing = 0.14f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("ROW A • SEAT 08 • NO. 026400", innerBorder.centerX(), innerBorder.bottom - cardH * 0.022f, serialP)
        }

        // Right rotated tear stub text
        canvas.save()
        canvas.translate((perfX + cardRect.right) * 0.5f, cardRect.centerY())
        canvas.rotate(90f)
        val stubP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = ink
            textSize = max(9f, cardW * 0.028f)
            letterSpacing = 0.18f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("NO. 026400  •  VIP", 0f, cardW * 0.009f, stubP)
        canvas.restore()
    }

    fun drawMagazineCoverCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cardPath = Path().apply { addRect(cardRect, Path.Direction.CW) }

        CreativeFrameRenderer.drawCardDropShadow(canvas, cardPath, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = cardPath,
            bounds = cardRect,
            tintColor = Color.argb(12, 250, 248, 244),
            brightenBoost = 0.08f,
        )

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        val ink = if (isDark) Color.rgb(244, 240, 232) else Color.rgb(24, 22, 24)
        val mutedInk = if (isDark) Color.argb(165, 244, 240, 232) else Color.argb(150, 32, 30, 34)

        val padX = cardW * 0.056f
        val mastTop = cardRect.top + cardH * 0.032f

        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val serif = CreativeFrameRenderer.getFontTypeface(context, R.font.playfair_display, Typeface.SERIF)

        // Subtle issue line
        val metaP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = mutedInk
            textSize = max(7.5f, cardW * 0.022f)
            letterSpacing = 0.14f
        }
        canvas.drawText("ISSUE NO. 26", cardRect.left + padX, mastTop + cardH * 0.022f, metaP)
        metaP.textAlign = Paint.Align.RIGHT
        canvas.drawText("EDITION 2026", cardRect.right - padX, mastTop + cardH * 0.022f, metaP)

        // Bold editorial masthead title
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serif, Typeface.BOLD)
            color = ink
            textSize = max(16f, cardW * 0.132f)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("ATELIER", cardRect.centerX(), mastTop + cardH * 0.128f, titleP)

        // Hairline editorial rule under masthead
        val ruleY = mastTop + cardH * 0.146f
        canvas.drawLine(
            cardRect.left + padX, ruleY, cardRect.right - padX, ruleY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                strokeWidth = max(1f, cardW * 0.0032f)
            },
        )

        val aperture = RectF(
            cardRect.left + padX,
            ruleY + cardH * 0.022f,
            cardRect.right - padX,
            cardRect.bottom - cardH * 0.088f,
        )
        CreativeFrameRenderer.drawCroppedPhotoInAperture(canvas, photo, aperture, config, cornerRadius = 0f)
        CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)

        // Bottom cover line caption
        val footRect = RectF(aperture.left, aperture.bottom + cardH * 0.012f, aperture.right, cardRect.bottom - cardH * 0.016f)
        val footText = config.caption.ifBlank { "VISUAL JOURNAL • PHOTO EDITION" }
        CreativeFrameRenderer.drawFrameCaption(context, canvas, footRect, footText, config.captionFont, ink, cardW * 0.78f)
    }

    fun drawSlideMount35mmCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val outerR = cardW * 0.042f
        val cardPath = Path().apply {
            addRoundRect(cardRect, outerR, outerR, Path.Direction.CW)
        }

        CreativeFrameRenderer.drawCardDropShadow(canvas, cardPath, cardW)
        CreativeFrameRenderer.fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = cardPath,
            bounds = cardRect,
            tintColor = Color.argb(26, 240, 236, 224),
            brightenBoost = 0.07f,
        )

        val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
        val borderStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.004f)
            color = if (isDark) Color.argb(72, 255, 255, 255) else Color.argb(95, 168, 162, 152)
        }
        canvas.drawPath(cardPath, borderStroke)

        // Authentic 35mm landscape transparency window inside square cardboard mount
        val sidePad = cardW * 0.135f
        val vertPad = cardH * 0.215f
        val aperture = RectF(
            cardRect.left + sidePad,
            cardRect.top + vertPad,
            cardRect.right - sidePad,
            cardRect.bottom - vertPad,
        )
        val apCorner = cardW * 0.022f

        // Recessed cardboard lip
        val lipRect = RectF(aperture.left - cardW * 0.012f, aperture.top - cardW * 0.012f, aperture.right + cardW * 0.012f, aperture.bottom + cardW * 0.012f)
        canvas.drawRoundRect(
            lipRect, apCorner * 1.2f, apCorner * 1.2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.argb(65, 255, 255, 255) else Color.argb(42, 0, 0, 0)
            },
        )
        CreativeFrameRenderer.drawCroppedPhotoInAperture(canvas, photo, aperture, config, cornerRadius = apCorner)
        CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)

        // Embossed Kodak-inspired slide header & caption
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val embossP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = if (isDark) Color.argb(145, 232, 224, 210) else Color.argb(120, 96, 92, 86)
            textSize = max(9f, cardW * 0.030f)
            letterSpacing = 0.16f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("35MM COLOR TRANSPARENCY", cardRect.centerX(), cardRect.top + vertPad * 0.56f, embossP)

        val bottomLabel = config.caption.ifBlank { "SLIDE 14A • '26" }
        val chinRect = RectF(aperture.left, aperture.bottom + cardH * 0.022f, aperture.right, cardRect.bottom - cardH * 0.038f)
        val ink = if (isDark) Color.rgb(232, 226, 214) else Color.rgb(48, 44, 42)
        CreativeFrameRenderer.drawFrameCaption(context, canvas, chinRect, bottomLabel, config.captionFont, ink, cardW * 0.92f)
    }

    /**
     * Renders an authentic glowing quartz analog film-camera date stamp (`'26 12 26`) inside the
     * bottom-right corner of [aperture]. Uses soft warm halation bloom over a bright hot core.
     */
    fun drawAnalogDateStamp(
        context: Context,
        canvas: Canvas,
        aperture: RectF,
        config: CreativeFrameConfig,
    ) {
        val style = config.dateStampStyle
        if (style == FrameDateStampStyle.NONE) return

        val stampText = config.dateStampText.trim().ifBlank {
            resolveDefaultDateStampText(config.exifInfo, style)
        }
        if (stampText.isBlank()) return

        val apMin = min(aperture.width(), aperture.height()).coerceAtLeast(60f)
        val textSize = (apMin * 0.048f).coerceIn(10f, 96f)
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)

        val x = aperture.right - aperture.width() * 0.055f
        val y = aperture.bottom - aperture.height() * 0.052f

        val (glowColor, coreColor, alphaGlow) = when (style) {
            FrameDateStampStyle.QUARTZ_ORANGE -> Triple(Color.rgb(255, 86, 10), Color.rgb(255, 194, 88), 220)
            FrameDateStampStyle.QUARTZ_RED -> Triple(Color.rgb(255, 32, 22), Color.rgb(255, 152, 118), 228)
            FrameDateStampStyle.QUARTZ_GOLD -> Triple(Color.rgb(255, 168, 22), Color.rgb(255, 240, 164), 210)
            FrameDateStampStyle.CLEAN_WHITE -> Triple(Color.argb(120, 0, 0, 0), Color.argb(232, 255, 252, 246), 140)
            FrameDateStampStyle.NONE -> return
        }

        // Subtle outer optical halation bloom
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            this.textSize = textSize
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.08f
            color = Color.argb(alphaGlow, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor))
            maskFilter = BlurMaskFilter((textSize * 0.28f).coerceAtLeast(1.8f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawText(stampText, x, y, glowPaint)

        // Tight bright quartz core
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            this.textSize = textSize
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.08f
            color = coreColor
        }
        canvas.drawText(stampText, x, y, corePaint)
    }

    private fun resolveDefaultDateStampText(exif: PhotoExifInfo?, style: FrameDateStampStyle): String {
        val rawDate = exif?.dateTaken?.trim()
        val parsed = if (!rawDate.isNullOrBlank()) {
            listOf("yyyy:MM:dd", "yyyy-MM-dd", "dd.MM.yyyy", "MMM d, yyyy").firstNotNullOfOrNull { pat ->
                runCatching { SimpleDateFormat(pat, Locale.US).parse(rawDate.take(12)) }.getOrNull()
            }
        } else null
        val d = parsed ?: Date()
        return when (style) {
            FrameDateStampStyle.QUARTZ_ORANGE -> SimpleDateFormat("''yy MM dd", Locale.US).format(d)
            FrameDateStampStyle.QUARTZ_RED -> SimpleDateFormat("MM dd ''yy", Locale.US).format(d)
            FrameDateStampStyle.QUARTZ_GOLD -> SimpleDateFormat("dd.MM.yyyy", Locale.US).format(d)
            FrameDateStampStyle.CLEAN_WHITE -> SimpleDateFormat("yyyy · MM · dd", Locale.US).format(d)
            FrameDateStampStyle.NONE -> ""
        }
    }
}
