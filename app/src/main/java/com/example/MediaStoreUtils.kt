package com.example

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MediaStoreUtils {

    private const val ALBUM_FOLDER = "PhotoEnhancer"
    private const val SHARE_CACHE_DIR = "shared_images"

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "PhotoEnhancer_$timestamp.jpg"

        return@withContext try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$ALBUM_FOLDER",
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val uri = resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues,
                ) ?: return@withContext Result.failure(
                    IllegalStateException("Unable to create MediaStore entry.")
                )

                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)) {
                            throw IllegalStateException("Failed to encode JPEG image.")
                        }
                    } ?: throw IllegalStateException("Unable to open output stream.")

                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                    Result.success(uri)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    Result.failure(e)
                }
            } else {
                @Suppress("DEPRECATION")
                val picturesDir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES
                )
                val albumDir = File(picturesDir, ALBUM_FOLDER).apply { mkdirs() }
                val outFile = File(albumDir, fileName)

                FileOutputStream(outFile).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)) {
                        throw IllegalStateException("Failed to encode JPEG image.")
                    }
                }

                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(outFile.absolutePath),
                    arrayOf("image/jpeg"),
                    null,
                )
                Result.success(Uri.fromFile(outFile))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prepareShareUri(
        context: Context,
        savedUri: Uri,
    ): Uri = withContext(Dispatchers.IO) {
        try {
            val shareDir = File(context.cacheDir, SHARE_CACHE_DIR).apply { mkdirs() }
            shareDir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
            val shareFile = File(shareDir, "PhotoEnhancer_story_${System.currentTimeMillis()}.jpg")
            val copied = if (savedUri.scheme == "file" && savedUri.path != null) {
                FileInputStream(File(savedUri.path!!)).use { input ->
                    FileOutputStream(shareFile).use { output ->
                        input.copyTo(output)
                    }
                }
                true
            } else {
                context.contentResolver.openInputStream(savedUri)?.use { input ->
                    FileOutputStream(shareFile).use { output ->
                        input.copyTo(output)
                    }
                    true
                } ?: false
            }
            if (copied && shareFile.exists() && shareFile.length() > 0L) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    shareFile,
                )
            } else {
                savedUri
            }
        } catch (_: Exception) {
            savedUri
        }
    }
}
