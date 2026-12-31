package com.sportform.ai.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.sportform.ai.model.SurfaceAnalysis
import com.sportform.ai.model.SurfaceType

/**
 * Fast real-time ground surface & environment detector operating on the lower 30% ROI
 * of a camera frame. Detects Grass/Turf, Outdoor Track/Concrete, Indoor Floor/Mat, and Low Light
 * so the coach can adapt stability cues to the workout environment.
 */
class SurfaceDetector {

    private var lastSurface: SurfaceAnalysis = SurfaceAnalysis(
        type = SurfaceType.UNKNOWN,
        confidence = 0f,
        greenRatio = 0f,
        averageBrightness = 0.5f,
    )
    private var lastCheckMs: Long = 0L

    fun analyze(bitmap: Bitmap, nowMs: Long = System.currentTimeMillis()): SurfaceAnalysis {
        // Throttle surface checks to ~2 Hz since the workout surface rarely changes mid-rep.
        if (nowMs - lastCheckMs < 500L && lastSurface.type != SurfaceType.UNKNOWN) {
            return lastSurface
        }
        lastCheckMs = nowMs

        val width = bitmap.width
        val height = bitmap.height
        if (width < 16 || height < 16) return lastSurface

        val startY = (height * 0.70f).toInt().coerceIn(0, height - 1)
        val stepX = (width / 24).coerceAtLeast(1)
        val stepY = ((height - startY) / 10).coerceAtLeast(1)

        var totalSamples = 0
        var greenSamples = 0
        var brightSamples = 0
        var saturationSum = 0f
        var valueSum = 0f
        var valueSqSum = 0f

        val hsv = FloatArray(3)
        var y = startY
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]        // 0..360
                val sat = hsv[1]        // 0..1
                val value = hsv[2]      // 0..1

                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)

                // Green turf/grass heuristic combining HSV hue range with green channel dominance.
                val isGrassPixel = (hue in 62f..162f && sat >= 0.16f && value >= 0.12f) ||
                    (g > r * 1.12f && g > b * 1.18f && g > 40)

                if (isGrassPixel) greenSamples++
                if (value >= 0.62f) brightSamples++
                saturationSum += sat
                valueSum += value
                valueSqSum += value * value
                totalSamples++
                x += stepX
            }
            y += stepY
        }

        if (totalSamples == 0) return lastSurface

        val greenRatio = greenSamples.toFloat() / totalSamples
        val avgBrightness = valueSum / totalSamples
        val avgSaturation = saturationSum / totalSamples
        val brightnessVariance = (valueSqSum / totalSamples - avgBrightness * avgBrightness)
            .coerceAtLeast(0f)

        val result = when {
            avgBrightness < 0.22f -> SurfaceAnalysis(
                type = SurfaceType.LOW_LIGHT,
                confidence = ((0.28f - avgBrightness) / 0.28f).coerceIn(0.45f, 0.98f),
                greenRatio = greenRatio,
                averageBrightness = avgBrightness,
            )

            greenRatio >= 0.28f -> SurfaceAnalysis(
                type = SurfaceType.GRASS,
                confidence = (greenRatio * 1.35f).coerceIn(0.55f, 0.98f),
                greenRatio = greenRatio,
                averageBrightness = avgBrightness,
            )

            avgBrightness >= 0.56f && avgSaturation < 0.24f && brightnessVariance < 0.045f ->
                SurfaceAnalysis(
                    type = SurfaceType.TRACK_OUTDOOR,
                    confidence = 0.72f,
                    greenRatio = greenRatio,
                    averageBrightness = avgBrightness,
                )

            else -> SurfaceAnalysis(
                type = SurfaceType.INDOOR_FLOOR,
                confidence = 0.68f,
                greenRatio = greenRatio,
                averageBrightness = avgBrightness,
            )
        }

        lastSurface = result
        return result
    }

    fun setSimulatedSurface(type: SurfaceType) {
        lastSurface = SurfaceAnalysis(
            type = type,
            confidence = 0.92f,
            greenRatio = if (type == SurfaceType.GRASS) 0.64f else 0.04f,
            averageBrightness = if (type == SurfaceType.LOW_LIGHT) 0.14f else 0.55f,
        )
    }

    fun reset() {
        lastCheckMs = 0L
        lastSurface = SurfaceAnalysis(SurfaceType.UNKNOWN, 0f, 0f, 0.5f)
    }
}
