package com.augi.kyutreminder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Light theme only for now. The design is a clean light glass look.
private val KyutColorScheme = lightColorScheme(
    primary = CoralPink,
    onPrimary = Color.White,
    secondary = Lavender,
    background = WarmWhite,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink
)

@Composable
fun KyutReminderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KyutColorScheme,
        typography = KyutTypography,
        content = content
    )
}
