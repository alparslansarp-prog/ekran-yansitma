package com.ekranyansitma.receiver.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// Tek, sabit palet: marka renkleri sistemin koyu/acik ayarina gore degismez.
private val Scheme = lightColorScheme(
  primary = Brand.Navy,
  onPrimary = Brand.White,
  primaryContainer = Brand.Turquoise,
  onPrimaryContainer = Brand.Navy,
  secondary = Brand.Navy,
  onSecondary = Brand.White,
  secondaryContainer = Brand.Segment,
  onSecondaryContainer = Brand.Navy,
  tertiary = Brand.Navy,
  onTertiary = Brand.White,
  background = Brand.White,
  onBackground = Brand.Navy,
  surface = Brand.White,
  onSurface = Brand.Navy,
  surfaceVariant = Brand.Segment,
  onSurfaceVariant = Brand.SecondaryOnLight,
  surfaceContainerLowest = Brand.White,
  surfaceContainerLow = Brand.White,
  surfaceContainer = Brand.White,
  surfaceContainerHigh = Brand.White,
  surfaceContainerHighest = Brand.Segment,
  outline = Brand.Navy,
  outlineVariant = Brand.SecondaryOnNavy,
  errorContainer = Brand.WarningContainer,
  onErrorContainer = Brand.Warning,
)

@Composable
fun EkranYansitmaTVTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = Scheme, typography = Typography, content = content)
}
