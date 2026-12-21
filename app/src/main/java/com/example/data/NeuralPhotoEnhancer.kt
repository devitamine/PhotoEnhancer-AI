package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.util.Log
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * On-device Neural Network Photo Enhancer powered by Google AI Edge LiteRT:
 * - Uniform aspect-ratio progressive scaling + Real-ESRGAN (realesr_general_x4v3.tflite)
 * - Native high-frequency detail & straight-edge preservation (eliminates GAN stair-stepping)
 * - Full scene-aware tone, white-balance, clarity & color finish (Night deep blacks, DSLR filmic depth)
 * - Thread-safe Mutex execution for crash-free operation across rapid mode changes
 */
object NeuralPhotoEnhancer {

    private const val TAG = "NeuralPhotoEnhancer"
    private const val MODEL_REALESRGAN = "realesr_general_x4v3.tflite"
    private const val MODEL_ZERODCE = "zerodce_512_fp16.tflite"

    private const val ZERODCE_SIZE = 512
    private const val ESRGAN_TILE_IN = 128
    private const val ESRGAN_SCALE = 4
    private const val ESRGAN_TILE_OUT = ESRGAN_TILE_IN * ESRGAN_SCALE // 512
    private const val ESRGAN_STRIDE_IN = 112
    private const val MAX_NEURAL_BASE_DIM = 1024
    private const val HIGH_RES_NATIVE_THRESHOLD = 1100
    private const val MAX_DISPLAY_DIM = 4608

    private val modelMutex = Mutex()

    data class NeuralBaseCache(
        val fusedBitmap: Bitmap,
        val analysis: SceneAnalysis,
        val appliedSteps: List<String>,
        val shadowRescueKey: Int,
        val isBacklitRescue: Boolean,
    )

