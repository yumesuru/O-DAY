package app.oday.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val bg = Color(0xFFFAF9F7)
    val ink = Color(0xFF1F1D26)
    val sub = Color(0xFF5F5B6B)
    val line = Color(0xFFECE9F1)
    val line2 = Color(0xFFD9D5E2)
    val red = Color(0xFFD93025)
    val blue = Color(0xFF84C2FF)
    val off = Color(0xFF9A96A6)
}

@Composable
fun ODayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.ink, onPrimary = Color.White, background = C.bg, surface = C.bg, onSurface = C.ink,
        ),
        content = { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides C.ink, content = content) },
    )
}

val Pill = RoundedCornerShape(percent = 50)
