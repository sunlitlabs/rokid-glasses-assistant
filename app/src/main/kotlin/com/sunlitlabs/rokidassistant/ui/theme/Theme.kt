package com.sunlitlabs.rokidassistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val HudGreen = Color(0xFF39FF14)
val HudGreenDim = Color(0xFF1E8A0F)
val HudBackground = Color(0xFF000000)
val AppBackground = Color(0xFF121212)
val AppSurface = Color(0xFF1E1E1E)

private val DarkColors = darkColorScheme(
    primary = HudGreen,
    background = AppBackground,
    surface = AppSurface,
)

private val LightColors = lightColorScheme(
    primary = HudGreenDim,
)

@Composable
fun RokidAssistantTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
