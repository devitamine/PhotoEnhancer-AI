package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color as ComposeColor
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
import kotlin.math.sqrt

enum class HslChannel(
    val shortLabel: String,
    val fullLabel: String,
    val centerHueDeg: Float,
    val swatchColor: ComposeColor,
) {
    RED("Red", "Red", 0f, ComposeColor(0xFFE53935)),
    ORANGE("Org", "Orange", 30f, ComposeColor(0xFFFB8C00)),
    YELLOW("Yel", "Yellow", 60f, ComposeColor(0xFFFDD835)),
    GREEN("Grn", "Green", 120f, ComposeColor(0xFF43A047)),
    CYAN("Cyn", "Cyan", 180f, ComposeColor(0xFF00ACC1)),
    BLUE("Blu", "Blue", 240f, ComposeColor(0xFF1E88E5)),
    PURPLE("Prp", "Purple", 278f, ComposeColor(0xFF8E24AA)),
    MAGENTA("Mag", "Magenta", 322f, ComposeColor(0xFFD81B60)),
}

enum class HslComponent(val label: String) {
    HUE("Hue"),
    SATURATION("Sat"),
    LUMINANCE("Lum"),
}

@Immutable
data class HslChannelAdjust(
    val hue: Float = 0f,
    val saturation: Float = 0f,
    val luminance: Float = 0f,
) {
    val isModified: Boolean
        get() = abs(hue) > 0.01f || abs(saturation) > 0.01f || abs(luminance) > 0.01f
}

@Immutable
data class HslMixerState(
    val red: HslChannelAdjust = HslChannelAdjust(),
    val orange: HslChannelAdjust = HslChannelAdjust(),
    val yellow: HslChannelAdjust = HslChannelAdjust(),
    val green: HslChannelAdjust = HslChannelAdjust(),
    val cyan: HslChannelAdjust = HslChannelAdjust(),
    val blue: HslChannelAdjust = HslChannelAdjust(),
    val purple: HslChannelAdjust = HslChannelAdjust(),
    val magenta: HslChannelAdjust = HslChannelAdjust(),
) {
    val isModified: Boolean
        get() = red.isModified ||
            orange.isModified ||
            yellow.isModified ||
            green.isModified ||
            cyan.isModified ||
            blue.isModified ||
            purple.isModified ||
            magenta.isModified

    operator fun get(channel: HslChannel): HslChannelAdjust = when (channel) {
        HslChannel.RED -> red
        HslChannel.ORANGE -> orange
        HslChannel.YELLOW -> yellow
        HslChannel.GREEN -> green
        HslChannel.CYAN -> cyan
        HslChannel.BLUE -> blue
        HslChannel.PURPLE -> purple
        HslChannel.MAGENTA -> magenta
    }

    fun withChannel(channel: HslChannel, adjust: HslChannelAdjust): HslMixerState {
        val clamped = HslChannelAdjust(
            hue = adjust.hue.coerceIn(-1f, 1f),
            saturation = adjust.saturation.coerceIn(-1f, 1f),
            luminance = adjust.luminance.coerceIn(-1f, 1f),
        )
        return when (channel) {
            HslChannel.RED -> copy(red = clamped)
            HslChannel.ORANGE -> copy(orange = clamped)
            HslChannel.YELLOW -> copy(yellow = clamped)
            HslChannel.GREEN -> copy(green = clamped)
            HslChannel.CYAN -> copy(cyan = clamped)
            HslChannel.BLUE -> copy(blue = clamped)
            HslChannel.PURPLE -> copy(purple = clamped)
            HslChannel.MAGENTA -> copy(magenta = clamped)
        }
    }

    fun isChannelModified(channel: HslChannel): Boolean = get(channel).isModified

    fun serialize(): String = HslChannel.entries.joinToString(";") { ch ->
        val a = get(ch)
        "${a.hue},${a.saturation},${a.luminance}"
    }

    companion object {
        fun deserialize(raw: String?): HslMixerState {
            if (raw.isNullOrBlank()) return HslMixerState()
            val parts = raw.split(";")
            if (parts.size != HslChannel.entries.size) return HslMixerState()
            var state = HslMixerState()
            HslChannel.entries.forEachIndexed { idx, ch ->
                val nums = parts[idx].split(",")
                if (nums.size == 3) {
                    val h = nums[0].toFloatOrNull() ?: 0f
                    val s = nums[1].toFloatOrNull() ?: 0f
                    val l = nums[2].toFloatOrNull() ?: 0f
                    state = state.withChannel(ch, HslChannelAdjust(h, s, l))
                }
            }
            return state
        }
    }
}

