package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.HistogramData

@Composable
fun HistogramOverlay(
    data: HistogramData,
    onHide: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF101014).copy(alpha = 0.84f),
        modifier = modifier
            .width(164.dp)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onHide)
            .semantics {
                contentDescription = tr("RGB Histogram. Tap to hide.", "Histogram RGB. Dotknij, aby ukryć.")
            }
            .testTag("histogram_overlay"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.width(146.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val hasCrushedBlacks = data.crushedShadowRatio > 0.03f
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasCrushedBlacks) Color(0xFF7CA7FF) else Color.White.copy(alpha = 0.20f)
                            ),
                    )
                    Text(
                        text = if (hasCrushedBlacks) tr("Shadows", "Cienie") else "RGB",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCrushedBlacks) Color(0xFF9ABDFC) else Color.White.copy(alpha = 0.72f),
                    )
                }

                val hasClippedWhites = data.clippedHighlightRatio > 0.03f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hasClippedWhites) {
                        Text(
                            text = tr("Highlights", "Światła"),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFF9A8C),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasClippedWhites) Color(0xFFFF8A7A) else Color.White.copy(alpha = 0.20f)
                            ),
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .width(146.dp)
                    .height(44.dp),
            ) {
                fun buildCurvePath(bins: FloatArray, closed: Boolean): Path {
                    val path = Path()
                    val count = bins.size
                    if (count < 2) return path
                    val stepX = size.width / (count - 1).toFloat()
                    if (closed) {
                        path.moveTo(0f, size.height)
                    } else {
                        path.moveTo(0f, size.height * (1f - bins[0]))
                    }
                    for (i in 0 until count) {
                        val x = i * stepX
                        val y = size.height * (1f - bins[i].coerceIn(0f, 1f))
                        if (!closed && i == 0) {
                            path.moveTo(x, y)
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                    if (closed) {
                        path.lineTo(size.width, size.height)
                        path.close()
                    }
                    return path
                }

                drawPath(
                    path = buildCurvePath(data.red, closed = true),
                    color = Color(0xFFE05A5A).copy(alpha = 0.30f),
                    style = Fill,
                )
                drawPath(
                    path = buildCurvePath(data.green, closed = true),
                    color = Color(0xFF56C271).copy(alpha = 0.30f),
                    style = Fill,
                )
                drawPath(
                    path = buildCurvePath(data.blue, closed = true),
                    color = Color(0xFF5D92E8).copy(alpha = 0.32f),
                    style = Fill,
                )
                drawPath(
                    path = buildCurvePath(data.luma, closed = true),
                    color = Color.White.copy(alpha = 0.22f),
                    style = Fill,
                )
                drawPath(
                    path = buildCurvePath(data.luma, closed = false),
                    color = Color.White.copy(alpha = 0.72f),
                    style = Stroke(width = 1.2f),
                )
            }
        }
    }
}
