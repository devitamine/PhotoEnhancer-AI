package com.example.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CreativeFrameConfig
import com.example.data.CreativeFrameRenderer
import com.example.data.CreativeFrameTemplate
import com.example.data.FrameBackdrop
import com.example.data.FrameBackdropCategory
import com.example.data.FrameCanvasAspect
import com.example.data.FrameCaptionFont
import com.example.data.FrameCarouselCount
import com.example.data.FrameCollection
import com.example.data.FrameCornerAccent
import com.example.data.FrameCreativeEffect
import com.example.data.FrameDateStampStyle
import com.example.data.FramePaperColorPreset
import com.example.data.FramePaperMaterial
import com.example.data.FramePreviewLayers
import com.example.data.FrameSticker
import com.example.data.FrameToneFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class FrameEditorTab(val label: String, val labelPl: String, val icon: ImageVector) {
    TEMPLATE("Frame", "Ramka", Icons.Rounded.FilterFrames),
    BACKDROP_ASPECT("Layout", "Tło", Icons.Rounded.Style),
    STICKERS("Stickers", "Naklejki", Icons.Rounded.AutoAwesome),
    CAPTION("Caption", "Podpis", Icons.Rounded.TextFields),
    TONE("Style", "Styl", Icons.Rounded.Palette),
}

private enum class FrameStyleSubTab(val labelEn: String, val labelPl: String) {
    FRAME_SHADOW("Material & Color", "Materiał i kolor"),
    DATE_STAMP("Date Stamp", "Datownik"),
}

