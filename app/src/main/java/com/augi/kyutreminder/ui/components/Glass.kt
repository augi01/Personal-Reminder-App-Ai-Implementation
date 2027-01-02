package com.augi.kyutreminder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Background with soft pink and lavender color washes.
// Glass cards need color behind them or the effect will not show.
@Composable
fun MeshBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFFDF7FB),
                        Color(0xFFF4F1FF),
                        Color(0xFFFFF6F0)
                    )
                )
            )
    ) {
        // Soft color washes behind the glass cards.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x66FF96B4), Color.Transparent),
                        radius = 900f
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x55C4B5FD), Color.Transparent),
                        radius = 1100f
                    )
                )
        )
        content()
    }
}

// Fake glass card. Real backdrop blur is heavy on some phones,
// so I use a white gradient, a light border, and a soft shadow instead.
fun Modifier.glassCard(corner: Dp = 26.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .shadow(
            elevation = 14.dp,
            shape = shape,
            ambientColor = Color(0xFF5A3C78).copy(alpha = 0.18f),
            spotColor = Color(0xFF5A3C78).copy(alpha = 0.18f)
        )
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.68f),
                    Color.White.copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.28f)
                )
            )
        )
        .border(1.dp, Color.White.copy(alpha = 0.78f), shape)
}

// Bottom nav glass. More solid than the cards on purpose,
// so text scrolling under it cannot be read through it.
fun Modifier.frostedNav(): Modifier {
    val shape = RoundedCornerShape(999.dp)
    return this
        .shadow(
            elevation = 18.dp,
            shape = shape,
            ambientColor = Color(0xFF5A3C78).copy(alpha = 0.22f),
            spotColor = Color(0xFF5A3C78).copy(alpha = 0.22f)
        )
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(
                    Color(0xFAFFFFFF),
                    Color(0xF5FFF2F7),
                    Color(0xF2F3EFFF)
                )
            )
        )
        .border(1.dp, Color.White.copy(alpha = 0.9f), shape)
}

// Picker sheet surface. Nearly opaque on purpose, because a
// dialog floats over busy app content and translucent glass
// made the date and time hard to read. Warm white with a
// lavender tint, strong shadow, lit edge kept subtle.
fun Modifier.solidSheet(corner: Dp = 28.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .shadow(
            elevation = 28.dp,
            shape = shape,
            ambientColor = Color(0xFF5A3C78).copy(alpha = 0.35f),
            spotColor = Color(0xFF5A3C78).copy(alpha = 0.35f)
        )
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(
                    Color(0xFFFEFBFD),
                    Color(0xFFF8F4FF),
                    Color(0xFFFFF7F3)
                )
            )
        )
        .border(1.dp, Color.White.copy(alpha = 0.9f), shape)
}
