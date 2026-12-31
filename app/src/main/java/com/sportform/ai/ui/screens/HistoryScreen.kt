package com.sportform.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sportform.ai.model.WorkoutSessionRecord
import com.sportform.ai.ui.components.FormScoreGauge
import com.sportform.ai.ui.components.FormSparklineChart
import com.sportform.ai.ui.components.scoreColor
import com.sportform.ai.ui.theme.SportColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    sessions: List<WorkoutSessionRecord>,
    onClearHistory: () -> Unit,
) {
    val totalReps = sessions.sumOf { it.totalReps }
    val avgScore = if (sessions.isNotEmpty()) sessions.map { it.averageFormScore }.average().toInt() else 0
    val dateFormatter = SimpleDateFormat("MMM d · HH:mm", Locale.getDefault())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SportColors.Background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "HEXLIGHT EDITION",
                        color = SportColors.Accent,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Insights",
                        color = SportColors.TextPrimary,
                        style = MaterialTheme.typography.displayMedium,
                    )
                }
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", color = SportColors.Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Oversized focal metric card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF191529), Color(0xFF1D1518)),
                        ),
                    )
                    .border(1.dp, SportColors.Border, RoundedCornerShape(26.dp))
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "TOTAL REPS",
                        color = SportColors.Brand,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = "$totalReps",
                        color = SportColors.TextPrimary,
                        style = MaterialTheme.typography.displayLarge,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${sessions.size} saved sessions",
                        color = SportColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                FormScoreGauge(
                    score = avgScore,
                    size = 86.dp,
                    strokeWidth = 6.dp,
                    label = "AVG FORM",
                )
            }
        }

        if (sessions.size >= 2) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SportColors.Surface)
                        .border(1.dp, SportColors.Border, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                ) {
                    Text(
                        text = "FORM TRAJECTORY",
                        color = SportColors.Accent,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FormSparklineChart(
                        sessions = sessions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "RECENT SESSIONS",
                color = SportColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
        }

        if (sessions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SportColors.Surface)
                        .border(1.dp, SportColors.Border, RoundedCornerShape(18.dp))
                        .padding(vertical = 36.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Your timeline starts here",
                        color = SportColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Save a set from the Coach screen to unlock your live form trajectory chart.",
                        color = SportColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                val color = scoreColor(session.averageFormScore)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SportColors.Surface)
                        .border(1.dp, SportColors.Border, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.exercise.displayName,
                            color = SportColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val metric = if (session.exercise.isHoldExercise) "${session.holdSeconds}s hold" else "${session.totalReps} reps"
                        Text(
                            text = "$metric · ${dateFormatter.format(Date(session.timestampMillis))}",
                            color = SportColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                        session.topErrorCue?.let { cue ->
                            Text(
                                text = "Tip: $cue",
                                color = SportColors.Warning,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Text(
                        text = "${session.averageFormScore}%",
                        color = color,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}
