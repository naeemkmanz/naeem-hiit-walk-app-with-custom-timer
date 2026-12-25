package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HiitDarkColorScheme = darkColorScheme(
    primary = HiitOrange,
    onPrimary = SlateVoid,
    primaryContainer = HiitOrangeDeep,
    onPrimaryContainer = SlateTextPrimary,
    secondary = FinishEmerald,
    onSecondary = SlateTextPrimary,
    secondaryContainer = FinishEmeraldDeep,
    onSecondaryContainer = SlateTextPrimary,
    tertiary = HiitAmber,
    onTertiary = SlateVoid,
    background = SlateDeep,
    onBackground = SlateTextPrimary,
    surface = SlateSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = SlateTextSecondary,
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle,
)

private val HiitShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HiitTimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HiitDarkColorScheme,
        typography = HiitTypography,
        shapes = HiitShapes,
        content = content,
    )
}
