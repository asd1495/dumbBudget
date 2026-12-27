package com.dumbbudget.feature.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.date.BillingCycleDates
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.model.CreditCard

@Composable
fun CardsRoute(
    modifier: Modifier = Modifier,
    viewModel: CardsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CardsScreen(
        uiState = uiState,
        modifier = modifier,
    )
}

@Composable
fun CardsScreen(
    uiState: CardsUiState,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        CardsUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is CardsUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = uiState.throwable.message ?: "Error al cargar tarjetas",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        is CardsUiState.Success -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.cards.isEmpty()) {
                    item(key = "cards_empty") {
                        Text(
                            text = "No tienes tarjetas registradas todavía.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(
                        items = uiState.cards,
                        key = { it.id },
                    ) { card ->
                        CreditCardSummaryItem(card = card)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditCardSummaryItem(
    card: CreditCard,
    modifier: Modifier = Modifier,
) {
    val daysToCutoff = BillingCycleDates.daysUntil(card.cutoffDay)
    val daysToDue = BillingCycleDates.daysUntil(card.paymentDueDay)
    val isDueSoon = daysToDue <= BillingCycleDates.DUE_SOON_THRESHOLD_DAYS

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = card.name,
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(
                progress = { card.utilizationRatio },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Pago sin intereses: ${MoneyFormatter.formatCents(card.statementBalanceCents)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Pago mínimo: ${MoneyFormatter.formatCents(card.minimumPaymentCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = { Text("Corte en $daysToCutoff d") },
                )
                AssistChip(
                    onClick = {},
                    label = { Text("Pago en $daysToDue d") },
                    colors = if (isDueSoon) {
                        AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            labelColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else {
                        AssistChipDefaults.assistChipColors()
                    },
                )
            }
        }
    }
}
