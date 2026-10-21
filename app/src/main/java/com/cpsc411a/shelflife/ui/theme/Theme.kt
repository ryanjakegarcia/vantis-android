package com.cpsc411a.shelflife.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.cpsc411a.shelflife.data.ThemeMode

private val Green40 = Color(0xFF2E7D32)
private val Green80 = Color(0xFFA5D6A7)
private val GreenContainerLight = Color(0xFFC8E6C9)
private val GreenContainerDark = Color(0xFF1B5E20)
private val Amber40 = Color(0xFFB26A00)
private val Amber80 = Color(0xFFFFCC80)
private val Teal40 = Color(0xFF00796B)
private val Teal80 = Color(0xFF80CBC4)

private val LightColors = lightColorScheme(
    primary = Green40,
    onPrimary = Color.White,
    primaryContainer = GreenContainerLight,
    onPrimaryContainer = Color(0xFF0B2E0D),
    secondary = Teal40,
    secondaryContainer = Color(0xFFB2DFDB),
    tertiary = Amber40,
    tertiaryContainer = Color(0xFFFFE0B2),
    background = Color(0xFFFBFDF7),
    surface = Color(0xFFFBFDF7)
)

private val DarkColors = darkColorScheme(
    primary = Green80,
    onPrimary = Color(0xFF0B2E0D),
    primaryContainer = GreenContainerDark,
    onPrimaryContainer = GreenContainerLight,
    secondary = Teal80,
    secondaryContainer = Color(0xFF00413A),
    tertiary = Amber80,
    tertiaryContainer = Color(0xFF5C3A00),
    background = Color(0xFF111411),
    surface = Color(0xFF111411)
)

/** Status colours used by badges across screens. */
object StatusColors {
    val fresh = Color(0xFF2E7D32)
    val expiringSoon = Color(0xFFEF6C00)
    val expired = Color(0xFFC62828)
}

@Composable
fun ShelfLifeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
