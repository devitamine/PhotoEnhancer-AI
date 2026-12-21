package com.example.data

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

enum class ScenePreset(val label: String) {
    AUTO("Auto"),
    DSLR("DSLR"),
    DAYLIGHT("Daylight"),
    NIGHT("Night"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
    FOOD("Food"),
}

enum class LightingCondition {
    DAYLIGHT,
    NIGHT,
}

enum class SubjectType {
    PORTRAIT,
    LANDSCAPE,
    FOOD,
    GENERAL,
}

data class NormalizedEllipse(
    val cx: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
)

data class SubjectSegmentationMask(
    val width: Int,
    val height: Int,
    val alpha: FloatArray,
) {
    fun sample(xNorm: Float, yNorm: Float): Float {
        if (width <= 0 || height <= 0 || alpha.isEmpty()) return 0f
        val fx = xNorm.coerceIn(0f, 1f) * (width - 1)
        val fy = yNorm.coerceIn(0f, 1f) * (height - 1)
        val x0 = fx.toInt().coerceIn(0, width - 1)
        val y0 = fy.toInt().coerceIn(0, height - 1)
        val x1 = min(x0 + 1, width - 1)
        val y1 = min(y0 + 1, height - 1)
        val tx = fx - x0
        val ty = fy - y0
        val r0 = y0 * width
        val r1 = y1 * width
        val top = alpha[r0 + x0] + (alpha[r0 + x1] - alpha[r0 + x0]) * tx
        val bot = alpha[r1 + x0] + (alpha[r1 + x1] - alpha[r1 + x0]) * tx
        return top + (bot - top) * ty
    }
}

data class FaceSkinProfile(
    val boundingBox: RectF,
    val exclusionZones: List<NormalizedEllipse>,
    val noseCenterNormalized: PointF? = null,
    val interEyeDistanceNormalized: Float? = null,
    val eyeZones: List<NormalizedEllipse> = emptyList(),
    val underEyeZones: List<NormalizedEllipse> = emptyList(),
    val browZones: List<NormalizedEllipse> = emptyList(),
    val lipZones: List<NormalizedEllipse> = emptyList(),
    val hairZone: NormalizedEllipse? = null,
    val foreheadTopYNormalized: Float? = null,
)

data class SceneAnalysis(
    val lighting: LightingCondition,
    val subject: SubjectType,
    val faceCount: Int,
    val faceBoxesNormalized: List<RectF>,
    val faceSkinProfiles: List<FaceSkinProfile> = emptyList(),
    val subjectMask: SubjectSegmentationMask? = null,
    val isBacklitSubject: Boolean = false,
    val meanLuminance: Float,
    val darkPixelRatio: Float,
    val skyRatio: Float,
    val foliageRatio: Float,
) {
    val recommendedPreset: ScenePreset
        get() = when {
            lighting == LightingCondition.NIGHT && subject != SubjectType.PORTRAIT -> ScenePreset.NIGHT
            subject == SubjectType.PORTRAIT -> ScenePreset.PORTRAIT
            subject == SubjectType.FOOD -> ScenePreset.FOOD
            subject == SubjectType.LANDSCAPE -> ScenePreset.LANDSCAPE
            lighting == LightingCondition.NIGHT -> ScenePreset.NIGHT
            else -> ScenePreset.DAYLIGHT
        }

    fun summaryLabel(): String {
        val lightStr = if (lighting == LightingCondition.NIGHT) "Night" else "Daylight"
        val subjectStr = when (subject) {
            SubjectType.PORTRAIT -> if (faceCount == 1) "Portrait (1 face)" else "Portrait ($faceCount faces)"
            SubjectType.LANDSCAPE -> "Landscape"
            SubjectType.FOOD -> "Food"
            SubjectType.GENERAL -> "General"
        }
        return "$lightStr • $subjectStr"
    }
}

object SceneAnalyzer {

    private const val TAG = "SceneAnalyzer"

