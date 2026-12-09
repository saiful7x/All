package com.saiful.vipremote.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SaifulColorScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = ObsidianBg,
    primaryContainer = DeepViolet,
    onPrimaryContainer = TextPrimary,
    secondary = SoftLilac,
    onSecondary = ObsidianBg,
    secondaryContainer = CardHighlight,
    onSecondaryContainer = SoftLilac,
    tertiary = EmeraldSuccess,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedPanel,
    onSurfaceVariant = TextMuted,
    outline = PurpleBorder,
    error = RoseAlert,
    onError = TextPrimary,
    errorContainer = RoseSurface,
    onErrorContainer = RoseAlert
)

private val SaifulShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SaifulVipRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SaifulColorScheme,
        typography = SaifulTypography,
        shapes = SaifulShapes,
        content = content
    )
}
