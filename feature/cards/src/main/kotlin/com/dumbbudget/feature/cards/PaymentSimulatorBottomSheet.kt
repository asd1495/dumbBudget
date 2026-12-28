package com.dumbbudget.feature.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dumbbudget.core.ai.NarratedDebtRecommendation
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.JetBrainsMonoFontFamily
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.CardPaymentAllocation
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSimulatorBottomSheet(
    budgetText: String,
    selectedStrategy: DebtStrategyType,
    simulatedPlan: DebtPaymentPlan?,
    currencyCode: String,
    isLocalSlmAvailable: Boolean,
    aiRecommendation: NarratedDebtRecommendation?,
    isGeneratingAiRecommendation: Boolean,
    onBudgetChanged: (String) -> Unit,
    onStrategySelected: (DebtStrategyType) -> Unit,
    onOptimizeWithLocalAiClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val budgetFocusRequester = remember { FocusRequester() }
    var showVerifiedJson by rememberSaveable { mutableStateOf(false) }
    var showRawSlmOutput by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        budgetFocusRequester.requestFocus()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Simulador de pago ($currencyCode)",
                style = MaterialTheme.typography.titleLarge,
            )

            Text(
                text = "Monto disponible este mes",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = budgetText,
                onValueChange = onBudgetChanged,
                textStyle = MaterialTheme.typography.titleLarge.asTabularNumeric(),
                prefix = { Text("$") },
                placeholder = { Text("0.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(budgetFocusRequester),
            )

            Text(
                text = "Estrategia determinística",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    items = DebtStrategyType.entries,
                    key = { it.name },
                ) { strategy ->
                    FilterChip(
                        selected = selectedStrategy == strategy,
                        onClick = { onStrategySelected(strategy) },
                        label = { Text(strategy.displayLabel()) },
                    )
                }
            }

            if (simulatedPlan == null) {
                Text(
                    text = "Ingresa un monto mayor a cero para calcular la distribución óptima en tiempo real.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = simulatedPlan.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Asignado: ${MoneyFormatter.formatCents(simulatedPlan.totalAllocatedCents, currencyCode)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "Sobrante: ${MoneyFormatter.formatCents(simulatedPlan.remainingBudgetCents, currencyCode)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                simulatedPlan.allocations.forEachIndexed { index, allocation ->
                    AllocationRow(
                        allocation = allocation,
                        currencyCode = currencyCode,
                    )
                    if (index < simulatedPlan.allocations.lastIndex) {
                        HorizontalDivider()
                    }
                }

                // Per DESIGN.md Section 3: visible ONLY if user downloaded optional local SLM in Settings.
                if (isLocalSlmAvailable) {
                    FilledTonalButton(
                        onClick = onOptimizeWithLocalAiClick,
                        enabled = !isGeneratingAiRecommendation,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isGeneratingAiRecommendation) {
                                "Analizando localmente..."
                            } else {
                                "Optimizar con IA local"
                            },
                        )
                    }
                }

                aiRecommendation?.let { narrated ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (narrated.usedLocalSlm) {
                                    "Salida del SLM local (guardrails verificados)"
                                } else {
                                    "Explicación determinística (100% local)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = narrated.payload.resumen,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            if (narrated.guardrailNote.isNotBlank()) {
                                Text(
                                    text = narrated.guardrailNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            if (narrated.tokensPerSecond != null && narrated.generateTimeMs != null) {
                                val speedLabel = String.format(
                                    java.util.Locale.US,
                                    "%.1f tok/s · %d ms · %s",
                                    narrated.tokensPerSecond,
                                    narrated.generateTimeMs,
                                    narrated.modelFileName.orEmpty(),
                                )
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = showVerifiedJson,
                                    onClick = { showVerifiedJson = !showVerifiedJson },
                                    label = {
                                        Text(if (showVerifiedJson) "Ocultar JSON" else "JSON verificado")
                                    },
                                )
                                if (!narrated.rawSlmOutput.isNullOrBlank()) {
                                    FilterChip(
                                        selected = showRawSlmOutput,
                                        onClick = { showRawSlmOutput = !showRawSlmOutput },
                                        label = {
                                            Text(if (showRawSlmOutput) "Ocultar raw" else "Salida SLM")
                                        },
                                    )
                                }
                            }
                            if (showVerifiedJson) {
                                Text(
                                    text = narrated.verifiedJson,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            if (showRawSlmOutput && !narrated.rawSlmOutput.isNullOrBlank()) {
                                Text(
                                    text = narrated.rawSlmOutput!!,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationRow(
    allocation: CardPaymentAllocation,
    currencyCode: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = allocation.cardName,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = MoneyFormatter.formatCents(allocation.suggestedAmountCents, currencyCode),
                style = MaterialTheme.typography.titleSmall.asTabularNumeric(),
                color = if (allocation.coversStatementBalance) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        Text(
            text = allocation.reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun DebtStrategyType.displayLabel(): String = when (this) {
    DebtStrategyType.AVALANCHE -> "Avalancha (mayor tasa)"
    DebtStrategyType.SNOWBALL -> "Bola de nieve (menor saldo)"
    DebtStrategyType.DUE_DATE_URGENCY -> "Urgencia por fecha"
}