enum class LocalMaskKind(val shortLabel: String, val fullLabel: String, val shortLabelPl: String) {
    LINEAR("Linear", "Linear Gradient (ND)", "Liniowa"),
    RADIAL("Radial", "Radial Mask (Oval)", "Radialna"),
}

enum class LocalMaskParam(val label: String, val shortLabel: String, val shortLabelPl: String) {
    EXPOSURE("Exposure", "Exp", "Eksp."),
    CONTRAST("Contrast", "Contrast", "Kontrast"),
    TEMPERATURE("Temp", "Temp", "Temp"),
    SATURATION("Saturation", "Sat", "Nasyc."),
    FEATHER("Feather", "Feather", "Wtapianie"),
}

@Immutable
data class LinearMaskState(
    val enabled: Boolean = false,
    val startX: Float = 0.5f,
    val startY: Float = 0.14f,
    val endX: Float = 0.5f,
    val endY: Float = 0.54f,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val temperature: Float = 0f,
    val saturation: Float = 0f,
) {
    val hasAdjustment: Boolean
        get() = abs(exposure) > 0.01f ||
            abs(contrast) > 0.01f ||
            abs(temperature) > 0.01f ||
            abs(saturation) > 0.01f

    val hasActiveEffect: Boolean get() = enabled && hasAdjustment

    fun getParam(param: LocalMaskParam): Float = when (param) {
        LocalMaskParam.EXPOSURE -> exposure
        LocalMaskParam.CONTRAST -> contrast
        LocalMaskParam.TEMPERATURE -> temperature
        LocalMaskParam.SATURATION -> saturation
        LocalMaskParam.FEATHER -> 0f
    }

    fun withParam(param: LocalMaskParam, value: Float): LinearMaskState {
        if (param == LocalMaskParam.FEATHER) return this
        val c = value.coerceIn(-1f, 1f)
        val autoEnable = if (abs(c) > 0.01f) true else enabled
        return when (param) {
            LocalMaskParam.EXPOSURE -> copy(enabled = autoEnable, exposure = c)
            LocalMaskParam.CONTRAST -> copy(enabled = autoEnable, contrast = c)
            LocalMaskParam.TEMPERATURE -> copy(enabled = autoEnable, temperature = c)
            LocalMaskParam.SATURATION -> copy(enabled = autoEnable, saturation = c)
            LocalMaskParam.FEATHER -> this
        }
    }
}

