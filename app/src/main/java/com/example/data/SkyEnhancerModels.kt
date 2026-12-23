package com.example.data

import android.graphics.Color
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class SkyMood(
    val label: String,
    val shortLabel: String,
    val swatchStartArgb: Long,
    val swatchEndArgb: Long,
) {
    OFF("Off", "Off", 0xFF3A3C42, 0xFF23252A),
    DAY_CLOUDS("Day Sky", "Day", 0xFF1F6FD6, 0xFFC5E3FF),
    DRAMATIC("Drama", "Drama", 0xFF223044, 0xFF8C9EB4),
    GOLDEN_SUNSET("Sunset", "Sunset", 0xFFF58534, 0xFF7E3A64),
    SUNRISE("Sunrise", "Sunrise", 0xFFFFB48A, 0xFF7EA0E8),
    BLUE_HOUR("Evening", "Evening", 0xFF162768, 0xFF5D4D91),
}

enum class SkyParam(val label: String, val shortLabel: String) {
    INTENSITY("Strength", "Str"),
    CLOUDS("Clouds", "Cld"),
    HORIZON("Horizon", "Hrz"),
}

/**
 * Non-destructive landscape Sky & Clouds enhancement parameters.
 * Default horizon sits at 0.66f (classic bottom-third rule-of-thirds horizon).
 */
@Immutable
data class SkyEnhancerState(
    val mood: SkyMood = SkyMood.OFF,
    val intensity: Float = 0.68f,
    val clouds: Float = 0.60f,
    val horizon: Float = 0.66f,
) {
    val isModified: Boolean
        get() = mood != SkyMood.OFF && (intensity > 0.01f || clouds > 0.01f)

    fun clamped(): SkyEnhancerState = copy(
        intensity = intensity.coerceIn(0f, 1f),
        clouds = clouds.coerceIn(0f, 1f),
        horizon = horizon.coerceIn(0.15f, 0.92f),
    )

    fun getParam(param: SkyParam): Float = when (param) {
        SkyParam.INTENSITY -> intensity
        SkyParam.CLOUDS -> clouds
        SkyParam.HORIZON -> horizon
    }

    fun withParam(param: SkyParam, value: Float): SkyEnhancerState = when (param) {
        SkyParam.INTENSITY -> copy(intensity = value.coerceIn(0f, 1f))
        SkyParam.CLOUDS -> copy(clouds = value.coerceIn(0f, 1f))
        SkyParam.HORIZON -> copy(horizon = value.coerceIn(0.15f, 0.92f))
    }

    fun serialize(): String = "${mood.name}|$intensity|$clouds|$horizon"

    companion object {
        fun deserialize(raw: String?): SkyEnhancerState {
            if (raw.isNullOrBlank()) return SkyEnhancerState()
            val parts = raw.split('|')
            if (parts.size != 4) return SkyEnhancerState()
            val mood = SkyMood.entries.firstOrNull { it.name == parts[0] } ?: SkyMood.OFF
            val intensity = parts[1].toFloatOrNull() ?: 0.68f
            val clouds = parts[2].toFloatOrNull() ?: 0.60f
            val horizon = parts[3].toFloatOrNull() ?: 0.66f
            return SkyEnhancerState(mood, intensity, clouds, horizon).clamped()
        }
    }
}

/**
 * Optical, 100% offline Sky & Clouds enhancer for landscape photography.
 *
 * Pipeline:
 * 1. Downsampled sky likelihood (blue/cyan clear sky, bright & moody clouds, warm dawn/dusk),
 *    protected against foliage greens, dark silhouettes, and high-frequency terrain texture.
 * 2. Top-down reachability & per-column horizon detection so lakes, snow, beaches, and bright
 *    foreground objects below the ridge remain untouched while gradients hug the real skyline.
 * 3. Luminance-guided edge-preserving refinement (eliminates halos around trees & mountains).
 * 4. Two-scale cloud decomposition (fine wisps + billowing macro volume) with highlight recovery.
 * 5. Soft-light / luminance-preserving optical color grading tuned for natural photography.
 */
