package com.sportform.ai.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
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
    ExerciseType.LUNGE -> Icons.AutoMirrored.Filled.DirectionsRun
    ExerciseType.JUMPING_JACK -> Icons.Default.SportsGymnastics
    ExerciseType.BICEP_CURL -> Icons.Default.FitnessCenter
    ExerciseType.SHOULDER_PRESS -> Icons.AutoMirrored.Filled.TrendingUp
    ExerciseType.BURPEE -> Icons.Default.SelfImprovement
}

fun scoreColor(score: Int): Color = when {
    score >= 85 -> SportColors.Good
    score >= 72 -> SportColors.Warning
    else -> SportColors.Brand
}

@Composable
fun FormScoreGauge(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 62.dp,
    strokeWidth: Dp = 5.dp,
    label: String = "SCORE",
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100)) / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "formGauge",
    )
    val arcColor = scoreColor(score)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = SportColors.Border,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = arcColor.copy(alpha = 0.22f),
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke * 2.1f, cap = StrokeCap.Round),
            )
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
                color = SportColors.TextPrimary,
                fontSize = if (size >= 80.dp) 24.sp else 16.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 16.sp,
            )
            Text(
                text = label,
                color = arcColor,
                fontFamily = FontFamily.Monospace,
                fontSize = if (size >= 80.dp) 9.sp else 7.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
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
        val len = 22.dp.toPx()
        val pad = 18.dp.toPx()
        val topPad = 114.dp.toPx()
        val bottomPad = 216.dp.toPx()
        val stroke = 1.5.dp.toPx()
        val c = color.copy(alpha = 0.36f)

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

/**
 * Smooth gradient area sparkline chart visualizing recent session form quality.
 */
@Composable
fun FormSparklineChart(
    sessions: List<WorkoutSessionRecord>,
    modifier: Modifier = Modifier,
) {
    val recent = sessions.take(10).reversed()
    Canvas(modifier = modifier) {
        if (recent.size < 2) return@Canvas
        val stepX = size.width / (recent.size - 1).coerceAtLeast(1)

        // Subtle horizontal guide lines
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = size.height * frac
            drawLine(
                color = SportColors.Border.copy(alpha = 0.5f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val points = recent.mapIndexed { i, s ->
            val normalized = ((s.averageFormScore - 50f) / 50f).coerceIn(0.05f, 1f)
            Offset(i * stepX, size.height * (1f - normalized * 0.88f))
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) * 0.5f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    SportColors.Accent.copy(alpha = 0.34f),
                    SportColors.Brand.copy(alpha = 0.04f),
                    Color.Transparent,
                ),
            ),
        )

        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(
                colors = listOf(SportColors.Accent, SportColors.Brand, SportColors.Good),
            ),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        points.forEach { pt ->
            drawCircle(color = SportColors.Void, radius = 5.dp.toPx(), center = pt)
            drawCircle(color = SportColors.TextPrimary, radius = 3.dp.toPx(), center = pt)
        }
    }
}
