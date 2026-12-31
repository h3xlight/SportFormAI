package com.sportform.ai.engine

import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.LandmarkPoint
import com.sportform.ai.model.PoseLandmarkIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates realistic animated 33-landmark pose frames for any exercise so users can
 * preview skeleton rendering, rep counting, and live form-correction cues without a camera.
 */
object DemoPoseGenerator {

    fun generateFrame(exercise: ExerciseType, elapsedSec: Float): List<LandmarkPoint> {
        val points = MutableList(33) { LandmarkPoint(0.5f, 0.5f, 0f, 0.98f) }
        val cycle = (sin(elapsedSec * 2.1f) * 0.5f + 0.5f) // 0..1 smooth oscillation
        val introduceHipSag = ((elapsedSec / 6.0f).toInt() % 3 == 2)

        when (exercise) {
            ExerciseType.PUSH_UP -> buildPushUp(points, cycle, introduceHipSag)
            ExerciseType.PLANK -> buildPushUp(points, 0.08f, introduceHipSag)
            ExerciseType.SQUAT -> buildSquat(points, cycle, introduceHipSag)
            ExerciseType.LUNGE -> buildLunge(points, cycle)
            ExerciseType.JUMPING_JACK -> buildJumpingJack(points, cycle)
            ExerciseType.BICEP_CURL -> buildBicepCurl(points, cycle)
            ExerciseType.SHOULDER_PRESS -> buildShoulderPress(points, cycle)
            ExerciseType.BURPEE -> {
                if (cycle < 0.5f) buildSquat(points, cycle * 2f, false)
                else buildPushUp(points, (cycle - 0.5f) * 2f, false)
            }
        }
        return points
    }

    private fun buildPushUp(
        p: MutableList<LandmarkPoint>,
        depth: Float,
        sagHips: Boolean,
    ) {
        // Side-view horizontal push-up (head on left, ankles on right)
        val drop = depth * 0.14f
        val sag = if (sagHips) 0.085f else 0f
        val shoulderY = 0.48f + drop
        val hipY = 0.52f + drop * 0.55f + sag
        val ankleY = 0.56f

        p[PoseLandmarkIndex.NOSE] = LandmarkPoint(0.20f, shoulderY - 0.05f)
        setPair(p, PoseLandmarkIndex.LEFT_SHOULDER, PoseLandmarkIndex.RIGHT_SHOULDER, 0.28f, shoulderY)
        setPair(p, PoseLandmarkIndex.LEFT_ELBOW, PoseLandmarkIndex.RIGHT_ELBOW, 0.34f - depth * 0.04f, shoulderY + 0.08f - depth * 0.04f)
        setPair(p, PoseLandmarkIndex.LEFT_WRIST, PoseLandmarkIndex.RIGHT_WRIST, 0.28f, 0.72f)
        setPair(p, PoseLandmarkIndex.LEFT_HIP, PoseLandmarkIndex.RIGHT_HIP, 0.52f, hipY)
        setPair(p, PoseLandmarkIndex.LEFT_KNEE, PoseLandmarkIndex.RIGHT_KNEE, 0.67f, (hipY + ankleY) * 0.5f)
        setPair(p, PoseLandmarkIndex.LEFT_ANKLE, PoseLandmarkIndex.RIGHT_ANKLE, 0.80f, ankleY)
        setPair(p, PoseLandmarkIndex.LEFT_HEEL, PoseLandmarkIndex.RIGHT_HEEL, 0.81f, ankleY + 0.04f)
        setPair(p, PoseLandmarkIndex.LEFT_FOOT_INDEX, PoseLandmarkIndex.RIGHT_FOOT_INDEX, 0.78f, ankleY + 0.09f)
    }

