package com.sportform.ai.model

/**
 * Normalized 3D pose landmark matching MediaPipe Pose Landmarker's 33-point schema.
 */
data class LandmarkPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f,
)

/**
 * MediaPipe Pose landmark indices used across our biomechanics engine.
 */
object PoseLandmarkIndex {
    const val NOSE = 0
    const val LEFT_EYE_INNER = 1
    const val LEFT_EYE = 2
    const val LEFT_EYE_OUTER = 3
    const val RIGHT_EYE_INNER = 4
    const val RIGHT_EYE = 5
    const val RIGHT_EYE_OUTER = 6
    const val LEFT_EAR = 7
    const val RIGHT_EAR = 8
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val LEFT_HEEL = 29
    const val RIGHT_HEEL = 30
    const val LEFT_FOOT_INDEX = 31
    const val RIGHT_FOOT_INDEX = 32

    /** Bone connections for skeleton overlay rendering. */
    val SKELETON_CONNECTIONS: List<Pair<Int, Int>> = listOf(
        LEFT_SHOULDER to RIGHT_SHOULDER,
        LEFT_SHOULDER to LEFT_ELBOW,
        LEFT_ELBOW to LEFT_WRIST,
        RIGHT_SHOULDER to RIGHT_ELBOW,
        RIGHT_ELBOW to RIGHT_WRIST,
        LEFT_SHOULDER to LEFT_HIP,
        RIGHT_SHOULDER to RIGHT_HIP,
        LEFT_HIP to RIGHT_HIP,
        LEFT_HIP to LEFT_KNEE,
        LEFT_KNEE to LEFT_ANKLE,
        RIGHT_HIP to RIGHT_KNEE,
        RIGHT_KNEE to RIGHT_ANKLE,
        LEFT_ANKLE to LEFT_HEEL,
        LEFT_HEEL to LEFT_FOOT_INDEX,
        RIGHT_ANKLE to RIGHT_HEEL,
        RIGHT_HEEL to RIGHT_FOOT_INDEX,
    )
}

enum class ExerciseType(
    val displayName: String,
    val muscleGroup: String,
    val idealCue: String,
    val targetAngleSummary: String,
    val checkpoints: List<String>,
    val isHoldExercise: Boolean = false,
) {
    PUSH_UP(
        displayName = "Push-Ups",
        muscleGroup = "Chest · Triceps · Core",
        idealCue = "Keep body straight and lower chest until elbows hit ~90°",
        targetAngleSummary = "Elbow: 165° top → 85° bottom · Body: >160°",
        checkpoints = listOf(
            "Straight line from shoulders through hips to ankles",
            "Lower until elbow angle reaches 90° or below",
            "Full lockout at the top without shrugging",
        ),
    ),
    SQUAT(
        displayName = "Squats",
        muscleGroup = "Quads · Glutes · Core",
        idealCue = "Sit hips back, chest tall, knees tracking over toes",
        targetAngleSummary = "Knee: 170° top → 90° bottom · Torso lean <40°",
        checkpoints = listOf(
            "Reach parallel (knee angle ≤ 100°)",
            "Avoid rounding or leaning excessively forward",
            "Keep knees aligned — prevent inward cave-in",
        ),
    ),
    PLANK(
        displayName = "Plank",
        muscleGroup = "Core · Shoulders · Glutes",
        idealCue = "Hold a rigid straight line without sagging hips",
        targetAngleSummary = "Shoulder-Hip-Ankle: 165°–180°",
        checkpoints = listOf(
            "Engage glutes to stop hips from dropping",
            "Keep hips low — avoid piking upward",
            "Stack shoulders above elbows",
        ),
        isHoldExercise = true,
    ),
    LUNGE(
        displayName = "Lunges",
        muscleGroup = "Quads · Hamstrings · Glutes",
        idealCue = "Step long, drop back knee low, keep torso upright",
        targetAngleSummary = "Front knee: ~90° · Back knee: ~90°",
        checkpoints = listOf(
            "Drop until front knee reaches ~90°–105°",
            "Keep torso upright rather than collapsing forward",
            "Keep front shin controlled over midfoot",
        ),
    ),
    JUMPING_JACK(
        displayName = "Jumping Jacks",
        muscleGroup = "Full Body · Cardio",
        idealCue = "Reach wrists overhead and hop feet wide smoothly",
        targetAngleSummary = "Overhead wrists + wide ankle stance",
        checkpoints = listOf(
            "Bring wrists above shoulders at the top",
            "Spread feet wider than shoulder width",
            "Return cleanly to neutral standing position",
        ),
    ),
    BICEP_CURL(
        displayName = "Bicep Curls",
        muscleGroup = "Biceps · Forearms",
        idealCue = "Pin elbows to your ribs and curl through full range",
        targetAngleSummary = "Elbow: 160° bottom → 45° top",
        checkpoints = listOf(
            "Full extension at the bottom",
            "Squeeze wrists near shoulders at the top",
            "Avoid swinging elbows forward or leaning back",
        ),
    ),
    SHOULDER_PRESS(
        displayName = "Shoulder Press",
        muscleGroup = "Deltoids · Triceps · Core",
        idealCue = "Press symmetrically overhead without arching your back",
        targetAngleSummary = "Elbow: 85° start → 165° lockout",
        checkpoints = listOf(
            "Press both arms evenly to full lockout",
            "Keep ribs down and torso vertical",
            "Lower under control back to ear/shoulder height",
        ),
    ),
    BURPEE(
        displayName = "Burpees",
        muscleGroup = "Full Body · Conditioning",
        idealCue = "Flow smoothly: squat down, hit plank, return, jump up",
        targetAngleSummary = "Standing → Plank → Standing/Jump",
        checkpoints = listOf(
            "Reach a full straight-body plank position",
            "Stand all the way up and finish tall",
            "Maintain steady rhythm without rushing form",
        ),
    ),
}

