package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class EnhanceStageProgress(
    val progress: Float,
    val title: String,
    val detail: String? = null,
)

data class LocalEnhanceResult(
    val bitmap: Bitmap,
    val analysis: SceneAnalysis,
    val appliedPreset: ScenePreset,
    val appliedSteps: List<String>,
)

enum class PortraitStyle(val label: String) {
    NATURAL("Natural"),
    DRAMATIC("Dramatic"),
    EDITORIAL_BW("Editorial B&W"),
}

enum class FilmLook(val label: String, val isMonochrome: Boolean = false) {
    NONE("None"),
    WARM_PORTRAIT("Warm Film"),
    EDITORIAL("Editorial"),
    GOLDEN_HOUR("Golden"),
    CHROMA_64("Chroma 64"),
    NIGHT_NEON_800("Night Neon 800"),
    TEAL_GOLD("Cinema"),
    VIVID_SLIDE("Vivid Slide"),
    MONO_RANGE("Mono", isMonochrome = true),
    SILVER_NOIR("Noir", isMonochrome = true),
    CLASSIC_400("Classic 400", isMonochrome = true),
    PLATINUM("Platinum", isMonochrome = true),
    SELENIUM("Selenium", isMonochrome = true),
}

private data class EnhanceProfileParams(
    val wbStrength: Float,
    val shadowGamma: Float,
    val blackToeStrength: Float,
    val sCurveBlend: Float,
    val highlightCompress: Float,
    val vibranceStrength: Float,
    val skinVibranceStrength: Float,
    val clarityAmount: Float,
    val clarityRadius: Int,
    val sharpAmount: Float,
    val sharpThreshold: Float,
    val lumaDenoiseThreshold: Float,
    val chromaDenoiseRadius: Int,
    val faceFillLift: Float,
    val faceSharpScale: Float,
    val dslrOpticalFalloff: Float,
)

/**
 * Pure on-device computational photography enhancer with scene-aware adaptation
 * (DSLR / Full-Frame Optical, Daylight, Night Moody Blacks, Portrait, Landscape, Food).
 */
object LocalPhotoEnhancer {

    private const val MAX_WORKING_DIMENSION = 4608
    private const val UPSCALE_TRIGGER_DIMENSION = 1200

    suspend fun enhance(
        source: Bitmap,
        preset: ScenePreset = ScenePreset.AUTO,
        existingAnalysis: SceneAnalysis? = null,
        skinSmoothLevel: Float = 0.15f,
        portraitStyle: PortraitStyle = PortraitStyle.NATURAL,
        skipDenoisePass: Boolean = false,
        onProgress: ((Float) -> Unit)? = null,
        onStageProgress: ((EnhanceStageProgress) -> Unit)? = null,
    ): Result<LocalEnhanceResult> = withContext(Dispatchers.Default) {
        try {
            fun emitStage(progress: Float, title: String, detail: String? = null) {
                val clamped = progress.coerceIn(0f, 1f)
                onProgress?.invoke(clamped)
                onStageProgress?.invoke(
                    EnhanceStageProgress(
                        progress = clamped,
                        title = title,
                        detail = detail,
                    )
                )
            }

            if (existingAnalysis == null) {
                emitStage(0.05f, "Analyzing light & scene", "${source.width}×${source.height} px")
            } else {
                emitStage(0.05f, "Preparing scene profile", "${source.width}×${source.height} px")
            }
            val safeSkinSmooth = skinSmoothLevel.coerceIn(0f, 1f)
            val analysis = existingAnalysis ?: SceneAnalyzer.analyze(source)
            val resolvedPreset = if (preset == ScenePreset.AUTO) {
                analysis.recommendedPreset
            } else {
                preset
            }
            val activePortraitStyle = if (resolvedPreset == ScenePreset.PORTRAIT ||
                (portraitStyle != PortraitStyle.NATURAL && analysis.faceCount > 0)
            ) {
                portraitStyle
            } else {
                PortraitStyle.NATURAL
            }

            val isNightFaceCombo =
                (resolvedPreset == ScenePreset.PORTRAIT && analysis.lighting == LightingCondition.NIGHT) ||
                    (resolvedPreset == ScenePreset.NIGHT && analysis.faceCount > 0)

            val presetBadge = if (activePortraitStyle != PortraitStyle.NATURAL) {
                activePortraitStyle.label
            } else {
                resolvedPreset.label
            }
            emitStage(0.12f, "Measuring histogram & white point", "Profile: $presetBadge")

            val params = buildParams(resolvedPreset, isNightFaceCombo, activePortraitStyle)
            val working = prepareWorkingBitmap(source)
            val width = working.width
            val height = working.height
            val totalPixels = width * height

            val pixels = IntArray(totalPixels)
            working.getPixels(pixels, 0, width, 0, 0, width, height)
            if (working !== source) {
                working.recycle()
            }
            currentCoroutineContext().ensureActive()

            // 1. Histogram + White Balance gains
            val hist = IntArray(256)
            var sumR = 0.0
            var sumG = 0.0
            var sumB = 0.0
            var validWbCount = 0

            for (i in 0 until totalPixels) {
                val c = pixels[i]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val y = 0.299f * r + 0.587f * g + 0.114f * b
                hist[y.roundToInt().coerceIn(0, 255)]++
                if (y in 24f..232f) {
                    sumR += r
                    sumG += g
                    sumB += b
                    validWbCount++
                }
            }

            var gainR = 1.0f
            var gainG = 1.0f
            var gainB = 1.0f
            if (validWbCount > 100) {
                val avgR = (sumR / validWbCount).toFloat().coerceAtLeast(1f)
                val avgG = (sumG / validWbCount).toFloat().coerceAtLeast(1f)
                val avgB = (sumB / validWbCount).toFloat().coerceAtLeast(1f)
                val avgGray = (avgR + avgG + avgB) / 3f
                gainR = (1f + params.wbStrength * ((avgGray / avgR) - 1f)).coerceIn(0.88f, 1.12f)
                gainG = (1f + params.wbStrength * ((avgGray / avgG) - 1f)).coerceIn(0.92f, 1.08f)
                gainB = (1f + params.wbStrength * ((avgGray / avgB) - 1f)).coerceIn(0.88f, 1.12f)
            }

            // Black/white percentile anchors
            val lowTarget = (totalPixels * 0.008f).toInt()
            val highTarget = (totalPixels * 0.995f).toInt()
            var cumulative = 0
            var blackPoint = 0
            var whitePoint = 255
            var foundBlack = false
            for (bin in 0..255) {
                cumulative += hist[bin]
                if (!foundBlack && cumulative >= lowTarget) {
                    blackPoint = bin
                    foundBlack = true
                }
                if (cumulative >= highTarget) {
                    whitePoint = bin
                    break
                }
            }
            val effectiveBlack = when (resolvedPreset) {
                ScenePreset.NIGHT -> min(blackPoint + 4, 24).toFloat()
                ScenePreset.DSLR -> min(blackPoint + 2, 28).toFloat()
                else -> min(blackPoint, 40).toFloat()
            }
            val effectiveWhite = max(whitePoint, 214).toFloat()
            val levelSpan = (effectiveWhite - effectiveBlack).coerceAtLeast(120f)

            val faceMask = buildCompactFaceMask(
                width = width,
                height = height,
                normalizedBoxes = analysis.faceBoxesNormalized,
                faceSkinProfiles = analysis.faceSkinProfiles,
            )
            val featureExclusionMask = buildCompactExclusionMask(
                width = width,
                height = height,
                faceSkinProfiles = analysis.faceSkinProfiles,
            )
            val dslrFocusMask = if (params.dslrOpticalFalloff > 0f) {
                buildCompactDslrSubjectMask(width, height, analysis.faceBoxesNormalized)
            } else {
                null
            }
            val invMaxX = 1f / max(1, width - 1).toFloat()
            val invMaxY = 1f / max(1, height - 1).toFloat()

            // 2. Tone curve, black-anchor toe (for rich Night/DSLR blacks), highlight roll-off & vibrance
            val yChan = FloatArray(totalPixels)
            val cbChan = FloatArray(totalPixels)
            val crChan = FloatArray(totalPixels)

            val isEditorialBw = activePortraitStyle == PortraitStyle.EDITORIAL_BW
            val isDramatic = activePortraitStyle == PortraitStyle.DRAMATIC
            emitStage(
                0.22f,
                when {
                    isEditorialBw -> "Panchromatic B&W channels"
                    isDramatic -> "Dramatic contrast & tone"
                    resolvedPreset == ScenePreset.NIGHT -> "Deep blacks & highlight protection"
                    else -> "Tone curve & dynamic range"
                },
                "Balancing shadows, highlights & color",
            )

            for (yPos in 0 until height) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val yNormCoord = yPos * invMaxY
                val row = yPos * width
                for (xPos in 0 until width) {
                    val i = row + xPos
                    val c = pixels[i]
                    var r = ((c ushr 16) and 0xFF) * gainR
                    var g = ((c ushr 8) and 0xFF) * gainG
                    var b = (c and 0xFF) * gainB

                    val y = if (isEditorialBw) {
                        // Panchromatic portrait red-orange lens filter luminance (glowing skin, sculptural eyes & shadows)
                        0.38f * r + 0.52f * g + 0.10f * b
                    } else {
                        0.299f * r + 0.587f * g + 0.114f * b
                    }
                    val normY = ((y - effectiveBlack) / levelSpan).coerceIn(0f, 1f)

                    val fWeight = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                    val effectiveGamma = params.shadowGamma - (fWeight * params.faceFillLift)
                    val gammaY = normY.pow(effectiveGamma.coerceIn(0.75f, 1.15f))
                    val sCurve = gammaY * gammaY * (3f - 2f * gammaY)
                    var targetNormY = (1f - params.sCurveBlend) * gammaY + params.sCurveBlend * sCurve

                    // Deep black toe: keeps dark shadows ink-deep & rich instead of muddy gray
                    if (params.blackToeStrength > 0f && targetNormY < 0.28f) {
                        val t = 1f - (targetNormY / 0.28f)
                        targetNormY = (targetNormY * (1f - params.blackToeStrength * t * t)).coerceIn(0f, 1f)
                    }

                    // Filmic highlight roll-off (protects bright sky, lights & skin highlights)
                    if (params.highlightCompress > 0f && targetNormY > 0.76f) {
                        val excess = targetNormY - 0.76f
                        targetNormY = 0.76f + excess * (1f - params.highlightCompress)
                    }

                    val targetY = targetNormY * 255f
                    if (isEditorialBw) {
                        yChan[i] = targetY
                        cbChan[i] = 0f
                        crChan[i] = 0f
                    } else {
                        val scale = if (y > 1f) (targetY / y).coerceIn(0.65f, 1.55f) else 1f
                        r *= scale
                        g *= scale
                        b *= scale

                        // Smart vibrance with skin protection (and restrained near pure black so noise doesn't turn colorful)
                        val maxC = max(r, max(g, b))
                        val minC = min(r, min(g, b))
                        val sat = if (maxC > 1f) (maxC - minC) / maxC else 0f
                        val isWarmSkinLike = (r > g && g > b && (r - b) < 95f) || fWeight > 0.25f
                        val darkSatDamp = if (resolvedPreset == ScenePreset.NIGHT && targetY < 26f) {
                            (targetY / 26f).coerceIn(0.25f, 1f)
                        } else {
                            1f
                        }
                        val vibrance = if (isWarmSkinLike) {
                            params.skinVibranceStrength * (1f - sat)
                        } else {
                            params.vibranceStrength * (1f - sat) * darkSatDamp
                        }

                        val tonedY = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f)
                        r = (tonedY + (r - tonedY) * (1f + vibrance)).coerceIn(0f, 255f)
                        g = (tonedY + (g - tonedY) * (1f + vibrance)).coerceIn(0f, 255f)
                        b = (tonedY + (b - tonedY) * (1f + vibrance)).coerceIn(0f, 255f)

                        val finalY = 0.299f * r + 0.587f * g + 0.114f * b
                        yChan[i] = finalY
                        cbChan[i] = -0.168736f * r - 0.331264f * g + 0.5f * b
                        crChan[i] = 0.5f * r - 0.418688f * g - 0.081312f * b
                    }
                }
            }
            // 3. In-place Chroma denoise (skipped for monochrome Editorial B&W or pre-fused Neural AI)
            if (!skipDenoisePass && !isEditorialBw && params.chromaDenoiseRadius > 0) {
                emitStage(0.36f, "Chroma noise reduction", "Clean shadows & smooth transitions")
                boxBlurSeparableInPlace(cbChan, width, height, radius = params.chromaDenoiseRadius)
                boxBlurSeparableInPlace(crChan, width, height, radius = params.chromaDenoiseRadius)
            }
            emitStage(
                0.52f,
                when {
                    skipDenoisePass -> "Preserving native AI sharpness"
                    faceMask != null -> "Protecting skin, eyes & brows"
                    else -> "Edge-aware denoising"
                },
                when {
                    skipDenoisePass -> "Skipping duplicate detail smoothing"
                    isNightFaceCombo -> "Night portrait mode"
                    else -> "Preserving natural texture"
                },
            )

            // 4. Edge-preserving luma denoise + multi-scale clarity + optical DSLR bokeh & sharpening
            val effectiveThreshold = params.lumaDenoiseThreshold + safeSkinSmooth * 14f
            val blendedY = if (skipDenoisePass && safeSkinSmooth <= 0.02f) {
                yChan.copyOf()
            } else {
                edgePreservingSmooth3x3(
                    src = yChan,
                    width = width,
                    height = height,
                    threshold = effectiveThreshold,
                )
            }
            // Blend denoised result directly back in-place, preserving natural skin pores and crisp eyes/lips/nose
            if (!skipDenoisePass && (faceMask != null || featureExclusionMask != null)) {
                for (yPos in 0 until height) {
                    if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                    val yNormCoord = yPos * invMaxY
                    val row = yPos * width
                    for (xPos in 0 until width) {
                        val i = row + xPos
                        val xNormCoord = xPos * invMaxX
                        val exclWeight = featureExclusionMask?.sample(xNormCoord, yNormCoord) ?: 0f
                        if (exclWeight > 0.02f) {
                            // Never blur eyes, eyelashes, eyebrows, nostrils, or lips
                            val smoothFactor = (1f - exclWeight).coerceIn(0f, 1f)
                            blendedY[i] = yChan[i] * (1f - smoothFactor) + blendedY[i] * smoothFactor
                        } else {
                            val fWeight = faceMask?.sample(xNormCoord, yNormCoord) ?: 0f
                            if (fWeight > 0.01f) {
                                val smoothFactor = (0.12f + 0.88f * safeSkinSmooth) * fWeight + (1f - fWeight)
                                blendedY[i] = yChan[i] * (1f - smoothFactor) + blendedY[i] * smoothFactor
                            }
                        }
                    }
                }
            }

            // Reuse yChan buffer in-place for broadBlur (zero extra full-frame float allocation)
            System.arraycopy(blendedY, 0, yChan, 0, totalPixels)
            boxBlurSeparableInPlace(yChan, width, height, radius = params.clarityRadius)
            val broadBlur = yChan
            emitStage(
                0.72f,
                if (dslrFocusMask != null) "Depth & focus separation" else "Micro-contrast & clarity",
                "Multi-scale detail sharpening",
            )
            val tightBlur = gaussianBlur3x3(blendedY, width, height)
            val opticalSoftY = if (dslrFocusMask != null) {
                boxBlurSeparable(blendedY, width, height, radius = 3)
            } else {
                null
            }
            emitStage(
                0.84f,
                when {
                    isEditorialBw -> "Silver-halide B&W grain"
                    isDramatic -> "Chiaroscuro & tone shaping"
                    else -> "Final sharpening & color"
                },
                "${width}×${height} px",
            )

