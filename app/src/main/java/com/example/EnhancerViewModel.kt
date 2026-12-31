package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ColorGradingState
import com.example.data.ColorGradingZone
import com.example.data.ColorWheelShift
import com.example.data.CreativeCarouselRenderer
import com.example.data.CreativeFrameConfig
import com.example.data.CreativeFrameRenderer
import com.example.data.FrameBackdrop
import com.example.data.FrameCarouselCount
import com.example.data.EnhanceStageProgress
import com.example.data.FaceSkinProfile
import com.example.data.FilmLook
import com.example.data.HslChannel
import com.example.data.HslChannelAdjust
import com.example.data.HslMixerState
import com.example.data.LinearMaskState
import com.example.data.LocalPhotoEnhancer
import com.example.data.NeuralPhotoEnhancer
import com.example.data.PortraitStyle
import com.example.data.ProColorAndMaskProcessor
import com.example.data.RadialMaskState
import com.example.data.SceneAnalysis
import com.example.data.SceneAnalyzer
import com.example.data.ScenePreset
import com.example.data.GoboBrushStroke
import com.example.data.GoboLightState
import com.example.data.GoboPattern
import com.example.data.SkyEnhancerState
import com.example.data.SkyMood
import com.example.data.SpotHealStamp
import com.example.data.StudioAction
import com.example.data.StudioActionRepository
import com.example.data.SubjectSegmentationMask
import com.example.ui.LiveLightColorState
import com.example.data.ToneCurveChannel
import com.example.data.ToneCurveState
import com.example.ui.CropAspectMode
import com.example.ui.CropRegion
import com.example.ui.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class EnhanceMode {
    FAST_DSP,
    NEURAL_AI,
}

data class HistogramData(
    val luma: FloatArray,
    val red: FloatArray,
    val green: FloatArray,
    val blue: FloatArray,
    val clippedHighlightRatio: Float,
    val crushedShadowRatio: Float,
)

data class SavedPhotoResult(
    val mediaUri: Uri,
    val shareUri: Uri,
    val width: Int,
    val height: Int,
)

data class EnhancerUiState(
    val selectedUri: Uri? = null,
    val unstraightenedBitmap: Bitmap? = null,
    val uncroppedBitmap: Bitmap? = null,
    val originalBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val cropRegion: CropRegion? = null,
    val cropAspectMode: CropAspectMode = CropAspectMode.FREE,
    val rotationQuarterTurns: Int = 0,
    val straightenDegrees: Float = EnhancerViewModel.DEFAULT_STRAIGHTEN_DEGREES,
    val enhanceMode: EnhanceMode = EnhanceMode.FAST_DSP,
    val scenePreset: ScenePreset = ScenePreset.AUTO,
    val portraitStyle: PortraitStyle = PortraitStyle.NATURAL,
    val effectStrength: Float = EnhancerViewModel.DEFAULT_EFFECT_STRENGTH,
    val skinSmoothLevel: Float = EnhancerViewModel.DEFAULT_SKIN_SMOOTH_LEVEL,
    val portraitLensMm: Float = EnhancerViewModel.DEFAULT_PORTRAIT_LENS_MM,
    val portraitBokehLevel: Float = EnhancerViewModel.DEFAULT_PORTRAIT_BOKEH_LEVEL,
    val portraitEyePolishLevel: Float = EnhancerViewModel.DEFAULT_PORTRAIT_EYE_POLISH_LEVEL,
    val dodgeBurnLevel: Float = EnhancerViewModel.DEFAULT_DODGE_BURN_LEVEL,
    val deShineLevel: Float = EnhancerViewModel.DEFAULT_DESHINE_LEVEL,
    val lipsTeethLevel: Float = EnhancerViewModel.DEFAULT_LIPS_TEETH_LEVEL,
    val isNeuralHdrAuto: Boolean = true,
    val neuralHdrLevel: Float = EnhancerViewModel.DEFAULT_NEURAL_HDR_LEVEL,
    val temperature: Float = EnhancerViewModel.DEFAULT_TEMPERATURE,
    val tint: Float = EnhancerViewModel.DEFAULT_TINT,
    val saturation: Float = EnhancerViewModel.DEFAULT_SATURATION,
    val sharpness: Float = EnhancerViewModel.DEFAULT_SHARPNESS,
    val exposure: Float = EnhancerViewModel.DEFAULT_EXPOSURE,
    val brightness: Float = EnhancerViewModel.DEFAULT_BRIGHTNESS,
    val contrast: Float = EnhancerViewModel.DEFAULT_CONTRAST,
    val highlights: Float = EnhancerViewModel.DEFAULT_HIGHLIGHTS,
    val shadows: Float = EnhancerViewModel.DEFAULT_SHADOWS,
    val blacks: Float = EnhancerViewModel.DEFAULT_BLACKS,
    val clarity: Float = EnhancerViewModel.DEFAULT_CLARITY,
    val vignette: Float = EnhancerViewModel.DEFAULT_VIGNETTE,
    val filmGrain: Float = EnhancerViewModel.DEFAULT_FILM_GRAIN,
    val halation: Float = EnhancerViewModel.DEFAULT_HALATION,
    val filmLook: FilmLook = FilmLook.NONE,
    val filmLookOpacity: Float = EnhancerViewModel.DEFAULT_FILM_LOOK_OPACITY,
    val subjectRelight: Float = EnhancerViewModel.DEFAULT_SUBJECT_RELIGHT,
    val dehaze: Float = EnhancerViewModel.DEFAULT_DEHAZE,
    val hslMixer: HslMixerState = HslMixerState(),
    val colorGrading: ColorGradingState = ColorGradingState(),
    val linearMask: LinearMaskState = LinearMaskState(),
    val radialMask: RadialMaskState = RadialMaskState(),
    val toneCurve: ToneCurveState = ToneCurveState(),
    val spotHeals: List<SpotHealStamp> = emptyList(),
    val skyEnhancer: SkyEnhancerState = SkyEnhancerState(),
    val goboLight: GoboLightState = GoboLightState(),
    val savedActions: List<StudioAction> = emptyList(),
    val showHistogram: Boolean = false,
    val histogramData: HistogramData? = null,
    val sceneAnalysis: SceneAnalysis? = null,
    val appliedPreset: ScenePreset? = null,
    val appliedPortraitStyle: PortraitStyle? = null,
    val appliedAdjustments: List<String> = emptyList(),
    val isEnhancing: Boolean = false,
    val enhanceProgress: Float = 0f,
    val enhanceStageTitle: String = "",
    val enhanceStageDetail: String? = null,
    val isAdjusting: Boolean = false,
    val isSaving: Boolean = false,
    val saveProgress: Int = 0,
    val lastSavedPhoto: SavedPhotoResult? = null,
    val showSavedDialog: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val renderedLightColor: LiveLightColorState = LiveLightColorState.ZERO,
) {
    val currentLightColor: LiveLightColorState
        get() = LiveLightColorState(
            exposure = exposure,
            brightness = brightness,
            contrast = contrast,
            highlights = highlights,
            shadows = shadows,
            blacks = blacks,
            temperature = temperature,
            tint = tint,
            saturation = saturation,
        )
    val liveGpuLightColorDelta: LiveLightColorState
        get() = currentLightColor.deltaFrom(renderedLightColor)
    val cropSourceBitmap: Bitmap? get() = unstraightenedBitmap ?: uncroppedBitmap
    val hasEnhancedResult: Boolean get() = originalBitmap != null && enhancedBitmap != null
    val hasCrop: Boolean get() = cropRegion != null && !cropRegion.isFullFrame
    val isStraightenModified: Boolean get() = abs(straightenDegrees) > 0.05f
    val canShareSavedPhoto: Boolean get() = lastSavedPhoto != null
    val isPortraitContext: Boolean
        get() = scenePreset == ScenePreset.PORTRAIT ||
            appliedPreset == ScenePreset.PORTRAIT ||
            (scenePreset == ScenePreset.AUTO &&
                ((sceneAnalysis?.faceCount ?: 0) > 0 ||
                    sceneAnalysis?.recommendedPreset == ScenePreset.PORTRAIT))
    val isEffectStrengthModified: Boolean
        get() = kotlin.math.abs(effectStrength - EnhancerViewModel.DEFAULT_EFFECT_STRENGTH) > 0.01f
    val isSkinSmoothModified: Boolean
        get() = kotlin.math.abs(skinSmoothLevel - EnhancerViewModel.DEFAULT_SKIN_SMOOTH_LEVEL) > 0.01f
    val isPortraitLensModified: Boolean
        get() = portraitLensMm > EnhancerViewModel.DEFAULT_PORTRAIT_LENS_MM + 0.5f
    val isPortraitBokehModified: Boolean
        get() = portraitBokehLevel > EnhancerViewModel.DEFAULT_PORTRAIT_BOKEH_LEVEL + 0.02f
    val isPortraitEyePolishModified: Boolean
        get() = portraitEyePolishLevel > EnhancerViewModel.DEFAULT_PORTRAIT_EYE_POLISH_LEVEL + 0.02f
    val isDodgeBurnModified: Boolean
        get() = dodgeBurnLevel > EnhancerViewModel.DEFAULT_DODGE_BURN_LEVEL + 0.02f
    val isDeShineModified: Boolean
        get() = deShineLevel > EnhancerViewModel.DEFAULT_DESHINE_LEVEL + 0.02f
    val isLipsTeethModified: Boolean
        get() = lipsTeethLevel > EnhancerViewModel.DEFAULT_LIPS_TEETH_LEVEL + 0.02f
    val isNeuralHdrModified: Boolean
        get() = !isNeuralHdrAuto
    val isTemperatureModified: Boolean
        get() = kotlin.math.abs(temperature - EnhancerViewModel.DEFAULT_TEMPERATURE) > 0.01f
    val isTintModified: Boolean
        get() = kotlin.math.abs(tint - EnhancerViewModel.DEFAULT_TINT) > 0.01f
    val isSaturationModified: Boolean
        get() = kotlin.math.abs(saturation - EnhancerViewModel.DEFAULT_SATURATION) > 0.01f
    val isSharpnessModified: Boolean
        get() = kotlin.math.abs(sharpness - EnhancerViewModel.DEFAULT_SHARPNESS) > 0.01f
    val isExposureModified: Boolean
        get() = kotlin.math.abs(exposure - EnhancerViewModel.DEFAULT_EXPOSURE) > 0.01f
    val isBrightnessModified: Boolean
        get() = kotlin.math.abs(brightness - EnhancerViewModel.DEFAULT_BRIGHTNESS) > 0.01f
    val isContrastModified: Boolean
        get() = kotlin.math.abs(contrast - EnhancerViewModel.DEFAULT_CONTRAST) > 0.01f
    val isHighlightsModified: Boolean
        get() = kotlin.math.abs(highlights - EnhancerViewModel.DEFAULT_HIGHLIGHTS) > 0.01f
    val isShadowsModified: Boolean
        get() = kotlin.math.abs(shadows - EnhancerViewModel.DEFAULT_SHADOWS) > 0.01f
    val isBlacksModified: Boolean
        get() = kotlin.math.abs(blacks - EnhancerViewModel.DEFAULT_BLACKS) > 0.01f
    val isClarityModified: Boolean
        get() = kotlin.math.abs(clarity - EnhancerViewModel.DEFAULT_CLARITY) > 0.01f
    val isVignetteModified: Boolean
        get() = kotlin.math.abs(vignette - EnhancerViewModel.DEFAULT_VIGNETTE) > 0.01f
    val isFilmGrainModified: Boolean
        get() = kotlin.math.abs(filmGrain - EnhancerViewModel.DEFAULT_FILM_GRAIN) > 0.01f
    val isHalationModified: Boolean
        get() = halation > EnhancerViewModel.DEFAULT_HALATION + 0.01f
    val isFilmLookModified: Boolean
        get() = filmLook != FilmLook.NONE
    val isFilmLookOpacityModified: Boolean
        get() = kotlin.math.abs(filmLookOpacity - EnhancerViewModel.DEFAULT_FILM_LOOK_OPACITY) > 0.01f
    val isSubjectRelightModified: Boolean
        get() = kotlin.math.abs(subjectRelight - EnhancerViewModel.DEFAULT_SUBJECT_RELIGHT) > 0.01f
    val isDehazeModified: Boolean
        get() = dehaze > EnhancerViewModel.DEFAULT_DEHAZE + 0.01f
    val isHslModified: Boolean
        get() = hslMixer.isModified
    val isColorGradingModified: Boolean
        get() = colorGrading.isModified
    val isLinearMaskModified: Boolean
        get() = linearMask.hasActiveEffect
    val isRadialMaskModified: Boolean
        get() = radialMask.hasActiveEffect
    val isLocalMaskModified: Boolean
        get() = isLinearMaskModified || isRadialMaskModified
    val isToneCurveModified: Boolean
        get() = toneCurve.isModified
    val isSpotHealModified: Boolean
        get() = spotHeals.isNotEmpty()
    val isSkyEnhancerModified: Boolean
        get() = skyEnhancer.isModified
    val isGoboLightModified: Boolean
        get() = goboLight.isModified
    val hasProFinishingModifications: Boolean
        get() = isTemperatureModified ||
            isTintModified ||
            isSaturationModified ||
            isSharpnessModified ||
            isExposureModified ||
            isBrightnessModified ||
            isContrastModified ||
            isHighlightsModified ||
            isShadowsModified ||
            isBlacksModified ||
            isClarityModified ||
            isVignetteModified ||
            isFilmGrainModified ||
            isHalationModified ||
            (isFilmLookModified && filmLookOpacity > 0.005f) ||
            isSubjectRelightModified ||
            isDehazeModified ||
            isHslModified ||
            isColorGradingModified ||
            isLocalMaskModified ||
            isToneCurveModified ||
            isSpotHealModified ||
            isSkyEnhancerModified ||
            isGoboLightModified
    val hasFineTuneModifications: Boolean
        get() = isEffectStrengthModified ||
            isNeuralHdrModified ||
            (isPortraitContext &&
                (isSkinSmoothModified ||
                    isPortraitLensModified ||
                    isPortraitBokehModified ||
                    isPortraitEyePolishModified ||
                    isDodgeBurnModified ||
                    isDeShineModified ||
                    isLipsTeethModified)) ||
            isFilmLookOpacityModified ||
            hasProFinishingModifications
    val canResetSessionEdits: Boolean
        get() = hasEnhancedResult ||
            scenePreset != ScenePreset.AUTO ||
            portraitStyle != PortraitStyle.NATURAL ||
            hasFineTuneModifications ||
            hasCrop ||
            rotationQuarterTurns != 0 ||
            isStraightenModified
}

class EnhancerViewModel(application: Application) : AndroidViewModel(application) {

    private data class LiveRenderTrigger(
        val seq: Long,
        val immediateFullRes: Boolean,
    )

    private data class BaseLayerCacheKey(
        val originalRef: Bitmap,
        val rawEnhancedRef: Bitmap,
        val strengthMilli: Int,
        val skinSmoothMilli: Int,
        val portraitLensDeciMm: Int,
        val portraitBokehMilli: Int,
        val portraitEyePolishMilli: Int,
        val dodgeBurnMilli: Int,
        val deShineMilli: Int,
        val lipsTeethMilli: Int,
        val faceCount: Int,
        val exclusionCount: Int,
        val hasSubjectMask: Boolean,
    )

    private data class RenderStateKey(
        val baseKey: BaseLayerCacheKey,
        val tempMilli: Int,
        val tintMilli: Int,
        val satMilli: Int,
        val sharpMilli: Int,
        val highMilli: Int,
        val shadMilli: Int,
        val expMilli: Int,
        val briMilli: Int,
        val conMilli: Int,
        val blkMilli: Int,
        val clarMilli: Int,
        val vigMilli: Int,
        val grainMilli: Int,
        val halationMilli: Int,
        val filmLook: FilmLook,
        val lookOpacityMilli: Int,
        val relightMilli: Int,
        val dehazeMilli: Int,
        val hslMixer: HslMixerState,
        val colorGrading: ColorGradingState,
        val linearMask: LinearMaskState,
        val radialMask: RadialMaskState,
        val toneCurve: ToneCurveState,
        val spotHeals: List<SpotHealStamp>,
        val skyEnhancer: SkyEnhancerState,
        val goboLight: GoboLightState,
    )

    private data class PresetCacheKey(
        val mode: EnhanceMode,
        val resolvedPreset: ScenePreset,
        val portraitStyle: PortraitStyle,
        val cropRegion: CropRegion?,
        val neuralHdrKey: Int,
    )

    private data class CachedPresetResult(
        val bitmap: Bitmap,
        val analysis: SceneAnalysis,
        val appliedPreset: ScenePreset,
        val appliedSteps: List<String>,
    )

    private val sessionPrefs = application.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
    private val sessionPhotoFile = File(application.filesDir, SESSION_PHOTO_FILENAME)
    private val actionRepository = StudioActionRepository(application)

    private var enhanceJob: Job? = null
    private var loadJob: Job? = null
    private var histogramJob: Job? = null
    private var rawEnhancedBitmap: Bitmap? = null
    private var uncroppedRawEnhancedBitmap: Bitmap? = null
    private var proxyOriginalBitmap: Bitmap? = null
    private var proxyRawEnhancedBitmap: Bitmap? = null
    private var liveRenderSeq = 0L
    private var lastAppliedNeuralHdrKey: Int = -1

    // Base layer caches so finishing sliders & Film Looks never re-run Guided Filter or pixel blending
    private var cachedFullBaseKey: BaseLayerCacheKey? = null
    private var cachedFullBaseBitmap: Bitmap? = null
    private var cachedProxyBaseKey: BaseLayerCacheKey? = null
    private var cachedProxyBaseBitmap: Bitmap? = null
    private var cachedFullPreToneKey: PreToneCacheKey? = null
    private var cachedFullPreToneBitmap: Bitmap? = null
    private var cachedProxyPreToneKey: PreToneCacheKey? = null
    private var cachedProxyPreToneBitmap: Bitmap? = null
    private var lastRenderedCrispKey: RenderStateKey? = null

    private data class PreToneCacheKey(
        val baseRef: Bitmap,
        val relightMilli: Int,
        val dehazeMilli: Int,
        val hslMixer: HslMixerState,
        val linearMask: LinearMaskState,
        val radialMask: RadialMaskState,
        val spotHeals: List<SpotHealStamp>,
        val skyEnhancer: SkyEnhancerState,
        val goboLight: GoboLightState,
    )

    private var liveGpuCommitJob: Job? = null

