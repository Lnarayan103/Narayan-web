package com.example.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.common.ThemeMode

@Immutable
data class NarayanExtendedColors(
    val secureGreen: Color,
    val warningAmber: Color,
    val dangerRed: Color,
    val privateSurface: Color,
    val privateOnSurface: Color,
    val privateAccent: Color
)

val LocalNarayanColors = staticCompositionLocalOf {
    NarayanExtendedColors(
        secureGreen = SecuritySafeLight,
        warningAmber = SecurityWarnLight,
        dangerRed = SecurityDangerLight,
        privateSurface = PrivateSurfaceLight,
        privateOnSurface = PrivateOnSurfaceLight,
        privateAccent = PrivateAccentLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = NarayanCobaltLight,
    onPrimary = NarayanOnCobaltLight,
    primaryContainer = NarayanCobaltContainerLight,
    onPrimaryContainer = NarayanOnCobaltContainerLight,
    secondary = NarayanSlateLight,
    onSecondary = NarayanOnSlateLight,
    secondaryContainer = NarayanSlateContainerLight,
    onSecondaryContainer = NarayanOnSlateContainerLight,
    tertiary = NarayanSaffronLight,
    onTertiary = NarayanOnSaffronLight,
    tertiaryContainer = NarayanSaffronContainerLight,
    onTertiaryContainer = NarayanOnSaffronContainerLight,
    background = NarayanBackgroundLight,
    onBackground = NarayanOnSurfaceLight,
    surface = NarayanSurfaceLight,
    onSurface = NarayanOnSurfaceLight,
    surfaceVariant = NarayanSurfaceVariantLight,
    onSurfaceVariant = NarayanOnSurfaceVariantLight,
    outline = NarayanOutlineLight,
    outlineVariant = NarayanOutlineVariantLight,
    error = SecurityDangerLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = NarayanCobaltDark,
    onPrimary = NarayanOnCobaltDark,
    primaryContainer = NarayanCobaltContainerDark,
    onPrimaryContainer = NarayanOnCobaltContainerDark,
    secondary = NarayanSlateDark,
    onSecondary = NarayanOnSlateDark,
    secondaryContainer = NarayanSlateContainerDark,
    onSecondaryContainer = NarayanOnSlateContainerDark,
    tertiary = NarayanSaffronDark,
    onTertiary = NarayanOnSaffronDark,
    tertiaryContainer = NarayanSaffronContainerDark,
    onTertiaryContainer = NarayanOnSaffronContainerDark,
    background = NarayanBackgroundDark,
    onBackground = NarayanOnSurfaceDark,
    surface = NarayanSurfaceDark,
    onSurface = NarayanOnSurfaceDark,
    surfaceVariant = NarayanSurfaceVariantDark,
    onSurfaceVariant = NarayanOnSurfaceVariantDark,
    outline = NarayanOutlineDark,
    outlineVariant = NarayanOutlineVariantDark,
    error = SecurityDangerDark,
    onError = Color(0xFF4A0A13)
)

private val NarayanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NarayanBrowserTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDarkTheme) {
        NarayanExtendedColors(
            secureGreen = SecuritySafeDark,
            warningAmber = SecurityWarnDark,
            dangerRed = SecurityDangerDark,
            privateSurface = PrivateSurfaceDark,
            privateOnSurface = PrivateOnSurfaceDark,
            privateAccent = PrivateAccentDark
        )
    } else {
        NarayanExtendedColors(
            secureGreen = SecuritySafeLight,
            warningAmber = SecurityWarnLight,
            dangerRed = SecurityDangerLight,
            privateSurface = PrivateSurfaceLight,
            privateOnSurface = PrivateOnSurfaceLight,
            privateAccent = PrivateAccentLight
        )
    }

    CompositionLocalProvider(LocalNarayanColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NarayanTypography,
            shapes = NarayanShapes,
            content = content
        )
    }
}
