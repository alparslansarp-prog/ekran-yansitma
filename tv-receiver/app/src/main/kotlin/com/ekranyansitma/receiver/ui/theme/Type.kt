package com.ekranyansitma.receiver.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.ekranyansitma.receiver.R

// Yazi tipleri uygulamaya gomulu (SIL OFL 1.1; docs/lisanslar/): basliklar Space Grotesk 700,
// govde Inter 400/500/600. Ikisi de degisken (tek dosya, agirlik ekseni).

@OptIn(ExperimentalTextApi::class)
private fun variable(resId: Int, weight: FontWeight) =
  Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Grotesk = FontFamily(variable(R.font.space_grotesk, FontWeight.Bold))

val Inter = FontFamily(
  variable(R.font.inter, FontWeight.Normal),
  variable(R.font.inter, FontWeight.Medium),
  variable(R.font.inter, FontWeight.SemiBold),
)

private fun TextStyle.heading() = copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold)

private fun TextStyle.body() = copy(fontFamily = Inter)

private val base = Typography()

val Typography = Typography(
  displayLarge = base.displayLarge.heading(),
  displayMedium = base.displayMedium.heading(),
  displaySmall = base.displaySmall.heading(),
  headlineLarge = base.headlineLarge.heading(),
  headlineMedium = base.headlineMedium.heading(),
  headlineSmall = base.headlineSmall.heading(),
  titleLarge = base.titleLarge.heading(),
  titleMedium = base.titleMedium.body().copy(fontWeight = FontWeight.SemiBold),
  titleSmall = base.titleSmall.body().copy(fontWeight = FontWeight.SemiBold),
  bodyLarge = base.bodyLarge.body(),
  bodyMedium = base.bodyMedium.body(),
  bodySmall = base.bodySmall.body(),
  labelLarge = base.labelLarge.body().copy(fontWeight = FontWeight.SemiBold),
  labelMedium = base.labelMedium.body(),
  labelSmall = base.labelSmall.body(),
)
