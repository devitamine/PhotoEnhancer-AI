package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private enum class HelpCategory(val label: String, val labelPl: String) {
    ALL("All", "Wszystkie"),
    ENGINES("AI Engines", "Silniki AI"),
    SCENES("Scenes", "Sceny"),
    PORTRAIT("Portrait", "Portret"),
    LIGHT_COLOR("Light & Color", "Światło i kolor"),
    DETAIL_TOOLS("Detail & Tools", "Detale i narzędzia"),
}

private data class HelpItem(
    val category: HelpCategory,
    val title: String,
    val badge: String,
    val icon: ImageVector,
    val accentIsWarm: Boolean,
    val whatItDoes: String,
    val benefit: String,
)

private val HELP_ITEMS = listOf(
    // Engines & Core Workflow
    HelpItem(
        category = HelpCategory.ENGINES,
        title = "Fast vs Neural AI",
        badge = "Bottom Bar → Scene",
        icon = Icons.Rounded.Memory,
        accentIsWarm = true,
        whatItDoes = "Fast runs instantaneously using classical DSP filters. Neural AI executes on-device LiteRT neural networks (Real-ESRGAN x4 + Zero-DCE HDR + depth maps). Switch modes in the Scene drawer on the bottom bar.",
        benefit = "Neural AI recovers fine textures, cleans low-light noise, and balances HDR while keeping a natural photographic look.",
    ),
    HelpItem(
        category = HelpCategory.ENGINES,
        title = "Enhance Button ✨",
        badge = "Bottom Bar",
        icon = Icons.Rounded.AutoAwesome,
        accentIsWarm = false,
        whatItDoes = "Analyzes exposure, faces, sky, and food, then runs the selected enhancement pipeline (Fast or Neural AI). After saving, you can always re-run AI from the ⋯ menu.",
        benefit = "One tap delivers balanced exposure, contrast, and sharpness tuned to the scene.",
    ),
    HelpItem(
        category = HelpCategory.ENGINES,
        title = "Before / After & Split View",
        badge = "Gesture + Top Button",
        icon = Icons.Rounded.TouchApp,
        accentIsWarm = false,
        whatItDoes = "Press and hold anywhere on the photo to inspect the original. Tap the Split button in the top-left corner to enable a draggable vertical Before / After divider.",
        benefit = "Compare edits live before saving so results always stay authentic.",
    ),

    // Scene Presets
    HelpItem(
        category = HelpCategory.SCENES,
        title = "Auto",
        badge = "Scene • Default",
        icon = Icons.Rounded.CenterFocusStrong,
        accentIsWarm = false,
        whatItDoes = "Automatically detects the photo type (Portrait, Night, Landscape, Food, Daylight) and selects the best processing profile.",
        benefit = "No guesswork needed — the engine picks the optimal tone curve and balance automatically.",
    ),
    HelpItem(
        category = HelpCategory.SCENES,
        title = "DSLR",
        badge = "Scene • Optics",
        icon = Icons.Rounded.PhotoCamera,
        accentIsWarm = true,
        whatItDoes = "Applies smooth full-frame tonal roll-off, gentle highlight control, and organic micro-contrast without harsh digital oversharpening.",
        benefit = "Gives smartphone shots the depth and rendering feel of a fast prime lens.",
    ),
    HelpItem(
        category = HelpCategory.SCENES,
        title = "Daylight",
        badge = "Scene • Outdoor Light",
        icon = Icons.Rounded.WbSunny,
        accentIsWarm = false,
        whatItDoes = "Balances white point under harsh sun, protects bright highlights from clipping, and organizes overall contrast.",
        benefit = "Clean, crisp colors without washed-out shadows or blown-out skies.",
    ),
    HelpItem(
        category = HelpCategory.SCENES,
        title = "Night",
        badge = "Scene • Low Light",
        icon = Icons.Rounded.NightsStay,
        accentIsWarm = true,
        whatItDoes = "Suppresses digital chroma noise, lifts shadow detail (via Zero-DCE in Neural mode), and keeps deep clean blacks.",
        benefit = "Clear, atmospheric night shots free from gray haze and color speckle.",
    ),
    HelpItem(
        category = HelpCategory.SCENES,
        title = "Portrait",
        badge = "Scene • People",
        icon = Icons.Rounded.Face,
        accentIsWarm = true,
        whatItDoes = "Detects faces, protects natural skin tones from oversharpening, and unlocks the full Portrait toolset inside Tune.",
        benefit = "Healthy skin, crisp eyes, and direct access to lens correction, bokeh, and portrait styles.",
    ),
    HelpItem(
        category = HelpCategory.SCENES,
        title = "Landscape",
        badge = "Scene • Scenery",
        icon = Icons.Rounded.Landscape,
        accentIsWarm = false,
        whatItDoes = "Deepens skies and foliage greens while bringing out texture in clouds, rocks, and architecture.",
        benefit = "More depth, clearer distant detail, and more dramatic skies.",
    ),
    HelpItem(
        category = HelpCategory.SCENES,
        title = "Food",
        badge = "Scene • Culinary",
        icon = Icons.Rounded.Restaurant,
        accentIsWarm = true,
        whatItDoes = "Warms appetizing hues, boosts color richness, and sharpens foreground textures.",
        benefit = "Dishes look fresh, crisp, and vibrant — ready to post.",
    ),

    // Portrait Tools
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "Portrait Style",
        badge = "Tune → Portrait → Style",
        icon = Icons.Rounded.Portrait,
        accentIsWarm = true,
        whatItDoes = "3 face-processing styles: Natural (clean, faithful look), Dramatic (bold micro-contrast and character), and Editorial B&W (classic high-contrast monochrome).",
        benefit = "Shift a portrait's mood from subtle everyday retouching to magazine-cover style in one tap.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "Skin Smoothing",
        badge = "Tune → Portrait → Skin",
        icon = Icons.Rounded.Face,
        accentIsWarm = true,
        whatItDoes = "Uses frequency separation strictly on skin areas while masking out eyes, brows, lashes, lips, and hair.",
        benefit = "Smooths blemishes while keeping real pores and natural texture instead of plastic skin.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "3D Dodge & Burn",
        badge = "Tune → Portrait → 3D Sculpt",
        icon = Icons.Rounded.Contrast,
        accentIsWarm = true,
        whatItDoes = "Sculpts light across cheekbones, nose bridge, forehead, and chin while subtly shading temples and jawline — keeping eyes and brows protected.",
        benefit = "Adds three-dimensional editorial modeling without flat flash lighting.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "De-Shine Matte",
        badge = "Tune → Portrait → Matte",
        icon = Icons.Rounded.AutoFixHigh,
        accentIsWarm = true,
        whatItDoes = "Tames oily shine and specular reflections in the T-zone (forehead, nose, cheeks), restoring local skin tone while keeping pore detail.",
        benefit = "Soft satin-matte finish like subtle studio powder.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "Eye Brighten",
        badge = "Tune → Portrait → Eyes",
        icon = Icons.Rounded.Visibility,
        accentIsWarm = true,
        whatItDoes = "Gently lifts under-eye shadows and enhances iris contrast and catchlights.",
        benefit = "Refreshed, expressive eyes that still look 100% natural.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "Lips & Teeth",
        badge = "Tune → Portrait → Lips/Teeth",
        icon = Icons.Rounded.AutoAwesome,
        accentIsWarm = true,
        whatItDoes = "Inside the detected lip contour, neutralizes yellow cast on teeth and subtly brightens them while refreshing lip tone.",
        benefit = "A clean, natural smile without overly artificial bleaching.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "Background Bokeh (f/1.4)",
        badge = "Tune → Portrait → Bokeh",
        icon = Icons.Rounded.BlurOn,
        accentIsWarm = true,
        whatItDoes = "Segments the full subject including hair and shoulders with color-aware edge feathering, then smoothly blurs the background from f/5.6 down to f/1.4.",
        benefit = "Gradual, realistic separation without clipping hair or shoulder edges.",
    ),
    HelpItem(
        category = HelpCategory.PORTRAIT,
        title = "Lens Focal Length (24–85 mm)",
        badge = "Tune → Portrait → Lens",
        icon = Icons.Rounded.Camera,
        accentIsWarm = true,
        whatItDoes = "Corrects wide-angle selfie distortion: 24 mm (off), 35 mm (natural), 50 mm (classic portrait), and 85 mm (flattering telephoto proportions).",
        benefit = "Reduces close-up wide-angle distortion and balances facial proportions.",
    ),

    // Light & Color
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Color & B&W Film Looks",
        badge = "Bottom Bar → Looks",
        icon = Icons.Rounded.Filter,
        accentIsWarm = true,
        whatItDoes = "Dedicated tab with live photo thumbnails and Color / Black & White filters. Includes color stocks (Warm Film, Editorial, Golden, Chroma 64, Night Neon 800, Cinema, Vivid Slide) plus 5 darkroom B&W looks (Mono, Noir, Classic 400, Platinum, Selenium) with an opacity slider (0–100%).",
        benefit = "Preview how each stock transforms your exact photo and dial in the ideal strength.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Enhancement Strength & Double-Tap Reset",
        badge = "Tune → Light → Strength",
        icon = Icons.Rounded.Tune,
        accentIsWarm = false,
        whatItDoes = "Smoothly blends the untouched original (0%) with the full Fast/Neural output (100%). Double-tap any numeric readout to reset that slider immediately.",
        benefit = "Fast, precise control with center zero snaps on every bipolar slider.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Neural HDR (Zero-DCE)",
        badge = "Tune → Light → Neural HDR",
        icon = Icons.Rounded.HdrOn,
        accentIsWarm = true,
        whatItDoes = "Neural network for dynamic range recovery. Auto activates on dark or backlit frames; you can also choose Off or dial strength manually from 0–100% (activates Neural mode).",
        benefit = "Recovers detail from deep shadows and backlit faces without fake HDR halos.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Subject Relight",
        badge = "Tune → Light → Relight",
        icon = Icons.Rounded.WbSunny,
        accentIsWarm = true,
        whatItDoes = "Positive values illuminate the foreground subject like a studio reflector; negative values darken the background for dramatic low-key mood.",
        benefit = "Instantly separates your subject with light without blowing out the background.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Highlights, Shadows & Blacks",
        badge = "Tune → Light",
        icon = Icons.Rounded.WbTwilight,
        accentIsWarm = false,
        whatItDoes = "Highlights recover bright areas, Shadows open dark regions, and Blacks anchor deep contrast.",
        benefit = "Full dynamic range control from bright skies down to rich shadows.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Linear & Radial Masks",
        badge = "Tune → Light → Masks",
        icon = Icons.Rounded.Gradient,
        accentIsWarm = true,
        whatItDoes = "Opens a focused Mask Mode with Linear (ND) and Radial (Circle/Ellipse) masks, Invert toggle, and Exposure, Contrast, Temp, Saturation, and Feather sliders. Rotate and pinch with two fingers right on the canvas — controls auto-hide while dragging, and the eye icon hides guide lines.",
        benefit = "Darken skies or spotlight specific details at any angle with nearly the entire photo unobstructed.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Temp, Tint & White Balance Picker",
        badge = "Tune → Color",
        icon = Icons.Rounded.Thermostat,
        accentIsWarm = false,
        whatItDoes = "Temp shifts Blue ↔ Amber, Tint balances Green ↔ Magenta, and Picker lets you tap a neutral white or gray spot on the photo to lock true camera white balance. Saturation enriches color while protecting skin tones.",
        benefit = "Eliminate green or yellow artificial-light color casts with a single tap.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "HSL Color Mixer",
        badge = "Tune → Color → HSL",
        icon = Icons.Rounded.Palette,
        accentIsWarm = true,
        whatItDoes = "Independent Hue, Saturation, and Luminance adjustments for 8 color bands (Red, Orange, Yellow, Green, Aqua, Blue, Purple, Magenta).",
        benefit = "Deepen skies, calm neon greens, or warm sunset oranges without affecting the rest of the frame.",
    ),
    HelpItem(
        category = HelpCategory.LIGHT_COLOR,
        title = "Color Grading (3-Way)",
        badge = "Tune → Color → Grading",
        icon = Icons.Rounded.Palette,
        accentIsWarm = false,
        whatItDoes = "Dedicated color wheels for Shadows, Midtones, and Highlights plus zone luminance and a global Balance slider.",
        benefit = "Craft cinematic color palettes (e.g., cool shadows with warm highlights) directly on the wheel.",
    ),

    // Detail & Utility Tools
    HelpItem(
        category = HelpCategory.DETAIL_TOOLS,
        title = "Clarity, Dehaze & Sharpness",
        badge = "Tune → Detail",
        icon = Icons.Rounded.AutoFixHigh,
        accentIsWarm = false,
        whatItDoes = "Clarity adds local micro-contrast and texture; Dehaze cuts atmospheric fog and backlit haze; Sharpness refines edges without amplifying noise.",
        benefit = "Crisp, clear landscapes and finely defined detail without crunchy artifacts.",
    ),
    HelpItem(
        category = HelpCategory.DETAIL_TOOLS,
        title = "Vignette, Grain & Halation",
        badge = "Tune → Detail",
        icon = Icons.Rounded.Grain,
        accentIsWarm = true,
        whatItDoes = "Vignette softly shades or lifts corners; Grain adds organic analog texture; Halation creates a warm cinema glow around bright lights and neon signs.",
        benefit = "Draws focus to the center and delivers authentic analog film character.",
    ),
    HelpItem(
        category = HelpCategory.DETAIL_TOOLS,
        title = "Crop, Rotate 90° & Straighten",
        badge = "Top Bar",
        icon = Icons.Rounded.Crop,
        accentIsWarm = false,
        whatItDoes = "Freeform cropping, 90° rotation, ±25° horizon straightening with auto-fill zoom (no black corners) and level grid, plus presets: 1:1, 4:5 Portrait, 9:16 Story, and 16:9.",
        benefit = "Level horizons and ready-to-share aspect ratios without sacrificing quality.",
    ),
    HelpItem(
        category = HelpCategory.DETAIL_TOOLS,
        title = "RGB Histogram & ⋯ Menu",
        badge = "⋯ Menu",
        icon = Icons.Rounded.BarChart,
        accentIsWarm = false,
        whatItDoes = "Clear labeled menu toggles the live RGB histogram (tap it to hide), full-screen preview, camera capture, Open Source licenses, and reset to original.",
        benefit = "Accurate exposure monitoring and a distraction-free viewing canvas.",
    ),
    HelpItem(
        category = HelpCategory.DETAIL_TOOLS,
        title = "Frames, EXIF Card & Collages",
        badge = "Start → Frames or ⋯ Menu",
        icon = Icons.Rounded.FilterFrames,
        accentIsWarm = true,
        whatItDoes = "Creative studio featuring 17 templates: classic frames (Polaroid, Instax, torn paper, 35 mm film, museum mat), automatic EXIF Card, and 2–4 photo collages (Polaroid Duo, Triptych, 4-Up Grid, Photo Booth Strip, 35 mm Contact Sheet). Includes seasonal and nature backdrops (Winter snow & knit, Autumn leaves & wood, Beach, Grass, Stone, Sky, Wildflowers) and 8 caption fonts (handwritten, typewriter, and display).",
        benefit = "Build flat-lay prints, collages, EXIF cards, and social stories right inside the app.",
    ),
    HelpItem(
        category = HelpCategory.DETAIL_TOOLS,
        title = "4K Export & Stories",
        badge = "Save + ⋯ Menu",
        icon = Icons.Rounded.AutoStories,
        accentIsWarm = true,
        whatItDoes = "Save renders the final image at up to 4K resolution into your gallery, then opens a quick sheet to share to Stories (9:16) or any other app.",
        benefit = "Maximum export clarity and effortless sharing.",
    ),
)

