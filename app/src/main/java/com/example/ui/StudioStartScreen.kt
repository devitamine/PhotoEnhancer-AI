package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppUpdateInfo

@Composable
fun StudioStartScreen(
    onPickPhoto: () -> Unit,
    onOpenFrames: () -> Unit,
    onOpenSupport: () -> Unit = {},
    availableUpdate: AppUpdateInfo? = null,
    onOpenUpdateDetails: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Full-bleed minimalist optical lens backdrop
        Image(
            painter = painterResource(id = R.drawable.img_studio_backdrop_1796667715714),
            contentDescription = tr("Minimalist camera lens backdrop", "Minimalistyczne tło obiektywu aparatu"),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Smooth tonal vignette framing lower editorial block
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.24f),
                            0.38f to Color.Transparent,
                            0.64f to Color(0xFF0A0A0C).copy(alpha = 0.80f),
                            0.86f to Color(0xFF0A0A0C).copy(alpha = 0.96f),
                            1.0f to Color(0xFF0A0A0C),
                        )
                    )
                ),
        )

        // Top bar: PL/EN language switcher (top-start) + Support shortcut (top-end)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LanguageTogglePill()

                Surface(
                    onClick = onOpenSupport,
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF141210).copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("start_support_coffee_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalCafe,
                            contentDescription = tr("Support", "Wesprzyj"),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = tr("Support", "Wesprzyj"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = availableUpdate != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
            ) {
                availableUpdate?.let { info ->
                    UpdateAvailableBanner(
                        updateInfo = info,
                        onOpenDetails = onOpenUpdateDetails,
                        onDismiss = onDismissUpdate,
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "PhotoEnhancer AI",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                Text(
                    text = tr(
                        en = "On-device AI studio — natural retouching, film & B&W looks, zero cloud.",
                        pl = "Studio AI na urządzeniu — naturalny retusz, filtry filmowe i C&B, bez chmury.",
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.88f),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StartFeaturePill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = tr("AI Retouch", "Retusz AI"),
                    )
                    StartFeaturePill(
                        icon = Icons.Rounded.Filter,
                        label = tr("Color & B&W Looks", "Filtry kolor i C&B"),
                    )
                    StartFeaturePill(
                        icon = Icons.Rounded.FilterFrames,
                        label = tr("Polaroid Frames", "Ramki Polaroid"),
                    )
                    StartFeaturePill(
                        icon = Icons.Rounded.Hd,
                        label = tr("4K Export", "Eksport 4K"),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onPickPhoto,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("empty_select_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = tr("Choose from Gallery", "Wybierz z galerii"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = onOpenFrames,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.44f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF191614).copy(alpha = 0.88f),
                        contentColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("empty_open_frames_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterFrames,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("Creative Frames", "Kreatywne ramki"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun StartFeaturePill(
    icon: ImageVector,
    label: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF16161B).copy(alpha = 0.84f),
        modifier = Modifier.border(
            1.dp,
            Color.White.copy(alpha = 0.12f),
            RoundedCornerShape(50),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
