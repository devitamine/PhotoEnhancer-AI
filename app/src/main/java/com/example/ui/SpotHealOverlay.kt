package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.SpotHealStamp
import kotlin.math.min

/**
 * Fullscreen interactive overlay for the Spot Healing / Blemish Removal brush.
 * - Single-finger tap or drag shows a live brush reticle and heals on release.
 * - Two-finger pinch/pan passes straight through to PhotoComparisonViewer so users can zoom closely.
 */
@Composable
fun SpotHealOverlay(
    stamps: List<SpotHealStamp>,
    brushRadiusNorm: Float,
    showPins: Boolean,
    showCenterBrushPreview: Boolean,
    containerSize: IntSize,
    bitmapWidth: Int,
    bitmapHeight: Int,
    zoomScale: Float,
    panOffset: Offset,
    onAddStamp: (SpotHealStamp) -> Unit,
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
    val currentOnAddStamp by rememberUpdatedState(onAddStamp)

    var previewPos by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("spot_heal_overlay")
            .pointerInput(containerSize, bitmapWidth, bitmapHeight) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var cancelledForMultiTouch = false
                    var lastPos = down.position
                    previewPos = lastPos

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            // Hand control cleanly to PhotoComparisonViewer pinch-to-zoom / pan
                            cancelledForMultiTouch = true
                            previewPos = null
                            break
                        }
                        if (pressed.isEmpty()) break
                        val move = pressed.first()
                        lastPos = move.position
                        previewPos = lastPos
                        move.consume()
                    }

                    previewPos = null
                    if (!cancelledForMultiTouch) {
                        val sL = currentScreenLeft
                        val sT = currentScreenTop
                        val sW = currentScreenW
                        val sH = currentScreenH
                        val normX = (lastPos.x - sL) / sW
                        val normY = (lastPos.y - sT) / sH
                        if (normX in 0f..1f && normY in 0f..1f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnAddStamp(
                                SpotHealStamp(
                                    centerX = normX,
                                    centerY = normY,
                                    radiusNorm = currentRadiusNorm,
                                )
                            )
                        }
                    }
                }
            },
    ) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()), 0f)

        // Optional pins showing non-destructive healed spots
        if (showPins) {
            stamps.forEach { stamp ->
                val cx = screenLeft + stamp.centerX * screenW
                val cy = screenTop + stamp.centerY * screenH
                val rPx = (stamp.radiusNorm * minScreenDim).coerceAtLeast(6.dp.toPx())
                drawCircle(
                    color = Color.Black.copy(alpha = 0.42f),
                    radius = rPx + 1.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx(), pathEffect = dash),
                )
                drawCircle(
                    color = Color(0xFF4ADE80).copy(alpha = 0.85f),
                    radius = rPx,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.2.dp.toPx(), pathEffect = dash),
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
            val rPx = (brushRadiusNorm * minScreenDim).coerceAtLeast(8.dp.toPx())
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = rPx,
                center = activeCenter,
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = rPx + 1.5.dp.toPx(),
                center = activeCenter,
                style = Stroke(width = 2.8.dp.toPx()),
            )
            drawCircle(
                color = Color.White,
                radius = rPx,
                center = activeCenter,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = Color.White,
                radius = 2.dp.toPx(),
                center = activeCenter,
            )
        }
    }
}
