package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Renders photorealistic, tactile analog stickers (translucent patterned washi tape,
 * tubular chrome paperclip, lathe-turned brass tack, sculpted sealing wax with gold crest,
 * true perforated vintage postage stamp, faceted gold-foil star, glossy domed enamel heart,
 * embossed Dymo vinyl label, cotton archival note label, and distressed rubber-ink custom ticket)
 * onto either a single frame or a multi-slide carousel panorama.
 */
object CreativeStickerRenderer {

    @Volatile
    private var cachedPaperGrain: Bitmap? = null

    @Volatile
    private var cachedInkSpeckle: Bitmap? = null

    private val previewCache = mutableMapOf<Pair<FrameStickerKind, Int>, Bitmap>()
    private val photoStickerCache = ConcurrentHashMap<Int, Bitmap>()
    private val photoShadowCache = ConcurrentHashMap<Int, Bitmap>()

    /**
     * Pre-rendered unrotated software bitmap sprite of a sticker so the live editor overlay
     * can drag, scale, and rotate stickers at 120fps with true BlurMaskFilter shadows on all APIs.
     */
    class LiveStickerSprite(
        val bitmap: Bitmap,
        /** Base unit `s` used when drawing the sticker into [bitmap]. */
        val baseS: Float,
    )

    private val liveSpriteCache = mutableMapOf<Pair<FrameStickerKind, String>, LiveStickerSprite>()

    fun getLiveStickerSprite(
        context: Context,
        kind: FrameStickerKind,
        customText: String,
    ): LiveStickerSprite {
        val labelKey = if (kind == FrameStickerKind.CUSTOM_STAMP) {
            customText.ifBlank { FrameSticker.DEFAULT_CUSTOM_TEXT }
        } else {
            ""
        }
        val key = kind to labelKey
        synchronized(liveSpriteCache) {
            liveSpriteCache[key]?.let { if (!it.bitmap.isRecycled) return it }
            if (liveSpriteCache.size > 24) {
                val oldestKey = liveSpriteCache.keys.firstOrNull()
                if (oldestKey != null && oldestKey != key) {
                    liveSpriteCache.remove(oldestKey)
                }
            }
        }

        val refS = 112f
        val half = getLocalHalfSize(kind, refS, labelKey)
        val shadowMargin = 38f
        val bmpW = ((half.x + shadowMargin) * 2f).toInt().coerceIn(96, 640)
        val bmpH = ((half.y + shadowMargin) * 2f).toInt().coerceIn(96, 360)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.translate(bmpW * 0.5f, bmpH * 0.5f)
        drawSingleSticker(
            context = context,
            canvas = canvas,
            kind = kind,
            s = refS,
            seed = kind.ordinal * 137 + 41,
            customText = labelKey,
        )
        canvas.restore()

        val sprite = LiveStickerSprite(bitmap = bmp, baseS = refS)
        synchronized(liveSpriteCache) {
            liveSpriteCache[key] = sprite
        }
        return sprite
    }

    /**
     * Exact sticker-local half dimensions (width/2, height/2) for a given base size [s],
     * shared by both the renderer and the interactive drag/selection overlay so bounding boxes
     * and touch hit-testing match the visible sticker edges.
     */
    fun getLocalHalfSize(kind: FrameStickerKind, s: Float, customText: String = ""): PointF {
        return when (kind) {
            FrameStickerKind.WASHI_GOLD,
            FrameStickerKind.WASHI_ROSE,
            FrameStickerKind.WASHI_SAGE -> PointF(s * 1.08f, s * 0.28f)
            FrameStickerKind.PAPERCLIP -> PointF(s * 0.36f, s * 0.72f)
            FrameStickerKind.BINDER_CLIP -> PointF(s * 0.52f, s * 0.68f)
            FrameStickerKind.PHOTO_CORNER -> PointF(s * 0.56f, s * 0.56f)
            FrameStickerKind.BRASS_PIN -> PointF(s * 0.39f, s * 0.39f)
            FrameStickerKind.WAX_SEAL,
            FrameStickerKind.GOLD_WAX_SEAL -> PointF(s * 0.58f, s * 0.58f)
            FrameStickerKind.BOTANICAL_LEAF -> PointF(s * 0.54f, s * 0.86f)
            FrameStickerKind.POSTAGE_STAMP -> PointF(s * 0.74f, s * 0.58f)
            FrameStickerKind.STAR_DOODLE -> PointF(s * 0.62f, s * 0.62f)
            FrameStickerKind.HEART_DOODLE -> PointF(s * 0.58f, s * 0.55f)
            FrameStickerKind.LABEL_35MM -> PointF(s * 0.92f, s * 0.28f)
            FrameStickerKind.LABEL_MEMORY -> PointF(s * 0.98f, s * 0.30f)
            FrameStickerKind.BARCODE_TAG -> PointF(s * 0.94f, s * 0.36f)
            FrameStickerKind.SHELL_SCALLOP -> PointF(s * 0.64f, s * 0.62f)
            FrameStickerKind.SHELL_CONCH -> PointF(s * 0.86f, s * 0.30f)
            FrameStickerKind.SHELL_CLAM -> PointF(s * 0.58f, s * 0.45f)
            FrameStickerKind.STARFISH -> PointF(s * 0.64f, s * 0.66f)
            FrameStickerKind.TROPICAL_DRINK -> PointF(s * 0.72f, s * 0.56f)
            FrameStickerKind.CHAMPAGNE_COUPE -> PointF(s * 0.64f, s * 0.64f)
            FrameStickerKind.COFFEE_HEART -> PointF(s * 0.72f, s * 0.56f)
            FrameStickerKind.ROSE_RED,
            FrameStickerKind.ROSE_BLUSH,
            FrameStickerKind.LOTUS_TOP -> PointF(s * 0.68f, s * 0.68f)
            FrameStickerKind.CLOVER_FOUR_LEAF,
            FrameStickerKind.DAISY_TOP -> PointF(s * 0.64f, s * 0.64f)
            FrameStickerKind.PANSY_TOP -> PointF(s * 0.62f, s * 0.68f)
            FrameStickerKind.DISCO_BALL,
            FrameStickerKind.COMPASS_ROSE -> PointF(s * 0.64f, s * 0.64f)
            FrameStickerKind.VIP_PASS -> PointF(s * 0.62f, s * 0.78f)
            FrameStickerKind.STARBURST_FLARE -> PointF(s * 0.78f, s * 0.78f)
            FrameStickerKind.CONFETTI_CLUSTER -> PointF(s * 0.76f, s * 0.68f)
            FrameStickerKind.TICKET_CONCERT -> PointF(s * 0.88f, s * 0.40f)
            FrameStickerKind.CAMERA_RETRO -> PointF(s * 0.72f, s * 0.46f)
            FrameStickerKind.PASSPORT_STAMP -> PointF(s * 0.76f, s * 0.54f)
            FrameStickerKind.AIRMAIL_LABEL -> PointF(s * 0.84f, s * 0.36f)
            FrameStickerKind.BOARDING_STUB -> PointF(s * 0.90f, s * 0.38f)
            FrameStickerKind.NYE_2027_BADGE -> PointF(s * 0.86f, s * 0.50f)
            FrameStickerKind.NYE_COUNTDOWN_RIBBON -> PointF(s * 0.94f, s * 0.42f)
            FrameStickerKind.NYE_MIDNIGHT_CLOCK -> PointF(s * 0.64f, s * 0.64f)
            FrameStickerKind.NYE_TOAST_FLUTES -> PointF(s * 0.62f, s * 0.72f)
            FrameStickerKind.NYE_SPARKLER -> PointF(s * 0.78f, s * 0.78f)
            FrameStickerKind.NYE_GOLD_BALLOONS -> PointF(s * 0.62f, s * 0.70f)
            FrameStickerKind.CUSTOM_STAMP -> {
                val len = customText.ifBlank { FrameSticker.DEFAULT_CUSTOM_TEXT }.length.coerceIn(4, 28)
                val halfW = (s * (0.46f + len * 0.068f)).coerceIn(s * 0.72f, s * 1.75f)
                PointF(halfW, s * 0.36f)
            }
        }
    }