            // Overwrite pixels array in-place as final ARGB output
            for (yPos in 0 until height) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val yNormCoord = yPos * invMaxY
                val row = yPos * width
                for (xPos in 0 until width) {
                    val i = row + xPos
                    val xNormCoord = xPos * invMaxX
                    val baseY = blendedY[i]
                    val fWeight = faceMask?.sample(xNormCoord, yNormCoord) ?: 0f

                    val midWeight = 1f - abs(baseY / 127.5f - 1f) * 0.45f
                    val faceClarityAttenuation = if (isDramatic) {
                        // Dramatic keeps sculptural facial lines, pores & beard/brow relief crisp
                        1f + 0.22f * fWeight
                    } else {
                        1f - (0.15f + 0.55f * safeSkinSmooth) * fWeight
                    }
                    val clarityCap = if (isDramatic) 42f else 26f
                    val clarityDelta =
                        ((baseY - broadBlur[i]) * params.clarityAmount * midWeight * faceClarityAttenuation)
                            .coerceIn(-clarityCap, clarityCap)

                    val highFreq = baseY - tightBlur[i]
                    val shadowNoiseGate = if ((resolvedPreset == ScenePreset.NIGHT || isDramatic) && baseY < 38f) {
                        (baseY / 38f).coerceIn(0.15f, 1f)
                    } else {
                        1f
                    }
                    val dynamicFaceSharpScale = (0.90f - 0.50f * safeSkinSmooth).coerceIn(0.35f, 0.95f)
                    val exclWeight = featureExclusionMask?.sample(xNormCoord, yNormCoord) ?: 0f
                    val baseFaceSharpScale = if (isDramatic) {
                        1f + fWeight * 0.14f
                    } else {
                        1f - fWeight * (1f - min(params.faceSharpScale, dynamicFaceSharpScale))
                    }
                    // Keep eyes, eyelashes, brows, nose ridge & lips razor crisp
                    val faceSharpScale = baseFaceSharpScale * (1f - exclWeight) + (1f + 0.14f * exclWeight) * exclWeight
                    val focusWeight = dslrFocusMask?.sample(xNormCoord, yNormCoord) ?: 1f

                    val activeSharpAmount = if (skipDenoisePass) params.sharpAmount * 0.78f else params.sharpAmount
                    val sharpDelta = if (abs(highFreq) > params.sharpThreshold) {
                        (highFreq * activeSharpAmount * shadowNoiseGate * faceSharpScale * focusWeight)
                            .coerceIn(-34f, 34f)
                    } else {
                        0f
                    }

                    var enhancedY = (baseY + clarityDelta + sharpDelta).coerceIn(0f, 255f)

                    // Subtle optical falloff outside subject focus zone
                    if (opticalSoftY != null && focusWeight < 0.99f) {
                        val bgBlend = ((1f - focusWeight) * params.dslrOpticalFalloff).coerceIn(0f, 0.72f)
                        enhancedY = enhancedY * (1f - bgBlend) + opticalSoftY[i] * bgBlend
                    }

                    val alpha = Color.alpha(pixels[i])

                    if (isEditorialBw) {
                        // Editorial magazine monochrome: subtle studio spotlight falloff + fine silver halide micro-grain
                        val spotlight = 1f - (1f - focusWeight) * 0.22f
                        val monoY = (enhancedY * spotlight).coerceIn(0f, 255f)
                        val yNorm = monoY / 255f
                        val midBell = (4f * yNorm * (1f - yNorm)).coerceIn(0.10f, 1f)
                        var h = i * 374761393 + (i ushr 7) * 668265263
                        h = (h xor (h ushr 13)) * 1274126177
                        val grainDelta = (((h ushr 24) and 0xFF) / 127.5f - 1f) * 5.2f * midBell
                        val finalMono = (monoY + grainDelta).roundToInt().coerceIn(0, 255)
                        pixels[i] = Color.argb(alpha, finalMono, finalMono, finalMono)
                    } else if (isDramatic) {
                        // Dramatic chiaroscuro spotlight + weathered charcoal/bronze editorial palette
                        val spotlight = 1f - (1f - focusWeight) * 0.30f
                        val litY = (enhancedY * spotlight).coerceIn(0f, 255f)
                        val cb = cbChan[i] * 0.68f
                        val cr = crChan[i] * 0.68f

                        var outR = (litY + 1.402f * cr).coerceIn(0f, 255f)
                        var outG = (litY - 0.344136f * cb - 0.714136f * cr).coerceIn(0f, 255f)
                        var outB = (litY + 1.772f * cb).coerceIn(0f, 255f)

                        val yN = (litY / 255f).coerceIn(0f, 1f)
                        val shadW = (1f - yN).pow(1.65f)
                        val highW = yN.pow(1.35f)
                        outR = (outR - shadW * 5f + highW * 11f).coerceIn(0f, 255f)
                        outG = (outG - shadW * 1f + highW * 4f).coerceIn(0f, 255f)
                        outB = (outB + shadW * 3f - highW * 11f).coerceIn(0f, 255f)

                        pixels[i] = Color.argb(
                            alpha,
                            outR.roundToInt().coerceIn(0, 255),
                            outG.roundToInt().coerceIn(0, 255),
                            outB.roundToInt().coerceIn(0, 255),
                        )
                    } else {
                        val cb = cbChan[i]
                        val cr = crChan[i]

                        val outR = (enhancedY + 1.402f * cr).roundToInt().coerceIn(0, 255)
                        val outG = (enhancedY - 0.344136f * cb - 0.714136f * cr).roundToInt().coerceIn(0, 255)
                        val outB = (enhancedY + 1.772f * cb).roundToInt().coerceIn(0, 255)

                        pixels[i] = Color.argb(alpha, outR, outG, outB)
                    }
                }
            }

            emitStage(0.96f, "Composing base image", "${width}×${height} px")
            val resultBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            resultBitmap.setPixels(pixels, 0, width, 0, 0, width, height)

            emitStage(1f, "Done", "${width}×${height} px")
            val appliedSteps = buildAppliedStepsList(
                preset = resolvedPreset,
                isNightFaceCombo = isNightFaceCombo,
                portraitStyle = activePortraitStyle,
                originalWidth = source.width,
                outputWidth = width,
            )
            Result.success(
                LocalEnhanceResult(
                    bitmap = resultBitmap,
                    analysis = analysis,
                    appliedPreset = resolvedPreset,
                    appliedSteps = appliedSteps,
                )
            )
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(
                if (t is Exception) t else IllegalStateException(t.localizedMessage ?: "Enhancement failed", t)
            )
        }
    }

    private fun buildParams(
        preset: ScenePreset,
        isNightFaceCombo: Boolean,
        portraitStyle: PortraitStyle = PortraitStyle.NATURAL,
    ): EnhanceProfileParams {
        if (portraitStyle == PortraitStyle.DRAMATIC) {
            return EnhanceProfileParams(
                wbStrength = 0.14f,
                shadowGamma = 1.03f,
                blackToeStrength = 0.28f,
                sCurveBlend = 0.60f,
                highlightCompress = 0.34f,
                vibranceStrength = -0.34f,
                skinVibranceStrength = -0.44f,
                clarityAmount = 0.56f,
                clarityRadius = 11,
                sharpAmount = 1.05f,
                sharpThreshold = 1.8f,
                lumaDenoiseThreshold = 7f,
                chromaDenoiseRadius = 1,
                faceFillLift = 0.02f,
                faceSharpScale = 1.12f,
                dslrOpticalFalloff = 0.52f,
            )
        }
        if (portraitStyle == PortraitStyle.EDITORIAL_BW) {
            return EnhanceProfileParams(
                wbStrength = 0.20f,
                shadowGamma = 0.96f,
                blackToeStrength = 0.24f,
                sCurveBlend = 0.58f,
                highlightCompress = 0.28f,
                vibranceStrength = 0f,
                skinVibranceStrength = 0f,
                clarityAmount = 0.38f,
                clarityRadius = 13,
                sharpAmount = 0.90f,
                sharpThreshold = 2.6f,
                lumaDenoiseThreshold = 10f,
                chromaDenoiseRadius = 0,
                faceFillLift = 0.05f,
                faceSharpScale = 0.92f,
                dslrOpticalFalloff = 0.44f,
            )
        }

        return when (preset) {
            ScenePreset.DSLR -> EnhanceProfileParams(
                wbStrength = 0.28f,
                shadowGamma = 0.98f,
                blackToeStrength = 0.16f,
                sCurveBlend = 0.48f,
                highlightCompress = 0.28f,
                vibranceStrength = 0.28f,
                skinVibranceStrength = 0.06f,
                clarityAmount = 0.30f,
                clarityRadius = 14,
                sharpAmount = 0.84f,
                sharpThreshold = 3.2f,
                lumaDenoiseThreshold = 14f,
                chromaDenoiseRadius = 2,
                faceFillLift = 0.05f,
                faceSharpScale = 0.62f,
                dslrOpticalFalloff = 0.58f,
            )

            // Night Pro: deep velvety blacks + rich colors + clean chroma denoise (never washes out darks)
            ScenePreset.NIGHT -> EnhanceProfileParams(
                wbStrength = 0.18f,
                shadowGamma = 1.02f,
                blackToeStrength = 0.24f,
                sCurveBlend = 0.42f,
                highlightCompress = 0.30f,
                vibranceStrength = 0.34f,
                skinVibranceStrength = 0.08f,
                clarityAmount = 0.24f,
                clarityRadius = 12,
                sharpAmount = 0.66f,
                sharpThreshold = 5.8f,
                lumaDenoiseThreshold = 22f,
                chromaDenoiseRadius = 3,
                faceFillLift = if (isNightFaceCombo) 0.06f else 0f,
                faceSharpScale = 0.58f,
                dslrOpticalFalloff = 0f,
            )

            ScenePreset.PORTRAIT -> EnhanceProfileParams(
                wbStrength = 0.24f,
                shadowGamma = if (isNightFaceCombo) 0.95f else 0.95f,
                blackToeStrength = 0.08f,
                sCurveBlend = 0.30f,
                highlightCompress = 0.18f,
                vibranceStrength = 0.18f,
                skinVibranceStrength = 0.03f,
                clarityAmount = 0.20f,
                clarityRadius = 11,
                sharpAmount = 0.72f,
                sharpThreshold = 3.5f,
                lumaDenoiseThreshold = if (isNightFaceCombo) 16f else 11f,
                chromaDenoiseRadius = if (isNightFaceCombo) 2 else 1,
                faceFillLift = 0.03f,
                faceSharpScale = 0.82f,
                dslrOpticalFalloff = 0.22f,
            )

            ScenePreset.LANDSCAPE -> EnhanceProfileParams(
                wbStrength = 0.32f,
                shadowGamma = 0.92f,
                blackToeStrength = 0.10f,
                sCurveBlend = 0.42f,
                highlightCompress = 0.24f,
                vibranceStrength = 0.34f,
                skinVibranceStrength = 0.10f,
                clarityAmount = 0.34f,
                clarityRadius = 16,
                sharpAmount = 0.84f,
                sharpThreshold = 3.0f,
                lumaDenoiseThreshold = 13f,
                chromaDenoiseRadius = 1,
                faceFillLift = 0.04f,
                faceSharpScale = 0.65f,
                dslrOpticalFalloff = 0f,
            )

            ScenePreset.FOOD -> EnhanceProfileParams(
                wbStrength = 0.24f,
                shadowGamma = 0.91f,
                blackToeStrength = 0.08f,
                sCurveBlend = 0.40f,
                highlightCompress = 0.20f,
                vibranceStrength = 0.36f,
                skinVibranceStrength = 0.26f,
                clarityAmount = 0.30f,
                clarityRadius = 12,
                sharpAmount = 0.82f,
                sharpThreshold = 2.8f,
                lumaDenoiseThreshold = 14f,
                chromaDenoiseRadius = 1,
                faceFillLift = 0f,
                faceSharpScale = 0.80f,
                dslrOpticalFalloff = 0.30f,
            )

            ScenePreset.DAYLIGHT, ScenePreset.AUTO -> EnhanceProfileParams(
                wbStrength = 0.28f,
                shadowGamma = 0.94f,
                blackToeStrength = 0.08f,
                sCurveBlend = 0.36f,
                highlightCompress = 0.18f,
                vibranceStrength = 0.24f,
                skinVibranceStrength = 0.08f,
                clarityAmount = 0.24f,
                clarityRadius = 12,
                sharpAmount = 0.72f,
                sharpThreshold = 3.5f,
                lumaDenoiseThreshold = 16f,
                chromaDenoiseRadius = 1,
                faceFillLift = 0.06f,
                faceSharpScale = 0.65f,
                dslrOpticalFalloff = 0f,
            )
        }
    }

    private fun buildAppliedStepsList(
        preset: ScenePreset,
        isNightFaceCombo: Boolean,
        portraitStyle: PortraitStyle,
        originalWidth: Int,
        outputWidth: Int,
    ): List<String> {
        val list = mutableListOf<String>()
        when (preset) {
            ScenePreset.DSLR -> {
                list += "Filmic S-Curve"
                list += "Deep Blacks & Roll-off"
                list += "Prime Lens Depth"
            }
            ScenePreset.NIGHT -> {
                list += "Deep Blacks"
                list += "Rich Night Color"
                list += "Chroma Denoise"
                if (isNightFaceCombo) list += "Face Fill"
            }
            ScenePreset.PORTRAIT -> when (portraitStyle) {
                PortraitStyle.DRAMATIC -> {
                    list += "Dramatic Sculpt Clarity"
                    list += "Chiaroscuro Shadows"
                    list += "Bronze Charcoal Tone"
                }
                PortraitStyle.EDITORIAL_BW -> {
                    list += "Panchromatic Skin Tone"
                    list += "Magazine Silver Blacks"
                    list += "Editorial Micro-Grain"
                }
                PortraitStyle.NATURAL -> {
                    if (isNightFaceCombo) list += "Low-Light Denoise"
                    list += "Face Fill-Light"
                    list += "Skin Protection"
                    list += "Eye Crispness"
                }
            }
            ScenePreset.LANDSCAPE -> {
                list += "Dehaze Clarity"
                list += "Sky & Foliage Color"
                list += "Cloud Highlight Guard"
            }
            ScenePreset.FOOD -> {
                list += "Appetizing Color Pop"
                list += "Texture Crispness"
                list += "Subtle Plate Bokeh"
            }
            ScenePreset.DAYLIGHT, ScenePreset.AUTO -> {
                list += "Auto Levels"
                list += "White Balance"
                list += "Micro-Contrast"
            }
        }
        if (outputWidth > originalWidth) {
            list += "HD Upscale"
        }
        return list
    }

    private class CompactMask(
        val width: Int,
        val height: Int,
        val data: FloatArray,
    ) {
        fun sample(xNorm: Float, yNorm: Float): Float {
            val fx = xNorm * (width - 1)
            val fy = yNorm * (height - 1)
            val x0 = fx.toInt().coerceIn(0, width - 1)
            val y0 = fy.toInt().coerceIn(0, height - 1)
            val x1 = min(x0 + 1, width - 1)
            val y1 = min(y0 + 1, height - 1)
            val tx = fx - x0
            val ty = fy - y0
            val row0 = y0 * width
            val row1 = y1 * width
            val v00 = data[row0 + x0]
            val v10 = data[row0 + x1]
            val v01 = data[row1 + x0]
            val v11 = data[row1 + x1]
            val top = v00 + (v10 - v00) * tx
            val bot = v01 + (v11 - v01) * tx
            return top + (bot - top) * ty
        }
    }

    private fun compactMaskDimensions(width: Int, height: Int, maxDim: Int = 512): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= maxDim) return width.coerceAtLeast(1) to height.coerceAtLeast(1)
        val scale = maxDim.toFloat() / longest.toFloat()
        return (width * scale).roundToInt().coerceAtLeast(2) to
            (height * scale).roundToInt().coerceAtLeast(2)
    }

    private fun buildCompactFaceMask(
        width: Int,
        height: Int,
        normalizedBoxes: List<RectF>,
        faceSkinProfiles: List<FaceSkinProfile> = emptyList(),
    ): CompactMask? {
        if (normalizedBoxes.isEmpty() && faceSkinProfiles.isEmpty()) return null
        val (mw, mh) = compactMaskDimensions(width, height)
        val mask = FloatArray(mw * mh)
        val profiles = if (faceSkinProfiles.isNotEmpty()) {
            faceSkinProfiles
        } else {
            normalizedBoxes.map { FaceSkinProfile(boundingBox = it, exclusionZones = emptyList()) }
        }

        for (profile in profiles) {
            val box = profile.boundingBox
            val cx = ((box.left + box.right) * 0.5f) * mw
            val cy = ((box.top + box.bottom) * 0.5f) * mh
            val rx = (box.width() * 0.58f * mw).coerceAtLeast(4f)
            val ry = (box.height() * 0.62f * mh).coerceAtLeast(4f)

            val startX = (cx - rx).toInt().coerceIn(0, mw - 1)
            val endX = (cx + rx).toInt().coerceIn(0, mw - 1)
            val startY = (cy - ry).toInt().coerceIn(0, mh - 1)
            val endY = (cy + ry).toInt().coerceIn(0, mh - 1)

            for (y in startY..endY) {
                val dy = (y - cy) / ry
                val row = y * mw
                for (x in startX..endX) {
                    val dx = (x - cx) / rx
                    val dist = sqrt(dx * dx + dy * dy)
                    if (dist < 1f) {
                        var faceVal = (1f - dist).pow(1.35f)
                        for (ez in profile.exclusionZones) {
                            val ezCx = ez.cx * mw
                            val ezCy = ez.cy * mh
                            val safeEzRx = (ez.rx * mw).coerceAtLeast(2f)
                            val safeEzRy = (ez.ry * mh).coerceAtLeast(2f)
                            val edx = (x - ezCx) / safeEzRx
                            val edy = (y - ezCy) / safeEzRy
                            val ed = sqrt(edx * edx + edy * edy)
                            if (ed < 1.15f) {
                                val keepSkinFactor = if (ed <= 0.65f) {
                                    0f
                                } else {
                                    val t = ((ed - 0.65f) / 0.50f).coerceIn(0f, 1f)
                                    t * t * (3f - 2f * t)
                                }
                                faceVal *= keepSkinFactor
                            }
                        }
                        val idx = row + x
                        if (faceVal > mask[idx]) mask[idx] = faceVal
                    }
                }
            }
        }
        return CompactMask(mw, mh, mask)
    }

    private fun buildCompactExclusionMask(
        width: Int,
        height: Int,
        faceSkinProfiles: List<FaceSkinProfile>,
    ): CompactMask? {
        if (faceSkinProfiles.isEmpty()) return null
        val hasExclusions = faceSkinProfiles.any { it.exclusionZones.isNotEmpty() }
        if (!hasExclusions) return null
        val (mw, mh) = compactMaskDimensions(width, height)
        val mask = FloatArray(mw * mh)
        for (profile in faceSkinProfiles) {
            for (ez in profile.exclusionZones) {
                val ezCx = ez.cx * mw
                val ezCy = ez.cy * mh
                val safeEzRx = (ez.rx * mw).coerceAtLeast(2f)
                val safeEzRy = (ez.ry * mh).coerceAtLeast(2f)
                val maxRx = safeEzRx * 1.15f
                val maxRy = safeEzRy * 1.15f
                val startX = (ezCx - maxRx).toInt().coerceIn(0, mw - 1)
                val endX = (ezCx + maxRx).toInt().coerceIn(0, mw - 1)
                val startY = (ezCy - maxRy).toInt().coerceIn(0, mh - 1)
                val endY = (ezCy + maxRy).toInt().coerceIn(0, mh - 1)
                for (y in startY..endY) {
                    val dy = (y - ezCy) / safeEzRy
                    val row = y * mw
                    for (x in startX..endX) {
                        val dx = (x - ezCx) / safeEzRx
                        val ed = sqrt(dx * dx + dy * dy)
                        if (ed < 1.15f) {
                            val protect = if (ed <= 0.65f) {
                                1f
                            } else {
                                val t = ((ed - 0.65f) / 0.50f).coerceIn(0f, 1f)
                                1f - t * t * (3f - 2f * t)
                            }
                            val idx = row + x
                            if (protect > mask[idx]) mask[idx] = protect
                        }
                    }
                }
            }
        }
        return CompactMask(mw, mh, mask)
    }

    /**
     * Builds a smooth 0f..1f focus map for DSLR optical falloff in compact resolution (~<=512px).
     * 1f = sharp subject plane (detected faces+shoulders, or central composition zone);
     * gently tapers toward outer background edges.
     */
    private fun buildCompactDslrSubjectMask(
        width: Int,
        height: Int,
        normalizedBoxes: List<RectF>,
    ): CompactMask {
        val (mw, mh) = compactMaskDimensions(width, height)
        val mask = FloatArray(mw * mh)
        if (normalizedBoxes.isNotEmpty()) {
            for (box in normalizedBoxes) {
                val cx = ((box.left + box.right) * 0.5f) * mw
                val cy = ((box.top + box.bottom) * 0.62f) * mh
                val rx = max(box.width() * 1.45f * mw, mw * 0.24f)
                val ry = max(box.height() * 1.95f * mh, mh * 0.34f)
                fillEllipticalFocus(mask, mw, mh, cx, cy, rx, ry)
            }
        } else {
            val cx = mw * 0.5f
            val cy = mh * 0.48f
            val rx = mw * 0.38f
            val ry = mh * 0.42f
            fillEllipticalFocus(mask, mw, mh, cx, cy, rx, ry)
        }
        return CompactMask(mw, mh, mask)
    }

    private fun fillEllipticalFocus(
        mask: FloatArray,
        width: Int,
        height: Int,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
    ) {
        val safeRx = rx.coerceAtLeast(1f)
        val safeRy = ry.coerceAtLeast(1f)
        for (y in 0 until height) {
            val dy = (y - cy) / safeRy
            val row = y * width
            for (x in 0 until width) {
                val dx = (x - cx) / safeRx
                val dist = sqrt(dx * dx + dy * dy)
                // Keep inner 55% completely razor-sharp (1.0f), then taper smoothly
                val focus = when {
                    dist <= 0.55f -> 1f
                    dist >= 1.35f -> 0f
                    else -> {
                        val t = (dist - 0.55f) / 0.80f
                        (1f - t * t * (3f - 2f * t)).coerceIn(0f, 1f)
                    }
                }
                val idx = row + x
                if (focus > mask[idx]) mask[idx] = focus
            }
        }
    }

    private fun prepareWorkingBitmap(source: Bitmap): Bitmap {
        val longest = max(source.width, source.height)
        val targetLongest = when {
            longest < UPSCALE_TRIGGER_DIMENSION -> min((longest * 1.5f).roundToInt(), 1600)
            longest > MAX_WORKING_DIMENSION -> MAX_WORKING_DIMENSION
            else -> longest
        }

        val mutableSource = if (targetLongest != longest) {
            val scale = targetLongest.toFloat() / longest.toFloat()
            val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }

        return if (mutableSource.config != Bitmap.Config.ARGB_8888) {
            val converted = mutableSource.copy(Bitmap.Config.ARGB_8888, false)
            if (mutableSource !== source) mutableSource.recycle()
            converted
        } else {
            mutableSource
        }
    }

    private suspend fun edgePreservingSmooth3x3(
        src: FloatArray,
        width: Int,
        height: Int,
        threshold: Float,
    ): FloatArray {
        val dst = src.copyOf()
        for (y in 1 until height - 1) {
            if ((y and 31) == 0) currentCoroutineContext().ensureActive()
            val rowOffset = y * width
            for (x in 1 until width - 1) {
                val idx = rowOffset + x
                val center = src[idx]
                var sum = center * 2f
                var weightSum = 2f

                for (dy in -1..1) {
                    val nRow = (y + dy) * width
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val neighbor = src[nRow + x + dx]
                        val diff = abs(neighbor - center)
                        if (diff < threshold) {
                            val w = 1f - (diff / threshold)
                            sum += neighbor * w
                            weightSum += w
                        }
                    }
                }
                dst[idx] = sum / weightSum
            }
        }
        return dst
    }

    private suspend fun gaussianBlur3x3(src: FloatArray, width: Int, height: Int): FloatArray {
        val dst = src.copyOf()
        for (y in 1 until height - 1) {
            if ((y and 31) == 0) currentCoroutineContext().ensureActive()
            val rowAbove = (y - 1) * width
            val rowMid = y * width
            val rowBelow = (y + 1) * width
            for (x in 1 until width - 1) {
                val sum =
                    src[rowAbove + x - 1] + 2f * src[rowAbove + x] + src[rowAbove + x + 1] +
                        2f * src[rowMid + x - 1] + 4f * src[rowMid + x] + 2f * src[rowMid + x + 1] +
                        src[rowBelow + x - 1] + 2f * src[rowBelow + x] + src[rowBelow + x + 1]
                dst[rowMid + x] = sum / 16f
            }
        }
        return dst
    }

    private suspend fun boxBlurSeparable(
        src: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ): FloatArray {
        val dst = src.copyOf()
        boxBlurSeparableInPlace(dst, width, height, radius)
        return dst
    }

    /**
     * Exact separable sliding-window box blur operating in-place using only 1D row/col scratch lines
     * (~16 KB instead of 2x full-image FloatArrays).
     */
    private suspend fun boxBlurSeparableInPlace(
        buf: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        if (width <= 0 || height <= 0 || radius <= 0) return
        val windowSize = (radius * 2 + 1).toFloat()
        val rowScratch = FloatArray(width)
        val colScratch = FloatArray(height)

        for (y in 0 until height) {
            if ((y and 31) == 0) currentCoroutineContext().ensureActive()
            val row = y * width
            System.arraycopy(buf, row, rowScratch, 0, width)
            var sum = 0f
            for (k in -radius..radius) {
                sum += rowScratch[k.coerceIn(0, width - 1)]
            }
            for (x in 0 until width) {
                buf[row + x] = sum / windowSize
                val removeIdx = (x - radius).coerceIn(0, width - 1)
                val addIdx = (x + radius + 1).coerceIn(0, width - 1)
                sum += rowScratch[addIdx] - rowScratch[removeIdx]
            }
        }

        for (x in 0 until width) {
            if ((x and 31) == 0) currentCoroutineContext().ensureActive()
            for (y in 0 until height) {
                colScratch[y] = buf[y * width + x]
            }
            var sum = 0f
            for (k in -radius..radius) {
                sum += colScratch[k.coerceIn(0, height - 1)]
            }
            for (y in 0 until height) {
                buf[y * width + x] = sum / windowSize
                val removeIdx = (y - radius).coerceIn(0, height - 1)
                val addIdx = (y + radius + 1).coerceIn(0, height - 1)
                sum += colScratch[addIdx] - colScratch[removeIdx]
            }
        }
    }

    suspend fun blendByStrength(
        original: Bitmap,
        enhanced: Bitmap,
        strength: Float,
    ): Bitmap = composeOutput(
        original = original,
        rawEnhanced = enhanced,
        faceBoxesNormalized = emptyList(),
        effectStrength = strength,
        skinSmoothLevel = 0f,
    )

    /**
     * Composes modification intensity blend and Frequency-Separation skin retouching (Stage A):
     * - Protects eyes, eyebrows, nose ridge/nostrils, and mouth/lips via ML Kit feature contours & landmarks
     * - Neutralizes localized pimples, acne redness, and blotchy hyperpigmentation via skin-weighted reference chroma
     * - Restores crisp natural 1px pore micro-texture using a 3-row sliding luminance high-pass buffer (~48 KB RAM)
     */
    suspend fun composeBaseLayer(
        original: Bitmap,
        rawEnhanced: Bitmap,
        faceBoxesNormalized: List<RectF>,
        effectStrength: Float,
        skinSmoothLevel: Float,
        faceSkinProfiles: List<FaceSkinProfile> = emptyList(),
        portraitLensMm: Float = 24f,
        subjectMask: SubjectSegmentationMask? = null,
        portraitBokehLevel: Float = 0f,
        portraitEyePolishLevel: Float = 0f,
        dodgeBurnLevel: Float = 0f,
        deShineLevel: Float = 0f,
        lipsTeethLevel: Float = 0f,
        onProgress: ((Float) -> Unit)? = null,
    ): Bitmap = withContext(Dispatchers.Default) {
        currentCoroutineContext().ensureActive()
        onProgress?.invoke(0.05f)
        val alpha = effectStrength.coerceIn(0f, 1f)
        val skinSmooth = skinSmoothLevel.coerceIn(0f, 1f)

        val outW = rawEnhanced.width
        val outH = rawEnhanced.height
        val total = outW * outH

        val workingPx = IntArray(total)
        val useEnhancedSource = rawEnhanced !== original && alpha > 0.005f
        if (useEnhancedSource) {
            rawEnhanced.getPixels(workingPx, 0, outW, 0, 0, outW, outH)
        }

        if (!useEnhancedSource || alpha < 0.995f) {
            val alignedOrig = if (original.width != outW || original.height != outH) {
                Bitmap.createScaledBitmap(original, outW, outH, true)
            } else {
                original
            }
            val safeOrig = if (alignedOrig.config != Bitmap.Config.ARGB_8888) {
                alignedOrig.copy(Bitmap.Config.ARGB_8888, false).also {
                    if (alignedOrig !== original) alignedOrig.recycle()
                }
            } else {
                alignedOrig
            }

            if (!useEnhancedSource) {
                safeOrig.getPixels(workingPx, 0, outW, 0, 0, outW, outH)
            } else {
                // Blend original scanline-by-scanline directly into workingPx (saves an entire full-res IntArray)
                val invAlpha = 1f - alpha
                val origRow = IntArray(outW)
                for (yPos in 0 until outH) {
                    if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                    safeOrig.getPixels(origRow, 0, outW, 0, yPos, outW, 1)
                    val rowStart = yPos * outW
                    for (xPos in 0 until outW) {
                        val idx = rowStart + xPos
                        val oc = origRow[xPos]
                        val ec = workingPx[idx]
                        val r = (((oc ushr 16) and 0xFF) * invAlpha + ((ec ushr 16) and 0xFF) * alpha)
                            .roundToInt().coerceIn(0, 255)
                        val g = (((oc ushr 8) and 0xFF) * invAlpha + ((ec ushr 8) and 0xFF) * alpha)
                            .roundToInt().coerceIn(0, 255)
                        val b = ((oc and 0xFF) * invAlpha + (ec and 0xFF) * alpha)
                            .roundToInt().coerceIn(0, 255)
                        workingPx[idx] = Color.argb(Color.alpha(ec), r, g, b)
                    }
                }
            }
            if (safeOrig !== original) safeOrig.recycle()
        }
        currentCoroutineContext().ensureActive()
        onProgress?.invoke(0.45f)

        if (skinSmooth > 0.02f) {
            val faceMask = buildCompactFaceMask(
                width = outW,
                height = outH,
                normalizedBoxes = faceBoxesNormalized,
                faceSkinProfiles = faceSkinProfiles,
            )
            val invMaxX = 1f / max(1, outW - 1).toFloat()
            val invMaxY = 1f / max(1, outH - 1).toFloat()

            val longest = max(outW, outH)
            val guideMaxDim = 840
            val guideScale = if (longest > guideMaxDim) guideMaxDim.toFloat() / longest.toFloat() else 1f
            val guideW = (outW * guideScale).roundToInt().coerceIn(8, outW)
            val guideH = (outH * guideScale).roundToInt().coerceIn(8, outH)
            val guideTotal = guideW * guideH

            val gY = FloatArray(guideTotal)
            val gYY = FloatArray(guideTotal)
            val gR = FloatArray(guideTotal)
            val gG = FloatArray(guideTotal)
            val gB = FloatArray(guideTotal)
            val gSkinW = FloatArray(guideTotal)

            val stepY = outH.toFloat() / guideH.toFloat()
            val stepX = outW.toFloat() / guideW.toFloat()
            for (gy in 0 until guideH) {
                if ((gy and 31) == 0) currentCoroutineContext().ensureActive()
                val sy = (gy * stepY + stepY * 0.5f).toInt().coerceIn(0, outH - 1)
                val srcRow = sy * outW
                val dstRow = gy * guideW
                for (gx in 0 until guideW) {
                    val sx = (gx * stepX + stepX * 0.5f).toInt().coerceIn(0, outW - 1)
                    val c = workingPx[srcRow + sx]
                    val r = ((c ushr 16) and 0xFF).toFloat()
                    val g = ((c ushr 8) and 0xFF).toFloat()
                    val b = (c and 0xFF).toFloat()
                    val yVal = 0.299f * r + 0.587f * g + 0.114f * b
                    val isSkinSample = (r >= g && g >= b && (r - b) in 6f..125f && yVal > 28f) ||
                        (abs(r - g) < 2.5f && abs(g - b) < 2.5f && yVal in 42f..235f)
                    val wSample = if (isSkinSample) 1f else 0.04f

                    val gi = dstRow + gx
                    gY[gi] = yVal
                    gYY[gi] = yVal * yVal
                    gSkinW[gi] = wSample
                    gR[gi] = r * wSample
                    gG[gi] = g * wSample
                    gB[gi] = b * wSample
                }
            }

            val fullSkinRadius = (min(outW, outH) / 115).coerceIn(4, 16)
            val guideRadius = (fullSkinRadius * guideScale).roundToInt().coerceIn(3, 12)
            val halfR = max(2, guideRadius / 2)
            val chromaR = max(3, (guideRadius * 0.9f).roundToInt())

            boxBlurSeparableInPlace(gY, guideW, guideH, radius = guideRadius)
            boxBlurSeparableInPlace(gYY, guideW, guideH, radius = guideRadius)

            val epsEdge = (12f + skinSmooth * 28f).let { it * it }
            for (k in 0 until guideTotal) {
                val m = gY[k]
                val varI = (gYY[k] - m * m).coerceAtLeast(0f)
                val a = varI / (varI + epsEdge)
                gY[k] = a
                gYY[k] = (1f - a) * m
            }

            boxBlurSeparableInPlace(gY, guideW, guideH, radius = halfR)
            boxBlurSeparableInPlace(gYY, guideW, guideH, radius = halfR)
            boxBlurSeparableInPlace(gSkinW, guideW, guideH, radius = chromaR)
            boxBlurSeparableInPlace(gR, guideW, guideH, radius = chromaR)
            boxBlurSeparableInPlace(gG, guideW, guideH, radius = chromaR)
            boxBlurSeparableInPlace(gB, guideW, guideH, radius = chromaR)

            for (k in 0 until guideTotal) {
                val wSum = gSkinW[k].coerceAtLeast(0.04f)
                gR[k] = (gR[k] / wSum).coerceIn(0f, 255f)
                gG[k] = (gG[k] / wSum).coerceIn(0f, 255f)
                gB[k] = (gB[k] / wSum).coerceIn(0f, 255f)
            }

            val invHalfW = 1f / max(1f, outW * 0.5f)
            val invHalfH = 1f / max(1f, outH * 0.5f)

            val gx0 = IntArray(outW)
            val gx1 = IntArray(outW)
            val gtx = FloatArray(outW)
            val xScaleGuide = (guideW - 1).toFloat() / max(1, outW - 1).toFloat()
            for (xPos in 0 until outW) {
                val fx = xPos * xScaleGuide
                val x0 = fx.toInt().coerceIn(0, guideW - 1)
                gx0[xPos] = x0
                gx1[xPos] = min(x0 + 1, guideW - 1)
                gtx[xPos] = fx - x0
            }
            val yScaleGuide = (guideH - 1).toFloat() / max(1, outH - 1).toFloat()

            // 3-row sliding luminance ring buffer (~48 KB) extracts crisp 1px pores before workingPx overwrites
            var rowPrevY = FloatArray(outW)
            var rowCurrY = FloatArray(outW)
            var rowNextY = FloatArray(outW)
            loadRowLuma(workingPx, outW, 0, rowCurrY)
            System.arraycopy(rowCurrY, 0, rowPrevY, 0, outW)
            loadRowLuma(workingPx, outW, min(1, outH - 1), rowNextY)

            for (yPos in 0 until outH) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val fy = yPos * yScaleGuide
                val y0 = fy.toInt().coerceIn(0, guideH - 1)
                val y1 = min(y0 + 1, guideH - 1)
                val ty = fy - y0
                val gRow0 = y0 * guideW
                val gRow1 = y1 * guideW

                val dy = (yPos - outH * 0.5f) * invHalfH
                val dy2 = dy * dy
                val yNormCoord = yPos * invMaxY
                val row = yPos * outW

                for (xPos in 0 until outW) {
                    val i = row + xPos
                    val c = workingPx[i]
                    val r = ((c ushr 16) and 0xFF).toFloat()
                    val g = ((c ushr 8) and 0xFF).toFloat()
                    val b = (c and 0xFF).toFloat()
                    val origY = rowCurrY[xPos]

                    val fWeight = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                    val isWarmSkin = r >= g && g >= b && (r - b) in 8f..118f
                    val isMonochrome = abs(r - g) < 2.5f && abs(g - b) < 2.5f
                    val skinWeight = when {
                        faceMask != null -> if (isWarmSkin || isMonochrome) fWeight else fWeight * 0.40f
                        isWarmSkin -> 0.85f
                        isMonochrome && origY in 48f..230f -> {
                            val dx = (xPos - outW * 0.5f) * invHalfW
                            val centerBell = (1f - (dx * dx + dy2) * 0.55f).coerceIn(0.25f, 1f)
                            0.70f * centerBell
                        }
                        else -> 0f
                    }
                    val darkGuard = if (origY < 32f) ((origY - 14f) / 18f).coerceIn(0f, 1f) else 1f
                    val blend = (skinWeight * skinSmooth * darkGuard * 0.94f).coerceIn(0f, 0.94f)
                    if (blend > 0.01f && origY > 4f) {
                        val x0 = gx0[xPos]
                        val x1 = gx1[xPos]
                        val tx = gtx[xPos]
                        val i00 = gRow0 + x0
                        val i10 = gRow0 + x1
                        val i01 = gRow1 + x0
                        val i11 = gRow1 + x1
                        val w00 = (1f - tx) * (1f - ty)
                        val w10 = tx * (1f - ty)
                        val w01 = (1f - tx) * ty
                        val w11 = tx * ty

                        val sampledA = gY[i00] * w00 + gY[i10] * w10 + gY[i01] * w01 + gY[i11] * w11
                        val sampledB = gYY[i00] * w00 + gYY[i10] * w10 + gYY[i01] * w01 + gYY[i11] * w11
                        val smoothY = (sampledA * origY + sampledB).coerceIn(0f, 255f)

                        val sR = gR[i00] * w00 + gR[i10] * w10 + gR[i01] * w01 + gR[i11] * w11
                        val sG = gG[i00] * w00 + gG[i10] * w10 + gG[i01] * w01 + gG[i11] * w11
                        val sB = gB[i00] * w00 + gB[i10] * w10 + gB[i01] * w01 + gB[i11] * w11

                        // Extract crisp 1px skin pore detail using unmodified 3x3 ring rows
                        val xm1 = if (xPos > 0) xPos - 1 else 0
                        val xp1 = if (xPos + 1 < outW) xPos + 1 else outW - 1
                        val tightY = (
                            rowPrevY[xm1] + 2f * rowPrevY[xPos] + rowPrevY[xp1] +
                                2f * rowCurrY[xm1] + 4f * rowCurrY[xPos] + 2f * rowCurrY[xp1] +
                                rowNextY[xm1] + 2f * rowNextY[xPos] + rowNextY[xp1]
                            ) * (1f / 16f)
                        val poreDetail = origY - tightY

                        // Targeted spot/blemish & hyperpigmentation detection
                        val lumaDip = smoothY - tightY
                        val blemishBoost = if (lumaDip > 2.5f && origY > 36f) {
                            val rise = ((lumaDip - 2.5f) / 15.5f).coerceIn(0f, 1f)
                            val deepGuard = 1f - ((lumaDip - 42f) / 22f).coerceIn(0f, 1f)
                            rise * deepGuard
                        } else {
                            0f
                        }
                        val redSpike = (r - g) - (sR - sG)
                        val redAcneFactor = ((redSpike - 2.0f) / 12f).coerceIn(0f, 1f)
                        val chromaShift = abs(r - sR) + abs(g - sG) + abs(b - sB)
                        val pigmentFactor = ((chromaShift - 8f) / 30f).coerceIn(0f, 1f)
                        val spotAnomaly = max(blemishBoost, max(redAcneFactor, pigmentFactor))

                        // Smooth low/mid-frequency blotches & spots cleanly while preserving pores
                        val baseToneMix = (blend * (0.56f + 0.38f * spotAnomaly)).coerceIn(0f, 0.94f)
                        val evenBaseY = tightY * (1f - baseToneMix) + smoothY * baseToneMix

                        val chromaEdgeGuard = (1f - sampledA * 0.85f).coerceIn(0.15f, 1f)
                        val effectiveChromaGuard = max(chromaEdgeGuard, spotAnomaly * 0.85f)
                        val baseChromaMix = blend * 0.36f
                        val spotChromaMix = blend * max(redAcneFactor * 0.90f, pigmentFactor * 0.80f)
                        val cMix = (max(baseChromaMix, spotChromaMix) * effectiveChromaGuard).coerceIn(0f, 0.92f)

                        val bumpSuppression = max(redAcneFactor, blemishBoost)
                        val poreKeep = ((0.94f - skinSmooth * 0.14f) * (1f - 0.50f * bumpSuppression * blend))
                            .coerceIn(0.25f, 0.95f)
                        val targetY = (evenBaseY + (poreDetail * poreKeep).coerceIn(-8.5f, 8.5f)).coerceIn(0f, 255f)
                        val lumaScale = (targetY / origY).coerceIn(0.76f, 1.38f)

                        val evenR = r * (1f - cMix) + sR * cMix
                        val evenG = g * (1f - cMix) + sG * cMix
                        val evenB = b * (1f - cMix) + sB * cMix
                        workingPx[i] = Color.argb(
                            Color.alpha(c),
                            (evenR * lumaScale).roundToInt().coerceIn(0, 255),
                            (evenG * lumaScale).roundToInt().coerceIn(0, 255),
                            (evenB * lumaScale).roundToInt().coerceIn(0, 255),
                        )
                    }
                }

                // Rotate ring buffer for next scanline
                if (yPos + 1 < outH) {
                    val recycledRow = rowPrevY
                    rowPrevY = rowCurrY
                    rowCurrY = rowNextY
                    loadRowLuma(workingPx, outW, min(yPos + 2, outH - 1), recycledRow)
                    rowNextY = recycledRow
                }
            }
        }

        if (deShineLevel > 0.02f && (faceBoxesNormalized.isNotEmpty() || faceSkinProfiles.isNotEmpty())) {
            ProRetouchProcessor.applySkinDeShineInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceBoxesNormalized = faceBoxesNormalized,
                faceSkinProfiles = faceSkinProfiles,
                deShineLevel = deShineLevel,
            )
        }

        if (dodgeBurnLevel > 0.02f && (faceBoxesNormalized.isNotEmpty() || faceSkinProfiles.isNotEmpty())) {
            ProRetouchProcessor.applyPortraitDodgeAndBurnInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceBoxesNormalized = faceBoxesNormalized,
                faceSkinProfiles = faceSkinProfiles,
                dodgeBurnLevel = dodgeBurnLevel,
            )
        }

        if (portraitEyePolishLevel > 0.02f && faceSkinProfiles.isNotEmpty()) {
            applyPortraitEyePolishInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceSkinProfiles = faceSkinProfiles,
                eyePolishLevel = portraitEyePolishLevel,
            )
        }

        if (lipsTeethLevel > 0.02f && faceSkinProfiles.isNotEmpty()) {
            ProRetouchProcessor.applyLipsAndTeethPolishInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceSkinProfiles = faceSkinProfiles,
                lipsTeethLevel = lipsTeethLevel,
            )
        }

        if (portraitBokehLevel > 0.02f) {
            applyPortraitBokehInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceBoxesNormalized = faceBoxesNormalized,
                subjectMask = subjectMask,
                bokehLevel = portraitBokehLevel,
            )
        }

        if (portraitLensMm > 24.5f) {
            applyPortraitLensCorrectionInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceBoxesNormalized = faceBoxesNormalized,
                faceSkinProfiles = faceSkinProfiles,
                portraitLensMm = portraitLensMm,
            )
        }

        currentCoroutineContext().ensureActive()
        onProgress?.invoke(1f)
        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).apply {
            setPixels(workingPx, 0, outW, 0, 0, outW, outH)
        }
    }

    private suspend fun applyPortraitEyePolishInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceSkinProfiles: List<FaceSkinProfile>,
        eyePolishLevel: Float,
    ) {
        val polish = eyePolishLevel.coerceIn(0f, 1f)
        if (polish <= 0.02f || width < 8 || height < 8) return

        // 1. Localized under-eye dark-circle lifting & cool-tint neutralization (preserves skin pores)
        for (profile in faceSkinProfiles) {
            for (zone in profile.underEyeZones) {
                val cx = zone.cx * width
                val cy = zone.cy * height
                val rx = (zone.rx * width).coerceAtLeast(4f)
                val ry = (zone.ry * height).coerceAtLeast(3f)

                val minX = (cx - rx).toInt().coerceIn(0, width - 1)
                val maxX = (cx + rx).toInt().coerceIn(0, width - 1)
                val minY = (cy - ry).toInt().coerceIn(0, height - 1)
                val maxY = (cy + ry).toInt().coerceIn(0, height - 1)
                if (maxX <= minX || maxY <= minY) continue

                // Sample bright cheek perimeter reference inside lower/outer rim of under-eye zone
                var refLumaSum = 0f
                var refCount = 0
                for (yPos in minY..maxY) {
                    val dy = (yPos - cy) / ry
                    val row = yPos * width
                    for (xPos in minX..maxX) {
                        val dx = (xPos - cx) / rx
                        val d = sqrt(dx * dx + dy * dy)
                        if (d in 0.55f..1.0f && dy > -0.1f) {
                            val c = pixels[row + xPos]
                            val r = (c ushr 16) and 0xFF
                            val g = (c ushr 8) and 0xFF
                            val b = c and 0xFF
                            val luma = 0.299f * r + 0.587f * g + 0.114f * b
                            if (luma in 55f..230f) {
                                refLumaSum += luma
                                refCount++
                            }
                        }
                    }
                }
                val refLuma = if (refCount > 6) refLumaSum / refCount else 140f

                for (yPos in minY..maxY) {
                    if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                    val dy = (yPos - cy) / ry
                    val row = yPos * width
                    for (xPos in minX..maxX) {
                        val dx = (xPos - cx) / rx
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist < 1f) {
                            val zoneW = (1f - dist * dist).pow(1.35f)
                            val c = pixels[row + xPos]
                            var r = ((c ushr 16) and 0xFF).toFloat()
                            var g = ((c ushr 8) and 0xFF).toFloat()
                            var b = (c and 0xFF).toFloat()
                            val luma = 0.299f * r + 0.587f * g + 0.114f * b
                            // Guard against lifting dark lower eyelashes at the upper border
                            if (luma > 28f && luma < refLuma) {
                                val shadowDeficit = (refLuma - luma).coerceIn(0f, 46f)
                                val liftRatio = 1f + (shadowDeficit / max(36f, luma)) * 0.44f * polish * zoneW
                                val safeScale = liftRatio.coerceIn(1f, 1.32f)
                                r *= safeScale
                                g *= safeScale
                                b *= safeScale

                                // Gently warm cool bluish/purplish under-eye cast without desaturating skin
                                val warmTargetB = (r * 0.44f + g * 0.42f).coerceIn(0f, 255f)
                                if (b > warmTargetB) {
                                    val coolMix = 0.30f * polish * zoneW
                                    b = b * (1f - coolMix) + warmTargetB * coolMix
                                }

                                pixels[row + xPos] = Color.argb(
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

            // 2. Iris catchlight & micro-clarity + gentle neutral sclera whitening inside tight eye zones
            for (eye in profile.eyeZones) {
                val cx = eye.cx * width
                val cy = eye.cy * height
                val rx = (eye.rx * width * 0.92f).coerceAtLeast(4f)
                val ry = (eye.ry * height * 0.90f).coerceAtLeast(3f)

                val minX = (cx - rx).toInt().coerceIn(1, width - 2)
                val maxX = (cx + rx).toInt().coerceIn(1, width - 2)
                val minY = (cy - ry).toInt().coerceIn(1, height - 2)
                val maxY = (cy + ry).toInt().coerceIn(1, height - 2)
                if (maxX <= minX || maxY <= minY) continue

                val roiMinX = minX - 1
                val roiMinY = minY - 1
                val roiW = (maxX - minX + 3).coerceAtLeast(3)
                val roiH = (maxY - minY + 3).coerceAtLeast(3)
                val roiLuma = FloatArray(roiW * roiH)
                for (ryIdx in 0 until roiH) {
                    val sy = roiMinY + ryIdx
                    val srcRow = sy * width + roiMinX
                    val dstRow = ryIdx * roiW
                    for (rxIdx in 0 until roiW) {
                        val c = pixels[srcRow + rxIdx]
                        roiLuma[dstRow + rxIdx] = 0.299f * ((c ushr 16) and 0xFF) +
                            0.587f * ((c ushr 8) and 0xFF) +
                            0.114f * (c and 0xFF)
                    }
                }

                for (yPos in minY..maxY) {
                    if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                    val dy = (yPos - cy) / ry
                    val rY = yPos - roiMinY
                    val lRowAbove = (rY - 1) * roiW
                    val lRowMid = rY * roiW
                    val lRowBelow = (rY + 1) * roiW
                    val row = yPos * width

                    for (xPos in minX..maxX) {
                        val dx = (xPos - cx) / rx
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist < 1f) {
                            val eyeW = if (dist <= 0.55f) 1f else {
                                val u = ((dist - 0.55f) / 0.45f).coerceIn(0f, 1f)
                                1f - u * u * (3f - 2f * u)
                            }
                            val rX = xPos - roiMinX
                            val origY = roiLuma[lRowMid + rX]
                            val tightY = (
                                roiLuma[lRowAbove + rX - 1] + 2f * roiLuma[lRowAbove + rX] + roiLuma[lRowAbove + rX + 1] +
                                    2f * roiLuma[lRowMid + rX - 1] + 4f * origY + 2f * roiLuma[lRowMid + rX + 1] +
                                    roiLuma[lRowBelow + rX - 1] + 2f * roiLuma[lRowBelow + rX] + roiLuma[lRowBelow + rX + 1]
                                ) * (1f / 16f)

                            val c = pixels[row + xPos]
                            var r = ((c ushr 16) and 0xFF).toFloat()
                            var g = ((c ushr 8) and 0xFF).toFloat()
                            var b = (c and 0xFF).toFloat()

                            val highFreq = origY - tightY
                            // Crisp iris texture & eyelash definition
                            var deltaY = (highFreq * 0.72f * polish * eyeW).coerceIn(-16f, 16f)

                            // Catchlight specular sparkle inside pupil/iris
                            if (origY in 135f..244f && highFreq > 3.5f) {
                                deltaY += 9f * polish * eyeW
                            }

                            // Gentle neutral sclera whitening (low saturation whites)
                            val maxC = max(r, max(g, b))
                            val minC = min(r, min(g, b))
                            val sat = if (maxC > 1f) (maxC - minC) / maxC else 0f
                            var blueLift = 0f
                            if (sat < 0.24f && origY in 95f..230f) {
                                val scleraW = (1f - sat / 0.24f) * eyeW
                                deltaY += 13f * polish * scleraW
                                blueLift = 4f * polish * scleraW
                            }

                            if (abs(deltaY) > 0.1f || blueLift > 0.1f) {
                                r = (r + deltaY).coerceIn(0f, 255f)
                                g = (g + deltaY).coerceIn(0f, 255f)
                                b = (b + deltaY + blueLift).coerceIn(0f, 255f)
                                pixels[row + xPos] = Color.argb(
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
    }

    /**
     * Optical Portrait Bokeh (f/1.4 – f/5.6):
     * Snaps the coarse ML Kit mask to pixel-exact hair/head/shoulder/clothing contours using a fast O(N)
     * 3-channel RGB Guided Filter (eliminating circular halos around the face), and applies a calibrated
     * 3-pass optical blur from subtle f/5.6 separation up to lush f/1.4 bokeh.
     */
    private suspend fun applyPortraitBokehInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceBoxesNormalized: List<RectF>,
        subjectMask: SubjectSegmentationMask?,
        bokehLevel: Float,
    ) {
        val bokeh = bokehLevel.coerceIn(0f, 1f)
        if (bokeh <= 0.02f || width < 16 || height < 16) return

        val longest = max(width, height)
        val bokehMaxDim = if (longest > 2500) 960 else 760
        val bScale = if (longest > bokehMaxDim) bokehMaxDim.toFloat() / longest.toFloat() else 1f
        val bW = (width * bScale).roundToInt().coerceIn(16, width)
        val bH = (height * bScale).roundToInt().coerceIn(16, height)
        val bTotal = bW * bH

        val bgR = FloatArray(bTotal)
        val bgG = FloatArray(bTotal)
        val bgB = FloatArray(bTotal)
        val bgW = FloatArray(bTotal)
        val fgMap = FloatArray(bTotal)

        val invBmX = 1f / max(1, bW - 1).toFloat()
        val invBmY = 1f / max(1, bH - 1).toFloat()
        val stepX = width.toFloat() / bW.toFloat()
        val stepY = height.toFloat() / bH.toFloat()

        val guideR = FloatArray(bTotal)
        val guideG = FloatArray(bTotal)
        val guideB = FloatArray(bTotal)

        for (by in 0 until bH) {
            if ((by and 31) == 0) currentCoroutineContext().ensureActive()
            val yNorm = by * invBmY
            val sy = (by * stepY + stepY * 0.5f).toInt().coerceIn(0, height - 1)
            val srcRow = sy * width
            val dstRow = by * bW
            for (bx in 0 until bW) {
                val xNorm = bx * invBmX
                val k = dstRow + bx
                val c = pixels[srcRow + (bx * stepX + stepX * 0.5f).toInt().coerceIn(0, width - 1)]
                guideR[k] = ((c ushr 16) and 0xFF) / 255f
                guideG[k] = ((c ushr 8) and 0xFF) / 255f
                guideB[k] = (c and 0xFF) / 255f

                if (subjectMask != null) {
                    var fg = subjectMask.sample(xNorm, yNorm)
                    // Subtle contrast push on soft ML Kit probabilities before RGB guided edge snapping
                    fg = when {
                        fg >= 0.84f -> 1f
                        fg <= 0.16f -> 0f
                        else -> ((fg - 0.16f) / 0.68f).coerceIn(0f, 1f)
                    }
                    fgMap[k] = fg
                }
            }
        }

        if (subjectMask == null) {
            buildAppearanceSubjectMask(
                outFg = fgMap,
                guideR = guideR,
                guideG = guideG,
                guideB = guideB,
                width = bW,
                height = bH,
                faceBoxesNormalized = faceBoxesNormalized,
            )
        }

        // Snap segmentation matte to exact RGB hair/cheek/clothing edges (O(N) 3-Channel Guided Filter)
        val guidedRadius = (max(bW, bH) * 0.016f).roundToInt().coerceIn(7, 16)
        val refinedFg = refineAlphaWithRgbGuidedFilter(
            guideR = guideR,
            guideG = guideG,
            guideB = guideB,
            alphaIn = fgMap,
            width = bW,
            height = bH,
            radius = guidedRadius,
            eps = 0.0014f,
        )

        for (by in 0 until bH) {
            if ((by and 31) == 0) currentCoroutineContext().ensureActive()
            val yNorm = by * invBmY
            val dstRow = by * bW
            for (bx in 0 until bW) {
                val xNorm = bx * invBmX
                val k = dstRow + bx
                // Tighten edge transition cleanly along the snapped silhouette boundary
                val q = refinedFg[k].coerceIn(0f, 1f)
                var fg = when {
                    q >= 0.66f -> 1f
                    q <= 0.28f -> 0f
                    else -> {
                        val u = (q - 0.28f) / 0.38f
                        u * u * (3f - 2f * u)
                    }
                }

                // Anchor strictly the INNER facial features (eyes, nose, mouth) so skin/glasses never blur,
                // without protruding outside jawline or forming a circle around the head
                for (box in faceBoxesNormalized) {
                    val bw = box.width().coerceAtLeast(0.03f)
                    val bh = box.height().coerceAtLeast(0.03f)
                    val fcx = (box.left + box.right) * 0.5f
                    val fcy = (box.top + box.bottom) * 0.5f
                    val dx = (xNorm - fcx) / (bw * 0.34f)
                    val dy = (yNorm - fcy) / (bh * 0.38f)
                    val d = sqrt(dx * dx + dy * dy)
                    if (d < 1.0f) {
                        val innerFace = if (d <= 0.65f) 1f else 1f - ((d - 0.65f) / 0.35f)
                        if (innerFace > fg) fg = innerFace
                    }
                }

                fgMap[k] = fg

                val r = guideR[k] * 255f
                val g = guideG[k] * 255f
                val b = guideB[k] * 255f

                // Anti-halo premultiplication: exclude core subject from blur buffer while letting
                // all true background pixels right up to the contour participate in optical bokeh
                val bgWeight = when {
                    fg >= 0.72f -> 0f
                    fg <= 0.14f -> 1f
                    else -> {
                        val u = (fg - 0.14f) / 0.58f
                        1f - u * u * (3f - 2f * u)
                    }
                }
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val specularBoost = if (luma > 206f && bgWeight > 0.50f) {
                    1f + ((luma - 206f) / 49f) * 0.28f * bokeh
                } else {
                    1f
                }

                bgW[k] = bgWeight
                bgR[k] = r * bgWeight * specularBoost
                bgG[k] = g * bgWeight * specularBoost
                bgB[k] = b * bgWeight * specularBoost
            }
        }

        // Smooth gradual onset at low values (5-25%), authentic rich DSLR optical blur toward 70-100%
        val effCurve = bokeh.pow(1.65f)
        val bokehRadius = ((0.003f + effCurve * 0.045f) * max(bW, bH))
            .roundToInt()
            .coerceIn(2, 36)
        val blurMix = (bokeh * 2.0f).coerceIn(0f, 1f)

        // 3 separable passes approximate circular Gaussian optical blur without box artifacts
        repeat(3) {
            boxBlurSeparableInPlace(bgW, bW, bH, radius = bokehRadius)
            boxBlurSeparableInPlace(bgR, bW, bH, radius = bokehRadius)
            boxBlurSeparableInPlace(bgG, bW, bH, radius = bokehRadius)
            boxBlurSeparableInPlace(bgB, bW, bH, radius = bokehRadius)
        }

        val depthSep = 1f - 0.045f * bokeh
        for (k in 0 until bTotal) {
            val w = bgW[k]
            if (w > 0.002f) {
                bgR[k] = ((bgR[k] / w) * depthSep).coerceIn(0f, 255f)
                bgG[k] = ((bgG[k] / w) * depthSep).coerceIn(0f, 255f)
                bgB[k] = ((bgB[k] / w) * depthSep).coerceIn(0f, 255f)
            } else {
                fgMap[k] = 1f
            }
        }

        // Precompute horizontal bilinear tables for fast full-res compositing
        val bx0 = IntArray(width)
        val bx1 = IntArray(width)
        val btx = FloatArray(width)
        val xScaleB = (bW - 1).toFloat() / max(1, width - 1).toFloat()
        for (xPos in 0 until width) {
            val fx = xPos * xScaleB
            val x0 = fx.toInt().coerceIn(0, bW - 1)
            bx0[xPos] = x0
            bx1[xPos] = min(x0 + 1, bW - 1)
            btx[xPos] = fx - x0
        }
        val yScaleB = (bH - 1).toFloat() / max(1, height - 1).toFloat()

        for (yPos in 0 until height) {
            if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
            val fy = yPos * yScaleB
            val y0 = fy.toInt().coerceIn(0, bH - 1)
            val y1 = min(y0 + 1, bH - 1)
            val ty = fy - y0
            val bRow0 = y0 * bW
            val bRow1 = y1 * bW
            val row = yPos * width

            for (xPos in 0 until width) {
                val x0 = bx0[xPos]
                val x1 = bx1[xPos]
                val tx = btx[xPos]
                val i00 = bRow0 + x0
                val i10 = bRow0 + x1
                val i01 = bRow1 + x0
                val i11 = bRow1 + x1
                val w00 = (1f - tx) * (1f - ty)
                val w10 = tx * (1f - ty)
                val w01 = (1f - tx) * ty
                val w11 = tx * ty

                val fg = fgMap[i00] * w00 + fgMap[i10] * w10 + fgMap[i01] * w01 + fgMap[i11] * w11
                val fgBlend = when {
                    fg >= 0.72f -> 1f
                    fg <= 0.18f -> 0f
                    else -> {
                        val u = (fg - 0.18f) / 0.54f
                        u * u * (3f - 2f * u)
                    }
                }

                val bgBlend = (1f - fgBlend) * blurMix
                if (bgBlend > 0.004f) {
                    val idx = row + xPos
                    val c = pixels[idx]
                    val origR = ((c ushr 16) and 0xFF).toFloat()
                    val origG = ((c ushr 8) and 0xFF).toFloat()
                    val origB = (c and 0xFF).toFloat()

                    val blurR = bgR[i00] * w00 + bgR[i10] * w10 + bgR[i01] * w01 + bgR[i11] * w11
                    val blurG = bgG[i00] * w00 + bgG[i10] * w10 + bgG[i01] * w01 + bgG[i11] * w11
                    val blurB = bgB[i00] * w00 + bgB[i10] * w10 + bgB[i01] * w01 + bgB[i11] * w11
                    val keepFg = 1f - bgBlend

                    pixels[idx] = Color.argb(
                        Color.alpha(c),
                        (origR * keepFg + blurR * bgBlend).roundToInt().coerceIn(0, 255),
                        (origG * keepFg + blurG * bgBlend).roundToInt().coerceIn(0, 255),
                        (origB * keepFg + blurB * bgBlend).roundToInt().coerceIn(0, 255),
                    )
                }
            }
        }
    }

    /**
     * Exact O(N) 3-Channel RGB Guided Filter (He et al.):
     * Solves a local 3×3 color linear regression q = aR*R + aG*G + aB*B + beta inside every window
     * so coarse segmentation boundaries lock onto sharp RGB edges (hair, jawline, ears, clothes).
     */
    private suspend fun refineAlphaWithRgbGuidedFilter(
        guideR: FloatArray,
        guideG: FloatArray,
        guideB: FloatArray,
        alphaIn: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
        eps: Float,
    ): FloatArray {
        val total = width * height
        val mR = boxBlurSeparable(guideR, width, height, radius)
        val mG = boxBlurSeparable(guideG, width, height, radius)
        val mB = boxBlurSeparable(guideB, width, height, radius)
        val mP = boxBlurSeparable(alphaIn, width, height, radius)

        val rr = FloatArray(total)
        val rg = FloatArray(total)
        val rb = FloatArray(total)
        val gg = FloatArray(total)
        val gb = FloatArray(total)
        val bb = FloatArray(total)
        val rp = FloatArray(total)
        val gp = FloatArray(total)
        val bp = FloatArray(total)

        for (i in 0 until total) {
            val r = guideR[i]
            val g = guideG[i]
            val b = guideB[i]
            val p = alphaIn[i]
            rr[i] = r * r
            rg[i] = r * g
            rb[i] = r * b
            gg[i] = g * g
            gb[i] = g * b
            bb[i] = b * b
            rp[i] = r * p
            gp[i] = g * p
            bp[i] = b * p
        }

        boxBlurSeparableInPlace(rr, width, height, radius)
        boxBlurSeparableInPlace(rg, width, height, radius)
        boxBlurSeparableInPlace(rb, width, height, radius)
        boxBlurSeparableInPlace(gg, width, height, radius)
        boxBlurSeparableInPlace(gb, width, height, radius)
        boxBlurSeparableInPlace(bb, width, height, radius)
        boxBlurSeparableInPlace(rp, width, height, radius)
        boxBlurSeparableInPlace(gp, width, height, radius)
        boxBlurSeparableInPlace(bp, width, height, radius)

        // Solve 3x3 symmetric linear system per pixel, reusing rp/gp/bp/mP as aR/aG/aB/beta
        for (i in 0 until total) {
            if ((i and 16383) == 0) currentCoroutineContext().ensureActive()
            val mr = mR[i]
            val mg = mG[i]
            val mb = mB[i]
            val mp = mP[i]

            val srr = rr[i] - mr * mr + eps
            val srg = rg[i] - mr * mg
            val srb = rb[i] - mr * mb
            val sgg = gg[i] - mg * mg + eps
            val sgb = gb[i] - mg * mb
            val sbb = bb[i] - mb * mb + eps

            val crp = rp[i] - mr * mp
            val cgp = gp[i] - mg * mp
            val cbp = bp[i] - mb * mp

            val c00 = sgg * sbb - sgb * sgb
            val c01 = sgb * srb - srg * sbb
            val c02 = srg * sgb - sgg * srb
            val c11 = srr * sbb - srb * srb
            val c12 = srg * srb - srr * sgb
            val c22 = srr * sgg - srg * srg
            val det = srr * c00 + srg * c01 + srb * c02

            if (abs(det) > 1e-10f) {
                val invDet = 1f / det
                val ar = (c00 * crp + c01 * cgp + c02 * cbp) * invDet
                val ag = (c01 * crp + c11 * cgp + c12 * cbp) * invDet
                val ab = (c02 * crp + c12 * cgp + c22 * cbp) * invDet
                rp[i] = ar
                gp[i] = ag
                bp[i] = ab
                mP[i] = mp - ar * mr - ag * mg - ab * mb
            } else {
                rp[i] = 0f
                gp[i] = 0f
                bp[i] = 0f
                mP[i] = mp
            }
        }

        boxBlurSeparableInPlace(rp, width, height, radius)
        boxBlurSeparableInPlace(gp, width, height, radius)
        boxBlurSeparableInPlace(bp, width, height, radius)
        boxBlurSeparableInPlace(mP, width, height, radius)

        val out = FloatArray(total)
        for (i in 0 until total) {
            out[i] = (rp[i] * guideR[i] + gp[i] * guideG[i] + bp[i] * guideB[i] + mP[i]).coerceIn(0f, 1f)
        }
        return out
    }

    /**
     * Appearance-driven foreground prior when Selfie Segmentation mask is unavailable:
     * Combines face/hair/torso RGB color likelihood vs outer margin background colors so the Guided Filter
     * tracks actual head/clothing silhouettes rather than an oval around the face.
     */
    private fun buildAppearanceSubjectMask(
        outFg: FloatArray,
        guideR: FloatArray,
        guideG: FloatArray,
        guideB: FloatArray,
        width: Int,
        height: Int,
        faceBoxesNormalized: List<RectF>,
    ) {
        if (faceBoxesNormalized.isEmpty()) {
            val fallback = buildCompactDslrSubjectMask(width, height, faceBoxesNormalized)
            val invX = 1f / max(1, width - 1).toFloat()
            val invY = 1f / max(1, height - 1).toFloat()
            for (y in 0 until height) {
                val yn = y * invY
                val row = y * width
                for (x in 0 until width) {
                    outFg[row + x] = fallback.sample(x * invX, yn)
                }
            }
            return
        }

        // Sample foreground (skin + hair crown + torso below chin) and outer border background colors
        var skinR = 0f; var skinG = 0f; var skinB = 0f; var skinN = 0
        var hairR = 0f; var hairG = 0f; var hairB = 0f; var hairN = 0
        var bodyR = 0f; var bodyG = 0f; var bodyB = 0f; var bodyN = 0
        for (box in faceBoxesNormalized) {
            val sx0 = ((box.left + box.width() * 0.25f) * width).toInt().coerceIn(0, width - 1)
            val sx1 = ((box.right - box.width() * 0.25f) * width).toInt().coerceIn(0, width - 1)
            val sy0 = ((box.top + box.height() * 0.25f) * height).toInt().coerceIn(0, height - 1)
            val sy1 = ((box.bottom - box.height() * 0.25f) * height).toInt().coerceIn(0, height - 1)
            for (y in sy0..sy1 step 2) {
                val row = y * width
                for (x in sx0..sx1 step 2) {
                    skinR += guideR[row + x]
                    skinG += guideG[row + x]
                    skinB += guideB[row + x]
                    skinN++
                }
            }
            val hy0 = ((box.top - box.height() * 0.25f) * height).toInt().coerceIn(0, height - 1)
            val hy1 = (box.top * height).toInt().coerceIn(0, height - 1)
            for (y in hy0..hy1 step 2) {
                val row = y * width
                for (x in sx0..sx1 step 2) {
                    hairR += guideR[row + x]
                    hairG += guideG[row + x]
                    hairB += guideB[row + x]
                    hairN++
                }
            }
            val by0 = ((box.bottom + box.height() * 0.25f) * height).toInt().coerceIn(0, height - 1)
            val by1 = min(height - 1, ((box.bottom + box.height() * 1.15f) * height).toInt())
            val bx0 = ((box.left - box.width() * 0.20f) * width).toInt().coerceIn(0, width - 1)
            val bx1 = ((box.right + box.width() * 0.20f) * width).toInt().coerceIn(0, width - 1)
            if (by1 > by0) {
                for (y in by0..by1 step 3) {
                    val row = y * width
                    for (x in bx0..bx1 step 3) {
                        bodyR += guideR[row + x]
                        bodyG += guideG[row + x]
                        bodyB += guideB[row + x]
                        bodyN++
                    }
                }
            }
        }
        if (skinN > 0) { skinR /= skinN; skinG /= skinN; skinB /= skinN }
        if (hairN > 0) { hairR /= hairN; hairG /= hairN; hairB /= hairN } else { hairR = skinR; hairG = skinG; hairB = skinB }
        if (bodyN > 0) { bodyR /= bodyN; bodyG /= bodyN; bodyB /= bodyN } else { bodyR = skinR; bodyG = skinG; bodyB = skinB }

        var bgMR = 0f; var bgMG = 0f; var bgMB = 0f; var bgN = 0
        val borderW = max(4, (width * 0.08f).toInt())
        for (y in 0 until (height * 0.72f).toInt().coerceAtLeast(1) step 3) {
            val row = y * width
            for (x in 0 until borderW step 2) {
                bgMR += guideR[row + x]; bgMG += guideG[row + x]; bgMB += guideB[row + x]; bgN++
            }
            for (x in (width - borderW).coerceAtLeast(0) until width step 2) {
                bgMR += guideR[row + x]; bgMG += guideG[row + x]; bgMB += guideB[row + x]; bgN++
            }
        }
        if (bgN > 0) { bgMR /= bgN; bgMG /= bgN; bgMB /= bgN }

        val invX = 1f / max(1, width - 1).toFloat()
        val invY = 1f / max(1, height - 1).toFloat()
        for (y in 0 until height) {
            val yn = y * invY
            val row = y * width
            for (x in 0 until width) {
                val xn = x * invX
                val k = row + x
                val r = guideR[k]; val g = guideG[k]; val b = guideB[k]

                val dSkin = (r - skinR) * (r - skinR) + (g - skinG) * (g - skinG) + (b - skinB) * (b - skinB)
                val dHair = (r - hairR) * (r - hairR) + (g - hairG) * (g - hairG) + (b - hairB) * (b - hairB)
                val dBody = (r - bodyR) * (r - bodyR) + (g - bodyG) * (g - bodyG) + (b - bodyB) * (b - bodyB)
                val dFg = min(dSkin, min(dHair, dBody))
                val dBg = (r - bgMR) * (r - bgMR) + (g - bgMG) * (g - bgMG) + (b - bgMB) * (b - bgMB)

                var spatial = 0f
                for (box in faceBoxesNormalized) {
                    val bw = box.width().coerceAtLeast(0.04f)
                    val bh = box.height().coerceAtLeast(0.04f)
                    val fcx = (box.left + box.right) * 0.5f
                    // Upper-to-lower person corridor (head + shoulders down toward bottom edge)
                    val isBelowFace = yn > box.bottom - bh * 0.15f
                    val corridorRx = if (isBelowFace) bw * 1.45f else bw * 0.72f
                    val dx = abs(xn - fcx) / corridorRx
                    val dy = if (yn < box.top) (box.top - yn) / (bh * 0.55f) else 0f
                    val s = (1f - (dx * dx + dy * dy) * 0.75f).coerceIn(0f, 1f)
                    if (s > spatial) spatial = s
                }
                val colorScore = exp(-dFg * 18f) / (exp(-dFg * 18f) + exp(-dBg * 16f) + 1e-4f)
                outFg[k] = (colorScore * 0.65f + spatial * 0.35f).coerceIn(0f, 1f)
            }
        }
    }

    private suspend fun applyPortraitLensCorrectionInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        faceBoxesNormalized: List<RectF>,
        faceSkinProfiles: List<FaceSkinProfile>,
        portraitLensMm: Float,
    ) {
        val t = ((portraitLensMm - 24f) / (85f - 24f)).coerceIn(0f, 1f)
        if (t <= 0.01f || width < 8 || height < 8) return

        val profiles = if (faceSkinProfiles.isNotEmpty()) {
            faceSkinProfiles
        } else {
            faceBoxesNormalized.map { FaceSkinProfile(boundingBox = it, exclusionZones = emptyList()) }
        }

        if (profiles.isEmpty()) {
            // Subtle global rectilinear wide-to-tele focal flattening fallback when faces aren't boxed
            val outCopy = IntArray(width * height)
            val cx = width * 0.5f
            val cy = height * 0.46f
            val invRx = 1f / max(1f, width * 0.55f)
            val invRy = 1f / max(1f, height * 0.55f)
            val fovGuard = 1f - 0.032f * t
            for (yPos in 0 until height) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val dy = yPos - cy
                val ny = dy * invRy
                val ny2 = ny * ny
                val rowOffset = yPos * width
                for (xPos in 0 until width) {
                    val dx = xPos - cx
                    val nx = dx * invRx
                    val r2 = (nx * nx + ny2).coerceIn(0f, 2f)
                    val scale = fovGuard * (1f + t * (0.045f - 0.055f * r2))
                    val sx = cx + dx * scale
                    val sy = cy + dy * scale
                    outCopy[rowOffset + xPos] = sampleBilinearArgb(pixels, width, height, sx, sy)
                }
            }
            System.arraycopy(outCopy, 0, pixels, 0, outCopy.size)
            return
        }

        // Precompute per-face optical parameters in pixel space and union ROI so background pixels cost 0 CPU/RAM
        class FaceWarpKernel(
            val noseCx: Float,
            val noseCy: Float,
            val noseRx: Float,
            val noseRy: Float,
            val headCx: Float,
            val headCy: Float,
            val headRx: Float,
            val headRy: Float,
        )

        var minRoiX = width
        var minRoiY = height
        var maxRoiX = -1
        var maxRoiY = -1
        val kernels = ArrayList<FaceWarpKernel>(profiles.size)

        for (profile in profiles) {
            val box = profile.boundingBox
            val bw = box.width().coerceAtLeast(0.04f)
            val bh = box.height().coerceAtLeast(0.04f)
            val faceCxNorm = (box.left + box.right) * 0.5f
            val faceCyNorm = (box.top + box.bottom) * 0.5f

            val noseXNorm = profile.noseCenterNormalized?.x ?: faceCxNorm
            val noseYNorm = profile.noseCenterNormalized?.y ?: (faceCyNorm + bh * 0.04f)
            val eyeSpanNorm = profile.interEyeDistanceNormalized ?: (bw * 0.44f)

            val noseRx = min(bw * 0.25f * width, eyeSpanNorm * 0.62f * width).coerceAtLeast(8f)
            val noseRy = (bh * 0.24f * height).coerceAtLeast(8f)
            val headCx = faceCxNorm * width
            val headCy = (faceCyNorm - bh * 0.04f) * height
            val headRx = (bw * 0.78f * width).coerceAtLeast(16f)
            val headRy = (bh * 0.84f * height).coerceAtLeast(16f)

            kernels += FaceWarpKernel(
                noseCx = noseXNorm * width,
                noseCy = noseYNorm * height,
                noseRx = noseRx,
                noseRy = noseRy,
                headCx = headCx,
                headCy = headCy,
                headRx = headRx,
                headRy = headRy,
            )

            val envRx = headRx * 1.15f
            val envRy = headRy * 1.15f
            minRoiX = min(minRoiX, (headCx - envRx).toInt().coerceIn(0, width - 1))
            maxRoiX = max(maxRoiX, (headCx + envRx).toInt().coerceIn(0, width - 1))
            minRoiY = min(minRoiY, (headCy - envRy).toInt().coerceIn(0, height - 1))
            maxRoiY = max(maxRoiY, (headCy + envRy).toInt().coerceIn(0, height - 1))
        }

        if (maxRoiX <= minRoiX || maxRoiY <= minRoiY) return
        val roiW = maxRoiX - minRoiX + 1
        val roiH = maxRoiY - minRoiY + 1
        val roiOut = IntArray(roiW * roiH)

        for (ry in 0 until roiH) {
            if ((ry and 31) == 0) currentCoroutineContext().ensureActive()
            val yPos = minRoiY + ry
            val yFloat = yPos.toFloat()
            val dstRow = ry * roiW
            val srcRow = yPos * width

            for (rx in 0 until roiW) {
                val xPos = minRoiX + rx
                val xFloat = xPos.toFloat()
                var dispX = 0f
                var dispY = 0f

                for (k in kernels) {
                    val hdx = (xFloat - k.headCx) / k.headRx
                    val hdy = (yFloat - k.headCy) / k.headRy
                    val hr2 = hdx * hdx + hdy * hdy
                    if (hr2 < 1.2544f) { // 1.12^2
                        val hr = sqrt(hr2)
                        val env = if (hr <= 0.62f) {
                            1f
                        } else {
                            val u = ((hr - 0.62f) / 0.50f).coerceIn(0f, 1f)
                            1f - u * u * (3f - 2f * u)
                        }
                        // Focal perspective flattening: compresses center wide-angle bulge, restores 85mm outer cheek/jaw depth
                        val headRadial = (0.055f - 0.25f * hr2) * env * t
                        dispX += (xFloat - k.headCx) * headRadial
                        dispY += (yFloat - k.headCy) * (headRadial * 0.65f)

                        // Targeted nose de-bulge centered accurately between eyes without touching eye roundness
                        val ndx = (xFloat - k.noseCx) / k.noseRx
                        val ndy = (yFloat - k.noseCy) / k.noseRy
                        val nr2 = ndx * ndx + ndy * ndy
                        if (nr2 < 3.8f) {
                            val wNose = exp(-nr2 * 1.45f)
                            dispX += (xFloat - k.noseCx) * (0.145f * t * wNose)
                            dispY += (yFloat - k.noseCy) * (0.095f * t * wNose)
                        }
                    }
                }

                roiOut[dstRow + rx] = if (abs(dispX) > 0.01f || abs(dispY) > 0.01f) {
                    sampleBilinearArgb(pixels, width, height, xFloat + dispX, yFloat + dispY)
                } else {
                    pixels[srcRow + xPos]
                }
            }
        }

        for (ry in 0 until roiH) {
            System.arraycopy(roiOut, ry * roiW, pixels, (minRoiY + ry) * width + minRoiX, roiW)
        }
    }

    private fun sampleBilinearArgb(
        pixels: IntArray,
        width: Int,
        height: Int,
        fx: Float,
        fy: Float,
    ): Int {
        val cx = fx.coerceIn(0f, (width - 1).toFloat())
        val cy = fy.coerceIn(0f, (height - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = if (x0 + 1 < width) x0 + 1 else x0
        val y1 = if (y0 + 1 < height) y0 + 1 else y0
        val tx = cx - x0
        val ty = cy - y0
        val itx = 1f - tx
        val ity = 1f - ty
        val w00 = itx * ity
        val w10 = tx * ity
        val w01 = itx * ty
        val w11 = tx * ty

        val r0 = y0 * width
        val r1 = y1 * width
        val c00 = pixels[r0 + x0]
        val c10 = pixels[r0 + x1]
        val c01 = pixels[r1 + x0]
        val c11 = pixels[r1 + x1]

        val a = (((c00 ushr 24) and 0xFF) * w00 + ((c10 ushr 24) and 0xFF) * w10 +
            ((c01 ushr 24) and 0xFF) * w01 + ((c11 ushr 24) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
        val r = (((c00 ushr 16) and 0xFF) * w00 + ((c10 ushr 16) and 0xFF) * w10 +
            ((c01 ushr 16) and 0xFF) * w01 + ((c11 ushr 16) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
        val g = (((c00 ushr 8) and 0xFF) * w00 + ((c10 ushr 8) and 0xFF) * w10 +
            ((c01 ushr 8) and 0xFF) * w01 + ((c11 ushr 8) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
        val b = ((c00 and 0xFF) * w00 + (c10 and 0xFF) * w10 +
            (c01 and 0xFF) * w01 + (c11 and 0xFF) * w11).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun loadRowLuma(pixels: IntArray, width: Int, rowIndex: Int, outRow: FloatArray) {
        val rowStart = rowIndex * width
        for (x in 0 until width) {
            val c = pixels[rowStart + x]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            outRow[x] = 0.299f * r + 0.587f * g + 0.114f * b
        }
    }

    /**
     * Result of sampling a neutral white/grey area on the image with the white balance eyedropper.
     * Both values lie in `-1f..1f` and match the exact DSP gains used in [applyProFinishing].
     */
    data class WhiteBalanceEstimate(
        val temperature: Float,
        val tint: Float,
    )

    private fun tempRGain(temp: Float): Float =
        if (temp >= 0f) 1f + temp * 0.16f else 1f + temp * 0.14f

    private fun tempGGain(temp: Float): Float =
        if (temp >= 0f) 1f + temp * 0.03f else 1f - temp * 0.02f

    private fun tempBGain(temp: Float): Float = 1f - temp * 0.17f

    private fun tintRGain(tint: Float): Float = 1f + tint * 0.11f
    private fun tintGGain(tint: Float): Float = 1f - tint * 0.16f
    private fun tintBGain(tint: Float): Float = 1f + tint * 0.11f

    /**
     * Samples a small noise-tolerant patch around normalized `(normX, normY)` from a pre-WB bitmap
     * and solves for `(temperature, tint)` gains that neutralize the sampled patch toward grey/white.
     */
    fun estimateWhiteBalanceFromPatch(
        bitmap: Bitmap,
        normX: Float,
        normY: Float,
        patchRadiusPx: Int = 4,
    ): WhiteBalanceEstimate? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0 || bitmap.isRecycled) return null
        val cx = (normX.coerceIn(0f, 1f) * (w - 1)).roundToInt()
        val cy = (normY.coerceIn(0f, 1f) * (h - 1)).roundToInt()
        val minX = (cx - patchRadiusPx).coerceAtLeast(0)
        val maxX = (cx + patchRadiusPx).coerceAtMost(w - 1)
        val minY = (cy - patchRadiusPx).coerceAtLeast(0)
        val maxY = (cy + patchRadiusPx).coerceAtMost(h - 1)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var count = 0
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val c = bitmap.getPixel(x, y)
                sumR += ((c ushr 16) and 0xFF).toDouble()
                sumG += ((c ushr 8) and 0xFF).toDouble()
                sumB += (c and 0xFF).toDouble()
                count++
            }
        }
        if (count == 0) return null
        val avgR = (sumR / count).toFloat().coerceAtLeast(1f)
        val avgG = (sumG / count).toFloat().coerceAtLeast(1f)
        val avgB = (sumB / count).toFloat().coerceAtLeast(1f)

        // Binary-search temperature so that avgR * tempRGain(t) == avgB * tempBGain(t)
        var lo = -1f
        var hi = 1f
        for (step in 0 until 18) {
            val mid = (lo + hi) * 0.5f
            val rT = avgR * tempRGain(mid)
            val bT = avgB * tempBGain(mid)
            if (rT < bT) {
                lo = mid
            } else {
                hi = mid
            }
        }
        val solvedTemp = ((lo + hi) * 0.5f).coerceIn(-1f, 1f)

        // Closed-form tint solution so green matches mean(R, B) after temperature gains
        val rAfterTemp = avgR * tempRGain(solvedTemp)
        val gAfterTemp = avgG * tempGGain(solvedTemp)
        val bAfterTemp = avgB * tempBGain(solvedTemp)
        val rbMid = 0.5f * (rAfterTemp + bAfterTemp)
        val denom = (0.11f * rbMid + 0.16f * gAfterTemp).coerceAtLeast(1e-3f)
        val solvedTint = ((gAfterTemp - rbMid) / denom).coerceIn(-1f, 1f)

        return WhiteBalanceEstimate(
            temperature = if (abs(solvedTemp) < 0.01f) 0f else solvedTemp,
            tint = if (abs(solvedTint) < 0.01f) 0f else solvedTint,
        )
    }

    /**
     * Applies LUT-accelerated Pro finishing (Highlights, Shadows, Blacks, Clarity, Temperature,
     * Tint, Vibrance/Saturation, Micro-Sharpness, Optical Vignette, Organic Film Grain, and Film Color Profiles)
     * on top of a pre-composed base bitmap. Replaces millions of per-pixel Math.pow calls with 256-entry LUTs.
     */
    /**
     * Runs only the heavier spatial/selective pre-tone stages (Spot Heal, Dehaze, Sky,
     * Subject Relight, Gobo Light, Local Masks, HSL) so the editor can cache the result
     * and skip all 7 stages when scrubbing global Tone/Color/Look/Detail sliders.
     */
    suspend fun applyPreToneStages(
        baseBitmap: Bitmap,
        faceBoxesNormalized: List<RectF>,
        subjectMask: SubjectSegmentationMask? = null,
        subjectRelight: Float = 0f,
        dehaze: Float = 0f,
        hslMixer: HslMixerState = HslMixerState(),
        linearMask: LinearMaskState = LinearMaskState(),
        radialMask: RadialMaskState = RadialMaskState(),
        spotHeals: List<SpotHealStamp> = emptyList(),
        skyEnhancer: SkyEnhancerState = SkyEnhancerState(),
        goboLight: GoboLightState = GoboLightState(),
    ): Bitmap = withContext(Dispatchers.Default) {
        currentCoroutineContext().ensureActive()
        val relight = subjectRelight.coerceIn(-1f, 1f)
        val dehazeVal = dehaze.coerceIn(0f, 1f)
        val hasSpotHeals = spotHeals.isNotEmpty()
        val hasDehaze = dehazeVal > 0.01f
        val hasSky = skyEnhancer.isModified
        val hasRelight = abs(relight) > 0.01f
        val hasGobo = goboLight.isModified
        val hasLocalMasks = linearMask.hasActiveEffect || radialMask.hasActiveEffect
        val hasHsl = hslMixer.isModified

        if (!hasSpotHeals && !hasDehaze && !hasSky && !hasRelight && !hasGobo && !hasLocalMasks && !hasHsl) {
            return@withContext baseBitmap
        }

        val outW = baseBitmap.width
        val outH = baseBitmap.height
        val workingPx = IntArray(outW * outH)
        val safeBase = if (baseBitmap.config != Bitmap.Config.ARGB_8888) {
            baseBitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            baseBitmap
        }
        safeBase.getPixels(workingPx, 0, outW, 0, 0, outW, outH)
        if (safeBase !== baseBitmap) safeBase.recycle()

        if (hasSpotHeals) {
            SpotHealProcessor.applySpotHealsInPlace(workingPx, outW, outH, spotHeals)
        }
        if (hasDehaze) {
            ProRetouchProcessor.applyDehazeInPlace(workingPx, outW, outH, dehazeVal)
        }
        if (hasSky) {
            SkyEnhancerProcessor.applySkyEnhancementInPlace(workingPx, outW, outH, skyEnhancer)
        }
        if (hasRelight) {
            ProRetouchProcessor.applySubjectRelightInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                faceBoxesNormalized = faceBoxesNormalized,
                subjectMask = subjectMask,
                relightLevel = relight,
            )
        }
        if (hasGobo) {
            GoboLightProcessor.applyGoboLightInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                state = goboLight,
                subjectMask = subjectMask,
            )
        }
        if (hasLocalMasks) {
            ProColorAndMaskProcessor.applyLocalMasksInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                linearMask = linearMask,
                radialMask = radialMask,
            )
        }
        if (hasHsl) {
            ProColorAndMaskProcessor.applyHslMixerInPlace(workingPx, outW, outH, hslMixer)
        }

        currentCoroutineContext().ensureActive()
        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).apply {
            setPixels(workingPx, 0, outW, 0, 0, outW, outH)
        }
    }

    suspend fun applyProFinishing(
        baseBitmap: Bitmap,
        faceBoxesNormalized: List<RectF>,
        subjectMask: SubjectSegmentationMask? = null,
        temperature: Float = 0f,
        tint: Float = 0f,
        saturation: Float = 0f,
        sharpness: Float = 0f,
        exposure: Float = 0f,
        brightness: Float = 0f,
        contrast: Float = 0f,
        highlights: Float = 0f,
        shadows: Float = 0f,
        blacks: Float = 0f,
        clarity: Float = 0f,
        vignette: Float = 0f,
        filmGrain: Float = 0f,
        filmLook: FilmLook = FilmLook.NONE,
        filmLookOpacity: Float = 1f,
        subjectRelight: Float = 0f,
        dehaze: Float = 0f,
        hslMixer: HslMixerState = HslMixerState(),
        colorGrading: ColorGradingState = ColorGradingState(),
        halation: Float = 0f,
        linearMask: LinearMaskState = LinearMaskState(),
        radialMask: RadialMaskState = RadialMaskState(),
        toneCurve: ToneCurveState = ToneCurveState(),
        spotHeals: List<SpotHealStamp> = emptyList(),
        skyEnhancer: SkyEnhancerState = SkyEnhancerState(),
        goboLight: GoboLightState = GoboLightState(),
        skipPreToneStages: Boolean = false,
        onProgress: ((Float) -> Unit)? = null,
    ): Bitmap = withContext(Dispatchers.Default) {
        currentCoroutineContext().ensureActive()
        val temp = temperature.coerceIn(-1f, 1f)
        val tintVal = tint.coerceIn(-1f, 1f)
        val sat = saturation.coerceIn(-1f, 1f)
        val sharp = sharpness.coerceIn(-1f, 1f)
        val exp = exposure.coerceIn(-1f, 1f)
        val bri = brightness.coerceIn(-1f, 1f)
        val con = contrast.coerceIn(-1f, 1f)
        val high = highlights.coerceIn(-1f, 1f)
        val shad = shadows.coerceIn(-1f, 1f)
        val blk = blacks.coerceIn(-1f, 1f)
        val clar = clarity.coerceIn(-1f, 1f)
        val vig = vignette.coerceIn(-1f, 1f)
        val grain = filmGrain.coerceIn(0f, 1f)
        val halationVal = halation.coerceIn(0f, 1f)
        val lookOpacity = filmLookOpacity.coerceIn(0f, 1f)
        val relight = subjectRelight.coerceIn(-1f, 1f)
        val dehazeVal = dehaze.coerceIn(0f, 1f)

        val hasTemp = abs(temp) > 0.01f
        val hasTint = abs(tintVal) > 0.01f
        val hasWhiteBalance = hasTemp || hasTint
        val hasSat = abs(sat) > 0.01f
        val hasSharp = abs(sharp) > 0.01f
        val hasExposure = abs(exp) > 0.01f
        val hasBrightness = abs(bri) > 0.01f
        val hasContrast = abs(con) > 0.01f
        val hasHigh = abs(high) > 0.01f
        val hasShad = abs(shad) > 0.01f
        val hasBlacks = abs(blk) > 0.01f
        val hasClarity = abs(clar) > 0.01f
        val hasVignette = abs(vig) > 0.01f
        val hasGrain = grain > 0.01f
        val hasHalation = halationVal > 0.01f
        val hasLook = filmLook != FilmLook.NONE && lookOpacity > 0.005f
        val hasDehaze = dehazeVal > 0.01f
        val hasRelight = abs(relight) > 0.01f
        val hasHsl = hslMixer.isModified
        val hasColorGrading = colorGrading.isModified
        val hasLocalMasks = linearMask.hasActiveEffect || radialMask.hasActiveEffect
        val hasToneCurve = toneCurve.isModified
        val hasSpotHeals = spotHeals.isNotEmpty()
        val hasSky = skyEnhancer.isModified
        val hasGobo = goboLight.isModified
        val hasFinishing = hasWhiteBalance || hasSat || hasSharp ||
            hasExposure || hasBrightness || hasContrast ||
            hasHigh || hasShad || hasBlacks || hasClarity || hasVignette || hasGrain ||
            hasHalation || hasLook || hasColorGrading || hasToneCurve ||
            (!skipPreToneStages && (hasDehaze || hasRelight || hasHsl || hasLocalMasks ||
                hasSpotHeals || hasSky || hasGobo))

        if (!hasFinishing) {
            onProgress?.invoke(1f)
            return@withContext baseBitmap
        }

        val outW = baseBitmap.width
        val outH = baseBitmap.height
        val total = outW * outH
        val workingPx = IntArray(total)
        val safeBase = if (baseBitmap.config != Bitmap.Config.ARGB_8888) {
            baseBitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            baseBitmap
        }
        safeBase.getPixels(workingPx, 0, outW, 0, 0, outW, outH)
        if (safeBase !== baseBitmap) safeBase.recycle()

        if (!skipPreToneStages) {
            if (hasSpotHeals) {
                SpotHealProcessor.applySpotHealsInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    stamps = spotHeals,
                )
            }
            if (hasDehaze) {
                ProRetouchProcessor.applyDehazeInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    dehazeLevel = dehazeVal,
                )
            }
            if (hasSky) {
                SkyEnhancerProcessor.applySkyEnhancementInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    state = skyEnhancer,
                )
            }
            if (hasRelight) {
                ProRetouchProcessor.applySubjectRelightInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    faceBoxesNormalized = faceBoxesNormalized,
                    subjectMask = subjectMask,
                    relightLevel = relight,
                )
            }
            if (hasGobo) {
                GoboLightProcessor.applyGoboLightInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    state = goboLight,
                    subjectMask = subjectMask,
                )
            }
            if (hasLocalMasks) {
                ProColorAndMaskProcessor.applyLocalMasksInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    linearMask = linearMask,
                    radialMask = radialMask,
                )
            }
            if (hasHsl) {
                ProColorAndMaskProcessor.applyHslMixerInPlace(
                    pixels = workingPx,
                    width = outW,
                    height = outH,
                    hslMixer = hslMixer,
                )
            }
        }
        onProgress?.invoke(0.22f)

        val needsFaceMask = (hasSat && sat > 0f) ||
            filmLook == FilmLook.WARM_PORTRAIT ||
            filmLook == FilmLook.EDITORIAL ||
            filmLook == FilmLook.GOLDEN_HOUR ||
            filmLook == FilmLook.CHROMA_64
        val faceMask = if (needsFaceMask) {
            buildCompactFaceMask(outW, outH, faceBoxesNormalized)
        } else {
            null
        }
        val invMaxX = 1f / max(1, outW - 1).toFloat()
        val invMaxY = 1f / max(1, outH - 1).toFloat()

        val needsLumaMap = hasClarity || hasSharp
        val lumaMap = if (needsLumaMap) FloatArray(total) else null
        val hasPrimaryColorOrTone = hasWhiteBalance || hasSat ||
            hasExposure || hasBrightness || hasContrast ||
            hasHigh || hasShad || hasBlacks || hasLook

        // Precompute 256-entry Tone LUT (eliminates millions of per-pixel Math.pow calls)
        val hasTone = hasExposure || hasBrightness || hasContrast || hasHigh || hasShad || hasBlacks
        val toneRatioLut = if (hasTone) FloatArray(256) else null
        val toneLiftLut = if (hasTone) FloatArray(256) else null
        if (hasTone && toneRatioLut != null && toneLiftLut != null) {
            val evGain = if (hasExposure) 2f.pow(exp * 2.0f) else 1f
            val briGamma = if (hasBrightness) 2f.pow(-bri * 0.9f) else 1f
            for (bin in 0..255) {
                val origY = bin.toFloat()
                var targetY = origY
                if (hasExposure) {
                    val normIn = origY / 255f
                    val gained = normIn * evGain
                    // Gentle highlight shoulder when pushing exposure up so skies keep texture
                    val mapped = if (exp > 0f) {
                        gained / (1f + 0.30f * exp * gained)
                    } else {
                        gained
                    }
                    targetY = mapped.coerceIn(0f, 1.35f) * 255f
                }
                if (hasBrightness) {
                    val normIn = (targetY / 255f).coerceIn(0f, 1f)
                    // Midtone gamma shift keeps pure black & pure white anchored
                    targetY = normIn.pow(briGamma) * 255f
                }
                if (hasContrast) {
                    val n = (targetY / 255f).coerceIn(0f, 1f)
                    if (con >= 0f) {
                        val s1 = n * n * (3f - 2f * n)
                        val s2 = s1 * s1 * (3f - 2f * s1)
                        val blended = if (con <= 0.65f) {
                            n + (s1 - n) * (con / 0.65f)
                        } else {
                            s1 + (s2 - s1) * ((con - 0.65f) / 0.35f)
                        }
                        targetY = blended * 255f
                    } else {
                        val t = (-con) * 0.52f
                        targetY = (n + (0.5f - n) * t) * 255f
                    }
                }
                val yNorm = (targetY / 255f).coerceIn(0f, 1f)
                if (hasHigh && yNorm > 0.45f) {
                    val w = ((yNorm - 0.45f) / 0.55f).pow(1.4f)
                    targetY += high * 58f * w
                }
                if (hasShad && yNorm < 0.58f) {
                    val w = ((0.58f - yNorm) / 0.58f).pow(1.3f)
                    val toeGuard = if (shad > 0f) (yNorm / 0.12f).coerceIn(0.25f, 1f) else 1f
                    targetY += shad * 54f * w * toeGuard
                }
                if (hasBlacks && yNorm < 0.34f) {
                    val w = ((0.34f - yNorm) / 0.34f).pow(1.6f)
                    targetY += blk * 44f * w
                }
                targetY = targetY.coerceIn(0f, 255f)
                if (origY > 1.5f) {
                    toneRatioLut[bin] = (targetY / origY).coerceIn(0.18f, 4.0f)
                    toneLiftLut[bin] = 0f
                } else {
                    toneRatioLut[bin] = 1f
                    toneLiftLut[bin] = (targetY - origY).coerceAtLeast(0f)
                }
            }
        }

        // Precompute 256-entry Film Look LUTs
        val lookAuxA = if (hasLook) FloatArray(256) else null
        val lookAuxB = if (hasLook) FloatArray(256) else null
        val lookAuxC = if (hasLook) FloatArray(256) else null
        val tgShadTealLut = if (filmLook == FilmLook.TEAL_GOLD) FloatArray(256) else null
        val tgGoldZoneLut = if (filmLook == FilmLook.TEAL_GOLD) FloatArray(256) else null
        if (hasLook && lookAuxA != null && lookAuxB != null && lookAuxC != null) {
            for (bin in 0..255) {
                val yN = bin / 255f
                when (filmLook) {
                    FilmLook.NONE -> Unit
                    FilmLook.WARM_PORTRAIT -> {
                        val sLift = (1f - yN).pow(3f) * 8f
                        lookAuxA[bin] = sLift + yN * 7f
                        lookAuxB[bin] = sLift + yN * 3f
                        lookAuxC[bin] = sLift * 0.8f - yN * 6f
                    }
                    FilmLook.EDITORIAL -> {
                        // Clean commercial retouch: soft black lift, smooth bright highlight roll-off, neutral cool shadows
                        val sCurve = yN * yN * (3f - 2f * yN)
                        val toeLift = (1f - yN).pow(2.8f) * 5f
                        val targetY = (bin * 0.84f + sCurve * 255f * 0.16f + toeLift).coerceIn(0f, 252f)
                        lookAuxA[bin] = if (bin > 2) (targetY / bin.toFloat()).coerceIn(0.75f, 1.35f) else 1f
                        val shadWeight = (1f - yN).pow(1.7f)
                        val midWarm = (4f * yN * (1f - yN))
                        lookAuxB[bin] = -3.5f * shadWeight + 3.0f * midWarm
                        lookAuxC[bin] = 4.5f * shadWeight - 2.0f * yN
                    }
                    FilmLook.GOLDEN_HOUR -> {
                        // Warm lifestyle retouch: luminous champagne highlights + deep espresso shadows
                        val sCurve = yN * yN * (3f - 2f * yN)
                        val targetY = (bin * 0.80f + sCurve * 255f * 0.20f + 2f).coerceIn(0f, 255f)
                        lookAuxA[bin] = if (bin > 2) (targetY / bin.toFloat()).coerceIn(0.70f, 1.40f) else 1f
                        val highWarm = (0.20f + yN * 0.80f).pow(1.25f)
                        val shadEspresso = (1f - yN).pow(1.6f)
                        lookAuxB[bin] = highWarm * 14f + shadEspresso * 5f
                        lookAuxC[bin] = -highWarm * 13f - shadEspresso * 4f
                    }
                    FilmLook.CHROMA_64 -> {
                        // Editorial slide film retouch: crisp anchored contrast + deep rich tones
                        val sCurve = yN * yN * (3f - 2f * yN)
                        val targetY = (bin * 0.74f + sCurve * 255f * 0.26f).coerceIn(0f, 255f)
                        lookAuxA[bin] = if (bin > 2) (targetY / bin.toFloat()).coerceIn(0.65f, 1.45f) else 1f
                        lookAuxB[bin] = (yN - 0.35f) * 5f
                        lookAuxC[bin] = (0.45f - yN) * 6f
                    }
                    FilmLook.NIGHT_NEON_800 -> {
                        val toeLift = (1f - yN).pow(3.0f) * 9f
                        val shadIndigo = (1f - yN).pow(1.45f)
                        val highHalation = yN.pow(1.8f)
                        lookAuxA[bin] = toeLift - shadIndigo * 13f + highHalation * 22f
                        lookAuxB[bin] = toeLift * 0.9f - shadIndigo * 3f + highHalation * 5f
                        lookAuxC[bin] = toeLift * 1.15f + shadIndigo * 24f - highHalation * 11f
                    }
                    FilmLook.MONO_RANGE -> {
                        val s = yN * yN * (3f - 2f * yN)
                        lookAuxA[bin] = (bin * 0.62f + (s * 255f) * 0.38f).coerceIn(0f, 255f)
                    }
                    FilmLook.SILVER_NOIR -> {
                        // Dramatic silver-gelatin chiaroscuro: deep velvet blacks + sculpted midtone punch
                        val s1 = yN * yN * (3f - 2f * yN)
                        val s2 = s1 * s1 * (3f - 2f * s1)
                        val deepCrush = (1f - yN).pow(2.2f) * 7f
                        lookAuxA[bin] = (bin * 0.42f + s2 * 255f * 0.58f - deepCrush).coerceIn(0f, 255f)
                    }
                    FilmLook.CLASSIC_400 -> {
                        // Classic 400 photojournalism emulsion: lifted matte toe + organic S-curve contrast
                        val s = yN * yN * (3f - 2f * yN)
                        val toeLift = (1f - yN).pow(2.8f) * 7.5f
                        val highRoll = yN.pow(3.2f) * 5f
                        lookAuxA[bin] = (bin * 0.54f + s * 255f * 0.46f + toeLift - highRoll).coerceIn(0f, 252f)
                    }
                    FilmLook.PLATINUM -> {
                        // Fine-art Platinum/Palladium archival gallery print: broad luminous tones + ivory paper base
                        val s = yN * yN * (3f - 2f * yN)
                        val toeLift = (1f - yN).pow(2.4f) * 5.5f
                        val curve = (bin * 0.80f + s * 255f * 0.20f + toeLift).coerceIn(0f, 253f)
                        lookAuxA[bin] = curve
                        val paperWarm = (0.25f + 0.75f * yN)
                        lookAuxB[bin] = 4.5f * paperWarm
                        lookAuxC[bin] = -6.0f * paperWarm
                    }
                    FilmLook.SELENIUM -> {
                        // Silver-selenium split-toned darkroom print: cool plum-slate blacks + pearlescent whites
                        val s = yN * yN * (3f - 2f * yN)
                        val curve = (bin * 0.60f + s * 255f * 0.40f).coerceIn(0f, 255f)
                        lookAuxA[bin] = curve
                        val shadWeight = (1f - yN).pow(1.65f)
                        val highWeight = yN.pow(1.6f)
                        lookAuxB[bin] = -4.5f * shadWeight + 2.5f * highWeight
                        lookAuxC[bin] = 7.5f * shadWeight - 2.0f * highWeight
                    }
                    FilmLook.TEAL_GOLD -> {
                        val sCurve = yN * yN * (3f - 2f * yN)
                        val targetY = (bin * 0.74f + sCurve * 255f * 0.26f).coerceIn(0f, 255f)
                        lookAuxA[bin] = if (bin > 2) (targetY / bin.toFloat()).coerceIn(0.68f, 1.38f) else 1f
                        tgShadTealLut?.set(bin, (1f - yN).pow(1.55f))
                        tgGoldZoneLut?.set(bin, (0.25f + yN * 0.75f).pow(1.2f))
                    }
                    FilmLook.VIVID_SLIDE -> {
                        val sCurve = yN * yN * (3f - 2f * yN)
                        val targetY = (bin * 0.72f + sCurve * 255f * 0.28f).coerceIn(0f, 255f)
                        lookAuxA[bin] = if (bin > 2) (targetY / bin.toFloat()).coerceIn(0.6f, 1.5f) else 1f
                    }
                }
            }
        }

        val wbRGain = tempRGain(temp) * tintRGain(tintVal)
        val wbGGain = tempGGain(temp) * tintGGain(tintVal)
        val wbBGain = tempBGain(temp) * tintBGain(tintVal)

        if (hasPrimaryColorOrTone || lumaMap != null) {
            val stripCount = if (outH >= 240 && total >= 160_000) 4 else 1
            val stripRows = (outH + stripCount - 1) / stripCount
            coroutineScope {
                (0 until stripCount).map { stripIdx ->
                    val startY = stripIdx * stripRows
                    val endY = min(outH, startY + stripRows)
                    async(Dispatchers.Default) {
                        for (yPos in startY until endY) {
                            if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                            val yNormCoord = yPos * invMaxY
                            val row = yPos * outW
                            for (xPos in 0 until outW) {
                    val i = row + xPos
                    val c = workingPx[i]
                    var r = ((c ushr 16) and 0xFF).toFloat()
                    var g = ((c ushr 8) and 0xFF).toFloat()
                    var b = (c and 0xFF).toFloat()

                    // 1. Pro Tone: Highlights, Shadows, Blacks (via 256-entry LUT)
                    if (hasTone && toneRatioLut != null && toneLiftLut != null) {
                        val origY = 0.299f * r + 0.587f * g + 0.114f * b
                        val bin = origY.roundToInt().coerceIn(0, 255)
                        val ratio = toneRatioLut[bin]
                        val lift = toneLiftLut[bin]
                        if (ratio != 1f) {
                            r = (r * ratio).coerceIn(0f, 255f)
                            g = (g * ratio).coerceIn(0f, 255f)
                            b = (b * ratio).coerceIn(0f, 255f)
                        } else if (lift > 0f) {
                            r = (r + lift).coerceIn(0f, 255f)
                            g = (g + lift).coerceIn(0f, 255f)
                            b = (b + lift).coerceIn(0f, 255f)
                        }
                    }

                    // 2. Luma-preserving Kelvin Temperature & Green-Magenta Tint shift
                    if (hasWhiteBalance) {
                        val origY = 0.299f * r + 0.587f * g + 0.114f * b
                        r *= wbRGain
                        g *= wbGGain
                        b *= wbBGain
                        val shiftedY = 0.299f * r + 0.587f * g + 0.114f * b
                        if (shiftedY > 1f && origY > 1f) {
                            val lumaNorm = 0.35f + 0.65f * (origY / shiftedY)
                            r *= lumaNorm
                            g *= lumaNorm
                            b *= lumaNorm
                        }
                        r = r.coerceIn(0f, 255f)
                        g = g.coerceIn(0f, 255f)
                        b = b.coerceIn(0f, 255f)
                    }

                    // 3. Smart Vibrance / Saturation with skin & shadow-noise guard
                    if (hasSat) {
                        val y = 0.299f * r + 0.587f * g + 0.114f * b
                        val satScale = if (sat > 0f) {
                            val maxC = max(r, max(g, b))
                            val minC = min(r, min(g, b))
                            val curSat = if (maxC > 1f) (maxC - minC) / maxC else 0f
                            val fWeight = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                            val isWarmSkin = (r > g && g > b && (r - b) < 92f) || fWeight > 0.25f
                            val skinDamp = if (isWarmSkin) 0.45f else 1f
                            val shadowDamp = if (y < 32f) (y / 32f).coerceIn(0.30f, 1f) else 1f
                            1f + sat * 0.72f * (1f - curSat * 0.60f) * skinDamp * shadowDamp
                        } else {
                            1f + sat * 0.85f
                        }
                        r = (y + (r - y) * satScale).coerceIn(0f, 255f)
                        g = (y + (g - y) * satScale).coerceIn(0f, 255f)
                        b = (y + (b - y) * satScale).coerceIn(0f, 255f)
                    }

                    // 4. Calibrated Film Color & Darkroom B&W Grading Profile (LUT-accelerated + Opacity blend)
                    if (hasLook && lookAuxA != null && lookAuxB != null && lookAuxC != null) {
                        val preLookR = r
                        val preLookG = g
                        val preLookB = b
                        when (filmLook) {
                            FilmLook.NONE -> Unit
                            FilmLook.WARM_PORTRAIT -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                r = (r + lookAuxA[bin]).coerceIn(0f, 255f)
                                g = (g + lookAuxB[bin]).coerceIn(0f, 255f)
                                b = (b + lookAuxC[bin]).coerceIn(0f, 255f)
                                val y2 = 0.299f * r + 0.587f * g + 0.114f * b
                                val fW = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                                val vib = if (fW > 0.25f) 1.04f else 1.12f
                                r = (y2 + (r - y2) * vib).coerceIn(0f, 255f)
                                g = (y2 + (g - y2) * vib).coerceIn(0f, 255f)
                                b = (y2 + (b - y2) * vib).coerceIn(0f, 255f)
                            }
                            FilmLook.EDITORIAL -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                val lScale = lookAuxA[bin]
                                r = (r * lScale + lookAuxB[bin]).coerceIn(0f, 255f)
                                g = (g * lScale + lookAuxB[bin] * 0.35f).coerceIn(0f, 255f)
                                b = (b * lScale + lookAuxC[bin]).coerceIn(0f, 255f)
                                val fW = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                                val isSkin = fW > 0.25f || (r > g && g > b && (r - b) < 88f)
                                val y2 = 0.299f * r + 0.587f * g + 0.114f * b
                                val vib = if (isSkin) 0.96f else 1.07f
                                r = (y2 + (r - y2) * vib).coerceIn(0f, 255f)
                                g = (y2 + (g - y2) * vib).coerceIn(0f, 255f)
                                b = (y2 + (b - y2) * vib).coerceIn(0f, 255f)
                            }
                            FilmLook.GOLDEN_HOUR -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                val lScale = lookAuxA[bin]
                                val fW = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                                val warmDamp = if (fW > 0.25f) 0.58f else 1f
                                r = (r * lScale + lookAuxB[bin] * warmDamp).coerceIn(0f, 255f)
                                g = (g * lScale + lookAuxB[bin] * 0.48f * warmDamp).coerceIn(0f, 255f)
                                b = (b * lScale + lookAuxC[bin] * warmDamp).coerceIn(0f, 255f)
                                val y2 = 0.299f * r + 0.587f * g + 0.114f * b
                                val vib = if (fW > 0.25f) 1.04f else 1.12f
                                r = (y2 + (r - y2) * vib).coerceIn(0f, 255f)
                                g = (y2 + (g - y2) * vib).coerceIn(0f, 255f)
                                b = (y2 + (b - y2) * vib).coerceIn(0f, 255f)
                            }
                            FilmLook.CHROMA_64 -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                val lScale = lookAuxA[bin]
                                r = (r * lScale + lookAuxB[bin]).coerceIn(0f, 255f)
                                g = (g * lScale).coerceIn(0f, 255f)
                                b = (b * lScale + lookAuxC[bin]).coerceIn(0f, 255f)
                                val fW = faceMask?.sample(xPos * invMaxX, yNormCoord) ?: 0f
                                val isSkin = fW > 0.25f || (r > g && g > b && (r - b) < 88f)
                                val y2 = 0.299f * r + 0.587f * g + 0.114f * b
                                val vib = if (isSkin) 1.04f else 1.18f
                                r = (y2 + (r - y2) * vib).coerceIn(0f, 255f)
                                g = (y2 + (g - y2) * vib).coerceIn(0f, 255f)
                                b = (y2 + (b - y2) * vib).coerceIn(0f, 255f)
                            }
                            FilmLook.NIGHT_NEON_800 -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                r = (r + lookAuxA[bin]).coerceIn(0f, 255f)
                                g = (g + lookAuxB[bin]).coerceIn(0f, 255f)
                                b = (b + lookAuxC[bin]).coerceIn(0f, 255f)
                            }
                            FilmLook.MONO_RANGE -> {
                                val mono = (0.28f * r + 0.59f * g + 0.13f * b).roundToInt().coerceIn(0, 255)
                                val curved = lookAuxA[mono]
                                r = curved
                                g = curved
                                b = curved
                            }
                            FilmLook.SILVER_NOIR -> {
                                // Red-filtered panchromatic projection: glowing portraits + dramatic sky separation
                                val mono = (0.42f * r + 0.44f * g + 0.14f * b).roundToInt().coerceIn(0, 255)
                                val curved = lookAuxA[mono]
                                r = curved
                                g = curved
                                b = curved
                            }
                            FilmLook.CLASSIC_400 -> {
                                // Classic photojournalism panchromatic response
                                val mono = (0.33f * r + 0.52f * g + 0.15f * b).roundToInt().coerceIn(0, 255)
                                val curved = lookAuxA[mono]
                                r = curved
                                g = curved
                                b = curved
                            }
                            FilmLook.PLATINUM -> {
                                val mono = (0.30f * r + 0.56f * g + 0.14f * b).roundToInt().coerceIn(0, 255)
                                val curved = lookAuxA[mono]
                                val warmShift = lookAuxB[mono]
                                val blueShift = lookAuxC[mono]
                                r = (curved + warmShift).coerceIn(0f, 255f)
                                g = (curved + warmShift * 0.45f).coerceIn(0f, 255f)
                                b = (curved + blueShift).coerceIn(0f, 255f)
                            }
                            FilmLook.SELENIUM -> {
                                val mono = (0.31f * r + 0.55f * g + 0.14f * b).roundToInt().coerceIn(0, 255)
                                val curved = lookAuxA[mono]
                                val rShift = lookAuxB[mono]
                                val bShift = lookAuxC[mono]
                                r = (curved + rShift).coerceIn(0f, 255f)
                                g = (curved - abs(rShift) * 0.45f).coerceIn(0f, 255f)
                                b = (curved + bShift).coerceIn(0f, 255f)
                            }
                            FilmLook.TEAL_GOLD -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                val lScale = lookAuxA[bin]
                                r = (r * lScale).coerceIn(0f, 255f)
                                g = (g * lScale).coerceIn(0f, 255f)
                                b = (b * lScale).coerceIn(0f, 255f)
                                val binC = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
                                val shadTeal = tgShadTealLut?.get(binC) ?: 0f
                                val goldZone = tgGoldZoneLut?.get(binC) ?: 0f
                                val warmBoost = if (r > b + 6f) 1.25f else 0.75f
                                r = (r - shadTeal * 24f + goldZone * 20f * warmBoost).coerceIn(0f, 255f)
                                g = (g + shadTeal * 14f + goldZone * 8f * warmBoost).coerceIn(0f, 255f)
                                b = (b + shadTeal * 18f - goldZone * 24f * warmBoost).coerceIn(0f, 255f)
                            }
                            FilmLook.VIVID_SLIDE -> {
                                val y = 0.299f * r + 0.587f * g + 0.114f * b
                                val bin = y.roundToInt().coerceIn(0, 255)
                                val lRatio = lookAuxA[bin]
                                r = (r * lRatio).coerceIn(0f, 255f)
                                g = (g * lRatio).coerceIn(0f, 255f)
                                b = (b * lRatio).coerceIn(0f, 255f)
                                val y2 = 0.299f * r + 0.587f * g + 0.114f * b
                                r = (y2 + (r - y2) * 1.24f).coerceIn(0f, 255f)
                                g = (y2 + (g - y2) * 1.24f).coerceIn(0f, 255f)
                                b = (y2 + (b - y2) * 1.24f).coerceIn(0f, 255f)
                            }
                        }
                        if (lookOpacity < 0.995f) {
                            val invLook = 1f - lookOpacity
                            r = (preLookR * invLook + r * lookOpacity).coerceIn(0f, 255f)
                            g = (preLookG * invLook + g * lookOpacity).coerceIn(0f, 255f)
                            b = (preLookB * invLook + b * lookOpacity).coerceIn(0f, 255f)
                        }
                    }

                    if (hasPrimaryColorOrTone) {
                        val outR = r.roundToInt().coerceIn(0, 255)
                        val outG = g.roundToInt().coerceIn(0, 255)
                        val outB = b.roundToInt().coerceIn(0, 255)
                        workingPx[i] = Color.argb(Color.alpha(c), outR, outG, outB)
                        if (lumaMap != null) {
                            lumaMap[i] = 0.299f * outR + 0.587f * outG + 0.114f * outB
                        }
                    } else if (lumaMap != null) {
                        lumaMap[i] = 0.299f * r + 0.587f * g + 0.114f * b
                    }
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        onProgress?.invoke(0.60f)

        // 5. Local Midtone Clarity + Noise-gated Micro-Sharpness in-place
        if (lumaMap != null && (hasClarity || hasSharp)) {
            val clarityBlur = if (hasClarity) {
                val radius = (min(outW, outH) / 96).coerceIn(4, 14)
                boxBlurSeparable(lumaMap, outW, outH, radius = radius)
            } else {
                null
            }
            val tightBlur = if (hasSharp) {
                gaussianBlur3x3(lumaMap, outW, outH)
            } else {
                null
            }

            for (i in 0 until total) {
                if ((i and 16383) == 0) currentCoroutineContext().ensureActive()
                val c = workingPx[i]
                val y = lumaMap[i]
                var delta = 0f

                if (clarityBlur != null) {
                    val yN = (y / 255f).coerceIn(0f, 1f)
                    val midWeight = (4f * yN * (1f - yN)).coerceIn(0.15f, 1f)
                    val diff = y - clarityBlur[i]
                    delta += (diff * clar * 0.72f * midWeight).coerceIn(-36f, 36f)
                }

                if (tightBlur != null) {
                    delta += if (sharp > 0f) {
                        val highFreq = y - tightBlur[i]
                        if (abs(highFreq) > 2.0f) {
                            val shadowGate = if (y < 36f) (y / 36f).coerceIn(0.20f, 1f) else 1f
                            val highlightGate = if (y > 235f) 0.40f else 1f
                            (highFreq * sharp * 1.15f * shadowGate * highlightGate).coerceIn(-32f, 32f)
                        } else {
                            0f
                        }
                    } else {
                        val softWeight = (-sharp * 0.55f).coerceIn(0f, 0.55f)
                        (tightBlur[i] - y) * softWeight
                    }
                }

                if (abs(delta) >= 0.2f) {
                    val r = (((c ushr 16) and 0xFF) + delta).roundToInt().coerceIn(0, 255)
                    val g = (((c ushr 8) and 0xFF) + delta).roundToInt().coerceIn(0, 255)
                    val b = ((c and 0xFF) + delta).roundToInt().coerceIn(0, 255)
                    workingPx[i] = Color.argb(Color.alpha(c), r, g, b)
                }
            }
        }

        onProgress?.invoke(0.76f)
        // 5b. 3-Way Color Grading (Shadows / Midtones / Highlights) & Analog Halation/Bloom
        if (hasColorGrading) {
            AnalogAndGradingProcessor.applyColorGradingInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                grading = colorGrading,
            )
        }
        if (hasToneCurve) {
            ToneCurveProcessor.applyToneCurveInPlace(
                pixels = workingPx,
                state = toneCurve,
            )
        }
        if (hasHalation) {
            AnalogAndGradingProcessor.applyHalationAndBloomInPlace(
                pixels = workingPx,
                width = outW,
                height = outH,
                halationLevel = halationVal,
            )
        }

        onProgress?.invoke(0.84f)
        // 6. Optical Lens Vignette & Organic Analog Film Grain in-place
        if (hasVignette || hasGrain) {
            val invHalfW = 1f / max(1f, outW * 0.5f)
            val invHalfH = 1f / max(1f, outH * 0.5f)
            for (yPos in 0 until outH) {
                if ((yPos and 31) == 0) currentCoroutineContext().ensureActive()
                val dy = (yPos - outH * 0.5f) * invHalfH
                val dy2 = dy * dy
                val row = yPos * outW
                for (xPos in 0 until outW) {
                    val dx = (xPos - outW * 0.5f) * invHalfW
                    val idx = row + xPos
                    val c = workingPx[idx]
                    var r = ((c ushr 16) and 0xFF).toFloat()
                    var g = ((c ushr 8) and 0xFF).toFloat()
                    var b = (c and 0xFF).toFloat()

                    if (hasVignette) {
                        val dist2 = (dx * dx + dy2).coerceIn(0f, 2f)
                        val falloff = ((dist2 - 0.18f).coerceAtLeast(0f) / 1.55f).coerceIn(0f, 1f)
                        if (vig > 0f) {
                            val mul = (1f - vig * 0.62f * falloff * falloff).coerceIn(0.28f, 1f)
                            r *= mul
                            g *= mul
                            b *= mul
                        } else {
                            val lift = (-vig * 48f * falloff * falloff)
                            r = (r + lift).coerceIn(0f, 255f)
                            g = (g + lift).coerceIn(0f, 255f)
                            b = (b + lift).coerceIn(0f, 255f)
                        }
                    }

                    if (hasGrain) {
                        val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                        val midBell = (4f * luma * (1f - luma)).coerceIn(0.15f, 1f)
                        var h = (xPos * 374761393 + yPos * 668265263)
                        h = (h xor (h ushr 13)) * 1274126177
                        val noise = ((h ushr 24) and 0xFF) / 127.5f - 1f
                        val grainDelta = noise * grain * 18f * midBell
                        r = (r + grainDelta).coerceIn(0f, 255f)
                        g = (g + grainDelta).coerceIn(0f, 255f)
                        b = (b + grainDelta).coerceIn(0f, 255f)
                    }

                    workingPx[idx] = Color.argb(
                        Color.alpha(c),
                        r.roundToInt().coerceIn(0, 255),
                        g.roundToInt().coerceIn(0, 255),
                        b.roundToInt().coerceIn(0, 255),
                    )
                }
            }
        }

        currentCoroutineContext().ensureActive()
        onProgress?.invoke(0.97f)
        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).apply {
            setPixels(workingPx, 0, outW, 0, 0, outW, outH)
            onProgress?.invoke(1f)
        }
    }

    /**
     * Composes live skin smoothing (Fast Guided Filter: edge-preserving, pore-safe, ultra-low RAM),
     * modification intensity blend, and full Pro finishing in one call (suitable for high-res export).
     */
    suspend fun composeOutput(
        original: Bitmap,
        rawEnhanced: Bitmap,
        faceBoxesNormalized: List<RectF>,
        effectStrength: Float,
        skinSmoothLevel: Float,
        faceSkinProfiles: List<FaceSkinProfile> = emptyList(),
        portraitLensMm: Float = 24f,
        subjectMask: SubjectSegmentationMask? = null,
        portraitBokehLevel: Float = 0f,
        portraitEyePolishLevel: Float = 0f,
        dodgeBurnLevel: Float = 0f,
        deShineLevel: Float = 0f,
        lipsTeethLevel: Float = 0f,
        temperature: Float = 0f,
        tint: Float = 0f,
        saturation: Float = 0f,
        sharpness: Float = 0f,
        exposure: Float = 0f,
        brightness: Float = 0f,
        contrast: Float = 0f,
        highlights: Float = 0f,
        shadows: Float = 0f,
        blacks: Float = 0f,
        clarity: Float = 0f,
        vignette: Float = 0f,
        filmGrain: Float = 0f,
        filmLook: FilmLook = FilmLook.NONE,
        filmLookOpacity: Float = 1f,
        subjectRelight: Float = 0f,
        dehaze: Float = 0f,
        hslMixer: HslMixerState = HslMixerState(),
        colorGrading: ColorGradingState = ColorGradingState(),
        halation: Float = 0f,
        linearMask: LinearMaskState = LinearMaskState(),
        radialMask: RadialMaskState = RadialMaskState(),
        toneCurve: ToneCurveState = ToneCurveState(),
        spotHeals: List<SpotHealStamp> = emptyList(),
        skyEnhancer: SkyEnhancerState = SkyEnhancerState(),
        goboLight: GoboLightState = GoboLightState(),
        onProgress: ((Float) -> Unit)? = null,
    ): Bitmap {
        val hasFinishing = abs(temperature) > 0.01f ||
            abs(tint) > 0.01f ||
            abs(saturation) > 0.01f ||
            abs(sharpness) > 0.01f ||
            abs(exposure) > 0.01f ||
            abs(brightness) > 0.01f ||
            abs(contrast) > 0.01f ||
            abs(highlights) > 0.01f ||
            abs(shadows) > 0.01f ||
            abs(blacks) > 0.01f ||
            abs(clarity) > 0.01f ||
            abs(vignette) > 0.01f ||
            filmGrain > 0.01f ||
            halation > 0.01f ||
            (filmLook != FilmLook.NONE && filmLookOpacity > 0.005f) ||
            abs(subjectRelight) > 0.01f ||
            dehaze > 0.01f ||
            hslMixer.isModified ||
            colorGrading.isModified ||
            linearMask.hasActiveEffect ||
            radialMask.hasActiveEffect ||
            toneCurve.isModified ||
            spotHeals.isNotEmpty() ||
            skyEnhancer.isModified ||
            goboLight.isModified

        if (!hasFinishing) {
            return composeBaseLayer(
                original = original,
                rawEnhanced = rawEnhanced,
                faceBoxesNormalized = faceBoxesNormalized,
                effectStrength = effectStrength,
                skinSmoothLevel = skinSmoothLevel,
                faceSkinProfiles = faceSkinProfiles,
                portraitLensMm = portraitLensMm,
                subjectMask = subjectMask,
                portraitBokehLevel = portraitBokehLevel,
                portraitEyePolishLevel = portraitEyePolishLevel,
                dodgeBurnLevel = dodgeBurnLevel,
                deShineLevel = deShineLevel,
                lipsTeethLevel = lipsTeethLevel,
                onProgress = onProgress,
            )
        }

        val baseBitmap = composeBaseLayer(
            original = original,
            rawEnhanced = rawEnhanced,
            faceBoxesNormalized = faceBoxesNormalized,
            effectStrength = effectStrength,
            skinSmoothLevel = skinSmoothLevel,
            faceSkinProfiles = faceSkinProfiles,
            portraitLensMm = portraitLensMm,
            subjectMask = subjectMask,
            portraitBokehLevel = portraitBokehLevel,
            portraitEyePolishLevel = portraitEyePolishLevel,
            dodgeBurnLevel = dodgeBurnLevel,
            deShineLevel = deShineLevel,
            lipsTeethLevel = lipsTeethLevel,
            onProgress = { p -> onProgress?.invoke(p * 0.42f) },
        )
        val finishedBitmap = applyProFinishing(
            baseBitmap = baseBitmap,
            faceBoxesNormalized = faceBoxesNormalized,
            subjectMask = subjectMask,
            temperature = temperature,
            tint = tint,
            saturation = saturation,
            sharpness = sharpness,
            exposure = exposure,
            brightness = brightness,
            contrast = contrast,
            highlights = highlights,
            shadows = shadows,
            blacks = blacks,
            clarity = clarity,
            vignette = vignette,
            filmGrain = filmGrain,
            filmLook = filmLook,
            filmLookOpacity = filmLookOpacity,
            subjectRelight = subjectRelight,
            dehaze = dehaze,
            hslMixer = hslMixer,
            colorGrading = colorGrading,
            halation = halation,
            linearMask = linearMask,
            radialMask = radialMask,
            toneCurve = toneCurve,
            spotHeals = spotHeals,
            skyEnhancer = skyEnhancer,
            goboLight = goboLight,
            onProgress = { p -> onProgress?.invoke(0.42f + p * 0.58f) },
        )
        if (finishedBitmap !== baseBitmap) {
            baseBitmap.recycle()
        }
        return finishedBitmap
    }
}
