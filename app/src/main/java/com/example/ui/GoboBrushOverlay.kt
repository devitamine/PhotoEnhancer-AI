package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.GoboBrushStroke
import kotlin.math.hypot
import kotlin.math.min

/**
 * Fullscreen interactive overlay for painting a selective Erase / Restore mask over Gobo light.
 * - Single-finger tap or drag paints a smooth soft brush trail and commits on release.
 * - Two-finger pinch/pan passes straight through to PhotoComparisonViewer.
 */
@Composable
fun GoboBrushOverlay(
    brushRadiusNorm: Float,
    isEraseMode: Boolean,
    showCenterBrushPreview: Boolean,
    containerSize: IntSize,
    bitmapWidth: Int,
    bitmapHeight: Int,
    zoomScale: Float,
    panOffset: Offset,
    onCommitStrokes: (List<GoboBrushStroke>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (containerSize.width <= 0 || containerSize.height <= 0 || bitmapWidth <= 0 || bitmapHeight <= 0) {
        return
    }

    val haptic = LocalHapticFeedback.current
    val fitScale = min(
        containerSize.width.toFloat() / bitmapWidth.toFloat(),
        containerSize.height.toFloat() / bitmapHeight.toFloat(),
    )
    val screenW = (bitmapWidth * fitScale * zoomScale).coerceAtLeast(1f)
    val screenH = (bitmapHeight * fitScale * zoomScale).coerceAtLeast(1f)
    val screenLeft = containerSize.width * 0.5f + panOffset.x - screenW * 0.5f
    val screenTop = containerSize.height * 0.5f + panOffset.y - screenH * 0.5f
    val minScreenDim = min(screenW, screenH)

    val currentScreenLeft by rememberUpdatedState(screenLeft)
    val currentScreenTop by rememberUpdatedState(screenTop)
    val currentScreenW by rememberUpdatedState(screenW)
    val currentScreenH by rememberUpdatedState(screenH)
    val currentRadiusNorm by rememberUpdatedState(brushRadiusNorm)
    val currentIsErase by rememberUpdatedState(isEraseMode)
    val currentOnCommit by rememberUpdatedState(onCommitStrokes)

    var previewPos by remember { mutableStateOf<Offset?>(null) }
    val activeTrail = remember { mutableStateListOf<Offset>() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("gobo_brush_overlay")
            .pointerInput(containerSize, bitmapWidth, bitmapHeight) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var cancelledForMultiTouch = false
                    val pendingStrokes = mutableListOf<GoboBrushStroke>()

                    fun recordPoint(screenPt: Offset, force: Boolean) {
                        val sL = currentScreenLeft
                        val sT = currentScreenTop
                        val sW = currentScreenW
                        val sH = currentScreenH
                        val normX = (screenPt.x - sL) / sW
                        val normY = (screenPt.y - sT) / sH
                        if (normX !in -0.05f..1.05f || normY !in -0.05f..1.05f) return
                        val cx = normX.coerceIn(0f, 1f)
                        val cy = normY.coerceIn(0f, 1f)
                        val minStep = (currentRadiusNorm * 0.30f).coerceAtLeast(0.015f)
                        val last = pendingStrokes.lastOrNull()
                        if (force || last == null || hypot(cx - last.x, cy - last.y) >= minStep) {
                            pendingStrokes.add(
                                GoboBrushStroke(
                                    x = cx,
                                    y = cy,
                                    radiusNorm = currentRadiusNorm,
                                    isErase = currentIsErase,
                                )
                            )
                            activeTrail.add(screenPt)
                        }
                    }

                    previewPos = down.position
                    activeTrail.clear()
                    recordPoint(down.position, force = true)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            cancelledForMultiTouch = true
                            previewPos = null
                            activeTrail.clear()
                            pendingStrokes.clear()
                            break
                        }
                        if (pressed.isEmpty()) break
                        val move = pressed.first()
                        previewPos = move.position
                        recordPoint(move.position, force = false)
                        move.consume()
                    }

                    previewPos = null
                    activeTrail.clear()
                    if (!cancelledForMultiTouch && pendingStrokes.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnCommit(pendingStrokes.toList())
                    }
                }
            },
    ) {
        val brushColor = if (isEraseMode) Color(0xFFFF6B6B) else Color(0xFF4ADE80)
        val rPx = (brushRadiusNorm * minScreenDim).coerceAtLeast(10.dp.toPx())

        // Live semi-transparent trail preview while dragging
        if (activeTrail.isNotEmpty()) {
            activeTrail.forEach { pt ->
                drawCircle(
                    color = brushColor.copy(alpha = 0.22f),
                    radius = rPx,
                    center = pt,
                )
            }
        }

        // Live reticle while dragging or adjusting brush size slider
        val activeCenter = when {
            previewPos != null -> previewPos
            showCenterBrushPreview -> Offset(size.width * 0.5f, size.height * 0.46f)
            else -> null
        }
        if (activeCenter != null) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()), 0f)
            drawCircle(
                color = brushColor.copy(alpha = 0.14f),
                radius = rPx,
                center = activeCenter,
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.58f),
                radius = rPx + 1.5.dp.toPx(),
                center = activeCenter,
                style = Stroke(width = 2.8.dp.toPx()),
            )
            drawCircle(
                color = brushColor,
                radius = rPx,
                center = activeCenter,
                style = Stroke(width = 1.6.dp.toPx(), pathEffect = if (isEraseMode) dash else null),
            )
        }
    }
}
