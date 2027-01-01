package com.augi.kyutreminder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.theme.Ink

// Kyut mascot drawn with Canvas. White face, pink cheeks, gold horn.
// Drawn in code so I do not need an image file yet.
@Composable
fun KyutMascot(modifier: Modifier = Modifier, tileSize: Dp = 56.dp) {
    Box(
        modifier = modifier
            .size(tileSize)
            .clip(RoundedCornerShape(19.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFD6E7), Color(0xFFE9E4FF))))
            .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(19.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(tileSize * 0.72f)) {
            val w = size.width
            val h = size.height
            // Small gold horn on top of the head.
            val horn = Path().apply {
                moveTo(w * 0.50f, h * 0.02f)
                lineTo(w * 0.60f, h * 0.18f)
                lineTo(w * 0.40f, h * 0.18f)
                close()
            }
            drawPath(horn, Color(0xFFF5B921))
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.30f, w * 0.30f)
            )
            drawCircle(Ink, w * 0.055f, Offset(w * 0.38f, h * 0.52f))
            drawCircle(Ink, w * 0.055f, Offset(w * 0.62f, h * 0.52f))
            drawCircle(Color(0xFFFFA4C0), w * 0.085f, Offset(w * 0.28f, h * 0.66f))
            drawCircle(Color(0xFFFFA4C0), w * 0.085f, Offset(w * 0.72f, h * 0.66f))
        }
    }
}
