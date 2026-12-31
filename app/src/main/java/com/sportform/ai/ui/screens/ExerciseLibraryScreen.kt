package com.sportform.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sportform.ai.model.CuratedPrograms
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.WorkoutProgram
import com.sportform.ai.ui.components.exerciseIcon
import com.sportform.ai.ui.theme.SportColors

@Composable
fun ExerciseLibraryScreen(
    activeExercise: ExerciseType,
    onStartExercise: (ExerciseType) -> Unit,
    onStartProgram: (WorkoutProgram) -> Unit,
) {
    val featured = CuratedPrograms.ALL.first()
    val otherPrograms = CuratedPrograms.ALL.drop(1)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SportColors.Background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "PULSEFORM · TRAINING",
                color = SportColors.Brand,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Workouts",
                color = SportColors.TextPrimary,
                style = MaterialTheme.typography.displayMedium,
            )
        }

        // Featured Hero Guided Program Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF281612), Color(0xFF191529)),
                        ),
                    )
                    .border(1.dp, SportColors.Brand.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                    .clickable { onStartProgram(featured) }
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${featured.intensityTag} · ${featured.durationMinutes} MIN",
                        color = SportColors.Brand,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = "BLAZEPOSE FULL",
                        color = SportColors.Accent,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = featured.title,
                    color = SportColors.TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = featured.subtitle,
                    color = SportColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = featured.exercises.joinToString(" · ") { it.shortName },
                        color = SportColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(
                        onClick = { onStartProgram(featured) },
                        colors = ButtonDefaults.buttonColors(containerColor = SportColors.Brand),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SportColors.Void, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Begin", color = SportColors.Void, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Compact horizontal/stacked program row (breaking uniform card monotony)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                otherPrograms.take(2).forEach { program ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SportColors.Surface)
                            .border(1.dp, SportColors.Border, RoundedCornerShape(16.dp))
                            .clickable { onStartProgram(program) }
                            .padding(14.dp),
                    ) {
                        Text(
                            text = program.intensityTag,
                            color = SportColors.Accent,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = program.title,
                            color = SportColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${program.durationMinutes} min · ${program.exercises.size} moves",
                            color = SportColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "ALL MOVEMENTS",
                color = SportColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
        }

        items(ExerciseType.entries) { exercise ->
            val selected = exercise == activeExercise
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SportColors.Surface)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) SportColors.Brand else SportColors.Border,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { onStartExercise(exercise) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) SportColors.Brand.copy(alpha = 0.2f) else SportColors.SurfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = exerciseIcon(exercise),
                        contentDescription = null,
                        tint = if (selected) SportColors.Brand else SportColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.displayName,
                        color = SportColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = exercise.targetAngleSummary,
                        color = SportColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                // Difficulty dots
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { i ->
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i < exercise.difficultyLevel) SportColors.Brand
                                    else SportColors.Border,
                                ),
                        )
                    }
                }
            }
        }
    }
}
