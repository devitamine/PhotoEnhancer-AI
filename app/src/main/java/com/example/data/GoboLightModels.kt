package com.example.data

import android.graphics.Color
import androidx.compose.runtime.Immutable
import java.util.Locale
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
    val litR: Float,
    val litG: Float,
    val litB: Float,
    val shdR: Float,
    val shdG: Float,
    val shdB: Float,
) {
    GOLDEN("Golden", "Złote", 0xFFFFBE64, 1.16f, 0.88f, 0.48f, 0.78f, 0.88f, 1.14f),
    DAYLIGHT("Day", "Dzienne", 0xFFFFF4DE, 1.03f, 1.01f, 0.96f, 0.90f, 0.94f, 1.06f),
    SUNSET("Sunset", "Zachód", 0xFFFF8E57, 1.24f, 0.66f, 0.34f, 0.82f, 0.78f, 1.14f),
    MOONLIGHT("Moon", "Księżyc", 0xFF94BAFF, 0.64f, 0.86f, 1.20f, 0.68f, 0.78f, 1.12f),
    TUNGSTEN("Studio", "Studio", 0xFFFFCFA0, 1.12f, 0.90f, 0.64f, 0.88f, 0.88f, 0.98f),
}

enum class GoboScope(val labelEn: String, val labelPl: String) {
    ALL("All", "Wszystko"),
    BACKGROUND("Backdrop", "Tło"),
    SUBJECT("Subject", "Osoba"),
}

enum class GoboParam(val labelEn: String, val labelPl: String) {
    INTENSITY("Strength", "Siła"),
    SOFTNESS("Softness", "Rozmycie"),
    CONTOUR("Shape", "Kształt"),
    MULTIPLY("Multiply", "Mnożenie"),
    SCALE("Scale", "Rozmiar"),
    ANGLE("Angle", "Kąt"),
    SHIFT_X("Pos X", "Poz. X"),
    SHIFT_Y("Pos Y", "Poz. Y"),
    SHADOW_DEPTH("Shadows", "Cienie"),
}

@Immutable
data class GoboBrushStroke(
    val x: Float,
    val y: Float,
    val radiusNorm: Float = DEFAULT_RADIUS_NORM,
    val isErase: Boolean = true,
) {
    fun clamped(): GoboBrushStroke = copy(
        x = x.coerceIn(0f, 1f),
        y = y.coerceIn(0f, 1f),
        radiusNorm = radiusNorm.coerceIn(MIN_RADIUS_NORM, MAX_RADIUS_NORM),
    )

    companion object {
        const val MIN_RADIUS_NORM = 0.03f
        const val MAX_RADIUS_NORM = 0.24f
        const val DEFAULT_RADIUS_NORM = 0.11f
        const val MAX_STROKES = 160

        fun serializeList(strokes: List<GoboBrushStroke>): String {
            if (strokes.isEmpty()) return ""
            return strokes.takeLast(MAX_STROKES).joinToString(";") { s ->
                String.format(
                    Locale.US,
                    "%.3f,%.3f,%.3f,%d",
                    s.x,
                    s.y,
                    s.radiusNorm,
                    if (s.isErase) 1 else 0,
                )
            }
        }

        fun deserializeList(raw: String?): List<GoboBrushStroke> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(';').mapNotNull { token ->
                val p = token.split(',')
                if (p.size != 4) return@mapNotNull null
                val x = p[0].toFloatOrNull() ?: return@mapNotNull null
                val y = p[1].toFloatOrNull() ?: return@mapNotNull null
                val r = p[2].toFloatOrNull() ?: DEFAULT_RADIUS_NORM
                val erase = p[3] == "1"
                GoboBrushStroke(x, y, r, erase).clamped()
            }.takeLast(MAX_STROKES)
        }
    }
}

/**
 * Non-destructive photorealistic Gobo / Window Light projection state.
 * Includes:
 * - True black-cloth protection & automatic monochrome detection (B&W photos stay pure B&W)
 * - Subject segmentation scope (`ALL` with 3D plane parallax, `BACKGROUND`, or `SUBJECT`)
 * - Luminance-guided contour warp (`contourWarp`) so light bends subtly across faces & folds
 * - Feathered manual brush eraser / restore strokes (`brushStrokes`)
 */
