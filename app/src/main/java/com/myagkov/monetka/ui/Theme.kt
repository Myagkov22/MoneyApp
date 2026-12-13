package com.myagkov.monetka.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ExpenseColor = Color(0xFFE5484D)
val IncomeColor = Color(0xFF2EAD6B)
val TransferColor = Color(0xFF6E7B8B)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E7D5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EBD9),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF4F6F62),
    secondaryContainer = Color(0xFFD1E8DC),
    background = Color(0xFFF5F7F6),
    surface = Color(0xFFF5F7F6),
    surfaceVariant = Color(0xFFE3E8E5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DD8AA),
    onPrimary = Color(0xFF003920),
    primaryContainer = Color(0xFF105237),
    onPrimaryContainer = Color(0xFFC8EBD9),
    secondary = Color(0xFFB5CCC0),
    secondaryContainer = Color(0xFF364B40),
    background = Color(0xFF111413),
    surface = Color(0xFF111413),
    surfaceVariant = Color(0xFF2A302D),
)

@Composable
fun MonetkaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
