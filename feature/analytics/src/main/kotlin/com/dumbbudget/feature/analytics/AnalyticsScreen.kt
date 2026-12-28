package com.dumbbudget.feature.analytics

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.money.MoneyFormatter
import kotlin.math.roundToInt

@Composable
fun AnalyticsRoute(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AnalyticsScreen(
        uiState = uiState,
        modifier = modifier,
    )
}

@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        AnalyticsUiState.Loading -> {
            AnalyticsShimmerPlaceholder(modifier = modifier)
        }

        is AnalyticsUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = uiState.throwable.message ?: "Error al calcular métricas",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        is AnalyticsUiState.Success -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "net_flow_card") {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Flujo local acumulado",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Ingresos: ${MoneyFormatter.formatCents(uiState.totalIncomeCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = "Gastos: ${MoneyFormatter.formatCents(uiState.totalExpenseCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = "Balance neto: ${MoneyFormatter.formatCents(uiState.netFlowCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }

                item(key = "monthly_evolution_card") {
                    MonthlyEvolutionChartCard(
                        items = uiState.monthlyEvolution,
                    )
                }

                item(key = "category_header") {
                    Text(
                        text = "Gasto por categoría",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (uiState.categoryBreakdown.isEmpty()) {
                    item(key = "category_empty") {
                        Text(
                            text = "Registra gastos para visualizar la distribución por categoría.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(
                        items = uiState.categoryBreakdown,
                        key = { "cat_${it.categoryId}" },
                    ) { categoryItem ->
                        CategorySpendRow(
                            item = categoryItem,
                            currencyCode = uiState.currencyCode,
                        )
                    }
                }

                item(key = "credit_utilization_header") {
                    val overallPct = (uiState.overallCreditUtilization * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Utilización de crédito",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Global: $overallPct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (overallPct >= 80) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                }

                if (uiState.cardUtilizations.isEmpty()) {
                    item(key = "credit_empty") {
                        Text(
                            text = "Agrega tarjetas de crédito para monitorear su utilización aquí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(
                        items = uiState.cardUtilizations,
                        key = { "card_${it.cardId}" },
                    ) { cardItem ->
                        CardUtilizationRow(
                            item = cardItem,
                            currencyCode = uiState.currencyCode,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyEvolutionChartCard(
    items: List<MonthlyFlowItem>,
) {
    val incomeColor = MaterialTheme.colorScheme.tertiary
    val expenseColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxValue = items.maxOfOrNull { maxOf(it.incomeCents, it.expenseCents) }?.coerceAtLeast(1L) ?: 1L

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Evolución mensual (6 meses)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = incomeColor, label = "Ing.")
                    LegendDot(color = expenseColor, label = "Gas.")
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                val count = items.size.coerceAtLeast(1)
                val groupWidth = size.width / count
                val barWidth = (groupWidth * 0.28f).coerceAtMost(28.dp.toPx())
                val gap = 4.dp.toPx()
                val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                items.forEachIndexed { index, month ->
                    val centerX = index * groupWidth + groupWidth / 2f
                    val incomeRatio = (month.incomeCents.toDouble() / maxValue.toDouble()).toFloat()
                    val expenseRatio = (month.expenseCents.toDouble() / maxValue.toDouble()).toFloat()

                    val incomeHeight = (size.height * incomeRatio).coerceAtLeast(
                        if (month.incomeCents > 0L) 6.dp.toPx() else 2.dp.toPx(),
                    )
                    val expenseHeight = (size.height * expenseRatio).coerceAtLeast(
                        if (month.expenseCents > 0L) 6.dp.toPx() else 2.dp.toPx(),
                    )

                    // Background track bars
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(centerX - barWidth - gap / 2f, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(centerX + gap / 2f, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = corner,
                    )

                    // Income bar
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barWidth - gap / 2f, size.height - incomeHeight),
                        size = Size(barWidth, incomeHeight),
                        cornerRadius = corner,
                    )
                    // Expense bar
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + gap / 2f, size.height - expenseHeight),
                        size = Size(barWidth, expenseHeight),
                        cornerRadius = corner,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                items.forEach { month ->
                    Text(
                        text = month.monthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategorySpendRow(
    item: CategorySpendItem,
    currencyCode: String,
) {
    val pct = (item.shareRatio * 100f).roundToInt()
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "${MoneyFormatter.formatCents(item.amountCents, currencyCode)} ($pct%)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            LinearProgressIndicator(
                progress = { item.shareRatio },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun CardUtilizationRow(
    item: CardUtilizationItem,
    currencyCode: String,
) {
    val pct = (item.utilizationRatio * 100f).roundToInt()
    val barColor = if (pct >= 80) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.cardName,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.titleSmall,
                    color = barColor,
                )
            }
            LinearProgressIndicator(
                progress = { item.utilizationRatio },
                modifier = Modifier.fillMaxWidth(),
                color = barColor,
            )
            Text(
                text = "${MoneyFormatter.formatCents(item.currentBalanceCents, currencyCode)} / " +
                    MoneyFormatter.formatCents(item.creditLimitCents, currencyCode),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AnalyticsShimmerPlaceholder(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "analytics_shimmer")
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
                .height(110.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(brush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(brush),
        )
        repeat(2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(brush),
            )
        }
    }
}
