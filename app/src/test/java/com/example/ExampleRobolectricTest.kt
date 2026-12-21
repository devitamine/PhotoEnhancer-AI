package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.FilmLook
import com.example.data.LightingCondition
import com.example.data.LocalPhotoEnhancer
import com.example.data.PortraitStyle
import com.example.data.SceneAnalyzer
import com.example.data.ScenePreset
import com.example.data.SubjectType
import com.example.ui.CropAspectMode
import com.example.ui.CropRegion
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("PhotoEnhancer AI", appName)
  }

  @Test
  fun `scene analyzer classifies night and landscape accurately`() = runTest {
    val darkImage = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
    for (y in 0 until 90) {
      for (x in 0 until 120) {
        darkImage.setPixel(x, y, Color.rgb(18, 22, 32))
      }
    }
    val darkAnalysis = SceneAnalyzer.analyze(darkImage)
    assertEquals(LightingCondition.NIGHT, darkAnalysis.lighting)

    val landscapeImage = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
    for (y in 0 until 90) {
      for (x in 0 until 120) {
        val color = if (y < 45) Color.rgb(90, 150, 235) else Color.rgb(55, 145, 65)
        landscapeImage.setPixel(x, y, color)
      }
    }
    val landscapeAnalysis = SceneAnalyzer.analyze(landscapeImage)
    assertEquals(LightingCondition.DAYLIGHT, landscapeAnalysis.lighting)
    assertEquals(SubjectType.LANDSCAPE, landscapeAnalysis.subject)
  }

  @Test
  fun `local enhancer processes night and landscape presets offline`() = runTest {
    val input = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
    for (y in 0 until 90) {
      for (x in 0 until 120) {
        val shade = if (x < 60) 35 else 150
        input.setPixel(x, y, Color.rgb(shade, shade - 5, shade - 10))
      }
    }

    val nightResult = LocalPhotoEnhancer.enhance(input, ScenePreset.NIGHT)
    assertTrue(nightResult.isSuccess)
    val nightOutput = nightResult.getOrThrow()
    assertEquals(ScenePreset.NIGHT, nightOutput.appliedPreset)
    assertTrue(nightOutput.appliedSteps.contains("Deep Blacks"))

    // Verify dark shadow pixels stay deep rather than getting washed out to gray
    val darkPixel = nightOutput.bitmap.getPixel(10, 45)
    val darkLuma = 0.299f * Color.red(darkPixel) + 0.587f * Color.green(darkPixel) + 0.114f * Color.blue(darkPixel)
    assertTrue("Expected Night dark pixels to stay deep (<= 40), got $darkLuma", darkLuma <= 40f)

    val landscapeResult = LocalPhotoEnhancer.enhance(input, ScenePreset.LANDSCAPE)
    assertTrue(landscapeResult.isSuccess)
    assertEquals(ScenePreset.LANDSCAPE, landscapeResult.getOrThrow().appliedPreset)
    assertTrue(landscapeResult.getOrThrow().appliedSteps.contains("Dehaze Clarity"))

    val dslrResult = LocalPhotoEnhancer.enhance(input, ScenePreset.DSLR)
    assertTrue(dslrResult.isSuccess)
    val dslrOutput = dslrResult.getOrThrow()
    assertEquals(ScenePreset.DSLR, dslrOutput.appliedPreset)
    assertTrue(dslrOutput.appliedSteps.contains("Filmic S-Curve"))

    val halfMix = LocalPhotoEnhancer.blendByStrength(input, dslrOutput.bitmap, 0.5f)
    assertEquals(dslrOutput.bitmap.width, halfMix.width)
    assertEquals(dslrOutput.bitmap.height, halfMix.height)

    val naturalPortrait = LocalPhotoEnhancer.enhance(input, ScenePreset.PORTRAIT, skinSmoothLevel = 0f)
    assertTrue(naturalPortrait.isSuccess)
    val composedSkin = LocalPhotoEnhancer.composeOutput(
      original = input,
      rawEnhanced = naturalPortrait.getOrThrow().bitmap,
      faceBoxesNormalized = listOf(android.graphics.RectF(0.25f, 0.2f, 0.75f, 0.8f)),
      effectStrength = 0.75f,
      skinSmoothLevel = 0.75f,
    )
    assertEquals(naturalPortrait.getOrThrow().bitmap.width, composedSkin.width)
    assertEquals(naturalPortrait.getOrThrow().bitmap.height, composedSkin.height)
  }

  @Test
  fun `reset modification flags and portrait context gating work accurately`() = runTest {
    val defaultState = EnhancerUiState()
    assertTrue(!defaultState.isPortraitContext)
    assertTrue(!defaultState.isEffectStrengthModified)
    assertTrue(!defaultState.isSkinSmoothModified)
    assertTrue(!defaultState.hasFineTuneModifications)
    assertTrue(!defaultState.canResetSessionEdits)

    val nightSkinModified = defaultState.copy(
      scenePreset = ScenePreset.NIGHT,
      skinSmoothLevel = 0.60f,
    )
    assertTrue(!nightSkinModified.isPortraitContext)
    assertTrue(!nightSkinModified.hasFineTuneModifications)

    val portraitSkinModified = defaultState.copy(
      scenePreset = ScenePreset.PORTRAIT,
      skinSmoothLevel = 0.60f,
    )
    assertTrue(portraitSkinModified.isPortraitContext)
    assertTrue(portraitSkinModified.hasFineTuneModifications)
    assertTrue(portraitSkinModified.canResetSessionEdits)

    // Verify photos larger than 1920px keep full resolution up to 4096px
    val highResInput = Bitmap.createBitmap(2200, 1400, Bitmap.Config.ARGB_8888)
    val highResResult = LocalPhotoEnhancer.enhance(highResInput, ScenePreset.LANDSCAPE)
    assertTrue(highResResult.isSuccess)
    assertEquals(2200, highResResult.getOrThrow().bitmap.width)
    assertEquals(1400, highResResult.getOrThrow().bitmap.height)
  }

  @Test
  fun `temperature saturation and sharpness finishing pipeline and flags work accurately`() = runTest {
    val neutralBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    for (y in 0 until 64) {
      for (x in 0 until 64) {
        val color = if ((x / 8 + y / 8) % 2 == 0) Color.rgb(120, 120, 120) else Color.rgb(160, 130, 100)
        neutralBitmap.setPixel(x, y, color)
      }
    }

    val warmOutput = LocalPhotoEnhancer.composeOutput(
      original = neutralBitmap,
      rawEnhanced = neutralBitmap,
      faceBoxesNormalized = emptyList(),
      effectStrength = 1f,
      skinSmoothLevel = 0f,
      temperature = 0.7f,
      saturation = 0f,
      sharpness = 0f,
    )
    val warmPixel = warmOutput.getPixel(4, 4)
    assertTrue(
      "Warm temperature should boost red relative to blue",
      Color.red(warmPixel) > Color.blue(warmPixel),
    )

    val gradedOutput = LocalPhotoEnhancer.composeOutput(
      original = neutralBitmap,
      rawEnhanced = neutralBitmap,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      temperature = -0.5f,
      saturation = 0.6f,
      sharpness = 0.8f,
    )
    assertEquals(64, gradedOutput.width)
    assertEquals(64, gradedOutput.height)
    val coolPixel = gradedOutput.getPixel(4, 4)
    assertTrue(
      "Cool temperature should raise blue relative to red",
      Color.blue(coolPixel) > Color.red(coolPixel),
    )

    val tempState = EnhancerUiState(temperature = 0.35f)
    assertTrue(tempState.isTemperatureModified)
    assertTrue(!tempState.isSaturationModified)
    assertTrue(!tempState.isSharpnessModified)
    assertTrue(tempState.hasFineTuneModifications)
    assertTrue(tempState.canResetSessionEdits)

    val satSharpState = EnhancerUiState(saturation = -0.25f, sharpness = 0.45f)
    assertTrue(satSharpState.isSaturationModified)
    assertTrue(satSharpState.isSharpnessModified)
    assertTrue(satSharpState.hasFineTuneModifications)
  }

  @Test
  fun `pro tone controls vignette grain and film looks produce expected output`() = runTest {
    val testBitmap = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
    for (y in 0 until 80) {
      for (x in 0 until 80) {
        val color = when {
          x < 26 -> Color.rgb(35, 35, 35) // shadows
          x < 54 -> Color.rgb(180, 120, 90) // colored midtone
          else -> Color.rgb(235, 225, 215) // highlights
        }
        testBitmap.setPixel(x, y, color)
      }
    }

    val bwOutput = LocalPhotoEnhancer.composeOutput(
      original = testBitmap,
      rawEnhanced = testBitmap,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.MONO_RANGE,
    )
    val bwSample = bwOutput.getPixel(40, 40)
    assertEquals(Color.red(bwSample), Color.green(bwSample))
    assertEquals(Color.green(bwSample), Color.blue(bwSample))

    val vignetteOutput = LocalPhotoEnhancer.composeOutput(
      original = testBitmap,
      rawEnhanced = testBitmap,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      vignette = 0.9f,
    )
    val centerPixel = vignetteOutput.getPixel(40, 40)
    val cornerPixel = vignetteOutput.getPixel(2, 2)
    assertTrue(
      "Positive vignette should darken corners relative to untreated shadows",
      Color.red(cornerPixel) < Color.red(testBitmap.getPixel(2, 2)),
    )
    assertEquals(Color.red(testBitmap.getPixel(40, 40)), Color.red(centerPixel))

    val recoveredHighlights = LocalPhotoEnhancer.composeOutput(
      original = testBitmap,
      rawEnhanced = testBitmap,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      highlights = -0.8f,
      shadows = 0.7f,
      blacks = -0.3f,
      clarity = 0.5f,
      filmGrain = 0.25f,
    )
    assertTrue(
      "Negative highlights should bring bright pixels down smoothly",
      Color.red(recoveredHighlights.getPixel(70, 40)) < Color.red(testBitmap.getPixel(70, 40)),
    )

    val proState = EnhancerUiState(
      highlights = -0.4f,
      clarity = 0.3f,
      filmLook = FilmLook.WARM_PORTRAIT,
    )
    assertTrue(proState.isHighlightsModified)
    assertTrue(proState.isClarityModified)
    assertTrue(proState.isFilmLookModified)
    assertTrue(proState.hasProFinishingModifications)
    assertTrue(proState.hasFineTuneModifications)
    assertTrue(proState.canResetSessionEdits)
  }

  @Test
  fun `crop region flags and enhancement progress callbacks behave monotonically`() = runTest {
    val fullCrop = CropRegion(0f, 0f, 1f, 1f)
    assertTrue(fullCrop.isFullFrame)

    val squareCrop = CropRegion(0.1f, 0.2f, 0.9f, 0.8f)
    assertTrue(!squareCrop.isFullFrame)
    assertEquals(0.8f, squareCrop.width, 0.001f)
    assertEquals(0.6f, squareCrop.height, 0.001f)

    val croppedState = EnhancerUiState(
      cropRegion = squareCrop,
      cropAspectMode = CropAspectMode.SQUARE,
    )
    assertTrue(croppedState.hasCrop)
    assertTrue(croppedState.canResetSessionEdits)

    val sample = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    val enhanceProgress = mutableListOf<Float>()
    val enhanced = LocalPhotoEnhancer.enhance(
      source = sample,
      preset = ScenePreset.DAYLIGHT,
      onProgress = { enhanceProgress += it },
    )
    assertTrue(enhanced.isSuccess)
    assertTrue(enhanceProgress.size >= 4)
    assertEquals(1f, enhanceProgress.last(), 0.001f)
    assertTrue(enhanceProgress.zipWithNext().all { (a, b) -> b >= a })

    val composeProgress = mutableListOf<Float>()
    LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = enhanced.getOrThrow().bitmap,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0.8f,
      skinSmoothLevel = 0f,
      clarity = 0.3f,
      onProgress = { composeProgress += it },
    )
    assertTrue(composeProgress.size >= 4)
    assertEquals(1f, composeProgress.last(), 0.001f)
    assertTrue(composeProgress.zipWithNext().all { (a, b) -> b >= a })
  }

  @Test
  fun `portrait styles dramatic and editorial bw produce distinct sculpted and monochrome outputs`() = runTest {
    val portraitSample = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    for (y in 0 until 96) {
      for (x in 0 until 96) {
        val color = when {
          x < 32 -> Color.rgb(42, 34, 30) // background shadow
          x < 64 -> Color.rgb(195, 140, 110) // warm skin tone
          else -> Color.rgb(228, 210, 195) // highlight
        }
        portraitSample.setPixel(x, y, color)
      }
    }

    val dramaticResult = LocalPhotoEnhancer.enhance(
      source = portraitSample,
      preset = ScenePreset.PORTRAIT,
      portraitStyle = PortraitStyle.DRAMATIC,
    )
    assertTrue(dramaticResult.isSuccess)
    val dramatic = dramaticResult.getOrThrow()
    assertEquals(ScenePreset.PORTRAIT, dramatic.appliedPreset)
    assertTrue(dramatic.appliedSteps.contains("Dramatic Sculpt Clarity"))
    assertTrue(dramatic.appliedSteps.contains("Chiaroscuro Shadows"))

    val bwResult = LocalPhotoEnhancer.enhance(
      source = portraitSample,
      preset = ScenePreset.PORTRAIT,
      portraitStyle = PortraitStyle.EDITORIAL_BW,
    )
    assertTrue(bwResult.isSuccess)
    val bw = bwResult.getOrThrow()
    assertEquals(ScenePreset.PORTRAIT, bw.appliedPreset)
    assertTrue(bw.appliedSteps.contains("Panchromatic Skin Tone"))
    assertTrue(bw.appliedSteps.contains("Magazine Silver Blacks"))

    // Verify Editorial B&W outputs true monochrome pixels across shadows, skin midtones, and highlights
    listOf(16 to 48, 48 to 48, 80 to 48).forEach { (px, py) ->
      val pixel = bw.bitmap.getPixel(px, py)
      assertEquals(Color.red(pixel), Color.green(pixel))
      assertEquals(Color.green(pixel), Color.blue(pixel))
    }

    val dramaticState = EnhancerUiState(
      scenePreset = ScenePreset.PORTRAIT,
      portraitStyle = PortraitStyle.DRAMATIC,
    )
    assertTrue(dramaticState.isPortraitContext)
    assertTrue(dramaticState.canResetSessionEdits)
  }

  @Test
  fun `cine800t vs cinema looks differ cleanly and skin smoothing visibly softens skin texture`() = runTest {
    val skinTexture = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    for (y in 0 until 120) {
      for (x in 0 until 120) {
        // Textured warm skin with alternating pores/blemishes (+18/-18)
        val delta = if (((x / 2) + (y / 2)) % 2 == 0) 18 else -18
        skinTexture.setPixel(x, y, Color.rgb(185 + delta, 138 + delta / 2, 112 + delta / 2))
      }
    }

    val smoothed = LocalPhotoEnhancer.composeOutput(
      original = skinTexture,
      rawEnhanced = skinTexture,
      faceBoxesNormalized = listOf(android.graphics.RectF(0.1f, 0.1f, 0.9f, 0.9f)),
      effectStrength = 0f,
      skinSmoothLevel = 0.90f,
    )
    val a = Color.red(smoothed.getPixel(58, 58))
    val b = Color.red(smoothed.getPixel(60, 58))
    assertTrue("Expected skin texture variation (36) to drop markedly after smoothing, got diff=${kotlin.math.abs(a - b)}", kotlin.math.abs(a - b) <= 14)

    val shadowSample = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    for (y in 0 until 48) {
      for (x in 0 until 48) {
        shadowSample.setPixel(x, y, Color.rgb(34, 34, 34))
      }
    }
    val neon800 = LocalPhotoEnhancer.composeOutput(
      original = shadowSample,
      rawEnhanced = shadowSample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.NIGHT_NEON_800,
    )
    val cinema = LocalPhotoEnhancer.composeOutput(
      original = shadowSample,
      rawEnhanced = shadowSample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.TEAL_GOLD,
    )
    val pNeon = neon800.getPixel(24, 24)
    val pCinema = cinema.getPixel(24, 24)
    assertTrue(
      "Night Neon 800 shadows should stay more indigo-blue while Cinema has higher green teal separation",
      Color.green(pCinema) > Color.green(pNeon) || Color.blue(pNeon) - Color.green(pNeon) > Color.blue(pCinema) - Color.green(pCinema),
    )
  }

  @Test
  fun `pro bw presets produce distinct darkroom tones and look opacity blends smoothly`() = runTest {
    val sample = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    for (y in 0 until 48) {
      for (x in 0 until 48) {
        val base = ((x / 47f) * 200f + 20f).toInt()
        sample.setPixel(x, y, Color.rgb((base + 30).coerceAtMost(255), base, (base - 25).coerceAtLeast(0)))
      }
    }

    val noir = LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = sample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.SILVER_NOIR,
    )
    val classic400 = LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = sample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.CLASSIC_400,
    )
    val platinum = LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = sample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.PLATINUM,
    )
    val selenium = LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = sample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.SELENIUM,
    )

    // Noir should crush deep shadows lower than Classic 400's lifted shadow toe
    assertTrue(Color.red(noir.getPixel(1, 24)) < Color.red(classic400.getPixel(1, 24)))
    // Platinum highlights carry subtle warm ivory paper tint (R > B)
    val platHigh = platinum.getPixel(44, 24)
    assertTrue(Color.red(platHigh) > Color.blue(platHigh))
    // Selenium split-toned shadows lean cool slate-blue (B > R)
    val selShad = selenium.getPixel(2, 24)
    assertTrue(Color.blue(selShad) > Color.red(selShad))

    // 50% Look Opacity on SILVER_NOIR restores half the warm chroma while retaining darkroom contrast
    val halfNoir = LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = sample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      filmLook = FilmLook.SILVER_NOIR,
      filmLookOpacity = 0.5f,
    )
    val halfPx = halfNoir.getPixel(24, 24)
    assertTrue(Color.red(halfPx) > Color.blue(halfPx))
  }

  @Test
  fun `pro studio retouching passes execute cleanly and update state flags`() = runTest {
    val portrait = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    for (y in 0 until 120) {
      for (x in 0 until 120) {
        val isCenterFace = x in 30..90 && y in 20..100
        if (isCenterFace) {
          portrait.setPixel(x, y, Color.rgb(208, 165, 142))
        } else {
          portrait.setPixel(x, y, Color.rgb(110, 125, 140))
        }
      }
    }
    val faceBox = android.graphics.RectF(0.25f, 0.16f, 0.75f, 0.84f)
    val profile = com.example.data.FaceSkinProfile(
      boundingBox = faceBox,
      exclusionZones = emptyList(),
      lipZones = listOf(com.example.data.NormalizedEllipse(0.50f, 0.72f, 0.10f, 0.04f)),
    )

    val retouched = LocalPhotoEnhancer.composeOutput(
      original = portrait,
      rawEnhanced = portrait,
      faceBoxesNormalized = listOf(faceBox),
      effectStrength = 0f,
      skinSmoothLevel = 0.25f,
      faceSkinProfiles = listOf(profile),
      dodgeBurnLevel = 0.65f,
      deShineLevel = 0.60f,
      lipsTeethLevel = 0.50f,
      subjectRelight = 0.55f,
      dehaze = 0.40f,
    )
    assertEquals(120, retouched.width)
    assertEquals(120, retouched.height)
    // Background darkened/dehazed vs lifted face under positive subject relight
    assertTrue(Color.red(retouched.getPixel(60, 60)) > Color.red(retouched.getPixel(8, 8)) + 30)

    val state = EnhancerUiState(
      scenePreset = ScenePreset.PORTRAIT,
      dodgeBurnLevel = 0.5f,
      deShineLevel = 0.4f,
      lipsTeethLevel = 0.3f,
      subjectRelight = 0.2f,
      dehaze = 0.25f,
      filmLook = FilmLook.CLASSIC_400,
      filmLookOpacity = 0.8f,
    )
    assertTrue(state.isDodgeBurnModified)
    assertTrue(state.isDeShineModified)
    assertTrue(state.isLipsTeethModified)
    assertTrue(state.isSubjectRelightModified)
    assertTrue(state.isDehazeModified)
    assertTrue(state.isFilmLookModified)
    assertTrue(state.isFilmLookOpacityModified)
    assertTrue(state.hasFineTuneModifications)
  }

  @Test
  fun `white balance tint axis and eyedropper patch solver neutralize color casts`() = runTest {
    val neutral = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    neutral.eraseColor(Color.rgb(128, 128, 128))

    val magentaOut = LocalPhotoEnhancer.composeOutput(
      original = neutral,
      rawEnhanced = neutral,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      tint = 0.6f,
    )
    val magPx = magentaOut.getPixel(24, 24)
    assertTrue(
      "Positive tint should shift neutral grey toward magenta (R,B > G)",
      Color.red(magPx) > Color.green(magPx) && Color.blue(magPx) > Color.green(magPx),
    )

    val greenOut = LocalPhotoEnhancer.composeOutput(
      original = neutral,
      rawEnhanced = neutral,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      tint = -0.6f,
    )
    val greenPx = greenOut.getPixel(24, 24)
    assertTrue(
      "Negative tint should shift neutral grey toward green (G > R,B)",
      Color.green(greenPx) > Color.red(greenPx) && Color.green(greenPx) > Color.blue(greenPx),
    )

    // Simulate a fluorescent green-yellow color cast on a white/grey wall
    val castBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    castBmp.eraseColor(Color.rgb(156, 168, 132))
    val est = LocalPhotoEnhancer.estimateWhiteBalanceFromPatch(castBmp, 0.5f, 0.5f)
    assertTrue("Expected eyedropper estimate for valid bitmap", est != null)
    est!!
    assertTrue("Warm yellow cast should solve to negative temperature (${est.temperature})", est.temperature < 0f)
    assertTrue("Green cast should solve to positive magenta tint (${est.tint})", est.tint > 0f)

    val balanced = LocalPhotoEnhancer.composeOutput(
      original = castBmp,
      rawEnhanced = castBmp,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      temperature = est.temperature,
      tint = est.tint,
    )
    val balPx = balanced.getPixel(24, 24)
    val spread = maxOf(Color.red(balPx), Color.green(balPx), Color.blue(balPx)) -
      minOf(Color.red(balPx), Color.green(balPx), Color.blue(balPx))
    assertTrue(
      "Expected eyedropper WB neutralization to collapse RGB spread (got $spread: ${Color.red(balPx)},${Color.green(balPx)},${Color.blue(balPx)})",
      spread <= 4,
    )

    val tintState = EnhancerUiState(tint = 0.25f)
    assertTrue(tintState.isTintModified)
    assertTrue(tintState.hasProFinishingModifications)
    assertTrue(tintState.hasFineTuneModifications)
    assertTrue(tintState.canResetSessionEdits)
  }

  @Test
  fun `neural frequency separation and skipDenoisePass preserve fine native detail`() = runTest {
    val w = 128
    val h = 128
    val nativeBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val smoothNeuralBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

    // Native has crisp 2px alternating fine vertical hair/fabric texture; neural bitmap simulates blurred/lifted low-freq output
    for (y in 0 until h) {
      for (x in 0 until w) {
        val texDelta = if ((x / 2) % 2 == 0) 24 else -24
        val nVal = (120 + texDelta).coerceIn(0, 255)
        nativeBmp.setPixel(x, y, Color.rgb(nVal, nVal - 6, nVal - 12))
        // Neural map is lifted slightly brighter (+14) and completely smooth (zero texture)
        smoothNeuralBmp.setPixel(x, y, Color.rgb(134, 128, 122))
      }
    }

    val analysis = com.example.data.SceneAnalyzer.analyze(nativeBmp)
    val fused = com.example.data.NeuralPhotoEnhancer.fuseNativeAndNeural(
      nativeBitmap = nativeBmp,
      neuralBitmap = smoothNeuralBmp,
      analysis = analysis,
      skinSmoothLevel = 0f,
      isHighResNative = true,
    )

    val aLight = Color.red(fused.getPixel(60, 64)) // x=60 -> (60/2)%2 == 0 (+24)
    val aDark = Color.red(fused.getPixel(62, 64))  // x=62 -> (62/2)%2 == 1 (-24)
    val retainedSwing = aLight - aDark
    assertTrue(
      "Expected frequency-separated AI fusion to retain nearly 100% of native fine detail swing (48 -> $retainedSwing)",
      retainedSwing >= 38,
    )

    val noDoubleDenoise = LocalPhotoEnhancer.enhance(
      source = nativeBmp,
      preset = ScenePreset.DAYLIGHT,
      existingAnalysis = analysis,
      skinSmoothLevel = 0f,
      skipDenoisePass = true,
    ).getOrThrow()
    val postLight = Color.red(noDoubleDenoise.bitmap.getPixel(60, 64))
    val postDark = Color.red(noDoubleDenoise.bitmap.getPixel(62, 64))
    assertTrue(
      "Expected skipDenoisePass to keep fine detail contrast crisp (${postLight - postDark})",
      postLight - postDark >= 36,
    )
  }

  @Test
  fun `horizon straightening fills corners without black triangles`() {
    val src = Bitmap.createBitmap(160, 100, Bitmap.Config.ARGB_8888)
    for (y in 0 until 100) {
      for (x in 0 until 160) {
        src.setPixel(x, y, Color.rgb(180, 195, 215))
      }
    }

    val same = com.example.data.ProColorAndMaskProcessor.straightenBitmapWithAutoCrop(src, 0f)
    assertTrue(same === src)

    val zoom = com.example.data.ProColorAndMaskProcessor.computeAutoFillZoom(160, 100, 12.5f)
    assertTrue("Expected positive auto-fill zoom (> 1.25f), got $zoom", zoom > 1.25f)

    val straightened = com.example.data.ProColorAndMaskProcessor.straightenBitmapWithAutoCrop(src, 12.5f)
    assertEquals(160, straightened.width)
    assertEquals(100, straightened.height)

    listOf(0 to 0, 159 to 0, 0 to 99, 159 to 99).forEach { (cx, cy) ->
      val px = straightened.getPixel(cx, cy)
      assertTrue("Expected zero black corners at ($cx,$cy), got red=${Color.red(px)}", Color.red(px) > 120)
      assertTrue("Expected zero black corners at ($cx,$cy), got blue=${Color.blue(px)}", Color.blue(px) > 150)
    }

    val tiltState = EnhancerUiState(straightenDegrees = -3.4f)
    assertTrue(tiltState.isStraightenModified)
    assertTrue(tiltState.canResetSessionEdits)
  }

  @Test
  fun `hsl mixer adjusts target hue channel selectively and serializes cleanly`() = runTest {
    val sample = Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
    for (y in 0 until 60) {
      for (x in 0 until 90) {
        val color = when {
          x < 30 -> Color.rgb(45, 110, 225) // blue sky
          x < 60 -> Color.rgb(55, 175, 65)  // green foliage
          else -> Color.rgb(128, 128, 128)  // neutral gray
        }
        sample.setPixel(x, y, color)
      }
    }

    val mixer = com.example.data.HslMixerState().withChannel(
      com.example.data.HslChannel.BLUE,
      com.example.data.HslChannelAdjust(saturation = 0.70f, luminance = -0.65f),
    )
    val roundTrip = com.example.data.HslMixerState.deserialize(mixer.serialize())
    assertEquals(mixer, roundTrip)

    val out = LocalPhotoEnhancer.composeOutput(
      original = sample,
      rawEnhanced = sample,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      hslMixer = mixer,
    )

    val blueBefore = sample.getPixel(15, 30)
    val blueAfter = out.getPixel(15, 30)
    assertTrue(
      "Expected blue channel luminance drop (${Color.blue(blueBefore)} -> ${Color.blue(blueAfter)})",
      Color.blue(blueAfter) < Color.blue(blueBefore) - 40,
    )

    val greenBefore = sample.getPixel(45, 30)
    val greenAfter = out.getPixel(45, 30)
    assertTrue(
      "Expected green pixels to stay preserved",
      kotlin.math.abs(Color.green(greenAfter) - Color.green(greenBefore)) <= 3,
    )

    val grayAfter = out.getPixel(75, 30)
    assertEquals(128, Color.red(grayAfter))
    assertEquals(128, Color.green(grayAfter))
    assertEquals(128, Color.blue(grayAfter))
  }

  @Test
  fun `linear gradient and radial local masks apply smooth local adjustments and update state flags`() = runTest {
    val neutral = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
    for (y in 0 until 100) {
      for (x in 0 until 100) {
        neutral.setPixel(x, y, Color.rgb(130, 130, 130))
      }
    }

    val linear = com.example.data.LinearMaskState(
      enabled = true,
      startX = 0.5f,
      startY = 0.15f,
      endX = 0.5f,
      endY = 0.65f,
      exposure = -0.75f,
      temperature = -0.60f,
    )
    val linearOut = LocalPhotoEnhancer.composeOutput(
      original = neutral,
      rawEnhanced = neutral,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      linearMask = linear,
    )
    val topSkyPx = linearOut.getPixel(50, 8)
    val bottomGroundPx = linearOut.getPixel(50, 92)
    assertTrue("Top of ND gradient should be darkened", Color.red(topSkyPx) < 95)
    assertTrue("Top of ND gradient should be cooled", Color.blue(topSkyPx) > Color.red(topSkyPx))
    assertEquals(130, Color.red(bottomGroundPx))

    val radialInv = com.example.data.RadialMaskState(
      enabled = true,
      centerX = 0.5f,
      centerY = 0.5f,
      radiusX = 0.28f,
      radiusY = 0.28f,
      invert = true,
      exposure = -0.70f,
    )
    val radialOut = LocalPhotoEnhancer.composeOutput(
      original = neutral,
      rawEnhanced = neutral,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      radialMask = radialInv,
    )
    assertEquals(130, Color.red(radialOut.getPixel(50, 50)))
    assertTrue("Inverted radial mask should darken outer corners", Color.red(radialOut.getPixel(5, 5)) < 95)

    // Verify 90-degree rotated elongated radial mask applies vertically along major axis and leaves narrow horizontal side untouched
    val rotatedElongated = com.example.data.RadialMaskState(
      enabled = true,
      centerX = 0.5f,
      centerY = 0.5f,
      radiusX = 0.45f,
      radiusY = 0.14f,
      rotationDegrees = 90f,
      feather = 0.25f,
      exposure = -0.80f,
    )
    val rotatedOut = LocalPhotoEnhancer.composeOutput(
      original = neutral,
      rawEnhanced = neutral,
      faceBoxesNormalized = emptyList(),
      effectStrength = 0f,
      skinSmoothLevel = 0f,
      radialMask = rotatedElongated,
    )
    assertTrue(
      "Rotated 90° radial ellipse should darken pixel (50, 22) along rotated major axis",
      Color.red(rotatedOut.getPixel(50, 22)) < 90,
    )
    assertEquals(
      "Rotated 90° radial ellipse should leave pixel (78, 50) outside rotated minor axis untouched",
      130,
      Color.red(rotatedOut.getPixel(78, 50)),
    )

    assertEquals(-90f, com.example.data.RadialMaskState.normalizeAngle(270f), 0.01f)
    assertEquals(175f, com.example.data.RadialMaskState.normalizeAngle(-185f), 0.01f)
    assertEquals(0f, com.example.data.RadialMaskState.normalizeAngle(0.01f), 0.01f)
    val feathered = rotatedElongated.withParam(com.example.data.LocalMaskParam.FEATHER, 0.42f)
    assertEquals(0.42f, feathered.getParam(com.example.data.LocalMaskParam.FEATHER), 0.001f)

    val maskState = EnhancerUiState(linearMask = linear, hslMixer = com.example.data.HslMixerState().withChannel(com.example.data.HslChannel.RED, com.example.data.HslChannelAdjust(hue = 0.3f)))
    assertTrue(maskState.isLinearMaskModified)
    assertTrue(maskState.isLocalMaskModified)
    assertTrue(maskState.isHslModified)
    assertTrue(maskState.hasProFinishingModifications)
    assertTrue(maskState.hasFineTuneModifications)
    assertTrue(maskState.canResetSessionEdits)
  }

  @Test
  fun `creative frame renderer produces valid outputs across all polaroid torn paper and film templates`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sample = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888)
    for (y in 0 until 180) {
      for (x in 0 until 240) {
        sample.setPixel(x, y, Color.rgb(60 + x / 2, 110 + y / 2, 175))
      }
    }

    com.example.data.CreativeFrameTemplate.entries.forEach { template ->
      val config = com.example.data.CreativeFrameConfig(
        template = template,
        backdrop = com.example.data.FrameBackdrop.AUTO_MATCH,
        canvasAspect = com.example.data.FrameCanvasAspect.FIT_FRAME,
        caption = if (template.supportsCaption) "Sopot • Żółty Kadr 18.12" else "",
        captionFont = com.example.data.FrameCaptionFont.HANDWRITTEN,
        toneFilter = com.example.data.FrameToneFilter.WARM_PRINT,
        cardTiltDegrees = template.defaultTiltDegrees,
      )
      val out = com.example.data.CreativeFrameRenderer.renderFramedBitmap(
        context = context,
        photo = sample,
        config = config,
        targetMaxDimension = 360,
      )
      assertTrue("Expected positive width for ${template.name}", out.width >= 160)
      assertTrue("Expected positive height for ${template.name}", out.height >= 160)
    }

    val storyFrame = com.example.data.CreativeFrameRenderer.renderFramedBitmap(
      context = context,
      photo = sample,
      config = com.example.data.CreativeFrameConfig(
        template = com.example.data.CreativeFrameTemplate.TORN_KRAFT_COLLAGE,
        backdrop = com.example.data.FrameBackdrop.BLURRED_PHOTO,
        canvasAspect = com.example.data.FrameCanvasAspect.STORY_9_16,
        creativeEffect = com.example.data.FrameCreativeEffect.LEAF_SHADOW,
        cornerAccent = com.example.data.FrameCornerAccent.BOTANICAL_SPRIG,
        cardScale = 0.80f,
      ),
      targetMaxDimension = 640,
    )
    assertEquals(640, storyFrame.height)
    assertEquals(360, storyFrame.width)

    com.example.data.FrameBackdrop.entries.forEach { bg ->
      val effect = com.example.data.FrameCreativeEffect.entries[bg.ordinal % com.example.data.FrameCreativeEffect.entries.size]
      val accent = com.example.data.FrameCornerAccent.entries[bg.ordinal % com.example.data.FrameCornerAccent.entries.size]
      val tone = com.example.data.FrameToneFilter.entries[bg.ordinal % com.example.data.FrameToneFilter.entries.size]
      val themed = com.example.data.CreativeFrameRenderer.renderFramedBitmap(
        context = context,
        photo = sample,
        config = com.example.data.CreativeFrameConfig(
          template = com.example.data.CreativeFrameTemplate.POLAROID_CLASSIC,
          backdrop = bg,
          canvasAspect = com.example.data.FrameCanvasAspect.IG_PORTRAIT,
          creativeEffect = effect,
          cornerAccent = accent,
          toneFilter = tone,
          cardScale = 0.82f,
        ),
        targetMaxDimension = 400,
      )
      assertEquals(400, themed.height)
      assertEquals(320, themed.width)
    }
  }

  @Test
  fun halationAndBloomWarmsHighlightNeighborhood() = runTest {
    val w = 48
    val h = 48
    val pixels = IntArray(w * h) { Color.rgb(30, 32, 36) }
    // Bright light source right in the center
    for (y in 20..28) {
      for (x in 20..28) {
        pixels[y * w + x] = Color.rgb(255, 255, 252)
      }
    }
    com.example.data.AnalogAndGradingProcessor.applyHalationAndBloomInPlace(
      pixels = pixels,
      width = w,
      height = h,
      halationLevel = 0.85f,
    )
    // Nearby pixel just outside the bright core should receive warm red-biased glow
    val haloPixel = pixels[24 * w + 31]
    assertTrue("Expected warm red halation lift", Color.red(haloPixel) > Color.blue(haloPixel) + 8)
    assertTrue("Expected brighter red around highlight", Color.red(haloPixel) > 38)
    // Far corner should remain virtually untouched
    val cornerPixel = pixels[0]
    assertTrue("Expected dark corner untouched", kotlin.math.abs(Color.red(cornerPixel) - 30) <= 2)
  }

  @Test
  fun colorGradingShiftsShadowsAndHighlightsAndRoundTrips() = runTest {
    val state = com.example.data.ColorGradingState(
      shadows = com.example.data.ColorWheelShift(hueDegrees = 210f, saturation = 0.7f, luminance = -0.1f),
      midtones = com.example.data.ColorWheelShift(hueDegrees = 35f, saturation = 0.25f, luminance = 0f),
      highlights = com.example.data.ColorWheelShift(hueDegrees = 25f, saturation = 0.65f, luminance = 0.1f),
      balance = 0.2f,
    )
    val restored = com.example.data.ColorGradingState.deserialize(state.serialize())
    assertTrue(restored.isModified)
    assertEquals(210f, restored.shadows.hueDegrees, 0.5f)
    assertEquals(0.7f, restored.shadows.saturation, 0.01f)
    assertEquals(0.2f, restored.balance, 0.01f)

    val pixels = intArrayOf(
      Color.rgb(36, 36, 36), // shadow
      Color.rgb(220, 220, 220), // highlight
    )
    com.example.data.AnalogAndGradingProcessor.applyColorGradingInPlace(
      pixels = pixels,
      width = 2,
      height = 1,
      grading = restored,
    )
    assertTrue("Expected cool blue shift in shadows", Color.blue(pixels[0]) > Color.red(pixels[0]))
    assertTrue("Expected warm red shift in highlights", Color.red(pixels[1]) > Color.blue(pixels[1]))
  }

  @Test
  fun photoExifInfoAndCollageTemplatesRenderCleanly() {
    val exif = com.example.data.PhotoExifInfo(
      cameraLabel = "Leica Q3",
      focalLengthMm = "28 mm",
      aperture = "f/2.0",
      shutterSpeed = "1/500 s",
      iso = "ISO 100",
      dateTaken = "20.12.2026",
    )
    assertTrue(exif.hasAnyTag)
    assertEquals("Leica Q3", exif.formattedCameraLine())
    assertTrue(exif.formattedSettingsLine().contains("28 mm"))
    assertTrue(exif.formattedSettingsLine().contains("f/2.0"))

    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val p1 = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(210, 140, 100)) }
    val p2 = Bitmap.createBitmap(90, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(90, 150, 200)) }
    val p3 = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(120, 180, 110)) }
    val p4 = Bitmap.createBitmap(120, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(160, 120, 190)) }
    val gallery = listOf(p1, p2, p3, p4)

    val targets = listOf(
      com.example.data.CreativeFrameTemplate.EXIF_GALLERY_CARD,
      com.example.data.CreativeFrameTemplate.COLLAGE_FLATLAY_DUO,
      com.example.data.CreativeFrameTemplate.COLLAGE_FLATLAY_TRIO,
      com.example.data.CreativeFrameTemplate.COLLAGE_FLATLAY_QUAD,
      com.example.data.CreativeFrameTemplate.COLLAGE_PHOTOBOOTH_STRIP,
      com.example.data.CreativeFrameTemplate.COLLAGE_CONTACT_SHEET,
    )
    targets.forEach { tpl ->
      val bmp = com.example.data.CreativeFrameRenderer.renderFramedBitmap(
        context = context,
        photos = gallery,
        config = com.example.data.CreativeFrameConfig(
          template = tpl,
          caption = tpl.sampleCaption,
          exifInfo = exif,
        ),
        targetMaxDimension = 420,
      )
      assertTrue("Expected positive dimensions for ${tpl.name}", bmp.width >= 160 && bmp.height >= 160)
    }
  }

  @Test
  fun seasonalBackdropsAndAllCaptionFontsRenderCleanly() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val sample = Bitmap.createBitmap(120, 100, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.rgb(180, 140, 110))
    }
    val seasonal = listOf(
      com.example.data.FrameBackdrop.WINTER_SNOW,
      com.example.data.FrameBackdrop.WINTER_KNIT,
      com.example.data.FrameBackdrop.AUTUMN_LEAVES,
      com.example.data.FrameBackdrop.AUTUMN_WOOD,
    )
    com.example.data.FrameCaptionFont.entries.forEachIndexed { idx, font ->
      val bg = seasonal[idx % seasonal.size]
      val bmp = com.example.data.CreativeFrameRenderer.renderFramedBitmap(
        context = context,
        photo = sample,
        config = com.example.data.CreativeFrameConfig(
          template = com.example.data.CreativeFrameTemplate.POLAROID_CLASSIC,
          backdrop = bg,
          caption = "Jesień i Zima • ąćęłńóśźż",
          captionFont = font,
        ),
        targetMaxDimension = 380,
      )
      assertTrue("Expected valid bitmap for ${font.name} on ${bg.name}", bmp.width >= 160 && bmp.height >= 160)
    }
  }
}
