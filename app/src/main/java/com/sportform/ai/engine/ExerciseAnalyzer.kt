package com.sportform.ai.engine

import com.sportform.ai.model.AngleBadge
import com.sportform.ai.model.CoachingResult
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.FeedbackSeverity
import com.sportform.ai.model.FormFeedback
import com.sportform.ai.model.LandmarkPoint
import com.sportform.ai.model.PoseLandmarkIndex
import com.sportform.ai.model.RepPhase
import kotlin.math.abs

/**
 * Forgiving, real-world biomechanical exercise analyzer built to pair with MediaPipe
 * BlazePose Full 3D weights. Uses relaxed hysteresis thresholds so genuine reps always count,
 * encourages good flow instead of over-penalizing, and includes a weighted soft classifier
 * for smooth auto-exercise detection.
 */
class ExerciseAnalyzer(
    initialExercise: ExerciseType = ExerciseType.PUSH_UP,
) {
    private val smoother = LandmarkSmoother(alpha = 0.46f)

    var activeExercise: ExerciseType = initialExercise
        private set

    private var repCount: Int = 0
    private var holdSeconds: Float = 0f
    private var phase: RepPhase = RepPhase.READY
    private var currentRepScore: Int = 100
    private var repScoreSamples: MutableList<Int> = mutableListOf()
    private var currentRepMinAngle: Float = 180f
    private var completedRepScores: MutableList<Int> = mutableListOf()
    private val errorCounts: MutableMap<String, Int> = mutableMapOf()
    private var lastFrameTimeMs: Long = 0L

    // Burpee sub-state tracker
    private var burpeeSawPlank: Boolean = false

    // Auto-detect rolling vote buffer
    private var candidateExercise: ExerciseType? = null
    private var candidateFrames: Int = 0

    // Rolling joint windows for weighted soft classification
    private val elbowAngleWindow: ArrayDeque<Float> = ArrayDeque()
    private val kneeAngleWindow: ArrayDeque<Float> = ArrayDeque()

    fun setExercise(exercise: ExerciseType, resetStats: Boolean = true) {
        activeExercise = exercise
        if (resetStats) {
            reset()
        } else {
            phase = RepPhase.READY
            burpeeSawPlank = false
            currentRepMinAngle = 180f
            currentRepScore = 100
            repScoreSamples.clear()
        }
    }

    fun reset() {
        repCount = 0
        holdSeconds = 0f
        phase = RepPhase.READY
        currentRepScore = 100
        currentRepMinAngle = 180f
        repScoreSamples.clear()
        completedRepScores.clear()
        errorCounts.clear()
        lastFrameTimeMs = 0L
        burpeeSawPlank = false
        candidateExercise = null
        candidateFrames = 0
        elbowAngleWindow.clear()
        kneeAngleWindow.clear()
        smoother.reset()
    }

    fun getTopErrorCue(): String? = errorCounts.maxByOrNull { it.value }?.key

    fun getRepCount(): Int = repCount

    fun getHoldSeconds(): Float = holdSeconds

    fun getAverageFormScore(): Int {
        if (completedRepScores.isNotEmpty()) {
            return completedRepScores.average().toInt().coerceIn(0, 100)
        }
        return if (repScoreSamples.isNotEmpty()) {
            repScoreSamples.average().toInt().coerceIn(0, 100)
        } else {
            100
        }
    }

    fun analyze(
        rawLandmarks: List<LandmarkPoint>,
        timestampMs: Long,
        autoDetect: Boolean = false,
    ): CoachingResult {
        if (rawLandmarks.size < 33) {
            return emptyResult("Step back slightly so your torso & limbs show")
        }

        val dtSec = if (lastFrameTimeMs == 0L) 0f else ((timestampMs - lastFrameTimeMs).coerceIn(0L, 250L) / 1000f)
        lastFrameTimeMs = timestampMs

        val lm = smoother.smooth(rawLandmarks)

        val lShoulder = lm[PoseLandmarkIndex.LEFT_SHOULDER]
        val rShoulder = lm[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lElbow = lm[PoseLandmarkIndex.LEFT_ELBOW]
        val rElbow = lm[PoseLandmarkIndex.RIGHT_ELBOW]
        val lWrist = lm[PoseLandmarkIndex.LEFT_WRIST]
        val rWrist = lm[PoseLandmarkIndex.RIGHT_WRIST]
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]
        val rHip = lm[PoseLandmarkIndex.RIGHT_HIP]
        val lKnee = lm[PoseLandmarkIndex.LEFT_KNEE]
        val rKnee = lm[PoseLandmarkIndex.RIGHT_KNEE]
        val lAnkle = lm[PoseLandmarkIndex.LEFT_ANKLE]
        val rAnkle = lm[PoseLandmarkIndex.RIGHT_ANKLE]

        val shoulderMid = BiomechanicsMath.midpoint(lShoulder, rShoulder)
        val hipMid = BiomechanicsMath.midpoint(lHip, rHip)

        // Forgiving visibility threshold (0.22f) keeps tracking active even on side angles.
        if (shoulderMid.visibility < 0.22f && hipMid.visibility < 0.22f) {
            return emptyResult("Move gently into frame — locating your pose")
        }

        val avgElbowAngle = averageVisibleAngle(
            BiomechanicsMath.angleDegrees(lShoulder, lElbow, lWrist),
            minOf(lShoulder.visibility, lElbow.visibility, lWrist.visibility),
            BiomechanicsMath.angleDegrees(rShoulder, rElbow, rWrist),
            minOf(rShoulder.visibility, rElbow.visibility, rWrist.visibility),
        )
        val avgKneeAngle = averageVisibleAngle(
            BiomechanicsMath.angleDegrees(lHip, lKnee, lAnkle),
            minOf(lHip.visibility, lKnee.visibility, lAnkle.visibility),
            BiomechanicsMath.angleDegrees(rHip, rKnee, rAnkle),
            minOf(rHip.visibility, rKnee.visibility, rAnkle.visibility),
        )

        elbowAngleWindow.addLast(avgElbowAngle)
        if (elbowAngleWindow.size > 24) elbowAngleWindow.removeFirst()
        kneeAngleWindow.addLast(avgKneeAngle)
        if (kneeAngleWindow.size > 24) kneeAngleWindow.removeFirst()

        var autoChanged = false
        if (autoDetect) {
            val detected = classifyExerciseWeighted(
                shoulderMid = shoulderMid,
                hipMid = hipMid,
                lWrist = lWrist,
                rWrist = rWrist,
                lAnkle = lAnkle,
                rAnkle = rAnkle,
                lShoulder = lShoulder,
                rShoulder = rShoulder,
            )
            if (detected != null && detected != activeExercise) {
                if (candidateExercise == detected) {
                    candidateFrames++
                    if (candidateFrames >= 12) {
                        setExercise(detected, resetStats = false)
                        candidateExercise = null
                        candidateFrames = 0
                        autoChanged = true
                    }
                } else {
                    candidateExercise = detected
                    candidateFrames = 1
                }
            } else {
                candidateFrames = 0
            }
        }

        val result = when (activeExercise) {
            ExerciseType.PUSH_UP -> analyzePushUp(lm, avgElbowAngle)
            ExerciseType.SQUAT -> analyzeSquat(lm, avgKneeAngle)
            ExerciseType.PLANK -> analyzePlank(lm, dtSec)
            ExerciseType.LUNGE -> analyzeLunge(lm)
            ExerciseType.JUMPING_JACK -> analyzeJumpingJack(lm)
            ExerciseType.BICEP_CURL -> analyzeBicepCurl(lm)
            ExerciseType.SHOULDER_PRESS -> analyzeShoulderPress(lm)
            ExerciseType.BURPEE -> analyzeBurpee(lm, avgElbowAngle)
        }

        return result.copy(autoDetectedChanged = autoChanged)
    }

    /**
     * Weighted soft feature classifier over rolling joint angle ranges and body geometry.
     * Much more resilient than brittle hard-coded if/else cutoffs.
     */
    private fun classifyExerciseWeighted(
        shoulderMid: LandmarkPoint,
        hipMid: LandmarkPoint,
        lWrist: LandmarkPoint,
        rWrist: LandmarkPoint,
        lAnkle: LandmarkPoint,
        rAnkle: LandmarkPoint,
        lShoulder: LandmarkPoint,
        rShoulder: LandmarkPoint,
    ): ExerciseType? {
        val torsoTilt = BiomechanicsMath.torsoInclinationFromVertical(shoulderMid, hipMid)
        val shoulderWidth = BiomechanicsMath.distance2D(lShoulder, rShoulder).coerceAtLeast(0.05f)
        val ankleWidth = BiomechanicsMath.distance2D(lAnkle, rAnkle)
        val elbowRom = windowRange(elbowAngleWindow)
        val kneeRom = windowRange(kneeAngleWindow)
        val wristsOverhead = lWrist.y < lShoulder.y - shoulderWidth * 0.30f &&
            rWrist.y < rShoulder.y - shoulderWidth * 0.30f
        val footSplitY = abs(lAnkle.y - rAnkle.y) / shoulderWidth

        val scores = mutableMapOf<ExerciseType, Float>()
        if (torsoTilt >= 48f) {
            scores[ExerciseType.PUSH_UP] = 0.55f + (elbowRom / 55f).coerceIn(0f, 0.6f)
            scores[ExerciseType.PLANK] = 0.85f - (elbowRom / 75f).coerceIn(0f, 0.55f)
        } else {
            if (wristsOverhead) {
                scores[ExerciseType.JUMPING_JACK] = if (ankleWidth > shoulderWidth * 1.25f) 0.92f else 0.35f
                scores[ExerciseType.SHOULDER_PRESS] = if (ankleWidth <= shoulderWidth * 1.35f) 0.82f else 0.3f
            }
            if (kneeRom > 24f) {
                scores[ExerciseType.SQUAT] = 0.72f + if (footSplitY < 0.35f) 0.2f else -0.15f
                scores[ExerciseType.LUNGE] = 0.60f + if (footSplitY >= 0.35f) 0.32f else -0.2f
            }
            if (elbowRom > 35f && kneeRom < 18f && !wristsOverhead) {
                scores[ExerciseType.BICEP_CURL] = 0.78f
            }
        }

        val best = scores.maxByOrNull { it.value } ?: return null
        return if (best.value >= 0.68f) best.key else null
    }

    private fun analyzePushUp(lm: List<LandmarkPoint>, elbowAngle: Float): CoachingResult {
        val shoulder = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_SHOULDER], lm[PoseLandmarkIndex.RIGHT_SHOULDER])
        val hip = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_HIP], lm[PoseLandmarkIndex.RIGHT_HIP])
        val ankle = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_ANKLE], lm[PoseLandmarkIndex.RIGHT_ANKLE])
        val lElbow = lm[PoseLandmarkIndex.LEFT_ELBOW]
        val rElbow = lm[PoseLandmarkIndex.RIGHT_ELBOW]
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]

        val bodyAngle = BiomechanicsMath.angleDegrees(shoulder, hip, ankle)
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()
        var feedback = FormFeedback("Smooth push-up flow!", FeedbackSeverity.GOOD)
        var framePenalty = 0

        // Relaxed alignment check (only flags noticeable sag/pike below 146°).
        val hipNoticeable = bodyAngle < 146f
        if (hipNoticeable) {
            val isSagging = hip.y > (shoulder.y + ankle.y) * 0.5f
            if (isSagging) {
                recordError("Brace core — hips dipping")
                feedback = FormFeedback("Lightly brace core — lift hips a touch", FeedbackSeverity.ERROR, "Lift your hips slightly")
                framePenalty += 22
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.ERROR
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.ERROR
            } else {
                recordError("Lower hips slightly")
                feedback = FormFeedback("Lower hips gently for a flatter line", FeedbackSeverity.WARNING, "Lower hips slightly")
                framePenalty += 12
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.WARNING
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.WARNING
            }
        } else {
            jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.GOOD
            jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.GOOD
        }

        if (phase == RepPhase.DESCENDING || phase == RepPhase.BOTTOM) {
            currentRepMinAngle = minOf(currentRepMinAngle, elbowAngle)
        }

        // Relaxed hysteresis thresholds (145° top ↔ 112° bottom) so real reps feel great.
        when (phase) {
            RepPhase.READY, RepPhase.UP -> {
                if (elbowAngle < 134f) {
                    phase = RepPhase.DESCENDING
                    currentRepMinAngle = elbowAngle
                } else if (elbowAngle >= 145f) {
                    phase = RepPhase.UP
                }
            }
            RepPhase.DESCENDING -> {
                if (elbowAngle <= 112f) {
                    phase = RepPhase.BOTTOM
                    if (!hipNoticeable) {
                        feedback = FormFeedback("Nice depth! Drive back up", FeedbackSeverity.GOOD)
                    }
                } else if (elbowAngle > 142f) {
                    if (currentRepMinAngle > 122f) {
                        recordError("Try bending a touch deeper")
                        feedback = FormFeedback("Good tempo — try dropping a bit lower", FeedbackSeverity.WARNING)
                        framePenalty += 12
                    }
                    phase = RepPhase.UP
                }
            }
            RepPhase.BOTTOM -> {
                if (elbowAngle > 120f) phase = RepPhase.ASCENDING
            }
            RepPhase.ASCENDING -> {
                if (elbowAngle >= 145f) {
                    completeRep(framePenalty)
                    phase = RepPhase.UP
                    feedback = FormFeedback("Rep $repCount locked in!", FeedbackSeverity.GOOD, "$repCount")
                }
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val frameScore = (100 - framePenalty).coerceIn(60, 100)
        repScoreSamples.add(frameScore)
        currentRepScore = frameScore

        val elbowStatus = if (elbowAngle <= 112f || elbowAngle >= 145f) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING
        jointStatus[PoseLandmarkIndex.LEFT_ELBOW] = elbowStatus
        jointStatus[PoseLandmarkIndex.RIGHT_ELBOW] = elbowStatus

        return CoachingResult(
            exercise = ExerciseType.PUSH_UP,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = currentRepScore,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = jointStatus,
            angleBadges = listOf(
                AngleBadge(
                    landmarkIndex = if (lElbow.visibility >= rElbow.visibility) PoseLandmarkIndex.LEFT_ELBOW else PoseLandmarkIndex.RIGHT_ELBOW,
                    label = "ELB",
                    angleDegrees = elbowAngle,
                    severity = elbowStatus,
                ),
                AngleBadge(
                    landmarkIndex = PoseLandmarkIndex.LEFT_HIP,
                    label = "LINE",
                    angleDegrees = bodyAngle,
                    severity = if (hipNoticeable) FeedbackSeverity.WARNING else FeedbackSeverity.GOOD,
                ),
            ),
            primaryMetricLabel = "ELBOW",
            primaryMetricValue = "${elbowAngle.toInt()}°",
            bodyDetected = lHip.visibility >= 0.15f || shoulder.visibility >= 0.22f,
        )
    }

    private fun analyzeSquat(lm: List<LandmarkPoint>, kneeAngle: Float): CoachingResult {
        val shoulder = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_SHOULDER], lm[PoseLandmarkIndex.RIGHT_SHOULDER])
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]
        val rHip = lm[PoseLandmarkIndex.RIGHT_HIP]
        val lKnee = lm[PoseLandmarkIndex.LEFT_KNEE]
        val rKnee = lm[PoseLandmarkIndex.RIGHT_KNEE]
        val hip = BiomechanicsMath.midpoint(lHip, rHip)

        val torsoLean = BiomechanicsMath.torsoInclinationFromVertical(shoulder, hip)
        val hipWidth = BiomechanicsMath.distance2D(lHip, rHip).coerceAtLeast(0.05f)
        val kneeWidth = BiomechanicsMath.distance2D(lKnee, rKnee)
        val kneeValgus = kneeAngle < 130f && kneeWidth < hipWidth * 0.62f

        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()
        var feedback = FormFeedback("Strong, balanced squat!", FeedbackSeverity.GOOD)
        var framePenalty = 0

        if (torsoLean > 55f) {
            recordError("Keep chest taller")
            feedback = FormFeedback("Keep chest proud through the rise", FeedbackSeverity.WARNING, "Chest up")
            framePenalty += 14
            jointStatus[PoseLandmarkIndex.LEFT_SHOULDER] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_SHOULDER] = FeedbackSeverity.WARNING
        }

        if (kneeValgus) {
            recordError("Guide knees slightly outward")
            feedback = FormFeedback("Guide knees softly over your toes", FeedbackSeverity.WARNING, "Push knees out slightly")
            framePenalty += 18
            jointStatus[PoseLandmarkIndex.LEFT_KNEE] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_KNEE] = FeedbackSeverity.WARNING
        } else {
            val status = if (kneeAngle <= 118f || kneeAngle >= 148f) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.LEFT_KNEE] = status
            jointStatus[PoseLandmarkIndex.RIGHT_KNEE] = status
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> {
                if (kneeAngle < 138f) {
                    phase = RepPhase.DESCENDING
                    currentRepMinAngle = kneeAngle
                } else {
                    phase = RepPhase.UP
                }
            }
            RepPhase.DESCENDING -> {
                currentRepMinAngle = minOf(currentRepMinAngle, kneeAngle)
                if (kneeAngle <= 118f) {
                    phase = RepPhase.BOTTOM
                    if (framePenalty == 0) feedback = FormFeedback("Great depth! Drive up", FeedbackSeverity.GOOD)
                } else if (kneeAngle > 148f) {
                    phase = RepPhase.UP
                }
            }
            RepPhase.BOTTOM -> {
                if (kneeAngle > 128f) phase = RepPhase.ASCENDING
            }
            RepPhase.ASCENDING -> {
                if (kneeAngle >= 148f) {
                    completeRep(framePenalty)
                    phase = RepPhase.UP
                    feedback = FormFeedback("Squat $repCount clean!", FeedbackSeverity.GOOD, "$repCount")
                }
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val frameScore = (100 - framePenalty).coerceIn(65, 100)
        repScoreSamples.add(frameScore)
        currentRepScore = frameScore

        return CoachingResult(
            exercise = ExerciseType.SQUAT,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = currentRepScore,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = jointStatus,
            angleBadges = listOf(
                AngleBadge(
                    landmarkIndex = if (lKnee.visibility >= rKnee.visibility) PoseLandmarkIndex.LEFT_KNEE else PoseLandmarkIndex.RIGHT_KNEE,
                    label = "KNEE",
                    angleDegrees = kneeAngle,
                    severity = if (kneeValgus) FeedbackSeverity.WARNING else FeedbackSeverity.GOOD,
                ),
            ),
            primaryMetricLabel = "KNEE",
            primaryMetricValue = "${kneeAngle.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzePlank(lm: List<LandmarkPoint>, dtSec: Float): CoachingResult {
        val shoulder = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_SHOULDER], lm[PoseLandmarkIndex.RIGHT_SHOULDER])
        val hip = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_HIP], lm[PoseLandmarkIndex.RIGHT_HIP])
        val ankle = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_ANKLE], lm[PoseLandmarkIndex.RIGHT_ANKLE])

        val bodyAngle = BiomechanicsMath.angleDegrees(shoulder, hip, ankle)
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()
        val feedback: FormFeedback
        val frameScore: Int

        val isSagging = bodyAngle < 148f && hip.y > (shoulder.y + ankle.y) * 0.5f
        val isPiked = bodyAngle < 148f && hip.y <= (shoulder.y + ankle.y) * 0.5f

        when {
            isSagging -> {
                recordError("Plank hips dipping")
                feedback = FormFeedback("Lift hips gently & squeeze glutes", FeedbackSeverity.ERROR, "Lift hips slightly")
                frameScore = 70
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.ERROR
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.ERROR
            }
            isPiked -> {
                recordError("Plank hips slightly high")
                feedback = FormFeedback("Lower hips gently for a flatter line", FeedbackSeverity.WARNING)
                frameScore = 82
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.WARNING
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.WARNING
            }
            else -> {
                holdSeconds += dtSec
                feedback = FormFeedback("Steady hold — keep breathing!", FeedbackSeverity.GOOD)
                frameScore = 98
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.GOOD
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.GOOD
            }
        }

        phase = RepPhase.HOLDING
        repScoreSamples.add(frameScore)
        currentRepScore = frameScore

        return CoachingResult(
            exercise = ExerciseType.PLANK,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = frameScore,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = jointStatus,
            angleBadges = listOf(
                AngleBadge(
                    landmarkIndex = PoseLandmarkIndex.LEFT_HIP,
                    label = "LINE",
                    angleDegrees = bodyAngle,
                    severity = if (bodyAngle >= 148f) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING,
                ),
            ),
            primaryMetricLabel = "LINE",
            primaryMetricValue = "${bodyAngle.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzeLunge(lm: List<LandmarkPoint>): CoachingResult {
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]
        val rHip = lm[PoseLandmarkIndex.RIGHT_HIP]
        val lKnee = lm[PoseLandmarkIndex.LEFT_KNEE]
        val rKnee = lm[PoseLandmarkIndex.RIGHT_KNEE]
        val lAnkle = lm[PoseLandmarkIndex.LEFT_ANKLE]
        val rAnkle = lm[PoseLandmarkIndex.RIGHT_ANKLE]
        val shoulder = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_SHOULDER], lm[PoseLandmarkIndex.RIGHT_SHOULDER])
        val hip = BiomechanicsMath.midpoint(lHip, rHip)

        val lKneeAngle = BiomechanicsMath.angleDegrees(lHip, lKnee, lAnkle)
        val rKneeAngle = BiomechanicsMath.angleDegrees(rHip, rKnee, rAnkle)
        val minKnee = minOf(lKneeAngle, rKneeAngle)
        val torsoLean = BiomechanicsMath.torsoInclinationFromVertical(shoulder, hip)

        var feedback = FormFeedback("Balanced lunge posture!", FeedbackSeverity.GOOD)
        var penalty = 0
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()

        if (torsoLean > 45f) {
            recordError("Keep torso a touch taller")
            feedback = FormFeedback("Stand a bit taller through the dip", FeedbackSeverity.WARNING)
            penalty += 14
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> if (minKnee < 138f) phase = RepPhase.DESCENDING
            RepPhase.DESCENDING -> if (minKnee <= 122f) phase = RepPhase.BOTTOM
            RepPhase.BOTTOM -> if (minKnee > 130f) phase = RepPhase.ASCENDING
            RepPhase.ASCENDING -> if (minKnee >= 146f) {
                completeRep(penalty)
                phase = RepPhase.UP
                feedback = FormFeedback("Lunge $repCount smooth!", FeedbackSeverity.GOOD, "$repCount")
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(70, 100)
        repScoreSamples.add(score)
        currentRepScore = score
        val kneeStatus = if (minKnee <= 122f || minKnee >= 146f) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING
        jointStatus[PoseLandmarkIndex.LEFT_KNEE] = kneeStatus
        jointStatus[PoseLandmarkIndex.RIGHT_KNEE] = kneeStatus

        return CoachingResult(
            exercise = ExerciseType.LUNGE,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = score,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = jointStatus,
            angleBadges = listOf(
                AngleBadge(
                    landmarkIndex = if (lKneeAngle <= rKneeAngle) PoseLandmarkIndex.LEFT_KNEE else PoseLandmarkIndex.RIGHT_KNEE,
                    label = "KNEE",
                    angleDegrees = minKnee,
                    severity = kneeStatus,
                ),
            ),
            primaryMetricLabel = "KNEE",
            primaryMetricValue = "${minKnee.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzeJumpingJack(lm: List<LandmarkPoint>): CoachingResult {
        val lShoulder = lm[PoseLandmarkIndex.LEFT_SHOULDER]
        val rShoulder = lm[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lWrist = lm[PoseLandmarkIndex.LEFT_WRIST]
        val rWrist = lm[PoseLandmarkIndex.RIGHT_WRIST]
        val lAnkle = lm[PoseLandmarkIndex.LEFT_ANKLE]
        val rAnkle = lm[PoseLandmarkIndex.RIGHT_ANKLE]

        val shoulderWidth = BiomechanicsMath.distance2D(lShoulder, rShoulder).coerceAtLeast(0.05f)
        val ankleWidth = BiomechanicsMath.distance2D(lAnkle, rAnkle)
        val spreadRatio = ankleWidth / shoulderWidth
        val handsUp = lWrist.y < lShoulder.y + 0.04f && rWrist.y < rShoulder.y + 0.04f
        val handsDown = lWrist.y > lShoulder.y + shoulderWidth * 0.28f &&
            rWrist.y > rShoulder.y + shoulderWidth * 0.28f

        var feedback = FormFeedback("Great rhythm!", FeedbackSeverity.GOOD)
        var penalty = 0
        when (phase) {
            RepPhase.READY, RepPhase.UP -> {
                if (handsUp && spreadRatio >= 1.15f) phase = RepPhase.BOTTOM
            }
            RepPhase.BOTTOM, RepPhase.DESCENDING -> {
                if (handsDown && spreadRatio < 1.12f) {
                    completeRep(penalty)
                    phase = RepPhase.UP
                    feedback = FormFeedback("Jack $repCount!", FeedbackSeverity.GOOD, "$repCount")
                }
            }
            RepPhase.ASCENDING, RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(75, 100)
        repScoreSamples.add(score)
        currentRepScore = score

        return CoachingResult(
            exercise = ExerciseType.JUMPING_JACK,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = if (phase == RepPhase.BOTTOM) RepPhase.UP else RepPhase.READY,
            currentFormScore = score,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = emptyMap(),
            angleBadges = emptyList(),
            primaryMetricLabel = "WIDTH",
            primaryMetricValue = String.format("%.1fx", spreadRatio),
            bodyDetected = true,
        )
    }

    private fun analyzeBicepCurl(lm: List<LandmarkPoint>): CoachingResult {
        val lShoulder = lm[PoseLandmarkIndex.LEFT_SHOULDER]
        val rShoulder = lm[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lElbow = lm[PoseLandmarkIndex.LEFT_ELBOW]
        val rElbow = lm[PoseLandmarkIndex.RIGHT_ELBOW]
        val lWrist = lm[PoseLandmarkIndex.LEFT_WRIST]
        val rWrist = lm[PoseLandmarkIndex.RIGHT_WRIST]
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]
        val rHip = lm[PoseLandmarkIndex.RIGHT_HIP]

        val lElbowAngle = BiomechanicsMath.angleDegrees(lShoulder, lElbow, lWrist)
        val rElbowAngle = BiomechanicsMath.angleDegrees(rShoulder, rElbow, rWrist)
        val elbowAngle = minOf(lElbowAngle, rElbowAngle)

        val shoulderWidth = BiomechanicsMath.distance2D(lShoulder, rShoulder).coerceAtLeast(0.05f)
        val maxDrift = maxOf(abs(lElbow.x - lHip.x), abs(rElbow.x - rHip.x))
        val swinging = maxDrift > shoulderWidth * 0.80f

        var feedback = FormFeedback("Controlled curl!", FeedbackSeverity.GOOD)
        var penalty = 0
        if (swinging) {
            recordError("Keep elbows tucked softly")
            feedback = FormFeedback("Tuck elbows slightly closer to ribs", FeedbackSeverity.WARNING)
            penalty += 14
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> if (elbowAngle < 120f) phase = RepPhase.ASCENDING
            RepPhase.ASCENDING -> if (elbowAngle <= 68f) phase = RepPhase.BOTTOM
            RepPhase.BOTTOM -> if (elbowAngle > 90f) phase = RepPhase.DESCENDING
            RepPhase.DESCENDING -> if (elbowAngle >= 138f) {
                completeRep(penalty)
                phase = RepPhase.UP
                feedback = FormFeedback("Curl $repCount clean!", FeedbackSeverity.GOOD, "$repCount")
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(72, 100)
        repScoreSamples.add(score)
        currentRepScore = score

        return CoachingResult(
            exercise = ExerciseType.BICEP_CURL,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = score,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = emptyMap(),
            angleBadges = listOf(
                AngleBadge(PoseLandmarkIndex.LEFT_ELBOW, "CURL", elbowAngle, if (swinging) FeedbackSeverity.WARNING else FeedbackSeverity.GOOD),
            ),
            primaryMetricLabel = "ELBOW",
            primaryMetricValue = "${elbowAngle.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzeShoulderPress(lm: List<LandmarkPoint>): CoachingResult {
        val lShoulder = lm[PoseLandmarkIndex.LEFT_SHOULDER]
        val rShoulder = lm[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lElbow = lm[PoseLandmarkIndex.LEFT_ELBOW]
        val rElbow = lm[PoseLandmarkIndex.RIGHT_ELBOW]
        val lWrist = lm[PoseLandmarkIndex.LEFT_WRIST]
        val rWrist = lm[PoseLandmarkIndex.RIGHT_WRIST]

        val avgElbow = (BiomechanicsMath.angleDegrees(lShoulder, lElbow, lWrist) +
            BiomechanicsMath.angleDegrees(rShoulder, rElbow, rWrist)) * 0.5f
        val asymmetry = abs(lWrist.y - rWrist.y)

        var feedback = FormFeedback("Strong overhead drive!", FeedbackSeverity.GOOD)
        var penalty = 0
        if (asymmetry > 0.16f) {
            recordError("Balance both arms overhead")
            feedback = FormFeedback("Try keeping both wrists level", FeedbackSeverity.WARNING)
            penalty += 14
        }

        val handsUp = lWrist.y < lShoulder.y - 0.05f && rWrist.y < rShoulder.y - 0.05f
        when (phase) {
            RepPhase.READY, RepPhase.BOTTOM -> if (avgElbow > 118f) phase = RepPhase.ASCENDING
            RepPhase.ASCENDING -> if (avgElbow >= 146f && handsUp) phase = RepPhase.UP
            RepPhase.UP -> if (avgElbow < 126f) phase = RepPhase.DESCENDING
            RepPhase.DESCENDING -> if (avgElbow <= 110f) {
                completeRep(penalty)
                phase = RepPhase.BOTTOM
                feedback = FormFeedback("Press $repCount!", FeedbackSeverity.GOOD, "$repCount")
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(72, 100)
        repScoreSamples.add(score)
        currentRepScore = score

        return CoachingResult(
            exercise = ExerciseType.SHOULDER_PRESS,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = score,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = emptyMap(),
            angleBadges = listOf(
                AngleBadge(PoseLandmarkIndex.LEFT_ELBOW, "PRESS", avgElbow, if (penalty == 0) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING),
            ),
            primaryMetricLabel = "ELBOW",
            primaryMetricValue = "${avgElbow.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzeBurpee(lm: List<LandmarkPoint>, elbowAngle: Float): CoachingResult {
        val shoulder = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_SHOULDER], lm[PoseLandmarkIndex.RIGHT_SHOULDER])
        val hip = BiomechanicsMath.midpoint(lm[PoseLandmarkIndex.LEFT_HIP], lm[PoseLandmarkIndex.RIGHT_HIP])
        val torsoTilt = BiomechanicsMath.torsoInclinationFromVertical(shoulder, hip)

        var feedback = FormFeedback("Keep your flow moving!", FeedbackSeverity.GOOD)
        val isPlank = torsoTilt >= 48f
        val isStanding = torsoTilt <= 35f

        if (isPlank) {
            burpeeSawPlank = true
            phase = if (elbowAngle < 120f) RepPhase.BOTTOM else RepPhase.DESCENDING
            feedback = FormFeedback("Plank hit — bring feet forward!", FeedbackSeverity.GOOD)
        } else if (isStanding && burpeeSawPlank) {
            completeRep(0)
            burpeeSawPlank = false
            phase = RepPhase.UP
            feedback = FormFeedback("Burpee $repCount!", FeedbackSeverity.GOOD, "$repCount")
        } else {
            phase = if (burpeeSawPlank) RepPhase.ASCENDING else RepPhase.READY
        }

        repScoreSamples.add(95)
        currentRepScore = 95

        return CoachingResult(
            exercise = ExerciseType.BURPEE,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = 95,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = emptyMap(),
            angleBadges = emptyList(),
            primaryMetricLabel = "TORSO",
            primaryMetricValue = "${torsoTilt.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun completeRep(framePenalty: Int) {
        repCount++
        val repScore = (100 - framePenalty).coerceIn(65, 100)
        completedRepScores.add(repScore)
        currentRepMinAngle = 180f
    }

    private fun recordError(cue: String) {
        errorCounts[cue] = (errorCounts[cue] ?: 0) + 1
    }

    private fun windowRange(window: ArrayDeque<Float>): Float {
        if (window.size < 6) return 0f
        return (window.maxOrNull() ?: 0f) - (window.minOrNull() ?: 0f)
    }

    private fun averageVisibleAngle(a: Float, visA: Float, b: Float, visB: Float): Float = when {
        visA >= 0.22f && visB >= 0.22f -> (a + b) * 0.5f
        visA >= visB -> a
        else -> b
    }

    private fun emptyResult(message: String): CoachingResult = CoachingResult(
        exercise = activeExercise,
        repCount = repCount,
        holdSeconds = holdSeconds,
        phase = phase,
        currentFormScore = currentRepScore,
        averageFormScore = getAverageFormScore(),
        feedback = FormFeedback(message, FeedbackSeverity.WARNING),
        jointStatus = emptyMap(),
        angleBadges = emptyList(),
        primaryMetricLabel = "--",
        primaryMetricValue = "--",
        bodyDetected = false,
    )
}