    suspend fun analyze(bitmap: Bitmap): SceneAnalysis = withContext(Dispatchers.Default) {
        val sample = createAnalysisSample(bitmap, maxDim = 640)
        val faceProfiles = detectFacesNormalized(sample)
        val faces = faceProfiles.map { it.boundingBox }
        val subjectMask = detectSubjectSegmentationMask(sample, faces)
        val width = sample.width
        val height = sample.height
        val total = width * height
        val pixels = IntArray(total)
        sample.getPixels(pixels, 0, width, 0, 0, width, height)

        var sumLuma = 0.0
        var darkPixels = 0
        var topSkyPixels = 0
        val topHalfTotal = (height / 2) * width
        var foliagePixels = 0
        var warmFoodPixels = 0
        var subjectLumaSum = 0.0
        var subjectCount = 0
        var bgLumaSum = 0.0
        var bgCount = 0
        val invMaxX = 1f / max(1, width - 1).toFloat()
        val invMaxY = 1f / max(1, height - 1).toFloat()

        for (y in 0 until height) {
            val rowOffset = y * width
            val isTopHalf = y < height / 2
            val yNorm = y * invMaxY
            for (x in 0 until width) {
                val c = pixels[rowOffset + x]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF

                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                sumLuma += luma
                if (luma < 52f) darkPixels++

                if (subjectMask != null) {
                    val fg = subjectMask.sample(x * invMaxX, yNorm)
                    if (fg > 0.65f) {
                        subjectLumaSum += luma
                        subjectCount++
                    } else if (fg < 0.25f) {
                        bgLumaSum += luma
                        bgCount++
                    }
                }

                // Blue/cyan sky or bright soft overcast sky in upper half
                if (isTopHalf && b > r + 14 && b >= g - 8 && luma > 75f) {
                    topSkyPixels++
                }
                // Natural greens / foliage / earth tones
                if (g > r + 8 && g > b + 6 && luma in 30f..215f) {
                    foliagePixels++
                }
                // Warm appetizing reds, oranges, and golden tones typical of plated dishes
                if (r > b + 28 && r >= g - 6 && luma in 45f..225f) {
                    warmFoodPixels++
                }
            }
        }

        if (sample !== bitmap) {
            sample.recycle()
        }

        val meanLuma = (sumLuma / total).toFloat()
        val darkRatio = darkPixels.toFloat() / total.toFloat()
        val skyRatio = if (topHalfTotal > 0) topSkyPixels.toFloat() / topHalfTotal.toFloat() else 0f
        val foliageRatio = foliagePixels.toFloat() / total.toFloat()
        val warmFoodRatio = warmFoodPixels.toFloat() / total.toFloat()

        val isBacklit = if (subjectCount > 64 && bgCount > 64) {
            val subjMean = (subjectLumaSum / subjectCount).toFloat()
            val bgMean = (bgLumaSum / bgCount).toFloat()
            (bgMean - subjMean > 18f) || (subjMean < 95f && bgMean > 132f)
        } else {
            false
        }

        val lighting = if (meanLuma < 86f || darkRatio > 0.46f) {
            LightingCondition.NIGHT
        } else {
            LightingCondition.DAYLIGHT
        }

        // Largest face area ratio helps distinguish a true portrait from a tiny distant figure in a landscape
        val maxFaceAreaRatio = faces.maxOfOrNull { it.width() * it.height() } ?: 0f
        val subject = when {
            faces.isNotEmpty() && maxFaceAreaRatio >= 0.008f -> SubjectType.PORTRAIT
            skyRatio > 0.16f || foliageRatio > 0.18f || (skyRatio + foliageRatio) > 0.25f ->
                SubjectType.LANDSCAPE
            warmFoodRatio > 0.26f && skyRatio < 0.08f ->
                SubjectType.FOOD
            else -> SubjectType.GENERAL
        }

        SceneAnalysis(
            lighting = lighting,
            subject = subject,
            faceCount = faces.size,
            faceBoxesNormalized = faces,
            faceSkinProfiles = faceProfiles,
            subjectMask = subjectMask,
            isBacklitSubject = isBacklit,
            meanLuminance = meanLuma,
            darkPixelRatio = darkRatio,
            skyRatio = skyRatio,
            foliageRatio = foliageRatio,
        )
    }