@Composable
fun CreativeFrameEditorScreen(
    sourcePhoto: Bitmap,
    config: CreativeFrameConfig,
    isSaving: Boolean,
    saveProgress: Int,
    onConfigChange: (CreativeFrameConfig) -> Unit,
    onOpenCatalog: () -> Unit,
    onPickPhoto: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sourcePhotos: List<Bitmap> = emptyList(),
    onPickMultiplePhotos: () -> Unit = onPickPhoto,
    onReplaceSlotPhoto: (Int) -> Unit = { onPickPhoto() },
    customBackdropBitmap: Bitmap? = null,
    onPickCustomBackdrop: () -> Unit = {},
) {
    val activePhotos = remember(sourcePhotos, sourcePhoto) {
        if (sourcePhotos.isNotEmpty()) sourcePhotos else listOf(sourcePhoto)
    }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var activeTab by rememberSaveable { mutableStateOf(FrameEditorTab.TEMPLATE) }
    var selectedTemplateCollection by rememberSaveable { mutableStateOf(FrameCollection.ALL) }
    var selectedBackdropCategory by rememberSaveable { mutableStateOf(FrameBackdropCategory.ALL) }
    var activeStyleSubTab by rememberSaveable { mutableStateOf(FrameStyleSubTab.FRAME_SHADOW) }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var isPhotoGesturing by remember { mutableStateOf(false) }
    var isStickerDragging by remember { mutableStateOf(false) }
    var selectedStickerId by rememberSaveable { mutableStateOf<String?>(null) }
    var isScrubbingCardParam by remember { mutableStateOf(false) }
    var isPreviewFullscreen by rememberSaveable { mutableStateOf(false) }
    var showCaptionDialog by remember { mutableStateOf(false) }
    var draftCaption by remember { mutableStateOf("") }
    var showDateStampDialog by remember { mutableStateOf(false) }
    var draftDateStamp by remember { mutableStateOf("") }

    var previewLayers by remember { mutableStateOf<FramePreviewLayers?>(null) }

    // Live GPU-side pan/zoom state: updated at 60/120fps during gestures with ZERO re-rendering!
    var livePhotoScale by remember { mutableFloatStateOf(config.photoScale) }
    var livePhotoOffsetX by remember { mutableFloatStateOf(config.photoOffsetX) }
    var livePhotoOffsetY by remember { mutableFloatStateOf(config.photoOffsetY) }

    LaunchedEffect(config.photoScale, config.photoOffsetX, config.photoOffsetY, isPhotoGesturing) {
        if (!isPhotoGesturing) {
            livePhotoScale = config.photoScale
            livePhotoOffsetX = config.photoOffsetX
            livePhotoOffsetY = config.photoOffsetY
        }
    }

    val currentConfig by rememberUpdatedState(config)
    val currentOnConfigChange by rememberUpdatedState(onConfigChange)
    val currentIsStickerDragging by rememberUpdatedState(isStickerDragging)
    val currentIsFullscreen by rememberUpdatedState(isPreviewFullscreen)
    val currentPreviewLayers by rememberUpdatedState(previewLayers)
    val currentPreviewBoxSize by rememberUpdatedState(previewBoxSize)

    BackHandler(enabled = isPreviewFullscreen) {
        isPreviewFullscreen = false
    }

    val previewTopPad by animateDpAsState(
        targetValue = if (isPreviewFullscreen) 14.dp else 72.dp,
        animationSpec = tween(durationMillis = 220),
        label = "frame_preview_top_pad",
    )
    val previewBottomPad by animateDpAsState(
        targetValue = if (isPreviewFullscreen) 14.dp else 224.dp,
        animationSpec = tween(durationMillis = 220),
        label = "frame_preview_bottom_pad",
    )
    val previewSidePad by animateDpAsState(
        targetValue = if (isPreviewFullscreen) 8.dp else 10.dp,
        animationSpec = tween(durationMillis = 220),
        label = "frame_preview_side_pad",
    )

    val dockAlpha by animateFloatAsState(
        targetValue = if (isScrubbingCardParam) 0.84f else 0.94f,
        label = "frame_editor_dock_alpha",
    )

    // Render static frame layers ONCE per template/backdrop/tone/caption change.
    // Panning/zooming the photo and dragging stickers NEVER trigger this effect!
    val staticFrameConfig = remember(config) {
        config.copy(
            photoScale = 1f,
            photoOffsetX = 0f,
            photoOffsetY = 0f,
            stickers = emptyList(),
        )
    }
    LaunchedEffect(activePhotos, staticFrameConfig, customBackdropBitmap, isScrubbingCardParam) {
        val fastMode = isScrubbingCardParam
        val targetDim = if (fastMode) 760 else 1280
        val rendered = withContext(Dispatchers.Default) {
            CreativeFrameRenderer.renderPreviewLayers(
                context = context,
                photos = activePhotos,
                config = staticFrameConfig,
                targetMaxDimension = targetDim,
                customBackdrop = customBackdropBitmap,
            )
        }
        previewLayers = rendered
        if (fastMode) {
            delay(110L)
            val crisp = withContext(Dispatchers.Default) {
                CreativeFrameRenderer.renderPreviewLayers(
                    context = context,
                    photos = activePhotos,
                    config = staticFrameConfig,
                    targetMaxDimension = 1280,
                    customBackdrop = customBackdropBitmap,
                )
            }
            previewLayers = crisp
        }
    }

    // Mini photo for bottom template switcher chips
    val chipThumbSource by remember(sourcePhoto) {
        mutableStateOf(
            run {
                val maxDim = 220
                val scale = maxDim.toFloat() / max(sourcePhoto.width, sourcePhoto.height).toFloat()
                if (scale >= 1f) {
                    sourcePhoto
                } else {
                    Bitmap.createScaledBitmap(
                        sourcePhoto,
                        (sourcePhoto.width * scale).roundToInt().coerceAtLeast(32),
                        (sourcePhoto.height * scale).roundToInt().coerceAtLeast(32),
                        true,
                    )
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .testTag("creative_frame_editor_screen"),
    ) {
        // 1. Center Interactive Frame Stage (pan + pinch zoom inner photo + double-tap reset)
        val overlayPaint = remember {
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        }
        val mattePaint = remember {
            Paint().apply { color = android.graphics.Color.rgb(22, 22, 24) }
        }
        val clipPathScratch = remember { Path() }
        val destRectScratch = remember { RectF() }
        val overlayDstScratch = remember { RectF() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (currentIsFullscreen) {
                                isPreviewFullscreen = false
                            }
                        },
                        onDoubleTap = {
                            if (currentIsFullscreen) {
                                isPreviewFullscreen = false
                                return@detectTapGestures
                            }
                            val c = currentConfig
                            if (abs(livePhotoScale - 1f) > 0.02f ||
                                abs(livePhotoOffsetX) > 0.01f ||
                                abs(livePhotoOffsetY) > 0.01f
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                livePhotoScale = 1f
                                livePhotoOffsetX = 0f
                                livePhotoOffsetY = 0f
                                currentOnConfigChange(
                                    c.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f)
                                )
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed || currentIsStickerDragging || currentIsFullscreen) return@awaitEachGesture
                        var moved = false
                        var twoFinger = false
                        var cumulativeDrag = Offset.Zero
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                // Never pan/zoom the photo while a sticker owns the gesture
                                if (currentIsStickerDragging || pressed.any { it.isConsumed }) break

                                val layers = currentPreviewLayers ?: continue
                                val box = currentPreviewBoxSize
                                val fitScale = if (box.width > 0 && box.height > 0 && layers.width > 0 && layers.height > 0) {
                                    min(
                                        box.width.toFloat() / layers.width.toFloat(),
                                        box.height.toFloat() / layers.height.toFloat(),
                                    ).coerceAtLeast(0.01f)
                                } else {
                                    1f
                                }
                                val rad = (-layers.primaryTiltDegrees) * (PI / 180.0)
                                val cosA = cos(rad).toFloat()
                                val sinA = sin(rad).toFloat()
                                val apDenomX = (layers.primaryApertureWidthPx * 0.55f).coerceAtLeast(40f)
                                val apDenomY = (layers.primaryApertureHeightPx * 0.55f).coerceAtLeast(40f)

                                fun applyScreenPan(screenDelta: Offset) {
                                    val bmpDx = screenDelta.x / fitScale
                                    val bmpDy = screenDelta.y / fitScale
                                    val localDx = bmpDx * cosA - bmpDy * sinA
                                    val localDy = bmpDx * sinA + bmpDy * cosA
                                    livePhotoOffsetX = (livePhotoOffsetX + localDx / apDenomX).coerceIn(-1.15f, 1.15f)
                                    livePhotoOffsetY = (livePhotoOffsetY + localDy / apDenomY).coerceIn(-1.15f, 1.15f)
                                }

                                if (pressed.size >= 2) {
                                    if (!twoFinger) {
                                        twoFinger = true
                                        isPhotoGesturing = true
                                    }
                                    val zoomDelta = event.calculateZoom()
                                    val panDelta = event.calculatePan()
                                    if (zoomDelta != 1f || panDelta != Offset.Zero) {
                                        moved = true
                                        isPhotoGesturing = true
                                        pressed.forEach { if (it.positionChanged()) it.consume() }
                                        livePhotoScale = (livePhotoScale * zoomDelta).coerceIn(0.65f, 4.0f)
                                        if (panDelta != Offset.Zero) {
                                            applyScreenPan(panDelta)
                                        }
                                    }
                                } else if (!twoFinger) {
                                    val change = pressed.first()
                                    val pan = change.position - change.previousPosition
                                    if (!moved) {
                                        cumulativeDrag += pan
                                        if (cumulativeDrag.getDistance() >= touchSlop) {
                                            moved = true
                                            isPhotoGesturing = true
                                            change.consume()
                                            applyScreenPan(cumulativeDrag)
                                        }
                                    } else if (pan != Offset.Zero) {
                                        change.consume()
                                        applyScreenPan(pan)
                                    }
                                } else {
                                    pressed.forEach { it.consume() }
                                }
                            }
                        } finally {
                            if (moved) {
                                isPhotoGesturing = false
                                val c = currentConfig
                                if (abs(c.photoScale - livePhotoScale) > 0.0005f ||
                                    abs(c.photoOffsetX - livePhotoOffsetX) > 0.0005f ||
                                    abs(c.photoOffsetY - livePhotoOffsetY) > 0.0005f
                                ) {
                                    currentOnConfigChange(
                                        c.copy(
                                            photoScale = livePhotoScale,
                                            photoOffsetX = livePhotoOffsetX,
                                            photoOffsetY = livePhotoOffsetY,
                                        )
                                    )
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val layers = previewLayers
            if (layers != null) {
                val livePhotoPaint = remember(layers.toneColorFilter) {
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = layers.toneColorFilter
                    }
                }
                // Padding only animates on explicit Fullscreen Preview toggle — never during editing drags
                val previewPaddingModifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isPreviewFullscreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier
                    )
                    .padding(
                        top = previewTopPad,
                        bottom = previewBottomPad,
                        start = previewSidePad,
                        end = previewSidePad,
                    )
                Box(
                    modifier = previewPaddingModifier.onSizeChanged { previewBoxSize = it },
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = "Framed photo preview" }
                            .testTag("creative_frame_preview_image"),
                    ) {
                        val cw = size.width
                        val ch = size.height
                        if (cw <= 0f || ch <= 0f || layers.width <= 0 || layers.height <= 0) return@Canvas
                        val fit = min(cw / layers.width.toFloat(), ch / layers.height.toFloat())
                        val dw = layers.width * fit
                        val dh = layers.height * fit
                        val left = (cw - dw) * 0.5f
                        val top = (ch - dh) * 0.5f
                        val nativeCanvas = drawContext.canvas.nativeCanvas

                        // 1. Draw live photos at 60/120fps directly in their recorded apertures
                        nativeCanvas.save()
                        nativeCanvas.translate(left, top)
                        nativeCanvas.scale(fit, fit)
                        layers.slots.forEach { slot ->
                            CreativeFrameRenderer.drawLivePhotoInAperture(
                                canvas = nativeCanvas,
                                slot = slot,
                                photoScale = livePhotoScale,
                                photoOffsetX = livePhotoOffsetX,
                                photoOffsetY = livePhotoOffsetY,
                                bitmapPaint = livePhotoPaint,
                                mattePaint = mattePaint,
                                clipPathScratch = clipPathScratch,
                                destRectScratch = destRectScratch,
                            )
                        }
                        nativeCanvas.restore()

                        // 2. Composite the cached static frame chrome & effects with transparent aperture holes
                        overlayDstScratch.set(left, top, left + dw, top + dh)
                        nativeCanvas.drawBitmap(layers.overlayBitmap, null, overlayDstScratch, overlayPaint)
                    }
                    FrameStickerOverlay(
                        previewWidth = layers.width,
                        previewHeight = layers.height,
                        carouselCount = config.carouselCount,
                        stickers = config.stickers,
                        selectedStickerId = selectedStickerId,
                        onSelectSticker = { selectedStickerId = it },
                        onMoveSticker = { id, cx, cy ->
                            val latest = currentConfig
                            currentOnConfigChange(
                                latest.copy(
                                    stickers = latest.stickers.map { st ->
                                        if (st.id == id) st.copy(centerX = cx, centerY = cy) else st
                                    }
                                )
                            )
                        },
                        onDraggingChange = { isStickerDragging = it },
                        showGuides = !isPreviewFullscreen,
                        interactive = !isPreviewFullscreen,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.tertiary)
            }

            AnimatedVisibility(
                visible = isPhotoGesturing && !isStickerDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF141418).copy(alpha = 0.88f),
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.48f),
                        RoundedCornerShape(50),
                    ),
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "${tr("Crop in frame", "Kadr w ramce")} • %.1f×",
                            livePhotoScale,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // 2. Top Bar (only hides when user taps Fullscreen Preview)
        AnimatedVisibility(
            visible = !isPreviewFullscreen,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)
                        .align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            enabled = !isSaving,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color(0xFF141418).copy(alpha = 0.84f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("frame_editor_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = tr("Back", "Wstecz"),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF141418).copy(alpha = 0.86f),
                            modifier = Modifier
                                .height(48.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isSaving, role = Role.Button, onClick = onOpenCatalog)
                                .testTag("frame_editor_catalog_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = tr("Templates", "Szablony"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = { isPreviewFullscreen = true },
                            enabled = !isSaving,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color(0xFF141418).copy(alpha = 0.84f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("frame_editor_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = tr("Fullscreen preview", "Pełny ekran"),
                            )
                        }

                        IconButton(
                            onClick = onPickPhoto,
                            enabled = !isSaving,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color(0xFF141418).copy(alpha = 0.84f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("frame_editor_pick_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = tr("Change photo", "Zmień zdjęcie"),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isSaving, role = Role.Button, onClick = onSave)
                                .testTag("frame_editor_save_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF101012),
                                    )
                                    Text(
                                        text = "$saveProgress%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF101012),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = Color(0xFF101012),
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = if (config.carouselCount == FrameCarouselCount.SINGLE) {
                                            tr("Save", "Zapisz")
                                        } else {
                                            tr("Save ${config.carouselCount.slideCount}", "Zapisz ${config.carouselCount.slideCount}")
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF101012),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating exit button shown only during Fullscreen Preview
        AnimatedVisibility(
            visible = isPreviewFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF141418).copy(alpha = 0.82f),
                modifier = Modifier
                    .height(48.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button) { isPreviewFullscreen = false }
                    .testTag("frame_editor_exit_fullscreen_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = tr("Show Controls", "Pokaż panel"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // 3. Compact Bottom Dock (only hides when user taps Fullscreen Preview)
        AnimatedVisibility(
            visible = !isPreviewFullscreen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.60f),
                                Color.Black.copy(alpha = 0.88f),
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF121215).copy(alpha = dockAlpha),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                        .testTag("frame_editor_bottom_bar"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Row 1: Category tabs (scrollable so all 5 stay crisp on compact phones)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FrameEditorTab.entries.forEach { tab ->
                                val isSelected = activeTab == tab
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFF1A1A20)
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.10f),
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable(
                                            enabled = !isSaving,
                                            role = Role.Tab,
                                            onClick = { activeTab = tab },
                                        )
                                        .padding(horizontal = 10.dp)
                                        .testTag("frame_tab_${tab.name.lowercase()}"),
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = tr(tab.label, tab.labelPl),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Row 2: Selected Tab Content
                        when (activeTab) {
                            FrameEditorTab.TEMPLATE -> {
                                val filteredTemplates = remember(selectedTemplateCollection) {
                                    if (selectedTemplateCollection == FrameCollection.ALL) {
                                        CreativeFrameTemplate.entries
                                    } else {
                                        CreativeFrameTemplate.entries.filter { it.collection == selectedTemplateCollection }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // Collection filter strip so 22 templates stay easy to scan
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FrameCollection.entries.forEach { col ->
                                            val isSel = selectedTemplateCollection == col
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(if (isSel) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A20))
                                                    .border(
                                                        1.dp,
                                                        if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                                                        RoundedCornerShape(50),
                                                    )
                                                    .clickable(role = Role.Tab) { selectedTemplateCollection = col }
                                                    .padding(horizontal = 10.dp)
                                                    .testTag("frame_tpl_group_${col.name.lowercase()}"),
                                            ) {
                                                Text(
                                                    text = tr(col.label, col.labelPl),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) Color(0xFF101012) else Color.White.copy(alpha = 0.84f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        filteredTemplates.forEach { tpl ->
                                            FrameMiniPill(
                                                template = tpl,
                                                sourcePhoto = chipThumbSource,
                                                selected = config.template == tpl,
                                                onClick = {
                                                    onConfigChange(
                                                        config.copy(
                                                            template = tpl,
                                                            cardTiltDegrees = tpl.defaultTiltDegrees,
                                                        )
                                                    )
                                                },
                                            )
                                        }
                                    }

                                    val styleSlotCount = if (config.carouselCount != FrameCarouselCount.SINGLE) {
                                        config.carouselCount.cardSlotCount
                                    } else {
                                        config.template.requiredPhotoCount
                                    }
                                    if (styleSlotCount > 1) {
                                        MultiPhotoSlotRow(
                                            slotCount = styleSlotCount,
                                            filledCount = activePhotos.size,
                                            testTagPrefix = if (config.carouselCount != FrameCarouselCount.SINGLE) {
                                                "style_carousel"
                                            } else {
                                                "collage"
                                            },
                                            onPickMultiplePhotos = onPickMultiplePhotos,
                                            onReplaceSlotPhoto = onReplaceSlotPhoto,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = tr("Print tilt", "Nachylenie"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.74f),
                                        )
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(10.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Color.White.copy(alpha = 0.36f)),
                                            )
                                            Slider(
                                                value = config.cardTiltDegrees,
                                                onValueChange = { raw ->
                                                    isScrubbingCardParam = true
                                                    val snapped = if (abs(raw) < 0.45f) 0f else raw
                                                    if (snapped == 0f && config.cardTiltDegrees != 0f) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    onConfigChange(config.copy(cardTiltDegrees = snapped))
                                                },
                                                onValueChangeFinished = { isScrubbingCardParam = false },
                                                valueRange = -10f..10f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = MaterialTheme.colorScheme.tertiary,
                                                    activeTrackColor = MaterialTheme.colorScheme.tertiary,
                                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                                                ),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        Text(
                                            text = String.format(Locale.US, "%+.1f°", config.cardTiltDegrees),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier
                                                .pointerInput(Unit) {
                                                    detectTapGestures(
                                                        onDoubleTap = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onConfigChange(config.copy(cardTiltDegrees = 0f))
                                                        }
                                                    )
                                                }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                        )
                                        // 1-tap shortcut so users editing any frame or collage can jump straight to material & color
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(30.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    if (config.frameMaterial != FramePaperMaterial.DEFAULT || config.frameColorArgb != null) {
                                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f)
                                                    } else {
                                                        Color(0xFF1A1A20)
                                                    }
                                                )
                                                .border(
                                                    1.dp,
                                                    if (config.frameMaterial != FramePaperMaterial.DEFAULT || config.frameColorArgb != null) {
                                                        MaterialTheme.colorScheme.tertiary
                                                    } else {
                                                        Color.White.copy(alpha = 0.14f)
                                                    },
                                                    RoundedCornerShape(50),
                                                )
                                                .clickable(role = Role.Button) {
                                                    activeTab = FrameEditorTab.TONE
                                                    activeStyleSubTab = FrameStyleSubTab.FRAME_SHADOW
                                                }
                                                .padding(horizontal = 9.dp)
                                                .testTag("frame_quick_material_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Palette,
                                                contentDescription = tr("Change frame material and color", "Zmień materiał i kolor ramki"),
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = tr("Material", "Materiał"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.90f),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }

                            FrameEditorTab.BACKDROP_ASPECT -> {
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    // Multi-slide Carousel Builder row (Single / 2 Slides / 3 Slides + Add photos)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FrameCarouselCount.entries.forEach { countMode ->
                                            val isSel = config.carouselCount == countMode
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .height(32.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (isSel) MaterialTheme.colorScheme.primary else Color(0xFF1A1A20)
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (isSel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                                                        RoundedCornerShape(50),
                                                    )
                                                    .clickable(
                                                        role = Role.Tab,
                                                        onClick = { onConfigChange(config.copy(carouselCount = countMode)) },
                                                    )
                                                    .padding(horizontal = 6.dp)
                                                    .testTag("frame_carousel_${countMode.name.lowercase()}"),
                                            ) {
                                                Text(
                                                    text = tr(countMode.label, countMode.labelPl),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.86f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }

                                    if (config.carouselCount != FrameCarouselCount.SINGLE) {
                                        MultiPhotoSlotRow(
                                            slotCount = config.carouselCount.cardSlotCount,
                                            filledCount = activePhotos.size,
                                            testTagPrefix = "carousel",
                                            onPickMultiplePhotos = onPickMultiplePhotos,
                                            onReplaceSlotPhoto = onReplaceSlotPhoto,
                                        )
                                    }

                                    // Format / Aspect Ratio (only applies in Single mode)
                                    if (config.carouselCount == FrameCarouselCount.SINGLE) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FrameCanvasAspect.entries.forEach { aspect ->
                                            val isSel = config.canvasAspect == aspect
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .height(32.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (isSel) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A20)
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.10f),
                                                        RoundedCornerShape(50),
                                                    )
                                                    .clickable(
                                                        role = Role.Tab,
                                                        onClick = { onConfigChange(config.copy(canvasAspect = aspect)) },
                                                    )
                                                    .padding(horizontal = 6.dp)
                                                    .testTag("frame_aspect_${aspect.name.lowercase()}"),
                                            ) {
                                                Text(
                                                    text = tr(aspect.label, aspect.labelPl),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) Color(0xFF101012) else Color.White.copy(alpha = 0.86f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    }

                                    // Backdrop category filter strip so backdrops stay easy to browse
                                    val filteredBackdrops = remember(selectedBackdropCategory) {
                                        val base = when (selectedBackdropCategory) {
                                            FrameBackdropCategory.ALL -> FrameBackdrop.entries
                                            FrameBackdropCategory.NEW_YEAR -> FrameBackdrop.entries.filter {
                                                it.category == FrameBackdropCategory.NEW_YEAR ||
                                                    it == FrameBackdrop.FIREWORKS
                                            }
                                            else -> FrameBackdrop.entries.filter { it.category == selectedBackdropCategory }
                                        }
                                        base.filterNot { it == FrameBackdrop.CUSTOM_PHOTO }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FrameBackdropCategory.entries.forEach { cat ->
                                            val isSel = selectedBackdropCategory == cat
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(if (isSel) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A20))
                                                    .border(
                                                        1.dp,
                                                        if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                                                        RoundedCornerShape(50),
                                                    )
                                                    .clickable(role = Role.Tab) { selectedBackdropCategory = cat }
                                                    .padding(horizontal = 10.dp)
                                                    .testTag("frame_bg_cat_${cat.name.lowercase()}"),
                                            ) {
                                                Text(
                                                    text = tr(cat.labelEn, cat.labelPl),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) Color(0xFF101012) else Color.White.copy(alpha = 0.84f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }

                                    // Visual Surface & Scenic Thematic Backdrop swatches
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val isCustomSelected = config.backdrop == FrameBackdrop.CUSTOM_PHOTO
                                        BackdropSwatchPill(
                                            backdrop = FrameBackdrop.CUSTOM_PHOTO,
                                            selected = isCustomSelected,
                                            customBackdropBitmap = customBackdropBitmap,
                                            onClick = {
                                                if (customBackdropBitmap == null || isCustomSelected) {
                                                    onPickCustomBackdrop()
                                                } else {
                                                    onConfigChange(config.copy(backdrop = FrameBackdrop.CUSTOM_PHOTO))
                                                }
                                            },
                                        )
                                        filteredBackdrops.forEach { bg ->
                                            val isSel = config.backdrop == bg
                                            BackdropSwatchPill(
                                                backdrop = bg,
                                                selected = isSel,
                                                onClick = { onConfigChange(config.copy(backdrop = bg)) },
                                            )
                                        }
                                    }

                                    // Frame Card Scale slider (shrinks card to showcase waves/wildflowers/clouds)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = tr("Card scale", "Skala ramki"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.74f),
                                        )
                                        Slider(
                                            value = config.cardScale,
                                            onValueChange = { raw ->
                                                isScrubbingCardParam = true
                                                val snapped = if (abs(raw - 1f) < 0.025f) 1f else raw
                                                onConfigChange(config.copy(cardScale = snapped))
                                            },
                                            onValueChangeFinished = { isScrubbingCardParam = false },
                                            valueRange = 0.72f..1.08f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = MaterialTheme.colorScheme.tertiary,
                                                activeTrackColor = MaterialTheme.colorScheme.tertiary,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                                            ),
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "${(config.cardScale * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier
                                                .pointerInput(Unit) {
                                                    detectTapGestures(
                                                        onDoubleTap = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onConfigChange(config.copy(cardScale = 1f))
                                                        }
                                                    )
                                                }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            FrameEditorTab.STICKERS -> {
                                FrameStickersPanel(
                                    stickers = config.stickers,
                                    selectedStickerId = selectedStickerId,
                                    onAddSticker = { kind, customText ->
                                        val offset = (config.stickers.size % 5) * 0.04f
                                        val added = FrameSticker(
                                            kind = kind,
                                            centerX = (0.5f + offset - 0.08f).coerceIn(0.15f, 0.85f),
                                            centerY = (0.28f + offset * 0.8f).coerceIn(0.15f, 0.82f),
                                            customText = customText,
                                        )
                                        onConfigChange(config.copy(stickers = config.stickers + added))
                                        selectedStickerId = added.id
                                    },
                                    onUpdateSticker = { updated ->
                                        onConfigChange(
                                            config.copy(
                                                stickers = config.stickers.map { if (it.id == updated.id) updated else it }
                                            )
                                        )
                                    },
                                    onDuplicateSticker = { original ->
                                        val dup = original.copy(
                                            id = java.util.UUID.randomUUID().toString(),
                                            centerX = (original.centerX + 0.06f).coerceIn(0.08f, 0.92f),
                                            centerY = (original.centerY + 0.06f).coerceIn(0.08f, 0.92f),
                                        )
                                        onConfigChange(config.copy(stickers = config.stickers + dup))
                                        selectedStickerId = dup.id
                                    },
                                    onDeleteSticker = { id ->
                                        onConfigChange(config.copy(stickers = config.stickers.filterNot { it.id == id }))
                                        if (selectedStickerId == id) selectedStickerId = null
                                    },
                                    onClearAll = {
                                        onConfigChange(config.copy(stickers = emptyList()))
                                        selectedStickerId = null
                                    },
                                    onScrubbingChange = { isScrubbingCardParam = it },
                                )
                            }

                            FrameEditorTab.CAPTION -> {
                                if (!config.template.supportsCaption) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = tr(
                                                "This frame showcases the pure photo with no caption.",
                                                "Ta ramka eksponuje samo zdjęcie bez podpisu.",
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f))
                                                .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f), RoundedCornerShape(50))
                                                .clickable(role = Role.Button) {
                                                    onConfigChange(
                                                        config.copy(
                                                            template = CreativeFrameTemplate.POLAROID_CLASSIC,
                                                            cardTiltDegrees = CreativeFrameTemplate.POLAROID_CLASSIC.defaultTiltDegrees,
                                                        )
                                                    )
                                                }
                                                .padding(horizontal = 10.dp),
                                        ) {
                                            Text(
                                                text = tr("Use Polaroid", "Użyj Polaroid"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        if (config.template == CreativeFrameTemplate.EXIF_GALLERY_CARD) {
                                            val exifSummary = config.exifInfo?.let { info ->
                                                if (info.hasAnyTag) {
                                                    "${info.formattedCameraLine()} • ${info.formattedSettingsLine()}"
                                                } else {
                                                    tr(
                                                        "No EXIF tags in this file — you can add a custom caption below.",
                                                        "Brak danych EXIF w pliku — możesz dodać własny podpis poniżej.",
                                                    )
                                                }
                                            } ?: tr(
                                                "No EXIF tags in this file — you can add a custom caption below.",
                                                "Brak danych EXIF w pliku — możesz dodać własny podpis poniżej.",
                                            )
                                            Text(
                                                text = exifSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f))
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    .testTag("exif_card_summary"),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .height(38.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(0xFF1A1A20))
                                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                                    .clickable(role = Role.Button) {
                                                        draftCaption = config.caption
                                                        showCaptionDialog = true
                                                    }
                                                    .padding(horizontal = 11.dp)
                                                    .testTag("frame_caption_edit_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(
                                                    text = config.caption.ifBlank { tr("Add a frame caption...", "Dodaj podpis pod ramką...") },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (config.caption.isBlank()) {
                                                        Color.White.copy(alpha = 0.52f)
                                                    } else {
                                                        Color.White
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(38.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Color(0xFF1A1A20))
                                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                                                    .clickable(role = Role.Button) {
                                                        val today = SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date())
                                                        onConfigChange(config.copy(caption = today))
                                                    }
                                                    .padding(horizontal = 10.dp)
                                                    .testTag("frame_caption_today_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CalendarToday,
                                                    contentDescription = tr("Insert today's date", "Wstaw dzisiejszą datę"),
                                                    tint = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = tr("Date", "Data"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.88f),
                                                )
                                            }

                                            if (config.caption.isNotBlank()) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                        .clickable(role = Role.Button) {
                                                            onConfigChange(config.copy(caption = ""))
                                                        },
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = tr("Clear caption", "Wyczyść podpis"),
                                                        tint = Color.White.copy(alpha = 0.72f),
                                                        modifier = Modifier.size(17.dp),
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        ) {
                                            FrameCaptionFont.entries.forEach { fnt ->
                                                val isSel = config.captionFont == fnt
                                                val previewFamily = remember(fnt.fontResId) {
                                                    FontFamily(Font(fnt.fontResId))
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            if (isSel) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A20)
                                                        )
                                                        .border(
                                                            1.dp,
                                                            if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                                                            RoundedCornerShape(12.dp),
                                                        )
                                                        .clickable(role = Role.Tab) {
                                                            onConfigChange(config.copy(captionFont = fnt))
                                                        }
                                                        .padding(horizontal = 13.dp)
                                                        .testTag("frame_font_${fnt.name.lowercase()}"),
                                                ) {
                                                    Text(
                                                        text = fnt.label,
                                                        fontFamily = previewFamily,
                                                        fontSize = 15.sp,
                                                        color = if (isSel) Color(0xFF101012) else Color.White,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                    Text(
                                                        text = tr(fnt.group, fnt.groupPl),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                        color = if (isSel) Color(0xFF101012).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.52f),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            FrameEditorTab.TONE -> {
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    // Grouped sub-tabs inside Style so Shadow/Color, Date Stamp & Effects stay uncluttered
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FrameStyleSubTab.entries.forEach { sub ->
                                            val isSel = activeStyleSubTab == sub
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .height(32.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(if (isSel) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A20))
                                                    .border(
                                                        1.dp,
                                                        if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                                                        RoundedCornerShape(50),
                                                    )
                                                    .clickable(role = Role.Tab) { activeStyleSubTab = sub }
                                                    .padding(horizontal = 6.dp)
                                                    .testTag("frame_style_sub_${sub.name.lowercase()}"),
                                            ) {
                                                Text(
                                                    text = tr(sub.labelEn, sub.labelPl),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) Color(0xFF101012) else Color.White.copy(alpha = 0.86f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }

                                    when (activeStyleSubTab) {
                                        FrameStyleSubTab.FRAME_SHADOW -> {
                                            // Frame Drop Shadow intensity slider
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = tr("Shadow", "Cień"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.74f),
                                                )
                                                Slider(
                                                    value = config.shadowIntensity,
                                                    onValueChange = { raw ->
                                                        isScrubbingCardParam = true
                                                        val snapped = when {
                                                            raw < 0.05f -> 0f
                                                            abs(raw - 1f) < 0.04f -> 1f
                                                            else -> raw
                                                        }
                                                        onConfigChange(config.copy(shadowIntensity = snapped))
                                                    },
                                                    onValueChangeFinished = { isScrubbingCardParam = false },
                                                    valueRange = 0f..1.8f,
                                                    colors = SliderDefaults.colors(
                                                        thumbColor = MaterialTheme.colorScheme.tertiary,
                                                        activeTrackColor = MaterialTheme.colorScheme.tertiary,
                                                        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("frame_shadow_slider"),
                                                )
                                                Text(
                                                    text = "${(config.shadowIntensity * 100f).roundToInt()}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier
                                                        .pointerInput(Unit) {
                                                            detectTapGestures(
                                                                onDoubleTap = {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    onConfigChange(config.copy(shadowIntensity = 1f))
                                                                }
                                                            )
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .height(32.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(Color(0xFF1C1C23))
                                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                                                        .clickable(role = Role.Button) {
                                                            onConfigChange(
                                                                config.copy(
                                                                    photoScale = 1f,
                                                                    photoOffsetX = 0f,
                                                                    photoOffsetY = 0f,
                                                                    shadowIntensity = 1f,
                                                                    frameColorArgb = null,
                                                                    frameMaterial = FramePaperMaterial.DEFAULT,
                                                                    dateStampStyle = FrameDateStampStyle.NONE,
                                                                    dateStampText = "",
                                                                    creativeEffect = FrameCreativeEffect.NONE,
                                                                    cornerAccent = FrameCornerAccent.NONE,
                                                                    toneFilter = FrameToneFilter.NONE,
                                                                )
                                                            )
                                                        }
                                                        .padding(horizontal = 10.dp)
                                                        .testTag("frame_style_reset_button"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.RestartAlt,
                                                        contentDescription = tr("Reset style and framing", "Resetuj styl i kadr"),
                                                        tint = MaterialTheme.colorScheme.tertiary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = tr("Reset", "Reset"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White.copy(alpha = 0.88f),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }

                                            // Frame Paper Material selector (works for single frames, collages, and carousels)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FramePaperMaterial.entries.forEach { mat ->
                                                    val isSel = config.frameMaterial == mat
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .height(30.dp)
                                                            .clip(RoundedCornerShape(50))
                                                            .background(
                                                                if (isSel) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                                                else Color(0xFF1A1A20)
                                                            )
                                                            .border(
                                                                width = if (isSel) 1.5.dp else 1.dp,
                                                                color = if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
                                                                shape = RoundedCornerShape(50),
                                                            )
                                                            .clickable(role = Role.Tab) {
                                                                onConfigChange(config.copy(frameMaterial = mat))
                                                            }
                                                            .padding(start = 5.dp, end = 10.dp)
                                                            .testTag("frame_material_${mat.name.lowercase()}"),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .border(
                                                                    0.8.dp,
                                                                    Color.White.copy(alpha = 0.30f),
                                                                    CircleShape,
                                                                ),
                                                        ) {
                                                            when {
                                                                mat.previewDrawableRes != null -> {
                                                                    androidx.compose.foundation.Image(
                                                                        painter = androidx.compose.ui.res.painterResource(id = mat.previewDrawableRes),
                                                                        contentDescription = null,
                                                                        contentScale = ContentScale.Crop,
                                                                        modifier = Modifier.fillMaxSize(),
                                                                    )
                                                                }
                                                                mat == FramePaperMaterial.GOLD_FOIL -> {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxSize()
                                                                            .background(
                                                                                Brush.linearGradient(
                                                                                    listOf(
                                                                                        Color(0xFFAE8234),
                                                                                        Color(0xFFF2DA92),
                                                                                        Color(0xFFC69844),
                                                                                        Color(0xFFFAECB8),
                                                                                    )
                                                                                )
                                                                            ),
                                                                    )
                                                                }
                                                                else -> {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxSize()
                                                                            .background(Color(mat.swatchArgb)),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Text(
                                                            text = tr(mat.labelEn, mat.labelPl),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.86f),
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    }
                                                }
                                            }

                                            // Frame Paper Color swatches
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FramePaperColorPreset.entries.forEach { preset ->
                                                    val isSel = config.frameColorArgb == preset.argb
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable(role = Role.Tab) {
                                                                onConfigChange(config.copy(frameColorArgb = preset.argb))
                                                            }
                                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                                            .testTag("frame_color_${preset.name.lowercase()}"),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(30.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(preset.swatchArgb))
                                                                .border(
                                                                    width = if (isSel) 2.5.dp else 1.dp,
                                                                    color = if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.28f),
                                                                    shape = CircleShape,
                                                                ),
                                                        )
                                                        Text(
                                                            text = tr(preset.labelEn, preset.labelPl),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                            color = if (isSel) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.72f),
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        FrameStyleSubTab.DATE_STAMP -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FrameDateStampStyle.entries.forEach { st ->
                                                    val isSel = config.dateStampStyle == st
                                                    CompactEffectChip(
                                                        label = tr(st.labelEn, st.labelPl),
                                                        selected = isSel,
                                                        accentIsWarm = true,
                                                        testTagName = "frame_datestamp_${st.name.lowercase()}",
                                                        onClick = { onConfigChange(config.copy(dateStampStyle = st)) },
                                                    )
                                                }
                                            }

                                            if (config.dateStampStyle != FrameDateStampStyle.NONE) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .minimumInteractiveComponentSize()
                                                            .height(36.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(Color(0xFF1A1A20))
                                                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                                            .clickable(role = Role.Button) {
                                                                draftDateStamp = config.dateStampText
                                                                showDateStampDialog = true
                                                            }
                                                            .padding(horizontal = 10.dp)
                                                            .testTag("frame_datestamp_edit_button"),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.CalendarToday,
                                                            contentDescription = null,
                                                            tint = Color(0xFFFF9632),
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                        Text(
                                                            text = config.dateStampText.ifBlank {
                                                                tr("Auto date (tap to edit)", "Automatyczna data (edytuj)")
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (config.dateStampText.isBlank()) Color.White.copy(alpha = 0.65f) else Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    if (config.dateStampText.isNotBlank()) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .height(36.dp)
                                                                .clip(RoundedCornerShape(50))
                                                                .background(Color(0xFF1C1C23))
                                                                .clickable(role = Role.Button) {
                                                                    onConfigChange(config.copy(dateStampText = ""))
                                                                }
                                                                .padding(horizontal = 10.dp),
                                                        ) {
                                                            Text(
                                                                text = tr("Auto", "Auto"),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.tertiary,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCaptionDialog) {
        AlertDialog(
            onDismissRequest = { showCaptionDialog = false },
            containerColor = Color(0xFF16161B),
            title = {
                Text(
                    text = tr("Frame caption", "Podpis pod ramką"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                OutlinedTextField(
                    value = draftCaption,
                    onValueChange = { if (it.length <= 42) draftCaption = it },
                    placeholder = { Text(tr("e.g. Venice • August '26", "np. Sylwester • 2026/27")) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = MaterialTheme.colorScheme.tertiary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                        cursorColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("frame_caption_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfigChange(config.copy(caption = draftCaption))
                        showCaptionDialog = false
                    },
                    modifier = Modifier.testTag("frame_caption_confirm_button"),
                ) {
                    Text(tr("Done", "Gotowe"), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCaptionDialog = false }) {
                    Text(tr("Cancel", "Anuluj"), color = Color.White.copy(alpha = 0.72f))
                }
            },
        )
    }

    if (showDateStampDialog) {
        AlertDialog(
            onDismissRequest = { showDateStampDialog = false },
            containerColor = Color(0xFF16161B),
            title = {
                Text(
                    text = tr("Analog date stamp", "Analogowy datownik"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                OutlinedTextField(
                    value = draftDateStamp,
                    onValueChange = { if (it.length <= 18) draftDateStamp = it },
                    placeholder = { Text(tr("e.g. '26 12 26", "np. '26 12 26")) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFF9632),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                        cursorColor = Color(0xFFFF9632),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("frame_datestamp_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfigChange(config.copy(dateStampText = draftDateStamp.trim()))
                        showDateStampDialog = false
                    },
                    modifier = Modifier.testTag("frame_datestamp_confirm_button"),
                ) {
                    Text(tr("Done", "Gotowe"), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateStampDialog = false }) {
                    Text(tr("Cancel", "Anuluj"), color = Color.White.copy(alpha = 0.72f))
                }
            },
        )
    }
}

@Composable
private fun FrameMiniPill(
    template: CreativeFrameTemplate,
    sourcePhoto: Bitmap,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val miniBmp by produceState<Bitmap?>(initialValue = null, template, sourcePhoto) {
        value = withContext(Dispatchers.Default) {
            CreativeFrameRenderer.renderFramedBitmap(
                context = context,
                photo = sourcePhoto,
                config = CreativeFrameConfig(
                    template = template,
                    backdrop = FrameBackdrop.AUTO_MATCH,
                    caption = "",
                    cardTiltDegrees = template.defaultTiltDegrees,
                ),
                targetMaxDimension = 180,
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(74.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("frame_strip_${template.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A1A20))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = miniBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = template.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = template.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.80f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BackdropSwatchPill(
    backdrop: FrameBackdrop,
    selected: Boolean,
    customBackdropBitmap: Bitmap? = null,
    onClick: () -> Unit,
) {
    val labelText = tr(backdrop.label, backdrop.labelPl)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("frame_backdrop_${backdrop.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(backdrop.swatchColorArgb))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (backdrop == FrameBackdrop.CUSTOM_PHOTO) {
                if (customBackdropBitmap != null && !customBackdropBitmap.isRecycled) {
                    Image(
                        bitmap = customBackdropBitmap.asImageBitmap(),
                        contentDescription = labelText,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC101014)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(10.dp),
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = labelText,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                val resId = backdrop.previewDrawableRes
                if (resId != null) {
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = labelText,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (backdrop == FrameBackdrop.BLURRED_PHOTO) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF4F6B88), Color(0xFF9C7B68), Color(0xFF2B313E))
                                )
                            )
                    )
                }
            }
        }
        Text(
            text = labelText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.80f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CompactEffectChip(
    label: String,
    selected: Boolean,
    accentIsWarm: Boolean,
    testTagName: String,
    onClick: () -> Unit,
) {
    val activeBg = if (accentIsWarm) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val activeFg = if (accentIsWarm) Color(0xFF101012) else MaterialTheme.colorScheme.onPrimary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) activeBg else Color(0xFF1A1A20))
            .border(
                1.dp,
                if (selected) activeBg else Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(50),
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 11.dp)
            .testTag(testTagName),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) activeFg else Color.White.copy(alpha = 0.86f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MultiPhotoSlotRow(
    slotCount: Int,
    filledCount: Int,
    testTagPrefix: String,
    onPickMultiplePhotos: () -> Unit,
    onReplaceSlotPhoto: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
                    RoundedCornerShape(50),
                )
                .clickable(role = Role.Button, onClick = onPickMultiplePhotos)
                .padding(horizontal = 12.dp)
                .testTag("${testTagPrefix}_pick_multiple_button"),
        ) {
            Text(
                text = tr("Pick $slotCount", "Wybierz $slotCount"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                softWrap = false,
            )
        }
        for (slotIdx in 0 until slotCount) {
            val filled = slotIdx < filledCount
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (filled) Color.White.copy(alpha = 0.14f)
                        else Color(0xFF1A1A20)
                    )
                    .border(
                        1.dp,
                        if (filled) Color.White.copy(alpha = 0.28f)
                        else Color.White.copy(alpha = 0.12f),
                        RoundedCornerShape(50),
                    )
                    .clickable(role = Role.Button) {
                        onReplaceSlotPhoto(slotIdx)
                    }
                    .padding(horizontal = 11.dp)
                    .testTag("${testTagPrefix}_slot_button_$slotIdx"),
            ) {
                Text(
                    text = tr("Slot ${slotIdx + 1}", "Kadr ${slotIdx + 1}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (filled) Color.White else Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
