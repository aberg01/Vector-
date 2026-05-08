package com.coursemonitor.vector.ui.instruments

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Vertical scrolling tape similar to an aircraft altitude / airspeed strip (moving scale, fixed reference).
 */
@Composable
fun VerticalTape(
    value: Double?,
    target: Double?,
    label: String,
    unit: String,
    majorStep: Double,
    minorStep: Double,
    visibleSpan: Double,
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    onClick: () -> Unit,
) {
    val accent = Color(0xFF64FFDA)
    val panel = Color(0xFF101318)
    val tickStrong = Color(0xFFB8C5D6)
    val tickWeak = Color(0xFF5C6778)
    val targetColor = Color(0xFFFFB74D)

    BoxWithConstraints(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .clickable(onClick = onClick),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            drawRoundRect(
                color = panel,
                topLeft = Offset.Zero,
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                    startX = 0f,
                    endX = size.width,
                ),
                size = size,
            )

            val centerY = size.height / 2f
            val mid = value ?: target ?: 0.0
            val pxPerUnit = (size.height / visibleSpan.toFloat()).coerceAtLeast(0.5f)

            val minV = mid - visibleSpan / 2
            val maxV = mid + visibleSpan / 2
            val firstIndex = floor(minV / minorStep).toLong()
            val lastIndex = ceil(maxV / minorStep).toLong()

            for (idx in firstIndex..lastIndex) {
                val tick = idx * minorStep
                if (tick < minV - minorStep * 0.25 || tick > maxV + minorStep * 0.25) continue

                val delta = tick - mid
                val y = centerY + (delta * pxPerUnit).toFloat()

                val rem = ((tick % majorStep) + majorStep) % majorStep
                val isMajor = rem < 1e-4 || abs(rem - majorStep) < 1e-4

                val tickEnd = if (isMajor) 0.42f else 0.28f
                val strokeW = if (isMajor) 2f else 1f
                val col = if (isMajor) tickStrong else tickWeak

                val x0 = size.width * (1f - tickEnd)
                drawLine(
                    color = col,
                    start = Offset(x0, y),
                    end = Offset(size.width - 4.dp.toPx(), y),
                    strokeWidth = strokeW,
                )
                if (isMajor) {
                    val labelText = formatTickLabel(tick, majorStep)
                    drawContext.canvas.nativeCanvas.drawText(
                        labelText,
                        6.dp.toPx(),
                        y + 4.dp.toPx(),
                        android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(220, 200, 210, 220)
                            textSize = 11.dp.toPx()
                            isAntiAlias = true
                            typeface = android.graphics.Typeface.MONOSPACE
                        },
                    )
                }
            }

            target?.let { t ->
                val delta = t - mid
                val y = centerY + (delta * pxPerUnit).toFloat()
                if (y in -40f..size.height + 40f) {
                    val path = Path().apply {
                        moveTo(size.width * 0.15f, y - 5.dp.toPx())
                        lineTo(size.width * 0.38f, y - 5.dp.toPx())
                        lineTo(size.width * 0.38f, y + 5.dp.toPx())
                        lineTo(size.width * 0.15f, y + 5.dp.toPx())
                        close()
                    }
                    drawPath(color = targetColor.copy(alpha = 0.9f), path = path)
                }
            }

            val bracketInset = 6.dp.toPx()
            drawLine(accent, Offset(bracketInset, centerY - 22.dp.toPx()), Offset(size.width - bracketInset, centerY - 22.dp.toPx()), 2.dp.toPx())
            drawLine(accent, Offset(bracketInset, centerY + 22.dp.toPx()), Offset(size.width - bracketInset, centerY + 22.dp.toPx()), 2.dp.toPx())
            drawLine(accent, Offset(size.width - bracketInset, centerY - 22.dp.toPx()), Offset(size.width - bracketInset, centerY + 22.dp.toPx()), 2.dp.toPx())
            drawLine(accent, Offset(bracketInset, centerY - 22.dp.toPx()), Offset(bracketInset, centerY + 22.dp.toPx()), 2.dp.toPx())

            val bug = Path().apply {
                moveTo(size.width - 3.dp.toPx(), centerY)
                lineTo(size.width - 16.dp.toPx(), centerY - 9.dp.toPx())
                lineTo(size.width - 16.dp.toPx(), centerY + 9.dp.toPx())
                close()
            }
            drawPath(color = accent, path = bug)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                ),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            contentAlignment = Alignment.Center,
        ) {
            val display = when {
                value != null -> formatCenter(value, unit)
                target != null -> "— $unit"
                else -> "—"
            }
            Text(
                text = display,
                fontSize = 17.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFECEFF4),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

private fun formatTickLabel(v: Double, majorStep: Double): String {
    return if (majorStep >= 10.0) {
        String.format("%.0f", v)
    } else {
        String.format("%.1f", v)
    }
}

private fun formatCenter(value: Double, unit: String): String {
    val num = if (abs(value) >= 100) String.format("%.0f", value) else String.format("%.1f", value)
    return "$num $unit"
}
