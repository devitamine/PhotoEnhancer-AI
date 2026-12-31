package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Details
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LensBlur
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.EnhancerUiState
import com.example.data.ColorGradingZone
import com.example.data.ColorWheelShift
import com.example.data.GoboLightState
import com.example.data.GoboParam
import com.example.data.GoboPattern
import com.example.data.GoboScope
import com.example.data.GoboTone
import com.example.data.HslChannel
import com.example.data.HslChannelAdjust
import com.example.data.HslComponent
import com.example.data.PortraitStyle
import com.example.data.SkyEnhancerState
import com.example.data.SkyMood
import com.example.data.SkyParam
import com.example.data.ToneCurveChannel
import com.example.data.ToneCurveState
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class FineTuneGroup(
    val labelEn: String,
    val labelPl: String,
    val icon: ImageVector,
) {
    PORTRAIT("Portrait", "Portret", Icons.Rounded.Portrait),
    LIGHT("Light", "Światło", Icons.Rounded.Brightness6),
    COLOR("Color", "Kolor", Icons.Rounded.Palette),
    DETAIL("Detail", "Detale", Icons.Rounded.Details),
    ;
    val label: String get() = tr(labelEn, labelPl)
}

private enum class FineTuneTool(
    val group: FineTuneGroup,
    val shortLabelEn: String,
    val shortLabelPl: String,
    val fullLabelEn: String,
    val fullLabelPl: String,
    val icon: ImageVector,
) {
    PORTRAIT_STYLE(FineTuneGroup.PORTRAIT, "Style", "Styl", "Portrait Style", "Styl portretu", Icons.Rounded.Portrait),
    SKIN(FineTuneGroup.PORTRAIT, "Skin", "Skóra", "Skin Smoothing", "Wygładzanie skóry", Icons.Rounded.Face),
    DODGE_BURN(FineTuneGroup.PORTRAIT, "3D Sculpt", "Rzeźba 3D", "3D Dodge & Burn", "Rzeźbienie 3D (D&B)", Icons.Rounded.Contrast),
    DESHINE(FineTuneGroup.PORTRAIT, "Matte", "Mat", "De-Shine Matte", "Redukcja błysku", Icons.Rounded.AutoFixHigh),
    PORTRAIT_EYE(FineTuneGroup.PORTRAIT, "Eyes", "Oczy", "Eye Brighten", "Rozjaśnienie oczu", Icons.Rounded.Visibility),
    LIPS_TEETH(FineTuneGroup.PORTRAIT, "Lips/Teeth", "Usta/Zęby", "Lips & Teeth", "Usta i zęby", Icons.Rounded.AutoAwesome),
    PORTRAIT_BOKEH(FineTuneGroup.PORTRAIT, "Bokeh", "Bokeh", "Background Bokeh (f/1.4)", "Rozmycie tła (f/1.4)", Icons.Rounded.BlurOn),
    PORTRAIT_LENS(FineTuneGroup.PORTRAIT, "Lens", "Obiektyw", "Focal Length (24–85 mm)", "Ogniskowa (24–85 mm)", Icons.Rounded.Camera),

    MIX(FineTuneGroup.LIGHT, "Strength", "Moc", "Enhancement Strength", "Siła ulepszenia", Icons.Rounded.Tune),
    NEURAL_HDR(FineTuneGroup.LIGHT, "Neural HDR", "Neural HDR", "Neural HDR (Zero-DCE)", "Neural HDR (Zero-DCE)", Icons.Rounded.HdrOn),
    EXPOSURE(FineTuneGroup.LIGHT, "Exposure", "Ekspoz.", "Exposure (EV)", "Ekspozycja (EV)", Icons.Rounded.Exposure),
    BRIGHTNESS(FineTuneGroup.LIGHT, "Brightness", "Jasność", "Brightness", "Jasność", Icons.Rounded.LightMode),
    CONTRAST(FineTuneGroup.LIGHT, "Contrast", "Kontrast", "Contrast", "Kontrast", Icons.Rounded.Contrast),
    RELIGHT(FineTuneGroup.LIGHT, "Relight", "Doświetl.", "Subject Relight", "Doświetlenie motywu", Icons.Rounded.WbSunny),
    GOBO(FineTuneGroup.LIGHT, "Gobo", "Gobo", "Window Light (Gobo)", "Światło Gobo", Icons.Rounded.WbTwilight),
    HIGHLIGHTS(FineTuneGroup.LIGHT, "Highlights", "Światła", "Highlights", "Jasne partie", Icons.Rounded.WbTwilight),
    SHADOWS(FineTuneGroup.LIGHT, "Shadows", "Cienie", "Shadows", "Cienie", Icons.Rounded.Brightness6),
    BLACKS(FineTuneGroup.LIGHT, "Blacks", "Czerń", "Black Level", "Poziom czerni", Icons.Rounded.Contrast),
    LOCAL_MASK(FineTuneGroup.LIGHT, "Masks", "Maski", "Linear & Radial Masks", "Maski liniowe i radialne", Icons.Rounded.Gradient),

    TEMP(FineTuneGroup.COLOR, "Temp", "Temp.", "Color Temperature", "Temperatura barwowa", Icons.Rounded.Thermostat),
    TINT(FineTuneGroup.COLOR, "Tint", "Odcień", "Tint (Green ↔ Magenta)", "Odcień (Zieleń ↔ Magenta)", Icons.Rounded.Tonality),
    SAT(FineTuneGroup.COLOR, "Saturation", "Nasyc.", "Color Saturation", "Nasycenie kolorów", Icons.Rounded.Palette),
    HSL(FineTuneGroup.COLOR, "HSL", "HSL", "HSL Color Mixer", "Mikser kolorów HSL", Icons.Rounded.Tune),
    GRADING(FineTuneGroup.COLOR, "Grading", "Grading", "Color Grading (3-Way)", "Gradacja kolorów (3-way)", Icons.Rounded.LensBlur),
    CURVES(FineTuneGroup.COLOR, "Curves", "Krzywe", "RGB Tone Curve", "Krzywa tonalna RGB", Icons.Rounded.ShowChart),

    CLARITY(FineTuneGroup.DETAIL, "Clarity", "Przejrz.", "Micro-Contrast", "Mikrokontrast", Icons.Rounded.AutoFixHigh),
    DEHAZE(FineTuneGroup.DETAIL, "Dehaze", "Usuń mgłę", "Haze Removal", "Usuwanie zamglenia", Icons.Rounded.Landscape),
    SKY(FineTuneGroup.DETAIL, "Sky", "Niebo", "Sky & Clouds", "Niebo i chmury", Icons.Rounded.WbTwilight),
    SHARP(FineTuneGroup.DETAIL, "Sharpness", "Ostrość", "Detail Sharpness", "Ostrość detali", Icons.Rounded.Details),
    SPOT_HEAL(FineTuneGroup.DETAIL, "Heal", "Retusz", "Spot Healing Brush", "Pędzel korygujący", Icons.Rounded.Healing),
    VIGNETTE(FineTuneGroup.DETAIL, "Vignette", "Winieta", "Optical Vignette", "Winieta optyczna", Icons.Rounded.LensBlur),
    GRAIN(FineTuneGroup.DETAIL, "Grain", "Ziarno", "Analog Film Grain", "Ziarno filmowe", Icons.Rounded.Grain),
    HALATION(FineTuneGroup.DETAIL, "Halation", "Halacja", "Film Halation Glow", "Poświata filmowa (Halacja)", Icons.Rounded.WbSunny),
    ;
    val shortLabel: String get() = tr(shortLabelEn, shortLabelPl)
    val fullLabel: String get() = tr(fullLabelEn, fullLabelPl)
}

