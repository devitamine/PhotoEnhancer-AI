package com.example.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ColorGradingZone(val label: String, val labelPl: String) {
    SHADOWS("Shadows", "Cienie"),
    MIDTONES("Midtones", "Półtony"),
    HIGHLIGHTS("Highlights", "Światła"),
}

@Immutable
data class ColorWheelShift(
    val hueDegrees: Float = 0f,
    val saturation: Float = 0f,
    val luminance: Float = 0f,
) {
    val isModified: Boolean
        get() = saturation > 0.01f || abs(luminance) > 0.01f

    fun normalized(): ColorWheelShift {
        var h = hueDegrees % 360f
        if (h < 0f) h += 360f
        return ColorWheelShift(
            hueDegrees = h,
            saturation = saturation.coerceIn(0f, 1f),
            luminance = luminance.coerceIn(-1f, 1f),
        )
    }

    fun rgbUnitOffset(): Triple<Float, Float, Float> {
        if (saturation <= 0.005f) return Triple(0f, 0f, 0f)
        val h = ((hueDegrees % 360f) + 360f) % 360f
        val rad = h * (PI / 180.0)
        // Perceptually smooth RGB unit vector on the color wheel (red=0°, green=120°, blue=240°)
        val rRaw = cos(rad).toFloat()
        val gRaw = cos(rad - 2.0943951).toFloat()
        val bRaw = cos(rad + 2.0943951).toFloat()
        val lumaBias = 0.299f * rRaw + 0.587f * gRaw + 0.114f * bRaw
        return Triple(
            (rRaw - lumaBias) * saturation,
            (gRaw - lumaBias) * saturation,
            (bRaw - lumaBias) * saturation,
        )
    }
}

@Immutable
data class ColorGradingState(
    val shadows: ColorWheelShift = ColorWheelShift(),
    val midtones: ColorWheelShift = ColorWheelShift(),
    val highlights: ColorWheelShift = ColorWheelShift(),
    val balance: Float = 0f,
) {
    val isModified: Boolean
        get() = shadows.isModified || midtones.isModified || highlights.isModified || abs(balance) > 0.01f

    operator fun get(zone: ColorGradingZone): ColorWheelShift = when (zone) {
        ColorGradingZone.SHADOWS -> shadows
        ColorGradingZone.MIDTONES -> midtones
        ColorGradingZone.HIGHLIGHTS -> highlights
    }

    fun withZone(zone: ColorGradingZone, shift: ColorWheelShift): ColorGradingState {
        val clean = shift.normalized()
        return when (zone) {
            ColorGradingZone.SHADOWS -> copy(shadows = clean)
            ColorGradingZone.MIDTONES -> copy(midtones = clean)
            ColorGradingZone.HIGHLIGHTS -> copy(highlights = clean)
        }
    }

    fun serialize(): String = listOf(
        shadows.hueDegrees, shadows.saturation, shadows.luminance,
        midtones.hueDegrees, midtones.saturation, midtones.luminance,
        highlights.hueDegrees, highlights.saturation, highlights.luminance,
        balance,
    ).joinToString(",")

    companion object {
        fun deserialize(raw: String?): ColorGradingState {
            if (raw.isNullOrBlank()) return ColorGradingState()
            val parts = raw.split(",").mapNotNull { it.toFloatOrNull() }
            if (parts.size < 10) return ColorGradingState()
            return ColorGradingState(
                shadows = ColorWheelShift(parts[0], parts[1], parts[2]).normalized(),
                midtones = ColorWheelShift(parts[3], parts[4], parts[5]).normalized(),
                highlights = ColorWheelShift(parts[6], parts[7], parts[8]).normalized(),
                balance = parts[9].coerceIn(-1f, 1f),
            )
        }
    }
}

/**
 * Offline analog & cinema grading processors:
 * - Analog Film Halation / Bloom (warm crimson-amber glow + soft optical scatter around bright lights)
 * - 3-Way Color Grading (Shadows / Midtones / Highlights color wheels + balance pivot)
 */
object AnalogAndGradingProcessor {

