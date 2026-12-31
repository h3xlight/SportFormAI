package com.sportform.ai.engine

import com.sportform.ai.model.LandmarkPoint
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

object BiomechanicsMath {

    /**
     * Computes the interior angle at vertex [b] formed by points [a]-[b]-[c], in degrees [0..180].
     */
    fun angleDegrees(a: LandmarkPoint, b: LandmarkPoint, c: LandmarkPoint): Float {
        val abx = a.x - b.x
        val aby = a.y - b.y
        val cbx = c.x - b.x
        val cby = c.y - b.y
        val magAB = hypot(abx, aby)
        val magCB = hypot(cbx, cby)
        if (magAB < 1e-5f || magCB < 1e-5f) return 180f
        val dot = (abx * cbx + aby * cby) / (magAB * magCB)
        val clamped = dot.coerceIn(-1f, 1f)
        return Math.toDegrees(acos(clamped.toDouble())).toFloat()
    }

    /**
     * Computes the 3D angle at [b] when reliable depth is available.
     */
    fun angleDegrees3D(a: LandmarkPoint, b: LandmarkPoint, c: LandmarkPoint): Float {
        val abx = a.x - b.x
        val aby = a.y - b.y
        val abz = a.z - b.z
        val cbx = c.x - b.x
        val cby = c.y - b.y
        val cbz = c.z - b.z
        val magAB = sqrt(abx * abx + aby * aby + abz * abz)
        val magCB = sqrt(cbx * cbx + cby * cby + cbz * cbz)
        if (magAB < 1e-5f || magCB < 1e-5f) return 180f
        val dot = (abx * cbx + aby * cby + abz * cbz) / (magAB * magCB)
        return Math.toDegrees(acos(dot.coerceIn(-1f, 1f).toDouble())).toFloat()
    }

    fun midpoint(a: LandmarkPoint, b: LandmarkPoint): LandmarkPoint = LandmarkPoint(
        x = (a.x + b.x) * 0.5f,
        y = (a.y + b.y) * 0.5f,
        z = (a.z + b.z) * 0.5f,
        visibility = minOf(a.visibility, b.visibility),
    )

    fun distance2D(a: LandmarkPoint, b: LandmarkPoint): Float = hypot(a.x - b.x, a.y - b.y)

    /**
     * Returns angle in degrees between the torso (hip → shoulder) and straight vertical up.
     * 0° = completely upright, 90° = completely horizontal (push-up/plank).
     */
    fun torsoInclinationFromVertical(shoulder: LandmarkPoint, hip: LandmarkPoint): Float {
        val dx = shoulder.x - hip.x
        val dy = hip.y - shoulder.y // positive when shoulder is above hip in image coordinates
        val rad = atan2(abs(dx).toDouble(), dy.toDouble())
        return Math.toDegrees(rad).toFloat().coerceIn(0f, 180f)
    }

    fun isVisible(vararg points: LandmarkPoint, threshold: Float = 0.35f): Boolean =
        points.all { it.visibility >= threshold }
}

/**
 * Exponential Moving Average (EMA) smoother for 33 pose landmarks.
 * Cuts high-frequency jitter while keeping fast athletic movements responsive.
 */
class LandmarkSmoother(
    private val alpha: Float = 0.42f,
) {
    private var previous: List<LandmarkPoint>? = null

    fun smooth(current: List<LandmarkPoint>): List<LandmarkPoint> {
        val prev = previous
        if (prev == null || prev.size != current.size) {
            previous = current
            return current
        }
        val smoothed = current.mapIndexed { i, curr ->
            val p = prev[i]
            val adaptiveAlpha = if (curr.visibility < 0.35f) alpha * 0.4f else alpha
            LandmarkPoint(
                x = p.x + adaptiveAlpha * (curr.x - p.x),
                y = p.y + adaptiveAlpha * (curr.y - p.y),
                z = p.z + adaptiveAlpha * (curr.z - p.z),
                visibility = curr.visibility,
            )
        }
        previous = smoothed
        return smoothed
    }

    fun reset() {
        previous = null
    }
}
