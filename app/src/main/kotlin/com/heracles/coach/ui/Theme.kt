package com.heracles.coach.ui

import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.heracles.coach.R

/** Palette and typography from docs/reference/trainer_home.html (ApexForm). */
val ApexAccent = Color(0xFF9A630A)

private val ApexLightColors = lightColorScheme(
    primary = Color(0xFF544171),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF6D598A),
    onPrimaryContainer = Color(0xFFEAD7FF),
    secondary = Color(0xFF645A70),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBDDF7),
    onSecondaryContainer = Color(0xFF6A6076),
    tertiary = Color(0xFF636121),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB1AE66),
    onTertiaryContainer = Color(0xFF434103),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFEF8FC),
    onBackground = Color(0xFF1D1B1E),
    surface = Color(0xFFFEF8FC),
    onSurface = Color(0xFF1D1B1E),
    surfaceVariant = Color(0xFFE8E0EB),
    onSurfaceVariant = Color(0xFF4A454E),
    outline = Color(0xFF7B757F),
    outlineVariant = Color(0xFFCBC4CF),
    inverseSurface = Color(0xFF322F33),
    inverseOnSurface = Color(0xFFF5EFF4),
    inversePrimary = Color(0xFFD4BCF4),
    surfaceDim = Color(0xFFDED8DD),
    surfaceBright = Color(0xFFFEF8FC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F2F7),
    surfaceContainer = Color(0xFFF2ECF1),
    surfaceContainerHigh = Color(0xFFECE6EB),
    surfaceContainerHighest = Color(0xFFE7E1E5),
)

private val Mulish = FontFamily(Font(R.font.mulish_variable))
private val InstrumentSans = FontFamily(Font(R.font.instrument_sans_variable))

private val ApexTypography = Typography(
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
    androidx.compose.material3.MaterialTheme(
        colorScheme = ApexLightColors,
        typography = ApexTypography,
        content = content,
    )
}
