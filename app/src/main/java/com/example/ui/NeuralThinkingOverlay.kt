package com.example.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.EnhanceMode
import com.example.data.PortraitStyle
import com.example.data.ScenePreset
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import android.graphics.Color as AndroidColor

private const val MIN_STAGE_DWELL_MS = 480L

private data class SquarePulseSpec(
    val durationMs: Int,
    val startOffsetMs: Int,
    val minAlpha: Float,
    val maxAlpha: Float,
)

private val SQUARE_PULSE_SPECS: List<SquarePulseSpec> = List(40) { index ->
    // Golden-ratio-like deterministic spread so neighboring squares pulse at distinct speeds & phases
    val durationMs = 880 + ((index * 317 + 91) % 1120)
    val startOffsetMs = (index * 479 + 137) % durationMs
    val minAlpha = 0.06f + ((index * 19) % 4) * 0.01f
    val maxAlpha = 0.22f + ((index * 29) % 9) * 0.008f
    SquarePulseSpec(
        durationMs = durationMs,
        startOffsetMs = startOffsetMs,
        minAlpha = minAlpha,
        maxAlpha = maxAlpha.coerceAtMost(0.28f),
    )
}

private data class PhotoColorSampleGrid(
    val gridW: Int,
    val gridH: Int,
    val colors: List<Color>,
) {
    fun sample(u: Float, v: Float): Color {
        if (colors.isEmpty() || gridW <= 0 || gridH <= 0) return Color.White
        val x = (u.coerceIn(0f, 1f) * (gridW - 1)).roundToInt().coerceIn(0, gridW - 1)
        val y = (v.coerceIn(0f, 1f) * (gridH - 1)).roundToInt().coerceIn(0, gridH - 1)
        return colors[y * gridW + x]
    }
}

