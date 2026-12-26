package com.example.data

import android.graphics.Color
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class GoboPattern(
    val labelEn: String,
    val labelPl: String,
    val swatchArgb: Long,
) {
    OFF("Off", "Brak", 0xFF3A3C42),
    BLINDS("Blinds", "Żaluzje", 0xFFFFC16B),
    WINDOW_PANE("Window", "Okno", 0xFFFFD89B),
    DIAGONAL_SLATS("Louvers", "Pasy", 0xFFF5A95E),
    SUNBEAM("Beam", "Smuga", 0xFFFFE1A8),
    LEAF_DAPPLED("Leaves", "Liście", 0xFF9ED48A),
    LACE_GRID("Lattice", "Kratka", 0xFFE8C99A),
    ARCH_WINDOW("Arch", "Łuk", 0xFFD9B8FF),
}

enum class GoboTone(
    val labelEn: String,
    val labelPl: String,
    val swatchArgb: Long,
    // Linear-light spectral multiplier for direct sunlit bands
    val litR: Float,
    val litG: Float,
    val litB: Float,
    // Linear-light ambient skylight tint inside shadowed bands
    val shdR: Float,
    val shdG: Float,
    val shdB: Float,
) {
    GOLDEN("Golden", "Złote", 0xFFFFBE64, 1.18f, 0.86f, 0.44f, 0.72f, 0.84f, 1.16f),
    DAYLIGHT("Day", "Dzienne", 0xFFFFF4DE, 1.04f, 1.01f, 0.94f, 0.88f, 0.93f, 1.08f),
    SUNSET("Sunset", "Zachód", 0xFFFF8E57, 1.26f, 0.62f, 0.30f, 0.78f, 0.74f, 1.18f),
    MOONLIGHT("Moon", "Księżyc", 0xFF94BAFF, 0.60f, 0.84f, 1.22f, 0.64f, 0.76f, 1.14f),
    TUNGSTEN("Studio", "Studio", 0xFFFFCFA0, 1.14f, 0.88f, 0.60f, 0.86f, 0.86f, 0.96f),
}

enum class GoboParam(val labelEn: String, val labelPl: String) {
    INTENSITY("Strength", "Siła"),
    MULTIPLY("Multiply", "Mnożenie"),
    SOFTNESS("Softness", "Rozmycie"),
    SCALE("Scale", "Rozmiar"),
    ANGLE("Angle", "Kąt"),
    SHIFT_X("Pos X", "Poz. X"),
    SHIFT_Y("Pos Y", "Poz. Y"),
    SHADOW_DEPTH("Shadows", "Cienie"),
}

/**
 * Non-destructive photorealistic Gobo / Window Light projection state.
 * Includes independent screen-space Horizontal (X) & Vertical (Y) positioning and
 * physical Linear-Light Multiply / Blend realism depth.
 */
