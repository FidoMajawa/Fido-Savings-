package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FidoLightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = GoldSecondary,
    onSecondary = NavyDark,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldDark,
    tertiary = GreenSuccess,
    onTertiary = Color.White,
    tertiaryContainer = GreenContainer,
    onTertiaryContainer = GreenSuccess,
    background = BackgroundWhite,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceLightGrey,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceLightGrey,
    surfaceContainer = SurfaceLightGrey,
    surfaceContainerHigh = SurfaceVariantGrey,
    outline = OutlineGrey,
    outlineVariant = SurfaceVariantGrey,
    error = RedError,
    onError = Color.White,
    errorContainer = RedContainer,
    onErrorContainer = RedError
)

private val FidoDarkColorScheme = darkColorScheme(
    primary = GoldBright,
    onPrimary = NavyDark,
    primaryContainer = NavyMedium,
    onPrimaryContainer = Color.White,
    secondary = GoldSecondary,
    onSecondary = NavyDark,
    secondaryContainer = Color(0xFF3D300A),
    onSecondaryContainer = GoldBright,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    background = Color(0xFF071324),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0D1D34),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF152946),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF284266),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val FidoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FidoSavingsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FidoDarkColorScheme else FidoLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FidoTypography,
        shapes = FidoShapes,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    FidoSavingsTheme(darkTheme = darkTheme, content = content)
}