@Composable
fun StudioHelpOverlay(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by rememberSaveable { mutableStateOf(HelpCategory.ALL) }
    val filteredItems = remember(selectedCategory) {
        if (selectedCategory == HelpCategory.ALL) {
            HELP_ITEMS
        } else {
            HELP_ITEMS.filter { it.category == selectedCategory }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0A0D),
                        Color(0xFF0F1014),
                        Color(0xFF0A0A0C),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("studio_help_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top editorial header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.40f),
                                RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr("Studio Guide", "Przewodnik po studiu"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = tr("What each tool changes and why it matters", "Co zmienia każde narzędzie i dlaczego to ważne"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color(0xFF1A1A20),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .testTag("help_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Close help", "Zamknij pomoc"),
                    )
                }
            }

            // Category filter pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HelpCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                role = Role.Tab,
                                onClick = { selectedCategory = category },
                            )
                            .testTag("help_category_${category.name.lowercase()}"),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color(0xFF16161B)
                            },
                            modifier = Modifier
                                .height(38.dp)
                                .border(
                                    1.dp,
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.White.copy(alpha = 0.12f)
                                    },
                                    RoundedCornerShape(50),
                                ),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    text = tr(category.label, category.labelPl),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        Color.White.copy(alpha = 0.86f)
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (selectedCategory == HelpCategory.ALL) {
                    item(key = "quick_workflow_banner") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF171614),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                                    RoundedCornerShape(18.dp),
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = tr("Quick workflow for great photos", "Szybki sposób na świetne zdjęcia"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                                Text(
                                    text = tr(
                                        "1. Pick Fast or Neural AI in Scene → 2. Tap ✨ → 3. Hold the photo to compare Before/After → 4. Refine details in Tune (skin, lens, HDR, color) → 5. Tap Save and share to Stories.",
                                        "1. Wybierz Szybki lub Neural AI w Scenie → 2. Dotknij ✨ → 3. Przytrzymaj zdjęcie, aby porównać Przed/Po → 4. Dopracuj detale w Edycji (skóra, obiektyw, HDR, kolor) → 5. Zapisz i udostępnij.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.86f),
                                )
                            }
                        }
                    }
                }

                items(
                    items = filteredItems,
                    key = { "${it.category.name}_${it.title}" },
                ) { item ->
                    HelpFeatureCard(item = item)
                }
            }
        }
    }
}

@Composable
private fun HelpFeatureCard(item: HelpItem) {
    val accent = if (item.accentIsWarm) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF141418),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = item.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.88f),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = item.whatItDoes,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = tr("Result:", "Efekt:"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Text(
                        text = item.benefit,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
            }
        }
    }
}
