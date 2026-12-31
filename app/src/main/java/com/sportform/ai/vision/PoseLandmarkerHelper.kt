package com.sportform.ai.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.sportform.ai.model.LandmarkPoint
import com.sportform.ai.model.PoseModelTier

/**
 * Optimized wrapper around MediaPipe PoseLandmarker (33 3D landmarks) running in LIVE_STREAM mode.
 * Defaults to the higher-accuracy BlazePose FULL pretrained weights (pose_landmarker_full.task)
 * with live switching to LITE, GPU->CPU delegate fallback, and forgiving confidence thresholds
 * so tracking stays locked smoothly on real phone cameras.
 */
class PoseLandmarkerHelper(
    private val context: Context,
    initialTier: PoseModelTier = PoseModelTier.FULL,
    private val onLandmarksDetected: (landmarks: List<LandmarkPoint>, timestampMs: Long, inferenceMs: Long) -> Unit,
    private val onSurfaceBitmapReady: (bitmap: Bitmap, timestampMs: Long) -> Unit,
    private val onError: (String) -> Unit,
) {
    @Volatile
    private var poseLandmarker: PoseLandmarker? = null

    var activeTier: PoseModelTier = initialTier
        private set

    init {
        setupLandmarker(tier = initialTier, preferGpu = true)
    }

    fun switchModelTier(tier: PoseModelTier) {
        if (tier == activeTier && poseLandmarker != null) return
        val old = poseLandmarker
        poseLandmarker = null
        try {
            old?.close()
        } catch (_: Exception) {
        }
        activeTier = tier
        setupLandmarker(tier = tier, preferGpu = true)
    }

    private fun setupLandmarker(tier: PoseModelTier, preferGpu: Boolean) {
        try {
            val delegate = if (preferGpu) Delegate.GPU else Delegate.CPU
            val baseOptions = BaseOptions.builder()
                .setDelegate(delegate)
                .setModelAssetPath(tier.assetPath)
                .build()

            // Forgiving real-world confidence thresholds prevent jittery dropouts in dim rooms or side views.
            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.40f)
                .setMinPosePresenceConfidence(0.40f)
                .setMinTrackingConfidence(0.40f)
                .setResultListener { result, _ -> handleResult(result) }
                .setErrorListener { error ->
                    Log.e(TAG, "MediaPipe error: ${error.message}", error)
                    onError(error.message ?: "Pose tracking error")
                }
                .build()

            poseLandmarker = PoseLandmarker.createFromOptions(context, options)
            Log.i(TAG, "Loaded ${tier.assetPath} using ${if (preferGpu) "GPU" else "CPU"} delegate")
        } catch (e: Exception) {
            if (preferGpu) {
                Log.w(TAG, "GPU delegate unavailable for ${tier.label}, falling back to CPU", e)
                setupLandmarker(tier = tier, preferGpu = false)
            } else {
                Log.e(TAG, "Failed to initialize PoseLandmarker (${tier.label})", e)
                onError("Could not initialize pose model: ${e.message}")
            }
        }
    }

    fun detectLiveStream(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        val landmarker = poseLandmarker
        if (landmarker == null) {
            imageProxy.close()
            return
        }

        val frameTimeMs = SystemClock.uptimeMillis()
        try {
            val rawBitmap = imageProxy.toBitmap()
            val rotated = rotateAndMirror(
                bitmap = rawBitmap,
                rotationDegrees = imageProxy.imageInfo.rotationDegrees.toFloat(),
                mirrorHorizontally = isFrontCamera,
            )

            onSurfaceBitmapReady(rotated, frameTimeMs)

            val mpImage: MPImage = BitmapImageBuilder(rotated).build()
            landmarker.detectAsync(mpImage, frameTimeMs)
        } catch (e: Exception) {
            Log.e(TAG, "Frame analysis failed", e)
        } finally {
            imageProxy.close()
        }
    }

    private fun handleResult(result: PoseLandmarkerResult) {
        val nowMs = SystemClock.uptimeMillis()
        val inferenceMs = (nowMs - result.timestampMs()).coerceAtLeast(0L)
        val firstPose = result.landmarks().firstOrNull()
        val points = firstPose?.map { lm ->
            LandmarkPoint(
                x = lm.x(),
                y = lm.y(),
                z = lm.z(),
                visibility = lm.visibility().orElse(1f),
            )
        } ?: emptyList()

        onLandmarksDetected(points, result.timestampMs(), inferenceMs)
    }

    private fun rotateAndMirror(
        bitmap: Bitmap,
        rotationDegrees: Float,
        mirrorHorizontally: Boolean,
    ): Bitmap {
        val matrix = Matrix().apply {
            postRotate(rotationDegrees)
            if (mirrorHorizontally) {
                postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
            }
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun close() {
        try {
            poseLandmarker?.close()
        } catch (_: Exception) {
        }
        poseLandmarker = null
    }

    companion object {
        private const val TAG = "PoseLandmarkerHelper"
    }
}
