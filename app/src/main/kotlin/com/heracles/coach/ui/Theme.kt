package com.heracles.coach.ui

import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.heracles.coach.R

/** Matte neutral surfaces with the existing Ascend forest accent. */
val ApexAccent = Color(0xFF245C48)

private val ApexLightColors = lightColorScheme(
    primary = Color(0xFF245C48),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5EFE9),
    onPrimaryContainer = Color(0xFF163C2D),
    secondary = Color(0xFF52635A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDF1EC),
    onSecondaryContainer = Color(0xFF314D3D),
    tertiary = Color(0xFF59634E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE9EDE5),
    onTertiaryContainer = Color(0xFF303B2F),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF5F6F2),
    onBackground = Color(0xFF202923),
    surface = Color(0xFFF5F6F2),
    onSurface = Color(0xFF202923),
    surfaceVariant = Color(0xFFE9EDE8),
    onSurfaceVariant = Color(0xFF56635B),
    outline = Color(0xFF69766D),
    outlineVariant = Color(0xFFD9E0D8),
    inverseSurface = Color(0xFF202923),
    inverseOnSurface = Color(0xFFF5F6F2),
    inversePrimary = Color(0xFFA8CFB8),
    surfaceDim = Color(0xFFE3E8E1),
    surfaceBright = Color(0xFFF9FAF7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2ED),
    surfaceContainer = Color(0xFFE9EDE8),
    surfaceContainerHigh = Color(0xFFE3E8E1),
    surfaceContainerHighest = Color(0xFFDDE4DC),
)

private val Mulish = FontFamily(Font(R.font.mulish_variable))
private val InstrumentSans = FontFamily(Font(R.font.instrument_sans_variable))

private val ApexTypography = Typography(
    headlineLarge = TextStyle(fontFamily = Mulish, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = Mulish, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontFamily = Mulish, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = InstrumentSans, fontSize = 16.sp, lineHeight = 24.sp),
    displaySmall = TextStyle(
        fontFamily = Mulish, fontSize = 28.sp, lineHeight = 34.sp,
        fontWeight = FontWeight.Medium,
    ),
    titleMedium = TextStyle(
        fontFamily = Mulish, fontSize = 16.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontFamily = InstrumentSans, fontSize = 14.sp, lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InstrumentSans, fontSize = 13.sp, lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InstrumentSans, fontSize = 14.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontFamily = InstrumentSans, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontFamily = InstrumentSans, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

private val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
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
        shapes = ApexShapes,
        content = content,
    )
}