    private suspend fun detectSubjectSegmentationMask(
        bitmap: Bitmap,
        faceBoxesNormalized: List<RectF>,
    ): SubjectSegmentationMask? {
        return try {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            val segmenter = Segmentation.getClient(options)
            val image = InputImage.fromBitmap(bitmap, 0)

            suspendCancellableCoroutine { continuation ->
                segmenter.process(image)
                    .addOnSuccessListener { mask ->
                        val srcW = mask.width
                        val srcH = mask.height
                        if (srcW <= 0 || srcH <= 0) {
                            segmenter.close()
                            if (continuation.isActive) continuation.resume(null)
                            return@addOnSuccessListener
                        }
                        val buf = mask.buffer
                        buf.rewind()
                        val srcTotal = srcW * srcH
                        val stride = if (max(srcW, srcH) > 360) 2 else 1
                        val mw = max(1, (srcW + stride - 1) / stride)
                        val mh = max(1, (srcH + stride - 1) / stride)
                        val raw = FloatArray(mw * mh)
                        var fgPixels = 0
                        if (stride == 1) {
                            for (i in 0 until srcTotal) {
                                val conf = buf.float.coerceIn(0f, 1f)
                                raw[i] = conf
                                if (conf > 0.45f) fgPixels++
                            }
                        } else {
                            val full = FloatArray(srcTotal)
                            for (i in 0 until srcTotal) {
                                full[i] = buf.float.coerceIn(0f, 1f)
                            }
                            for (dy in 0 until mh) {
                                val sy = (dy * stride).coerceIn(0, srcH - 1)
                                val srcRow = sy * srcW
                                val dstRow = dy * mw
                                for (dx in 0 until mw) {
                                    val sx = (dx * stride).coerceIn(0, srcW - 1)
                                    val conf = full[srcRow + sx]
                                    raw[dstRow + dx] = conf
                                    if (conf > 0.45f) fgPixels++
                                }
                            }
                        }
                        segmenter.close()

                        val fgRatio = fgPixels.toFloat() / (mw * mh).toFloat()
                        if (fgRatio < 0.025f && faceBoxesNormalized.isEmpty()) {
                            if (continuation.isActive) continuation.resume(null)
                            return@addOnSuccessListener
                        }

                        // Protect ONLY the strict inner face core (eyes/nose/mouth) so outer cheek/jaw/hair
                        // contours remain driven strictly by segmentation edges instead of a circular halo.
                        for (box in faceBoxesNormalized) {
                            val startX = (box.left * mw).toInt().coerceIn(0, mw - 1)
                            val endX = (box.right * mw).toInt().coerceIn(0, mw - 1)
                            val startY = (box.top * mh).toInt().coerceIn(0, mh - 1)
                            val endY = (box.bottom * mh).toInt().coerceIn(0, mh - 1)
                            val cx = (startX + endX) * 0.5f
                            val cy = (startY + endY) * 0.5f
                            val rx = max(2f, (endX - startX) * 0.34f)
                            val ry = max(2f, (endY - startY) * 0.40f)
                            for (y in startY..endY) {
                                val dy = (y - cy) / ry
                                val row = y * mw
                                for (x in startX..endX) {
                                    val dx = (x - cx) / rx
                                    val d = kotlin.math.sqrt(dx * dx + dy * dy)
                                    if (d < 1f) {
                                        val guard = if (d <= 0.65f) 0.98f else 0.98f * (1f - (d - 0.65f) / 0.35f)
                                        val idx = row + x
                                        if (guard > raw[idx]) raw[idx] = guard
                                    }
                                }
                            }
                        }

                        if (continuation.isActive) {
                            continuation.resume(SubjectSegmentationMask(mw, mh, raw))
                        }
                    }
                    .addOnFailureListener { err ->
                        Log.w(TAG, "ML Kit selfie segmentation failed", err)
                        segmenter.close()
                        if (continuation.isActive) continuation.resume(null)
                    }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "ML Kit segmentation unavailable: ${t.message}")
            null
        }
    }

    private suspend fun detectFacesNormalized(bitmap: Bitmap): List<FaceSkinProfile> {
        return try {
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setMinFaceSize(0.06f)
                .build()
            val detector = FaceDetection.getClient(options)
            val image = InputImage.fromBitmap(bitmap, 0)

            suspendCancellableCoroutine { continuation ->
                detector.process(image)
                    .addOnSuccessListener { detectedFaces ->
                        val w = bitmap.width.toFloat().coerceAtLeast(1f)
                        val h = bitmap.height.toFloat().coerceAtLeast(1f)
                        val profiles = detectedFaces.map { face ->
                            buildFaceSkinProfile(face, w, h)
                        }
                        detector.close()
                        if (continuation.isActive) continuation.resume(profiles)
                    }
                    .addOnFailureListener { err ->
                        Log.w(TAG, "ML Kit face detection failed; continuing without face boxes", err)
                        detector.close()
                        if (continuation.isActive) continuation.resume(emptyList())
                    }
            }
        } catch (t: Throwable) {
            // Graceful fallback in JVM unit tests or environments without ML Kit native runtime
            Log.w(TAG, "ML Kit unavailable in current runtime: ${t.message}")
            emptyList()
        }
    }

