package com.simoesctt.pocketledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Forest = Color(0xFF176B52)
private val Mint = Color(0xFFE5F3EC)
private val Ink = Color(0xFF17231E)
private val LightScheme = lightColorScheme(
    primary = Forest, onPrimary = Color.White, primaryContainer = Mint, onPrimaryContainer = Color(0xFF0C4937),
    secondary = Color(0xFF537568), background = Color(0xFFF6F8F6), surface = Color.White,
    onBackground = Ink, onSurface = Ink, error = Color(0xFFB3261E)
)

@Composable
fun PocketLedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightScheme, typography = androidx.compose.material3.Typography(), content = content)
}