@Immutable
data class GoboLightState(
    val pattern: GoboPattern = GoboPattern.OFF,
    val tone: GoboTone = GoboTone.GOLDEN,
    val scope: GoboScope = GoboScope.ALL,
    val intensity: Float = 0.68f,
    val multiplyBlend: Float = 0.86f,
    val softness: Float = 0.34f,
    val contourWarp: Float = 0.38f,
    val scale: Float = 0.48f,
    val angleDegrees: Float = -18f,
    val shiftX: Float = 0f,
    val shiftY: Float = 0f,
    val shadowDepth: Float = 0.60f,
    val brushStrokes: List<GoboBrushStroke> = emptyList(),
) {
    val isModified: Boolean
        get() = pattern != GoboPattern.OFF && (intensity > 0.01f || shadowDepth > 0.01f)

    fun clamped(): GoboLightState = copy(
        intensity = intensity.coerceIn(0f, 1f),
        multiplyBlend = multiplyBlend.coerceIn(0f, 1f),
        softness = softness.coerceIn(0f, 1f),
        contourWarp = contourWarp.coerceIn(0f, 1f),
        scale = scale.coerceIn(0f, 1f),
        angleDegrees = angleDegrees.coerceIn(-90f, 90f),
        shiftX = shiftX.coerceIn(-1f, 1f),
        shiftY = shiftY.coerceIn(-1f, 1f),
        shadowDepth = shadowDepth.coerceIn(0f, 1f),
        brushStrokes = brushStrokes.takeLast(GoboBrushStroke.MAX_STROKES).map { it.clamped() },
    )

    fun getParam(param: GoboParam): Float = when (param) {
        GoboParam.INTENSITY -> intensity
        GoboParam.MULTIPLY -> multiplyBlend
        GoboParam.SOFTNESS -> softness
        GoboParam.CONTOUR -> contourWarp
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
        GoboParam.CONTOUR -> copy(contourWarp = value.coerceIn(0f, 1f))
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

    fun serialize(): String {
        val strokesRaw = GoboBrushStroke.serializeList(brushStrokes)
        return listOf(
            pattern.name,
            tone.name,
            intensity.toString(),
            softness.toString(),
            scale.toString(),
            angleDegrees.toString(),
            shiftX.toString(),
            shiftY.toString(),
            shadowDepth.toString(),
            multiplyBlend.toString(),
            scope.name,
            contourWarp.toString(),
            strokesRaw,
        ).joinToString("|")
    }

    companion object {
        fun deserialize(raw: String?): GoboLightState {
            if (raw.isNullOrBlank()) return GoboLightState()
            val parts = raw.split('|')
            if (parts.size < 8) return GoboLightState()
            val pattern = GoboPattern.entries.firstOrNull { it.name == parts[0] } ?: GoboPattern.OFF
            val tone = GoboTone.entries.firstOrNull { it.name == parts[1] } ?: GoboTone.GOLDEN
            return when {
                parts.size >= 13 -> GoboLightState(
                    pattern = pattern,
                    tone = tone,
                    intensity = parts[2].toFloatOrNull() ?: 0.68f,
                    softness = parts[3].toFloatOrNull() ?: 0.34f,
                    scale = parts[4].toFloatOrNull() ?: 0.48f,
                    angleDegrees = parts[5].toFloatOrNull() ?: -18f,
                    shiftX = parts[6].toFloatOrNull() ?: 0f,
                    shiftY = parts[7].toFloatOrNull() ?: 0f,
                    shadowDepth = parts[8].toFloatOrNull() ?: 0.60f,
                    multiplyBlend = parts[9].toFloatOrNull() ?: 0.86f,
                    scope = GoboScope.entries.firstOrNull { it.name == parts[10] } ?: GoboScope.ALL,
                    contourWarp = parts[11].toFloatOrNull() ?: 0.38f,
                    brushStrokes = GoboBrushStroke.deserializeList(parts[12]),
                ).clamped()
                parts.size == 10 -> GoboLightState(
                    pattern = pattern,
                    tone = tone,
                    intensity = parts[2].toFloatOrNull() ?: 0.68f,
                    softness = parts[3].toFloatOrNull() ?: 0.34f,
                    scale = parts[4].toFloatOrNull() ?: 0.48f,
                    angleDegrees = parts[5].toFloatOrNull() ?: -18f,
                    shiftX = parts[6].toFloatOrNull() ?: 0f,
                    shiftY = parts[7].toFloatOrNull() ?: 0f,
                    shadowDepth = parts[8].toFloatOrNull() ?: 0.60f,
                    multiplyBlend = parts[9].toFloatOrNull() ?: 0.86f,
                ).clamped()
                else -> GoboLightState(
                    pattern = pattern,
                    tone = tone,
                    intensity = parts[2].toFloatOrNull() ?: 0.68f,
                    softness = parts[3].toFloatOrNull() ?: 0.34f,
                    scale = parts[4].toFloatOrNull() ?: 0.48f,
                    angleDegrees = parts[5].toFloatOrNull() ?: -18f,
                    shiftX = parts[6].toFloatOrNull() ?: 0f,
                    shadowDepth = parts[7].toFloatOrNull() ?: 0.60f,
                ).clamped()
            }
        }
    }
}

/**
 * Photorealistic optical Gobo / Window Light projection processor.
 *
 * Key realism fixes:
 * - Zero additive milky lift in deep blacks: matte black clothing stays pure rich black.
 * - Automatic monochrome photo detection: B&W photos receive neutral exposure without tint.
 * - Subject segmentation integration (`ALL` with 3D plane shift & penumbra, `BACKGROUND`, `SUBJECT`).
 * - Smoothed luminance-guided contour warp: stripes gently curve across faces, hair & folds.
 * - Non-destructive feathered brush eraser/restore mask applied cleanly at any resolution.
 */
object GoboLightProcessor {

    private const val LIN_LUT_SIZE = 2048
    private const val FIELD_MAX_DIM = 144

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
            val soft = 0.025f + penumbra * 0.22f
            1f - smoothstep(openingHalf - soft, openingHalf + soft, distFromCenter)
        }

        GoboPattern.DIAGONAL_SLATS -> {
            val phase = u * (freq * 0.72f)
            val frac = phase - floor(phase)
            val distFromCenter = abs(frac - 0.5f)
            val openingHalf = 0.24f
            val soft = 0.022f + penumbra * 0.24f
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
        if (v <= 0.68f) return v
        val over = v - 0.68f
        return 0.68f + (over * 0.32f) / (over + 0.32f)
    }

    /** Fast check whether image is effectively monochrome / B&W. */
    private fun detectMonochrome(pixels: IntArray, width: Int, height: Int): Boolean {
        val stepX = max(1, width / 40)
        val stepY = max(1, height / 40)
        var chromaSum = 0L
        var count = 0L
        var y = 0
        while (y < height) {
            val row = y * width
            var x = 0
            while (x < width) {
                val c = pixels[row + x]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                chromaSum += (max(r, max(g, b)) - min(r, min(g, b)))
                count++
                x += stepX
            }
            y += stepY
        }
        return count > 0L && (chromaSum.toFloat() / count.toFloat()) < 13.5f
    }

    /** Builds a fast smoothed low-resolution luminance field for organic contour displacement. */
    private fun buildSmoothLumaField(pixels: IntArray, width: Int, height: Int, fw: Int, fh: Int): FloatArray {
        val field = FloatArray(fw * fh)
        val invW = if (fw > 1) (width - 1f) / (fw - 1f) else 0f
        val invH = if (fh > 1) (height - 1f) / (fh - 1f) else 0f
        for (fy in 0 until fh) {
            val sy = (fy * invH).roundToInt().coerceIn(0, height - 1) * width
            val rowOff = fy * fw
            for (fx in 0 until fw) {
                val sx = (fx * invW).roundToInt().coerceIn(0, width - 1)
                val c = pixels[sy + sx]
                val r = SRGB_TO_LINEAR[(c ushr 16) and 0xFF]
                val g = SRGB_TO_LINEAR[(c ushr 8) and 0xFF]
                val b = SRGB_TO_LINEAR[c and 0xFF]
                field[rowOff + fx] = 0.2126f * r + 0.7152f * g + 0.0722f * b
            }
        }
        // Two fast separable 3-tap box blurs to keep contours silky & free of noise jitter
        val tmp = FloatArray(fw * fh)
        repeat(2) {
            for (fy in 0 until fh) {
                val rowOff = fy * fw
                for (fx in 0 until fw) {
                    val x0 = max(0, fx - 1)
                    val x1 = min(fw - 1, fx + 1)
                    tmp[rowOff + fx] = (field[rowOff + x0] + field[rowOff + fx] * 2f + field[rowOff + x1]) * 0.25f
                }
            }
            for (fy in 0 until fh) {
                val y0 = max(0, fy - 1) * fw
                val y1 = fy * fw
                val y2 = min(fh - 1, fy + 1) * fw
                for (fx in 0 until fw) {
                    field[y1 + fx] = (tmp[y0 + fx] + tmp[y1 + fx] * 2f + tmp[y2 + fx]) * 0.25f
                }
            }
        }
        return field
    }

    /** Builds a smooth feathered user-painted mask (1 = keep Gobo, 0 = erased). */
    private fun buildBrushMaskGrid(
        strokes: List<GoboBrushStroke>,
        mw: Int,
        mh: Int,
        aspect: Float,
    ): FloatArray {
        val grid = FloatArray(mw * mh) { 1f }
        if (strokes.isEmpty()) return grid
        val invW = if (mw > 1) 1f / (mw - 1f) else 0f
        val invH = if (mh > 1) 1f / (mh - 1f) else 0f
        for (stroke in strokes) {
            val r = stroke.radiusNorm.coerceIn(GoboBrushStroke.MIN_RADIUS_NORM, GoboBrushStroke.MAX_RADIUS_NORM)
            val targetVal = if (stroke.isErase) 0f else 1f
            // Convert radius relative to minDim into normalized x/y bounds
            val rx = if (aspect >= 1f) r / aspect else r
            val ry = if (aspect >= 1f) r else r * aspect
            val xStart = (((stroke.x - rx) * (mw - 1)).toInt()).coerceIn(0, mw - 1)
            val xEnd = (((stroke.x + rx) * (mw - 1)).toInt() + 1).coerceIn(0, mw - 1)
            val yStart = (((stroke.y - ry) * (mh - 1)).toInt()).coerceIn(0, mh - 1)
            val yEnd = (((stroke.y + ry) * (mh - 1)).toInt() + 1).coerceIn(0, mh - 1)
            val invR = 1f / r.coerceAtLeast(1e-4f)
            for (my in yStart..yEnd) {
                val py = my * invH
                val dy = (py - stroke.y) * (if (aspect >= 1f) 1f else 1f / aspect)
                val rowOff = my * mw
                for (mx in xStart..xEnd) {
                    val px = mx * invW
                    val dx = (px - stroke.x) * (if (aspect >= 1f) aspect else 1f)
                    val distNorm = sqrt(dx * dx + dy * dy) * invR
                    if (distNorm < 1f) {
                        val falloff = 1f - smoothstep(0.28f, 1f, distNorm)
                        val cur = grid[rowOff + mx]
                        grid[rowOff + mx] = cur + (targetVal - cur) * falloff
                    }
                }
            }
        }
        return grid
    }

    private inline fun sampleBilinear(grid: FloatArray, gw: Int, gh: Int, u: Float, v: Float): Float {
        val fx = u.coerceIn(0f, 1f) * (gw - 1)
        val fy = v.coerceIn(0f, 1f) * (gh - 1)
        val x0 = fx.toInt().coerceIn(0, gw - 1)
        val y0 = fy.toInt().coerceIn(0, gh - 1)
        val x1 = min(x0 + 1, gw - 1)
        val y1 = min(y0 + 1, gh - 1)
        val tx = fx - x0
        val ty = fy - y0
        val r0 = y0 * gw
        val r1 = y1 * gw
        val top = grid[r0 + x0] + (grid[r0 + x1] - grid[r0 + x0]) * tx
        val bot = grid[r1 + x0] + (grid[r1 + x1] - grid[r1 + x0]) * tx
        return top + (bot - top) * ty
    }

    fun applyGoboLightInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        state: GoboLightState,
        subjectMask: SubjectSegmentationMask? = null,
    ) {
        val cfg = state.clamped()
        if (!cfg.isModified || width < 4 || height < 4) return
        if (pixels.size < width * height) return

        val pattern = cfg.pattern
        val tone = cfg.tone
        val scope = cfg.scope
        val intensity = cfg.intensity
        val mulBlend = cfg.multiplyBlend
        val softness = cfg.softness
        val contourAmt = cfg.contourWarp
        val shadowDepth = cfg.shadowDepth

        val isMonoPhoto = detectMonochrome(pixels, width, height)
        val litR = if (isMonoPhoto) 1f else tone.litR
        val litG = if (isMonoPhoto) 1f else tone.litG
        val litB = if (isMonoPhoto) 1f else tone.litB
        val shdR = if (isMonoPhoto) 1f else tone.shdR
        val shdG = if (isMonoPhoto) 1f else tone.shdG
        val shdB = if (isMonoPhoto) 1f else tone.shdB

        val aspect = width.toFloat() / height.toFloat()
        val fw: Int
        val fh: Int
        if (aspect >= 1f) {
            fw = FIELD_MAX_DIM
            fh = (FIELD_MAX_DIM / aspect).roundToInt().coerceAtLeast(32)
        } else {
            fh = FIELD_MAX_DIM
            fw = (FIELD_MAX_DIM * aspect).roundToInt().coerceAtLeast(32)
        }

        val lumaField = if (contourAmt > 0.01f) buildSmoothLumaField(pixels, width, height, fw, fh) else null
        val brushGrid = if (cfg.brushStrokes.isNotEmpty()) buildBrushMaskGrid(cfg.brushStrokes, fw, fh, aspect) else null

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

        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val invScale = 1f / (min(width, height) * 0.5f).coerceAtLeast(1f)
        val screenShiftX = cfg.shiftX * 1.15f
        val screenShiftY = cfg.shiftY * 1.15f
        val invWm1 = if (width > 1) 1f / (width - 1f) else 0f
        val invHm1 = if (height > 1) 1f / (height - 1f) else 0f

        val hasSubMask = subjectMask != null && subjectMask.alpha.isNotEmpty()
        val isWarmSun = !isMonoPhoto && tone != GoboTone.MOONLIGHT
        val shadowCut = (intensity * shadowDepth * 0.80f).coerceIn(0f, 0.86f)
        val sunEvGain = intensity * (0.44f + mulBlend * 0.58f)
        val scatterAmp = if (isWarmSun) intensity * 0.042f * (0.4f + 0.6f * mulBlend) else 0f
        val warpStrength = contourAmt * 0.14f

        for (y in 0 until height) {
            val vNorm = y * invHm1
            val syNorm = (y - halfH) * invScale
            val ny = syNorm - screenShiftY
            val rowOff = y * width
            for (x in 0 until width) {
                val uNorm = x * invWm1

                // Check manual feathered brush mask first (fast skip if fully erased!)
                val userWeight = if (brushGrid != null) sampleBilinear(brushGrid, fw, fh, uNorm, vNorm) else 1f
                if (userWeight < 0.005f) continue

                // Subject mask plane factor (0 = background wall, 1 = foreground person)
                val fgProb = if (hasSubMask) subjectMask!!.sample(uNorm, vNorm).coerceIn(0f, 1f) else 0.5f
                val scopeWeight = when (scope) {
                    GoboScope.ALL -> 1f
                    GoboScope.BACKGROUND -> 1f - smoothstep(0.28f, 0.72f, fgProb)
                    GoboScope.SUBJECT -> smoothstep(0.28f, 0.72f, fgProb)
                }
                val effWeight = userWeight * scopeWeight
                if (effWeight < 0.005f) continue

                val sxNorm = (x - halfW) * invScale
                val nx = sxNorm - screenShiftX

                // Smooth 3D plane separation in ALL mode: wall receives slightly shifted & softer stripes
                val planePhaseShift = if (hasSubMask && scope == GoboScope.ALL) (1f - fgProb) * 0.11f else 0f
                val localPenumbra = if (hasSubMask && scope == GoboScope.ALL) {
                    (softness + (1f - fgProb) * 0.18f).coerceIn(0f, 1f)
                } else {
                    softness
                }

                // Luminance-guided contour warp: straight bars curve organically over cheekbones & fabric folds
                var uWarp = 0f
                var vWarp = 0f
                if (lumaField != null) {
                    val smoothL = sampleBilinear(lumaField, fw, fh, uNorm, vNorm)
                    val centeredL = smoothL - 0.36f
                    uWarp = centeredL * warpStrength
                    vWarp = centeredL * warpStrength * 0.92f
                }

                val u = nx * cosA + ny * sinA + uWarp + planePhaseShift
                val v = -nx * sinA + ny * cosA + vWarp + planePhaseShift

                val rawMask = evaluatePattern(pattern, u, v, freq, localPenumbra)
                val beamAxis = (sxNorm * sinA - syNorm * cosA).coerceIn(-1.4f, 1.4f)
                val dirFalloff = (1f - 0.15f * (beamAxis + 0.6f)).coerceIn(0.70f, 1.12f)
                val radialFalloff = exp(-0.08f * (sxNorm * sxNorm + syNorm * syNorm)).coerceIn(0.72f, 1f)
                val litMask = (rawMask * radialFalloff).coerceIn(0f, 1f)
                val shadowMask = 1f - litMask

                val idx = rowOff + x
                val px = pixels[idx]
                val lr = SRGB_TO_LINEAR[(px ushr 16) and 0xFF]
                val lg = SRGB_TO_LINEAR[(px ushr 8) and 0xFF]
                val lb = SRGB_TO_LINEAR[px and 0xFF]

                val lumaLin = 0.2126f * lr + 0.7152f * lg + 0.0722f * lb

                // CRITICAL REALISM FIX: Protect deep matte blacks (e.g. black shirts) from milky zebra stripes!
                val blackProtect = smoothstep(0.008f, 0.18f, lumaLin)
                val effectiveIntensity = effWeight * (0.18f + 0.82f * blackProtect)

                // Shadow band: multiplicative linear darkening (zero additive gray/blue veil!)
                val shdFactor = 1f - shadowCut * shadowMask * effectiveIntensity * (0.68f + 0.32f * mulBlend)
                val shdTintAmt = shadowMask * effectiveIntensity * 0.36f
                val shdMulR = shdFactor * (1f + (shdR - 1f) * shdTintAmt)
                val shdMulG = shdFactor * (1f + (shdG - 1f) * shdTintAmt)
                val shdMulB = shdFactor * (1f + (shdB - 1f) * shdTintAmt)

                // Sunlit band: highlight-safe multiplicative exposure gain strictly proportional to surface reflectance
                val sunFactor = sunEvGain * litMask * dirFalloff * effectiveIntensity
                val litMulR = 1f + sunFactor * litR
                val litMulG = 1f + sunFactor * litG
                val litMulB = 1f + sunFactor * litB

                var outR = lr * shdMulR * litMulR
                var outG = lg * shdMulG * litMulG
                var outB = lb * shdMulB * litMulB

                // Subtle airy lift ONLY on bright/midtone surfaces (never lifts pure black fabric!)
                val hazeShare = (1f - mulBlend) * intensity * 0.06f * litMask * effWeight * blackProtect
                if (hazeShare > 0.0005f) {
                    outR += hazeShare * litR * (0.35f + 0.65f * lumaLin)
                    outG += hazeShare * litG * (0.35f + 0.65f * lumaLin)
                    outB += hazeShare * litB * (0.35f + 0.65f * lumaLin)
                }

                // Subtle warm subsurface scatter along penumbra transition on colored midtone skin
                if (scatterAmp > 0.0005f) {
                    val edgeBand = (4f * litMask * shadowMask) * (4f * lumaLin * (1f - lumaLin.coerceAtMost(1f)))
                    val s = scatterAmp * edgeBand * effWeight * blackProtect
                    outR += s * 0.85f
                    outG += s * 0.28f
                    outB = (outB - s * 0.06f).coerceAtLeast(0f)
                }

                outR = filmicShoulder(outR)
                outG = filmicShoulder(outG)
                outB = filmicShoulder(outB)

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
