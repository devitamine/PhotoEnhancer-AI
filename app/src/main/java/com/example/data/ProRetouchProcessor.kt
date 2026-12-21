package com.example.data

import android.graphics.Color
import android.graphics.RectF
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Studio-grade computational retouching passes:
 * - Portrait 3D Dodge & Burn (cheekbones, nose bridge, forehead, jawline sculpting)
 * - Skin De-Shine (T-zone specular highlight suppression preserving natural skin pores)
 * - Lips & Teeth Polish (neutral teeth brightening + lip clarity/vibrance)
 * - Subject Relight (feathered studio reflector separation between subject and background)
 * - Atmospheric Dehaze (dark-channel transmission recovery for crisp contrast)
 */
internal object ProRetouchProcessor {

    suspend fun applySkinDeShineInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceBoxesNormalized: List<RectF>,
        faceSkinProfiles: List<FaceSkinProfile>,
        deShineLevel: Float,
    ) {
        val level = deShineLevel.coerceIn(0f, 1f)
        if (level <= 0.02f || width < 16 || height < 16) return
        if (faceBoxesNormalized.isEmpty() && faceSkinProfiles.isEmpty()) return

        val longest = max(width, height)
        val gridDim = 420
        val scale = if (longest > gridDim) gridDim.toFloat() / longest.toFloat() else 1f
        val gW = (width * scale).roundToInt().coerceIn(8, width)
        val gH = (height * scale).roundToInt().coerceIn(8, height)
        val gTotal = gW * gH

        val refR = FloatArray(gTotal)
        val refG = FloatArray(gTotal)
        val refB = FloatArray(gTotal)
        val refW = FloatArray(gTotal)
        val gLuma = FloatArray(gTotal)

        val stepX = width.toFloat() / gW.toFloat()
        val stepY = height.toFloat() / gH.toFloat()

        for (gy in 0 until gH) {
            if ((gy and 31) == 0) currentCoroutineContext().ensureActive()
            val sy = (gy * stepY + stepY * 0.5f).toInt().coerceIn(0, height - 1)
            val srcRow = sy * width
            val dstRow = gy * gW
            for (gx in 0 until gW) {
                val sx = (gx * stepX + stepX * 0.5f).toInt().coerceIn(0, width - 1)
                val c = pixels[srcRow + sx]
                val r = ((c ushr 16) and 0xFF).toFloat()
                val g = ((c ushr 8) and 0xFF).toFloat()
                val b = (c and 0xFF).toFloat()
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val k = dstRow + gx
                gLuma[k] = luma

                val isMatteSkinSample = r >= g && g >= b && (r - b) in 12f..112f && luma in 60f..202f
                val w = if (isMatteSkinSample) 1f else 0.02f
                refW[k] = w
                refR[k] = r * w
                refG[k] = g * w
                refB[k] = b * w
            }
        }

        val blurRadius = (max(gW, gH) * 0.045f).roundToInt().coerceIn(5, 18)
        boxBlurSeparableInPlace(refW, gW, gH, blurRadius)
        boxBlurSeparableInPlace(refR, gW, gH, blurRadius)
        boxBlurSeparableInPlace(refG, gW, gH, blurRadius)
        boxBlurSeparableInPlace(refB, gW, gH, blurRadius)
        boxBlurSeparableInPlace(gLuma, gW, gH, max(3, blurRadius / 2))

        for (k in 0 until gTotal) {
            val wSum = refW[k].coerceAtLeast(0.02f)
            refR[k] = (refR[k] / wSum).coerceIn(0f, 255f)
            refG[k] = (refG[k] / wSum).coerceIn(0f, 255f)
            refB[k] = (refB[k] / wSum).coerceIn(0f, 255f)
        }

        val profiles = if (faceSkinProfiles.isNotEmpty()) {
            faceSkinProfiles
        } else {
            faceBoxesNormalized.map { FaceSkinProfile(boundingBox = it, exclusionZones = emptyList()) }
        }

        val xScale = (gW - 1).toFloat() / max(1, width - 1).toFloat()
        val yScale = (gH - 1).toFloat() / max(1, height - 1).toFloat()
        val invW = 1f / max(1, width - 1).toFloat()
        val invH = 1f / max(1, height - 1).toFloat()

        for (profile in profiles) {
            val box = profile.boundingBox
            val cx = (box.left + box.right) * 0.5f * width
            val cy = (box.top + box.bottom) * 0.5f * height
            val rx = (box.width() * 0.56f * width).coerceAtLeast(8f)
            val ry = (box.height() * 0.60f * height).coerceAtLeast(8f)

            val minX = (cx - rx).toInt().coerceIn(1, width - 2)
            val maxX = (cx + rx).toInt().coerceIn(1, width - 2)
            val minY = (cy - ry).toInt().coerceIn(1, height - 2)
            val maxY = (cy + ry).toInt().coerceIn(1, height - 2)
            if (maxX <= minX || maxY <= minY) continue

            for (yPos in minY..maxY) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val dy = (yPos - cy) / ry
                val dy2 = dy * dy
                val yNorm = yPos * invH
                val fy = yPos * yScale
                val gy0 = fy.toInt().coerceIn(0, gH - 1)
                val gy1 = min(gy0 + 1, gH - 1)
                val ty = fy - gy0
                val row0 = gy0 * gW
                val row1 = gy1 * gW
                val pxRow = yPos * width

                for (xPos in minX..maxX) {
                    val dx = (xPos - cx) / rx
                    val dist2 = dx * dx + dy2
                    if (dist2 >= 1f) continue

                    val xNorm = xPos * invW
                    var featureGuard = 1f
                    for (ez in profile.exclusionZones) {
                        val edx = (xNorm - ez.cx) / ez.rx.coerceAtLeast(0.01f)
                        val edy = (yNorm - ez.cy) / ez.ry.coerceAtLeast(0.01f)
                        val ed = sqrt(edx * edx + edy * edy)
                        if (ed < 1.05f) {
                            featureGuard *= if (ed <= 0.65f) 0f else ((ed - 0.65f) / 0.40f).coerceIn(0f, 1f)
                        }
                    }
                    if (featureGuard <= 0.02f) continue

                    val idx = pxRow + xPos
                    val c = pixels[idx]
                    val r = ((c ushr 16) and 0xFF).toFloat()
                    val g = ((c ushr 8) and 0xFF).toFloat()
                    val b = (c and 0xFF).toFloat()
                    val origY = 0.299f * r + 0.587f * g + 0.114f * b

                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val sat = if (maxC > 1f) (maxC - minC) / maxC else 0f

                    // Skip non-skin dark hair/eyebrows or saturated background elements
                    if (origY < 138f) continue
                    val isPlausibleSkinShine = (r >= g - 3f && g >= b - 3f && (r - b) < 115f) || (sat < 0.24f && origY > 175f)
                    if (!isPlausibleSkinShine) continue

                    val fx = xPos * xScale
                    val gx0 = fx.toInt().coerceIn(0, gW - 1)
                    val gx1 = min(gx0 + 1, gW - 1)
                    val tx = fx - gx0
                    val w00 = (1f - tx) * (1f - ty)
                    val w10 = tx * (1f - ty)
                    val w01 = (1f - tx) * ty
                    val w11 = tx * ty

                    val i00 = row0 + gx0
                    val i10 = row0 + gx1
                    val i01 = row1 + gx0
                    val i11 = row1 + gx1

                    val sR = refR[i00] * w00 + refR[i10] * w10 + refR[i01] * w01 + refR[i11] * w11
                    val sG = refG[i00] * w00 + refG[i10] * w10 + refG[i01] * w01 + refG[i11] * w11
                    val sB = refB[i00] * w00 + refB[i10] * w10 + refB[i01] * w01 + refB[i11] * w11
                    val refY = (0.299f * sR + 0.587f * sG + 0.114f * sB).coerceIn(70f, 215f)

                    val shineExcess = origY - (refY + 14f)
                    val absoluteHotspot = ((origY - 178f) / 68f).coerceIn(0f, 1f)
                    val relativeSpike = (shineExcess / 46f).coerceIn(0f, 1f)
                    val desatFactor = ((0.30f - sat) / 0.24f).coerceIn(0f, 1f)
                    val shineMask = max(relativeSpike, absoluteHotspot * (0.45f + 0.55f * desatFactor))
                    if (shineMask <= 0.02f) continue

                    val faceFalloff = (1f - dist2).pow(0.75f)
                    val w = (shineMask * level * faceFalloff * featureGuard * 0.88f).coerceIn(0f, 0.88f)

                    // Preserve micro-pore detail using 4-neighbor high-pass so de-shined areas never turn plasticky
                    val nAvg = (
                        lumaOf(pixels[idx - 1]) + lumaOf(pixels[idx + 1]) +
                            lumaOf(pixels[idx - width]) + lumaOf(pixels[idx + width])
                        ) * 0.25f
                    val microDetail = (origY - nAvg).coerceIn(-6f, 6f)

                    val matteTargetY = (refY + 10f).coerceAtMost(origY)
                    val outY = origY * (1f - w) + matteTargetY * w + microDetail * (0.65f * w)
                    val yRatio = (outY / origY.coerceAtLeast(1f)).coerceIn(0.62f, 1.05f)

                    // Infuse natural warm cheek tone back into washed-out white shine
                    val chromaFill = (w * 0.62f).coerceIn(0f, 0.62f)
                    val blendedR = r * (1f - chromaFill) + sR * chromaFill
                    val blendedG = g * (1f - chromaFill) + sG * chromaFill
                    val blendedB = b * (1f - chromaFill) + sB * chromaFill

                    pixels[idx] = Color.argb(
                        Color.alpha(c),
                        (blendedR * yRatio).roundToInt().coerceIn(0, 255),
                        (blendedG * yRatio).roundToInt().coerceIn(0, 255),
                        (blendedB * yRatio).roundToInt().coerceIn(0, 255),
                    )
                }
            }
        }
    }

    suspend fun applyPortraitDodgeAndBurnInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceBoxesNormalized: List<RectF>,
        faceSkinProfiles: List<FaceSkinProfile>,
        dodgeBurnLevel: Float,
    ) {
        val level = dodgeBurnLevel.coerceIn(0f, 1f)
        if (level <= 0.02f || width < 16 || height < 16) return
        if (faceBoxesNormalized.isEmpty() && faceSkinProfiles.isEmpty()) return

        val profiles = if (faceSkinProfiles.isNotEmpty()) {
            faceSkinProfiles
        } else {
            faceBoxesNormalized.map { FaceSkinProfile(boundingBox = it, exclusionZones = emptyList()) }
        }

        val invW = 1f / max(1, width - 1).toFloat()
        val invH = 1f / max(1, height - 1).toFloat()

        for (profile in profiles) {
            val box = profile.boundingBox
            val bw = box.width().coerceAtLeast(0.04f)
            val bh = box.height().coerceAtLeast(0.04f)
            val faceCx = (box.left + box.right) * 0.5f
            val faceCy = (box.top + box.bottom) * 0.5f

            val noseX = profile.noseCenterNormalized?.x ?: faceCx
            val noseY = profile.noseCenterNormalized?.y ?: (box.top + bh * 0.58f)

            val dodgeZones = ArrayList<NormalizedEllipse>(5)
            // Forehead catchlight
            dodgeZones += NormalizedEllipse(faceCx, (box.top + bh * 0.24f).coerceIn(0f, 1f), bw * 0.22f, bh * 0.11f)
            // Nose bridge ridge
            dodgeZones += NormalizedEllipse(noseX, (noseY - bh * 0.12f).coerceIn(0f, 1f), bw * 0.055f, bh * 0.16f)
            // Upper cheekbones (anchored below eyes if available)
            if (profile.underEyeZones.isNotEmpty()) {
                for (ue in profile.underEyeZones) {
                    val outward = if (ue.cx < faceCx) -bw * 0.05f else bw * 0.05f
                    dodgeZones += NormalizedEllipse(
                        (ue.cx + outward).coerceIn(0f, 1f),
                        (ue.cy + bh * 0.075f).coerceIn(0f, 1f),
                        bw * 0.14f,
                        bh * 0.085f,
                    )
                }
            } else {
                dodgeZones += NormalizedEllipse((faceCx - bw * 0.24f).coerceIn(0f, 1f), (faceCy + bh * 0.06f).coerceIn(0f, 1f), bw * 0.13f, bh * 0.085f)
                dodgeZones += NormalizedEllipse((faceCx + bw * 0.24f).coerceIn(0f, 1f), (faceCy + bh * 0.06f).coerceIn(0f, 1f), bw * 0.13f, bh * 0.085f)
            }
            // Chin highlight
            dodgeZones += NormalizedEllipse(faceCx, (box.bottom - bh * 0.11f).coerceIn(0f, 1f), bw * 0.11f, bh * 0.065f)

            val burnZones = listOf(
                // Cheekbone hollows / side temples
                NormalizedEllipse((faceCx - bw * 0.38f).coerceIn(0f, 1f), (faceCy + bh * 0.14f).coerceIn(0f, 1f), bw * 0.11f, bh * 0.18f),
                NormalizedEllipse((faceCx + bw * 0.38f).coerceIn(0f, 1f), (faceCy + bh * 0.14f).coerceIn(0f, 1f), bw * 0.11f, bh * 0.18f),
                // Soft jawline side shadow
                NormalizedEllipse((faceCx - bw * 0.28f).coerceIn(0f, 1f), (box.bottom - bh * 0.08f).coerceIn(0f, 1f), bw * 0.14f, bh * 0.09f),
                NormalizedEllipse((faceCx + bw * 0.28f).coerceIn(0f, 1f), (box.bottom - bh * 0.08f).coerceIn(0f, 1f), bw * 0.14f, bh * 0.09f),
            )

            val minX = ((box.left - bw * 0.08f) * width).toInt().coerceIn(0, width - 1)
            val maxX = ((box.right + bw * 0.08f) * width).toInt().coerceIn(0, width - 1)
            val minY = ((box.top - bh * 0.05f) * height).toInt().coerceIn(0, height - 1)
            val maxY = ((box.bottom + bh * 0.08f) * height).toInt().coerceIn(0, height - 1)
            if (maxX <= minX || maxY <= minY) continue

            for (yPos in minY..maxY) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val yNorm = yPos * invH
                val pxRow = yPos * width
                for (xPos in minX..maxX) {
                    val xNorm = xPos * invW

                    var dodgeW = 0f
                    for (dz in dodgeZones) {
                        val dx = (xNorm - dz.cx) / dz.rx
                        val dy = (yNorm - dz.cy) / dz.ry
                        val d2 = dx * dx + dy * dy
                        if (d2 < 1f) {
                            val w = (1f - d2).let { it * it }
                            if (w > dodgeW) dodgeW = w
                        }
                    }

                    var burnW = 0f
                    for (bz in burnZones) {
                        val dx = (xNorm - bz.cx) / bz.rx
                        val dy = (yNorm - bz.cy) / bz.ry
                        val d2 = dx * dx + dy * dy
                        if (d2 < 1f) {
                            val w = (1f - d2).let { it * it }
                            if (w > burnW) burnW = w
                        }
                    }

                    val netShift = dodgeW * 0.14f - burnW * 0.11f
                    if (abs(netShift) < 0.004f) continue

                    // Protect eyes, brows, and lips from Dodge & Burn
                    var guard = 1f
                    for (ez in profile.eyeZones + profile.browZones + profile.lipZones) {
                        val edx = (xNorm - ez.cx) / ez.rx.coerceAtLeast(0.01f)
                        val edy = (yNorm - ez.cy) / ez.ry.coerceAtLeast(0.01f)
                        val ed = sqrt(edx * edx + edy * edy)
                        if (ed < 1.15f) {
                            guard *= if (ed <= 0.70f) 0f else ((ed - 0.70f) / 0.45f).coerceIn(0f, 1f)
                        }
                    }
                    if (guard <= 0.02f) continue

                    val idx = pxRow + xPos
                    val c = pixels[idx]
                    val r = ((c ushr 16) and 0xFF).toFloat()
                    val g = ((c ushr 8) and 0xFF).toFloat()
                    val b = (c and 0xFF).toFloat()
                    val yVal = 0.299f * r + 0.587f * g + 0.114f * b
                    val yNormVal = (yVal / 255f).coerceIn(0f, 1f)
                    val bellGuard = (4f * yNormVal * (1f - yNormVal)).coerceIn(0.18f, 1f)

                    val gain = (1f + netShift * level * guard * bellGuard).coerceIn(0.84f, 1.18f)
                    pixels[idx] = Color.argb(
                        Color.alpha(c),
                        (r * gain).roundToInt().coerceIn(0, 255),
                        (g * gain).roundToInt().coerceIn(0, 255),
                        (b * gain).roundToInt().coerceIn(0, 255),
                    )
                }
            }
        }
    }

    suspend fun applyLipsAndTeethPolishInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceSkinProfiles: List<FaceSkinProfile>,
        lipsTeethLevel: Float,
    ) {
        val level = lipsTeethLevel.coerceIn(0f, 1f)
        if (level <= 0.02f || width < 8 || height < 8 || faceSkinProfiles.isEmpty()) return

        for (profile in faceSkinProfiles) {
            for (lip in profile.lipZones) {
                val cx = lip.cx * width
                val cy = lip.cy * height
                val rx = (lip.rx * width).coerceAtLeast(5f)
                val ry = (lip.ry * height).coerceAtLeast(3f)

                val minX = (cx - rx).toInt().coerceIn(1, width - 2)
                val maxX = (cx + rx).toInt().coerceIn(1, width - 2)
                val minY = (cy - ry).toInt().coerceIn(1, height - 2)
                val maxY = (cy + ry).toInt().coerceIn(1, height - 2)
                if (maxX <= minX || maxY <= minY) continue

                for (yPos in minY..maxY) {
                    if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                    val dy = (yPos - cy) / ry
                    val row = yPos * width
                    for (xPos in minX..maxX) {
                        val dx = (xPos - cx) / rx
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist >= 1f) continue

                        val zoneW = if (dist <= 0.55f) 1f else {
                            val u = ((dist - 0.55f) / 0.45f).coerceIn(0f, 1f)
                            1f - u * u * (3f - 2f * u)
                        }
                        val idx = row + xPos
                        val c = pixels[idx]
                        var r = ((c ushr 16) and 0xFF).toFloat()
                        var g = ((c ushr 8) and 0xFF).toFloat()
                        var b = (c and 0xFF).toFloat()
                        val y = 0.299f * r + 0.587f * g + 0.114f * b

                        val maxC = max(r, max(g, b))
                        val minC = min(r, min(g, b))
                        val sat = if (maxC > 1f) (maxC - minC) / maxC else 0f

                        // 1. Teeth: inner central mouth area with lower saturation & medium-high luminance
                        val isInnerToothBand = abs(dy) < 0.46f && abs(dx) < 0.72f
                        if (isInnerToothBand && y > 105f && sat < 0.34f) {
                            val toothW = (1f - sat / 0.34f).coerceIn(0f, 1f) * zoneW * level
                            // Neutralize yellow teeth cast (lift blue channel gently + crisp brightness)
                            val targetNeutral = (r * 0.52f + g * 0.48f).coerceIn(0f, 255f)
                            val bLifted = b + (targetNeutral - b).coerceAtLeast(0f) * 0.65f * toothW + 5f * toothW
                            val lumaBoost = 13f * toothW * ((242f - y) / 137f).coerceIn(0.15f, 1f)
                            r = (r + lumaBoost * 0.85f).coerceIn(0f, 255f)
                            g = (g + lumaBoost * 0.92f).coerceIn(0f, 255f)
                            b = (bLifted + lumaBoost).coerceIn(0f, 255f)
                            pixels[idx] = Color.argb(
                                Color.alpha(c),
                                r.roundToInt().coerceIn(0, 255),
                                g.roundToInt().coerceIn(0, 255),
                                b.roundToInt().coerceIn(0, 255),
                            )
                        } else if (r > g + 10f && r > b + 14f && y in 36f..220f) {
                            // 2. Lips: gentle healthy richness + crisp texture
                            val nAvg = (
                                lumaOf(pixels[idx - 1]) + lumaOf(pixels[idx + 1]) +
                                    lumaOf(pixels[idx - width]) + lumaOf(pixels[idx + width])
                                ) * 0.25f
                            val micro = ((y - nAvg) * 0.45f * zoneW * level).coerceIn(-8f, 8f)
                            val lipVib = 1f + 0.16f * zoneW * level
                            val targetY = (y + micro).coerceIn(0f, 255f)
                            r = (targetY + (r - y) * lipVib).coerceIn(0f, 255f)
                            g = (targetY + (g - y) * lipVib).coerceIn(0f, 255f)
                            b = (targetY + (b - y) * lipVib).coerceIn(0f, 255f)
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
        }
    }

    suspend fun applyDehazeInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        dehazeLevel: Float,
    ) {
        val level = dehazeLevel.coerceIn(0f, 1f)
        if (level <= 0.02f || width < 16 || height < 16) return

        val longest = max(width, height)
        val gridDim = 280
        val scale = if (longest > gridDim) gridDim.toFloat() / longest.toFloat() else 1f
        val gW = (width * scale).roundToInt().coerceIn(8, width)
        val gH = (height * scale).roundToInt().coerceIn(8, height)
        val gTotal = gW * gH

        val dark = FloatArray(gTotal)
        val lumas = FloatArray(gTotal)
        val stepX = width.toFloat() / gW.toFloat()
        val stepY = height.toFloat() / gH.toFloat()

        var topAirR = 0.0
        var topAirG = 0.0
        var topAirB = 0.0
        var topAirCount = 0

        for (gy in 0 until gH) {
            if ((gy and 31) == 0) currentCoroutineContext().ensureActive()
            val sy = (gy * stepY + stepY * 0.5f).toInt().coerceIn(0, height - 1)
            val srcRow = sy * width
            val dstRow = gy * gW
            for (gx in 0 until gW) {
                val sx = (gx * stepX + stepX * 0.5f).toInt().coerceIn(0, width - 1)
                val c = pixels[srcRow + sx]
                val r = ((c ushr 16) and 0xFF) / 255f
                val g = ((c ushr 8) and 0xFF) / 255f
                val b = (c and 0xFF) / 255f
                val minCh = min(r, min(g, b))
                val k = dstRow + gx
                dark[k] = minCh
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                lumas[k] = luma
                if (minCh > 0.72f && luma > 0.78f) {
                    topAirR += r
                    topAirG += g
                    topAirB += b
                    topAirCount++
                }
            }
        }

        val airR: Float
        val airG: Float
        val airB: Float
        if (topAirCount >= 8) {
            airR = (topAirR / topAirCount).toFloat().coerceIn(0.80f, 0.96f) * 255f
            airG = (topAirG / topAirCount).toFloat().coerceIn(0.80f, 0.96f) * 255f
            airB = (topAirB / topAirCount).toFloat().coerceIn(0.80f, 0.96f) * 255f
        } else {
            airR = 232f
            airG = 234f
            airB = 238f
        }

        val blurR = (max(gW, gH) * 0.032f).roundToInt().coerceIn(3, 12)
        boxBlurSeparableInPlace(dark, gW, gH, blurR)

        val omega = level * 0.68f
        val transMap = FloatArray(gTotal)
        for (k in 0 until gTotal) {
            // Smooth haze transmission while protecting already-clean dark tones
            val hazeEst = (dark[k] / 0.92f).coerceIn(0f, 1f)
            transMap[k] = (1f - omega * hazeEst).coerceIn(0.36f, 1f)
        }

        val xScale = (gW - 1).toFloat() / max(1, width - 1).toFloat()
        val yScale = (gH - 1).toFloat() / max(1, height - 1).toFloat()
        val gx0 = IntArray(width)
        val gx1 = IntArray(width)
        val gtx = FloatArray(width)
        for (xPos in 0 until width) {
            val fx = xPos * xScale
            val x0 = fx.toInt().coerceIn(0, gW - 1)
            gx0[xPos] = x0
            gx1[xPos] = min(x0 + 1, gW - 1)
            gtx[xPos] = fx - x0
        }

        val invBlend = 1f - level * 0.85f
        val activeBlend = level * 0.85f
        val vibGain = 1f + level * 0.14f

        for (yPos in 0 until height) {
            if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
            val fy = yPos * yScale
            val y0 = fy.toInt().coerceIn(0, gH - 1)
            val y1 = min(y0 + 1, gH - 1)
            val ty = fy - y0
            val r0 = y0 * gW
            val r1 = y1 * gW
            val pxRow = yPos * width

            for (xPos in 0 until width) {
                val x0 = gx0[xPos]
                val x1 = gx1[xPos]
                val tx = gtx[xPos]
                val t = transMap[r0 + x0] * (1f - tx) * (1f - ty) +
                    transMap[r0 + x1] * tx * (1f - ty) +
                    transMap[r1 + x0] * (1f - tx) * ty +
                    transMap[r1 + x1] * tx * ty
                val invT = 1f / t.coerceIn(0.36f, 1f)
                val veilMix = 1f - t

                val idx = pxRow + xPos
                val c = pixels[idx]
                val r = ((c ushr 16) and 0xFF).toFloat()
                val g = ((c ushr 8) and 0xFF).toFloat()
                val b = (c and 0xFF).toFloat()

                val recR = ((r - airR * veilMix) * invT).coerceIn(0f, 255f)
                val recG = ((g - airG * veilMix) * invT).coerceIn(0f, 255f)
                val recB = ((b - airB * veilMix) * invT).coerceIn(0f, 255f)

                var outR = r * invBlend + recR * activeBlend
                var outG = g * invBlend + recG * activeBlend
                var outB = b * invBlend + recB * activeBlend

                val outY = 0.299f * outR + 0.587f * outG + 0.114f * outB
                outR = (outY + (outR - outY) * vibGain).coerceIn(0f, 255f)
                outG = (outY + (outG - outY) * vibGain).coerceIn(0f, 255f)
                outB = (outY + (outB - outY) * vibGain).coerceIn(0f, 255f)

                pixels[idx] = Color.argb(
                    Color.alpha(c),
                    outR.roundToInt().coerceIn(0, 255),
                    outG.roundToInt().coerceIn(0, 255),
                    outB.roundToInt().coerceIn(0, 255),
                )
            }
        }
    }

    suspend fun applySubjectRelightInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceBoxesNormalized: List<RectF>,
        subjectMask: SubjectSegmentationMask?,
        relightLevel: Float,
    ) {
        val level = relightLevel.coerceIn(-1f, 1f)
        if (abs(level) <= 0.02f || width < 16 || height < 16) return

        val longest = max(width, height)
        val gridDim = 260
        val scale = if (longest > gridDim) gridDim.toFloat() / longest.toFloat() else 1f
        val gW = (width * scale).roundToInt().coerceIn(8, width)
        val gH = (height * scale).roundToInt().coerceIn(8, height)
        val gTotal = gW * gH
        val fgMap = FloatArray(gTotal)

        val invBmX = 1f / max(1, gW - 1).toFloat()
        val invBmY = 1f / max(1, gH - 1).toFloat()

        for (gy in 0 until gH) {
            if ((gy and 31) == 0) currentCoroutineContext().ensureActive()
            val yNorm = gy * invBmY
            val row = gy * gW
            for (gx in 0 until gW) {
                val xNorm = gx * invBmX
                var fg = subjectMask?.sample(xNorm, yNorm) ?: 0f

                if (subjectMask == null) {
                    if (faceBoxesNormalized.isNotEmpty()) {
                        for (box in faceBoxesNormalized) {
                            val bw = box.width().coerceAtLeast(0.05f)
                            val bh = box.height().coerceAtLeast(0.05f)
                            val cx = (box.left + box.right) * 0.5f
                            val cy = (box.top + box.bottom) * 0.5f + bh * 0.35f
                            val dx = (xNorm - cx) / (bw * 1.45f)
                            val dy = (yNorm - cy) / (bh * 1.75f)
                            val d = sqrt(dx * dx + dy * dy)
                            if (d < 1f) {
                                val w = (1f - d).pow(1.2f)
                                if (w > fg) fg = w
                            }
                        }
                    } else {
                        val dx = (xNorm - 0.5f) / 0.42f
                        val dy = (yNorm - 0.5f) / 0.46f
                        val d = sqrt(dx * dx + dy * dy)
                        if (d < 1f) {
                            fg = (1f - d * d).pow(1.3f)
                        }
                    }
                }
                fgMap[row + gx] = fg
            }
        }

        // Feather the subject matte softly so relighting looks like an optical studio reflector
        val featherR = (max(gW, gH) * 0.025f).roundToInt().coerceIn(4, 10)
        boxBlurSeparableInPlace(fgMap, gW, gH, featherR)

        val xScale = (gW - 1).toFloat() / max(1, width - 1).toFloat()
        val yScale = (gH - 1).toFloat() / max(1, height - 1).toFloat()
        val gx0 = IntArray(width)
        val gx1 = IntArray(width)
        val gtx = FloatArray(width)
        for (xPos in 0 until width) {
            val fx = xPos * xScale
            val x0 = fx.toInt().coerceIn(0, gW - 1)
            gx0[xPos] = x0
            gx1[xPos] = min(x0 + 1, gW - 1)
            gtx[xPos] = fx - x0
        }

        for (yPos in 0 until height) {
            if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
            val fy = yPos * yScale
            val y0 = fy.toInt().coerceIn(0, gH - 1)
            val y1 = min(y0 + 1, gH - 1)
            val ty = fy - y0
            val r0 = y0 * gW
            val r1 = y1 * gW
            val pxRow = yPos * width

            for (xPos in 0 until width) {
                val x0 = gx0[xPos]
                val x1 = gx1[xPos]
                val tx = gtx[xPos]
                val fg = (fgMap[r0 + x0] * (1f - tx) * (1f - ty) +
                    fgMap[r0 + x1] * tx * (1f - ty) +
                    fgMap[r1 + x0] * (1f - tx) * ty +
                    fgMap[r1 + x1] * tx * ty).coerceIn(0f, 1f)
                val bg = 1f - fg

                val idx = pxRow + xPos
                val c = pixels[idx]
                var r = ((c ushr 16) and 0xFF).toFloat()
                var g = ((c ushr 8) and 0xFF).toFloat()
                var b = (c and 0xFF).toFloat()
                val lumaN = ((0.299f * r + 0.587f * g + 0.114f * b) / 255f).coerceIn(0f, 1f)

                if (level > 0f) {
                    // Studio reflector lift on subject + gentle background suppression
                    val highlightGuard = (1f - lumaN.pow(2.2f) * 0.72f).coerceIn(0.25f, 1f)
                    val subjGain = 1f + level * 0.28f * fg * highlightGuard
                    val bgGain = 1f - level * 0.14f * bg
                    val gain = subjGain * bgGain
                    val warmLift = level * 3.5f * fg * highlightGuard
                    r = (r * gain + warmLift).coerceIn(0f, 255f)
                    g = (g * gain + warmLift * 0.45f).coerceIn(0f, 255f)
                    b = (b * gain - warmLift * 0.35f).coerceIn(0f, 255f)
                } else {
                    // Low-key moody spotlight: darken perimeter/background while preserving subject anchor
                    val absL = -level
                    val bgGain = 1f - absL * 0.34f * bg
                    val subjPop = 1f + absL * 0.08f * fg * (1f - lumaN * 0.5f)
                    val gain = bgGain * subjPop
                    r = (r * gain).coerceIn(0f, 255f)
                    g = (g * gain).coerceIn(0f, 255f)
                    b = (b * gain).coerceIn(0f, 255f)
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

    private inline fun lumaOf(c: Int): Float =
        0.299f * ((c ushr 16) and 0xFF) + 0.587f * ((c ushr 8) and 0xFF) + 0.114f * (c and 0xFF)

    private fun boxBlurSeparableInPlace(data: FloatArray, width: Int, height: Int, radius: Int) {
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
