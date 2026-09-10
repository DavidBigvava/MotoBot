package com.ridevolume.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF0B1220)
val Fg = Color(0xFFF5F7FA)
val Accent = Color(0xFFF5A623)
val Muted = Color(0xFF9AA6B2)
val Ok = Color(0xFF3DDC97)
val Danger = Color(0xFFFF5A5A)
val Panel = Color(0xFF151E2E)

private val RideColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF1A1200),
    secondary = Ok,
    background = Bg,
    onBackground = Fg,
    surface = Panel,
    onSurface = Fg,
    error = Danger,
)

@Composable
fun RideVolumeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RideColors,
        typography = MaterialTheme.typography.copy(
            displayLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                fontSize = 56.sp,
                color = Fg,
                letterSpacing = (-1).sp,
            ),
            headlineLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 34.sp,
                color = Fg,
            ),
            headlineMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                color = Fg,
            ),
            titleLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = Fg,
            ),
            bodyLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 18.sp,
                color = Fg,
            ),
            bodyMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                color = Muted,
            ),
            labelLarge = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Fg,
            ),
        ),
        content = content,
    )
}