    private fun buildSquat(
        p: MutableList<LandmarkPoint>,
        depth: Float,
        forwardLean: Boolean,
    ) {
        val hipDrop = depth * 0.19f
        val shoulderLean = if (forwardLean) 0.09f else 0.03f * depth
        val shoulderY = 0.27f + hipDrop * 0.85f
        val hipY = 0.49f + hipDrop
        val kneeSpread = if (forwardLean) 0.04f else 0.095f

        p[PoseLandmarkIndex.NOSE] = LandmarkPoint(0.50f + shoulderLean, shoulderY - 0.09f)
        p[PoseLandmarkIndex.LEFT_SHOULDER] = LandmarkPoint(0.41f + shoulderLean, shoulderY)
        p[PoseLandmarkIndex.RIGHT_SHOULDER] = LandmarkPoint(0.59f + shoulderLean, shoulderY)
        p[PoseLandmarkIndex.LEFT_ELBOW] = LandmarkPoint(0.36f, shoulderY + 0.09f)
        p[PoseLandmarkIndex.RIGHT_ELBOW] = LandmarkPoint(0.64f, shoulderY + 0.09f)
        p[PoseLandmarkIndex.LEFT_WRIST] = LandmarkPoint(0.42f, shoulderY + 0.05f)
        p[PoseLandmarkIndex.RIGHT_WRIST] = LandmarkPoint(0.58f, shoulderY + 0.05f)

        p[PoseLandmarkIndex.LEFT_HIP] = LandmarkPoint(0.43f, hipY)
        p[PoseLandmarkIndex.RIGHT_HIP] = LandmarkPoint(0.57f, hipY)
        p[PoseLandmarkIndex.LEFT_KNEE] = LandmarkPoint(0.50f - kneeSpread, 0.67f + depth * 0.02f)
        p[PoseLandmarkIndex.RIGHT_KNEE] = LandmarkPoint(0.50f + kneeSpread, 0.67f + depth * 0.02f)
        p[PoseLandmarkIndex.LEFT_ANKLE] = LandmarkPoint(0.41f, 0.84f)
        p[PoseLandmarkIndex.RIGHT_ANKLE] = LandmarkPoint(0.59f, 0.84f)
        p[PoseLandmarkIndex.LEFT_HEEL] = LandmarkPoint(0.40f, 0.87f)
        p[PoseLandmarkIndex.RIGHT_HEEL] = LandmarkPoint(0.60f, 0.87f)
        p[PoseLandmarkIndex.LEFT_FOOT_INDEX] = LandmarkPoint(0.39f, 0.88f)
        p[PoseLandmarkIndex.RIGHT_FOOT_INDEX] = LandmarkPoint(0.61f, 0.88f)
    }

    private fun buildLunge(p: MutableList<LandmarkPoint>, depth: Float) {
        val drop = depth * 0.13f
        p[PoseLandmarkIndex.NOSE] = LandmarkPoint(0.50f, 0.18f + drop)
        p[PoseLandmarkIndex.LEFT_SHOULDER] = LandmarkPoint(0.42f, 0.28f + drop)
        p[PoseLandmarkIndex.RIGHT_SHOULDER] = LandmarkPoint(0.58f, 0.28f + drop)
        p[PoseLandmarkIndex.LEFT_ELBOW] = LandmarkPoint(0.37f, 0.40f + drop)
        p[PoseLandmarkIndex.RIGHT_ELBOW] = LandmarkPoint(0.63f, 0.40f + drop)
        p[PoseLandmarkIndex.LEFT_WRIST] = LandmarkPoint(0.39f, 0.50f + drop)
        p[PoseLandmarkIndex.RIGHT_WRIST] = LandmarkPoint(0.61f, 0.50f + drop)
        p[PoseLandmarkIndex.LEFT_HIP] = LandmarkPoint(0.45f, 0.50f + drop)
        p[PoseLandmarkIndex.RIGHT_HIP] = LandmarkPoint(0.55f, 0.50f + drop)
        p[PoseLandmarkIndex.LEFT_KNEE] = LandmarkPoint(0.37f, 0.68f)
        p[PoseLandmarkIndex.RIGHT_KNEE] = LandmarkPoint(0.64f, 0.69f + drop * 0.8f)
        p[PoseLandmarkIndex.LEFT_ANKLE] = LandmarkPoint(0.35f, 0.85f)
        p[PoseLandmarkIndex.RIGHT_ANKLE] = LandmarkPoint(0.68f, 0.84f)
    }

    private fun buildJumpingJack(p: MutableList<LandmarkPoint>, open: Float) {
        val armAngle = (open * 135f + 20f) * (PI.toFloat() / 180f)
        val ankleSpread = 0.06f + open * 0.15f
        val hopY = sin(open * PI.toFloat()) * 0.03f

        p[PoseLandmarkIndex.NOSE] = LandmarkPoint(0.50f, 0.18f - hopY)
        p[PoseLandmarkIndex.LEFT_SHOULDER] = LandmarkPoint(0.41f, 0.29f - hopY)
        p[PoseLandmarkIndex.RIGHT_SHOULDER] = LandmarkPoint(0.59f, 0.29f - hopY)

        p[PoseLandmarkIndex.LEFT_ELBOW] = LandmarkPoint(
            0.41f - sin(armAngle) * 0.14f,
            0.29f - hopY + cos(armAngle) * 0.14f,
        )
        p[PoseLandmarkIndex.RIGHT_ELBOW] = LandmarkPoint(
            0.59f + sin(armAngle) * 0.14f,
            0.29f - hopY + cos(armAngle) * 0.14f,
        )
        p[PoseLandmarkIndex.LEFT_WRIST] = LandmarkPoint(
            0.41f - sin(armAngle) * 0.26f,
            0.29f - hopY + cos(armAngle) * 0.26f,
        )
        p[PoseLandmarkIndex.RIGHT_WRIST] = LandmarkPoint(
            0.59f + sin(armAngle) * 0.26f,
            0.29f - hopY + cos(armAngle) * 0.26f,
        )

        p[PoseLandmarkIndex.LEFT_HIP] = LandmarkPoint(0.44f, 0.52f - hopY)
        p[PoseLandmarkIndex.RIGHT_HIP] = LandmarkPoint(0.56f, 0.52f - hopY)
        p[PoseLandmarkIndex.LEFT_KNEE] = LandmarkPoint(0.44f - ankleSpread * 0.5f, 0.68f - hopY)
        p[PoseLandmarkIndex.RIGHT_KNEE] = LandmarkPoint(0.56f + ankleSpread * 0.5f, 0.68f - hopY)
        p[PoseLandmarkIndex.LEFT_ANKLE] = LandmarkPoint(0.44f - ankleSpread, 0.84f - hopY)
        p[PoseLandmarkIndex.RIGHT_ANKLE] = LandmarkPoint(0.56f + ankleSpread, 0.84f - hopY)
    }