    suspend fun enhance(
        context: Context,
        source: Bitmap,
        preset: ScenePreset = ScenePreset.AUTO,
        existingAnalysis: SceneAnalysis? = null,
        skinSmoothLevel: Float = 0f,
        portraitStyle: PortraitStyle = PortraitStyle.NATURAL,
        neuralHdrOverride: Float? = null,
        cachedBase: NeuralBaseCache? = null,
        onBaseComputed: ((NeuralBaseCache) -> Unit)? = null,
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

            if (existingAnalysis == null && cachedBase?.analysis == null) {
                emitStage(0.05f, "AI scene analysis", "Detecting faces and dynamic range")
            } else {
                val sceneName = if (preset == ScenePreset.AUTO) "Auto" else preset.label
                emitStage(0.05f, "Preparing Neural AI pipeline", "Scene profile: $sceneName")
            }
            val safeSkinSmooth = skinSmoothLevel.coerceIn(0f, 1f)
            val analysis = existingAnalysis ?: cachedBase?.analysis ?: SceneAnalyzer.analyze(source)
            val resolvedPreset = if (preset == ScenePreset.AUTO) {
                analysis.recommendedPreset
            } else {
                preset
            }
            val isPitchDark = analysis.meanLuminance < 34f
            val needsNightLift = resolvedPreset == ScenePreset.NIGHT && isPitchDark
            val isBacklitPortrait = !needsNightLift &&
                (analysis.isBacklitSubject || (resolvedPreset == ScenePreset.PORTRAIT && analysis.darkPixelRatio > 0.20f))
            val needsDayShadowRescue = !needsNightLift && !isBacklitPortrait &&
                resolvedPreset != ScenePreset.NIGHT && analysis.darkPixelRatio > 0.24f

            val autoShadowRescueStrength = when {
                needsNightLift -> 0.25f
                isBacklitPortrait -> 0.26f
                needsDayShadowRescue -> 0.17f
                else -> 0f
            }
            val shadowRescueStrength = if (neuralHdrOverride != null) {
                val safeOverride = neuralHdrOverride.coerceIn(0f, 1f)
                if (safeOverride <= 0.01f) 0f else safeOverride * 0.44f
            } else {
                autoShadowRescueStrength
            }
            val useSubjectMaskForHdr = if (neuralHdrOverride == null) {
                isBacklitPortrait
            } else {
                analysis.subjectMask != null
            }
            val shadowOnlyHdr = if (neuralHdrOverride == null) !needsNightLift else !isPitchDark
            val shadowRescueKey = (shadowRescueStrength * 100f).roundToInt()

            val appliedSteps: MutableList<String>
            val fusedBitmap: Bitmap
            val canReuseCachedBase = cachedBase != null &&
                cachedBase.shadowRescueKey == shadowRescueKey &&
                cachedBase.isBacklitRescue == useSubjectMaskForHdr &&
                !cachedBase.fusedBitmap.isRecycled

            if (canReuseCachedBase && cachedBase != null) {
                fusedBitmap = cachedBase.fusedBitmap
                appliedSteps = cachedBase.appliedSteps.toMutableList()
                emitStage(0.74f, "Neural AI cache hit", "Reusing Real-ESRGAN reconstruction")
            } else {
                appliedSteps = mutableListOf()
                var working = ensureArgbBitmap(source, maxDim = MAX_DISPLAY_DIM)

                if (shadowRescueStrength > 0.01f) {
                    coroutineContext.ensureActive()
                    val hdrDetail = when {
                        neuralHdrOverride != null ->
                            "Zero-DCE HDR (${(neuralHdrOverride.coerceIn(0f, 1f) * 100f).roundToInt()}%)"
                        isBacklitPortrait -> "Zero-DCE backlight + subject mask"
                        needsNightLift -> "Zero-DCE deep shadow recovery"
                        else -> "Zero-DCE shadow balance"
                    }
                    emitStage(0.09f, "Zero-DCE HDR network (LiteRT)", hdrDetail)
                    val lifted = applyGentleZeroDceGainMap(
                        context = context,
                        fullBitmap = working,
                        blendStrength = shadowRescueStrength,
                        subjectMask = if (useSubjectMaskForHdr) analysis.subjectMask else null,
                        shadowOnlyMode = shadowOnlyHdr,
                    )
                    if (lifted !== working) {
                        if (working !== source) working.recycle()
                        working = lifted
                    }
                    appliedSteps += when {
                        neuralHdrOverride != null -> "Neural HDR ${(neuralHdrOverride.coerceIn(0f, 1f) * 100f).roundToInt()}%"
                        needsNightLift -> "Subtle Shadow Lift"
                        isBacklitPortrait -> "Neural Backlight HDR"
                        else -> "Neural Shadow Rescue"
                    }
                }
                emitStage(0.16f, "Loading Real-ESRGAN", "Preparing tiles (XNNPACK)")

                // Neural Reconstruction via Real-ESRGAN x4v3
                coroutineContext.ensureActive()
                val neuralUpscaled = applyRealEsrganTiled(context, working) { completedTiles, totalTiles ->
                    val tileFraction = completedTiles.toFloat() / max(1, totalTiles).toFloat()
                    emitStage(
                        0.16f + tileFraction * 0.44f,
                        "Neural x4 reconstruction",
                        "Tile $completedTiles of $totalTiles • Real-ESRGAN",
                    )
                }

                val longestWorking = max(working.width, working.height)
                val isHighResNative = longestWorking >= HIGH_RES_NATIVE_THRESHOLD
                // Preserve exact original aspect ratio (never clamp width/height independently!)
                val targetW: Int
                val targetH: Int
                if (longestWorking >= 960) {
                    targetW = working.width
                    targetH = working.height
                } else {
                    val uniformScale = min(
                        neuralUpscaled.width.toFloat() / working.width.toFloat(),
                        MAX_DISPLAY_DIM.toFloat() / longestWorking.toFloat(),
                    ).coerceAtLeast(1f)
                    targetW = (working.width * uniformScale).roundToInt().coerceAtLeast(1)
                    targetH = (working.height * uniformScale).roundToInt().coerceAtLeast(1)
                }

                val neuralAligned = if (neuralUpscaled.width != targetW || neuralUpscaled.height != targetH) {
                    progressiveScaleBitmap(neuralUpscaled, targetW, targetH).also {
                        neuralUpscaled.recycle()
                    }
                } else {
                    neuralUpscaled
                }

                val nativeAligned = if (working.width != targetW || working.height != targetH) {
                    Bitmap.createScaledBitmap(working, targetW, targetH, true)
                } else {
                    working
                }

                appliedSteps += "Real-ESRGAN Neural"
                if (isHighResNative) {
                    appliedSteps += "Native Detail Lock"
                }
                if (analysis.faceSkinProfiles.any { it.eyeZones.isNotEmpty() || it.hairZone != null }) {
                    appliedSteps += "Eye & Hair AI Detail"
                }
                val fusionDetail = when {
                    isHighResNative && analysis.faceSkinProfiles.isNotEmpty() ->
                        "100% native eye, hair & skin pore detail"
                    isHighResNative ->
                        "Frequency separation • full native sharpness"
                    analysis.faceSkinProfiles.isNotEmpty() ->
                        "Protecting eyes, hair & natural skin pores"
                    else ->
                        "Merging crisp edges with neural AI"
                }
                emitStage(0.64f, "Native + AI detail fusion", fusionDetail)

                // Fuse crisp native edges, eyes/lashes/hair & natural skin pores with neural low-frequency lighting
                coroutineContext.ensureActive()
                fusedBitmap = fuseNativeAndNeural(
                    nativeBitmap = nativeAligned,
                    neuralBitmap = neuralAligned,
                    analysis = analysis,
                    skinSmoothLevel = safeSkinSmooth,
                    isHighResNative = isHighResNative,
                )

                if (neuralAligned !== fusedBitmap) neuralAligned.recycle()
                if (nativeAligned !== working && nativeAligned !== source) nativeAligned.recycle()
                if (working !== source) working.recycle()
                onBaseComputed?.invoke(
                    NeuralBaseCache(
                        fusedBitmap = fusedBitmap,
                        analysis = analysis,
                        appliedSteps = appliedSteps.toList(),
                        shadowRescueKey = shadowRescueKey,
                        isBacklitRescue = useSubjectMaskForHdr,
                    )
                )
                emitStage(0.74f, "Post-neural scene calibration", "Applying tonal finish")
            }

            // Apply full scene-aware white-balance, contrast, micro-clarity & polish without double-denoising
            coroutineContext.ensureActive()
            val sceneFinished = LocalPhotoEnhancer.enhance(
                source = fusedBitmap,
                preset = resolvedPreset,
                existingAnalysis = analysis,
                skinSmoothLevel = safeSkinSmooth,
                portraitStyle = portraitStyle,
                skipDenoisePass = true,
                onStageProgress = { sub ->
                    emitStage(
                        progress = 0.74f + sub.progress * 0.22f,
                        title = sub.title,
                        detail = sub.detail,
                    )
                },
            ).getOrThrow()

            val keepFused = onBaseComputed != null || canReuseCachedBase
            if (!keepFused && sceneFinished.bitmap !== fusedBitmap) {
                fusedBitmap.recycle()
            }

            val mergedSteps = (appliedSteps + sceneFinished.appliedSteps).distinct()
            sceneFinished.bitmap.prepareToDraw()
            Result.success(
                LocalEnhanceResult(
                    bitmap = sceneFinished.bitmap,
                    analysis = analysis,
                    appliedPreset = resolvedPreset,
                    appliedSteps = mergedSteps,
                )
            )
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Log.e(TAG, "Neural enhancement failed", t)
            Result.failure(
                IllegalStateException(t.localizedMessage ?: "On-device neural enhancement failed.")
            )
        }
    }

    private fun createSafeModel(context: Context, assetName: String): CompiledModel {
        // XNNPACK CPU is deterministic, fast on flagship SoCs, and avoids OpenCL GPU delegate crashes/stalls
        return CompiledModel.create(
            context.assets,
            assetName,
            CompiledModel.Options(Accelerator.CPU),
            null,
        )
    }

    private suspend fun applyGentleZeroDceGainMap(
        context: Context,
        fullBitmap: Bitmap,
        blendStrength: Float,
        subjectMask: SubjectSegmentationMask? = null,
        shadowOnlyMode: Boolean = false,
    ): Bitmap {
        val smallInput = progressiveScaleBitmap(fullBitmap, ZERODCE_SIZE, ZERODCE_SIZE)
        val smallPixels = IntArray(ZERODCE_SIZE * ZERODCE_SIZE)
        smallInput.getPixels(smallPixels, 0, ZERODCE_SIZE, 0, 0, ZERODCE_SIZE, ZERODCE_SIZE)
        if (smallInput !== fullBitmap) smallInput.recycle()

        val inputFloats = FloatArray(ZERODCE_SIZE * ZERODCE_SIZE * 3)
        for (i in smallPixels.indices) {
            val c = smallPixels[i]
            val base = i * 3
            inputFloats[base] = ((c ushr 16) and 0xFF) / 255f
            inputFloats[base + 1] = ((c ushr 8) and 0xFF) / 255f
            inputFloats[base + 2] = (c and 0xFF) / 255f
        }

        val enhancedFloats: FloatArray = modelMutex.withLock {
            val model = createSafeModel(context, MODEL_ZERODCE)
            try {
                val inputs = model.createInputBuffers()
                val outputs = model.createOutputBuffers()
                try {
                    inputs[0].writeFloat(inputFloats)
                    model.run(inputs, outputs)
                    outputs[0].readFloat()
                } finally {
                    inputs.forEach { it.close() }
                    outputs.forEach { it.close() }
                }
            } finally {
                model.close()
            }
        }

        val gainMap = FloatArray(ZERODCE_SIZE * ZERODCE_SIZE * 3)
        val invMaskDim = 1f / max(1, ZERODCE_SIZE - 1).toFloat()
        for (y in 0 until ZERODCE_SIZE) {
            val yNorm = y * invMaskDim
            val row = y * ZERODCE_SIZE
            for (x in 0 until ZERODCE_SIZE) {
                val i = row + x
                val base = i * 3
                val fgBoost = if (subjectMask != null) {
                    val fg = subjectMask.sample(x * invMaskDim, yNorm)
                    0.30f + 0.90f * fg
                } else {
                    1f
                }
                val effStrength = blendStrength * fgBoost
                for (ch in 0 until 3) {
                    val inVal = inputFloats[base + ch]
                    val outVal = enhancedFloats[base + ch].coerceIn(0f, 1f)
                    val rawGain = (outVal + 0.03f) / (inVal + 0.03f)
                    val highlightTaper = if (shadowOnlyMode) {
                        if (inVal > 0.54f) 0.12f else (1f - inVal * 0.55f).coerceIn(0.24f, 1f)
                    } else {
                        if (inVal > 0.65f) 0.35f else 1f
                    }
                    val gain = (1f + (rawGain - 1f) * effStrength * highlightTaper)
                    gainMap[base + ch] = if (shadowOnlyMode) {
                        gain.coerceIn(0.98f, 1.72f)
                    } else {
                        gain.coerceIn(0.90f, 1.85f)
                    }
                }
            }
        }

        val w = fullBitmap.width
        val h = fullBitmap.height
        val fullPixels = IntArray(w * h)
        fullBitmap.getPixels(fullPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)

        for (y in 0 until h) {
            val gy = (y.toFloat() / max(1, h - 1)) * (ZERODCE_SIZE - 1)
            val gy0 = gy.toInt().coerceIn(0, ZERODCE_SIZE - 1)
            val gy1 = (gy0 + 1).coerceIn(0, ZERODCE_SIZE - 1)
            val fy = gy - gy0

            val rowOffset = y * w
            for (x in 0 until w) {
                val gx = (x.toFloat() / max(1, w - 1)) * (ZERODCE_SIZE - 1)
                val gx0 = gx.toInt().coerceIn(0, ZERODCE_SIZE - 1)
                val gx1 = (gx0 + 1).coerceIn(0, ZERODCE_SIZE - 1)
                val fx = gx - gx0

                val idx00 = (gy0 * ZERODCE_SIZE + gx0) * 3
                val idx10 = (gy0 * ZERODCE_SIZE + gx1) * 3
                val idx01 = (gy1 * ZERODCE_SIZE + gx0) * 3
                val idx11 = (gy1 * ZERODCE_SIZE + gx1) * 3

                val w00 = (1f - fx) * (1f - fy)
                val w10 = fx * (1f - fy)
                val w01 = (1f - fx) * fy
                val w11 = fx * fy

                val gR = gainMap[idx00] * w00 + gainMap[idx10] * w10 + gainMap[idx01] * w01 + gainMap[idx11] * w11
                val gG = gainMap[idx00 + 1] * w00 + gainMap[idx10 + 1] * w10 + gainMap[idx01 + 1] * w01 + gainMap[idx11 + 1] * w11
                val gB = gainMap[idx00 + 2] * w00 + gainMap[idx10 + 2] * w10 + gainMap[idx01 + 2] * w01 + gainMap[idx11 + 2] * w11

                val c = fullPixels[rowOffset + x]
                val r = (((c ushr 16) and 0xFF) * gR).roundToInt().coerceIn(0, 255)
                val g = (((c ushr 8) and 0xFF) * gG).roundToInt().coerceIn(0, 255)
                val b = ((c and 0xFF) * gB).roundToInt().coerceIn(0, 255)
                outPixels[rowOffset + x] = Color.argb(Color.alpha(c), r, g, b)
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }

    private suspend fun applyRealEsrganTiled(
        context: Context,
        source: Bitmap,
        onTileProgress: ((completedTiles: Int, totalTiles: Int) -> Unit)? = null,
    ): Bitmap {
        val longest = max(source.width, source.height)
        val baseBitmap = if (longest > MAX_NEURAL_BASE_DIM) {
            val scale = MAX_NEURAL_BASE_DIM.toFloat() / longest.toFloat()
            val bw = max(ESRGAN_TILE_IN, (source.width * scale).roundToInt())
            val bh = max(ESRGAN_TILE_IN, (source.height * scale).roundToInt())
            progressiveScaleBitmap(source, bw, bh)
        } else if (source.width < ESRGAN_TILE_IN || source.height < ESRGAN_TILE_IN) {
            val scale = ESRGAN_TILE_IN.toFloat() / min(source.width, source.height).toFloat()
            val bw = max(ESRGAN_TILE_IN, (source.width * scale).roundToInt())
            val bh = max(ESRGAN_TILE_IN, (source.height * scale).roundToInt())
            Bitmap.createScaledBitmap(source, bw, bh, true)
        } else {
            source
        }

        val bw = baseBitmap.width
        val bh = baseBitmap.height
        val basePixels = IntArray(bw * bh)
        baseBitmap.getPixels(basePixels, 0, bw, 0, 0, bw, bh)
        if (baseBitmap !== source) baseBitmap.recycle()

        val outW = bw * ESRGAN_SCALE
        val outH = bh * ESRGAN_SCALE
        val accumR = FloatArray(outW * outH)
        val accumG = FloatArray(outW * outH)
        val accumB = FloatArray(outW * outH)
        val accumW = FloatArray(outW * outH)

        val tileInputFloats = FloatArray(ESRGAN_TILE_IN * ESRGAN_TILE_IN * 3)
        val feather1D = buildFeatherWeights(
            ESRGAN_TILE_OUT,
            overlap = (ESRGAN_TILE_IN - ESRGAN_STRIDE_IN) * ESRGAN_SCALE,
        )

        val xs = computeTileStarts(bw, ESRGAN_TILE_IN, ESRGAN_STRIDE_IN)
        val ys = computeTileStarts(bh, ESRGAN_TILE_IN, ESRGAN_STRIDE_IN)
        val totalTiles = max(1, xs.size * ys.size)
        var completedTiles = 0

        modelMutex.withLock {
            val model = createSafeModel(context, MODEL_REALESRGAN)
            try {
                val inputs = model.createInputBuffers()
                val outputs = model.createOutputBuffers()
                val planeSizeOut = ESRGAN_TILE_OUT * ESRGAN_TILE_OUT
                try {
                    onTileProgress?.invoke(0, totalTiles)
                    for (ty in ys) {
                        for (tx in xs) {
                            coroutineContext.ensureActive()

                            for (py in 0 until ESRGAN_TILE_IN) {
                                val srcY = (ty + py).coerceIn(0, bh - 1)
                                val srcRow = srcY * bw
                                val dstRow = py * ESRGAN_TILE_IN
                                for (px in 0 until ESRGAN_TILE_IN) {
                                    val srcX = (tx + px).coerceIn(0, bw - 1)
                                    val c = basePixels[srcRow + srcX]
                                    val idx = (dstRow + px) * 3
                                    tileInputFloats[idx] = ((c ushr 16) and 0xFF) / 255f
                                    tileInputFloats[idx + 1] = ((c ushr 8) and 0xFF) / 255f
                                    tileInputFloats[idx + 2] = (c and 0xFF) / 255f
                                }
                            }

                            inputs[0].writeFloat(tileInputFloats)
                            model.run(inputs, outputs)
                            val outFloats = outputs[0].readFloat()

                            val outStartX = tx * ESRGAN_SCALE
                            val outStartY = ty * ESRGAN_SCALE

                            for (oy in 0 until ESRGAN_TILE_OUT) {
                                val gy = outStartY + oy
                                if (gy >= outH) continue
                                val wy = feather1D[oy]
                                val tileRow = oy * ESRGAN_TILE_OUT
                                val dstRow = gy * outW

                                for (ox in 0 until ESRGAN_TILE_OUT) {
                                    val gx = outStartX + ox
                                    if (gx >= outW) continue
                                    val weight = wy * feather1D[ox]
                                    val pIdx = tileRow + ox
                                    val dstIdx = dstRow + gx

                                    val r = outFloats[pIdx].coerceIn(0f, 1f)
                                    val g = outFloats[planeSizeOut + pIdx].coerceIn(0f, 1f)
                                    val b = outFloats[2 * planeSizeOut + pIdx].coerceIn(0f, 1f)

                                    accumR[dstIdx] += r * weight
                                    accumG[dstIdx] += g * weight
                                    accumB[dstIdx] += b * weight
                                    accumW[dstIdx] += weight
                                }
                            }
                            completedTiles++
                            onTileProgress?.invoke(completedTiles, totalTiles)
                        }
                    }
                } finally {
                    inputs.forEach { it.close() }
                    outputs.forEach { it.close() }
                }
            } finally {
                model.close()
            }
        }

        val outPixels = IntArray(outW * outH)
        for (i in outPixels.indices) {
            val w = accumW[i].coerceAtLeast(1e-5f)
            val r = ((accumR[i] / w) * 255f).roundToInt().coerceIn(0, 255)
            val g = ((accumG[i] / w) * 255f).roundToInt().coerceIn(0, 255)
            val b = ((accumB[i] / w) * 255f).roundToInt().coerceIn(0, 255)
            outPixels[i] = Color.rgb(r, g, b)
        }

        return Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, outW, 0, 0, outW, outH)
        }
    }

    /**
     * Frequency-Separated Neural Fusion:
     * - On high-resolution camera photos (isHighResNative = true), keeps 100% of original native
     *   luminance micro-detail & crisp texture (hair, eyes, pores, fabric, foliage, edges) while
     *   taking only smooth tonal/shadow/noise cleanup from the neural branch.
     * - On low-resolution crops (< 1100 px), leverages Real-ESRGAN texture synthesis while
     *   reinforcing native straight edges and facial landmarks.
     */
    internal suspend fun fuseNativeAndNeural(
        nativeBitmap: Bitmap,
        neuralBitmap: Bitmap,
        analysis: SceneAnalysis,
        skinSmoothLevel: Float,
        isHighResNative: Boolean = max(nativeBitmap.width, nativeBitmap.height) >= HIGH_RES_NATIVE_THRESHOLD,
    ): Bitmap {
        val w = neuralBitmap.width
        val h = neuralBitmap.height
        val total = w * h

        val nativePixels = IntArray(total)
        val outPixels = IntArray(total)
        nativeBitmap.getPixels(nativePixels, 0, w, 0, 0, w, h)
        neuralBitmap.getPixels(outPixels, 0, w, 0, 0, w, h)

        val workY = FloatArray(total)
        for (i in 0 until total) {
            val c = nativePixels[i]
            workY[i] = 0.299f * ((c ushr 16) and 0xFF) +
                0.587f * ((c ushr 8) and 0xFF) +
                0.114f * (c and 0xFF)
        }

        // Band-splitting blur radius separates fine/medium real detail from smooth tonal base
        val detailRadius = (min(w, h) / 360).coerceIn(2, 7)
        val detailBand = workY.copyOf()
        boxBlurSeparableInPlace(detailBand, w, h, radius = detailRadius)
        for (i in 0 until total) {
            // Zero-mean native detail band; nativeLowY is recovered exact as origY - detailBand[i]
            detailBand[i] = workY[i] - detailBand[i]
        }

        // Reuse workY for neural low-frequency base (avoids extra full-frame FloatArray allocation)
        for (i in 0 until total) {
            val ac = outPixels[i]
            workY[i] = 0.299f * ((ac ushr 16) and 0xFF) +
                0.587f * ((ac ushr 8) and 0xFF) +
                0.114f * (ac and 0xFF)
        }
        boxBlurSeparableInPlace(workY, w, h, radius = detailRadius)

        val faceMask = buildCompactFaceMask(
            width = w,
            height = h,
            normalizedBoxes = analysis.faceBoxesNormalized,
            faceSkinProfiles = analysis.faceSkinProfiles,
        )
        val exclusionMask = buildCompactExclusionMask(
            width = w,
            height = h,
            faceSkinProfiles = analysis.faceSkinProfiles,
        )
        val eyeBrowMask = buildCompactEllipseMask(
            width = w,
            height = h,
            ellipses = analysis.faceSkinProfiles.flatMap { it.eyeZones + it.browZones },
        )
        val hairCrownMask = buildCompactEllipseMask(
            width = w,
            height = h,
            ellipses = analysis.faceSkinProfiles.mapNotNull { it.hairZone },
        )
        val subjectMask = analysis.subjectMask
        val invMaxX = 1f / max(1, w - 1).toFloat()
        val invMaxY = 1f / max(1, h - 1).toFloat()

        for (yPos in 0 until h) {
            if ((yPos and 31) == 0) coroutineContext.ensureActive()
            val yNormCoord = yPos * invMaxY
            val row = yPos * w
            for (xPos in 0 until w) {
                val i = row + xPos
                val nc = nativePixels[i]
                val nr = ((nc ushr 16) and 0xFF).toFloat()
                val ng = ((nc ushr 8) and 0xFF).toFloat()
                val nb = (nc and 0xFF).toFloat()
                val origY = 0.299f * nr + 0.587f * ng + 0.114f * nb

                val ac = outPixels[i]
                val ar = ((ac ushr 16) and 0xFF).toFloat()
                val ag = ((ac ushr 8) and 0xFF).toFloat()
                val ab = (ac and 0xFF).toFloat()
                val neuralRawY = 0.299f * ar + 0.587f * ag + 0.114f * ab

                val nativeDetail = detailBand[i]
                val nativeLow = origY - nativeDetail
                val neuralLow = workY[i]
                val neuralDetail = neuralRawY - neuralLow
                val edgeMag = abs(nativeDetail)

                val xNormCoord = xPos * invMaxX
                val fWeight = faceMask?.sample(xNormCoord, yNormCoord) ?: 0f
                val exclWeight = exclusionMask?.sample(xNormCoord, yNormCoord) ?: 0f
                val eyeBrowWeight = eyeBrowMask?.sample(xNormCoord, yNormCoord) ?: 0f
                val hairCrownWeight = hairCrownMask?.sample(xNormCoord, yNormCoord) ?: 0f
                val fgWeight = subjectMask?.sample(xNormCoord, yNormCoord) ?: 1f

                val isEyeOrLash = eyeBrowWeight > 0.20f
                val isProtectedFeature = exclWeight > 0.18f
                val isSkinTone = !isProtectedFeature &&
                    ((nr > ng && ng > nb && (nr - nb) < 92f && analysis.faceCount > 0) || fWeight > 0.20f)
                val isHairStrand = !isSkinTone && !isProtectedFeature &&
                    ((hairCrownWeight > 0.18f && fgWeight > 0.35f) || (subjectMask != null && fgWeight > 0.62f && edgeMag > 6.5f))
                val isBackground = subjectMask != null && fgWeight < 0.25f && !isProtectedFeature && !isSkinTone
                val isDeepShadow = origY < 38f

                val targetY: Float
                val chromaMix: Float
                if (isHighResNative) {
                    val edgeDamp = if (edgeMag > 10f) 0.72f else 1f
                    val baseMix = when {
                        isEyeOrLash -> 0.16f
                        isProtectedFeature -> 0.18f
                        isHairStrand -> 0.24f
                        isSkinTone -> (0.24f + 0.28f * skinSmoothLevel).coerceIn(0.24f, 0.52f)
                        isDeepShadow -> 0.46f
                        isBackground -> 0.40f
                        else -> 0.28f
                    } * edgeDamp

                    val detailKeep = when {
                        isEyeOrLash -> (1.02f + 0.06f * eyeBrowWeight).coerceIn(1f, 1.08f)
                        isProtectedFeature -> 1.00f
                        isHairStrand -> 1.02f
                        isSkinTone -> (0.97f * (1f - skinSmoothLevel * 0.38f)).coerceIn(0.60f, 0.97f)
                        isDeepShadow -> if (edgeMag > 8f) 0.94f else 0.78f
                        isBackground -> 0.92f
                        else -> 0.98f
                    }

                    val blendedLow = nativeLow * (1f - baseMix) + neuralLow * baseMix
                    targetY = (blendedLow + nativeDetail * detailKeep).coerceIn(0f, 255f)
                    chromaMix = when {
                        isEyeOrLash || isProtectedFeature -> 0.12f
                        isHairStrand -> 0.16f
                        isSkinTone -> (0.16f + 0.16f * skinSmoothLevel).coerceIn(0.16f, 0.32f)
                        isDeepShadow -> 0.34f
                        isBackground -> 0.26f
                        else -> 0.18f
                    }
                } else {
                    // Low-res crop upscaling: synthesize detail via ESRGAN while keeping edges & features grounded
                    val baseMix = when {
                        isEyeOrLash -> 0.56f
                        isProtectedFeature -> (0.52f - 0.20f * exclWeight).coerceIn(0.32f, 0.52f)
                        isHairStrand -> 0.74f
                        isSkinTone -> (0.36f + 0.40f * skinSmoothLevel).coerceIn(0.36f, 0.76f)
                        isBackground -> 0.82f
                        edgeMag > 9f -> 0.54f
                        else -> 0.74f
                    }
                    val neuralDetailWeight = when {
                        isEyeOrLash -> 0.45f
                        isProtectedFeature -> 0.50f
                        isSkinTone -> (0.36f + 0.30f * skinSmoothLevel).coerceIn(0.36f, 0.66f)
                        else -> 0.72f
                    }
                    val nativeDetailWeight = (1f - neuralDetailWeight * 0.65f).coerceIn(0.35f, 0.90f)
                    val blendedLow = nativeLow * (1f - baseMix) + neuralLow * baseMix
                    targetY = (blendedLow + neuralDetail * neuralDetailWeight + nativeDetail * nativeDetailWeight)
                        .coerceIn(0f, 255f)
                    chromaMix = baseMix
                }

                val mixR = nr * (1f - chromaMix) + ar * chromaMix
                val mixG = ng * (1f - chromaMix) + ag * chromaMix
                val mixB = nb * (1f - chromaMix) + ab * chromaMix
                val mixY = 0.299f * mixR + 0.587f * mixG + 0.114f * mixB

                val outR: Float
                val outG: Float
                val outB: Float
                if (mixY > 8f) {
                    val yRatio = (targetY / mixY).coerceIn(0.45f, 1.85f)
                    outR = (mixR * yRatio).coerceIn(0f, 255f)
                    outG = (mixG * yRatio).coerceIn(0f, 255f)
                    outB = (mixB * yRatio).coerceIn(0f, 255f)
                } else {
                    val deltaY = targetY - mixY
                    outR = (mixR + deltaY).coerceIn(0f, 255f)
                    outG = (mixG + deltaY).coerceIn(0f, 255f)
                    outB = (mixB + deltaY).coerceIn(0f, 255f)
                }

                outPixels[i] = Color.argb(
                    Color.alpha(nc),
                    outR.roundToInt().coerceIn(0, 255),
                    outG.roundToInt().coerceIn(0, 255),
                    outB.roundToInt().coerceIn(0, 255),
                )
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }

    private fun buildCompactEllipseMask(
        width: Int,
        height: Int,
        ellipses: List<NormalizedEllipse>,
    ): CompactFaceMask? {
        if (ellipses.isEmpty()) return null
        val maxDim = 512
        val longest = max(width, height)
        val (mw, mh) = if (longest <= maxDim) {
            width.coerceAtLeast(1) to height.coerceAtLeast(1)
        } else {
            val scale = maxDim.toFloat() / longest.toFloat()
            (width * scale).roundToInt().coerceAtLeast(2) to
                (height * scale).roundToInt().coerceAtLeast(2)
        }
        val mask = FloatArray(mw * mh)
        for (ez in ellipses) {
            val ezCx = ez.cx * mw
            val ezCy = ez.cy * mh
            val safeEzRx = (ez.rx * mw).coerceAtLeast(2f)
            val safeEzRy = (ez.ry * mh).coerceAtLeast(2f)
            val startX = (ezCx - safeEzRx).toInt().coerceIn(0, mw - 1)
            val endX = (ezCx + safeEzRx).toInt().coerceIn(0, mw - 1)
            val startY = (ezCy - safeEzRy).toInt().coerceIn(0, mh - 1)
            val endY = (ezCy + safeEzRy).toInt().coerceIn(0, mh - 1)
            for (y in startY..endY) {
                val dy = (y - ezCy) / safeEzRy
                val row = y * mw
                for (x in startX..endX) {
                    val dx = (x - ezCx) / safeEzRx
                    val ed = sqrt(dx * dx + dy * dy)
                    if (ed < 1f) {
                        val v = (1f - ed).pow(1.2f)
                        val idx = row + x
                        if (v > mask[idx]) mask[idx] = v
                    }
                }
            }
        }
        return CompactFaceMask(mw, mh, mask)
    }

    private fun progressiveScaleBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        var current = source
        var cw = source.width
        var ch = source.height
        while (cw / 2 >= targetW && ch / 2 >= targetH && cw / 2 > 1 && ch / 2 > 1) {
            val nextW = cw / 2
            val nextH = ch / 2
            val next = Bitmap.createScaledBitmap(current, nextW, nextH, true)
            if (current !== source) current.recycle()
            current = next
            cw = nextW
            ch = nextH
        }
        if (cw == targetW && ch == targetH) return current
        val finalScaled = Bitmap.createScaledBitmap(current, targetW, targetH, true)
        if (current !== source) current.recycle()
        return finalScaled
    }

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
            if ((y and 31) == 0) coroutineContext.ensureActive()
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
            if ((x and 31) == 0) coroutineContext.ensureActive()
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

    private class CompactFaceMask(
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

    private fun buildCompactFaceMask(
        width: Int,
        height: Int,
        normalizedBoxes: List<RectF>,
        faceSkinProfiles: List<FaceSkinProfile> = emptyList(),
    ): CompactFaceMask? {
        if (normalizedBoxes.isEmpty() && faceSkinProfiles.isEmpty()) return null
        val maxDim = 512
        val longest = max(width, height)
        val (mw, mh) = if (longest <= maxDim) {
            width.coerceAtLeast(1) to height.coerceAtLeast(1)
        } else {
            val scale = maxDim.toFloat() / longest.toFloat()
            (width * scale).roundToInt().coerceAtLeast(2) to
                (height * scale).roundToInt().coerceAtLeast(2)
        }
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
            val rx = (box.width() * 0.62f * mw).coerceAtLeast(4f)
            val ry = (box.height() * 0.65f * mh).coerceAtLeast(4f)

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
                        var soft = (1f - dist).pow(1.4f)
                        for (ez in profile.exclusionZones) {
                            val ezCx = ez.cx * mw
                            val ezCy = ez.cy * mh
                            val safeEzRx = (ez.rx * mw).coerceAtLeast(2f)
                            val safeEzRy = (ez.ry * mh).coerceAtLeast(2f)
                            val edx = (x - ezCx) / safeEzRx
                            val edy = (y - ezCy) / safeEzRy
                            val ed = sqrt(edx * edx + edy * edy)
                            if (ed < 1.15f) {
                                val keepFactor = if (ed <= 0.65f) {
                                    0f
                                } else {
                                    val t = ((ed - 0.65f) / 0.50f).coerceIn(0f, 1f)
                                    t * t * (3f - 2f * t)
                                }
                                soft *= keepFactor
                            }
                        }
                        val idx = row + x
                        if (soft > mask[idx]) mask[idx] = soft
                    }
                }
            }
        }
        return CompactFaceMask(mw, mh, mask)
    }

    private fun buildCompactExclusionMask(
        width: Int,
        height: Int,
        faceSkinProfiles: List<FaceSkinProfile>,
    ): CompactFaceMask? {
        if (faceSkinProfiles.isEmpty()) return null
        if (faceSkinProfiles.none { it.exclusionZones.isNotEmpty() }) return null
        val maxDim = 512
        val longest = max(width, height)
        val (mw, mh) = if (longest <= maxDim) {
            width.coerceAtLeast(1) to height.coerceAtLeast(1)
        } else {
            val scale = maxDim.toFloat() / longest.toFloat()
            (width * scale).roundToInt().coerceAtLeast(2) to
                (height * scale).roundToInt().coerceAtLeast(2)
        }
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
        return CompactFaceMask(mw, mh, mask)
    }

    private fun computeTileStarts(length: Int, tileSize: Int, stride: Int): List<Int> {
        if (length <= tileSize) return listOf(0)
        val count = ceil((length - tileSize).toDouble() / stride).toInt() + 1
        val starts = ArrayList<Int>(count)
        for (i in 0 until count) {
            val s = min(i * stride, length - tileSize)
            if (starts.lastOrNull() != s) starts.add(s)
        }
        return starts
    }

    private fun buildFeatherWeights(size: Int, overlap: Int): FloatArray {
        val weights = FloatArray(size) { 1f }
        if (overlap <= 0) return weights
        val ramp = min(overlap, size / 2)
        for (i in 0 until ramp) {
            val w = (i + 1).toFloat() / (ramp + 1).toFloat()
            weights[i] = w
            weights[size - 1 - i] = w
        }
        return weights
    }

    private fun ensureArgbBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val longest = max(source.width, source.height)
        val scaled = if (longest > maxDim) {
            val s = maxDim.toFloat() / longest.toFloat()
            val tw = max(1, (source.width * s).roundToInt())
            val th = max(1, (source.height * s).roundToInt())
            progressiveScaleBitmap(source, tw, th)
        } else {
            source
        }
        return if (scaled.config != Bitmap.Config.ARGB_8888) {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, false)
            if (scaled !== source) scaled.recycle()
            copy
        } else {
            scaled
        }
    }
}
