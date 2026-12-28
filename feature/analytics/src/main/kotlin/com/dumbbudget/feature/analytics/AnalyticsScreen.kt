package com.dumbbudget.feature.analytics

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnalyticsRoute(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCustomRangeDialog by rememberSaveable { mutableStateOf(false) }

    AnalyticsScreen(
        uiState = uiState,
        onTimeRangeSelected = viewModel::onTimeRangeSelected,
        onOpenCustomRangePicker = { showCustomRangeDialog = true },
        onGenerateAiInsightClick = viewModel::generateLocalAiInsight,
        modifier = modifier,
    )

    if (showCustomRangeDialog) {
        CustomDateRangePickerDialog(
            onDismiss = { showCustomRangeDialog = false },
            onConfirm = { startDate, endDate ->
                viewModel.onCustomRangeSelected(startDate, endDate)
                showCustomRangeDialog = false
            },
        )
    }
}

@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    onTimeRangeSelected: (AnalyticsTimeRange) -> Unit,
    onOpenCustomRangePicker: () -> Unit,
    onGenerateAiInsightClick: () -> Unit,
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
                item(key = "time_range_selector") {
                    TimeRangeSelectorBar(
                        selectedRange = uiState.selectedRange,
                        rangeSubtitle = uiState.rangeSubtitle,
                        onTimeRangeSelected = onTimeRangeSelected,
                        onOpenCustomRangePicker = onOpenCustomRangePicker,
                    )
                }

                item(key = "net_flow_card") {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Flujo del periodo",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Ingresos: ${MoneyFormatter.formatCents(uiState.totalIncomeCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.bodyLarge.asTabularNumeric(),
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = "Gastos: ${MoneyFormatter.formatCents(uiState.totalExpenseCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.bodyLarge.asTabularNumeric(),
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = "Balance neto: ${MoneyFormatter.formatCents(uiState.netFlowCents, uiState.currencyCode)}",
                                style = MaterialTheme.typography.titleSmall.asTabularNumeric(),
                                color = if (uiState.netFlowCents >= 0L) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                        }
                    }
                }

                item(key = "combo_chart_card") {
                    ComboTrendChartCard(
                        items = uiState.comboSeries,
                        currencyCode = uiState.currencyCode,
                    )
                }

                if (uiState.isLocalSlmAvailable) {
                    item(key = "local_slm_insight_card") {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Resumen con IA local (SLM)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }

                                FilledTonalButton(
                                    onClick = onGenerateAiInsightClick,
                                    enabled = !uiState.isGeneratingAiInsight,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        if (uiState.isGeneratingAiInsight) {
                                            "Generando análisis en tu dispositivo..."
                                        } else {
                                            "Analizar periodo con IA local"
                                        },
                                    )
                                }

                                uiState.aiInsight?.let { insight ->
                                    Text(
                                        text = insight.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = insight.guardrailNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                    )
                                    if (insight.tokensPerSecond != null && insight.generateTimeMs != null) {
                                        Text(
                                            text = String.format(
                                                java.util.Locale.US,
                                                "%.1f tok/s · %d ms · %s",
                                                insight.tokensPerSecond,
                                                insight.generateTimeMs,
                                                insight.modelFileName.orEmpty(),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                        )
                                    }
                                }
                            }
                        }
                    }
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
                            text = "No hay gastos registrados en este rango de fechas.",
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
private fun TimeRangeSelectorBar(
    selectedRange: AnalyticsTimeRange,
    rangeSubtitle: String,
    onTimeRangeSelected: (AnalyticsTimeRange) -> Unit,
    onOpenCustomRangePicker: () -> Unit,
) {
    var showRangePickerModal by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Rango de tiempo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showRangePickerModal = true },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedRange.displayLabel(),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = rangeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Seleccionar rango de tiempo",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showRangePickerModal) {
        TimeRangePickerModal(
            selectedRange = selectedRange,
            onPresetSelected = { range ->
                onTimeRangeSelected(range)
                showRangePickerModal = false
            },
            onCustomSelected = {
                showRangePickerModal = false
                onOpenCustomRangePicker()
            },
            onDismiss = { showRangePickerModal = false },
        )
    }
}