@Immutable
data class RadialMaskState(
    val enabled: Boolean = false,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.45f,
    val radiusX: Float = 0.30f,
    val radiusY: Float = 0.34f,
    val rotationDegrees: Float = 0f,
    val feather: Float = 0.58f,
    val invert: Boolean = false,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val temperature: Float = 0f,
    val saturation: Float = 0f,
) {
    val hasAdjustment: Boolean
        get() = abs(exposure) > 0.01f ||
            abs(contrast) > 0.01f ||
            abs(temperature) > 0.01f ||
            abs(saturation) > 0.01f

    val hasActiveEffect: Boolean get() = enabled && hasAdjustment

    fun getParam(param: LocalMaskParam): Float = when (param) {
        LocalMaskParam.EXPOSURE -> exposure
        LocalMaskParam.CONTRAST -> contrast
        LocalMaskParam.TEMPERATURE -> temperature
        LocalMaskParam.SATURATION -> saturation
        LocalMaskParam.FEATHER -> feather
    }

    fun withParam(param: LocalMaskParam, value: Float): RadialMaskState {
        if (param == LocalMaskParam.FEATHER) {
            return copy(feather = value.coerceIn(0.05f, 0.95f))
        }
        val c = value.coerceIn(-1f, 1f)
        val autoEnable = if (abs(c) > 0.01f) true else enabled
        return when (param) {
            LocalMaskParam.EXPOSURE -> copy(enabled = autoEnable, exposure = c)
            LocalMaskParam.CONTRAST -> copy(enabled = autoEnable, contrast = c)
            LocalMaskParam.TEMPERATURE -> copy(enabled = autoEnable, temperature = c)
            LocalMaskParam.SATURATION -> copy(enabled = autoEnable, saturation = c)
            LocalMaskParam.FEATHER -> this
        }
    }

    companion object {
        fun normalizeAngle(deg: Float): Float {
            var a = deg % 360f
            if (a > 180f) a -= 360f
            if (a <= -180f) a += 360f
            return if (abs(a) < 0.05f) 0f else a
        }
    }
}

/**
 * Offline Pro studio engines:
 * - Precision 8-channel HSL Color Mixer
 * - Linear Gradient (ND Filter) & Radial Spot/Vignette Local Masks
 * - Zero-black-corner smooth Horizon Straightening with inscribed auto-fill zoom
 */
object ProColorAndMaskProcessor {

    private val CHANNEL_HUES = floatArrayOf(0f, 30f, 60f, 120f, 180f, 240f, 278f, 322f)

    fun computeAutoFillZoom(width: Int, height: Int, degrees: Float): Float {
        val clampedDeg = degrees.coerceIn(-25f, 25f)
        val absDeg = abs(clampedDeg)
        if (absDeg <= 0.02f || width <= 0 || height <= 0) return 1f
        val rad = absDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val w = width.toFloat()
        val h = height.toFloat()
        val aspectMax = max(w / h, h / w)
        return (cosA + aspectMax * sinA) * 1.003f
    }

