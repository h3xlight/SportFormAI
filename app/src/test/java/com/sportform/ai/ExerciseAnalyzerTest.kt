package com.sportform.ai

import com.sportform.ai.engine.BiomechanicsMath
import com.sportform.ai.engine.DemoPoseGenerator
import com.sportform.ai.engine.ExerciseAnalyzer
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.FeedbackSeverity
import com.sportform.ai.model.LandmarkPoint
import com.sportform.ai.model.PoseLandmarkIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseAnalyzerTest {

    @Test
    fun angleDegrees_computesRightAndStraightAngles() {
        val rightAngle = BiomechanicsMath.angleDegrees(
            LandmarkPoint(0f, 1f),
            LandmarkPoint(0f, 0f),
            LandmarkPoint(1f, 0f),
        )
        assertEquals(90f, rightAngle, 0.5f)

        val straightAngle = BiomechanicsMath.angleDegrees(
            LandmarkPoint(0f, 0f),
            LandmarkPoint(0.5f, 0f),
            LandmarkPoint(1f, 0f),
        )
        assertEquals(180f, straightAngle, 0.5f)
    }

    @Test
    fun pushUp_countsFullRepWithCleanForm() {
        val analyzer = ExerciseAnalyzer(ExerciseType.PUSH_UP)
        val topPose = makePushUpPose(elbowBent = false, hipSag = false)
        val bottomPose = makePushUpPose(elbowBent = true, hipSag = false)

        // Start top → bend down → return top
        repeat(6) { analyzer.analyze(topPose, it * 40L) }
        repeat(10) { analyzer.analyze(bottomPose, 240L + it * 40L) }
        repeat(10) { analyzer.analyze(topPose, 640L + it * 40L) }

        assertEquals(1, analyzer.getRepCount())
        assertTrue(analyzer.getAverageFormScore() >= 90)
    }

    @Test
    fun pushUp_detectsHipSagError() {
        val analyzer = ExerciseAnalyzer(ExerciseType.PUSH_UP)
        val saggingPose = makePushUpPose(elbowBent = false, hipSag = true)

        var last = analyzer.analyze(saggingPose, 0L)
        repeat(8) {
            last = analyzer.analyze(saggingPose, (it + 1) * 40L)
        }

        assertEquals(FeedbackSeverity.ERROR, last.feedback.severity)
        assertTrue(last.feedback.message.contains("hip", ignoreCase = true))
    }

    @Test
    fun plank_accumulatesHoldTimeWhenAligned() {
        val analyzer = ExerciseAnalyzer(ExerciseType.PLANK)
        val goodPlank = makePushUpPose(elbowBent = false, hipSag = false)

        repeat(15) {
            analyzer.analyze(goodPlank, it * 100L)
        }

        assertTrue("Expected hold time > 1.0s, got ${analyzer.getHoldSeconds()}", analyzer.getHoldSeconds() >= 1.0f)
    }

    @Test
    fun demoPoseGenerator_produces33LandmarksForAllExercises() {
        ExerciseType.entries.forEach { exercise ->
            val frame = DemoPoseGenerator.generateFrame(exercise, 1.25f)
            assertEquals("Expected 33 landmarks for $exercise", 33, frame.size)
        }
    }

    private fun makePushUpPose(elbowBent: Boolean, hipSag: Boolean): List<LandmarkPoint> {
        val p = MutableList(33) { LandmarkPoint(0.5f, 0.5f, 0f, 0.98f) }
        val shoulderY = if (elbowBent) 0.62f else 0.45f
        val hipY = if (hipSag) 0.72f else (shoulderY + 0.55f) * 0.5f
        val elbowX = if (elbowBent) 0.38f else 0.28f
        val elbowY = if (elbowBent) 0.64f else 0.58f

        p[PoseLandmarkIndex.LEFT_SHOULDER] = LandmarkPoint(0.28f, shoulderY)
        p[PoseLandmarkIndex.RIGHT_SHOULDER] = LandmarkPoint(0.28f, shoulderY)
        p[PoseLandmarkIndex.LEFT_ELBOW] = LandmarkPoint(elbowX, elbowY)
        p[PoseLandmarkIndex.RIGHT_ELBOW] = LandmarkPoint(elbowX, elbowY)
        p[PoseLandmarkIndex.LEFT_WRIST] = LandmarkPoint(0.28f, 0.72f)
        p[PoseLandmarkIndex.RIGHT_WRIST] = LandmarkPoint(0.28f, 0.72f)
        p[PoseLandmarkIndex.LEFT_HIP] = LandmarkPoint(0.52f, hipY)
        p[PoseLandmarkIndex.RIGHT_HIP] = LandmarkPoint(0.52f, hipY)
        p[PoseLandmarkIndex.LEFT_ANKLE] = LandmarkPoint(0.80f, 0.55f)
        p[PoseLandmarkIndex.RIGHT_ANKLE] = LandmarkPoint(0.80f, 0.55f)
        return p
    }
}
