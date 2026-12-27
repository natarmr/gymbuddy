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

/** Shared warm neutral palette, forest accents, and readable type scale. */
val ApexAccent = Color(0xFF245C48)

private val ApexLightColors = lightColorScheme(
    primary = Color(0xFF245C48),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCECE2),
    onPrimaryContainer = Color(0xFF163C2D),
    secondary = Color(0xFF645A70),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5EDE5),
    onSecondaryContainer = Color(0xFF314D3D),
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
    onSurfaceVariant = Color(0xFF58655D),
    outline = Color(0xFF7B757F),
    outlineVariant = Color(0xFFDCE2D8),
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
    headlineLarge = TextStyle(fontFamily = Mulish, fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontFamily = Mulish, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = Mulish, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = InstrumentSans, fontSize = 16.sp, lineHeight = 24.sp),
    displaySmall = TextStyle(
        fontFamily = Mulish, fontSize = 28.sp, lineHeight = 34.sp,
        letterSpacing = (-0.25).sp, fontWeight = FontWeight.Medium,
    ),
    titleMedium = TextStyle(
        fontFamily = Mulish, fontSize = 16.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontFamily = InstrumentSans, fontSize = 14.sp, lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InstrumentSans, fontSize = 13.sp, lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InstrumentSans, fontSize = 14.sp, lineHeight = 20.sp,
        letterSpacing = 0.1.sp, fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = InstrumentSans, fontSize = 12.sp, lineHeight = 16.sp,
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
