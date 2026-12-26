package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GoboBrushStroke
import kotlin.math.roundToInt

/**
 * Compact floating toolbar for selectively erasing or restoring Gobo light with a soft brush.
 */
@Composable
fun GoboBrushBar(
    strokeCount: Int,
    brushRadiusNorm: Float,
    isEraseMode: Boolean,
    enabled: Boolean,
    onModeChange: (Boolean) -> Unit,
    onBrushRadiusChange: (Float) -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onClearAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    val panelAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 0.52f else 0.92f,
        label = "gobo_brush_bar_alpha",
    )
    val accentColor = if (isEraseMode) Color(0xFFFF6B6B) else Color(0xFF4ADE80)
    val sizePct = ((brushRadiusNorm - GoboBrushStroke.MIN_RADIUS_NORM) /
        (GoboBrushStroke.MAX_RADIUS_NORM - GoboBrushStroke.MIN_RADIUS_NORM) * 100f)
        .roundToInt()
        .coerceIn(1, 100)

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
                .testTag("gobo_brush_bar"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                            .clickable(enabled = enabled, role = Role.Button, onClick = onDone)
                            .padding(horizontal = 11.dp)
                            .testTag("exit_gobo_brush_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Done masking Gobo", "Gotowe"),
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tr("Done", "Gotowe"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }

                    // Erase pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isEraseMode) Color(0xFFFF6B6B).copy(alpha = 0.24f) else Color(0xFF1D1D24))
                            .border(
                                1.2.dp,
                                if (isEraseMode) Color(0xFFFF6B6B) else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(50),
                            )
                            .clickable(enabled = enabled, role = Role.RadioButton) { onModeChange(true) }
                            .padding(horizontal = 11.dp)
                            .testTag("gobo_brush_erase_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixOff,
                            contentDescription = null,
                            tint = if (isEraseMode) Color(0xFFFF6B6B) else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = tr("Erase", "Gumka"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isEraseMode) FontWeight.Bold else FontWeight.Medium,
                            color = if (isEraseMode) Color.White else Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                        )
                    }

                    // Restore pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (!isEraseMode) Color(0xFF4ADE80).copy(alpha = 0.24f) else Color(0xFF1D1D24))
                            .border(
                                1.2.dp,
                                if (!isEraseMode) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(50),
                            )
                            .clickable(enabled = enabled, role = Role.RadioButton) { onModeChange(false) }
                            .padding(horizontal = 11.dp)
                            .testTag("gobo_brush_restore_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            tint = if (!isEraseMode) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = tr("Restore", "Przywróć"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (!isEraseMode) FontWeight.Bold else FontWeight.Medium,
                            color = if (!isEraseMode) Color.White else Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                        )
                    }

                    // Undo last batch
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1D1D24))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .clickable(enabled = enabled && strokeCount > 0, role = Role.Button, onClick = onUndo)
                            .padding(horizontal = 10.dp)
                            .testTag("gobo_brush_undo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = tr("Undo brush stroke", "Cofnij"),
                            tint = if (strokeCount > 0) Color.White else Color.White.copy(alpha = 0.30f),
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    // Clear all strokes
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1D1D24))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .clickable(enabled = enabled && strokeCount > 0, role = Role.Button, onClick = onClearAll)
                            .padding(horizontal = 10.dp)
                            .testTag("gobo_brush_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = tr("Clear Gobo mask", "Wyczyść maskę"),
                            tint = if (strokeCount > 0) Color(0xFFFF8A8A) else Color.White.copy(alpha = 0.30f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Brush size slider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("Size", "Rozmiar"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Slider(
                        value = brushRadiusNorm,
                        onValueChange = { v ->
                            isScrubbing = true
                            onScrubbingChange(true)
                            onBrushRadiusChange(v)
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onScrubbingChange(false)
                        },
                        enabled = enabled,
                        valueRange = GoboBrushStroke.MIN_RADIUS_NORM..GoboBrushStroke.MAX_RADIUS_NORM,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gobo_brush_size_slider"),
                    )
                    Text(
                        text = "$sizePct%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                    )
                }
            }
        }
    }
}
