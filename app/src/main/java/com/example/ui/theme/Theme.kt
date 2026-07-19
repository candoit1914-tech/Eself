package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = PrimaryDark,
    secondary = SecondaryDark,
    tertiary = TertiaryDark,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onPrimary = Color(0xFF1A1A1E),
    onSecondary = Color(0xFF1A1A1E),
    onTertiary = Color.White,
    onBackground = TextColorDark,
    onSurface = TextColorDark,
    onSurfaceVariant = TextMutedDark,
    outlineVariant = Color(0x22FFFFFF),
    outline = Color(0x33FFFFFF),
    error = ErrorColor,
    surfaceContainerHigh = CardBackground,
    surfaceContainer = DarkSurfaceVariant
  )

private val LightColorScheme =
  lightColorScheme(
    primary = PrimaryColor,
    secondary = SecondaryColor,
    tertiary = TertiaryColor,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = Color(0xFFE8E8EE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = TextColorLight,
    onSurface = TextColorLight,
    outlineVariant = Color(0x1A000000),
    outline = Color(0x33000000)
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  // Always use dark grey theme regardless of system setting
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
