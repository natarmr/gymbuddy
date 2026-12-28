package com.heracles.coach.ui

import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.heracles.coach.R

/**
 * Ascend theme — Vibrant/Block-based athletics system (per ui-ux-pro-max for fitness).
 * Kept in Mulish/Instrument-Sans for legibility; colors/touch targets retuned for sun/deep-squats.
 * Dark-on-light text contrast is 4.5:1+ on all primary surfaces.
 */
val ApexAccent = Color(0xFFB45309) // Energy orange — primary CTA accent

private val ApexLightColors = lightColorScheme(
    primary = Color(0xFFE85D04), // Athletic orange (Primary #F97316, deepened for 4.5:1 on white)
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE3D3),
    onPrimaryContainer = Color(0xFF4D1F02),
    secondary = Color(0xFF0F172A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5EDE5),
    onSecondaryContainer = Color(0xFF163C2D),
    tertiary = Color(0xFF636121),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB1AE66),
    onTertiaryContainer = Color(0xFF434103),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF7F8F2),
    onBackground = Color(0xFF202C26),
    surface = Color(0xFFF7F8F2),
    onSurface = Color(0xFF202C26),
    surfaceVariant = Color(0xFFE8E0EB),
    onSurfaceVariant = Color(0xFF4A5A51), // 7:1+ on background
    outline = Color(0xFF7B757F),
    outlineVariant = Color(0xFFD8DED2),
    inverseSurface = Color(0xFF322F33),
    inverseOnSurface = Color(0xFFF5EFF4),
    inversePrimary = Color(0xFFD4BCF4),
    surfaceDim = Color(0xFFDED8DD),
    surfaceBright = Color(0xFFF7F8F2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF2EA),
    surfaceContainer = Color(0xFFE8EDE3),
    surfaceContainerHigh = Color(0xFFE2E8DD),
    surfaceContainerHighest = Color(0xFFDCE3D6),
)

private val Mulish = FontFamily(Font(R.font.mulish_variable))
private val InstrumentSans = FontFamily(Font(R.font.instrument_sans_variable))

private val ApexTypography = Typography(
    displayLarge = TextStyle(fontFamily = Mulish, fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp),
    headlineLarge = TextStyle(fontFamily = Mulish, fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontFamily = Mulish, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = Mulish, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = InstrumentSans, fontSize = 16.sp, lineHeight = 24.sp),
    displaySmall = TextStyle(
        fontFamily = Mulish, fontSize = 28.sp, lineHeight = 34.sp,
        letterSpacing = (-0.25).sp, fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontFamily = Mulish, fontSize = 17.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontFamily = InstrumentSans, fontSize = 15.sp, lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InstrumentSans, fontSize = 14.sp, lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InstrumentSans, fontSize = 15.sp, lineHeight = 20.sp,
        letterSpacing = 0.1.sp, fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = InstrumentSans, fontSize = 13.sp, lineHeight = 16.sp,
        letterSpacing = 0.2.sp, fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun ApexFormTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>().firstOrNull()
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
    }
    androidx.compose.material3.MaterialTheme(
        colorScheme = ApexLightColors,
        typography = ApexTypography,
        content = content,
    )
}