private data class TimeRangeOption(
    val key: String,
    val title: String,
    val subtitle: String,
    val range: AnalyticsTimeRange,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeRangePickerModal(
    selectedRange: AnalyticsTimeRange,
    onPresetSelected: (AnalyticsTimeRange) -> Unit,
    onCustomSelected: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presetOptions = listOf(
        TimeRangeOption(
            key = "this_month",
            title = "Este mes",
            subtitle = "Del día 1 del mes actual hasta hoy",
            range = AnalyticsTimeRange.ThisMonth,
        ),
        TimeRangeOption(
            key = "one_week",
            title = "1 semana",
            subtitle = "Últimos 7 días",
            range = AnalyticsTimeRange.OneWeek,
        ),
        TimeRangeOption(
            key = "three_months",
            title = "3 meses",
            subtitle = "Últimos 3 meses",
            range = AnalyticsTimeRange.ThreeMonths,
        ),
        TimeRangeOption(
            key = "six_months",
            title = "6 meses",
            subtitle = "Últimos 6 meses",
            range = AnalyticsTimeRange.SixMonths,
        ),
        TimeRangeOption(
            key = "one_year",
            title = "1 año",
            subtitle = "Últimos 12 meses",
            range = AnalyticsTimeRange.OneYear,
        ),
    )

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
                text = "Seleccionar periodo",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            ) {
                items(
                    items = presetOptions,
                    key = { "range_opt_${it.key}" },
                ) { option ->
                    val isSelected = selectedRange == option.range
                    ListItem(
                        headlineContent = { Text(option.title) },
                        supportingContent = { Text(option.subtitle) },
                        leadingContent = {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        },
                        trailingContent = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable { onPresetSelected(option.range) },
                    )
                }

                item(key = "range_opt_custom") {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    val isCustomSelected = selectedRange is AnalyticsTimeRange.Custom
                    ListItem(
                        headlineContent = { Text("Personalizado") },
                        supportingContent = { Text("Elegir fecha de inicio y fin") },
                        leadingContent = {
                            Icon(Icons.Default.DateRange, contentDescription = null)
                        },
                        trailingContent = {
                            if (isCustomSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable(onClick = onCustomSelected),
                    )
                }
            }
        }
    }
}

private fun AnalyticsTimeRange.displayLabel(): String = when (this) {
    AnalyticsTimeRange.ThisMonth -> "Este mes"
    AnalyticsTimeRange.OneWeek -> "1 semana"
    AnalyticsTimeRange.ThreeMonths -> "3 meses"
    AnalyticsTimeRange.SixMonths -> "6 meses"
    AnalyticsTimeRange.OneYear -> "1 año"
    is AnalyticsTimeRange.Custom -> "Personalizado"
}

/**
 * Material 3 Combo Chart:
 * - Grouped vertical bars for Income (tertiary) and Expense (error)
 * - Overlaid Net Trend polyline + circular data nodes (primary)
 * - Reference zero baseline when negative net values are present
 */
