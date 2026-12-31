package com.example.ui

import android.graphics.ColorMatrix
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.pow

/**
 * Snapshot of the 9 global point-wise light & color parameters that can be previewed
 * instantaneously on the GPU during slider scrubbing (Snapseed-style zero-latency preview).
 */
@Immutable
data class LiveLightColorState(
    val exposure: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val blacks: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val saturation: Float = 0f,
) {
    fun deltaFrom(baked: LiveLightColorState): LiveLightColorState = LiveLightColorState(
        exposure = (exposure - baked.exposure).coerceIn(-1f, 1f),
        brightness = (brightness - baked.brightness).coerceIn(-1f, 1f),
        contrast = (contrast - baked.contrast).coerceIn(-1f, 1f),
        highlights = (highlights - baked.highlights).coerceIn(-1f, 1f),
        shadows = (shadows - baked.shadows).coerceIn(-1f, 1f),
        blacks = (blacks - baked.blacks).coerceIn(-1f, 1f),
        temperature = (temperature - baked.temperature).coerceIn(-1f, 1f),
        tint = (tint - baked.tint).coerceIn(-1f, 1f),
        saturation = (saturation - baked.saturation).coerceIn(-1f, 1f),
    )

    val isNearlyZero: Boolean
        get() = abs(exposure) < 0.005f &&
            abs(brightness) < 0.005f &&
            abs(contrast) < 0.005f &&
            abs(highlights) < 0.005f &&
            abs(shadows) < 0.005f &&
            abs(blacks) < 0.005f &&
            abs(temperature) < 0.005f &&
            abs(tint) < 0.005f &&
            abs(saturation) < 0.005f

    val hasZoneToneDelta: Boolean
        get() = abs(highlights) >= 0.005f ||
            abs(shadows) >= 0.005f ||
            abs(blacks) >= 0.005f

    val hasMatrixColorDelta: Boolean
        get() = abs(exposure) >= 0.005f ||
            abs(brightness) >= 0.005f ||
            abs(contrast) >= 0.005f ||
            abs(temperature) >= 0.005f ||
            abs(tint) >= 0.005f ||
            abs(saturation) >= 0.005f

    companion object {
        val ZERO = LiveLightColorState()

        fun supportsFullAgslShader(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }
}

private const val LIVE_LIGHT_COLOR_AGSL_SHADER = """
uniform shader image;
uniform float uExp;
uniform float uBri;
uniform float uCon;
uniform float uHigh;
uniform float uShad;
uniform float uBlk;
uniform float uWbR;
uniform float uWbG;
uniform float uWbB;
uniform float uSat;

half4 main(float2 coord) {
    half4 src = image.eval(coord);
    float a = float(src.a);
    if (a <= 0.0001) {
        return src;
    }
    float3 rgb = clamp(float3(src.rgb) / a, 0.0, 1.0);

    // 1. Tone mapping matching LocalPhotoEnhancer Tone LUT
    float origY = dot(rgb, float3(0.299, 0.587, 0.114));
    float targetY = origY;

    if (abs(uExp) > 0.002) {
        float evGain = exp2(uExp * 2.0);
        float gained = origY * evGain;
        float mapped = (uExp > 0.0) ? (gained / (1.0 + 0.30 * uExp * gained)) : gained;
        targetY = clamp(mapped, 0.0, 1.35);
    }

    if (abs(uBri) > 0.002) {
        float briGamma = exp2(-uBri * 0.9);
        targetY = pow(max(targetY, 0.0001), briGamma);
    }

    if (abs(uCon) > 0.002) {
        float n = clamp(targetY, 0.0, 1.0);
        if (uCon >= 0.0) {
            float s1 = n * n * (3.0 - 2.0 * n);
            float s2 = s1 * s1 * (3.0 - 2.0 * s1);
            targetY = (uCon <= 0.65)
                ? mix(n, s1, uCon / 0.65)
                : mix(s1, s2, (uCon - 0.65) / 0.35);
        } else {
            float t = (-uCon) * 0.52;
            targetY = mix(n, 0.5, t);
        }
    }

    float yN = clamp(targetY, 0.0, 1.0);
    if (abs(uHigh) > 0.002 && yN > 0.45) {
        float w = pow(max((yN - 0.45) / 0.55, 0.0001), 1.4);
        targetY += uHigh * (58.0 / 255.0) * w;
    }
    if (abs(uShad) > 0.002 && yN < 0.58) {
        float w = pow(max((0.58 - yN) / 0.58, 0.0001), 1.3);
        float toeGuard = (uShad > 0.0) ? clamp(yN / 0.12, 0.25, 1.0) : 1.0;
        targetY += uShad * (54.0 / 255.0) * w * toeGuard;
    }
    if (abs(uBlk) > 0.002 && yN < 0.34) {
        float w = pow(max((0.34 - yN) / 0.34, 0.0001), 1.6);
        targetY += uBlk * (44.0 / 255.0) * w;
    }

    targetY = clamp(targetY, 0.0, 1.0);
    if (origY > (1.5 / 255.0)) {
        float ratio = clamp(targetY / origY, 0.18, 4.0);
        rgb = clamp(rgb * ratio, 0.0, 1.0);
    } else if (targetY > origY) {
        rgb = clamp(rgb + float3(targetY - origY), 0.0, 1.0);
    }

    // 2. Luma-preserving White Balance (Temperature + Tint)
    if (abs(uWbR - 1.0) > 0.001 || abs(uWbG - 1.0) > 0.001 || abs(uWbB - 1.0) > 0.001) {
        float preWbY = dot(rgb, float3(0.299, 0.587, 0.114));
        rgb *= float3(uWbR, uWbG, uWbB);
        float postWbY = dot(rgb, float3(0.299, 0.587, 0.114));
        if (postWbY > 0.004 && preWbY > 0.004) {
            float lumaNorm = 0.35 + 0.65 * (preWbY / postWbY);
            rgb *= lumaNorm;
        }
        rgb = clamp(rgb, 0.0, 1.0);
    }

    // 3. Saturation / Vibrance
    if (abs(uSat) > 0.002) {
        float luma = dot(rgb, float3(0.299, 0.587, 0.114));
        float satScale;
        if (uSat > 0.0) {
            float maxC = max(rgb.r, max(rgb.g, rgb.b));
            float minC = min(rgb.r, min(rgb.g, rgb.b));
            float curSat = (maxC > 0.004) ? (maxC - minC) / maxC : 0.0;
            float shadowDamp = (luma < 0.125) ? clamp(luma / 0.125, 0.30, 1.0) : 1.0;
            satScale = 1.0 + uSat * 0.72 * (1.0 - curSat * 0.60) * shadowDamp;
        } else {
            satScale = 1.0 + uSat * 0.85;
        }
        rgb = clamp(float3(luma) + (rgb - float3(luma)) * satScale, 0.0, 1.0);
    }

    return half4(half3(rgb * a), half(a));
}
"""

private fun liveTempRGain(temp: Float): Float =
    if (temp >= 0f) 1f + temp * 0.16f else 1f + temp * 0.14f

private fun liveTempGGain(temp: Float): Float =
    if (temp >= 0f) 1f + temp * 0.03f else 1f - temp * 0.02f

private fun liveTempBGain(temp: Float): Float = 1f - temp * 0.17f

private fun liveTintRGain(tint: Float): Float = 1f + tint * 0.11f

private fun liveTintGGain(tint: Float): Float = 1f - tint * 0.16f

private fun liveTintBGain(tint: Float): Float = 1f + tint * 0.11f

/**
 * Applies zero-latency GPU RenderEffect (API 33+ AGSL RuntimeShader) for live light/color
 * scrubbing directly inside RenderNode without allocating bitmaps or running CPU loops.
 */
@Composable
fun Modifier.liveGpuLightColorShader(
    delta: LiveLightColorState,
    enabled: Boolean,
): Modifier {
    if (!enabled || delta.isNearlyZero || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }
    val shader = remember { RuntimeShader(LIVE_LIGHT_COLOR_AGSL_SHADER) }
    val composeEffect = remember(shader, delta) {
        shader.setFloatUniform("uExp", delta.exposure)
        shader.setFloatUniform("uBri", delta.brightness)
        shader.setFloatUniform("uCon", delta.contrast)
        shader.setFloatUniform("uHigh", delta.highlights)
        shader.setFloatUniform("uShad", delta.shadows)
        shader.setFloatUniform("uBlk", delta.blacks)
        shader.setFloatUniform("uWbR", liveTempRGain(delta.temperature) * liveTintRGain(delta.tint))
        shader.setFloatUniform("uWbG", liveTempGGain(delta.temperature) * liveTintGGain(delta.tint))
        shader.setFloatUniform("uWbB", liveTempBGain(delta.temperature) * liveTintBGain(delta.tint))
        shader.setFloatUniform("uSat", delta.saturation)
        RenderEffect.createRuntimeShaderEffect(shader, "image").asComposeRenderEffect()
    }
    return this.graphicsLayer {
        renderEffect = composeEffect
    }
}

/**
 * GPU ColorMatrix fallback for Android 7–12 (API 24–32) delivering instantaneous preview
 * for Exposure, Brightness, Contrast, Temperature, Tint, and Saturation.
 */
@Composable
fun rememberLiveGpuFallbackColorFilter(
    delta: LiveLightColorState,
    enabled: Boolean,
): ColorFilter? {
    if (!enabled || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || !delta.hasMatrixColorDelta) {
        return null
    }
    return remember(delta) {
        val cm = ColorMatrix()

        // 1. Saturation
        if (abs(delta.saturation) >= 0.005f) {
            val satFactor = (1f + delta.saturation * 0.78f).coerceIn(0f, 2f)
            val satMatrix = ColorMatrix().apply { setSaturation(satFactor) }
            cm.postConcat(satMatrix)
        }

        // 2. White balance (Temperature + Tint)
        val rWb = liveTempRGain(delta.temperature) * liveTintRGain(delta.tint)
        val gWb = liveTempGGain(delta.temperature) * liveTintGGain(delta.tint)
        val bWb = liveTempBGain(delta.temperature) * liveTintBGain(delta.tint)

        // 3. Exposure + Contrast + Brightness combined into scale + offset
        val expGain = if (abs(delta.exposure) >= 0.005f) 2f.pow(delta.exposure * 1.45f) else 1f
        val conScale = if (abs(delta.contrast) >= 0.005f) {
            if (delta.contrast >= 0f) 1f + delta.contrast * 0.65f else (1f + delta.contrast * 0.45f).coerceAtLeast(0.45f)
        } else {
            1f
        }
        val briOffset = delta.brightness * 48f
        val conOffset = (1f - conScale) * 127.5f

        val finalR = (rWb * expGain * conScale).coerceIn(0.2f, 3.2f)
        val finalG = (gWb * expGain * conScale).coerceIn(0.2f, 3.2f)
        val finalB = (bWb * expGain * conScale).coerceIn(0.2f, 3.2f)
        val offset = conOffset + briOffset

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                finalR, 0f, 0f, 0f, offset,
                0f, finalG, 0f, 0f, offset,
                0f, 0f, finalB, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        cm.postConcat(toneMatrix)

        val composeMatrix = androidx.compose.ui.graphics.ColorMatrix(cm.array)
        ColorFilter.colorMatrix(composeMatrix)
    }
}
