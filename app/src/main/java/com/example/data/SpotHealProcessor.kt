package com.example.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Non-destructive blemish removal stamp in normalized image coordinates.
 * [radiusNorm] is normalized against the shorter image dimension so spots scale identically
 * between live proxy previews and full 4K exports.
 */
data class SpotHealStamp(
    val centerX: Float,
    val centerY: Float,
    val radiusNorm: Float,
) {
    fun clamped(): SpotHealStamp = SpotHealStamp(
        centerX = centerX.coerceIn(0.005f, 0.995f),
        centerY = centerY.coerceIn(0.005f, 0.995f),
        radiusNorm = radiusNorm.coerceIn(MIN_RADIUS_NORM, MAX_RADIUS_NORM),
    )

    companion object {
        const val MIN_RADIUS_NORM = 0.012f
        const val MAX_RADIUS_NORM = 0.11f
        const val DEFAULT_RADIUS_NORM = 0.036f
        const val MAX_STAMPS = 120

        fun serializeList(stamps: List<SpotHealStamp>): String {
            if (stamps.isEmpty()) return ""
            return stamps.take(MAX_STAMPS).joinToString(";") {
                "${it.centerX},${it.centerY},${it.radiusNorm}"
            }
        }

        fun deserializeList(raw: String?): List<SpotHealStamp> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(';').mapNotNull { token ->
                val parts = token.split(',')
                if (parts.size != 3) return@mapNotNull null
                val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
                val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
                val r = parts[2].toFloatOrNull() ?: return@mapNotNull null
                SpotHealStamp(x, y, r).clamped()
            }.take(MAX_STAMPS)
        }
    }
}

/**
 * Fast, fully offline Spot Healing Brush processor.
 * For each stamp:
 * 1. Samples 12 candidate donor patches on a ring around the blemish (skipping edges and prior spots).
 * 2. Picks the donor patch with the lowest seam difference along the outer ring + smooth interior variance.
 * 3. Computes a subtle RGB mean offset so lighting/shading matches the target ring seamlessly.
 * 4. Blends using a smooth cosine radial feather (preserving micro-texture without hard edges).
 */
object SpotHealProcessor {

    private const val CANDIDATE_COUNT = 12
    private const val RING_SAMPLE_COUNT = 16

