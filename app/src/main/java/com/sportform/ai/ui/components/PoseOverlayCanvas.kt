package com.sportform.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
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
            FeedbackSeverity.ERROR -> SportColors.Brand
            FeedbackSeverity.WARNING -> SportColors.Warning
            FeedbackSeverity.GOOD, null -> SportColors.Accent
        }

        // Draw crisp technical bones (Ice Violet neutral, Mint/Amber/Coral on status)
        PoseLandmarkIndex.SKELETON_CONNECTIONS.forEach { (startIdx, endIdx) ->
            val startLm = landmarks[startIdx]
            val endLm = landmarks[endIdx]
            if (startLm.visibility < 0.22f || endLm.visibility < 0.22f) return@forEach

            val status = when {
                jointStatus[startIdx] == FeedbackSeverity.ERROR || jointStatus[endIdx] == FeedbackSeverity.ERROR ->
                    FeedbackSeverity.ERROR
                jointStatus[startIdx] == FeedbackSeverity.WARNING || jointStatus[endIdx] == FeedbackSeverity.WARNING ->
                    FeedbackSeverity.WARNING
                jointStatus[startIdx] == FeedbackSeverity.GOOD && jointStatus[endIdx] == FeedbackSeverity.GOOD ->
                    null
                else -> null
            }
            val color = when {
                status == FeedbackSeverity.ERROR -> SportColors.Brand
                status == FeedbackSeverity.WARNING -> SportColors.Warning
                jointStatus[startIdx] == FeedbackSeverity.GOOD || jointStatus[endIdx] == FeedbackSeverity.GOOD -> SportColors.Good
                else -> SportColors.Accent.copy(alpha = 0.85f)
            }
            val p1 = toOffset(startIdx)
            val p2 = toOffset(endIdx)

            drawLine(
                color = color.copy(alpha = 0.24f),
                start = p1,
                end = p2,
                strokeWidth = 9.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = p1,
                end = p2,
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Minimal target reticle around head anchor
        val nose = landmarks[PoseLandmarkIndex.NOSE]
        if (nose.visibility >= 0.25f) {
            drawCircle(
                color = SportColors.BoneHighlight,
                radius = 12.dp.toPx(),
                center = toOffset(PoseLandmarkIndex.NOSE),
                style = Stroke(width = 1.8.dp.toPx()),
            )
        }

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
            if (lm.visibility < 0.22f) return@forEach
            val color = when (jointStatus[idx]) {
                FeedbackSeverity.ERROR -> SportColors.Brand
                FeedbackSeverity.WARNING -> SportColors.Warning
                FeedbackSeverity.GOOD -> SportColors.Good
                null -> SportColors.TextPrimary
            }
            val center = toOffset(idx)
            drawCircle(color = SportColors.Void, radius = 6.5.dp.toPx(), center = center)
            drawCircle(color = color, radius = 4.dp.toPx(), center = center)
        }

        // Sharp rectilinear monospace telemetry angle callouts
        angleBadges.forEach { badge ->
            if (badge.landmarkIndex !in landmarks.indices) return@forEach
            val lm = landmarks[badge.landmarkIndex]
            if (lm.visibility < 0.22f) return@forEach
            val text = "${badge.label} ${badge.angleDegrees.toInt()}°"
            val badgeColor = when (badge.severity) {
                FeedbackSeverity.ERROR -> SportColors.Brand
                FeedbackSeverity.WARNING -> SportColors.Warning
                FeedbackSeverity.GOOD -> SportColors.Good
            }
            val measured = textMeasurer.measure(
                text = text,
                style = TextStyle(
                    color = SportColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            val pos = toOffset(badge.landmarkIndex)
            val topLeft = Offset(
                x = (pos.x + 12.dp.toPx()).coerceIn(8f, (size.width - measured.size.width - 20f).coerceAtLeast(8f)),
                y = (pos.y - measured.size.height - 10.dp.toPx()).coerceIn(8f, (size.height - measured.size.height - 12f).coerceAtLeast(8f)),
            )
            drawRoundRect(
                color = SportColors.Void.copy(alpha = 0.88f),
                topLeft = topLeft - Offset(7f, 4f),
                size = Size(measured.size.width + 14f, measured.size.height + 8f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            drawRoundRect(
                color = badgeColor.copy(alpha = 0.85f),
                topLeft = topLeft - Offset(7f, 4f),
                size = Size(measured.size.width + 14f, measured.size.height + 8f),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            drawText(textLayoutResult = measured, topLeft = topLeft)
        }
    }
}

private val SportColors.BoneHighlight: Color
    get() = Color(0x99F5F5F7)
