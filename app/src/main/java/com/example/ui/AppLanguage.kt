package com.example.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

enum class AppLanguage(val code: String, val shortLabel: String) {
    PL("pl", "PL"),
    EN("en", "EN"),
    ;

    companion object {
        fun fromCode(code: String?): AppLanguage? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

/**
 * Lightweight, instant-recomposing in-app language store (PL / EN) persisted via SharedPreferences.
 */
object AppStrings {
    private const val PREFS_NAME = "photoenhancer_language_prefs"
    private const val KEY_LANGUAGE = "app_language"

    var language by mutableStateOf(defaultLanguage())
        private set

    private var appContext: Context? = null

    private fun defaultLanguage(): AppLanguage =
        if (Locale.getDefault().language.equals("pl", ignoreCase = true)) {
            AppLanguage.PL
        } else {
            AppLanguage.EN
        }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val saved = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, null)
        language = AppLanguage.fromCode(saved) ?: defaultLanguage()
    }

    fun selectLanguage(next: AppLanguage) {
        language = next
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_LANGUAGE, next.code)
            ?.apply()
    }

    val isPolish: Boolean
        get() = language == AppLanguage.PL
}

/** Returns Polish or English copy based on the currently selected [AppStrings.language]. */
fun tr(en: String, pl: String): String =
    if (AppStrings.language == AppLanguage.PL) pl else en

@Composable
fun LanguageTogglePill(
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val current = AppStrings.language

    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF141210).copy(alpha = 0.84f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier
            .height(48.dp)
            .testTag("language_toggle_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppLanguage.entries.forEach { lang ->
                val selected = lang == current
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) MaterialTheme.colorScheme.tertiary else Color.Transparent
                        )
                        .clickable(
                            role = Role.Tab,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    AppStrings.selectLanguage(lang)
                                }
                            },
                        )
                        .padding(horizontal = 12.dp)
                        .testTag("lang_option_${lang.code}"),
                ) {
                    Text(
                        text = lang.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color(0xFF14110C) else Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

fun com.example.data.ScenePreset.localizedLabel(): String = when (this) {
    com.example.data.ScenePreset.AUTO -> tr("Auto", "Auto")
    com.example.data.ScenePreset.DSLR -> "DSLR"
    com.example.data.ScenePreset.DAYLIGHT -> tr("Daylight", "Dzień")
    com.example.data.ScenePreset.NIGHT -> tr("Night", "Noc")
    com.example.data.ScenePreset.PORTRAIT -> tr("Portrait", "Portret")
    com.example.data.ScenePreset.LANDSCAPE -> tr("Landscape", "Krajobraz")
    com.example.data.ScenePreset.FOOD -> tr("Food", "Jedzenie")
}

fun com.example.data.SkyMood.localizedShortLabel(): String = when (this) {
    com.example.data.SkyMood.OFF -> tr("Off", "Wył.")
    com.example.data.SkyMood.DAY_CLOUDS -> tr("Day", "Dzień")
    com.example.data.SkyMood.DRAMATIC -> tr("Drama", "Dramat")
    com.example.data.SkyMood.GOLDEN_SUNSET -> tr("Sunset", "Zachód")
    com.example.data.SkyMood.SUNRISE -> tr("Sunrise", "Wschód")
    com.example.data.SkyMood.BLUE_HOUR -> tr("Evening", "Wieczór")
}

fun com.example.data.SkyParam.localizedShortLabel(): String = when (this) {
    com.example.data.SkyParam.INTENSITY -> tr("Str", "Moc")
    com.example.data.SkyParam.CLOUDS -> tr("Cld", "Chm.")
    com.example.data.SkyParam.HORIZON -> tr("Hrz", "Hory.")
}

fun com.example.data.PortraitStyle.localizedLabel(): String = when (this) {
    com.example.data.PortraitStyle.NATURAL -> tr("Natural", "Naturalny")
    com.example.data.PortraitStyle.DRAMATIC -> tr("Dramatic", "Dramatyczny")
    com.example.data.PortraitStyle.EDITORIAL_BW -> tr("Editorial B&W", "Edytorial C&B")
}

fun com.example.data.HslChannel.localizedFullLabel(): String = when (this) {
    com.example.data.HslChannel.RED -> tr("Red", "Czerwony")
    com.example.data.HslChannel.ORANGE -> tr("Orange", "Pomarańczowy")
    com.example.data.HslChannel.YELLOW -> tr("Yellow", "Żółty")
    com.example.data.HslChannel.GREEN -> tr("Green", "Zielony")
    com.example.data.HslChannel.CYAN -> tr("Cyan", "Cyjan")
    com.example.data.HslChannel.BLUE -> tr("Blue", "Niebieski")
    com.example.data.HslChannel.PURPLE -> tr("Purple", "Fioletowy")
    com.example.data.HslChannel.MAGENTA -> tr("Magenta", "Magenta")
}

fun com.example.data.HslComponent.localizedLabel(): String = when (this) {
    com.example.data.HslComponent.HUE -> tr("Hue", "Odcień")
    com.example.data.HslComponent.SATURATION -> tr("Sat", "Nas.")
    com.example.data.HslComponent.LUMINANCE -> tr("Lum", "Jas.")
}

fun com.example.data.FilmLook.localizedLabel(): String = when (this) {
    com.example.data.FilmLook.NONE -> tr("None", "Brak")
    com.example.data.FilmLook.WARM_PORTRAIT -> tr("Warm Film", "Ciepły film")
    com.example.data.FilmLook.EDITORIAL -> tr("Editorial", "Edytorial")
    com.example.data.FilmLook.GOLDEN_HOUR -> tr("Golden", "Złota godzina")
    com.example.data.FilmLook.CHROMA_64 -> "Chroma 64"
    com.example.data.FilmLook.NIGHT_NEON_800 -> "Night Neon 800"
    com.example.data.FilmLook.TEAL_GOLD -> tr("Cinema", "Kino")
    com.example.data.FilmLook.VIVID_SLIDE -> tr("Vivid Slide", "Żywy slajd")
    com.example.data.FilmLook.MONO_RANGE -> "Mono"
    com.example.data.FilmLook.SILVER_NOIR -> "Noir"
    com.example.data.FilmLook.CLASSIC_400 -> "Classic 400"
    com.example.data.FilmLook.PLATINUM -> tr("Platinum", "Platyna")
    com.example.data.FilmLook.SELENIUM -> tr("Selenium", "Selen")
}

fun com.example.data.GoboPattern.localizedShortLabel(): String = tr(labelEn, labelPl)

fun com.example.data.GoboTone.localizedShortLabel(): String = tr(labelEn, labelPl)

fun com.example.data.GoboParam.localizedShortLabel(): String = tr(labelEn, labelPl)

fun com.example.data.GoboScope.localizedShortLabel(): String = tr(labelEn, labelPl)


