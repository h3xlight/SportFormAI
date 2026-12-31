# SportForm AI — On-Device Android Sports Form Coach

Real-time Android workout coaching app built with **Kotlin**, **Jetpack Compose (Material 3)**, **CameraX**, and **Google MediaPipe Pose Landmarker** (`pose_landmarker_lite.task`, 33 3D body landmarks, bundled offline inside `app/src/main/assets/`).

## Features

- **8 Supported Exercises** with real-time rep counting, phase detection, and biomechanical form correction:
  - Push-Ups (elbow depth, hip sag / pike detection)
  - Squats (parallel depth, torso forward lean, knee valgus cave-in)
  - Plank (continuous hold timer, straight-line alignment)
  - Lunges (knee flexion depth, upright torso)
  - Jumping Jacks (overhead reach, foot spread width)
  - Bicep Curls (full ROM, elbow swing/drift check)
  - Shoulder Press (overhead lockout, arm symmetry)
  - Burpees (multi-phase standing → plank → standing state machine)
- **Auto-Detect Mode**: Automatically infers the active exercise from body posture and joint motion.
- **Grass & Surface Detection** (`SurfaceDetector.kt`): Fast lower-frame ROI analyzer classifying **Grass / Turf**, **Outdoor Track / Concrete**, **Indoor Floor / Mat**, and **Low Light** with stability coaching tips.
- **Athletic Dark HUD**:
  - Color-coded 33-point skeleton overlay (green = good, amber = warning, red = error)
  - Live floating joint angle badges (`ELB`, `BODY`, `KNEE`, `LEAN`, `LINE`)
  - Animated radial **Form Score Arc Gauge** & viewfinder brackets
  - Exercise Library with target angle summaries and checkpoints
  - Performance History screen with **Form Score Trend chart** (persisted locally via `SharedPreferences`)
- **Voice Coach**: Debounced Android `TextToSpeech` announcing rep counts and corrective cues hands-free.
- **Interactive Demo Mode**: Test the skeleton overlay, rep counter, form correction cues, and surface badge without a live camera.

## Project Structure

```
SportFormAI/
├── app/src/main/
│   ├── assets/pose_landmarker_lite.task   # Bundled MediaPipe Pose model (offline)
│   └── java/com/sportform/ai/
│       ├── coach/VoiceCoach.kt            # Debounced TTS coach
│       ├── data/WorkoutHistoryStore.kt    # Local session persistence
│       ├── engine/
│       │   ├── BiomechanicsMath.kt        # Joint angles & EMA landmark smoother
│       │   ├── DemoPoseGenerator.kt       # Camera-free animated pose simulator
│       │   ├── ExerciseAnalyzer.kt        # 8-exercise state machine & form scorer
│       │   └── SurfaceDetector.kt         # Grass / floor / outdoor / low-light ROI
│       ├── model/PoseModels.kt            # Landmarks, exercises, feedback models
│       ├── vision/PoseLandmarkerHelper.kt # MediaPipe LIVE_STREAM wrapper (GPU/CPU)
│       ├── ui/
│       │   ├── SportFormViewModel.kt      # State management
│       │   ├── components/                # Skeleton Canvas, gauges, trend chart
│       │   ├── screens/                   # LiveCoach, ExerciseLibrary, History
│       │   └── theme/Theme.kt             # Dark athletic Material 3 theme
│       └── MainActivity.kt
└── app/src/test/java/com/sportform/ai/
    └── ExerciseAnalyzerTest.kt            # Unit tests
```

## Build & Install

```bash
# Run unit tests and build debug APK
gradle testDebugUnitTest assembleDebug

# APK output:
# app/build/outputs/apk/debug/app-debug.apk

# Install on a connected Android device or emulator:
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