@Immutable
data class GoboLightState(
    val pattern: GoboPattern = GoboPattern.OFF,
    val tone: GoboTone = GoboTone.GOLDEN,
    val intensity: Float = 0.72f,
    val multiplyBlend: Float = 0.78f,
    val softness: Float = 0.28f,
    val scale: Float = 0.50f,
    val angleDegrees: Float = -18f,
    val shiftX: Float = 0f,
    val shiftY: Float = 0f,
    val shadowDepth: Float = 0.62f,
) {
    val isModified: Boolean
        get() = pattern != GoboPattern.OFF && (intensity > 0.01f || shadowDepth > 0.01f)

    fun clamped(): GoboLightState = copy(
        intensity = intensity.coerceIn(0f, 1f),
        multiplyBlend = multiplyBlend.coerceIn(0f, 1f),
        softness = softness.coerceIn(0f, 1f),
        scale = scale.coerceIn(0f, 1f),
        angleDegrees = angleDegrees.coerceIn(-90f, 90f),
        shiftX = shiftX.coerceIn(-1f, 1f),
        shiftY = shiftY.coerceIn(-1f, 1f),
        shadowDepth = shadowDepth.coerceIn(0f, 1f),
    )

    fun getParam(param: GoboParam): Float = when (param) {
        GoboParam.INTENSITY -> intensity
        GoboParam.MULTIPLY -> multiplyBlend
        GoboParam.SOFTNESS -> softness
        GoboParam.SCALE -> scale
        GoboParam.ANGLE -> angleDegrees
        GoboParam.SHIFT_X -> shiftX
        GoboParam.SHIFT_Y -> shiftY
        GoboParam.SHADOW_DEPTH -> shadowDepth
    }

    fun withParam(param: GoboParam, value: Float): GoboLightState = when (param) {
        GoboParam.INTENSITY -> copy(intensity = value.coerceIn(0f, 1f))
        GoboParam.MULTIPLY -> copy(multiplyBlend = value.coerceIn(0f, 1f))
        GoboParam.SOFTNESS -> copy(softness = value.coerceIn(0f, 1f))
        GoboParam.SCALE -> copy(scale = value.coerceIn(0f, 1f))
        GoboParam.ANGLE -> copy(angleDegrees = value.coerceIn(-90f, 90f))
        GoboParam.SHIFT_X -> copy(shiftX = value.coerceIn(-1f, 1f))
        GoboParam.SHIFT_Y -> copy(shiftY = value.coerceIn(-1f, 1f))
        GoboParam.SHADOW_DEPTH -> copy(shadowDepth = value.coerceIn(0f, 1f))
    }

    fun paramRange(param: GoboParam): ClosedFloatingPointRange<Float> = when (param) {
        GoboParam.ANGLE -> -90f..90f
        GoboParam.SHIFT_X, GoboParam.SHIFT_Y -> -1f..1f
        else -> 0f..1f
    }

    fun formatParamValue(param: GoboParam): String = when (param) {
        GoboParam.ANGLE -> "${angleDegrees.roundToInt()}°"
        GoboParam.SHIFT_X, GoboParam.SHIFT_Y -> {
            val pct = (getParam(param) * 100f).roundToInt()
            if (pct > 0) "+$pct%" else "$pct%"
        }
        else -> "${(getParam(param) * 100f).roundToInt()}%"
    }

    fun serialize(): String =
        "${pattern.name}|${tone.name}|$intensity|$softness|$scale|$angleDegrees|$shiftX|$shiftY|$shadowDepth|$multiplyBlend"

    companion object {
        fun deserialize(raw: String?): GoboLightState {
            if (raw.isNullOrBlank()) return GoboLightState()
            val parts = raw.split('|')
            return when (parts.size) {
                // Current 10-field format with X/Y shift & linear Multiply blend
                10 -> {
                    val pattern = GoboPattern.entries.firstOrNull { it.name == parts[0] } ?: GoboPattern.OFF
                    val tone = GoboTone.entries.firstOrNull { it.name == parts[1] } ?: GoboTone.GOLDEN
                    GoboLightState(
                        pattern = pattern,
                        tone = tone,
                        intensity = parts[2].toFloatOrNull() ?: 0.72f,
                        softness = parts[3].toFloatOrNull() ?: 0.28f,
                        scale = parts[4].toFloatOrNull() ?: 0.50f,
                        angleDegrees = parts[5].toFloatOrNull() ?: -18f,
                        shiftX = parts[6].toFloatOrNull() ?: 0f,
                        shiftY = parts[7].toFloatOrNull() ?: 0f,
                        shadowDepth = parts[8].toFloatOrNull() ?: 0.62f,
                        multiplyBlend = parts[9].toFloatOrNull() ?: 0.78f,
                    ).clamped()
                }
                // Backward-compatibility with legacy 8-field saved sessions
                8 -> {
                    val pattern = GoboPattern.entries.firstOrNull { it.name == parts[0] } ?: GoboPattern.OFF
                    val tone = GoboTone.entries.firstOrNull { it.name == parts[1] } ?: GoboTone.GOLDEN
                    val legacyShift = parts[6].toFloatOrNull() ?: 0f
                    GoboLightState(
                        pattern = pattern,
                        tone = tone,
                        intensity = parts[2].toFloatOrNull() ?: 0.72f,
                        softness = parts[3].toFloatOrNull() ?: 0.28f,
                        scale = parts[4].toFloatOrNull() ?: 0.50f,
                        angleDegrees = parts[5].toFloatOrNull() ?: -18f,
                        shiftX = legacyShift,
                        shiftY = 0f,
                        shadowDepth = parts[7].toFloatOrNull() ?: 0.62f,
                        multiplyBlend = 0.78f,
                    ).clamped()
                }
                else -> GoboLightState()
            }
        }
    }
}

/**
 * Photorealistic optical Gobo / Window Light projection processor.
 *
 * Physics pipeline:
 * 1. Exact precomputed sRGB <-> Linear-Light LUTs so shadows & highlights obey multiplicative
 *    exposure (real optics multiply irradiance in linear light, not flat sRGB alpha overlays!).
 * 2. Smooth SDF stencil masks with independent screen-space X/Y positioning, rotation & penumbra.
 * 3. Multiplicative blend (`Multiply` + `Soft-Light`) coupled to underlying image luminance:
 *    - Shadowed bands multiply down cleanly with subtle cool skylight bounce, keeping fine texture.
 *    - Sunlit bands multiply exposure upward with spectral color temperature and a gentle
 *      filmic shoulder compressor so bright skin never clips flat white.
 * 4. Subtle local luminance relief cue (soft 3D wrap on cheekbones/folds) & directional falloff.
 * 5. Warm subsurface edge scatter along the sun-to-shadow penumbra boundary on midtone skin.
 */
