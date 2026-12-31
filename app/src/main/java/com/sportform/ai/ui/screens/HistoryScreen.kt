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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sportform.ai.model.WorkoutSessionRecord
import com.sportform.ai.ui.components.FormScoreGauge
import com.sportform.ai.ui.components.FormTrendChart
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Performance",
                    color = SportColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", color = SportColors.Error, fontSize = 13.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            // Hero Form Mastery card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF10241D), Color(0xFF121826)),
                        ),
                    )
                    .border(1.dp, SportColors.Border, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FormScoreGauge(
                    score = avgScore,
                    size = 86.dp,
                    strokeWidth = 7.dp,
                    label = "AVG FORM",
                )
                Spacer(modifier = Modifier.width(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroMiniStat("SESSIONS", "${sessions.size}", SportColors.TextPrimary)
                    HeroMiniStat("TOTAL REPS", "$totalReps", SportColors.Good)
                }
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
                        text = "FORM SCORE TREND",
                        color = SportColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FormTrendChart(
                        sessions = sessions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                    )
                }
            }
        }

        if (sessions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SportColors.Surface)
                        .border(1.dp, SportColors.Border, RoundedCornerShape(18.dp))
                        .padding(vertical = 40.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No saved workouts yet",
                        color = SportColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Finish a set on the Coach tab and tap Save to build your form trend chart.",
                        color = SportColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                val color = scoreColor(session.averageFormScore)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SportColors.Surface)
                        .border(1.dp, SportColors.Border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = session.exercise.displayName,
                            color = SportColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(color.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "${session.averageFormScore}%",
                                color = color,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val metricText = if (session.exercise.isHoldExercise) {
                        "${session.holdSeconds}s hold"
                    } else {
                        "${session.totalReps} reps"
                    }
                    Text(
                        text = "$metricText · ${session.durationSeconds}s · ${dateFormatter.format(Date(session.timestampMillis))}",
                        color = SportColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    session.topErrorCue?.let { cue ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Focus cue: $cue",
                            color = SportColors.Warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column {
        Text(
            text = label,
            color = SportColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
