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
    primary = VibrantIndigoPrimary,
    secondary = TealContainer,
    tertiary = LavenderContainer,
    background = VibrantIndigoDark,
    surface = Color(0xFF13131A),
    onPrimary = Color.White,
    onSecondary = TealText,
    onTertiary = LavenderText,
    onBackground = Color.White,
    onSurface = Color.White
  )

private val LightColorScheme =
  lightColorScheme(
    primary = VibrantIndigoPrimary,
    secondary = VibrantIndigoDark,
    tertiary = LavenderContainer,
    background = VibrantWhiteBackground,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = VibrantDarkText,
    onSurface = VibrantDarkText,
    primaryContainer = BlueContainer,
    onPrimaryContainer = BlueText,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealText,
    tertiaryContainer = LavenderContainer,
    onTertiaryContainer = LavenderText,
    surfaceVariant = Color(0xFFF3F3FA),
    onSurfaceVariant = VibrantGrayText
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Disable dynamic color so our beautiful custom Vibrant Palette is shown
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
