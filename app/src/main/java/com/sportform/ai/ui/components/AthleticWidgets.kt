package com.sportform.ai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.WorkoutSessionRecord
import com.sportform.ai.ui.theme.SportColors

fun exerciseIcon(exercise: ExerciseType): ImageVector = when (exercise) {
    ExerciseType.PUSH_UP -> Icons.Default.FitnessCenter
    ExerciseType.SQUAT -> Icons.Default.AccessibilityNew
    ExerciseType.PLANK -> Icons.Default.Timer
    ExerciseType.LUNGE -> Icons.Default.DirectionsRun
    ExerciseType.JUMPING_JACK -> Icons.Default.SportsGymnastics
    ExerciseType.BICEP_CURL -> Icons.Default.FitnessCenter
    ExerciseType.SHOULDER_PRESS -> Icons.Default.TrendingUp
    ExerciseType.BURPEE -> Icons.Default.SelfImprovement
}

fun scoreColor(score: Int): Color = when {
    score >= 85 -> SportColors.Good
    score >= 70 -> SportColors.Warning
    else -> SportColors.Error
}

@Composable
fun FormScoreGauge(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    strokeWidth: Dp = 6.dp,
    label: String = "FORM",
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "formGauge",
    )
    val arcColor = scoreColor(score)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)

            // Track arc
            drawArc(
                color = SportColors.Border,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Soft outer glow arc
            drawArc(
                color = arcColor.copy(alpha = 0.25f),
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke * 1.9f, cap = StrokeCap.Round),
            )
            // Active sweep arc
            drawArc(
                color = arcColor,
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                color = arcColor,
                fontSize = if (size >= 80.dp) 22.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 16.sp,
            )
            Text(
                text = label,
                color = SportColors.TextSecondary,
                fontSize = if (size >= 80.dp) 10.sp else 8.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun ViewfinderBrackets(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val len = 26.dp.toPx()
        val pad = 18.dp.toPx()
        val topPad = 112.dp.toPx()
        val bottomPad = 188.dp.toPx()
        val stroke = 2.dp.toPx()
        val c = color.copy(alpha = 0.42f)

        // Top-left
        drawLine(c, Offset(pad, topPad), Offset(pad + len, topPad), stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(pad, topPad), Offset(pad, topPad + len), stroke, cap = StrokeCap.Round)
        // Top-right
        drawLine(c, Offset(size.width - pad, topPad), Offset(size.width - pad - len, topPad), stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(size.width - pad, topPad), Offset(size.width - pad, topPad + len), stroke, cap = StrokeCap.Round)
        // Bottom-left
        drawLine(c, Offset(pad, size.height - bottomPad), Offset(pad + len, size.height - bottomPad), stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(pad, size.height - bottomPad), Offset(pad, size.height - bottomPad - len), stroke, cap = StrokeCap.Round)
        // Bottom-right
        drawLine(c, Offset(size.width - pad, size.height - bottomPad), Offset(size.width - pad - len, size.height - bottomPad), stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(size.width - pad, size.height - bottomPad), Offset(size.width - pad, size.height - bottomPad - len), stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun FormTrendChart(
    sessions: List<WorkoutSessionRecord>,
    modifier: Modifier = Modifier,
) {
    val recent = sessions.take(8).reversed()
    Canvas(modifier = modifier) {
        if (recent.isEmpty()) return@Canvas
        val barSpacing = 10.dp.toPx()
        val count = recent.size.coerceAtLeast(1)
        val totalSpacing = barSpacing * (count - 1)
        val barWidth = ((size.width - totalSpacing) / count).coerceAtLeast(8.dp.toPx())

        // Baseline
        drawLine(
            color = SportColors.Border,
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 1.dp.toPx(),
        )

        recent.forEachIndexed { index, session ->
            val ratio = (session.averageFormScore.coerceIn(0, 100)) / 100f
            val barHeight = (size.height * ratio).coerceAtLeast(6.dp.toPx())
            val x = index * (barWidth + barSpacing)
            val y = size.height - barHeight
            val barColor = scoreColor(session.averageFormScore)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(barColor, barColor.copy(alpha = 0.25f)),
                    startY = y,
                    endY = size.height,
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
        }
    }
}
