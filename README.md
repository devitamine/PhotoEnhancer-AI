<div align="center">
  <img src="docs/assets/images/app-icon.png" alt="PhotoEnhancer AI" width="96" height="96" />
  <h1>PhotoEnhancer AI</h1>
  <p><strong>Free forever. Zero ads. Zero subscriptions. 100% offline Android photo editor powered by real on-device Neural AI (Real-ESRGAN x4v3 &amp; Zero-DCE HDR), real-time GPU live preview, Sky &amp; Clouds Enhancer, 30+ pro editing tools, full English &amp; Polish UI, and a Creative Frame &amp; Collage Studio.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Price-100%25%20Free-22C55E" alt="100% Free" />
    <img src="https://img.shields.io/badge/Neural%20AI-100%25%20Offline-E8B86D" alt="100% Offline Neural AI" />
    <img src="https://img.shields.io/badge/Zero-Cloud%20Uploads-7C9AFF" alt="Zero cloud uploads" />
    <img src="https://img.shields.io/badge/Android-7.0%2B%20(SDK%2024%E2%80%9336)-3DDC84?logo=android&logoColor=white" alt="Android SDK 24-36" />
    <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose" />
    <img src="https://img.shields.io/badge/Languages-EN%20%7C%20PL-F59E0B" alt="English and Polish UI" />
    <img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License" />
  </p>

  <p>
    <a href="https://github.com/devitamine/PhotoEnhancer-AI/releases/latest/download/PhotoEnhancerAI-latest.apk"><strong>Download Latest APK</strong></a> ·
    <a href="#sky--clouds-enhancer">Sky Enhancer</a> ·
    <a href="#on-device-neural-ai-pipeline">Neural AI</a> ·
    <a href="#creative-frame-studio">Frame Studio</a> ·
    <a href="docs/privacy.html">Privacy Policy</a>
  </p>
</div>

---

## Why PhotoEnhancer AI?

Most photo editors lock AI upscaling, curves, masks, and exports behind **$60+/year subscriptions** and upload your private photos to cloud servers.

**PhotoEnhancer AI** runs **real neural networks directly on your phone** — completely **free**, with **no ads**, **no accounts**, **no watermarks**, and **zero cloud uploads**. It works identically in airplane mode, on mountain trails, or on a flight (`INTERNET` is used solely for an optional, silent GitHub Releases update check on startup).

---

## On-Device Neural AI Pipeline

Switch anytime between instant **Fast DSP** and the full **Neural AI** engine powered by **Google AI Edge LiteRT (`CompiledModel`, XNNPACK CPU)**:

1. **ML Kit Face & Subject Mapping** — detects face contours, landmarks, and subject silhouettes to protect eyes, brows, lips, and hair during retouching and detect backlit scenes.
2. **Zero-DCE HDR Recovery (`zerodce_512_fp16.tflite`)** — generates a smooth low-light & backlit shadow-rescue gain map guided by subject segmentation with highlight taper.
3. **Real-ESRGAN x4v3 (`realesr_general_x4v3.tflite`)** — tiled 4× neural super-resolution (`128×128 → 512×512` feathered overlap tiles, up to `4608 px` output).
4. **Frequency-Separated Neural Fusion** — keeps 100% native luminance sharpness (eyes, lashes, skin pores, fabric) on high-res photos (`≥ 1100 px`) while pulling smooth shadow cleanup from the AI branch; synthesizes crisp texture on low-res crops.

---

## Sky & Clouds Enhancer

Built specifically for landscapes — **100% offline, halo-free, and compact** so the bottom-third horizon stays visible while editing:

- **5 Optical Moods:** `Day Sky` (circular-polarizer blue depth & crisp white clouds), `Drama` (storm-front slate-indigo & silver linings), `Sunset` (horizon-anchored amber-rose glow to violet zenith), `Sunrise` (champagne-peach dawn & pastel blues), and `Evening` (velvet cobalt-sapphire blue hour).
- **Auto Horizon Contour Detection:** scans top-down per column to keep lakes, snow, beaches, and bright buildings below the skyline untouched, with a luminance-guided edge-preserving filter that eliminates halos around trees and mountains.
- **2-Scale Cloud Sculpting & Highlight Recovery:** restores billowing detail inside overcast or blown-out white skies.
- **Compact Single-Row Controls:** switch `Str` (Strength), `Cld` (Clouds), and `Hrz` (Horizon 15%–92%) in one slim bar with extra drawer translucency while scrubbing.

