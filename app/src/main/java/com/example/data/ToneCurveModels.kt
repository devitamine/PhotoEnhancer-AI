package com.example.data

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class ToneCurveChannel(val label: String, val shortLabel: String) {
    RGB("Master RGB", "RGB"),
    RED("Red", "R"),
    GREEN("Green", "G"),
    BLUE("Blue", "B"),
}

data class CurvePoint(
    val x: Float,
    val y: Float,
) {
    fun clamped(): CurvePoint = CurvePoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

enum class ToneCurvePreset(val label: String, val labelPl: String) {
    LINEAR("Linear", "Liniowa"),
    S_CURVE("S-Curve", "Krzywa S"),
    MATTE("Matte", "Mat"),
    FADE("Fade", "Fade"),
    PUNCH("Punch", "Kontrast"),
}

/**
 * Non-destructive 4-channel (Master RGB, Red, Green, Blue) tone curve configuration.
 * Control points are kept sorted by X in [0, 1], with endpoints pinned at x=0 and x=1.
 */
data class ToneCurveState(
    val rgb: List<CurvePoint> = DEFAULT_POINTS,
    val red: List<CurvePoint> = DEFAULT_POINTS,
    val green: List<CurvePoint> = DEFAULT_POINTS,
    val blue: List<CurvePoint> = DEFAULT_POINTS,
) {
    fun pointsFor(channel: ToneCurveChannel): List<CurvePoint> = when (channel) {
        ToneCurveChannel.RGB -> rgb
        ToneCurveChannel.RED -> red
        ToneCurveChannel.GREEN -> green
        ToneCurveChannel.BLUE -> blue
    }

    fun withPoints(channel: ToneCurveChannel, rawPoints: List<CurvePoint>): ToneCurveState {
        val sanitized = sanitizePoints(rawPoints)
        return when (channel) {
            ToneCurveChannel.RGB -> copy(rgb = sanitized)
            ToneCurveChannel.RED -> copy(red = sanitized)
            ToneCurveChannel.GREEN -> copy(green = sanitized)
            ToneCurveChannel.BLUE -> copy(blue = sanitized)
        }
    }

    fun resetChannel(channel: ToneCurveChannel): ToneCurveState =
        withPoints(channel, DEFAULT_POINTS)

    fun isChannelModified(channel: ToneCurveChannel): Boolean =
        isCurveModified(pointsFor(channel))

    val isModified: Boolean
        get() = isCurveModified(rgb) ||
            isCurveModified(red) ||
            isCurveModified(green) ||
            isCurveModified(blue)

    fun activeChannelsLabel(): String {
        val active = ToneCurveChannel.entries.filter { isChannelModified(it) }
        return if (active.isEmpty()) "Linear" else active.joinToString("/") { it.shortLabel }
    }

    fun serialize(): String {
        return buildString {
            append(encodeCurve(rgb))
            append('|')
            append(encodeCurve(red))
            append('|')
            append(encodeCurve(green))
            append('|')
            append(encodeCurve(blue))
        }
    }

    companion object {
        val DEFAULT_POINTS: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f))
        const val MAX_POINTS_PER_CHANNEL = 7

        fun pointsForPreset(preset: ToneCurvePreset): List<CurvePoint> = when (preset) {
            ToneCurvePreset.LINEAR -> DEFAULT_POINTS
            ToneCurvePreset.S_CURVE -> listOf(
                CurvePoint(0f, 0f),
                CurvePoint(0.25f, 0.20f),
                CurvePoint(0.50f, 0.50f),
                CurvePoint(0.75f, 0.81f),
                CurvePoint(1f, 1f),
            )
            ToneCurvePreset.MATTE -> listOf(
                CurvePoint(0f, 0.08f),
                CurvePoint(0.26f, 0.25f),
                CurvePoint(0.75f, 0.77f),
                CurvePoint(1f, 0.94f),
            )
            ToneCurvePreset.FADE -> listOf(
                CurvePoint(0f, 0.13f),
                CurvePoint(0.30f, 0.30f),
                CurvePoint(0.72f, 0.72f),
                CurvePoint(1f, 0.89f),
            )
            ToneCurvePreset.PUNCH -> listOf(
                CurvePoint(0f, 0f),
                CurvePoint(0.20f, 0.12f),
                CurvePoint(0.52f, 0.55f),
                CurvePoint(0.80f, 0.89f),
                CurvePoint(1f, 1f),
            )
        }

        fun isCurveModified(points: List<CurvePoint>): Boolean {
            if (points.isEmpty()) return false
            for (pt in points) {
                if (abs(pt.y - pt.x) > 0.008f) return true
            }
            return false
        }

        fun sanitizePoints(raw: List<CurvePoint>): List<CurvePoint> {
            if (raw.size < 2) return DEFAULT_POINTS
            val sorted = raw
                .map { it.clamped() }
                .sortedBy { it.x }
                .toMutableList()

            val firstY = sorted.first().y
            val lastY = sorted.last().y
            val middle = if (sorted.size > 2) {
                sorted.subList(1, sorted.size - 1)
                    .filter { it.x in 0.03f..0.97f }
                    .take(MAX_POINTS_PER_CHANNEL - 2)
            } else {
                emptyList()
            }

            val result = ArrayList<CurvePoint>(middle.size + 2)
            result.add(CurvePoint(0f, firstY))
            var prevX = 0f
            for (pt in middle) {
                val nx = pt.x.coerceAtLeast(prevX + 0.03f).coerceAtMost(0.97f)
                if (nx - prevX >= 0.025f && 1f - nx >= 0.025f) {
                    result.add(CurvePoint(nx, pt.y))
                    prevX = nx
                }
            }
            result.add(CurvePoint(1f, lastY))
            return result
        }

        private fun encodeCurve(points: List<CurvePoint>): String =
            sanitizePoints(points).joinToString(";") { "${it.x},${it.y}" }

        private fun decodeCurve(raw: String?): List<CurvePoint> {
            if (raw.isNullOrBlank()) return DEFAULT_POINTS
            val parsed = raw.split(';').mapNotNull { token ->
                val parts = token.split(',')
                if (parts.size != 2) return@mapNotNull null
                val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
                val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
                CurvePoint(x, y)
            }
            return if (parsed.size >= 2) sanitizePoints(parsed) else DEFAULT_POINTS
        }

        fun deserialize(raw: String?): ToneCurveState {
            if (raw.isNullOrBlank()) return ToneCurveState()
            val channels = raw.split('|')
            if (channels.size != 4) return ToneCurveState()
            return ToneCurveState(
                rgb = decodeCurve(channels[0]),
                red = decodeCurve(channels[1]),
                green = decodeCurve(channels[2]),
                blue = decodeCurve(channels[3]),
            )
        }
    }
}

