package com.rmedia.dashboard.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.R

/** Sora değişken font ailesi (OFL lisansı). Tüm ağırlıklar tek değişken dosyadan türetilir. */
val SoraFamily = FontFamily(
    Font(R.font.sora_variable, weight = FontWeight.Light),
    Font(R.font.sora_variable, weight = FontWeight.Normal),
    Font(R.font.sora_variable, weight = FontWeight.Medium),
    Font(R.font.sora_variable, weight = FontWeight.SemiBold),
    Font(R.font.sora_variable, weight = FontWeight.Bold),
    Font(R.font.sora_variable, weight = FontWeight.ExtraBold)
)

private fun sora(
    size: TextUnit,
    weight: FontWeight,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified
): TextStyle = TextStyle(
    fontFamily = SoraFamily,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing
)

val RMediaTypography = Typography(
    displayLarge = sora(57.sp, FontWeight.ExtraBold, 64.sp),
    displayMedium = sora(45.sp, FontWeight.ExtraBold, 52.sp),
    displaySmall = sora(36.sp, FontWeight.ExtraBold, 44.sp),
    headlineLarge = sora(32.sp, FontWeight.Bold, 40.sp),
    headlineMedium = sora(28.sp, FontWeight.Bold, 36.sp),
    headlineSmall = sora(24.sp, FontWeight.Bold, 32.sp),
    titleLarge = sora(22.sp, FontWeight.Bold, 28.sp),
    titleMedium = sora(16.sp, FontWeight.SemiBold, 24.sp),
    titleSmall = sora(14.sp, FontWeight.SemiBold, 20.sp),
    bodyLarge = sora(16.sp, FontWeight.Normal, 24.sp),
    bodyMedium = sora(14.sp, FontWeight.Normal, 20.sp),
    bodySmall = sora(12.sp, FontWeight.Normal, 16.sp),
    labelLarge = sora(14.sp, FontWeight.SemiBold, 20.sp),
    labelMedium = sora(12.sp, FontWeight.SemiBold, 16.sp),
    labelSmall = sora(11.sp, FontWeight.Medium, 16.sp)
)
