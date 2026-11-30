package com.smamove.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Typography scale matching CalmCare 2.0 Natural Clinical Minimalism
val Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )
)

/**
 * Returns dynamic Typography supporting enhanced font scaling (+15%)
 * for users with low vision or reading fatigue.
 */
fun getSmaTypography(enhancedScaling: Boolean): Typography {
    if (!enhancedScaling) return Typography

    val factor = 1.15f
    return Typography(
        headlineLarge = Typography.headlineLarge.copy(fontSize = (32 * factor).sp, lineHeight = (40 * factor).sp),
        headlineMedium = Typography.headlineMedium.copy(fontSize = (24 * factor).sp, lineHeight = (32 * factor).sp),
        headlineSmall = Typography.headlineSmall.copy(fontSize = (20 * factor).sp, lineHeight = (28 * factor).sp),
        titleLarge = Typography.titleLarge.copy(fontSize = (18 * factor).sp, lineHeight = (26 * factor).sp),
        titleMedium = Typography.titleMedium.copy(fontSize = (16 * factor).sp, lineHeight = (24 * factor).sp),
        titleSmall = Typography.titleSmall.copy(fontSize = (14 * factor).sp, lineHeight = (20 * factor).sp),
        bodyLarge = Typography.bodyLarge.copy(fontSize = (16 * factor).sp, lineHeight = (24 * factor).sp),
        bodyMedium = Typography.bodyMedium.copy(fontSize = (14 * factor).sp, lineHeight = (20 * factor).sp),
        bodySmall = Typography.bodySmall.copy(fontSize = (12 * factor).sp, lineHeight = (16 * factor).sp),
        labelLarge = Typography.labelLarge.copy(fontSize = (14 * factor).sp, lineHeight = (20 * factor).sp),
        labelMedium = Typography.labelMedium.copy(fontSize = (12 * factor).sp, lineHeight = (16 * factor).sp),
        labelSmall = Typography.labelSmall.copy(fontSize = (11 * factor).sp, lineHeight = (16 * factor).sp)
    )
}