---

## Pro Photo Editing Tools (30+)

- **Real-Time GPU Live Preview:** instant Snapseed-style feedback for Exposure, Brightness, Contrast, Saturation, Temperature, Tint, Highlights, Shadows, and Blacks using AGSL shaders (Android 13+) with ColorMatrix fallback (Android 7–12). Changes render at full fidelity on save/export.
- **6 Scene Profiles:** `Auto`, `DSLR`, `Daylight`, `Night`, `Portrait`, `Landscape`, `Food`.
- **Portrait Studio (7 AI-guided tools):** `Natural`, `Dramatic`, and `Editorial B&W` styles plus `Skin Smoothing` (frequency separation), `3D Dodge & Burn`, `De-Shine Matte`, `Eye Brighten`, `Lips & Teeth`, `Bokeh f/1.4`, and `Lens Focal Length (24–85 mm)`.
- **RGB Tone Curve:** full-screen non-blocking curve editor for Master RGB and individual R / G / B channels.
- **Spot Healing Brush:** non-destructive tap stamps to erase dust spots, blemishes, or distractions.
- **3-Way Color Grading & 8-Channel HSL Mixer:** independent *Shadows*, *Midtones*, and *Highlights* color wheels with balance control, plus Hue, Saturation, and Luminance per color band.
- **White Balance:** `Temp`, `Tint (Green ↔ Magenta)`, and a live **White Balance Eyedropper**.
- **Linear (ND) & Radial Masks:** selective local adjustments with 2-finger pinch/rotate gestures, invert, and guide toggle.
- **12 Color & B&W Film Looks:** *Warm Film*, *Editorial*, *Golden*, *Chroma 64*, *Night Neon 800*, *Cinema*, *Vivid Slide*, *Mono*, *Noir*, *Classic 400*, *Platinum*, and *Selenium* with opacity control.
- **Light, Analog & Detail:** `Exposure`, `Brightness`, `Contrast`, `Halation Glow`, `Film Grain`, `Clarity`, `Dehaze`, `Sharpness`, `Vignette`, `Highlights`, `Shadows`, `Blacks`, and `Subject Relight`.
- **Saved Actions (Recipes):** save, rename, reuse, and import/export custom edit recipes as JSON.
- **Framing, Safety & Scopes:** Crop (Free, 1:1, 4:5, 9:16, 16:9), Rotate 90°, Horizon Straighten (±25° auto-fill zoom), live **RGB Histogram**, draggable Before / After split slider, double-tap reset, exit-confirmation guards against accidental back gestures, bilingual **EN / PL** interface, and up to **4K export**.

---

## Creative Frame Studio

Turn edited photos into tactile prints, story slides, and multi-photo carousels:

