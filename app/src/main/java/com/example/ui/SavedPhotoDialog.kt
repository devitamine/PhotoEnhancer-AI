package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.SavedPhotoResult

enum class InstagramStoryLaunchResult {
    OPENED_INSTAGRAM_STORY,
    OPENED_SHARE_FALLBACK,
    FAILED,
}

private const val INSTAGRAM_PACKAGE = "com.instagram.android"
private const val INSTAGRAM_ADD_TO_STORY_ACTION = "com.instagram.share.ADD_TO_STORY"

fun openSavedPhotoInViewer(context: Context, saved: SavedPhotoResult): Boolean {
    val targetUri = if (saved.mediaUri.scheme == "content") saved.mediaUri else saved.shareUri
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(targetUri, "image/jpeg")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        val chooser = Intent.createChooser(viewIntent, tr("Open photo", "Otwórz zdjęcie"))
        context.startActivity(chooser)
        true
    } catch (_: Exception) {
        try {
            val fallbackView = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(saved.shareUri, "image/jpeg")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(fallbackView)
            true
        } catch (_: Exception) {
            false
        }
    }
}

fun shareToInstagramStory(context: Context, saved: SavedPhotoResult): InstagramStoryLaunchResult {
    val storyIntent = Intent(INSTAGRAM_ADD_TO_STORY_ACTION).apply {
        setDataAndType(saved.shareUri, "image/jpeg")
        setPackage(INSTAGRAM_PACKAGE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    runCatching {
        context.grantUriPermission(
            INSTAGRAM_PACKAGE,
            saved.shareUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }

    if (storyIntent.resolveActivity(context.packageManager) != null) {
        return try {
            context.startActivity(storyIntent)
            InstagramStoryLaunchResult.OPENED_INSTAGRAM_STORY
        } catch (_: Exception) {
            if (shareSavedPhoto(context, saved)) {
                InstagramStoryLaunchResult.OPENED_SHARE_FALLBACK
            } else {
                InstagramStoryLaunchResult.FAILED
            }
        }
    }

    return if (shareSavedPhoto(context, saved)) {
        InstagramStoryLaunchResult.OPENED_SHARE_FALLBACK
    } else {
        InstagramStoryLaunchResult.FAILED
    }
}

fun shareSavedPhoto(context: Context, saved: SavedPhotoResult): Boolean {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, saved.shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        val chooser = Intent.createChooser(shareIntent, tr("Share photo", "Udostępnij zdjęcie"))
        context.startActivity(chooser)
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
fun SavedPhotoDialog(
    savedPhoto: SavedPhotoResult,
    onOpenPhoto: () -> Unit,
    onShareToInstagramStory: () -> Unit,
    onShareOther: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF141418),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .testTag("saved_photo_dialog"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .align(Alignment.Center)
                                .background(
                                    color = Color(0xFF34C759).copy(alpha = 0.16f),
                                    shape = CircleShape,
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color(0xFF34C759).copy(alpha = 0.40f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = Color.White.copy(alpha = 0.65f),
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.TopEnd)
                                .testTag("saved_dialog_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Close saved dialog", "Zamknij okno zapisu"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = tr("Photo saved", "Zdjęcie zapisane"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${savedPhoto.width} × ${savedPhoto.height} px • Pictures/PhotoEnhancer",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    val storyBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFF58529),
                            Color(0xFFDD2A7B),
                            Color(0xFF8134AF),
                        )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .background(storyBrush)
                            .clickable(
                                role = Role.Button,
                                onClick = onShareToInstagramStory,
                            )
                            .testTag("saved_dialog_instagram_story_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = tr("Share to Story", "Udostępnij na Relacji"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenPhoto,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White,
                                containerColor = Color.White.copy(alpha = 0.06f),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("saved_dialog_open_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr("Open", "Otwórz"),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        OutlinedButton(
                            onClick = onShareOther,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White,
                                containerColor = Color.White.copy(alpha = 0.06f),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("saved_dialog_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr("Share", "Udostępnij"),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
