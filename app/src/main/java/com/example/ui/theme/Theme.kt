package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorSurfaceLow = androidx.compose.ui.graphics.Color(0xFFF9FBF8)

private val TurfPartsLightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = PureWhite,
    primaryContainer = ForestGreenContainer,
    onPrimaryContainer = OnForestGreenContainer,
    secondary = TurfEmerald,
    onSecondary = PureWhite,
    secondaryContainer = TurfEmeraldContainer,
    onSecondaryContainer = OnForestGreenContainer,
    tertiary = WorkshopAmber,
    onTertiary = PureWhite,
    tertiaryContainer = WorkshopAmberContainer,
    onTertiaryContainer = OnWorkshopAmberContainer,
    error = AlertRed,
    onError = PureWhite,
    errorContainer = AlertRedContainer,
    onErrorContainer = OnAlertRedContainer,
    background = FieldOffWhite,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = PineGray,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = ColorSurfaceLow,
    surfaceContainer = SoftSageSurface,
    surfaceContainerHigh = SageSurfaceHigh,
    surfaceContainerHighest = SageBorder,
    outline = SageOutlineStrong,
    outlineVariant = SageBorder
)

private val TurfPartsDarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkForestOnPrimary,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = DarkInk,
    secondary = DarkForestPrimary,
    onSecondary = DarkForestOnPrimary,
    secondaryContainer = DarkForestContainer,
    onSecondaryContainer = DarkInk,
    tertiary = DarkAmber,
    onTertiary = DarkOnAmber,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkOnAmberContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkSubInk,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val TurfPartsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TurfPartsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TurfPartsDarkColorScheme else TurfPartsLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TurfPartsTypography,
        shapes = TurfPartsShapes,
        content = content
    )
}
