package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ColorGradingState
import com.example.data.ColorGradingZone
import com.example.data.ColorWheelShift
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Compact 3-way Color Grading panel (Shadows / Midtones / Highlights) with an interactive
 * HSV/RGB color wheel, per-zone luminance slider, and balance pivot control.
 */
@Composable
fun ColorGradingControl(
    colorGrading: ColorGradingState,
    onZoneChange: (ColorGradingZone, ColorWheelShift) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onResetZone: (ColorGradingZone) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeZone by remember { mutableStateOf(ColorGradingZone.SHADOWS) }
    val activeShift = colorGrading[activeZone]
    val haptics = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("color_grading_control"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Zone selector pills + reset all button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ColorGradingZone.entries.forEach { zone ->
                val isSelected = zone == activeZone
                val isDirty = colorGrading[zone].isModified
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) primary.copy(alpha = 0.22f)
                            else onSurface.copy(alpha = 0.06f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) primary.copy(alpha = 0.72f)
                            else onSurface.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { activeZone = zone }
                        .testTag("color_grading_zone_${zone.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(wheelPreviewColor(colorGrading[zone])),
                            )
                        }
                        Text(
                            text = tr(zone.label, zone.labelPl),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 11.5.sp,
                            ),
                            color = if (isSelected) onSurface else onSurfaceMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onResetAll()
                },
                enabled = colorGrading.isModified,
                modifier = Modifier.testTag("color_grading_reset_all_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = tr("Reset Color Grading", "Resetuj korekcję barwną"),
                    tint = if (colorGrading.isModified) primary else onSurfaceMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Interactive Color Wheel on the left + Luminance & Balance sliders on the right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InteractiveColorWheel(
                shift = activeShift,
                onShiftChange = { updated -> onZoneChange(activeZone, updated) },
                onResetZone = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onResetZone(activeZone)
                },
                modifier = Modifier
                    .size(116.dp)
                    .testTag("color_grading_wheel"),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Active hue/sat readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${tr(activeZone.label, activeZone.labelPl)} • ${tr("Tint", "Odcień")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceMuted,
                    )
                    val satPct = (activeShift.saturation * 100f).roundToInt()
                    Text(
                        text = if (satPct == 0) tr("Neutral", "Neutralny") else "${activeShift.hueDegrees.roundToInt()}° / $satPct%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = onSurface,
                    )
                }

                // Luminance slider for active zone
                val lumPct = (activeShift.luminance * 100f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = tr("Luminance", "Luminancja"),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceMuted,
                    )
                    Text(
                        text = if (lumPct > 0) "+$lumPct" else "$lumPct",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (lumPct != 0) primary else onSurfaceMuted,
                    )
                }
                Slider(
                    value = activeShift.luminance,
                    onValueChange = { lum ->
                        onZoneChange(activeZone, activeShift.copy(luminance = lum))
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = onSurface,
                        activeTrackColor = primary,
                        inactiveTrackColor = onSurface.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .testTag("color_grading_luminance_slider"),
                )

                // Balance pivot slider
                val balPct = (colorGrading.balance * 100f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = tr("Balance", "Balans"),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceMuted,
                    )
                    Text(
                        text = if (balPct > 0) "+$balPct" else "$balPct",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (balPct != 0) primary else onSurfaceMuted,
                    )
                }
                Slider(
                    value = colorGrading.balance,
                    onValueChange = onBalanceChange,
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = onSurface,
                        activeTrackColor = primary,
                        inactiveTrackColor = onSurface.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .testTag("color_grading_balance_slider"),
                )
            }
        }
    }
}

@Composable
private fun InteractiveColorWheel(
    shift: ColorWheelShift,
    onShiftChange: (ColorWheelShift) -> Unit,
    onResetZone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestShift by rememberUpdatedState(shift)
    val latestOnChange by rememberUpdatedState(onShiftChange)
    val latestOnReset by rememberUpdatedState(onResetZone)
    val borderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)

    // Precompute smooth sweep gradient stops matching RGB wheel (0°=Red, 120°=Green, 240°=Blue)
    val wheelColors = remember {
        listOf(
            Color(0xFFFF4D4D),
            Color(0xFFFFCC4D),
            Color(0xFF4DFF6B),
            Color(0xFF4DF0FF),
            Color(0xFF4D6BFF),
            Color(0xFFFF4DD2),
            Color(0xFFFF4D4D),
        )
    }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { latestOnReset() },
                        onTap = { offset ->
                            val updated = offsetToShift(offset, size.width.toFloat(), size.height.toFloat(), latestShift.luminance)
                            latestOnChange(updated)
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val updated = offsetToShift(
                            change.position,
                            size.width.toFloat(),
                            size.height.toFloat(),
                            latestShift.luminance,
                        )
                        latestOnChange(updated)
                    }
                },
        ) {
            val radius = size.minDimension * 0.5f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)

            // Sweep color disc
            drawCircle(
                brush = Brush.sweepGradient(colors = wheelColors, center = center),
                radius = radius,
                center = center,
            )
            // Soft neutral core fading smoothly outward
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF424249),
                        0.55f to Color(0x99424249),
                        1.0f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            // Subtle crosshair guides
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = 1f,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 1f,
            )
            // Outer rim
            drawCircle(
                color = borderColor,
                radius = radius - 1f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // Puck marker
            val usableRadius = radius - 7.dp.toPx()
            val rad = shift.hueDegrees * (PI / 180.0)
            val puckOffset = Offset(
                x = center.x + (cos(rad) * shift.saturation * usableRadius).toFloat(),
                y = center.y + (sin(rad) * shift.saturation * usableRadius).toFloat(),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 7.5.dp.toPx(),
                center = puckOffset,
            )
            drawCircle(
                color = wheelPreviewColor(shift),
                radius = 5.5.dp.toPx(),
                center = puckOffset,
            )
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = puckOffset,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
    }
}

private fun offsetToShift(offset: Offset, width: Float, height: Float, currentLuminance: Float): ColorWheelShift {
    val cx = width * 0.5f
    val cy = height * 0.5f
    val radius = (minOf(width, height) * 0.5f).coerceAtLeast(1f)
    val dx = offset.x - cx
    val dy = offset.y - cy
    val dist = hypot(dx, dy)
    val sat = (dist / radius).coerceIn(0f, 1f)
    // Snap near center to pure neutral for easy manual zeroing
    if (sat < 0.06f) {
        return ColorWheelShift(hueDegrees = 0f, saturation = 0f, luminance = currentLuminance)
    }
    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (angle < 0f) angle += 360f
    return ColorWheelShift(
        hueDegrees = angle,
        saturation = sat,
        luminance = currentLuminance,
    )
}

private fun wheelPreviewColor(shift: ColorWheelShift): Color {
    if (shift.saturation <= 0.02f) return Color(0xFFDADAE0)
    return Color.hsv(shift.hueDegrees.coerceIn(0f, 360f), shift.saturation.coerceIn(0f, 1f), 0.96f)
}
