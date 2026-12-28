package com.dumbbudget.core.common.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.dumbbudget.core.common.R

/**
 * Bundled offline Plus Jakarta Sans font family for display, headline, title, and body UI text.
 */
val PlusJakartaSansFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.plus_jakarta_sans_regular, weight = FontWeight.Normal),
    Font(resId = R.font.plus_jakarta_sans_medium, weight = FontWeight.Medium),
    Font(resId = R.font.plus_jakarta_sans_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.plus_jakarta_sans_bold, weight = FontWeight.Bold),
)

/**
 * Bundled offline JetBrains Mono font family for monetary amounts, card balances,
 * billing/cutoff badges, and installment breakdowns.
 */
val JetBrainsMonoFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.jetbrains_mono_regular, weight = FontWeight.Normal),
    Font(resId = R.font.jetbrains_mono_medium, weight = FontWeight.Medium),
    Font(resId = R.font.jetbrains_mono_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.jetbrains_mono_bold, weight = FontWeight.Bold),
)

/**
 * Applies JetBrains Mono with tabular numerals (`tnum`) so aligned monetary balances,
 * card limits, cutoff dates, and installment columns never jitter horizontally.
 */
fun TextStyle.asTabularNumeric(): TextStyle = copy(
    fontFamily = JetBrainsMonoFontFamily,
    fontFeatureSettings = "tnum",
)
