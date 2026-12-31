package com.sportform.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sportform.ai.ui.SportFormViewModel
import com.sportform.ai.ui.screens.ExerciseLibraryScreen
import com.sportform.ai.ui.screens.HistoryScreen
import com.sportform.ai.ui.screens.LiveCoachScreen
import com.sportform.ai.ui.theme.SportColors
import com.sportform.ai.ui.theme.SportFormTheme

class MainActivity : ComponentActivity() {
    private val viewModel: SportFormViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SportFormTheme {
                PulseFormApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun PulseFormApp(viewModel: SportFormViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> hasCameraPermission = granted }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SportColors.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (selectedTab == 0) 76.dp else 0.dp),
        ) {
            when (selectedTab) {
                0 -> LiveCoachScreen(
                    uiState = uiState,
                    hasCameraPermission = hasCameraPermission,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onSelectExercise = viewModel::selectExercise,
                    onToggleModelTier = viewModel::toggleModelTier,
                    onToggleAutoDetect = viewModel::toggleAutoDetect,
                    onToggleVoice = viewModel::toggleVoiceCoach,
                    onFlipCamera = viewModel::flipCamera,
                    onToggleDemo = viewModel::setDemoMode,
                    onResetSet = viewModel::resetCurrentSet,
                    onSaveSession = viewModel::saveCurrentSession,
                    onLandmarksDetected = viewModel::onLandmarksDetected,
                    onSurfaceFrame = viewModel::onSurfaceFrame,
                    onCameraError = viewModel::onCameraError,
                )
                1 -> ExerciseLibraryScreen(
                    activeExercise = uiState.selectedExercise,
                    onStartExercise = { exercise ->
                        viewModel.selectExercise(exercise)
                        selectedTab = 0
                    },
                    onStartProgram = { program ->
                        viewModel.startProgram(program)
                        selectedTab = 0
                    },
                )
                2 -> HistoryScreen(
                    sessions = uiState.history,
                    onClearHistory = viewModel::clearHistory,
                )
            }
        }

        // Custom floating pill bottom dock (replaces stock M3 NavigationBar pill)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(SportColors.Surface.copy(alpha = 0.96f))
                .border(1.dp, SportColors.Border, RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingDockItem(
                label = "COACH",
                icon = Icons.Default.Videocam,
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
            )
            FloatingDockItem(
                label = "WORKOUTS",
                icon = Icons.Default.FitnessCenter,
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
            )
            FloatingDockItem(
                label = "INSIGHTS",
                icon = Icons.Default.Insights,
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
            )
        }
    }
}

@Composable
private fun FloatingDockItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) SportColors.Brand.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) SportColors.Brand else SportColors.TextSecondary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) SportColors.TextPrimary else SportColors.TextSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = 1.sp,
        )
        if (selected) {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(SportColors.Brand),
            )
        }
    }
}
