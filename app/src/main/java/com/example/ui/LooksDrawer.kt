package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.EnhancerUiState
import com.example.data.FilmLook
import com.example.data.LocalPhotoEnhancer
import com.example.data.StudioAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

private enum class LookFilterCategory(val labelEn: String, val labelPl: String) {
    ALL("All", "Wszystkie"),
    COLOR("Color", "Kolor"),
    BW("Black & White", "Czarno-białe"),
    ACTIONS("Actions", "Akcje"),
    ;
    val label: String get() = tr(labelEn, labelPl)
}

@Composable
fun LooksDrawer(
    uiState: EnhancerUiState,
    enabled: Boolean,
    onFilmLookSelect: (FilmLook) -> Unit,
    onFilmLookOpacityChange: (Float) -> Unit,
    onResetFilmLook: () -> Unit,
    onResetFilmLookOpacity: () -> Unit,
    onAdjustmentFinished: () -> Unit,
    onSaveCurrentAction: (String) -> Unit = {},
    onApplyAction: (StudioAction) -> Unit = {},
    onRenameAction: (String, String) -> Unit = { _, _ -> },
    onDeleteAction: (String) -> Unit = {},
    onImportActionJson: (String) -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    var category by rememberSaveable { mutableStateOf(LookFilterCategory.ALL) }
    var isScrubbingOpacity by remember { mutableStateOf(false) }

    val drawerAlpha by animateFloatAsState(
        targetValue = if (isScrubbingOpacity) 0.56f else 0.92f,
        label = "looks_drawer_alpha",
    )

    val visibleLooks = remember(category) {
        when (category) {
            LookFilterCategory.ALL -> FilmLook.entries
            LookFilterCategory.COLOR -> FilmLook.entries.filter { !it.isMonochrome }
            LookFilterCategory.BW -> listOf(FilmLook.NONE) + FilmLook.entries.filter { it.isMonochrome }
            LookFilterCategory.ACTIONS -> emptyList()
        }
    }

    val currentStepPreview = remember(
        uiState.enhanceMode,
        uiState.scenePreset,
        uiState.portraitStyle,
        uiState.isNeuralHdrAuto,
        uiState.neuralHdrLevel,
        uiState.exposure,
        uiState.brightness,
        uiState.contrast,
        uiState.highlights,
        uiState.shadows,
        uiState.blacks,
        uiState.temperature,
        uiState.tint,
        uiState.saturation,
        uiState.toneCurve,
        uiState.hslMixer,
        uiState.colorGrading,
        uiState.dehaze,
        uiState.clarity,
        uiState.sharpness,
        uiState.subjectRelight,
        uiState.filmLook,
        uiState.filmLookOpacity,
        uiState.halation,
        uiState.filmGrain,
        uiState.vignette,
    ) {
        StudioAction(
            name = "Preview",
            enhanceMode = uiState.enhanceMode,
            scenePreset = uiState.scenePreset,
            portraitStyle = uiState.portraitStyle,
            effectStrength = uiState.effectStrength,
            isNeuralHdrAuto = uiState.isNeuralHdrAuto,
            neuralHdrLevel = uiState.neuralHdrLevel,
            temperature = uiState.temperature,
            tint = uiState.tint,
            saturation = uiState.saturation,
            sharpness = uiState.sharpness,
            exposure = uiState.exposure,
            brightness = uiState.brightness,
            contrast = uiState.contrast,
            highlights = uiState.highlights,
            shadows = uiState.shadows,
            blacks = uiState.blacks,
            clarity = uiState.clarity,
            vignette = uiState.vignette,
            filmGrain = uiState.filmGrain,
            halation = uiState.halation,
            filmLook = uiState.filmLook,
            filmLookOpacity = uiState.filmLookOpacity,
            subjectRelight = uiState.subjectRelight,
            dehaze = uiState.dehaze,
            hslMixer = uiState.hslMixer,
            colorGrading = uiState.colorGrading,
            toneCurve = uiState.toneCurve,
        ).stepSummaries()
    }

    // Generate lightweight 108px live thumbnail previews for each FilmLook
    val previewThumbnails = remember(uiState.originalBitmap) {
        mutableStateMapOf<FilmLook, ImageBitmap>()
    }

    LaunchedEffect(uiState.originalBitmap) {
        val source = uiState.originalBitmap ?: return@LaunchedEffect
        previewThumbnails.clear()
        val baseThumb = withContext(Dispatchers.Default) {
            val longest = max(source.width, source.height).coerceAtLeast(1)
            val scale = 108f / longest.toFloat()
            val w = max(1, (source.width * scale).roundToInt())
            val h = max(1, (source.height * scale).roundToInt())
            Bitmap.createScaledBitmap(source, w, h, true)
        }
        baseThumb.prepareToDraw()
        previewThumbnails[FilmLook.NONE] = baseThumb.asImageBitmap()

        FilmLook.entries.forEach { look ->
            if (look != FilmLook.NONE) {
                val rendered = LocalPhotoEnhancer.applyProFinishing(
                    baseBitmap = baseThumb,
                    faceBoxesNormalized = emptyList(),
                    filmLook = look,
                    filmLookOpacity = 1f,
                )
                rendered.prepareToDraw()
                previewThumbnails[look] = rendered.asImageBitmap()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF121215).copy(alpha = drawerAlpha),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .testTag("looks_drawer"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Category Filter Pills + Reset Look button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LookFilterCategory.entries.forEach { cat ->
                        val isSelected = category == cat
                        val catIcon = when (cat) {
                            LookFilterCategory.ALL -> Icons.Rounded.Filter
                            LookFilterCategory.COLOR -> Icons.Rounded.Palette
                            LookFilterCategory.BW -> Icons.Rounded.FilterBAndW
                            LookFilterCategory.ACTIONS -> Icons.Rounded.PlayCircle
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color(0xFF1A1A20)
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.White.copy(alpha = 0.10f)
                                    },
                                    RoundedCornerShape(50),
                                )
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Tab,
                                    onClick = { category = cat },
                                )
                                .padding(horizontal = 12.dp)
                                .testTag("look_category_${cat.name.lowercase()}"),
                        ) {
                            Icon(
                                imageVector = catIcon,
                                contentDescription = cat.label,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    Color.White.copy(alpha = 0.78f)
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    Color.White.copy(alpha = 0.88f)
                                },
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                if (uiState.isFilmLookModified || uiState.isFilmLookOpacityModified) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClick = {
                                    onResetFilmLook()
                                    onResetFilmLookOpacity()
                                },
                            )
                            .testTag("reset_film_look_all_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E1E24))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = tr("Reset look", "Resetuj filtr"),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }

            // Row 2: Either Photoshop-style Actions panel OR Live Photo Thumbnail Preset Strip
            if (category == LookFilterCategory.ACTIONS) {
                ActionsPanel(
                    actions = uiState.savedActions,
                    currentStepPreview = currentStepPreview,
                    enabled = enabled,
                    onSaveCurrentAction = onSaveCurrentAction,
                    onApplyAction = onApplyAction,
                    onRenameAction = onRenameAction,
                    onDeleteAction = onDeleteAction,
                    onImportActionJson = onImportActionJson,
                )
            } else {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("film_look_strip"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(visibleLooks, key = { it.name }) { look ->
                    val isSelected = uiState.filmLook == look
                    val isBw = look.isMonochrome
                    val thumb = previewThumbnails[look]
                    val borderColor = when {
                        isSelected && isBw -> Color.White
                        isSelected -> MaterialTheme.colorScheme.tertiary
                        else -> Color.White.copy(alpha = 0.14f)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = enabled,
                                role = Role.Tab,
                                onClick = { onFilmLookSelect(look) },
                            )
                            .padding(vertical = 2.dp)
                            .testTag("film_look_${look.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1A1A20))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(12.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = look.localizedLabel(),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (isBw) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = tr("BW", "C&B"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = look.localizedLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected && isBw -> Color.White
                                isSelected -> MaterialTheme.colorScheme.tertiary
                                else -> Color.White.copy(alpha = 0.80f)
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            }

            // Row 3: Integrated Opacity Slider when a preset is active (only outside Actions tab)
            AnimatedVisibility(visible = category != LookFilterCategory.ACTIONS && uiState.filmLook != FilmLook.NONE) {
                val opacityPct = (uiState.filmLookOpacity * 100f).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr(
                                en = "Intensity • ${uiState.filmLook.localizedLabel()}",
                                pl = "Intensywność • ${uiState.filmLook.localizedLabel()}",
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "$opacityPct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .pointerInput(enabled) {
                                        detectTapGestures(
                                            onDoubleTap = {
                                                if (enabled) onResetFilmLookOpacity()
                                            }
                                        )
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                            if (uiState.isFilmLookOpacityModified) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            enabled = enabled,
                                            role = Role.Button,
                                            onClick = onResetFilmLookOpacity,
                                        )
                                        .testTag("reset_film_look_opacity_button"),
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
                                            contentDescription = tr("Reset look opacity", "Resetuj siłę filtra"),
                                            tint = Color.White.copy(alpha = 0.90f),
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Slider(
                        value = uiState.filmLookOpacity,
                        onValueChange = {
                            isScrubbingOpacity = true
                            onFilmLookOpacityChange(it)
                        },
                        onValueChangeFinished = {
                            isScrubbingOpacity = false
                            onAdjustmentFinished()
                        },
                        enabled = enabled,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier.testTag("film_look_opacity_slider"),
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
