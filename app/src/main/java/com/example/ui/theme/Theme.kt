package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ColorOutlineSubtle = ObsidianOutline.copy(alpha = 0.45f)

private val ObsidianVaultColorScheme = darkColorScheme(
    primary = WarmAmber,
    onPrimary = OnAmberDark,
    primaryContainer = WarmAmberContainer,
    onPrimaryContainer = WarmAmberBright,
    secondary = VaultEmerald,
    onSecondary = OnEmeraldDark,
    secondaryContainer = VaultEmeraldContainer,
    onSecondaryContainer = VaultEmeraldBright,
    tertiary = VaultEmeraldBright,
    onTertiary = OnEmeraldDark,
    background = ObsidianBg,
    onBackground = CrispAlabaster,
    surface = ObsidianSurface,
    onSurface = CrispAlabaster,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianKeySurface,
    surfaceContainerHighest = ObsidianKeyFunction,
    outline = ObsidianOutline,
    outlineVariant = ColorOutlineSubtle,
    error = DangerCoral,
    onError = CrispAlabaster,
    errorContainer = DangerContainer,
    onErrorContainer = CrispAlabaster
)

@Composable
fun CalculatorVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObsidianVaultColorScheme,
        typography = AppTypography,
        content = content
    )
}
