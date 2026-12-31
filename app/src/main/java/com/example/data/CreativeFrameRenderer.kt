package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class LiveApertureSlot(
    val matrix: Matrix,
    val aperture: RectF,
    val cornerRadius: Float,
    val photo: Bitmap,
)

class FramePreviewLayers(
    val width: Int,
    val height: Int,
    val overlayBitmap: Bitmap,
    val slots: List<LiveApertureSlot>,
    val toneColorFilter: ColorMatrixColorFilter?,
    val primaryApertureWidthPx: Float,
    val primaryApertureHeightPx: Float,
    val primaryTiltDegrees: Float,
)

object CreativeFrameRenderer {

    private val textureCache = ConcurrentHashMap<Int, Bitmap>()
    private val fontCache = ConcurrentHashMap<Int, Typeface>()
    private val apertureRecorder = ThreadLocal<MutableList<LiveApertureSlot>?>()
    private val activeShadowIntensity = ThreadLocal<Float>()
    private val activeFrameColorArgb = ThreadLocal<Int?>()
    private val activeFrameMaterial = ThreadLocal<FramePaperMaterial>()
    private val activeContextRef = ThreadLocal<Context?>()
    private val activeCustomBackdrop = ThreadLocal<Bitmap?>()

    internal fun isCustomFrameDark(config: CreativeFrameConfig, defaultDark: Boolean): Boolean {
        val custom = config.frameColorArgb?.toInt()
        if (custom != null) {
            val lum = 0.299f * Color.red(custom) + 0.587f * Color.green(custom) + 0.114f * Color.blue(custom)
            return lum < 128f
        }
        return when (config.frameMaterial) {
            FramePaperMaterial.LINEN, FramePaperMaterial.VELVET -> true
            FramePaperMaterial.COTTON,
            FramePaperMaterial.KRAFT,
            FramePaperMaterial.MARBLE,
            FramePaperMaterial.GOLD_FOIL -> false
            FramePaperMaterial.SMOOTH, FramePaperMaterial.DEFAULT -> defaultDark
        }
    }

    /**
     * Renders the static frame chrome (backdrop, shadows, paper stock, borders, tape, captions,
     * light leaks, etc.) with transparent cutouts at every photo aperture, so the editor can
     * pan and pinch-zoom live photos directly on the GPU at 60/120fps without re-rendering.
     */
    fun renderPreviewLayers(
        context: Context,
        photos: List<Bitmap>,
        config: CreativeFrameConfig,
        targetMaxDimension: Int = 1280,
        customBackdrop: Bitmap? = null,
    ): FramePreviewLayers {
        val slots = mutableListOf<LiveApertureSlot>()
        val staticConfig = if (config.stickers.isEmpty()) config else config.copy(stickers = emptyList())
        val overlay = try {
            apertureRecorder.set(slots)
            renderFramedBitmap(
                context = context,
                photos = photos,
                config = staticConfig,
                targetMaxDimension = targetMaxDimension,
                customBackdrop = customBackdrop,
            )
        } finally {
            apertureRecorder.remove()
        }

        val firstSlot = slots.firstOrNull()
        val matrixVals = FloatArray(9)
        var apW = overlay.width * 0.65f
        var apH = overlay.height * 0.65f
        var tiltDeg = config.cardTiltDegrees
        if (firstSlot != null) {
            firstSlot.matrix.getValues(matrixVals)
            val scaleX = hypot(matrixVals[Matrix.MSCALE_X], matrixVals[Matrix.MSKEW_Y]).coerceAtLeast(0.01f)
            val scaleY = hypot(matrixVals[Matrix.MSKEW_X], matrixVals[Matrix.MSCALE_Y]).coerceAtLeast(0.01f)
            apW = (firstSlot.aperture.width() * scaleX).coerceAtLeast(40f)
            apH = (firstSlot.aperture.height() * scaleY).coerceAtLeast(40f)
            tiltDeg = Math.toDegrees(
                atan2(matrixVals[Matrix.MSKEW_Y].toDouble(), matrixVals[Matrix.MSCALE_X].toDouble())
            ).toFloat()
        }

        return FramePreviewLayers(
            width = overlay.width,
            height = overlay.height,
            overlayBitmap = overlay,
            slots = slots,
            toneColorFilter = buildToneColorFilter(staticConfig.toneFilter),
            primaryApertureWidthPx = apW,
            primaryApertureHeightPx = apH,
            primaryTiltDegrees = tiltDeg,
        )
    }

    /**
     * Draws one photo into its recorded aperture using the exact same cover-crop, zoom, and
     * offset math as [drawCroppedPhotoInAperture], intended for zero-lag GPU Canvas previews.
     */
    fun drawLivePhotoInAperture(
        canvas: Canvas,
        slot: LiveApertureSlot,
        photoScale: Float,
        photoOffsetX: Float,
        photoOffsetY: Float,
        bitmapPaint: Paint,
        mattePaint: Paint,
        clipPathScratch: Path,
        destRectScratch: RectF,
    ) {
        val aperture = slot.aperture
        canvas.save()
        canvas.concat(slot.matrix)
        if (slot.cornerRadius > 0.5f) {
            clipPathScratch.reset()
            clipPathScratch.addRoundRect(aperture, slot.cornerRadius, slot.cornerRadius, Path.Direction.CW)
            canvas.clipPath(clipPathScratch)
        } else {
            canvas.clipRect(aperture)
        }

        val apW = aperture.width().coerceAtLeast(1f)
        val apH = aperture.height().coerceAtLeast(1f)
        val srcW = slot.photo.width.toFloat().coerceAtLeast(1f)
        val srcH = slot.photo.height.toFloat().coerceAtLeast(1f)

        val baseCoverScale = max(apW / srcW, apH / srcH)
        val zoom = photoScale.coerceIn(0.65f, 4.0f)
        val finalScale = baseCoverScale * zoom
        val drawW = srcW * finalScale
        val drawH = srcH * finalScale
        val cx = aperture.centerX() + photoOffsetX.coerceIn(-1.2f, 1.2f) * apW * 0.55f
        val cy = aperture.centerY() + photoOffsetY.coerceIn(-1.2f, 1.2f) * apH * 0.55f
        destRectScratch.set(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)

        canvas.drawRect(aperture, mattePaint)
        canvas.drawBitmap(slot.photo, null, destRectScratch, bitmapPaint)
        canvas.restore()
    }

    fun renderFramedBitmap(
        context: Context,
        photo: Bitmap,
        config: CreativeFrameConfig,
        targetMaxDimension: Int = 1280,
        customBackdrop: Bitmap? = null,
    ): Bitmap = renderFramedBitmap(
        context = context,
        photos = listOf(photo),
        config = config,
        targetMaxDimension = targetMaxDimension,
        customBackdrop = customBackdrop,
    )

    fun renderFramedBitmap(
        context: Context,
        photos: List<Bitmap>,
        config: CreativeFrameConfig,
        targetMaxDimension: Int = 1280,
        customBackdrop: Bitmap? = null,
    ): Bitmap {
        require(photos.isNotEmpty()) { "At least one photo is required to render a creative frame." }
        val photo = photos.first()
        val safeMaxDim = targetMaxDimension.coerceIn(220, 4096)
        val template = config.template
        val cardAspect = template.defaultCardAspect
        val isCarousel = config.carouselCount != FrameCarouselCount.SINGLE
        val outputAspect = if (isCarousel) {
            // Exact contiguous 4:5 Instagram slides (e.g. 2 slides = 8:5, 3 slides = 12:5)
            0.8f * config.carouselCount.slideCount
        } else {
            config.canvasAspect.ratio ?: when {
                template == CreativeFrameTemplate.COLLAGE_PHOTOBOOTH_STRIP -> 0.62f
                cardAspect >= 1f -> (cardAspect * 1.12f).coerceAtMost(1.38f)
                else -> (cardAspect * 0.96f).coerceIn(0.68f, 0.95f)
            }
        }

        val outW: Int
        val outH: Int
        if (outputAspect >= 1f) {
            outW = safeMaxDim
            outH = (safeMaxDim / outputAspect).roundToInt().coerceAtLeast(160)
        } else {
            outH = safeMaxDim
            outW = (safeMaxDim * outputAspect).roundToInt().coerceAtLeast(160)
        }

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        activeShadowIntensity.set(config.shadowIntensity.coerceIn(0f, 1.8f))
        activeFrameColorArgb.set(config.frameColorArgb?.toInt())
        activeFrameMaterial.set(config.frameMaterial)
        activeContextRef.set(context)
        activeCustomBackdrop.set(customBackdrop)
        try {
            return renderFramedBitmapInner(context, photos, photo, config, outW, outH, output, canvas, template, cardAspect, isCarousel)
        } finally {
            activeShadowIntensity.remove()
            activeFrameColorArgb.remove()
            activeFrameMaterial.remove()
            activeContextRef.remove()
            activeCustomBackdrop.remove()
        }
    }

