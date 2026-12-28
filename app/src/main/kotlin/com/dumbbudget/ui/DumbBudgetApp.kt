package com.dumbbudget.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dumbbudget.core.model.TransactionType
import com.dumbbudget.feature.analytics.AnalyticsRoute
import com.dumbbudget.feature.cards.CardsRoute
import com.dumbbudget.feature.dashboard.DashboardRoute
import com.dumbbudget.feature.settings.SettingsRoute
import com.dumbbudget.feature.transactions.QuickTransactionSheetHost
import com.dumbbudget.feature.transactions.TransactionsRoute
import com.dumbbudget.ui.navigation.TopLevelDestination

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DumbBudgetApp(
    windowSizeClass: WindowSizeClass,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val activeTopLevel = TopLevelDestination.entries.firstOrNull { destination ->
        currentDestination?.hierarchy?.any { it.route == destination.route } == true
    } ?: TopLevelDestination.DASHBOARD

    var isQuickCaptureOpen by rememberSaveable { mutableStateOf(false) }
    var activeTransactionsFilter by rememberSaveable { mutableStateOf<TransactionType?>(null) }

    val useNavigationRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val showQuickCaptureFab = activeTopLevel == TopLevelDestination.DASHBOARD ||
        activeTopLevel == TopLevelDestination.TRANSACTIONS

    val navigateToTopLevel: (TopLevelDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Row(modifier = modifier.fillMaxSize()) {
        if (useNavigationRail) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                header = {
                    if (showQuickCaptureFab) {
                        FloatingActionButton(
                            onClick = { isQuickCaptureOpen = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Registrar movimiento",
                            )
                        }
                    }
                },
            ) {
                TopLevelDestination.entries.forEach { destination ->
                    NavigationRailItem(
                        selected = activeTopLevel == destination,
                        onClick = { navigateToTopLevel(destination) },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                            )
                        },
                        label = { Text(text = destination.label) },
                    )
                }
            }
        }

        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(text = activeTopLevel.label) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            floatingActionButton = {
                if (!useNavigationRail && showQuickCaptureFab) {
                    FloatingActionButton(
                        onClick = { isQuickCaptureOpen = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Registrar movimiento",
                        )
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = activeTopLevel == destination,
                                onClick = { navigateToTopLevel(destination) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.label,
                                    )
                                },
                                label = { Text(text = destination.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = TopLevelDestination.DASHBOARD.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(TopLevelDestination.DASHBOARD.route) {
                    DashboardRoute()
                }
                composable(TopLevelDestination.TRANSACTIONS.route) {
                    TransactionsRoute(
                        onFilterChanged = { activeTransactionsFilter = it },
                    )
                }
                composable(TopLevelDestination.CARDS.route) {
                    CardsRoute()
                }
                composable(TopLevelDestination.ANALYTICS.route) {
                    AnalyticsRoute()
                }
                composable(TopLevelDestination.SETTINGS.route) {
                    SettingsRoute()
                }
            }
        }
    }

    QuickTransactionSheetHost(
        isOpen = isQuickCaptureOpen,
        preferredType = if (activeTopLevel == TopLevelDestination.TRANSACTIONS) {
            activeTransactionsFilter
        } else {
            null
        },
        onDismiss = { isQuickCaptureOpen = false },
    )
}