    // Neural reconstruction base cache + bounded LRU preset cache for instant preset/style switching
    private var cachedNeuralBase: NeuralPhotoEnhancer.NeuralBaseCache? = null
    private var cachedNeuralCropRegion: CropRegion? = null
    private val enhancedResultCache = object : LinkedHashMap<PresetCacheKey, CachedPresetResult>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PresetCacheKey, CachedPresetResult>?): Boolean {
            return size > MAX_PRESET_RESULT_CACHE
        }
    }

    private var sessionInitialized = false

    private val liveRenderRequests = MutableStateFlow<LiveRenderTrigger?>(null)
    private val _uiState = MutableStateFlow(EnhancerUiState(savedActions = actionRepository.loadAll()))
    val uiState: StateFlow<EnhancerUiState> = _uiState.asStateFlow()

    fun initializeSession(isSystemProcessRestore: Boolean) {
        if (sessionInitialized) return
        sessionInitialized = true
        if (isSystemProcessRestore &&
            sessionPrefs.getBoolean(KEY_HAS_SESSION, false) &&
            sessionPhotoFile.exists()
        ) {
            loadJob = viewModelScope.launch {
                restorePersistedSession()
            }
        } else if (!isSystemProcessRestore) {
            clearPersistedSessionFiles()
        }
    }

    init {
        viewModelScope.launch {
            liveRenderRequests.collectLatest { trigger ->
                if (trigger == null) return@collectLatest
                val state = _uiState.value
                val orig = state.originalBitmap
                if (orig == null) {
                    _uiState.update { it.copy(isAdjusting = false) }
                    return@collectLatest
                }

                val rawFull = rawEnhancedBitmap
                val hasActivePortraitMods = state.isPortraitContext &&
                    (state.isSkinSmoothModified ||
                        state.isPortraitLensModified ||
                        state.isPortraitBokehModified ||
                        state.isPortraitEyePolishModified ||
                        state.isDodgeBurnModified ||
                        state.isDeShineModified ||
                        state.isLipsTeethModified)
                if (rawFull == null && !state.hasProFinishingModifications && !hasActivePortraitMods) {
                    lastRenderedCrispKey = null
                    _uiState.update {
                        it.copy(
                            enhancedBitmap = null,
                            renderedLightColor = LiveLightColorState.ZERO,
                            isAdjusting = false,
                        )
                    }
                    refreshHistogramIfVisible(orig)
                    return@collectLatest
                }

                val faceBoxes = state.sceneAnalysis?.faceBoxesNormalized.orEmpty()
                val faceSkinProfiles = state.sceneAnalysis?.faceSkinProfiles.orEmpty()
                val subjectMask = state.sceneAnalysis?.subjectMask
                val exclusionCount = faceSkinProfiles.sumOf { it.exclusionZones.size }
                val strength = if (rawFull != null) state.effectStrength else 0f
                val skinSmooth = if (state.isPortraitContext) state.skinSmoothLevel else 0f
                val lensMm = if (state.isPortraitContext) state.portraitLensMm else DEFAULT_PORTRAIT_LENS_MM
                val bokehLevel = if (state.isPortraitContext) state.portraitBokehLevel else 0f
                val eyePolishLevel = if (state.isPortraitContext) state.portraitEyePolishLevel else 0f
                val dodgeBurn = if (state.isPortraitContext) state.dodgeBurnLevel else 0f
                val deShine = if (state.isPortraitContext) state.deShineLevel else 0f
                val lipsTeeth = if (state.isPortraitContext) state.lipsTeethLevel else 0f
                val temp = state.temperature
                val tintVal = state.tint
                val sat = state.saturation
                val sharp = state.sharpness
                val expVal = state.exposure
                val briVal = state.brightness
                val conVal = state.contrast
                val high = state.highlights
                val shad = state.shadows
                val blk = state.blacks
                val clar = state.clarity
                val vig = state.vignette
                val grain = state.filmGrain
                val halationVal = state.halation
                val look = state.filmLook
                val lookOpacity = state.filmLookOpacity
                val relight = state.subjectRelight
                val dehazeVal = state.dehaze
                val hslMixer = state.hslMixer
                val colorGrading = state.colorGrading
                val linearMask = state.linearMask
                val radialMask = state.radialMask
                val toneCurve = state.toneCurve
                val spotHeals = state.spotHeals
                val skyEnhancer = state.skyEnhancer
                val goboLight = state.goboLight

                val fullRenderKey = buildRenderStateKey(
                    original = orig,
                    rawEnhanced = rawFull,
                    strength = strength,
                    skinSmooth = skinSmooth,
                    portraitLensMm = lensMm,
                    portraitBokehLevel = bokehLevel,
                    portraitEyePolishLevel = eyePolishLevel,
                    dodgeBurnLevel = dodgeBurn,
                    deShineLevel = deShine,
                    lipsTeethLevel = lipsTeeth,
                    faceCount = faceBoxes.size,
                    exclusionCount = exclusionCount,
                    hasSubjectMask = subjectMask != null,
                    state = state,
                )
                if (trigger.immediateFullRes && fullRenderKey == lastRenderedCrispKey && state.enhancedBitmap != null) {
                    _uiState.update { it.copy(isAdjusting = false) }
                    return@collectLatest
                }

                if (!trigger.immediateFullRes) {
                    delay(10L)
                }

                val targetLightColor = LiveLightColorState(
                    exposure = expVal,
                    brightness = briVal,
                    contrast = conVal,
                    highlights = high,
                    shadows = shad,
                    blacks = blk,
                    temperature = temp,
                    tint = tintVal,
                    saturation = sat,
                )

                val showProcessingBadge = trigger.immediateFullRes
                if (showProcessingBadge) {
                    _uiState.update { it.copy(isAdjusting = true) }
                }

                val proxyOrig = proxyOriginalBitmap
                if (!trigger.immediateFullRes && proxyOrig != null) {
                    val proxyRaw = if (rawFull != null) {
                        proxyRawEnhancedBitmap ?: buildProxyBitmap(rawFull, MAX_LIVE_SCRUB_DIMENSION)?.also {
                            proxyRawEnhancedBitmap = it
                        }
                    } else {
                        proxyOrig
                    }
                    if (proxyRaw != null) {
                        val proxyBase = getOrBuildBaseLayer(
                            original = proxyOrig,
                            rawEnhanced = proxyRaw,
                            faceBoxesNormalized = faceBoxes,
                            faceSkinProfiles = faceSkinProfiles,
                            subjectMask = subjectMask,
                            effectStrength = strength,
                            skinSmoothLevel = skinSmooth,
                            portraitLensMm = lensMm,
                            portraitBokehLevel = bokehLevel,
                            portraitEyePolishLevel = eyePolishLevel,
                            dodgeBurnLevel = dodgeBurn,
                            deShineLevel = deShine,
                            lipsTeethLevel = lipsTeeth,
                            isProxy = true,
                        )
                        val proxyPreTone = getOrBuildPreToneLayer(
                            baseBitmap = proxyBase,
                            faceBoxesNormalized = faceBoxes,
                            subjectMask = subjectMask,
                            subjectRelight = relight,
                            dehaze = dehazeVal,
                            hslMixer = hslMixer,
                            linearMask = linearMask,
                            radialMask = radialMask,
                            spotHeals = spotHeals,
                            skyEnhancer = skyEnhancer,
                            goboLight = goboLight,
                            isProxy = true,
                        )
                        val fastPreview = LocalPhotoEnhancer.applyProFinishing(
                            baseBitmap = proxyPreTone,
                            faceBoxesNormalized = faceBoxes,
                            subjectMask = subjectMask,
                            temperature = temp,
                            tint = tintVal,
                            saturation = sat,
                            sharpness = sharp,
                            exposure = expVal,
                            brightness = briVal,
                            contrast = conVal,
                            highlights = high,
                            shadows = shad,
                            blacks = blk,
                            clarity = clar,
                            vignette = vig,
                            filmGrain = grain,
                            filmLook = look,
                            filmLookOpacity = lookOpacity,
                            subjectRelight = relight,
                            dehaze = dehazeVal,
                            hslMixer = hslMixer,
                            colorGrading = colorGrading,
                            halation = halationVal,
                            linearMask = linearMask,
                            radialMask = radialMask,
                            toneCurve = toneCurve,
                            spotHeals = spotHeals,
                            skyEnhancer = skyEnhancer,
                            goboLight = goboLight,
                            skipPreToneStages = true,
                        )
                        fastPreview.prepareToDraw()
                        _uiState.update {
                            it.copy(
                                enhancedBitmap = fastPreview,
                                renderedLightColor = targetLightColor,
                            )
                        }
                    }
                    delay(180L)
                }

                val fullBase = getOrBuildBaseLayer(
                    original = orig,
                    rawEnhanced = rawFull ?: orig,
                    faceBoxesNormalized = faceBoxes,
                    faceSkinProfiles = faceSkinProfiles,
                    subjectMask = subjectMask,
                    effectStrength = strength,
                    skinSmoothLevel = skinSmooth,
                    portraitLensMm = lensMm,
                    portraitBokehLevel = bokehLevel,
                    portraitEyePolishLevel = eyePolishLevel,
                    dodgeBurnLevel = dodgeBurn,
                    deShineLevel = deShine,
                    lipsTeethLevel = lipsTeeth,
                    isProxy = false,
                )
                val fullPreTone = getOrBuildPreToneLayer(
                    baseBitmap = fullBase,
                    faceBoxesNormalized = faceBoxes,
                    subjectMask = subjectMask,
                    subjectRelight = relight,
                    dehaze = dehazeVal,
                    hslMixer = hslMixer,
                    linearMask = linearMask,
                    radialMask = radialMask,
                    spotHeals = spotHeals,
                    skyEnhancer = skyEnhancer,
                    goboLight = goboLight,
                    isProxy = false,
                )
                val crispPreview = LocalPhotoEnhancer.applyProFinishing(
                    baseBitmap = fullPreTone,
                    faceBoxesNormalized = faceBoxes,
                    subjectMask = subjectMask,
                    temperature = temp,
                    tint = tintVal,
                    saturation = sat,
                    sharpness = sharp,
                    exposure = expVal,
                    brightness = briVal,
                    contrast = conVal,
                    highlights = high,
                    shadows = shad,
                    blacks = blk,
                    clarity = clar,
                    vignette = vig,
                    filmGrain = grain,
                    filmLook = look,
                    filmLookOpacity = lookOpacity,
                    subjectRelight = relight,
                    dehaze = dehazeVal,
                    hslMixer = hslMixer,
                    colorGrading = colorGrading,
                    halation = halationVal,
                    linearMask = linearMask,
                    radialMask = radialMask,
                    toneCurve = toneCurve,
                    spotHeals = spotHeals,
                    skyEnhancer = skyEnhancer,
                    goboLight = goboLight,
                    skipPreToneStages = true,
                )
                crispPreview.prepareToDraw()
                lastRenderedCrispKey = fullRenderKey
                _uiState.update {
                    it.copy(
                        enhancedBitmap = crispPreview,
                        renderedLightColor = targetLightColor,
                        isAdjusting = false,
                    )
                }
                refreshHistogramIfVisible(crispPreview)
            }
        }
    }

    private suspend fun getOrBuildPreToneLayer(
        baseBitmap: Bitmap,
        faceBoxesNormalized: List<android.graphics.RectF>,
        subjectMask: SubjectSegmentationMask?,
        subjectRelight: Float,
        dehaze: Float,
        hslMixer: HslMixerState,
        linearMask: LinearMaskState,
        radialMask: RadialMaskState,
        spotHeals: List<SpotHealStamp>,
        skyEnhancer: SkyEnhancerState,
        goboLight: GoboLightState,
        isProxy: Boolean,
    ): Bitmap {
        val key = PreToneCacheKey(
            baseRef = baseBitmap,
            relightMilli = (subjectRelight * 1000f).roundToInt(),
            dehazeMilli = (dehaze * 1000f).roundToInt(),
            hslMixer = hslMixer,
            linearMask = linearMask,
            radialMask = radialMask,
            spotHeals = spotHeals,
            skyEnhancer = skyEnhancer,
            goboLight = goboLight,
        )
        val cachedKey = if (isProxy) cachedProxyPreToneKey else cachedFullPreToneKey
        val cachedBmp = if (isProxy) cachedProxyPreToneBitmap else cachedFullPreToneBitmap
        if (cachedKey == key && cachedBmp != null && !cachedBmp.isRecycled) {
            return cachedBmp
        }
        val built = LocalPhotoEnhancer.applyPreToneStages(
            baseBitmap = baseBitmap,
            faceBoxesNormalized = faceBoxesNormalized,
            subjectMask = subjectMask,
            subjectRelight = subjectRelight,
            dehaze = dehaze,
            hslMixer = hslMixer,
            linearMask = linearMask,
            radialMask = radialMask,
            spotHeals = spotHeals,
            skyEnhancer = skyEnhancer,
            goboLight = goboLight,
        )
        if (isProxy) {
            cachedProxyPreToneKey = key
            cachedProxyPreToneBitmap = built
        } else {
            cachedFullPreToneKey = key
            cachedFullPreToneBitmap = built
        }
        return built
    }

    private fun scheduleLiveGpuCommit(isZoneTone: Boolean = false) {
        if (!LiveLightColorState.supportsFullAgslShader() && isZoneTone) {
            // API 24-32 cannot emulate highlights/shadows/blacks via ColorMatrix; run fast 540px proxy
            recomposeLiveOutput(immediateFullRes = false)
            return
        }
        liveGpuCommitJob?.cancel()
        liveGpuCommitJob = viewModelScope.launch {
            delay(260L)
            recomposeLiveOutput(immediateFullRes = true)
        }
    }

    private fun buildBaseCacheKey(
        original: Bitmap,
        rawEnhanced: Bitmap,
        strength: Float,
        skinSmooth: Float,
        portraitLensMm: Float,
        portraitBokehLevel: Float,
        portraitEyePolishLevel: Float,
        dodgeBurnLevel: Float,
        deShineLevel: Float,
        lipsTeethLevel: Float,
        faceCount: Int,
        exclusionCount: Int,
        hasSubjectMask: Boolean,
    ): BaseLayerCacheKey = BaseLayerCacheKey(
        originalRef = original,
        rawEnhancedRef = rawEnhanced,
        strengthMilli = (strength * 1000f).roundToInt(),
        skinSmoothMilli = (skinSmooth * 1000f).roundToInt(),
        portraitLensDeciMm = (portraitLensMm * 10f).roundToInt(),
        portraitBokehMilli = (portraitBokehLevel * 1000f).roundToInt(),
        portraitEyePolishMilli = (portraitEyePolishLevel * 1000f).roundToInt(),
        dodgeBurnMilli = (dodgeBurnLevel * 1000f).roundToInt(),
        deShineMilli = (deShineLevel * 1000f).roundToInt(),
        lipsTeethMilli = (lipsTeethLevel * 1000f).roundToInt(),
        faceCount = faceCount,
        exclusionCount = exclusionCount,
        hasSubjectMask = hasSubjectMask,
    )

    private fun buildRenderStateKey(
        original: Bitmap,
        rawEnhanced: Bitmap?,
        strength: Float,
        skinSmooth: Float,
        portraitLensMm: Float,
        portraitBokehLevel: Float,
        portraitEyePolishLevel: Float,
        dodgeBurnLevel: Float,
        deShineLevel: Float,
        lipsTeethLevel: Float,
        faceCount: Int,
        exclusionCount: Int,
        hasSubjectMask: Boolean,
        state: EnhancerUiState,
    ): RenderStateKey = RenderStateKey(
        baseKey = buildBaseCacheKey(
            original = original,
            rawEnhanced = rawEnhanced ?: original,
            strength = strength,
            skinSmooth = skinSmooth,
            portraitLensMm = portraitLensMm,
            portraitBokehLevel = portraitBokehLevel,
            portraitEyePolishLevel = portraitEyePolishLevel,
            dodgeBurnLevel = dodgeBurnLevel,
            deShineLevel = deShineLevel,
            lipsTeethLevel = lipsTeethLevel,
            faceCount = faceCount,
            exclusionCount = exclusionCount,
            hasSubjectMask = hasSubjectMask,
        ),
        tempMilli = (state.temperature * 1000f).roundToInt(),
        tintMilli = (state.tint * 1000f).roundToInt(),
        satMilli = (state.saturation * 1000f).roundToInt(),
        sharpMilli = (state.sharpness * 1000f).roundToInt(),
        highMilli = (state.highlights * 1000f).roundToInt(),
        shadMilli = (state.shadows * 1000f).roundToInt(),
        expMilli = (state.exposure * 1000f).roundToInt(),
        briMilli = (state.brightness * 1000f).roundToInt(),
        conMilli = (state.contrast * 1000f).roundToInt(),
        blkMilli = (state.blacks * 1000f).roundToInt(),
        clarMilli = (state.clarity * 1000f).roundToInt(),
        vigMilli = (state.vignette * 1000f).roundToInt(),
        grainMilli = (state.filmGrain * 1000f).roundToInt(),
        halationMilli = (state.halation * 1000f).roundToInt(),
        filmLook = state.filmLook,
        lookOpacityMilli = (state.filmLookOpacity * 1000f).roundToInt(),
        relightMilli = (state.subjectRelight * 1000f).roundToInt(),
        dehazeMilli = (state.dehaze * 1000f).roundToInt(),
        hslMixer = state.hslMixer,
        colorGrading = state.colorGrading,
        linearMask = state.linearMask,
        radialMask = state.radialMask,
        toneCurve = state.toneCurve,
        spotHeals = state.spotHeals,
        skyEnhancer = state.skyEnhancer,
        goboLight = state.goboLight,
    )

    private suspend fun getOrBuildBaseLayer(
        original: Bitmap,
        rawEnhanced: Bitmap,
        faceBoxesNormalized: List<android.graphics.RectF>,
        faceSkinProfiles: List<FaceSkinProfile>,
        subjectMask: SubjectSegmentationMask?,
        effectStrength: Float,
        skinSmoothLevel: Float,
        portraitLensMm: Float,
        portraitBokehLevel: Float,
        portraitEyePolishLevel: Float,
        dodgeBurnLevel: Float,
        deShineLevel: Float,
        lipsTeethLevel: Float,
        isProxy: Boolean,
    ): Bitmap {
        val exclusionCount = faceSkinProfiles.sumOf { it.exclusionZones.size }
        val key = buildBaseCacheKey(
            original = original,
            rawEnhanced = rawEnhanced,
            strength = effectStrength,
            skinSmooth = skinSmoothLevel,
            portraitLensMm = portraitLensMm,
            portraitBokehLevel = portraitBokehLevel,
            portraitEyePolishLevel = portraitEyePolishLevel,
            dodgeBurnLevel = dodgeBurnLevel,
            deShineLevel = deShineLevel,
            lipsTeethLevel = lipsTeethLevel,
            faceCount = faceBoxesNormalized.size,
            exclusionCount = exclusionCount,
            hasSubjectMask = subjectMask != null,
        )
        val cachedKey = if (isProxy) cachedProxyBaseKey else cachedFullBaseKey
        val cachedBmp = if (isProxy) cachedProxyBaseBitmap else cachedFullBaseBitmap
        if (cachedKey == key && cachedBmp != null && !cachedBmp.isRecycled) {
            return cachedBmp
        }

        val noLensWarp = portraitLensMm <= DEFAULT_PORTRAIT_LENS_MM + 0.5f
        val noBokeh = portraitBokehLevel <= 0.02f
        val noEyePolish = portraitEyePolishLevel <= 0.02f
        val noDodgeBurn = dodgeBurnLevel <= 0.02f
        val noDeShine = deShineLevel <= 0.02f
        val noLipsTeeth = lipsTeethLevel <= 0.02f
        // Fast-path exact passthrough when no blending or portrait retouching is active
        val result = when {
            (rawEnhanced === original || effectStrength <= 0.005f) &&
                skinSmoothLevel <= 0.02f &&
                noLensWarp &&
                noBokeh &&
                noEyePolish &&
                noDodgeBurn &&
                noDeShine &&
                noLipsTeeth -> original
            rawEnhanced !== original &&
                effectStrength >= 0.995f &&
                skinSmoothLevel <= 0.02f &&
                noLensWarp &&
                noBokeh &&
                noEyePolish &&
                noDodgeBurn &&
                noDeShine &&
                noLipsTeeth -> rawEnhanced
            else -> LocalPhotoEnhancer.composeBaseLayer(
                original = original,
                rawEnhanced = rawEnhanced,
                faceBoxesNormalized = faceBoxesNormalized,
                effectStrength = effectStrength,
                skinSmoothLevel = skinSmoothLevel,
                faceSkinProfiles = faceSkinProfiles,
                portraitLensMm = portraitLensMm,
                subjectMask = subjectMask,
                portraitBokehLevel = portraitBokehLevel,
                portraitEyePolishLevel = portraitEyePolishLevel,
                dodgeBurnLevel = dodgeBurnLevel,
                deShineLevel = deShineLevel,
                lipsTeethLevel = lipsTeethLevel,
            )
        }
        if (isProxy) {
            cachedProxyBaseKey = key
            cachedProxyBaseBitmap = result
        } else {
            cachedFullBaseKey = key
            cachedFullBaseBitmap = result
        }
        return result
    }

    private fun invalidateLiveBaseCaches() {
        cachedFullBaseKey = null
        cachedFullBaseBitmap = null
        cachedProxyBaseKey = null
        cachedProxyBaseBitmap = null
        cachedFullPreToneKey = null
        cachedFullPreToneBitmap = null
        cachedProxyPreToneKey = null
        cachedProxyPreToneBitmap = null
        liveGpuCommitJob?.cancel()
        lastRenderedCrispKey = null
    }

    private fun computeNeuralHdrKey(isAuto: Boolean, level: Float): Int =
        if (isAuto) -1 else (level.coerceIn(0f, 1f) * 100f).roundToInt()

    private fun buildNeuralHdrOverride(state: EnhancerUiState): Float? =
        if (state.isNeuralHdrAuto) null else state.neuralHdrLevel.coerceIn(0f, 1f)

    private fun buildPresetCacheKey(
        mode: EnhanceMode,
        preset: ScenePreset,
        portraitStyle: PortraitStyle,
        cropRegion: CropRegion?,
        analysis: SceneAnalysis?,
        isNeuralHdrAuto: Boolean,
        neuralHdrLevel: Float,
    ): PresetCacheKey {
        val resolvedPreset = if (preset == ScenePreset.AUTO) {
            analysis?.recommendedPreset ?: ScenePreset.AUTO
        } else {
            preset
        }
        val effectiveStyle = if (resolvedPreset == ScenePreset.PORTRAIT) {
            portraitStyle
        } else {
            PortraitStyle.NATURAL
        }
        val hdrKey = if (mode == EnhanceMode.NEURAL_AI) {
            computeNeuralHdrKey(isNeuralHdrAuto, neuralHdrLevel)
        } else {
            -1
        }
        return PresetCacheKey(
            mode = mode,
            resolvedPreset = resolvedPreset,
            portraitStyle = effectiveStyle,
            cropRegion = cropRegion,
            neuralHdrKey = hdrKey,
        )
    }

    fun setEnhanceMode(mode: EnhanceMode) {
        val current = _uiState.value
        if (current.enhanceMode == mode) return
        enhanceJob?.cancel()
        _uiState.update {
            it.copy(
                enhanceMode = mode,
                isEnhancing = false,
                errorMessage = null,
            )
        }
        persistSessionState()
        if (current.originalBitmap != null && current.enhancedBitmap != null) {
            enhancePhoto()
        }
    }

    fun setScenePreset(preset: ScenePreset) {
        val current = _uiState.value
        if (current.scenePreset == preset && current.enhancedBitmap != null) return
        _uiState.update { it.copy(scenePreset = preset, errorMessage = null) }
        persistSessionState()
        if (current.originalBitmap != null) {
            if (rawEnhancedBitmap != null) {
                enhancePhoto()
            } else if (current.enhancedBitmap != null ||
                (_uiState.value.isPortraitContext &&
                    (_uiState.value.isSkinSmoothModified ||
                        _uiState.value.isPortraitLensModified ||
                        _uiState.value.isPortraitBokehModified ||
                        _uiState.value.isPortraitEyePolishModified ||
                        _uiState.value.isDodgeBurnModified ||
                        _uiState.value.isDeShineModified ||
                        _uiState.value.isLipsTeethModified))
            ) {
                recomposeLiveOutput(immediateFullRes = true)
            }
        }
    }

    fun setPortraitStyle(style: PortraitStyle) {
        val current = _uiState.value
        val targetPreset = if (style != PortraitStyle.NATURAL) {
            ScenePreset.PORTRAIT
        } else {
            current.scenePreset
        }
        if (current.portraitStyle == style && current.scenePreset == targetPreset && current.enhancedBitmap != null) {
            return
        }
        _uiState.update {
            it.copy(
                portraitStyle = style,
                scenePreset = targetPreset,
                errorMessage = null,
            )
        }
        persistSessionState()
        if (current.originalBitmap != null && (current.enhancedBitmap != null || style != PortraitStyle.NATURAL)) {
            enhancePhoto()
        }
    }

    fun setEffectStrength(strength: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        _uiState.update { it.copy(effectStrength = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setSkinSmoothLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update { it.copy(skinSmoothLevel = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setPortraitLensMm(focalLengthMm: Float) {
        val clamped = focalLengthMm.coerceIn(DEFAULT_PORTRAIT_LENS_MM, MAX_PORTRAIT_LENS_MM)
        _uiState.update { it.copy(portraitLensMm = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setPortraitBokehLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update { it.copy(portraitBokehLevel = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setPortraitEyePolishLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update { it.copy(portraitEyePolishLevel = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setDodgeBurnLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update { it.copy(dodgeBurnLevel = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setDeShineLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update { it.copy(deShineLevel = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setLipsTeethLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update { it.copy(lipsTeethLevel = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setNeuralHdrLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.update {
            it.copy(
                isNeuralHdrAuto = false,
                neuralHdrLevel = clamped,
            )
        }
    }

    fun setNeuralHdrAuto() {
        val current = _uiState.value
        if (current.isNeuralHdrAuto) return
        _uiState.update {
            it.copy(
                isNeuralHdrAuto = true,
                neuralHdrLevel = DEFAULT_NEURAL_HDR_LEVEL,
            )
        }
        persistSessionState()
        if (current.originalBitmap != null &&
            current.enhanceMode == EnhanceMode.NEURAL_AI &&
            rawEnhancedBitmap != null
        ) {
            enhancePhoto()
        }
    }

    fun setNeuralHdrOff() {
        val current = _uiState.value
        if (!current.isNeuralHdrAuto && current.neuralHdrLevel <= 0.01f) return
        _uiState.update {
            it.copy(
                isNeuralHdrAuto = false,
                neuralHdrLevel = 0f,
            )
        }
        persistSessionState()
        if (current.originalBitmap != null &&
            current.enhanceMode == EnhanceMode.NEURAL_AI &&
            rawEnhancedBitmap != null
        ) {
            enhancePhoto()
        }
    }

    fun setTemperature(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(temperature = clamped) }
        scheduleLiveGpuCommit()
    }

    fun setTint(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(tint = clamped) }
        scheduleLiveGpuCommit()
    }

    /**
     * Samples the tapped normalized point from the pre-white-balance base layer so repeated taps
     * remain deterministic and immediately neutralize the selected white/grey reference spot.
     */
    fun applyWhiteBalanceFromPoint(normX: Float, normY: Float) {
        val state = _uiState.value
        val orig = state.originalBitmap ?: return
        val preWbSource = cachedFullBaseBitmap?.takeIf { !it.isRecycled }
            ?: rawEnhancedBitmap?.takeIf { !it.isRecycled }
            ?: orig
        val estimate = LocalPhotoEnhancer.estimateWhiteBalanceFromPatch(
            bitmap = preWbSource,
            normX = normX,
            normY = normY,
            patchRadiusPx = 5,
        ) ?: return
        val tempLabel = (estimate.temperature * 100f).roundToInt().let { if (it > 0) "+$it" else "$it" }
        val tintLabel = (estimate.tint * 100f).roundToInt().let { if (it > 0) "+$it" else "$it" }
        _uiState.update {
            it.copy(
                temperature = estimate.temperature,
                tint = estimate.tint,
                statusMessage = tr(
                    "White balance updated (Temp $tempLabel • Tint $tintLabel)",
                    "Zaktualizowano balans bieli (Temp $tempLabel • Tinta $tintLabel)",
                ),
            )
        }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun setHalation(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _uiState.update { it.copy(halation = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setColorGradingZone(zone: ColorGradingZone, shift: ColorWheelShift) {
        _uiState.update { it.copy(colorGrading = it.colorGrading.withZone(zone, shift)) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setColorGradingBalance(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(colorGrading = it.colorGrading.copy(balance = clamped)) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setSaturation(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(saturation = clamped) }
        scheduleLiveGpuCommit()
    }

    fun setSharpness(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(sharpness = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setExposure(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(exposure = clamped) }
        scheduleLiveGpuCommit()
    }

    fun setBrightness(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(brightness = clamped) }
        scheduleLiveGpuCommit()
    }

    fun setContrast(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(contrast = clamped) }
        scheduleLiveGpuCommit()
    }

    fun setHighlights(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(highlights = clamped) }
        scheduleLiveGpuCommit(isZoneTone = true)
    }

    fun setShadows(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(shadows = clamped) }
        scheduleLiveGpuCommit(isZoneTone = true)
    }

    fun setBlacks(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(blacks = clamped) }
        scheduleLiveGpuCommit(isZoneTone = true)
    }

    fun setClarity(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(clarity = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setVignette(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(vignette = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setFilmGrain(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _uiState.update { it.copy(filmGrain = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setFilmLook(look: FilmLook) {
        if (_uiState.value.filmLook == look) return
        _uiState.update { it.copy(filmLook = look) }
        recomposeLiveOutput(immediateFullRes = false)
        persistSessionState()
    }

    fun setFilmLookOpacity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _uiState.update { it.copy(filmLookOpacity = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setSubjectRelight(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(subjectRelight = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setDehaze(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _uiState.update { it.copy(dehaze = clamped) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun setHslChannelAdjust(channel: HslChannel, adjust: HslChannelAdjust) {
        _uiState.update { it.copy(hslMixer = it.hslMixer.withChannel(channel, adjust)) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun resetHslChannel(channel: HslChannel) {
        val current = _uiState.value
        if (!current.hslMixer.isChannelModified(channel)) return
        _uiState.update { it.copy(hslMixer = it.hslMixer.withChannel(channel, HslChannelAdjust())) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetHslMixer() {
        if (!_uiState.value.isHslModified) return
        _uiState.update { it.copy(hslMixer = HslMixerState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun setLinearMask(mask: LinearMaskState) {
        _uiState.update { it.copy(linearMask = mask) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun resetLinearMask() {
        val current = _uiState.value
        if (!current.linearMask.enabled && !current.linearMask.hasAdjustment) return
        _uiState.update { it.copy(linearMask = LinearMaskState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun setRadialMask(mask: RadialMaskState) {
        _uiState.update { it.copy(radialMask = mask) }
        recomposeLiveOutput(immediateFullRes = false)
    }

    fun resetRadialMask() {
        val current = _uiState.value
        if (!current.radialMask.enabled && !current.radialMask.hasAdjustment) return
        _uiState.update { it.copy(radialMask = RadialMaskState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetLocalMasks() {
        val current = _uiState.value
        if (!current.isLocalMaskModified &&
            !current.linearMask.enabled &&
            !current.radialMask.enabled
        ) return
        _uiState.update {
            it.copy(
                linearMask = LinearMaskState(),
                radialMask = RadialMaskState(),
            )
        }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun toggleHistogram() {
        val next = !_uiState.value.showHistogram
        _uiState.update { it.copy(showHistogram = next) }
        if (next) {
            val active = _uiState.value.enhancedBitmap ?: _uiState.value.originalBitmap
            if (active != null) refreshHistogramIfVisible(active)
        }
    }

    fun commitLiveAdjustment() {
        liveGpuCommitJob?.cancel()
        val state = _uiState.value
        if (state.originalBitmap == null) return

        val targetHdrKey = computeNeuralHdrKey(state.isNeuralHdrAuto, state.neuralHdrLevel)
        if (targetHdrKey != lastAppliedNeuralHdrKey) {
            val enablesManualHdr = !state.isNeuralHdrAuto && state.neuralHdrLevel > 0.01f
            if (enablesManualHdr && state.enhanceMode != EnhanceMode.NEURAL_AI) {
                _uiState.update { it.copy(enhanceMode = EnhanceMode.NEURAL_AI) }
            }
            if (enablesManualHdr || (state.enhanceMode == EnhanceMode.NEURAL_AI && rawEnhancedBitmap != null)) {
                persistSessionState()
                enhancePhoto()
                return
            } else {
                lastAppliedNeuralHdrKey = targetHdrKey
            }
        }

        persistSessionState()
        val orig = state.originalBitmap
        val rawFull = rawEnhancedBitmap
        val strength = if (rawFull != null) state.effectStrength else 0f
        val skinSmooth = if (state.isPortraitContext) state.skinSmoothLevel else 0f
        val lensMm = if (state.isPortraitContext) state.portraitLensMm else DEFAULT_PORTRAIT_LENS_MM
        val bokehLevel = if (state.isPortraitContext) state.portraitBokehLevel else 0f
        val eyePolishLevel = if (state.isPortraitContext) state.portraitEyePolishLevel else 0f
        val dodgeBurn = if (state.isPortraitContext) state.dodgeBurnLevel else 0f
        val deShine = if (state.isPortraitContext) state.deShineLevel else 0f
        val lipsTeeth = if (state.isPortraitContext) state.lipsTeethLevel else 0f
        val faceCount = state.sceneAnalysis?.faceBoxesNormalized?.size ?: 0
        val exclusionCount = state.sceneAnalysis?.faceSkinProfiles?.sumOf { it.exclusionZones.size } ?: 0
        val hasSubjectMask = state.sceneAnalysis?.subjectMask != null
        val targetKey = buildRenderStateKey(
            orig,
            rawFull,
            strength,
            skinSmooth,
            lensMm,
            bokehLevel,
            eyePolishLevel,
            dodgeBurn,
            deShine,
            lipsTeeth,
            faceCount,
            exclusionCount,
            hasSubjectMask,
            state,
        )
        val hasActivePortraitMods = state.isPortraitContext &&
            (state.isSkinSmoothModified ||
                state.isPortraitLensModified ||
                state.isPortraitBokehModified ||
                state.isPortraitEyePolishModified ||
                state.isDodgeBurnModified ||
                state.isDeShineModified ||
                state.isLipsTeethModified)
        val shouldRender = rawFull != null || state.hasProFinishingModifications || hasActivePortraitMods
        if (!shouldRender) {
            liveRenderRequests.value = null
            lastRenderedCrispKey = null
            _uiState.update {
                it.copy(
                    enhancedBitmap = null,
                    renderedLightColor = LiveLightColorState.ZERO,
                    isAdjusting = false,
                )
            }
            refreshHistogramIfVisible(orig)
            return
        }
        if (state.isAdjusting ||
            targetKey != lastRenderedCrispKey ||
            liveRenderRequests.value != null ||
            !state.liveGpuLightColorDelta.isNearlyZero
        ) {
            recomposeLiveOutput(immediateFullRes = true)
        }
    }

    fun flushAndPersistSession() {
        persistSessionState()
    }

    fun resetNeuralHdr() {
        if (_uiState.value.isNeuralHdrAuto) return
        setNeuralHdrAuto()
    }

    fun resetEffectStrength() {
        if (!_uiState.value.isEffectStrengthModified) return
        _uiState.update { it.copy(effectStrength = DEFAULT_EFFECT_STRENGTH) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetSkinSmoothLevel() {
        if (!_uiState.value.isSkinSmoothModified) return
        _uiState.update { it.copy(skinSmoothLevel = DEFAULT_SKIN_SMOOTH_LEVEL) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetPortraitLensMm() {
        if (!_uiState.value.isPortraitLensModified) return
        _uiState.update { it.copy(portraitLensMm = DEFAULT_PORTRAIT_LENS_MM) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetPortraitBokehLevel() {
        if (!_uiState.value.isPortraitBokehModified) return
        _uiState.update { it.copy(portraitBokehLevel = DEFAULT_PORTRAIT_BOKEH_LEVEL) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetPortraitEyePolishLevel() {
        if (!_uiState.value.isPortraitEyePolishModified) return
        _uiState.update { it.copy(portraitEyePolishLevel = DEFAULT_PORTRAIT_EYE_POLISH_LEVEL) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetDodgeBurnLevel() {
        if (!_uiState.value.isDodgeBurnModified) return
        _uiState.update { it.copy(dodgeBurnLevel = DEFAULT_DODGE_BURN_LEVEL) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetDeShineLevel() {
        if (!_uiState.value.isDeShineModified) return
        _uiState.update { it.copy(deShineLevel = DEFAULT_DESHINE_LEVEL) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetLipsTeethLevel() {
        if (!_uiState.value.isLipsTeethModified) return
        _uiState.update { it.copy(lipsTeethLevel = DEFAULT_LIPS_TEETH_LEVEL) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetTemperature() {
        if (!_uiState.value.isTemperatureModified) return
        _uiState.update { it.copy(temperature = DEFAULT_TEMPERATURE) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetTint() {
        if (!_uiState.value.isTintModified) return
        _uiState.update { it.copy(tint = DEFAULT_TINT) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetSaturation() {
        if (!_uiState.value.isSaturationModified) return
        _uiState.update { it.copy(saturation = DEFAULT_SATURATION) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetSharpness() {
        if (!_uiState.value.isSharpnessModified) return
        _uiState.update { it.copy(sharpness = DEFAULT_SHARPNESS) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetExposure() {
        if (!_uiState.value.isExposureModified) return
        _uiState.update { it.copy(exposure = DEFAULT_EXPOSURE) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetBrightness() {
        if (!_uiState.value.isBrightnessModified) return
        _uiState.update { it.copy(brightness = DEFAULT_BRIGHTNESS) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetContrast() {
        if (!_uiState.value.isContrastModified) return
        _uiState.update { it.copy(contrast = DEFAULT_CONTRAST) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetHighlights() {
        if (!_uiState.value.isHighlightsModified) return
        _uiState.update { it.copy(highlights = DEFAULT_HIGHLIGHTS) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetShadows() {
        if (!_uiState.value.isShadowsModified) return
        _uiState.update { it.copy(shadows = DEFAULT_SHADOWS) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetBlacks() {
        if (!_uiState.value.isBlacksModified) return
        _uiState.update { it.copy(blacks = DEFAULT_BLACKS) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetClarity() {
        if (!_uiState.value.isClarityModified) return
        _uiState.update { it.copy(clarity = DEFAULT_CLARITY) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetVignette() {
        if (!_uiState.value.isVignetteModified) return
        _uiState.update { it.copy(vignette = DEFAULT_VIGNETTE) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetFilmGrain() {
        if (!_uiState.value.isFilmGrainModified) return
        _uiState.update { it.copy(filmGrain = DEFAULT_FILM_GRAIN) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetFilmLook() {
        if (!_uiState.value.isFilmLookModified) return
        _uiState.update { it.copy(filmLook = FilmLook.NONE) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetFilmLookOpacity() {
        if (!_uiState.value.isFilmLookOpacityModified) return
        _uiState.update { it.copy(filmLookOpacity = DEFAULT_FILM_LOOK_OPACITY) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetSubjectRelight() {
        if (!_uiState.value.isSubjectRelightModified) return
        _uiState.update { it.copy(subjectRelight = DEFAULT_SUBJECT_RELIGHT) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetDehaze() {
        if (!_uiState.value.isDehazeModified) return
        _uiState.update { it.copy(dehaze = DEFAULT_DEHAZE) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetHalation() {
        if (!_uiState.value.isHalationModified) return
        _uiState.update { it.copy(halation = DEFAULT_HALATION) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetColorGradingZone(zone: ColorGradingZone) {
        val current = _uiState.value.colorGrading
        if (!current[zone].isModified) return
        _uiState.update { it.copy(colorGrading = current.withZone(zone, ColorWheelShift())) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetColorGrading() {
        if (!_uiState.value.isColorGradingModified) return
        _uiState.update { it.copy(colorGrading = ColorGradingState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    // --- RGB Tone Curve ---
    fun setToneCurve(curve: ToneCurveState, immediateFullRes: Boolean = false) {
        _uiState.update { it.copy(toneCurve = curve) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = immediateFullRes)
    }

    fun resetToneCurveChannel(channel: ToneCurveChannel) {
        val current = _uiState.value.toneCurve
        if (!current.isChannelModified(channel)) return
        _uiState.update { it.copy(toneCurve = current.resetChannel(channel)) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun resetToneCurve() {
        if (!_uiState.value.isToneCurveModified) return
        _uiState.update { it.copy(toneCurve = ToneCurveState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    // --- Sky & Clouds Enhancer ---
    fun setSkyEnhancer(sky: SkyEnhancerState, immediateFullRes: Boolean = false) {
        val clamped = sky.clamped()
        _uiState.update { it.copy(skyEnhancer = clamped) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = immediateFullRes)
    }

    fun resetSkyEnhancer() {
        if (_uiState.value.skyEnhancer.mood == SkyMood.OFF && !_uiState.value.isSkyEnhancerModified) return
        _uiState.update { it.copy(skyEnhancer = SkyEnhancerState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    // --- Gobo / Window Light Projection ---
    fun setGoboLight(gobo: GoboLightState, immediateFullRes: Boolean = false) {
        val clamped = gobo.clamped()
        _uiState.update { it.copy(goboLight = clamped) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = immediateFullRes)
    }

    fun resetGoboLight() {
        if (_uiState.value.goboLight.pattern == GoboPattern.OFF && !_uiState.value.isGoboLightModified) return
        goboStrokeBatchSizes.clear()
        _uiState.update { it.copy(goboLight = GoboLightState()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    private val goboStrokeBatchSizes = mutableListOf<Int>()

    fun addGoboBrushStrokes(batch: List<GoboBrushStroke>) {
        if (batch.isEmpty()) return
        goboStrokeBatchSizes.add(batch.size)
        _uiState.update { state ->
            val updated = (state.goboLight.brushStrokes + batch.map { it.clamped() })
                .takeLast(GoboBrushStroke.MAX_STROKES)
            state.copy(goboLight = state.goboLight.copy(brushStrokes = updated))
        }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun undoLastGoboBrushStroke() {
        _uiState.update { state ->
            val current = state.goboLight.brushStrokes
            if (current.isEmpty()) return@update state
            val dropCount = if (goboStrokeBatchSizes.isNotEmpty()) {
                goboStrokeBatchSizes.removeAt(goboStrokeBatchSizes.lastIndex).coerceAtMost(current.size)
            } else {
                1
            }
            state.copy(
                goboLight = state.goboLight.copy(
                    brushStrokes = current.dropLast(dropCount),
                )
            )
        }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun clearGoboBrushStrokes() {
        if (_uiState.value.goboLight.brushStrokes.isEmpty()) return
        goboStrokeBatchSizes.clear()
        _uiState.update { state ->
            state.copy(goboLight = state.goboLight.copy(brushStrokes = emptyList()))
        }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    // --- Spot Healing Brush (non-destructive stamps) ---
    fun addSpotHeal(stamp: SpotHealStamp) {
        val clamped = stamp.clamped()
        _uiState.update { state ->
            val updated = (state.spotHeals + clamped).takeLast(SpotHealStamp.MAX_STAMPS)
            state.copy(spotHeals = updated)
        }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun undoLastSpotHeal() {
        val current = _uiState.value.spotHeals
        if (current.isEmpty()) return
        _uiState.update { it.copy(spotHeals = current.dropLast(1)) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    fun clearSpotHeals() {
        if (_uiState.value.spotHeals.isEmpty()) return
        _uiState.update { it.copy(spotHeals = emptyList()) }
        persistSessionState()
        recomposeLiveOutput(immediateFullRes = true)
    }

    // --- Photoshop-style Actions / Custom Presets ---
    fun saveCurrentAsAction(rawName: String): StudioAction? {
        val name = rawName.trim().take(40)
        if (name.isEmpty()) return null
        val s = _uiState.value
        val action = StudioAction(
            name = name,
            enhanceMode = s.enhanceMode,
            scenePreset = s.scenePreset,
            portraitStyle = s.portraitStyle,
            effectStrength = s.effectStrength,
            skinSmoothLevel = s.skinSmoothLevel,
            portraitLensMm = s.portraitLensMm,
            portraitBokehLevel = s.portraitBokehLevel,
            portraitEyePolishLevel = s.portraitEyePolishLevel,
            dodgeBurnLevel = s.dodgeBurnLevel,
            deShineLevel = s.deShineLevel,
            lipsTeethLevel = s.lipsTeethLevel,
            isNeuralHdrAuto = s.isNeuralHdrAuto,
            neuralHdrLevel = s.neuralHdrLevel,
            temperature = s.temperature,
            tint = s.tint,
            saturation = s.saturation,
            sharpness = s.sharpness,
            exposure = s.exposure,
            brightness = s.brightness,
            contrast = s.contrast,
            highlights = s.highlights,
            shadows = s.shadows,
            blacks = s.blacks,
            clarity = s.clarity,
            vignette = s.vignette,
            filmGrain = s.filmGrain,
            halation = s.halation,
            filmLook = s.filmLook,
            filmLookOpacity = s.filmLookOpacity,
            subjectRelight = s.subjectRelight,
            dehaze = s.dehaze,
            hslMixer = s.hslMixer,
            colorGrading = s.colorGrading,
            toneCurve = s.toneCurve,
        )
        val updated = listOf(action) + s.savedActions
        actionRepository.saveAll(updated)
        _uiState.update {
            it.copy(
                savedActions = updated,
                statusMessage = tr("Saved action \"$name\".", "Zapisano akcję „$name”."),
            )
        }
        return action
    }

    fun applyStudioAction(action: StudioAction) {
        val current = _uiState.value
        if (current.originalBitmap == null) return
        val needsReenhance = current.enhanceMode != action.enhanceMode ||
            current.scenePreset != action.scenePreset ||
            current.portraitStyle != action.portraitStyle ||
            current.isNeuralHdrAuto != action.isNeuralHdrAuto ||
            kotlin.math.abs(current.neuralHdrLevel - action.neuralHdrLevel) > 0.02f ||
            rawEnhancedBitmap == null
        _uiState.update {
            it.copy(
                enhanceMode = action.enhanceMode,
                scenePreset = action.scenePreset,
                portraitStyle = action.portraitStyle,
                effectStrength = action.effectStrength,
                skinSmoothLevel = action.skinSmoothLevel,
                portraitLensMm = action.portraitLensMm,
                portraitBokehLevel = action.portraitBokehLevel,
                portraitEyePolishLevel = action.portraitEyePolishLevel,
                dodgeBurnLevel = action.dodgeBurnLevel,
                deShineLevel = action.deShineLevel,
                lipsTeethLevel = action.lipsTeethLevel,
                isNeuralHdrAuto = action.isNeuralHdrAuto,
                neuralHdrLevel = action.neuralHdrLevel,
                temperature = action.temperature,
                tint = action.tint,
                saturation = action.saturation,
                sharpness = action.sharpness,
                exposure = action.exposure,
                brightness = action.brightness,
                contrast = action.contrast,
                highlights = action.highlights,
                shadows = action.shadows,
                blacks = action.blacks,
                clarity = action.clarity,
                vignette = action.vignette,
                filmGrain = action.filmGrain,
                halation = action.halation,
                filmLook = action.filmLook,
                filmLookOpacity = action.filmLookOpacity,
                subjectRelight = action.subjectRelight,
                dehaze = action.dehaze,
                hslMixer = action.hslMixer,
                colorGrading = action.colorGrading,
                toneCurve = action.toneCurve,
                statusMessage = tr("Applied action \"${action.name}\".", "Zastosowano akcję „${action.name}”."),
            )
        }
        persistSessionState()
        if (needsReenhance) {
            enhancePhoto()
        } else {
            recomposeLiveOutput(immediateFullRes = true)
        }
    }

    fun renameStudioAction(id: String, rawNewName: String) {
        val newName = rawNewName.trim().take(40)
        if (newName.isEmpty()) return
        val updated = _uiState.value.savedActions.map {
            if (it.id == id) it.copy(name = newName) else it
        }
        actionRepository.saveAll(updated)
        _uiState.update { it.copy(savedActions = updated) }
    }

    fun deleteStudioAction(id: String) {
        val removed = _uiState.value.savedActions.firstOrNull { it.id == id } ?: return
        val updated = _uiState.value.savedActions.filterNot { it.id == id }
        actionRepository.saveAll(updated)
        _uiState.update {
            it.copy(
                savedActions = updated,
                statusMessage = tr("Deleted action \"${removed.name}\".", "Usunięto akcję „${removed.name}”."),
            )
        }
    }

    fun importActionJson(rawJson: String): Boolean {
        val parsed = StudioAction.fromJsonString(rawJson, generateNewId = true)
        if (parsed == null) {
            _uiState.update {
                it.copy(
                    errorMessage = tr(
                        "Could not import action. Check the JSON format.",
                        "Nie udało się zaimportować akcji. Sprawdź format JSON.",
                    )
                )
            }
            return false
        }
        val updated = listOf(parsed) + _uiState.value.savedActions
        actionRepository.saveAll(updated)
        _uiState.update {
            it.copy(
                savedActions = updated,
                statusMessage = tr("Imported action \"${parsed.name}\".", "Zaimportowano akcję „${parsed.name}”."),
            )
        }
        return true
    }

    fun resetFineTune() {
        if (!_uiState.value.hasFineTuneModifications) return
        val hdrChanged = !_uiState.value.isNeuralHdrAuto
        _uiState.update {
            it.copy(
                effectStrength = DEFAULT_EFFECT_STRENGTH,
                skinSmoothLevel = DEFAULT_SKIN_SMOOTH_LEVEL,
                portraitLensMm = DEFAULT_PORTRAIT_LENS_MM,
                portraitBokehLevel = DEFAULT_PORTRAIT_BOKEH_LEVEL,
                portraitEyePolishLevel = DEFAULT_PORTRAIT_EYE_POLISH_LEVEL,
                dodgeBurnLevel = DEFAULT_DODGE_BURN_LEVEL,
                deShineLevel = DEFAULT_DESHINE_LEVEL,
                lipsTeethLevel = DEFAULT_LIPS_TEETH_LEVEL,
                isNeuralHdrAuto = true,
                neuralHdrLevel = DEFAULT_NEURAL_HDR_LEVEL,
                temperature = DEFAULT_TEMPERATURE,
                tint = DEFAULT_TINT,
                saturation = DEFAULT_SATURATION,
                sharpness = DEFAULT_SHARPNESS,
                exposure = DEFAULT_EXPOSURE,
                brightness = DEFAULT_BRIGHTNESS,
                contrast = DEFAULT_CONTRAST,
                highlights = DEFAULT_HIGHLIGHTS,
                shadows = DEFAULT_SHADOWS,
                blacks = DEFAULT_BLACKS,
                clarity = DEFAULT_CLARITY,
                vignette = DEFAULT_VIGNETTE,
                filmGrain = DEFAULT_FILM_GRAIN,
                halation = DEFAULT_HALATION,
                filmLook = FilmLook.NONE,
                filmLookOpacity = DEFAULT_FILM_LOOK_OPACITY,
                subjectRelight = DEFAULT_SUBJECT_RELIGHT,
                dehaze = DEFAULT_DEHAZE,
                hslMixer = HslMixerState(),
                colorGrading = ColorGradingState(),
                linearMask = LinearMaskState(),
                radialMask = RadialMaskState(),
                toneCurve = ToneCurveState(),
                spotHeals = emptyList(),
                skyEnhancer = SkyEnhancerState(),
                goboLight = GoboLightState(),
            )
        }
        persistSessionState()
        if (hdrChanged && _uiState.value.enhanceMode == EnhanceMode.NEURAL_AI && rawEnhancedBitmap != null) {
            enhancePhoto()
        } else {
            recomposeLiveOutput(immediateFullRes = true)
        }
    }

    fun applyCrop(
        region: CropRegion?,
        aspectMode: CropAspectMode,
        straightenDegrees: Float = _uiState.value.straightenDegrees,
    ) {
        val current = _uiState.value
        val baseSource = current.cropSourceBitmap ?: return
        val normalized = if (region == null || region.isFullFrame) null else region
        val clampedAngle = straightenDegrees.coerceIn(-25f, 25f).let {
            if (abs(it) <= 0.05f) 0f else (it * 10f).roundToInt() / 10f
        }
        val cropChanged = normalized != current.cropRegion
        val angleChanged = abs(clampedAngle - current.straightenDegrees) > 0.05f

        if (!cropChanged && !angleChanged) {
            _uiState.update { it.copy(cropAspectMode = aspectMode) }
            persistSessionState()
            return
        }

        val wasEnhanced = rawEnhancedBitmap != null
        enhanceJob?.cancel()
        liveRenderRequests.value = null
        invalidateLiveBaseCaches()
        cachedNeuralBase = null
        cachedNeuralCropRegion = null

        viewModelScope.launch {
            val activeUncropped: Bitmap
            val nextUnstraightened: Bitmap?
            if (angleChanged) {
                enhancedResultCache.clear()
                uncroppedRawEnhancedBitmap = null
                rawEnhancedBitmap = null
                proxyRawEnhancedBitmap = null
                lastAppliedNeuralHdrKey = -1

                activeUncropped = if (abs(clampedAngle) > 0.05f) {
                    withContext(Dispatchers.Default) {
                        ProColorAndMaskProcessor.straightenBitmapWithAutoCrop(baseSource, clampedAngle)
                    }
                } else {
                    baseSource
                }.also { it.prepareToDraw() }
                nextUnstraightened = if (abs(clampedAngle) > 0.05f) baseSource else null
            } else {
                activeUncropped = current.uncroppedBitmap ?: baseSource
                nextUnstraightened = current.unstraightenedBitmap
            }

            val croppedOrig = cropBitmapByRegion(activeUncropped, normalized).also { it.prepareToDraw() }
            proxyOriginalBitmap = buildProxyBitmap(croppedOrig, MAX_LIVE_SCRUB_DIMENSION)

            val fullRawEnh = if (angleChanged) null else uncroppedRawEnhancedBitmap
            val croppedRawEnh = if (fullRawEnh != null) {
                cropBitmapByRegion(fullRawEnh, normalized)
            } else {
                null
            }
            rawEnhancedBitmap = croppedRawEnh
            proxyRawEnhancedBitmap = croppedRawEnh?.let {
                buildProxyBitmap(it, MAX_LIVE_SCRUB_DIMENSION)
            }

            val updatedAnalysis = SceneAnalyzer.analyze(croppedOrig)
            val statusText = when {
                angleChanged && normalized != null -> tr(
                    "Straightened (${formatSignedDeg(clampedAngle)}) and cropped: ${croppedOrig.width}×${croppedOrig.height}",
                    "Wyprostowano (${formatSignedDeg(clampedAngle)}) i przycięto: ${croppedOrig.width}×${croppedOrig.height}",
                )
                angleChanged && abs(clampedAngle) > 0.05f -> tr(
                    "Horizon straightened: ${formatSignedDeg(clampedAngle)}",
                    "Wyprostowano horyzont: ${formatSignedDeg(clampedAngle)}",
                )
                angleChanged -> tr("Reset angle to 0°", "Wyzerowano kąt do 0°")
                normalized != null -> tr(
                    "Cropped: ${croppedOrig.width}×${croppedOrig.height}",
                    "Przycięto: ${croppedOrig.width}×${croppedOrig.height}",
                )
                else -> tr("Restored full frame", "Przywrócono pełny kadr")
            }

            _uiState.update {
                it.copy(
                    unstraightenedBitmap = nextUnstraightened,
                    uncroppedBitmap = activeUncropped,
                    originalBitmap = croppedOrig,
                    cropRegion = normalized,
                    cropAspectMode = aspectMode,
                    straightenDegrees = clampedAngle,
                    sceneAnalysis = updatedAnalysis,
                    appliedPreset = if (croppedRawEnh != null || (angleChanged && wasEnhanced)) it.appliedPreset else null,
                    appliedPortraitStyle = if (croppedRawEnh != null || (angleChanged && wasEnhanced)) it.appliedPortraitStyle else null,
                    appliedAdjustments = if (croppedRawEnh != null) it.appliedAdjustments else emptyList(),
                    enhancedBitmap = if (croppedRawEnh != null || (!angleChanged && it.hasProFinishingModifications)) {
                        it.enhancedBitmap
                    } else {
                        null
                    },
                    renderedLightColor = if (croppedRawEnh != null || (!angleChanged && it.hasProFinishingModifications)) {
                        it.renderedLightColor
                    } else {
                        LiveLightColorState.ZERO
                    },
                    statusMessage = statusText,
                )
            }
            persistSessionState(hasEnhanced = wasEnhanced && (croppedRawEnh != null || angleChanged))
            if (angleChanged && wasEnhanced) {
                enhancePhoto()
            } else {
                recomposeLiveOutput(immediateFullRes = true)
            }
        }
    }

    fun rotatePhoto90() {
        val current = _uiState.value
        val baseSource = current.cropSourceBitmap ?: return
        val wasEnhanced = rawEnhancedBitmap != null
        enhanceJob?.cancel()
        liveRenderRequests.value = null
        invalidateLiveBaseCaches()
        cachedNeuralBase = null
        cachedNeuralCropRegion = null
        enhancedResultCache.clear()
        rawEnhancedBitmap = null
        uncroppedRawEnhancedBitmap = null
        proxyRawEnhancedBitmap = null
        lastAppliedNeuralHdrKey = -1

        viewModelScope.launch {
            val rotatedBase = withContext(Dispatchers.Default) {
                rotateBitmapQuarterTurns(baseSource, 1)
            }.also { it.prepareToDraw() }

            val angle = current.straightenDegrees
            val hasAngle = abs(angle) > 0.05f
            val rotatedUncropped = if (hasAngle) {
                withContext(Dispatchers.Default) {
                    ProColorAndMaskProcessor.straightenBitmapWithAutoCrop(rotatedBase, angle)
                }.also { it.prepareToDraw() }
            } else {
                rotatedBase
            }

            val rotatedCrop = current.cropRegion?.let { r ->
                CropRegion(
                    left = (1f - r.bottom).coerceIn(0f, 1f),
                    top = r.left.coerceIn(0f, 1f),
                    right = (1f - r.top).coerceIn(0f, 1f),
                    bottom = r.right.coerceIn(0f, 1f),
                )
            }
            val croppedOrig = cropBitmapByRegion(rotatedUncropped, rotatedCrop).also {
                it.prepareToDraw()
            }
            proxyOriginalBitmap = buildProxyBitmap(croppedOrig, MAX_LIVE_SCRUB_DIMENSION)
            val newTurns = (current.rotationQuarterTurns + 1) % 4
            val updatedAnalysis = SceneAnalyzer.analyze(croppedOrig)

            _uiState.update {
                it.copy(
                    unstraightenedBitmap = if (hasAngle) rotatedBase else null,
                    uncroppedBitmap = rotatedUncropped,
                    originalBitmap = croppedOrig,
                    enhancedBitmap = null,
                    renderedLightColor = LiveLightColorState.ZERO,
                    cropRegion = rotatedCrop,
                    rotationQuarterTurns = newTurns,
                    sceneAnalysis = updatedAnalysis,
                    appliedPreset = if (wasEnhanced) it.appliedPreset else null,
                    appliedPortraitStyle = if (wasEnhanced) it.appliedPortraitStyle else null,
                    statusMessage = tr("Rotated photo 90°", "Obrócono zdjęcie o 90°"),
                )
            }
            persistSessionState(hasEnhanced = wasEnhanced)
            if (wasEnhanced) {
                enhancePhoto()
            } else {
                recomposeLiveOutput(immediateFullRes = true)
            }
        }
    }

    fun revertToOriginal() {
        val current = _uiState.value
        val unrotatedOrig = current.cropSourceBitmap?.let { bmp ->
            val reverseTurns = (4 - (current.rotationQuarterTurns % 4)) % 4
            if (reverseTurns == 0) bmp else rotateBitmapQuarterTurns(bmp, reverseTurns)
        } ?: current.originalBitmap ?: return
        unrotatedOrig.prepareToDraw()
        enhanceJob?.cancel()
        liveRenderRequests.value = null
        invalidateLiveBaseCaches()
        cachedNeuralBase = null
        cachedNeuralCropRegion = null
        enhancedResultCache.clear()
        rawEnhancedBitmap = null
        uncroppedRawEnhancedBitmap = null
        proxyRawEnhancedBitmap = null
        lastAppliedNeuralHdrKey = -1
        viewModelScope.launch {
            proxyOriginalBitmap = buildProxyBitmap(unrotatedOrig, MAX_LIVE_SCRUB_DIMENSION)
            val analysis = if (current.cropRegion != null || current.rotationQuarterTurns != 0 || current.isStraightenModified) {
                SceneAnalyzer.analyze(unrotatedOrig)
            } else {
                current.sceneAnalysis ?: SceneAnalyzer.analyze(unrotatedOrig)
            }
            _uiState.update {
                it.copy(
                    unstraightenedBitmap = null,
                    uncroppedBitmap = unrotatedOrig,
                    originalBitmap = unrotatedOrig,
                    enhancedBitmap = null,
                    renderedLightColor = LiveLightColorState.ZERO,
                    cropRegion = null,
                    cropAspectMode = CropAspectMode.FREE,
                    rotationQuarterTurns = 0,
                    straightenDegrees = DEFAULT_STRAIGHTEN_DEGREES,
                    sceneAnalysis = analysis,
                    appliedPreset = null,
                    appliedPortraitStyle = null,
                    appliedAdjustments = emptyList(),
                    scenePreset = ScenePreset.AUTO,
                    portraitStyle = PortraitStyle.NATURAL,
                    effectStrength = DEFAULT_EFFECT_STRENGTH,
                    skinSmoothLevel = DEFAULT_SKIN_SMOOTH_LEVEL,
                    portraitLensMm = DEFAULT_PORTRAIT_LENS_MM,
                    portraitBokehLevel = DEFAULT_PORTRAIT_BOKEH_LEVEL,
                    portraitEyePolishLevel = DEFAULT_PORTRAIT_EYE_POLISH_LEVEL,
                    dodgeBurnLevel = DEFAULT_DODGE_BURN_LEVEL,
                    deShineLevel = DEFAULT_DESHINE_LEVEL,
                    lipsTeethLevel = DEFAULT_LIPS_TEETH_LEVEL,
                    isNeuralHdrAuto = true,
                    neuralHdrLevel = DEFAULT_NEURAL_HDR_LEVEL,
                    temperature = DEFAULT_TEMPERATURE,
                    tint = DEFAULT_TINT,
                    saturation = DEFAULT_SATURATION,
                    sharpness = DEFAULT_SHARPNESS,
                    exposure = DEFAULT_EXPOSURE,
                    brightness = DEFAULT_BRIGHTNESS,
                    contrast = DEFAULT_CONTRAST,
                    highlights = DEFAULT_HIGHLIGHTS,
                    shadows = DEFAULT_SHADOWS,
                    blacks = DEFAULT_BLACKS,
                    clarity = DEFAULT_CLARITY,
                    vignette = DEFAULT_VIGNETTE,
                    filmGrain = DEFAULT_FILM_GRAIN,
                    halation = DEFAULT_HALATION,
                    filmLook = FilmLook.NONE,
                    filmLookOpacity = DEFAULT_FILM_LOOK_OPACITY,
                    subjectRelight = DEFAULT_SUBJECT_RELIGHT,
                    dehaze = DEFAULT_DEHAZE,
                    hslMixer = HslMixerState(),
                    colorGrading = ColorGradingState(),
                    linearMask = LinearMaskState(),
                    radialMask = RadialMaskState(),
                    toneCurve = ToneCurveState(),
                    spotHeals = emptyList(),
                    skyEnhancer = SkyEnhancerState(),
                    goboLight = GoboLightState(),
                    isEnhancing = false,
                    isAdjusting = false,
                    lastSavedPhoto = null,
                    showSavedDialog = false,
                    errorMessage = null,
                    statusMessage = tr("Restored original photo.", "Przywrócono oryginalne zdjęcie."),
                )
            }
            persistSessionState(hasEnhanced = false)
            refreshHistogramIfVisible(unrotatedOrig)
        }
    }

    private fun recomposeLiveOutput(immediateFullRes: Boolean) {
        if (immediateFullRes) {
            liveGpuCommitJob?.cancel()
        }
        val state = _uiState.value
        val orig = state.originalBitmap ?: return
        val hasActivePortraitMods = state.isPortraitContext &&
            (state.isSkinSmoothModified ||
                state.isPortraitLensModified ||
                state.isPortraitBokehModified ||
                state.isPortraitEyePolishModified ||
                state.isDodgeBurnModified ||
                state.isDeShineModified ||
                state.isLipsTeethModified)
        if (rawEnhancedBitmap == null && !state.hasProFinishingModifications && !hasActivePortraitMods) {
            liveGpuCommitJob?.cancel()
            liveRenderRequests.value = null
            lastRenderedCrispKey = null
            _uiState.update {
                it.copy(
                    enhancedBitmap = null,
                    renderedLightColor = LiveLightColorState.ZERO,
                    isAdjusting = false,
                )
            }
            refreshHistogramIfVisible(orig)
            return
        }
        liveRenderSeq += 1L
        liveRenderRequests.value = LiveRenderTrigger(
            seq = liveRenderSeq,
            immediateFullRes = immediateFullRes,
        )
    }

    fun onPhotoSelected(uri: Uri) {
        enhanceJob?.cancel()
        liveRenderRequests.value = null
        loadJob?.cancel()
        invalidateLiveBaseCaches()
        cachedNeuralBase = null
        cachedNeuralCropRegion = null
        enhancedResultCache.clear()
        rawEnhancedBitmap = null
        uncroppedRawEnhancedBitmap = null
        proxyOriginalBitmap = null
        proxyRawEnhancedBitmap = null
        lastAppliedNeuralHdrKey = -1
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedUri = uri,
                    unstraightenedBitmap = null,
                    uncroppedBitmap = null,
                    cropRegion = null,
                    cropAspectMode = CropAspectMode.FREE,
                    rotationQuarterTurns = 0,
                    straightenDegrees = DEFAULT_STRAIGHTEN_DEGREES,
                    enhancedBitmap = null,
                    renderedLightColor = LiveLightColorState.ZERO,
                    histogramData = null,
                    sceneAnalysis = null,
                    appliedPreset = null,
                    appliedPortraitStyle = null,
                    appliedAdjustments = emptyList(),
                    scenePreset = ScenePreset.AUTO,
                    portraitStyle = PortraitStyle.NATURAL,
                    effectStrength = DEFAULT_EFFECT_STRENGTH,
                    skinSmoothLevel = DEFAULT_SKIN_SMOOTH_LEVEL,
                    portraitLensMm = DEFAULT_PORTRAIT_LENS_MM,
                    portraitBokehLevel = DEFAULT_PORTRAIT_BOKEH_LEVEL,
                    portraitEyePolishLevel = DEFAULT_PORTRAIT_EYE_POLISH_LEVEL,
                    dodgeBurnLevel = DEFAULT_DODGE_BURN_LEVEL,
                    deShineLevel = DEFAULT_DESHINE_LEVEL,
                    lipsTeethLevel = DEFAULT_LIPS_TEETH_LEVEL,
                    isNeuralHdrAuto = true,
                    neuralHdrLevel = DEFAULT_NEURAL_HDR_LEVEL,
                    temperature = DEFAULT_TEMPERATURE,
                    tint = DEFAULT_TINT,
                    saturation = DEFAULT_SATURATION,
                    sharpness = DEFAULT_SHARPNESS,
                    exposure = DEFAULT_EXPOSURE,
                    brightness = DEFAULT_BRIGHTNESS,
                    contrast = DEFAULT_CONTRAST,
                    highlights = DEFAULT_HIGHLIGHTS,
                    shadows = DEFAULT_SHADOWS,
                    blacks = DEFAULT_BLACKS,
                    clarity = DEFAULT_CLARITY,
                    vignette = DEFAULT_VIGNETTE,
                    filmGrain = DEFAULT_FILM_GRAIN,
                    halation = DEFAULT_HALATION,
                    filmLook = FilmLook.NONE,
                    filmLookOpacity = DEFAULT_FILM_LOOK_OPACITY,
                    subjectRelight = DEFAULT_SUBJECT_RELIGHT,
                    dehaze = DEFAULT_DEHAZE,
                    hslMixer = HslMixerState(),
                    colorGrading = ColorGradingState(),
                    linearMask = LinearMaskState(),
                    radialMask = RadialMaskState(),
                    toneCurve = ToneCurveState(),
                    spotHeals = emptyList(),
                    skyEnhancer = SkyEnhancerState(),
                    goboLight = GoboLightState(),
                    isEnhancing = false,
                    isAdjusting = false,
                    saveProgress = 0,
                    lastSavedPhoto = null,
                    showSavedDialog = false,
                    errorMessage = null,
                    statusMessage = null,
                )
            }
            val copiedOk = copyUriToSessionFile(uri)
            val persistentUri = if (copiedOk) Uri.fromFile(sessionPhotoFile) else uri
            val decoded = loadOrientedBitmap(getApplication(), persistentUri, MAX_PREVIEW_DIMENSION)
            if (decoded != null) {
                decoded.prepareToDraw()
                proxyOriginalBitmap = buildProxyBitmap(decoded, MAX_LIVE_SCRUB_DIMENSION)
                _uiState.update {
                    it.copy(
                        selectedUri = persistentUri,
                        uncroppedBitmap = decoded,
                        originalBitmap = decoded,
                        enhancedBitmap = null,
                        renderedLightColor = LiveLightColorState.ZERO,
                        errorMessage = null,
                    )
                }
                persistSessionState(hasEnhanced = false)
                refreshHistogramIfVisible(decoded)
                val analysis = SceneAnalyzer.analyze(decoded)
                _uiState.update { it.copy(sceneAnalysis = analysis) }
                if (_uiState.value.hasFineTuneModifications) {
                    recomposeLiveOutput(immediateFullRes = true)
                }
            } else {
                clearPersistedSessionFiles()
                _uiState.update {
                    it.copy(
                        errorMessage = tr(
                            "Could not load the selected photo. Try another one.",
                            "Nie udało się wczytać wybranego zdjęcia. Spróbuj innego.",
                        )
                    )
                }
            }
        }
    }

    fun enhancePhoto() {
        val currentState = _uiState.value
        val sourceBitmap = currentState.originalBitmap ?: return

        enhanceJob?.cancel()
        liveRenderRequests.value = null
        invalidateLiveBaseCaches()

        val cacheKey = buildPresetCacheKey(
            mode = currentState.enhanceMode,
            preset = currentState.scenePreset,
            portraitStyle = currentState.portraitStyle,
            cropRegion = currentState.cropRegion,
            analysis = currentState.sceneAnalysis,
            isNeuralHdrAuto = currentState.isNeuralHdrAuto,
            neuralHdrLevel = currentState.neuralHdrLevel,
        )
        val cachedPreset = enhancedResultCache[cacheKey]
        if (cachedPreset != null && !cachedPreset.bitmap.isRecycled) {
            lastAppliedNeuralHdrKey = computeNeuralHdrKey(currentState.isNeuralHdrAuto, currentState.neuralHdrLevel)
            enhanceJob = viewModelScope.launch {
                applyResolvedEnhanceResult(
                    sourceBitmap = sourceBitmap,
                    rawBitmap = cachedPreset.bitmap,
                    analysis = cachedPreset.analysis,
                    appliedPreset = cachedPreset.appliedPreset,
                    appliedSteps = cachedPreset.appliedSteps,
                    requestedPortraitStyle = currentState.portraitStyle,
                    mode = currentState.enhanceMode,
                    cropRegion = currentState.cropRegion,
                )
            }
            return
        }

        enhanceJob = viewModelScope.launch {
            val initialTitle = if (currentState.enhanceMode == EnhanceMode.NEURAL_AI) {
                "Starting Neural AI pipeline"
            } else {
                "Starting Fast DSP engine"
            }
            val initialDetail = "${sourceBitmap.width}×${sourceBitmap.height} px"
            _uiState.update {
                it.copy(
                    isEnhancing = true,
                    enhanceProgress = 0.03f,
                    enhanceStageTitle = initialTitle,
                    enhanceStageDetail = initialDetail,
                    isAdjusting = false,
                    errorMessage = null,
                    statusMessage = null,
                )
            }
            try {
                when (currentState.enhanceMode) {
                    EnhanceMode.FAST_DSP -> {
                        val result = LocalPhotoEnhancer.enhance(
                            source = sourceBitmap,
                            preset = currentState.scenePreset,
                            existingAnalysis = currentState.sceneAnalysis,
                            skinSmoothLevel = 0f,
                            portraitStyle = currentState.portraitStyle,
                            onStageProgress = ::reportEnhanceStage,
                        )
                        result.fold(
                            onSuccess = { enhanced ->
                                val resolvedKey = buildPresetCacheKey(
                                    mode = EnhanceMode.FAST_DSP,
                                    preset = enhanced.appliedPreset,
                                    portraitStyle = currentState.portraitStyle,
                                    cropRegion = currentState.cropRegion,
                                    analysis = enhanced.analysis,
                                    isNeuralHdrAuto = currentState.isNeuralHdrAuto,
                                    neuralHdrLevel = currentState.neuralHdrLevel,
                                )
                                enhancedResultCache[resolvedKey] = CachedPresetResult(
                                    bitmap = enhanced.bitmap,
                                    analysis = enhanced.analysis,
                                    appliedPreset = enhanced.appliedPreset,
                                    appliedSteps = enhanced.appliedSteps,
                                )
                                lastAppliedNeuralHdrKey = computeNeuralHdrKey(currentState.isNeuralHdrAuto, currentState.neuralHdrLevel)
                                applyResolvedEnhanceResult(
                                    sourceBitmap = sourceBitmap,
                                    rawBitmap = enhanced.bitmap,
                                    analysis = enhanced.analysis,
                                    appliedPreset = enhanced.appliedPreset,
                                    appliedSteps = enhanced.appliedSteps,
                                    requestedPortraitStyle = currentState.portraitStyle,
                                    mode = EnhanceMode.FAST_DSP,
                                    cropRegion = currentState.cropRegion,
                                )
                            },
                            onFailure = { err ->
                                _uiState.update {
                                    it.copy(
                                        isEnhancing = false,
                                        enhanceProgress = 0f,
                                        enhanceStageTitle = "",
                                        enhanceStageDetail = null,
                                        errorMessage = err.localizedMessage ?: tr("Fast DSP enhancement error.", "Błąd szybkiego ulepszania DSP."),
                                    )
                                }
                            },
                        )
                    }

                    EnhanceMode.NEURAL_AI -> {
                        val usableNeuralCache = if (cachedNeuralCropRegion == currentState.cropRegion) {
                            cachedNeuralBase
                        } else {
                            null
                        }
                        val hdrOverride = buildNeuralHdrOverride(currentState)
                        val result = NeuralPhotoEnhancer.enhance(
                            context = getApplication(),
                            source = sourceBitmap,
                            preset = currentState.scenePreset,
                            existingAnalysis = currentState.sceneAnalysis,
                            skinSmoothLevel = 0f,
                            portraitStyle = currentState.portraitStyle,
                            neuralHdrOverride = hdrOverride,
                            cachedBase = usableNeuralCache,
                            onBaseComputed = { computedBase ->
                                cachedNeuralBase = computedBase
                                cachedNeuralCropRegion = currentState.cropRegion
                            },
                            onStageProgress = ::reportEnhanceStage,
                        )
                        result.fold(
                            onSuccess = { enhanced ->
                                val resolvedKey = buildPresetCacheKey(
                                    mode = EnhanceMode.NEURAL_AI,
                                    preset = enhanced.appliedPreset,
                                    portraitStyle = currentState.portraitStyle,
                                    cropRegion = currentState.cropRegion,
                                    analysis = enhanced.analysis,
                                    isNeuralHdrAuto = currentState.isNeuralHdrAuto,
                                    neuralHdrLevel = currentState.neuralHdrLevel,
                                )
                                enhancedResultCache[resolvedKey] = CachedPresetResult(
                                    bitmap = enhanced.bitmap,
                                    analysis = enhanced.analysis,
                                    appliedPreset = enhanced.appliedPreset,
                                    appliedSteps = enhanced.appliedSteps,
                                )
                                lastAppliedNeuralHdrKey = computeNeuralHdrKey(currentState.isNeuralHdrAuto, currentState.neuralHdrLevel)
                                applyResolvedEnhanceResult(
                                    sourceBitmap = sourceBitmap,
                                    rawBitmap = enhanced.bitmap,
                                    analysis = enhanced.analysis,
                                    appliedPreset = enhanced.appliedPreset,
                                    appliedSteps = enhanced.appliedSteps,
                                    requestedPortraitStyle = currentState.portraitStyle,
                                    mode = EnhanceMode.NEURAL_AI,
                                    cropRegion = currentState.cropRegion,
                                )
                            },
                            onFailure = { err ->
                                _uiState.update {
                                    it.copy(
                                        isEnhancing = false,
                                        enhanceProgress = 0f,
                                        enhanceStageTitle = "",
                                        enhanceStageDetail = null,
                                        errorMessage = err.localizedMessage ?: tr("Neural AI enhancement error.", "Błąd ulepszania Neural AI."),
                                    )
                                }
                            },
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Unexpected enhancement error", t)
                _uiState.update {
                    it.copy(
                        isEnhancing = false,
                        enhanceProgress = 0f,
                        enhanceStageTitle = "",
                        enhanceStageDetail = null,
                        errorMessage = t.localizedMessage ?: tr("Unexpected processing error.", "Nieoczekiwany błąd przetwarzania."),
                    )
                }
            }
        }
    }

    private fun reportEnhanceStage(stage: EnhanceStageProgress) {
        val clamped = stage.progress.coerceIn(0f, 0.99f)
        _uiState.update { prev ->
            if (!prev.isEnhancing) {
                prev
            } else {
                val nextProgress = max(prev.enhanceProgress, clamped)
                if (kotlin.math.abs(nextProgress - prev.enhanceProgress) < 0.005f &&
                    stage.title == prev.enhanceStageTitle &&
                    stage.detail == prev.enhanceStageDetail
                ) {
                    prev
                } else {
                    prev.copy(
                        enhanceProgress = nextProgress,
                        enhanceStageTitle = stage.title,
                        enhanceStageDetail = stage.detail,
                    )
                }
            }
        }
    }

    private suspend fun applyResolvedEnhanceResult(
        sourceBitmap: Bitmap,
        rawBitmap: Bitmap,
        analysis: SceneAnalysis,
        appliedPreset: ScenePreset,
        appliedSteps: List<String>,
        requestedPortraitStyle: PortraitStyle,
        mode: EnhanceMode,
        cropRegion: CropRegion?,
    ) {
        rawEnhancedBitmap = rawBitmap
        uncroppedRawEnhancedBitmap = if (cropRegion == null) rawBitmap else null
        proxyRawEnhancedBitmap = buildProxyBitmap(rawBitmap, MAX_LIVE_SCRUB_DIMENSION)
        val latest = _uiState.value
        val isPortrait = latest.isPortraitContext || appliedPreset == ScenePreset.PORTRAIT
        if (latest.isEnhancing) {
            reportEnhanceStage(
                EnhanceStageProgress(
                    progress = 0.97f,
                    title = if (isPortrait) "Finishing portrait & color" else "Finalizing frame & color",
                    detail = "${rawBitmap.width}×${rawBitmap.height} px",
                )
            )
        }
        val activeSkinSmooth = if (isPortrait) latest.skinSmoothLevel else 0f
        val activeLensMm = if (isPortrait) latest.portraitLensMm else DEFAULT_PORTRAIT_LENS_MM
        val activeBokeh = if (isPortrait) latest.portraitBokehLevel else 0f
        val activeEyePolish = if (isPortrait) latest.portraitEyePolishLevel else 0f
        val activeDodgeBurn = if (isPortrait) latest.dodgeBurnLevel else 0f
        val activeDeShine = if (isPortrait) latest.deShineLevel else 0f
        val activeLipsTeeth = if (isPortrait) latest.lipsTeethLevel else 0f
        val exclusionCount = analysis.faceSkinProfiles.sumOf { it.exclusionZones.size }
        val baseBitmap = getOrBuildBaseLayer(
            original = sourceBitmap,
            rawEnhanced = rawBitmap,
            faceBoxesNormalized = analysis.faceBoxesNormalized,
            faceSkinProfiles = analysis.faceSkinProfiles,
            subjectMask = analysis.subjectMask,
            effectStrength = latest.effectStrength,
            skinSmoothLevel = activeSkinSmooth,
            portraitLensMm = activeLensMm,
            portraitBokehLevel = activeBokeh,
            portraitEyePolishLevel = activeEyePolish,
            dodgeBurnLevel = activeDodgeBurn,
            deShineLevel = activeDeShine,
            lipsTeethLevel = activeLipsTeeth,
            isProxy = false,
        )
        val displayBitmap = LocalPhotoEnhancer.applyProFinishing(
            baseBitmap = baseBitmap,
            faceBoxesNormalized = analysis.faceBoxesNormalized,
            subjectMask = analysis.subjectMask,
            temperature = latest.temperature,
            tint = latest.tint,
            saturation = latest.saturation,
            sharpness = latest.sharpness,
            exposure = latest.exposure,
            brightness = latest.brightness,
            contrast = latest.contrast,
            highlights = latest.highlights,
            shadows = latest.shadows,
            blacks = latest.blacks,
            clarity = latest.clarity,
            vignette = latest.vignette,
            filmGrain = latest.filmGrain,
            filmLook = latest.filmLook,
            filmLookOpacity = latest.filmLookOpacity,
            subjectRelight = latest.subjectRelight,
            dehaze = latest.dehaze,
            hslMixer = latest.hslMixer,
            colorGrading = latest.colorGrading,
            halation = latest.halation,
            linearMask = latest.linearMask,
            radialMask = latest.radialMask,
            toneCurve = latest.toneCurve,
            spotHeals = latest.spotHeals,
            skyEnhancer = latest.skyEnhancer,
            goboLight = latest.goboLight,
        )
        displayBitmap.prepareToDraw()
        lastRenderedCrispKey = buildRenderStateKey(
            original = sourceBitmap,
            rawEnhanced = rawBitmap,
            strength = latest.effectStrength,
            skinSmooth = activeSkinSmooth,
            portraitLensMm = activeLensMm,
            portraitBokehLevel = activeBokeh,
            portraitEyePolishLevel = activeEyePolish,
            dodgeBurnLevel = activeDodgeBurn,
            deShineLevel = activeDeShine,
            lipsTeethLevel = activeLipsTeeth,
            faceCount = analysis.faceBoxesNormalized.size,
            exclusionCount = exclusionCount,
            hasSubjectMask = analysis.subjectMask != null,
            state = latest,
        )
        val resolvedStyle = if (appliedPreset == ScenePreset.PORTRAIT) {
            requestedPortraitStyle
        } else {
            null
        }
        _uiState.update {
            it.copy(
                isEnhancing = false,
                enhanceProgress = 1f,
                enhanceStageTitle = "",
                enhanceStageDetail = null,
                enhancedBitmap = displayBitmap,
                renderedLightColor = latest.currentLightColor,
                sceneAnalysis = analysis,
                appliedPreset = appliedPreset,
                appliedPortraitStyle = resolvedStyle,
                appliedAdjustments = appliedSteps,
                statusMessage = null,
            )
        }
        persistSessionState(hasEnhanced = true)
        refreshHistogramIfVisible(displayBitmap)
    }

    private fun reportSaveProgress(fraction: Float) {
        val pct = (fraction * 100f).roundToInt().coerceIn(1, 99)
        if (_uiState.value.saveProgress != pct) {
            _uiState.update { it.copy(saveProgress = pct) }
        }
    }

    private data class HighResExportBundle(
        val bitmapToSave: Bitmap,
        val ownedBitmaps: List<Bitmap>,
    )

    private suspend fun renderHighResExport(
        state: EnhancerUiState,
        uri: Uri,
        maxDimension: Int,
        previewEnhanced: Bitmap,
        uncroppedPreview: Bitmap,
        hasRawEnhanced: Boolean,
    ): HighResExportBundle {
        val owned = ArrayList<Bitmap>(4)
        try {
            val decodedHighRes = loadOrientedBitmap(getApplication(), uri, maxDimension)
            if (decodedHighRes == null ||
                (decodedHighRes.width <= uncroppedPreview.width && decodedHighRes.height <= uncroppedPreview.height)
            ) {
                if (decodedHighRes != null &&
                    decodedHighRes !== state.originalBitmap &&
                    decodedHighRes !== uncroppedPreview
                ) {
                    decodedHighRes.recycle()
                }
                reportSaveProgress(0.75f)
                return HighResExportBundle(previewEnhanced, owned)
            }

            reportSaveProgress(0.14f)
            val rotatedHighRes = if (state.rotationQuarterTurns != 0) {
                rotateBitmapQuarterTurns(decodedHighRes, state.rotationQuarterTurns)
            } else {
                decodedHighRes
            }
            if (rotatedHighRes !== decodedHighRes) {
                decodedHighRes.recycle()
            }
            val straightenedHighRes = if (abs(state.straightenDegrees) > 0.05f) {
                ProColorAndMaskProcessor.straightenBitmapWithAutoCrop(rotatedHighRes, state.straightenDegrees)
            } else {
                rotatedHighRes
            }
            if (straightenedHighRes !== rotatedHighRes) {
                rotatedHighRes.recycle()
            }
            val croppedHighRes = cropBitmapByRegion(straightenedHighRes, state.cropRegion)
            if (croppedHighRes !== straightenedHighRes) {
                straightenedHighRes.recycle()
            }
            owned += croppedHighRes

            if (hasRawEnhanced) {
                val targetPreset = state.appliedPreset ?: state.scenePreset
                val enhancedResult = when (state.enhanceMode) {
                    EnhanceMode.FAST_DSP -> LocalPhotoEnhancer.enhance(
                        source = croppedHighRes,
                        preset = targetPreset,
                        existingAnalysis = state.sceneAnalysis,
                        skinSmoothLevel = 0f,
                        portraitStyle = state.portraitStyle,
                        onProgress = { p -> reportSaveProgress(0.14f + p * 0.44f) },
                    )
                    EnhanceMode.NEURAL_AI -> NeuralPhotoEnhancer.enhance(
                        context = getApplication(),
                        source = croppedHighRes,
                        preset = targetPreset,
                        existingAnalysis = state.sceneAnalysis,
                        skinSmoothLevel = 0f,
                        portraitStyle = state.portraitStyle,
                        neuralHdrOverride = buildNeuralHdrOverride(state),
                        onProgress = { p -> reportSaveProgress(0.14f + p * 0.44f) },
                    )
                }.getOrThrow()

                owned += enhancedResult.bitmap
                val activeSkin = if (state.isPortraitContext) state.skinSmoothLevel else 0f
                val activeLensMm = if (state.isPortraitContext) state.portraitLensMm else DEFAULT_PORTRAIT_LENS_MM
                val activeBokeh = if (state.isPortraitContext) state.portraitBokehLevel else 0f
                val activeEyePolish = if (state.isPortraitContext) state.portraitEyePolishLevel else 0f
                val activeDodgeBurn = if (state.isPortraitContext) state.dodgeBurnLevel else 0f
                val activeDeShine = if (state.isPortraitContext) state.deShineLevel else 0f
                val activeLipsTeeth = if (state.isPortraitContext) state.lipsTeethLevel else 0f
                val composedHighRes = LocalPhotoEnhancer.composeOutput(
                    original = croppedHighRes,
                    rawEnhanced = enhancedResult.bitmap,
                    faceBoxesNormalized = enhancedResult.analysis.faceBoxesNormalized,
                    effectStrength = state.effectStrength,
                    skinSmoothLevel = activeSkin,
                    faceSkinProfiles = enhancedResult.analysis.faceSkinProfiles,
                    portraitLensMm = activeLensMm,
                    subjectMask = enhancedResult.analysis.subjectMask,
                    portraitBokehLevel = activeBokeh,
                    portraitEyePolishLevel = activeEyePolish,
                    dodgeBurnLevel = activeDodgeBurn,
                    deShineLevel = activeDeShine,
                    lipsTeethLevel = activeLipsTeeth,
                    temperature = state.temperature,
                    tint = state.tint,
                    saturation = state.saturation,
                    sharpness = state.sharpness,
                    exposure = state.exposure,
                    brightness = state.brightness,
                    contrast = state.contrast,
                    highlights = state.highlights,
                    shadows = state.shadows,
                    blacks = state.blacks,
                    clarity = state.clarity,
                    vignette = state.vignette,
                    filmGrain = state.filmGrain,
                    filmLook = state.filmLook,
                    filmLookOpacity = state.filmLookOpacity,
                    subjectRelight = state.subjectRelight,
                    dehaze = state.dehaze,
                    hslMixer = state.hslMixer,
                    colorGrading = state.colorGrading,
                    halation = state.halation,
                    linearMask = state.linearMask,
                    radialMask = state.radialMask,
                    toneCurve = state.toneCurve,
                    spotHeals = state.spotHeals,
                    skyEnhancer = state.skyEnhancer,
                    goboLight = state.goboLight,
                    onProgress = { p -> reportSaveProgress(0.58f + p * 0.28f) },
                )
                owned += composedHighRes
                // Release intermediates right away so MediaStore compression has generous headroom
                if (enhancedResult.bitmap !== composedHighRes) enhancedResult.bitmap.recycle()
                if (croppedHighRes !== composedHighRes) croppedHighRes.recycle()
                return HighResExportBundle(composedHighRes, owned)
            } else {
                val activeSkin = if (state.isPortraitContext) state.skinSmoothLevel else 0f
                val activeLensMm = if (state.isPortraitContext) state.portraitLensMm else DEFAULT_PORTRAIT_LENS_MM
                val activeBokeh = if (state.isPortraitContext) state.portraitBokehLevel else 0f
                val activeEyePolish = if (state.isPortraitContext) state.portraitEyePolishLevel else 0f
                val activeDodgeBurn = if (state.isPortraitContext) state.dodgeBurnLevel else 0f
                val activeDeShine = if (state.isPortraitContext) state.deShineLevel else 0f
                val activeLipsTeeth = if (state.isPortraitContext) state.lipsTeethLevel else 0f
                val composedHighRes = LocalPhotoEnhancer.composeOutput(
                    original = croppedHighRes,
                    rawEnhanced = croppedHighRes,
                    faceBoxesNormalized = state.sceneAnalysis?.faceBoxesNormalized.orEmpty(),
                    effectStrength = 0f,
                    skinSmoothLevel = activeSkin,
                    faceSkinProfiles = state.sceneAnalysis?.faceSkinProfiles.orEmpty(),
                    portraitLensMm = activeLensMm,
                    subjectMask = state.sceneAnalysis?.subjectMask,
                    portraitBokehLevel = activeBokeh,
                    portraitEyePolishLevel = activeEyePolish,
                    dodgeBurnLevel = activeDodgeBurn,
                    deShineLevel = activeDeShine,
                    lipsTeethLevel = activeLipsTeeth,
                    temperature = state.temperature,
                    tint = state.tint,
                    saturation = state.saturation,
                    sharpness = state.sharpness,
                    exposure = state.exposure,
                    brightness = state.brightness,
                    contrast = state.contrast,
                    highlights = state.highlights,
                    shadows = state.shadows,
                    blacks = state.blacks,
                    clarity = state.clarity,
                    vignette = state.vignette,
                    filmGrain = state.filmGrain,
                    filmLook = state.filmLook,
                    filmLookOpacity = state.filmLookOpacity,
                    subjectRelight = state.subjectRelight,
                    dehaze = state.dehaze,
                    hslMixer = state.hslMixer,
                    colorGrading = state.colorGrading,
                    halation = state.halation,
                    linearMask = state.linearMask,
                    radialMask = state.radialMask,
                    toneCurve = state.toneCurve,
                    spotHeals = state.spotHeals,
                    skyEnhancer = state.skyEnhancer,
                    goboLight = state.goboLight,
                    onProgress = { p -> reportSaveProgress(0.20f + p * 0.66f) },
                )
                owned += composedHighRes
                if (croppedHighRes !== composedHighRes) croppedHighRes.recycle()
                return HighResExportBundle(composedHighRes, owned)
            }
        } catch (t: Throwable) {
            owned.forEach { bmp ->
                if (bmp !== previewEnhanced && bmp !== state.originalBitmap && bmp !== uncroppedPreview && !bmp.isRecycled) {
                    bmp.recycle()
                }
            }
            throw t
        }
    }

    fun saveToGallery() {
        val state = _uiState.value
        val previewEnhanced = state.enhancedBitmap ?: return
        val previewOriginal = state.originalBitmap ?: return
        val uncroppedPreview = state.uncroppedBitmap ?: previewOriginal
        val uri = state.selectedUri
        val hasRawEnhanced = rawEnhancedBitmap != null
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    saveProgress = 4,
                    showSavedDialog = false,
                    errorMessage = null,
                    statusMessage = null,
                )
            }
            var bundle: HighResExportBundle? = null
            try {
                bundle = if (uri != null) {
                    try {
                        renderHighResExport(
                            state = state,
                            uri = uri,
                            maxDimension = MAX_EXPORT_DIMENSION,
                            previewEnhanced = previewEnhanced,
                            uncroppedPreview = uncroppedPreview,
                            hasRawEnhanced = hasRawEnhanced,
                        )
                    } catch (oom: OutOfMemoryError) {
                        Log.w(TAG, "${MAX_EXPORT_DIMENSION}px export exceeded heap, retrying at $MAX_EXPORT_DIMENSION_FALLBACK px", oom)
                        try {
                            renderHighResExport(
                                state = state,
                                uri = uri,
                                maxDimension = MAX_EXPORT_DIMENSION_FALLBACK,
                                previewEnhanced = previewEnhanced,
                                uncroppedPreview = uncroppedPreview,
                                hasRawEnhanced = hasRawEnhanced,
                            )
                        } catch (fallbackErr: OutOfMemoryError) {
                            Log.w(TAG, "Fallback high-res export OOM, saving preview resolution", fallbackErr)
                            reportSaveProgress(0.86f)
                            HighResExportBundle(previewEnhanced, emptyList())
                        }
                    } catch (err: Exception) {
                        if (err is CancellationException) throw err
                        Log.w(TAG, "High-res export failed, saving preview resolution", err)
                        reportSaveProgress(0.86f)
                        HighResExportBundle(previewEnhanced, emptyList())
                    }
                } else {
                    reportSaveProgress(0.75f)
                    HighResExportBundle(previewEnhanced, emptyList())
                }

                val bitmapToSave = bundle.bitmapToSave
                reportSaveProgress(0.90f)
                val savedWidth = bitmapToSave.width
                val savedHeight = bitmapToSave.height
                val result = MediaStoreUtils.saveBitmapToGallery(getApplication(), bitmapToSave)
                result.fold(
                    onSuccess = { savedUri ->
                        val shareUri = MediaStoreUtils.prepareShareUri(getApplication(), savedUri)
                        _uiState.update { it.copy(saveProgress = 100) }
                        delay(140L)
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveProgress = 0,
                                lastSavedPhoto = SavedPhotoResult(
                                    mediaUri = savedUri,
                                    shareUri = shareUri,
                                    width = savedWidth,
                                    height = savedHeight,
                                ),
                                showSavedDialog = true,
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveProgress = 0,
                                errorMessage = err.localizedMessage ?: tr("Failed to save photo.", "Nie udało się zapisać zdjęcia."),
                            )
                        }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Save failed", t)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveProgress = 0,
                        errorMessage = t.localizedMessage ?: tr("Failed to save photo.", "Nie udało się zapisać zdjęcia."),
                    )
                }
            } finally {
                bundle?.ownedBitmaps?.forEach { bmp ->
                    if (bmp !== previewEnhanced && bmp !== previewOriginal && bmp !== uncroppedPreview && !bmp.isRecycled) {
                        bmp.recycle()
                    }
                }
            }
        }
    }

    fun clearSession() {
        enhanceJob?.cancel()
        loadJob?.cancel()
        histogramJob?.cancel()
        liveRenderRequests.value = null
        invalidateLiveBaseCaches()
        cachedNeuralBase = null
        cachedNeuralCropRegion = null
        enhancedResultCache.clear()
        clearPersistedSessionFiles()
        rawEnhancedBitmap = null
        uncroppedRawEnhancedBitmap = null
        proxyOriginalBitmap = null
        proxyRawEnhancedBitmap = null
        lastAppliedNeuralHdrKey = -1
        _uiState.update {
            it.copy(
                selectedUri = null,
                unstraightenedBitmap = null,
                uncroppedBitmap = null,
                originalBitmap = null,
                enhancedBitmap = null,
                renderedLightColor = LiveLightColorState.ZERO,
                cropRegion = null,
                cropAspectMode = CropAspectMode.FREE,
                rotationQuarterTurns = 0,
                straightenDegrees = DEFAULT_STRAIGHTEN_DEGREES,
                histogramData = null,
                sceneAnalysis = null,
                appliedPreset = null,
                appliedPortraitStyle = null,
                appliedAdjustments = emptyList(),
                scenePreset = ScenePreset.AUTO,
                portraitStyle = PortraitStyle.NATURAL,
                effectStrength = DEFAULT_EFFECT_STRENGTH,
                skinSmoothLevel = DEFAULT_SKIN_SMOOTH_LEVEL,
                portraitLensMm = DEFAULT_PORTRAIT_LENS_MM,
                portraitBokehLevel = DEFAULT_PORTRAIT_BOKEH_LEVEL,
                portraitEyePolishLevel = DEFAULT_PORTRAIT_EYE_POLISH_LEVEL,
                dodgeBurnLevel = DEFAULT_DODGE_BURN_LEVEL,
                deShineLevel = DEFAULT_DESHINE_LEVEL,
                lipsTeethLevel = DEFAULT_LIPS_TEETH_LEVEL,
                isNeuralHdrAuto = true,
                neuralHdrLevel = DEFAULT_NEURAL_HDR_LEVEL,
                temperature = DEFAULT_TEMPERATURE,
                tint = DEFAULT_TINT,
                saturation = DEFAULT_SATURATION,
                sharpness = DEFAULT_SHARPNESS,
                exposure = DEFAULT_EXPOSURE,
                brightness = DEFAULT_BRIGHTNESS,
                contrast = DEFAULT_CONTRAST,
                highlights = DEFAULT_HIGHLIGHTS,
                shadows = DEFAULT_SHADOWS,
                blacks = DEFAULT_BLACKS,
                clarity = DEFAULT_CLARITY,
                vignette = DEFAULT_VIGNETTE,
                filmGrain = DEFAULT_FILM_GRAIN,
                halation = DEFAULT_HALATION,
                filmLook = FilmLook.NONE,
                filmLookOpacity = DEFAULT_FILM_LOOK_OPACITY,
                subjectRelight = DEFAULT_SUBJECT_RELIGHT,
                dehaze = DEFAULT_DEHAZE,
                hslMixer = HslMixerState(),
                colorGrading = ColorGradingState(),
                linearMask = LinearMaskState(),
                radialMask = RadialMaskState(),
                toneCurve = ToneCurveState(),
                spotHeals = emptyList(),
                skyEnhancer = SkyEnhancerState(),
                goboLight = GoboLightState(),
                isEnhancing = false,
                isAdjusting = false,
                isSaving = false,
                saveProgress = 0,
                lastSavedPhoto = null,
                showSavedDialog = false,
                errorMessage = null,
                statusMessage = null,
            )
        }
    }

    private suspend fun copyUriToSessionFile(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val tempFile = File(sessionPhotoFile.parentFile, "${SESSION_PHOTO_FILENAME}.tmp")
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output, 32_768)
                }
            } ?: return@withContext false
            if (sessionPhotoFile.exists()) {
                sessionPhotoFile.delete()
            }
            tempFile.renameTo(sessionPhotoFile)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cache session source file", e)
            false
        }
    }

    private fun clearPersistedSessionFiles() {
        sessionPrefs.edit().clear().apply()
        runCatching {
            if (sessionPhotoFile.exists()) sessionPhotoFile.delete()
        }
    }

    private fun persistSessionState(
        state: EnhancerUiState = _uiState.value,
        hasEnhanced: Boolean = rawEnhancedBitmap != null,
    ) {
        if (!sessionPhotoFile.exists()) return
        val crop = state.cropRegion
        val hasCrop = crop != null && !crop.isFullFrame
        sessionPrefs.edit().apply {
            putBoolean(KEY_HAS_SESSION, true)
            putString(KEY_ENHANCE_MODE, state.enhanceMode.name)
            putString(KEY_SCENE_PRESET, state.scenePreset.name)
            putString(KEY_PORTRAIT_STYLE, state.portraitStyle.name)
            putBoolean(KEY_HAS_CROP, hasCrop)
            if (crop != null && hasCrop) {
                putFloat(KEY_CROP_LEFT, crop.left)
                putFloat(KEY_CROP_TOP, crop.top)
                putFloat(KEY_CROP_RIGHT, crop.right)
                putFloat(KEY_CROP_BOTTOM, crop.bottom)
            }
            putString(KEY_CROP_ASPECT, state.cropAspectMode.name)
            putInt(KEY_ROTATION_QUARTERS, state.rotationQuarterTurns)
            putFloat(KEY_STRAIGHTEN_DEGREES, state.straightenDegrees)
            putFloat(KEY_EFFECT_STRENGTH, state.effectStrength)
            putFloat(KEY_SKIN_SMOOTH, state.skinSmoothLevel)
            putFloat(KEY_PORTRAIT_LENS, state.portraitLensMm)
            putFloat(KEY_PORTRAIT_BOKEH, state.portraitBokehLevel)
            putFloat(KEY_PORTRAIT_EYE, state.portraitEyePolishLevel)
            putFloat(KEY_DODGE_BURN, state.dodgeBurnLevel)
            putFloat(KEY_DESHINE, state.deShineLevel)
            putFloat(KEY_LIPS_TEETH, state.lipsTeethLevel)
            putBoolean(KEY_NEURAL_HDR_AUTO, state.isNeuralHdrAuto)
            putFloat(KEY_NEURAL_HDR_LEVEL, state.neuralHdrLevel)
            putFloat(KEY_TEMPERATURE, state.temperature)
            putFloat(KEY_TINT, state.tint)
            putFloat(KEY_SATURATION, state.saturation)
            putFloat(KEY_SHARPNESS, state.sharpness)
            putFloat(KEY_EXPOSURE, state.exposure)
            putFloat(KEY_BRIGHTNESS, state.brightness)
            putFloat(KEY_CONTRAST, state.contrast)
            putFloat(KEY_HIGHLIGHTS, state.highlights)
            putFloat(KEY_SHADOWS, state.shadows)
            putFloat(KEY_BLACKS, state.blacks)
            putFloat(KEY_CLARITY, state.clarity)
            putFloat(KEY_VIGNETTE, state.vignette)
            putFloat(KEY_FILM_GRAIN, state.filmGrain)
            putFloat(KEY_HALATION, state.halation)
            putString(KEY_FILM_LOOK, state.filmLook.name)
            putFloat(KEY_FILM_LOOK_OPACITY, state.filmLookOpacity)
            putFloat(KEY_SUBJECT_RELIGHT, state.subjectRelight)
            putFloat(KEY_DEHAZE, state.dehaze)
            putString(KEY_HSL_MIXER, state.hslMixer.serialize())
            putString(KEY_COLOR_GRADING, state.colorGrading.serialize())
            putString(KEY_TONE_CURVE, state.toneCurve.serialize())
            putString(KEY_SPOT_HEALS, SpotHealStamp.serializeList(state.spotHeals))
            putString(KEY_SKY_ENHANCER, state.skyEnhancer.serialize())
            putString(KEY_GOBO_LIGHT, state.goboLight.serialize())
            putBoolean(KEY_LINEAR_MASK_ENABLED, state.linearMask.enabled)
            putFloat(KEY_LINEAR_MASK_SX, state.linearMask.startX)
            putFloat(KEY_LINEAR_MASK_SY, state.linearMask.startY)
            putFloat(KEY_LINEAR_MASK_EX, state.linearMask.endX)
            putFloat(KEY_LINEAR_MASK_EY, state.linearMask.endY)
            putFloat(KEY_LINEAR_MASK_EXP, state.linearMask.exposure)
            putFloat(KEY_LINEAR_MASK_CON, state.linearMask.contrast)
            putFloat(KEY_LINEAR_MASK_TEMP, state.linearMask.temperature)
            putFloat(KEY_LINEAR_MASK_SAT, state.linearMask.saturation)
            putBoolean(KEY_RADIAL_MASK_ENABLED, state.radialMask.enabled)
            putFloat(KEY_RADIAL_MASK_CX, state.radialMask.centerX)
            putFloat(KEY_RADIAL_MASK_CY, state.radialMask.centerY)
            putFloat(KEY_RADIAL_MASK_RX, state.radialMask.radiusX)
            putFloat(KEY_RADIAL_MASK_RY, state.radialMask.radiusY)
            putFloat(KEY_RADIAL_MASK_ROTATION, state.radialMask.rotationDegrees)
            putFloat(KEY_RADIAL_MASK_FEATHER, state.radialMask.feather)
            putBoolean(KEY_RADIAL_MASK_INVERT, state.radialMask.invert)
            putFloat(KEY_RADIAL_MASK_EXP, state.radialMask.exposure)
            putFloat(KEY_RADIAL_MASK_CON, state.radialMask.contrast)
            putFloat(KEY_RADIAL_MASK_TEMP, state.radialMask.temperature)
            putFloat(KEY_RADIAL_MASK_SAT, state.radialMask.saturation)
            putBoolean(KEY_HAS_ENHANCED, hasEnhanced)
            apply()
        }
    }

    private suspend fun restorePersistedSession() {
        if (!sessionPhotoFile.exists()) {
            clearPersistedSessionFiles()
            return
        }
        val persistedUri = Uri.fromFile(sessionPhotoFile)
        val rawUncropped = loadOrientedBitmap(getApplication(), persistedUri, MAX_PREVIEW_DIMENSION)
        if (rawUncropped == null) {
            clearPersistedSessionFiles()
            return
        }
        val rotationQuarters = sessionPrefs.getInt(KEY_ROTATION_QUARTERS, 0).mod(4)
        val quarterRotated = if (rotationQuarters != 0) {
            rotateBitmapQuarterTurns(rawUncropped, rotationQuarters)
        } else {
            rawUncropped
        }.also { it.prepareToDraw() }
        val straightenDeg = sessionPrefs.getFloat(KEY_STRAIGHTEN_DEGREES, DEFAULT_STRAIGHTEN_DEGREES).coerceIn(-25f, 25f)
        val hasStraighten = abs(straightenDeg) > 0.05f
        val uncropped = if (hasStraighten) {
            ProColorAndMaskProcessor.straightenBitmapWithAutoCrop(quarterRotated, straightenDeg)
        } else {
            quarterRotated
        }.also { it.prepareToDraw() }
        val unstraightened = if (hasStraighten) quarterRotated else null

        val enhanceMode = runCatching {
            EnhanceMode.valueOf(sessionPrefs.getString(KEY_ENHANCE_MODE, EnhanceMode.FAST_DSP.name) ?: EnhanceMode.FAST_DSP.name)
        }.getOrDefault(EnhanceMode.FAST_DSP)
        val scenePreset = runCatching {
            ScenePreset.valueOf(sessionPrefs.getString(KEY_SCENE_PRESET, ScenePreset.AUTO.name) ?: ScenePreset.AUTO.name)
        }.getOrDefault(ScenePreset.AUTO)
        val portraitStyle = runCatching {
            PortraitStyle.valueOf(sessionPrefs.getString(KEY_PORTRAIT_STYLE, PortraitStyle.NATURAL.name) ?: PortraitStyle.NATURAL.name)
        }.getOrDefault(PortraitStyle.NATURAL)
        val cropAspect = runCatching {
            CropAspectMode.valueOf(sessionPrefs.getString(KEY_CROP_ASPECT, CropAspectMode.FREE.name) ?: CropAspectMode.FREE.name)
        }.getOrDefault(CropAspectMode.FREE)
        val filmLook = runCatching {
            FilmLook.valueOf(sessionPrefs.getString(KEY_FILM_LOOK, FilmLook.NONE.name) ?: FilmLook.NONE.name)
        }.getOrDefault(FilmLook.NONE)

        val hasCrop = sessionPrefs.getBoolean(KEY_HAS_CROP, false)
        val restoredCrop = if (hasCrop) {
            CropRegion(
                left = sessionPrefs.getFloat(KEY_CROP_LEFT, 0f),
                top = sessionPrefs.getFloat(KEY_CROP_TOP, 0f),
                right = sessionPrefs.getFloat(KEY_CROP_RIGHT, 1f),
                bottom = sessionPrefs.getFloat(KEY_CROP_BOTTOM, 1f),
            )
        } else {
            null
        }
        val activeOrig = cropBitmapByRegion(uncropped, restoredCrop).also { it.prepareToDraw() }
        proxyOriginalBitmap = buildProxyBitmap(activeOrig, MAX_LIVE_SCRUB_DIMENSION)

        val isHdrAuto = sessionPrefs.getBoolean(KEY_NEURAL_HDR_AUTO, true)
        val hdrLevel = sessionPrefs.getFloat(KEY_NEURAL_HDR_LEVEL, DEFAULT_NEURAL_HDR_LEVEL)
        lastAppliedNeuralHdrKey = computeNeuralHdrKey(isHdrAuto, hdrLevel)
        val wasEnhanced = sessionPrefs.getBoolean(KEY_HAS_ENHANCED, false)
        val restoredHsl = HslMixerState.deserialize(sessionPrefs.getString(KEY_HSL_MIXER, null))
        val restoredColorGrading = ColorGradingState.deserialize(sessionPrefs.getString(KEY_COLOR_GRADING, null))
        val restoredToneCurve = ToneCurveState.deserialize(sessionPrefs.getString(KEY_TONE_CURVE, null))
        val restoredSpotHeals = SpotHealStamp.deserializeList(sessionPrefs.getString(KEY_SPOT_HEALS, null))
        val restoredSkyEnhancer = SkyEnhancerState.deserialize(sessionPrefs.getString(KEY_SKY_ENHANCER, null))
        val restoredGoboLight = GoboLightState.deserialize(sessionPrefs.getString(KEY_GOBO_LIGHT, null))
        val defaultLin = LinearMaskState()
        val restoredLin = LinearMaskState(
            enabled = sessionPrefs.getBoolean(KEY_LINEAR_MASK_ENABLED, defaultLin.enabled),
            startX = sessionPrefs.getFloat(KEY_LINEAR_MASK_SX, defaultLin.startX),
            startY = sessionPrefs.getFloat(KEY_LINEAR_MASK_SY, defaultLin.startY),
            endX = sessionPrefs.getFloat(KEY_LINEAR_MASK_EX, defaultLin.endX),
            endY = sessionPrefs.getFloat(KEY_LINEAR_MASK_EY, defaultLin.endY),
            exposure = sessionPrefs.getFloat(KEY_LINEAR_MASK_EXP, defaultLin.exposure),
            contrast = sessionPrefs.getFloat(KEY_LINEAR_MASK_CON, defaultLin.contrast),
            temperature = sessionPrefs.getFloat(KEY_LINEAR_MASK_TEMP, defaultLin.temperature),
            saturation = sessionPrefs.getFloat(KEY_LINEAR_MASK_SAT, defaultLin.saturation),
        )
        val defaultRad = RadialMaskState()
        val restoredRad = RadialMaskState(
            enabled = sessionPrefs.getBoolean(KEY_RADIAL_MASK_ENABLED, defaultRad.enabled),
            centerX = sessionPrefs.getFloat(KEY_RADIAL_MASK_CX, defaultRad.centerX),
            centerY = sessionPrefs.getFloat(KEY_RADIAL_MASK_CY, defaultRad.centerY),
            radiusX = sessionPrefs.getFloat(KEY_RADIAL_MASK_RX, defaultRad.radiusX),
            radiusY = sessionPrefs.getFloat(KEY_RADIAL_MASK_RY, defaultRad.radiusY),
            rotationDegrees = sessionPrefs.getFloat(KEY_RADIAL_MASK_ROTATION, defaultRad.rotationDegrees),
            feather = sessionPrefs.getFloat(KEY_RADIAL_MASK_FEATHER, defaultRad.feather),
            invert = sessionPrefs.getBoolean(KEY_RADIAL_MASK_INVERT, defaultRad.invert),
            exposure = sessionPrefs.getFloat(KEY_RADIAL_MASK_EXP, defaultRad.exposure),
            contrast = sessionPrefs.getFloat(KEY_RADIAL_MASK_CON, defaultRad.contrast),
            temperature = sessionPrefs.getFloat(KEY_RADIAL_MASK_TEMP, defaultRad.temperature),
            saturation = sessionPrefs.getFloat(KEY_RADIAL_MASK_SAT, defaultRad.saturation),
        )

        _uiState.update {
            it.copy(
                selectedUri = persistedUri,
                unstraightenedBitmap = unstraightened,
                uncroppedBitmap = uncropped,
                originalBitmap = activeOrig,
                cropRegion = restoredCrop,
                cropAspectMode = cropAspect,
                rotationQuarterTurns = rotationQuarters,
                straightenDegrees = straightenDeg,
                enhanceMode = enhanceMode,
                scenePreset = scenePreset,
                portraitStyle = portraitStyle,
                effectStrength = sessionPrefs.getFloat(KEY_EFFECT_STRENGTH, DEFAULT_EFFECT_STRENGTH),
                skinSmoothLevel = sessionPrefs.getFloat(KEY_SKIN_SMOOTH, DEFAULT_SKIN_SMOOTH_LEVEL),
                portraitLensMm = sessionPrefs.getFloat(KEY_PORTRAIT_LENS, DEFAULT_PORTRAIT_LENS_MM),
                portraitBokehLevel = sessionPrefs.getFloat(KEY_PORTRAIT_BOKEH, DEFAULT_PORTRAIT_BOKEH_LEVEL),
                portraitEyePolishLevel = sessionPrefs.getFloat(KEY_PORTRAIT_EYE, DEFAULT_PORTRAIT_EYE_POLISH_LEVEL),
                dodgeBurnLevel = sessionPrefs.getFloat(KEY_DODGE_BURN, DEFAULT_DODGE_BURN_LEVEL),
                deShineLevel = sessionPrefs.getFloat(KEY_DESHINE, DEFAULT_DESHINE_LEVEL),
                lipsTeethLevel = sessionPrefs.getFloat(KEY_LIPS_TEETH, DEFAULT_LIPS_TEETH_LEVEL),
                isNeuralHdrAuto = isHdrAuto,
                neuralHdrLevel = hdrLevel,
                temperature = sessionPrefs.getFloat(KEY_TEMPERATURE, DEFAULT_TEMPERATURE),
                tint = sessionPrefs.getFloat(KEY_TINT, DEFAULT_TINT),
                saturation = sessionPrefs.getFloat(KEY_SATURATION, DEFAULT_SATURATION),
                sharpness = sessionPrefs.getFloat(KEY_SHARPNESS, DEFAULT_SHARPNESS),
                exposure = sessionPrefs.getFloat(KEY_EXPOSURE, DEFAULT_EXPOSURE),
                brightness = sessionPrefs.getFloat(KEY_BRIGHTNESS, DEFAULT_BRIGHTNESS),
                contrast = sessionPrefs.getFloat(KEY_CONTRAST, DEFAULT_CONTRAST),
                highlights = sessionPrefs.getFloat(KEY_HIGHLIGHTS, DEFAULT_HIGHLIGHTS),
                shadows = sessionPrefs.getFloat(KEY_SHADOWS, DEFAULT_SHADOWS),
                blacks = sessionPrefs.getFloat(KEY_BLACKS, DEFAULT_BLACKS),
                clarity = sessionPrefs.getFloat(KEY_CLARITY, DEFAULT_CLARITY),
                vignette = sessionPrefs.getFloat(KEY_VIGNETTE, DEFAULT_VIGNETTE),
                filmGrain = sessionPrefs.getFloat(KEY_FILM_GRAIN, DEFAULT_FILM_GRAIN),
                halation = sessionPrefs.getFloat(KEY_HALATION, DEFAULT_HALATION),
                filmLook = filmLook,
                filmLookOpacity = sessionPrefs.getFloat(KEY_FILM_LOOK_OPACITY, DEFAULT_FILM_LOOK_OPACITY),
                subjectRelight = sessionPrefs.getFloat(KEY_SUBJECT_RELIGHT, DEFAULT_SUBJECT_RELIGHT),
                dehaze = sessionPrefs.getFloat(KEY_DEHAZE, DEFAULT_DEHAZE),
                hslMixer = restoredHsl,
                colorGrading = restoredColorGrading,
                linearMask = restoredLin,
                radialMask = restoredRad,
                toneCurve = restoredToneCurve,
                spotHeals = restoredSpotHeals,
                skyEnhancer = restoredSkyEnhancer,
                goboLight = restoredGoboLight,
            )
        }

        val analysis = SceneAnalyzer.analyze(activeOrig)
        _uiState.update { it.copy(sceneAnalysis = analysis) }

        if (wasEnhanced) {
            enhancePhoto()
        } else {
            recomposeLiveOutput(immediateFullRes = true)
        }
    }

    suspend fun loadCreativeFrameBitmap(uri: Uri): Bitmap? =
        withContext(Dispatchers.Default) {
            loadOrientedBitmap(getApplication(), uri, 1800)
        }

    fun saveCreativeFrameToGallery(
        sourceBitmap: Bitmap,
        sourceUri: Uri?,
        config: CreativeFrameConfig,
        customBackdrop: Bitmap? = null,
        customBackdropUri: Uri? = null,
    ) {
        saveCreativeFrameToGallery(
            sourceBitmaps = listOf(sourceBitmap),
            sourceUris = listOf(sourceUri),
            config = config,
            customBackdrop = customBackdrop,
            customBackdropUri = customBackdropUri,
        )
    }

    fun saveCreativeFrameToGallery(
        sourceBitmaps: List<Bitmap>,
        sourceUris: List<Uri?>,
        config: CreativeFrameConfig,
        customBackdrop: Bitmap? = null,
        customBackdropUri: Uri? = null,
    ) {
        if (sourceBitmaps.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    saveProgress = 8,
                    showSavedDialog = false,
                    errorMessage = null,
                    statusMessage = null,
                )
            }
            val ownedHighRes = mutableListOf<Bitmap>()
            var renderedFrame: Bitmap? = null
            try {
                val isMultiPhoto = config.template.requiredPhotoCount > 1 && sourceBitmaps.size > 1
                val perPhotoMaxDim = if (isMultiPhoto) 1800 else 2600
                val activeInputs = ArrayList<Bitmap>(sourceBitmaps.size)
                for (i in sourceBitmaps.indices) {
                    val uri = sourceUris.getOrNull(i)
                    val fallback = sourceBitmaps[i]
                    val loaded = if (uri != null) {
                        val p = 12 + ((i + 1).toFloat() / sourceBitmaps.size * 28f).roundToInt()
                        _uiState.update { it.copy(saveProgress = p.coerceAtMost(42)) }
                        loadOrientedBitmap(getApplication(), uri, perPhotoMaxDim)?.also {
                            ownedHighRes += it
                        } ?: fallback
                    } else {
                        fallback
                    }
                    activeInputs += loaded
                }

                val isCarousel = config.carouselCount != FrameCarouselCount.SINGLE
                val targetMaxDim = if (isCarousel) 3600 else 3200
                val resolvedCustomBackdrop = if (config.backdrop == FrameBackdrop.CUSTOM_PHOTO) {
                    if (customBackdropUri != null) {
                        loadOrientedBitmap(getApplication(), customBackdropUri, targetMaxDim)?.also {
                            ownedHighRes += it
                        } ?: customBackdrop
                    } else {
                        customBackdrop
                    }
                } else {
                    null
                }

                _uiState.update { it.copy(saveProgress = 48) }
                renderedFrame = withContext(Dispatchers.Default) {
                    try {
                        CreativeFrameRenderer.renderFramedBitmap(
                            context = getApplication(),
                            photos = activeInputs,
                            config = config,
                            targetMaxDimension = targetMaxDim,
                            customBackdrop = resolvedCustomBackdrop,
                        )
                    } catch (oom: OutOfMemoryError) {
                        Log.w(TAG, "${targetMaxDim}px creative frame render OOM, falling back to 2048px", oom)
                        CreativeFrameRenderer.renderFramedBitmap(
                            context = getApplication(),
                            photos = activeInputs,
                            config = config,
                            targetMaxDimension = 2048,
                            customBackdrop = resolvedCustomBackdrop,
                        )
                    }
                }

                if (isCarousel) {
                    val slides = CreativeCarouselRenderer.sliceIntoSlides(
                        panorama = renderedFrame,
                        slideCount = config.carouselCount.slideCount,
                    )
                    var lastSavedUri: Uri? = null
                    var lastShareUri: Uri? = null
                    var savedW = 0
                    var savedH = 0
                    var failedMsg: String? = null
                    var savedCount = 0
                    try {
                        slides.forEachIndexed { idx, slideBmp ->
                            val pct = 55 + (((idx + 1).toFloat() / slides.size) * 40f).roundToInt()
                            _uiState.update { it.copy(saveProgress = pct.coerceAtMost(98)) }
                            val res = MediaStoreUtils.saveBitmapToGallery(getApplication(), slideBmp)
                            res.fold(
                                onSuccess = { uri ->
                                    savedCount++
                                    lastSavedUri = uri
                                    lastShareUri = MediaStoreUtils.prepareShareUri(getApplication(), uri)
                                    savedW = slideBmp.width
                                    savedH = slideBmp.height
                                },
                                onFailure = { err ->
                                    failedMsg = err.localizedMessage ?: tr("Failed to save carousel slide.", "Nie udało się zapisać slajdu karuzeli.")
                                },
                            )
                        }
                    } finally {
                        slides.forEach { if (!it.isRecycled) it.recycle() }
                    }
                    if (lastSavedUri != null && lastShareUri != null) {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveProgress = 0,
                                lastSavedPhoto = SavedPhotoResult(
                                    mediaUri = lastSavedUri!!,
                                    shareUri = lastShareUri!!,
                                    width = savedW,
                                    height = savedH,
                                ),
                                showSavedDialog = true,
                                statusMessage = tr(
                                    "Saved $savedCount seamless carousel slides to Gallery.",
                                    "Zapisano $savedCount slajdów karuzeli do galerii.",
                                ),
                                errorMessage = failedMsg,
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveProgress = 0,
                                errorMessage = failedMsg ?: tr("Failed to save carousel.", "Nie udało się zapisać karuzeli."),
                            )
                        }
                    }
                } else {
                    _uiState.update { it.copy(saveProgress = 86) }
                    val savedW = renderedFrame.width
                    val savedH = renderedFrame.height
                    val result = MediaStoreUtils.saveBitmapToGallery(getApplication(), renderedFrame)
                    result.fold(
                        onSuccess = { savedUri ->
                            val shareUri = MediaStoreUtils.prepareShareUri(getApplication(), savedUri)
                            _uiState.update { it.copy(saveProgress = 100) }
                            delay(140L)
                            _uiState.update {
                                it.copy(
                                    isSaving = false,
                                    saveProgress = 0,
                                    lastSavedPhoto = SavedPhotoResult(
                                        mediaUri = savedUri,
                                        shareUri = shareUri,
                                        width = savedW,
                                        height = savedH,
                                    ),
                                    showSavedDialog = true,
                                )
                            }
                        },
                        onFailure = { err ->
                            _uiState.update {
                                it.copy(
                                    isSaving = false,
                                    saveProgress = 0,
                                    errorMessage = err.localizedMessage ?: tr("Failed to save frame.", "Nie udało się zapisać ramki."),
                                )
                            }
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Creative frame save failed", t)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveProgress = 0,
                        errorMessage = t.localizedMessage ?: tr("Failed to save frame.", "Nie udało się zapisać ramki."),
                    )
                }
            } finally {
                val ownedRendered = renderedFrame
                if (ownedRendered != null && !ownedRendered.isRecycled) {
                    ownedRendered.recycle()
                }
                ownedHighRes.forEach { bmp ->
                    if (!bmp.isRecycled && sourceBitmaps.none { it === bmp }) {
                        bmp.recycle()
                    }
                }
            }
        }
    }

    fun dismissSavedDialog() {
        _uiState.update { it.copy(showSavedDialog = false) }
    }

    fun showTransientMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun consumeMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    /**
     * Decodes camera photos downsampled to [maxDimension] on the longest edge:
     * 2400px for smooth 120fps editing preview and up to 4096px for high-res gallery export.
     */
    private suspend fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val filePath = if (uri.scheme == "file") uri.path else null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = if (filePath != null) {
                        ImageDecoder.createSource(File(filePath))
                    } else {
                        ImageDecoder.createSource(context.contentResolver, uri)
                    }
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                        val srcW = info.size.width
                        val srcH = info.size.height
                        val longest = max(srcW, srcH)
                        if (longest > maxDimension) {
                            val scale = maxDimension.toFloat() / longest.toFloat()
                            decoder.setTargetSize(
                                max(1, (srcW * scale).roundToInt()),
                                max(1, (srcH * scale).roundToInt()),
                            )
                        }
                    }
                } else {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    if (filePath != null) {
                        BitmapFactory.decodeFile(filePath, boundsOpts)
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, boundsOpts)
                        }
                    }
                    var sampleSize = 1
                    val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (longest / sampleSize > maxDimension * 2) {
                        sampleSize *= 2
                    }

                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val raw = if (filePath != null) {
                        BitmapFactory.decodeFile(filePath, decodeOpts)
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, decodeOpts)
                        }
                    } ?: return@withContext null

                    val orientation = if (filePath != null) {
                        ExifInterface(filePath).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL,
                        )
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            ExifInterface(stream).getAttributeInt(
                                ExifInterface.TAG_ORIENTATION,
                                ExifInterface.ORIENTATION_NORMAL,
                            )
                        } ?: ExifInterface.ORIENTATION_NORMAL
                    }

                    val rotated = rotateBitmapIfRequired(raw, orientation)
                    val rLongest = max(rotated.width, rotated.height)
                    if (rLongest > maxDimension) {
                        val scale = maxDimension.toFloat() / rLongest.toFloat()
                        val scaled = Bitmap.createScaledBitmap(
                            rotated,
                            max(1, (rotated.width * scale).roundToInt()),
                            max(1, (rotated.height * scale).roundToInt()),
                            true,
                        )
                        if (scaled !== rotated) rotated.recycle()
                        scaled
                    } else {
                        rotated
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode image URI: $uri", e)
                null
            }
        }

    private fun rotateBitmapIfRequired(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun rotateBitmapQuarterTurns(bitmap: Bitmap, quarterTurns: Int): Bitmap {
        val turns = quarterTurns.mod(4)
        if (turns == 0) return bitmap
        val matrix = Matrix().apply { postRotate(turns * 90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private suspend fun cropBitmapByRegion(source: Bitmap, region: CropRegion?): Bitmap =
        withContext(Dispatchers.Default) {
            if (region == null || region.isFullFrame) return@withContext source
            val x = (region.left * source.width).roundToInt().coerceIn(0, source.width - 1)
            val y = (region.top * source.height).roundToInt().coerceIn(0, source.height - 1)
            val right = (region.right * source.width).roundToInt().coerceIn(x + 1, source.width)
            val bottom = (region.bottom * source.height).roundToInt().coerceIn(y + 1, source.height)
            val w = (right - x).coerceAtLeast(1)
            val h = (bottom - y).coerceAtLeast(1)
            Bitmap.createBitmap(source, x, y, w, h)
        }

    private suspend fun buildProxyBitmap(source: Bitmap, maxDimension: Int): Bitmap? =
        withContext(Dispatchers.Default) {
            val longest = max(source.width, source.height)
            if (longest <= maxDimension) return@withContext null
            val scale = maxDimension.toFloat() / longest.toFloat()
            val targetW = max(1, (source.width * scale).roundToInt())
            val targetH = max(1, (source.height * scale).roundToInt())
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        }

    private fun refreshHistogramIfVisible(bitmap: Bitmap) {
        if (!_uiState.value.showHistogram) return
        histogramJob?.cancel()
        histogramJob = viewModelScope.launch {
            val data = computeHistogram(bitmap)
            _uiState.update { it.copy(histogramData = data) }
        }
    }

    private suspend fun computeHistogram(bitmap: Bitmap): HistogramData =
        withContext(Dispatchers.Default) {
            val w = bitmap.width
            val h = bitmap.height
            val total = w * h
            val step = max(1, total / 22_000)
            val pixels = IntArray(total)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            val bins = 64
            val lumaRaw = IntArray(bins)
            val rRaw = IntArray(bins)
            val gRaw = IntArray(bins)
            val bRaw = IntArray(bins)
            var samples = 0
            var clippedHighlights = 0
            var crushedShadows = 0

            var i = 0
            while (i < total) {
                val c = pixels[i]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val y = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
                lumaRaw[y ushr 2]++
                rRaw[r ushr 2]++
                gRaw[g ushr 2]++
                bRaw[b ushr 2]++
                if (y >= 251) clippedHighlights++
                if (y <= 5) crushedShadows++
                samples++
                i += step
            }

            // Ignore extreme 0 & 63 spikes when normalizing peak so curves stay readable
            var maxCount = 1
            for (k in 1 until bins - 1) {
                maxCount = max(maxCount, lumaRaw[k])
                maxCount = max(maxCount, rRaw[k])
                maxCount = max(maxCount, gRaw[k])
                maxCount = max(maxCount, bRaw[k])
            }
            val invMax = 1f / maxCount.toFloat()
            val safeSamples = max(1, samples).toFloat()

            HistogramData(
                luma = FloatArray(bins) { (lumaRaw[it] * invMax).coerceIn(0f, 1f) },
                red = FloatArray(bins) { (rRaw[it] * invMax).coerceIn(0f, 1f) },
                green = FloatArray(bins) { (gRaw[it] * invMax).coerceIn(0f, 1f) },
                blue = FloatArray(bins) { (bRaw[it] * invMax).coerceIn(0f, 1f) },
                clippedHighlightRatio = clippedHighlights / safeSamples,
                crushedShadowRatio = crushedShadows / safeSamples,
            )
        }

    private fun formatSignedDeg(deg: Float): String =
        String.format(java.util.Locale.US, "%+.1f°", deg)

    companion object {
        private const val TAG = "EnhancerViewModel"
        private const val MAX_PREVIEW_DIMENSION = 1440
        private const val MAX_LIVE_SCRUB_DIMENSION = 540
        private const val MAX_EXPORT_DIMENSION = 4608
        private const val MAX_EXPORT_DIMENSION_FALLBACK = 3200
        private const val MAX_PRESET_RESULT_CACHE = 2
        private const val SESSION_PREFS_NAME = "photo_enhancer_session"
        private const val SESSION_PHOTO_FILENAME = "active_session_photo"
        private const val KEY_HAS_SESSION = "has_session"
        private const val KEY_ENHANCE_MODE = "enhance_mode"
        private const val KEY_SCENE_PRESET = "scene_preset"
        private const val KEY_PORTRAIT_STYLE = "portrait_style"
        private const val KEY_HAS_CROP = "has_crop"
        private const val KEY_CROP_LEFT = "crop_left"
        private const val KEY_CROP_TOP = "crop_top"
        private const val KEY_CROP_RIGHT = "crop_right"
        private const val KEY_CROP_BOTTOM = "crop_bottom"
        private const val KEY_CROP_ASPECT = "crop_aspect"
        private const val KEY_ROTATION_QUARTERS = "rotation_quarters"
        private const val KEY_STRAIGHTEN_DEGREES = "straighten_degrees"
        private const val KEY_EFFECT_STRENGTH = "effect_strength"
        private const val KEY_SKIN_SMOOTH = "skin_smooth"
        private const val KEY_PORTRAIT_LENS = "portrait_lens"
        private const val KEY_PORTRAIT_BOKEH = "portrait_bokeh"
        private const val KEY_PORTRAIT_EYE = "portrait_eye"
        private const val KEY_DODGE_BURN = "dodge_burn"
        private const val KEY_DESHINE = "deshine"
        private const val KEY_LIPS_TEETH = "lips_teeth"
        private const val KEY_NEURAL_HDR_AUTO = "neural_hdr_auto"
        private const val KEY_NEURAL_HDR_LEVEL = "neural_hdr_level"
        private const val KEY_TEMPERATURE = "temperature"
        private const val KEY_TINT = "tint"
        private const val KEY_SATURATION = "saturation"
        private const val KEY_SHARPNESS = "sharpness"
        private const val KEY_EXPOSURE = "exposure"
        private const val KEY_BRIGHTNESS = "brightness"
        private const val KEY_CONTRAST = "contrast"
        private const val KEY_HIGHLIGHTS = "highlights"
        private const val KEY_SHADOWS = "shadows"
        private const val KEY_BLACKS = "blacks"
        private const val KEY_CLARITY = "clarity"
        private const val KEY_VIGNETTE = "vignette"
        private const val KEY_FILM_GRAIN = "film_grain"
        private const val KEY_HALATION = "halation"
        private const val KEY_FILM_LOOK = "film_look"
        private const val KEY_FILM_LOOK_OPACITY = "film_look_opacity"
        private const val KEY_SUBJECT_RELIGHT = "subject_relight"
        private const val KEY_DEHAZE = "dehaze"
        private const val KEY_HSL_MIXER = "hsl_mixer"
        private const val KEY_COLOR_GRADING = "color_grading"
        private const val KEY_TONE_CURVE = "tone_curve"
        private const val KEY_SPOT_HEALS = "spot_heals"
        private const val KEY_SKY_ENHANCER = "sky_enhancer"
        private const val KEY_GOBO_LIGHT = "gobo_light"
        private const val KEY_LINEAR_MASK_ENABLED = "linear_mask_enabled"
        private const val KEY_LINEAR_MASK_SX = "linear_mask_sx"
        private const val KEY_LINEAR_MASK_SY = "linear_mask_sy"
        private const val KEY_LINEAR_MASK_EX = "linear_mask_ex"
        private const val KEY_LINEAR_MASK_EY = "linear_mask_ey"
        private const val KEY_LINEAR_MASK_EXP = "linear_mask_exp"
        private const val KEY_LINEAR_MASK_CON = "linear_mask_con"
        private const val KEY_LINEAR_MASK_TEMP = "linear_mask_temp"
        private const val KEY_LINEAR_MASK_SAT = "linear_mask_sat"
        private const val KEY_RADIAL_MASK_ENABLED = "radial_mask_enabled"
        private const val KEY_RADIAL_MASK_CX = "radial_mask_cx"
        private const val KEY_RADIAL_MASK_CY = "radial_mask_cy"
        private const val KEY_RADIAL_MASK_RX = "radial_mask_rx"
        private const val KEY_RADIAL_MASK_RY = "radial_mask_ry"
        private const val KEY_RADIAL_MASK_ROTATION = "radial_mask_rotation"
        private const val KEY_RADIAL_MASK_FEATHER = "radial_mask_feather"
        private const val KEY_RADIAL_MASK_INVERT = "radial_mask_invert"
        private const val KEY_RADIAL_MASK_EXP = "radial_mask_exp"
        private const val KEY_RADIAL_MASK_CON = "radial_mask_con"
        private const val KEY_RADIAL_MASK_TEMP = "radial_mask_temp"
        private const val KEY_RADIAL_MASK_SAT = "radial_mask_sat"
        private const val KEY_HAS_ENHANCED = "has_enhanced"
        const val DEFAULT_EFFECT_STRENGTH = 0.72f
        const val DEFAULT_STRAIGHTEN_DEGREES = 0f
        const val DEFAULT_SKIN_SMOOTH_LEVEL = 0.15f
        const val DEFAULT_PORTRAIT_LENS_MM = 24f
        const val MAX_PORTRAIT_LENS_MM = 85f
        const val DEFAULT_PORTRAIT_BOKEH_LEVEL = 0f
        const val DEFAULT_PORTRAIT_EYE_POLISH_LEVEL = 0f
        const val DEFAULT_DODGE_BURN_LEVEL = 0f
        const val DEFAULT_DESHINE_LEVEL = 0f
        const val DEFAULT_LIPS_TEETH_LEVEL = 0f
        const val DEFAULT_NEURAL_HDR_LEVEL = 0.55f
        const val DEFAULT_TEMPERATURE = 0f
        const val DEFAULT_TINT = 0f
        const val DEFAULT_SATURATION = 0f
        const val DEFAULT_SHARPNESS = 0f
        const val DEFAULT_EXPOSURE = 0f
        const val DEFAULT_BRIGHTNESS = 0f
        const val DEFAULT_CONTRAST = 0f
        const val DEFAULT_HIGHLIGHTS = 0f
        const val DEFAULT_SHADOWS = 0f
        const val DEFAULT_BLACKS = 0f
        const val DEFAULT_CLARITY = 0f
        const val DEFAULT_VIGNETTE = 0f
        const val DEFAULT_FILM_GRAIN = 0f
        const val DEFAULT_HALATION = 0f
        const val DEFAULT_FILM_LOOK_OPACITY = 1f
        const val DEFAULT_SUBJECT_RELIGHT = 0f
        const val DEFAULT_DEHAZE = 0f
    }
}