    fun straightenBitmapWithAutoCrop(source: Bitmap, degrees: Float): Bitmap {
        val clamped = degrees.coerceIn(-25f, 25f)
        if (abs(clamped) <= 0.04f) return source

        val w = source.width
        val h = source.height
        val zoom = computeAutoFillZoom(w, h, clamped)
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val matrix = Matrix().apply {
            postTranslate(-w * 0.5f, -h * 0.5f)
            postRotate(clamped)
            postScale(zoom, zoom)
            postTranslate(w * 0.5f, h * 0.5f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return result
    }

    suspend fun applyHslMixerInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        hslMixer: HslMixerState,
    ) {
        if (!hslMixer.isModified || width <= 0 || height <= 0) return

        val hueShift = FloatArray(8)
        val satShift = FloatArray(8)
        val lumShift = FloatArray(8)
        HslChannel.entries.forEachIndexed { idx, ch ->
            val a = hslMixer[ch]
            hueShift[idx] = a.hue.coerceIn(-1f, 1f)
            satShift[idx] = a.saturation.coerceIn(-1f, 1f)
            lumShift[idx] = a.luminance.coerceIn(-1f, 1f)
        }

        val total = width * height
        for (i in 0 until total) {
            if ((i and 16383) == 0) currentCoroutineContext().ensureActive()

            val c = pixels[i]
            val r = ((c ushr 16) and 0xFF) / 255f
            val g = ((c ushr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            if (delta < 0.006f) continue

            val l = (maxC + minC) * 0.5f
            val denom = 1f - abs(2f * l - 1f)
            val s = if (denom > 0.0001f) (delta / denom).coerceIn(0f, 1f) else 0f
            val chromaGate = ((s - 0.025f) / 0.11f).coerceIn(0f, 1f)
            if (chromaGate <= 0.005f) continue

            var hDeg = when (maxC) {
                r -> ((g - b) / delta).let { if (it < 0f) it + 6f else it } * 60f
                g -> ((b - r) / delta + 2f) * 60f
                else -> ((r - g) / delta + 4f) * 60f
            }
            if (hDeg >= 360f) hDeg -= 360f
            if (hDeg < 0f) hDeg += 360f

            // Find surrounding 2 hue channels and interpolate smoothly
            val idx0: Int
            val idx1: Int
            val t: Float
            when {
                hDeg < CHANNEL_HUES[1] -> {
                    idx0 = 0; idx1 = 1
                    t = (hDeg - CHANNEL_HUES[0]) / (CHANNEL_HUES[1] - CHANNEL_HUES[0])
                }
                hDeg < CHANNEL_HUES[2] -> {
                    idx0 = 1; idx1 = 2
                    t = (hDeg - CHANNEL_HUES[1]) / (CHANNEL_HUES[2] - CHANNEL_HUES[1])
                }
                hDeg < CHANNEL_HUES[3] -> {
                    idx0 = 2; idx1 = 3
                    t = (hDeg - CHANNEL_HUES[2]) / (CHANNEL_HUES[3] - CHANNEL_HUES[2])
                }
                hDeg < CHANNEL_HUES[4] -> {
                    idx0 = 3; idx1 = 4
                    t = (hDeg - CHANNEL_HUES[3]) / (CHANNEL_HUES[4] - CHANNEL_HUES[3])
                }
                hDeg < CHANNEL_HUES[5] -> {
                    idx0 = 4; idx1 = 5
                    t = (hDeg - CHANNEL_HUES[4]) / (CHANNEL_HUES[5] - CHANNEL_HUES[4])
                }
                hDeg < CHANNEL_HUES[6] -> {
                    idx0 = 5; idx1 = 6
                    t = (hDeg - CHANNEL_HUES[5]) / (CHANNEL_HUES[6] - CHANNEL_HUES[5])
                }
                hDeg < CHANNEL_HUES[7] -> {
                    idx0 = 6; idx1 = 7
                    t = (hDeg - CHANNEL_HUES[6]) / (CHANNEL_HUES[7] - CHANNEL_HUES[6])
                }
                else -> {
                    idx0 = 7; idx1 = 0
                    t = (hDeg - CHANNEL_HUES[7]) / (360f - CHANNEL_HUES[7])
                }
            }
            val w1 = t * t * (3f - 2f * t)
            val w0 = 1f - w1

            val dh = (hueShift[idx0] * w0 + hueShift[idx1] * w1) * chromaGate
            val ds = (satShift[idx0] * w0 + satShift[idx1] * w1) * chromaGate
            val dl = (lumShift[idx0] * w0 + lumShift[idx1] * w1) * chromaGate
            if (abs(dh) < 0.003f && abs(ds) < 0.003f && abs(dl) < 0.003f) continue

            var outH = (hDeg + dh * 34f) % 360f
            if (outH < 0f) outH += 360f

            val outS = if (ds >= 0f) {
                (s + (1f - s) * ds * 0.80f).coerceIn(0f, 1f)
            } else {
                (s * (1f + ds * 0.94f)).coerceIn(0f, 1f)
            }

            val outL = if (dl >= 0f) {
                // Midtone-weighted luminance lift avoids washing out black borders or pure white highlights
                val bell = 4f * l * (1f - l)
                (l + (1f - l) * dl * (0.20f + 0.44f * bell)).coerceIn(0f, 1f)
            } else {
                (l * (1f + dl * 0.60f)).coerceIn(0f, 1f)
            }

            val chromaOut = (1f - abs(2f * outL - 1f)) * outS
            val hp = outH / 60f
            val xVal = chromaOut * (1f - abs(hp % 2f - 1f))
            val m = outL - chromaOut * 0.5f

            val (rf, gf, bf) = when {
                hp < 1f -> Triple(chromaOut, xVal, 0f)
                hp < 2f -> Triple(xVal, chromaOut, 0f)
                hp < 3f -> Triple(0f, chromaOut, xVal)
                hp < 4f -> Triple(0f, xVal, chromaOut)
                hp < 5f -> Triple(xVal, 0f, chromaOut)
                else -> Triple(chromaOut, 0f, xVal)
            }

            val outR = ((rf + m) * 255f).roundToInt().coerceIn(0, 255)
            val outG = ((gf + m) * 255f).roundToInt().coerceIn(0, 255)
            val outB = ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.argb(Color.alpha(c), outR, outG, outB)
        }
    }

    suspend fun applyLocalMasksInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        linearMask: LinearMaskState,
        radialMask: RadialMaskState,
    ) {
        val hasLinear = linearMask.hasActiveEffect
        val hasRadial = radialMask.hasActiveEffect
        if ((!hasLinear && !hasRadial) || width < 2 || height < 2) return

        val invW = 1f / max(1, width - 1).toFloat()
        val invH = 1f / max(1, height - 1).toFloat()

        // Linear vector constants
        val lVx = linearMask.endX - linearMask.startX
        val lVy = linearMask.endY - linearMask.startY
        val lLenSq = (lVx * lVx + lVy * lVy).coerceAtLeast(0.0004f)
        val lInvLenSq = 1f / lLenSq
        val lExpGain = 2f.pow(linearMask.exposure.coerceIn(-1f, 1f) * 1.10f)
        val lCon = linearMask.contrast.coerceIn(-1f, 1f)
        val lTemp = linearMask.temperature.coerceIn(-1f, 1f)
        val lSat = linearMask.saturation.coerceIn(-1f, 1f)

        // Radial rotated ellipse constants in isotropic pixel space
        val wF = width.toFloat()
        val hF = height.toFloat()
        val rCxPx = radialMask.centerX * wF
        val rCyPx = radialMask.centerY * hF
        val rInvRxPx = 1f / (radialMask.radiusX * wF).coerceAtLeast(8f)
        val rInvRyPx = 1f / (radialMask.radiusY * hF).coerceAtLeast(8f)
        val rRotRad = radialMask.rotationDegrees * (PI / 180.0)
        val rCos = cos(rRotRad).toFloat()
        val rSin = sin(rRotRad).toFloat()
        val rInner = (1f - radialMask.feather.coerceIn(0.05f, 0.95f) * 0.85f).coerceIn(0.04f, 0.92f)
        val rInvBand = 1f / (1f - rInner).coerceAtLeast(0.02f)
        val rExpGain = 2f.pow(radialMask.exposure.coerceIn(-1f, 1f) * 1.10f)
        val rCon = radialMask.contrast.coerceIn(-1f, 1f)
        val rTemp = radialMask.temperature.coerceIn(-1f, 1f)
        val rSat = radialMask.saturation.coerceIn(-1f, 1f)

        for (yPos in 0 until height) {
            if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
            val yNorm = yPos * invH
            val row = yPos * width

            val lBaseY = (yNorm - linearMask.startY) * lVy
            val pxDy = yPos.toFloat() - rCyPx
            val rBaseU = pxDy * rSin
            val rBaseV = pxDy * rCos

            for (xPos in 0 until width) {
                val xNorm = xPos * invW
                var wLin = 0f
                if (hasLinear) {
                    val t = ((xNorm - linearMask.startX) * lVx + lBaseY) * lInvLenSq
                    wLin = when {
                        t <= 0f -> 1f
                        t >= 1f -> 0f
                        else -> {
                            val u = 1f - t
                            u * u * (3f - 2f * u)
                        }
                    }
                }

                var wRad = 0f
                if (hasRadial) {
                    val pxDx = xPos.toFloat() - rCxPx
                    val rotX = (pxDx * rCos + rBaseU) * rInvRxPx
                    val rotY = (-pxDx * rSin + rBaseV) * rInvRyPx
                    val d = sqrt(rotX * rotX + rotY * rotY)
                    val inside = when {
                        d <= rInner -> 1f
                        d >= 1f -> 0f
                        else -> {
                            val u = 1f - (d - rInner) * rInvBand
                            u * u * (3f - 2f * u)
                        }
                    }
                    wRad = if (radialMask.invert) 1f - inside else inside
                }

                if (wLin <= 0.004f && wRad <= 0.004f) continue

                val idx = row + xPos
                val c = pixels[idx]
                var r = ((c ushr 16) and 0xFF).toFloat()
                var g = ((c ushr 8) and 0xFF).toFloat()
                var b = (c and 0xFF).toFloat()

                for (pass in 0..1) {
                    val weight = if (pass == 0) wLin else wRad
                    if (weight <= 0.004f) continue
                    val expRaw = if (pass == 0) linearMask.exposure else radialMask.exposure
                    val expGain = if (pass == 0) lExpGain else rExpGain
                    val contrast = if (pass == 0) lCon else rCon
                    val temperature = if (pass == 0) lTemp else rTemp
                    val saturation = if (pass == 0) lSat else rSat

                    if (abs(expRaw) > 0.01f) {
                        val lumaN = ((0.299f * r + 0.587f * g + 0.114f * b) / 255f).coerceIn(0f, 1f)
                        val rolloff = if (expRaw > 0f) (1f - lumaN * lumaN * 0.42f) else 1f
                        val blendedGain = 1f + (expGain - 1f) * weight * rolloff
                        val offsetLift = if (expRaw > 0f) expRaw * 10f * weight * (1f - lumaN) else 0f
                        r = (r * blendedGain + offsetLift).coerceIn(0f, 255f)
                        g = (g * blendedGain + offsetLift).coerceIn(0f, 255f)
                        b = (b * blendedGain + offsetLift).coerceIn(0f, 255f)
                    }

                    if (abs(contrast) > 0.01f) {
                        val y = 0.299f * r + 0.587f * g + 0.114f * b
                        if (y > 1f) {
                            val yN = (y / 255f).coerceIn(0f, 1f)
                            val s = yN * yN * (3f - 2f * yN)
                            val targetY = (y + (s * 255f - y) * contrast * 0.90f * weight).coerceIn(0f, 255f)
                            val scale = (targetY / y).coerceIn(0.45f, 1.85f)
                            r = (r * scale).coerceIn(0f, 255f)
                            g = (g * scale).coerceIn(0f, 255f)
                            b = (b * scale).coerceIn(0f, 255f)
                        }
                    }

                    if (abs(temperature) > 0.01f) {
                        val t = temperature * weight
                        val origY = 0.299f * r + 0.587f * g + 0.114f * b
                        val rG = if (t >= 0f) 1f + t * 0.16f else 1f + t * 0.14f
                        val gG = if (t >= 0f) 1f + t * 0.03f else 1f - t * 0.02f
                        val bG = 1f - t * 0.17f
                        r *= rG; g *= gG; b *= bG
                        val shiftedY = 0.299f * r + 0.587f * g + 0.114f * b
                        if (shiftedY > 1f && origY > 1f) {
                            val lumaNorm = 0.35f + 0.65f * (origY / shiftedY)
                            r *= lumaNorm; g *= lumaNorm; b *= lumaNorm
                        }
                        r = r.coerceIn(0f, 255f)
                        g = g.coerceIn(0f, 255f)
                        b = b.coerceIn(0f, 255f)
                    }

                    if (abs(saturation) > 0.01f) {
                        val y = 0.299f * r + 0.587f * g + 0.114f * b
                        val sScale = if (saturation > 0f) 1f + saturation * 0.72f * weight else 1f + saturation * 0.85f * weight
                        r = (y + (r - y) * sScale).coerceIn(0f, 255f)
                        g = (y + (g - y) * sScale).coerceIn(0f, 255f)
                        b = (y + (b - y) * sScale).coerceIn(0f, 255f)
                    }
                }

                pixels[idx] = Color.argb(
                    Color.alpha(c),
                    r.roundToInt().coerceIn(0, 255),
                    g.roundToInt().coerceIn(0, 255),
                    b.roundToInt().coerceIn(0, 255),
                )
            }
        }
    }
}
