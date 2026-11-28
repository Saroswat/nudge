package com.saroswatroy.nudge.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.saroswatroy.nudge.data.Settings

val Coral = Color(0xFFE8604C)
val Marigold = Color(0xFFE3A23B)

val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFFC4472F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD2),
    onPrimaryContainer = Color(0xFF3D0B03),
    secondary = Color(0xFF4F6B5A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D6),
    onSecondaryContainer = Color(0xFF0C2016),
    tertiary = Color(0xFF6E4F7A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF5DCFF),
    onTertiaryContainer = Color(0xFF280A34),
    background = Color(0xFFFFF8F1),
    onBackground = Color(0xFF231A16),
    surface = Color(0xFFFFF8F1),
    onSurface = Color(0xFF231A16),
    surfaceVariant = Color(0xFFF4E2DA),
    onSurfaceVariant = Color(0xFF5E4F49),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF1E8),
    surfaceContainer = Color(0xFFF7EBE1),
    surfaceContainerHigh = Color(0xFFF1E5DB),
    surfaceContainerHighest = Color(0xFFEBDFD5),
    outline = Color(0xFF8E7E77),
    outlineVariant = Color(0xFFE3D0C8),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inverseSurface = Color(0xFF392E2A),
    inverseOnSurface = Color(0xFFFFEDE6),
    inversePrimary = Color(0xFFFFB4A4),
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB4A4),
    onPrimary = Color(0xFF5F1505),
    primaryContainer = Color(0xFF8A2F1C),
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = Color(0xFFB6CCBA),
    onSecondary = Color(0xFF22352A),
    secondaryContainer = Color(0xFF374E40),
    onSecondaryContainer = Color(0xFFD2E8D6),
    tertiary = Color(0xFFDDB9E8),
    onTertiary = Color(0xFF3E2549),
    tertiaryContainer = Color(0xFF553761),
    onTertiaryContainer = Color(0xFFF5DCFF),
    background = Color(0xFF17131A),
    onBackground = Color(0xFFEDE0E4),
    surface = Color(0xFF17131A),
    onSurface = Color(0xFFEDE0E4),
    surfaceVariant = Color(0xFF4B4450),
    onSurfaceVariant = Color(0xFFCFC2C8),
    surfaceContainerLowest = Color(0xFF120E14),
    surfaceContainerLow = Color(0xFF1F1A22),
    surfaceContainer = Color(0xFF241F27),
    surfaceContainerHigh = Color(0xFF2E2831),
    surfaceContainerHighest = Color(0xFF39333C),
    outline = Color(0xFF988B91),
    outlineVariant = Color(0xFF4B4450),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFEDE0E4),
    inverseOnSurface = Color(0xFF342F36),
    inversePrimary = Color(0xFFC4472F),
)

private val base = Typography()

/** Editorial serif headlines over a clean sans body. */
val NudgeTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = FontFamily.Serif),
    displayMedium = base.displayMedium.copy(fontFamily = FontFamily.Serif),
    displaySmall = base.displaySmall.copy(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, letterSpacing = (-0.5).sp
    ),
    headlineLarge = base.headlineLarge.copy(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, letterSpacing = (-0.25).sp
    ),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 23.sp),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall,
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Medium),
)

val NudgeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun NudgeTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colors = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = colors, typography = NudgeTypography, shapes = NudgeShapes, content = content)
}
