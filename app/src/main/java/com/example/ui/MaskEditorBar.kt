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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.EnhancerUiState
import com.example.data.LinearMaskState
import com.example.data.LocalMaskKind
import com.example.data.LocalMaskParam
import com.example.data.RadialMaskState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MaskEditorBar(
    uiState: EnhancerUiState,
    enabled: Boolean,
    selectedMaskKind: LocalMaskKind,
    onSelectedMaskKindChange: (LocalMaskKind) -> Unit,
    hideGuides: Boolean,
    onToggleHideGuides: () -> Unit,
    onLinearMaskChange: (LinearMaskState) -> Unit,
    onRadialMaskChange: (RadialMaskState) -> Unit,
    onResetLinearMask: () -> Unit,
    onResetRadialMask: () -> Unit,
    onAdjustmentFinished: () -> Unit,
    onExitMaskMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var selectedMaskParam by rememberSaveable { mutableStateOf(LocalMaskParam.EXPOSURE) }
    var isScrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(selectedMaskKind) {
        if (selectedMaskKind == LocalMaskKind.LINEAR && selectedMaskParam == LocalMaskParam.FEATHER) {
            selectedMaskParam = LocalMaskParam.EXPOSURE
        }
    }

    val panelAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 0.56f else 0.92f,
        label = "mask_editor_bar_alpha",
    )

    val visibleParams = remember(selectedMaskKind) {
        if (selectedMaskKind == LocalMaskKind.RADIAL) {
            LocalMaskParam.entries
        } else {
            LocalMaskParam.entries.filter { it != LocalMaskParam.FEATHER }
        }
    }

    val activeParam = if (selectedMaskKind == LocalMaskKind.LINEAR && selectedMaskParam == LocalMaskParam.FEATHER) {
        LocalMaskParam.EXPOSURE
    } else {
        selectedMaskParam
    }

    val isMaskOn = if (selectedMaskKind == LocalMaskKind.LINEAR) {
        uiState.linearMask.enabled
    } else {
        uiState.radialMask.enabled
    }
    val activeMaskModified = if (selectedMaskKind == LocalMaskKind.LINEAR) {
        uiState.isLinearMaskModified
    } else {
        uiState.isRadialMaskModified
    }

    val activeValue = if (selectedMaskKind == LocalMaskKind.LINEAR) {
        uiState.linearMask.getParam(activeParam)
    } else {
        uiState.radialMask.getParam(activeParam)
    }

    val isFeatherParam = activeParam == LocalMaskParam.FEATHER
    val activeRange = if (isFeatherParam) 0.05f..0.95f else -1f..1f

    val activeValueLabel = when {
        isFeatherParam -> "${(activeValue * 100f).roundToInt()}%"
        !isMaskOn && abs(activeValue) < 0.01f -> tr("Off", "Wył.")
        else -> {
            val pct = (activeValue * 100f).roundToInt()
            if (pct > 0) "+$pct" else "$pct"
        }
    }

    val isParamModified: (LocalMaskParam) -> Boolean = { param ->
        val value = if (selectedMaskKind == LocalMaskKind.LINEAR) {
            uiState.linearMask.getParam(param)
        } else {
            uiState.radialMask.getParam(param)
        }
        if (param == LocalMaskParam.FEATHER) {
            abs(value - 0.58f) > 0.02f
        } else {
            abs(value) > 0.01f
        }
    }

    val applyParamValue: (Float) -> Unit = { value ->
        if (selectedMaskKind == LocalMaskKind.LINEAR) {
            onLinearMaskChange(uiState.linearMask.withParam(activeParam, value))
        } else {
            onRadialMaskChange(uiState.radialMask.withParam(activeParam, value))
        }
    }

    val handleSliderChange: (Float) -> Unit = { raw ->
        isScrubbing = true
        val snapped = if (!isFeatherParam && abs(raw) < 0.028f) 0f else raw
        if (!isFeatherParam && snapped == 0f && activeValue != 0f) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        applyParamValue(snapped)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.52f),
                        Color.Black.copy(alpha = 0.84f),
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF121215).copy(alpha = panelAlpha),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                .testTag("mask_editor_bar"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // Row 1: Compact navigation + kind tabs + invert + active switch + hide-guides + reset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1D1D24))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onExitMaskMode,
                            )
                            .padding(horizontal = 11.dp)
                            .testTag("exit_mask_mode_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Back to editing tools", "Wróć do narzędzi edycji"),
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tr("Back", "Wróć"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    LocalMaskKind.entries.forEach { kind ->
                        val isKindSelected = selectedMaskKind == kind
                        val kindModified = if (kind == LocalMaskKind.LINEAR) {
                            uiState.isLinearMaskModified
                        } else {
                            uiState.isRadialMaskModified
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isKindSelected) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A20)
                                )
                                .border(
                                    1.dp,
                                    if (isKindSelected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                                    RoundedCornerShape(50),
                                )
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Tab,
                                    onClick = { onSelectedMaskKindChange(kind) },
                                )
                                .padding(horizontal = 11.dp)
                                .testTag("local_mask_kind_${kind.name.lowercase()}"),
                        ) {
                            Text(
                                text = tr(kind.shortLabel, kind.shortLabelPl),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isKindSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isKindSelected) Color(0xFF101012) else Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                            )
                            if (kindModified && !isKindSelected) {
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

                    if (selectedMaskKind == LocalMaskKind.RADIAL) {
                        val isInverted = uiState.radialMask.invert
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isInverted) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f) else Color(0xFF1A1A20)
                                )
                                .border(
                                    1.dp,
                                    if (isInverted) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                                    RoundedCornerShape(50),
                                )
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Switch,
                                    onClick = {
                                        onRadialMaskChange(
                                            uiState.radialMask.copy(enabled = true, invert = !isInverted)
                                        )
                                        onAdjustmentFinished()
                                    },
                                )
                                .padding(horizontal = 11.dp)
                                .testTag("radial_mask_invert_toggle"),
                        ) {
                            Text(
                                text = tr("Invert", "Odwróć"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isInverted) FontWeight.Bold else FontWeight.Medium,
                                color = if (isInverted) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isMaskOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color(0xFF1A1A20)
                            )
                            .border(
                                1.dp,
                                if (isMaskOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(50),
                            )
                            .clickable(
                                enabled = enabled,
                                role = Role.Switch,
                                onClick = {
                                    if (selectedMaskKind == LocalMaskKind.LINEAR) {
                                        onLinearMaskChange(uiState.linearMask.copy(enabled = !isMaskOn))
                                    } else {
                                        onRadialMaskChange(uiState.radialMask.copy(enabled = !isMaskOn))
                                    }
                                    onAdjustmentFinished()
                                },
                            )
                            .padding(horizontal = 10.dp)
                            .testTag("local_mask_enabled_toggle"),
                    ) {
                        Text(
                            text = if (isMaskOn) tr("On", "Wł.") else tr("Off", "Wył."),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isMaskOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = enabled,
                                role = Role.Switch,
                                onClick = onToggleHideGuides,
                            )
                            .semantics {
                                contentDescription = if (hideGuides) {
                                    tr("Show mask guides", "Pokaż linie maski")
                                } else {
                                    tr("Hide mask guides", "Ukryj linie maski")
                                }
                            }
                            .testTag("mask_hide_guides_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hideGuides) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f) else Color(0xFF1A1A20)
                                )
                                .border(
                                    1.dp,
                                    if (hideGuides) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
                                    CircleShape,
                                ),
                        ) {
                            Icon(
                                imageVector = if (hideGuides) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = if (hideGuides) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (activeMaskModified) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Button,
                                    onClick = {
                                        if (selectedMaskKind == LocalMaskKind.LINEAR) {
                                            onResetLinearMask()
                                        } else {
                                            onResetRadialMask()
                                        }
                                    },
                                )
                                .semantics {
                                    contentDescription = tr("Reset active mask", "Resetuj aktywną maskę")
                                }
                                .testTag("reset_local_mask_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E1E24))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Row 2: Parameter chips + double-tap reset value readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        visibleParams.forEach { param ->
                            val isParamSelected = activeParam == param
                            val dirty = isParamModified(param)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isParamSelected) Color.White.copy(alpha = 0.16f) else Color(0xFF1A1A20)
                                    )
                                    .border(
                                        1.dp,
                                        if (isParamSelected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.10f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable(
                                        enabled = enabled,
                                        role = Role.Tab,
                                        onClick = { selectedMaskParam = param },
                                    )
                                    .padding(horizontal = 10.dp)
                                    .testTag("local_mask_param_${param.name.lowercase()}"),
                            ) {
                                Text(
                                    text = tr(param.shortLabel, param.shortLabelPl),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isParamSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isParamSelected) Color.White else Color.White.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (dirty) {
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

                    Text(
                        text = activeValueLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .pointerInput(enabled, activeParam, selectedMaskKind) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (enabled && isParamModified(activeParam)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            applyParamValue(if (activeParam == LocalMaskParam.FEATHER) 0.58f else 0f)
                                            onAdjustmentFinished()
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("local_mask_value_label"),
                    )
                }

                // Integrated Slider + center zero tick for bipolar params
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!isFeatherParam) {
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
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_mask_slider"),
                    )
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
}
