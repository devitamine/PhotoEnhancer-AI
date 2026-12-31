package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.HistogramData
import com.example.data.CurvePoint
import com.example.data.ToneCurveChannel
import com.example.data.ToneCurvePreset
import com.example.data.ToneCurveProcessor
import com.example.data.ToneCurveState
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Interactive 4-channel (RGB / R / G / B) spline Tone Curve editor with faint histogram backdrop,
 * tap-to-add, drag-to-adjust, double-tap-to-remove points, and quick curve presets.
 */
@Composable
fun ToneCurveControl(
    toneCurve: ToneCurveState,
    histogramData: HistogramData?,
    onCurveChange: (ToneCurveState, Boolean) -> Unit,
    onResetChannel: (ToneCurveChannel) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
    canvasHeight: Dp = 176.dp,
    compact: Boolean = false,
) {
    var activeChannel by remember { mutableStateOf(ToneCurveChannel.RGB) }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPointIdx by remember { mutableIntStateOf(-1) }

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant

    val channelColor = remember(activeChannel, primary) {
        when (activeChannel) {
            ToneCurveChannel.RGB -> Color(0xFFF3F4F8)
            ToneCurveChannel.RED -> Color(0xFFFF5E62)
            ToneCurveChannel.GREEN -> Color(0xFF4ADE80)
            ToneCurveChannel.BLUE -> Color(0xFF60A5FA)
        }
    }

    val activePoints = toneCurve.pointsFor(activeChannel)
    val latestCurve by rememberUpdatedState(toneCurve)
    val latestChannel by rememberUpdatedState(activeChannel)
    val latestOnChange by rememberUpdatedState(onCurveChange)

    val sampledValues = remember(activePoints) {
        ToneCurveProcessor.sampleCurveNormalized(activePoints, sampleCount = 72)
    }

    val histBins = remember(histogramData, activeChannel) {
        when (activeChannel) {
            ToneCurveChannel.RGB -> histogramData?.luma
            ToneCurveChannel.RED -> histogramData?.red
            ToneCurveChannel.GREEN -> histogramData?.green
            ToneCurveChannel.BLUE -> histogramData?.blue
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tone_curve_control"),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        // Channel selector pills + Reset All button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ToneCurveChannel.entries.forEach { channel ->
                val selected = channel == activeChannel
                val dirty = toneCurve.isChannelModified(channel)
                val dotColor = when (channel) {
                    ToneCurveChannel.RGB -> Color.White
                    ToneCurveChannel.RED -> Color(0xFFFF5E62)
                    ToneCurveChannel.GREEN -> Color(0xFF4ADE80)
                    ToneCurveChannel.BLUE -> Color(0xFF60A5FA)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) dotColor.copy(alpha = 0.20f) else onSurface.copy(alpha = 0.06f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) dotColor.copy(alpha = 0.85f) else onSurface.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable(role = Role.Tab) {
                            activeChannel = channel
                            draggedIndex = -1
                        }
                        .testTag("tone_curve_channel_${channel.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (dirty) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                        Text(
                            text = channel.shortLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.5.sp,
                            ),
                            color = if (selected) onSurface else onSurfaceMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (toneCurve.isChannelModified(activeChannel)) {
                        onResetChannel(activeChannel)
                    } else {
                        onResetAll()
                    }
                },
                enabled = toneCurve.isModified,
                modifier = Modifier
                    .semantics {
                        contentDescription = if (toneCurve.isChannelModified(activeChannel)) {
                            "Reset active curve channel"
                        } else {
                            "Reset all tone curves"
                        }
                    }
                    .testTag("tone_curve_reset_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (toneCurve.isModified) primary else onSurfaceMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Interactive Spline Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0C0C10))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .testTag("tone_curve_canvas"),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .pointerInput(Unit) {
                        val hitPx = with(density) { 24.dp.toPx() }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val curChannel = latestChannel
                            val curPts = latestCurve.pointsFor(curChannel).toMutableList()

                            // Locate nearest control point
                            var hitIdx = -1
                            var minDist = hitPx
                            curPts.forEachIndexed { idx, pt ->
                                val px = pt.x * w
                                val py = (1f - pt.y) * h
                                val d = hypot(down.position.x - px, down.position.y - py)
                                if (d < minDist) {
                                    minDist = d
                                    hitIdx = idx
                                }
                            }

                            val now = System.currentTimeMillis()
                            if (hitIdx != -1) {
                                // Double-tap removes interior point (or resets endpoint)
                                if (hitIdx == lastTapPointIdx && now - lastTapTimeMs < 320L) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (hitIdx == 0) {
                                        curPts[0] = CurvePoint(0f, 0f)
                                    } else if (hitIdx == curPts.lastIndex) {
                                        curPts[curPts.lastIndex] = CurvePoint(1f, 1f)
                                    } else {
                                        curPts.removeAt(hitIdx)
                                    }
                                    lastTapPointIdx = -1
                                    draggedIndex = -1
                                    latestOnChange(latestCurve.withPoints(curChannel, curPts), true)
                                    return@awaitEachGesture
                                }
                                lastTapPointIdx = hitIdx
                                lastTapTimeMs = now
                            } else {
                                // Add a new point where user tapped (if below max point limit)
                                lastTapPointIdx = -1
                                if (curPts.size < ToneCurveState.MAX_POINTS_PER_CHANNEL) {
                                    val nx = (down.position.x / w).coerceIn(0.04f, 0.96f)
                                    val ny = (1f - down.position.y / h).coerceIn(0f, 1f)
                                    val newPt = CurvePoint(nx, ny)
                                    val insertIdx = curPts.indexOfFirst { it.x > nx }.let {
                                        if (it <= 0) 1 else it
                                    }
                                    val tooClose = curPts.any { kotlin.math.abs(it.x - nx) < 0.035f }
                                    if (!tooClose) {
                                        curPts.add(insertIdx, newPt)
                                        hitIdx = insertIdx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnChange(latestCurve.withPoints(curChannel, curPts), false)
                                    }
                                }
                            }

                            if (hitIdx == -1) return@awaitEachGesture
                            draggedIndex = hitIdx

                            var didMutate = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull { it.pressed }
                                        ?: break
                                    if (!change.pressed) break
                                    change.consume()

                                    val latestPts = latestCurve.pointsFor(curChannel).toMutableList()
                                    val idx = hitIdx.coerceIn(0, latestPts.lastIndex)
                                    val targetY = (1f - change.position.y / h).coerceIn(0f, 1f)
                                    val updatedPt = when (idx) {
                                        0 -> CurvePoint(0f, targetY)
                                        latestPts.lastIndex -> CurvePoint(1f, targetY)
                                        else -> {
                                            val minX = latestPts[idx - 1].x + 0.035f
                                            val maxX = latestPts[idx + 1].x - 0.035f
                                            val targetX = (change.position.x / w).coerceIn(minX, maxX)
                                            CurvePoint(targetX, targetY)
                                        }
                                    }
                                    latestPts[idx] = updatedPt
                                    didMutate = true
                                    latestOnChange(latestCurve.withPoints(curChannel, latestPts), false)
                                }
                            } finally {
                                draggedIndex = -1
                                if (didMutate) {
                                    latestOnChange(latestCurve, true)
                                }
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height

                // Faint histogram backdrop matching active channel
                if (histBins != null && histBins.isNotEmpty()) {
                    var maxVal = 0.0001f
                    for (v in histBins) if (v > maxVal) maxVal = v
                    val histPath = Path().apply {
                        moveTo(0f, h)
                        val count = histBins.size
                        for (i in 0 until count) {
                            val x = (i.toFloat() / (count - 1).coerceAtLeast(1)) * w
                            val normH = (histBins[i] / maxVal).coerceIn(0f, 1f) * 0.85f
                            lineTo(x, h - normH * h)
                        }
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        path = histPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                channelColor.copy(alpha = 0.22f),
                                channelColor.copy(alpha = 0.04f),
                            ),
                        ),
                    )
                }

                // 4x4 rule-of-quarters studio grid
                val gridColor = Color.White.copy(alpha = 0.10f)
                for (i in 1..3) {
                    val f = i / 4f
                    drawLine(gridColor, Offset(w * f, 0f), Offset(w * f, h), strokeWidth = 1f)
                    drawLine(gridColor, Offset(0f, h * f), Offset(w, h * f), strokeWidth = 1f)
                }

                // Linear reference diagonal
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(0f, h),
                    end = Offset(w, 0f),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                )

                // Spline path + subtle under-glow
                val curvePath = Path().apply {
                    for (i in sampledValues.indices) {
                        val x = (i.toFloat() / (sampledValues.size - 1).coerceAtLeast(1)) * w
                        val y = (1f - sampledValues[i]) * h
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    path = curvePath,
                    color = channelColor.copy(alpha = 0.22f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = curvePath,
                    color = channelColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                // Control points
                activePoints.forEachIndexed { idx, pt ->
                    val cx = pt.x * w
                    val cy = (1f - pt.y) * h
                    val isDragged = idx == draggedIndex
                    val r = if (isDragged) 8.dp.toPx() else 5.8.dp.toPx()
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.65f),
                        radius = r + 2.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = if (isDragged) channelColor else Color(0xFF141418),
                        radius = r,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = channelColor,
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            // Subtle corner hint / live point coordinates readout
            val readoutText = if (draggedIndex in activePoints.indices) {
                val p = activePoints[draggedIndex]
                "In ${(p.x * 255f).roundToInt()} → Out ${(p.y * 255f).roundToInt()}"
            } else {
                "Tap to add • Double-tap point to remove"
            }
            Text(
                text = readoutText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = if (draggedIndex >= 0) 0.90f else 0.45f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        // Quick preset chips for active channel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneCurvePreset.entries.forEach { preset ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(onSurface.copy(alpha = 0.07f))
                        .border(1.dp, onSurface.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .clickable(role = Role.Button) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val pts = ToneCurveState.pointsForPreset(preset)
                            onCurveChange(toneCurve.withPoints(activeChannel, pts), true)
                        }
                        .padding(horizontal = 11.dp)
                        .testTag("tone_curve_preset_${preset.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr(preset.label, preset.labelPl),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = onSurface.copy(alpha = 0.88f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (toneCurve.isModified) {
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(primary.copy(alpha = 0.14f))
                        .border(1.dp, primary.copy(alpha = 0.42f), RoundedCornerShape(50))
                        .clickable(role = Role.Button) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetAll()
                        }
                        .padding(horizontal = 11.dp)
                        .testTag("tone_curve_reset_all_chip"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("Reset All", "Resetuj"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
