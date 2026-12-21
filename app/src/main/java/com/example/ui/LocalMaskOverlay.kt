package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.LinearMaskState
import com.example.data.LocalMaskKind
import com.example.data.RadialMaskState
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ActiveMaskHandle {
    NONE,
    LINEAR_START,
    LINEAR_END,
    LINEAR_MOVE,
    RADIAL_CENTER,
    RADIAL_RIGHT,
    RADIAL_BOTTOM,
}

@Composable
fun LocalMaskOverlay(
    activeMaskKind: LocalMaskKind,
    linearMask: LinearMaskState,
    radialMask: RadialMaskState,
    containerSize: IntSize,
    bitmapWidth: Int,
    bitmapHeight: Int,
    zoomScale: Float,
    panOffset: Offset,
    hideGuides: Boolean = false,
    onLinearMaskChange: (LinearMaskState) -> Unit,
    onRadialMaskChange: (RadialMaskState) -> Unit,
    onInteractionActiveChange: (Boolean) -> Unit = {},
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (containerSize.width <= 0 || containerSize.height <= 0 || bitmapWidth <= 0 || bitmapHeight <= 0) {
        return
    }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primary = MaterialTheme.colorScheme.primary

    val fitScale = min(
        containerSize.width.toFloat() / bitmapWidth.toFloat(),
        containerSize.height.toFloat() / bitmapHeight.toFloat(),
    )
    val screenW = (bitmapWidth * fitScale * zoomScale).coerceAtLeast(1f)
    val screenH = (bitmapHeight * fitScale * zoomScale).coerceAtLeast(1f)
    val screenLeft = containerSize.width * 0.5f + panOffset.x - screenW * 0.5f
    val screenTop = containerSize.height * 0.5f + panOffset.y - screenH * 0.5f

    val currentKind by rememberUpdatedState(activeMaskKind)
    val currentLinear by rememberUpdatedState(linearMask)
    val currentRadial by rememberUpdatedState(radialMask)
    val currentHideGuides by rememberUpdatedState(hideGuides)
    val currentOnLinearChange by rememberUpdatedState(onLinearMaskChange)
    val currentOnRadialChange by rememberUpdatedState(onRadialMaskChange)
    val currentOnInteractionActive by rememberUpdatedState(onInteractionActiveChange)
    val currentOnDragFinished by rememberUpdatedState(onDragFinished)
    val currentScreenLeft by rememberUpdatedState(screenLeft)
    val currentScreenTop by rememberUpdatedState(screenTop)
    val currentScreenW by rememberUpdatedState(screenW)
    val currentScreenH by rememberUpdatedState(screenH)

    var draggedHandle by remember { mutableStateOf(ActiveMaskHandle.NONE) }
    var isTwoFingerTransform by remember { mutableStateOf(false) }
    val isInteracting = draggedHandle != ActiveMaskHandle.NONE || isTwoFingerTransform

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("local_mask_overlay")
                .pointerInput(containerSize, bitmapWidth, bitmapHeight) {
                    val hitRadiusPx = with(density) { 30.dp.toPx() }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val sL = currentScreenLeft
                        val sT = currentScreenTop
                        val sW = currentScreenW
                        val sH = currentScreenH
                        val px = down.position.x
                        val py = down.position.y

                        var selectedHandle = if (currentHideGuides) {
                            ActiveMaskHandle.NONE
                        } else {
                            when (currentKind) {
                                LocalMaskKind.LINEAR -> {
                                    val m = currentLinear
                                    val sx = sL + m.startX * sW
                                    val sy = sT + m.startY * sH
                                    val ex = sL + m.endX * sW
                                    val ey = sT + m.endY * sH
                                    val mx = (sx + ex) * 0.5f
                                    val my = (sy + ey) * 0.5f
                                    val dStart = hypot(px - sx, py - sy)
                                    val dEnd = hypot(px - ex, py - ey)
                                    val dMid = hypot(px - mx, py - my)
                                    when {
                                        dStart <= hitRadiusPx && dStart <= dEnd -> ActiveMaskHandle.LINEAR_START
                                        dEnd <= hitRadiusPx -> ActiveMaskHandle.LINEAR_END
                                        dMid <= hitRadiusPx -> ActiveMaskHandle.LINEAR_MOVE
                                        else -> ActiveMaskHandle.NONE
                                    }
                                }
                                LocalMaskKind.RADIAL -> {
                                    val r = currentRadial
                                    val cx = sL + r.centerX * sW
                                    val cy = sT + r.centerY * sH
                                    val rxPx = r.radiusX * sW
                                    val ryPx = r.radiusY * sH
                                    val rad = r.rotationDegrees * (PI / 180.0)
                                    val cosA = cos(rad).toFloat()
                                    val sinA = sin(rad).toFloat()
                                    val rightHx = cx + rxPx * cosA
                                    val rightHy = cy + rxPx * sinA
                                    val bottomHx = cx - ryPx * sinA
                                    val bottomHy = cy + ryPx * cosA
                                    val dRight = hypot(px - rightHx, py - rightHy)
                                    val dBottom = hypot(px - bottomHx, py - bottomHy)
                                    val dCenter = hypot(px - cx, py - cy)
                                    when {
                                        dRight <= hitRadiusPx && dRight <= dBottom -> ActiveMaskHandle.RADIAL_RIGHT
                                        dBottom <= hitRadiusPx -> ActiveMaskHandle.RADIAL_BOTTOM
                                        dCenter <= hitRadiusPx -> ActiveMaskHandle.RADIAL_CENTER
                                        else -> ActiveMaskHandle.NONE
                                    }
                                }
                            }
                        }

                        var didMaskMutate = false
                        var twoFingerLocked = false
                        if (selectedHandle != ActiveMaskHandle.NONE) {
                            down.consume()
                            draggedHandle = selectedHandle
                            didMaskMutate = true
                            currentOnInteractionActive(true)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChanges = event.changes.filter { it.pressed }
                                if (activeChanges.isEmpty()) break

                                if (activeChanges.size >= 2) {
                                    if (!twoFingerLocked) {
                                        twoFingerLocked = true
                                        selectedHandle = ActiveMaskHandle.NONE
                                        draggedHandle = ActiveMaskHandle.NONE
                                        isTwoFingerTransform = true
                                        didMaskMutate = true
                                        currentOnInteractionActive(true)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }

                                    val rotDelta = event.calculateRotation()
                                    val zoomDelta = event.calculateZoom()
                                    val panDelta = event.calculatePan()
                                    event.changes.forEach { change ->
                                        if (change.positionChanged() || !change.isConsumed) {
                                            change.consume()
                                        }
                                    }

                                    val curW = currentScreenW.coerceAtLeast(1f)
                                    val curH = currentScreenH.coerceAtLeast(1f)

                                    when (currentKind) {
                                        LocalMaskKind.RADIAL -> {
                                            val r = currentRadial
                                            val nextAngle = RadialMaskState.normalizeAngle(r.rotationDegrees + rotDelta)
                                            val nextRx = (r.radiusX * zoomDelta).coerceIn(0.05f, 1.15f)
                                            val nextRy = (r.radiusY * zoomDelta).coerceIn(0.05f, 1.15f)
                                            val nextCx = (r.centerX + panDelta.x / curW).coerceIn(0.02f, 0.98f)
                                            val nextCy = (r.centerY + panDelta.y / curH).coerceIn(0.02f, 0.98f)
                                            currentOnRadialChange(
                                                r.copy(
                                                    enabled = true,
                                                    centerX = nextCx,
                                                    centerY = nextCy,
                                                    radiusX = nextRx,
                                                    radiusY = nextRy,
                                                    rotationDegrees = nextAngle,
                                                )
                                            )
                                        }
                                        LocalMaskKind.LINEAR -> {
                                            val m = currentLinear
                                            val mxPx = (m.startX + m.endX) * 0.5f * curW + panDelta.x
                                            val myPx = (m.startY + m.endY) * 0.5f * curH + panDelta.y
                                            val hxPx = (m.endX - m.startX) * 0.5f * curW
                                            val hyPx = (m.endY - m.startY) * 0.5f * curH
                                            val rad = rotDelta * (PI / 180.0)
                                            val cosA = cos(rad).toFloat()
                                            val sinA = sin(rad).toFloat()
                                            val minHalf = 0.03f * min(curW, curH)
                                            val maxHalf = 0.72f * hypot(curW, curH)
                                            val baseHalfLen = hypot(hxPx, hyPx).coerceAtLeast(1f)
                                            val targetHalfLen = (baseHalfLen * zoomDelta).coerceIn(minHalf, maxHalf)
                                            val scale = targetHalfLen / baseHalfLen
                                            val rHx = (hxPx * cosA - hyPx * sinA) * scale
                                            val rHy = (hxPx * sinA + hyPx * cosA) * scale
                                            val newMx = (mxPx / curW).coerceIn(0.02f, 0.98f)
                                            val newMy = (myPx / curH).coerceIn(0.02f, 0.98f)
                                            currentOnLinearChange(
                                                m.copy(
                                                    enabled = true,
                                                    startX = (newMx - rHx / curW).coerceIn(-0.20f, 1.20f),
                                                    startY = (newMy - rHy / curH).coerceIn(-0.20f, 1.20f),
                                                    endX = (newMx + rHx / curW).coerceIn(-0.20f, 1.20f),
                                                    endY = (newMy + rHy / curH).coerceIn(-0.20f, 1.20f),
                                                )
                                            )
                                        }
                                    }
                                    continue
                                }

                                // If second finger lifted mid-gesture, ignore residual 1-finger delta until all lift
                                if (twoFingerLocked) {
                                    activeChanges.forEach { it.consume() }
                                    continue
                                }

                                if (selectedHandle == ActiveMaskHandle.NONE) {
                                    continue
                                }

                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: activeChanges.firstOrNull()
                                    ?: break
                                if (!change.pressed) break

                                val delta = change.positionChange()
                                change.consume()
                                if (delta == Offset.Zero) continue

                                val curW = currentScreenW.coerceAtLeast(1f)
                                val curH = currentScreenH.coerceAtLeast(1f)
                                val dnx = delta.x / curW
                                val dny = delta.y / curH

                                when (selectedHandle) {
                                    ActiveMaskHandle.LINEAR_START -> {
                                        val m = currentLinear
                                        val nx = (m.startX + dnx).coerceIn(-0.20f, 1.20f)
                                        val ny = (m.startY + dny).coerceIn(-0.20f, 1.20f)
                                        if (hypot(m.endX - nx, m.endY - ny) >= 0.06f) {
                                            currentOnLinearChange(
                                                m.copy(enabled = true, startX = nx, startY = ny)
                                            )
                                        }
                                    }
                                    ActiveMaskHandle.LINEAR_END -> {
                                        val m = currentLinear
                                        val nx = (m.endX + dnx).coerceIn(-0.20f, 1.20f)
                                        val ny = (m.endY + dny).coerceIn(-0.20f, 1.20f)
                                        if (hypot(nx - m.startX, ny - m.startY) >= 0.06f) {
                                            currentOnLinearChange(
                                                m.copy(enabled = true, endX = nx, endY = ny)
                                            )
                                        }
                                    }
                                    ActiveMaskHandle.LINEAR_MOVE -> {
                                        val m = currentLinear
                                        val curMidX = (m.startX + m.endX) * 0.5f
                                        val curMidY = (m.startY + m.endY) * 0.5f
                                        val nextMidX = (curMidX + dnx).coerceIn(0.02f, 0.98f)
                                        val nextMidY = (curMidY + dny).coerceIn(0.02f, 0.98f)
                                        val shiftX = nextMidX - curMidX
                                        val shiftY = nextMidY - curMidY
                                        currentOnLinearChange(
                                            m.copy(
                                                enabled = true,
                                                startX = m.startX + shiftX,
                                                startY = m.startY + shiftY,
                                                endX = m.endX + shiftX,
                                                endY = m.endY + shiftY,
                                            )
                                        )
                                    }
                                    ActiveMaskHandle.RADIAL_CENTER -> {
                                        val r = currentRadial
                                        currentOnRadialChange(
                                            r.copy(
                                                enabled = true,
                                                centerX = (r.centerX + dnx).coerceIn(0.02f, 0.98f),
                                                centerY = (r.centerY + dny).coerceIn(0.02f, 0.98f),
                                            )
                                        )
                                    }
                                    ActiveMaskHandle.RADIAL_RIGHT -> {
                                        val r = currentRadial
                                        val rad = r.rotationDegrees * (PI / 180.0)
                                        val cosA = cos(rad).toFloat()
                                        val sinA = sin(rad).toFloat()
                                        val projPx = delta.x * cosA + delta.y * sinA
                                        val newRx = (r.radiusX + projPx / curW).coerceIn(0.05f, 1.15f)
                                        currentOnRadialChange(r.copy(enabled = true, radiusX = newRx))
                                    }
                                    ActiveMaskHandle.RADIAL_BOTTOM -> {
                                        val r = currentRadial
                                        val rad = r.rotationDegrees * (PI / 180.0)
                                        val cosA = cos(rad).toFloat()
                                        val sinA = sin(rad).toFloat()
                                        val projPx = -delta.x * sinA + delta.y * cosA
                                        val newRy = (r.radiusY + projPx / curH).coerceIn(0.05f, 1.15f)
                                        currentOnRadialChange(r.copy(enabled = true, radiusY = newRy))
                                    }
                                    ActiveMaskHandle.NONE -> Unit
                                }
                            }
                        } finally {
                            draggedHandle = ActiveMaskHandle.NONE
                            isTwoFingerTransform = false
                            if (didMaskMutate) {
                                currentOnInteractionActive(false)
                                currentOnDragFinished()
                            }
                        }
                    }
                },
        ) {
            if (hideGuides) return@Canvas

            val dash = PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 7.dp.toPx()), 0f)
            val haloColor = Color.Black.copy(alpha = 0.55f)

            when (activeMaskKind) {
                LocalMaskKind.LINEAR -> {
                    val sx = screenLeft + linearMask.startX * screenW
                    val sy = screenTop + linearMask.startY * screenH
                    val ex = screenLeft + linearMask.endX * screenW
                    val ey = screenTop + linearMask.endY * screenH
                    val mx = (sx + ex) * 0.5f
                    val my = (sy + ey) * 0.5f

                    val vx = ex - sx
                    val vy = ey - sy
                    val len = hypot(vx, vy).coerceAtLeast(1f)
                    val px = -vy / len
                    val py = vx / len
                    val lineHalf = (screenW + screenH) * 0.65f

                    drawLine(
                        color = haloColor,
                        start = Offset(sx - px * lineHalf, sy - py * lineHalf),
                        end = Offset(sx + px * lineHalf, sy + py * lineHalf),
                        strokeWidth = 2.8.dp.toPx(),
                    )
                    drawLine(
                        color = tertiary.copy(alpha = 0.92f),
                        start = Offset(sx - px * lineHalf, sy - py * lineHalf),
                        end = Offset(sx + px * lineHalf, sy + py * lineHalf),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = dash,
                    )

                    drawLine(
                        color = haloColor,
                        start = Offset(ex - px * lineHalf, ey - py * lineHalf),
                        end = Offset(ex + px * lineHalf, ey + py * lineHalf),
                        strokeWidth = 2.4.dp.toPx(),
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = Offset(ex - px * lineHalf, ey - py * lineHalf),
                        end = Offset(ex + px * lineHalf, ey + py * lineHalf),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dash,
                    )

                    drawLine(
                        color = haloColor,
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 3.dp.toPx(),
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.92f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 1.5.dp.toPx(),
                    )

                    val midR = if (draggedHandle == ActiveMaskHandle.LINEAR_MOVE) 9.dp.toPx() else 7.dp.toPx()
                    drawCircle(haloColor, radius = midR + 2.dp.toPx(), center = Offset(mx, my))
                    drawCircle(Color.White.copy(alpha = 0.95f), radius = midR, center = Offset(mx, my))
                    drawCircle(Color(0xFF141418), radius = midR - 2.2.dp.toPx(), center = Offset(mx, my))

                    val startR = if (draggedHandle == ActiveMaskHandle.LINEAR_START) 13.dp.toPx() else 10.5.dp.toPx()
                    drawCircle(haloColor, radius = startR + 2.2.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(tertiary, radius = startR, center = Offset(sx, sy))
                    drawCircle(Color(0xFF101012), radius = startR * 0.42f, center = Offset(sx, sy))

                    val endR = if (draggedHandle == ActiveMaskHandle.LINEAR_END) 13.dp.toPx() else 10.5.dp.toPx()
                    drawCircle(haloColor, radius = endR + 2.2.dp.toPx(), center = Offset(ex, ey))
                    drawCircle(Color.White, radius = endR, center = Offset(ex, ey))
                    drawCircle(primary, radius = endR * 0.45f, center = Offset(ex, ey))
                }

                LocalMaskKind.RADIAL -> {
                    val cx = screenLeft + radialMask.centerX * screenW
                    val cy = screenTop + radialMask.centerY * screenH
                    val rxPx = (radialMask.radiusX * screenW).coerceAtLeast(12f)
                    val ryPx = (radialMask.radiusY * screenH).coerceAtLeast(12f)
                    val innerFrac = (1f - radialMask.feather.coerceIn(0.05f, 0.95f) * 0.85f).coerceIn(0.06f, 0.94f)
                    val irx = rxPx * innerFrac
                    val iry = ryPx * innerFrac

                    rotate(degrees = radialMask.rotationDegrees, pivot = Offset(cx, cy)) {
                        val outerTopLeft = Offset(cx - rxPx, cy - ryPx)
                        val outerSize = Size(rxPx * 2f, ryPx * 2f)
                        drawOval(
                            color = haloColor,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 3.dp.toPx()),
                        )
                        drawOval(
                            color = if (radialMask.invert) tertiary else Color.White.copy(alpha = 0.94f),
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )

                        drawOval(
                            color = Color.White.copy(alpha = 0.65f),
                            topLeft = Offset(cx - irx, cy - iry),
                            size = Size(irx * 2f, iry * 2f),
                            style = Stroke(width = 1.1.dp.toPx(), pathEffect = dash),
                        )

                        if (isInteracting || abs(radialMask.rotationDegrees) > 0.5f) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.34f),
                                start = Offset(cx - rxPx, cy),
                                end = Offset(cx + rxPx, cy),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dash,
                            )
                        }

                        val cR = if (draggedHandle == ActiveMaskHandle.RADIAL_CENTER) 13.dp.toPx() else 10.5.dp.toPx()
                        drawCircle(haloColor, radius = cR + 2.2.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(tertiary, radius = cR, center = Offset(cx, cy))
                        drawCircle(Color(0xFF101012), radius = cR * 0.42f, center = Offset(cx, cy))

                        val rR = if (draggedHandle == ActiveMaskHandle.RADIAL_RIGHT) 11.dp.toPx() else 8.5.dp.toPx()
                        drawCircle(haloColor, radius = rR + 2.dp.toPx(), center = Offset(cx + rxPx, cy))
                        drawCircle(Color.White, radius = rR, center = Offset(cx + rxPx, cy))
                        drawCircle(primary, radius = rR * 0.42f, center = Offset(cx + rxPx, cy))

                        val bR = if (draggedHandle == ActiveMaskHandle.RADIAL_BOTTOM) 11.dp.toPx() else 8.5.dp.toPx()
                        drawCircle(haloColor, radius = bR + 2.dp.toPx(), center = Offset(cx, cy + ryPx))
                        drawCircle(Color.White, radius = bR, center = Offset(cx, cy + ryPx))
                        drawCircle(primary, radius = bR * 0.42f, center = Offset(cx, cy + ryPx))
                    }
                }
            }
        }

        // Floating readout badge while transforming the mask on full canvas
        AnimatedVisibility(
            visible = isInteracting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp),
        ) {
            val readout = when (activeMaskKind) {
                LocalMaskKind.RADIAL -> {
                    val deg = radialMask.rotationDegrees.roundToInt()
                    val scalePct = ((radialMask.radiusX + radialMask.radiusY) * 0.5f / 0.32f * 100f).roundToInt()
                    String.format(Locale.US, "Angle %+d° • Size %d%%", deg, scalePct)
                }
                LocalMaskKind.LINEAR -> {
                    val dx = (linearMask.endX - linearMask.startX) * bitmapWidth.toFloat()
                    val dy = (linearMask.endY - linearMask.startY) * bitmapHeight.toFloat()
                    val deg = (atan2(dy, dx) * (180.0 / PI)).roundToInt()
                    String.format(Locale.US, "Direction %+d°", deg)
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF141418).copy(alpha = 0.88f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .border(1.dp, tertiary.copy(alpha = 0.50f), RoundedCornerShape(50))
                    .testTag("mask_gesture_readout"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RotateRight,
                        contentDescription = null,
                        tint = tertiary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = readout,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