    /**
     * Renders a crisp cached thumbnail of [kind] for the bottom Stickers picker drawer.
     */
    fun getPickerPreviewBitmap(
        context: Context,
        kind: FrameStickerKind,
        sizePx: Int = 128,
    ): Bitmap {
        val safeSize = sizePx.coerceIn(64, 256)
        val key = kind to safeSize
        synchronized(previewCache) {
            previewCache[key]?.let { if (!it.isRecycled) return it }
        }
        val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = safeSize * 0.5f
        val cy = safeSize * 0.5f
        val s = when (kind) {
            FrameStickerKind.WASHI_GOLD,
            FrameStickerKind.WASHI_ROSE,
            FrameStickerKind.WASHI_SAGE -> safeSize * 0.38f
            FrameStickerKind.LABEL_35MM,
            FrameStickerKind.LABEL_MEMORY,
            FrameStickerKind.BARCODE_TAG -> safeSize * 0.42f
            FrameStickerKind.CUSTOM_STAMP -> safeSize * 0.34f
            FrameStickerKind.PAPERCLIP,
            FrameStickerKind.BINDER_CLIP -> safeSize * 0.56f
            FrameStickerKind.PHOTO_CORNER -> safeSize * 0.66f
            FrameStickerKind.BOTANICAL_LEAF -> safeSize * 0.46f
            FrameStickerKind.SHELL_SCALLOP,
            FrameStickerKind.STARFISH,
            FrameStickerKind.CHAMPAGNE_COUPE -> safeSize * 0.60f
            FrameStickerKind.SHELL_CONCH -> safeSize * 0.49f
            FrameStickerKind.SHELL_CLAM -> safeSize * 0.64f
            FrameStickerKind.TROPICAL_DRINK,
            FrameStickerKind.COFFEE_HEART -> safeSize * 0.58f
            FrameStickerKind.ROSE_RED,
            FrameStickerKind.ROSE_BLUSH,
            FrameStickerKind.LOTUS_TOP,
            FrameStickerKind.CLOVER_FOUR_LEAF,
            FrameStickerKind.DAISY_TOP,
            FrameStickerKind.PANSY_TOP -> safeSize * 0.58f
            FrameStickerKind.DISCO_BALL,
            FrameStickerKind.COMPASS_ROSE -> safeSize * 0.58f
            FrameStickerKind.CAMERA_RETRO -> safeSize * 0.54f
            FrameStickerKind.VIP_PASS -> safeSize * 0.50f
            FrameStickerKind.STARBURST_FLARE,
            FrameStickerKind.CONFETTI_CLUSTER -> safeSize * 0.52f
            FrameStickerKind.TICKET_CONCERT,
            FrameStickerKind.AIRMAIL_LABEL,
            FrameStickerKind.BOARDING_STUB -> safeSize * 0.44f
            FrameStickerKind.NYE_2027_BADGE -> safeSize * 0.46f
            FrameStickerKind.NYE_COUNTDOWN_RIBBON -> safeSize * 0.43f
            FrameStickerKind.NYE_MIDNIGHT_CLOCK -> safeSize * 0.56f
            FrameStickerKind.NYE_TOAST_FLUTES -> safeSize * 0.54f
            FrameStickerKind.NYE_SPARKLER -> safeSize * 0.50f
            FrameStickerKind.NYE_GOLD_BALLOONS -> safeSize * 0.54f
            FrameStickerKind.PASSPORT_STAMP -> safeSize * 0.50f
            FrameStickerKind.BRASS_PIN -> safeSize * 0.78f
            else -> safeSize * 0.56f
        }
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(kind.defaultRotationDeg * 0.55f)
        drawSingleSticker(
            context = context,
            canvas = canvas,
            kind = kind,
            s = s,
            seed = kind.ordinal * 137 + 41,
            customText = if (kind == FrameStickerKind.CUSTOM_STAMP) "KRAKÓW" else "",
        )
        canvas.restore()
        synchronized(previewCache) {
            previewCache[key] = bmp
        }
        return bmp
    }

    fun drawStickers(
        context: Context,
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        stickers: List<FrameSticker>,
        baseUnitPx: Float = min(canvasW, canvasH),
    ) {
        if (stickers.isEmpty()) return
        val unit = baseUnitPx.coerceAtLeast(120f)
        stickers.forEach { raw ->
            val sticker = raw.clamped()
            val cx = sticker.centerX * canvasW
            val cy = sticker.centerY * canvasH
            val s = unit * 0.16f * sticker.scale

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(sticker.rotationDeg)
            drawSingleSticker(
                context = context,
                canvas = canvas,
                kind = sticker.kind,
                s = s,
                seed = sticker.id.hashCode(),
                customText = sticker.customText,
            )
            canvas.restore()
        }
    }

    private fun drawSingleSticker(
        context: Context,
        canvas: Canvas,
        kind: FrameStickerKind,
        s: Float,
        seed: Int,
        customText: String,
    ) {
        when (kind) {
            FrameStickerKind.WASHI_GOLD -> drawWashiTape(canvas, s, variant = 0, seed = seed)
            FrameStickerKind.WASHI_ROSE -> drawWashiTape(canvas, s, variant = 1, seed = seed + 31)
            FrameStickerKind.WASHI_SAGE -> drawWashiTape(canvas, s, variant = 2, seed = seed + 67)
            FrameStickerKind.PAPERCLIP -> drawChromePaperclip(canvas, s)
            FrameStickerKind.BINDER_CLIP -> drawBinderClip(canvas, s)
            FrameStickerKind.PHOTO_CORNER -> drawPhotoCorner(canvas, s)
            FrameStickerKind.BRASS_PIN -> drawTurnedBrassPin(canvas, s)
            FrameStickerKind.WAX_SEAL -> drawSculptedWaxSeal(canvas, s, seed, isGold = false)
            FrameStickerKind.GOLD_WAX_SEAL -> drawSculptedWaxSeal(canvas, s, seed + 19, isGold = true)
            FrameStickerKind.BOTANICAL_LEAF -> drawBotanicalLeaf(canvas, s, seed)
            FrameStickerKind.POSTAGE_STAMP -> drawVintagePostageStamp(context, canvas, s, seed)
            FrameStickerKind.STAR_DOODLE -> drawGoldFoilStarSticker(canvas, s)
            FrameStickerKind.HEART_DOODLE -> drawEnamelHeartSticker(canvas, s)
            FrameStickerKind.LABEL_35MM -> drawDymoEmbossedLabel(context, canvas, s, "35MM FILM")
            FrameStickerKind.LABEL_MEMORY -> drawArchivalPaperLabel(context, canvas, s, "MEMORY • '26", seed)
            FrameStickerKind.BARCODE_TAG -> drawBarcodeTag(context, canvas, s, seed)
            FrameStickerKind.SHELL_SCALLOP -> drawPhotoSticker(context, canvas, R.drawable.sticker_scallop, s, maxSpanMul = 1.28f)
            FrameStickerKind.SHELL_CONCH -> drawPhotoSticker(context, canvas, R.drawable.sticker_conch, s, maxSpanMul = 1.72f)
            FrameStickerKind.SHELL_CLAM -> drawPhotoSticker(context, canvas, R.drawable.sticker_cowrie, s, maxSpanMul = 1.16f)
            FrameStickerKind.STARFISH -> drawPhotoSticker(context, canvas, R.drawable.sticker_starfish, s, maxSpanMul = 1.32f)
            FrameStickerKind.TROPICAL_DRINK -> drawPhotoSticker(context, canvas, R.drawable.sticker_drink, s, maxSpanMul = 1.44f, shadowAlpha = 96)
            FrameStickerKind.CHAMPAGNE_COUPE -> drawPhotoSticker(context, canvas, R.drawable.sticker_champagne, s, maxSpanMul = 1.28f, shadowAlpha = 88)
            FrameStickerKind.COFFEE_HEART -> drawPhotoSticker(context, canvas, R.drawable.sticker_coffee_heart, s, maxSpanMul = 1.44f, shadowAlpha = 96)
            FrameStickerKind.ROSE_RED -> drawPhotoSticker(context, canvas, R.drawable.sticker_rose_red, s, maxSpanMul = 1.38f, shadowAlpha = 104)
            FrameStickerKind.ROSE_BLUSH -> drawPhotoSticker(context, canvas, R.drawable.sticker_rose_blush, s, maxSpanMul = 1.38f, shadowAlpha = 92)
            FrameStickerKind.CLOVER_FOUR_LEAF -> drawPhotoSticker(context, canvas, R.drawable.sticker_clover, s, maxSpanMul = 1.28f, shadowAlpha = 88)
            FrameStickerKind.DAISY_TOP -> drawPhotoSticker(context, canvas, R.drawable.sticker_daisy, s, maxSpanMul = 1.28f, shadowAlpha = 88)
            FrameStickerKind.PANSY_TOP -> drawPhotoSticker(context, canvas, R.drawable.sticker_pansy, s, maxSpanMul = 1.36f, shadowAlpha = 94)
            FrameStickerKind.LOTUS_TOP -> drawPhotoSticker(context, canvas, R.drawable.sticker_lotus, s, maxSpanMul = 1.38f, shadowAlpha = 88)
            FrameStickerKind.DISCO_BALL -> drawPhotoSticker(context, canvas, R.drawable.sticker_disco_ball, s, maxSpanMul = 1.28f, shadowAlpha = 96)
            FrameStickerKind.VIP_PASS -> CreativeThemeStickers.drawVipPass(context, canvas, s)
            FrameStickerKind.STARBURST_FLARE -> CreativeThemeStickers.drawStarburstFlare(canvas, s)
            FrameStickerKind.CONFETTI_CLUSTER -> CreativeThemeStickers.drawConfettiCluster(canvas, s, seed)
            FrameStickerKind.TICKET_CONCERT -> CreativeThemeStickers.drawConcertTicketSticker(context, canvas, s)
            FrameStickerKind.CAMERA_RETRO -> drawPhotoSticker(context, canvas, R.drawable.sticker_camera_retro, s, maxSpanMul = 1.44f, shadowAlpha = 104)
            FrameStickerKind.COMPASS_ROSE -> drawPhotoSticker(context, canvas, R.drawable.sticker_compass, s, maxSpanMul = 1.28f, shadowAlpha = 98)
            FrameStickerKind.PASSPORT_STAMP -> CreativeThemeStickers.drawPassportStamp(context, canvas, s)
            FrameStickerKind.AIRMAIL_LABEL -> CreativeThemeStickers.drawAirmailLabel(context, canvas, s)
            FrameStickerKind.BOARDING_STUB -> CreativeThemeStickers.drawBoardingStub(context, canvas, s)
            FrameStickerKind.NYE_2027_BADGE -> CreativeNyeStickers.drawNye2027Badge(context, canvas, s)
            FrameStickerKind.NYE_COUNTDOWN_RIBBON -> CreativeNyeStickers.drawNyeCountdownRibbon(context, canvas, s)
            FrameStickerKind.NYE_MIDNIGHT_CLOCK -> CreativeNyeStickers.drawNyeMidnightClock(context, canvas, s)
            FrameStickerKind.NYE_TOAST_FLUTES -> CreativeNyeStickers.drawNyeToastFlutes(canvas, s)
            FrameStickerKind.NYE_SPARKLER -> CreativeNyeStickers.drawNyeSparkler(canvas, s, seed)
            FrameStickerKind.NYE_GOLD_BALLOONS -> CreativeNyeStickers.drawNyeGoldBalloons(canvas, s)
            FrameStickerKind.CUSTOM_STAMP -> {
                val label = customText.ifBlank { FrameSticker.DEFAULT_CUSTOM_TEXT }
                drawCustomStampTicket(context, canvas, s, label, seed)
            }
        }
    }

