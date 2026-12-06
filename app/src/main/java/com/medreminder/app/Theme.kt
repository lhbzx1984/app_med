package com.medreminder.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF14A39A)
val TealSoft = Color(0xFFE8F6F5)
val TextDark = Color(0xFF1F2D2C)
val TextGray = Color(0xFF7A8786)
val LineGray = Color(0xFFE2E9E8)
val WarnBg = Color(0xFFFFF4E5)
val WarnText = Color(0xFF9A5B00)
val Danger = Color(0xFFD64545)

@Composable
fun MedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Teal,
            onPrimary = Color.White,
            primaryContainer = TealSoft,
            onPrimaryContainer = Teal,
            background = Color.White,
            onBackground = TextDark,
            surface = Color.White,
            onSurface = TextDark,
            outline = Color(0xFFB8C4C3)
        ),
        content = content
    )
}
