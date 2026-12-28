package com.dumbbudget.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Paleta "Bluecoin Clásico" (Azul Cobalto & Cian Financiero).
 * Three calibrated Material 3 schemes: Light, Standard Dark, and Pure Black AMOLED.
 */
val BluecoinLightColorScheme = lightColorScheme(
    primary = Color(0xFF005AC1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E2FF),
    onPrimaryContainer = Color(0xFF001A41),
    secondary = Color(0xFF535E78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E2FF),
    onSecondaryContainer = Color(0xFF101B32),
    tertiary = Color(0xFF1B7A43),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC7F2D4),
    onTertiaryContainer = Color(0xFF00210E),
    error = Color(0xFFD32F2F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECEEF4),
    surfaceContainer = Color(0xFFECEEF4),
    surfaceContainerHigh = Color(0xFFE5E8F0),
    surfaceContainerHighest = Color(0xFFDFE2EB),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
)

val BluecoinDarkColorScheme = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002E69),
    primaryContainer = Color(0xFF004494),
    onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = Color(0xFFBBC6E4),
    onSecondary = Color(0xFF253048),
    secondaryContainer = Color(0xFF3B465F),
    onSecondaryContainer = Color(0xFFD8E2FF),
    tertiary = Color(0xFF66BB6A),
    onTertiary = Color(0xFF00391B),
    tertiaryContainer = Color(0xFF00522A),
    onTertiaryContainer = Color(0xFFC7F2D4),
    error = Color(0xFFEF5350),
    onError = Color(0xFF5F0A0A),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF282B33),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF1D2024),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF25282E),
    surfaceContainerHighest = Color(0xFF2F333A),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474F),
)

val BluecoinAmoledColorScheme = BluecoinDarkColorScheme.copy(
    secondaryContainer = Color(0xFF232A3B),
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    onBackground = Color(0xFFF0F2F7),
    onSurface = Color(0xFFF0F2F7),
    surfaceVariant = Color(0xFF1A1D22),
    onSurfaceVariant = Color(0xFFB8BCC8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF121417),
    surfaceContainer = Color(0xFF121417),
    surfaceContainerHigh = Color(0xFF191C21),
    surfaceContainerHighest = Color(0xFF22262C),
    outlineVariant = Color(0xFF2C2F36),
)
