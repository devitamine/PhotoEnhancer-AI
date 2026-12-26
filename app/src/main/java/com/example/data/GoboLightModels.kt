package com.example.data

import android.graphics.Color
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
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
    // Lit-area additive/soft-light tint (0..1)
    val litR: Float,
    val litG: Float,
    val litB: Float,
    // Shadow-area ambient fill tint (0..1)
    val shdR: Float,
    val shdG: Float,
    val shdB: Float,
) {
    GOLDEN("Golden", "Złote", 0xFFFFBE64, 1.00f, 0.80f, 0.46f, 0.34f, 0.46f, 0.68f),
    DAYLIGHT("Day", "Dzienne", 0xFFFFF4DE, 1.00f, 0.98f, 0.92f, 0.48f, 0.54f, 0.64f),
    SUNSET("Sunset", "Zachód", 0xFFFF8E57, 1.00f, 0.56f, 0.32f, 0.36f, 0.34f, 0.62f),
    MOONLIGHT("Moon", "Księżyc", 0xFF94BAFF, 0.62f, 0.80f, 1.00f, 0.18f, 0.24f, 0.42f),
    TUNGSTEN("Studio", "Studio", 0xFFFFCFA0, 1.00f, 0.84f, 0.64f, 0.42f, 0.42f, 0.46f),
}

enum class GoboParam(val labelEn: String, val labelPl: String) {
    INTENSITY("Strength", "Siła"),
    SOFTNESS("Softness", "Rozmycie"),
    SCALE("Scale", "Rozmiar"),
    ANGLE("Angle", "Kąt"),
    SHIFT("Position", "Pozycja"),
    SHADOW_DEPTH("Shadows", "Cienie"),
}

/**
 * Non-destructive photorealistic Gobo / Window Light projection state.
 * Default angle (-18°) & shift (0) places natural angled afternoon sunlight right across the subject.
 */
@Immutable
data class GoboLightState(
    val pattern: GoboPattern = GoboPattern.OFF,
    val tone: GoboTone = GoboTone.GOLDEN,
    val intensity: Float = 0.72f,
    val softness: Float = 0.28f,
    val scale: Float = 0.50f,
    val angleDegrees: Float = -18f,
    val shift: Float = 0f,
    val shadowDepth: Float = 0.62f,
) {
    val isModified: Boolean
        get() = pattern != GoboPattern.OFF && (intensity > 0.01f || shadowDepth > 0.01f)

    fun clamped(): GoboLightState = copy(
        intensity = intensity.coerceIn(0f, 1f),
        softness = softness.coerceIn(0f, 1f),
        scale = scale.coerceIn(0f, 1f),
        angleDegrees = angleDegrees.coerceIn(-90f, 90f),
        shift = shift.coerceIn(-1f, 1f),
        shadowDepth = shadowDepth.coerceIn(0f, 1f),
    )

    fun getParam(param: GoboParam): Float = when (param) {
        GoboParam.INTENSITY -> intensity
        GoboParam.SOFTNESS -> softness
        GoboParam.SCALE -> scale
        GoboParam.ANGLE -> angleDegrees
        GoboParam.SHIFT -> shift
        GoboParam.SHADOW_DEPTH -> shadowDepth
    }

    fun withParam(param: GoboParam, value: Float): GoboLightState = when (param) {
        GoboParam.INTENSITY -> copy(intensity = value.coerceIn(0f, 1f))
        GoboParam.SOFTNESS -> copy(softness = value.coerceIn(0f, 1f))
        GoboParam.SCALE -> copy(scale = value.coerceIn(0f, 1f))
        GoboParam.ANGLE -> copy(angleDegrees = value.coerceIn(-90f, 90f))
        GoboParam.SHIFT -> copy(shift = value.coerceIn(-1f, 1f))
        GoboParam.SHADOW_DEPTH -> copy(shadowDepth = value.coerceIn(0f, 1f))
    }

    fun paramRange(param: GoboParam): ClosedFloatingPointRange<Float> = when (param) {
        GoboParam.ANGLE -> -90f..90f
        GoboParam.SHIFT -> -1f..1f
        else -> 0f..1f
    }

    fun formatParamValue(param: GoboParam): String = when (param) {
        GoboParam.ANGLE -> "${angleDegrees.roundToInt()}°"
        GoboParam.SHIFT -> {
            val pct = (shift * 100f).roundToInt()
            if (pct > 0) "+$pct%" else "$pct%"
        }
        else -> "${(getParam(param) * 100f).roundToInt()}%"
    }

    fun serialize(): String =
        "${pattern.name}|${tone.name}|$intensity|$softness|$scale|$angleDegrees|$shift|$shadowDepth"

    companion object {
        fun deserialize(raw: String?): GoboLightState {
            if (raw.isNullOrBlank()) return GoboLightState()
            val parts = raw.split('|')
            if (parts.size != 8) return GoboLightState()
            val pattern = GoboPattern.entries.firstOrNull { it.name == parts[0] } ?: GoboPattern.OFF
            val tone = GoboTone.entries.firstOrNull { it.name == parts[1] } ?: GoboTone.GOLDEN
            val intensity = parts[2].toFloatOrNull() ?: 0.72f
            val softness = parts[3].toFloatOrNull() ?: 0.28f
            val scale = parts[4].toFloatOrNull() ?: 0.50f
            val angle = parts[5].toFloatOrNull() ?: -18f
            val shift = parts[6].toFloatOrNull() ?: 0f
            val shadowDepth = parts[7].toFloatOrNull() ?: 0.62f
            return GoboLightState(pattern, tone, intensity, softness, scale, angle, shift, shadowDepth).clamped()
        }
    }
}

