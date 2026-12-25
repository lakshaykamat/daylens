package com.example.daylens.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.cos
import kotlin.math.sin

/** One phone with a dial showing the share of the day spent on screen. */
@Composable
internal fun HomeUsageIllustration(screenTime: Long, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .5f
    val primary = colors.primary
    val screen = if (dark) colors.surfaceContainerLowest else colors.primaryContainer
    val detail = if (dark) colors.primary else colors.onPrimaryContainer
    val background = colors.surfaceContainerHigh
    val dayFraction = (screenTime.toFloat() / (24 * 60 * 60_000L)).coerceIn(0f, 1f)

    Canvas(modifier.clearAndSetSemantics { }) {
        scale(size.width / 120f, size.height / 120f, Offset.Zero) {
            drawCircle(background, 47f, Offset(60f, 60f))
            rotate(-8f, Offset(60f, 60f)) {
                drawRoundRect(primary.copy(alpha = .18f), Offset(34f, 13f), Size(56f, 100f), CornerRadius(11f))
                drawRoundRect(primary, Offset(30f, 9f), Size(56f, 100f), CornerRadius(11f))
                drawRoundRect(screen, Offset(34f, 13f), Size(48f, 92f), CornerRadius(8f))
                drawLine(detail, Offset(53f, 18f), Offset(63f, 18f), 2f, cap = StrokeCap.Round)

                val center = Offset(58f, 58f)
                drawCircle(detail.copy(alpha = .3f), 19f, center, style = Stroke(3f))
                if (dayFraction > 0f) {
                    drawArc(detail, -90f, 360f * dayFraction, false, Offset(39f, 39f), Size(38f, 38f),
                        style = Stroke(3f, cap = StrokeCap.Round))
                }
                // The hourglass identifies the dial as elapsed screen time.
                val hourglass = Path().apply {
                    moveTo(52f, 50f)
                    lineTo(64f, 50f)
                    lineTo(64f, 53f)
                    lineTo(59f, 58f)
                    lineTo(64f, 63f)
                    lineTo(64f, 66f)
                    lineTo(52f, 66f)
                    lineTo(52f, 63f)
                    lineTo(57f, 58f)
                    lineTo(52f, 53f)
                    close()
                }
                drawPath(hourglass, detail, style = Stroke(1.8f))
                drawLine(detail, Offset(53f, 63f), Offset(63f, 63f), 1.5f, cap = StrokeCap.Round)
                drawLine(detail.copy(alpha = .65f), Offset(53f, 97f), Offset(63f, 97f), 1.8f, cap = StrokeCap.Round)
            }
        }
    }
}