- **17 Frame & Collage Templates:** Polaroid Classic, Vintage ’78, Instant Black, Instax Wide, Torn Card, Taped Clipping, Kraft Collage, Zine Tear, 35 mm Film, Medium Format 6×6, Passe-Partout, automatic **EXIF Gallery Card**, plus 5 multi-photo collages (*Duo 2×*, *Triptych 3×*, *4-Shot Quad*, *Photo Booth Strip 4×*, *35 mm Contact Sheet 4×*).
- **Seamless Multi-Photo Carousels:** build **Single (1×)**, **2 Slides (3 frames)**, or **3 Slides (5 frames)** carousels with **independent photo selection per slot** (up to 5 different photos in one layout).
- **42 Backdrops (incl. Custom Photo & New Year's Eve Pack):** upload **your own photo** as a frame backdrop, pick **New Year's Eve** (*Champagne Gold*, *Sparklers Night*, *Midnight Velvet*, *Fireworks*), plus photorealistic flat-lay & creative textures (*Milky Way*, *Fruits & Veg*, *Duck Blanket*, *Baby Pink*, *Blue Cars*, *Travel Map*, *Marble*, *Terracotta*, *Old Paper*, *Concrete*, *Emerald Velvet*, *Asphalt*, *Reef Dive*, *Cake*, *Plush Fur*, *Fluid Art*, *Aurora*, *Snow & Pine*, *Winter Knit*, *Autumn Leaves*, *Autumn Table*, *Beach & Wave*, *Green Grass*, *Natural Stone*, *Blue Sky*, *Wildflowers*, *Dark Linen*, *Walnut Wood*, *Kraft Paper*), *Auto Match*, *Blurred Photo*, *Deep Black*, and *Gallery White*.
- **46 Tactile Stickers (drag, pinch & rotate):** including the **New Year's Eve Art Deco Pack** (*2027 Medallion*, *Countdown Ticket*, *Midnight Clock 00:00*, *Toast Flutes*, *Sparkler Wand*, *Gold Balloons*), photorealistic macro cutouts (*Tropical Drink*, *Champagne Coupe*, *Scallop Shell*, *Spiral Conch*, *Cowrie Shell*, *Starfish*, *Disco Ball*, *Confetti*), floral/concert/travel sets, *Washi Tape*, *Clips*, *Pins*, *Wax Seals*, *Archive Labels*, and *Custom Text Stamp*.
- **8 Bundled Fonts:** Handwritten (`Caveat`, `Dancing Script`, `Patrick Hand`), Typewriter (`JetBrains Mono`, `Special Elite`, `Courier Prime`), and Display (`Playfair Display`, `Lobster`) across every template.
- **Full-Screen Preview & Exit Protection:** hide all menus with one tap to inspect the entire framed graphic edge to edge, with confirmation dialogs before discarding unsaved edits.
- **Light Effects:** Leaf Shadow, Sun Flare, Light Leak, Golden Bokeh, and Analog Dust & Grain.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **On-Device AI & Imaging:** Google AI Edge LiteRT (`Real-ESRGAN x4v3`, `Zero-DCE HDR`), Google ML Kit (`Face Detection`, `Selfie Segmentation`), custom DSP/optical processors (`SkyEnhancerProcessor`, Tone Curve, Spot Heal, HSL, 3-Way Grading, Halation)
- **Concurrency:** Kotlin Coroutines & Flow
- **Android SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`
- **Build:** Gradle 9.3.1 (Kotlin DSL), JDK 17

---

## Getting Started

1. Clone the repository:
   ```bash
   git clone https://github.com/devitamine/PhotoEnhancer-AI.git
   cd PhotoEnhancer-AI
   ```
2. Open in **Android Studio** or build from the command line:
   ```bash
   ./gradlew assembleDebug
   ```
3. Run local JVM tests (Robolectric):
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```

> **Signing note:** `debug.keystore` is excluded via `.gitignore`. For release builds, configure `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` as environment variables.

---

## Project Website (GitHub Pages)

The responsive English showcase website — with interactive Before/After editing recipes, **live Sky & Clouds mood preview**, Neural AI pipeline breakdown, **24-backdrop & photorealistic sticker Frame Studio playground**, and Privacy Policy — lives in [`docs/`](docs/):

- `docs/index.html` — main landing page
- `docs/privacy.html` — privacy policy
- `.github/workflows/pages.yml` — automatic GitHub Pages deployment

To enable it on GitHub:
1. Go to **Settings → Pages**.
2. Under **Build and deployment → Source**, choose **GitHub Actions**.
3. Push to `main` (or trigger *Deploy GitHub Pages* manually).

## Privacy

All photo processing, Sky & Clouds enhancement, and Neural AI inference run locally on your device. No accounts, no trackers, no cloud uploads. The `INTERNET` permission is used solely for a silent startup check against GitHub Releases to notify you when a newer version is available. See [`docs/privacy.html`](docs/privacy.html) for full details.

## License

Released under the [MIT License](LICENSE). Third-party runtime & model licenses (Google LiteRT, ML Kit, Real-ESRGAN BSD 3-Clause, Zero-DCE NTU S-Lab License 1.0) are documented inside the app under **Open Source Licenses**.