/**
 * Photorealistic optical Gobo / Window Light projection processor.
 *
 * Simulates real studio optical snoots and natural afternoon window light using:
 * - Smooth SDF stencil masks with controllable penumbra blur (hard sun -> diffused curtain)
 * - Aspect-corrected angle rotation, scale, and perpendicular position shifting
 * - Dual-temperature physical lighting: warm/cool highlight-safe sunlight lift in lit zones
 *   and cool skylight ambient fill inside darkened shadow bands
 * - Subtle subsurface warm edge scatter right at the light-to-shadow penumbra on skin/midtones
 * - Gentle directional window falloff so light never feels like a flat synthetic sticker
 */
object GoboLightProcessor {

    private const val INV_255 = 1f / 255f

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
            // Classic Venetian blinds: crisp horizontal bright slots separated by realistic slats
            val phase = v * freq
            val frac = phase - floor(phase)
            val distFromCenter = abs(frac - 0.5f)
            // Slightly wider sunlit openings than slat bars for flattering portrait light
            val openingHalf = 0.28f
            val soft = 0.025f + penumbra * 0.22f
            1f - smoothstep(openingHalf - soft, openingHalf + soft, distFromCenter)
        }

        GoboPattern.DIAGONAL_SLATS -> {
            // Architectural louver / pergola shadows with bolder dramatic bands
            val phase = u * (freq * 0.72f)
            val frac = phase - floor(phase)
            val distFromCenter = abs(frac - 0.5f)
            val openingHalf = 0.24f
            val soft = 0.02f + penumbra * 0.24f
            1f - smoothstep(openingHalf - soft, openingHalf + soft, distFromCenter)
        }

        GoboPattern.WINDOW_PANE -> {
            // Classic 4-pane window frame casting warm squares with crisp wooden crossbars
            val sx = u * (freq * 0.34f)
            val sy = v * (freq * 0.34f)
            val frameDist = sdRoundRect(sx, sy, 0.92f, 1.05f, 0.05f)
            val outerMask = 1f - smoothstep(-0.02f - penumbra * 0.28f, 0.02f + penumbra * 0.34f, frameDist)
            val barHalf = 0.075f
            val softBar = 0.018f + penumbra * 0.14f
            val barV = smoothstep(barHalf - softBar, barHalf + softBar, abs(sx))
            val barH = smoothstep(barHalf - softBar, barHalf + softBar, abs(sy))
            val panes = min(barV, barH)
            outerMask * panes
        }

        GoboPattern.SUNBEAM -> {
            // Single cinematic diagonal window shaft of light slicing across the frame
            val halfW = (0.34f / (0.6f + freq * 0.075f)).coerceIn(0.11f, 0.58f)
            val soft = 0.03f + penumbra * 0.38f
            val beamX = 1f - smoothstep(halfW - soft, halfW + soft, abs(u))
            // Soft top-to-bottom natural divergence so the shaft widens slightly downward
            val fadeY = smoothstep(-1.15f, -0.35f, v) * (1f - smoothstep(0.60f, 1.30f, v))
            beamX * (0.28f + 0.72f * fadeY)
        }

        GoboPattern.LEAF_DAPPLED -> {
            // Organic canopy / palm frond dappled sunlight using layered curved ellipses
            val s = freq * 0.34f
            val x = u * s
            val y = v * s
            // Wave-deformed multi-frequency frond shadows creating realistic irregular openings
            val frondA = sin(x * 3.1f + sin(y * 1.9f) * 1.15f)
            val frondB = sin(y * 2.7f - x * 1.85f + sin(x * 2.3f) * 0.85f)
            val frondC = cos(x * 1.65f + y * 2.15f + 0.7f)
            val canopy = 0.44f * frondA + 0.36f * frondB + 0.28f * frondC
            // Positive = sunlight peeking through gaps; negative = soft leaf shadow
            val soft = 0.08f + penumbra * 0.58f
            smoothstep(-0.08f - soft, 0.16f + soft, canopy)
        }

        GoboPattern.LACE_GRID -> {
            // Diagonal trellis / garden lattice casting soft diamond light pockets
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
            // Studio arched cathedral window with upper dome & slender crossbars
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
        val softness = cfg.softness
        val shadowDepth = cfg.shadowDepth

        // Map normalized scale (0..1) -> optical spatial frequency
        val freq = when (pattern) {
            GoboPattern.BLINDS -> 10.5f - cfg.scale * 6.5f // ~10.5 fine slats down to 4 wide bands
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

        // Normalize coordinates around center using minDim so patterns keep true square proportions
        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val invScale = 1f / (min(width, height) * 0.5f).coerceAtLeast(1f)
        val shiftOffset = cfg.shift * 0.95f

        val litR = tone.litR
        val litG = tone.litG
        val litB = tone.litB
        val shdR = tone.shdR
        val shdG = tone.shdG
        val shdB = tone.shdB

        // Physical strength factors derived cleanly from Intensity & Shadow Depth
        val sunBoost = intensity * 0.56f
        val shadowCut = (intensity * shadowDepth * 0.72f).coerceIn(0f, 0.80f)
        val coolFill = intensity * shadowDepth * 0.14f
        val isWarmSun = tone != GoboTone.MOONLIGHT
        val scatterAmp = if (isWarmSun) intensity * 0.085f else 0f

        for (y in 0 until height) {
            val ny = (y - halfH) * invScale
            val rowOff = y * width
            for (x in 0 until width) {
                val nx = (x - halfW) * invScale

                // Rotate into light-projection plane
                val rx = nx * cosA + ny * sinA
                val ry = -nx * sinA + ny * cosA

                // Apply perpendicular user shift along the primary axis of each pattern
                val u = if (pattern == GoboPattern.DIAGONAL_SLATS || pattern == GoboPattern.SUNBEAM ||
                    pattern == GoboPattern.WINDOW_PANE || pattern == GoboPattern.ARCH_WINDOW
                ) rx - shiftOffset else rx
                val v = if (pattern == GoboPattern.BLINDS || pattern == GoboPattern.LACE_GRID ||
                    pattern == GoboPattern.LEAF_DAPPLED
                ) ry - shiftOffset else ry

                val rawMask = evaluatePattern(pattern, u, v, freq, softness)

                // Natural directional window falloff so light gracefully weakens across the far edge
                val distFalloff = exp(-0.14f * (nx * nx + ny * ny)).coerceIn(0.62f, 1f)
                val litMask = (rawMask * distFalloff).coerceIn(0f, 1f)
                val shadowMask = 1f - litMask

                val idx = rowOff + x
                val px = pixels[idx]
                var r = ((px ushr 16) and 0xFF) * INV_255
                var g = ((px ushr 8) and 0xFF) * INV_255
                var b = (px and 0xFF) * INV_255

                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b

                // 1. Shadow side: darken with subtle cool skylight ambient bounce
                val shdMul = 1f - shadowCut * shadowMask
                r = r * shdMul + (shdR - luma * 0.45f).coerceAtLeast(0f) * coolFill * shadowMask * (1f - luma * 0.6f)
                g = g * shdMul + (shdG - luma * 0.45f).coerceAtLeast(0f) * coolFill * shadowMask * (1f - luma * 0.6f)
                b = b * shdMul + (shdB - luma * 0.45f).coerceAtLeast(0f) * coolFill * shadowMask * (1f - luma * 0.6f)

                // 2. Sunlit side: highlight-protected soft radiance so skin pores never clip flat white
                val rolloff = (1f - luma * luma).coerceIn(0.18f, 1f)
                val lift = sunBoost * litMask * rolloff
                r += (0.28f + 0.72f * litR) * lift * (0.42f + 0.58f * r)
                g += (0.28f + 0.72f * litG) * lift * (0.42f + 0.58f * g)
                b += (0.28f + 0.72f * litB) * lift * (0.42f + 0.58f * b)

                // 3. Subtle warm subsurface scatter along penumbra transition edge on skin/midtones
                if (scatterAmp > 0.001f) {
                    val edge = (4f * litMask * shadowMask) * (4f * luma * (1f - luma))
                    val s = scatterAmp * edge
                    r += s * 0.85f
                    g += s * 0.34f
                    b -= s * 0.10f
                }

                pixels[idx] = Color.argb(
                    Color.alpha(px),
                    (r.coerceIn(0f, 1f) * 255f).roundToInt(),
                    (g.coerceIn(0f, 1f) * 255f).roundToInt(),
                    (b.coerceIn(0f, 1f) * 255f).roundToInt(),
                )
            }
        }
    }
}
