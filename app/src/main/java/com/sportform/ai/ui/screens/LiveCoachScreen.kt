package com.sportform.ai.ui.screens

import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.FeedbackSeverity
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
            FeedbackSeverity.ERROR -> SportColors.Error
        },
        label = "feedbackColor",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SportColors.Background),
    ) {
        // Camera background OR stylized athletic studio backdrop in Demo mode
        if (uiState.demoModeEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A1420), Color(0xFF0E211A), Color(0xFF090D12)),
                        ),
                    ),
            )
        } else if (hasCameraPermission) {
            CameraPreviewWithPose(
                useFrontCamera = uiState.useFrontCamera,
                onLandmarksDetected = onLandmarksDetected,
                onSurfaceFrame = onSurfaceFrame,
                onCameraError = onCameraError,
            )
        } else {
            PermissionPromptOverlay(
                onRequestPermission = onRequestPermission,
                onStartDemo = { onToggleDemo(true) },
            )
        }

        // Subtle biomechanics viewfinder frame
        ViewfinderBrackets(
            color = feedbackColor,
            modifier = Modifier.fillMaxSize(),
        )

        // Real-time 33-point skeleton & joint angle badges
        PoseOverlayCanvas(
            landmarks = uiState.landmarks,
            jointStatus = uiState.coaching.jointStatus,
            angleBadges = uiState.coaching.angleBadges,
            modifier = Modifier.fillMaxSize(),
        )

        // Top gradient scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SportColors.Background.copy(alpha = 0.88f), Color.Transparent),
                    ),
                ),
        )

        // Bottom gradient scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, SportColors.Background.copy(alpha = 0.96f)),
                    ),
                ),
        )

        // Top HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SurfaceBadge(
                    surface = uiState.surface.type,
                    latencyMs = uiState.inferenceLatencyMs,
                    demoMode = uiState.demoModeEnabled,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudIconButton(
                        active = uiState.autoDetectEnabled,
                        icon = Icons.Default.AutoAwesome,
                        contentDescription = "Auto-detect exercise",
                        onClick = onToggleAutoDetect,
                    )
                    HudIconButton(
                        active = uiState.voiceEnabled,
                        icon = if (uiState.voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Toggle voice coach",
                        onClick = onToggleVoice,
                    )
                    HudIconButton(
                        active = uiState.demoModeEnabled,
                        icon = Icons.Default.PlayArrow,
                        contentDescription = "Toggle demo mode",
                        onClick = { onToggleDemo(!uiState.demoModeEnabled) },
                    )
                    if (!uiState.demoModeEnabled && hasCameraPermission) {
                        HudIconButton(
                            active = false,
                            icon = Icons.Default.Cameraswitch,
                            contentDescription = "Flip camera",
                            onClick = onFlipCamera,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Exercise selector chips with icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExerciseType.entries.forEach { exercise ->
                    val selected = exercise == uiState.selectedExercise
                    Surface(
                        color = if (selected) SportColors.Good else SportColors.Surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = if (selected) SportColors.Good else SportColors.Border,
                                shape = RoundedCornerShape(20.dp),
                            )
                            .clickable { onSelectExercise(exercise) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = exerciseIcon(exercise),
                                contentDescription = null,
                                tint = if (selected) Color(0xFF051A0F) else SportColors.TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = exercise.displayName,
                                color = if (selected) Color(0xFF051A0F) else SportColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // Bottom Coaching HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .animateContentSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (uiState.surface.type != SurfaceType.UNKNOWN) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SportColors.Surface.copy(alpha = 0.84f))
                        .border(1.dp, SportColors.Border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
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
                        modifier = Modifier.size(15.dp),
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

            // Live form correction banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(feedbackColor.copy(alpha = 0.16f))
                    .border(1.5.dp, feedbackColor.copy(alpha = 0.80f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = when (uiState.coaching.feedback.severity) {
                        FeedbackSeverity.GOOD -> Icons.Default.CheckCircle
                        else -> Icons.Default.Warning
                    },
                    contentDescription = null,
                    tint = feedbackColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = uiState.coaching.feedback.message,
                    color = SportColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SportColors.Background.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = uiState.coaching.phase.label,
                        color = feedbackColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Main athletic telemetry dock: Reps/Hold | Form Arc Gauge | Primary Angle | Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SportColors.Surface.copy(alpha = 0.94f))
                    .border(1.dp, SportColors.Border, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.selectedExercise.isHoldExercise) {
                    MetricCell(
                        label = "HOLD",
                        value = "${uiState.coaching.holdSeconds.toInt()}s",
                        valueColor = SportColors.Good,
                    )
                } else {
                    MetricCell(
                        label = "REPS",
                        value = "${uiState.coaching.repCount}",
                        valueColor = SportColors.Good,
                    )
                }

                FormScoreGauge(
                    score = uiState.coaching.currentFormScore,
                    size = 62.dp,
                    strokeWidth = 6.dp,
                )

                MetricCell(
                    label = uiState.coaching.primaryMetricLabel,
                    value = uiState.coaching.primaryMetricValue,
                    valueColor = SportColors.Accent,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onResetSet,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SportColors.SurfaceElevated),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Reset set",
                            tint = SportColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onSaveSession,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SportColors.Good.copy(alpha = 0.18f)),
                    ) {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = "Save session",
                            tint = SportColors.Good,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            uiState.sessionSavedMessage?.let { msg ->
                Text(
                    text = msg,
                    color = SportColors.Good,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewWithPose(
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
            onLandmarksDetected = onLandmarksDetected,
            onSurfaceBitmapReady = onSurfaceFrame,
            onError = onCameraError,
        )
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

            val selector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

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

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun SurfaceBadge(
    surface: SurfaceType,
    latencyMs: Long,
    demoMode: Boolean,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SportColors.Surface.copy(alpha = 0.88f))
            .border(1.dp, SportColors.Border, RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (demoMode) SportColors.Accent else SportColors.Good),
        )
        Text(
            text = if (demoMode) "DEMO · ${surface.label}" else surface.label,
            color = SportColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        if (latencyMs > 0L) {
            Text(
                text = "${latencyMs}ms",
                color = SportColors.TextSecondary,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun HudIconButton(
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                if (active) SportColors.Good.copy(alpha = 0.22f)
                else SportColors.Surface.copy(alpha = 0.82f),
            )
            .border(
                width = 1.dp,
                color = if (active) SportColors.Good else SportColors.Border,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) SportColors.Good else SportColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = valueColor,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = label,
            color = SportColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PermissionPromptOverlay(
    onRequestPermission: () -> Unit,
    onStartDemo: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1624), Color(0xFF0C1F18), SportColors.Background),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(SportColors.Surface.copy(alpha = 0.92f))
                .border(1.dp, SportColors.Border, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FormScoreGauge(score = 96, size = 84.dp, strokeWidth = 7.dp, label = "AI POSE")
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "SportForm AI",
                color = SportColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Real-time 33-point MediaPipe biomechanics coaching, rep counting, form correction & grass surface detection — 100% on-device.",
                color = SportColors.TextSecondary,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = SportColors.Good),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Enable Camera Coach", color = Color(0xFF051A0F), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onStartDemo,
                colors = ButtonDefaults.buttonColors(containerColor = SportColors.SurfaceElevated),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Try Interactive Demo Mode", color = SportColors.Accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