private fun extractPhotoColorGrid(bitmap: Bitmap?): PhotoColorSampleGrid? {
    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    return try {
        val gridW = 12
        val gridH = 12
        val tiny = Bitmap.createScaledBitmap(bitmap, gridW, gridH, true)
        val pixels = IntArray(gridW * gridH)
        tiny.getPixels(pixels, 0, gridW, 0, 0, gridW, gridH)
        if (tiny !== bitmap) {
            tiny.recycle()
        }
        val hsv = FloatArray(3)
        val colors = pixels.map { px ->
            AndroidColor.colorToHSV(px, hsv)
            // Enrich muted/shadow tones slightly so mosaic squares glow cleanly in the photo's real hues
            hsv[1] = (hsv[1] * 1.32f + if (hsv[1] > 0.05f) 0.12f else 0f).coerceIn(0f, 0.92f)
            hsv[2] = (hsv[2] * 0.85f + 0.34f).coerceIn(0.30f, 0.98f)
            Color(AndroidColor.HSVToColor(hsv))
        }
        PhotoColorSampleGrid(gridW = gridW, gridH = gridH, colors = colors)
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun NeuralThinkingOverlay(
    visible: Boolean,
    preset: ScenePreset,
    enhanceMode: EnhanceMode,
    portraitStyle: PortraitStyle = PortraitStyle.NATURAL,
    progress: Float = 0f,
    stageTitle: String = "",
    stageDetail: String? = null,
    photoBitmap: Bitmap? = null,
    photoWidth: Int = 0,
    photoHeight: Int = 0,
    modifier: Modifier = Modifier,
) {
    val visibilityTransition = updateTransition(
        targetState = visible,
        label = "neural_thinking_visibility",
    )
    if (!visibilityTransition.currentState && !visibilityTransition.targetState && !visibilityTransition.isRunning) {
        return
    }

    var activePreset by remember { mutableStateOf(preset) }
    var activeMode by remember { mutableStateOf(enhanceMode) }
    var activePortraitStyle by remember { mutableStateOf(portraitStyle) }
    var latchedProgress by remember { mutableFloatStateOf(0.03f) }
    if (visible) {
        activePreset = preset
        activeMode = enhanceMode
        activePortraitStyle = portraitStyle
        latchedProgress = progress.coerceIn(0.03f, 1f)
    } else if (visibilityTransition.currentState && !visibilityTransition.targetState) {
        latchedProgress = 1f
    }

    val fallbackTitle = remember(activeMode, activePreset, activePortraitStyle) {
        defaultStageTitle(activeMode, activePreset, activePortraitStyle)
    }
    var displayedTitle by remember { mutableStateOf(fallbackTitle) }
    var displayedDetail by remember { mutableStateOf<String?>(null) }
    var lastTitleSwitchMs by remember { mutableLongStateOf(0L) }

    val latestStageTitle by rememberUpdatedState(stageTitle)
    val latestStageDetail by rememberUpdatedState(stageDetail)

    // Initialize clean first label on every start without flashing stale text from previous run
    LaunchedEffect(visible) {
        if (visible) {
            val initial = latestStageTitle.ifBlank { fallbackTitle }
            displayedTitle = initial
            displayedDetail = latestStageDetail ?: "${activePreset.localizedLabel()} • ${if (photoWidth > 0 && photoHeight > 0) "${photoWidth}×${photoHeight} px" else tr("Processing", "Przetwarzanie")}"
            lastTitleSwitchMs = SystemClock.uptimeMillis()
        }
    }

    // Anti-jump throttle: enforce minimum dwell time on the headline, coalescing straight to the latest active stage
    LaunchedEffect(visible, stageTitle) {
        if (!visible) return@LaunchedEffect
        val incoming = stageTitle.ifBlank { return@LaunchedEffect }
        if (incoming == displayedTitle) return@LaunchedEffect

        val elapsed = SystemClock.uptimeMillis() - lastTitleSwitchMs
        if (elapsed < MIN_STAGE_DWELL_MS) {
            delay(MIN_STAGE_DWELL_MS - elapsed)
        }
        if (!visible) return@LaunchedEffect

        val freshTitle = latestStageTitle.ifBlank { incoming }
        if (freshTitle != displayedTitle) {
            displayedTitle = freshTitle
            displayedDetail = latestStageDetail
            lastTitleSwitchMs = SystemClock.uptimeMillis()
        }
    }

    // Live sub-step telemetry (e.g. Real-ESRGAN tile counter) updates in-place when headline matches
    LaunchedEffect(visible, stageDetail) {
        if (!visible) return@LaunchedEffect
        val incomingTitle = latestStageTitle
        if (incomingTitle.isBlank() || incomingTitle == displayedTitle) {
            if (!stageDetail.isNullOrBlank()) {
                displayedDetail = stageDetail
            }
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = latchedProgress.coerceIn(0.03f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "enhance_progress_bar",
    )
    val displayPct = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)

    val colorGrid = remember(photoBitmap) {
        extractPhotoColorGrid(photoBitmap)
    }

    val waveProgress by visibilityTransition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(durationMillis = 520, easing = FastOutSlowInEasing)
            } else {
                tween(durationMillis = 400, easing = FastOutSlowInEasing)
            }
        },
        label = "square_wave_progress",
    ) { isShowing ->
        if (isShowing) 1f else 0f
    }

    val hudProgress by visibilityTransition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(durationMillis = 280, easing = FastOutSlowInEasing)
            } else {
                tween(durationMillis = 260, easing = FastOutSlowInEasing)
            }
        },
        label = "hud_pill_progress",
    ) { isShowing ->
        if (isShowing) 1f else 0f
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "neural_thinking")
    val spectrumPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spectrum_phase",
    )

    val colorShiftPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "photo_color_shift",
    )

    val tileAlphaStates = remember(transition) {
        SQUARE_PULSE_SPECS
    }.mapIndexed { idx, spec ->
        transition.animateFloat(
            initialValue = spec.minAlpha,
            targetValue = spec.maxAlpha,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = spec.durationMs,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = spec.startOffsetMs,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "square_pulse_$idx",
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.14f * waveProgress))
            .testTag("neural_thinking_overlay"),
    ) {
        // Photo-colored translucent mosaic squares that shift through local image hues and cascade in/out cleanly
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasW = size.width
            val canvasH = size.height
            if (canvasW <= 0f || canvasH <= 0f || waveProgress <= 0.001f) return@Canvas

            val imgLeft: Float
            val imgTop: Float
            val imgW: Float
            val imgH: Float

            if (photoWidth > 0 && photoHeight > 0) {
                val scale = min(canvasW / photoWidth.toFloat(), canvasH / photoHeight.toFloat())
                imgW = photoWidth * scale
                imgH = photoHeight * scale
                imgLeft = (canvasW - imgW) * 0.5f
                imgTop = (canvasH - imgH) * 0.5f
            } else {
                imgLeft = 0f
                imgTop = 0f
                imgW = canvasW
                imgH = canvasH
            }

            val imgRight = imgLeft + imgW
            val imgBottom = imgTop + imgH

            val cols: Int
            val rows: Int
            val tileSize: Float
            if (imgW <= imgH) {
                cols = 4
                tileSize = imgW / cols
                rows = ceil(imgH / tileSize).toInt().coerceAtLeast(1)
            } else {
                rows = 4
                tileSize = imgH / rows
                cols = ceil(imgW / tileSize).toInt().coerceAtLeast(1)
            }

            val specCount = tileAlphaStates.size
            val maxDiag = max(1, (cols - 1) + (rows - 1)).toFloat()
            val borderStrokePx = 1.dp.toPx()

            clipRect(
                left = imgLeft,
                top = imgTop,
                right = imgRight,
                bottom = imgBottom,
            ) {
                for (row in 0 until rows) {
                    val y0 = (imgTop + row * tileSize).roundToInt().toFloat()
                    val y1 = (imgTop + (row + 1) * tileSize).roundToInt().toFloat()
                    val cellH = (y1 - y0).coerceAtLeast(1f)
                    val vCenter = ((row + 0.5f) / rows.toFloat()).coerceIn(0f, 1f)

                    for (col in 0 until cols) {
                        val x0 = (imgLeft + col * tileSize).roundToInt().toFloat()
                        val x1 = (imgLeft + (col + 1) * tileSize).roundToInt().toFloat()
                        val cellW = (x1 - x0).coerceAtLeast(1f)
                        val uCenter = ((col + 0.5f) / cols.toFloat()).coerceIn(0f, 1f)

                        // Staggered diagonal wave + deterministic micro-jitter for organic reveal & fade-out
                        val diagFrac = (row + col).toFloat() / maxDiag
                        val jitter = ((row * 7 + col * 13) % 9) / 36f
                        val delayFrac = (diagFrac * 0.72f + jitter).coerceIn(0f, 0.90f)
                        val rawAppear = ((waveProgress - delayFrac * 0.54f) / 0.46f).coerceIn(0f, 1f)
                        if (rawAppear <= 0.005f) continue
                        val smoothAppear = rawAppear * rawAppear * (3f - 2f * rawAppear)

                        val idx = (row * cols + col) % specCount
                        val pulseAlpha = tileAlphaStates[idx].value.coerceIn(0.06f, 0.28f)
                        val fillAlpha = (pulseAlpha * smoothAppear).coerceIn(0f, 0.28f)
                        val edgeAlpha = ((pulseAlpha * 0.95f + 0.07f) * smoothAppear).coerceIn(0f, 0.36f)

                        val tileColor = if (colorGrid != null) {
                            val localColor = colorGrid.sample(uCenter, vCenter)
                            val neighborU = (uCenter + 0.16f * sin(colorShiftPhase + row * 0.9f)).coerceIn(0f, 1f)
                            val neighborV = (vCenter + 0.16f * sin(colorShiftPhase * 0.8f + col * 1.1f)).coerceIn(0f, 1f)
                            val shiftedColor = colorGrid.sample(neighborU, neighborV)
                            val mixFrac = (0.5f + 0.5f * sin(colorShiftPhase + idx * 0.65f)).coerceIn(0f, 1f)
                            lerp(localColor, shiftedColor, mixFrac)
                        } else {
                            Color.White
                        }

                        val tileScale = 0.78f + 0.22f * smoothAppear
                        val drawW = cellW * tileScale
                        val drawH = cellH * tileScale
                        val drawLeft = x0 + (cellW - drawW) * 0.5f
                        val drawTop = y0 + (cellH - drawH) * 0.5f

                        drawRect(
                            color = tileColor.copy(alpha = fillAlpha),
                            topLeft = Offset(drawLeft, drawTop),
                            size = Size(drawW, drawH),
                        )
                        drawRect(
                            color = tileColor.copy(alpha = edgeAlpha),
                            topLeft = Offset(drawLeft, drawTop),
                            size = Size(drawW, drawH),
                            style = Stroke(width = borderStrokePx),
                        )
                    }
                }
            }
        }

        // Real-time engine telemetry HUD card with smooth progress bar & anti-jump stage labels
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF101116).copy(alpha = 0.92f),
            tonalElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .widthIn(min = 264.dp, max = 336.dp)
                .graphicsLayer {
                    alpha = hudProgress
                    val s = 0.93f + 0.07f * hudProgress
                    scaleX = s
                    scaleY = s
                }
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.48f),
                            secondaryColor.copy(alpha = 0.28f),
                        )
                    ),
                    shape = RoundedCornerShape(22.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        LiveSpectrumVisualizer(
                            phase = spectrumPhase,
                            primary = primaryColor,
                            secondary = secondaryColor,
                            tertiary = tertiaryColor,
                        )
                        Text(
                            text = if (activeMode == EnhanceMode.NEURAL_AI) {
                                "SILNIK NEURAL AI"
                            } else {
                                "SILNIK FAST DSP"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = primaryColor.copy(alpha = 0.14f),
                        modifier = Modifier.border(
                            width = 0.75.dp,
                            color = primaryColor.copy(alpha = 0.34f),
                            shape = RoundedCornerShape(50),
                        ),
                    ) {
                        Text(
                            text = "$displayPct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AnimatedContent(
                        targetState = displayedTitle,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                                (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 4 })
                        },
                        label = "thinking_stage_title",
                    ) { titleText ->
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = displayedDetail?.takeIf { it.isNotBlank() } ?: "${tr("Profile", "Profil")}: ${activePreset.localizedLabel()}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Sleek smooth progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = animatedProgress.coerceIn(0.04f, 1f))
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(primaryColor, secondaryColor, tertiaryColor)
                                )
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveSpectrumVisualizer(
    phase: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
) {
    Row(
        modifier = Modifier
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp)),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
    ) {
        for (i in 0 until 7) {
            val hFrac = 0.28f + 0.72f * abs(sin(phase * 1.6f + i * 0.85f))
            val barColor = when {
                i < 2 -> primary
                i < 5 -> secondary
                else -> tertiary
            }
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height((22f * hFrac).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor),
            )
        }
    }
}

private fun defaultStageTitle(
    mode: EnhanceMode,
    preset: ScenePreset,
    portraitStyle: PortraitStyle,
): String {
    if (mode == EnhanceMode.NEURAL_AI) {
        return "Starting Neural AI pipeline"
    }
    return when {
        preset == ScenePreset.PORTRAIT && portraitStyle == PortraitStyle.EDITORIAL_BW ->
            "Panchromatic B&W channels"
        preset == ScenePreset.PORTRAIT && portraitStyle == PortraitStyle.DRAMATIC ->
            "Dramatic contrast & tone"
        else -> "Analyzing light & scene"
    }
}
