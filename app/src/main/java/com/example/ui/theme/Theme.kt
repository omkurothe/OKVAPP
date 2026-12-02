package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OkVisionLightColorScheme = lightColorScheme(
    primary = IceBluePrimary,
    onPrimary = PureWhite,
    primaryContainer = IceBlueContainer,
    onPrimaryContainer = IceBlueDeep,
    secondary = IceBlueDeep,
    onSecondary = PureWhite,
    secondaryContainer = SurfaceMist,
    onSecondaryContainer = CharcoalInk,
    tertiary = IceBlueBright,
    onTertiary = CharcoalInk,
    tertiaryContainer = IceBlueContainer,
    onTertiaryContainer = IceBlueDeep,
    background = CanvasOffWhite,
    onBackground = CharcoalInk,
    surface = PureWhite,
    onSurface = CharcoalInk,
    surfaceVariant = SurfaceMist,
    onSurfaceVariant = SlateSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = CanvasOffWhite,
    surfaceContainer = SurfaceMist,
    surfaceContainerHigh = ColorTokens.SurfaceHigh,
    outline = SlateMuted,
    outlineVariant = SurfaceFog,
    error = RoseText,
    onError = PureWhite,
    errorContainer = RoseBg,
    onErrorContainer = RoseText
)

private object ColorTokens {
    val SurfaceHigh = androidx.compose.ui.graphics.Color(0xFFE8EFF6)
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun OkVisionTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OkVisionLightColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
