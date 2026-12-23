package com.example.ui

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CreativeStickerRenderer
import com.example.data.FrameCarouselCount
import com.example.data.FrameSticker
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Interactive 120fps live overlay positioned directly over the rendered frame preview image.
 * - Renders all stickers live from cached software sprites so dragging, resizing, and rotating
 *   are instantaneous with zero background bitmap re-renders and zero mid-drag coroutine restarts.
 * - Shows dashed Instagram cut-guide seams when rendering a 2-slide or 3-slide carousel.
 * - Consumes all down/move/up events on a hit sticker so dragging NEVER moves the photo underneath.
 */
@Composable
fun FrameStickerOverlay(
    previewWidth: Int,
    previewHeight: Int,
    carouselCount: FrameCarouselCount,
    stickers: List<FrameSticker>,
    selectedStickerId: String?,
    onSelectSticker: (String?) -> Unit,
    onMoveSticker: (id: String, centerX: Float, centerY: Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showGuides: Boolean = true,
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val bitmapPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }

    val currentPreviewW by rememberUpdatedState(previewWidth)
    val currentPreviewH by rememberUpdatedState(previewHeight)
    val currentStickers by rememberUpdatedState(stickers)
    val currentSelectedId by rememberUpdatedState(selectedStickerId)
    val currentCarousel by rememberUpdatedState(carouselCount)
    val currentOnSelect by rememberUpdatedState(onSelectSticker)
    val currentOnMove by rememberUpdatedState(onMoveSticker)
    val currentOnDragging by rememberUpdatedState(onDraggingChange)
    val currentInteractive by rememberUpdatedState(interactive)

    fun computeImageRect(canvasW: Float, canvasH: Float, pW: Int, pH: Int): Rect {
        if (pW <= 0 || pH <= 0 || canvasW <= 0f || canvasH <= 0f) {
            return Rect(0f, 0f, canvasW, canvasH)
        }
        val fit = min(canvasW / pW.toFloat(), canvasH / pH.toFloat())
        val dw = pW * fit
        val dh = pH * fit
        val left = (canvasW - dw) * 0.5f
        val top = (canvasH - dh) * 0.5f
        return Rect(left, top, left + dw, top + dh)
    }

    fun computeBaseUnit(imgRect: Rect, mode: FrameCarouselCount): Float {
        return if (mode != FrameCarouselCount.SINGLE) {
            imgRect.height * 0.78f
        } else {
            min(imgRect.width, imgRect.height)
        }.coerceAtLeast(100f)
    }

    fun hitTestSticker(
        sticker: FrameSticker,
        touch: Offset,
        imgRect: Rect,
        unit: Float,
        minHalfPx: Float,
    ): Boolean {
        val sx = imgRect.left + sticker.centerX * imgRect.width
        val sy = imgRect.top + sticker.centerY * imgRect.height
        val s = unit * 0.16f * sticker.scale
        val half = CreativeStickerRenderer.getLocalHalfSize(sticker.kind, s, sticker.customText)

        // Rotate touch offset into sticker-local unrotated coordinates
        val rad = (-sticker.rotationDeg) * (PI / 180.0)
        val dx = touch.x - sx
        val dy = touch.y - sy
        val localX = (dx * cos(rad) - dy * sin(rad)).toFloat()
        val localY = (dx * sin(rad) + dy * cos(rad)).toFloat()

        val hitHalfW = max(half.x * 1.15f, minHalfPx)
        val hitHalfH = max(half.y * 1.15f, minHalfPx)
        return abs(localX) <= hitHalfW && abs(localY) <= hitHalfH
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("frame_sticker_overlay")
            // Key strictly on Unit so preview bitmap updates can NEVER cancel an active drag!
            .pointerInput(Unit) {
                val minHitHalfPx = with(density) { 30.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Main,
                    )
                    if (!currentInteractive) return@awaitEachGesture
                    val imgRect = computeImageRect(
                        canvasW = size.width.toFloat(),
                        canvasH = size.height.toFloat(),
                        pW = currentPreviewW,
                        pH = currentPreviewH,
                    )
                    val unit = computeBaseUnit(imgRect, currentCarousel)

                    val hitSticker = currentStickers.asReversed().firstOrNull { st ->
                        hitTestSticker(st, down.position, imgRect, unit, minHitHalfPx)
                    }

                    if (hitSticker == null) {
                        if (currentSelectedId != null) {
                            currentOnSelect(null)
                        }
                        return@awaitEachGesture
                    }

                    val activePointerId = down.id
                    val downPos = down.position
                    val startCenterX = hitSticker.centerX
                    val startCenterY = hitSticker.centerY
                    val safeImgW = imgRect.width.coerceAtLeast(1f)
                    val safeImgH = imgRect.height.coerceAtLeast(1f)

                    down.consume()
                    currentOnSelect(hitSticker.id)
                    currentOnDragging(true)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == activePointerId }
                            if (change == null) {
                                if (event.changes.none { it.pressed }) break
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            event.changes.forEach { it.consume() }
                            val nextX = (startCenterX + (change.position.x - downPos.x) / safeImgW)
                                .coerceIn(0.04f, 0.96f)
                            val nextY = (startCenterY + (change.position.y - downPos.y) / safeImgH)
                                .coerceIn(0.04f, 0.96f)
                            currentOnMove(hitSticker.id, nextX, nextY)
                        }
                    } finally {
                        currentOnDragging(false)
                    }
                }
            },
    ) {
        val imgRect = computeImageRect(size.width, size.height, previewWidth, previewHeight)
        val unit = computeBaseUnit(imgRect, carouselCount)

        // 1. Draw all stickers live at 120fps directly from cached software sprites
        val nativeCanvas = drawContext.canvas.nativeCanvas
        val dstRect = RectF()
        stickers.forEach { raw ->
            val st = raw.clamped()
            val sprite = CreativeStickerRenderer.getLiveStickerSprite(
                context = context,
                kind = st.kind,
                customText = st.customText,
            )
            val sx = imgRect.left + st.centerX * imgRect.width
            val sy = imgRect.top + st.centerY * imgRect.height
            val targetS = unit * 0.16f * st.scale
            val drawScale = targetS / sprite.baseS
            val drawW = sprite.bitmap.width * drawScale
            val drawH = sprite.bitmap.height * drawScale
            dstRect.set(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)

            nativeCanvas.save()
            nativeCanvas.translate(sx, sy)
            nativeCanvas.rotate(st.rotationDeg)
            nativeCanvas.drawBitmap(sprite.bitmap, null, dstRect, bitmapPaint)
            nativeCanvas.restore()
        }

        // 2. Seamless Carousel slide boundary cut-guides
        if (showGuides && carouselCount != FrameCarouselCount.SINGLE) {
            val slides = carouselCount.slideCount
            val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx()), 0f)
            for (i in 1 until slides) {
                val x = imgRect.left + imgRect.width * (i.toFloat() / slides)
                drawLine(
                    color = Color.Black.copy(alpha = 0.50f),
                    start = Offset(x, imgRect.top),
                    end = Offset(x, imgRect.bottom),
                    strokeWidth = 3.dp.toPx(),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.88f),
                    start = Offset(x, imgRect.top),
                    end = Offset(x, imgRect.bottom),
                    strokeWidth = 1.4.dp.toPx(),
                    pathEffect = dash,
                )
            }
        }

        // 3. Rotated rounded selection bounding box matching the active sticker silhouette
        val selected = if (showGuides) stickers.firstOrNull { it.id == selectedStickerId } else null
        if (selected != null) {
            val sx = imgRect.left + selected.centerX * imgRect.width
            val sy = imgRect.top + selected.centerY * imgRect.height
            val s = unit * 0.16f * selected.scale
            val half = CreativeStickerRenderer.getLocalHalfSize(selected.kind, s, selected.customText)
            val padPx = 6.dp.toPx()
            val bw = max((half.x + padPx) * 2f, 36.dp.toPx())
            val bh = max((half.y + padPx) * 2f, 36.dp.toPx())
            val topLeft = Offset(sx - bw * 0.5f, sy - bh * 0.5f)
            val boxSize = Size(bw, bh)
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)

            rotate(degrees = selected.rotationDeg, pivot = Offset(sx, sy)) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.55f),
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = corner,
                    style = Stroke(width = 2.8.dp.toPx(), pathEffect = dash),
                )
                drawRoundRect(
                    color = Color(0xFFFFD166),
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = corner,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash),
                )
                val dotR = 3.5.dp.toPx()
                val corners = listOf(
                    Offset(topLeft.x, topLeft.y),
                    Offset(topLeft.x + bw, topLeft.y),
                    Offset(topLeft.x, topLeft.y + bh),
                    Offset(topLeft.x + bw, topLeft.y + bh),
                )
                corners.forEach { pt ->
                    drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = dotR + 1.dp.toPx(), center = pt)
                    drawCircle(color = Color(0xFFFFD166), radius = dotR, center = pt)
                }
            }
        }
    }
}
