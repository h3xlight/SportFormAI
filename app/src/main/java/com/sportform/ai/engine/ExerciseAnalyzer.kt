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
 * Pure-Kotlin biomechanical exercise analyzer.
 * Handles rep counting via hysteresis state machines, real-time form correction cues,
 * skeleton joint status color-coding, form scoring (0-100), and optional auto-exercise detection.
 */
class ExerciseAnalyzer(
    initialExercise: ExerciseType = ExerciseType.PUSH_UP,
) {
    private val smoother = LandmarkSmoother(alpha = 0.44f)

    var activeExercise: ExerciseType = initialExercise
        private set

    private var repCount: Int = 0
    private var holdSeconds: Float = 0f
    private var phase: RepPhase = RepPhase.READY
    private var currentRepScore: Int = 100
    private var repScoreSamples: MutableList<Int> = mutableListOf()
    private var currentRepMinAngle: Float = 180f
    private var currentRepMaxAngle: Float = 0f
    private var completedRepScores: MutableList<Int> = mutableListOf()
    private val errorCounts: MutableMap<String, Int> = mutableMapOf()
    private var lastFrameTimeMs: Long = 0L

    // Burpee sub-state tracker
    private var burpeeSawPlank: Boolean = false

    // Auto-detect rolling vote buffer
    private var candidateExercise: ExerciseType? = null
    private var candidateFrames: Int = 0

    // Rolling elbow/knee history for distinguishing push-ups vs planks
    private val elbowAngleWindow: ArrayDeque<Float> = ArrayDeque()

    fun setExercise(exercise: ExerciseType, resetStats: Boolean = true) {
        activeExercise = exercise
        if (resetStats) {
            reset()
        } else {
            phase = RepPhase.READY
            burpeeSawPlank = false
            currentRepMinAngle = 180f
            currentRepMaxAngle = 0f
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
        currentRepMaxAngle = 0f
        repScoreSamples.clear()
        completedRepScores.clear()
        errorCounts.clear()
        lastFrameTimeMs = 0L
        burpeeSawPlank = false
        candidateExercise = null
        candidateFrames = 0
        elbowAngleWindow.clear()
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
            return emptyResult("Step back so your full body fits in frame")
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
        val ankleMid = BiomechanicsMath.midpoint(lAnkle, rAnkle)

        val torsoVisible = shoulderMid.visibility >= 0.30f && hipMid.visibility >= 0.30f
        if (!torsoVisible) {
            return emptyResult("Move into view — shoulders and hips not detected")
        }

        val avgElbowAngle = averageVisibleAngle(
            BiomechanicsMath.angleDegrees(lShoulder, lElbow, lWrist),
            minOf(lShoulder.visibility, lElbow.visibility, lWrist.visibility),
            BiomechanicsMath.angleDegrees(rShoulder, rElbow, rWrist),
            minOf(rShoulder.visibility, rElbow.visibility, rWrist.visibility),
        )

        elbowAngleWindow.addLast(avgElbowAngle)
        if (elbowAngleWindow.size > 24) elbowAngleWindow.removeFirst()

        var autoChanged = false
        if (autoDetect) {
            val detected = classifyExercise(
                shoulderMid = shoulderMid,
                hipMid = hipMid,
                ankleMid = ankleMid,
                lWrist = lWrist,
                rWrist = rWrist,
                lAnkle = lAnkle,
                rAnkle = rAnkle,
                lShoulder = lShoulder,
                rShoulder = rShoulder,
                lKnee = lKnee,
                rKnee = rKnee,
                lHip = lHip,
                rHip = rHip,
            )
            if (detected != null && detected != activeExercise) {
                if (candidateExercise == detected) {
                    candidateFrames++
                    if (candidateFrames >= 14) {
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
            ExerciseType.SQUAT -> analyzeSquat(lm)
            ExerciseType.PLANK -> analyzePlank(lm, dtSec)
            ExerciseType.LUNGE -> analyzeLunge(lm)
            ExerciseType.JUMPING_JACK -> analyzeJumpingJack(lm)
            ExerciseType.BICEP_CURL -> analyzeBicepCurl(lm)
            ExerciseType.SHOULDER_PRESS -> analyzeShoulderPress(lm)
            ExerciseType.BURPEE -> analyzeBurpee(lm, avgElbowAngle)
        }

        return result.copy(autoDetectedChanged = autoChanged)
    }

    private fun classifyExercise(
        shoulderMid: LandmarkPoint,
        hipMid: LandmarkPoint,
        ankleMid: LandmarkPoint,
        lWrist: LandmarkPoint,
        rWrist: LandmarkPoint,
        lAnkle: LandmarkPoint,
        rAnkle: LandmarkPoint,
        lShoulder: LandmarkPoint,
        rShoulder: LandmarkPoint,
        lKnee: LandmarkPoint,
        rKnee: LandmarkPoint,
        lHip: LandmarkPoint,
        rHip: LandmarkPoint,
    ): ExerciseType? {
        val torsoTilt = BiomechanicsMath.torsoInclinationFromVertical(shoulderMid, hipMid)
        val shoulderWidth = BiomechanicsMath.distance2D(lShoulder, rShoulder).coerceAtLeast(0.05f)
        val ankleWidth = BiomechanicsMath.distance2D(lAnkle, rAnkle)

        // Horizontal torso → Push-Up or Plank
        if (torsoTilt >= 55f) {
            val elbowRange = if (elbowAngleWindow.size >= 10) {
                (elbowAngleWindow.maxOrNull() ?: 0f) - (elbowAngleWindow.minOrNull() ?: 0f)
            } else {
                0f
            }
            return if (elbowRange > 28f) ExerciseType.PUSH_UP else ExerciseType.PLANK
        }

        // Upright torso with wrists clearly overhead
        val wristsOverhead = lWrist.y < lShoulder.y - shoulderWidth * 0.45f &&
            rWrist.y < rShoulder.y - shoulderWidth * 0.45f
        if (wristsOverhead) {
            return if (ankleWidth > shoulderWidth * 1.35f) {
                ExerciseType.JUMPING_JACK
            } else {
                ExerciseType.SHOULDER_PRESS
            }
        }

        // Standing knee flexion → Squat vs Lunge
        val leftKneeAngle = BiomechanicsMath.angleDegrees(lHip, lKnee, lAnkle)
        val rightKneeAngle = BiomechanicsMath.angleDegrees(rHip, rKnee, rAnkle)
        val avgKnee = (leftKneeAngle + rightKneeAngle) * 0.5f
        if (avgKnee < 138f && ankleMid.visibility >= 0.30f) {
            val footSplitY = abs(lAnkle.y - rAnkle.y)
            return if (footSplitY > shoulderWidth * 0.38f) ExerciseType.LUNGE else ExerciseType.SQUAT
        }

        return null
    }

    private fun analyzePushUp(lm: List<LandmarkPoint>, elbowAngle: Float): CoachingResult {
        val lShoulder = lm[PoseLandmarkIndex.LEFT_SHOULDER]
        val rShoulder = lm[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lElbow = lm[PoseLandmarkIndex.LEFT_ELBOW]
        val rElbow = lm[PoseLandmarkIndex.RIGHT_ELBOW]
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]
        val rHip = lm[PoseLandmarkIndex.RIGHT_HIP]
        val lAnkle = lm[PoseLandmarkIndex.LEFT_ANKLE]
        val rAnkle = lm[PoseLandmarkIndex.RIGHT_ANKLE]

        val shoulder = BiomechanicsMath.midpoint(lShoulder, rShoulder)
        val hip = BiomechanicsMath.midpoint(lHip, rHip)
        val ankle = BiomechanicsMath.midpoint(lAnkle, rAnkle)
        val bodyAngle = BiomechanicsMath.angleDegrees(shoulder, hip, ankle)

        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()
        var feedback = FormFeedback("Strong push-up form!", FeedbackSeverity.GOOD)
        var framePenalty = 0

        // Check body alignment (hip sag vs pike)
        val hipDeviation = bodyAngle < 158f
        if (hipDeviation) {
            val isSagging = hip.y > (shoulder.y + ankle.y) * 0.5f
            feedback = if (isSagging) {
                recordError("Hips sagging — brace core")
                FormFeedback("Tighten core — don't let hips sag", FeedbackSeverity.ERROR, "Tighten your core, hips are sagging")
            } else {
                recordError("Hips piked too high")
                FormFeedback("Lower hips — keep a straight plank line", FeedbackSeverity.WARNING, "Lower your hips")
            }
            framePenalty += if (isSagging) 30 else 18
            jointStatus[PoseLandmarkIndex.LEFT_HIP] = if (isSagging) FeedbackSeverity.ERROR else FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_HIP] = if (isSagging) FeedbackSeverity.ERROR else FeedbackSeverity.WARNING
        } else {
            jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.GOOD
            jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.GOOD
        }

        // Track min elbow angle during rep
        if (phase == RepPhase.DESCENDING || phase == RepPhase.BOTTOM) {
            currentRepMinAngle = minOf(currentRepMinAngle, elbowAngle)
        }

        // Hysteresis rep state machine
        when (phase) {
            RepPhase.READY, RepPhase.UP -> {
                if (elbowAngle < 140f) {
                    phase = RepPhase.DESCENDING
                    currentRepMinAngle = elbowAngle
                } else if (elbowAngle > 158f) {
                    phase = RepPhase.UP
                }
            }
            RepPhase.DESCENDING -> {
                if (elbowAngle <= 96f) {
                    phase = RepPhase.BOTTOM
                    if (!hipDeviation) {
                        feedback = FormFeedback("Great depth! Drive back up", FeedbackSeverity.GOOD)
                    }
                } else if (elbowAngle > 152f) {
                    // Returned early without reaching full depth
                    if (currentRepMinAngle > 105f) {
                        recordError("Shallow push-up depth")
                        feedback = FormFeedback("Go lower — bend elbows to ~90°", FeedbackSeverity.WARNING, "Go lower on your push-up")
                        framePenalty += 22
                    }
                    phase = RepPhase.UP
                }
            }
            RepPhase.BOTTOM -> {
                if (elbowAngle > 108f) {
                    phase = RepPhase.ASCENDING
                }
            }
            RepPhase.ASCENDING -> {
                if (elbowAngle >= 156f) {
                    completeRep(framePenalty)
                    phase = RepPhase.UP
                    if (framePenalty == 0) {
                        feedback = FormFeedback("Rep $repCount clean!", FeedbackSeverity.GOOD, "$repCount")
                    }
                }
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val frameScore = (100 - framePenalty).coerceIn(0, 100)
        repScoreSamples.add(frameScore)
        currentRepScore = frameScore

        val elbowStatus = when {
            elbowAngle <= 96f || elbowAngle >= 156f -> FeedbackSeverity.GOOD
            else -> FeedbackSeverity.WARNING
        }
        jointStatus[PoseLandmarkIndex.LEFT_ELBOW] = elbowStatus
        jointStatus[PoseLandmarkIndex.RIGHT_ELBOW] = elbowStatus

        val badges = listOf(
            AngleBadge(
                landmarkIndex = if (lElbow.visibility >= rElbow.visibility) PoseLandmarkIndex.LEFT_ELBOW else PoseLandmarkIndex.RIGHT_ELBOW,
                label = "ELB",
                angleDegrees = elbowAngle,
                severity = elbowStatus,
            ),
            AngleBadge(
                landmarkIndex = if (lHip.visibility >= rHip.visibility) PoseLandmarkIndex.LEFT_HIP else PoseLandmarkIndex.RIGHT_HIP,
                label = "BODY",
                angleDegrees = bodyAngle,
                severity = if (hipDeviation) FeedbackSeverity.ERROR else FeedbackSeverity.GOOD,
            ),
        )

        return CoachingResult(
            exercise = ExerciseType.PUSH_UP,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = currentRepScore,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = jointStatus,
            angleBadges = badges,
            primaryMetricLabel = "ELBOW",
            primaryMetricValue = "${elbowAngle.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzeSquat(lm: List<LandmarkPoint>): CoachingResult {
        val lShoulder = lm[PoseLandmarkIndex.LEFT_SHOULDER]
        val rShoulder = lm[PoseLandmarkIndex.RIGHT_SHOULDER]
        val lHip = lm[PoseLandmarkIndex.LEFT_HIP]
        val rHip = lm[PoseLandmarkIndex.RIGHT_HIP]
        val lKnee = lm[PoseLandmarkIndex.LEFT_KNEE]
        val rKnee = lm[PoseLandmarkIndex.RIGHT_KNEE]
        val lAnkle = lm[PoseLandmarkIndex.LEFT_ANKLE]
        val rAnkle = lm[PoseLandmarkIndex.RIGHT_ANKLE]

        val lKneeAngle = BiomechanicsMath.angleDegrees(lHip, lKnee, lAnkle)
        val rKneeAngle = BiomechanicsMath.angleDegrees(rHip, rKnee, rAnkle)
        val kneeAngle = averageVisibleAngle(lKneeAngle, lKnee.visibility, rKneeAngle, rKnee.visibility)

        val shoulder = BiomechanicsMath.midpoint(lShoulder, rShoulder)
        val hip = BiomechanicsMath.midpoint(lHip, rHip)
        val torsoLean = BiomechanicsMath.torsoInclinationFromVertical(shoulder, hip)

        val hipWidth = BiomechanicsMath.distance2D(lHip, rHip).coerceAtLeast(0.05f)
        val kneeWidth = BiomechanicsMath.distance2D(lKnee, rKnee)
        val kneeValgus = kneeAngle < 140f && kneeWidth < hipWidth * 0.72f

        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()
        var feedback = FormFeedback("Solid squat mechanics!", FeedbackSeverity.GOOD)
        var framePenalty = 0

        if (torsoLean > 46f) {
            recordError("Excessive forward lean")
            feedback = FormFeedback("Chest up — avoid leaning too far forward", FeedbackSeverity.WARNING, "Keep your chest up")
            framePenalty += 22
            jointStatus[PoseLandmarkIndex.LEFT_SHOULDER] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_SHOULDER] = FeedbackSeverity.WARNING
        }

        if (kneeValgus) {
            recordError("Knees caving inward")
            feedback = FormFeedback("Push knees outward over toes", FeedbackSeverity.ERROR, "Push your knees out")
            framePenalty += 28
            jointStatus[PoseLandmarkIndex.LEFT_KNEE] = FeedbackSeverity.ERROR
            jointStatus[PoseLandmarkIndex.RIGHT_KNEE] = FeedbackSeverity.ERROR
        } else {
            val status = if (kneeAngle <= 105f || kneeAngle >= 158f) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.LEFT_KNEE] = status
            jointStatus[PoseLandmarkIndex.RIGHT_KNEE] = status
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> {
                if (kneeAngle < 148f) {
                    phase = RepPhase.DESCENDING
                    currentRepMinAngle = kneeAngle
                } else {
                    phase = RepPhase.UP
                }
            }
            RepPhase.DESCENDING -> {
                currentRepMinAngle = minOf(currentRepMinAngle, kneeAngle)
                if (kneeAngle <= 104f) {
                    phase = RepPhase.BOTTOM
                    if (framePenalty == 0) {
                        feedback = FormFeedback("Good depth! Drive through heels", FeedbackSeverity.GOOD)
                    }
                } else if (kneeAngle > 160f) {
                    if (currentRepMinAngle > 115f) {
                        recordError("Shallow squat depth")
                        feedback = FormFeedback("Drop deeper — aim for parallel", FeedbackSeverity.WARNING, "Squat deeper")
                        framePenalty += 20
                    }
                    phase = RepPhase.UP
                }
            }
            RepPhase.BOTTOM -> {
                if (kneeAngle > 116f) {
                    phase = RepPhase.ASCENDING
                }
            }
            RepPhase.ASCENDING -> {
                if (kneeAngle >= 158f) {
                    completeRep(framePenalty)
                    phase = RepPhase.UP
                    if (framePenalty == 0) {
                        feedback = FormFeedback("Rep $repCount locked in!", FeedbackSeverity.GOOD, "$repCount")
                    }
                }
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val frameScore = (100 - framePenalty).coerceIn(0, 100)
        repScoreSamples.add(frameScore)
        currentRepScore = frameScore

        val badges = listOf(
            AngleBadge(
                landmarkIndex = if (lKnee.visibility >= rKnee.visibility) PoseLandmarkIndex.LEFT_KNEE else PoseLandmarkIndex.RIGHT_KNEE,
                label = "KNEE",
                angleDegrees = kneeAngle,
                severity = if (kneeValgus) FeedbackSeverity.ERROR else FeedbackSeverity.GOOD,
            ),
            AngleBadge(
                landmarkIndex = PoseLandmarkIndex.LEFT_SHOULDER,
                label = "LEAN",
                angleDegrees = torsoLean,
                severity = if (torsoLean > 46f) FeedbackSeverity.WARNING else FeedbackSeverity.GOOD,
            ),
        )

        return CoachingResult(
            exercise = ExerciseType.SQUAT,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = currentRepScore,
            averageFormScore = getAverageFormScore(),
            feedback = feedback,
            jointStatus = jointStatus,
            angleBadges = badges,
            primaryMetricLabel = "KNEE",
            primaryMetricValue = "${kneeAngle.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzePlank(lm: List<LandmarkPoint>, dtSec: Float): CoachingResult {
        val shoulder = BiomechanicsMath.midpoint(
            lm[PoseLandmarkIndex.LEFT_SHOULDER],
            lm[PoseLandmarkIndex.RIGHT_SHOULDER],
        )
        val hip = BiomechanicsMath.midpoint(
            lm[PoseLandmarkIndex.LEFT_HIP],
            lm[PoseLandmarkIndex.RIGHT_HIP],
        )
        val ankle = BiomechanicsMath.midpoint(
            lm[PoseLandmarkIndex.LEFT_ANKLE],
            lm[PoseLandmarkIndex.RIGHT_ANKLE],
        )

        val bodyAngle = BiomechanicsMath.angleDegrees(shoulder, hip, ankle)
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()
        val feedback: FormFeedback
        val frameScore: Int

        val isSagging = bodyAngle < 160f && hip.y > (shoulder.y + ankle.y) * 0.5f
        val isPiked = bodyAngle < 160f && hip.y <= (shoulder.y + ankle.y) * 0.5f

        when {
            isSagging -> {
                recordError("Plank hips sagging")
                feedback = FormFeedback("Lift hips slightly & squeeze glutes", FeedbackSeverity.ERROR, "Lift your hips")
                frameScore = 62
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.ERROR
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.ERROR
            }
            isPiked -> {
                recordError("Plank hips too high")
                feedback = FormFeedback("Lower hips into a straight line", FeedbackSeverity.WARNING, "Lower your hips")
                frameScore = 76
                jointStatus[PoseLandmarkIndex.LEFT_HIP] = FeedbackSeverity.WARNING
                jointStatus[PoseLandmarkIndex.RIGHT_HIP] = FeedbackSeverity.WARNING
            }
            else -> {
                holdSeconds += dtSec
                feedback = FormFeedback("Rock-solid plank! Keep breathing", FeedbackSeverity.GOOD)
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
                    severity = if (bodyAngle >= 160f) FeedbackSeverity.GOOD else FeedbackSeverity.ERROR,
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
        val shoulder = BiomechanicsMath.midpoint(
            lm[PoseLandmarkIndex.LEFT_SHOULDER],
            lm[PoseLandmarkIndex.RIGHT_SHOULDER],
        )
        val hip = BiomechanicsMath.midpoint(lHip, rHip)

        val lKneeAngle = BiomechanicsMath.angleDegrees(lHip, lKnee, lAnkle)
        val rKneeAngle = BiomechanicsMath.angleDegrees(rHip, rKnee, rAnkle)
        val minKnee = minOf(lKneeAngle, rKneeAngle)
        val torsoLean = BiomechanicsMath.torsoInclinationFromVertical(shoulder, hip)

        var feedback = FormFeedback("Controlled lunge posture!", FeedbackSeverity.GOOD)
        var penalty = 0
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()

        if (torsoLean > 35f) {
            recordError("Torso leaning forward on lunge")
            feedback = FormFeedback("Stand taller — keep torso upright", FeedbackSeverity.WARNING, "Keep your torso upright")
            penalty += 22
            jointStatus[PoseLandmarkIndex.LEFT_SHOULDER] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_SHOULDER] = FeedbackSeverity.WARNING
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> if (minKnee < 145f) phase = RepPhase.DESCENDING
            RepPhase.DESCENDING -> if (minKnee <= 108f) phase = RepPhase.BOTTOM
            RepPhase.BOTTOM -> if (minKnee > 120f) phase = RepPhase.ASCENDING
            RepPhase.ASCENDING -> if (minKnee >= 156f) {
                completeRep(penalty)
                phase = RepPhase.UP
                if (penalty == 0) feedback = FormFeedback("Lunge $repCount strong!", FeedbackSeverity.GOOD, "$repCount")
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(0, 100)
        repScoreSamples.add(score)
        currentRepScore = score
        val kneeStatus = if (minKnee <= 108f || minKnee >= 156f) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING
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
        val handsUp = lWrist.y < lShoulder.y && rWrist.y < rShoulder.y
        val handsDown = lWrist.y > lShoulder.y + shoulderWidth * 0.35f &&
            rWrist.y > rShoulder.y + shoulderWidth * 0.35f

        var feedback = FormFeedback("Great rhythm!", FeedbackSeverity.GOOD)
        var penalty = 0
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()

        if (handsUp && spreadRatio < 1.35f) {
            recordError("Narrow stance on jumping jacks")
            feedback = FormFeedback("Hop feet wider apart at the top", FeedbackSeverity.WARNING, "Jump feet wider")
            penalty += 18
            jointStatus[PoseLandmarkIndex.LEFT_ANKLE] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_ANKLE] = FeedbackSeverity.WARNING
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> {
                if (handsUp && spreadRatio >= 1.25f) {
                    phase = RepPhase.BOTTOM // Open peak
                }
            }
            RepPhase.BOTTOM, RepPhase.DESCENDING -> {
                if (handsDown && spreadRatio < 1.15f) {
                    completeRep(penalty)
                    phase = RepPhase.UP
                    if (penalty == 0) feedback = FormFeedback("Jack $repCount!", FeedbackSeverity.GOOD, "$repCount")
                }
            }
            RepPhase.ASCENDING, RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(0, 100)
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
            jointStatus = jointStatus,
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

        val lUpperArmDrift = abs(lElbow.x - lHip.x)
        val rUpperArmDrift = abs(rElbow.x - rHip.x)
        val shoulderWidth = BiomechanicsMath.distance2D(lShoulder, rShoulder).coerceAtLeast(0.05f)
        val swinging = maxOf(lUpperArmDrift, rUpperArmDrift) > shoulderWidth * 0.65f

        var feedback = FormFeedback("Strict curl form!", FeedbackSeverity.GOOD)
        var penalty = 0
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()

        if (swinging) {
            recordError("Elbow swinging during curl")
            feedback = FormFeedback("Pin elbows closer to your ribs", FeedbackSeverity.WARNING, "Keep elbows pinned")
            penalty += 22
            jointStatus[PoseLandmarkIndex.LEFT_ELBOW] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_ELBOW] = FeedbackSeverity.WARNING
        }

        when (phase) {
            RepPhase.READY, RepPhase.UP -> if (elbowAngle < 128f) phase = RepPhase.ASCENDING
            RepPhase.ASCENDING -> if (elbowAngle <= 56f) phase = RepPhase.BOTTOM
            RepPhase.BOTTOM -> if (elbowAngle > 85f) phase = RepPhase.DESCENDING
            RepPhase.DESCENDING -> if (elbowAngle >= 150f) {
                completeRep(penalty)
                phase = RepPhase.UP
                if (penalty == 0) feedback = FormFeedback("Curl $repCount clean!", FeedbackSeverity.GOOD, "$repCount")
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(0, 100)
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
            jointStatus = jointStatus,
            angleBadges = listOf(
                AngleBadge(
                    landmarkIndex = PoseLandmarkIndex.LEFT_ELBOW,
                    label = "CURL",
                    angleDegrees = elbowAngle,
                    severity = if (swinging) FeedbackSeverity.WARNING else FeedbackSeverity.GOOD,
                ),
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

        val lElbowAngle = BiomechanicsMath.angleDegrees(lShoulder, lElbow, lWrist)
        val rElbowAngle = BiomechanicsMath.angleDegrees(rShoulder, rElbow, rWrist)
        val avgElbow = (lElbowAngle + rElbowAngle) * 0.5f
        val asymmetry = abs(lWrist.y - rWrist.y)

        var feedback = FormFeedback("Balanced overhead press!", FeedbackSeverity.GOOD)
        var penalty = 0
        val jointStatus = mutableMapOf<Int, FeedbackSeverity>()

        if (asymmetry > 0.11f) {
            recordError("Uneven shoulder press lockout")
            feedback = FormFeedback("Press both arms evenly overhead", FeedbackSeverity.WARNING, "Keep both arms even")
            penalty += 20
            jointStatus[PoseLandmarkIndex.LEFT_WRIST] = FeedbackSeverity.WARNING
            jointStatus[PoseLandmarkIndex.RIGHT_WRIST] = FeedbackSeverity.WARNING
        }

        val handsAboveHead = lWrist.y < lShoulder.y - 0.10f && rWrist.y < rShoulder.y - 0.10f
        when (phase) {
            RepPhase.READY, RepPhase.BOTTOM -> {
                if (avgElbow > 120f) phase = RepPhase.ASCENDING
            }
            RepPhase.ASCENDING -> {
                if (avgElbow >= 158f && handsAboveHead) phase = RepPhase.UP
            }
            RepPhase.UP -> {
                if (avgElbow < 130f) phase = RepPhase.DESCENDING
            }
            RepPhase.DESCENDING -> {
                if (avgElbow <= 98f) {
                    completeRep(penalty)
                    phase = RepPhase.BOTTOM
                    if (penalty == 0) feedback = FormFeedback("Press $repCount complete!", FeedbackSeverity.GOOD, "$repCount")
                }
            }
            RepPhase.HOLDING -> phase = RepPhase.READY
        }

        val score = (100 - penalty).coerceIn(0, 100)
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
            jointStatus = jointStatus,
            angleBadges = listOf(
                AngleBadge(
                    landmarkIndex = PoseLandmarkIndex.LEFT_ELBOW,
                    label = "PRESS",
                    angleDegrees = avgElbow,
                    severity = if (penalty == 0) FeedbackSeverity.GOOD else FeedbackSeverity.WARNING,
                ),
            ),
            primaryMetricLabel = "ELBOW",
            primaryMetricValue = "${avgElbow.toInt()}°",
            bodyDetected = true,
        )
    }

    private fun analyzeBurpee(lm: List<LandmarkPoint>, elbowAngle: Float): CoachingResult {
        val shoulder = BiomechanicsMath.midpoint(
            lm[PoseLandmarkIndex.LEFT_SHOULDER],
            lm[PoseLandmarkIndex.RIGHT_SHOULDER],
        )
        val hip = BiomechanicsMath.midpoint(
            lm[PoseLandmarkIndex.LEFT_HIP],
            lm[PoseLandmarkIndex.RIGHT_HIP],
        )
        val torsoTilt = BiomechanicsMath.torsoInclinationFromVertical(shoulder, hip)

        var feedback = FormFeedback("Keep driving through the burpee!", FeedbackSeverity.GOOD)
        val isPlank = torsoTilt >= 55f
        val isStanding = torsoTilt <= 30f

        if (isPlank) {
            burpeeSawPlank = true
            phase = if (elbowAngle < 110f) RepPhase.BOTTOM else RepPhase.DESCENDING
            feedback = FormFeedback("Plank hit! Snap feet forward", FeedbackSeverity.GOOD)
        } else if (isStanding && burpeeSawPlank) {
            completeRep(0)
            burpeeSawPlank = false
            phase = RepPhase.UP
            feedback = FormFeedback("Burpee $repCount!", FeedbackSeverity.GOOD, "$repCount")
        } else {
            phase = if (burpeeSawPlank) RepPhase.ASCENDING else RepPhase.READY
        }

        repScoreSamples.add(92)
        currentRepScore = 92

        return CoachingResult(
            exercise = ExerciseType.BURPEE,
            repCount = repCount,
            holdSeconds = holdSeconds,
            phase = phase,
            currentFormScore = 92,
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
        val repScore = (100 - framePenalty).coerceIn(50, 100)
        completedRepScores.add(repScore)
        currentRepMinAngle = 180f
        currentRepMaxAngle = 0f
    }

    private fun recordError(cue: String) {
        errorCounts[cue] = (errorCounts[cue] ?: 0) + 1
    }

    private fun averageVisibleAngle(a: Float, visA: Float, b: Float, visB: Float): Float = when {
        visA >= 0.35f && visB >= 0.35f -> (a + b) * 0.5f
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