object SkyEnhancerProcessor {

    private const val MASK_MAX_DIM = 192
    private const val INV_255 = 1f / 255f

    fun applySkyEnhancementInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        state: SkyEnhancerState,
    ) {
        val cfg = state.clamped()
        if (!cfg.isModified || width < 4 || height < 4) return
        if (pixels.size < width * height) return

        val intensity = cfg.intensity
        val cloudAmount = cfg.clouds
        val horizonLimit = cfg.horizon
        val mood = cfg.mood

        // Working grid scaled cleanly to preserve silhouette precision with fast runtime
        val scale = MASK_MAX_DIM.toFloat() / max(width, height).toFloat()
        val mw = (width * scale).roundToInt().coerceIn(32, MASK_MAX_DIM)
        val mh = (height * scale).roundToInt().coerceIn(32, MASK_MAX_DIM)
        val mTotal = mw * mh

        val rawR = FloatArray(mTotal)
        val rawG = FloatArray(mTotal)
        val rawB = FloatArray(mTotal)
        val rawLum = FloatArray(mTotal)
        val rawMask = FloatArray(mTotal)

        // Step 1: Sample working grid color & luminance
        for (my in 0 until mh) {
            val yNorm = (my + 0.5f) / mh
            val sy = (yNorm * (height - 1)).roundToInt().coerceIn(0, height - 1)
            val rowOff = sy * width
            val mRow = my * mw
            for (mx in 0 until mw) {
                val sx = (((mx + 0.5f) / mw) * (width - 1)).roundToInt().coerceIn(0, width - 1)
                val c = pixels[rowOff + sx]
                val r = ((c ushr 16) and 0xFF) * INV_255
                val g = ((c ushr 8) and 0xFF) * INV_255
                val b = (c and 0xFF) * INV_255
                val idx = mRow + mx
                rawR[idx] = r
                rawG[idx] = g
                rawB[idx] = b
                rawLum[idx] = 0.2126f * r + 0.7152f * g + 0.0722f * b
            }
        }

        // Compute per-cell local sky probability using color, luminance, AND texture smoothness
        val maxAllowedY = (horizonLimit + 0.05f).coerceAtMost(1f)
        val envFadeStart = (horizonLimit - 0.04f).coerceAtLeast(0.06f)
        val envFadeEnd = (horizonLimit + 0.04f).coerceAtMost(0.99f)

        val shadowFloor = when (mood) {
            SkyMood.BLUE_HOUR -> 0.05f
            SkyMood.DRAMATIC -> 0.09f
            else -> 0.14f
        }
        val shadowCeil = when (mood) {
            SkyMood.BLUE_HOUR -> 0.20f
            SkyMood.DRAMATIC -> 0.27f
            else -> 0.34f
        }

        for (my in 0 until mh) {
            val yNorm = (my + 0.5f) / mh
            val mRow = my * mw
            if (yNorm > maxAllowedY) continue

            // Full strength all the way to the user's horizon line, then tight clean feather
            val vEnv = 1f - smoothstep(envFadeStart, envFadeEnd, yNorm)
            val myPrev = max(0, my - 1) * mw
            val myNext = min(mh - 1, my + 1) * mw

            for (mx in 0 until mw) {
                val idx = mRow + mx
                val r = rawR[idx]
                val g = rawG[idx]
                val b = rawB[idx]
                val lum = rawLum[idx]

                val mxCh = max(r, max(g, b))
                val mnCh = min(r, min(g, b))
                val sat = if (mxCh > 0.001f) (mxCh - mnCh) / mxCh else 0f

                // Local luminance gradient magnitude to separate smooth sky/clouds from busy terrain
                val mxPrev = max(0, mx - 1)
                val mxNext = min(mw - 1, mx + 1)
                val gradX = abs(rawLum[mRow + mxNext] - rawLum[mRow + mxPrev])
                val gradY = abs(rawLum[myNext + mx] - rawLum[myPrev + mx])
                val edge = max(gradX, gradY)

                // 1) Clear blue / cyan / twilight indigo sky
                val blueExcess = (b - r * 0.90f).coerceIn(0f, 1f)
                val coolSky = smoothstep(0.015f, 0.13f, blueExcess) *
                    smoothstep(shadowFloor, shadowCeil, lum)

                // 2) Bright white clouds, overcast grey sky, AND darker storm-cloud undersides
                val cloudLum = smoothstep(0.22f, 0.56f, lum)
                val cloudSatAllow = if (r > b) 0.44f else 0.56f
                val cloudSky = cloudLum * (1f - smoothstep(0.18f, cloudSatAllow, sat))

                // 3) Warm dawn/dusk sky (amber, peach, coral, rose, violet-pink)
                val warmExcess = r - b
                val warmSky = smoothstep(0.18f, 0.48f, lum) *
                    smoothstep(-0.02f, 0.14f, warmExcess) *
                    (1f - smoothstep(0.70f, 0.95f, sat)) *
                    smoothstep(0.05f, 0.35f, 1f - yNorm)

                // Reject lush green / yellow-green foliage (allows cyan sky where b > g)
                val greenExcess = g - max(r, b)
                val foliageReject = 1f - smoothstep(0.014f, 0.085f, greenExcess)

                // Reject warm dark earthy terrain (soil, brick, tree bark) below mid-frame
                val isEarthTone = (r > g && g > b && lum < 0.36f && edge > 0.05f)
                val earthReject = if (isEarthTone) 1f - smoothstep(0.05f, 0.15f, edge) * 0.85f else 1f

                // Reject dark solid silhouettes
                val shadowReject = smoothstep(shadowFloor, shadowCeil, lum)

                // Attenuate noisy foreground surfaces that aren't distinctly blue sky
                val textureReject = if (coolSky < 0.45f) {
                    1f - smoothstep(0.12f, 0.28f, edge) * 0.65f
                } else {
                    1f
                }

                val chromProb = max(coolSky, max(cloudSky, warmSky * 0.95f))
                rawMask[idx] = (chromProb * vEnv * foliageReject * earthReject * shadowReject * textureReject)
                    .coerceIn(0f, 1f)
            }
        }

        // Step 2: Top-down sky reachability & per-column horizon contour detection.
        // Prevents lakes, snow, white buildings, or bright beaches below the ridge from being tinted.
        val reachedMask = FloatArray(mTotal)
        val rawColumnHorizon = FloatArray(mw)
        val maxHorizonRow = (horizonLimit * mh).roundToInt().coerceIn(2, mh - 1)

        for (mx in 0 until mw) {
            // Check top strip to confirm sky presence in this column (allows thin overhanging leaves)
            var topSkySum = 0f
            val topSampleRows = min(6, max(2, mh / 24))
            for (my in 0 until topSampleRows) {
                topSkySum += rawMask[my * mw + mx]
            }
            var reach = if ((topSkySum / topSampleRows) > 0.12f) 1f else 0.18f
            var lowRun = 0
            var lastSkyRow = 0

            for (my in 0 until mh) {
                val idx = my * mw + mx
                val m = rawMask[idx]
                if (my > maxHorizonRow + 6) {
                    reachedMask[idx] = 0f
                    continue
                }
                if (m >= 0.30f) {
                    lowRun = 0
                    reach = min(1f, reach + 0.16f)
                    lastSkyRow = my
                } else if (m >= 0.12f) {
                    lowRun = max(0, lowRun)
                    reach *= 0.90f
                } else {
                    lowRun++
                    // Allow jumping very thin wires/branches (<= 3 rows), then terminate cleanly at terrain
                    reach *= if (lowRun <= 3) 0.72f else 0.40f
                }
                // After sustained solid obstacle, lock out foreground pixels underneath
                if (lowRun >= 8 && reach < 0.18f) {
                    reach = 0f
                }
                reachedMask[idx] = (m * reach).coerceIn(0f, 1f)
                if (reach <= 0.002f && my > topSampleRows) break
            }
            val detected = (lastSkyRow + 0.5f) / mh
            rawColumnHorizon[mx] = if (lastSkyRow > 1) {
                detected.coerceIn(0.10f, horizonLimit)
            } else {
                horizonLimit
            }
        }

        // Smooth the detected horizon contour horizontally for seamless sunset/sunrise bands
        val smoothColumnHorizon = smooth1D(rawColumnHorizon, radius = 6)

        // Step 3: Fast luminance-guided edge-preserving filter (2 passes) for halo-free silhouettes
        val skyMask = guidedMaskRefine(
            mask = reachedMask,
            guideLum = rawLum,
            w = mw,
            h = mh,
            radius = 3,
            sigmaLum = 0.085f,
            passes = 2,
        )

        // Step 4: Two-scale cloud luminance decomposition (fine wisps + billowing macro volume)
        val lumMed = boxBlur2Pass(rawLum, mw, mh, radius = 3)
        val lumMacro = boxBlur2Pass(rawLum, mw, mh, radius = 9)

        // Step 5: Apply full-resolution pixel enhancement using bilinearly interpolated masks & guides
        val mwMinus = mw - 1
        val mhMinus = mh - 1
        val invW = 1f / max(1f, (width - 1).toFloat())
        val invH = 1f / max(1f, (height - 1).toFloat())
        val processMaxY = (horizonLimit + 0.08f).coerceAtMost(1f)

        for (y in 0 until height) {
            val yNorm = y * invH
            if (yNorm > processMaxY) break

            val myF = yNorm * mhMinus
            val my0 = myF.toInt().coerceIn(0, mhMinus)
            val my1 = min(my0 + 1, mhMinus)
            val fy = myF - my0
            val mRow0 = my0 * mw
            val mRow1 = my1 * mw
            val rowOff = y * width

            for (x in 0 until width) {
                val mxF = (x * invW) * mwMinus
                val mx0 = mxF.toInt().coerceIn(0, mwMinus)
                val mx1 = min(mx0 + 1, mwMinus)
                val fx = mxF - mx0

                val m00 = skyMask[mRow0 + mx0]
                val m10 = skyMask[mRow0 + mx1]
                val m01 = skyMask[mRow1 + mx0]
                val m11 = skyMask[mRow1 + mx1]
                val mTop = m00 + (m10 - m00) * fx
                val mBot = m01 + (m11 - m01) * fx
                val mask = mTop + (mBot - mTop) * fy
                if (mask <= 0.004f) continue

                val idx = rowOff + x
                val c = pixels[idx]
                var r = ((c ushr 16) and 0xFF) * INV_255
                var g = ((c ushr 8) and 0xFF) * INV_255
                var b = (c and 0xFF) * INV_255

                // Column-relative horizon position (0 = zenith top, 1 = actual skyline contour)
                val colHz = smoothColumnHorizon[mx0] +
                    (smoothColumnHorizon[mx1] - smoothColumnHorizon[mx0]) * fx
                val hPos = (yNorm / max(0.14f, colHz)).coerceIn(0f, 1f)

                // Bilinear two-scale luminance references for crisp halo-free cloud sculpting
                val lM00 = lumMed[mRow0 + mx0]
                val lM10 = lumMed[mRow0 + mx1]
                val lM01 = lumMed[mRow1 + mx0]
                val lM11 = lumMed[mRow1 + mx1]
                val medLum = (lM00 + (lM10 - lM00) * fx) * (1f - fy) +
                    (lM01 + (lM11 - lM01) * fx) * fy

                val lL00 = lumMacro[mRow0 + mx0]
                val lL10 = lumMacro[mRow0 + mx1]
                val lL01 = lumMacro[mRow1 + mx0]
                val lL11 = lumMacro[mRow1 + mx1]
                val macroLum = (lL00 + (lL10 - lL00) * fx) * (1f - fy) +
                    (lL01 + (lL11 - lL01) * fx) * fy

                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val detailFine = (lum - medLum).coerceIn(-0.28f, 0.28f)
                val detailVolume = (medLum - macroLum).coerceIn(-0.25f, 0.25f)
                val combinedDetail = detailFine * 0.62f + detailVolume * 0.68f

                val mxCh = max(r, max(g, b))
                val mnCh = min(r, min(g, b))
                val sat = if (mxCh > 0.001f) (mxCh - mnCh) / mxCh else 0f

                // Distinguish clear open sky vs billowing cloud structure
                val blueDelta = b - r
                val clearBlueWeight = smoothstep(0.04f, 0.22f, blueDelta) *
                    (1f - smoothstep(0.76f, 0.96f, lum))
                val isCloud = (1f - clearBlueWeight * 0.85f) *
                    smoothstep(0.28f, 0.64f, lum) *
                    (1f - smoothstep(0.32f, 0.65f, sat))

                // Cloud relief & highlight recovery (tapered strongly near edges to eliminate halos)
                if (cloudAmount > 0.01f) {
                    val edgeSafe = smoothstep(0.22f, 0.78f, mask) * mask
                    val sculptGain = when (mood) {
                        SkyMood.DRAMATIC -> 1.85f
                        SkyMood.DAY_CLOUDS -> 1.45f
                        SkyMood.BLUE_HOUR -> 1.25f
                        SkyMood.GOLDEN_SUNSET, SkyMood.SUNRISE -> 1.20f
                        SkyMood.OFF -> 0f
                    }
                    // Recover blown-out cloud highlights smoothly so flat white skies regain texture
                    val recover = if (lum > 0.68f) {
                        -(lum - 0.68f).pow(1.15f) * 0.56f * cloudAmount * (0.45f + 0.55f * isCloud)
                    } else {
                        0f
                    }
                    val cloudSculpt = combinedDetail * cloudAmount * sculptGain * (0.35f + 0.65f * isCloud)
                    val delta = (cloudSculpt + recover) * edgeSafe
                    r = (r + delta).coerceIn(0f, 1f)
                    g = (g + delta).coerceIn(0f, 1f)
                    b = (b + delta).coerceIn(0f, 1f)
                }

                // Optical per-mood color & tonal grade
                var tr = r
                var tg = g
                var tb = b
                val blendStrength = (intensity * mask).coerceIn(0f, 1f)

                when (mood) {
                    SkyMood.DAY_CLOUDS -> {
                        // Circular-polarizer blue deepening on clear sky while keeping clouds crisp white
                        val skyArea = (1f - isCloud * 0.82f) * (1f - hPos * 0.30f)
                        val luma = 0.2126f * tr + 0.7152f * tg + 0.0722f * tb
                        // Gently pull bright flat skies down into rich azure blue
                        val targetPolarR = softLight(tr, 0.22f)
                        val targetPolarG = softLight(tg, 0.52f)
                        val targetPolarB = softLight(tb, 0.90f)
                        val polarMix = (0.36f + 0.38f * skyArea) * (1f - smoothstep(0.84f, 0.98f, luma) * isCloud)
                        tr = tr + (targetPolarR - tr) * polarMix
                        tg = tg + (targetPolarG - tg) * polarMix
                        tb = tb + (targetPolarB - tb) * polarMix
                        // Clean neutral-white highlight polish on clouds
                        val whiteBoost = 0.06f * isCloud * smoothstep(0.58f, 0.90f, luma)
                        tr += whiteBoost
                        tg += whiteBoost
                        tb += whiteBoost * 1.03f
                        // Crisp chroma boost
                        val m2 = 0.2126f * tr + 0.7152f * tg + 0.0722f * tb
                        val satGain = 1.24f - 0.14f * isCloud
                        tr = m2 + (tr - m2) * satGain
                        tg = m2 + (tg - m2) * satGain
                        tb = m2 + (tb - m2) * (satGain + 0.12f * skyArea)
                    }

                    SkyMood.DRAMATIC -> {
                        // Storm-front cinema: rich slate-indigo zenith, deep moody cloud bases, silver rims
                        val luma = 0.2126f * tr + 0.7152f * tg + 0.0722f * tb
                        val zenith = 1f - smoothstep(0.05f, 0.85f, hPos)
                        // S-curve contrast that darkens mid-clouds while leaving sunlit edges bright
                        val curved = smoothstep(0.06f, 0.96f, luma)
                        val targetLum = luma + (curved - luma) * 0.58f - (0.09f + 0.07f * zenith) * (1f - curved * 0.55f)
                        val lumRatio = (targetLum / max(0.04f, luma)).coerceIn(0.45f, 1.30f)
                        tr *= lumRatio
                        tg *= lumRatio
                        tb *= lumRatio
                        // Cool steel-indigo tint stronger in deeper cloud bellies & upper sky
                        val moodMix = (0.30f + 0.36f * zenith) * (1f - smoothstep(0.76f, 0.96f, luma) * 0.65f)
                        tr = tr + (softLight(tr, 0.25f) - tr) * moodMix
                        tg = tg + (softLight(tg, 0.37f) - tg) * moodMix
                        tb = tb + (softLight(tb, 0.58f) - tb) * moodMix
                    }

                    SkyMood.GOLDEN_SUNSET -> {
                        // Rayleigh sunset anchored to detected skyline:
                        // glowing amber-gold horizon -> apricot-rose mid-sky -> twilight violet zenith
                        val hz = smoothstep(0.38f, 1f, hPos)
                        val mid = (1f - abs(hPos - 0.52f) * 2.1f).coerceIn(0f, 1f)
                        val zenith = 1f - smoothstep(0f, 0.55f, hPos)

                        val tintR = (0.98f * hz + 0.92f * mid + 0.38f * zenith).coerceIn(0f, 1f)
                        val tintG = (0.52f * hz + 0.44f * mid + 0.26f * zenith).coerceIn(0f, 1f)
                        val tintB = (0.18f * hz + 0.46f * mid + 0.58f * zenith).coerceIn(0f, 1f)

                        // Soft-light preserves real 3D cloud texture instead of flattening to orange paint
                        val slR = softLight(tr, tintR)
                        val slG = softLight(tg, tintG)
                        val slB = softLight(tb, tintB)
                        val rimBoost = (0.56f + 0.28f * hz + 0.16f * max(0f, combinedDetail * 2.2f)).coerceIn(0.45f, 0.90f)
                        tr = tr + (slR - tr) * rimBoost
                        tg = tg + (slG - tg) * rimBoost
                        tb = tb + (slB - tb) * rimBoost

                        // Subtle horizon golden glow strictly near the skyline contour
                        val glow = hz * hz * 0.14f * (0.45f + 0.55f * isCloud)
                        tr += glow * 1.15f
                        tg += glow * 0.48f
                        tb -= glow * 0.28f

                        // Rich filmic warmth without clipping red
                        val luma = 0.2126f * tr + 0.7152f * tg + 0.0722f * tb
                        tr = luma + (tr - luma) * 1.22f
                        tg = luma + (tg - luma) * 1.08f
                        tb = luma + (tb - luma) * 1.12f
                    }

                    SkyMood.SUNRISE -> {
                        // Delicate pastel dawn: champagne-peach horizon, blush mid-sky, airy cerulean top
                        val hz = smoothstep(0.42f, 1f, hPos)
                        val mid = (1f - abs(hPos - 0.50f) * 2.1f).coerceIn(0f, 1f)
                        val zenith = 1f - smoothstep(0f, 0.52f, hPos)

                        val tintR = (0.98f * hz + 0.93f * mid + 0.52f * zenith).coerceIn(0f, 1f)
                        val tintG = (0.72f * hz + 0.64f * mid + 0.70f * zenith).coerceIn(0f, 1f)
                        val tintB = (0.54f * hz + 0.78f * mid + 0.95f * zenith).coerceIn(0f, 1f)

                        val slR = softLight(tr, tintR)
                        val slG = softLight(tg, tintG)
                        val slB = softLight(tb, tintB)
                        val mix = 0.56f + 0.22f * hz
                        tr = tr + (slR - tr) * mix
                        tg = tg + (slG - tg) * mix
                        tb = tb + (slB - tb) * mix

                        // Gentle airy morning lift on shadows/midtones
                        val luma = 0.2126f * tr + 0.7152f * tg + 0.0722f * tb
                        val lift = (1f - luma) * 0.075f * (0.4f + 0.6f * hz)
                        tr += lift * 1.12f
                        tg += lift * 0.98f
                        tb += lift * 1.08f
                    }

                    SkyMood.BLUE_HOUR -> {
                        // Velvet cobalt-sapphire twilight sky with soft indigo-violet horizon mist
                        val zenith = 1f - smoothstep(0.02f, 0.72f, hPos)
                        val hz = smoothstep(0.46f, 1f, hPos)

                        val tintR = (0.14f * zenith + 0.34f * hz).coerceIn(0f, 1f)
                        val tintG = (0.24f * zenith + 0.34f * hz).coerceIn(0f, 1f)
                        val tintB = (0.78f * zenith + 0.74f * hz).coerceIn(0f, 1f)

                        // Deepen exposure slightly for authentic twilight mood while keeping cloud edges silky
                        val luma = 0.2126f * tr + 0.7152f * tg + 0.0722f * tb
                        val duskDrop = 0.74f + 0.14f * hz + 0.08f * isCloud
                        tr *= duskDrop
                        tg *= duskDrop * 1.03f
                        tb *= (duskDrop + 0.12f)

                        val slR = softLight(tr, tintR)
                        val slG = softLight(tg, tintG)
                        val slB = softLight(tb, tintB)
                        val mix = (0.58f + 0.22f * zenith) * (1f - smoothstep(0.88f, 0.99f, luma) * 0.45f)
                        tr = tr + (slR - tr) * mix
                        tg = tg + (slG - tg) * mix
                        tb = tb + (slB - tb) * mix
                    }

                    SkyMood.OFF -> Unit
                }

                // Soft chroma knee prevents clipped neon skies at high strengths
                val clampedR = tr.coerceIn(0f, 1f)
                val clampedG = tg.coerceIn(0f, 1f)
                val clampedB = tb.coerceIn(0f, 1f)

                val outR = (r + (clampedR - r) * blendStrength).coerceIn(0f, 1f)
                val outG = (g + (clampedG - g) * blendStrength).coerceIn(0f, 1f)
                val outB = (b + (clampedB - b) * blendStrength).coerceIn(0f, 1f)

                pixels[idx] = Color.argb(
                    Color.alpha(c),
                    (outR * 255f).roundToInt(),
                    (outG * 255f).roundToInt(),
                    (outB * 255f).roundToInt(),
                )
            }
        }
    }

    /** Standard photographic Soft Light blend mode keeping highlights/shadows dimensional. */
    private fun softLight(base: Float, blend: Float): Float {
        val b = base.coerceIn(0f, 1f)
        val s = blend.coerceIn(0f, 1f)
        return (1f - 2f * s) * b * b + 2f * s * b
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val denom = edge1 - edge0
        if (abs(denom) < 1e-5f) return if (x >= edge0) 1f else 0f
        val t = ((x - edge0) / denom).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun smooth1D(src: FloatArray, radius: Int): FloatArray {
        val n = src.size
        val dst = FloatArray(n)
        for (i in 0 until n) {
            var sum = 0f
            var count = 0
            val a = max(0, i - radius)
            val b = min(n - 1, i + radius)
            for (j in a..b) {
                sum += src[j]
                count++
            }
            dst[i] = if (count > 0) sum / count else src[i]
        }
        return dst
    }

    /**
     * Luminance-guided edge-preserving joint bilateral filter.
     * Smooths sky gradients cleanly while snapping tightly to mountain/tree/rooftop silhouettes.
     */
    private fun guidedMaskRefine(
        mask: FloatArray,
        guideLum: FloatArray,
        w: Int,
        h: Int,
        radius: Int,
        sigmaLum: Float,
        passes: Int,
    ): FloatArray {
        var src = mask
        var dst = FloatArray(mask.size)
        val invTwoSigmaSq = 1f / (2f * sigmaLum * sigmaLum)

        repeat(passes) {
            // Separable luminance-guided horizontal pass
            val tmp = FloatArray(src.size)
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    val centerIdx = row + x
                    val cLum = guideLum[centerIdx]
                    var wSum = 0f
                    var mSum = 0f
                    val x0 = max(0, x - radius)
                    val x1 = min(w - 1, x + radius)
                    for (nx in x0..x1) {
                        val nIdx = row + nx
                        val dl = guideLum[nIdx] - cLum
                        val weight = exp(-dl * dl * invTwoSigmaSq)
                        wSum += weight
                        mSum += src[nIdx] * weight
                    }
                    tmp[centerIdx] = if (wSum > 1e-5f) mSum / wSum else src[centerIdx]
                }
            }
            // Separable luminance-guided vertical pass
            for (y in 0 until h) {
                val row = y * w
                val y0 = max(0, y - radius)
                val y1 = min(h - 1, y + radius)
                for (x in 0 until w) {
                    val centerIdx = row + x
                    val cLum = guideLum[centerIdx]
                    var wSum = 0f
                    var mSum = 0f
                    for (ny in y0..y1) {
                        val nIdx = ny * w + x
                        val dl = guideLum[nIdx] - cLum
                        val weight = exp(-dl * dl * invTwoSigmaSq)
                        wSum += weight
                        mSum += tmp[nIdx] * weight
                    }
                    dst[centerIdx] = if (wSum > 1e-5f) mSum / wSum else tmp[centerIdx]
                }
            }
            val swap = src
            src = dst
            dst = swap
        }
        return src
    }

    private fun boxBlur2Pass(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val tmp = FloatArray(src.size)
        val dst = src.copyOf()
        val diam = radius * 2 + 1
        repeat(2) {
            for (y in 0 until h) {
                val row = y * w
                var sum = 0f
                for (dx in -radius..radius) {
                    sum += dst[row + dx.coerceIn(0, w - 1)]
                }
                for (x in 0 until w) {
                    tmp[row + x] = sum / diam
                    val outIdx = (x - radius).coerceIn(0, w - 1)
                    val inIdx = (x + radius + 1).coerceIn(0, w - 1)
                    sum += dst[row + inIdx] - dst[row + outIdx]
                }
            }
            for (x in 0 until w) {
                var sum = 0f
                for (dy in -radius..radius) {
                    sum += tmp[dy.coerceIn(0, h - 1) * w + x]
                }
                for (y in 0 until h) {
                    dst[y * w + x] = sum / diam
                    val outIdx = (y - radius).coerceIn(0, h - 1)
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1)
                    sum += tmp[inIdx * w + x] - tmp[outIdx * w + x]
                }
            }
        }
        return dst
    }
}
