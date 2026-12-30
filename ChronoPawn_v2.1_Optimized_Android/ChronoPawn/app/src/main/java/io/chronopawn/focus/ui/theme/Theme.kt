package io.chronopawn.focus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ChronoDarkScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = ObsidianBg,
    secondary = JadeTeal,
    onSecondary = MistText,
    error = TerracottaAlert,
    background = ObsidianBg,
    onBackground = MistText,
    surface = SurfaceElevated,
    onSurface = MistText,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = MutedSage
)

@Composable
fun ChronoPawnTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ChronoDarkScheme, typography = ChronoTypography, content = content)
}