    private fun getPaperGrainShader(scale: Float): BitmapShader {
        val bmp = cachedPaperGrain ?: synchronized(this) {
            cachedPaperGrain ?: buildPaperGrainBitmap().also { cachedPaperGrain = it }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(scale, scale) })
        }
    }

    private fun getInkSpeckleShader(scale: Float): BitmapShader {
        val bmp = cachedInkSpeckle ?: synchronized(this) {
            cachedInkSpeckle ?: buildInkSpeckleBitmap().also { cachedInkSpeckle = it }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(scale, scale) })
        }
    }

    private fun buildPaperGrainBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val rng = Random(4207)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 1500) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val bright = rng.nextBoolean()
            val alpha = rng.nextInt(10, 30)
            p.color = if (bright) Color.argb(alpha, 255, 250, 240) else Color.argb(alpha, 60, 48, 34)
            c.drawCircle(x, y, rng.nextFloat() * 1.1f + 0.4f, p)
        }
        // Subtle organic cotton fibers
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.7f
        for (i in 0 until 85) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val angle = rng.nextFloat() * 2f * PI.toFloat()
            val len = rng.nextFloat() * 10f + 4f
            p.color = if (rng.nextBoolean()) {
                Color.argb(rng.nextInt(14, 34), 255, 252, 245)
            } else {
                Color.argb(rng.nextInt(10, 24), 108, 92, 72)
            }
            c.drawLine(x, y, x + cos(angle) * len, y + sin(angle) * len, p)
        }
        return bmp
    }

    private fun buildInkSpeckleBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val rng = Random(9181)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 520) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            p.color = Color.argb(rng.nextInt(24, 96), 247, 240, 224)
            c.drawCircle(x, y, rng.nextFloat() * 1.25f + 0.35f, p)
        }
        return bmp
    }

    private fun hashNorm(seed: Int): Float {
        var n = seed * 374761393 + 668265263
        n = (n xor (n shr 13)) * 1274126177
        n = n xor (n shr 16)
        return ((n and 0xFFFF) / 32767.5f) - 1f
    }

    private fun drawSoftShadowPath(
        canvas: Canvas,
        path: Path,
        dx: Float,
        dy: Float,
        blurRadius: Float,
        alpha: Int,
        colorRgb: Int = Color.BLACK,
    ) {
        if (blurRadius <= 0.4f) return
        canvas.save()
        canvas.translate(dx, dy)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                alpha.coerceIn(0, 255),
                Color.red(colorRgb),
                Color.green(colorRgb),
                Color.blue(colorRgb),
            )
            maskFilter = BlurMaskFilter(blurRadius.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, p)
        canvas.restore()
    }

    private fun drawWashiTape(canvas: Canvas, s: Float, variant: Int, seed: Int) {
        val length = s * 2.08f
        val thickness = s * 0.47f
        val halfL = length * 0.5f
        val halfT = thickness * 0.5f

        val tapePath = Path().apply {
            // Slightly wavy long top edge
            val topSegs = 24
            moveTo(-halfL, -halfT)
            for (i in 1..topSegs) {
                val t = i.toFloat() / topSegs
                val x = -halfL + t * length
                val y = -halfT + hashNorm(seed + i * 7) * thickness * 0.018f
                lineTo(x, y)
            }
            // Organic hand-torn right edge (multi-frequency, fibrous look)
            val tornSegs = 16
            for (i in 1..tornSegs) {
                val t = i.toFloat() / tornSegs
                val y = -halfT + t * thickness
                val wave = sin(t * PI.toFloat() * 3.1f + (seed % 7)) * thickness * 0.048f
                val jag = hashNorm(seed + 101 + i * 19) * thickness * 0.068f
                lineTo(halfL + wave + jag, y)
            }
            // Slightly wavy long bottom edge
            for (i in topSegs - 1 downTo 0) {
                val t = i.toFloat() / topSegs
                val x = -halfL + t * length
                val y = halfT + hashNorm(seed + 307 + i * 11) * thickness * 0.018f
                lineTo(x, y)
            }
            // Organic hand-torn left edge
            for (i in tornSegs - 1 downTo 0) {
                val t = i.toFloat() / tornSegs
                val y = -halfT + t * thickness
                val wave = sin(t * PI.toFloat() * 2.7f + (seed % 11)) * thickness * 0.045f
                val jag = hashNorm(seed + 503 + i * 23) * thickness * 0.065f
                lineTo(-halfL + wave + jag, y)
            }
            close()
        }

        // Subtle contact shadow + soft lift shadow so translucent tape feels adhered to the card
        drawSoftShadowPath(canvas, tapePath, thickness * 0.03f, thickness * 0.07f, thickness * 0.14f, 54)

        canvas.save()
        canvas.clipPath(tapePath)

        // Base translucent Japanese rice-paper fill
        val baseColors = when (variant) {
            0 -> intArrayOf(
                Color.argb(214, 240, 224, 188),
                Color.argb(202, 226, 202, 152),
                Color.argb(216, 236, 218, 178),
            )
            1 -> intArrayOf(
                Color.argb(210, 232, 186, 180),
                Color.argb(198, 216, 162, 158),
                Color.argb(214, 228, 180, 176),
            )
            else -> intArrayOf(
                Color.argb(216, 174, 192, 168),
                Color.argb(204, 148, 170, 142),
                Color.argb(218, 166, 185, 160),
            )
        }
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -halfL, -halfT, halfL, halfT,
                baseColors,
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(-halfL * 1.25f, -halfT * 1.25f, halfL * 1.25f, halfT * 1.25f, basePaint)

        // Printed metallic pinstripes / delicate gingham / botanical eucalyptus linework
        when (variant) {
            0 -> {
                val foilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (thickness * 0.034f).coerceAtLeast(0.8f)
                    color = Color.argb(122, 182, 134, 46)
                }
                val spacing = thickness * 0.24f
                var x = -length * 0.9f
                while (x < length * 0.9f) {
                    canvas.drawLine(x, -halfT * 1.4f, x + halfT * 1.8f, halfT * 1.4f, foilPaint)
                    x += spacing
                }
                // Delicate scattered gold-foil flecks
                val fleckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(148, 252, 224, 146)
                }
                for (i in 0 until 26) {
                    val fx = hashNorm(seed + i * 43) * halfL * 0.94f
                    val fy = hashNorm(seed + i * 71) * halfT * 0.85f
                    canvas.drawCircle(fx, fy, (thickness * 0.025f).coerceAtLeast(0.7f), fleckPaint)
                }
            }
            1 -> {
                // Subtle blush gingham/linen weave + tiny ivory petals
                val weave = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (thickness * 0.024f).coerceAtLeast(0.7f)
                    color = Color.argb(46, 255, 244, 240)
                }
                val step = thickness * 0.22f
                var x = -halfL * 1.1f
                while (x <= halfL * 1.1f) {
                    canvas.drawLine(x, -halfT * 1.2f, x, halfT * 1.2f, weave)
                    x += step
                }
                var y = -halfT * 1.1f
                while (y <= halfT * 1.1f) {
                    canvas.drawLine(-halfL * 1.2f, y, halfL * 1.2f, y, weave)
                    y += step
                }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(108, 156, 86, 84)
                }
                for (i in -3..3) {
                    val dx = i * (length * 0.135f)
                    val dy = if (i % 2 == 0) -thickness * 0.14f else thickness * 0.14f
                    canvas.drawCircle(dx, dy, thickness * 0.045f, dotPaint)
                }
            }
            else -> {
                // Fine ivory botanical vine + miniature eucalyptus leaves along the sage strip
                val vinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (thickness * 0.028f).coerceAtLeast(0.8f)
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(145, 244, 246, 236)
                }
                val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(132, 238, 242, 226)
                }
                val darkLeafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(72, 74, 96, 72)
                }
                val vinePath = Path().apply {
                    moveTo(-halfL * 1.05f, 0f)
                    var x = -halfL * 1.05f
                    while (x <= halfL * 1.05f) {
                        val y = sin(x / (length * 0.18f)) * halfT * 0.24f
                        lineTo(x, y)
                        x += length * 0.04f
                    }
                }
                canvas.drawPath(vinePath, vinePaint)
                for (i in -5..5) {
                    val lx = i * (length * 0.095f)
                    val ly = sin(lx / (length * 0.18f)) * halfT * 0.24f
                    val upper = i % 2 == 0
                    canvas.save()
                    canvas.translate(lx, ly + (if (upper) -thickness * 0.15f else thickness * 0.15f))
                    canvas.rotate(if (upper) -34f else 34f)
                    val leafRect = RectF(-thickness * 0.11f, -thickness * 0.06f, thickness * 0.11f, thickness * 0.06f)
                    canvas.drawOval(leafRect, if (i % 3 == 0) darkLeafPaint else leafPaint)
                    canvas.restore()
                }
            }
        }

        // Paper fiber texture overlay
        val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = getPaperGrainShader((thickness / 90f).coerceIn(0.3f, 1.5f))
            alpha = 185
        }
        canvas.drawRect(-halfL * 1.25f, -halfT * 1.25f, halfL * 1.25f, halfT * 1.25f, grainPaint)

        // Subtle waxy specular crease & light falloff across the strip
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -halfL, -halfT, halfL, halfT,
                intArrayOf(
                    Color.argb(46, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                    Color.argb(60, 255, 252, 244),
                    Color.argb(0, 255, 255, 255),
                    Color.argb(28, 70, 50, 30),
                ),
                floatArrayOf(0f, 0.28f, 0.52f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(-halfL * 1.25f, -halfT * 1.25f, halfL * 1.25f, halfT * 1.25f, sheen)

        canvas.restore()

        // Bright torn-paper fiber highlight edge
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (thickness * 0.025f).coerceAtLeast(0.8f)
            color = Color.argb(95, 255, 252, 245)
        }
        canvas.drawPath(tapePath, edgePaint)
    }

    private fun drawChromePaperclip(canvas: Canvas, s: Float) {
        val h = s * 1.38f
        val w = s * 0.48f
        val wireW = (s * 0.092f).coerceAtLeast(1.8f)

        val clipPath = Path().apply {
            moveTo(-w * 0.24f, h * 0.24f)
            lineTo(-w * 0.24f, -h * 0.30f)
            arcTo(RectF(-w * 0.24f, -h * 0.50f, w * 0.44f, -h * 0.10f), 180f, 180f, false)
            lineTo(w * 0.44f, h * 0.30f)
            arcTo(RectF(-w * 0.46f, h * 0.04f, w * 0.44f, h * 0.50f), 0f, 180f, false)
            lineTo(-w * 0.46f, -h * 0.20f)
            arcTo(RectF(-w * 0.46f, -h * 0.38f, w * 0.18f, -h * 0.02f), 180f, 180f, false)
            lineTo(w * 0.18f, h * 0.18f)
        }

        // 1. Soft lifted ambient shadow (paperclip sits slightly proud of paper)
        canvas.save()
        canvas.translate(s * 0.055f, s * 0.085f)
        val softShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 1.18f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.argb(92, 0, 0, 0)
            maskFilter = BlurMaskFilter((wireW * 0.85f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(clipPath, softShadow)
        canvas.restore()

        // 2. Tight contact shadow underneath wire
        canvas.save()
        canvas.translate(s * 0.018f, s * 0.028f)
        val contactShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 1.02f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.argb(85, 16, 18, 22)
        }
        canvas.drawPath(clipPath, contactShadow)
        canvas.restore()

        // 3. Dark gunmetal steel casing
        val darkCasing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            shader = LinearGradient(
                -w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f,
                intArrayOf(
                    Color.rgb(92, 96, 104),
                    Color.rgb(48, 52, 60),
                    Color.rgb(112, 118, 128),
                    Color.rgb(58, 62, 70),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(clipPath, darkCasing)

        // 4. Mid brushed silver metallic core
        val silverCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 0.72f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            shader = LinearGradient(
                -w * 0.4f, -h * 0.5f, w * 0.4f, h * 0.5f,
                intArrayOf(
                    Color.rgb(228, 232, 238),
                    Color.rgb(154, 162, 174),
                    Color.rgb(246, 248, 252),
                    Color.rgb(138, 146, 158),
                    Color.rgb(218, 224, 232),
                ),
                floatArrayOf(0f, 0.25f, 0.50f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(clipPath, silverCore)

        // 5. Crisp tubular specular highlight shifted toward top-left key light
        canvas.save()
        canvas.translate(-wireW * 0.14f, -wireW * 0.16f)
        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (wireW * 0.24f).coerceAtLeast(0.8f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.argb(230, 255, 255, 255)
        }
        canvas.drawPath(clipPath, specPaint)
        canvas.restore()

        // 6. Specular star glint on top arch
        val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.08f, -h * 0.46f, wireW * 1.1f,
                intArrayOf(Color.argb(245, 255, 255, 255), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(w * 0.08f, -h * 0.46f, wireW * 1.1f, glint)
    }

    private fun drawTurnedBrassPin(canvas: Canvas, s: Float) {
        val r = s * 0.35f

        // Elongated angled studio cast shadow (looks physically raised ~3mm off paper)
        val shadowPath = Path().apply {
            addOval(RectF(-r * 0.85f, -r * 0.85f, r * 1.18f, r * 1.18f), Path.Direction.CW)
        }
        drawSoftShadowPath(canvas, shadowPath, r * 0.22f, r * 0.34f, r * 0.32f, 138)

        // Subtle grounded contact shadow rim
        canvas.drawCircle(
            r * 0.06f, r * 0.08f, r * 1.02f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 22, 16, 8) },
        )

        // Beveled dark bronze underside edge (thickness of the brass disc)
        canvas.drawCircle(
            0f, 0f, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    -r, -r, r, r,
                    Color.rgb(168, 126, 56),
                    Color.rgb(66, 42, 14),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Conical brushed-brass anisotropic reflection (SweepGradient!)
        val faceR = r * 0.90f
        val sweepColors = intArrayOf(
            Color.rgb(218, 174, 86),
            Color.rgb(252, 236, 178),
            Color.rgb(148, 102, 34),
            Color.rgb(232, 190, 98),
            Color.rgb(122, 82, 26),
            Color.rgb(248, 224, 152),
            Color.rgb(184, 138, 56),
            Color.rgb(218, 174, 86),
        )
        canvas.drawCircle(
            0f, 0f, faceR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = SweepGradient(0f, 0f, sweepColors, null)
            },
        )

        // Slight top-left dome lift shading
        canvas.drawCircle(
            0f, 0f, faceR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    -faceR * 0.30f, -faceR * 0.32f, faceR * 1.35f,
                    intArrayOf(
                        Color.argb(95, 255, 248, 220),
                        Color.argb(0, 255, 240, 190),
                        Color.argb(95, 58, 34, 8),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Concentric lathe-turned micro-grooves
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.024f).coerceAtLeast(0.6f)
        }
        listOf(0.84f, 0.68f, 0.50f, 0.32f).forEachIndexed { idx, frac ->
            groovePaint.color = if (idx % 2 == 0) {
                Color.argb(72, 255, 246, 206)
            } else {
                Color.argb(68, 78, 48, 14)
            }
            canvas.drawCircle(0f, 0f, faceR * frac, groovePaint)
        }

        // Sharp upper-left specular glint
        val spec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.09f).coerceAtLeast(1.2f)
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(205, 255, 252, 232)
        }
        canvas.drawArc(
            RectF(-faceR * 0.72f, -faceR * 0.72f, faceR * 0.72f, faceR * 0.72f),
            202f, 44f, false, spec,
        )
    }

    private fun drawSculptedWaxSeal(canvas: Canvas, s: Float, seed: Int, isGold: Boolean = false) {
        val r = s * 0.54f
        val blob = Path()
        val steps = 48
        for (i in 0..steps) {
            val a = (2.0 * PI * i) / steps
            val wobble = 1f +
                0.085f * sin(a * 5.0 + (seed % 5)).toFloat() +
                0.055f * cos(a * 3.0 + 0.8).toFloat() +
                0.028f * sin(a * 9.0 + 1.4).toFloat()
            val px = cos(a).toFloat() * r * wobble
            val py = sin(a).toFloat() * r * wobble
            if (i == 0) blob.moveTo(px, py) else blob.lineTo(px, py)
        }
        blob.close()

        // 1. Soft broad ambient cast shadow + tight grounded base shadow
        drawSoftShadowPath(canvas, blob, r * 0.10f, r * 0.16f, r * 0.28f, 128)
        drawSoftShadowPath(
            canvas, blob, r * 0.03f, r * 0.05f, r * 0.08f, 110,
            if (isGold) Color.rgb(52, 34, 8) else Color.rgb(42, 8, 8),
        )

        // 2. Melted outer wax pool body
        val waxBase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                -r * 0.28f, -r * 0.28f, r * 1.45f,
                if (isGold) {
                    intArrayOf(
                        Color.rgb(236, 200, 122),
                        Color.rgb(192, 146, 68),
                        Color.rgb(130, 88, 30),
                        Color.rgb(88, 56, 16),
                    )
                } else {
                    intArrayOf(
                        Color.rgb(194, 48, 48),
                        Color.rgb(142, 22, 28),
                        Color.rgb(88, 12, 16),
                        Color.rgb(62, 8, 12),
                    )
                },
                floatArrayOf(0f, 0.48f, 0.84f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(blob, waxBase)

        // 3. Subtle specular sheen along the rounded outer lip of the wax
        val lipRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = r * 0.09f
            shader = LinearGradient(
                -r, -r, r, r,
                if (isGold) {
                    intArrayOf(
                        Color.argb(145, 255, 242, 200),
                        Color.argb(0, 255, 226, 160),
                        Color.argb(88, 54, 34, 8),
                    )
                } else {
                    intArrayOf(
                        Color.argb(115, 255, 198, 178),
                        Color.argb(0, 255, 170, 150),
                        Color.argb(72, 28, 4, 6),
                    )
                },
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.save()
        canvas.clipPath(blob)
        canvas.drawPath(blob, lipRim)
        // Subtle organic wax grain
        canvas.drawCircle(
            0f, 0f, r * 1.25f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getPaperGrainShader((r / 70f).coerceIn(0.3f, 1.4f))
                alpha = if (isGold) 80 else 90
            },
        )
        canvas.restore()

        // 4. Sculpted raised outer stamp ring with concave inner well shadow
        val wellR = r * 0.67f
        val raisedRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = r * 0.16f
            shader = LinearGradient(
                -wellR, -wellR, wellR, wellR,
                if (isGold) {
                    intArrayOf(
                        Color.rgb(248, 218, 144),
                        Color.rgb(184, 138, 60),
                        Color.rgb(108, 74, 22),
                    )
                } else {
                    intArrayOf(
                        Color.rgb(212, 68, 62),
                        Color.rgb(132, 22, 28),
                        Color.rgb(74, 10, 14),
                    )
                },
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, wellR, raisedRing)

        // Pressed inner concave floor (slightly darker than outer rim)
        val innerWell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                r * 0.14f, r * 0.16f, wellR * 1.1f,
                if (isGold) {
                    intArrayOf(
                        Color.rgb(214, 174, 96),
                        Color.rgb(162, 118, 48),
                        Color.rgb(102, 68, 20),
                    )
                } else {
                    intArrayOf(
                        Color.rgb(164, 34, 38),
                        Color.rgb(112, 18, 24),
                        Color.rgb(66, 8, 12),
                    )
                },
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, wellR - r * 0.06f, innerWell)

        // Inner bevel shadow crescent (top-left inside well)
        val wellAO = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = r * 0.06f
            color = if (isGold) Color.argb(122, 62, 38, 8) else Color.argb(128, 36, 4, 6)
            maskFilter = BlurMaskFilter((r * 0.04f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawArc(
            RectF(-(wellR - r * 0.08f), -(wellR - r * 0.08f), (wellR - r * 0.08f), (wellR - r * 0.08f)),
            180f, 110f, false, wellAO,
        )

        // Glossy specular highlight along top-left edge of the raised wax ring
        val ringHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.042f).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
            color = if (isGold) Color.argb(190, 255, 248, 222) else Color.argb(155, 255, 214, 188)
        }
        canvas.drawArc(
            RectF(-wellR * 1.01f, -wellR * 1.01f, wellR * 1.01f, wellR * 1.01f),
            195f, 58f, false, ringHighlight,
        )

        // 5. Debossed compass / botanical crest (3D shadow + highlight pass)
        fun drawCrest(offsetX: Float, offsetY: Float, color: Int, strokeW: Float) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                this.color = color
            }
            canvas.save()
            canvas.translate(offsetX, offsetY)
            // Delicate inner beaded circle
            canvas.drawCircle(0f, 0f, wellR * 0.78f, p.apply { strokeWidth = strokeW * 0.65f })
            // Symmetrical 4-point compass rose + leaf tips
            p.strokeWidth = strokeW
            val arm = wellR * 0.56f
            canvas.drawLine(0f, -arm, 0f, arm, p)
            canvas.drawLine(-arm, 0f, arm, 0f, p)
            val diag = arm * 0.58f
            canvas.drawLine(-diag, -diag, diag, diag, p)
            canvas.drawLine(-diag, diag, diag, -diag, p)
            // Center diamond embossed dot
            p.style = Paint.Style.FILL
            canvas.drawCircle(0f, 0f, wellR * 0.14f, p)
            canvas.restore()
        }
        drawCrest(
            r * 0.025f, r * 0.032f,
            if (isGold) Color.argb(155, 74, 46, 10) else Color.argb(145, 42, 4, 8),
            (r * 0.048f).coerceAtLeast(1f),
        )
        drawCrest(
            -r * 0.01f, -r * 0.012f,
            if (isGold) Color.argb(215, 255, 240, 192) else Color.argb(182, 240, 198, 128),
            (r * 0.042f).coerceAtLeast(0.9f),
        )
    }

    private fun drawVintagePostageStamp(context: Context, canvas: Canvas, s: Float, seed: Int) {
        val w = s * 1.42f
        val h = s * 1.12f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)

        // True serrated semicircular perforation cutouts using EVEN_ODD
        val perfPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(rect, Path.Direction.CW)
            val notchR = s * 0.046f
            val hCount = 9
            val vCount = 7
            for (i in 0..hCount) {
                val px = rect.left + (i / hCount.toFloat()) * w
                addCircle(px, rect.top, notchR, Path.Direction.CW)
                addCircle(px, rect.bottom, notchR, Path.Direction.CW)
            }
            for (i in 1 until vCount) {
                val py = rect.top + (i / vCount.toFloat()) * h
                addCircle(rect.left, py, notchR, Path.Direction.CW)
                addCircle(rect.right, py, notchR, Path.Direction.CW)
            }
        }

        // Soft paper shadow underneath perforations
        drawSoftShadowPath(canvas, perfPath, s * 0.035f, s * 0.06f, s * 0.095f, 108)

        canvas.save()
        canvas.clipPath(perfPath)

        // Aged cream cotton postage paper
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.rgb(249, 243, 228),
                    Color.rgb(234, 224, 200),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getPaperGrainShader((s / 80f).coerceIn(0.35f, 1.5f))
                alpha = 200
            },
        )

        // Inner engraved miniature landscape frame
        val artRect = RectF(
            rect.left + w * 0.10f,
            rect.top + h * 0.12f,
            rect.right - w * 0.10f,
            rect.bottom - h * 0.25f,
        )
        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                artRect.left, artRect.top, artRect.left, artRect.bottom,
                intArrayOf(
                    Color.rgb(66, 114, 148),
                    Color.rgb(164, 186, 186),
                    Color.rgb(234, 182, 134),
                    Color.rgb(174, 96, 74),
                ),
                floatArrayOf(0f, 0.44f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(artRect, skyPaint)

        // Glowing low sun
        canvas.drawCircle(
            artRect.left + artRect.width() * 0.68f,
            artRect.top + artRect.height() * 0.56f,
            artRect.height() * 0.18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 255, 240, 204) },
        )

        // Layered engraved mountain ridge
        canvas.save()
        canvas.clipRect(artRect)
        val mtnBack = Path().apply {
            moveTo(artRect.left, artRect.bottom)
            lineTo(artRect.left, artRect.top + artRect.height() * 0.68f)
            lineTo(artRect.left + artRect.width() * 0.28f, artRect.top + artRect.height() * 0.44f)
            lineTo(artRect.left + artRect.width() * 0.54f, artRect.top + artRect.height() * 0.66f)
            lineTo(artRect.left + artRect.width() * 0.80f, artRect.top + artRect.height() * 0.48f)
            lineTo(artRect.right, artRect.top + artRect.height() * 0.64f)
            lineTo(artRect.right, artRect.bottom)
            close()
        }
        canvas.drawPath(mtnBack, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 82, 66, 78) })

        val mtnFront = Path().apply {
            moveTo(artRect.left, artRect.bottom)
            lineTo(artRect.left, artRect.top + artRect.height() * 0.78f)
            lineTo(artRect.left + artRect.width() * 0.36f, artRect.top + artRect.height() * 0.62f)
            lineTo(artRect.left + artRect.width() * 0.66f, artRect.top + artRect.height() * 0.78f)
            lineTo(artRect.right, artRect.top + artRect.height() * 0.68f)
            lineTo(artRect.right, artRect.bottom)
            close()
        }
        canvas.drawPath(mtnFront, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 48, 42, 50) })

        // Fine engraving hatch lines across sky
        val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, 255, 250, 240)
            strokeWidth = (s * 0.009f).coerceAtLeast(0.5f)
        }
        var hy = artRect.top + 3f
        while (hy < artRect.bottom) {
            canvas.drawLine(artRect.left, hy, artRect.right, hy, hatch)
            hy += (s * 0.036f).coerceAtLeast(2.2f)
        }
        canvas.restore()

        // Hairline crimson border around artwork
        canvas.drawRect(
            artRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.018f).coerceAtLeast(0.8f)
                color = Color.rgb(122, 46, 44)
            },
        )

        // Stamp denomination & caption
        val tf = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            color = Color.rgb(74, 54, 46)
            textSize = (s * 0.145f).coerceAtLeast(5f)
            letterSpacing = 0.06f
            textAlign = Paint.Align.LEFT
        }
        val textY = rect.bottom - h * 0.095f
        canvas.drawText("AIR MAIL", artRect.left, textY, lbl)
        lbl.textAlign = Paint.Align.RIGHT
        lbl.color = Color.rgb(142, 44, 40)
        canvas.drawText("26¢", artRect.right, textY, lbl)

        // Authentic circular ink postmark + wavy cancellation bars overlapping right corner
        val pmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.017f).coerceAtLeast(0.8f)
            color = Color.argb(122, 32, 30, 34)
        }
        val pmCx = rect.right - w * 0.16f
        val pmCy = rect.top + h * 0.28f
        val pmR = s * 0.30f
        canvas.drawCircle(pmCx, pmCy, pmR, pmPaint)
        canvas.drawCircle(pmCx, pmCy, pmR * 0.72f, pmPaint)
        for (i in 0..3) {
            val waveY = pmCy - pmR * 0.45f + i * (pmR * 0.30f)
            val wp = Path().apply {
                moveTo(pmCx - pmR * 1.95f, waveY)
                quadTo(pmCx - pmR * 1.55f, waveY - s * 0.06f, pmCx - pmR * 1.15f, waveY)
                quadTo(pmCx - pmR * 0.75f, waveY + s * 0.06f, pmCx - pmR * 0.35f, waveY)
            }
            canvas.drawPath(wp, pmPaint)
        }
        canvas.restore()

        // Slight edge definition around perforations
        canvas.drawPath(
            perfPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.012f).coerceAtLeast(0.6f)
                color = Color.argb(65, 118, 102, 80)
            },
        )
    }

    private fun drawGoldFoilStarSticker(canvas: Canvas, s: Float) {
        val outerR = s * 0.56f
        val innerR = outerR * 0.46f

        // Matte cream die-cut kiss-cut sticker backing rim
        val backingPath = buildStarPath(outerR * 1.18f, innerR * 1.30f)
        drawSoftShadowPath(canvas, backingPath, s * 0.03f, s * 0.055f, s * 0.095f, 102)
        canvas.drawPath(
            backingPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(252, 248, 238)
            },
        )
        canvas.drawPath(
            backingPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.018f).coerceAtLeast(0.8f)
                color = Color.argb(72, 168, 152, 128)
            },
        )

        // Multi-faceted 3D embossed gold-foil star (alternating bright & burnished triangles!)
        val pts = Array(10) { i ->
            val rad = if (i % 2 == 0) outerR else innerR
            val a = -PI / 2.0 + i * (PI / 5.0)
            PointF(cos(a).toFloat() * rad, sin(a).toFloat() * rad)
        }
        val facetColors = listOf(
            Color.rgb(252, 234, 164), Color.rgb(198, 146, 52),
            Color.rgb(246, 214, 122), Color.rgb(168, 118, 36),
            Color.rgb(232, 188, 86), Color.rgb(154, 104, 28),
            Color.rgb(220, 174, 76), Color.rgb(186, 134, 44),
            Color.rgb(248, 224, 142), Color.rgb(208, 158, 58),
        )
        val fp = Path()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 10) {
            val next = (i + 1) % 10
            fp.reset()
            fp.moveTo(0f, 0f)
            fp.lineTo(pts[i].x, pts[i].y)
            fp.lineTo(pts[next].x, pts[next].y)
            fp.close()
            paint.color = facetColors[i]
            canvas.drawPath(fp, paint)
        }

        // Specular center glint
        canvas.drawCircle(
            0f, -outerR * 0.08f, outerR * 0.24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, -outerR * 0.08f, outerR * 0.24f,
                    intArrayOf(Color.argb(145, 255, 252, 230), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    private fun buildStarPath(outerR: Float, innerR: Float): Path {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val a = -PI / 2.0 + i * (PI / 5.0)
            val px = cos(a).toFloat() * r
            val py = sin(a).toFloat() * r
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    private fun drawEnamelHeartSticker(canvas: Canvas, s: Float) {
        val r = s * 0.50f
        fun heartPath(scale: Float): Path {
            val hr = r * scale
            return Path().apply {
                moveTo(0f, hr * 0.78f)
                cubicTo(-hr * 1.18f, hr * 0.10f, -hr * 0.96f, -hr * 0.88f, 0f, -hr * 0.26f)
                cubicTo(hr * 0.96f, -hr * 0.88f, hr * 1.18f, hr * 0.10f, 0f, hr * 0.78f)
                close()
            }
        }

        val outerRim = heartPath(1.16f)
        drawSoftShadowPath(canvas, outerRim, s * 0.03f, s * 0.06f, s * 0.11f, 112)

        // Cream/gold die-cut enamel bezel
        canvas.drawPath(
            outerRim,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    -r, -r, r, r,
                    Color.rgb(252, 248, 242),
                    Color.rgb(228, 218, 206),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val core = heartPath(0.98f)
        // Deep domed crimson enamel fill
        canvas.drawPath(
            core,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    -r * 0.26f, -r * 0.28f, r * 1.38f,
                    intArrayOf(
                        Color.rgb(246, 98, 92),
                        Color.rgb(198, 42, 46),
                        Color.rgb(132, 18, 24),
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Thin rim shadow inside enamel cup
        canvas.drawPath(
            core,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.025f).coerceAtLeast(0.8f)
                color = Color.argb(95, 76, 8, 12)
            },
        )

        // Glossy softbox studio reflection arc on upper-left lobe
        val gloss = Path().apply {
            moveTo(-r * 0.54f, -r * 0.02f)
            cubicTo(-r * 0.62f, -r * 0.36f, -r * 0.32f, -r * 0.52f, -r * 0.16f, -r * 0.34f)
            cubicTo(-r * 0.28f, -r * 0.32f, -r * 0.44f, -r * 0.20f, -r * 0.44f, -r * 0.02f)
            close()
        }
        canvas.drawPath(
            gloss,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(175, 255, 236, 232)
            },
        )
        // Tiny secondary dot glint on right lobe
        canvas.drawCircle(
            r * 0.38f, -r * 0.26f, r * 0.075f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 255, 232, 228) },
        )
    }

    private fun drawDymoEmbossedLabel(context: Context, canvas: Canvas, s: Float, text: String) {
        val tf = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = s * 0.23f
            letterSpacing = 0.11f
            textAlign = Paint.Align.CENTER
        }
        val textW = txtPaint.measureText(text)
        val w = (textW + s * 0.50f).coerceAtLeast(s * 1.48f)
        val h = s * 0.50f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val chamfer = s * 0.045f

        val stripPath = Path().apply {
            moveTo(rect.left + chamfer, rect.top)
            lineTo(rect.right - chamfer, rect.top)
            lineTo(rect.right, rect.top + chamfer)
            lineTo(rect.right, rect.bottom - chamfer)
            lineTo(rect.right - chamfer, rect.bottom)
            lineTo(rect.left + chamfer, rect.bottom)
            lineTo(rect.left, rect.bottom - chamfer)
            lineTo(rect.left, rect.top + chamfer)
            close()
        }

        // Soft lifted shadow under rigid vinyl Dymo tape
        drawSoftShadowPath(canvas, stripPath, s * 0.025f, s * 0.055f, s * 0.095f, 128)

        canvas.save()
        canvas.clipPath(stripPath)

        // Satin-black embossed vinyl body with subtle vertical sheen
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.top, 0f, rect.bottom,
                    intArrayOf(
                        Color.rgb(64, 66, 72),
                        Color.rgb(26, 26, 30),
                        Color.rgb(18, 18, 22),
                        Color.rgb(42, 42, 48),
                    ),
                    floatArrayOf(0f, 0.22f, 0.80f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Glossy top-edge bevel highlight
        canvas.drawLine(
            rect.left, rect.top + s * 0.032f, rect.right, rect.top + s * 0.032f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = (s * 0.024f).coerceAtLeast(1f)
                color = Color.argb(65, 255, 255, 255)
            },
        )
        // Bottom bevel lip
        canvas.drawLine(
            rect.left, rect.bottom - s * 0.028f, rect.right, rect.bottom - s * 0.028f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = (s * 0.024f).coerceAtLeast(1f)
                color = Color.argb(95, 0, 0, 0)
            },
        )
        canvas.restore()

        // 3-pass physically embossed plastic lettering
        val baseline = -(txtPaint.descent() + txtPaint.ascent()) * 0.5f
        val dOff = (s * 0.014f).coerceAtLeast(0.8f)
        // Bottom-right drop shadow behind raised letters
        txtPaint.color = Color.argb(200, 0, 0, 0)
        canvas.drawText(text, dOff, baseline + dOff * 1.15f, txtPaint)
        // Subtle stretched-plastic halo top-left
        txtPaint.color = Color.argb(95, 255, 255, 255)
        canvas.drawText(text, -dOff * 0.6f, baseline - dOff * 0.6f, txtPaint)
        // Crisp ivory embossed foreground text
        txtPaint.color = Color.rgb(246, 245, 240)
        canvas.drawText(text, 0f, baseline, txtPaint)
    }

    private fun drawArchivalPaperLabel(
        context: Context,
        canvas: Canvas,
        s: Float,
        text: String,
        seed: Int,
    ) {
        val tf = CreativeFrameRenderer.getFontTypeface(context, R.font.special_elite, Typeface.MONOSPACE)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = s * 0.25f
            letterSpacing = 0.05f
            textAlign = Paint.Align.CENTER
            color = Color.argb(228, 48, 38, 30)
        }
        val textW = txtPaint.measureText(text)
        val w = (textW + s * 0.56f).coerceAtLeast(s * 1.56f)
        val h = s * 0.54f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val path = buildSubtleHandCutRect(rect, s * 0.018f, seed)

        drawSoftShadowPath(canvas, path, s * 0.025f, s * 0.052f, s * 0.09f, 96)

        canvas.save()
        canvas.clipPath(path)
        // Warm cotton-rag archival paper
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.rgb(248, 242, 226),
                    Color.rgb(232, 220, 196),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getPaperGrainShader((s / 80f).coerceIn(0.35f, 1.4f))
                alpha = 215
            },
        )
        canvas.restore()

        // Muted sepia double rule border
        val inner = RectF(rect.left + s * 0.055f, rect.top + s * 0.055f, rect.right - s * 0.055f, rect.bottom - s * 0.055f)
        canvas.drawRect(
            inner,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.016f).coerceAtLeast(0.7f)
                color = Color.argb(122, 114, 92, 68)
            },
        )

        val baseline = -(txtPaint.descent() + txtPaint.ascent()) * 0.5f
        canvas.drawText(text, 0f, baseline, txtPaint)
    }

    private fun drawCustomStampTicket(
        context: Context,
        canvas: Canvas,
        s: Float,
        text: String,
        seed: Int,
    ) {
        val tf = CreativeFrameRenderer.getFontTypeface(context, R.font.special_elite, Typeface.MONOSPACE)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = s * 0.28f
            letterSpacing = 0.055f
            textAlign = Paint.Align.CENTER
            color = Color.argb(230, 158, 34, 30)
        }
        val textW = txtPaint.measureText(text)
        val w = (textW + s * 0.62f).coerceAtLeast(s * 1.45f)
        val h = s * 0.64f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val notchR = s * 0.07f

        // Vintage baggage / archival ticket with concave circular notches on left & right ends
        val ticketPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRoundRect(rect, s * 0.045f, s * 0.045f, Path.Direction.CW)
            addCircle(rect.left, 0f, notchR, Path.Direction.CW)
            addCircle(rect.right, 0f, notchR, Path.Direction.CW)
        }

        drawSoftShadowPath(canvas, ticketPath, s * 0.028f, s * 0.055f, s * 0.095f, 102)

        canvas.save()
        canvas.clipPath(ticketPath)

        // Aged ivory ticket paper
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.rgb(249, 242, 226),
                    Color.rgb(234, 222, 198),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getPaperGrainShader((s / 78f).coerceIn(0.35f, 1.4f))
                alpha = 215
            },
        )

        // Double distressed crimson rubber-stamp border
        val outerB = RectF(rect.left + s * 0.075f, rect.top + s * 0.068f, rect.right - s * 0.075f, rect.bottom - s * 0.068f)
        val innerB = RectF(outerB.left + s * 0.036f, outerB.top + s * 0.036f, outerB.right - s * 0.036f, outerB.bottom - s * 0.036f)
        val inkColor = Color.argb(226, 158, 34, 30)
        canvas.drawRoundRect(
            outerB, s * 0.03f, s * 0.03f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.028f).coerceAtLeast(1.1f)
                color = inkColor
            },
        )
        canvas.drawRoundRect(
            innerB, s * 0.02f, s * 0.02f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.012f).coerceAtLeast(0.6f)
                color = Color.argb(180, 158, 34, 30)
            },
        )

        // Polish-safe typewriter rubber-stamp text
        val baseline = -(txtPaint.descent() + txtPaint.ascent()) * 0.5f
        canvas.drawText(text, 0f, baseline, txtPaint)

        // Subtle distressed rubber-ink speckles layered lightly over text/borders
        val distress = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = getInkSpeckleShader((s / 64f).coerceIn(0.35f, 1.5f))
            alpha = 135
        }
        canvas.drawRect(rect, distress)

        canvas.restore()

        // Faint ticket outline
        canvas.drawPath(
            ticketPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.014f).coerceAtLeast(0.6f)
                color = Color.argb(70, 118, 96, 72)
            },
        )
    }

    private fun buildSubtleHandCutRect(rect: RectF, amp: Float, seed: Int): Path {
        val path = Path()
        val stepsX = 14
        val stepsY = 6
        path.moveTo(rect.left, rect.top)
        for (i in 1..stepsX) {
            val t = i.toFloat() / stepsX
            path.lineTo(rect.left + t * rect.width(), rect.top + hashNorm(seed + i * 7) * amp)
        }
        for (i in 1..stepsY) {
            val t = i.toFloat() / stepsY
            path.lineTo(rect.right + hashNorm(seed + 101 + i * 11) * amp, rect.top + t * rect.height())
        }
        for (i in stepsX - 1 downTo 0) {
            val t = i.toFloat() / stepsX
            path.lineTo(rect.left + t * rect.width(), rect.bottom + hashNorm(seed + 211 + i * 13) * amp)
        }
        for (i in stepsY - 1 downTo 0) {
            val t = i.toFloat() / stepsY
            path.lineTo(rect.left + hashNorm(seed + 307 + i * 17) * amp, rect.top + t * rect.height())
        }
        path.close()
        return path
    }

    /**
     * Vintage matte-black archival photo-album corner mount with double gold pinstripe accents.
     */
    private fun drawPhotoCorner(canvas: Canvas, s: Float) {
        val arm = s * 0.96f
        val left = -arm * 0.42f
        val top = -arm * 0.42f
        val cornerPath = Path().apply {
            moveTo(left, top)
            lineTo(left + arm, top)
            lineTo(left + arm, top + arm * 0.08f)
            lineTo(left + arm * 0.08f, top + arm)
            lineTo(left, top + arm)
            close()
        }

        // Lifted drop shadow underneath the corner pocket
        drawSoftShadowPath(canvas, cornerPath, s * 0.04f, s * 0.07f, s * 0.12f, 118)

        canvas.save()
        canvas.clipPath(cornerPath)

        // Matte obsidian cardstock body
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left + arm * 0.72f, top + arm * 0.72f,
                intArrayOf(
                    Color.rgb(58, 56, 54),
                    Color.rgb(34, 33, 32),
                    Color.rgb(20, 20, 20),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(cornerPath, bodyPaint)

        // Subtle linen-card grain
        canvas.drawRect(
            left - 4f, top - 4f, left + arm + 4f, top + arm + 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getPaperGrainShader((arm / 90f).coerceIn(0.35f, 1.4f))
                alpha = 110
            },
        )

        // Inner crease fold sheen along hypotenuse edge
        val diagSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.08f).coerceAtLeast(1.6f)
            color = Color.argb(54, 255, 250, 240)
            maskFilter = BlurMaskFilter((s * 0.035f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawLine(left + arm * 0.06f, top + arm * 0.94f, left + arm * 0.94f, top + arm * 0.06f, diagSheen)
        canvas.restore()

        // Double antique-gold gilt pinstripe parallel to the pocket opening
        val gilt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.022f).coerceAtLeast(0.8f)
            color = Color.argb(205, 212, 178, 108)
        }
        canvas.drawLine(left + arm * 0.06f, top + arm * 0.80f, left + arm * 0.80f, top + arm * 0.06f, gilt)
        gilt.strokeWidth = (s * 0.012f).coerceAtLeast(0.6f)
        gilt.alpha = 155
        canvas.drawLine(left + arm * 0.06f, top + arm * 0.70f, left + arm * 0.70f, top + arm * 0.06f, gilt)

        // Crisp bevel highlight on top and left outer edges
        val bevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.018f).coerceAtLeast(0.7f)
            color = Color.argb(95, 190, 185, 175)
        }
        canvas.drawLine(left, top + arm * 0.98f, left, top, bevel)
        canvas.drawLine(left, top, left + arm * 0.98f, top, bevel)
    }

    /**
     * Studio matte charcoal-steel binder clip with twin glossy chrome wire loop handles.
     */
    private fun drawBinderClip(canvas: Canvas, s: Float) {
        val bodyW = s * 0.88f
        val bodyH = s * 0.56f
        val topY = -s * 0.02f
        val botY = topY + bodyH

        val wireOuter = Path().apply {
            moveTo(-bodyW * 0.22f, topY + bodyH * 0.05f)
            cubicTo(-bodyW * 0.42f, -s * 0.34f, -bodyW * 0.36f, -s * 0.62f, 0f, -s * 0.62f)
            cubicTo(bodyW * 0.36f, -s * 0.62f, bodyW * 0.42f, -s * 0.34f, bodyW * 0.22f, topY + bodyH * 0.05f)
        }
        val wireBack = Path().apply {
            moveTo(-bodyW * 0.16f, topY + bodyH * 0.08f)
            cubicTo(-bodyW * 0.28f, -s * 0.26f, -bodyW * 0.24f, -s * 0.52f, 0f, -s * 0.52f)
            cubicTo(bodyW * 0.24f, -s * 0.52f, bodyW * 0.28f, -s * 0.26f, bodyW * 0.16f, topY + bodyH * 0.08f)
        }
        val bodyPath = Path().apply {
            moveTo(-bodyW * 0.42f, topY)
            lineTo(bodyW * 0.42f, topY)
            lineTo(bodyW * 0.49f, botY - bodyH * 0.18f)
            quadTo(bodyW * 0.49f, botY, bodyW * 0.36f, botY)
            lineTo(-bodyW * 0.36f, botY)
            quadTo(-bodyW * 0.49f, botY, -bodyW * 0.49f, botY - bodyH * 0.18f)
            close()
        }

        // Studio cast shadow for wire loop and steel jaw
        val wireW = (s * 0.058f).coerceAtLeast(1.4f)
        val wireShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 1.15f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(95, 0, 0, 0)
            maskFilter = BlurMaskFilter((s * 0.06f).coerceAtLeast(1.2f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(s * 0.05f, s * 0.09f)
        canvas.drawPath(wireOuter, wireShadow)
        canvas.restore()
        drawSoftShadowPath(canvas, bodyPath, s * 0.06f, s * 0.11f, s * 0.16f, 132)

        // Back chrome wire loop (slightly darker)
        val chromeBack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 0.85f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                -bodyW * 0.3f, -s * 0.55f, bodyW * 0.3f, topY,
                intArrayOf(Color.rgb(160, 166, 174), Color.rgb(92, 98, 106), Color.rgb(185, 190, 198)),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(wireBack, chromeBack)

        // Front glossy chrome wire loop
        val chromeDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 1.05f
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(66, 70, 78)
        }
        val chromeMain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wireW * 0.78f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                -bodyW * 0.4f, -s * 0.62f, bodyW * 0.4f, topY,
                intArrayOf(
                    Color.rgb(240, 244, 248),
                    Color.rgb(154, 160, 168),
                    Color.rgb(252, 253, 255),
                    Color.rgb(112, 118, 128),
                ),
                floatArrayOf(0f, 0.38f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(wireOuter, chromeDark)
        canvas.drawPath(wireOuter, chromeMain)

        // Matte charcoal-steel spring clamp body
        val steelBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, topY, 0f, botY,
                intArrayOf(
                    Color.rgb(74, 77, 82),
                    Color.rgb(42, 44, 48),
                    Color.rgb(26, 28, 30),
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(bodyPath, steelBody)

        // Brushed specular highlight ridge along bottom lip of clamp
        val lipSpec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.036f).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(115, 210, 215, 222)
        }
        canvas.drawLine(-bodyW * 0.34f, botY - bodyH * 0.14f, bodyW * 0.34f, botY - bodyH * 0.14f, lipSpec)

        // Twin cylindrical chrome hinge pins at top corners
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, topY - s * 0.04f, 0f, topY + s * 0.09f,
                intArrayOf(Color.rgb(235, 238, 242), Color.rgb(92, 96, 102), Color.rgb(185, 190, 198)),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        val pinH = s * 0.11f
        canvas.drawRoundRect(
            RectF(-bodyW * 0.35f, topY - s * 0.03f, -bodyW * 0.11f, topY + pinH),
            pinH * 0.4f, pinH * 0.4f, pinPaint,
        )
        canvas.drawRoundRect(
            RectF(bodyW * 0.11f, topY - s * 0.03f, bodyW * 0.35f, topY + pinH),
            pinH * 0.4f, pinH * 0.4f, pinPaint,
        )
    }

    /**
     * Pressed dried sage-eucalyptus botanical sprig with woody stem and veined matte leaves.
     */
    private fun drawBotanicalLeaf(canvas: Canvas, s: Float, seed: Int) {
        val stemPath = Path().apply {
            moveTo(-s * 0.08f, s * 0.78f)
            cubicTo(
                -s * 0.04f, s * 0.32f,
                s * 0.06f, -s * 0.16f,
                s * 0.02f, -s * 0.66f,
            )
        }

        // Leaf specifications: (stemX, stemY, angleDeg, lenMul, widMul, shadeOffset)
        data class LeafSpec(val x: Float, val y: Float, val deg: Float, val len: Float, val wid: Float, val tint: Int)
        val leaves = listOf(
            LeafSpec(-s * 0.05f, s * 0.42f, -124f, 0.46f, 0.22f, Color.rgb(122, 142, 114)),
            LeafSpec(-s * 0.02f, s * 0.32f, -54f, 0.44f, 0.21f, Color.rgb(138, 156, 128)),
            LeafSpec(s * 0.00f, s * 0.08f, -132f, 0.50f, 0.24f, Color.rgb(112, 134, 106)),
            LeafSpec(s * 0.03f, -s * 0.02f, -46f, 0.48f, 0.23f, Color.rgb(144, 162, 132)),
            LeafSpec(s * 0.03f, -s * 0.28f, -128f, 0.44f, 0.21f, Color.rgb(132, 152, 122)),
            LeafSpec(s * 0.04f, -s * 0.36f, -48f, 0.42f, 0.20f, Color.rgb(154, 170, 140)),
            LeafSpec(s * 0.02f, -s * 0.66f, -92f, 0.38f, 0.19f, Color.rgb(148, 166, 136)),
        )

        fun buildLeafPath(length: Float, width: Float): Path = Path().apply {
            moveTo(0f, 0f)
            cubicTo(length * 0.24f, -width, length * 0.72f, -width * 0.85f, length, 0f)
            cubicTo(length * 0.72f, width * 0.85f, length * 0.24f, width, 0f, 0f)
            close()
        }

        // Soft flat-lay shadow pass underneath stem & all leaves
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(74, 24, 26, 20)
            maskFilter = BlurMaskFilter((s * 0.075f).coerceAtLeast(1.4f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(s * 0.045f, s * 0.075f)
        val stemShadow = Paint(shadowPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.045f).coerceAtLeast(1.2f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(stemPath, stemShadow)
        leaves.forEach { leaf ->
            canvas.save()
            canvas.translate(leaf.x, leaf.y)
            canvas.rotate(leaf.deg)
            canvas.drawPath(buildLeafPath(s * leaf.len, s * leaf.wid), shadowPaint)
            canvas.restore()
        }
        canvas.restore()

        // Woody dried stem
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.038f).coerceAtLeast(1.1f)
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(106, 94, 72)
        }
        canvas.drawPath(stemPath, stemPaint)

        // Leaves with botanical gradient, fine paper texture, and pale central vein
        leaves.forEachIndexed { idx, leaf ->
            val len = s * leaf.len
            val wid = s * leaf.wid
            val lp = buildLeafPath(len, wid)
            canvas.save()
            canvas.translate(leaf.x, leaf.y)
            canvas.rotate(leaf.deg + hashNorm(seed + idx * 17) * 5f)

            val r = Color.red(leaf.tint)
            val g = Color.green(leaf.tint)
            val b = Color.blue(leaf.tint)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, -wid, len, wid,
                    intArrayOf(
                        Color.rgb((r - 22).coerceAtLeast(0), (g - 20).coerceAtLeast(0), (b - 18).coerceAtLeast(0)),
                        leaf.tint,
                        Color.rgb((r + 24).coerceAtMost(255), (g + 22).coerceAtMost(255), (b + 18).coerceAtMost(255)),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(lp, fill)

            canvas.save()
            canvas.clipPath(lp)
            canvas.drawRect(
                0f, -wid * 1.2f, len * 1.1f, wid * 1.2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = getPaperGrainShader((s / 110f).coerceIn(0.35f, 1.3f))
                    alpha = 85
                },
            )
            canvas.restore()

            val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.014f).coerceAtLeast(0.6f)
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(135, 224, 232, 208)
            }
            canvas.drawLine(len * 0.05f, 0f, len * 0.86f, 0f, vein)
            canvas.restore()
        }
    }

    /**
     * Aged cotton-rag archival film-lab barcode tag with punched eyelet and mono catalog code.
     */
    private fun drawBarcodeTag(context: Context, canvas: Canvas, s: Float, seed: Int) {
        val w = s * 1.82f
        val h = s * 0.68f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val r = h * 0.08f
        val tagPath = Path().apply {
            addRoundRect(rect, r, r, Path.Direction.CW)
        }
        val holeX = -w * 0.405f
        val holeR = h * 0.11f

        // Punch circular hole out via EVEN_ODD
        val punchedPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addPath(tagPath)
            addCircle(holeX, 0f, holeR, Path.Direction.CCW)
        }

        drawSoftShadowPath(canvas, punchedPath, s * 0.03f, s * 0.06f, s * 0.12f, 92)

        canvas.save()
        canvas.clipPath(punchedPath)

        // Warm aged cotton-paper stock
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.rgb(246, 240, 228),
                    Color.rgb(238, 230, 214),
                    Color.rgb(243, 236, 222),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(rect, paperPaint)

        // Tactile paper fibers
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getPaperGrainShader((h / 72f).coerceIn(0.35f, 1.4f))
                alpha = 145
            },
        )

        // Subtle vertical dashed tear rule separating eyelet tab from barcode area
        val ruleX = -w * 0.31f
        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.015f).coerceAtLeast(0.7f)
            color = Color.argb(115, 138, 126, 108)
        }
        var dy = rect.top + h * 0.12f
        while (dy < rect.bottom - h * 0.12f) {
            canvas.drawLine(ruleX, dy, ruleX, dy + h * 0.06f, dash)
            dy += h * 0.11f
        }

        // Reinforced brass-toned eyelet ring around the punch hole
        canvas.drawCircle(
            holeX, 0f, holeR * 1.28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (holeR * 0.42f).coerceAtLeast(1.2f)
                color = Color.rgb(176, 146, 98)
            },
        )

        // Crisp archival barcode bars
        val inkColor = Color.rgb(34, 32, 30)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor }
        val barStart = -w * 0.24f
        val barEnd = w * 0.42f
        val barTop = -h * 0.18f
        val barBot = h * 0.19f
        var bx = barStart
        var i = 0
        while (bx < barEnd) {
            val hVal = ((seed + i * 31) and 0x7FFF)
            val bw = (w * (0.011f + (hVal % 3) * 0.0085f))
            if (bx + bw <= barEnd) {
                canvas.drawRect(bx, barTop, bx + bw, barBot, barPaint)
            }
            bx += bw + w * (0.012f + ((hVal / 3) % 2) * 0.010f)
            i++
        }

        // JetBrains Mono catalog header & number
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = Color.argb(185, 86, 78, 68)
            textSize = h * 0.16f
            letterSpacing = 0.14f
        }
        canvas.drawText("ARCHIVE • 35MM", barStart, -h * 0.27f, headerPaint)

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = inkColor
            textSize = h * 0.19f
            letterSpacing = 0.16f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("NO. 026-400", (barStart + barEnd) * 0.5f, h * 0.40f, numPaint)

        canvas.restore()

        // Delicate perimeter cardstock outline
        canvas.drawPath(
            punchedPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.014f).coerceAtLeast(0.6f)
                color = Color.argb(85, 132, 118, 98)
            },
        )
    }

    /**
     * Renders a photorealistic transparent studio-cutout sticker PNG with a soft silhouette-matched
     * drop shadow so it looks like a real physical object/photograph laid on the frame.
     */
    private fun drawPhotoSticker(
        context: Context,
        canvas: Canvas,
        resId: Int,
        s: Float,
        maxSpanMul: Float,
        shadowAlpha: Int = 112,
    ) {
        val bmp = photoStickerCache[resId]?.takeIf { !it.isRecycled } ?: run {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return
            photoStickerCache[resId] = decoded
            decoded
        }

        val maxSide = max(bmp.width, bmp.height).coerceAtLeast(1).toFloat()
        val scale = (s * maxSpanMul) / maxSide
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val dst = RectF(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)

        // Cached alpha silhouette bitmap for a physically accurate soft cast shadow
        val shadowBmp = photoShadowCache[resId]?.takeIf { !it.isRecycled } ?: run {
            val alpha = bmp.extractAlpha()
            photoShadowCache[resId] = alpha
            alpha
        }

        val blurRadius = (s * 0.085f).coerceIn(1.5f, 22f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            color = Color.argb(shadowAlpha, 22, 16, 12)
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(s * 0.045f, s * 0.075f)
        canvas.drawBitmap(shadowBmp, null, dst, shadowPaint)
        canvas.restore()

        // Crisp photographic sticker bitmap
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bmp, null, dst, imgPaint)
    }
}