@Composable
fun FineTuneDrawer(
    uiState: EnhancerUiState,
    enabled: Boolean,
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
    onSkyEnhancerChange: (SkyEnhancerState, Boolean) -> Unit = { _, _ -> },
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
    onToneCurveChange: (ToneCurveState, Boolean) -> Unit = { _, _ -> },
    onResetToneCurveChannel: (ToneCurveChannel) -> Unit = {},
    onResetToneCurve: () -> Unit = {},
    onOpenMaskMode: () -> Unit,
    onOpenSpotHealMode: () -> Unit = {},
    onOpenToneCurveMode: () -> Unit = {},
    onStartWbEyedropper: () -> Unit,
    onSharpnessChange: (Float) -> Unit,
    onVignetteChange: (Float) -> Unit,
    onFilmGrainChange: (Float) -> Unit,
    onHalationChange: (Float) -> Unit,
    onPortraitStyleSelect: (PortraitStyle) -> Unit,
    onResetEffectStrength: () -> Unit,
    onResetNeuralHdr: () -> Unit,
    onResetSkinSmooth: () -> Unit,
    onResetDodgeBurn: () -> Unit,
    onResetDeShine: () -> Unit,
    onResetPortraitEyePolish: () -> Unit,
    onResetLipsTeeth: () -> Unit,
    onResetPortraitBokeh: () -> Unit,
    onResetPortraitLens: () -> Unit,
    onResetPortraitStyle: () -> Unit,
    onResetSubjectRelight: () -> Unit,
    onResetExposure: () -> Unit,
    onResetBrightness: () -> Unit,
    onResetContrast: () -> Unit,
    onResetHighlights: () -> Unit,
    onResetShadows: () -> Unit,
    onResetBlacks: () -> Unit,
    onResetClarity: () -> Unit,
    onResetDehaze: () -> Unit,
    onResetSkyEnhancer: () -> Unit = {},
    onResetGoboLight: () -> Unit = {},
    onResetTemperature: () -> Unit,
    onResetTint: () -> Unit,
    onResetSaturation: () -> Unit,
    onResetSharpness: () -> Unit,
    onResetVignette: () -> Unit,
    onResetFilmGrain: () -> Unit,
    onResetHalation: () -> Unit,
    onResetAll: () -> Unit,
    onAdjustmentFinished: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val showPortraitGroup = uiState.isPortraitContext
    var selectedGroup by rememberSaveable {
        mutableStateOf(if (showPortraitGroup) FineTuneGroup.PORTRAIT else FineTuneGroup.LIGHT)
    }
    var selectedTool by rememberSaveable {
        mutableStateOf(if (showPortraitGroup) FineTuneTool.PORTRAIT_STYLE else FineTuneTool.MIX)
    }
    var selectedHslChannel by rememberSaveable { mutableStateOf(HslChannel.RED) }
    var selectedHslComponent by rememberSaveable { mutableStateOf(HslComponent.SATURATION) }
    var selectedSkyParam by rememberSaveable { mutableStateOf(SkyParam.INTENSITY) }
    var showSkyMoodPicker by rememberSaveable { mutableStateOf(false) }
    var selectedGoboParam by rememberSaveable { mutableStateOf(GoboParam.INTENSITY) }
    var showGoboPatternPicker by rememberSaveable { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }

    val isSkyGuideToolActive = selectedTool == FineTuneTool.SKY && uiState.skyEnhancer.mood != SkyMood.OFF
    LaunchedEffect(isSkyGuideToolActive) {
        onSkyToolActiveChange(isSkyGuideToolActive)
    }
    DisposableEffect(Unit) {
        onDispose { onSkyToolActiveChange(false) }
    }

    val drawerAlpha by animateFloatAsState(
        targetValue = when {
            isScrubbing && (selectedTool == FineTuneTool.SKY || selectedTool == FineTuneTool.GOBO) -> 0.38f
            isScrubbing -> 0.56f
            else -> 0.92f
        },
        label = "fine_tune_drawer_alpha",
    )

    LaunchedEffect(showPortraitGroup) {
        if (!showPortraitGroup && selectedGroup == FineTuneGroup.PORTRAIT) {
            selectedGroup = FineTuneGroup.LIGHT
            selectedTool = FineTuneTool.MIX
        }
    }

    val visibleGroups = remember(showPortraitGroup) {
        if (showPortraitGroup) {
            FineTuneGroup.entries
        } else {
            FineTuneGroup.entries.filter { it != FineTuneGroup.PORTRAIT }
        }
    }

    val groupTools = remember(selectedGroup) {
        FineTuneTool.entries.filter { it.group == selectedGroup }
    }

    LaunchedEffect(selectedGroup) {
        if (selectedTool.group != selectedGroup) {
            selectedTool = groupTools.first()
        }
    }

    val skinTag = when {
        uiState.skinSmoothLevel <= 0.05f -> "Natural pores"
        uiState.skinSmoothLevel <= 0.25f -> "Natural"
        uiState.skinSmoothLevel <= 0.60f -> "Soft"
        else -> "Studio"
    }

    val signedPctLabel: (Float) -> String = { v ->
        val pct = (v * 100).roundToInt()
        if (pct > 0) "+$pct" else "$pct"
    }

    val signedEvLabel: (Float) -> String = { v ->
        val ev = v * 2.0f
        if (abs(ev) < 0.01f) {
            "0.00 EV"
        } else {
            val formatted = String.format(java.util.Locale.US, "%+.2f EV", ev)
            formatted
        }
    }

    val activeValue: Float
    val activeRange: ClosedFloatingPointRange<Float>
    val activeValueLabel: String
    val activeIsModified: Boolean
    val activeAccentColor: Color
    val activeResetDescription: String
    val activeResetTestTag: String
    val activeSliderTestTag: String
    val onActiveChange: (Float) -> Unit
    val onActiveReset: () -> Unit

    when (selectedTool) {
        FineTuneTool.MIX -> {
            activeValue = uiState.effectStrength
            activeRange = 0f..1f
            activeValueLabel = "${(uiState.effectStrength * 100).roundToInt()}%"
            activeIsModified = uiState.isEffectStrengthModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset enhancement strength"
            activeResetTestTag = "reset_effect_strength_button"
            activeSliderTestTag = "effect_strength_slider"
            onActiveChange = onEffectStrengthChange
            onActiveReset = onResetEffectStrength
        }
        FineTuneTool.NEURAL_HDR -> {
            val hdrPct = (uiState.neuralHdrLevel * 100).roundToInt()
            activeValue = uiState.neuralHdrLevel
            activeRange = 0f..1f
            activeValueLabel = when {
                uiState.isNeuralHdrAuto -> "Auto"
                hdrPct <= 1 -> "0% • Off"
                else -> "$hdrPct% • Neural"
            }
            activeIsModified = uiState.isNeuralHdrModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset Neural HDR to Auto"
            activeResetTestTag = "reset_neural_hdr_button"
            activeSliderTestTag = "neural_hdr_slider"
            onActiveChange = onNeuralHdrChange
            onActiveReset = onResetNeuralHdr
        }
        FineTuneTool.PORTRAIT_STYLE -> {
            activeValue = 0f
            activeRange = 0f..1f
            activeValueLabel = uiState.portraitStyle.localizedLabel()
            activeIsModified = uiState.portraitStyle != PortraitStyle.NATURAL
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = tr("Reset portrait style", "Resetuj styl portretu")
            activeResetTestTag = "reset_portrait_style_button"
            activeSliderTestTag = "drawer_portrait_style_strip"
            onActiveChange = {}
            onActiveReset = onResetPortraitStyle
        }
        FineTuneTool.SKIN -> {
            activeValue = uiState.skinSmoothLevel
            activeRange = 0f..1f
            activeValueLabel = "${(uiState.skinSmoothLevel * 100).roundToInt()}% • $skinTag"
            activeIsModified = uiState.isSkinSmoothModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset skin smoothing"
            activeResetTestTag = "reset_skin_smooth_button"
            activeSliderTestTag = "skin_smooth_slider"
            onActiveChange = onSkinSmoothChange
            onActiveReset = onResetSkinSmooth
        }
        FineTuneTool.DODGE_BURN -> {
            val pct = (uiState.dodgeBurnLevel * 100).roundToInt()
            activeValue = uiState.dodgeBurnLevel
            activeRange = 0f..1f
            activeValueLabel = if (pct <= 2) "Off" else "$pct% • Sculpt"
            activeIsModified = uiState.isDodgeBurnModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset 3D dodge & burn"
            activeResetTestTag = "reset_dodge_burn_button"
            activeSliderTestTag = "dodge_burn_slider"
            onActiveChange = onDodgeBurnChange
            onActiveReset = onResetDodgeBurn
        }
        FineTuneTool.DESHINE -> {
            val pct = (uiState.deShineLevel * 100).roundToInt()
            activeValue = uiState.deShineLevel
            activeRange = 0f..1f
            activeValueLabel = if (pct <= 2) "Off" else "$pct% • Matte"
            activeIsModified = uiState.isDeShineModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset de-shine"
            activeResetTestTag = "reset_deshine_button"
            activeSliderTestTag = "deshine_slider"
            onActiveChange = onDeShineChange
            onActiveReset = onResetDeShine
        }
        FineTuneTool.PORTRAIT_EYE -> {
            val pct = (uiState.portraitEyePolishLevel * 100).roundToInt()
            val eyeTag = when {
                pct <= 2 -> "Off"
                pct < 35 -> "Fresh"
                pct < 70 -> "Bright"
                else -> "Studio"
            }
            activeValue = uiState.portraitEyePolishLevel
            activeRange = 0f..1f
            activeValueLabel = if (pct <= 2) "Off" else "$pct% • $eyeTag"
            activeIsModified = uiState.isPortraitEyePolishModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset eye brighten"
            activeResetTestTag = "reset_portrait_eye_button"
            activeSliderTestTag = "portrait_eye_slider"
            onActiveChange = onPortraitEyePolishChange
            onActiveReset = onResetPortraitEyePolish
        }
        FineTuneTool.LIPS_TEETH -> {
            val pct = (uiState.lipsTeethLevel * 100).roundToInt()
            activeValue = uiState.lipsTeethLevel
            activeRange = 0f..1f
            activeValueLabel = if (pct <= 2) "Off" else "$pct% • Bright"
            activeIsModified = uiState.isLipsTeethModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset lips & teeth"
            activeResetTestTag = "reset_lips_teeth_button"
            activeSliderTestTag = "lips_teeth_slider"
            onActiveChange = onLipsTeethChange
            onActiveReset = onResetLipsTeeth
        }
        FineTuneTool.PORTRAIT_BOKEH -> {
            val bokeh = uiState.portraitBokehLevel
            val bokehTag = when {
                bokeh <= 0.02f -> "Off"
                bokeh < 0.22f -> "f/5.6 • Subtle"
                bokeh < 0.42f -> "f/4.0 • Soft"
                bokeh < 0.65f -> "f/2.8 • Smooth"
                bokeh < 0.85f -> "f/2.0 • Creamy"
                else -> "f/1.4 • Studio"
            }
            activeValue = bokeh
            activeRange = 0f..1f
            activeValueLabel = bokehTag
            activeIsModified = uiState.isPortraitBokehModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset background bokeh"
            activeResetTestTag = "reset_portrait_bokeh_button"
            activeSliderTestTag = "portrait_bokeh_slider"
            onActiveChange = onPortraitBokehChange
            onActiveReset = onResetPortraitBokeh
        }
        FineTuneTool.PORTRAIT_LENS -> {
            val mm = uiState.portraitLensMm.roundToInt().coerceIn(24, 85)
            val lensTag = when {
                mm <= 25 -> "Wide (Off)"
                mm < 45 -> "Natural"
                mm < 68 -> "Portrait"
                else -> "Tele"
            }
            activeValue = uiState.portraitLensMm
            activeRange = 24f..85f
            activeValueLabel = "${mm} mm • $lensTag"
            activeIsModified = uiState.isPortraitLensModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset lens focal length"
            activeResetTestTag = "reset_portrait_lens_button"
            activeSliderTestTag = "portrait_lens_slider"
            onActiveChange = onPortraitLensChange
            onActiveReset = onResetPortraitLens
        }
        FineTuneTool.RELIGHT -> {
            val pct = (uiState.subjectRelight * 100).roundToInt()
            activeValue = uiState.subjectRelight
            activeRange = -1f..1f
            activeValueLabel = when {
                pct > 2 -> "+$pct Studio"
                pct < -2 -> "$pct Low-Key"
                else -> "0 Off"
            }
            activeIsModified = uiState.isSubjectRelightModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset subject relight"
            activeResetTestTag = "reset_subject_relight_button"
            activeSliderTestTag = "subject_relight_slider"
            onActiveChange = onSubjectRelightChange
            onActiveReset = onResetSubjectRelight
        }
        FineTuneTool.EXPOSURE -> {
            activeValue = uiState.exposure
            activeRange = -1f..1f
            activeValueLabel = signedEvLabel(uiState.exposure)
            activeIsModified = uiState.isExposureModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = tr("Reset exposure", "Resetuj ekspozycję")
            activeResetTestTag = "reset_exposure_button"
            activeSliderTestTag = "exposure_slider"
            onActiveChange = onExposureChange
            onActiveReset = onResetExposure
        }
        FineTuneTool.BRIGHTNESS -> {
            activeValue = uiState.brightness
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.brightness)
            activeIsModified = uiState.isBrightnessModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = tr("Reset brightness", "Resetuj jasność")
            activeResetTestTag = "reset_brightness_button"
            activeSliderTestTag = "brightness_slider"
            onActiveChange = onBrightnessChange
            onActiveReset = onResetBrightness
        }
        FineTuneTool.CONTRAST -> {
            activeValue = uiState.contrast
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.contrast)
            activeIsModified = uiState.isContrastModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = tr("Reset contrast", "Resetuj kontrast")
            activeResetTestTag = "reset_contrast_button"
            activeSliderTestTag = "contrast_slider"
            onActiveChange = onContrastChange
            onActiveReset = onResetContrast
        }
        FineTuneTool.HIGHLIGHTS -> {
            activeValue = uiState.highlights
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.highlights)
            activeIsModified = uiState.isHighlightsModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset highlights"
            activeResetTestTag = "reset_highlights_button"
            activeSliderTestTag = "highlights_slider"
            onActiveChange = onHighlightsChange
            onActiveReset = onResetHighlights
        }
        FineTuneTool.SHADOWS -> {
            activeValue = uiState.shadows
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.shadows)
            activeIsModified = uiState.isShadowsModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset shadows"
            activeResetTestTag = "reset_shadows_button"
            activeSliderTestTag = "shadows_slider"
            onActiveChange = onShadowsChange
            onActiveReset = onResetShadows
        }
        FineTuneTool.BLACKS -> {
            activeValue = uiState.blacks
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.blacks)
            activeIsModified = uiState.isBlacksModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset blacks"
            activeResetTestTag = "reset_blacks_button"
            activeSliderTestTag = "blacks_slider"
            onActiveChange = onBlacksChange
            onActiveReset = onResetBlacks
        }
        FineTuneTool.LOCAL_MASK -> {
            activeValue = 0f
            activeRange = 0f..1f
            activeValueLabel = if (uiState.isLocalMaskModified) "Active" else "Open"
            activeIsModified = uiState.isLocalMaskModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Open mask editor"
            activeResetTestTag = "open_local_mask_button"
            activeSliderTestTag = "local_mask_shortcut"
            onActiveChange = {}
            onActiveReset = {}
        }
        FineTuneTool.CLARITY -> {
            activeValue = uiState.clarity
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.clarity)
            activeIsModified = uiState.isClarityModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset clarity"
            activeResetTestTag = "reset_clarity_button"
            activeSliderTestTag = "clarity_slider"
            onActiveChange = onClarityChange
            onActiveReset = onResetClarity
        }
        FineTuneTool.DEHAZE -> {
            val pct = (uiState.dehaze * 100).roundToInt()
            activeValue = uiState.dehaze
            activeRange = 0f..1f
            activeValueLabel = if (pct <= 1) "Off" else "$pct% • Clear"
            activeIsModified = uiState.isDehazeModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset dehaze"
            activeResetTestTag = "reset_dehaze_button"
            activeSliderTestTag = "dehaze_slider"
            onActiveChange = onDehazeChange
            onActiveReset = onResetDehaze
        }
        FineTuneTool.SKY -> {
            val sky = uiState.skyEnhancer
            val paramVal = sky.getParam(selectedSkyParam)
            activeValue = paramVal
            activeRange = if (selectedSkyParam == SkyParam.HORIZON) 0.15f..0.92f else 0f..1f
            activeValueLabel = if (sky.mood == SkyMood.OFF) {
                "Off"
            } else {
                "${(paramVal * 100f).roundToInt()}%"
            }
            activeIsModified = sky.mood != SkyMood.OFF
            activeAccentColor = if (sky.mood == SkyMood.OFF) {
                MaterialTheme.colorScheme.primary
            } else {
                Color(sky.mood.swatchStartArgb)
            }
            activeResetDescription = "Reset sky enhancer"
            activeResetTestTag = "reset_sky_button"
            activeSliderTestTag = "sky_param_slider"
            onActiveChange = { v ->
                onSkyEnhancerChange(sky.withParam(selectedSkyParam, v), false)
            }
            onActiveReset = onResetSkyEnhancer
        }
        FineTuneTool.GOBO -> {
            val gobo = uiState.goboLight
            val paramVal = gobo.getParam(selectedGoboParam)
            activeValue = paramVal
            activeRange = gobo.paramRange(selectedGoboParam)
            activeValueLabel = if (gobo.pattern == GoboPattern.OFF) {
                tr("Off", "Wył.")
            } else {
                gobo.formatParamValue(selectedGoboParam)
            }
            activeIsModified = gobo.pattern != GoboPattern.OFF
            activeAccentColor = if (gobo.pattern == GoboPattern.OFF) {
                MaterialTheme.colorScheme.tertiary
            } else {
                Color(gobo.tone.swatchArgb)
            }
            activeResetDescription = tr("Reset Gobo light", "Resetuj światło Gobo")
            activeResetTestTag = "reset_gobo_button"
            activeSliderTestTag = "gobo_param_slider"
            onActiveChange = { v ->
                val snapped = if ((selectedGoboParam == GoboParam.SHIFT_X || selectedGoboParam == GoboParam.SHIFT_Y) && abs(v) < 0.04f) {
                    0f
                } else if (selectedGoboParam == GoboParam.ANGLE && abs(v) < 2f) {
                    0f
                } else {
                    v
                }
                onGoboLightChange(gobo.withParam(selectedGoboParam, snapped), false)
            }
            onActiveReset = onResetGoboLight
        }
        FineTuneTool.TEMP -> {
            val pct = (uiState.temperature * 100).roundToInt()
            activeValue = uiState.temperature
            activeRange = -1f..1f
            activeValueLabel = when {
                pct > 2 -> "+$pct Warm"
                pct < -2 -> "$pct Cool"
                else -> "0 Neutral"
            }
            activeIsModified = uiState.isTemperatureModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset color temperature"
            activeResetTestTag = "reset_temperature_button"
            activeSliderTestTag = "temperature_slider"
            onActiveChange = onTemperatureChange
            onActiveReset = onResetTemperature
        }
        FineTuneTool.TINT -> {
            val pct = (uiState.tint * 100).roundToInt()
            activeValue = uiState.tint
            activeRange = -1f..1f
            activeValueLabel = when {
                pct > 2 -> "+$pct Magenta"
                pct < -2 -> "$pct Green"
                else -> "0 Neutral"
            }
            activeIsModified = uiState.isTintModified
            activeAccentColor = if (pct > 2) {
                Color(0xFFE573D1)
            } else if (pct < -2) {
                Color(0xFF66D19E)
            } else {
                MaterialTheme.colorScheme.tertiary
            }
            activeResetDescription = "Reset tint"
            activeResetTestTag = "reset_tint_button"
            activeSliderTestTag = "tint_slider"
            onActiveChange = onTintChange
            onActiveReset = onResetTint
        }
        FineTuneTool.SAT -> {
            activeValue = uiState.saturation
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.saturation)
            activeIsModified = uiState.isSaturationModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset saturation"
            activeResetTestTag = "reset_saturation_button"
            activeSliderTestTag = "saturation_slider"
            onActiveChange = onSaturationChange
            onActiveReset = onResetSaturation
        }
        FineTuneTool.HSL -> {
            val adj = uiState.hslMixer[selectedHslChannel]
            val compVal = when (selectedHslComponent) {
                HslComponent.HUE -> adj.hue
                HslComponent.SATURATION -> adj.saturation
                HslComponent.LUMINANCE -> adj.luminance
            }
            activeValue = compVal
            activeRange = -1f..1f
            activeValueLabel = "${selectedHslChannel.localizedFullLabel()}: ${signedPctLabel(compVal)}"
            activeIsModified = adj.isModified || uiState.isHslModified
            activeAccentColor = selectedHslChannel.swatchColor
            activeResetDescription = tr(
                en = "Reset ${selectedHslChannel.localizedFullLabel()} channel or entire HSL mixer",
                pl = "Resetuj kanał ${selectedHslChannel.localizedFullLabel()} lub cały mikser HSL",
            )
            activeResetTestTag = "reset_hsl_button"
            activeSliderTestTag = "hsl_slider"
            onActiveChange = { v ->
                val updated = when (selectedHslComponent) {
                    HslComponent.HUE -> adj.copy(hue = v)
                    HslComponent.SATURATION -> adj.copy(saturation = v)
                    HslComponent.LUMINANCE -> adj.copy(luminance = v)
                }
                onHslChannelAdjust(selectedHslChannel, updated)
            }
            onActiveReset = {
                if (adj.isModified) {
                    onResetHslChannel(selectedHslChannel)
                } else {
                    onResetHslMixer()
                }
            }
        }
        FineTuneTool.SHARP -> {
            activeValue = uiState.sharpness
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.sharpness)
            activeIsModified = uiState.isSharpnessModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset sharpness"
            activeResetTestTag = "reset_sharpness_button"
            activeSliderTestTag = "sharpness_slider"
            onActiveChange = onSharpnessChange
            onActiveReset = onResetSharpness
        }
        FineTuneTool.VIGNETTE -> {
            activeValue = uiState.vignette
            activeRange = -1f..1f
            activeValueLabel = signedPctLabel(uiState.vignette)
            activeIsModified = uiState.isVignetteModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset vignette"
            activeResetTestTag = "reset_vignette_button"
            activeSliderTestTag = "vignette_slider"
            onActiveChange = onVignetteChange
            onActiveReset = onResetVignette
        }
        FineTuneTool.GRAIN -> {
            activeValue = uiState.filmGrain
            activeRange = 0f..1f
            activeValueLabel = "${(uiState.filmGrain * 100).roundToInt()}%"
            activeIsModified = uiState.isFilmGrainModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset film grain"
            activeResetTestTag = "reset_film_grain_button"
            activeSliderTestTag = "grain_slider"
            onActiveChange = onFilmGrainChange
            onActiveReset = onResetFilmGrain
        }
        FineTuneTool.HALATION -> {
            activeValue = uiState.halation
            activeRange = 0f..1f
            activeValueLabel = "${(uiState.halation * 100).roundToInt()}%"
            activeIsModified = uiState.isHalationModified
            activeAccentColor = Color(0xFFFF6D48)
            activeResetDescription = "Reset film halation glow"
            activeResetTestTag = "reset_halation_button"
            activeSliderTestTag = "halation_slider"
            onActiveChange = onHalationChange
            onActiveReset = onResetHalation
        }
        FineTuneTool.GRADING -> {
            activeValue = uiState.colorGrading.balance
            activeRange = -1f..1f
            activeValueLabel = if (uiState.isColorGradingModified) "Active" else "Neutral"
            activeIsModified = uiState.isColorGradingModified
            activeAccentColor = MaterialTheme.colorScheme.primary
            activeResetDescription = "Reset Color Grading"
            activeResetTestTag = "reset_color_grading_button"
            activeSliderTestTag = "color_grading_balance_slider"
            onActiveChange = onColorGradingBalanceChange
            onActiveReset = onResetColorGrading
        }
        FineTuneTool.CURVES -> {
            activeValue = 0f
            activeRange = 0f..1f
            activeValueLabel = if (uiState.isToneCurveModified) uiState.toneCurve.activeChannelsLabel() else "Linear"
            activeIsModified = uiState.isToneCurveModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Reset Tone Curve"
            activeResetTestTag = "reset_tone_curve_button"
            activeSliderTestTag = "tone_curve_shortcut"
            onActiveChange = {}
            onActiveReset = onResetToneCurve
        }
        FineTuneTool.SPOT_HEAL -> {
            activeValue = 0f
            activeRange = 0f..1f
            val count = uiState.spotHeals.size
            activeValueLabel = if (count > 0) "$count spots" else "Open"
            activeIsModified = uiState.isSpotHealModified
            activeAccentColor = MaterialTheme.colorScheme.tertiary
            activeResetDescription = "Open spot healing brush"
            activeResetTestTag = "open_spot_heal_button"
            activeSliderTestTag = "spot_heal_shortcut"
            onActiveChange = {}
            onActiveReset = {}
        }
    }

    val isBipolarRange = activeRange.start < 0f && activeRange.endInclusive > 0f
    val handleSliderChange: (Float) -> Unit = { raw ->
        isScrubbing = true
        val snapped = if (isBipolarRange && abs(raw) < 0.028f) 0f else raw
        if (isBipolarRange && snapped == 0f && activeValue != 0f) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onActiveChange(snapped)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF121215).copy(alpha = drawerAlpha),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .testTag("fine_tune_drawer"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Category Tabs + Reset All button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                visibleGroups.forEach { group ->
                    val isGroupSelected = selectedGroup == group
                    val isGroupModified = when (group) {
                        FineTuneGroup.PORTRAIT ->
                            uiState.portraitStyle != PortraitStyle.NATURAL ||
                                uiState.isSkinSmoothModified ||
                                uiState.isDodgeBurnModified ||
                                uiState.isDeShineModified ||
                                uiState.isPortraitEyePolishModified ||
                                uiState.isLipsTeethModified ||
                                uiState.isPortraitBokehModified ||
                                uiState.isPortraitLensModified
                        FineTuneGroup.LIGHT ->
                            uiState.isEffectStrengthModified || uiState.isNeuralHdrModified ||
                                uiState.isSubjectRelightModified ||
                                uiState.isGoboLightModified ||
                                uiState.isHighlightsModified || uiState.isShadowsModified ||
                                uiState.isBlacksModified || uiState.isLocalMaskModified
                        FineTuneGroup.COLOR ->
                            uiState.isTemperatureModified || uiState.isTintModified ||
                                uiState.isSaturationModified || uiState.isHslModified ||
                                uiState.isColorGradingModified || uiState.isToneCurveModified
                        FineTuneGroup.DETAIL ->
                            uiState.isClarityModified || uiState.isDehazeModified ||
                                uiState.isSkyEnhancerModified ||
                                uiState.isSharpnessModified || uiState.isSpotHealModified ||
                                uiState.isVignetteModified || uiState.isFilmGrainModified ||
                                uiState.isHalationModified
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isGroupSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color(0xFF1A1A20)
                                }
                            )
                            .border(
                                1.dp,
                                if (isGroupSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.10f)
                                },
                                RoundedCornerShape(10.dp),
                            )
                            .clickable(
                                enabled = enabled,
                                role = Role.Tab,
                                onClick = {
                                    selectedGroup = group
                                    selectedTool = FineTuneTool.entries.first { it.group == group }
                                },
                            )
                            .padding(horizontal = 6.dp)
                            .testTag("fine_tune_group_${group.name.lowercase()}"),
                    ) {
                        Icon(
                            imageVector = group.icon,
                            contentDescription = group.label,
                            tint = if (isGroupSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                Color.White.copy(alpha = 0.78f)
                            },
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isGroupSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isGroupSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                Color.White.copy(alpha = 0.88f)
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isGroupModified && !isGroupSelected) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                            )
                        }
                    }
                }

                if (uiState.hasFineTuneModifications) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onResetAll,
                            )
                            .testTag("reset_fine_tune_all_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E1E24))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = tr("Reset all sliders", "Resetuj wszystkie suwaki"),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }

            // Row 2: Sub-tool Chips inside selected group
            val needsHorizontalScroll = groupTools.size > 4
            Row(
                modifier = if (needsHorizontalScroll) {
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxWidth()
                },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                groupTools.forEach { tool ->
                    val isSelected = selectedTool == tool
                    val isModified = when (tool) {
                        FineTuneTool.MIX -> uiState.isEffectStrengthModified
                        FineTuneTool.NEURAL_HDR -> uiState.isNeuralHdrModified
                        FineTuneTool.RELIGHT -> uiState.isSubjectRelightModified
                        FineTuneTool.GOBO -> uiState.isGoboLightModified
                        FineTuneTool.PORTRAIT_STYLE -> uiState.portraitStyle != PortraitStyle.NATURAL
                        FineTuneTool.SKIN -> uiState.isSkinSmoothModified
                        FineTuneTool.DODGE_BURN -> uiState.isDodgeBurnModified
                        FineTuneTool.DESHINE -> uiState.isDeShineModified
                        FineTuneTool.PORTRAIT_EYE -> uiState.isPortraitEyePolishModified
                        FineTuneTool.LIPS_TEETH -> uiState.isLipsTeethModified
                        FineTuneTool.PORTRAIT_BOKEH -> uiState.isPortraitBokehModified
                        FineTuneTool.PORTRAIT_LENS -> uiState.isPortraitLensModified
                        FineTuneTool.EXPOSURE -> uiState.isExposureModified
                        FineTuneTool.BRIGHTNESS -> uiState.isBrightnessModified
                        FineTuneTool.CONTRAST -> uiState.isContrastModified
                        FineTuneTool.HIGHLIGHTS -> uiState.isHighlightsModified
                        FineTuneTool.SHADOWS -> uiState.isShadowsModified
                        FineTuneTool.BLACKS -> uiState.isBlacksModified
                        FineTuneTool.LOCAL_MASK -> uiState.isLocalMaskModified
                        FineTuneTool.CLARITY -> uiState.isClarityModified
                        FineTuneTool.DEHAZE -> uiState.isDehazeModified
                        FineTuneTool.SKY -> uiState.isSkyEnhancerModified
                        FineTuneTool.TEMP -> uiState.isTemperatureModified
                        FineTuneTool.TINT -> uiState.isTintModified
                        FineTuneTool.SAT -> uiState.isSaturationModified
                        FineTuneTool.HSL -> uiState.isHslModified
                        FineTuneTool.GRADING -> uiState.isColorGradingModified
                        FineTuneTool.CURVES -> uiState.isToneCurveModified
                        FineTuneTool.SHARP -> uiState.isSharpnessModified
                        FineTuneTool.SPOT_HEAL -> uiState.isSpotHealModified
                        FineTuneTool.VIGNETTE -> uiState.isVignetteModified
                        FineTuneTool.GRAIN -> uiState.isFilmGrainModified
                        FineTuneTool.HALATION -> uiState.isHalationModified
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = (if (needsHorizontalScroll) Modifier else Modifier.weight(1f))
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) {
                                    Color.White.copy(alpha = 0.16f)
                                } else {
                                    Color(0xFF18181D)
                                }
                            )
                            .border(
                                1.dp,
                                if (isSelected) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.70f)
                                } else {
                                    Color.White.copy(alpha = 0.08f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clickable(
                                enabled = enabled,
                                role = Role.Tab,
                                onClick = {
                                    when (tool) {
                                        FineTuneTool.LOCAL_MASK -> onOpenMaskMode()
                                        FineTuneTool.SPOT_HEAL -> onOpenSpotHealMode()
                                        FineTuneTool.CURVES -> onOpenToneCurveMode()
                                        else -> selectedTool = tool
                                    }
                                },
                            )
                            .padding(horizontal = if (needsHorizontalScroll) 12.dp else 8.dp)
                            .testTag("fine_tune_tab_${tool.name.lowercase()}"),
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.fullLabel,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                Color.White.copy(alpha = 0.72f)
                            },
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = tool.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isModified && !isSelected) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                            )
                        }
                    }
                }
            }

            // Row 3: Active tool label + double-tap-to-reset value + 48dp reset icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (selectedTool == FineTuneTool.SKY && uiState.skyEnhancer.mood != SkyMood.OFF) {
                        SkyParam.entries.forEach { param ->
                            val isParamSelected = selectedSkyParam == param
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isParamSelected) {
                                            activeAccentColor.copy(alpha = 0.26f)
                                        } else {
                                            Color(0xFF1D1D24)
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (isParamSelected) activeAccentColor else Color.White.copy(alpha = 0.14f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Tab,
                                        onClick = {
                                            showSkyMoodPicker = false
                                            selectedSkyParam = param
                                        },
                                    )
                                    .padding(horizontal = 9.dp)
                                    .testTag("sky_param_${param.name.lowercase()}"),
                            ) {
                                Text(
                                    text = param.localizedShortLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isParamSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isParamSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        // Compact Show/Hide Horizon guide line toggle
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(26.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (showSkyHorizonLine) {
                                        activeAccentColor.copy(alpha = 0.22f)
                                    } else {
                                        Color(0xFF1D1D24)
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (showSkyHorizonLine) {
                                        activeAccentColor.copy(alpha = 0.85f)
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    RoundedCornerShape(50),
                                )
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Switch,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSkyHorizonLine()
                                    },
                                )
                                .padding(horizontal = 8.dp)
                                .testTag("sky_horizon_line_toggle"),
                        ) {
                            Icon(
                                imageVector = if (showSkyHorizonLine) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (showSkyHorizonLine) {
                                    tr("Hide horizon line", "Ukryj linię horyzontu")
                                } else {
                                    tr("Show horizon line", "Pokaż linię horyzontu")
                                },
                                tint = if (showSkyHorizonLine) Color.White else Color.White.copy(alpha = 0.62f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    } else if (selectedTool == FineTuneTool.GOBO && uiState.goboLight.pattern != GoboPattern.OFF) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            GoboParam.entries.forEach { param ->
                                val isParamSelected = selectedGoboParam == param
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isParamSelected) {
                                                activeAccentColor.copy(alpha = 0.26f)
                                            } else {
                                                Color(0xFF1D1D24)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isParamSelected) activeAccentColor else Color.White.copy(alpha = 0.14f),
                                            RoundedCornerShape(50),
                                        )
                                        .clickable(
                                            enabled = enabled,
                                            role = Role.Tab,
                                            onClick = {
                                                showGoboPatternPicker = false
                                                selectedGoboParam = param
                                            },
                                        )
                                        .padding(horizontal = 8.dp)
                                        .testTag("gobo_param_${param.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = param.localizedShortLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isParamSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isParamSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = selectedTool.fullLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                    }
                    if (uiState.isAdjusting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                .testTag("adjusting_process_indicator"),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.6.dp,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = tr("Processing", "Przetwarzanie"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = activeValueLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccentColor,
                        modifier = Modifier
                            .pointerInput(enabled, selectedTool) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (enabled && activeIsModified) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onActiveReset()
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    if (activeIsModified) {
                        SliderResetIcon(
                            contentDescription = activeResetDescription,
                            enabled = enabled,
                            onClick = onActiveReset,
                            testTag = activeResetTestTag,
                        )
                    }
                }
            }

            // Row 4: Active control (Portrait Preset pills, Neural HDR, or Pro Slider with zero tick)
            if (selectedTool == FineTuneTool.PORTRAIT_STYLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("drawer_portrait_style_strip"),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PortraitStyle.entries.forEach { style ->
                        val isStyleSelected = uiState.portraitStyle == style && uiState.isPortraitContext
                        val styleIcon = when (style) {
                            PortraitStyle.NATURAL -> Icons.Rounded.Face
                            PortraitStyle.DRAMATIC -> Icons.Rounded.Contrast
                            PortraitStyle.EDITORIAL_BW -> Icons.Rounded.FilterBAndW
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isStyleSelected) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                Color(0xFF1B1B20)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(
                                    1.dp,
                                    if (isStyleSelected) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    RoundedCornerShape(50),
                                )
                                .clip(RoundedCornerShape(50))
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Button,
                                    onClick = { onPortraitStyleSelect(style) },
                                )
                                .testTag("drawer_portrait_style_${style.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = styleIcon,
                                    contentDescription = style.localizedLabel(),
                                    tint = if (isStyleSelected) {
                                        Color(0xFF101012)
                                    } else {
                                        Color.White.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = style.localizedLabel(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isStyleSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isStyleSelected) {
                                        Color(0xFF101012)
                                    } else {
                                        Color.White.copy(alpha = 0.90f)
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            } else if (selectedTool == FineTuneTool.NEURAL_HDR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isAutoSelected = uiState.isNeuralHdrAuto
                    val isOffSelected = !uiState.isNeuralHdrAuto && uiState.neuralHdrLevel <= 0.01f
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isAutoSelected) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            Color(0xFF1B1B20)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                1.dp,
                                if (isAutoSelected) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onNeuralHdrAutoSelect,
                            )
                            .testTag("neural_hdr_auto_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = tr("Auto", "Auto"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isAutoSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isAutoSelected) Color(0xFF101012) else Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isOffSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF1B1B20)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                1.dp,
                                if (isOffSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onNeuralHdrOffSelect,
                            )
                            .testTag("neural_hdr_off_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = tr("Off", "Wył."),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isOffSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isOffSelected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Slider(
                        value = activeValue,
                        onValueChange = handleSliderChange,
                        onValueChangeFinished = {
                            isScrubbing = false
                            onAdjustmentFinished()
                        },
                        enabled = enabled,
                        valueRange = activeRange,
                        colors = SliderDefaults.colors(
                            thumbColor = activeAccentColor,
                            activeTrackColor = activeAccentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(activeSliderTestTag),
                    )
                }
            } else if (selectedTool == FineTuneTool.GRADING) {
                ColorGradingControl(
                    colorGrading = uiState.colorGrading,
                    onZoneChange = onColorGradingZoneChange,
                    onBalanceChange = onColorGradingBalanceChange,
                    onResetZone = onResetColorGradingZone,
                    onResetAll = onResetColorGrading,
                )
            } else if (selectedTool == FineTuneTool.CURVES) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f))
                        .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled, role = Role.Button, onClick = onOpenToneCurveMode)
                        .padding(horizontal = 14.dp)
                        .testTag("open_tone_curve_mode_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShowChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("Open Curve Editor", "Otwórz edytor krzywych"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            } else if (selectedTool == FineTuneTool.SKY) {
                val sky = uiState.skyEnhancer
                if (sky.mood == SkyMood.OFF || showSkyMoodPicker) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .horizontalScroll(rememberScrollState())
                            .testTag("sky_enhancer_panel"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SkyMood.entries.forEach { mood ->
                            val isSelected = sky.mood == mood
                            val startCol = Color(mood.swatchStartArgb)
                            val endCol = Color(mood.swatchEndArgb)
                            val borderColor = if (isSelected) {
                                if (mood == SkyMood.OFF) MaterialTheme.colorScheme.primary else startCol
                            } else {
                                Color.White.copy(alpha = 0.14f)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isSelected) {
                                            if (mood == SkyMood.OFF) Color(0xFF2B2D34) else startCol.copy(alpha = 0.24f)
                                        } else {
                                            Color(0xFF1B1B20)
                                        }
                                    )
                                    .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(50))
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Tab,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val next = if (mood == SkyMood.OFF) {
                                                SkyEnhancerState()
                                            } else {
                                                sky.copy(
                                                    mood = mood,
                                                    intensity = if (sky.intensity <= 0.02f) 0.68f else sky.intensity,
                                                )
                                            }
                                            showSkyMoodPicker = mood == SkyMood.OFF
                                            onSkyEnhancerChange(next, true)
                                        },
                                    )
                                    .padding(horizontal = 10.dp)
                                    .testTag("sky_mood_${mood.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(colors = listOf(startCol, endCol))
                                        )
                                        .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = mood.localizedShortLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                } else {
                    val startCol = Color(sky.mood.swatchStartArgb)
                    val endCol = Color(sky.mood.swatchEndArgb)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sky_enhancer_panel"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(startCol.copy(alpha = 0.22f))
                                .border(1.2.dp, startCol, RoundedCornerShape(50))
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Button,
                                    onClick = { showSkyMoodPicker = true },
                                )
                                .padding(start = 9.dp, end = 6.dp)
                                .testTag("sky_mood_picker_toggle"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors = listOf(startCol, endCol)))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.40f), CircleShape),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = sky.mood.localizedShortLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = tr("Change sky mood", "Zmień nastrój nieba"),
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        Slider(
                            value = activeValue,
                            onValueChange = handleSliderChange,
                            onValueChangeFinished = {
                                isScrubbing = false
                                onAdjustmentFinished()
                            },
                            enabled = enabled,
                            valueRange = activeRange,
                            colors = SliderDefaults.colors(
                                thumbColor = activeAccentColor,
                                activeTrackColor = activeAccentColor,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag(activeSliderTestTag),
                        )
                    }
                }
            } else if (selectedTool == FineTuneTool.GOBO) {
                val gobo = uiState.goboLight
                if (gobo.pattern == GoboPattern.OFF || showGoboPatternPicker) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .horizontalScroll(rememberScrollState())
                            .testTag("gobo_pattern_panel"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GoboPattern.entries.forEach { pattern ->
                            val isSelected = gobo.pattern == pattern
                            val swatchCol = Color(pattern.swatchArgb)
                            val borderColor = if (isSelected) {
                                if (pattern == GoboPattern.OFF) MaterialTheme.colorScheme.primary else swatchCol
                            } else {
                                Color.White.copy(alpha = 0.14f)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isSelected) {
                                            if (pattern == GoboPattern.OFF) Color(0xFF2B2D34) else swatchCol.copy(alpha = 0.24f)
                                        } else {
                                            Color(0xFF1B1B20)
                                        }
                                    )
                                    .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(50))
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Tab,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val next = if (pattern == GoboPattern.OFF) {
                                                GoboLightState()
                                            } else {
                                                gobo.copy(
                                                    pattern = pattern,
                                                    intensity = if (gobo.intensity <= 0.02f) 0.72f else gobo.intensity,
                                                )
                                            }
                                            showGoboPatternPicker = pattern == GoboPattern.OFF
                                            onGoboLightChange(next, true)
                                        },
                                    )
                                    .padding(horizontal = 10.dp)
                                    .testTag("gobo_pattern_${pattern.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(swatchCol)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = pattern.localizedShortLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                } else {
                    val toneCol = Color(gobo.tone.swatchArgb)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gobo_controls_panel"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(toneCol.copy(alpha = 0.20f))
                                    .border(1.2.dp, toneCol, RoundedCornerShape(50))
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Button,
                                        onClick = { showGoboPatternPicker = true },
                                    )
                                    .padding(start = 9.dp, end = 6.dp)
                                    .testTag("gobo_pattern_picker_toggle"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(toneCol)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = gobo.pattern.localizedShortLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = tr("Change Gobo pattern", "Zmień wzór Gobo"),
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp),
                                )
                            }

                            Slider(
                                value = activeValue,
                                onValueChange = handleSliderChange,
                                onValueChangeFinished = {
                                    isScrubbing = false
                                    onAdjustmentFinished()
                                },
                                enabled = enabled,
                                valueRange = activeRange,
                                colors = SliderDefaults.colors(
                                    thumbColor = activeAccentColor,
                                    activeTrackColor = activeAccentColor,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(activeSliderTestTag),
                            )

                            // Selective Brush Eraser / Restore trigger
                            val hasMaskStrokes = gobo.brushStrokes.isNotEmpty()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (hasMaskStrokes) Color(0xFFFF6B6B).copy(alpha = 0.22f) else Color(0xFF1B1B20))
                                    .border(
                                        1.dp,
                                        if (hasMaskStrokes) Color(0xFFFF6B6B) else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Button,
                                        onClick = onOpenGoboBrushMode,
                                    )
                                    .padding(horizontal = 9.dp)
                                    .testTag("gobo_open_brush_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Brush,
                                    contentDescription = tr("Erase or restore Gobo mask", "Gumka maski Gobo"),
                                    tint = if (hasMaskStrokes) Color(0xFFFF8A8A) else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = tr("Mask", "Gumka"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (hasMaskStrokes) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        // Scope (All / Backdrop / Subject) + Light temperature tone chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("Area:", "Zakres:"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.56f),
                            )
                            GoboScope.entries.forEach { scope ->
                                val isScopeSel = gobo.scope == scope
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isScopeSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color(0xFF1B1B20))
                                        .border(
                                            1.dp,
                                            if (isScopeSel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                                            RoundedCornerShape(50),
                                        )
                                        .clickable(
                                            enabled = enabled,
                                            role = Role.RadioButton,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onGoboLightChange(gobo.copy(scope = scope), true)
                                            },
                                        )
                                        .padding(horizontal = 9.dp)
                                        .testTag("gobo_scope_${scope.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = scope.localizedShortLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isScopeSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isScopeSel) Color.White else Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            Text(
                                text = tr("Tone:", "Barwa:"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.56f),
                            )
                            GoboTone.entries.forEach { tone ->
                                val isToneSel = gobo.tone == tone
                                val tCol = Color(tone.swatchArgb)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isToneSel) tCol.copy(alpha = 0.24f) else Color(0xFF1B1B20))
                                        .border(
                                            1.dp,
                                            if (isToneSel) tCol else Color.White.copy(alpha = 0.12f),
                                            RoundedCornerShape(50),
                                        )
                                        .clickable(
                                            enabled = enabled,
                                            role = Role.RadioButton,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onGoboLightChange(gobo.copy(tone = tone), true)
                                            },
                                        )
                                        .padding(horizontal = 9.dp)
                                        .testTag("gobo_tone_${tone.name.lowercase()}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(tCol)
                                            .border(0.7.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                    )
                                    Text(
                                        text = tone.localizedShortLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isToneSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isToneSel) Color.White else Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (selectedTool == FineTuneTool.HSL) {
                // 8-channel HSL Color Mixer controls: channel swatches + Hue/Sat/Lum component pills + bipolar slider
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HslChannel.entries.forEach { channel ->
                            val isSelected = selectedHslChannel == channel
                            val isChannelDirty = uiState.hslMixer.isChannelModified(channel)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) Color.White.copy(alpha = 0.16f) else Color(0xFF1A1A20)
                                    )
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) channel.swatchColor else Color.White.copy(alpha = 0.12f),
                                        shape = CircleShape,
                                    )
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.RadioButton,
                                        onClick = { selectedHslChannel = channel },
                                    )
                                    .testTag("hsl_channel_${channel.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(channel.swatchColor),
                                )
                                if (isChannelDirty) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HslComponent.entries.forEach { comp ->
                            val isCompSelected = selectedHslComponent == comp
                            val compVal = when (comp) {
                                HslComponent.HUE -> uiState.hslMixer[selectedHslChannel].hue
                                HslComponent.SATURATION -> uiState.hslMixer[selectedHslChannel].saturation
                                HslComponent.LUMINANCE -> uiState.hslMixer[selectedHslChannel].luminance
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isCompSelected) selectedHslChannel.swatchColor.copy(alpha = 0.24f) else Color(0xFF1A1A20)
                                    )
                                    .border(
                                        1.dp,
                                        if (isCompSelected) selectedHslChannel.swatchColor else Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Tab,
                                        onClick = { selectedHslComponent = comp },
                                    )
                                    .padding(horizontal = 8.dp)
                                    .testTag("hsl_component_${comp.name.lowercase()}"),
                            ) {
                                Text(
                                    text = comp.localizedLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isCompSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCompSelected) Color.White else Color.White.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (abs(compVal) > 0.01f) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(selectedHslChannel.swatchColor),
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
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
                            value = activeValue,
                            onValueChange = handleSliderChange,
                            onValueChangeFinished = {
                                isScrubbing = false
                                onAdjustmentFinished()
                            },
                            enabled = enabled,
                            valueRange = activeRange,
                            colors = SliderDefaults.colors(
                                thumbColor = activeAccentColor,
                                activeTrackColor = activeAccentColor,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(activeSliderTestTag),
                        )
                    }
                }
            } else if (selectedTool == FineTuneTool.TEMP || selectedTool == FineTuneTool.TINT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1D1D24))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.52f),
                                RoundedCornerShape(50),
                            )
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onStartWbEyedropper,
                            )
                            .padding(horizontal = 11.dp)
                            .testTag("wb_eyedropper_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Colorize,
                            contentDescription = tr("White balance eyedropper", "Pipeta balansu bieli"),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = tr("Picker", "Pipeta"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        val spectrumColors = if (selectedTool == FineTuneTool.TEMP) {
                            listOf(
                                Color(0xFF4F9BFF).copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.30f),
                                Color(0xFFFFB24A).copy(alpha = 0.62f),
                            )
                        } else {
                            listOf(
                                Color(0xFF39C988).copy(alpha = 0.58f),
                                Color.White.copy(alpha = 0.28f),
                                Color(0xFFD958C7).copy(alpha = 0.62f),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(spectrumColors)),
                        )
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.50f)),
                        )
                        Slider(
                            value = activeValue,
                            onValueChange = handleSliderChange,
                            onValueChangeFinished = {
                                isScrubbing = false
                                onAdjustmentFinished()
                            },
                            enabled = enabled,
                            valueRange = activeRange,
                            colors = SliderDefaults.colors(
                                thumbColor = activeAccentColor,
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(activeSliderTestTag),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBipolarRange) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.36f)),
                        )
                    }
                    Slider(
                        value = activeValue,
                        onValueChange = handleSliderChange,
                        onValueChangeFinished = {
                            isScrubbing = false
                            onAdjustmentFinished()
                        },
                        enabled = enabled,
                        valueRange = activeRange,
                        colors = SliderDefaults.colors(
                            thumbColor = activeAccentColor,
                            activeTrackColor = activeAccentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(activeSliderTestTag),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(50)),
            ) {
                if (uiState.isAdjusting) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = Color.White.copy(alpha = 0.08f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderResetIcon(
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.09f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.90f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
