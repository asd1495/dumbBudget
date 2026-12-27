package com.dumbbudget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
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
    expense = Color(0xFFC63D2F),
    dueSoonAlert = Color(0xFFB3261E),
    aiSuggestionContainer = Color(0xFFE8DEF8),
)

private val DarkFinancialColors = FinancialColors(
    income = Color(0xFF6DD58C),
    expense = Color(0xFFFF8A80),
    dueSoonAlert = Color(0xFFF2B8B5),
    aiSuggestionContainer = Color(0xFF4A4458),
)

val LocalFinancialColors = staticCompositionLocalOf { LightFinancialColors }

@Composable
fun DumbBudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoledPureBlack: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColor && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

    val colorScheme = if (darkTheme && amoledPureBlack) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
        )
    } else {
        baseScheme
    }

    val financialColors = if (darkTheme) DarkFinancialColors else LightFinancialColors

    CompositionLocalProvider(LocalFinancialColors provides financialColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
