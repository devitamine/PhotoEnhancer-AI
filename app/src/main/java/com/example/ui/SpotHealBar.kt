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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteSweep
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SpotHealStamp
import kotlin.math.roundToInt

@Composable
fun SpotHealBar(
    stampCount: Int,
    brushRadiusNorm: Float,
    showPins: Boolean,
    isAdjusting: Boolean,
    enabled: Boolean,
    onBrushRadiusChange: (Float) -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    onTogglePins: () -> Unit,
    onUndo: () -> Unit,
    onClearAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    val panelAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 0.58f else 0.92f,
        label = "spot_heal_bar_alpha",
    )
    val sizePercent = ((brushRadiusNorm - SpotHealStamp.MIN_RADIUS_NORM) /
        (SpotHealStamp.MAX_RADIUS_NORM - SpotHealStamp.MIN_RADIUS_NORM) * 100f)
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
                .testTag("spot_heal_bar"),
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
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = onDone,
                            )
                            .padding(horizontal = 11.dp)
                            .testTag("exit_spot_heal_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Done healing", "Zakończ retusz"),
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

                    // Active stamp count chip
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = if (stampCount == 1) {
                                tr("1 spot", "1 punkt")
                            } else {
                                tr("$stampCount spots", "$stampCount pkt.")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (stampCount > 0) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                        )
                    }

                    // Show/Hide pins
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = enabled,
                                role = Role.Switch,
                                onClick = onTogglePins,
                            )
                            .semantics {
                                contentDescription = if (showPins) {
                                    tr("Hide healed spot pins", "Ukryj znaczniki retuszu")
                                } else {
                                    tr("Show healed spot pins", "Pokaż znaczniki retuszu")
                                }
                            }
                            .testTag("spot_heal_pins_toggle"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (showPins) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f) else Color(0xFF1A1A20)
                                )
                                .border(
                                    1.dp,
                                    if (showPins) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
                                    CircleShape,
                                ),
                        ) {
                            Icon(
                                imageVector = if (showPins) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = if (showPins) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Undo last stamp
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = enabled && stampCount > 0,
                                role = Role.Button,
                                onClick = onUndo,
                            )
                            .semantics { contentDescription = tr("Undo last spot heal", "Cofnij ostatni retusz") }
                            .testTag("spot_heal_undo_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1A20))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = null,
                                tint = if (stampCount > 0) Color.White else Color.White.copy(alpha = 0.30f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Clear all stamps
                    if (stampCount > 0) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Button,
                                    onClick = onClearAll,
                                )
                                .semantics { contentDescription = tr("Clear all spot heals", "Wyczyść cały retusz punktowy") }
                                .testTag("spot_heal_clear_button"),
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
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Brush size header & slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr(
                            "Brush Size  •  Tap blemishes (pinch to zoom)",
                            "Rozmiar pędzla  •  Dotknij skaz (szczypnij, aby powiększyć)",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                    )
                    Text(
                        text = "$sizePercent%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }

                Slider(
                    value = brushRadiusNorm,
                    onValueChange = { value ->
                        isScrubbing = true
                        onScrubbingChange(true)
                        onBrushRadiusChange(value)
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        onScrubbingChange(false)
                    },
                    enabled = enabled,
                    valueRange = SpotHealStamp.MIN_RADIUS_NORM..SpotHealStamp.MAX_RADIUS_NORM,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.tertiary,
                        activeTrackColor = MaterialTheme.colorScheme.tertiary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("spot_heal_size_slider"),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(50)),
                ) {
                    if (isAdjusting) {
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
