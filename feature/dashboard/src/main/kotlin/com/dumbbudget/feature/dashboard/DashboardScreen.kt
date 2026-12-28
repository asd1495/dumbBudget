package com.dumbbudget.feature.dashboard

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TRANSACTION_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM")

@Composable
fun DashboardRoute(
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddAccountSheet by rememberSaveable { mutableStateOf(false) }

    DashboardScreen(
        uiState = uiState,
        onAddAccountClick = { showAddAccountSheet = true },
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
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        DashboardUiState.Loading -> {
            DashboardShimmerPlaceholder(modifier = modifier)
        }

        is DashboardUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize().padding(16.dp),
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
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "balance_summary") {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Balance disponible",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                            Text(
                                text = MoneyFormatter.formatCents(
                                    cents = uiState.totalBalanceCents,
                                    currencyCode = uiState.currencyCode,
                                ),
                                style = MaterialTheme.typography.headlineMedium.asTabularNumeric(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            val isDarkHero = MaterialTheme.colorScheme.background.luminance() < 0.5f
                            Text(
                                text = "Deuda en tarjetas (${uiState.activeCardsCount}): " +
                                    MoneyFormatter.formatCents(
                                        cents = uiState.totalCardDebtCents,
                                        currencyCode = uiState.currencyCode,
                                    ),
                                style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
                                color = if (uiState.totalCardDebtCents > 0L) {
                                    if (isDarkHero) Color(0xFFFFB4AB) else MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                },
                            )
                        }
                    }
                }

                item(key = "accounts_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Cuentas (${uiState.activeAccountsCount})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = onAddAccountClick) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nueva cuenta")
                        }
                    }
                }

                item(key = "accounts_row") {
                    if (uiState.accounts.isEmpty()) {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Agrega tu primera cuenta (Efectivo, Débito o Ahorro) para empezar a registrar gastos.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(onClick = onAddAccountClick) {
                                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Crear primera cuenta")
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = uiState.accounts,
                                key = { it.id },
                            ) { account ->
                                AccountSummaryCard(account = account)
                            }
                        }
                    }
                }

                item(key = "recent_header") {
                    Text(
                        text = "Movimientos recientes",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                if (uiState.recentTransactions.isEmpty()) {
                    item(key = "empty_recent") {
                        Text(
                            text = "Aún no hay movimientos registrados. Toca el botón + para capturar tu primer gasto en segundos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(
                        items = uiState.recentTransactions,
                        key = { it.id },
                    ) { transaction ->
                        RecentTransactionItem(
                            transaction = transaction,
                            category = uiState.categoriesById[transaction.categoryId],
                            currencyCode = uiState.currencyCode,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSummaryCard(
    account: Account,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier = modifier.width(172.dp)) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = account.type.displayLabel(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = account.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
            )
            Text(
                text = MoneyFormatter.formatCents(
                    cents = account.balanceCents,
                    currencyCode = account.currencyCode,
                ),
                style = MaterialTheme.typography.titleMedium.asTabularNumeric(),
            )
        }
    }
}

@Composable
private fun RecentTransactionItem(
    transaction: Transaction,
    category: Category?,
    currencyCode: String,
    modifier: Modifier = Modifier,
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

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(40.dp)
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
                )
                Text(
                    text = listOfNotNull(
                        if (isCardPayment) "Pago TDC" else category?.name,
                        dateLabel,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "$prefix${MoneyFormatter.formatCents(transaction.amountCents, currencyCode)}",
                style = MaterialTheme.typography.titleSmall.asTabularNumeric(),
                color = indicatorColor,
            )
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        label = { Text(type.displayLabel()) },
                    )
                }
            }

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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = balanceText.isNotBlank() && parsedBalance == null,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    val cents = parsedBalance ?: return@Button
                    onConfirm(name, selectedType, cents)
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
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
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(brush),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(brush),
                )
            }
        }
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(brush),
            )
        }
    }
}

private fun AccountType.displayLabel(): String = when (this) {
    AccountType.CASH -> "Efectivo"
    AccountType.CHECKING -> "Débito"
    AccountType.SAVINGS -> "Ahorro"
    AccountType.INVESTMENT -> "Inversión"
}
