package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val BlueChatDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color(0xFF001429),
    primaryContainer = NavyElevated,
    onPrimaryContainer = CyanGlow,
    secondary = CyanGlow,
    onSecondary = Color(0xFF001B29),
    secondaryContainer = NavySurfaceVariant,
    onSecondaryContainer = LightTextPrimary,
    tertiary = AzurePulse,
    onTertiary = PureWhite,
    background = MidnightNavy,
    onBackground = LightTextPrimary,
    surface = DeepSapphire,
    onSurface = LightTextPrimary,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFF284880),
    error = CoralRed,
    onError = PureWhite
)

private val BlueChatLightColorScheme = lightColorScheme(
    primary = Color(0xFF006BE6),
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = DeepText,
    secondary = Color(0xFF0099CC),
    onSecondary = PureWhite,
    secondaryContainer = SoftIceSurface,
    onSecondaryContainer = DeepText,
    tertiary = AzurePulse,
    onTertiary = PureWhite,
    background = IceWhite,
    onBackground = DeepText,
    surface = PureWhite,
    onSurface = DeepText,
    surfaceVariant = SoftIceSurface,
    onSurfaceVariant = MutedNavyText,
    outline = Color(0xFFB3CCE8),
    error = CoralRed,
    onError = PureWhite
)

val BlueChatShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BlueChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BlueChatDarkColorScheme else BlueChatLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BlueChatTypography,
        shapes = BlueChatShapes,
        content = content
    )
}
