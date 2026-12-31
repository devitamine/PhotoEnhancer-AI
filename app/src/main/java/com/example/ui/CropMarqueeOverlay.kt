package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop169
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.ProColorAndMaskProcessor
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CropAspectMode(val label: String, val labelPl: String = label) {
    FREE("Free", "Dowolne"),
    ORIGINAL("Original", "Oryginał"),
    SQUARE("1:1"),
    PORTRAIT_4_5("4:5"),
    STORY_9_16("9:16"),
    WIDE_16_9("16:9"),
}

data class CropRegion(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = (right - left).coerceIn(0.05f, 1f)
    val height: Float get() = (bottom - top).coerceIn(0.05f, 1f)
    val isFullFrame: Boolean
        get() = left <= 0.004f && top <= 0.004f && right >= 0.996f && bottom >= 0.996f
}

private enum class CropDragTarget {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    TOP,
    RIGHT,
    BOTTOM,
    MOVE,
}

@Composable
fun CropMarqueeOverlay(
    sourceBitmap: Bitmap,
    initialCrop: CropRegion?,
    initialAspectMode: CropAspectMode,
    initialStraightenDegrees: Float = 0f,
    onRotate90: () -> Unit,
    onApplyCrop: (CropRegion?, CropAspectMode, Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onCancel)

    val sourceImage = remember(sourceBitmap) {
        sourceBitmap.prepareToDraw()
        sourceBitmap.asImageBitmap()
    }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var aspectMode by remember(sourceBitmap) { mutableStateOf(initialAspectMode) }
    var straightenDegrees by remember(sourceBitmap) {
        mutableFloatStateOf(initialStraightenDegrees.coerceIn(-25f, 25f))
    }
    var isStraightening by remember { mutableStateOf(false) }
    var activeDrag by remember { mutableStateOf(CropDragTarget.NONE) }

    // Fitted image rectangle inside the full crop canvas
    val imgRect = remember(canvasSize, sourceBitmap.width, sourceBitmap.height) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) {
            null
        } else {
            val topPad = with(density) { 74.dp.toPx() }
            val bottomPad = with(density) { 198.dp.toPx() }
            val sidePad = with(density) { 16.dp.toPx() }
            val availW = (canvasSize.width - sidePad * 2f).coerceAtLeast(64f)
            val availH = (canvasSize.height - topPad - bottomPad).coerceAtLeast(64f)
            val scale = min(availW / sourceBitmap.width.toFloat(), availH / sourceBitmap.height.toFloat())
            val w = sourceBitmap.width * scale
            val h = sourceBitmap.height * scale
            val l = (canvasSize.width - w) * 0.5f
            val t = topPad + (availH - h) * 0.5f
            FittedImageBounds(left = l, top = t, width = w, height = h)
        }
    }

    // Marquee coordinates in image-local pixels [0..imgW, 0..imgH]
    var cropLeft by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var cropTop by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var cropRight by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var cropBottom by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var initializedForBounds by remember(sourceBitmap) { mutableStateOf(false) }

    LaunchedEffect(imgRect, sourceBitmap) {
        val bounds = imgRect ?: return@LaunchedEffect
        if (!initializedForBounds) {
            val norm = initialCrop ?: CropRegion()
            cropLeft = (norm.left * bounds.width).coerceIn(0f, bounds.width)
            cropTop = (norm.top * bounds.height).coerceIn(0f, bounds.height)
            cropRight = (norm.right * bounds.width).coerceIn(cropLeft + 16f, bounds.width)
            cropBottom = (norm.bottom * bounds.height).coerceIn(cropTop + 16f, bounds.height)
            initializedForBounds = true
        }
    }

    fun targetAspectRatio(bounds: FittedImageBounds): Float? = when (aspectMode) {
        CropAspectMode.FREE -> null
        CropAspectMode.ORIGINAL -> bounds.width / bounds.height.coerceAtLeast(1f)
        CropAspectMode.SQUARE -> 1f
        CropAspectMode.PORTRAIT_4_5 -> 4f / 5f
        CropAspectMode.STORY_9_16 -> 9f / 16f
        CropAspectMode.WIDE_16_9 -> 16f / 9f
    }

    fun applyAspectSnap(mode: CropAspectMode, bounds: FittedImageBounds) {
        aspectMode = mode
        val ratio = when (mode) {
            CropAspectMode.FREE -> return
            CropAspectMode.ORIGINAL -> bounds.width / bounds.height.coerceAtLeast(1f)
            CropAspectMode.SQUARE -> 1f
            CropAspectMode.PORTRAIT_4_5 -> 4f / 5f
            CropAspectMode.STORY_9_16 -> 9f / 16f
            CropAspectMode.WIDE_16_9 -> 16f / 9f
        }
        val curW = (cropRight - cropLeft).coerceAtLeast(32f)
        val curH = (cropBottom - cropTop).coerceAtLeast(32f)
        val cx = (cropLeft + cropRight) * 0.5f
        val cy = (cropTop + cropBottom) * 0.5f

        val isNearFull = curW >= bounds.width * 0.94f && curH >= bounds.height * 0.94f
        var newW: Float
        var newH: Float
        if (isNearFull) {
            if (bounds.width / bounds.height > ratio) {
                newH = bounds.height
                newW = newH * ratio
            } else {
                newW = bounds.width
                newH = newW / ratio
            }
        } else {
            val area = curW * curH
            newW = kotlin.math.sqrt(area * ratio)
            newH = newW / ratio
            if (newW > bounds.width) {
                newW = bounds.width
                newH = newW / ratio
            }
            if (newH > bounds.height) {
                newH = bounds.height
                newW = newH * ratio
            }
        }

        val minSide = with(density) { 48.dp.toPx() }.coerceAtMost(min(bounds.width, bounds.height) * 0.5f)
        if (newW < minSide) {
            newW = minSide
            newH = newW / ratio
        }
        if (newH < minSide) {
            newH = minSide
            newW = newH * ratio
        }

        var l = cx - newW * 0.5f
        var t = cy - newH * 0.5f
        if (l < 0f) l = 0f
        if (t < 0f) t = 0f
        if (l + newW > bounds.width) l = (bounds.width - newW).coerceAtLeast(0f)
        if (t + newH > bounds.height) t = (bounds.height - newH).coerceAtLeast(0f)

        cropLeft = l
        cropTop = t
        cropRight = (l + newW).coerceAtMost(bounds.width)
        cropBottom = (t + newH).coerceAtMost(bounds.height)
    }

    val currentNormalized = remember(imgRect, cropLeft, cropTop, cropRight, cropBottom) {
        val b = imgRect
        if (b == null || b.width <= 1f || b.height <= 1f) {
            CropRegion()
        } else {
            CropRegion(
                left = (cropLeft / b.width).coerceIn(0f, 1f),
                top = (cropTop / b.height).coerceIn(0f, 1f),
                right = (cropRight / b.width).coerceIn(0f, 1f),
                bottom = (cropBottom / b.height).coerceIn(0f, 1f),
            )
        }
    }

    val cropOutW = (currentNormalized.width * sourceBitmap.width).roundToInt().coerceAtLeast(1)
    val cropOutH = (currentNormalized.height * sourceBitmap.height).roundToInt().coerceAtLeast(1)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { canvasSize = it }
            .testTag("crop_marquee_overlay"),
    ) {
        val bounds = imgRect
        if (bounds != null) {
            val previewZoom = ProColorAndMaskProcessor.computeAutoFillZoom(
                width = sourceBitmap.width,
                height = sourceBitmap.height,
                degrees = straightenDegrees,
            )
            Box(
                modifier = Modifier
                    .padding(
                        start = with(density) { bounds.left.toDp() },
                        top = with(density) { bounds.top.toDp() },
                    )
                    .size(
                        width = with(density) { bounds.width.toDp() },
                        height = with(density) { bounds.height.toDp() },
                    )
                    .clipToBounds(),
            ) {
                Image(
                    bitmap = sourceImage,
                    contentDescription = tr("Photo to crop and straighten", "Zdjęcie do kadrowania i prostowania"),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = straightenDegrees
                            scaleX = previewZoom
                            scaleY = previewZoom
                        },
                )
            }

            val accentColor = MaterialTheme.colorScheme.tertiary
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(bounds, aspectMode) {
                        val cornerHit = 32.dp.toPx()
                        val edgeHit = 24.dp.toPx()
                        val minSide = 54.dp.toPx().coerceAtMost(min(bounds.width, bounds.height) * 0.45f)

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val px = down.position.x - bounds.left
                            val py = down.position.y - bounds.top

                            val target = detectDragTarget(
                                x = px,
                                y = py,
                                left = cropLeft,
                                top = cropTop,
                                right = cropRight,
                                bottom = cropBottom,
                                cornerRadius = cornerHit,
                                edgeRadius = edgeHit,
                            )
                            activeDrag = target
                            if (target == CropDragTarget.NONE) return@awaitEachGesture

                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val lockedAspect = targetAspectRatio(bounds)

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed) break

                                    val delta = change.positionChange()
                                    change.consume()
                                    if (delta == Offset.Zero) continue

                                    val updated = applyMarqueeDrag(
                                        target = target,
                                        dx = delta.x,
                                        dy = delta.y,
                                        left = cropLeft,
                                        top = cropTop,
                                        right = cropRight,
                                        bottom = cropBottom,
                                        maxW = bounds.width,
                                        maxH = bounds.height,
                                        minSide = minSide,
                                        lockedAspect = lockedAspect,
                                    )
                                    cropLeft = updated.left
                                    cropTop = updated.top
                                    cropRight = updated.right
                                    cropBottom = updated.bottom
                                }
                            } finally {
                                activeDrag = CropDragTarget.NONE
                            }
                        }
                    },
            ) {
                val absLeft = bounds.left + cropLeft
                val absTop = bounds.top + cropTop
                val absRight = bounds.left + cropRight
                val absBottom = bounds.top + cropBottom
                val boxW = (absRight - absLeft).coerceAtLeast(1f)
                val boxH = (absBottom - absTop).coerceAtLeast(1f)

                val scrim = Color.Black.copy(alpha = 0.64f)
                if (cropTop > 0f) {
                    drawRect(scrim, Offset(bounds.left, bounds.top), Size(bounds.width, cropTop))
                }
                if (cropBottom < bounds.height) {
                    drawRect(
                        scrim,
                        Offset(bounds.left, absBottom),
                        Size(bounds.width, bounds.height - cropBottom),
                    )
                }
                if (cropLeft > 0f) {
                    drawRect(scrim, Offset(bounds.left, absTop), Size(cropLeft, boxH))
                }
                if (cropRight < bounds.width) {
                    drawRect(
                        scrim,
                        Offset(absRight, absTop),
                        Size(bounds.width - cropRight, boxH),
                    )
                }

                val gridColor = Color.White.copy(
                    alpha = when {
                        isStraightening -> 0.54f
                        activeDrag != CropDragTarget.NONE -> 0.48f
                        else -> 0.28f
                    }
                )
                val gridStroke = 0.8.dp.toPx()
                val subdivisions = if (isStraightening) 5 else 3
                for (k in 1 until subdivisions) {
                    val frac = k.toFloat() / subdivisions.toFloat()
                    val gx = absLeft + boxW * frac
                    val gy = absTop + boxH * frac
                    drawLine(gridColor, Offset(gx, absTop), Offset(gx, absBottom), gridStroke)
                    drawLine(gridColor, Offset(absLeft, gy), Offset(absRight, gy), gridStroke)
                }
                if (isStraightening) {
                    val midY = absTop + boxH * 0.5f
                    drawLine(
                        color = accentColor.copy(alpha = 0.82f),
                        start = Offset(absLeft, midY),
                        end = Offset(absRight, midY),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                }

                drawRect(
                    color = Color.White.copy(alpha = 0.94f),
                    topLeft = Offset(absLeft, absTop),
                    size = Size(boxW, boxH),
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                val handleLen = min(20.dp.toPx(), min(boxW, boxH) * 0.30f)
                val handleStroke = 3.2.dp.toPx()
                val handleColor = if (activeDrag != CropDragTarget.NONE) accentColor else Color.White

                drawLine(handleColor, Offset(absLeft, absTop), Offset(absLeft + handleLen, absTop), handleStroke)
                drawLine(handleColor, Offset(absLeft, absTop), Offset(absLeft, absTop + handleLen), handleStroke)
                drawLine(handleColor, Offset(absRight - handleLen, absTop), Offset(absRight, absTop), handleStroke)
                drawLine(handleColor, Offset(absRight, absTop), Offset(absRight, absTop + handleLen), handleStroke)
                drawLine(handleColor, Offset(absLeft, absBottom - handleLen), Offset(absLeft, absBottom), handleStroke)
                drawLine(handleColor, Offset(absLeft, absBottom), Offset(absLeft + handleLen, absBottom), handleStroke)
                drawLine(handleColor, Offset(absRight - handleLen, absBottom), Offset(absRight, absBottom), handleStroke)
                drawLine(handleColor, Offset(absRight, absBottom - handleLen), Offset(absRight, absBottom), handleStroke)

                val edgeBar = min(22.dp.toPx(), min(boxW, boxH) * 0.28f)
                val cx = (absLeft + absRight) * 0.5f
                val cy = (absTop + absBottom) * 0.5f
                drawLine(handleColor, Offset(cx - edgeBar * 0.5f, absTop), Offset(cx + edgeBar * 0.5f, absTop), handleStroke)
                drawLine(handleColor, Offset(cx - edgeBar * 0.5f, absBottom), Offset(cx + edgeBar * 0.5f, absBottom), handleStroke)
                drawLine(handleColor, Offset(absLeft, cy - edgeBar * 0.5f), Offset(absLeft, cy + edgeBar * 0.5f), handleStroke)
                drawLine(handleColor, Offset(absRight, cy - edgeBar * 0.5f), Offset(absRight, cy + edgeBar * 0.5f), handleStroke)
            }
        }

        // Top info bar: cropped resolution + Rotate 90° + Reset
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF141418).copy(alpha = 0.88f),
                modifier = Modifier
                    .height(48.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50)),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    val topMeta = if (abs(straightenDegrees) > 0.05f) {
                        val degStr = String.format(Locale.US, "%+.1f°", straightenDegrees)
                        "${cropOutW}×${cropOutH} • $degStr"
                    } else {
                        "${cropOutW}×${cropOutH} • ${tr(aspectMode.label, aspectMode.labelPl)}"
                    }
                    Text(
                        text = topMeta,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if ((!currentNormalized.isFullFrame || abs(straightenDegrees) > 0.05f) && imgRect != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF141418).copy(alpha = 0.88f),
                        modifier = Modifier
                            .height(48.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .clickable(role = Role.Button) {
                                cropLeft = 0f
                                cropTop = 0f
                                cropRight = imgRect.width
                                cropBottom = imgRect.height
                                aspectMode = CropAspectMode.FREE
                                straightenDegrees = 0f
                            }
                            .testTag("crop_reset_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = tr("Reset crop and straighten", "Resetuj kadrowanie i prostowanie"),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = tr("Reset", "Reset"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF141418).copy(alpha = 0.88f),
                    modifier = Modifier
                        .height(48.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRotate90()
                        }
                        .testTag("crop_rotate_90_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Rotate90DegreesCw,
                            contentDescription = tr("Rotate 90 degrees", "Obróć o 90 stopni"),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = tr("Rotate 90°", "Obróć 90°"),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // Bottom Crop Control Bar: Horizon Straighten + Aspect modes + Cancel / Apply
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Precision Horizon Straighten Bar (-25°..+25°) with auto-fill zoom preview
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141418).copy(alpha = 0.90f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val hasTilt = abs(straightenDegrees) > 0.05f
                    val degLabel = if (hasTilt) {
                        String.format(Locale.US, "%+.1f°", straightenDegrees)
                    } else {
                        "0.0°"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (hasTilt) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                                } else {
                                    Color.White.copy(alpha = 0.06f)
                                }
                            )
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    if (hasTilt) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        straightenDegrees = 0f
                                    }
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("crop_straighten_value"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = tr("Reset horizon straighten", "Wyzeruj prostowanie horyzontu"),
                            tint = if (hasTilt) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = degLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasTilt) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.90f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.36f)),
                        )
                        Slider(
                            value = straightenDegrees,
                            onValueChange = { raw ->
                                isStraightening = true
                                val snapped = if (abs(raw) < 0.35f) 0f else (raw * 10f).roundToInt() / 10f
                                if (snapped == 0f && straightenDegrees != 0f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                straightenDegrees = snapped.coerceIn(-25f, 25f)
                            },
                            onValueChangeFinished = { isStraightening = false },
                            valueRange = -25f..25f,
                            colors = SliderDefaults.colors(
                                thumbColor = if (hasTilt) MaterialTheme.colorScheme.tertiary else Color.White,
                                activeTrackColor = if (hasTilt) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("crop_straighten_slider"),
                        )
                    }
                }
            }

            // Scrollable Aspect Ratio Selector (Free | Original | 1:1 | 4:5 | 9:16 | 16:9)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CropAspectChip(
                    label = tr(CropAspectMode.FREE.label, CropAspectMode.FREE.labelPl),
                    icon = Icons.Rounded.CropFree,
                    selected = aspectMode == CropAspectMode.FREE,
                    onClick = { imgRect?.let { applyAspectSnap(CropAspectMode.FREE, it) } },
                    testTag = "crop_aspect_free",
                )
                CropAspectChip(
                    label = tr(CropAspectMode.ORIGINAL.label, CropAspectMode.ORIGINAL.labelPl),
                    icon = Icons.Rounded.AspectRatio,
                    selected = aspectMode == CropAspectMode.ORIGINAL,
                    onClick = { imgRect?.let { applyAspectSnap(CropAspectMode.ORIGINAL, it) } },
                    testTag = "crop_aspect_original",
                )
                CropAspectChip(
                    label = tr(CropAspectMode.SQUARE.label, CropAspectMode.SQUARE.labelPl),
                    icon = Icons.Rounded.CropSquare,
                    selected = aspectMode == CropAspectMode.SQUARE,
                    onClick = { imgRect?.let { applyAspectSnap(CropAspectMode.SQUARE, it) } },
                    testTag = "crop_aspect_square",
                )
                CropAspectChip(
                    label = tr("4:5 Portrait", "4:5 Portret"),
                    icon = Icons.Rounded.CropPortrait,
                    selected = aspectMode == CropAspectMode.PORTRAIT_4_5,
                    onClick = { imgRect?.let { applyAspectSnap(CropAspectMode.PORTRAIT_4_5, it) } },
                    testTag = "crop_aspect_4_5",
                )
                CropAspectChip(
                    label = tr("9:16 Story", "9:16 Relacja"),
                    icon = Icons.Rounded.StayCurrentPortrait,
                    selected = aspectMode == CropAspectMode.STORY_9_16,
                    onClick = { imgRect?.let { applyAspectSnap(CropAspectMode.STORY_9_16, it) } },
                    testTag = "crop_aspect_9_16",
                )
                CropAspectChip(
                    label = CropAspectMode.WIDE_16_9.label,
                    icon = Icons.Rounded.Crop169,
                    selected = aspectMode == CropAspectMode.WIDE_16_9,
                    onClick = { imgRect?.let { applyAspectSnap(CropAspectMode.WIDE_16_9, it) } },
                    testTag = "crop_aspect_16_9",
                )
            }

            // Confirm / Cancel row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF18181D).copy(alpha = 0.92f),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onCancel)
                        .testTag("crop_cancel_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Cancel crop", "Anuluj kadrowanie"),
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Cancel", "Anuluj"),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button) {
                            val resultCrop = if (currentNormalized.isFullFrame) null else currentNormalized
                            val finalAngle = straightenDegrees.coerceIn(-25f, 25f).let {
                                if (abs(it) <= 0.05f) 0f else (it * 10f).roundToInt() / 10f
                            }
                            onApplyCrop(resultCrop, aspectMode, finalAngle)
                        }
                        .testTag("crop_apply_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = tr("Apply crop", "Zastosuj kadrowanie"),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Apply", "Zastosuj"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CropAspectChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.tertiary
        } else {
            Color(0xFF15151A).copy(alpha = 0.88f)
        },
        modifier = modifier
            .height(48.dp)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(50),
            )
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color(0xFF101012) else Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color(0xFF101012) else Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private data class FittedImageBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

