package com.dumbbudget.feature.cards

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
    var showEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<CreditCard?>(null) }
    var showSimulatorSheet by rememberSaveable { mutableStateOf(false) }

    CardsScreen(
        uiState = uiState,
        onAddCardClick = {
            editingCard = null
            showEditorSheet = true
        },
        onEditCardClick = { card ->
            editingCard = card
            showEditorSheet = true
        },
        onArchiveCardClick = viewModel::archiveCard,
        onOpenSimulatorClick = { showSimulatorSheet = true },
        modifier = modifier,
    )

    val successState = uiState as? CardsUiState.Success ?: return

    if (showEditorSheet) {
        CreditCardEditorBottomSheet(
            editingCard = editingCard,
            currencyCode = successState.currencyCode,
            onDismiss = {
                showEditorSheet = false
                editingCard = null
            },
            onSave = { id, name, limit, current, statement, minimum, cutoff, due, rateBps ->
                viewModel.saveCard(
                    existingCardId = id,
                    name = name,
                    creditLimitCents = limit,
                    currentBalanceCents = current,
                    statementBalanceCents = statement,
                    minimumPaymentCents = minimum,
                    cutoffDay = cutoff,
                    paymentDueDay = due,
                    annualInterestRateBps = rateBps,
                )
                showEditorSheet = false
                editingCard = null
            },
        )
    }

    if (showSimulatorSheet) {
        PaymentSimulatorBottomSheet(
            budgetText = successState.simulationBudgetText,
            selectedStrategy = successState.selectedStrategy,
            simulatedPlan = successState.simulatedPlan,
            currencyCode = successState.currencyCode,
            isLocalSlmAvailable = successState.isLocalSlmAvailable,
            aiRecommendation = successState.aiRecommendation,
            isGeneratingAiRecommendation = successState.isGeneratingAiRecommendation,
            onBudgetChanged = viewModel::onSimulationBudgetChanged,
            onStrategySelected = viewModel::onStrategySelected,
            onOptimizeWithLocalAiClick = viewModel::optimizeWithLocalAi,
            onDismiss = {
                showSimulatorSheet = false
            },
        )
    }
}

@Composable
fun CardsScreen(
    uiState: CardsUiState,
    onAddCardClick: () -> Unit,
    onEditCardClick: (CreditCard) -> Unit,
    onArchiveCardClick: (String) -> Unit,
    onOpenSimulatorClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        CardsUiState.Loading -> {
            CardsShimmerPlaceholder(modifier = modifier)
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
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Sin tarjetas registradas",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Agrega tus tarjetas de crédito para controlar fechas de corte, límite de pago y simular estrategias de pago sin intereses.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(onClick = onAddCardClick) {
                                    Icon(Icons.Default.CreditCard, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Agregar primera tarjeta")
                                }
                            }
                        }
                    }
                } else {
                    item(key = "cards_overview") {
                        val overallRatio = if (uiState.totalLimitCents <= 0L) {
                            0f
                        } else {
                            (uiState.totalDebtCents.toDouble() / uiState.totalLimitCents.toDouble())
                                .toFloat()
                                .coerceIn(0f, 1f)
                        }
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Deuda total en tarjetas",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = MoneyFormatter.formatCents(uiState.totalDebtCents, uiState.currencyCode),
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Text(
                                    text = "Total a pagar sin intereses: " +
                                        MoneyFormatter.formatCents(uiState.totalStatementCents, uiState.currencyCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                LinearProgressIndicator(
                                    progress = { overallRatio },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = if (overallRatio >= HIGH_UTILIZATION_THRESHOLD) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                                Text(
                                    text = "Límite combinado: ${MoneyFormatter.formatCents(uiState.totalLimitCents, uiState.currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item(key = "cards_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onOpenSimulatorClick,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Calculate, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Simular pago")
                            }
                            OutlinedButton(
                                onClick = onAddCardClick,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Nueva tarjeta")
                            }
                        }
                    }

                    items(
                        items = uiState.cards,
                        key = { it.id },
                    ) { card ->
                        CreditCardSummaryItem(
                            card = card,
                            currencyCode = uiState.currencyCode,
                            onEditClick = { onEditCardClick(card) },
                            onArchiveClick = { onArchiveCardClick(card.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditCardSummaryItem(
    card: CreditCard,
    currencyCode: String,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val daysToCutoff = BillingCycleDates.daysUntil(card.cutoffDay)
    val daysToDue = BillingCycleDates.daysUntil(card.paymentDueDay)
    val isDueSoon = daysToDue <= BillingCycleDates.DUE_SOON_THRESHOLD_DAYS
    val isHighUtilization = card.utilizationRatio >= HIGH_UTILIZATION_THRESHOLD

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Tasa anual: ${MoneyFormatter.formatInterestRateBps(card.annualInterestRateBps)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(onClick = onEditClick) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar tarjeta",
                        )
                    }
                    IconButton(onClick = onArchiveClick) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Archivar tarjeta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { card.utilizationRatio },
                modifier = Modifier.fillMaxWidth(),
                color = if (isHighUtilization) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )

            Text(
                text = "Saldo: ${MoneyFormatter.formatCents(card.currentBalanceCents, currencyCode)} / " +
                    MoneyFormatter.formatCents(card.creditLimitCents, currencyCode),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Pago sin intereses: ${MoneyFormatter.formatCents(card.statementBalanceCents, currencyCode)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Pago mínimo: ${MoneyFormatter.formatCents(card.minimumPaymentCents, currencyCode)}",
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

@Composable
private fun CardsShimmerPlaceholder(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "cards_shimmer")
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
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(brush),
        )
        repeat(2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(brush),
            )
        }
    }
}

private const val HIGH_UTILIZATION_THRESHOLD = 0.80f
