<div align="center">
  <img src="docs/assets/images/app-icon.png" alt="PhotoEnhancer AI" width="88" height="88" />
  <h1>PhotoEnhancer AI</h1>
  <p><strong>100% offline Android photo editor powered by on-device Neural AI (Real-ESRGAN x4v3, Zero-DCE HDR via LiteRT &amp; ML Kit) plus a Creative Frame &amp; Collage Studio.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Android-7.0%2B%20(SDK%2024%E2%80%9336)-3DDC84?logo=android&logoColor=white" alt="Android SDK 24-36" />
    <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose" />
    <img src="https://img.shields.io/badge/Neural%20AI-LiteRT%20XNNPACK-7C9AFF" alt="LiteRT XNNPACK" />
    <img src="https://img.shields.io/badge/Processing-100%25%20Offline-E8B86D" alt="100% Offline" />
    <img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License" />
  </p>
</div>

---

## Overview

**PhotoEnhancer AI** brings desktop-grade color grading, portrait retouching, and real on-device neural networks to Android — with zero cloud uploads, zero accounts, and zero ads. The manifest does not declare the `INTERNET` permission, and photo selection uses the zero-permission **Android Photo Picker**.

## On-Device Neural AI Pipeline

Switch anytime between instant **Fast DSP** and the full **Neural AI** engine powered by **Google AI Edge LiteRT (`CompiledModel`, XNNPACK CPU)**:

1. **ML Kit Face & Subject Mapping** — detects face contours, landmarks, and subject silhouettes to protect eyes, brows, lips, and hair during retouching and detect backlit scenes.
2. **Zero-DCE HDR Recovery (`zerodce_512_fp16.tflite`)** — generates a smooth low-light & backlit shadow-rescue gain map guided by subject segmentation with highlight taper.
3. **Real-ESRGAN x4v3 (`realesr_general_x4v3.tflite`)** — tiled 4× neural super-resolution (`128×128 → 512×512` feathered overlap tiles, up to `4608 px` output).
4. **Frequency-Separated Neural Fusion** — preserves 100% native luminance sharpness (eyes, lashes, skin pores, fabric) on high-res photos (`≥ 1100 px`) while pulling smooth shadow cleanup from the neural branch; synthesizes texture on low-res crops.

## Key Features

### Pro Photo Editor
- **6 Scene Profiles:** `Auto`, `DSLR`, `Daylight`, `Night`, `Portrait`, `Landscape`, `Food`.
- **Portrait Studio (7 AI-guided tools):** `Natural`, `Dramatic`, and `Editorial B&W` styles plus `Skin Smoothing` (frequency separation), `3D Dodge & Burn`, `De-Shine Matte`, `Eye Brighten`, `Lips & Teeth`, `Bokeh f/1.4`, and `Lens Focal Length (24–85 mm)`.
- **12 Color & B&W Film Looks:** *Warm Film*, *Editorial*, *Golden*, *Chroma 64*, *Night Neon 800*, *Cinema*, *Vivid Slide*, *Mono*, *Noir*, *Classic 400*, *Platinum*, and *Selenium* with opacity control.
- **White Balance:** `Temp`, `Tint (Green ↔ Magenta)`, and a live **White Balance Eyedropper** (tap any neutral white/gray area).
- **Color & Tone:** `3-Way Color Grading` (*Shadows*, *Midtones*, *Highlights* + luminance & balance) and an `8-Channel HSL Mixer` (Hue, Saturation, Luminance).
- **Local Masks:** Linear (ND gradient) and Radial masks with 2-finger rotate/pinch gestures, invert, and toggleable guides.
- **Analog & Detail:** `Halation Glow`, `Film Grain`, `Clarity`, `Dehaze`, `Sharpness`, `Vignette`, `Highlights`, `Shadows`, `Blacks`, and `Subject Relight`.
- **Framing & Scopes:** Crop (Free, 1:1, 4:5, 9:16, 16:9), Rotate 90°, Horizon Straighten (±25° auto-fill zoom), live **RGB Histogram**, draggable Before / After split slider, and up to **4K export**.

### Creative Frame Studio
- **17 templates** including Polaroid Classic, Vintage ’78, Instant Black, Instax Wide, Torn Card, Taped Clipping, Kraft Collage, Zine Tear, 35 mm Film, Medium Format 6×6, Passe-Partout, and automatic **EXIF Gallery Card**.
- **5 multi-photo collages:** Polaroid Duo 2×, Triptych 3×, 4-Shot Collage, Photo Booth Strip 4×, and 35 mm Contact Sheet 4×.
- **Seasonal & flat-lay backdrops:** Winter (*Snow & Spruce*, *Winter Wool*), Autumn (*Autumn Leaves*, *Autumn Table*), Beach & Wave, Green Grass, Natural Stone, Blue Sky, Wildflowers, Dark Linen, Wood, Kraft Paper, Blurred Photo, and solid tones.
- **8 bundled fonts:** Handwritten (`Caveat`, `Dancing Script`, `Patrick Hand`), Typewriter (`JetBrains Mono`, `Special Elite`, `Courier Prime`), and Decorative (`Playfair Display`, `Lobster`).
- **Light effects & accents:** Leaf Shadow, Sunbeam, Light Leak, Golden Bokeh, Dust & Scratches, Washi Tape, Wax Seal, Dried Sprig, and ’26 Stamp.

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **On-Device AI & Imaging:** Google AI Edge LiteRT (`Real-ESRGAN x4v3`, `Zero-DCE HDR`), Google ML Kit (`Face Detection`, `Selfie Segmentation`), Android Graphics / Bitmap
- **Concurrency:** Kotlin Coroutines & Flow
- **Android SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`
- **Build:** Gradle 9.3.1 (Kotlin DSL), JDK 17

## Getting Started

1. Clone the repository:
   ```bash
   git clone https://github.com/<YOUR-USER>/<REPO>.git
   cd <REPO>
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

## Project Website (GitHub Pages)

The responsive English showcase website (with interactive Before/After editing recipes, Neural AI pipeline breakdown, live Frame Studio playground, and Privacy Policy) lives in [`docs/`](docs/):

- `docs/index.html` — main landing page
- `docs/privacy.html` — privacy policy
- `.github/workflows/pages.yml` — automatic GitHub Pages deployment

To enable it on GitHub:
1. Go to **Settings → Pages**.
2. Under **Build and deployment → Source**, choose **GitHub Actions**.
3. Push to `main` (or trigger *Deploy GitHub Pages* manually).

## Privacy

All photo processing and AI inference run locally on the device. See [`docs/privacy.html`](docs/privacy.html) for full details.

## License

Released under the [MIT License](LICENSE). Third-party runtime & model licenses (Google LiteRT, ML Kit, Real-ESRGAN BSD 3-Clause, Zero-DCE NTU S-Lab License 1.0) are documented inside the app under **Open Source Licenses**.
