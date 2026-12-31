package com.sportform.ai.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sportform.ai.coach.VoiceCoach
import com.sportform.ai.data.WorkoutHistoryStore
import com.sportform.ai.engine.DemoPoseGenerator
import com.sportform.ai.engine.ExerciseAnalyzer
import com.sportform.ai.engine.SurfaceDetector
import com.sportform.ai.model.CoachingResult
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.FeedbackSeverity
import com.sportform.ai.model.FormFeedback
import com.sportform.ai.model.LandmarkPoint
import com.sportform.ai.model.PoseModelTier
import com.sportform.ai.model.RepPhase
import com.sportform.ai.model.SurfaceAnalysis
import com.sportform.ai.model.SurfaceType
import com.sportform.ai.model.WorkoutProgram
import com.sportform.ai.model.WorkoutSessionRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SportFormUiState(
    val selectedExercise: ExerciseType = ExerciseType.PUSH_UP,
    val activeProgram: WorkoutProgram? = null,
    val modelTier: PoseModelTier = PoseModelTier.FULL,
    val autoDetectEnabled: Boolean = false,
    val voiceEnabled: Boolean = true,
    val useFrontCamera: Boolean = true,
    val demoModeEnabled: Boolean = false,
    val landmarks: List<LandmarkPoint> = emptyList(),
    val coaching: CoachingResult = CoachingResult(
        exercise = ExerciseType.PUSH_UP,
        repCount = 0,
        holdSeconds = 0f,
        phase = RepPhase.READY,
        currentFormScore = 100,
        averageFormScore = 100,
        feedback = FormFeedback("Position your body in frame", FeedbackSeverity.GOOD),
        jointStatus = emptyMap(),
        angleBadges = emptyList(),
        primaryMetricLabel = "ELBOW",
        primaryMetricValue = "--",
        bodyDetected = false,
    ),
    val surface: SurfaceAnalysis = SurfaceAnalysis(
        type = SurfaceType.UNKNOWN,
        confidence = 0f,
        greenRatio = 0f,
        averageBrightness = 0.5f,
    ),
    val inferenceLatencyMs: Long = 0L,
    val sessionSavedMessage: String? = null,
    val cameraError: String? = null,
    val history: List<WorkoutSessionRecord> = emptyList(),
)

class SportFormViewModel(application: Application) : AndroidViewModel(application) {
    private val analyzer = ExerciseAnalyzer(ExerciseType.PUSH_UP)
    private val surfaceDetector = SurfaceDetector()
    private val voiceCoach = VoiceCoach(application)
    private val historyStore = WorkoutHistoryStore(application)

    private val _uiState = MutableStateFlow(
        SportFormUiState(history = historyStore.loadSessions())
    )
    val uiState: StateFlow<SportFormUiState> = _uiState.asStateFlow()

    private var sessionStartMs: Long = System.currentTimeMillis()
    private var demoJob: Job? = null

