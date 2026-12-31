package com.sportform.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sportform.ai.model.AngleBadge
import com.sportform.ai.model.FeedbackSeverity
import com.sportform.ai.model.LandmarkPoint
import com.sportform.ai.model.PoseLandmarkIndex
import com.sportform.ai.ui.theme.SportColors

@Composable
fun PoseOverlayCanvas(
    landmarks: List<LandmarkPoint>,
    jointStatus: Map<Int, FeedbackSeverity>,
    angleBadges: List<AngleBadge>,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        if (landmarks.size < 33) return@Canvas

        fun toOffset(index: Int): Offset {
            val lm = landmarks[index]
            return Offset(lm.x * size.width, lm.y * size.height)
        }

        fun colorFor(severity: FeedbackSeverity?): Color = when (severity) {
            FeedbackSeverity.ERROR -> SportColors.Error
            FeedbackSeverity.WARNING -> SportColors.Warning
            FeedbackSeverity.GOOD, null -> SportColors.Good
        }

        // Draw skeleton bone connections
        PoseLandmarkIndex.SKELETON_CONNECTIONS.forEach { (startIdx, endIdx) ->
            val startLm = landmarks[startIdx]
            val endLm = landmarks[endIdx]
            if (startLm.visibility < 0.30f || endLm.visibility < 0.30f) return@forEach

            val boneSeverity = when {
                jointStatus[startIdx] == FeedbackSeverity.ERROR || jointStatus[endIdx] == FeedbackSeverity.ERROR ->
                    FeedbackSeverity.ERROR
                jointStatus[startIdx] == FeedbackSeverity.WARNING || jointStatus[endIdx] == FeedbackSeverity.WARNING ->
                    FeedbackSeverity.WARNING
                else -> FeedbackSeverity.GOOD
            }
            val color = colorFor(boneSeverity)
            val p1 = toOffset(startIdx)
            val p2 = toOffset(endIdx)

            // Subtle outer glow
            drawLine(
                color = color.copy(alpha = 0.28f),
                start = p1,
                end = p2,
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Crisp core line
            drawLine(
                color = color,
                start = p1,
                end = p2,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Draw head anchor circle
        val nose = landmarks[PoseLandmarkIndex.NOSE]
        if (nose.visibility >= 0.35f) {
            drawCircle(
                color = SportColors.Accent.copy(alpha = 0.85f),
                radius = 14.dp.toPx(),
                center = toOffset(PoseLandmarkIndex.NOSE),
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }

        // Draw joints
        val keyJoints = listOf(
            PoseLandmarkIndex.LEFT_SHOULDER, PoseLandmarkIndex.RIGHT_SHOULDER,
            PoseLandmarkIndex.LEFT_ELBOW, PoseLandmarkIndex.RIGHT_ELBOW,
            PoseLandmarkIndex.LEFT_WRIST, PoseLandmarkIndex.RIGHT_WRIST,
            PoseLandmarkIndex.LEFT_HIP, PoseLandmarkIndex.RIGHT_HIP,
            PoseLandmarkIndex.LEFT_KNEE, PoseLandmarkIndex.RIGHT_KNEE,
            PoseLandmarkIndex.LEFT_ANKLE, PoseLandmarkIndex.RIGHT_ANKLE,
        )
        keyJoints.forEach { idx ->
            val lm = landmarks[idx]
            if (lm.visibility < 0.30f) return@forEach
            val color = colorFor(jointStatus[idx])
            val center = toOffset(idx)
            drawCircle(color = SportColors.Background, radius = 7.dp.toPx(), center = center)
            drawCircle(color = color, radius = 5.dp.toPx(), center = center)
        }

        // Draw angle callout badges near key joints
        angleBadges.forEach { badge ->
            if (badge.landmarkIndex !in landmarks.indices) return@forEach
            val lm = landmarks[badge.landmarkIndex]
            if (lm.visibility < 0.30f) return@forEach
            val text = "${badge.label} ${badge.angleDegrees.toInt()}°"
            val badgeColor = colorFor(badge.severity)
            val measured = textMeasurer.measure(
                text = text,
                style = TextStyle(
                    color = SportColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            val pos = toOffset(badge.landmarkIndex)
            val topLeft = Offset(
                x = (pos.x + 12.dp.toPx()).coerceIn(8f, (size.width - measured.size.width - 20f).coerceAtLeast(8f)),
                y = (pos.y - measured.size.height - 10.dp.toPx()).coerceIn(8f, (size.height - measured.size.height - 12f).coerceAtLeast(8f)),
            )
            drawRoundRect(
                color = SportColors.Background.copy(alpha = 0.85f),
                topLeft = topLeft - Offset(8f, 4f),
                size = androidx.compose.ui.geometry.Size(
                    measured.size.width + 16f,
                    measured.size.height + 8f,
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
            )
            drawRoundRect(
                color = badgeColor,
                topLeft = topLeft - Offset(8f, 4f),
                size = androidx.compose.ui.geometry.Size(
                    measured.size.width + 16f,
                    measured.size.height + 8f,
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawText(textLayoutResult = measured, topLeft = topLeft)
        }
    }
}
