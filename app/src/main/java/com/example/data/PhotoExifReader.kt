package com.example.data

import android.content.Context
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class PhotoExifInfo(
    val cameraLabel: String? = null,
    val focalLengthMm: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val iso: String? = null,
    val dateTaken: String? = null,
) {
    val hasAnyTag: Boolean
        get() = !cameraLabel.isNullOrBlank() ||
            !focalLengthMm.isNullOrBlank() ||
            !aperture.isNullOrBlank() ||
            !shutterSpeed.isNullOrBlank() ||
            !iso.isNullOrBlank()

    fun formattedCameraLine(): String {
        val raw = cameraLabel?.trim()
        return if (!raw.isNullOrBlank()) raw else "GALLERY EDITION"
    }

    fun formattedSettingsLine(): String {
        val parts = buildList {
            focalLengthMm?.takeIf { it.isNotBlank() }?.let { add(it) }
            aperture?.takeIf { it.isNotBlank() }?.let { add(it) }
            shutterSpeed?.takeIf { it.isNotBlank() }?.let { add(it) }
            iso?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        return if (parts.isNotEmpty()) {
            parts.joinToString("   ")
        } else {
            "NO EXIF DATA"
        }
    }
}

object PhotoExifReader {

    fun readFromUri(context: Context, uri: Uri?): PhotoExifInfo? {
        if (uri == null) return null
        return runCatching {
            val exif = if (uri.scheme == "file" && uri.path != null) {
                ExifInterface(uri.path!!)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream)
                }
            } ?: return null

            val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
            val cameraLabel = when {
                model.isBlank() && make.isBlank() -> null
                model.startsWith(make, ignoreCase = true) -> model
                make.isBlank() -> model
                model.isBlank() -> make
                else -> "$make $model"
            }

            val focal35 = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM)
                ?.toIntOrNull()?.takeIf { it > 0 }
            val focalReal = parseRational(exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH))
                ?.takeIf { it > 0f }
            val focalFormatted = when {
                focal35 != null -> "$focal35 mm"
                focalReal != null -> "${focalReal.roundToInt()} mm"
                else -> null
            }

            val fNumber = parseRational(exif.getAttribute(ExifInterface.TAG_F_NUMBER))
                ?.takeIf { it > 0f }
            val apertureFormatted = fNumber?.let {
                val formatted = if (it % 1f < 0.05f) {
                    it.roundToInt().toString()
                } else {
                    String.format(Locale.US, "%.1f", it)
                }
                "f/$formatted"
            }

            val exposureSec = parseRational(exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME))
                ?.takeIf { it > 0f }
            val shutterFormatted = exposureSec?.let { formatShutterSpeed(it) }

            val isoTag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                exif.getAttribute("PhotographicSensitivity")
                    ?: exif.getAttribute("ISOSpeedRatings")
            } else {
                exif.getAttribute("ISOSpeedRatings")
            }
            val isoFormatted = isoTag?.trim()?.takeIf { it.isNotEmpty() && it != "0" }?.let { "ISO $it" }

            val rawDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            val dateFormatted = formatExifDate(rawDate)

            PhotoExifInfo(
                cameraLabel = cameraLabel,
                focalLengthMm = focalFormatted,
                aperture = apertureFormatted,
                shutterSpeed = shutterFormatted,
                iso = isoFormatted,
                dateTaken = dateFormatted,
            )
        }.getOrNull()
    }

    private fun parseRational(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        return if ('/' in trimmed) {
            val parts = trimmed.split('/')
            if (parts.size == 2) {
                val num = parts[0].trim().toFloatOrNull() ?: return null
                val den = parts[1].trim().toFloatOrNull() ?: return null
                if (den == 0f) null else num / den
            } else {
                null
            }
        } else {
            trimmed.toFloatOrNull()
        }
    }

    private fun formatShutterSpeed(seconds: Float): String = when {
        seconds >= 1f -> {
            if (seconds % 1f < 0.05f) "${seconds.roundToInt()} s"
            else String.format(Locale.US, "%.1f s", seconds)
        }
        seconds > 0f -> {
            val denom = (1f / seconds).roundToInt().coerceAtLeast(1)
            "1/$denom s"
        }
        else -> ""
    }

    private fun formatExifDate(raw: String?): String? {
        if (raw.isNullOrBlank() || raw.length < 10) return null
        // Format: "2026:12:20 14:32:00" -> "20.12.2026"
        val datePart = raw.substring(0, 10)
        val parts = datePart.split(':')
        if (parts.size != 3) return null
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }
}