@Composable
private fun ComboTrendChartCard(
    items: List<ComboChartPoint>,
    currencyCode: String,
) {
    val incomeColor = MaterialTheme.colorScheme.tertiary
    val expenseColor = MaterialTheme.colorScheme.error
    val trendLineColor = MaterialTheme.colorScheme.primary
    val nodeInnerColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val maxBarCents = items.maxOfOrNull { maxOf(it.incomeCents, it.expenseCents) } ?: 0L
    val minNetCents = items.minOfOrNull { it.netCents }?.coerceAtMost(0L) ?: 0L
    val maxNetCents = items.maxOfOrNull { it.netCents }?.coerceAtLeast(0L) ?: 0L
    val topScaleCents = maxOf(maxBarCents, maxNetCents, 100L)
    val bottomScaleCents = minNetCents // <= 0L
    val totalSpanCents = (topScaleCents - bottomScaleCents).coerceAtLeast(1L)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Combo: Ingresos, Gastos y Tendencia",
                style = MaterialTheme.typography.titleMedium,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(color = incomeColor, label = "Ingresos")
                LegendDot(color = expenseColor, label = "Gastos")
                LegendDot(color = trendLineColor, label = "Tendencia neta")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Máx: ${MoneyFormatter.formatCents(topScaleCents, currencyCode)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (bottomScaleCents < 0L) {
                    Text(
                        text = "Mín neto: ${MoneyFormatter.formatCents(bottomScaleCents, currencyCode)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
            ) {
                if (items.isEmpty()) return@Canvas

                val verticalPadding = 10.dp.toPx()
                val drawableHeight = (size.height - verticalPadding * 2f).coerceAtLeast(1f)
                val zeroY = verticalPadding + drawableHeight * (topScaleCents.toDouble() / totalSpanCents.toDouble()).toFloat()

                // Horizontal top & zero reference lines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, verticalPadding),
                    end = Offset(size.width, verticalPadding),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect,
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.25.dp.toPx(),
                )

                val count = items.size
                val groupWidth = size.width / count
                val barWidth = (groupWidth * 0.28f).coerceIn(4.dp.toPx(), 24.dp.toPx())
                val gap = (groupWidth * 0.06f).coerceIn(2.dp.toPx(), 5.dp.toPx())
                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                val trendPoints = mutableListOf<Offset>()

                items.forEachIndexed { index, point ->
                    val centerX = index * groupWidth + groupWidth / 2f

                    val incomeH = (drawableHeight * (point.incomeCents.toDouble() / totalSpanCents.toDouble())).toFloat()
                    val expenseH = (drawableHeight * (point.expenseCents.toDouble() / totalSpanCents.toDouble())).toFloat()

                    if (point.incomeCents > 0L) {
                        val h = incomeH.coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            color = incomeColor.copy(alpha = 0.82f),
                            topLeft = Offset(centerX - barWidth - gap / 2f, zeroY - h),
                            size = Size(barWidth, h),
                            cornerRadius = corner,
                        )
                    }
                    if (point.expenseCents > 0L) {
                        val h = expenseH.coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            color = expenseColor.copy(alpha = 0.82f),
                            topLeft = Offset(centerX + gap / 2f, zeroY - h),
                            size = Size(barWidth, h),
                            cornerRadius = corner,
                        )
                    }

                    val netOffsetY = (drawableHeight * (abs(point.netCents).toDouble() / totalSpanCents.toDouble())).toFloat()
                    val pointY = if (point.netCents >= 0L) zeroY - netOffsetY else zeroY + netOffsetY
                    trendPoints.add(Offset(centerX, pointY.coerceIn(verticalPadding, size.height - verticalPadding)))
                }

                // Overlaid Net Trend polyline
                if (trendPoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(trendPoints.first().x, trendPoints.first().y)
                        for (i in 1 until trendPoints.size) {
                            lineTo(trendPoints[i].x, trendPoints[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = trendLineColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                // Data point nodes
                val outerRadius = 4.dp.toPx()
                val innerRadius = 2.dp.toPx()
                trendPoints.forEach { pt ->
                    drawCircle(color = trendLineColor, radius = outerRadius, center = pt)
                    drawCircle(color = nodeInnerColor, radius = innerRadius, center = pt)
                }
            }

            // X-axis bucket labels (skip alternate labels when > 8 buckets so text never collides)
            val step = when {
                items.size > 10 -> 2
                else -> 1
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                items.forEachIndexed { index, point ->
                    val show = index % step == 0 || index == items.lastIndex
                    Text(
                        text = if (show) point.label else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomDateRangePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: (startDate: LocalDate, endDate: LocalDate) -> Unit,
) {
    val pickerState = rememberDateRangePickerState()
    val startMillis = pickerState.selectedStartDateMillis
    val endMillis = pickerState.selectedEndDateMillis
    val canConfirm = startMillis != null && endMillis != null

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val s = startMillis ?: return@TextButton
                    val e = endMillis ?: return@TextButton
                    val startDate = Instant.ofEpochMilli(s).atZone(ZoneOffset.UTC).toLocalDate()
                    val endDate = Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate()
                    onConfirm(startDate, endDate)
                },
                enabled = canConfirm,
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    ) {
        DateRangePicker(
            state = pickerState,
            title = {
                Text(
                    text = "Selecciona rango personalizado",
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp),
                )
            },
            modifier = Modifier.height(460.dp),
        )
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
                    style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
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
                    style = MaterialTheme.typography.titleSmall.asTabularNumeric(),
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
                style = MaterialTheme.typography.bodySmall.asTabularNumeric(),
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
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(brush),
        )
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
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(brush),
        )
    }
}
