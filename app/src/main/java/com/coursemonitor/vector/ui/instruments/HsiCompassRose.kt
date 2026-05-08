package com.coursemonitor.vector.ui.instruments

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Heading-up compass rose with optional wind-rose styling and target bearing bug.
 * Lubber line / aircraft symbol remain fixed while the card rotates with [bearingDeg].
 */
@Composable
fun HsiCompassRose(
    bearingDeg: Float?,
    targetBearingDeg: Float?,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 240.dp,
    onClick: () -> Unit,
) {
    val face = Color(0xFF0D1117)
    val ring = Color(0xFF263347)
    val tickMajor = Color(0xFFE8EDF5)
    val tickMinor = Color(0xFF7D8CA6)
    val roseTint = Color(0xFF1E3A5F)
    val targetColor = Color(0xFFFF80AB)
    val lubber = Color(0xFFFFD54F)

    Column(
        modifier = modifier
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(sizeDp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val rOuter = this.size.minDimension / 2f - 4.dp.toPx()
                val rInner = rOuter * 0.42f

                // Outer bezel
                drawCircle(color = ring, radius = rOuter + 3.dp.toPx(), center = c)
                drawCircle(color = face, radius = rOuter, center = c)

                val heading = bearingDeg ?: 0f

                rotate(degrees = -heading, pivot = c) {
                    // Wind rose petals (8-point)
                    for (i in 0 until 8) {
                        val ang = i * 45.0
                        val rad = Math.toRadians(ang)
                        val r1 = rInner * 0.35f
                        val r2 = rOuter * 0.92f
                        val midAng = Math.toRadians(ang + 22.5)
                        val path = Path().apply {
                            moveTo(
                                c.x + (sin(Math.toRadians(ang)) * r1).toFloat(),
                                c.y - (cos(Math.toRadians(ang)) * r1).toFloat(),
                            )
                            lineTo(
                                c.x + (sin(midAng) * r2).toFloat(),
                                c.y - (cos(midAng) * r2).toFloat(),
                            )
                            lineTo(
                                c.x + (sin(Math.toRadians(ang + 45.0)) * r1).toFloat(),
                                c.y - (cos(Math.toRadians(ang + 45.0)) * r1).toFloat(),
                            )
                            close()
                        }
                        drawPath(
                            path = path,
                            color = roseTint.copy(alpha = 0.35f + (i % 2) * 0.08f),
                        )
                    }

                    // Degree ticks
                    for (deg in 0 until 360 step 5) {
                        val rad = Math.toRadians(deg.toDouble())
                        val isMajor = deg % 30 == 0
                        val isMinor = deg % 10 == 0 && !isMajor
                        val len = when {
                            isMajor -> 0.14f
                            isMinor -> 0.09f
                            else -> 0.05f
                        }
                        val r0 = rOuter * (1f - len)
                        val x1 = c.x + sin(rad).toFloat() * r0
                        val y1 = c.y - cos(rad).toFloat() * r0
                        val x2 = c.x + sin(rad).toFloat() * rOuter
                        val y2 = c.y - cos(rad).toFloat() * rOuter
                        val stroke = when {
                            isMajor -> 2.2.dp.toPx()
                            isMinor -> 1.4.dp.toPx()
                            else -> 1.dp.toPx()
                        }
                        drawLine(
                            color = if (isMajor || isMinor) tickMajor else tickMinor,
                            start = Offset(x1, y1),
                            end = Offset(x2, y2),
                            strokeWidth = stroke,
                        )
                    }

                    // Cardinal / intercardinal labels
                    val labels = listOf(
                        0 to "N",
                        45 to "NE",
                        90 to "E",
                        135 to "SE",
                        180 to "S",
                        225 to "SW",
                        270 to "W",
                        315 to "NW",
                    )
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        textAlign = android.graphics.Paint.Align.CENTER
                        textSize = if (size.minDimension > 200.dp.toPx()) 15.dp.toPx() else 12.dp.toPx()
                        color = android.graphics.Color.argb(235, 230, 236, 246)
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                    for ((deg, lbl) in labels) {
                        val rad = Math.toRadians(deg.toDouble())
                        val rr = rOuter * 0.78f
                        val tx = c.x + sin(rad).toFloat() * rr
                        val ty = c.y - cos(rad).toFloat() * rr + paint.textSize / 3f
                        drawContext.canvas.nativeCanvas.drawText(lbl, tx, ty, paint)
                    }

                    // Numeric runway-style marks every 30° (skip cardinals already labeled as letters at 45 multiples — show numbers at 30,60,...)
                    val numPaint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        textAlign = android.graphics.Paint.Align.CENTER
                        textSize = 10.dp.toPx()
                        color = android.graphics.Color.argb(200, 170, 185, 205)
                        typeface = android.graphics.Typeface.MONOSPACE
                    }
                    for (deg in 30 until 360 step 30) {
                        if (deg % 90 == 0) continue
                        val rad = Math.toRadians(deg.toDouble())
                        val rr = rOuter * 0.62f
                        val tx = c.x + sin(rad).toFloat() * rr
                        val ty = c.y - cos(rad).toFloat() * rr + numPaint.textSize / 3f
                        drawContext.canvas.nativeCanvas.drawText(String.format("%03d", deg), tx, ty, numPaint)
                    }

                    // Target bug (diamond on rotating card)
                    targetBearingDeg?.let { tgt ->
                        val rad = Math.toRadians(tgt.toDouble())
                        val rr = rOuter * 0.58f
                        val bx = c.x + sin(rad).toFloat() * rr
                        val by = c.y - cos(rad).toFloat() * rr
                        val diamond = Path().apply {
                            moveTo(bx, by - 10.dp.toPx())
                            lineTo(bx + 9.dp.toPx(), by)
                            lineTo(bx, by + 10.dp.toPx())
                            lineTo(bx - 9.dp.toPx(), by)
                            close()
                        }
                        drawPath(color = targetColor, path = diamond)
                        drawPath(color = Color.White.copy(alpha = 0.35f), path = diamond, style = Stroke(width = 2.dp.toPx()))
                    }
                }

                // Fixed lubber line at top
                val lub = Path().apply {
                    moveTo(c.x, c.y - rOuter - 2.dp.toPx())
                    lineTo(c.x - 14.dp.toPx(), c.y - rOuter + 18.dp.toPx())
                    lineTo(c.x + 14.dp.toPx(), c.y - rOuter + 18.dp.toPx())
                    close()
                }
                drawPath(color = lubber, path = lub)

                // Fixed aircraft symbol (chevron)
                val plane = Path().apply {
                    moveTo(c.x, c.y + rInner * 0.35f)
                    lineTo(c.x - rInner * 0.22f, c.y + rOuter * 0.55f)
                    lineTo(c.x, c.y + rOuter * 0.42f)
                    lineTo(c.x + rInner * 0.22f, c.y + rOuter * 0.55f)
                    close()
                }
                drawPath(color = Color(0xFFECEFF4).copy(alpha = 0.92f), path = plane)

                // Inner hub
                drawCircle(color = Color(0xFF1B2433), radius = rInner * 0.12f, center = c)
                drawCircle(color = ring, radius = rInner * 0.12f + 2.dp.toPx(), center = c, style = Stroke(width = 2.dp.toPx()))
            }

            if (bearingDeg == null) {
                Text(
                    text = "— °",
                    style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = if (bearingDeg != null) String.format("HDG %.0f°", bearingDeg) else "HDG —",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Horizontal course deviation indicator (CDI-style) beneath the HSI.
 */
@Composable
fun CourseDeviationBar(
    courseErrorDeg: Float?,
    onCourse: Boolean,
    modifier: Modifier = Modifier,
) {
    val track = Color(0xFF202633)
    val center = Color(0xFF80CBC4)
    val dot = if (onCourse) Color(0xFF69F0AE) else Color(0xFFFFD740)

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Kursabweichung",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 8.dp),
        ) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            drawRoundRect(color = track, size = size, cornerRadius = CornerRadius(8.dp.toPx()))
            // Center line
            drawLine(center, Offset(w / 2f, 6.dp.toPx()), Offset(w / 2f, h - 6.dp.toPx()), 3.dp.toPx())

            val err = courseErrorDeg
            if (err != null) {
                val clamped = err.coerceIn(-20f, 20f)
                val x = w / 2f + (clamped / 20f) * (w * 0.38f)
                drawCircle(color = dot, radius = 7.dp.toPx(), center = Offset(x, cy))
                drawCircle(color = Color.White.copy(alpha = 0.35f), radius = 7.dp.toPx(), center = Offset(x, cy), style = Stroke(2.dp.toPx()))
            } else {
                drawCircle(color = Color.Gray.copy(alpha = 0.35f), radius = 5.dp.toPx(), center = Offset(w / 2f, cy))
            }
        }
    }
}