private fun detectDragTarget(
    x: Float,
    y: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cornerRadius: Float,
    edgeRadius: Float,
): CropDragTarget {
    val corners = listOf(
        CropDragTarget.TOP_LEFT to hypot(x - left, y - top),
        CropDragTarget.TOP_RIGHT to hypot(x - right, y - top),
        CropDragTarget.BOTTOM_LEFT to hypot(x - left, y - bottom),
        CropDragTarget.BOTTOM_RIGHT to hypot(x - right, y - bottom),
    )
    val bestCorner = corners.minBy { it.second }
    if (bestCorner.second <= cornerRadius) return bestCorner.first

    if (y in (top - edgeRadius)..(bottom + edgeRadius)) {
        val dLeft = abs(x - left)
        val dRight = abs(x - right)
        if (dLeft <= edgeRadius && dLeft <= dRight) return CropDragTarget.LEFT
        if (dRight <= edgeRadius) return CropDragTarget.RIGHT
    }
    if (x in (left - edgeRadius)..(right + edgeRadius)) {
        val dTop = abs(y - top)
        val dBottom = abs(y - bottom)
        if (dTop <= edgeRadius && dTop <= dBottom) return CropDragTarget.TOP
        if (dBottom <= edgeRadius) return CropDragTarget.BOTTOM
    }
    if (x in left..right && y in top..bottom) {
        return CropDragTarget.MOVE
    }
    return CropDragTarget.NONE
}

