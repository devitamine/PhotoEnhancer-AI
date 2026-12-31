package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.roundToInt

/**
 * Renders a seamless panoramic Instagram Carousel (2 or 3 contiguous 4:5 slides).
 * One continuous backdrop, polaroid cards bridging the slide seams, shared tape,
 * user-placed draggable stickers, and continuous creative light effects create
 * a magazine-grade swipe-through story.
 */
object CreativeCarouselRenderer {

    fun drawCarouselContent(
        context: Context,
        canvas: Canvas,
        width: Float,
        height: Float,
        photos: List<Bitmap>,
        config: CreativeFrameConfig,
    ) {
        val slides = config.carouselCount.slideCount.coerceIn(2, 3)
        val slideW = width / slides.toFloat()

        // Arrange tilted print cards rhythmically across the slide seams for true swipe continuity
        data class CardPlacement(
            val cxNorm: Float,
            val cyNorm: Float,
            val heightFrac: Float,
            val aspect: Float,
            val tiltDeg: Float,
            val photoIndex: Int,
            val tapeTop: Boolean,
        )

        val placements = if (slides == 2) {
            listOf(
                CardPlacement(0.24f, 0.48f, 0.68f, 0.80f, -4.2f, 0, true),
                // Bridge polaroid straddling the exact 0.50 seam between Slide 1 and Slide 2!
                CardPlacement(0.51f, 0.54f, 0.56f, 0.84f, 2.8f, 1, true),
                CardPlacement(0.79f, 0.46f, 0.66f, 0.82f, -2.5f, 2, true),
            )
        } else {
            listOf(
                CardPlacement(0.16f, 0.47f, 0.68f, 0.80f, -4.0f, 0, true),
                // Bridge 1 straddling Slide 1 | Slide 2 seam (0.333)
                CardPlacement(0.35f, 0.54f, 0.55f, 0.82f, 3.2f, 1, true),
                CardPlacement(0.51f, 0.44f, 0.62f, 1.18f, -1.6f, 2, false),
                // Bridge 2 straddling Slide 2 | Slide 3 seam (0.666)
                CardPlacement(0.68f, 0.55f, 0.56f, 0.82f, 3.6f, 3, true),
                CardPlacement(0.86f, 0.47f, 0.68f, 0.80f, -2.4f, 4, true),
            )
        }

        // Subtle connecting twine line sweeping continuously across the whole carousel
        val twinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (height * 0.004f).coerceAtLeast(2f)
            color = Color.argb(120, 232, 214, 186)
        }
        val twinePath = Path().apply {
            moveTo(-20f, height * 0.14f)
            cubicTo(
                width * 0.25f, height * 0.22f,
                width * 0.72f, height * 0.10f,
                width + 20f, height * 0.18f,
            )
        }
        canvas.drawPath(twinePath, twinePaint)

        // Draw each print card
        placements.forEachIndexed { idx, p ->
            val photo = photos[p.photoIndex % photos.size]
            val cardH = height * p.heightFrac * config.cardScale.coerceIn(0.75f, 1.08f)
            val cardW = cardH * p.aspect
            val cx = p.cxNorm * width
            val cy = p.cyNorm * height
            val rect = RectF(cx - cardW * 0.5f, cy - cardH * 0.5f, cx + cardW * 0.5f, cy + cardH * 0.5f)
            val cardPath = Path().apply {
                addRoundRect(rect, cardW * 0.014f, cardW * 0.014f, Path.Direction.CW)
            }

            canvas.save()
            canvas.rotate(p.tiltDeg + config.cardTiltDegrees * 0.4f, cx, cy)
            CreativeFrameRenderer.drawCardDropShadow(canvas, cardPath, cardW)
            CreativeFrameRenderer.fillLightPaperStock(
                context = context,
                canvas = canvas,
                path = cardPath,
                bounds = rect,
                tintColor = Color.rgb(252, 250, 246),
                brightenBoost = 0.04f,
            )

            val padSide = cardW * 0.068f
            val padTop = cardW * 0.068f
            val padBottom = cardH * 0.19f
            val aperture = RectF(
                rect.left + padSide,
                rect.top + padTop,
                rect.right - padSide,
                rect.bottom - padBottom,
            )
            val slotConfig = if (idx == 0) config else config.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f)
            CreativeFrameRenderer.drawCroppedPhotoInAperture(
                canvas = canvas,
                photo = photo,
                aperture = aperture,
                config = slotConfig,
                cornerRadius = 0f,
            )
            val isDark = CreativeFrameRenderer.isCustomFrameDark(config, defaultDark = false)
            CreativeFrameRenderer.drawRecessedWindowBevel(canvas, aperture, cardW, isDarkCard = isDark)

            // Draw caption cleanly on the leftmost or center card
            val captionText = config.caption.trim()
            if (captionText.isNotEmpty() && idx == 0) {
                val capArea = RectF(aperture.left, aperture.bottom + cardH * 0.015f, aperture.right, rect.bottom - cardH * 0.02f)
                CreativeFrameRenderer.drawFrameCaption(
                    context = context,
                    canvas = canvas,
                    rect = capArea,
                    text = captionText,
                    font = config.captionFont,
                    color = if (isDark) Color.rgb(236, 232, 224) else Color.rgb(44, 40, 36),
                    cardW = cardW,
                )
            }

            if (p.tapeTop) {
                CreativeFrameRenderer.drawMaskingTapeStrip(
                    canvas = canvas,
                    centerX = cx,
                    centerY = rect.top + cardH * 0.012f,
                    length = cardW * 0.34f,
                    thickness = cardW * 0.075f,
                    angleDeg = if (idx % 2 == 0) -6f else 7f,
                    tintColor = Color.argb(202, 228, 198, 144),
                    seed = 900 + idx * 31,
                )
            }
            canvas.restore()
        }

        // Tiny subtle slide sequence indicator printed on bottom right of each slide
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(128, 255, 255, 255)
            textSize = (height * 0.024f).coerceAtLeast(14f)
            textAlign = Paint.Align.RIGHT
        }
        for (s in 0 until slides) {
            val sx = (s + 1) * slideW - slideW * 0.06f
            canvas.drawText("0${s + 1}/0$slides", sx, height * 0.945f, labelPaint)
        }
    }

    /**
     * Slices a panoramic carousel bitmap into exact, equal-width 4:5 Instagram slides.
     */
    fun sliceIntoSlides(panorama: Bitmap, slideCount: Int): List<Bitmap> {
        val count = slideCount.coerceIn(2, 3)
        val slideW = (panorama.width / count).coerceAtLeast(1)
        val slideH = panorama.height
        return (0 until count).map { idx ->
            val x = (idx * slideW).coerceAtMost(panorama.width - slideW)
            Bitmap.createBitmap(panorama, x, 0, slideW, slideH)
        }
    }
}