enum class RepPhase(val label: String) {
    READY("READY"),
    UP("TOP"),
    DESCENDING("DOWN"),
    BOTTOM("BOTTOM"),
    ASCENDING("UP"),
    HOLDING("HOLD"),
}

enum class FeedbackSeverity {
    GOOD,
    WARNING,
    ERROR,
}

data class FormFeedback(
    val message: String,
    val severity: FeedbackSeverity,
    val voiceText: String? = null,
)

enum class SurfaceType(
    val label: String,
    val tip: String,
) {
    GRASS(
        label = "GRASS",
        tip = "Grass detected — widen stance slightly for uneven ground stability.",
    ),
    TRACK_OUTDOOR(
        label = "OUTDOOR",
        tip = "Outdoor surface detected — good traction for dynamic drills.",
    ),
    INDOOR_FLOOR(
        label = "INDOOR",
        tip = "Indoor floor/mat detected — stable surface for controlled reps.",
    ),
    LOW_LIGHT(
        label = "LOW LIGHT",
        tip = "Lighting is dim — face a brighter light source for sharper tracking.",
    ),
    UNKNOWN(
        label = "SURFACE",
        tip = "Point the camera so your full body and ground are visible.",
    ),
}

data class SurfaceAnalysis(
    val type: SurfaceType,
    val confidence: Float,
    val greenRatio: Float,
    val averageBrightness: Float,
)

data class AngleBadge(
    val landmarkIndex: Int,
    val label: String,
    val angleDegrees: Float,
    val severity: FeedbackSeverity,
)

data class CoachingResult(
    val exercise: ExerciseType,
    val repCount: Int,
    val holdSeconds: Float,
    val phase: RepPhase,
    val currentFormScore: Int,
    val averageFormScore: Int,
    val feedback: FormFeedback,
    val jointStatus: Map<Int, FeedbackSeverity>,
    val angleBadges: List<AngleBadge>,
    val primaryMetricLabel: String,
    val primaryMetricValue: String,
    val bodyDetected: Boolean,
    val autoDetectedChanged: Boolean = false,
)

data class WorkoutSessionRecord(
    val id: String,
    val timestampMillis: Long,
    val exercise: ExerciseType,
    val totalReps: Int,
    val holdSeconds: Int,
    val averageFormScore: Int,
    val durationSeconds: Int,
    val topErrorCue: String?,
)
