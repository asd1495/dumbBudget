package com.dumbbudget.feature.transactions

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM · HH:mm")

@Composable
fun TransactionsRoute(
    modifier: Modifier = Modifier,
    onFilterChanged: (TransactionType?) -> Unit = {},
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TransactionsScreen(
        uiState = uiState,
        onFilterSelected = { filter ->
            viewModel.onFilterSelected(filter)
            onFilterChanged(filter)
        },
        onCategorySelected = viewModel::applySuggestedCategory,
        onDeleteTransaction = viewModel::deleteTransaction,
        modifier = modifier,
    )
}

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onFilterSelected: (TransactionType?) -> Unit,
    onCategorySelected: (Category) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        TransactionsUiState.Loading -> {
            TransactionsShimmerPlaceholder(modifier = modifier)
        }

        is TransactionsUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = uiState.throwable.message ?: "Error al cargar movimientos",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        is TransactionsUiState.Success -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "transaction_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "filter_all") {
                            FilterChip(
                                selected = uiState.activeFilter == null,
                                onClick = { onFilterSelected(null) },
                                label = { Text("Todos") },
                            )
                        }
                        items(
                            items = TransactionType.entries,
                            key = { "filter_${it.name}" },
                        ) { type ->
                            FilterChip(
                                selected = uiState.activeFilter == type,
                                onClick = { onFilterSelected(type) },
                                label = { Text(type.filterLabel()) },
                            )
                        }
                    }
                }

                uiState.suggestedCategory?.let { category ->
                    item(key = "ai_category_suggestion") {
                        AssistChip(
                            onClick = { onCategorySelected(category) },
                            label = { Text("Sugerencia: ${category.name}") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                        )
                    }
                }

                if (uiState.transactions.isEmpty()) {
                    item(key = "transactions_empty") {
                        Text(
                            text = "Sin transacciones registradas todavía. Usa el botón + para capturar un gasto en menos de 3 clics.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(
                        items = uiState.transactions,
                        key = { it.id },
                    ) { transaction ->
                        TransactionListCard(
                            transaction = transaction,
                            category = uiState.categoriesById[transaction.categoryId],
                            account = uiState.accountsById[transaction.accountId],
                            currencyCode = uiState.currencyCode,
                            onDeleteClick = { onDeleteTransaction(transaction.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionListCard(
    transaction: Transaction,
    category: Category?,
    account: Account?,
    currencyCode: String,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateLabel = transaction.occurredAt
        .atZone(ZoneId.systemDefault())
        .format(DATE_FORMATTER)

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
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(indicatorColor),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = transaction.note.ifBlank { category?.name ?: "Transacción" },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = listOfNotNull(
                        if (isCardPayment) "Pago TDC" else category?.name,
                        account?.name,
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
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Eliminar movimiento",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TransactionsShimmerPlaceholder(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "transactions_shimmer")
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(brush),
        )
        repeat(5) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(brush),
            )
        }
    }
}

private fun TransactionType.filterLabel(): String = when (this) {
    TransactionType.EXPENSE -> "Gastos"
    TransactionType.INCOME -> "Ingresos"
    TransactionType.TRANSFER -> "Transferencias"
}
