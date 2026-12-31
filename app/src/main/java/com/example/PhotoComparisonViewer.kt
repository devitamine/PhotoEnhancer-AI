package com.example

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.tr
import com.example.ui.liveGpuLightColorShader
import com.example.data.GoboBrushStroke
import com.example.data.LinearMaskState
import com.example.data.LocalMaskKind
import com.example.data.RadialMaskState
import com.example.data.SpotHealStamp
import com.example.ui.GoboBrushOverlay
import com.example.ui.LocalMaskOverlay
import com.example.ui.SpotHealOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.PathEffect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PhotoComparisonViewer(
    originalBitmap: Bitmap,
    enhancedBitmap: Bitmap?,
    modifier: Modifier = Modifier,
    isHoldingBefore: Boolean = false,
    onHoldingBeforeChange: (Boolean) -> Unit = {},
    isSplitComparisonEnabled: Boolean = false,
    splitPosition: Float = 0.5f,
    onSplitPositionChange: (Float) -> Unit = {},
    activeMaskKind: LocalMaskKind? = null,
    linearMask: LinearMaskState = LinearMaskState(),
    radialMask: RadialMaskState = RadialMaskState(),
    hideMaskGuides: Boolean = false,
    onLinearMaskChange: (LinearMaskState) -> Unit = {},
    onRadialMaskChange: (RadialMaskState) -> Unit = {},
    onMaskInteractionActiveChange: (Boolean) -> Unit = {},
    onMaskDragFinished: () -> Unit = {},
    badgeTopOffset: Dp = 66.dp,
    showBadges: Boolean = true,
    showHoldBadge: Boolean = true,
    isWbEyedropperActive: Boolean = false,
    onWbSamplePoint: (normX: Float, normY: Float) -> Unit = { _, _ -> },
    isSpotHealMode: Boolean = false,
    spotHeals: List<SpotHealStamp> = emptyList(),
    spotHealBrushRadius: Float = SpotHealStamp.DEFAULT_RADIUS_NORM,
    showSpotHealPins: Boolean = true,
    showSpotHealSizePreview: Boolean = false,
    onAddSpotHeal: (SpotHealStamp) -> Unit = {},
    isGoboBrushMode: Boolean = false,
    goboBrushRadius: Float = GoboBrushStroke.DEFAULT_RADIUS_NORM,
    goboBrushIsErase: Boolean = true,
    showGoboBrushSizePreview: Boolean = false,
    onCommitGoboStrokes: (List<GoboBrushStroke>) -> Unit = {},
    showSkyHorizonLine: Boolean = false,
    skyHorizonFraction: Float = 0.66f,
    liveGpuLightColorDelta: com.example.ui.LiveLightColorState = com.example.ui.LiveLightColorState.ZERO,
) {
    val originalImage = remember(originalBitmap) {
        originalBitmap.prepareToDraw()
        originalBitmap.asImageBitmap()
    }
    val enhancedImage = remember(enhancedBitmap) {
        enhancedBitmap?.let {
            it.prepareToDraw()
            it.asImageBitmap()
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val density = LocalDensity.current

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var scaleState by remember(originalBitmap) { mutableFloatStateOf(1f) }
    var offsetXState by remember(originalBitmap) { mutableFloatStateOf(0f) }
    var offsetYState by remember(originalBitmap) { mutableFloatStateOf(0f) }
    val currentIsHoldingBefore by rememberUpdatedState(isHoldingBefore)
    val currentOnHoldingBeforeChange by rememberUpdatedState(onHoldingBeforeChange)
    val currentSplitEnabled by rememberUpdatedState(isSplitComparisonEnabled)
    val currentSplitPosition by rememberUpdatedState(splitPosition)
    val currentOnSplitPositionChange by rememberUpdatedState(onSplitPositionChange)
    val currentActiveMaskKind by rememberUpdatedState(activeMaskKind)
    val currentWbEyedropperActive by rememberUpdatedState(isWbEyedropperActive)
    val currentOnWbSamplePoint by rememberUpdatedState(onWbSamplePoint)
    val currentSpotHealMode by rememberUpdatedState(isSpotHealMode)
    val currentGoboBrushMode by rememberUpdatedState(isGoboBrushMode)

    val beforeAlpha by animateFloatAsState(
        targetValue = if (isHoldingBefore && enhancedImage != null) 1f else 0f,
        animationSpec = tween(durationMillis = 75),
        label = "before_hold_alpha",
    )

    LaunchedEffect(enhancedBitmap) {
        if (enhancedBitmap == null) {
            currentOnHoldingBeforeChange(false)
        }
    }

    fun clampOffset(rawX: Float, rawY: Float, targetScale: Float): Offset {
        val maxX = ((containerSize.width * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = rawX.coerceIn(-maxX, maxX),
            y = rawY.coerceIn(-maxY, maxY),
        )
    }

    fun animateZoomTo(targetScale: Float, focalPoint: Offset) {
        val startScale = scaleState
        val startX = offsetXState
        val startY = offsetYState

        val endOffset = if (targetScale <= 1.01f) {
            Offset.Zero
        } else {
            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
            val deltaFromCenter = focalPoint - center
            val ratio = targetScale / startScale.coerceAtLeast(1f)
            val rawX = startX * ratio - deltaFromCenter.x * (ratio - 1f)
            val rawY = startY * ratio - deltaFromCenter.y * (ratio - 1f)
            clampOffset(rawX, rawY, targetScale)
        }

        coroutineScope.launch {
            val anim = Animatable(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            ) {
                val t = value
                scaleState = startScale + (targetScale - startScale) * t
                offsetXState = startX + (endOffset.x - startX) * t
                offsetYState = startY + (endOffset.y - startY) * t
            }
        }
    }

    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var lastTapPosition by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .testTag("photo_comparison_viewer")
            .semantics {
                contentDescription = if (enhancedImage != null) {
                    "Pinch to zoom. Hold or drag the split handle to compare before and after."
                } else {
                    "Selected photo preview. Pinch to zoom."
                }
            }
            .pointerInput(originalBitmap, enhancedBitmap != null) {
                val touchSlop = viewConfig.touchSlop
                val splitGrabRadiusPx = with(density) { 36.dp.toPx() }
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    if (firstDown.isConsumed) return@awaitEachGesture
                    val downTime = firstDown.uptimeMillis
                    val downPos = firstDown.position
                    var movedBeyondSlop = false
                    var multiTouchOccurred = false
                    var maxPointerCount = 1

                    val widthPx = containerSize.width.toFloat().coerceAtLeast(1f)
                    val splitLineX = currentSplitPosition * widthPx
                    val draggingSplitHandle = !currentWbEyedropperActive &&
                        !currentSpotHealMode &&
                        !currentGoboBrushMode &&
                        enhancedBitmap != null &&
                        currentSplitEnabled &&
                        abs(downPos.x - splitLineX) <= splitGrabRadiusPx

                    if (draggingSplitHandle) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    val holdJob = if (enhancedBitmap != null && !draggingSplitHandle && !currentWbEyedropperActive && !currentSpotHealMode && !currentGoboBrushMode) {
                        coroutineScope.launch {
                            delay(85L)
                            if (!movedBeyondSlop && !multiTouchOccurred) {
                                currentOnHoldingBeforeChange(true)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    } else {
                        null
                    }

                    var lastCrossedHalf = currentSplitPosition >= 0.5f

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChanges = event.changes.filter { it.pressed }
                            if (activeChanges.isEmpty()) {
                                break
                            }

                            if (activeChanges.size > 1) {
                                multiTouchOccurred = true
                                maxPointerCount = maxOf(maxPointerCount, activeChanges.size)
                                holdJob?.cancel()
                                if (currentIsHoldingBefore) {
                                    currentOnHoldingBeforeChange(false)
                                }
                                if (currentActiveMaskKind != null) {
                                    continue
                                }
                            }

                            if (activeChanges.all { it.isConsumed }) {
                                holdJob?.cancel()
                                continue
                            }

                            if (draggingSplitHandle && activeChanges.size == 1 && !multiTouchOccurred) {
                                val delta = activeChanges[0].positionChange()
                                val nextFraction = ((activeChanges[0].position.x) / widthPx).coerceIn(0.06f, 0.94f)
                                if (delta != Offset.Zero) {
                                    movedBeyondSlop = true
                                }
                                val crossedHalf = nextFraction >= 0.5f
                                if (crossedHalf != lastCrossedHalf) {
                                    lastCrossedHalf = crossedHalf
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentOnSplitPositionChange(nextFraction)
                                activeChanges[0].consume()
                                continue
                            }

                            if (activeChanges.size == 1 && !multiTouchOccurred) {
                                val dist = hypot(
                                    activeChanges[0].position.x - downPos.x,
                                    activeChanges[0].position.y - downPos.y,
                                )
                                if (dist > touchSlop) {
                                    movedBeyondSlop = true
                                    if (scaleState > 1.03f) {
                                        holdJob?.cancel()
                                        if (currentIsHoldingBefore) {
                                            currentOnHoldingBeforeChange(false)
                                        }
                                    }
                                }
                            }

                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)

                            val shouldTransform =
                                activeChanges.size > 1 ||
                                    (scaleState > 1.02f && (abs(panChange.x) > 0.2f || abs(panChange.y) > 0.2f))

                            if (shouldTransform) {
                                val prevScale = scaleState
                                val newScale = (prevScale * zoomChange).coerceIn(1f, 6f)
                                val center = Offset(containerSize.width / 2f, containerSize.height / 2f)

                                val focalOffset = if (centroid != Offset.Unspecified) {
                                    centroid - center
                                } else {
                                    Offset.Zero
                                }

                                val scaleRatio = newScale / prevScale.coerceAtLeast(1f)
                                val rawX = (offsetXState + panChange.x) * scaleRatio -
                                    focalOffset.x * (scaleRatio - 1f)
                                val rawY = (offsetYState + panChange.y) * scaleRatio -
                                    focalOffset.y * (scaleRatio - 1f)

                                val clamped = clampOffset(rawX, rawY, newScale)
                                scaleState = newScale
                                offsetXState = clamped.x
                                offsetYState = clamped.y

                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                    } finally {
                        holdJob?.cancel()
                        val wasHolding = currentIsHoldingBefore
                        currentOnHoldingBeforeChange(false)

                        val upTime = System.currentTimeMillis()
                        val duration = eventDurationApprox(downTime)
                        if (currentWbEyedropperActive &&
                            !movedBeyondSlop &&
                            !multiTouchOccurred &&
                            maxPointerCount == 1 &&
                            duration < 350L
                        ) {
                            val cW = containerSize.width.toFloat()
                            val cH = containerSize.height.toFloat()
                            val bmpW = originalBitmap.width.toFloat()
                            val bmpH = originalBitmap.height.toFloat()
                            if (cW > 0f && cH > 0f && bmpW > 0f && bmpH > 0f) {
                                val fitScale = minOf(cW / bmpW, cH / bmpH)
                                val drawW = bmpW * fitScale
                                val drawH = bmpH * fitScale
                                val imgLeft = (cW - drawW) * 0.5f
                                val imgTop = (cH - drawH) * 0.5f
                                val untX = (downPos.x - cW * 0.5f - offsetXState) / scaleState.coerceAtLeast(1f) + cW * 0.5f
                                val untY = (downPos.y - cH * 0.5f - offsetYState) / scaleState.coerceAtLeast(1f) + cH * 0.5f
                                val normX = (untX - imgLeft) / drawW
                                val normY = (untY - imgTop) / drawH
                                if (normX in 0f..1f && normY in 0f..1f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnWbSamplePoint(normX, normY)
                                }
                            }
                        } else if (!draggingSplitHandle &&
                            !movedBeyondSlop &&
                            !multiTouchOccurred &&
                            maxPointerCount == 1 &&
                            !wasHolding &&
                            duration < 240L
                        ) {
                            val distFromLastTap = hypot(
                                downPos.x - lastTapPosition.x,
                                downPos.y - lastTapPosition.y,
                            )
                            if (upTime - lastTapTimeMs < 300L && distFromLastTap < touchSlop * 4f) {
                                val targetScale = if (scaleState > 1.35f) 1f else 2.5f
                                animateZoomTo(targetScale, downPos)
                                lastTapTimeMs = 0L
                            } else {
                                lastTapTimeMs = upTime
                                lastTapPosition = downPos
                            }
                        }
                    }
                }
            },
    ) {
        val gpuActive = !isHoldingBefore && !liveGpuLightColorDelta.isNearlyZero
        val fallbackColorFilter = com.example.ui.rememberLiveGpuFallbackColorFilter(
            delta = liveGpuLightColorDelta,
            enabled = gpuActive,
        )
        if (enhancedImage != null) {
            // Base layer: Enhanced photo (receives live GPU delta during slider scrubbing)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleState
                        scaleY = scaleState
                        translationX = offsetXState
                        translationY = offsetYState
                    },
            ) {
                Image(
                    bitmap = enhancedImage,
                    contentDescription = "Enhanced photo",
                    contentScale = ContentScale.Fit,
                    colorFilter = fallbackColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            Modifier.liveGpuLightColorShader(
                                delta = liveGpuLightColorDelta,
                                enabled = gpuActive,
                            )
                        ),
                )
            }

            // Split comparison left clip (Original on left) or Hold-to-Before full overlay
            val splitClipShape = remember(splitPosition) {
                GenericShape { size, _ ->
                    val splitX = (size.width * splitPosition.coerceIn(0f, 1f))
                    moveTo(0f, 0f)
                    lineTo(splitX, 0f)
                    lineTo(splitX, size.height)
                    lineTo(0f, size.height)
                    close()
                }
            }

            if (isSplitComparisonEnabled && !isHoldingBefore) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(splitClipShape),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scaleState
                                scaleY = scaleState
                                translationX = offsetXState
                                translationY = offsetYState
                            },
                    ) {
                        Image(
                            bitmap = originalImage,
                            contentDescription = "Original (left side of split)",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = beforeAlpha
                            scaleX = scaleState
                            scaleY = scaleState
                            translationX = offsetXState
                            translationY = offsetYState
                        },
                ) {
                    Image(
                        bitmap = originalImage,
                        contentDescription = "Original photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Split divider hairline + central drag handle + Przed/Po micro labels
            if (isSplitComparisonEnabled && !isHoldingBefore && containerSize.width > 0) {
                val lineX = (containerSize.width * splitPosition.coerceIn(0.06f, 0.94f)).roundToInt()
                val handleOffsetX = lineX - with(density) { 20.dp.roundToPx() }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .offset { IntOffset(x = lineX, y = 0) }
                        .width(1.5.dp)
                        .background(Color.White.copy(alpha = 0.92f)),
                )

                Surface(
                    shape = CircleShape,
                    color = Color(0xFF121216).copy(alpha = 0.90f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(x = handleOffsetX, y = 0) }
                        .size(40.dp)
                        .border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape)
                        .testTag("split_comparison_handle"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = "Drag Before and After split line",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (showBadges) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = badgeTopOffset + 4.dp, start = 14.dp, end = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SplitLabelChip(tr("BEFORE", "PRZED"), accent = MaterialTheme.colorScheme.tertiary)
                        SplitLabelChip(tr("AFTER", "PO"), accent = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleState
                        scaleY = scaleState
                        translationX = offsetXState
                        translationY = offsetYState
                    },
            ) {
                Image(
                    bitmap = originalImage,
                    contentDescription = "Selected photo preview",
                    contentScale = ContentScale.Fit,
                    colorFilter = fallbackColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            Modifier.liveGpuLightColorShader(
                                delta = liveGpuLightColorDelta,
                                enabled = gpuActive,
                            )
                        ),
                )
            }
        }

        if (activeMaskKind != null && !isHoldingBefore) {
            LocalMaskOverlay(
                activeMaskKind = activeMaskKind,
                linearMask = linearMask,
                radialMask = radialMask,
                containerSize = containerSize,
                bitmapWidth = originalBitmap.width,
                bitmapHeight = originalBitmap.height,
                zoomScale = scaleState,
                panOffset = Offset(offsetXState, offsetYState),
                hideGuides = hideMaskGuides,
                onLinearMaskChange = onLinearMaskChange,
                onRadialMaskChange = onRadialMaskChange,
                onInteractionActiveChange = onMaskInteractionActiveChange,
                onDragFinished = onMaskDragFinished,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isSpotHealMode && !isHoldingBefore) {
            SpotHealOverlay(
                stamps = spotHeals,
                brushRadiusNorm = spotHealBrushRadius,
                showPins = showSpotHealPins,
                showCenterBrushPreview = showSpotHealSizePreview,
                containerSize = containerSize,
                bitmapWidth = originalBitmap.width,
                bitmapHeight = originalBitmap.height,
                zoomScale = scaleState,
                panOffset = Offset(offsetXState, offsetYState),
                onAddStamp = onAddSpotHeal,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isGoboBrushMode && !isHoldingBefore) {
            GoboBrushOverlay(
                brushRadiusNorm = goboBrushRadius,
                isEraseMode = goboBrushIsErase,
                showCenterBrushPreview = showGoboBrushSizePreview,
                containerSize = containerSize,
                bitmapWidth = originalBitmap.width,
                bitmapHeight = originalBitmap.height,
                zoomScale = scaleState,
                panOffset = Offset(offsetXState, offsetYState),
                onCommitStrokes = onCommitGoboStrokes,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (showSkyHorizonLine && !isHoldingBefore && containerSize.width > 0 && containerSize.height > 0 && originalBitmap.width > 0 && originalBitmap.height > 0) {
            val fitScale = min(
                containerSize.width.toFloat() / originalBitmap.width.toFloat(),
                containerSize.height.toFloat() / originalBitmap.height.toFloat(),
            )
            val screenW = (originalBitmap.width * fitScale * scaleState).coerceAtLeast(1f)
            val screenH = (originalBitmap.height * fitScale * scaleState).coerceAtLeast(1f)
            val screenLeft = containerSize.width * 0.5f + offsetXState - screenW * 0.5f
            val screenTop = containerSize.height * 0.5f + offsetYState - screenH * 0.5f
            val clampedHorizon = skyHorizonFraction.coerceIn(0.15f, 0.92f)
            val lineY = screenTop + screenH * clampedHorizon
            val horizonPct = (clampedHorizon * 100f).roundToInt()
            val accentColor = MaterialTheme.colorScheme.tertiary

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("sky_horizon_guide_overlay"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val startX = screenLeft.coerceAtLeast(0f)
                    val endX = (screenLeft + screenW).coerceAtMost(size.width)
                    if (lineY in 0f..size.height && endX > startX) {
                        val dash = with(density) { 8.dp.toPx() }
                        val gap = with(density) { 6.dp.toPx() }
                        drawLine(
                            color = Color.Black.copy(alpha = 0.45f),
                            start = Offset(startX, lineY),
                            end = Offset(endX, lineY),
                            strokeWidth = with(density) { 3.dp.toPx() },
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f),
                        )
                        drawLine(
                            color = accentColor.copy(alpha = 0.92f),
                            start = Offset(startX, lineY),
                            end = Offset(endX, lineY),
                            strokeWidth = with(density) { 1.6.dp.toPx() },
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f),
                        )
                    }
                }
                if (lineY in 0f..containerSize.height.toFloat()) {
                    val pillX = (screenLeft + screenW - with(density) { 92.dp.toPx() })
                        .coerceIn(with(density) { 8.dp.toPx() }, (containerSize.width - with(density) { 92.dp.toPx() }).coerceAtLeast(8f))
                    val pillY = (lineY - with(density) { 26.dp.toPx() })
                        .coerceIn(with(density) { 8.dp.toPx() }, (containerSize.height - with(density) { 28.dp.toPx() }).coerceAtLeast(8f))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF101015).copy(alpha = 0.80f),
                        modifier = Modifier
                            .offset { IntOffset(pillX.roundToInt(), pillY.roundToInt()) }
                            .border(1.dp, accentColor.copy(alpha = 0.60f), RoundedCornerShape(50)),
                    ) {
                        Text(
                            text = tr("Horizon $horizonPct%", "Horyzont $horizonPct%"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        if (showBadges && showHoldBadge && enhancedImage != null) {
            ComparisonHoldBadge(
                showingBefore = isHoldingBefore,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 14.dp, top = badgeTopOffset),
            )
        }

        AnimatedVisibility(
            visible = showBadges && scaleState > 1.05f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 14.dp, top = badgeTopOffset),
        ) {
            ZoomResetBadge(
                zoomFactor = scaleState,
                onReset = { animateZoomTo(1f, Offset.Zero) },
            )
        }
    }
}

@Composable
private fun SplitLabelChip(
    text: String,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF101013).copy(alpha = 0.78f),
        modifier = Modifier.border(
            1.dp,
            accent.copy(alpha = 0.45f),
            RoundedCornerShape(50),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

private fun eventDurationApprox(downUptimeMs: Long): Long {
    val now = android.os.SystemClock.uptimeMillis()
    return (now - downUptimeMs).coerceAtLeast(0L)
}

@Composable
private fun ComparisonHoldBadge(
    showingBefore: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (showingBefore) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val text = if (showingBefore) tr("BEFORE", "PRZED") else tr("AFTER • Hold", "PO • Przytrzymaj")

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF101013).copy(alpha = 0.78f))
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.45f),
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag("comparison_state_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.TouchApp,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
        )
    }
}

@Composable
private fun ZoomResetBadge(
    zoomFactor: Float,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatted = String.format(java.util.Locale.US, "%.1fx", zoomFactor)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.25f),
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onReset)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("reset_zoom_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ZoomOutMap,
            contentDescription = tr("Reset zoom", "Resetuj powiększenie"),
            tint = Color.White,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = tr("$formatted • Reset", "$formatted • Reset"),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }
}
