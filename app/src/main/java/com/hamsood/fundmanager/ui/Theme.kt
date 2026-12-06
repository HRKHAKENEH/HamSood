package com.hamsood.fundmanager.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF0B6E4F)
val EmeraldDark = Color(0xFF074F38)
val EmeraldContainer = Color(0xFFD7F3E8)
val GoldAccent = Color(0xFFD99B26)
val BackgroundLight = Color(0xFFF5F7F6)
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
