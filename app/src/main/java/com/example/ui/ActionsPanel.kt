package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudioAction

/**
 * Photoshop-style custom Presets / Actions panel.
 * Lets users save their entire editing stack as a named recipe, preview recorded steps,
 * replay it in one tap on any photo, rename/delete it, or share/import portable JSON recipes.
 */
@Composable
fun ActionsPanel(
    actions: List<StudioAction>,
    currentStepPreview: List<String>,
    enabled: Boolean,
    onSaveCurrentAction: (String) -> Unit,
    onApplyAction: (StudioAction) -> Unit,
    onRenameAction: (String, String) -> Unit,
    onDeleteAction: (String) -> Unit,
    onImportActionJson: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var renamingAction by remember { mutableStateOf<StudioAction?>(null) }
    var renameText by remember { mutableStateOf("") }
    var copiedActionId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("actions_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row: Save Action + Import JSON
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(enabled = enabled, role = Role.Button) {
                        saveName = tr("Action ${actions.size + 1}", "Akcja ${actions.size + 1}")
                        showSaveDialog = true
                    }
                    .padding(horizontal = 12.dp)
                    .testTag("save_action_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = tr("Save Action", "Zapisz akcję"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E1E26))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled, role = Role.Button) {
                        importText = ""
                        showImportDialog = true
                    }
                    .padding(horizontal = 12.dp)
                    .testTag("import_action_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = tr("Import", "Importuj"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        if (actions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF18181F))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Style,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("No custom actions saved yet", "Brak zapisanych własnych akcji"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = tr(
                                "Record your current curve, color grading, HSL, film look & AI settings for 1-tap replay on any photo.",
                                "Zapisz obecne krzywe, color grading, HSL, styl filmu i ustawienia AI, aby stosować je jednym stuknięciem.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 176.dp)
                    .testTag("saved_actions_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(actions, key = { it.id }) { action ->
                    val steps = remember(action) { action.stepSummaries() }
                    val isCopied = copiedActionId == action.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF191920))
                            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("action_card_${action.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // 1-tap Play button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enabled, role = Role.Button) {
                                    onApplyAction(action)
                                }
                                .semantics { contentDescription = tr("Apply action ${action.name}", "Zastosuj akcję ${action.name}") }
                                .testTag("apply_action_${action.id}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF101012),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = action.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = tr("${steps.size} steps", "Kroki: ${steps.size}"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = steps.joinToString(" → "),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(
                            onClick = {
                                val json = action.toJsonString()
                                copyToClipboard(context, action.name, json)
                                copiedActionId = action.id
                            },
                            modifier = Modifier
                                .semantics { contentDescription = tr("Copy action JSON", "Kopiuj JSON akcji") }
                                .testTag("copy_action_${action.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (isCopied) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        IconButton(
                            onClick = { shareActionJson(context, action) },
                            modifier = Modifier
                                .semantics { contentDescription = tr("Share action JSON", "Udostępnij JSON akcji") }
                                .testTag("share_action_${action.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                renamingAction = action
                                renameText = action.name
                            },
                            modifier = Modifier
                                .semantics { contentDescription = tr("Rename action", "Zmień nazwę akcji") }
                                .testTag("rename_action_${action.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        IconButton(
                            onClick = { onDeleteAction(action.id) },
                            modifier = Modifier
                                .semantics { contentDescription = tr("Delete action", "Usuń akcję") }
                                .testTag("delete_action_${action.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = Color(0xFF1A1A22),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.86f),
            title = { Text(tr("Save Studio Action", "Zapisz akcję")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = saveName,
                        onValueChange = { if (it.length <= 40) saveName = it },
                        label = { Text(tr("Action name", "Nazwa akcji")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("action_name_input"),
                    )
                    Text(
                        text = tr("Recorded steps (${currentStepPreview.size}):", "Zapisane kroki (${currentStepPreview.size}):"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        text = currentStepPreview.joinToString(" → "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.76f),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (saveName.isNotBlank()) {
                            onSaveCurrentAction(saveName)
                            showSaveDialog = false
                        }
                    },
                    enabled = saveName.isNotBlank(),
                    modifier = Modifier.testTag("confirm_save_action_button"),
                ) {
                    Text(tr("Save", "Zapisz"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(tr("Cancel", "Anuluj"))
                }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = Color(0xFF1A1A22),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.86f),
            title = { Text(tr("Import Action JSON", "Importuj akcję JSON")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val pasted = readFromClipboard(context)
                            if (!pasted.isNullOrBlank()) importText = pasted
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(tr("Paste from Clipboard", "Wklej ze schowka"))
                    }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        label = { Text(tr("Action JSON", "JSON akcji")) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_action_json_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onImportActionJson(importText)) {
                            showImportDialog = false
                        }
                    },
                    enabled = importText.isNotBlank(),
                    modifier = Modifier.testTag("confirm_import_action_button"),
                ) {
                    Text(tr("Import", "Importuj"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(tr("Cancel", "Anuluj"))
                }
            },
        )
    }

    val targetRename = renamingAction
    if (targetRename != null) {
        AlertDialog(
            onDismissRequest = { renamingAction = null },
            containerColor = Color(0xFF1A1A22),
            titleContentColor = Color.White,
            title = { Text(tr("Rename Action", "Zmień nazwę akcji")) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= 40) renameText = it },
                    label = { Text(tr("New name", "Nowa nazwa")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenameAction(targetRename.id, renameText)
                            renamingAction = null
                        }
                    },
                    enabled = renameText.isNotBlank(),
                ) {
                    Text(tr("Save", "Zapisz"))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingAction = null }) {
                    Text(tr("Cancel", "Anuluj"))
                }
            },
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readFromClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0)?.text?.toString()
}

private fun shareActionJson(context: Context, action: StudioAction) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "PhotoEnhancer Action: ${action.name}")
        putExtra(Intent.EXTRA_TEXT, action.toJsonString())
    }
    context.startActivity(Intent.createChooser(intent, "Share Action"))
}