    private fun buildFaceSkinProfile(face: Face, imgW: Float, imgH: Float): FaceSkinProfile {
        val b = face.boundingBox
        val box = RectF(
            (b.left / imgW).coerceIn(0f, 1f),
            (b.top / imgH).coerceIn(0f, 1f),
            (b.right / imgW).coerceIn(0f, 1f),
            (b.bottom / imgH).coerceIn(0f, 1f),
        )
        val bw = box.width().coerceAtLeast(0.02f)
        val bh = box.height().coerceAtLeast(0.02f)
        val exclusions = ArrayList<NormalizedEllipse>(8)
        val eyeZones = ArrayList<NormalizedEllipse>(2)
        val underEyeZones = ArrayList<NormalizedEllipse>(2)
        val browZones = ArrayList<NormalizedEllipse>(2)
        val lipZones = ArrayList<NormalizedEllipse>(1)

        fun createContourEllipse(
            points: List<PointF>,
            padX: Float,
            padY: Float,
            minRx: Float,
            minRy: Float,
        ): NormalizedEllipse? {
            if (points.isEmpty()) return null
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (pt in points) {
                val nx = (pt.x / imgW).coerceIn(0f, 1f)
                val ny = (pt.y / imgH).coerceIn(0f, 1f)
                if (nx < minX) minX = nx
                if (nx > maxX) maxX = nx
                if (ny < minY) minY = ny
                if (ny > maxY) maxY = ny
            }
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = max((maxX - minX) * 0.5f * padX, minRx)
            val ry = max((maxY - minY) * 0.5f * padY, minRy)
            return NormalizedEllipse(cx, cy, rx, ry)
        }

        fun addContourEllipse(
            points: List<PointF>,
            padX: Float,
            padY: Float,
            minRx: Float,
            minRy: Float,
            targetBucket: MutableList<NormalizedEllipse>? = null,
        ): Boolean {
            val ellipse = createContourEllipse(points, padX, padY, minRx, minRy) ?: return false
            exclusions += ellipse
            targetBucket?.add(ellipse)
            return true
        }

        fun centroidOf(points: List<PointF>): PointF? {
            if (points.isEmpty()) return null
            var sx = 0f
            var sy = 0f
            for (pt in points) {
                sx += (pt.x / imgW).coerceIn(0f, 1f)
                sy += (pt.y / imgH).coerceIn(0f, 1f)
            }
            return PointF(sx / points.size, sy / points.size)
        }

        // 1. Eyes, Eyelashes & Under-Eye Tear-Trough Zones
        val leftEyeContour = face.getContour(FaceContour.LEFT_EYE)?.points.orEmpty()
        val leftEyeLandmarkPt = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val leftEyeSkinEx = createContourEllipse(
            leftEyeContour,
            padX = 1.48f,
            padY = 2.05f,
            minRx = bw * 0.14f,
            minRy = bh * 0.085f,
        )
        if (leftEyeSkinEx != null) {
            exclusions += leftEyeSkinEx
            val tightEye = createContourEllipse(
                leftEyeContour,
                padX = 1.24f,
                padY = 1.55f,
                minRx = bw * 0.105f,
                minRy = bh * 0.055f,
            )!!
            eyeZones += tightEye
            underEyeZones += NormalizedEllipse(
                cx = tightEye.cx,
                cy = (tightEye.cy + tightEye.ry * 1.45f).coerceIn(0f, 1f),
                rx = tightEye.rx * 1.12f,
                ry = tightEye.ry * 0.78f,
            )
        } else {
            leftEyeLandmarkPt?.let { pt ->
                val ex = (pt.x / imgW).coerceIn(0f, 1f)
                val ey = (pt.y / imgH).coerceIn(0f, 1f)
                exclusions += NormalizedEllipse(ex, ey, bw * 0.17f, bh * 0.105f)
                exclusions += NormalizedEllipse(ex, (ey - bh * 0.085f).coerceIn(0f, 1f), bw * 0.18f, bh * 0.055f)
                val tightEye = NormalizedEllipse(ex, ey, bw * 0.115f, bh * 0.062f)
                eyeZones += tightEye
                underEyeZones += NormalizedEllipse(
                    cx = ex,
                    cy = (ey + tightEye.ry * 1.45f).coerceIn(0f, 1f),
                    rx = tightEye.rx * 1.12f,
                    ry = tightEye.ry * 0.78f,
                )
            }
        }

        val rightEyeContour = face.getContour(FaceContour.RIGHT_EYE)?.points.orEmpty()
        val rightEyeLandmarkPt = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val rightEyeSkinEx = createContourEllipse(
            rightEyeContour,
            padX = 1.48f,
            padY = 2.05f,
            minRx = bw * 0.14f,
            minRy = bh * 0.085f,
        )
        if (rightEyeSkinEx != null) {
            exclusions += rightEyeSkinEx
            val tightEye = createContourEllipse(
                rightEyeContour,
                padX = 1.24f,
                padY = 1.55f,
                minRx = bw * 0.105f,
                minRy = bh * 0.055f,
            )!!
            eyeZones += tightEye
            underEyeZones += NormalizedEllipse(
                cx = tightEye.cx,
                cy = (tightEye.cy + tightEye.ry * 1.45f).coerceIn(0f, 1f),
                rx = tightEye.rx * 1.12f,
                ry = tightEye.ry * 0.78f,
            )
        } else {
            rightEyeLandmarkPt?.let { pt ->
                val ex = (pt.x / imgW).coerceIn(0f, 1f)
                val ey = (pt.y / imgH).coerceIn(0f, 1f)
                exclusions += NormalizedEllipse(ex, ey, bw * 0.17f, bh * 0.105f)
                exclusions += NormalizedEllipse(ex, (ey - bh * 0.085f).coerceIn(0f, 1f), bw * 0.18f, bh * 0.055f)
                val tightEye = NormalizedEllipse(ex, ey, bw * 0.115f, bh * 0.062f)
                eyeZones += tightEye
                underEyeZones += NormalizedEllipse(
                    cx = ex,
                    cy = (ey + tightEye.ry * 1.45f).coerceIn(0f, 1f),
                    rx = tightEye.rx * 1.12f,
                    ry = tightEye.ry * 0.78f,
                )
            }
        }

        val leftEyeCenter = centroidOf(leftEyeContour) ?: leftEyeLandmarkPt?.let {
            PointF((it.x / imgW).coerceIn(0f, 1f), (it.y / imgH).coerceIn(0f, 1f))
        }
        val rightEyeCenter = centroidOf(rightEyeContour) ?: rightEyeLandmarkPt?.let {
            PointF((it.x / imgW).coerceIn(0f, 1f), (it.y / imgH).coerceIn(0f, 1f))
        }
        val interEyeDistance = if (leftEyeCenter != null && rightEyeCenter != null) {
            kotlin.math.hypot(rightEyeCenter.x - leftEyeCenter.x, rightEyeCenter.y - leftEyeCenter.y)
        } else {
            null
        }

        // 2. Eyebrows
        val leftBrowPts = face.getContour(FaceContour.LEFT_EYEBROW_TOP)?.points.orEmpty() +
            face.getContour(FaceContour.LEFT_EYEBROW_BOTTOM)?.points.orEmpty()
        addContourEllipse(leftBrowPts, padX = 1.24f, padY = 1.75f, minRx = bw * 0.14f, minRy = bh * 0.050f, targetBucket = browZones)

        val rightBrowPts = face.getContour(FaceContour.RIGHT_EYEBROW_TOP)?.points.orEmpty() +
            face.getContour(FaceContour.RIGHT_EYEBROW_BOTTOM)?.points.orEmpty()
        addContourEllipse(rightBrowPts, padX = 1.24f, padY = 1.75f, minRx = bw * 0.14f, minRy = bh * 0.050f, targetBucket = browZones)

        // 3. Nose Bridge & Nostrils / Alar Creases
        val noseBridgePts = face.getContour(FaceContour.NOSE_BRIDGE)?.points.orEmpty()
        addContourEllipse(noseBridgePts, padX = 2.10f, padY = 1.15f, minRx = bw * 0.095f, minRy = bh * 0.13f)

        val noseBottomPts = face.getContour(FaceContour.NOSE_BOTTOM)?.points.orEmpty()
        val noseLandmarkPt = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
        if (!addContourEllipse(noseBottomPts, padX = 1.38f, padY = 1.90f, minRx = bw * 0.15f, minRy = bh * 0.095f)) {
            noseLandmarkPt?.let { pt ->
                val nx = (pt.x / imgW).coerceIn(0f, 1f)
                val ny = (pt.y / imgH).coerceIn(0f, 1f)
                exclusions += NormalizedEllipse(nx, ny, bw * 0.17f, bh * 0.11f)
                exclusions += NormalizedEllipse(nx, (ny - bh * 0.14f).coerceIn(0f, 1f), bw * 0.095f, bh * 0.14f)
            }
        }
        val noseBottomCentroid = centroidOf(noseBottomPts)
        val noseBridgeTipCentroid = if (noseBridgePts.isNotEmpty()) {
            centroidOf(listOf(noseBridgePts.last()))
        } else {
            null
        }
        val noseCenter = when {
            noseBottomCentroid != null && noseBridgeTipCentroid != null -> PointF(
                noseBottomCentroid.x * 0.55f + noseBridgeTipCentroid.x * 0.45f,
                noseBottomCentroid.y * 0.55f + noseBridgeTipCentroid.y * 0.45f,
            )
            noseBottomCentroid != null -> noseBottomCentroid
            noseBridgeTipCentroid != null -> noseBridgeTipCentroid
            noseLandmarkPt != null -> PointF(
                (noseLandmarkPt.x / imgW).coerceIn(0f, 1f),
                (noseLandmarkPt.y / imgH).coerceIn(0f, 1f),
            )
            else -> null
        }

        // 4. Lips & Mouth Corners
        val lipPoints = face.getContour(FaceContour.UPPER_LIP_TOP)?.points.orEmpty() +
            face.getContour(FaceContour.UPPER_LIP_BOTTOM)?.points.orEmpty() +
            face.getContour(FaceContour.LOWER_LIP_TOP)?.points.orEmpty() +
            face.getContour(FaceContour.LOWER_LIP_BOTTOM)?.points.orEmpty()
        if (!addContourEllipse(lipPoints, padX = 1.24f, padY = 1.48f, minRx = bw * 0.19f, minRy = bh * 0.09f, targetBucket = lipZones)) {
            val mLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
            val mRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
            val mBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position
            val mouthPts = listOfNotNull(mLeft, mRight, mBottom)
            addContourEllipse(mouthPts, padX = 1.28f, padY = 1.65f, minRx = bw * 0.21f, minRy = bh * 0.105f, targetBucket = lipZones)
        }

        // 5. Hair Crown Envelope & Forehead Line (for Neural hair-strand detail & offline hair thickening)
        val faceOvalPoints = face.getContour(FaceContour.FACE)?.points.orEmpty()
        val ovalTopY = faceOvalPoints
            .minOfOrNull { (it.y / imgH).coerceIn(0f, 1f) }
        val hairZone = NormalizedEllipse(
            cx = (box.left + box.right) * 0.5f,
            cy = (box.top + bh * 0.04f).coerceIn(0f, 1f),
            rx = bw * 0.76f,
            ry = bh * 0.48f,
        )

        return FaceSkinProfile(
            boundingBox = box,
            exclusionZones = exclusions,
            noseCenterNormalized = noseCenter,
            interEyeDistanceNormalized = interEyeDistance,
            eyeZones = eyeZones,
            underEyeZones = underEyeZones,
            browZones = browZones,
            lipZones = lipZones,
            hairZone = hairZone,
            foreheadTopYNormalized = ovalTopY,
        )
    }

    private fun createAnalysisSample(source: Bitmap, maxDim: Int): Bitmap {
        val longest = max(source.width, source.height)
        val usable = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        if (longest <= maxDim) return usable
        val scale = maxDim.toFloat() / longest.toFloat()
        val targetW = max(1, (usable.width * scale).toInt())
        val targetH = max(1, (usable.height * scale).toInt())
        val scaled = Bitmap.createScaledBitmap(usable, targetW, targetH, true)
        if (usable !== source) usable.recycle()
        return scaled
    }
}
