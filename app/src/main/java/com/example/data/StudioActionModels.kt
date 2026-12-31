package com.example.data

import android.content.Context
import com.example.EnhanceMode
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

/**
 * Photoshop-style reusable Action / Custom Preset recipe storing a complete, portable
 * non-destructive editing stack (excludes image-specific geometry & blemish coordinates).
 */
data class StudioAction(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val enhanceMode: EnhanceMode = EnhanceMode.FAST_DSP,
    val scenePreset: ScenePreset = ScenePreset.AUTO,
    val portraitStyle: PortraitStyle = PortraitStyle.NATURAL,
    val effectStrength: Float = 0.72f,
    val skinSmoothLevel: Float = 0.15f,
    val portraitLensMm: Float = 24f,
    val portraitBokehLevel: Float = 0f,
    val portraitEyePolishLevel: Float = 0f,
    val dodgeBurnLevel: Float = 0f,
    val deShineLevel: Float = 0f,
    val lipsTeethLevel: Float = 0f,
    val isNeuralHdrAuto: Boolean = true,
    val neuralHdrLevel: Float = 0.55f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val saturation: Float = 0f,
    val sharpness: Float = 0f,
    val exposure: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val blacks: Float = 0f,
    val clarity: Float = 0f,
    val vignette: Float = 0f,
    val filmGrain: Float = 0f,
    val halation: Float = 0f,
    val filmLook: FilmLook = FilmLook.NONE,
    val filmLookOpacity: Float = 1f,
    val subjectRelight: Float = 0f,
    val dehaze: Float = 0f,
    val hslMixer: HslMixerState = HslMixerState(),
    val colorGrading: ColorGradingState = ColorGradingState(),
    val toneCurve: ToneCurveState = ToneCurveState(),
) {
    /**
     * Generates a human-readable Photoshop-Actions-style ordered step chain.
     */
    fun stepSummaries(): List<String> {
        val steps = ArrayList<String>(10)
        if (enhanceMode == EnhanceMode.NEURAL_AI) {
            steps.add(if (isNeuralHdrAuto) "Neural AI • Auto HDR" else "Neural AI • HDR ${(neuralHdrLevel * 100).toInt()}%")
        } else if (scenePreset != ScenePreset.AUTO) {
            steps.add(scenePreset.label)
        } else {
            steps.add("Auto Enhance")
        }
        if (portraitStyle != PortraitStyle.NATURAL) steps.add("Portrait: ${portraitStyle.label}")
        if (abs(exposure) > 0.02f || abs(brightness) > 0.02f || abs(contrast) > 0.02f ||
            abs(highlights) > 0.02f || abs(shadows) > 0.02f || abs(blacks) > 0.02f
        ) {
            steps.add("Light Balance")
        }
        if (abs(temperature) > 0.02f || abs(tint) > 0.02f) steps.add("White Balance")
        if (abs(saturation) > 0.02f) steps.add("Saturation")
        if (toneCurve.isModified) steps.add("Curve (${toneCurve.activeChannelsLabel()})")
        if (hslMixer.isModified) steps.add("HSL Mixer")
        if (colorGrading.isModified) steps.add("Color Grading")
        if (dehaze > 0.02f) steps.add("Dehaze")
        if (abs(clarity) > 0.02f || abs(sharpness) > 0.02f) steps.add("Detail")
        if (abs(subjectRelight) > 0.02f) steps.add("Relight")
        if (filmLook != FilmLook.NONE && filmLookOpacity > 0.01f) {
            steps.add("${filmLook.label} ${(filmLookOpacity * 100).toInt()}%")
        }
        if (halation > 0.02f) steps.add("Halation")
        if (filmGrain > 0.02f) steps.add("Grain")
        if (abs(vignette) > 0.02f) steps.add("Vignette")
        return steps
    }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("format", FORMAT_ID)
        put("version", FORMAT_VERSION)
        put("id", id)
        put("name", name)
        put("createdAtMs", createdAtMs)
        put("enhanceMode", enhanceMode.name)
        put("scenePreset", scenePreset.name)
        put("portraitStyle", portraitStyle.name)
        put("effectStrength", effectStrength.toDouble())
        put("skinSmoothLevel", skinSmoothLevel.toDouble())
        put("portraitLensMm", portraitLensMm.toDouble())
        put("portraitBokehLevel", portraitBokehLevel.toDouble())
        put("portraitEyePolishLevel", portraitEyePolishLevel.toDouble())
        put("dodgeBurnLevel", dodgeBurnLevel.toDouble())
        put("deShineLevel", deShineLevel.toDouble())
        put("lipsTeethLevel", lipsTeethLevel.toDouble())
        put("isNeuralHdrAuto", isNeuralHdrAuto)
        put("neuralHdrLevel", neuralHdrLevel.toDouble())
        put("temperature", temperature.toDouble())
        put("tint", tint.toDouble())
        put("saturation", saturation.toDouble())
        put("sharpness", sharpness.toDouble())
        put("exposure", exposure.toDouble())
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("highlights", highlights.toDouble())
        put("shadows", shadows.toDouble())
        put("blacks", blacks.toDouble())
        put("clarity", clarity.toDouble())
        put("vignette", vignette.toDouble())
        put("filmGrain", filmGrain.toDouble())
        put("halation", halation.toDouble())
        put("filmLook", filmLook.name)
        put("filmLookOpacity", filmLookOpacity.toDouble())
        put("subjectRelight", subjectRelight.toDouble())
        put("dehaze", dehaze.toDouble())
        put("hslMixer", hslMixer.serialize())
        put("colorGrading", colorGrading.serialize())
        put("toneCurve", toneCurve.serialize())
    }

    fun toJsonString(): String = toJsonObject().toString(2)

    companion object {
        private const val FORMAT_ID = "photoenhancer_action"
        private const val FORMAT_VERSION = 1

        fun fromJsonObject(obj: JSONObject, generateNewId: Boolean = false): StudioAction? {
            val rawName = obj.optString("name", "").trim()
            if (rawName.isEmpty()) return null
            val enhanceMode = runCatching {
                EnhanceMode.valueOf(obj.optString("enhanceMode", EnhanceMode.FAST_DSP.name))
            }.getOrDefault(EnhanceMode.FAST_DSP)
            val scenePreset = runCatching {
                ScenePreset.valueOf(obj.optString("scenePreset", ScenePreset.AUTO.name))
            }.getOrDefault(ScenePreset.AUTO)
            val portraitStyle = runCatching {
                PortraitStyle.valueOf(obj.optString("portraitStyle", PortraitStyle.NATURAL.name))
            }.getOrDefault(PortraitStyle.NATURAL)
            val filmLook = runCatching {
                FilmLook.valueOf(obj.optString("filmLook", FilmLook.NONE.name))
            }.getOrDefault(FilmLook.NONE)

            return StudioAction(
                id = if (generateNewId) UUID.randomUUID().toString()
                else obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = rawName.take(40),
                createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                enhanceMode = enhanceMode,
                scenePreset = scenePreset,
                portraitStyle = portraitStyle,
                effectStrength = obj.optDouble("effectStrength", 0.72).toFloat().coerceIn(0f, 1f),
                skinSmoothLevel = obj.optDouble("skinSmoothLevel", 0.15).toFloat().coerceIn(0f, 1f),
                portraitLensMm = obj.optDouble("portraitLensMm", 24.0).toFloat().coerceIn(24f, 85f),
                portraitBokehLevel = obj.optDouble("portraitBokehLevel", 0.0).toFloat().coerceIn(0f, 1f),
                portraitEyePolishLevel = obj.optDouble("portraitEyePolishLevel", 0.0).toFloat().coerceIn(0f, 1f),
                dodgeBurnLevel = obj.optDouble("dodgeBurnLevel", 0.0).toFloat().coerceIn(0f, 1f),
                deShineLevel = obj.optDouble("deShineLevel", 0.0).toFloat().coerceIn(0f, 1f),
                lipsTeethLevel = obj.optDouble("lipsTeethLevel", 0.0).toFloat().coerceIn(0f, 1f),
                isNeuralHdrAuto = obj.optBoolean("isNeuralHdrAuto", true),
                neuralHdrLevel = obj.optDouble("neuralHdrLevel", 0.55).toFloat().coerceIn(0f, 1f),
                temperature = obj.optDouble("temperature", 0.0).toFloat().coerceIn(-1f, 1f),
                tint = obj.optDouble("tint", 0.0).toFloat().coerceIn(-1f, 1f),
                saturation = obj.optDouble("saturation", 0.0).toFloat().coerceIn(-1f, 1f),
                sharpness = obj.optDouble("sharpness", 0.0).toFloat().coerceIn(-1f, 1f),
                exposure = obj.optDouble("exposure", 0.0).toFloat().coerceIn(-1f, 1f),
                brightness = obj.optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
                contrast = obj.optDouble("contrast", 0.0).toFloat().coerceIn(-1f, 1f),
                highlights = obj.optDouble("highlights", 0.0).toFloat().coerceIn(-1f, 1f),
                shadows = obj.optDouble("shadows", 0.0).toFloat().coerceIn(-1f, 1f),
                blacks = obj.optDouble("blacks", 0.0).toFloat().coerceIn(-1f, 1f),
                clarity = obj.optDouble("clarity", 0.0).toFloat().coerceIn(-1f, 1f),
                vignette = obj.optDouble("vignette", 0.0).toFloat().coerceIn(-1f, 1f),
                filmGrain = obj.optDouble("filmGrain", 0.0).toFloat().coerceIn(0f, 1f),
                halation = obj.optDouble("halation", 0.0).toFloat().coerceIn(0f, 1f),
                filmLook = filmLook,
                filmLookOpacity = obj.optDouble("filmLookOpacity", 1.0).toFloat().coerceIn(0f, 1f),
                subjectRelight = obj.optDouble("subjectRelight", 0.0).toFloat().coerceIn(-1f, 1f),
                dehaze = obj.optDouble("dehaze", 0.0).toFloat().coerceIn(0f, 1f),
                hslMixer = HslMixerState.deserialize(obj.optString("hslMixer", null)),
                colorGrading = ColorGradingState.deserialize(obj.optString("colorGrading", null)),
                toneCurve = ToneCurveState.deserialize(obj.optString("toneCurve", null)),
            )
        }

        fun fromJsonString(raw: String, generateNewId: Boolean = true): StudioAction? {
            return runCatching {
                val trimmed = raw.trim()
                if (!trimmed.startsWith("{")) return null
                val obj = JSONObject(trimmed)
                val fmt = obj.optString("format", "")
                if (fmt.isNotEmpty() && fmt != FORMAT_ID) return null
                fromJsonObject(obj, generateNewId = generateNewId)
            }.getOrNull()
        }
    }
}

/**
 * 100% offline local persistence for custom user Actions / Presets.
 */
class StudioActionRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<StudioAction> {
        val raw = prefs.getString(KEY_ACTIONS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<StudioAction>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                StudioAction.fromJsonObject(obj)?.let { result.add(it) }
            }
            result.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun saveAll(actions: List<StudioAction>) {
        val array = JSONArray()
        actions.forEach { array.put(it.toJsonObject()) }
        prefs.edit().putString(KEY_ACTIONS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "studio_actions_prefs"
        private const val KEY_ACTIONS = "saved_actions_json"
    }
}
