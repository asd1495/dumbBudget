package com.dumbbudget.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    DASHBOARD("dashboard", "Inicio", Icons.Default.Dashboard),
    TRANSACTIONS("transactions", "Gastos", Icons.AutoMirrored.Filled.ReceiptLong),
    CARDS("cards", "Tarjetas", Icons.Default.CreditCard),
    ANALYTICS("analytics", "Análisis", Icons.Default.Analytics),
    SETTINGS("settings", "Ajustes", Icons.Default.Settings),
}