    fun selectExercise(exercise: ExerciseType) {
        analyzer.setExercise(exercise, resetStats = true)
        sessionStartMs = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                selectedExercise = exercise,
                landmarks = emptyList(),
                coaching = state.coaching.copy(
                    exercise = exercise,
                    repCount = 0,
                    holdSeconds = 0f,
                    phase = RepPhase.READY,
                    currentFormScore = 100,
                    averageFormScore = 100,
                    feedback = FormFeedback(exercise.idealCue, FeedbackSeverity.GOOD),
                    jointStatus = emptyMap(),
                    angleBadges = emptyList(),
                ),
                sessionSavedMessage = null,
            )
        }
    }

    fun startProgram(program: WorkoutProgram) {
        _uiState.update { it.copy(activeProgram = program) }
        selectExercise(program.primaryExercise)
    }

    fun toggleModelTier() {
        val next = if (_uiState.value.modelTier == PoseModelTier.FULL) {
            PoseModelTier.LITE
        } else {
            PoseModelTier.FULL
        }
        _uiState.update { it.copy(modelTier = next) }
    }

    fun toggleAutoDetect() {
        _uiState.update { it.copy(autoDetectEnabled = !it.autoDetectEnabled) }
    }

    fun toggleVoiceCoach() {
        val next = !_uiState.value.voiceEnabled
        voiceCoach.setEnabled(next)
        _uiState.update { it.copy(voiceEnabled = next) }
    }

    fun flipCamera() {
        _uiState.update { it.copy(useFrontCamera = !it.useFrontCamera) }
    }

    fun setDemoMode(enabled: Boolean) {
        if (_uiState.value.demoModeEnabled == enabled) return
        _uiState.update { it.copy(demoModeEnabled = enabled, cameraError = null) }
        if (enabled) {
            surfaceDetector.setSimulatedSurface(SurfaceType.GRASS)
            _uiState.update {
                it.copy(
                    surface = SurfaceAnalysis(SurfaceType.GRASS, 0.92f, 0.64f, 0.58f),
                )
            }
            startDemoLoop()
        } else {
            demoJob?.cancel()
            demoJob = null
            surfaceDetector.reset()
        }
    }

    private fun startDemoLoop() {
        demoJob?.cancel()
        demoJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            while (_uiState.value.demoModeEnabled) {
                val now = System.currentTimeMillis()
                val elapsedSec = (now - startMs) / 1000f
                val exercise = _uiState.value.selectedExercise
                val fakePose = DemoPoseGenerator.generateFrame(exercise, elapsedSec)
                onLandmarksDetected(fakePose, now, inferenceMs = if (_uiState.value.modelTier == PoseModelTier.FULL) 24L else 13L)
                delay(33L)
            }
        }
    }

    fun onLandmarksDetected(
        landmarks: List<LandmarkPoint>,
        timestampMs: Long,
        inferenceMs: Long,
    ) {
        val prevReps = analyzer.getRepCount()
        val result = analyzer.analyze(
            rawLandmarks = landmarks,
            timestampMs = timestampMs,
            autoDetect = _uiState.value.autoDetectEnabled,
        )

        if (result.repCount > prevReps) {
            voiceCoach.speak("${result.repCount}", force = true, minCooldownMs = 400L)
        } else if (result.feedback.severity == FeedbackSeverity.ERROR && result.feedback.voiceText != null) {
            voiceCoach.speak(result.feedback.voiceText)
        } else if (result.autoDetectedChanged) {
            voiceCoach.speak("Switching to ${result.exercise.displayName}", force = true)
        }

        _uiState.update { state ->
            state.copy(
                selectedExercise = result.exercise,
                landmarks = landmarks,
                coaching = result,
                inferenceLatencyMs = inferenceMs,
            )
        }
    }

    fun onSurfaceFrame(bitmap: Bitmap, timestampMs: Long) {
        if (_uiState.value.demoModeEnabled) return
        val analysis = surfaceDetector.analyze(bitmap, timestampMs)
        if (analysis != _uiState.value.surface) {
            _uiState.update { it.copy(surface = analysis) }
        }
    }

    fun onCameraError(message: String) {
        _uiState.update { it.copy(cameraError = message) }
    }

    fun resetCurrentSet() {
        analyzer.reset()
        sessionStartMs = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                coaching = state.coaching.copy(
                    repCount = 0,
                    holdSeconds = 0f,
                    phase = RepPhase.READY,
                    currentFormScore = 100,
                    averageFormScore = 100,
                    feedback = FormFeedback("Ready for your next set!", FeedbackSeverity.GOOD),
                ),
                sessionSavedMessage = null,
            )
        }
    }

    fun saveCurrentSession() {
        val state = _uiState.value
        val reps = analyzer.getRepCount()
        val holdSec = analyzer.getHoldSeconds().toInt()
        if (reps == 0 && holdSec == 0) {
            _uiState.update { it.copy(sessionSavedMessage = "Finish at least 1 rep or hold first") }
            return
        }
        val durationSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).toInt().coerceAtLeast(1)
        val record = WorkoutSessionRecord(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            exercise = state.selectedExercise,
            totalReps = reps,
            holdSeconds = holdSec,
            averageFormScore = analyzer.getAverageFormScore(),
            durationSeconds = durationSec,
            topErrorCue = analyzer.getTopErrorCue(),
        )
        historyStore.saveSession(record)
        resetCurrentSet()
        _uiState.update {
            it.copy(
                history = historyStore.loadSessions(),
                sessionSavedMessage = "Saved ${record.exercise.displayName}!",
            )
        }
    }

    fun clearHistory() {
        historyStore.clearAll()
        _uiState.update { it.copy(history = emptyList()) }
    }

    override fun onCleared() {
        super.onCleared()
        demoJob?.cancel()
        voiceCoach.shutdown()
    }
}
