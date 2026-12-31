package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class OpenSourceNotice(
    val name: String,
    val licenseBadge: String,
    val authorOrOrigin: String,
    val description: String,
    val icon: ImageVector,
    val isWarning: Boolean = false,
)

private val OPEN_SOURCE_NOTICES = listOf(
    OpenSourceNotice(
        name = "Real-ESRGAN (x4v3 TFLite)",
        licenseBadge = "BSD 3-Clause License",
        authorOrOrigin = "Copyright (c) Xintao Wang / Tencent ARC Lab",
        description = "Super-resolution model used to reconstruct fine detail in Neural AI mode. The BSD 3-Clause License permits modification and redistribution provided this copyright notice is retained.",
        icon = Icons.Rounded.Memory,
    ),
    OpenSourceNotice(
        name = "Zero-DCE Low-Light HDR (TFLite)",
        licenseBadge = "License review required (NTU S-Lab 1.0 / MIT)",
        authorOrOrigin = "Chunle Guo et al. — Zero-Reference Deep Curve Estimation",
        description = "Low-light exposure enhancement model. Notice before commercial distribution: some official research weight releases are governed by the NTU S-Lab License 1.0 (non-commercial research only).",
        icon = Icons.Rounded.WarningAmber,
        isWarning = true,
    ),
    OpenSourceNotice(
        name = "Google ML Kit (Face Detection & Selfie Segmentation)",
        licenseBadge = "Apache License 2.0 & Google APIs ToS",
        authorOrOrigin = "Google LLC",
        description = "Facial feature detection, landmarks, and subject segmentation executed 100% locally on the device.",
        icon = Icons.Rounded.AutoAwesome,
    ),
    OpenSourceNotice(
        name = "Google LiteRT (TensorFlow Lite Runtime)",
        licenseBadge = "Apache License 2.0",
        authorOrOrigin = "Google LLC",
        description = "On-device neural network runtime executing on the phone's CPU/GPU without sending photos to the cloud.",
        icon = Icons.Rounded.Memory,
    ),
    OpenSourceNotice(
        name = "Jetpack Compose, AndroidX & Kotlin Coroutines",
        licenseBadge = "Apache License 2.0",
        authorOrOrigin = "Google LLC / JetBrains s.r.o.",
        description = "Material 3 UI libraries, Android lifecycle components, and asynchronous concurrency runtime.",
        icon = Icons.Rounded.Code,
    ),
)

@Composable
fun OpenSourceLicensesOverlay(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0A0D),
                        Color(0xFF0F1014),
                        Color(0xFF0A0A0C),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("open_source_licenses_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
                                RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr("Open Source Licenses", "Licencje Open Source"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = tr("Libraries, AI models, and on-device processing", "Biblioteki, modele AI i przetwarzanie lokalne"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color(0xFF1A1A20),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .testTag("licenses_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Close licenses", "Zamknij licencje"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(OPEN_SOURCE_NOTICES, key = { it.name }) { notice ->
                    val accent = if (notice.isWarning) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF141418),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (notice.isWarning) accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(18.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
                                ) {
                                    Icon(
                                        imageVector = notice.icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = notice.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = notice.licenseBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                    )
                                }
                            }

                            Text(
                                text = notice.authorOrOrigin,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f),
                            )

                            Text(
                                text = notice.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                        }
                    }
                }
            }
        }
    }
}