object GoboLightProcessor {

    private const val LIN_LUT_SIZE = 2048

    private val SRGB_TO_LINEAR = FloatArray(256) { i ->
        val s = i / 255f
        if (s <= 0.04045f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
    }

    private val LINEAR_TO_SRGB = IntArray(LIN_LUT_SIZE + 1) { i ->
        val l = (i.toFloat() / LIN_LUT_SIZE).coerceIn(0f, 1f)
        val s = if (l <= 0.0031308f) l * 12.92f else 1.055f * l.pow(1f / 2.4f) - 0.055f
        (s * 255f).roundToInt().coerceIn(0, 255)
    }

    private inline fun toSrgbByte(linear: Float): Int {
        val idx = (linear.coerceIn(0f, 1f) * LIN_LUT_SIZE).toInt()
        return LINEAR_TO_SRGB[idx]
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val span = (edge1 - edge0).coerceAtLeast(1e-4f)
        val t = ((x - edge0) / span).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun sdRoundRect(px: Float, py: Float, hx: Float, hy: Float, r: Float): Float {
        val qx = abs(px) - hx + r
        val qy = abs(py) - hy + r
        val ox = max(qx, 0f)
        val oy = max(qy, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
    }

    /**
     * Evaluates optical light transmission (0 = deep shadow, 1 = full direct light) at
     * aspect-corrected rotated coordinates (u, v).
     */
    private fun evaluatePattern(
        pattern: GoboPattern,
        u: Float,
        v: Float,
        freq: Float,
        penumbra: Float,
    ): Float = when (pattern) {
        GoboPattern.OFF -> 1f

        GoboPattern.BLINDS -> {
            val phase = v * freq
            val frac = phase - floor(phase)
            val distFromCenter = abs(frac - 0.5f)
            val openingHalf = 0.27f
            val soft = 0.024f + penumbra * 0.22f
            1f - smoothstep(openingHalf - soft, openingHalf + soft, distFromCenter)
        }

        GoboPattern.DIAGONAL_SLATS -> {
            val phase = u * (freq * 0.72f)
            val frac = phase - floor(phase)
            val distFromCenter = abs(frac - 0.5f)
            val openingHalf = 0.24f
            val soft = 0.02f + penumbra * 0.24f
            1f - smoothstep(openingHalf - soft, openingHalf + soft, distFromCenter)
        }

        GoboPattern.WINDOW_PANE -> {
            val sx = u * (freq * 0.34f)
            val sy = v * (freq * 0.34f)
            val frameDist = sdRoundRect(sx, sy, 0.92f, 1.05f, 0.05f)
            val outerMask = 1f - smoothstep(-0.02f - penumbra * 0.28f, 0.02f + penumbra * 0.34f, frameDist)
            val barHalf = 0.075f
            val softBar = 0.018f + penumbra * 0.14f
            val barV = smoothstep(barHalf - softBar, barHalf + softBar, abs(sx))
            val barH = smoothstep(barHalf - softBar, barHalf + softBar, abs(sy))
            outerMask * min(barV, barH)
        }

        GoboPattern.SUNBEAM -> {
            val halfW = (0.34f / (0.6f + freq * 0.075f)).coerceIn(0.11f, 0.58f)
            val soft = 0.03f + penumbra * 0.38f
            val beamX = 1f - smoothstep(halfW - soft, halfW + soft, abs(u))
            val fadeY = smoothstep(-1.15f, -0.35f, v) * (1f - smoothstep(0.60f, 1.30f, v))
            beamX * (0.28f + 0.72f * fadeY)
        }

        GoboPattern.LEAF_DAPPLED -> {
            val s = freq * 0.34f
            val x = u * s
            val y = v * s
            val frondA = sin(x * 3.1f + sin(y * 1.9f) * 1.15f)
            val frondB = sin(y * 2.7f - x * 1.85f + sin(x * 2.3f) * 0.85f)
            val frondC = cos(x * 1.65f + y * 2.15f + 0.7f)
            val canopy = 0.44f * frondA + 0.36f * frondB + 0.28f * frondC
            val soft = 0.08f + penumbra * 0.58f
            smoothstep(-0.08f - soft, 0.16f + soft, canopy)
        }

        GoboPattern.LACE_GRID -> {
            val f = freq * 0.78f
            val p1 = (u + v) * f
            val p2 = (u - v) * f
            val d1 = abs((p1 - floor(p1)) - 0.5f)
            val d2 = abs((p2 - floor(p2)) - 0.5f)
            val barHalf = 0.36f
            val soft = 0.025f + penumbra * 0.20f
            val m1 = 1f - smoothstep(barHalf - soft, barHalf + soft, d1)
            val m2 = 1f - smoothstep(barHalf - soft, barHalf + soft, d2)
            m1 * m2
        }

        GoboPattern.ARCH_WINDOW -> {
            val sx = u * (freq * 0.34f)
            val sy = v * (freq * 0.34f)
            val rectD = sdRoundRect(sx, sy - 0.26f, 0.80f, 0.84f, 0.04f)
            val archD = sqrt(sx * sx + (sy + 0.28f) * (sy + 0.28f)) - 0.80f
            val shellD = min(rectD, archD)
            val outerMask = 1f - smoothstep(-0.02f - penumbra * 0.26f, 0.02f + penumbra * 0.34f, shellD)
            val softBar = 0.018f + penumbra * 0.12f
            val centerPost = smoothstep(0.055f - softBar, 0.055f + softBar, abs(sx))
            val crossBar = smoothstep(0.055f - softBar, 0.055f + softBar, abs(sy + 0.02f))
            outerMask * min(centerPost, crossBar)
        }
    }

    /** Filmic shoulder roll-off in linear light so sunlit skin highlights never clip flat white. */
    private inline fun filmicShoulder(v: Float): Float {
        if (v <= 0.65f) return v
        val over = v - 0.65f
        return 0.65f + (over * 0.35f) / (over + 0.35f)
    }

    fun applyGoboLightInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        state: GoboLightState,
    ) {
        val cfg = state.clamped()
        if (!cfg.isModified || width < 4 || height < 4) return
        if (pixels.size < width * height) return

        val pattern = cfg.pattern
        val tone = cfg.tone
        val intensity = cfg.intensity
        val mulBlend = cfg.multiplyBlend
        val softness = cfg.softness
        val shadowDepth = cfg.shadowDepth

        val freq = when (pattern) {
            GoboPattern.BLINDS -> 10.5f - cfg.scale * 6.5f
            GoboPattern.DIAGONAL_SLATS -> 9.0f - cfg.scale * 5.2f
            GoboPattern.LACE_GRID -> 9.5f - cfg.scale * 5.8f
            GoboPattern.WINDOW_PANE, GoboPattern.ARCH_WINDOW -> 4.6f - cfg.scale * 2.1f
            GoboPattern.SUNBEAM -> 6.0f - cfg.scale * 4.4f
            GoboPattern.LEAF_DAPPLED -> 4.4f - cfg.scale * 2.3f
            GoboPattern.OFF -> 1f
        }

        val angleRad = Math.toRadians(cfg.angleDegrees.toDouble())
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()

        // Screen-space horizontal (X) & vertical (Y) shifts move the pattern strictly
        // left/right and up/down on screen regardless of rotation angle
        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val invScale = 1f / (min(width, height) * 0.5f).coerceAtLeast(1f)
        val screenShiftX = cfg.shiftX * 1.15f
        val screenShiftY = cfg.shiftY * 1.15f

        val litR = tone.litR
        val litG = tone.litG
        val litB = tone.litB
        val shdR = tone.shdR
        val shdG = tone.shdG
        val shdB = tone.shdB

        val isWarmSun = tone != GoboTone.MOONLIGHT
        val shadowCut = (intensity * shadowDepth * 0.82f).coerceIn(0f, 0.88f)
        val sunEvGain = intensity * (0.48f + mulBlend * 0.62f)
        val scatterAmp = if (isWarmSun) intensity * 0.045f * (0.4f + 0.6f * mulBlend) else 0f

        for (y in 0 until height) {
            val syNorm = (y - halfH) * invScale
            val ny = syNorm - screenShiftY
            val rowOff = y * width
            val prevRowOff = max(0, y - 1) * width
            for (x in 0 until width) {
                val sxNorm = (x - halfW) * invScale
                val nx = sxNorm - screenShiftX

                // Rotate shifted screen coordinates into pattern plane
                val u = nx * cosA + ny * sinA
                val v = -nx * sinA + ny * cosA

                val rawMask = evaluatePattern(pattern, u, v, freq, softness)

                // Directional window attenuation so light naturally falls off across the room
                val beamAxis = (sxNorm * sinA - syNorm * cosA).coerceIn(-1.4f, 1.4f)
                val dirFalloff = (1f - 0.16f * (beamAxis + 0.6f)).coerceIn(0.68f, 1.12f)
                val radialFalloff = exp(-0.10f * (sxNorm * sxNorm + syNorm * syNorm)).coerceIn(0.70f, 1f)
                val litMask = (rawMask * radialFalloff).coerceIn(0f, 1f)
                val shadowMask = 1f - litMask

                val idx = rowOff + x
                val px = pixels[idx]
                val lr = SRGB_TO_LINEAR[(px ushr 16) and 0xFF]
                val lg = SRGB_TO_LINEAR[(px ushr 8) and 0xFF]
                val lb = SRGB_TO_LINEAR[px and 0xFF]

                // Local luminance & subtle surface-relief cue from neighboring pixel
                val lumaLin = 0.2126f * lr + 0.7152f * lg + 0.0722f * lb
                val leftPx = pixels[rowOff + max(0, x - 1)]
                val topPx = pixels[prevRowOff + x]
                val leftL = SRGB_TO_LINEAR[(leftPx ushr 16) and 0xFF] * 0.3f +
                    SRGB_TO_LINEAR[(leftPx ushr 8) and 0xFF] * 0.6f
                val topL = SRGB_TO_LINEAR[(topPx ushr 16) and 0xFF] * 0.3f +
                    SRGB_TO_LINEAR[(topPx ushr 8) and 0xFF] * 0.6f
                val gradDot = ((lumaLin - leftL) * cosA + (lumaLin - topL) * sinA).coerceIn(-0.18f, 0.18f)
                val reliefMul = (1f + gradDot * 0.55f * litMask * mulBlend).coerceIn(0.86f, 1.16f)

                // 1. TRUE LINEAR-LIGHT MULTIPLY EXPOSURE MODULATION
                // Shadow band: multiplies linear light down with cool skylight spectral ratio
                val shdFactor = 1f - shadowCut * shadowMask * (0.65f + 0.35f * mulBlend)
                val shdMulR = shdFactor * (1f + (shdR - 1f) * shadowMask * intensity * 0.45f)
                val shdMulG = shdFactor * (1f + (shdG - 1f) * shadowMask * intensity * 0.45f)
                val shdMulB = shdFactor * (1f + (shdB - 1f) * shadowMask * intensity * 0.45f)

                // Sunlit band: multiplies linear exposure upward with warm/cool spectral ratios
                val sunFactor = sunEvGain * litMask * dirFalloff
                val litMulR = 1f + sunFactor * litR
                val litMulG = 1f + sunFactor * litG
                val litMulB = 1f + sunFactor * litB

                // Coupled subject-luminance wrap: light penetrates bright planes gently and leaves deeper crevices dark
                val softWrap = 1f + (0.14f * mulBlend) * (lumaLin - 0.38f) * litMask

                var outR = lr * shdMulR * litMulR * reliefMul * softWrap
                var outG = lg * shdMulG * litMulG * reliefMul * softWrap
                var outB = lb * shdMulB * litMulB * reliefMul * softWrap

                // Optional subtle airy lift when user dials Multiply below 100% (softer milky window haze)
                val hazeShare = (1f - mulBlend) * intensity * 0.08f * litMask
                if (hazeShare > 0.0005f) {
                    outR += hazeShare * litR
                    outG += hazeShare * litG
                    outB += hazeShare * litB
                }

                // 2. Warm subsurface scatter blush right along the sun-to-shadow penumbra edge
                if (scatterAmp > 0.0005f) {
                    val edgeBand = (4f * litMask * shadowMask) * (4f * lumaLin * (1f - lumaLin.coerceAtMost(1f)))
                    val s = scatterAmp * edgeBand
                    outR += s * 0.90f
                    outG += s * 0.28f
                    outB = (outB - s * 0.08f).coerceAtLeast(0f)
                }

                // 3. Gentle ambient skylight bounce floor inside very deep shadows so blacks stay silky
                val shadowFloor = (1f - shadowCut * 0.25f) * 0.008f * shadowMask * intensity
                outR = filmicShoulder(outR + shadowFloor * shdR)
                outG = filmicShoulder(outG + shadowFloor * shdG)
                outB = filmicShoulder(outB + shadowFloor * shdB)

                pixels[idx] = Color.argb(
                    Color.alpha(px),
                    toSrgbByte(outR),
                    toSrgbByte(outG),
                    toSrgbByte(outB),
                )
            }
        }
    }
}
