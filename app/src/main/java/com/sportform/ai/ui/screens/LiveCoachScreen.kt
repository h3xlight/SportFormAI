package com.sportform.ai.ui.screens

import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.FeedbackSeverity
import com.sportform.ai.model.PoseModelTier
import com.sportform.ai.model.RepPhase
import com.sportform.ai.model.SurfaceType
import com.sportform.ai.ui.SportFormUiState
import com.sportform.ai.ui.components.FormScoreGauge
import com.sportform.ai.ui.components.PoseOverlayCanvas
import com.sportform.ai.ui.components.ViewfinderBrackets
import com.sportform.ai.ui.components.exerciseIcon
import com.sportform.ai.ui.theme.SportColors
import com.sportform.ai.vision.PoseLandmarkerHelper
import java.util.concurrent.Executors

@Composable
fun LiveCoachScreen(
    uiState: SportFormUiState,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelectExercise: (ExerciseType) -> Unit,
    onToggleModelTier: () -> Unit,
    onToggleAutoDetect: () -> Unit,
    onToggleVoice: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onResetSet: () -> Unit,
    onSaveSession: () -> Unit,
    onLandmarksDetected: (List<com.sportform.ai.model.LandmarkPoint>, Long, Long) -> Unit,
    onSurfaceFrame: (android.graphics.Bitmap, Long) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val feedbackColor by animateColorAsState(
        targetValue = when (uiState.coaching.feedback.severity) {
            FeedbackSeverity.GOOD -> SportColors.Good
            FeedbackSeverity.WARNING -> SportColors.Warning
            FeedbackSeverity.ERROR -> SportColors.Brand
        },
        label = "feedbackColor",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SportColors.Void),
    ) {
        // Camera background OR warm-obsidian studio backdrop in Demo mode
        if (uiState.demoModeEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF14111E), Color(0xFF10131C), SportColors.Void),
                        ),
                    ),
            )
        } else if (hasCameraPermission) {
            CameraPreviewWithPose(
                modelTier = uiState.modelTier,
                useFrontCamera = uiState.useFrontCamera,
                onLandmarksDetected = onLandmarksDetected,
                onSurfaceFrame = onSurfaceFrame,
                onCameraError = onCameraError,
            )
        } else {
            WelcomeLaunchBackdrop(
                onRequestPermission = onRequestPermission,
                onStartDemo = { onToggleDemo(true) },
            )
        }

        // Minimal viewfinder reticle & dual-tone 33-point skeleton
        ViewfinderBrackets(color = feedbackColor, modifier = Modifier.fillMaxSize())
        PoseOverlayCanvas(
            landmarks = uiState.landmarks,
            jointStatus = uiState.coaching.jointStatus,
            angleBadges = uiState.coaching.angleBadges,
            modifier = Modifier.fillMaxSize(),
        )

        // Atmospheric top & bottom scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(SportColors.Void.copy(alpha = 0.88f), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, SportColors.Void.copy(alpha = 0.96f)),
                    ),
                ),
        )

        // Top telemetry header + compact exercise pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Model tier & latency chip (tap to toggle FULL vs LITE pretrained weights)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SportColors.Surface.copy(alpha = 0.86f))
                        .border(1.dp, SportColors.Border, RoundedCornerShape(999.dp))
                        .clickable { onToggleModelTier() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = "Switch pose model",
                        tint = SportColors.Accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (uiState.demoModeEnabled) "DEMO · ${uiState.modelTier.label}" else uiState.modelTier.label,
                        color = SportColors.TextPrimary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    if (uiState.inferenceLatencyMs > 0L) {
                        Text(
                            text = "${uiState.inferenceLatencyMs}ms",
                            color = SportColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioIconButton(
                        active = uiState.autoDetectEnabled,
                        activeColor = SportColors.Accent,
                        icon = Icons.Default.AutoAwesome,
                        contentDescription = "Auto-detect exercise",
                        onClick = onToggleAutoDetect,
                    )
                    StudioIconButton(
                        active = uiState.voiceEnabled,
                        activeColor = SportColors.Good,
                        icon = if (uiState.voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle voice coach",
                        onClick = onToggleVoice,
                    )
                    StudioIconButton(
                        active = uiState.demoModeEnabled,
                        activeColor = SportColors.Brand,
                        icon = Icons.Default.PlayArrow,
                        contentDescription = "Toggle demo mode",
                        onClick = { onToggleDemo(!uiState.demoModeEnabled) },
                    )
                    if (!uiState.demoModeEnabled && hasCameraPermission) {
                        StudioIconButton(
                            active = false,
                            activeColor = SportColors.TextPrimary,
                            icon = Icons.Default.Cameraswitch,
                            contentDescription = "Flip camera",
                            onClick = onFlipCamera,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                ExerciseType.entries.forEach { exercise ->
                    val selected = exercise == uiState.selectedExercise
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) SportColors.Brand
                                else SportColors.Surface.copy(alpha = 0.78f),
                            )
                            .border(
                                1.dp,
                                if (selected) SportColors.Brand else SportColors.Border,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { onSelectExercise(exercise) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = exerciseIcon(exercise),
                            contentDescription = null,
                            tint = if (selected) SportColors.Void else SportColors.TextSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = exercise.shortName,
                            color = if (selected) SportColors.Void else SportColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Bottom HERO Rep Counter & Coaching Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Surface chip (Grass / Outdoor / Indoor / Low Light)
            if (uiState.surface.type != SurfaceType.UNKNOWN) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SportColors.Surface.copy(alpha = 0.80f))
                        .border(1.dp, SportColors.Border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = when (uiState.surface.type) {
                            SurfaceType.GRASS -> Icons.Default.Grass
                            SurfaceType.TRACK_OUTDOOR -> Icons.Default.WbSunny
                            SurfaceType.LOW_LIGHT -> Icons.Default.Warning
                            else -> Icons.Default.Home
                        },
                        contentDescription = null,
                        tint = if (uiState.surface.type == SurfaceType.GRASS) SportColors.Grass else SportColors.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = uiState.surface.type.tip,
                        color = SportColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Friendly coaching cue bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(feedbackColor.copy(alpha = 0.14f))
                    .border(1.dp, feedbackColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (uiState.coaching.feedback.severity == FeedbackSeverity.GOOD) {
                        Icons.Default.CheckCircle
                    } else {
                        Icons.Default.Warning
                    },
                    contentDescription = null,
                    tint = feedbackColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = uiState.coaching.feedback.message,
                    color = SportColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // HERO Rep Counter Card (Focal Point!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SportColors.Surface.copy(alpha = 0.94f))
                    .border(1.dp, SportColors.Border, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Oversized animated rep/hold hero counter
                    Column {
                        Text(
                            text = if (uiState.selectedExercise.isHoldExercise) "HOLD TIME" else "REPS",
                            color = SportColors.Brand,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        val counterValue = if (uiState.selectedExercise.isHoldExercise) {
                            "${uiState.coaching.holdSeconds.toInt()}s"
                        } else {
                            "${uiState.coaching.repCount}"
                        }
                        AnimatedContent(
                            targetState = counterValue,
                            transitionSpec = {
                                (slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 2 } + fadeIn()) togetherWith
                                    (slideOutVertically { it / 2 } + fadeOut())
                            },
                            label = "heroCounter",
                        ) { countText ->
                            Text(
                                text = countText,
                                color = SportColors.TextPrimary,
                                style = MaterialTheme.typography.displayLarge,
                            )
                        }
                    }

                    // Thin-stroke radial Form Score Gauge
                    FormScoreGauge(
                        score = uiState.coaching.currentFormScore,
                        size = 72.dp,
                        strokeWidth = 5.5.dp,
                    )

                    // Primary joint angle + quick actions
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = uiState.coaching.primaryMetricLabel,
                            color = SportColors.Accent,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            text = uiState.coaching.primaryMetricValue,
                            color = SportColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = onResetSet,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SportColors.SurfaceElevated),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = SportColors.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = onSaveSession,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SportColors.Brand),
                            ) {
                                Icon(Icons.Default.Save, contentDescription = "Save", tint = SportColors.Void, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4-step live phase tracker bar
                PhaseProgressStrip(
                    currentPhase = uiState.coaching.phase,
                    isHold = uiState.selectedExercise.isHoldExercise,
                )
            }

            uiState.sessionSavedMessage?.let { msg ->
                Text(
                    text = msg,
                    color = SportColors.Good,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun PhaseProgressStrip(
    currentPhase: RepPhase,
    isHold: Boolean,
) {
    val steps = if (isHold) {
        listOf(RepPhase.READY, RepPhase.HOLDING)
    } else {
        listOf(RepPhase.UP, RepPhase.DESCENDING, RepPhase.BOTTOM, RepPhase.ASCENDING)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        steps.forEach { step ->
            val active = step == currentPhase
            val activeColor = when (step) {
                RepPhase.BOTTOM, RepPhase.HOLDING -> SportColors.Good
                RepPhase.DESCENDING, RepPhase.ASCENDING -> SportColors.Accent
                else -> SportColors.Brand
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) activeColor else SportColors.Border),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = step.label,
                    color = if (active) SportColors.TextPrimary else SportColors.TextSecondary.copy(alpha = 0.6f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewWithPose(
    modelTier: PoseModelTier,
    useFrontCamera: Boolean,
    onLandmarksDetected: (List<com.sportform.ai.model.LandmarkPoint>, Long, Long) -> Unit,
    onSurfaceFrame: (android.graphics.Bitmap, Long) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val landmarkerHelper = remember(context) {
        PoseLandmarkerHelper(
            context = context,
            initialTier = modelTier,
            onLandmarksDetected = onLandmarksDetected,
            onSurfaceBitmapReady = onSurfaceFrame,
            onError = onCameraError,
        )
    }

    // Live switch between FULL (9MB) and LITE (5.6MB) pretrained weights
    LaunchedEffect(modelTier) {
        landmarkerHelper.switchModelTier(modelTier)
    }

    DisposableEffect(useFrontCamera, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(executor) { imageProxy ->
                        landmarkerHelper.detectLiveStream(imageProxy, useFrontCamera)
                    }
                }

            val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analyzer)
            } catch (e: Exception) {
                onCameraError("Camera bind failed: ${e.message}")
            }
        }, mainExecutor)

        onDispose {
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            landmarkerHelper.close()
            executor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun StudioIconButton(
    active: Boolean,
    activeColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                if (active) activeColor.copy(alpha = 0.22f)
                else SportColors.Surface.copy(alpha = 0.80f),
            )
            .border(1.dp, if (active) activeColor else SportColors.Border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) activeColor else SportColors.TextPrimary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun WelcomeLaunchBackdrop(
    onRequestPermission: () -> Unit,
    onStartDemo: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF191224), SportColors.Background, SportColors.Void),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(SportColors.Surface.copy(alpha = 0.94f))
                .border(1.dp, SportColors.Border, RoundedCornerShape(28.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "PULSEFORM · HEXLIGHT",
                color = SportColors.Brand,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(modifier = Modifier.height(14.dp))
            FormScoreGauge(score = 94, size = 88.dp, strokeWidth = 6.dp, label = "FULL 3D")
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Count every rep.\nFix form naturally.",
                color = SportColors.TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Powered by BlazePose Full 3D pretrained weights, forgiving real-world tracking, voice coaching & grass surface detection.",
                color = SportColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = SportColors.Brand),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Start Camera Coach", color = SportColors.Void, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onStartDemo,
                colors = ButtonDefaults.buttonColors(containerColor = SportColors.SurfaceElevated),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Text("Open Interactive Demo", color = SportColors.Accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}
