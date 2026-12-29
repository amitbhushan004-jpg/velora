package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VeloraDarkColorScheme = darkColorScheme(
    primary = AuroraPink,
    onPrimary = ObsidianNight,
    primaryContainer = DeepPlum,
    onPrimaryContainer = PearlWhite,
    secondary = ElectricViolet,
    onSecondary = PearlWhite,
    secondaryContainer = VelvetSurfaceHigh,
    onSecondaryContainer = MistLavender,
    tertiary = ChampagneGold,
    onTertiary = ObsidianNight,
    tertiaryContainer = ChampagneGoldDark,
    onTertiaryContainer = ChampagneGold,
    background = ObsidianNight,
    onBackground = PearlWhite,
    surface = DeepVelvet,
    onSurface = PearlWhite,
    surfaceVariant = VelvetSurface,
    onSurfaceVariant = MistLavender,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = DeepVelvet,
    surfaceContainer = VelvetSurface,
    surfaceContainerHigh = VelvetSurfaceHigh,
    surfaceContainerHighest = VelvetSurfaceHighest,
    outline = VelvetBorder,
    outlineVariant = VelvetDivider,
    error = CrimsonAlert,
    onError = PearlWhite,
    errorContainer = CrimsonAlertDark,
    onErrorContainer = ColorErrorText
)

private val ColorErrorText get() = androidx.compose.ui.graphics.Color(0xFFFFB4B4)

val VeloraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VeloraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VeloraDarkColorScheme,
        typography = VeloraTypography,
        shapes = VeloraShapes,
        content = content
    )
}
