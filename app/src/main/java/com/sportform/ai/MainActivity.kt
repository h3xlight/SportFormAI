package com.sportform.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
                SportFormApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SportFormApp(viewModel: SportFormViewModel) {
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
    ) { granted ->
        hasCameraPermission = granted
    }

    Scaffold(
        containerColor = SportColors.Background,
        bottomBar = {
            NavigationBar(containerColor = SportColors.Surface) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SportColors.Good,
                    selectedTextColor = SportColors.Good,
                    unselectedIconColor = SportColors.TextSecondary,
                    unselectedTextColor = SportColors.TextSecondary,
                    indicatorColor = SportColors.Good.copy(alpha = 0.14f),
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Videocam, contentDescription = "Coach") },
                    label = { Text("Coach") },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.FitnessCenter, contentDescription = "Exercises") },
                    label = { Text("Exercises") },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.History, contentDescription = "History") },
                    label = { Text("History") },
                    colors = navColors,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> LiveCoachScreen(
                    uiState = uiState,
                    hasCameraPermission = hasCameraPermission,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onSelectExercise = viewModel::selectExercise,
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
                )
                2 -> HistoryScreen(
                    sessions = uiState.history,
                    onClearHistory = viewModel::clearHistory,
                )
            }
        }
    }
}
