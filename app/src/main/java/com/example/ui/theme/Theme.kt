package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val OctaveDriveDarkColorScheme = darkColorScheme(
    primary = SourceCyan,
    onPrimary = ObsidianBg,
    primaryContainer = SourceCyanMuted,
    onPrimaryContainer = SourceCyanGlow,
    secondary = ResultantAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = ResultantAmberMuted,
    onSecondaryContainer = ResultantAmberGlow,
    tertiary = TelemetryGreen,
    onTertiary = ObsidianBg,
    tertiaryContainer = TelemetryGreenContainer,
    onTertiaryContainer = TelemetryGreen,
    error = ClipRed,
    onError = TextPrimary,
    errorContainer = ClipRedContainer,
    onErrorContainer = ClipRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighest,
    outline = GridHairline,
    outlineVariant = GridSubtle
)

@Composable
fun OctaveDriveTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        OctaveDriveDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OctaveDriveTypography,
        content = content
    )
}