    private fun renderFramedBitmapInner(
        context: Context,
        photos: List<Bitmap>,
        photo: Bitmap,
        config: CreativeFrameConfig,
        outW: Int,
        outH: Int,
        output: Bitmap,
        canvas: Canvas,
        template: CreativeFrameTemplate,
        cardAspect: Float,
        isCarousel: Boolean,
    ): Bitmap {
        val resolvedBackdrop = if (config.backdrop == FrameBackdrop.AUTO_MATCH) {
            template.suggestedBackdrop
        } else {
            config.backdrop
        }

        // 1. Photorealistic backdrop surface
        drawBackdrop(
            context = context,
            canvas = canvas,
            width = outW,
            height = outH,
            photo = photo,
            backdrop = resolvedBackdrop,
        )

        // Multi-slide panoramic carousel (2 or 3 seamless 4:5 Instagram slides)
        if (isCarousel) {
            CreativeCarouselRenderer.drawCarouselContent(
                context = context,
                canvas = canvas,
                width = outW.toFloat(),
                height = outH.toFloat(),
                photos = photos,
                config = config,
            )
            CreativeStickerRenderer.drawStickers(
                context = context,
                canvas = canvas,
                canvasW = outW.toFloat(),
                canvasH = outH.toFloat(),
                stickers = config.stickers,
                baseUnitPx = outH.toFloat() * 0.78f,
            )
            if (config.creativeEffect != FrameCreativeEffect.NONE) {
                drawCreativeSceneEffect(canvas, outW.toFloat(), outH.toFloat(), config.creativeEffect)
            }
            return output
        }

        // Flat-lay multi-photo collages arrange individual tilted prints directly over the shared backdrop
        if (template == CreativeFrameTemplate.COLLAGE_FLATLAY_DUO ||
            template == CreativeFrameTemplate.COLLAGE_DOUBLE_POLAROID_ROW ||
            template == CreativeFrameTemplate.COLLAGE_FLATLAY_TRIO ||
            template == CreativeFrameTemplate.COLLAGE_FLATLAY_QUAD
        ) {
            CreativeCollageRenderer.drawFlatLayCollage(
                context = context,
                canvas = canvas,
                width = outW.toFloat(),
                height = outH.toFloat(),
                photos = photos,
                config = config,
            )
            CreativeStickerRenderer.drawStickers(
                context = context,
                canvas = canvas,
                canvasW = outW.toFloat(),
                canvasH = outH.toFloat(),
                stickers = config.stickers,
            )
            if (config.creativeEffect != FrameCreativeEffect.NONE) {
                drawCreativeSceneEffect(canvas, outW.toFloat(), outH.toFloat(), config.creativeEffect)
            }
            return output
        }

        // 2. Compute physical frame card rectangle centered inside canvas with breathing margin
        val baseMargin = when {
            config.canvasAspect == FrameCanvasAspect.STORY_9_16 -> 0.85f
            config.canvasAspect == FrameCanvasAspect.FIT_FRAME -> 0.87f
            else -> 0.83f
        }
        val marginScale = (baseMargin * config.cardScale.coerceIn(0.72f, 1.08f)).coerceIn(0.56f, 0.94f)
        val availW = outW * marginScale
        val availH = outH * marginScale
        val cardW: Float
        val cardH: Float
        if (availW / availH > cardAspect) {
            cardH = availH
            cardW = cardH * cardAspect
        } else {
            cardW = availW
            cardH = cardW / cardAspect
        }
        val cardLeft = (outW - cardW) * 0.5f
        val cardTop = (outH - cardH) * 0.5f
        val cardRect = RectF(cardLeft, cardTop, cardLeft + cardW, cardTop + cardH)

        // Optional botanical sprig tucked subtly behind top-left edge of the card
        if (config.cornerAccent == FrameCornerAccent.BOTANICAL_SPRIG) {
            canvas.save()
            canvas.rotate(config.cardTiltDegrees, cardRect.centerX(), cardRect.centerY())
            drawBotanicalSprig(canvas, cardRect, cardW)
            canvas.restore()
        }

        // 3. Secondary underlay layer for dual torn-kraft collage (slightly offset & tilted)
        if (template == CreativeFrameTemplate.TORN_KRAFT_COLLAGE) {
            canvas.save()
            val underPivotX = cardRect.centerX()
            val underPivotY = cardRect.centerY()
            canvas.rotate(config.cardTiltDegrees + 3.2f, underPivotX, underPivotY)
            val kraftRect = RectF(
                cardRect.left - cardW * 0.032f,
                cardRect.top - cardH * 0.018f,
                cardRect.right + cardW * 0.034f,
                cardRect.bottom + cardH * 0.022f,
            )
            val kraftPath = buildTornRectPath(
                rect = kraftRect,
                amplitudePx = cardW * 0.017f,
                seed = 7103,
            )
            drawCardDropShadow(canvas, kraftPath, cardW)
            fillKraftPaperShape(context, canvas, kraftPath, kraftRect)
            drawTornDeckleRim(canvas, kraftRect, cardW * 0.017f, 7103, Color.argb(120, 232, 206, 174), cardW)
            canvas.restore()
        }

        // 4. Primary tilted physical frame card
        canvas.save()
        canvas.rotate(config.cardTiltDegrees, cardRect.centerX(), cardRect.centerY())

        when (template) {
            CreativeFrameTemplate.POLAROID_CLASSIC,
            CreativeFrameTemplate.POLAROID_VINTAGE,
            CreativeFrameTemplate.POLAROID_BLACK,
            CreativeFrameTemplate.INSTAX_WIDE -> {
                drawPolaroidCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.INSTAX_MINI -> {
                CreativeRetroFrameRenderer.drawInstaxMiniCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.VINYL_LP_SLEEVE -> {
                CreativeRetroFrameRenderer.drawVinylLpSleeveCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.CINEMA_TICKET_STUB -> {
                CreativeRetroFrameRenderer.drawCinemaTicketStubCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.MAGAZINE_COVER -> {
                CreativeRetroFrameRenderer.drawMagazineCoverCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.SLIDE_MOUNT_35MM -> {
                CreativeRetroFrameRenderer.drawSlideMount35mmCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.TORN_DECKLE_WHITE,
            CreativeFrameTemplate.TORN_WASHI_SCRAP,
            CreativeFrameTemplate.TORN_KRAFT_COLLAGE,
            CreativeFrameTemplate.TORN_ZINE_RIP -> {
                drawTornPaperCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.FILM_35MM -> {
                drawFilm35mmCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.MEDIUM_FORMAT_6X6 -> {
                drawMediumFormat6x6Card(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.GALLERY_PASSE_PARTOUT -> {
                drawPassePartoutCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.EXIF_GALLERY_CARD -> {
                CreativeCollageRenderer.drawExifGalleryCard(context, canvas, photo, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_PHOTOBOOTH_STRIP -> {
                CreativeCollageRenderer.drawPhotoBoothStrip(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_CONTACT_SHEET -> {
                CreativeCollageRenderer.drawContactSheet35mm(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_SIDE_BY_SIDE_DUO -> {
                CreativeExtraCollageRenderer.drawSideBySideDuo(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_VERTICAL_DUO -> {
                CreativeExtraCollageRenderer.drawVerticalDuo(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_FILM_DUO -> {
                CreativeExtraCollageRenderer.drawFilmDuo35mm(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_EDITORIAL_TRIO -> {
                CreativeExtraCollageRenderer.drawEditorialTrio(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_GRID_2X2 -> {
                CreativeExtraCollageRenderer.drawGalleryGrid2x2(context, canvas, photos, cardRect, config)
            }

            CreativeFrameTemplate.COLLAGE_FLATLAY_DUO,
            CreativeFrameTemplate.COLLAGE_DOUBLE_POLAROID_ROW,
            CreativeFrameTemplate.COLLAGE_FLATLAY_TRIO,
            CreativeFrameTemplate.COLLAGE_FLATLAY_QUAD -> Unit
        }

        // Corner accents resting directly on top of the tilted card
        when (config.cornerAccent) {
            FrameCornerAccent.WASHI_GOLD -> {
                drawMaskingTapeStrip(
                    canvas = canvas,
                    centerX = cardRect.right - cardW * 0.14f,
                    centerY = cardRect.top + cardH * 0.028f,
                    length = cardW * 0.30f,
                    thickness = cardW * 0.068f,
                    angleDeg = 31f,
                    tintColor = Color.argb(206, 228, 198, 144),
                    seed = 811,
                )
            }
            FrameCornerAccent.WAX_SEAL -> {
                drawWaxSeal(canvas, cardRect, cardW)
            }
            FrameCornerAccent.POSTAGE_STAMP -> {
                drawPostageStamp(context, canvas, cardRect, cardW)
            }
            else -> Unit
        }

        canvas.restore()

        // 4b. User-placed draggable analog stickers & custom stamps
        CreativeStickerRenderer.drawStickers(
            context = context,
            canvas = canvas,
            canvasW = outW.toFloat(),
            canvasH = outH.toFloat(),
            stickers = config.stickers,
        )

        // 5. Full-scene creative atmosphere (leaf gobo shadow, sunbeam, light leak, bokeh, dust)
        if (config.creativeEffect != FrameCreativeEffect.NONE) {
            drawCreativeSceneEffect(canvas, outW.toFloat(), outH.toFloat(), config.creativeEffect)
        }
        return output
    }

    fun loadSamplePhoto(context: Context, maxDim: Int = 640): Bitmap? {
        return getScaledTextureBitmap(context, R.drawable.img_frame_sample_photo_1797603834564, maxDim)
    }

    private fun drawBackdrop(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        photo: Bitmap,
        backdrop: FrameBackdrop,
    ) {
        val wF = width.toFloat()
        val hF = height.toFloat()
        when (backdrop) {
            FrameBackdrop.WINTER_SNOW,
            FrameBackdrop.WINTER_KNIT,
            FrameBackdrop.AUTUMN_LEAVES,
            FrameBackdrop.AUTUMN_WOOD,
            FrameBackdrop.BEACH_SAND_WAVE,
            FrameBackdrop.GREEN_GRASS,
            FrameBackdrop.NATURAL_STONE,
            FrameBackdrop.BLUE_SKY,
            FrameBackdrop.WILDFLOWERS,
            FrameBackdrop.CARRARA_MARBLE,
            FrameBackdrop.TERRACOTTA_PLASTER,
            FrameBackdrop.VINTAGE_PAPER,
            FrameBackdrop.TRAVEL_MAP,
            FrameBackdrop.STUDIO_CONCRETE,
            FrameBackdrop.DARK_ASPHALT,
            FrameBackdrop.CORAL_REEF,
            FrameBackdrop.CAKE_FROSTING,
            FrameBackdrop.PLUSH_FUR,
            FrameBackdrop.COLOR_ABSTRACT,
            FrameBackdrop.PASTEL_AURORA,
            FrameBackdrop.MILKY_WAY,
            FrameBackdrop.CONCERT_LASERS,
            FrameBackdrop.CONCERT_GOLDEN_BEAMS,
            FrameBackdrop.CONCERT_PURPLE_STAGE,
            FrameBackdrop.CONCERT_PYRO_SPARKS,
            FrameBackdrop.NYE_CHAMPAGNE_GOLD,
            FrameBackdrop.NYE_SPARKLERS_NIGHT,
            FrameBackdrop.NYE_MIDNIGHT_VELVET,
            FrameBackdrop.FIREWORKS,
            FrameBackdrop.FRUITS_VEGGIES,
            FrameBackdrop.BABY_DUCKS,
            FrameBackdrop.BABY_PINK,
            FrameBackdrop.BABY_BLUE_CARS,
            FrameBackdrop.EMERALD_VELVET -> {
                val resId = backdrop.previewDrawableRes
                val tex = resId?.let { getScaledTextureBitmap(context, it, max(1080, min(1800, max(width, height)))) }
                if (tex != null) {
                    val cropBoost = when (backdrop) {
                        FrameBackdrop.CARRARA_MARBLE -> 1.18f
                        FrameBackdrop.CAKE_FROSTING -> 1.05f
                        else -> 1.0f
                    }
                    val scale = max(wF / tex.width.toFloat(), hF / tex.height.toFloat()) * cropBoost
                    val dw = tex.width * scale
                    val dh = tex.height * scale
                    val dx = (wF - dw) * 0.5f
                    val dy = (hF - dh) * 0.5f
                    val dst = RectF(dx, dy, dx + dw, dy + dh)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(tex, null, dst, paint)
                } else {
                    canvas.drawColor(backdrop.swatchColorArgb.toInt())
                }
                // Gentle natural daylight falloff so edges stay crisp without darkening sky/sand/snow
                val vigAlpha = when (backdrop) {
                    FrameBackdrop.WINTER_SNOW,
                    FrameBackdrop.BLUE_SKY,
                    FrameBackdrop.CARRARA_MARBLE,
                    FrameBackdrop.CAKE_FROSTING,
                    FrameBackdrop.PLUSH_FUR,
                    FrameBackdrop.PASTEL_AURORA,
                    FrameBackdrop.BABY_DUCKS,
                    FrameBackdrop.BABY_PINK,
                    FrameBackdrop.BABY_BLUE_CARS -> 20
                    FrameBackdrop.WINTER_KNIT,
                    FrameBackdrop.BEACH_SAND_WAVE,
                    FrameBackdrop.STUDIO_CONCRETE,
                    FrameBackdrop.COLOR_ABSTRACT,
                    FrameBackdrop.FRUITS_VEGGIES,
                    FrameBackdrop.VINTAGE_PAPER -> 28
                    FrameBackdrop.WILDFLOWERS,
                    FrameBackdrop.AUTUMN_WOOD,
                    FrameBackdrop.TRAVEL_MAP,
                    FrameBackdrop.CORAL_REEF,
                    FrameBackdrop.TERRACOTTA_PLASTER -> 34
                    FrameBackdrop.AUTUMN_LEAVES,
                    FrameBackdrop.DARK_ASPHALT,
                    FrameBackdrop.MILKY_WAY,
                    FrameBackdrop.CONCERT_LASERS,
                    FrameBackdrop.CONCERT_GOLDEN_BEAMS,
                    FrameBackdrop.CONCERT_PURPLE_STAGE,
                    FrameBackdrop.CONCERT_PYRO_SPARKS,
                    FrameBackdrop.NYE_CHAMPAGNE_GOLD,
                    FrameBackdrop.NYE_SPARKLERS_NIGHT,
                    FrameBackdrop.NYE_MIDNIGHT_VELVET,
                    FrameBackdrop.FIREWORKS,
                    FrameBackdrop.EMERALD_VELVET -> 48
                    else -> 44
                }
                val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wF * 0.5f,
                        hF * 0.45f,
                        max(wF, hF) * 0.86f,
                        intArrayOf(
                            Color.argb(0, 0, 0, 0),
                            Color.argb(vigAlpha / 2, 0, 0, 0),
                            Color.argb(vigAlpha, 0, 0, 0),
                        ),
                        floatArrayOf(0.25f, 0.72f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, vigPaint)
            }

            FrameBackdrop.DARK_LINEN,
            FrameBackdrop.WALNUT_DESK,
            FrameBackdrop.KRAFT_BOARD -> {
                val resId = when (backdrop) {
                    FrameBackdrop.DARK_LINEN -> R.drawable.img_frame_linen_slate_1797603819257
                    FrameBackdrop.WALNUT_DESK -> R.drawable.img_frame_wood_table_1797603798953
                    else -> R.drawable.img_frame_kraft_desk_1797603798927
                }
                val tex = getScaledTextureBitmap(context, resId, max(960, min(1400, max(width, height))))
                if (tex != null) {
                    val scale = max(wF / tex.width.toFloat(), hF / tex.height.toFloat())
                    val shader = BitmapShader(tex, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                    val m = Matrix().apply {
                        setScale(scale, scale)
                        postTranslate((wF - tex.width * scale) * 0.5f, (hF - tex.height * scale) * 0.5f)
                    }
                    shader.setLocalMatrix(m)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        this.shader = shader
                    }
                    canvas.drawRect(0f, 0f, wF, hF, paint)
                } else {
                    canvas.drawColor(Color.rgb(28, 28, 32))
                }
                // Soft ambient tabletop lighting vignette
                val vignetteAlpha = if (backdrop == FrameBackdrop.KRAFT_BOARD) 78 else 115
                val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wF * 0.5f,
                        hF * 0.45f,
                        max(wF, hF) * 0.78f,
                        intArrayOf(
                            Color.argb(0, 0, 0, 0),
                            Color.argb(vignetteAlpha / 2, 0, 0, 0),
                            Color.argb(vignetteAlpha, 0, 0, 0),
                        ),
                        floatArrayOf(0f, 0.58f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, vigPaint)
            }

            FrameBackdrop.CUSTOM_PHOTO -> {
                val customBmp = activeCustomBackdrop.get()?.takeIf { !it.isRecycled }
                if (customBmp != null) {
                    val scale = max(wF / customBmp.width.toFloat(), hF / customBmp.height.toFloat())
                    val dw = customBmp.width * scale
                    val dh = customBmp.height * scale
                    val dx = (wF - dw) * 0.5f
                    val dy = (hF - dh) * 0.5f
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(customBmp, null, RectF(dx, dy, dx + dw, dy + dh), paint)
                    val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            wF * 0.5f,
                            hF * 0.45f,
                            max(wF, hF) * 0.86f,
                            intArrayOf(
                                Color.argb(0, 0, 0, 0),
                                Color.argb(14, 0, 0, 0),
                                Color.argb(30, 0, 0, 0),
                            ),
                            floatArrayOf(0.25f, 0.72f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawRect(0f, 0f, wF, hF, vigPaint)
                } else {
                    val blurred = buildFastBlurredBackdrop(photo, width, height)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(blurred, null, RectF(0f, 0f, wF, hF), paint)
                    if (blurred !== photo && !blurred.isRecycled) blurred.recycle()
                    canvas.drawColor(Color.argb(102, 8, 8, 12))
                }
            }

            FrameBackdrop.BLURRED_PHOTO -> {
                val blurred = buildFastBlurredBackdrop(photo, width, height)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(blurred, null, RectF(0f, 0f, wF, hF), paint)
                if (blurred !== photo && !blurred.isRecycled) blurred.recycle()
                canvas.drawColor(Color.argb(102, 8, 8, 12))
            }

            FrameBackdrop.DEEP_BLACK,
            FrameBackdrop.AUTO_MATCH -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wF * 0.5f,
                        hF * 0.44f,
                        max(wF, hF) * 0.85f,
                        intArrayOf(
                            Color.rgb(26, 26, 32),
                            Color.rgb(12, 12, 16),
                            Color.rgb(5, 5, 7),
                        ),
                        floatArrayOf(0f, 0.6f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, bgPaint)
            }

            FrameBackdrop.GALLERY_WHITE -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wF * 0.5f,
                        hF * 0.45f,
                        max(wF, hF) * 0.88f,
                        intArrayOf(
                            Color.rgb(245, 243, 238),
                            Color.rgb(233, 230, 223),
                            Color.rgb(218, 214, 206),
                        ),
                        floatArrayOf(0f, 0.65f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, bgPaint)
            }
        }
    }

    private fun drawPolaroidCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cornerRadius = cardW * 0.018f
        val cardPath = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }

        drawCardDropShadow(canvas, cardPath, cardW)

        when (config.template) {
            CreativeFrameTemplate.POLAROID_BLACK -> {
                fillDarkMatteCardStock(context, canvas, cardPath, cardRect)
            }
            CreativeFrameTemplate.POLAROID_VINTAGE -> {
                fillLightPaperStock(
                    context = context,
                    canvas = canvas,
                    path = cardPath,
                    bounds = cardRect,
                    tintColor = Color.argb(68, 224, 198, 148),
                    brightenBoost = 0.02f,
                )
                // Vintage edge aging patina
                val patina = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cardRect.centerX(),
                        cardRect.centerY(),
                        max(cardW, cardH) * 0.68f,
                        intArrayOf(
                            Color.argb(0, 165, 130, 82),
                            Color.argb(24, 155, 118, 68),
                            Color.argb(56, 130, 95, 48),
                        ),
                        floatArrayOf(0.35f, 0.78f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawPath(cardPath, patina)
            }
            else -> {
                fillLightPaperStock(
                    context = context,
                    canvas = canvas,
                    path = cardPath,
                    bounds = cardRect,
                    tintColor = Color.argb(30, 255, 252, 246),
                    brightenBoost = 0.09f,
                )
            }
        }

        // Paper border micro-bevel highlight
        val edgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.0025f)
            color = if (config.template == CreativeFrameTemplate.POLAROID_BLACK) {
                Color.argb(64, 255, 255, 255)
            } else {
                Color.argb(120, 255, 255, 255)
            }
        }
        canvas.drawPath(cardPath, edgeStroke)

        // Aperture layout inside card
        val apertureRect = if (config.template == CreativeFrameTemplate.INSTAX_WIDE) {
            val sidePad = cardW * 0.068f
            val topPad = cardH * 0.088f
            val bottomChin = cardH * 0.215f
            RectF(
                cardRect.left + sidePad,
                cardRect.top + topPad,
                cardRect.right - sidePad,
                cardRect.bottom - bottomChin,
            )
        } else {
            val sidePad = cardW * 0.065f
            val topPad = cardW * 0.068f
            val bottomChin = cardH * 0.215f
            RectF(
                cardRect.left + sidePad,
                cardRect.top + topPad,
                cardRect.right - sidePad,
                cardRect.bottom - bottomChin,
            )
        }

        drawCroppedPhotoInAperture(canvas, photo, apertureRect, config, cornerRadius = 0f)
        val isDark = isCustomFrameDark(config, config.template == CreativeFrameTemplate.POLAROID_BLACK)
        drawRecessedWindowBevel(
            canvas = canvas,
            aperture = apertureRect,
            cardW = cardW,
            isDarkCard = isDark,
        )

        if (config.template == CreativeFrameTemplate.POLAROID_VINTAGE) {
            // Subtle warm print matte lift inside photo aperture
            val fadePaint = Paint().apply { color = Color.argb(22, 245, 224, 184) }
            canvas.drawRect(apertureRect, fadePaint)
        }

        if (config.caption.isNotBlank()) {
            val chinRect = RectF(
                apertureRect.left,
                apertureRect.bottom + cardH * 0.015f,
                apertureRect.right,
                cardRect.bottom - cardH * 0.025f,
            )
            val textColor = when {
                isDark -> Color.rgb(232, 228, 218)
                config.template == CreativeFrameTemplate.POLAROID_VINTAGE &&
                    config.frameColorArgb == null &&
                    config.frameMaterial == FramePaperMaterial.DEFAULT -> Color.rgb(66, 54, 44)
                else -> Color.rgb(34, 34, 38)
            }
            drawFrameCaption(context, canvas, chinRect, config.caption, config.captionFont, textColor, cardW)
        }
    }

    private fun drawTornPaperCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val seed = when (config.template) {
            CreativeFrameTemplate.TORN_DECKLE_WHITE -> 1181
            CreativeFrameTemplate.TORN_WASHI_SCRAP -> 2297
            CreativeFrameTemplate.TORN_KRAFT_COLLAGE -> 3391
            else -> 4483
        }
        val amp = when (config.template) {
            CreativeFrameTemplate.TORN_DECKLE_WHITE -> cardW * 0.018f
            CreativeFrameTemplate.TORN_ZINE_RIP -> cardW * 0.022f
            else -> cardW * 0.015f
        }
        val tornCardPath = buildTornRectPath(cardRect, amplitudePx = amp, seed = seed)
        drawCardDropShadow(canvas, tornCardPath, cardW)

        fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = tornCardPath,
            bounds = cardRect,
            tintColor = if (config.template == CreativeFrameTemplate.TORN_WASHI_SCRAP) {
                Color.argb(38, 238, 226, 200)
            } else {
                Color.argb(24, 255, 252, 245)
            },
            brightenBoost = 0.08f,
        )

        // Realistic white fibrous deckle paper edge rim
        drawTornDeckleRim(
            canvas = canvas,
            rect = cardRect,
            amplitudePx = amp,
            seed = seed,
            rimColor = Color.argb(225, 252, 249, 244),
            cardW = cardW,
        )

        val sidePad = cardW * 0.072f
        val topPad = cardH * 0.068f
        val bottomPad = when (config.template) {
            CreativeFrameTemplate.TORN_WASHI_SCRAP -> cardH * 0.175f
            CreativeFrameTemplate.TORN_ZINE_RIP -> cardH * 0.165f
            else -> cardH * 0.074f
        }
        val apertureRect = RectF(
            cardRect.left + sidePad,
            cardRect.top + topPad,
            cardRect.right - sidePad,
            cardRect.bottom - bottomPad,
        )

        if (config.template == CreativeFrameTemplate.TORN_ZINE_RIP) {
            // Photo itself has slightly jagged deckled inner border on white paper
            val photoTornPath = buildTornRectPath(apertureRect, amplitudePx = cardW * 0.008f, seed = 9109)
            drawCardDropShadow(canvas, photoTornPath, cardW * 0.35f)
            canvas.save()
            canvas.clipPath(photoTornPath)
            drawCroppedPhotoInAperture(canvas, photo, apertureRect, config, cornerRadius = 0f)
            canvas.restore()
            drawTornDeckleRim(canvas, apertureRect, cardW * 0.008f, 9109, Color.argb(190, 248, 244, 238), cardW * 0.7f)
        } else {
            drawCroppedPhotoInAperture(canvas, photo, apertureRect, config, cornerRadius = 0f)
            drawRecessedWindowBevel(canvas, apertureRect, cardW, isDarkCard = false)
        }

        if (config.template == CreativeFrameTemplate.TORN_WASHI_SCRAP) {
            drawMaskingTapeStrip(
                canvas = canvas,
                centerX = cardRect.left + cardW * 0.16f,
                centerY = cardRect.top + cardH * 0.03f,
                length = cardW * 0.30f,
                thickness = cardW * 0.068f,
                angleDeg = -32f,
                tintColor = Color.argb(196, 224, 206, 166),
                seed = 301,
            )
            drawMaskingTapeStrip(
                canvas = canvas,
                centerX = cardRect.right - cardW * 0.15f,
                centerY = cardRect.top + cardH * 0.03f,
                length = cardW * 0.28f,
                thickness = cardW * 0.065f,
                angleDeg = 28f,
                tintColor = Color.argb(190, 214, 194, 152),
                seed = 507,
            )
        }

        if (config.template.supportsCaption && config.caption.isNotBlank()) {
            val chinRect = RectF(
                apertureRect.left,
                apertureRect.bottom + cardH * 0.014f,
                apertureRect.right,
                cardRect.bottom - cardH * 0.025f,
            )
            val isDark = isCustomFrameDark(config, defaultDark = false)
            val color = when {
                isDark -> Color.rgb(236, 232, 222)
                config.template == CreativeFrameTemplate.TORN_ZINE_RIP -> Color.rgb(28, 28, 32)
                else -> Color.rgb(52, 46, 40)
            }
            drawFrameCaption(context, canvas, chinRect, config.caption, config.captionFont, color, cardW)
        }
    }

    private fun drawFilm35mmCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()

        // Film strip Path with punched out transparent sprocket holes via EVEN_ODD
        val filmPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRoundRect(cardRect, cardW * 0.012f, cardW * 0.012f, Path.Direction.CW)

            val holeW = cardW * 0.056f
            val holeH = cardH * 0.042f
            val holeR = holeW * 0.24f
            val leftX = cardRect.left + cardW * 0.036f
            val rightX = cardRect.right - cardW * 0.036f - holeW
            val rows = 10
            val startY = cardRect.top + cardH * 0.035f
            val spanY = cardH * 0.93f - holeH
            for (i in 0 until rows) {
                val hy = startY + (i / max(1f, (rows - 1).toFloat())) * spanY
                addRoundRect(RectF(leftX, hy, leftX + holeW, hy + holeH), holeR, holeR, Path.Direction.CW)
                addRoundRect(RectF(rightX, hy, rightX + holeW, hy + holeH), holeR, holeR, Path.Direction.CW)
            }
        }

        drawCardDropShadow(canvas, filmPath, cardW)

        val isDark = isCustomFrameDark(config, defaultDark = true)
        if (config.frameColorArgb != null || config.frameMaterial != FramePaperMaterial.DEFAULT) {
            fillDarkMatteCardStock(context, canvas, filmPath, cardRect)
        } else {
            val celluloidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cardRect.left,
                    cardRect.top,
                    cardRect.right,
                    cardRect.bottom,
                    intArrayOf(
                        Color.rgb(22, 21, 24),
                        Color.rgb(14, 14, 16),
                        Color.rgb(20, 18, 22),
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(filmPath, celluloidPaint)
        }

        // Subtle celluloid edge highlights
        val filmRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.0025f)
            color = if (isDark) Color.argb(65, 255, 255, 255) else Color.argb(58, 36, 32, 28)
        }
        canvas.drawPath(filmPath, filmRim)

        val apertureRect = RectF(
            cardRect.left + cardW * 0.145f,
            cardRect.top + cardH * 0.065f,
            cardRect.right - cardW * 0.145f,
            cardRect.bottom - cardH * 0.115f,
        )
        drawCroppedPhotoInAperture(canvas, photo, apertureRect, config, cornerRadius = cardW * 0.005f)

        // Thin bright film-gate border
        val gatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.0025f)
            color = if (isDark) Color.argb(110, 255, 255, 255) else Color.argb(95, 36, 32, 28)
        }
        canvas.drawRect(apertureRect, gatePaint)

        // Kodak-amber monospace film markings at top and bottom rebates (adapted for light paper)
        val monoType = getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val filmInk = if (isDark) Color.rgb(238, 152, 68) else Color.rgb(126, 72, 24)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = monoType
            color = filmInk
            textSize = cardW * 0.030f
            letterSpacing = 0.08f
        }
        val topTextY = cardRect.top + cardH * 0.044f
        canvas.drawText("▶ 35A", apertureRect.left, topTextY, labelPaint)
        val rightNum = "36"
        canvas.drawText(rightNum, apertureRect.right - labelPaint.measureText(rightNum), topTextY, labelPaint)

        val bottomLabel = config.caption.ifBlank { "PORTRA 400 • 36A" }
        val chinRect = RectF(
            apertureRect.left,
            apertureRect.bottom + cardH * 0.01f,
            apertureRect.right,
            cardRect.bottom - cardH * 0.018f,
        )
        drawFrameCaption(
            context = context,
            canvas = canvas,
            rect = chinRect,
            text = bottomLabel,
            font = config.captionFont,
            color = filmInk,
            cardW = cardW * 0.72f,
        )
    }

    private fun drawMediumFormat6x6Card(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cardPath = Path().apply {
            addRoundRect(cardRect, cardW * 0.01f, cardW * 0.01f, Path.Direction.CW)
        }
        drawCardDropShadow(canvas, cardPath, cardW)
        fillDarkMatteCardStock(context, canvas, cardPath, cardRect)

        // Inner square aperture
        val sidePad = cardW * 0.085f
        val topPad = cardH * 0.078f
        val sqSide = min(cardW - sidePad * 2f, cardH - topPad - cardH * 0.145f)
        val apLeft = cardRect.centerX() - sqSide * 0.5f
        val apTop = cardRect.top + topPad
        val apertureRect = RectF(apLeft, apTop, apLeft + sqSide, apTop + sqSide)

        // Hasselblad 6x6 mask with classic twin V-notches punched out of the black gate into the photo edge
        val gatePath = Path().apply {
            addRect(apertureRect, Path.Direction.CW)
            val notchSize = sqSide * 0.018f
            val n1Y = apertureRect.top + sqSide * 0.16f
            val n2Y = apertureRect.top + sqSide * 0.30f
            // Tiny dark outward V notches extending left of aperture
            val notchPath = Path().apply {
                moveTo(apertureRect.left, n1Y - notchSize)
                lineTo(apertureRect.left - notchSize * 1.4f, n1Y)
                lineTo(apertureRect.left, n1Y + notchSize)
                close()
                moveTo(apertureRect.left, n2Y - notchSize)
                lineTo(apertureRect.left - notchSize * 1.4f, n2Y)
                lineTo(apertureRect.left, n2Y + notchSize)
                close()
            }
            op(notchPath, Path.Op.UNION)
        }

        canvas.save()
        canvas.clipPath(gatePath)
        drawCroppedPhotoInAperture(canvas, photo, apertureRect, config, cornerRadius = 0f, clipOverride = false)
        canvas.restore()

        val hairline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.002f)
            color = Color.argb(90, 255, 255, 255)
        }
        canvas.drawPath(gatePath, hairline)

        val chinText = config.caption.ifBlank { "120 FILM • 6×6 CM" }
        val chinRect = RectF(
            apertureRect.left,
            apertureRect.bottom + cardH * 0.016f,
            apertureRect.right,
            cardRect.bottom - cardH * 0.022f,
        )
        drawFrameCaption(
            context = context,
            canvas = canvas,
            rect = chinRect,
            text = chinText,
            font = config.captionFont,
            color = if (isCustomFrameDark(config, defaultDark = true)) Color.rgb(198, 200, 206) else Color.rgb(42, 40, 38),
            cardW = cardW * 0.72f,
        )
    }

    private fun drawPassePartoutCard(
        context: Context,
        canvas: Canvas,
        photo: Bitmap,
        cardRect: RectF,
        config: CreativeFrameConfig,
    ) {
        val cardW = cardRect.width()
        val cardH = cardRect.height()
        val cardPath = Path().apply {
            addRect(cardRect, Path.Direction.CW)
        }
        drawCardDropShadow(canvas, cardPath, cardW)
        fillLightPaperStock(
            context = context,
            canvas = canvas,
            path = cardPath,
            bounds = cardRect,
            tintColor = Color.argb(26, 250, 248, 242),
            brightenBoost = 0.08f,
        )

        val sidePad = cardW * 0.125f
        val topPad = cardH * 0.115f
        val bottomPad = cardH * 0.165f
        val apertureRect = RectF(
            cardRect.left + sidePad,
            cardRect.top + topPad,
            cardRect.right - sidePad,
            cardRect.bottom - bottomPad,
        )

        // Authentic 45-degree thick ivory beveled mat edge
        val bevel = cardW * 0.015f
        val outerBevel = RectF(
            apertureRect.left - bevel,
            apertureRect.top - bevel,
            apertureRect.right + bevel,
            apertureRect.bottom + bevel,
        )
        val topBevelPath = Path().apply {
            moveTo(outerBevel.left, outerBevel.top)
            lineTo(outerBevel.right, outerBevel.top)
            lineTo(apertureRect.right, apertureRect.top)
            lineTo(apertureRect.left, apertureRect.top)
            close()
        }
        val leftBevelPath = Path().apply {
            moveTo(outerBevel.left, outerBevel.top)
            lineTo(apertureRect.left, apertureRect.top)
            lineTo(apertureRect.left, apertureRect.bottom)
            lineTo(outerBevel.left, outerBevel.bottom)
            close()
        }
        val bottomBevelPath = Path().apply {
            moveTo(apertureRect.left, apertureRect.bottom)
            lineTo(apertureRect.right, apertureRect.bottom)
            lineTo(outerBevel.right, outerBevel.bottom)
            lineTo(outerBevel.left, outerBevel.bottom)
            close()
        }
        val rightBevelPath = Path().apply {
            moveTo(apertureRect.right, apertureRect.top)
            lineTo(outerBevel.right, outerBevel.top)
            lineTo(outerBevel.right, outerBevel.bottom)
            lineTo(apertureRect.right, apertureRect.bottom)
            close()
        }

        val isDark = isCustomFrameDark(config, defaultDark = false)
        val pShade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) Color.argb(120, 0, 0, 0) else Color.rgb(214, 208, 196) }
        val pMid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) Color.argb(90, 255, 255, 255) else Color.rgb(228, 223, 212) }
        val pLit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) Color.argb(135, 255, 255, 255) else Color.rgb(248, 245, 238) }
        canvas.drawPath(topBevelPath, pShade)
        canvas.drawPath(leftBevelPath, pMid)
        canvas.drawPath(bottomBevelPath, pLit)
        canvas.drawPath(rightBevelPath, pMid)

        drawCroppedPhotoInAperture(canvas, photo, apertureRect, config, cornerRadius = 0f)
        drawRecessedWindowBevel(canvas, apertureRect, cardW * 1.15f, isDarkCard = isDark)

        if (config.caption.isNotBlank()) {
            val chinRect = RectF(
                apertureRect.left,
                outerBevel.bottom + cardH * 0.015f,
                apertureRect.right,
                cardRect.bottom - cardH * 0.03f,
            )
            drawFrameCaption(
                context = context,
                canvas = canvas,
                rect = chinRect,
                text = config.caption,
                font = config.captionFont,
                color = if (isDark) Color.rgb(236, 232, 224) else Color.rgb(58, 56, 52),
                cardW = cardW * 0.72f,
            )
        }
    }

    internal fun drawCroppedPhotoInAperture(
        canvas: Canvas,
        photo: Bitmap,
        aperture: RectF,
        config: CreativeFrameConfig,
        cornerRadius: Float,
        clipOverride: Boolean = true,
    ) {
        val recorder = apertureRecorder.get()
        if (recorder != null) {
            val currentMatrix = Matrix()
            @Suppress("DEPRECATION")
            canvas.getMatrix(currentMatrix)
            recorder.add(
                LiveApertureSlot(
                    matrix = currentMatrix,
                    aperture = RectF(aperture),
                    cornerRadius = cornerRadius,
                    photo = photo,
                )
            )
            val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            if (clipOverride) {
                canvas.save()
                if (cornerRadius > 0.5f) {
                    val clipPath = Path().apply { addRoundRect(aperture, cornerRadius, cornerRadius, Path.Direction.CW) }
                    canvas.clipPath(clipPath)
                } else {
                    canvas.clipRect(aperture)
                }
                canvas.drawRect(aperture, clearPaint)
                activeContextRef.get()?.let { ctx ->
                    CreativeRetroFrameRenderer.drawAnalogDateStamp(ctx, canvas, aperture, config)
                }
                canvas.restore()
            } else {
                canvas.drawRect(aperture, clearPaint)
                activeContextRef.get()?.let { ctx ->
                    CreativeRetroFrameRenderer.drawAnalogDateStamp(ctx, canvas, aperture, config)
                }
            }
            return
        }

        if (clipOverride) {
            canvas.save()
            if (cornerRadius > 0.5f) {
                val clipPath = Path().apply { addRoundRect(aperture, cornerRadius, cornerRadius, Path.Direction.CW) }
                canvas.clipPath(clipPath)
            } else {
                canvas.clipRect(aperture)
            }
        }

        val apW = aperture.width().coerceAtLeast(1f)
        val apH = aperture.height().coerceAtLeast(1f)
        val srcW = photo.width.toFloat().coerceAtLeast(1f)
        val srcH = photo.height.toFloat().coerceAtLeast(1f)

        val baseCoverScale = max(apW / srcW, apH / srcH)
        val zoom = config.photoScale.coerceIn(0.65f, 4.0f)
        val finalScale = baseCoverScale * zoom
        val drawW = srcW * finalScale
        val drawH = srcH * finalScale
        val cx = aperture.centerX() + config.photoOffsetX.coerceIn(-1.2f, 1.2f) * apW * 0.55f
        val cy = aperture.centerY() + config.photoOffsetY.coerceIn(-1.2f, 1.2f) * apH * 0.55f
        val destRect = RectF(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)

        // Neutral matte backdrop inside aperture in case user zoomed < 1.0
        canvas.drawColor(Color.rgb(22, 22, 24))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = buildToneColorFilter(config.toneFilter)
        }
        canvas.drawBitmap(photo, null, destRect, paint)
        activeContextRef.get()?.let { ctx ->
            CreativeRetroFrameRenderer.drawAnalogDateStamp(ctx, canvas, aperture, config)
        }

        if (clipOverride) {
            canvas.restore()
        }
    }

    private fun buildToneColorFilter(tone: FrameToneFilter): ColorMatrixColorFilter? {
        return when (tone) {
            FrameToneFilter.NONE -> null
            FrameToneFilter.WARM_PRINT -> {
                val cm = ColorMatrix(
                    floatArrayOf(
                        1.06f, 0.03f, -0.01f, 0f, 6f,
                        0.01f, 1.01f, 0f, 0f, 3f,
                        0f, 0f, 0.89f, 0f, 4f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                ColorMatrixColorFilter(cm)
            }
            FrameToneFilter.KODAK_GOLD -> {
                val sat = ColorMatrix().apply { setSaturation(1.18f) }
                val warm = ColorMatrix(
                    floatArrayOf(
                        1.09f, 0.04f, -0.02f, 0f, 5f,
                        0.01f, 1.03f, 0f, 0f, 4f,
                        -0.02f, 0f, 0.90f, 0f, -2f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                sat.postConcat(warm)
                ColorMatrixColorFilter(sat)
            }
            FrameToneFilter.CINEMA_TEAL -> {
                val sat = ColorMatrix().apply { setSaturation(1.06f) }
                val cine = ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f, 0.03f, 0f, -4f,
                        0f, 1.02f, 0.02f, 0f, 2f,
                        0.02f, 0.04f, 1.08f, 0f, 6f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                sat.postConcat(cine)
                ColorMatrixColorFilter(sat)
            }
            FrameToneFilter.FADED_RETRO -> {
                val sat = ColorMatrix().apply { setSaturation(0.76f) }
                val fade = ColorMatrix(
                    floatArrayOf(
                        0.92f, 0.03f, 0f, 0f, 20f,
                        0.02f, 0.90f, 0.02f, 0f, 16f,
                        0f, 0.03f, 0.84f, 0f, 24f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                sat.postConcat(fade)
                ColorMatrixColorFilter(sat)
            }
            FrameToneFilter.SILVER_BW -> {
                val bw = ColorMatrix().apply { setSaturation(0f) }
                val silver = ColorMatrix(
                    floatArrayOf(
                        1.14f, 0f, 0f, 0f, -14f,
                        0f, 1.14f, 0f, 0f, -14f,
                        0f, 0f, 1.11f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                bw.postConcat(silver)
                ColorMatrixColorFilter(bw)
            }
        }
    }

    internal fun drawRecessedWindowBevel(
        canvas: Canvas,
        aperture: RectF,
        cardW: Float,
        isDarkCard: Boolean,
    ) {
        val shadowDepth = cardW * 0.015f
        val topShadow = Paint().apply {
            shader = LinearGradient(
                0f, aperture.top, 0f, aperture.top + shadowDepth,
                Color.argb(if (isDarkCard) 125 else 88, 0, 0, 0),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(aperture.left, aperture.top, aperture.right, aperture.top + shadowDepth, topShadow)

        val leftShadow = Paint().apply {
            shader = LinearGradient(
                aperture.left, 0f, aperture.left + shadowDepth * 0.8f, 0f,
                Color.argb(if (isDarkCard) 95 else 64, 0, 0, 0),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(aperture.left, aperture.top, aperture.left + shadowDepth * 0.8f, aperture.bottom, leftShadow)

        val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cardW * 0.0022f)
            color = if (isDarkCard) Color.argb(75, 255, 255, 255) else Color.argb(54, 0, 0, 0)
        }
        canvas.drawRect(aperture, innerRim)
    }

    internal fun drawCardDropShadow(
        canvas: Canvas,
        cardPath: Path,
        cardW: Float,
    ) {
        val intensity = (activeShadowIntensity.get() ?: 1f).coerceIn(0f, 1.8f)
        if (intensity <= 0.02f) return
        val blur = (cardW * 0.036f * (0.55f + 0.45f * intensity)).coerceIn(2f, 92f)
        val offsetY = cardW * 0.018f * (0.35f + 0.65f * intensity)
        val offsetX = cardW * 0.007f * (0.35f + 0.65f * intensity)

        canvas.save()
        canvas.translate(offsetX, offsetY)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((148f * intensity).roundToInt().coerceIn(0, 238), 0, 0, 0)
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(cardPath, shadowPaint)
        canvas.restore()

        // Tighter contact shadow directly under card rim
        canvas.save()
        canvas.translate(offsetX * 0.35f, offsetY * 0.35f)
        val contactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((85f * intensity).roundToInt().coerceIn(0, 175), 0, 0, 0)
            maskFilter = BlurMaskFilter((blur * 0.30f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(cardPath, contactPaint)
        canvas.restore()
    }

    private fun fillCustomMaterialStock(
        context: Context,
        canvas: Canvas,
        path: Path,
        bounds: RectF,
        material: FramePaperMaterial,
        customArgb: Int?,
        defaultDark: Boolean,
    ): Boolean {
        if (material == FramePaperMaterial.DEFAULT && customArgb == null) return false

        fun drawTiledTexture(resId: Int, alpha: Int, minScale: Float = 0.35f) {
            val tex = getScaledTextureBitmap(context, resId, 1024) ?: return
            val scale = max(bounds.width() / tex.width.toFloat(), bounds.height() / tex.height.toFloat()).coerceAtLeast(minScale)
            val shader = BitmapShader(tex, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale) })
            canvas.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    this.shader = shader
                    this.alpha = alpha
                },
            )
        }

        when (material) {
            FramePaperMaterial.COTTON -> {
                if (customArgb != null) {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = customArgb })
                    drawTiledTexture(R.drawable.img_frame_polaroid_paper_1797603798686, alpha = 52)
                } else {
                    drawTiledTexture(R.drawable.img_frame_polaroid_paper_1797603798686, alpha = 255)
                }
            }
            FramePaperMaterial.LINEN -> {
                if (customArgb != null) {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = customArgb })
                    drawTiledTexture(R.drawable.img_frame_linen_slate_1797603819257, alpha = 78)
                } else {
                    drawTiledTexture(R.drawable.img_frame_linen_slate_1797603819257, alpha = 255)
                }
            }
            FramePaperMaterial.KRAFT -> {
                if (customArgb != null) {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = customArgb })
                    drawTiledTexture(R.drawable.img_frame_kraft_desk_1797603798927, alpha = 92)
                } else {
                    drawTiledTexture(R.drawable.img_frame_kraft_desk_1797603798927, alpha = 255)
                }
            }
            FramePaperMaterial.MARBLE -> {
                if (customArgb != null) {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = customArgb })
                    drawTiledTexture(R.drawable.bg_carrara_marble_1797937623106, alpha = 92)
                } else {
                    drawTiledTexture(R.drawable.bg_carrara_marble_1797937623106, alpha = 255)
                }
            }
            FramePaperMaterial.VELVET -> {
                if (customArgb != null) {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = customArgb })
                    drawTiledTexture(R.drawable.bg_emerald_velvet_1797937625113, alpha = 78)
                } else {
                    drawTiledTexture(R.drawable.bg_emerald_velvet_1797937625113, alpha = 255)
                }
            }
            FramePaperMaterial.GOLD_FOIL -> {
                val foilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        bounds.left,
                        bounds.top,
                        bounds.right,
                        bounds.bottom,
                        intArrayOf(
                            Color.rgb(174, 130, 52),
                            Color.rgb(242, 218, 146),
                            Color.rgb(198, 152, 68),
                            Color.rgb(250, 236, 184),
                            Color.rgb(164, 120, 44),
                        ),
                        floatArrayOf(0f, 0.28f, 0.52f, 0.76f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawPath(path, foilPaint)
                drawTiledTexture(R.drawable.img_frame_polaroid_paper_1797603798686, alpha = 30)
                if (customArgb != null) {
                    canvas.drawPath(
                        path,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(
                                102,
                                Color.red(customArgb),
                                Color.green(customArgb),
                                Color.blue(customArgb),
                            )
                        },
                    )
                }
            }
            FramePaperMaterial.SMOOTH -> {
                val baseColor = customArgb ?: if (defaultDark) Color.rgb(28, 29, 34) else Color.rgb(247, 245, 240)
                canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = baseColor })
                canvas.drawPath(
                    path,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            bounds.left,
                            bounds.top,
                            bounds.left,
                            bounds.bottom,
                            intArrayOf(Color.argb(18, 255, 255, 255), Color.TRANSPARENT, Color.argb(14, 0, 0, 0)),
                            floatArrayOf(0f, 0.5f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    },
                )
            }
            FramePaperMaterial.DEFAULT -> {
                if (customArgb != null) {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = customArgb })
                    val fallbackRes = if (defaultDark) {
                        R.drawable.img_frame_linen_slate_1797603819257
                    } else {
                        R.drawable.img_frame_polaroid_paper_1797603798686
                    }
                    drawTiledTexture(fallbackRes, alpha = if (defaultDark) 38 else 46)
                }
            }
        }
        return true
    }

    internal fun fillLightPaperStock(
        context: Context,
        canvas: Canvas,
        path: Path,
        bounds: RectF,
        tintColor: Int,
        brightenBoost: Float,
    ) {
        val customArgb = activeFrameColorArgb.get()
        val material = activeFrameMaterial.get() ?: FramePaperMaterial.DEFAULT
        if (fillCustomMaterialStock(context, canvas, path, bounds, material, customArgb, defaultDark = false)) {
            return
        }
        val tex = getScaledTextureBitmap(context, R.drawable.img_frame_polaroid_paper_1797603798686, 1024)
        if (tex != null) {
            val scale = max(bounds.width() / tex.width.toFloat(), bounds.height() / tex.height.toFloat()).coerceAtLeast(0.4f)
            val shader = BitmapShader(tex, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale) })
            val cm = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, brightenBoost * 255f,
                    0f, 1f, 0f, 0f, brightenBoost * 255f,
                    0f, 0f, 1f, 0f, brightenBoost * 255f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
                colorFilter = ColorMatrixColorFilter(cm)
            }
            canvas.drawPath(path, p)
            if (Color.alpha(tintColor) > 0) {
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tintColor }
                canvas.drawPath(path, tintPaint)
            }
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 243, 237) }
            canvas.drawPath(path, p)
        }
    }

    private fun fillKraftPaperShape(
        context: Context,
        canvas: Canvas,
        path: Path,
        bounds: RectF,
    ) {
        val customArgb = activeFrameColorArgb.get()
        val material = activeFrameMaterial.get() ?: FramePaperMaterial.DEFAULT
        if (fillCustomMaterialStock(context, canvas, path, bounds, material, customArgb, defaultDark = false)) {
            return
        }
        val tex = getScaledTextureBitmap(context, R.drawable.img_frame_kraft_desk_1797603798927, 1024)
        if (tex != null) {
            val scale = max(bounds.width() / tex.width.toFloat(), bounds.height() / tex.height.toFloat()).coerceAtLeast(0.4f)
            val shader = BitmapShader(tex, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale) })
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
            }
            canvas.drawPath(path, p)
        } else {
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(184, 146, 102) })
        }
    }

    internal fun fillDarkMatteCardStock(
        context: Context,
        canvas: Canvas,
        path: Path,
        bounds: RectF,
    ) {
        val customArgb = activeFrameColorArgb.get()
        val material = activeFrameMaterial.get() ?: FramePaperMaterial.DEFAULT
        if (fillCustomMaterialStock(context, canvas, path, bounds, material, customArgb, defaultDark = true)) {
            return
        }
        val tex = getScaledTextureBitmap(context, R.drawable.img_frame_linen_slate_1797603819257, 1024)
        if (tex != null) {
            val scale = max(bounds.width() / tex.width.toFloat(), bounds.height() / tex.height.toFloat()).coerceAtLeast(0.35f)
            val shader = BitmapShader(tex, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale) })
            val cm = ColorMatrix(
                floatArrayOf(
                    0.52f, 0f, 0f, 0f, 8f,
                    0f, 0.52f, 0f, 0f, 8f,
                    0f, 0f, 0.54f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
                colorFilter = ColorMatrixColorFilter(cm)
            }
            canvas.drawPath(path, p)
        } else {
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 25, 29) })
        }
    }

    internal fun drawMaskingTapeStrip(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        length: Float,
        thickness: Float,
        angleDeg: Float,
        tintColor: Int,
        seed: Int,
    ) {
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(angleDeg)

        val halfL = length * 0.5f
        val halfT = thickness * 0.5f
        val teeth = 7
        val path = Path().apply {
            moveTo(-halfL, -halfT)
            lineTo(halfL, -halfT)
            // Serrated right cut
            for (i in 0..teeth) {
                val frac = i.toFloat() / teeth.toFloat()
                val y = -halfT + frac * thickness
                val toothX = halfL + (if (i % 2 == 0) thickness * 0.14f else -thickness * 0.06f)
                lineTo(toothX, y)
            }
            lineTo(-halfL, halfT)
            // Serrated left cut
            for (i in teeth downTo 0) {
                val frac = i.toFloat() / teeth.toFloat()
                val y = -halfT + frac * thickness
                val n = hashNoise(seed + i * 13) * 0.5f
                val toothX = -halfL + (if (i % 2 == 0) -thickness * 0.14f else thickness * 0.05f) + n * thickness * 0.04f
                lineTo(toothX, y)
            }
            close()
        }

        // Faint tape shadow
        canvas.save()
        canvas.translate(thickness * 0.06f, thickness * 0.10f)
        val tapeShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(56, 0, 0, 0)
            maskFilter = BlurMaskFilter((thickness * 0.18f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, tapeShadow)
        canvas.restore()

        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tintColor
        }
        canvas.drawPath(path, tapePaint)

        // Subtle paper fiber sheen across tape
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -halfL, -halfT, halfL, halfT,
                intArrayOf(
                    Color.argb(38, 255, 255, 255),
                    Color.argb(8, 255, 255, 255),
                    Color.argb(32, 255, 255, 255),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(path, sheenPaint)
        canvas.restore()
    }

    private fun drawTornDeckleRim(
        canvas: Canvas,
        rect: RectF,
        amplitudePx: Float,
        seed: Int,
        rimColor: Int,
        cardW: Float,
    ) {
        val inset = (cardW * 0.005f).coerceAtLeast(1f)
        val innerRect = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        val rimPath = buildTornRectPath(innerRect, amplitudePx * 0.92f, seed + 17)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (cardW * 0.007f).coerceAtLeast(1.2f)
            color = rimColor
        }
        canvas.drawPath(rimPath, rimPaint)
    }

    private fun buildTornRectPath(
        rect: RectF,
        amplitudePx: Float,
        seed: Int,
    ): Path {
        val path = Path()
        val step = max(3f, min(rect.width(), rect.height()) / 44f)

        fun tornOffset(idx: Int, localSeed: Int, along: Float): Float {
            val wave = sin(along * 0.16f + localSeed) * 0.42f + cos(along * 0.37f + localSeed * 0.5f) * 0.25f
            val jag = hashNoise(idx * 37 + localSeed * 101) * 0.65f
            return (wave + jag) * amplitudePx
        }

        // Start top-left
        path.moveTo(rect.left, rect.top)

        // Top edge (left -> right)
        val topSteps = max(8, (rect.width() / step).roundToInt())
        for (i in 1..topSteps) {
            val t = i.toFloat() / topSteps.toFloat()
            val x = rect.left + t * rect.width()
            val y = rect.top + tornOffset(i, seed + 1, x)
            path.lineTo(x, y)
        }

        // Right edge (top -> bottom)
        val rightSteps = max(8, (rect.height() / step).roundToInt())
        for (i in 1..rightSteps) {
            val t = i.toFloat() / rightSteps.toFloat()
            val y = rect.top + t * rect.height()
            val x = rect.right + tornOffset(i, seed + 2, y)
            path.lineTo(x, y)
        }

        // Bottom edge (right -> left)
        for (i in 1..topSteps) {
            val t = i.toFloat() / topSteps.toFloat()
            val x = rect.right - t * rect.width()
            val y = rect.bottom + tornOffset(i, seed + 3, x)
            path.lineTo(x, y)
        }

        // Left edge (bottom -> top)
        for (i in 1..rightSteps) {
            val t = i.toFloat() / rightSteps.toFloat()
            val y = rect.bottom - t * rect.height()
            val x = rect.left + tornOffset(i, seed + 4, y)
            path.lineTo(x, y)
        }

        path.close()
        return path
    }

    internal fun drawFrameCaption(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        text: String,
        font: FrameCaptionFont,
        color: Int,
        cardW: Float,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || rect.width() <= 8f || rect.height() <= 8f) return

        val fallback = when (font.group) {
            "Typewriter" -> Typeface.MONOSPACE
            else -> Typeface.SERIF
        }
        val typeface = getFontTypeface(context, font.fontResId, fallback)
        val baseSize = cardW * font.sizeScale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.color = color
            this.textAlign = Paint.Align.CENTER
            this.textSize = baseSize.coerceAtLeast(10f)
            if (font.letterSpacingEm > 0f) {
                letterSpacing = font.letterSpacingEm
            }
        }
        val maxTextW = rect.width() * 0.92f
        val measured = paint.measureText(trimmed)
        if (measured > maxTextW && measured > 1f) {
            paint.textSize = (paint.textSize * (maxTextW / measured)).coerceAtLeast(8f)
        }
        val fm = paint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(trimmed, rect.centerX(), baseline, paint)
    }

    private fun drawBotanicalSprig(
        canvas: Canvas,
        cardRect: RectF,
        cardW: Float,
    ) {
        val anchorX = cardRect.left + cardW * 0.06f
        val anchorY = cardRect.top + cardW * 0.07f
        val stemLen = cardW * 0.34f

        canvas.save()
        canvas.translate(anchorX, anchorY)
        canvas.rotate(-34f)

        val sprigPath = Path().apply {
            // Central curved stem extending out beyond top-left corner
            moveTo(stemLen * 0.14f, stemLen * 0.12f)
            quadTo(-stemLen * 0.25f, -stemLen * 0.22f, -stemLen * 0.78f, -stemLen * 0.42f)
        }

        // Leaf cluster along the sprig
        val leafOffsets = listOf(
            Triple(-stemLen * 0.24f, -stemLen * 0.13f, -48f),
            Triple(-stemLen * 0.22f, -stemLen * 0.10f, 22f),
            Triple(-stemLen * 0.45f, -stemLen * 0.24f, -54f),
            Triple(-stemLen * 0.42f, -stemLen * 0.22f, 18f),
            Triple(-stemLen * 0.64f, -stemLen * 0.34f, -45f),
            Triple(-stemLen * 0.62f, -stemLen * 0.32f, 16f),
            Triple(-stemLen * 0.80f, -stemLen * 0.43f, -15f),
        )
        val leavesPath = Path()
        val leafLen = cardW * 0.075f
        val leafWid = cardW * 0.025f
        leafOffsets.forEach { (lx, ly, ang) ->
            val single = Path().apply {
                moveTo(0f, 0f)
                quadTo(-leafLen * 0.45f, -leafWid, -leafLen, 0f)
                quadTo(-leafLen * 0.45f, leafWid, 0f, 0f)
                close()
            }
            val m = Matrix().apply {
                postRotate(ang)
                postTranslate(lx, ly)
            }
            single.transform(m)
            leavesPath.addPath(single)
        }

        // Soft cast shadow on surface beneath twig
        canvas.save()
        canvas.translate(cardW * 0.008f, cardW * 0.012f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 0, 0, 0)
            maskFilter = BlurMaskFilter((cardW * 0.015f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(leavesPath, shadowPaint)
        canvas.restore()

        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (cardW * 0.007f).coerceAtLeast(1.5f)
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(92, 102, 72)
        }
        canvas.drawPath(sprigPath, stemPaint)

        val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, -stemLen * 0.8f, -stemLen * 0.4f,
                Color.rgb(92, 114, 72),
                Color.rgb(138, 152, 106),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(leavesPath, leafPaint)
        canvas.restore()
    }

    private fun drawWaxSeal(
        canvas: Canvas,
        cardRect: RectF,
        cardW: Float,
    ) {
        val radius = cardW * 0.078f
        val cx = cardRect.right - cardW * 0.135f
        val cy = cardRect.bottom - cardW * 0.125f

        val blobPath = Path().apply {
            val steps = 42
            for (i in 0..steps) {
                val a = (i / steps.toFloat()) * (2f * PI.toFloat())
                val wobble = 1f + 0.085f * sin(a * 5f + 0.6f) + 0.055f * cos(a * 7f) + hashNoise(i * 19 + 409) * 0.03f
                val r = radius * wobble
                val px = cx + cos(a) * r
                val py = cy + sin(a) * r
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        // Drop shadow under wax height
        canvas.save()
        canvas.translate(radius * 0.09f, radius * 0.12f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 0, 0, 0)
            maskFilter = BlurMaskFilter((radius * 0.24f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(blobPath, shadow)
        canvas.restore()

        val waxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - radius * 0.25f,
                cy - radius * 0.25f,
                radius * 1.2f,
                intArrayOf(
                    Color.rgb(174, 46, 56),
                    Color.rgb(126, 22, 32),
                    Color.rgb(84, 12, 20),
                ),
                floatArrayOf(0f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(blobPath, waxPaint)

        // Embossed inner stamp groove + subtle gold-leaf rim
        val innerR = radius * 0.66f
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.09f).coerceAtLeast(1.4f)
            color = Color.argb(130, 52, 8, 12)
        }
        canvas.drawCircle(cx, cy, innerR, groovePaint)

        val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.045f).coerceAtLeast(1f)
            color = Color.argb(95, 245, 208, 148)
        }
        canvas.drawCircle(cx - radius * 0.02f, cy - radius * 0.02f, innerR * 0.94f, highlightPaint)

        // Center star / emblem line-mark
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.06f).coerceAtLeast(1.2f)
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(128, 242, 200, 140)
        }
        val arm = innerR * 0.42f
        canvas.drawLine(cx - arm, cy, cx + arm, cy, starPaint)
        canvas.drawLine(cx, cy - arm, cx, cy + arm, starPaint)
        canvas.drawLine(cx - arm * 0.68f, cy - arm * 0.68f, cx + arm * 0.68f, cy + arm * 0.68f, starPaint)
        canvas.drawLine(cx - arm * 0.68f, cy + arm * 0.68f, cx + arm * 0.68f, cy - arm * 0.68f, starPaint)
    }

    private fun drawPostageStamp(
        context: Context,
        canvas: Canvas,
        cardRect: RectF,
        cardW: Float,
    ) {
        val stW = cardW * 0.165f
        val stH = stW * 1.22f
        val cx = cardRect.right - cardW * 0.125f
        val cy = cardRect.top + cardW * 0.145f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(6.5f)

        val rect = RectF(-stW * 0.5f, -stH * 0.5f, stW * 0.5f, stH * 0.5f)
        val perfPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(rect, Path.Direction.CW)
            val notchR = stW * 0.044f
            val hCount = 8
            val vCount = 10
            for (i in 0..hCount) {
                val px = rect.left + (i / hCount.toFloat()) * stW
                addCircle(px, rect.top, notchR, Path.Direction.CW)
                addCircle(px, rect.bottom, notchR, Path.Direction.CW)
            }
            for (i in 1 until vCount) {
                val py = rect.top + (i / vCount.toFloat()) * stH
                addCircle(rect.left, py, notchR, Path.Direction.CW)
                addCircle(rect.right, py, notchR, Path.Direction.CW)
            }
        }

        // Stamp drop shadow
        canvas.save()
        canvas.translate(stW * 0.03f, stW * 0.045f)
        canvas.drawPath(
            perfPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(66, 0, 0, 0)
                maskFilter = BlurMaskFilter((stW * 0.06f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
            },
        )
        canvas.restore()

        // Vintage cream stamp paper
        canvas.drawPath(perfPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 240, 226) })

        val inner = RectF(
            rect.left + stW * 0.12f,
            rect.top + stW * 0.12f,
            rect.right - stW * 0.12f,
            rect.bottom - stH * 0.24f,
        )
        val artPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.left, inner.bottom,
                intArrayOf(Color.rgb(74, 132, 168), Color.rgb(228, 174, 128), Color.rgb(174, 98, 72)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(inner, artPaint)
        canvas.drawCircle(inner.centerX(), inner.top + inner.height() * 0.58f, inner.width() * 0.17f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 255, 242, 210) })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
            color = Color.rgb(58, 52, 46)
            textAlign = Paint.Align.CENTER
            textSize = (stW * 0.145f).coerceAtLeast(5f)
        }
        canvas.drawText("POST • '26", rect.centerX(), rect.bottom - stH * 0.08f, labelPaint)

        // Postmark circular ink cancellation overlapping bottom-left corner
        val pmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (stW * 0.016f).coerceAtLeast(1f)
            color = Color.argb(105, 34, 34, 38)
        }
        canvas.drawCircle(rect.left + stW * 0.12f, rect.bottom - stH * 0.15f, stW * 0.34f, pmPaint)
        canvas.drawCircle(rect.left + stW * 0.12f, rect.bottom - stH * 0.15f, stW * 0.25f, pmPaint)

        canvas.restore()
    }

    private fun drawCreativeSceneEffect(
        canvas: Canvas,
        wF: Float,
        hF: Float,
        effect: FrameCreativeEffect,
    ) {
        val maxDim = max(wF, hF)
        when (effect) {
            FrameCreativeEffect.NONE -> Unit
            FrameCreativeEffect.LEAF_SHADOW -> {
                // Soft blurred dappled tree/palm branch gobo shadows sweeping from top-left & bottom-right
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(54, 10, 14, 22)
                    maskFilter = BlurMaskFilter((maxDim * 0.022f).coerceAtLeast(4f), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.save()
                val goboPath = Path()
                val branchOrigins = listOf(
                    Triple(wF * 0.05f, hF * 0.10f, 34f),
                    Triple(wF * 0.85f, hF * 0.78f, -142f),
                )
                branchOrigins.forEach { (ox, oy, baseAngle) ->
                    for (k in 0..5) {
                        val frac = k / 5f
                        val cx = ox + cos(Math.toRadians(baseAngle.toDouble())).toFloat() * maxDim * (0.08f + frac * 0.42f)
                        val cy = oy + sin(Math.toRadians(baseAngle.toDouble())).toFloat() * maxDim * (0.08f + frac * 0.42f)
                        val frondLen = maxDim * (0.24f - frac * 0.03f)
                        val frondWid = maxDim * 0.034f
                        listOf(-32f, 28f).forEach { sideAng ->
                            val frond = Path().apply {
                                moveTo(0f, 0f)
                                quadTo(frondLen * 0.45f, -frondWid, frondLen, 0f)
                                quadTo(frondLen * 0.45f, frondWid, 0f, 0f)
                                close()
                            }
                            val m = Matrix().apply {
                                postRotate(baseAngle + sideAng + (k % 2) * 8f)
                                postTranslate(cx, cy)
                            }
                            frond.transform(m)
                            goboPath.addPath(frond)
                        }
                    }
                }
                canvas.drawPath(goboPath, shadowPaint)
                canvas.restore()
            }

            FrameCreativeEffect.SUN_FLARE -> {
                // Golden-hour warm sunlit corner glow + subtle angled sunlight beam
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wF * 0.90f,
                        hF * 0.10f,
                        maxDim * 0.88f,
                        intArrayOf(
                            Color.argb(122, 255, 232, 178),
                            Color.argb(66, 255, 198, 118),
                            Color.argb(14, 255, 172, 92),
                            Color.TRANSPARENT,
                        ),
                        floatArrayOf(0f, 0.30f, 0.65f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, glow)

                // Soft diagonal flare streak across upper scene
                val beam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        wF, 0f, wF * 0.25f, hF * 0.72f,
                        intArrayOf(
                            Color.argb(46, 255, 238, 196),
                            Color.argb(18, 255, 210, 148),
                            Color.TRANSPARENT,
                        ),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, beam)
            }

            FrameCreativeEffect.LIGHT_LEAK -> {
                // Warm 35mm analog orange-amber film light leak on left edge + crimson whisper
                val orangeLeak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, hF * 0.3f, wF * 0.56f, hF * 0.7f,
                        intArrayOf(
                            Color.argb(136, 255, 98, 38),
                            Color.argb(82, 255, 148, 52),
                            Color.argb(18, 248, 68, 92),
                            Color.TRANSPARENT,
                        ),
                        floatArrayOf(0f, 0.26f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, orangeLeak)

                val rightKiss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wF * 0.96f,
                        hF * 0.88f,
                        maxDim * 0.46f,
                        intArrayOf(
                            Color.argb(88, 255, 118, 56),
                            Color.TRANSPARENT,
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, wF, hF, rightKiss)
            }

            FrameCreativeEffect.GOLDEN_BOKEH -> {
                // Floating dreamy sunlit bokeh spheres placed gracefully around margins
                val bokehPoints = listOf(
                    Triple(0.11f, 0.14f, 0.055f),
                    Triple(0.22f, 0.08f, 0.032f),
                    Triple(0.88f, 0.16f, 0.068f),
                    Triple(0.80f, 0.26f, 0.028f),
                    Triple(0.14f, 0.84f, 0.062f),
                    Triple(0.28f, 0.91f, 0.036f),
                    Triple(0.89f, 0.80f, 0.050f),
                    Triple(0.75f, 0.90f, 0.030f),
                    Triple(0.06f, 0.48f, 0.040f),
                    Triple(0.94f, 0.52f, 0.038f),
                )
                bokehPoints.forEachIndexed { idx, (fx, fy, fr) ->
                    val bx = wF * fx
                    val by = hF * fy
                    val br = maxDim * fr
                    val warmth = if (idx % 2 == 0) Color.rgb(255, 224, 152) else Color.rgb(255, 244, 210)
                    val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            bx, by, br,
                            intArrayOf(
                                Color.argb(46, Color.red(warmth), Color.green(warmth), Color.blue(warmth)),
                                Color.argb(74, Color.red(warmth), Color.green(warmth), Color.blue(warmth)),
                                Color.argb(0, Color.red(warmth), Color.green(warmth), Color.blue(warmth)),
                            ),
                            floatArrayOf(0f, 0.82f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawCircle(bx, by, br, orbPaint)
                }
            }

            FrameCreativeEffect.ANALOG_DUST -> {
                // Vintage optical specks, fibers, and hairlines
                val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                }
                for (i in 0 until 65) {
                    val nx = (hashNoise(i * 41 + 19) * 0.5f + 0.5f) * wF
                    val ny = (hashNoise(i * 83 + 53) * 0.5f + 0.5f) * hF
                    val r = (maxDim * (0.0008f + (i % 3) * 0.0006f)).coerceAtLeast(0.8f)
                    val lightDust = i % 4 != 0
                    speckPaint.color = if (lightDust) {
                        Color.argb(92 + (i % 40), 255, 248, 236)
                    } else {
                        Color.argb(65, 24, 22, 20)
                    }
                    canvas.drawCircle(nx, ny, r, speckPaint)
                }
                val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (maxDim * 0.0010f).coerceAtLeast(0.9f)
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(72, 255, 245, 230)
                }
                for (s in 0 until 7) {
                    val sx = (hashNoise(s * 97 + 13) * 0.45f + 0.5f) * wF
                    val sy = (hashNoise(s * 59 + 71) * 0.45f + 0.5f) * hF
                    val len = maxDim * (0.025f + (s % 3) * 0.014f)
                    val ang = hashNoise(s * 31) * 3.14f
                    val ex = sx + cos(ang) * len
                    val ey = sy + sin(ang) * len
                    canvas.drawLine(sx, sy, ex, ey, hairPaint)
                }
            }
        }
    }

    private fun hashNoise(n: Int): Float {
        var x = n xor (n shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        return ((x and 0xFFFF) / 32767.5f) - 1f
    }

    internal fun getFontTypeface(context: Context, resId: Int, fallback: Typeface): Typeface {
        fontCache[resId]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: fallback
        fontCache[resId] = loaded
        return loaded
    }

    private fun getScaledTextureBitmap(context: Context, resId: Int, maxDim: Int): Bitmap? {
        textureCache[resId]?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val decoded = runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            var sample = 1
            while ((opts.outWidth / sample > maxDim * 2) || (opts.outHeight / sample > maxDim * 2)) {
                sample *= 2
            }
            val realOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, realOpts)
        }.getOrNull() ?: return null
        textureCache[resId] = decoded
        return decoded
    }

    private fun buildFastBlurredBackdrop(src: Bitmap, outW: Int, outH: Int): Bitmap {
        val smallW = (outW / 18).coerceIn(36, 96)
        val smallH = (outH / 18).coerceIn(36, 96)
        val small = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        val c = Canvas(small)

        val scale = max(smallW.toFloat() / src.width.toFloat(), smallH.toFloat() / src.height.toFloat())
        val dw = src.width * scale
        val dh = src.height * scale
        val dx = (smallW - dw) * 0.5f
        val dy = (smallH - dh) * 0.5f
        c.drawBitmap(src, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))

        // Fast 2-pass separable box blur at tiny resolution produces creamy atmospheric bokeh backdrop
        val pixels = IntArray(smallW * smallH)
        val temp = IntArray(smallW * smallH)
        small.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        val radius = 5
        val inv = 1f / (radius * 2 + 1)
        for (pass in 0 until 2) {
            for (y in 0 until smallH) {
                val row = y * smallW
                for (x in 0 until smallW) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    for (k in -radius..radius) {
                        val sx = (x + k).coerceIn(0, smallW - 1)
                        val px = pixels[row + sx]
                        rSum += (px ushr 16) and 0xFF
                        gSum += (px ushr 8) and 0xFF
                        bSum += px and 0xFF
                    }
                    temp[row + x] = Color.rgb(
                        (rSum * inv).roundToInt(),
                        (gSum * inv).roundToInt(),
                        (bSum * inv).roundToInt(),
                    )
                }
            }
            for (y in 0 until smallH) {
                val row = y * smallW
                for (x in 0 until smallW) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    for (k in -radius..radius) {
                        val sy = (y + k).coerceIn(0, smallH - 1)
                        val px = temp[sy * smallW + x]
                        rSum += (px ushr 16) and 0xFF
                        gSum += (px ushr 8) and 0xFF
                        bSum += px and 0xFF
                    }
                    pixels[row + x] = Color.rgb(
                        (rSum * inv).roundToInt(),
                        (gSum * inv).roundToInt(),
                        (bSum * inv).roundToInt(),
                    )
                }
            }
        }
        small.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        return small
    }
}
