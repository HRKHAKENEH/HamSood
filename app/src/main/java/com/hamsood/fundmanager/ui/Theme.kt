package com.hamsood.fundmanager.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF065F46)
val EmeraldDark = Color(0xFF022C22)
val EmeraldContainer = Color(0xFFD1FAE5)
val GoldAccent = Color(0xFFD97706)
val NavyAccent = Color(0xFF1E3A8A)
val BackgroundLight = Color(0xFFF1F5F9)
val SurfaceWhite = Color(0xFFFFFFFF)

private val HamSoodColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldDark,
    secondary = GoldAccent,
    onSecondary = Color.White,
    background = BackgroundLight,
    surface = SurfaceWhite
)

@Composable
fun HamSoodTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HamSoodColorScheme,
        content = content
    )
}
