package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.HistogramData
import com.example.data.ToneCurveChannel
import com.example.data.ToneCurveState

/**
 * Dedicated compact Tone Curve bottom workspace paired with an auto-fitted photo viewport
 * above it, so 100% of the photo remains visible while shaping RGB / R / G / B curves.
 */
@Composable
fun ToneCurveBar(
    toneCurve: ToneCurveState,
    histogramData: HistogramData?,
    isHoldingBefore: Boolean,
    onHoldingBeforeChange: (Boolean) -> Unit,
    onCurveChange: (ToneCurveState, Boolean) -> Unit,
    onResetChannel: (ToneCurveChannel) -> Unit,
    onResetAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF141418),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                .testTag("tone_curve_bar"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Compact single header row: title + Hold Before/After + Done
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (toneCurve.isModified) {
                                "${tr("Curves", "Krzywe")} • ${toneCurve.activeChannelsLabel()}"
                            } else {
                                tr("RGB Tone Curve", "Krzywa tonalna RGB")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Press-and-hold Before/After compare chip
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isHoldingBefore) {
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.24f)
                                    } else {
                                        Color(0xFF1F1F26)
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (isHoldingBefore) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    RoundedCornerShape(50),
                                )
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            onHoldingBeforeChange(true)
                                            try {
                                                tryAwaitRelease()
                                            } finally {
                                                onHoldingBeforeChange(false)
                                            }
                                        }
                                    )
                                }
                                .padding(horizontal = 10.dp)
                                .testTag("tone_curve_compare_hold"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Compare,
                                    contentDescription = tr("Hold to compare original", "Przytrzymaj, aby porównać z oryginałem"),
                                    tint = if (isHoldingBefore) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (isHoldingBefore) tr("Original", "Oryginał") else tr("Compare", "Porównaj"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isHoldingBefore) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.90f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        // Done pill
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.tertiary)
                                .clickable(role = Role.Button, onClick = onDone)
                                .padding(horizontal = 12.dp)
                                .testTag("tone_curve_done_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF101012),
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(1.dp))
                                Text(
                                    text = tr("Done", "Gotowe"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF101012),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                ToneCurveControl(
                    toneCurve = toneCurve,
                    histogramData = histogramData,
                    onCurveChange = onCurveChange,
                    onResetChannel = onResetChannel,
                    onResetAll = onResetAll,
                    canvasHeight = 148.dp,
                    compact = true,
                )
            }
        }
    }
}