    private fun buildBicepCurl(p: MutableList<LandmarkPoint>, curl: Float) {
        val forearmAngle = curl * 2.2f // radians
        p[PoseLandmarkIndex.NOSE] = LandmarkPoint(0.50f, 0.18f)
        p[PoseLandmarkIndex.LEFT_SHOULDER] = LandmarkPoint(0.40f, 0.29f)
        p[PoseLandmarkIndex.RIGHT_SHOULDER] = LandmarkPoint(0.60f, 0.29f)
        p[PoseLandmarkIndex.LEFT_ELBOW] = LandmarkPoint(0.38f, 0.45f)
        p[PoseLandmarkIndex.RIGHT_ELBOW] = LandmarkPoint(0.62f, 0.45f)
        p[PoseLandmarkIndex.LEFT_WRIST] = LandmarkPoint(
            0.38f - sin(forearmAngle) * 0.04f,
            0.45f + cos(forearmAngle) * 0.15f,
        )
        p[PoseLandmarkIndex.RIGHT_WRIST] = LandmarkPoint(
            0.62f + sin(forearmAngle) * 0.04f,
            0.45f + cos(forearmAngle) * 0.15f,
        )
        p[PoseLandmarkIndex.LEFT_HIP] = LandmarkPoint(0.43f, 0.54f)
        p[PoseLandmarkIndex.RIGHT_HIP] = LandmarkPoint(0.57f, 0.54f)
        p[PoseLandmarkIndex.LEFT_KNEE] = LandmarkPoint(0.43f, 0.70f)
        p[PoseLandmarkIndex.RIGHT_KNEE] = LandmarkPoint(0.57f, 0.70f)
        p[PoseLandmarkIndex.LEFT_ANKLE] = LandmarkPoint(0.43f, 0.85f)
        p[PoseLandmarkIndex.RIGHT_ANKLE] = LandmarkPoint(0.57f, 0.85f)
    }

    private fun buildShoulderPress(p: MutableList<LandmarkPoint>, press: Float) {
        val wristY = 0.26f - press * 0.17f
        val elbowY = 0.34f - press * 0.14f
        p[PoseLandmarkIndex.NOSE] = LandmarkPoint(0.50f, 0.21f)
        p[PoseLandmarkIndex.LEFT_SHOULDER] = LandmarkPoint(0.40f, 0.31f)
        p[PoseLandmarkIndex.RIGHT_SHOULDER] = LandmarkPoint(0.60f, 0.31f)
        p[PoseLandmarkIndex.LEFT_ELBOW] = LandmarkPoint(0.32f + press * 0.05f, elbowY)
        p[PoseLandmarkIndex.RIGHT_ELBOW] = LandmarkPoint(0.68f - press * 0.05f, elbowY)
        p[PoseLandmarkIndex.LEFT_WRIST] = LandmarkPoint(0.35f + press * 0.04f, wristY)
        p[PoseLandmarkIndex.RIGHT_WRIST] = LandmarkPoint(0.65f - press * 0.04f, wristY)
        p[PoseLandmarkIndex.LEFT_HIP] = LandmarkPoint(0.43f, 0.55f)
        p[PoseLandmarkIndex.RIGHT_HIP] = LandmarkPoint(0.57f, 0.55f)
        p[PoseLandmarkIndex.LEFT_KNEE] = LandmarkPoint(0.43f, 0.71f)
        p[PoseLandmarkIndex.RIGHT_KNEE] = LandmarkPoint(0.57f, 0.71f)
        p[PoseLandmarkIndex.LEFT_ANKLE] = LandmarkPoint(0.43f, 0.86f)
        p[PoseLandmarkIndex.RIGHT_ANKLE] = LandmarkPoint(0.57f, 0.86f)
    }

    private fun setPair(
        p: MutableList<LandmarkPoint>,
        leftIdx: Int,
        rightIdx: Int,
        x: Float,
        y: Float,
    ) {
        p[leftIdx] = LandmarkPoint(x, y, 0f, 0.98f)
        p[rightIdx] = LandmarkPoint(x, y + 0.01f, 0f, 0.95f)
    }
}
