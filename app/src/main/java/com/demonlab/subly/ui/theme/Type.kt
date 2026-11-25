package com.demonlab.subly.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Base = Typography()

val SublyTypography = Typography(
  displayLarge = Base.displayLarge.copy(fontWeight = FontWeight.Bold),
  displayMedium = Base.displayMedium.copy(fontWeight = FontWeight.Bold),
  displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.SemiBold),
  headlineLarge = Base.headlineLarge.copy(
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.5).sp,
  ),
  headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
  headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
  titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
  titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
  bodyLarge = Base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
  labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)
