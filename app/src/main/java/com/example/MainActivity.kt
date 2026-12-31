package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppUpdateChecker
import com.example.data.AppUpdateInfo
import com.example.data.ColorGradingZone
import com.example.data.ColorWheelShift
import com.example.data.CreativeFrameConfig
import com.example.data.CreativeFrameTemplate
import com.example.data.FilmLook
import com.example.data.FrameBackdrop
import com.example.data.HslChannel
import com.example.data.HslChannelAdjust
import com.example.data.LocalMaskKind
import com.example.data.PhotoExifReader
import com.example.data.PortraitStyle
import com.example.data.ScenePreset
import com.example.data.GoboBrushStroke
import com.example.data.GoboLightState
import com.example.data.SkyEnhancerState
import com.example.data.SpotHealStamp
import com.example.data.StudioAction
import com.example.data.ToneCurveChannel
import com.example.data.ToneCurveState
import com.example.ui.AppStrings
import com.example.ui.CreativeFrameCatalogScreen
import com.example.ui.CreativeFrameEditorScreen
import com.example.ui.CropMarqueeOverlay
import com.example.ui.FineTuneDrawer
import com.example.ui.HistogramOverlay
import com.example.ui.InstagramStoryLaunchResult
import com.example.ui.LanguageTogglePill
import com.example.ui.LooksDrawer
import com.example.ui.MaskEditorBar
import com.example.ui.NeuralThinkingOverlay
import com.example.ui.OpenSourceLicensesOverlay
import com.example.ui.SavedPhotoDialog
import com.example.ui.GoboBrushBar
import com.example.ui.SpotHealBar
import com.example.ui.ToneCurveBar
import com.example.ui.StudioHelpOverlay
import com.example.ui.StudioStartScreen
import com.example.ui.SupportCoffeeOverlay
import com.example.ui.UpdateAvailableDialog
import com.example.ui.localizedLabel
import com.example.ui.openSavedPhotoInViewer
import com.example.ui.shareSavedPhoto
import com.example.ui.shareToInstagramStory
import com.example.ui.tr
import com.example.ui.theme.PhotoEnhancerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppStrings.init(this)
        val isRestoringFromSystemState = savedInstanceState != null
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            PhotoEnhancerTheme {
                PhotoEnhancerScreen(isRestoringFromSystemState = isRestoringFromSystemState)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEnhancerScreen(
    isRestoringFromSystemState: Boolean = false,
    viewModel: EnhancerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.initializeSession(isRestoringFromSystemState)
    }

    LaunchedEffect(Unit) {
        availableUpdate = AppUpdateChecker.checkForUpdate(context.applicationContext)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.flushAndPersistSession()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val coroutineScope = rememberCoroutineScope()
    var activeBannerMessage by remember { mutableStateOf<String?>(null) }
    var activeBannerIsError by remember { mutableStateOf(false) }
    var isImmersivePreview by rememberSaveable { mutableStateOf(false) }
    var isCropping by rememberSaveable { mutableStateOf(false) }
    var showFineTune by rememberSaveable { mutableStateOf(false) }
    var showLooksDrawer by rememberSaveable { mutableStateOf(false) }
    var showScenePicker by rememberSaveable { mutableStateOf(false) }
    var isMaskMode by rememberSaveable { mutableStateOf(false) }
    var selectedMaskKind by rememberSaveable { mutableStateOf(LocalMaskKind.LINEAR) }
    var hideMaskGuides by rememberSaveable { mutableStateOf(false) }
    var isMaskGestureActive by remember { mutableStateOf(false) }
    var isSpotHealMode by rememberSaveable { mutableStateOf(false) }
    var spotHealBrushRadius by rememberSaveable { mutableFloatStateOf(SpotHealStamp.DEFAULT_RADIUS_NORM) }
    var showSpotHealPins by rememberSaveable { mutableStateOf(true) }
    var isScrubbingHealSize by remember { mutableStateOf(false) }
    var isGoboBrushMode by rememberSaveable { mutableStateOf(false) }
    var goboBrushRadius by rememberSaveable { mutableFloatStateOf(GoboBrushStroke.DEFAULT_RADIUS_NORM) }
    var goboBrushIsErase by rememberSaveable { mutableStateOf(true) }
    var isScrubbingGoboBrushSize by remember { mutableStateOf(false) }
    var showSkyHorizonLine by rememberSaveable { mutableStateOf(true) }
    var isSkyToolActive by remember { mutableStateOf(false) }
    var isToneCurveMode by rememberSaveable { mutableStateOf(false) }
    var toneCurveBarHeightPx by remember { mutableIntStateOf(0) }
    var isWbEyedropperActive by rememberSaveable { mutableStateOf(false) }
    var isTopMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showSupport by rememberSaveable { mutableStateOf(false) }
    var isHoldingBefore by remember(uiState.originalBitmap) { mutableStateOf(false) }
    var isSplitComparisonEnabled by remember(uiState.originalBitmap) { mutableStateOf(false) }
    var splitPosition by remember(uiState.originalBitmap) { mutableFloatStateOf(0.5f) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Standalone Creative Frame Studio ("Creative Frames / Polaroid")
    var isInFramesStudio by rememberSaveable { mutableStateOf(false) }
    var showFramesCatalog by rememberSaveable { mutableStateOf(false) }
    var framePhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var framePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var framePhotos by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var framePhotoUris by remember { mutableStateOf<List<Uri?>>(emptyList()) }
    var pendingFrameSlotIndex by remember { mutableStateOf<Int?>(null) }
    var frameConfig by remember { mutableStateOf(CreativeFrameConfig()) }
    var frameCustomBackdropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var frameCustomBackdropUri by remember { mutableStateOf<Uri?>(null) }
    var frameHasUnsavedChanges by remember { mutableStateOf(false) }
    var pendingSaveIsFrame by remember { mutableStateOf(false) }
    var showExitFrameConfirmDialog by remember { mutableStateOf(false) }
    var showExitPhotoConfirmDialog by remember { mutableStateOf(false) }
    var savedPhotoStateSignature by remember { mutableStateOf<Int?>(null) }
    var pendingFrameTemplate by remember { mutableStateOf<CreativeFrameTemplate?>(null) }
    var pendingLegacySaveTargetIsFrame by remember { mutableStateOf(false) }

    val photoStateSignature = remember(uiState) {
        uiState.copy(
            isSaving = false,
            saveProgress = 0,
            showSavedDialog = false,
            lastSavedPhoto = null,
            statusMessage = null,
            errorMessage = null,
            showHistogram = false,
            histogramData = null,
        ).hashCode()
    }
    val hasUnsavedPhotoEdits = uiState.originalBitmap != null &&
        uiState.canResetSessionEdits &&
        photoStateSignature != savedPhotoStateSignature

    val requestExitFrames: () -> Unit = {
        if (framePhotoBitmap != null && frameHasUnsavedChanges) {
            showExitFrameConfirmDialog = true
        } else {
            isInFramesStudio = false
            showFramesCatalog = false
        }
    }

    val requestExitPhotoEditor: () -> Unit = {
        if (hasUnsavedPhotoEdits) {
            showExitPhotoConfirmDialog = true
        } else {
            viewModel.clearSession()
        }
    }

    LaunchedEffect(uiState.showSavedDialog, uiState.lastSavedPhoto) {
        if (uiState.showSavedDialog && uiState.lastSavedPhoto != null) {
            if (pendingSaveIsFrame) {
                frameHasUnsavedChanges = false
                pendingSaveIsFrame = false
            } else {
                savedPhotoStateSignature = photoStateSignature
            }
        }
    }

    BackHandler(enabled = showSupport) {
        showSupport = false
    }

    BackHandler(enabled = !showSupport && showLicenses) {
        showLicenses = false
    }

    BackHandler(enabled = !showSupport && !showLicenses && showHelp) {
        showHelp = false
    }

    BackHandler(enabled = !showSupport && !showLicenses && !showHelp && isInFramesStudio && showFramesCatalog && framePhotoBitmap != null) {
        showFramesCatalog = false
    }

    BackHandler(enabled = !showSupport && !showLicenses && !showHelp && isInFramesStudio && (!showFramesCatalog || framePhotoBitmap == null)) {
        requestExitFrames()
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            isImmersivePreview &&
            !isCropping &&
            uiState.originalBitmap != null
    ) {
        isImmersivePreview = false
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            isMaskMode &&
            uiState.originalBitmap != null
    ) {
        isMaskGestureActive = false
        isMaskMode = false
        showFineTune = true
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            isSpotHealMode &&
            uiState.originalBitmap != null
    ) {
        isSpotHealMode = false
        isScrubbingHealSize = false
        showFineTune = true
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            isGoboBrushMode &&
            uiState.originalBitmap != null
    ) {
        isGoboBrushMode = false
        isScrubbingGoboBrushSize = false
        showFineTune = true
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            isToneCurveMode &&
            uiState.originalBitmap != null
    ) {
        isToneCurveMode = false
        showFineTune = true
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            isWbEyedropperActive &&
            uiState.originalBitmap != null
    ) {
        isWbEyedropperActive = false
        showFineTune = true
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            !isMaskMode &&
            !isSpotHealMode &&
            !isGoboBrushMode &&
            !isToneCurveMode &&
            !isWbEyedropperActive &&
            uiState.originalBitmap != null &&
            (showFineTune || showLooksDrawer || showScenePicker)
    ) {
        showFineTune = false
        showLooksDrawer = false
        showScenePicker = false
    }

    BackHandler(
        enabled = !showSupport &&
            !showLicenses &&
            !showHelp &&
            !isInFramesStudio &&
            !isImmersivePreview &&
            !isCropping &&
            !isMaskMode &&
            !isSpotHealMode &&
            !isGoboBrushMode &&
            !isToneCurveMode &&
            !isWbEyedropperActive &&
            !(showFineTune || showLooksDrawer || showScenePicker) &&
            uiState.originalBitmap != null
    ) {
        requestExitPhotoEditor()
    }

    LaunchedEffect(uiState.originalBitmap) {
        if (uiState.originalBitmap == null) {
            savedPhotoStateSignature = null
            showExitPhotoConfirmDialog = false
            isImmersivePreview = false
            isCropping = false
            showFineTune = false
            showLooksDrawer = false
            showScenePicker = false
            isMaskMode = false
            hideMaskGuides = false
            isMaskGestureActive = false
            isSpotHealMode = false
            isScrubbingHealSize = false
            isToneCurveMode = false
            isWbEyedropperActive = false
            isTopMenuExpanded = false
            showHelp = false
            isSplitComparisonEnabled = false
        }
    }

    LaunchedEffect(uiState.enhancedBitmap) {
        if (uiState.enhancedBitmap == null) {
            isSplitComparisonEnabled = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isImmersivePreview = false
                isCropping = false
                showScenePicker = false
                showLooksDrawer = false
                showFineTune = false
                isMaskMode = false
                hideMaskGuides = false
                isMaskGestureActive = false
                isTopMenuExpanded = false
                viewModel.onPhotoSelected(uri)
            }
        },
    )

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val capturedUri = pendingCameraUri
            pendingCameraUri = null
            if (success && capturedUri != null) {
                isImmersivePreview = false
                isCropping = false
                showScenePicker = false
                showLooksDrawer = false
                showFineTune = false
                isMaskMode = false
                hideMaskGuides = false
                isMaskGestureActive = false
                isTopMenuExpanded = false
                viewModel.onPhotoSelected(capturedUri)
            }
        },
    )

    val framePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            val slotIdx = pendingFrameSlotIndex
            pendingFrameSlotIndex = null
            if (uri != null) {
                coroutineScope.launch {
                    val loaded = viewModel.loadCreativeFrameBitmap(uri)
                    val exif = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        PhotoExifReader.readFromUri(context, uri)
                    }
                    if (loaded != null) {
                        if (slotIdx != null) {
                            val nextPhotos = framePhotos.toMutableList()
                            val nextUris = framePhotoUris.toMutableList()
                            val fillPhoto = nextPhotos.firstOrNull() ?: loaded
                            val fillUri = nextUris.firstOrNull() ?: uri
                            while (nextPhotos.size <= slotIdx) nextPhotos.add(fillPhoto)
                            while (nextUris.size <= slotIdx) nextUris.add(fillUri)
                            nextPhotos[slotIdx] = loaded
                            nextUris[slotIdx] = uri
                            framePhotos = nextPhotos
                            framePhotoUris = nextUris
                            framePhotoBitmap = nextPhotos.first()
                            framePhotoUri = nextUris.firstOrNull()
                            if (slotIdx == 0) {
                                frameConfig = frameConfig.copy(exifInfo = exif)
                            }
                            frameHasUnsavedChanges = true
                        } else {
                            framePhotoBitmap = loaded
                            framePhotoUri = uri
                            framePhotos = listOf(loaded)
                            framePhotoUris = listOf(uri)
                            val chosen = pendingFrameTemplate
                            pendingFrameTemplate = null
                            frameConfig = if (chosen != null) {
                                frameConfig.copy(
                                    template = chosen,
                                    cardTiltDegrees = chosen.defaultTiltDegrees,
                                    photoScale = 1f,
                                    photoOffsetX = 0f,
                                    photoOffsetY = 0f,
                                    exifInfo = exif,
                                )
                            } else {
                                frameConfig.copy(
                                    photoScale = 1f,
                                    photoOffsetX = 0f,
                                    photoOffsetY = 0f,
                                    exifInfo = exif,
                                )
                            }
                            frameHasUnsavedChanges = false
                        }
                        showFramesCatalog = false
                        isInFramesStudio = true
                    } else {
                        pendingFrameTemplate = null
                        viewModel.showTransientMessage("Could not load the selected photo.")
                    }
                }
            } else {
                pendingFrameTemplate = null
            }
        },
    )

    val frameMultiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5),
        onResult = { uris ->
            val chosen = pendingFrameTemplate
            pendingFrameTemplate = null
            if (uris.isNotEmpty()) {
                coroutineScope.launch {
                    val loadedPairs = uris.take(5).mapNotNull { uri ->
                        viewModel.loadCreativeFrameBitmap(uri)?.let { bmp -> bmp to uri }
                    }
                    if (loadedPairs.isNotEmpty()) {
                        val firstUri = loadedPairs.first().second
                        val exif = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            PhotoExifReader.readFromUri(context, firstUri)
                        }
                        framePhotos = loadedPairs.map { it.first }
                        framePhotoUris = loadedPairs.map { it.second }
                        framePhotoBitmap = framePhotos.first()
                        framePhotoUri = firstUri
                        frameConfig = if (chosen != null) {
                            frameConfig.copy(
                                template = chosen,
                                cardTiltDegrees = chosen.defaultTiltDegrees,
                                photoScale = 1f,
                                photoOffsetX = 0f,
                                photoOffsetY = 0f,
                                exifInfo = exif,
                            )
                        } else {
                            frameConfig.copy(
                                photoScale = 1f,
                                photoOffsetX = 0f,
                                photoOffsetY = 0f,
                                exifInfo = exif,
                            )
                        }
                        frameHasUnsavedChanges = false
                        showFramesCatalog = false
                        isInFramesStudio = true
                    } else {
                        viewModel.showTransientMessage("Could not load the selected photos.")
                    }
                }
            }
        },
    )

    val loadBackdropErrorMsg = tr(
        "Could not load the backdrop photo.",
        "Nie udało się wczytać zdjęcia tła.",
    )
    val frameCustomBackdropPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    val loaded = viewModel.loadCreativeFrameBitmap(uri)
                    if (loaded != null) {
                        frameCustomBackdropBitmap = loaded
                        frameCustomBackdropUri = uri
                        frameConfig = frameConfig.copy(backdrop = FrameBackdrop.CUSTOM_PHOTO)
                        frameHasUnsavedChanges = true
                    } else {
                        viewModel.showTransientMessage(loadBackdropErrorMsg)
                    }
                }
            }
        },
    )

    val legacyWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                if (pendingLegacySaveTargetIsFrame) {
                    val activeFrameBmp = framePhotoBitmap
                    if (activeFrameBmp != null) {
                        val listBmps = framePhotos.ifEmpty { listOf(activeFrameBmp) }
                        val listUris = framePhotoUris.ifEmpty { listOf(framePhotoUri) }
                        pendingSaveIsFrame = true
                        viewModel.saveCreativeFrameToGallery(
                            sourceBitmaps = listBmps,
                            sourceUris = listUris,
                            config = frameConfig,
                            customBackdrop = frameCustomBackdropBitmap,
                            customBackdropUri = frameCustomBackdropUri,
                        )
                    }
                } else {
                    pendingSaveIsFrame = false
                    viewModel.saveToGallery()
                }
            }
            pendingLegacySaveTargetIsFrame = false
        },
    )

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        val err = uiState.errorMessage
        val status = uiState.statusMessage
        val msg = err ?: status
        if (!msg.isNullOrBlank()) {
            activeBannerMessage = msg
            activeBannerIsError = !err.isNullOrBlank()
            viewModel.consumeMessages()
        }
    }

    LaunchedEffect(activeBannerMessage, activeBannerIsError) {
        if (activeBannerMessage != null) {
            delay(if (activeBannerIsError) 3400L else 1700L)
            activeBannerMessage = null
        }
    }

    val launchGalleryPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchCameraCapture = {
        try {
            val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(captureDir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile,
            )
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } catch (_: Exception) {
            pendingCameraUri = null
            viewModel.showTransientMessage("No camera app available on this device.")
        }
    }

    val saveEnhancedPhoto = {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingLegacySaveTargetIsFrame = false
            legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            pendingSaveIsFrame = false
            viewModel.saveToGallery()
        }
    }

    val saveCreativeFrame = {
        val activeFrameBmp = framePhotoBitmap
        if (activeFrameBmp != null) {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingLegacySaveTargetIsFrame = true
                legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                val listBmps = framePhotos.ifEmpty { listOf(activeFrameBmp) }
                val listUris = framePhotoUris.ifEmpty { listOf(framePhotoUri) }
                pendingSaveIsFrame = true
                viewModel.saveCreativeFrameToGallery(
                    sourceBitmaps = listBmps,
                    sourceUris = listUris,
                    config = frameConfig,
                    customBackdrop = frameCustomBackdropBitmap,
                    customBackdropUri = frameCustomBackdropUri,
                )
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Black,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        val orig = uiState.originalBitmap
        val enhanced = uiState.enhancedBitmap
        val activeFramePhoto = framePhotoBitmap

        Box(modifier = Modifier.fillMaxSize()) {
            if (isInFramesStudio) {
                if (showFramesCatalog || activeFramePhoto == null) {
                    CreativeFrameCatalogScreen(
                        userPhoto = activeFramePhoto,
                        userPhotos = framePhotos,
                        selectedTemplate = frameConfig.template,
                        onSelectTemplate = { template ->
                            if (activeFramePhoto == null) {
                                pendingFrameTemplate = template
                                pendingFrameSlotIndex = null
                                if (template.requiredPhotoCount > 1) {
                                    frameMultiPhotoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } else {
                                    framePhotoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            } else {
                                frameConfig = frameConfig.copy(
                                    template = template,
                                    cardTiltDegrees = template.defaultTiltDegrees,
                                    photoScale = 1f,
                                    photoOffsetX = 0f,
                                    photoOffsetY = 0f,
                                )
                                showFramesCatalog = false
                            }
                        },
                        onPickPhoto = {
                            pendingFrameTemplate = null
                            pendingFrameSlotIndex = null
                            framePhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onBack = {
                            if (showFramesCatalog && activeFramePhoto != null) {
                                showFramesCatalog = false
                            } else {
                                isInFramesStudio = false
                                showFramesCatalog = false
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CreativeFrameEditorScreen(
                        sourcePhoto = activeFramePhoto,
                        sourcePhotos = framePhotos,
                        config = frameConfig,
                        isSaving = uiState.isSaving,
                        saveProgress = uiState.saveProgress,
                        onConfigChange = { next ->
                            if (next != frameConfig) {
                                frameConfig = next
                                frameHasUnsavedChanges = true
                            }
                        },
                        onOpenCatalog = { showFramesCatalog = true },
                        onPickPhoto = {
                            pendingFrameTemplate = null
                            pendingFrameSlotIndex = null
                            framePhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPickMultiplePhotos = {
                            pendingFrameTemplate = null
                            pendingFrameSlotIndex = null
                            frameMultiPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onReplaceSlotPhoto = { slotIdx ->
                            pendingFrameTemplate = null
                            pendingFrameSlotIndex = slotIdx
                            framePhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        customBackdropBitmap = frameCustomBackdropBitmap,
                        onPickCustomBackdrop = {
                            frameCustomBackdropPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onSave = saveCreativeFrame,
                        onBack = requestExitFrames,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else if (orig == null) {
                StudioStartScreen(
                    onPickPhoto = launchGalleryPicker,
                    onOpenFrames = {
                        isInFramesStudio = true
                        showFramesCatalog = true
                    },
                    onOpenSupport = {
                        showSupport = true
                    },
                    availableUpdate = availableUpdate,
                    onOpenUpdateDetails = {
                        showUpdateDialog = true
                    },
                    onDismissUpdate = {
                        availableUpdate?.let { AppUpdateChecker.dismissVersion(context, it.latestTag) }
                        availableUpdate = null
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) {
                    val visibleMaskKind = if (isMaskMode && !isImmersivePreview && !isCropping) {
                        selectedMaskKind
                    } else {
                        null
                    }
                    val density = LocalDensity.current
                    val curveActive = isToneCurveMode && !isImmersivePreview && !isCropping && !isMaskMode && !isSpotHealMode
                    val measuredCurveDp = if (toneCurveBarHeightPx > 0) {
                        with(density) { toneCurveBarHeightPx.toDp() }
                    } else {
                        292.dp
                    }
                    val viewerBottomPad by animateDpAsState(
                        targetValue = if (curveActive) measuredCurveDp else 0.dp,
                        animationSpec = tween(durationMillis = 220),
                        label = "curve_viewer_bottom_pad",
                    )
                    val viewerTopPad by animateDpAsState(
                        targetValue = if (curveActive) 62.dp else 0.dp,
                        animationSpec = tween(durationMillis = 220),
                        label = "curve_viewer_top_pad",
                    )
                    PhotoComparisonViewer(
                        originalBitmap = orig,
                        enhancedBitmap = enhanced,
                        isHoldingBefore = isHoldingBefore,
                        onHoldingBeforeChange = { isHoldingBefore = it },
                        isSplitComparisonEnabled = isSplitComparisonEnabled,
                        splitPosition = splitPosition,
                        onSplitPositionChange = { splitPosition = it },
                        activeMaskKind = visibleMaskKind,
                        linearMask = uiState.linearMask,
                        radialMask = uiState.radialMask,
                        hideMaskGuides = hideMaskGuides,
                        onLinearMaskChange = { viewModel.setLinearMask(it) },
                        onRadialMaskChange = { viewModel.setRadialMask(it) },
                        onMaskInteractionActiveChange = { isMaskGestureActive = it },
                        onMaskDragFinished = { viewModel.commitLiveAdjustment() },
                        badgeTopOffset = if (isImmersivePreview || isMaskGestureActive) 14.dp else 62.dp,
                        showBadges = !isImmersivePreview && !isMaskGestureActive && !isWbEyedropperActive && !isSpotHealMode && !isToneCurveMode,
                        showHoldBadge = false,
                        isWbEyedropperActive = isWbEyedropperActive && !isImmersivePreview && !isCropping && !isMaskMode && !isSpotHealMode && !isToneCurveMode,
                        onWbSamplePoint = { normX, normY ->
                            viewModel.applyWhiteBalanceFromPoint(normX, normY)
                            isWbEyedropperActive = false
                            showFineTune = true
                        },
                        isSpotHealMode = isSpotHealMode && !isImmersivePreview && !isCropping && !isMaskMode && !isToneCurveMode,
                        spotHeals = uiState.spotHeals,
                        spotHealBrushRadius = spotHealBrushRadius,
                        showSpotHealPins = showSpotHealPins,
                        showSpotHealSizePreview = isScrubbingHealSize,
                        onAddSpotHeal = { stamp -> viewModel.addSpotHeal(stamp) },
                        isGoboBrushMode = isGoboBrushMode && !isImmersivePreview && !isCropping && !isMaskMode && !isSpotHealMode && !isToneCurveMode,
                        goboBrushRadius = goboBrushRadius,
                        goboBrushIsErase = goboBrushIsErase,
                        showGoboBrushSizePreview = isScrubbingGoboBrushSize,
                        onCommitGoboStrokes = { batch -> viewModel.addGoboBrushStrokes(batch) },
                        showSkyHorizonLine = showFineTune &&
                            isSkyToolActive &&
                            showSkyHorizonLine &&
                            uiState.skyEnhancer.mood != com.example.data.SkyMood.OFF &&
                            !isImmersivePreview &&
                            !isCropping &&
                            !isMaskMode &&
                            !isSpotHealMode &&
                            !isToneCurveMode,
                        skyHorizonFraction = uiState.skyEnhancer.horizon,
                        liveGpuLightColorDelta = uiState.liveGpuLightColorDelta,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (curveActive) Modifier.statusBarsPadding() else Modifier)
                            .padding(top = viewerTopPad, bottom = viewerBottomPad),
                    )

                    val targetPreset = if (uiState.scenePreset == ScenePreset.AUTO) {
                        uiState.sceneAnalysis?.recommendedPreset ?: ScenePreset.AUTO
                    } else {
                        uiState.scenePreset
                    }
                    NeuralThinkingOverlay(
                        visible = uiState.isEnhancing,
                        preset = targetPreset,
                        enhanceMode = uiState.enhanceMode,
                        portraitStyle = if (targetPreset == ScenePreset.PORTRAIT || uiState.isPortraitContext) {
                            uiState.portraitStyle
                        } else {
                            PortraitStyle.NATURAL
                        },
                        progress = uiState.enhanceProgress,
                        stageTitle = uiState.enhanceStageTitle,
                        stageDetail = uiState.enhanceStageDetail,
                        photoBitmap = orig,
                        photoWidth = orig.width,
                        photoHeight = orig.height,
                    )

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && !isMaskGestureActive,
                        enter = fadeIn() + slideInVertically { -it / 2 },
                        exit = fadeOut() + slideOutVertically { -it / 2 },
                        modifier = Modifier.align(Alignment.TopCenter),
                    ) {
                        FloatingTopOverlay(
                            uiState = uiState,
                            isHoldingBefore = isHoldingBefore,
                            isSplitComparisonEnabled = isSplitComparisonEnabled,
                            isMenuExpanded = isTopMenuExpanded,
                            onToggleSplitComparison = {
                                val next = !isSplitComparisonEnabled
                                isSplitComparisonEnabled = next
                                if (next) {
                                    splitPosition = 0.5f
                                }
                            },
                            onPickPhoto = {
                                isTopMenuExpanded = false
                                launchGalleryPicker()
                            },
                            onTakePhoto = {
                                isTopMenuExpanded = false
                                launchCameraCapture()
                            },
                            onOpenCrop = {
                                isTopMenuExpanded = false
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskMode = false
                                isMaskGestureActive = false
                                isWbEyedropperActive = false
                                isCropping = true
                            },
                            onOpenFrames = {
                                isTopMenuExpanded = false
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskMode = false
                                isMaskGestureActive = false
                                isWbEyedropperActive = false
                                val activeBmp = uiState.enhancedBitmap ?: uiState.originalBitmap
                                val activeUri = if (
                                    uiState.hasEnhancedResult ||
                                    uiState.hasCrop ||
                                    uiState.rotationQuarterTurns != 0 ||
                                    uiState.isStraightenModified ||
                                    uiState.hasFineTuneModifications
                                ) {
                                    null
                                } else {
                                    uiState.selectedUri
                                }
                                framePhotoBitmap = activeBmp
                                framePhotoUri = activeUri
                                framePhotos = if (activeBmp != null) listOf(activeBmp) else emptyList()
                                framePhotoUris = listOf(activeUri)
                                val exifSourceUri = uiState.selectedUri
                                frameConfig = frameConfig.copy(
                                    photoScale = 1f,
                                    photoOffsetX = 0f,
                                    photoOffsetY = 0f,
                                    exifInfo = null,
                                )
                                if (exifSourceUri != null) {
                                    coroutineScope.launch {
                                        val exif = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            PhotoExifReader.readFromUri(context, exifSourceUri)
                                        }
                                        frameConfig = frameConfig.copy(exifInfo = exif)
                                    }
                                }
                                frameHasUnsavedChanges = false
                                showFramesCatalog = true
                                isInFramesStudio = true
                            },
                            onToggleMenu = { isTopMenuExpanded = !isTopMenuExpanded },
                            onReEnhance = {
                                isTopMenuExpanded = false
                                showScenePicker = false
                                viewModel.enhancePhoto()
                            },
                            onToggleHistogram = {
                                isTopMenuExpanded = false
                                viewModel.toggleHistogram()
                            },
                            onShareSaved = {
                                val saved = uiState.lastSavedPhoto
                                if (saved != null) {
                                    isTopMenuExpanded = false
                                    if (!shareSavedPhoto(context, saved)) {
                                        viewModel.showTransientMessage("No app available to share this photo.")
                                    }
                                }
                            },
                            onResetEdits = {
                                isTopMenuExpanded = false
                                viewModel.revertToOriginal()
                            },
                            onToggleImmersive = {
                                isTopMenuExpanded = false
                                isImmersivePreview = true
                            },
                            onOpenHelp = {
                                isTopMenuExpanded = false
                                showHelp = true
                            },
                            onOpenLicenses = {
                                isTopMenuExpanded = false
                                showLicenses = true
                            },
                            onOpenSupport = {
                                isTopMenuExpanded = false
                                showSupport = true
                            },
                            onClose = {
                                isTopMenuExpanded = false
                                requestExitPhotoEditor()
                            },
                        )
                    }

                    val histogramData = uiState.histogramData
                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && !isMaskGestureActive && uiState.showHistogram && histogramData != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(
                                start = 14.dp,
                                top = 66.dp,
                            ),
                    ) {
                        if (histogramData != null) {
                            HistogramOverlay(
                                data = histogramData,
                                onHide = { viewModel.toggleHistogram() },
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isImmersivePreview,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 10.dp, end = 12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        ) {
                            IconButton(
                                onClick = { isImmersivePreview = false },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("show_hud_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FullscreenExit,
                                    contentDescription = "Show studio tools",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && !isMaskMode && !isSpotHealMode && !isGoboBrushMode && !isToneCurveMode && !isWbEyedropperActive,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        FloatingBottomStudioDock(
                            uiState = uiState,
                            showScenePicker = showScenePicker,
                            showLooksDrawer = showLooksDrawer,
                            showFineTune = showFineTune,
                            onToggleScenePicker = {
                                val next = !showScenePicker
                                showScenePicker = next
                                if (next) {
                                    showLooksDrawer = false
                                    showFineTune = false
                                }
                            },
                            onToggleLooksDrawer = {
                                val next = !showLooksDrawer
                                showLooksDrawer = next
                                if (next) {
                                    showScenePicker = false
                                    showFineTune = false
                                }
                            },
                            onToggleFineTune = {
                                val next = !showFineTune
                                showFineTune = next
                                if (next) {
                                    showScenePicker = false
                                    showLooksDrawer = false
                                }
                            },
                            onEffectStrengthChange = { viewModel.setEffectStrength(it) },
                            onNeuralHdrChange = { viewModel.setNeuralHdrLevel(it) },
                            onNeuralHdrAutoSelect = { viewModel.setNeuralHdrAuto() },
                            onNeuralHdrOffSelect = { viewModel.setNeuralHdrOff() },
                            onSkinSmoothChange = { viewModel.setSkinSmoothLevel(it) },
                            onDodgeBurnChange = { viewModel.setDodgeBurnLevel(it) },
                            onDeShineChange = { viewModel.setDeShineLevel(it) },
                            onPortraitEyePolishChange = { viewModel.setPortraitEyePolishLevel(it) },
                            onLipsTeethChange = { viewModel.setLipsTeethLevel(it) },
                            onPortraitBokehChange = { viewModel.setPortraitBokehLevel(it) },
                            onPortraitLensChange = { viewModel.setPortraitLensMm(it) },
                            onSubjectRelightChange = { viewModel.setSubjectRelight(it) },
                            onExposureChange = { viewModel.setExposure(it) },
                            onBrightnessChange = { viewModel.setBrightness(it) },
                            onContrastChange = { viewModel.setContrast(it) },
                            onHighlightsChange = { viewModel.setHighlights(it) },
                            onShadowsChange = { viewModel.setShadows(it) },
                            onBlacksChange = { viewModel.setBlacks(it) },
                            onClarityChange = { viewModel.setClarity(it) },
                            onDehazeChange = { viewModel.setDehaze(it) },
                            onSkyEnhancerChange = { sky, immediate -> viewModel.setSkyEnhancer(sky, immediate) },
                            onGoboLightChange = { gobo, immediate -> viewModel.setGoboLight(gobo, immediate) },
                            onOpenGoboBrushMode = {
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskMode = false
                                isMaskGestureActive = false
                                isSpotHealMode = false
                                isToneCurveMode = false
                                isWbEyedropperActive = false
                                isScrubbingGoboBrushSize = false
                                isGoboBrushMode = true
                            },
                            showSkyHorizonLine = showSkyHorizonLine,
                            onToggleSkyHorizonLine = { showSkyHorizonLine = !showSkyHorizonLine },
                            onSkyToolActiveChange = { isSkyToolActive = it },
                            onTemperatureChange = { viewModel.setTemperature(it) },
                            onTintChange = { viewModel.setTint(it) },
                            onSaturationChange = { viewModel.setSaturation(it) },
                            onHslChannelAdjust = { ch, adj -> viewModel.setHslChannelAdjust(ch, adj) },
                            onResetHslChannel = { viewModel.resetHslChannel(it) },
                            onResetHslMixer = { viewModel.resetHslMixer() },
                            onColorGradingZoneChange = { zone, shift -> viewModel.setColorGradingZone(zone, shift) },
                            onColorGradingBalanceChange = { viewModel.setColorGradingBalance(it) },
                            onResetColorGradingZone = { viewModel.resetColorGradingZone(it) },
                            onResetColorGrading = { viewModel.resetColorGrading() },
                            onToneCurveChange = { curve, immediate -> viewModel.setToneCurve(curve, immediate) },
                            onResetToneCurveChannel = { viewModel.resetToneCurveChannel(it) },
                            onResetToneCurve = { viewModel.resetToneCurve() },
                            onOpenMaskMode = {
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskGestureActive = false
                                isSpotHealMode = false
                                isToneCurveMode = false
                                isWbEyedropperActive = false
                                isMaskMode = true
                            },
                            onOpenSpotHealMode = {
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskMode = false
                                isMaskGestureActive = false
                                isToneCurveMode = false
                                isWbEyedropperActive = false
                                isScrubbingHealSize = false
                                isSpotHealMode = true
                            },
                            onOpenToneCurveMode = {
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskMode = false
                                isMaskGestureActive = false
                                isSpotHealMode = false
                                isScrubbingHealSize = false
                                isWbEyedropperActive = false
                                isToneCurveMode = true
                            },
                            onStartWbEyedropper = {
                                showScenePicker = false
                                showLooksDrawer = false
                                showFineTune = false
                                isMaskMode = false
                                isMaskGestureActive = false
                                isSpotHealMode = false
                                isToneCurveMode = false
                                isWbEyedropperActive = true
                            },
                            onSaveCurrentAction = { viewModel.saveCurrentAsAction(it) },
                            onApplyAction = { viewModel.applyStudioAction(it) },
                            onRenameAction = { id, name -> viewModel.renameStudioAction(id, name) },
                            onDeleteAction = { viewModel.deleteStudioAction(it) },
                            onImportActionJson = { viewModel.importActionJson(it) },
                            onSharpnessChange = { viewModel.setSharpness(it) },
                            onVignetteChange = { viewModel.setVignette(it) },
                            onFilmGrainChange = { viewModel.setFilmGrain(it) },
                            onHalationChange = { viewModel.setHalation(it) },
                            onFilmLookSelect = { viewModel.setFilmLook(it) },
                            onFilmLookOpacityChange = { viewModel.setFilmLookOpacity(it) },
                            onResetEffectStrength = { viewModel.resetEffectStrength() },
                            onResetNeuralHdr = { viewModel.resetNeuralHdr() },
                            onResetSkinSmooth = { viewModel.resetSkinSmoothLevel() },
                            onResetDodgeBurn = { viewModel.resetDodgeBurnLevel() },
                            onResetDeShine = { viewModel.resetDeShineLevel() },
                            onResetPortraitEyePolish = { viewModel.resetPortraitEyePolishLevel() },
                            onResetLipsTeeth = { viewModel.resetLipsTeethLevel() },
                            onResetPortraitBokeh = { viewModel.resetPortraitBokehLevel() },
                            onResetPortraitLens = { viewModel.resetPortraitLensMm() },
                            onResetSubjectRelight = { viewModel.resetSubjectRelight() },
                            onResetExposure = { viewModel.resetExposure() },
                            onResetBrightness = { viewModel.resetBrightness() },
                            onResetContrast = { viewModel.resetContrast() },
                            onResetHighlights = { viewModel.resetHighlights() },
                            onResetShadows = { viewModel.resetShadows() },
                            onResetBlacks = { viewModel.resetBlacks() },
                            onResetClarity = { viewModel.resetClarity() },
                            onResetDehaze = { viewModel.resetDehaze() },
                            onResetSkyEnhancer = { viewModel.resetSkyEnhancer() },
                            onResetGoboLight = { viewModel.resetGoboLight() },
                            onResetTemperature = { viewModel.resetTemperature() },
                            onResetTint = { viewModel.resetTint() },
                            onResetSaturation = { viewModel.resetSaturation() },
                            onResetSharpness = { viewModel.resetSharpness() },
                            onResetVignette = { viewModel.resetVignette() },
                            onResetFilmGrain = { viewModel.resetFilmGrain() },
                            onResetHalation = { viewModel.resetHalation() },
                            onResetFilmLook = { viewModel.resetFilmLook() },
                            onResetFilmLookOpacity = { viewModel.resetFilmLookOpacity() },
                            onResetFineTune = { viewModel.resetFineTune() },
                            onAdjustmentFinished = { viewModel.commitLiveAdjustment() },
                            onSave = saveEnhancedPhoto,
                            onSelectPreset = { preset ->
                                showScenePicker = false
                                viewModel.setScenePreset(preset)
                            },
                            onSelectEnhanceMode = { mode ->
                                viewModel.setEnhanceMode(mode)
                            },
                            onSelectPortraitStyle = { viewModel.setPortraitStyle(it) },
                            onEnhance = {
                                showScenePicker = false
                                viewModel.enhancePhoto()
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && isMaskMode && !isMaskGestureActive,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        MaskEditorBar(
                            uiState = uiState,
                            enabled = !uiState.isEnhancing,
                            selectedMaskKind = selectedMaskKind,
                            onSelectedMaskKindChange = { selectedMaskKind = it },
                            hideGuides = hideMaskGuides,
                            onToggleHideGuides = { hideMaskGuides = !hideMaskGuides },
                            onLinearMaskChange = { viewModel.setLinearMask(it) },
                            onRadialMaskChange = { viewModel.setRadialMask(it) },
                            onResetLinearMask = { viewModel.resetLinearMask() },
                            onResetRadialMask = { viewModel.resetRadialMask() },
                            onAdjustmentFinished = { viewModel.commitLiveAdjustment() },
                            onExitMaskMode = {
                                isMaskGestureActive = false
                                isMaskMode = false
                                showFineTune = true
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && isSpotHealMode,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        SpotHealBar(
                            stampCount = uiState.spotHeals.size,
                            brushRadiusNorm = spotHealBrushRadius,
                            showPins = showSpotHealPins,
                            isAdjusting = uiState.isAdjusting,
                            enabled = !uiState.isEnhancing,
                            onBrushRadiusChange = { spotHealBrushRadius = it },
                            onScrubbingChange = { isScrubbingHealSize = it },
                            onTogglePins = { showSpotHealPins = !showSpotHealPins },
                            onUndo = { viewModel.undoLastSpotHeal() },
                            onClearAll = { viewModel.clearSpotHeals() },
                            onDone = {
                                isSpotHealMode = false
                                isScrubbingHealSize = false
                                showFineTune = true
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && isGoboBrushMode,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        GoboBrushBar(
                            strokeCount = uiState.goboLight.brushStrokes.size,
                            brushRadiusNorm = goboBrushRadius,
                            isEraseMode = goboBrushIsErase,
                            enabled = !uiState.isEnhancing,
                            onModeChange = { goboBrushIsErase = it },
                            onBrushRadiusChange = { goboBrushRadius = it },
                            onScrubbingChange = { isScrubbingGoboBrushSize = it },
                            onUndo = { viewModel.undoLastGoboBrushStroke() },
                            onClearAll = { viewModel.clearGoboBrushStrokes() },
                            onDone = {
                                isGoboBrushMode = false
                                isScrubbingGoboBrushSize = false
                                showFineTune = true
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && isToneCurveMode,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { toneCurveBarHeightPx = it.height },
                    ) {
                        ToneCurveBar(
                            toneCurve = uiState.toneCurve,
                            histogramData = uiState.histogramData,
                            isHoldingBefore = isHoldingBefore,
                            onHoldingBeforeChange = { isHoldingBefore = it },
                            onCurveChange = { curve, immediate -> viewModel.setToneCurve(curve, immediate) },
                            onResetChannel = { viewModel.resetToneCurveChannel(it) },
                            onResetAll = { viewModel.resetToneCurve() },
                            onDone = {
                                isHoldingBefore = false
                                isToneCurveMode = false
                                showFineTune = true
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = !isImmersivePreview && !isCropping && !isMaskMode && !isSpotHealMode && !isToneCurveMode && isWbEyedropperActive,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF141419).copy(alpha = 0.94f),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .testTag("wb_eyedropper_banner"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Colorize,
                                    contentDescription = tr("White balance picker", "Pipeta balansu bieli"),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = tr("Tap a white or gray area on the photo", "Dotknij białego lub szarego miejsca na zdjęciu"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                                IconButton(
                                    onClick = {
                                        isWbEyedropperActive = false
                                        showFineTune = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("wb_eyedropper_cancel_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("Cancel white balance picker", "Anuluj pipetę balansu bieli"),
                                        tint = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    val cropSource = uiState.cropSourceBitmap
                    if (isCropping && cropSource != null) {
                        CropMarqueeOverlay(
                            sourceBitmap = cropSource,
                            initialCrop = uiState.cropRegion,
                            initialAspectMode = uiState.cropAspectMode,
                            initialStraightenDegrees = uiState.straightenDegrees,
                            onRotate90 = { viewModel.rotatePhoto90() },
                            onApplyCrop = { region, mode, deg ->
                                isCropping = false
                                viewModel.applyCrop(region, mode, deg)
                            },
                            onCancel = { isCropping = false },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                }
            }

            val savedPhoto = uiState.lastSavedPhoto
            if (uiState.showSavedDialog && savedPhoto != null) {
                SavedPhotoDialog(
                    savedPhoto = savedPhoto,
                    onOpenPhoto = {
                        viewModel.dismissSavedDialog()
                        if (!openSavedPhotoInViewer(context, savedPhoto)) {
                            viewModel.showTransientMessage("No gallery app found to open this photo.")
                        }
                    },
                    onShareToInstagramStory = {
                        viewModel.dismissSavedDialog()
                        when (shareToInstagramStory(context, savedPhoto)) {
                            InstagramStoryLaunchResult.OPENED_INSTAGRAM_STORY -> Unit
                            InstagramStoryLaunchResult.OPENED_SHARE_FALLBACK -> {
                                viewModel.showTransientMessage("Opened system share menu.")
                            }
                            InstagramStoryLaunchResult.FAILED -> {
                                viewModel.showTransientMessage("Could not share photo.")
                            }
                        }
                    },
                    onShareOther = {
                        viewModel.dismissSavedDialog()
                        if (!shareSavedPhoto(context, savedPhoto)) {
                            viewModel.showTransientMessage("No app available to share this photo.")
                        }
                    },
                    onDismiss = { viewModel.dismissSavedDialog() },
                )
            }

            if (showExitFrameConfirmDialog) {
                ConfirmExitEditingDialog(
                    title = tr("Leave Frame Studio?", "Zakończyć edycję ramki?"),
                    message = tr(
                        "You have unsaved changes in your frame. Leaving now will discard them.",
                        "Rozpoczęto edycję ramki. Wyjście spowoduje utratę niezapisanych zmian.",
                    ),
                    stayLabel = tr("Stay", "Zostań"),
                    exitLabel = tr("Discard & Exit", "Wyjdź bez zapisu"),
                    onStay = { showExitFrameConfirmDialog = false },
                    onConfirmExit = {
                        showExitFrameConfirmDialog = false
                        frameHasUnsavedChanges = false
                        isInFramesStudio = false
                        showFramesCatalog = false
                    },
                )
            }

            val updateInfo = availableUpdate
            if (showUpdateDialog && updateInfo != null) {
                UpdateAvailableDialog(
                    updateInfo = updateInfo,
                    onDownload = {
                        showUpdateDialog = false
                        val opened = AppUpdateChecker.openUpdateInBrowser(context, updateInfo)
                        if (!opened) {
                            viewModel.showTransientMessage(
                                if (AppStrings.isPolish) {
                                    "Nie znaleziono przeglądarki do otwarcia strony wydania."
                                } else {
                                    "No browser found to open the release page."
                                }
                            )
                        }
                    },
                    onLater = {
                        showUpdateDialog = false
                        AppUpdateChecker.dismissVersion(context, updateInfo.latestTag)
                        availableUpdate = null
                    },
                )
            }

            if (showExitPhotoConfirmDialog) {
                ConfirmExitEditingDialog(
                    title = tr("Leave photo editing?", "Zakończyć edycję zdjęcia?"),
                    message = tr(
                        "You have unsaved edits on this photo. Leaving now will discard them.",
                        "Rozpoczęto edycję tego zdjęcia. Wyjście spowoduje utratę niezapisanych zmian.",
                    ),
                    stayLabel = tr("Stay", "Zostań"),
                    exitLabel = tr("Discard & Exit", "Wyjdź bez zapisu"),
                    onStay = { showExitPhotoConfirmDialog = false },
                    onConfirmExit = {
                        showExitPhotoConfirmDialog = false
                        viewModel.clearSession()
                    },
                )
            }

            AnimatedVisibility(
                visible = showHelp,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut() + slideOutVertically { it / 10 },
            ) {
                StudioHelpOverlay(
                    onClose = { showHelp = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            AnimatedVisibility(
                visible = showLicenses,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut() + slideOutVertically { it / 10 },
            ) {
                OpenSourceLicensesOverlay(
                    onClose = { showLicenses = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            AnimatedVisibility(
                visible = showSupport,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut() + slideOutVertically { it / 10 },
            ) {
                SupportCoffeeOverlay(
                    onClose = { showSupport = false },
                    onFeedback = { viewModel.showTransientMessage(it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            val hasTopBar = !isInFramesStudio && orig != null && !isImmersivePreview && !isCropping && !isMaskGestureActive
            val hasVisibleHistogram = hasTopBar && uiState.showHistogram && uiState.histogramData != null
            val bannerTopPadding = when {
                hasVisibleHistogram -> 138.dp
                hasTopBar || isInFramesStudio -> 64.dp
                else -> 14.dp
            }
            AnimatedVisibility(
                visible = !activeBannerMessage.isNullOrBlank(),
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = bannerTopPadding, start = 16.dp, end = 16.dp),
            ) {
                val msgText = activeBannerMessage.orEmpty()
                val accentColor = if (activeBannerIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            role = Role.Button,
                            onClick = { activeBannerMessage = null },
                        )
                        .testTag("studio_status_pill"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF141419).copy(alpha = 0.90f),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .border(
                                width = 1.dp,
                                color = accentColor.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(50),
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = if (activeBannerIsError) {
                                    Icons.Rounded.ErrorOutline
                                } else {
                                    Icons.Rounded.CheckCircle
                                },
                                contentDescription = if (activeBannerIsError) "Dismiss error" else "Dismiss status",
                                tint = accentColor,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = msgText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.95f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingTopOverlay(
    uiState: EnhancerUiState,
    isHoldingBefore: Boolean,
    isSplitComparisonEnabled: Boolean,
    isMenuExpanded: Boolean,
    onToggleSplitComparison: () -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onOpenCrop: () -> Unit,
    onOpenFrames: () -> Unit,
    onToggleMenu: () -> Unit,
    onReEnhance: () -> Unit,
    onToggleHistogram: () -> Unit,
    onShareSaved: () -> Unit,
    onResetEdits: () -> Unit,
    onToggleImmersive: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenSupport: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.64f),
                        Color.Transparent,
                    )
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
            // Left: Clean single slot — either Processing status OR full unclipped Before/After toggle
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (uiState.isAdjusting) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF121215).copy(alpha = 0.88f),
                        modifier = Modifier
                            .height(48.dp)
                            .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .testTag("top_scene_status_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(14.dp)
                                    .testTag("top_adjusting_spinner"),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = tr("Processing...", "Przetwarzanie..."),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else if (uiState.hasEnhancedResult) {
                    val badgeAccent = when {
                        isHoldingBefore || isSplitComparisonEnabled -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val badgeLabel = when {
                        isHoldingBefore -> tr("Original", "Oryginał")
                        isSplitComparisonEnabled -> tr("Split ✓", "Podział ✓")
                        else -> tr("Before / After", "Przed / Po")
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSplitComparisonEnabled || isHoldingBefore) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f)
                        } else {
                            Color(0xFF121215).copy(alpha = 0.86f)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                width = 1.dp,
                                color = badgeAccent.copy(alpha = if (isSplitComparisonEnabled) 0.78f else 0.45f),
                                shape = RoundedCornerShape(50),
                            )
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                enabled = !uiState.isEnhancing,
                                role = Role.Button,
                                onClick = onToggleSplitComparison,
                            )
                            .semantics {
                                contentDescription = if (isSplitComparisonEnabled) {
                                    "Disable Before and After split"
                                } else {
                                    "Enable draggable Before and After split"
                                }
                            }
                            .testTag("comparison_state_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Compare,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Right actions: Pick Photo + Crop + Labeled Dropdown Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF121215).copy(alpha = 0.80f),
                    modifier = Modifier.border(
                        1.dp,
                        Color.White.copy(alpha = 0.12f),
                        CircleShape,
                    ),
                ) {
                    IconButton(
                        onClick = onPickPhoto,
                        enabled = !uiState.isEnhancing && !uiState.isSaving,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pick_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Change photo from gallery",
                            tint = Color.White,
                        )
                    }
                }

                val hasFramingMods = uiState.hasCrop || uiState.rotationQuarterTurns != 0 || uiState.isStraightenModified
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF121215).copy(alpha = 0.80f),
                    modifier = Modifier.border(
                        1.dp,
                        if (hasFramingMods) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                        CircleShape,
                    ),
                ) {
                    IconButton(
                        onClick = onOpenCrop,
                        enabled = !uiState.isEnhancing && !uiState.isSaving,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = if (hasFramingMods) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                Color.White
                            },
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_crop_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = "Crop, rotate, and straighten horizon",
                        )
                    }
                }

                Box {
                    Surface(
                        shape = CircleShape,
                        color = if (isMenuExpanded) MaterialTheme.colorScheme.primary else Color(0xFF121215).copy(alpha = 0.80f),
                        modifier = Modifier.border(
                            1.dp,
                            if (isMenuExpanded) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                            CircleShape,
                        ),
                    ) {
                        IconButton(
                            onClick = onToggleMenu,
                            enabled = !uiState.isEnhancing,
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = if (isMenuExpanded) MaterialTheme.colorScheme.onPrimary else Color.White,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_menu_toggle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More studio options",
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isMenuExpanded,
                        onDismissRequest = onToggleMenu,
                        containerColor = Color(0xFF16161B),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .widthIn(min = 228.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                    ) {
                        val itemColors = MenuDefaults.itemColors(
                            textColor = Color.White.copy(alpha = 0.92f),
                            leadingIconColor = Color.White.copy(alpha = 0.86f),
                            disabledTextColor = Color.White.copy(alpha = 0.36f),
                            disabledLeadingIconColor = Color.White.copy(alpha = 0.32f),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Re-run AI enhancement", "Ulepsz ponownie (AI)")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = itemColors,
                            onClick = onReEnhance,
                            modifier = Modifier.testTag("menu_re_enhance_button"),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Add Creative Frame (Polaroid)", "Dodaj kreatywną ramkę")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.FilterFrames,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                            },
                            colors = itemColors,
                            onClick = onOpenFrames,
                            modifier = Modifier.testTag("menu_open_frames_button"),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Take Photo (Camera)", "Zrób zdjęcie (Aparat)")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = null,
                                )
                            },
                            colors = itemColors,
                            onClick = onTakePhoto,
                            modifier = Modifier.testTag("menu_take_photo_button"),
                        )

                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (uiState.showHistogram) {
                                        tr("Hide RGB histogram", "Ukryj histogram RGB")
                                    } else {
                                        tr("Show RGB histogram", "Pokaż histogram RGB")
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = null,
                                    tint = if (uiState.showHistogram) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.86f),
                                )
                            },
                            colors = itemColors,
                            onClick = onToggleHistogram,
                            modifier = Modifier.testTag("toggle_histogram_button"),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Fullscreen preview", "Podgląd pełnoekranowy")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = null,
                                )
                            },
                            colors = itemColors,
                            onClick = onToggleImmersive,
                            modifier = Modifier.testTag("toggle_immersive_button"),
                        )

                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(tr("Share saved", "Udostępnij zapisane"))
                                    if (!uiState.canShareSavedPhoto) {
                                        Text(
                                            text = tr("Save photo first", "Najpierw zapisz zdjęcie"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.46f),
                                        )
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                )
                            },
                            enabled = uiState.canShareSavedPhoto && !uiState.isSaving,
                            colors = itemColors,
                            onClick = onShareSaved,
                            modifier = Modifier.testTag("top_menu_share_button"),
                        )

                        if (uiState.canResetSessionEdits) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tr("Restore original", "Przywróć oryginał"),
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                    )
                                },
                                colors = itemColors,
                                onClick = onResetEdits,
                                modifier = Modifier.testTag("reset_all_edits_button"),
                            )
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = tr("Language", "Język"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                            LanguageTogglePill()
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                        DropdownMenuItem(
                            text = { Text(tr("Support", "Wesprzyj")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocalCafe,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                            },
                            colors = itemColors,
                            onClick = onOpenSupport,
                            modifier = Modifier.testTag("open_support_button"),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Studio Guide", "Przewodnik")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                            },
                            colors = itemColors,
                            onClick = onOpenHelp,
                            modifier = Modifier.testTag("open_help_button"),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Open Source Licenses", "Licencje Open Source")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Gavel,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = itemColors,
                            onClick = onOpenLicenses,
                            modifier = Modifier.testTag("open_licenses_button"),
                        )

                        DropdownMenuItem(
                            text = { Text(tr("Close photo", "Zamknij zdjęcie")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                )
                            },
                            colors = itemColors,
                            onClick = onClose,
                            modifier = Modifier.testTag("clear_photo_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBottomStudioDock(
    uiState: EnhancerUiState,
    showScenePicker: Boolean,
    showLooksDrawer: Boolean,
    showFineTune: Boolean,
    onToggleScenePicker: () -> Unit,
    onToggleLooksDrawer: () -> Unit,
    onToggleFineTune: () -> Unit,
    onEffectStrengthChange: (Float) -> Unit,
    onNeuralHdrChange: (Float) -> Unit,
    onNeuralHdrAutoSelect: () -> Unit,
    onNeuralHdrOffSelect: () -> Unit,
    onSkinSmoothChange: (Float) -> Unit,
    onDodgeBurnChange: (Float) -> Unit,
    onDeShineChange: (Float) -> Unit,
    onPortraitEyePolishChange: (Float) -> Unit,
    onLipsTeethChange: (Float) -> Unit,
    onPortraitBokehChange: (Float) -> Unit,
    onPortraitLensChange: (Float) -> Unit,
    onSubjectRelightChange: (Float) -> Unit,
    onExposureChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onHighlightsChange: (Float) -> Unit,
    onShadowsChange: (Float) -> Unit,
    onBlacksChange: (Float) -> Unit,
    onClarityChange: (Float) -> Unit,
    onDehazeChange: (Float) -> Unit,
    onSkyEnhancerChange: (SkyEnhancerState, Boolean) -> Unit,
    onGoboLightChange: (GoboLightState, Boolean) -> Unit = { _, _ -> },
    onOpenGoboBrushMode: () -> Unit = {},
    showSkyHorizonLine: Boolean = true,
    onToggleSkyHorizonLine: () -> Unit = {},
    onSkyToolActiveChange: (Boolean) -> Unit = {},
    onTemperatureChange: (Float) -> Unit,
    onTintChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onHslChannelAdjust: (HslChannel, HslChannelAdjust) -> Unit,
    onResetHslChannel: (HslChannel) -> Unit,
    onResetHslMixer: () -> Unit,
    onColorGradingZoneChange: (ColorGradingZone, ColorWheelShift) -> Unit,
    onColorGradingBalanceChange: (Float) -> Unit,
    onResetColorGradingZone: (ColorGradingZone) -> Unit,
    onResetColorGrading: () -> Unit,
    onToneCurveChange: (ToneCurveState, Boolean) -> Unit,
    onResetToneCurveChannel: (ToneCurveChannel) -> Unit,
    onResetToneCurve: () -> Unit,
    onOpenMaskMode: () -> Unit,
    onOpenSpotHealMode: () -> Unit,
    onOpenToneCurveMode: () -> Unit,
    onStartWbEyedropper: () -> Unit,
    onSaveCurrentAction: (String) -> Unit,
    onApplyAction: (StudioAction) -> Unit,
    onRenameAction: (String, String) -> Unit,
    onDeleteAction: (String) -> Unit,
    onImportActionJson: (String) -> Boolean,
    onSharpnessChange: (Float) -> Unit,
    onVignetteChange: (Float) -> Unit,
    onFilmGrainChange: (Float) -> Unit,
    onHalationChange: (Float) -> Unit,
    onFilmLookSelect: (FilmLook) -> Unit,
    onFilmLookOpacityChange: (Float) -> Unit,
    onResetEffectStrength: () -> Unit,
    onResetNeuralHdr: () -> Unit,
    onResetSkinSmooth: () -> Unit,
    onResetDodgeBurn: () -> Unit,
    onResetDeShine: () -> Unit,
    onResetPortraitEyePolish: () -> Unit,
    onResetLipsTeeth: () -> Unit,
    onResetPortraitBokeh: () -> Unit,
    onResetPortraitLens: () -> Unit,
    onResetSubjectRelight: () -> Unit,
    onResetExposure: () -> Unit,
    onResetBrightness: () -> Unit,
    onResetContrast: () -> Unit,
    onResetHighlights: () -> Unit,
    onResetShadows: () -> Unit,
    onResetBlacks: () -> Unit,
    onResetClarity: () -> Unit,
    onResetDehaze: () -> Unit,
    onResetSkyEnhancer: () -> Unit,
    onResetGoboLight: () -> Unit = {},
    onResetTemperature: () -> Unit,
    onResetTint: () -> Unit,
    onResetSaturation: () -> Unit,
    onResetSharpness: () -> Unit,
    onResetVignette: () -> Unit,
    onResetFilmGrain: () -> Unit,
    onResetHalation: () -> Unit,
    onResetFilmLook: () -> Unit,
    onResetFilmLookOpacity: () -> Unit,
    onResetFineTune: () -> Unit,
    onAdjustmentFinished: () -> Unit,
    onSave: () -> Unit,
    onSelectPreset: (ScenePreset) -> Unit,
    onSelectEnhanceMode: (EnhanceMode) -> Unit,
    onSelectPortraitStyle: (PortraitStyle) -> Unit,
    onEnhance: () -> Unit,
) {
    val hasTuneSliderEdits = uiState.isEffectStrengthModified ||
        uiState.isNeuralHdrModified ||
        (uiState.isPortraitContext &&
            (uiState.isSkinSmoothModified ||
                uiState.isPortraitLensModified ||
                uiState.isPortraitBokehModified ||
                uiState.isPortraitEyePolishModified ||
                uiState.isDodgeBurnModified ||
                uiState.isDeShineModified ||
                uiState.isLipsTeethModified)) ||
        uiState.isTemperatureModified ||
        uiState.isTintModified ||
        uiState.isSaturationModified ||
        uiState.isHslModified ||
        uiState.isColorGradingModified ||
        uiState.isToneCurveModified ||
        uiState.isSpotHealModified ||
        uiState.isLocalMaskModified ||
        uiState.isSharpnessModified ||
        uiState.isHighlightsModified ||
        uiState.isShadowsModified ||
        uiState.isBlacksModified ||
        uiState.isClarityModified ||
        uiState.isVignetteModified ||
        uiState.isFilmGrainModified ||
        uiState.isHalationModified ||
        uiState.isSubjectRelightModified ||
        uiState.isDehazeModified

    val hasPresetLook = uiState.isFilmLookModified || uiState.isFilmLookOpacityModified

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.56f),
                        Color.Black.copy(alpha = 0.86f),
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(visible = showLooksDrawer) {
                LooksDrawer(
                    uiState = uiState,
                    enabled = !uiState.isEnhancing,
                    onFilmLookSelect = onFilmLookSelect,
                    onFilmLookOpacityChange = onFilmLookOpacityChange,
                    onResetFilmLook = onResetFilmLook,
                    onResetFilmLookOpacity = onResetFilmLookOpacity,
                    onAdjustmentFinished = onAdjustmentFinished,
                    onSaveCurrentAction = onSaveCurrentAction,
                    onApplyAction = onApplyAction,
                    onRenameAction = onRenameAction,
                    onDeleteAction = onDeleteAction,
                    onImportActionJson = onImportActionJson,
                )
            }

            AnimatedVisibility(visible = showFineTune) {
                FineTuneDrawer(
                    uiState = uiState,
                    enabled = !uiState.isEnhancing,
                    onEffectStrengthChange = onEffectStrengthChange,
                    onNeuralHdrChange = onNeuralHdrChange,
                    onNeuralHdrAutoSelect = onNeuralHdrAutoSelect,
                    onNeuralHdrOffSelect = onNeuralHdrOffSelect,
                    onSkinSmoothChange = onSkinSmoothChange,
                    onDodgeBurnChange = onDodgeBurnChange,
                    onDeShineChange = onDeShineChange,
                    onPortraitEyePolishChange = onPortraitEyePolishChange,
                    onLipsTeethChange = onLipsTeethChange,
                    onPortraitBokehChange = onPortraitBokehChange,
                    onPortraitLensChange = onPortraitLensChange,
                    onSubjectRelightChange = onSubjectRelightChange,
                    onExposureChange = onExposureChange,
                    onBrightnessChange = onBrightnessChange,
                    onContrastChange = onContrastChange,
                    onHighlightsChange = onHighlightsChange,
                    onShadowsChange = onShadowsChange,
                    onBlacksChange = onBlacksChange,
                    onClarityChange = onClarityChange,
                    onDehazeChange = onDehazeChange,
                    onSkyEnhancerChange = onSkyEnhancerChange,
                    onGoboLightChange = onGoboLightChange,
                    onOpenGoboBrushMode = onOpenGoboBrushMode,
                    showSkyHorizonLine = showSkyHorizonLine,
                    onToggleSkyHorizonLine = onToggleSkyHorizonLine,
                    onSkyToolActiveChange = onSkyToolActiveChange,
                    onTemperatureChange = onTemperatureChange,
                    onTintChange = onTintChange,
                    onSaturationChange = onSaturationChange,
                    onHslChannelAdjust = onHslChannelAdjust,
                    onResetHslChannel = onResetHslChannel,
                    onResetHslMixer = onResetHslMixer,
                    onColorGradingZoneChange = onColorGradingZoneChange,
                    onColorGradingBalanceChange = onColorGradingBalanceChange,
                    onResetColorGradingZone = onResetColorGradingZone,
                    onResetColorGrading = onResetColorGrading,
                    onToneCurveChange = onToneCurveChange,
                    onResetToneCurveChannel = onResetToneCurveChannel,
                    onResetToneCurve = onResetToneCurve,
                    onOpenMaskMode = onOpenMaskMode,
                    onOpenSpotHealMode = onOpenSpotHealMode,
                    onOpenToneCurveMode = onOpenToneCurveMode,
                    onStartWbEyedropper = onStartWbEyedropper,
                    onSharpnessChange = onSharpnessChange,
                    onVignetteChange = onVignetteChange,
                    onFilmGrainChange = onFilmGrainChange,
                    onHalationChange = onHalationChange,
                    onPortraitStyleSelect = onSelectPortraitStyle,
                    onResetEffectStrength = onResetEffectStrength,
                    onResetNeuralHdr = onResetNeuralHdr,
                    onResetSkinSmooth = onResetSkinSmooth,
                    onResetDodgeBurn = onResetDodgeBurn,
                    onResetDeShine = onResetDeShine,
                    onResetPortraitEyePolish = onResetPortraitEyePolish,
                    onResetLipsTeeth = onResetLipsTeeth,
                    onResetPortraitBokeh = onResetPortraitBokeh,
                    onResetPortraitLens = onResetPortraitLens,
                    onResetPortraitStyle = { onSelectPortraitStyle(PortraitStyle.NATURAL) },
                    onResetSubjectRelight = onResetSubjectRelight,
                    onResetExposure = onResetExposure,
                    onResetBrightness = onResetBrightness,
                    onResetContrast = onResetContrast,
                    onResetHighlights = onResetHighlights,
                    onResetShadows = onResetShadows,
                    onResetBlacks = onResetBlacks,
                    onResetClarity = onResetClarity,
                    onResetDehaze = onResetDehaze,
                    onResetSkyEnhancer = onResetSkyEnhancer,
                    onResetGoboLight = onResetGoboLight,
                    onResetTemperature = onResetTemperature,
                    onResetTint = onResetTint,
                    onResetSaturation = onResetSaturation,
                    onResetSharpness = onResetSharpness,
                    onResetVignette = onResetVignette,
                    onResetFilmGrain = onResetFilmGrain,
                    onResetHalation = onResetHalation,
                    onResetAll = onResetFineTune,
                    onAdjustmentFinished = onAdjustmentFinished,
                )
            }

            AnimatedVisibility(visible = showScenePicker) {
                SceneAndEngineDrawer(
                    selectedPreset = uiState.scenePreset,
                    detectedRecommended = uiState.sceneAnalysis?.recommendedPreset,
                    selectedEngine = uiState.enhanceMode,
                    enabled = !uiState.isEnhancing,
                    onSelectPreset = onSelectPreset,
                    onSelectEngine = onSelectEnhanceMode,
                )
            }

            // 4-item uncluttered studio bottom dock: [Scene] [Looks] [Tune] [Enhance / Save]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // 1. Scene Preset Picker Pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (showScenePicker) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color(0xFF151519).copy(alpha = 0.86f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(
                            1.dp,
                            if (showScenePicker) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White.copy(alpha = 0.12f)
                            },
                            RoundedCornerShape(50),
                        )
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            enabled = !uiState.isEnhancing,
                            role = Role.Button,
                            onClick = onToggleScenePicker,
                        )
                        .semantics {
                            contentDescription = tr(
                                "Scene: ${uiState.scenePreset.localizedLabel()}. Tap to choose mode",
                                "Scena: ${uiState.scenePreset.localizedLabel()}. Dotknij, aby wybrać tryb",
                            )
                        }
                        .testTag("scene_picker_toggle_button"),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val contentTint = if (showScenePicker) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color.White
                        }
                        val compact = maxWidth < 86.dp
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = sceneIcon(uiState.scenePreset),
                                contentDescription = null,
                                tint = contentTint,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = uiState.scenePreset.localizedLabel(),
                                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = contentTint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = if (showScenePicker) {
                                    Icons.Rounded.KeyboardArrowDown
                                } else {
                                    Icons.Rounded.KeyboardArrowUp
                                },
                                contentDescription = null,
                                tint = contentTint.copy(alpha = 0.75f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                // 2. Looks (Color & B&W Presets) Drawer Pill
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (showLooksDrawer) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF151519).copy(alpha = 0.86f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .border(
                                1.dp,
                                if (showLooksDrawer) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                enabled = !uiState.isEnhancing,
                                role = Role.Button,
                                onClick = onToggleLooksDrawer,
                            )
                            .testTag("toggle_looks_drawer_button"),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            val compact = maxWidth < 86.dp
                            val contentTint = if (showLooksDrawer) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                Color.White
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Filter,
                                    contentDescription = tr("Color and B&W looks", "Filtry kolorowe i C&B"),
                                    tint = contentTint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = tr("Looks", "Filtry"),
                                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = contentTint,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    if (hasPresetLook && !showLooksDrawer) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 9.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                    }
                }

                // 3. Edycja (Fine-Tune) Drawer Pill
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (showFineTune) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF151519).copy(alpha = 0.86f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .border(
                                1.dp,
                                if (showFineTune) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                enabled = !uiState.isEnhancing,
                                role = Role.Button,
                                onClick = onToggleFineTune,
                            )
                            .testTag("toggle_fine_tune_button"),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            val compact = maxWidth < 86.dp
                            val contentTint = if (showFineTune) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                Color.White
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = tr("Editing tools", "Narzędzia edycji"),
                                    tint = contentTint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = tr("Tune", "Edycja"),
                                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = contentTint,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    if (hasTuneSliderEdits && !showFineTune) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 9.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                    }
                }

                // 4. Primary Action CTA: "Enhance" before enhancement, "Save" after enhancement
                if (uiState.hasEnhancedResult) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val tertiaryColor = MaterialTheme.colorScheme.tertiary
                    val saveAnimTransition = rememberInfiniteTransition(label = "save_border_orbit")
                    val borderAngle by saveAnimTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1100, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "save_border_angle",
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF1D1D22).copy(alpha = 0.92f),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .drawWithContent {
                                drawContent()
                                val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                                if (uiState.isSaving) {
                                    val rad = Math.toRadians(borderAngle.toDouble())
                                    val dx = cos(rad).toFloat() * (size.width * 0.58f)
                                    val dy = sin(rad).toFloat() * (size.width * 0.58f)
                                    val cx = size.width * 0.5f
                                    val cy = size.height * 0.5f
                                    drawRoundRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                tertiaryColor.copy(alpha = 0.25f),
                                                tertiaryColor,
                                                Color.White,
                                                primaryColor,
                                                tertiaryColor.copy(alpha = 0.25f),
                                            ),
                                            start = Offset(cx - dx, cy - dy),
                                            end = Offset(cx + dx, cy + dy),
                                        ),
                                        cornerRadius = radius,
                                        style = Stroke(width = 2.4.dp.toPx()),
                                    )
                                } else {
                                    drawRoundRect(
                                        color = tertiaryColor.copy(alpha = 0.55f),
                                        cornerRadius = radius,
                                        style = Stroke(width = 1.2.dp.toPx()),
                                    )
                                }
                            }
                            .clickable(
                                enabled = !uiState.isSaving && !uiState.isEnhancing,
                                role = Role.Button,
                                onClick = onSave,
                            )
                            .testTag("save_gallery_button"),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (uiState.isSaving) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxWidth((uiState.saveProgress / 100f).coerceIn(0.06f, 1f))
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    tertiaryColor.copy(alpha = 0.10f),
                                                    tertiaryColor.copy(alpha = 0.26f),
                                                )
                                            )
                                        ),
                                )
                            }
                            val compact = maxWidth < 86.dp
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (uiState.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = tertiaryColor,
                                    )
                                    Text(
                                        text = "${uiState.saveProgress}%",
                                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.testTag("save_progress_text"),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = tr("Save photo at full quality", "Zapisz zdjęcie w pełnej jakości"),
                                        tint = tertiaryColor,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = tr("Save", "Zapisz"),
                                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tertiaryColor,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onEnhance,
                        enabled = !uiState.isEnhancing,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(48.dp)
                            .testTag("enhance_photo_button"),
                    ) {
                        if (uiState.isEnhancing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = tr("Enhance photo", "Ulepsz zdjęcie"),
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tr("Enhance", "Ulepsz"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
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

@Composable
private fun SceneAndEngineDrawer(
    selectedPreset: ScenePreset,
    detectedRecommended: ScenePreset?,
    selectedEngine: EnhanceMode,
    enabled: Boolean,
    onSelectPreset: (ScenePreset) -> Unit,
    onSelectEngine: (EnhanceMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF121215).copy(alpha = 0.92f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .testTag("scene_preset_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Row 1: Single place for Fast vs Neural engine switch + optional auto detection hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("engine_mode_selector"),
                ) {
                    val isFast = selectedEngine == EnhanceMode.FAST_DSP
                    val isNeural = selectedEngine == EnhanceMode.NEURAL_AI
                    EngineChoicePill(
                        label = tr("Fast", "Szybki"),
                        icon = Icons.Rounded.Bolt,
                        selected = isFast,
                        enabled = enabled,
                        onClick = { onSelectEngine(EnhanceMode.FAST_DSP) },
                        testTag = "mode_fast_dsp",
                    )
                    EngineChoicePill(
                        label = "Neural AI",
                        icon = Icons.Rounded.Memory,
                        selected = isNeural,
                        enabled = enabled,
                        onClick = { onSelectEngine(EnhanceMode.NEURAL_AI) },
                        testTag = "mode_neural_ai",
                    )
                }

                if (detectedRecommended != null) {
                    Text(
                        text = tr(
                            en = "Detected: ${detectedRecommended.localizedLabel()}",
                            pl = "Wykryto: ${detectedRecommended.localizedLabel()}",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Row 2: Scene Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScenePreset.entries.forEach { preset ->
                    val isSelected = selectedPreset == preset
                    val label = preset.localizedLabel()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF1A1A20)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                1.dp,
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = { onSelectPreset(preset) },
                            )
                            .testTag("scene_chip_${preset.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = sceneIcon(preset),
                                contentDescription = label,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    Color.White.copy(alpha = 0.84f)
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    Color.White.copy(alpha = 0.88f)
                                },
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

@Composable
private fun EngineChoicePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.tertiary
        } else {
            Color(0xFF1A1A20)
        },
        modifier = Modifier
            .height(48.dp)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(50),
            )
            .clip(RoundedCornerShape(50))
            .clickable(
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF101012) else Color.White.copy(alpha = 0.84f),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFF101012) else Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun sceneIcon(preset: ScenePreset): ImageVector = when (preset) {
    ScenePreset.AUTO -> Icons.Rounded.CenterFocusStrong
    ScenePreset.DSLR -> Icons.Rounded.PhotoCamera
    ScenePreset.DAYLIGHT -> Icons.Rounded.WbSunny
    ScenePreset.NIGHT -> Icons.Rounded.NightsStay
    ScenePreset.PORTRAIT -> Icons.Rounded.Face
    ScenePreset.LANDSCAPE -> Icons.Rounded.Landscape
    ScenePreset.FOOD -> Icons.Rounded.Restaurant
}

@Composable
private fun ConfirmExitEditingDialog(
    title: String,
    message: String,
    stayLabel: String,
    exitLabel: String,
    onStay: () -> Unit,
    onConfirmExit: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onStay,
        containerColor = Color(0xFF16161B),
        titleContentColor = MaterialTheme.colorScheme.primary,
        textContentColor = Color.White.copy(alpha = 0.86f),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.84f),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmExit,
                modifier = Modifier.testTag("confirm_exit_leave_button"),
            ) {
                Text(
                    text = exitLabel,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onStay,
                modifier = Modifier.testTag("confirm_exit_stay_button"),
            ) {
                Text(
                    text = stayLabel,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

