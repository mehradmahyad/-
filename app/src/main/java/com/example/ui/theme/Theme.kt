package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val HesabdarLightColors = lightColorScheme(
    primary = IndigoLightPrimary,
    onPrimary = IndigoLightOnPrimary,
    primaryContainer = IndigoLightContainer,
    onPrimaryContainer = IndigoLightOnContainer,
    secondary = EmeraldLightSecondary,
    onSecondary = EmeraldLightOnSecondary,
    secondaryContainer = EmeraldLightContainer,
    onSecondaryContainer = EmeraldLightOnContainer,
    tertiary = AmberLightTertiary,
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = AmberLightOnContainer,
    background = IceLightBackground,
    onBackground = LightTextPrimary,
    surface = WhiteLightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = SlateLightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = SlateLightOutline,
    error = RoseLightError,
    errorContainer = RoseLightErrorContainer
)

private val HesabdarDarkColors = darkColorScheme(
    primary = IndigoDarkPrimary,
    onPrimary = IndigoDarkOnPrimary,
    primaryContainer = IndigoDarkContainer,
    onPrimaryContainer = IndigoDarkOnContainer,
    secondary = EmeraldDarkSecondary,
    onSecondary = EmeraldDarkOnSecondary,
    secondaryContainer = EmeraldDarkContainer,
    onSecondaryContainer = EmeraldDarkOnContainer,
    tertiary = AmberDarkTertiary,
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = AmberDarkOnContainer,
    background = ObsidianDarkBackground,
    onBackground = DarkTextPrimary,
    surface = NavyDarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = SlateDarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = SlateDarkOutline,
    error = RoseDarkError,
    errorContainer = RoseDarkErrorContainer
)

private val HesabdarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HesabdarTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) HesabdarDarkColors else HesabdarLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KharjYarTypography,
        shapes = HesabdarShapes,
        content = content
    )
}
