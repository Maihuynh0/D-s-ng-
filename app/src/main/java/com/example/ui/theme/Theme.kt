package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = CommanderGold,
    onPrimary = OnCommanderGold,
    primaryContainer = CommanderGoldContainer,
    onPrimaryContainer = CommanderGold,
    secondary = RadarEmerald,
    onSecondary = OnRadarEmerald,
    secondaryContainer = RadarEmeraldContainer,
    onSecondaryContainer = RadarEmerald,
    tertiary = TacticalAmber,
    onTertiary = OnCommanderGold,
    tertiaryContainer = TacticalAmberContainer,
    onTertiaryContainer = TacticalAmber,
    error = AlertCrimson,
    onError = TextPrimary,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = TacticalSurface,
    onSurface = TextPrimary,
    surfaceVariant = TacticalSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = TacticalOutline,
    outlineVariant = TacticalOutline
)

val TacticalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun RoKScoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = TacticalTypography,
        shapes = TacticalShapes,
        content = content
    )
}
