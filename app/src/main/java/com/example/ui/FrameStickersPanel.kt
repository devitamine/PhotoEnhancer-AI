package com.example.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.data.CreativeStickerRenderer
import com.example.data.FrameSticker
import com.example.data.FrameStickerCategory
import com.example.data.FrameStickerKind
import kotlin.math.roundToInt

/**
 * Compact bottom dock panel for adding and editing draggable analog stickers & custom stamps.
 */
@Composable
fun FrameStickersPanel(
    stickers: List<FrameSticker>,
    selectedStickerId: String?,
    onAddSticker: (FrameStickerKind, String) -> Unit,
    onUpdateSticker: (FrameSticker) -> Unit,
    onDuplicateSticker: (FrameSticker) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onClearAll: () -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = stickers.firstOrNull { it.id == selectedStickerId }
    var selectedCategory by rememberSaveable { mutableStateOf(FrameStickerCategory.ALL) }
    var showTextDialog by remember { mutableStateOf(false) }
    var editingExistingCustom by remember { mutableStateOf(false) }
    var draftStampText by remember { mutableStateOf("") }

    val filteredKinds = remember(selectedCategory) {
        when (selectedCategory) {
            FrameStickerCategory.ALL -> FrameStickerKind.entries
            FrameStickerCategory.NEW_YEAR -> FrameStickerKind.entries.filter {
                it.category == FrameStickerCategory.NEW_YEAR ||
                    it == FrameStickerKind.CHAMPAGNE_COUPE ||
                    it == FrameStickerKind.DISCO_BALL ||
                    it == FrameStickerKind.CONFETTI_CLUSTER ||
                    it == FrameStickerKind.STARBURST_FLARE
            }
            else -> FrameStickerKind.entries.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("frame_stickers_panel"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Row 0: Category filter pills so 29+ stickers stay tidy and easy to browse
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrameStickerCategory.entries.forEach { cat ->
                val isSelected = selectedCategory == cat
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.tertiary else Color(0xFF1A1A22)
                        )
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(50),
                        )
                        .clickable(role = Role.Tab) { selectedCategory = cat }
                        .padding(horizontal = 10.dp)
                        .testTag("sticker_cat_${cat.name.lowercase()}"),
                ) {
                    Text(
                        text = tr(cat.labelEn, cat.labelPl),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color(0xFF12100E) else Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Row 1: Sticker library picker with real miniature previews
        val context = LocalContext.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            filteredKinds.forEach { kind ->
                val thumbBmp = remember(kind) {
                    CreativeStickerRenderer.getPickerPreviewBitmap(context, kind, sizePx = 112)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .width(66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1E1E26))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .clickable(
                            enabled = stickers.size < FrameSticker.MAX_STICKERS,
                            role = Role.Button,
                        ) {
                            if (kind == FrameStickerKind.CUSTOM_STAMP) {
                                editingExistingCustom = false
                                draftStampText = FrameSticker.DEFAULT_CUSTOM_TEXT
                                showTextDialog = true
                            } else {
                                onAddSticker(kind, "")
                            }
                        }
                        .padding(vertical = 5.dp, horizontal = 4.dp)
                        .testTag("add_sticker_${kind.name.lowercase()}"),
                ) {
                    Image(
                        bitmap = thumbBmp.asImageBitmap(),
                        contentDescription = tr(kind.label, kind.labelPl),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = tr(kind.label, kind.labelPl),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                    )
                }
            }
        }

        // Row 2: Active sticker inspector OR concise hint
        if (selected != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${tr(selected.kind.label, selected.kind.labelPl)}  •  ${tr("Drag on canvas", "Przeciągnij na zdjęciu")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selected.kind == FrameStickerKind.CUSTOM_STAMP) {
                            IconButton(
                                onClick = {
                                    editingExistingCustom = true
                                    draftStampText = selected.customText.ifBlank { FrameSticker.DEFAULT_CUSTOM_TEXT }
                                    showTextDialog = true
                                },
                                modifier = Modifier.semantics { contentDescription = tr("Edit stamp text", "Edytuj tekst pieczątki") },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDuplicateSticker(selected) },
                            enabled = stickers.size < FrameSticker.MAX_STICKERS,
                            modifier = Modifier.semantics { contentDescription = tr("Duplicate sticker", "Duplikuj naklejkę") },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.84f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onDeleteSticker(selected.id) },
                            modifier = Modifier
                                .semantics { contentDescription = tr("Delete sticker", "Usuń naklejkę") }
                                .testTag("delete_selected_sticker_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }

                // Size slider (30%–260% for tiny delicate petals up to big roses)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tr("Size", "Rozmiar"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.width(50.dp),
                    )
                    Slider(
                        value = selected.scale,
                        onValueChange = {
                            onScrubbingChange(true)
                            onUpdateSticker(selected.copy(scale = it))
                        },
                        onValueChangeFinished = { onScrubbingChange(false) },
                        valueRange = 0.30f..2.6f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier.weight(1f).height(26.dp),
                    )
                    Text(
                        text = "${(selected.scale * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.width(38.dp),
                    )
                }

                // Rotate slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tr("Angle", "Kąt"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.width(50.dp),
                    )
                    Slider(
                        value = selected.rotationDeg,
                        onValueChange = {
                            onScrubbingChange(true)
                            onUpdateSticker(selected.copy(rotationDeg = it))
                        },
                        onValueChangeFinished = { onScrubbingChange(false) },
                        valueRange = -90f..90f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier.weight(1f).height(26.dp),
                    )
                    Text(
                        text = "${selected.rotationDeg.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.width(38.dp),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (stickers.isEmpty()) {
                        tr(
                            "Tap a sticker above to add it, then drag it anywhere.",
                            "Stuknij naklejkę powyżej, a potem przeciągnij ją na zdjęciu.",
                        )
                    } else {
                        tr(
                            "${stickers.size} stickers • Tap one on the canvas to move or resize.",
                            "Naklejki: ${stickers.size} • Stuknij naklejkę na zdjęciu, aby przesunąć lub zmienić rozmiar.",
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.weight(1f),
                )
                if (stickers.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onClearAll)
                            .semantics { contentDescription = tr("Clear all stickers", "Usuń wszystkie naklejki") }
                            .testTag("clear_all_stickers_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = Color(0xFF1A1A22),
            titleContentColor = Color.White,
            title = { Text(tr("Custom Stamp Text", "Własny tekst pieczątki")) },
            text = {
                OutlinedTextField(
                    value = draftStampText,
                    onValueChange = { if (it.length <= 28) draftStampText = it },
                    label = { Text(tr("City, date, or note", "Miasto, data lub notatka")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_stamp_text_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = draftStampText.trim().ifEmpty { FrameSticker.DEFAULT_CUSTOM_TEXT }
                        if (editingExistingCustom && selected != null) {
                            onUpdateSticker(selected.copy(customText = cleaned))
                        } else {
                            onAddSticker(FrameStickerKind.CUSTOM_STAMP, cleaned)
                        }
                        showTextDialog = false
                    },
                    modifier = Modifier.testTag("confirm_custom_stamp_button"),
                ) {
                    Text(
                        if (editingExistingCustom) tr("Update", "Zaktualizuj") else tr("Add", "Dodaj")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) {
                    Text(tr("Cancel", "Anuluj"))
                }
            },
        )
    }
}