/**
 * Monotone cubic Hermite (Fritsch-Carlson) spline evaluator & fast 256-entry LUT processor.
 */
object ToneCurveProcessor {

    /**
     * Evaluates a smooth, overshoot-free 256-entry curve LUT mapping input [0..255] -> output [0..255].
     */
    fun buildLut(rawPoints: List<CurvePoint>): IntArray {
        val pts = ToneCurveState.sanitizePoints(rawPoints)
        val n = pts.size
        val lut = IntArray(256)
        if (!ToneCurveState.isCurveModified(pts)) {
            for (i in 0..255) lut[i] = i
            return lut
        }

        val xs = FloatArray(n) { pts[it].x }
        val ys = FloatArray(n) { pts[it].y }
        val dx = FloatArray(n - 1) { (xs[it + 1] - xs[it]).coerceAtLeast(1e-4f) }
        val slopes = FloatArray(n - 1) { (ys[it + 1] - ys[it]) / dx[it] }
        val tangents = FloatArray(n)

        tangents[0] = slopes[0]
        tangents[n - 1] = slopes[n - 2]
        for (i in 1 until n - 1) {
            if (slopes[i - 1] * slopes[i] <= 0f) {
                tangents[i] = 0f
            } else {
                tangents[i] = (slopes[i - 1] + slopes[i]) * 0.5f
            }
        }

        // Fritsch-Carlson monotonicity clamp prevents ringing/inversion between steep segments
        for (i in 0 until n - 1) {
            val s = slopes[i]
            if (abs(s) < 1e-6f) {
                tangents[i] = 0f
                tangents[i + 1] = 0f
            } else {
                val a = tangents[i] / s
                val b = tangents[i + 1] / s
                val mag = hypot(a, b)
                if (mag > 3f) {
                    val tau = 3f / sqrt(a * a + b * b)
                    tangents[i] = tau * a * s
                    tangents[i + 1] = tau * b * s
                }
            }
        }

        var seg = 0
        for (i in 0..255) {
            val x = i / 255f
            while (seg < n - 2 && x > xs[seg + 1]) seg++
            val h = dx[seg]
            val t = ((x - xs[seg]) / h).coerceIn(0f, 1f)
            val t2 = t * t
            val t3 = t2 * t
            val h00 = 2f * t3 - 3f * t2 + 1f
            val h10 = t3 - 2f * t2 + t
            val h01 = -2f * t3 + 3f * t2
            val h11 = t3 - t2
            val y = (h00 * ys[seg] + h10 * h * tangents[seg] + h01 * ys[seg + 1] + h11 * h * tangents[seg + 1])
                .coerceIn(0f, 1f)
            lut[i] = (y * 255f).roundToInt().coerceIn(0, 255)
        }
        return lut
    }

    /**
     * Evaluates the curve smoothly at normalized input [0, 1] for UI rendering.
     */
    fun sampleCurveNormalized(rawPoints: List<CurvePoint>, sampleCount: Int = 64): FloatArray {
        val lut = buildLut(rawPoints)
        return FloatArray(sampleCount) { idx ->
            val t = idx.toFloat() / (sampleCount - 1).coerceAtLeast(1)
            val pos = t * 255f
            val lo = pos.toInt().coerceIn(0, 255)
            val hi = (lo + 1).coerceAtMost(255)
            val frac = pos - lo
            (lut[lo] * (1f - frac) + lut[hi] * frac) / 255f
        }
    }

    /**
     * Composes per-channel LUTs with the master RGB LUT so each pixel only needs 3 array lookups.
     */
    fun applyToneCurveInPlace(
        pixels: IntArray,
        state: ToneCurveState,
    ) {
        if (!state.isModified) return
        val rgbLut = buildLut(state.rgb)
        val rRaw = buildLut(state.red)
        val gRaw = buildLut(state.green)
        val bRaw = buildLut(state.blue)

        val rLut = IntArray(256) { rgbLut[rRaw[it]] }
        val gLut = IntArray(256) { rgbLut[gRaw[it]] }
        val bLut = IntArray(256) { rgbLut[bRaw[it]] }

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = c and 0xFF000000.toInt()
            val r = rLut[(c ushr 16) and 0xFF]
            val g = gLut[(c ushr 8) and 0xFF]
            val b = bLut[c and 0xFF]
            pixels[i] = a or (r shl 16) or (g shl 8) or b
        }
    }
}
