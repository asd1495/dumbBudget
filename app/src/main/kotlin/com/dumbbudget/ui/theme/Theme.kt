package com.dumbbudget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class FinancialColors(
    val income: Color,
    val expense: Color,
    val dueSoonAlert: Color,
    val aiSuggestionContainer: Color,
)

private val LightFinancialColors = FinancialColors(
    income = Color(0xFF1B7A43),
    expense = Color(0xFFD32F2F),
    dueSoonAlert = Color(0xFFB3261E),
    aiSuggestionContainer = Color(0xFFD8E2FF),
)

private val DarkFinancialColors = FinancialColors(
    income = Color(0xFF66BB6A),
    expense = Color(0xFFEF5350),
    dueSoonAlert = Color(0xFFF2B8B5),
    aiSuggestionContainer = Color(0xFF3B465F),
)

private val AmoledFinancialColors = DarkFinancialColors.copy(
    aiSuggestionContainer = Color(0xFF232A3B),
)

val LocalFinancialColors = staticCompositionLocalOf { LightFinancialColors }

@Composable
fun DumbBudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoledPureBlack: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && darkTheme && amoledPureBlack -> dynamicDarkColorScheme(context).copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF121417),
            surfaceContainer = Color(0xFF121417),
            secondaryContainer = Color(0xFF232A3B),
            outlineVariant = Color(0xFF2C2F36),
        )
        dynamicColor && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColor && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme && amoledPureBlack -> BluecoinAmoledColorScheme
        darkTheme -> BluecoinDarkColorScheme
        else -> BluecoinLightColorScheme
    }

    val financialColors = when {
        darkTheme && amoledPureBlack -> AmoledFinancialColors
        darkTheme -> DarkFinancialColors
        else -> LightFinancialColors
    }

    CompositionLocalProvider(LocalFinancialColors provides financialColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DumbBudgetTypography,
            content = content,
        )
    }
}
