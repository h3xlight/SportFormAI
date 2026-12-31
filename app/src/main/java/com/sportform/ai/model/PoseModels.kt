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
 * Pretrained MediaPipe neural network model tiers bundled offline in assets/.
 */
enum class PoseModelTier(
    val label: String,
    val assetPath: String,
    val description: String,
) {
    FULL(
        label = "FULL",
        assetPath = "pose_landmarker_full.task",
        description = "9.0 MB BlazePose Full · High accuracy 3D weights",
    ),
    LITE(
        label = "LITE",
        assetPath = "pose_landmarker_lite.task",
        description = "5.6 MB BlazePose Lite · Ultra-fast battery saver",
    ),
}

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
    val shortName: String,
    val muscleGroup: String,
    val difficultyLevel: Int, // 1..3
    val idealCue: String,
    val targetAngleSummary: String,
    val checkpoints: List<String>,
    val isHoldExercise: Boolean = false,
) {
    PUSH_UP(
        displayName = "Push-Ups",
        shortName = "Push",
        muscleGroup = "Chest · Triceps · Core",
        difficultyLevel = 2,
        idealCue = "Keep a smooth line and lower your chest naturally",
        targetAngleSummary = "Elbow ≤112° bottom · ≥145° top",
        checkpoints = listOf(
            "Relaxed straight torso from shoulders to ankles",
            "Bend elbows comfortably below ~110°",
            "Smooth press back up without rushing",
        ),
    ),
    SQUAT(
        displayName = "Squats",
        shortName = "Squat",
        muscleGroup = "Quads · Glutes · Core",
        difficultyLevel = 1,
        idealCue = "Sit hips back, chest tall, knees comfy over toes",
        targetAngleSummary = "Knee ≤118° bottom · ≥148° top",
        checkpoints = listOf(
            "Drop hips down to a comfortable depth",
            "Keep chest proud through the movement",
            "Track knees gently over your feet",
        ),
    ),
    PLANK(
        displayName = "Plank",
        shortName = "Plank",
        muscleGroup = "Core · Shoulders · Glutes",
        difficultyLevel = 1,
        idealCue = "Breathe steady and hold a strong natural line",
        targetAngleSummary = "Body line 148°–180°",
        checkpoints = listOf(
            "Lightly brace core and glutes",
            "Keep neck relaxed looking at the floor",
            "Avoid letting hips drop too low",
        ),
        isHoldExercise = true,
    ),
    LUNGE(
        displayName = "Lunges",
        shortName = "Lunge",
        muscleGroup = "Quads · Hamstrings · Glutes",
        difficultyLevel = 2,
        idealCue = "Step comfortably and keep torso balanced",
        targetAngleSummary = "Front knee ≤122° bottom",
        checkpoints = listOf(
            "Controlled dip with front knee steady",
            "Keep torso tall and relaxed",
            "Push smoothly back to standing",
        ),
    ),
    JUMPING_JACK(
        displayName = "Jumping Jacks",
        shortName = "Jacks",
        muscleGroup = "Full Body · Cardio",
        difficultyLevel = 1,
        idealCue = "Light bounces, hands above shoulders, wide feet",
        targetAngleSummary = "Overhead wrists · Wide stance",
        checkpoints = listOf(
            "Swing hands smoothly overhead",
            "Hop feet wider than shoulders",
            "Land softly on the balls of your feet",
        ),
    ),
    BICEP_CURL(
        displayName = "Bicep Curls",
        shortName = "Curls",
        muscleGroup = "Biceps · Forearms",
        difficultyLevel = 1,
        idealCue = "Smooth curls with elbows close to your sides",
        targetAngleSummary = "Elbow ≥138° bottom · ≤68° top",
        checkpoints = listOf(
            "Extend arms smoothly at the bottom",
            "Curl hands toward shoulders at top",
            "Minimize heavy torso swinging",
        ),
    ),
    SHOULDER_PRESS(
        displayName = "Shoulder Press",
        shortName = "Press",
        muscleGroup = "Deltoids · Triceps · Core",
        difficultyLevel = 2,
        idealCue = "Press smoothly overhead keeping both sides balanced",
        targetAngleSummary = "Elbow ≤110° start · ≥146° top",
        checkpoints = listOf(
            "Drive arms evenly upward",
            "Keep ribs down and core lightly braced",
            "Lower under control back to start",
        ),
    ),
    BURPEE(
        displayName = "Burpees",
        shortName = "Burpee",
        muscleGroup = "Full Body · Conditioning",
        difficultyLevel = 3,
        idealCue = "Flow smoothly: squat → plank → stand tall",
        targetAngleSummary = "Standing → Plank → Standing",
        checkpoints = listOf(
            "Hit a brief plank position on the floor",
            "Step or hop feet smoothly back in",
            "Finish tall with a controlled rhythm",
        ),
    ),
}

data class WorkoutProgram(
    val id: String,
    val title: String,
    val subtitle: String,
    val durationMinutes: Int,
    val intensityTag: String,
    val exercises: List<ExerciseType>,
    val primaryExercise: ExerciseType,
)

object CuratedPrograms {
    val ALL: List<WorkoutProgram> = listOf(
        WorkoutProgram(
            id = "daily_ignition",
            title = "Daily Ignition",
            subtitle = "Balanced full-body primer tuned for real camera tracking",
            durationMinutes = 8,
            intensityTag = "FEATURED",
            exercises = listOf(ExerciseType.PUSH_UP, ExerciseType.SQUAT, ExerciseType.PLANK),
            primaryExercise = ExerciseType.PUSH_UP,
        ),
        WorkoutProgram(
            id = "upper_flow",
            title = "Upper Flow",
            subtitle = "Push, press & curl circuit for clean shoulder mechanics",
            durationMinutes = 10,
            intensityTag = "STRENGTH",
            exercises = listOf(ExerciseType.PUSH_UP, ExerciseType.SHOULDER_PRESS, ExerciseType.BICEP_CURL),
            primaryExercise = ExerciseType.SHOULDER_PRESS,
        ),
        WorkoutProgram(
            id = "leg_engine",
            title = "Leg Engine",
            subtitle = "Deep squat & lunge stability builder for indoor or grass",
            durationMinutes = 9,
            intensityTag = "LOWER BODY",
            exercises = listOf(ExerciseType.SQUAT, ExerciseType.LUNGE),
            primaryExercise = ExerciseType.SQUAT,
        ),
        WorkoutProgram(
            id = "cardio_spark",
            title = "Cardio Spark",
            subtitle = "High-energy conditioning with jumping jacks & burpees",
            durationMinutes = 6,
            intensityTag = "HIIT",
            exercises = listOf(ExerciseType.JUMPING_JACK, ExerciseType.BURPEE),
            primaryExercise = ExerciseType.JUMPING_JACK,
        ),
    )
}

enum class RepPhase(val label: String) {
    READY("READY"),
    UP("TOP"),
    DESCENDING("DOWN"),
    BOTTOM("PEAK"),
    ASCENDING("DRIVE"),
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
        tip = "Grass detected — widen your stance slightly for natural grip.",
    ),
    TRACK_OUTDOOR(
        label = "OUTDOOR",
        tip = "Outdoor surface detected — great lighting for pose tracking.",
    ),
    INDOOR_FLOOR(
        label = "INDOOR",
        tip = "Indoor floor detected — stable footing for controlled reps.",
    ),
    LOW_LIGHT(
        label = "LOW LIGHT",
        tip = "Dim lighting — face a window or lamp for sharper landmarks.",
    ),
    UNKNOWN(
        label = "SURFACE",
        tip = "Show your full body & floor for automatic surface calibration.",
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