    fun applySpotHealsInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        stamps: List<SpotHealStamp>,
    ) {
        if (stamps.isEmpty() || width <= 8 || height <= 8) return
        val minDim = min(width, height).toFloat()
        val appliedCenters = ArrayList<Triple<Float, Float, Float>>(stamps.size)

        for (rawStamp in stamps) {
            val stamp = rawStamp.clamped()
            val cx = (stamp.centerX * (width - 1)).roundToInt().coerceIn(2, width - 3)
            val cy = (stamp.centerY * (height - 1)).roundToInt().coerceIn(2, height - 3)
            val rPx = (stamp.radiusNorm * minDim).roundToInt().coerceIn(4, max(4, min(width, height) / 7))

            // 1. Measure target outer ring mean RGB for seamless tone matching
            var ringSumR = 0f
            var ringSumG = 0f
            var ringSumB = 0f
            var ringCount = 0
            val ringRadius = rPx * 1.24f
            for (s in 0 until RING_SAMPLE_COUNT) {
                val angle = (2.0 * PI * s) / RING_SAMPLE_COUNT
                val sx = (cx + cos(angle) * ringRadius).roundToInt()
                val sy = (cy + sin(angle) * ringRadius).roundToInt()
                if (sx in 0 until width && sy in 0 until height) {
                    val p = pixels[sy * width + sx]
                    ringSumR += (p ushr 16) and 0xFF
                    ringSumG += (p ushr 8) and 0xFF
                    ringSumB += p and 0xFF
                    ringCount++
                }
            }
            if (ringCount == 0) continue
            val targetMeanR = ringSumR / ringCount
            val targetMeanG = ringSumG / ringCount
            val targetMeanB = ringSumB / ringCount

            // 2. Find best donor center on a ring ~2.45x radius away
            val donorDist = (rPx * 2.45f).coerceAtLeast(rPx + 4f)
            var bestDx = 0
            var bestDy = 0
            var bestScore = Float.MAX_VALUE
            var bestMeanR = targetMeanR
            var bestMeanG = targetMeanG
            var bestMeanB = targetMeanB

            for (c in 0 until CANDIDATE_COUNT) {
                val angle = (2.0 * PI * c) / CANDIDATE_COUNT
                val candX = (cx + cos(angle) * donorDist).roundToInt()
                val candY = (cy + sin(angle) * donorDist).roundToInt()
                if (candX - rPx < 0 || candX + rPx >= width || candY - rPx < 0 || candY + rPx >= height) {
                    continue
                }

                // Prefer donors not overlapping previously healed spots
                var overlapPenalty = 0f
                for (prev in appliedCenters) {
                    val d = hypot(candX - prev.first, candY - prev.second)
                    if (d < rPx + prev.third) {
                        overlapPenalty += 38f
                    }
                }

                // Evaluate donor ring seam difference & smoothness
                var dSumR = 0f
                var dSumG = 0f
                var dSumB = 0f
                var seamError = 0f
                var valid = 0
                for (s in 0 until RING_SAMPLE_COUNT) {
                    val sa = (2.0 * PI * s) / RING_SAMPLE_COUNT
                    val ox = (cos(sa) * ringRadius).roundToInt()
                    val oy = (sin(sa) * ringRadius).roundToInt()
                    val tx = (cx + ox).coerceIn(0, width - 1)
                    val ty = (cy + oy).coerceIn(0, height - 1)
                    val sx = (candX + ox).coerceIn(0, width - 1)
                    val sy = (candY + oy).coerceIn(0, height - 1)
                    val tp = pixels[ty * width + tx]
                    val sp = pixels[sy * width + sx]
                    val tr = (tp ushr 16) and 0xFF
                    val tg = (tp ushr 8) and 0xFF
                    val tb = tp and 0xFF
                    val sr = (sp ushr 16) and 0xFF
                    val sg = (sp ushr 8) and 0xFF
                    val sb = sp and 0xFF
                    dSumR += sr
                    dSumG += sg
                    dSumB += sb
                    seamError += abs(tr - sr) + abs(tg - sg) + abs(tb - sb)
                    valid++
                }
                if (valid == 0) continue

                val mR = dSumR / valid
                val mG = dSumG / valid
                val mB = dSumB / valid

                // Penalize patches containing high internal contrast (likely an edge, eyelash, or blemish)
                var centerVar = 0f
                val step = max(1, rPx / 3)
                var innerCount = 0
                var iy = -rPx / 2
                while (iy <= rPx / 2) {
                    var ix = -rPx / 2
                    while (ix <= rPx / 2) {
                        val sp = pixels[(candY + iy) * width + (candX + ix)]
                        val sr = (sp ushr 16) and 0xFF
                        val sg = (sp ushr 8) and 0xFF
                        val sb = sp and 0xFF
                        centerVar += abs(sr - mR) + abs(sg - mG) + abs(sb - mB)
                        innerCount++
                        ix += step
                    }
                    iy += step
                }
                val avgSeam = seamError / valid
                val avgVar = if (innerCount > 0) centerVar / innerCount else 0f
                val score = avgSeam * 0.72f + avgVar * 0.55f + overlapPenalty
                if (score < bestScore) {
                    bestScore = score
                    bestDx = candX
                    bestDy = candY
                    bestMeanR = mR
                    bestMeanG = mG
                    bestMeanB = mB
                }
            }

            if (bestScore == Float.MAX_VALUE) {
                // Fallback for stamps right on image borders: pull inward toward image center
                val toCenterX = if (cx < width / 2) 1 else -1
                val toCenterY = if (cy < height / 2) 1 else -1
                bestDx = (cx + toCenterX * rPx).coerceIn(rPx, width - 1 - rPx)
                bestDy = (cy + toCenterY * rPx).coerceIn(rPx, height - 1 - rPx)
                bestMeanR = targetMeanR
                bestMeanG = targetMeanG
                bestMeanB = targetMeanB
            }

            // Soft mean-color adaptation so texture is preserved while tonal shifts disappear
            val shiftR = (targetMeanR - bestMeanR).coerceIn(-38f, 38f)
            val shiftG = (targetMeanG - bestMeanG).coerceIn(-38f, 38f)
            val shiftB = (targetMeanB - bestMeanB).coerceIn(-38f, 38f)

            val yStart = max(0, cy - rPx)
            val yEnd = min(height - 1, cy + rPx)
            val xStart = max(0, cx - rPx)
            val xEnd = min(width - 1, cx + rPx)
            val rFloat = rPx.toFloat()

            // Snapshot donor patch so self-overlapping source/dest never streaks
            val patchW = xEnd - xStart + 1
            val patchH = yEnd - yStart + 1
            val patchBuffer = IntArray(patchW * patchH)
            for (py in yStart..yEnd) {
                val dy = py - cy
                val sy = (bestDy + dy).coerceIn(0, height - 1)
                val destRow = (py - yStart) * patchW
                val srcRow = sy * width
                for (px in xStart..xEnd) {
                    val dx = px - cx
                    val sx = (bestDx + dx).coerceIn(0, width - 1)
                    patchBuffer[destRow + (px - xStart)] = pixels[srcRow + sx]
                }
            }

            for (py in yStart..yEnd) {
                val dy = py - cy
                val dy2 = (dy * dy).toFloat()
                val imgRow = py * width
                val bufRow = (py - yStart) * patchW
                for (px in xStart..xEnd) {
                    val dx = px - cx
                    val dist = kotlin.math.sqrt(dx * dx + dy2)
                    if (dist >= rFloat) continue
                    val normD = dist / rFloat
                    // Solid core inside 42%, smooth cosine feather from 42% -> 100%
                    val alpha = if (normD <= 0.42f) {
                        1f
                    } else {
                        val t = (normD - 0.42f) / 0.58f
                        (0.5f * (1f + cos(t * PI.toFloat()))).coerceIn(0f, 1f)
                    }

                    val idx = imgRow + px
                    val orig = pixels[idx]
                    val a = orig and 0xFF000000.toInt()
                    val oR = (orig ushr 16) and 0xFF
                    val oG = (orig ushr 8) and 0xFF
                    val oB = orig and 0xFF

                    val src = patchBuffer[bufRow + (px - xStart)]
                    val sR = (((src ushr 16) and 0xFF) + shiftR).coerceIn(0f, 255f)
                    val sG = (((src ushr 8) and 0xFF) + shiftG).coerceIn(0f, 255f)
                    val sB = ((src and 0xFF) + shiftB).coerceIn(0f, 255f)

                    val outR = (oR * (1f - alpha) + sR * alpha).roundToInt().coerceIn(0, 255)
                    val outG = (oG * (1f - alpha) + sG * alpha).roundToInt().coerceIn(0, 255)
                    val outB = (oB * (1f - alpha) + sB * alpha).roundToInt().coerceIn(0, 255)
                    pixels[idx] = a or (outR shl 16) or (outG shl 8) or outB
                }
            }

            appliedCenters.add(Triple(cx.toFloat(), cy.toFloat(), rFloat))
        }
    }
}
