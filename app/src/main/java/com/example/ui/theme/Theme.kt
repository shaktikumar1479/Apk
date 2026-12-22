package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CandidDarkColorScheme = darkColorScheme(
    primary = AmberSignal,
    onPrimary = InkOnAmber,
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = OnAmberContainerDark,
    secondary = IceSlate,
    onSecondary = ObsidianCanvas,
    secondaryContainer = IceSlateContainerDark,
    onSecondaryContainer = OnIceSlateContainerDark,
    tertiary = SignalTeal,
    onTertiary = ObsidianCanvas,
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHighlight,
    surfaceContainerHighest = SlateOutline,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = ErrorCoral,
    onError = ObsidianCanvas,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

private val CandidLightColorScheme = lightColorScheme(
    primary = BurntAmber,
    onPrimary = IvorySurface,
    primaryContainer = AmberContainerLight,
    onPrimaryContainer = OnAmberContainerLight,
    secondary = SteelBlue,
    onSecondary = IvorySurface,
    secondaryContainer = SteelContainerLight,
    onSecondaryContainer = OnSteelContainerLight,
    tertiary = SignalTeal,
    onTertiary = TextPrimaryLight,
    background = IvoryCanvas,
    onBackground = TextPrimaryLight,
    surface = IvorySurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = IvoryElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = IvorySurface,
    surfaceContainerLow = IvoryCanvas,
    surfaceContainer = IvoryElevated,
    surfaceContainerHigh = IvoryHighlight,
    surfaceContainerHighest = IvoryOutline,
    outline = IvoryOutline,
    outlineVariant = IvoryOutlineSubtle,
    error = ErrorCrimson,
    onError = IvorySurface,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

val CandidShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun CandidTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CandidDarkColorScheme else CandidLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CandidTypography,
        shapes = CandidShapes,
        content = content,
    )
}
