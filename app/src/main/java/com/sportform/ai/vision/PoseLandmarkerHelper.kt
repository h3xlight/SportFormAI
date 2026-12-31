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

/**
 * Optimized wrapper around MediaPipe PoseLandmarker (33 3D landmarks) running in LIVE_STREAM mode.
 * Attempts GPU delegate first for low latency and cleanly falls back to CPU if unavailable.
 */
class PoseLandmarkerHelper(
    private val context: Context,
    private val onLandmarksDetected: (landmarks: List<LandmarkPoint>, timestampMs: Long, inferenceMs: Long) -> Unit,
    private val onSurfaceBitmapReady: (bitmap: Bitmap, timestampMs: Long) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var poseLandmarker: PoseLandmarker? = null

    init {
        setupLandmarker(preferGpu = true)
    }

    private fun setupLandmarker(preferGpu: Boolean) {
        try {
            val delegate = if (preferGpu) Delegate.GPU else Delegate.CPU
            val baseOptions = BaseOptions.builder()
                .setDelegate(delegate)
                .setModelAssetPath(MODEL_ASSET_PATH)
                .build()

            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.55f)
                .setMinPosePresenceConfidence(0.55f)
                .setMinTrackingConfidence(0.55f)
                .setResultListener { result, _ -> handleResult(result) }
                .setErrorListener { error ->
                    Log.e(TAG, "MediaPipe error: ${error.message}", error)
                    onError(error.message ?: "Pose tracking error")
                }
                .build()

            poseLandmarker = PoseLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            if (preferGpu) {
                Log.w(TAG, "GPU delegate unavailable, falling back to CPU", e)
                setupLandmarker(preferGpu = false)
            } else {
                Log.e(TAG, "Failed to initialize PoseLandmarker", e)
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

            // Share a lightweight surface-check bitmap before MediaPipe consumes the frame.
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
        const val MODEL_ASSET_PATH = "pose_landmarker_lite.task"
    }
}
