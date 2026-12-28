package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BitHarvestColorScheme = darkColorScheme(
    primary = BioEmerald,
    onPrimary = BioEmeraldDark,
    primaryContainer = BioEmeraldContainer,
    onPrimaryContainer = OnBioEmeraldContainer,
    secondary = HarvestAmber,
    onSecondary = HarvestAmberDark,
    secondaryContainer = HarvestAmberContainer,
    onSecondaryContainer = OnHarvestAmberContainer,
    tertiary = ShardCyan,
    onTertiary = ShardCyanDark,
    tertiaryContainer = ShardCyanContainer,
    onTertiaryContainer = OnShardCyanContainer,
    background = ObsidianVoid,
    onBackground = CrispFrost,
    surface = VolcanicSurface,
    onSurface = CrispFrost,
    surfaceVariant = TerracedCard,
    onSurfaceVariant = MutedSage,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = VolcanicSurface,
    surfaceContainer = TerracedCard,
    surfaceContainerHigh = ElevatedChamber,
    surfaceContainerHighest = ElevatedChamber,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = OverclockCrimson,
    onError = CrispFrost
)

val BitHarvestShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BitHarvestTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BitHarvestColorScheme,
        typography = BitHarvestTypography,
        shapes = BitHarvestShapes,
        content = content
    )
}
