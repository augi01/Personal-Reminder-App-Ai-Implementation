package com.augi.kyutreminder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

// Working analog clock for the home screen. Real time, not a picture.
@Composable
fun AnalogClock(modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(LocalTime.now()) }

    // Refresh every 50ms so the second hand moves smoothly.
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(50L)
        }
    }

    Canvas(modifier.size(154.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        drawCircle(Color.White.copy(alpha = 0.55f), radius, center)
        drawCircle(Color.White.copy(alpha = 0.85f), radius, center, style = Stroke(2f))

        // Tick marks around the clock. Hour ticks are longer and darker.
        for (minute in 0 until 60) {
            val angle = (minute * 6.0 - 90.0) * PI / 180.0
            val isHour = minute % 5 == 0
            val outer = radius * 0.94f
            val inner = radius * if (isHour) 0.84f else 0.89f
            drawLine(
                color = Ink.copy(alpha = if (isHour) 0.85f else 0.35f),
                start = Offset(
                    center.x + (cos(angle) * inner).toFloat(),
                    center.y + (sin(angle) * inner).toFloat()
                ),
                end = Offset(
                    center.x + (cos(angle) * outer).toFloat(),
                    center.y + (sin(angle) * outer).toFloat()
                ),
                strokeWidth = if (isHour) 4f else 2f,
                cap = StrokeCap.Round
            )
        }

        // Add the smaller units so the hands move little by little,
        // not jump every minute or hour.
        val second = now.second + now.nano / 1_000_000_000.0
        val minute = now.minute + second / 60.0
        val hour = (now.hour % 12) + minute / 60.0

        fun hand(angleDegrees: Double, length: Float, color: Color, width: Float) {
            val angle = (angleDegrees - 90.0) * PI / 180.0
            drawLine(
                color = color,
                start = center,
                end = Offset(
                    center.x + (cos(angle) * length).toFloat(),
                    center.y + (sin(angle) * length).toFloat()
                ),
                strokeWidth = width,
                cap = StrokeCap.Round
            )
        }

        hand(hour * 30.0, radius * 0.52f, Ink, 10f)
        hand(minute * 6.0, radius * 0.74f, Ink, 7f)
        hand(second * 6.0, radius * 0.82f, CoralPink, 3f)
        drawCircle(Ink, 9f, center)
    }
}