    /**
     * Applies luma-preserving 3-way Color Grading (Split Toning for Shadows, Midtones, Highlights).
     * Uses precomputed 256-entry luminance weight LUTs so 4K export stays fast.
     */
    suspend fun applyColorGradingInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        grading: ColorGradingState,
    ) {
        if (!grading.isModified || width <= 0 || height <= 0) return

        val shadShift = grading.shadows
        val midShift = grading.midtones
        val highShift = grading.highlights
        val bal = grading.balance.coerceIn(-1f, 1f) * 0.24f

        val (sr, sg, sb) = shadShift.rgbUnitOffset()
        val (mr, mg, mb) = midShift.rgbUnitOffset()
        val (hr, hg, hb) = highShift.rgbUnitOffset()

        val sLum = shadShift.luminance * 34f
        val mLum = midShift.luminance * 30f
        val hLum = highShift.luminance * 34f

        // Precompute smooth overlapping 256-entry tonal masks centered around balance-shifted pivot
        val sWeightLut = FloatArray(256)
        val mWeightLut = FloatArray(256)
        val hWeightLut = FloatArray(256)
        val pivot = (0.5f - bal).coerceIn(0.24f, 0.76f)
        for (bin in 0..255) {
            val yN = bin / 255f
            val sW = ((pivot + 0.14f - yN) / (pivot + 0.14f)).coerceIn(0f, 1f).pow(1.45f)
            val hW = ((yN - (pivot - 0.14f)) / (1f - (pivot - 0.14f))).coerceIn(0f, 1f).pow(1.45f)
            val midDist = abs(yN - pivot) / 0.44f
            val mW = (1f - midDist).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
            // Soft guard on deep crushed black/pure white so shadows don't muddy & whites stay clean
            val toeGuard = (yN / 0.08f).coerceIn(0.22f, 1f)
            val capGuard = ((1f - yN) / 0.10f).coerceIn(0.25f, 1f)
            sWeightLut[bin] = sW * toeGuard
            mWeightLut[bin] = mW
            hWeightLut[bin] = hW * capGuard
        }

        val tintGain = 42f
        val total = width * height
        for (i in 0 until total) {
            if ((i and 16383) == 0) currentCoroutineContext().ensureActive()
            val c = pixels[i]
            val r = ((c ushr 16) and 0xFF).toFloat()
            val g = ((c ushr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()
            val y = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)

            val sw = sWeightLut[y]
            val mw = mWeightLut[y]
            val hw = hWeightLut[y]

            val lumDelta = sw * sLum + mw * mLum + hw * hLum
            val dr = (sw * sr + mw * mr + hw * hr) * tintGain + lumDelta
            val dg = (sw * sg + mw * mg + hw * hg) * tintGain + lumDelta
            val db = (sw * sb + mw * mb + hw * hb) * tintGain + lumDelta

            val outR = (r + dr).roundToInt().coerceIn(0, 255)
            val outG = (g + dg).roundToInt().coerceIn(0, 255)
            val outB = (b + db).roundToInt().coerceIn(0, 255)
            pixels[i] = (c and 0xFF000000.toInt()) or (outR shl 16) or (outG shl 8) or outB
        }
    }

    /**
     * Synthesizes CineStill-style crimson-amber film halation plus silky highlight bloom.
     * Operates on a downsampled highlight map for smooth wide optical falloff at real-time speed.
     */
    suspend fun applyHalationAndBloomInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        halationLevel: Float,
    ) {
        val level = halationLevel.coerceIn(0f, 1f)
        if (level <= 0.01f || width < 8 || height < 8) return

        val maxGridDim = 180
        val scale = maxGridDim.toFloat() / max(width, height).toFloat()
        val gW = if (scale < 1f) (width * scale).roundToInt().coerceAtLeast(16) else width
        val gH = if (scale < 1f) (height * scale).roundToInt().coerceAtLeast(16) else height
        val gTotal = gW * gH

        val tightHalo = FloatArray(gTotal)
        val wideBloom = FloatArray(gTotal)

        val thresh = 0.62f - level * 0.14f
        val invSpan = 1f / (1f - thresh).coerceAtLeast(0.18f)

        for (gy in 0 until gH) {
            val sy = (gy * (height - 1) / max(1, gH - 1)).coerceIn(0, height - 1)
            val srcRow = sy * width
            val dstRow = gy * gW
            for (gx in 0 until gW) {
                val sx = (gx * (width - 1) / max(1, gW - 1)).coerceIn(0, width - 1)
                val c = pixels[srcRow + sx]
                val r = ((c ushr 16) and 0xFF) / 255f
                val g = ((c ushr 8) and 0xFF) / 255f
                val b = (c and 0xFF) / 255f
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val peak = max(luma, max(r, max(g, b)) * 0.90f)
                if (peak > thresh) {
                    val t = ((peak - thresh) * invSpan).coerceIn(0f, 1f)
                    val energy = t * t * (3f - 2f * t)
                    val idx = dstRow + gx
                    tightHalo[idx] = energy
                    wideBloom[idx] = energy
                }
            }
        }

        // Two-pass separable box blur closely approximates Gaussian glow (tight crimson halo + wide optical bloom)
        val tightR = max(2, (min(gW, gH) * 0.024f).roundToInt())
        val wideR = max(5, (min(gW, gH) * 0.072f).roundToInt())
        boxBlurSeparable(tightHalo, gW, gH, tightR)
        boxBlurSeparable(tightHalo, gW, gH, tightR)
        boxBlurSeparable(wideBloom, gW, gH, wideR)
        boxBlurSeparable(wideBloom, gW, gH, wideR)

        val haloStrength = level * 0.62f
        val bloomStrength = level * 0.34f
        val invMaxX = (gW - 1).toFloat() / max(1, width - 1).toFloat()
        val invMaxY = (gH - 1).toFloat() / max(1, height - 1).toFloat()

        for (y in 0 until height) {
            if ((y and 31) == 0) currentCoroutineContext().ensureActive()
            val gyF = y * invMaxY
            val gy0 = gyF.toInt().coerceIn(0, gH - 1)
            val gy1 = (gy0 + 1).coerceAtMost(gH - 1)
            val fy = gyF - gy0
            val fy0 = 1f - fy
            val gRow0 = gy0 * gW
            val gRow1 = gy1 * gW
            val row = y * width

            for (x in 0 until width) {
                val gxF = x * invMaxX
                val gx0 = gxF.toInt().coerceIn(0, gW - 1)
                val gx1 = (gx0 + 1).coerceAtMost(gW - 1)
                val fx = gxF - gx0
                val fx0 = 1f - fx

                val i00 = gRow0 + gx0
                val i10 = gRow0 + gx1
                val i01 = gRow1 + gx0
                val i11 = gRow1 + gx1

                val w00 = fx0 * fy0
                val w10 = fx * fy0
                val w01 = fx0 * fy
                val w11 = fx * fy

                val hVal = tightHalo[i00] * w00 + tightHalo[i10] * w10 + tightHalo[i01] * w01 + tightHalo[i11] * w11
                val bVal = wideBloom[i00] * w00 + wideBloom[i10] * w10 + wideBloom[i01] * w01 + wideBloom[i11] * w11
                if (hVal < 0.004f && bVal < 0.004f) continue

                val idx = row + x
                val c = pixels[idx]
                val rN = ((c ushr 16) and 0xFF) / 255f
                val gN = ((c ushr 8) and 0xFF) / 255f
                val bN = (c and 0xFF) / 255f

                // Warm red-orange analog halation + delicate creamy highlight bloom (screen blend prevents flat clipping)
                val addR = (hVal * haloStrength * 1.00f + bVal * bloomStrength * 0.96f).coerceIn(0f, 0.92f)
                val addG = (hVal * haloStrength * 0.30f + bVal * bloomStrength * 0.86f).coerceIn(0f, 0.85f)
                val addB = (hVal * haloStrength * 0.11f + bVal * bloomStrength * 0.68f).coerceIn(0f, 0.78f)

                val outR = (1f - (1f - rN) * (1f - addR)).let { (it * 255f).roundToInt().coerceIn(0, 255) }
                val outG = (1f - (1f - gN) * (1f - addG)).let { (it * 255f).roundToInt().coerceIn(0, 255) }
                val outB = (1f - (1f - bN) * (1f - addB)).let { (it * 255f).roundToInt().coerceIn(0, 255) }
                pixels[idx] = (c and 0xFF000000.toInt()) or (outR shl 16) or (outG shl 8) or outB
            }
        }
    }

    private fun boxBlurSeparable(data: FloatArray, width: Int, height: Int, radius: Int) {
        if (radius <= 0 || width <= 1 || height <= 1) return
        val temp = FloatArray(width * height)
        val win = (radius * 2 + 1).toFloat()

        for (y in 0 until height) {
            val row = y * width
            var sum = 0f
            for (k in -radius..radius) {
                sum += data[row + k.coerceIn(0, width - 1)]
            }
            for (x in 0 until width) {
                temp[row + x] = sum / win
                val removeIdx = (x - radius).coerceIn(0, width - 1)
                val addIdx = (x + radius + 1).coerceIn(0, width - 1)
                sum += data[row + addIdx] - data[row + removeIdx]
            }
        }

        for (x in 0 until width) {
            var sum = 0f
            for (k in -radius..radius) {
                sum += temp[k.coerceIn(0, height - 1) * width + x]
            }
            for (y in 0 until height) {
                data[y * width + x] = sum / win
                val removeIdx = (y - radius).coerceIn(0, height - 1)
                val addIdx = (y + radius + 1).coerceIn(0, height - 1)
                sum += temp[addIdx * width + x] - temp[removeIdx * width + x]
            }
        }
    }
}