private fun applyMarqueeDrag(
    target: CropDragTarget,
    dx: Float,
    dy: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    maxW: Float,
    maxH: Float,
    minSide: Float,
    lockedAspect: Float?,
): CropRegion {
    if (target == CropDragTarget.MOVE) {
        val w = right - left
        val h = bottom - top
        val nl = (left + dx).coerceIn(0f, (maxW - w).coerceAtLeast(0f))
        val nt = (top + dy).coerceIn(0f, (maxH - h).coerceAtLeast(0f))
        return CropRegion(nl, nt, nl + w, nt + h)
    }

    if (lockedAspect == null) {
        var nl = left
        var nt = top
        var nr = right
        var nb = bottom
        when (target) {
            CropDragTarget.TOP_LEFT -> {
                nl = (left + dx).coerceIn(0f, right - minSide)
                nt = (top + dy).coerceIn(0f, bottom - minSide)
            }
            CropDragTarget.TOP_RIGHT -> {
                nr = (right + dx).coerceIn(left + minSide, maxW)
                nt = (top + dy).coerceIn(0f, bottom - minSide)
            }
            CropDragTarget.BOTTOM_LEFT -> {
                nl = (left + dx).coerceIn(0f, right - minSide)
                nb = (bottom + dy).coerceIn(top + minSide, maxH)
            }
            CropDragTarget.BOTTOM_RIGHT -> {
                nr = (right + dx).coerceIn(left + minSide, maxW)
                nb = (bottom + dy).coerceIn(top + minSide, maxH)
            }
            CropDragTarget.LEFT -> nl = (left + dx).coerceIn(0f, right - minSide)
            CropDragTarget.RIGHT -> nr = (right + dx).coerceIn(left + minSide, maxW)
            CropDragTarget.TOP -> nt = (top + dy).coerceIn(0f, bottom - minSide)
            CropDragTarget.BOTTOM -> nb = (bottom + dy).coerceIn(top + minSide, maxH)
            else -> Unit
        }
        return CropRegion(nl, nt, nr, nb)
    }

    val minW = max(minSide, minSide * lockedAspect)
    val minH = minW / lockedAspect

    return when (target) {
        CropDragTarget.TOP_LEFT -> {
            val anchorX = right
            val anchorY = bottom
            val candW = max(anchorX - (left + dx), (anchorY - (top + dy)) * lockedAspect)
            val maxAllowW = min(anchorX, anchorY * lockedAspect)
            val w = candW.coerceIn(minW.coerceAtMost(maxAllowW), maxAllowW)
            val h = w / lockedAspect
            CropRegion(anchorX - w, anchorY - h, anchorX, anchorY)
        }
        CropDragTarget.TOP_RIGHT -> {
            val anchorX = left
            val anchorY = bottom
            val candW = max((right + dx) - anchorX, (anchorY - (top + dy)) * lockedAspect)
            val maxAllowW = min(maxW - anchorX, anchorY * lockedAspect)
            val w = candW.coerceIn(minW.coerceAtMost(maxAllowW), maxAllowW)
            val h = w / lockedAspect
            CropRegion(anchorX, anchorY - h, anchorX + w, anchorY)
        }
        CropDragTarget.BOTTOM_LEFT -> {
            val anchorX = right
            val anchorY = top
            val candW = max(anchorX - (left + dx), ((bottom + dy) - anchorY) * lockedAspect)
            val maxAllowW = min(anchorX, (maxH - anchorY) * lockedAspect)
            val w = candW.coerceIn(minW.coerceAtMost(maxAllowW), maxAllowW)
            val h = w / lockedAspect
            CropRegion(anchorX - w, anchorY, anchorX, anchorY + h)
        }
        CropDragTarget.BOTTOM_RIGHT -> {
            val anchorX = left
            val anchorY = top
            val candW = max((right + dx) - anchorX, ((bottom + dy) - anchorY) * lockedAspect)
            val maxAllowW = min(maxW - anchorX, (maxH - anchorY) * lockedAspect)
            val w = candW.coerceIn(minW.coerceAtMost(maxAllowW), maxAllowW)
            val h = w / lockedAspect
            CropRegion(anchorX, anchorY, anchorX + w, anchorY + h)
        }
        CropDragTarget.LEFT -> {
            val cy = (top + bottom) * 0.5f
            val maxHCenter = 2f * min(cy, maxH - cy)
            val maxAllowW = min(right, maxHCenter * lockedAspect)
            val w = (right - (left + dx)).coerceIn(minW.coerceAtMost(maxAllowW), maxAllowW)
            val h = w / lockedAspect
            CropRegion(right - w, cy - h * 0.5f, right, cy + h * 0.5f)
        }
        CropDragTarget.RIGHT -> {
            val cy = (top + bottom) * 0.5f
            val maxHCenter = 2f * min(cy, maxH - cy)
            val maxAllowW = min(maxW - left, maxHCenter * lockedAspect)
            val w = ((right + dx) - left).coerceIn(minW.coerceAtMost(maxAllowW), maxAllowW)
            val h = w / lockedAspect
            CropRegion(left, cy - h * 0.5f, left + w, cy + h * 0.5f)
        }
        CropDragTarget.TOP -> {
            val cx = (left + right) * 0.5f
            val maxWCenter = 2f * min(cx, maxW - cx)
            val maxAllowH = min(bottom, maxWCenter / lockedAspect)
            val h = (bottom - (top + dy)).coerceIn(minH.coerceAtMost(maxAllowH), maxAllowH)
            val w = h * lockedAspect
            CropRegion(cx - w * 0.5f, bottom - h, cx + w * 0.5f, bottom)
        }
        CropDragTarget.BOTTOM -> {
            val cx = (left + right) * 0.5f
            val maxWCenter = 2f * min(cx, maxW - cx)
            val maxAllowH = min(maxH - top, maxWCenter / lockedAspect)
            val h = ((bottom + dy) - top).coerceIn(minH.coerceAtMost(maxAllowH), maxAllowH)
            val w = h * lockedAspect
            CropRegion(cx - w * 0.5f, top, cx + w * 0.5f, top + h)
        }
        else -> CropRegion(left, top, right, bottom)
    }
}
