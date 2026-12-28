package com.dumbbudget.feature.dashboard

import android.content.res.Configuration
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.date.BillingCycleDates
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TRANSACTION_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM")

@Composable
fun DashboardRoute(
    modifier: Modifier = Modifier,
    onNewExpenseClick: () -> Unit = {},
    onTransferClick: () -> Unit = {},
    onOptimizeDebtsClick: () -> Unit = {},
    onSeeAllTransactionsClick: () -> Unit = {},
    onOpenAnalyticsClick: () -> Unit = {},
    onOpenSettingsClick: () -> Unit = {},
    onOpenCardsClick: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddAccountSheet by rememberSaveable { mutableStateOf(false) }

    DashboardScreen(
        uiState = uiState,
        onAddAccountClick = { showAddAccountSheet = true },
        onNewExpenseClick = onNewExpenseClick,
        onTransferClick = onTransferClick,
        onOptimizeDebtsClick = onOptimizeDebtsClick,
        onSeeAllTransactionsClick = onSeeAllTransactionsClick,
        onOpenAnalyticsClick = onOpenAnalyticsClick,
        onOpenSettingsClick = onOpenSettingsClick,
        onOpenCardsClick = onOpenCardsClick,
        modifier = modifier,
    )

    if (showAddAccountSheet && uiState is DashboardUiState.Success) {
        val currencyCode = (uiState as DashboardUiState.Success).currencyCode
        AddAccountBottomSheet(
            currencyCode = currencyCode,
            onDismiss = { showAddAccountSheet = false },
            onConfirm = { name, type, balanceCents ->
                viewModel.createAccount(
                    name = name,
                    type = type,
                    initialBalanceCents = balanceCents,
                    currencyCode = currencyCode,
                )
                showAddAccountSheet = false
            },
        )
    }
}

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onAddAccountClick: () -> Unit,
    onNewExpenseClick: () -> Unit = {},
    onTransferClick: () -> Unit = {},
    onOptimizeDebtsClick: () -> Unit = {},
    onSeeAllTransactionsClick: () -> Unit = {},
    onOpenAnalyticsClick: () -> Unit = {},
    onOpenSettingsClick: () -> Unit = {},
    onOpenCardsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        DashboardUiState.Loading -> {
            DashboardShimmerPlaceholder(modifier = modifier)
        }

        is DashboardUiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = uiState.throwable.message ?: "Error al cargar el resumen financiero",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }

        is DashboardUiState.Success -> {
            var searchQuery by rememberSaveable { mutableStateOf("") }
            var selectedAccountFilterId by rememberSaveable { mutableStateOf<String?>(null) }
            var showAccountFilterSheet by rememberSaveable { mutableStateOf(false) }

            val activeAccount = uiState.accounts.firstOrNull { it.id == selectedAccountFilterId }
            val heroAmountCents = if (activeAccount != null) {
                activeAccount.balanceCents
            } else {
                uiState.totalBalanceCents - uiState.totalCardDebtCents
            }
            val heroCurrency = activeAccount?.currencyCode ?: uiState.currencyCode
            val accountChipLabel = activeAccount?.name ?: if (uiState.accounts.isEmpty()) {
                "Agregar cuenta"
            } else {
                "Todas las cuentas (${uiState.activeAccountsCount})"
            }

            val visibleTransactions = uiState.recentTransactions.filter { tx ->
                val matchesAccount = activeAccount == null || tx.accountId == activeAccount.id
                val matchesQuery = searchQuery.isBlank() ||
                    tx.note.contains(searchQuery.trim(), ignoreCase = true) ||
                    (uiState.categoriesById[tx.categoryId]?.name?.contains(searchQuery.trim(), ignoreCase = true) == true)
                matchesAccount && matchesQuery
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // 1. Compact Revolut-style Top Bar
                item(key = "revolut_top_bar") {
                    RevolutCompactTopBar(
                        searchQuery = searchQuery,
                        onSearchQueryChanged = { searchQuery = it },
                        onOpenAnalyticsClick = onOpenAnalyticsClick,
                        onOpenSettingsClick = onOpenSettingsClick,
                    )
                }

                // 2. Centered Hero Section (Net Worth + Account FilterChip)
                item(key = "hero_net_worth") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (activeAccount == null) "Balance Neto Total" else "Saldo en ${activeAccount.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = MoneyFormatter.formatCents(
                                cents = heroAmountCents,
                                currencyCode = heroCurrency,
                            ),
                            style = MaterialTheme.typography.displaySmall.asTabularNumeric().copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        if (activeAccount == null && uiState.totalCardDebtCents > 0L) {
                            Text(
                                text = "Disponible ${MoneyFormatter.formatCents(uiState.totalBalanceCents, uiState.currencyCode)} · " +
                                    "Deuda TDC ${MoneyFormatter.formatCents(uiState.totalCardDebtCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        FilterChip(
                            selected = activeAccount != null,
                            onClick = {
                                if (uiState.accounts.isEmpty()) {
                                    onAddAccountClick()
                                } else {
                                    showAccountFilterSheet = true
                                }
                            },
                            shape = CircleShape,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(accountChipLabel) },
                        )
                    }
                }

                // 3. Three 56.dp Circular Quick Actions
                item(key = "quick_actions_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top,
                    ) {
                        RevolutCircularAction(
                            icon = Icons.Default.Add,
                            label = "Nuevo gasto",
                            isPrimary = true,
                            onClick = onNewExpenseClick,
                        )
                        RevolutCircularAction(
                            icon = Icons.Default.SwapHoriz,
                            label = "Transferir",
                            isPrimary = false,
                            onClick = onTransferClick,
                        )
                        RevolutCircularAction(
                            icon = Icons.Default.AutoAwesome,
                            label = "Optimizar\ndeudas",
                            isPrimary = false,
                            onClick = onOptimizeDebtsClick,
                        )
                    }
                }

                // 4. Single 24.dp ElevatedCard grouping recent transactions + centered "Ver todas"
                item(key = "recent_transactions_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Movimientos recientes",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (visibleTransactions.isEmpty()) {
                                    Text(
                                        text = if (searchQuery.isNotBlank()) {
                                            "No hay movimientos que coincidan con \"$searchQuery\"."
                                        } else {
                                            "Aún no hay movimientos registrados. Toca Nuevo gasto para capturar en segundos."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                } else {
                                    visibleTransactions.forEachIndexed { index, transaction ->
                                        RecentTransactionRow(
                                            transaction = transaction,
                                            category = uiState.categoriesById[transaction.categoryId],
                                            currencyCode = uiState.currencyCode,
                                        )
                                        if (index < visibleTransactions.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TextButton(onClick = onSeeAllTransactionsClick) {
                                        Text(
                                            text = "Ver todas",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Horizontal LazyRow of Credit Cards with <= 5 days Error alert badge
                item(key = "credit_cards_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Tarjetas de crédito (${uiState.cards.size})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            TextButton(onClick = onOpenCardsClick) {
                                Text("Gestionar")
                            }
                        }

                        if (uiState.cards.isEmpty()) {
                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenCardsClick),
                                shape = RoundedCornerShape(24.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CreditCard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Agrega tus tarjetas de crédito para ver tu límite y alertas de pago aquí.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(
                                    items = uiState.cards,
                                    key = { "dash_card_${it.id}" },
                                ) { card ->
                                    DashboardCreditCardTile(
                                        card = card,
                                        currencyCode = uiState.currencyCode,
                                        onClick = onOpenCardsClick,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showAccountFilterSheet) {
                AccountFilterModalSheet(
                    accounts = uiState.accounts,
                    selectedAccountId = selectedAccountFilterId,
                    totalBalanceCents = uiState.totalBalanceCents,
                    currencyCode = uiState.currencyCode,
                    onSelectAccount = { id ->
                        selectedAccountFilterId = id
                        showAccountFilterSheet = false
                    },
                    onAddAccountClick = {
                        showAccountFilterSheet = false
                        onAddAccountClick()
                    },
                    onDismiss = { showAccountFilterSheet = false },
                )
            }
        }
    }
}

@Composable
private fun RevolutCompactTopBar(
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onOpenAnalyticsClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Initials avatar on the left
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "DB",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        // Center pill-shaped search bar
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(42.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Buscar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Buscar movimientos...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChanged,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChanged("") },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar búsqueda",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Analytics & Settings shortcuts on the right
        IconButton(onClick = onOpenAnalyticsClick) {
            Icon(
                imageVector = Icons.Default.BarChart,
                contentDescription = "Analíticas",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        IconButton(onClick = onOpenSettingsClick) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Ajustes",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun RevolutCircularAction(
    icon: ImageVector,
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.width(96.dp),
    ) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            colors = if (isPrimary) {
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            },
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun RecentTransactionRow(
    transaction: Transaction,
    category: Category?,
    currencyCode: String,
) {
    val dateLabel = transaction.occurredAt
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(TRANSACTION_DATE_FORMATTER)

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isCardPayment = transaction.type == TransactionType.TRANSFER && transaction.creditCardId != null
    val (prefix, indicatorColor) = when {
        transaction.type == TransactionType.INCOME ->
            "+" to if (isDark) Color(0xFF66BB6A) else Color(0xFF1B7A43)
        transaction.type == TransactionType.EXPENSE ->
            "-" to if (isDark) Color(0xFFEF5350) else Color(0xFFD32F2F)
        isCardPayment ->
            "" to if (isDark) Color(0xFF64B5F6) else Color(0xFF1565C0)
        else ->
            "" to if (isDark) Color(0xFF90A4AE) else Color(0xFF546E7A)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(indicatorColor),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = transaction.note.ifBlank { category?.name ?: "Movimiento" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    if (isCardPayment) "Pago TDC" else category?.name,
                    dateLabel,
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "$prefix${MoneyFormatter.formatCents(transaction.amountCents, currencyCode)}",
            style = MaterialTheme.typography.titleSmall.asTabularNumeric().copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = indicatorColor,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun DashboardCreditCardTile(
    card: CreditCard,
    currencyCode: String,
    onClick: () -> Unit,
) {
    val daysToDue = BillingCycleDates.daysUntil(card.paymentDueDay)
    val isDueSoon = BillingCycleDates.isPaymentDueSoon(card.paymentDueDay)
    val isHighUtilization = card.utilizationRatio >= 0.80f

    ElevatedCard(
        modifier = Modifier
            .width(248.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isDueSoon) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Pago ${daysToDue}d",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Pago ${daysToDue}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = MoneyFormatter.formatCents(card.currentBalanceCents, currencyCode),
                    style = MaterialTheme.typography.titleLarge.asTabularNumeric().copy(
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = "Límite: ${MoneyFormatter.formatCents(card.creditLimitCents, currencyCode)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { card.utilizationRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = if (isHighUtilization) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountFilterModalSheet(
    accounts: List<Account>,
    selectedAccountId: String?,
    totalBalanceCents: Long,
    currencyCode: String,
    onSelectAccount: (String?) -> Unit,
    onAddAccountClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Filtrar por cuenta",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                item(key = "filter_all_accounts") {
                    ListItem(
                        headlineContent = { Text("Todas las cuentas (Neto)") },
                        supportingContent = {
                            Text(
                                text = MoneyFormatter.formatCents(totalBalanceCents, currencyCode),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                        },
                        trailingContent = {
                            if (selectedAccountId == null) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable { onSelectAccount(null) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                items(
                    items = accounts,
                    key = { "filter_acc_${it.id}" },
                ) { account ->
                    ListItem(
                        headlineContent = { Text(account.name) },
                        supportingContent = {
                            Text(
                                text = "${account.type.displayLabel()} · ${MoneyFormatter.formatCents(account.balanceCents, account.currencyCode)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                        },
                        trailingContent = {
                            if (selectedAccountId == account.id) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionada",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable { onSelectAccount(account.id) },
                    )
                }

                item(key = "filter_add_account") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Button(
                            onClick = onAddAccountClick,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nueva cuenta")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAccountBottomSheet(
    currencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: AccountType, initialBalanceCents: Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(AccountType.CHECKING) }
    var balanceText by rememberSaveable { mutableStateOf("") }

    val parsedBalance = if (balanceText.isBlank()) {
        0L
    } else {
        MoneyFormatter.parseAmountToCents(balanceText, allowZero = true)
    }
    val canSave = name.isNotBlank() && parsedBalance != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Nueva cuenta ($currencyCode)",
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre de la cuenta") },
                placeholder = { Text("Ej. Efectivo, Nómina BBVA") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    items = AccountType.entries,
                    key = { it.name },
                ) { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        shape = CircleShape,
                        label = { Text(type.displayLabel()) },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Saldo inicial",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    textStyle = MaterialTheme.typography.titleMedium.asTabularNumeric(),
                    prefix = { Text("$") },
                    placeholder = { Text("0.00") },
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = balanceText.isNotBlank() && parsedBalance == null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(
                onClick = {
                    val cents = parsedBalance ?: return@Button
                    onConfirm(name, selectedType, cents)
                },
                enabled = canSave,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text("Guardar cuenta")
            }
        }
    }
}

@Composable
private fun DashboardShimmerPlaceholder(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dashboard_shimmer")
    val translateX by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_offset",
    )
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface
    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateX - 300f, 0f),
        end = Offset(translateX, 300f),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(CircleShape)
                .background(brush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush),
        )
    }
}

private fun AccountType.displayLabel(): String = when (this) {
    AccountType.CASH -> "Efectivo"
    AccountType.CHECKING -> "Débito"
    AccountType.SAVINGS -> "Ahorro"
    AccountType.INVESTMENT -> "Inversión"
}

private fun sampleDashboardPreviewState(): DashboardUiState.Success {
    val food = Category("cat-1", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
    val salary = Category("cat-2", "Salario", CategoryType.INCOME, "payments", true)
    val cardPay = Category("cat-3", "Pago de tarjeta", CategoryType.TRANSFER, "credit_card", true)
    return DashboardUiState.Success(
        accounts = listOf(
            Account("acc-1", "Débito BBVA", AccountType.CHECKING, 1_850_000L, "MXN"),
            Account("acc-2", "Efectivo", AccountType.CASH, 240_000L, "MXN"),
        ),
        cards = listOf(
            CreditCard("c-1", "Nu Crédito", 2_000_000L, 480_000L, 480_000L, 48_000L, 12, 2, 5900),
            CreditCard("c-2", "Banamex Oro", 3_500_000L, 1_120_000L, 900_000L, 90_000L, 18, 8, 6200),
        ),
        totalBalanceCents = 2_090_000L,
        totalCardDebtCents = 1_600_000L,
        activeAccountsCount = 2,
        activeCardsCount = 2,
        recentTransactions = listOf(
            Transaction("t-1", "acc-1", food.id, 18_500L, TransactionType.EXPENSE, "Café y pan", Instant.now()),
            Transaction("t-2", "acc-1", salary.id, 1_500_000L, TransactionType.INCOME, "Quincena", Instant.now()),
            Transaction("t-3", "acc-1", cardPay.id, 300_000L, TransactionType.TRANSFER, "Abono Nu", Instant.now(), "c-1"),
        ),
        categoriesById = listOf(food, salary, cardPay).associateBy { it.id },
        currencyCode = "MXN",
    )
}

@Preview(name = "Dashboard Light", showBackground = true)
@Composable
private fun DashboardScreenLightPreview() {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF005AC1),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8E2FF),
            secondaryContainer = Color(0xFFD8E2FF),
            background = Color(0xFFF8F9FF),
            surface = Color(0xFFF8F9FF),
            surfaceContainer = Color(0xFFECEEF4),
            surfaceContainerLow = Color(0xFFECEEF4),
            outlineVariant = Color(0xFFC4C6D0),
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            DashboardScreen(
                uiState = sampleDashboardPreviewState(),
                onAddAccountClick = {},
            )
        }
    }
}

@Preview(name = "Dashboard Dark AMOLED", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DashboardScreenAmoledPreview() {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFADC6FF),
            onPrimary = Color(0xFF002E69),
            primaryContainer = Color(0xFF004494),
            secondaryContainer = Color(0xFF232A3B),
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color(0xFF121417),
            surfaceContainerLow = Color(0xFF121417),
            outlineVariant = Color(0xFF2C2F36),
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            DashboardScreen(
                uiState = sampleDashboardPreviewState(),
                onAddAccountClick = {},
            )
        }
    }
}
