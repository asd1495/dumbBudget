package com.dumbbudget.feature.analytics

import android.content.res.Configuration
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

private enum class RevolutChartMode {
    TREND_AREA,
    FLOW_BARS,
}

private val DONUT_CATEGORY_COLORS: List<Color> = listOf(
    Color(0xFF005AC1), // Cobalt
    Color(0xFF1B7A43), // Emerald
    Color(0xFFEF5350), // Coral Red
    Color(0xFFF59E0B), // Amber
    Color(0xFF00897B), // Teal
    Color(0xFF5C6BC0), // Indigo
    Color(0xFF78909C), // Slate
)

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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // 1. Modal Time Range Selector (zero horizontal scroll)
                item(key = "time_range_selector") {
                    TimeRangeSelectorBar(
                        selectedRange = uiState.selectedRange,
                        rangeSubtitle = uiState.rangeSubtitle,
                        onTimeRangeSelected = onTimeRangeSelected,
                        onOpenCustomRangePicker = onOpenCustomRangePicker,
                    )
                }

                // 2. Revolut Interactive Area / Pill-Bar Chart + Period Hero Metrics
                item(key = "revolut_trend_card") {
                    RevolutAnalyticsChartCard(
                        items = uiState.comboSeries,
                        totalIncomeCents = uiState.totalIncomeCents,
                        totalExpenseCents = uiState.totalExpenseCents,
                        netFlowCents = uiState.netFlowCents,
                        currencyCode = uiState.currencyCode,
                    )
                }

                // 3. Local SLM Insight Card (opt-in only when SLM installed)
                if (uiState.isLocalSlmAvailable) {
                    item(key = "local_slm_insight_card") {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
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

                // 4. Revolut Segmented Donut Ring + Grouped Category Breakdown (24.dp card)
                item(key = "revolut_category_donut") {
                    RevolutCategoryDonutCard(
                        categories = uiState.categoryBreakdown,
                        totalExpenseCents = uiState.totalExpenseCents,
                        currencyCode = uiState.currencyCode,
                    )
                }

                // 5. Credit Utilization Grouped Card (24.dp)
                item(key = "credit_utilization_card") {
                    RevolutCreditUtilizationCard(
                        cards = uiState.cardUtilizations,
                        overallCreditUtilization = uiState.overallCreditUtilization,
                        currencyCode = uiState.currencyCode,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevolutAnalyticsChartCard(
    items: List<ComboChartPoint>,
    totalIncomeCents: Long,
    totalExpenseCents: Long,
    netFlowCents: Long,
    currencyCode: String,
) {
    var chartMode by rememberSaveable { mutableStateOf(RevolutChartMode.TREND_AREA) }
    var selectedIndex by remember(items) { mutableIntStateOf(-1) }

    val activePoint = items.getOrNull(selectedIndex)
    val headlineLabel = activePoint?.let { "Balance en ${it.label}" } ?: "Balance neto del periodo"
    val headlineAmountCents = activePoint?.netCents ?: netFlowCents
    val shownIncomeCents = activePoint?.incomeCents ?: totalIncomeCents
    val shownExpenseCents = activePoint?.expenseCents ?: totalExpenseCents

    val primaryColor = MaterialTheme.colorScheme.primary
    val incomeColor = MaterialTheme.colorScheme.tertiary
    val expenseColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val nodeInnerColor = MaterialTheme.colorScheme.surface

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Revolut Hero KPI Header (updates live when scrubbing the chart)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = headlineLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (activePoint != null) {
                        Text(
                            text = "Toca fuera para total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { selectedIndex = -1 },
                        )
                    }
                }
                Text(
                    text = MoneyFormatter.formatCents(headlineAmountCents, currencyCode),
                    style = MaterialTheme.typography.headlineMedium.asTabularNumeric().copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (headlineAmountCents >= 0L) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        expenseColor
                    },
                )
            }

            // Two crisp pill KPI summaries (Ingresos & Gastos)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricSummaryPill(
                    label = "Ingresos",
                    value = MoneyFormatter.formatCents(shownIncomeCents, currencyCode),
                    dotColor = incomeColor,
                    modifier = Modifier.weight(1f),
                )
                MetricSummaryPill(
                    label = "Gastos",
                    value = MoneyFormatter.formatCents(shownExpenseCents, currencyCode),
                    dotColor = expenseColor,
                    modifier = Modifier.weight(1f),
                )
            }

            // Chart Mode Switcher: Tendencia (Revolut Area) vs Flujo (Revolut Pill Bars)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    RevolutChartMode.TREND_AREA to "Tendencia",
                    RevolutChartMode.FLOW_BARS to "Flujo",
                )
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = chartMode == mode,
                        onClick = { chartMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        label = { Text(label) },
                    )
                }
            }

            // Interactive Touch-Scrubbable Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .pointerInput(items) {
                        detectTapGestures { offset ->
                            if (items.isNotEmpty()) {
                                val idx = ((offset.x / size.width) * items.size)
                                    .toInt()
                                    .coerceIn(0, items.lastIndex)
                                selectedIndex = if (selectedIndex == idx) -1 else idx
                            }
                        }
                    }
                    .pointerInput(items) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, _ ->
                                if (items.isNotEmpty()) {
                                    val idx = ((change.position.x / size.width) * items.size)
                                        .toInt()
                                        .coerceIn(0, items.lastIndex)
                                    selectedIndex = idx
                                }
                            },
                        )
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (items.isEmpty()) return@Canvas

                    val padTop = 14.dp.toPx()
                    val padBottom = 14.dp.toPx()
                    val drawableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    if (chartMode == RevolutChartMode.TREND_AREA) {
                        val maxNet = items.maxOf { it.netCents }.coerceAtLeast(100L)
                        val minNet = items.minOf { it.netCents }.coerceAtMost(0L)
                        val span = (maxNet - minNet).coerceAtLeast(100L)
                        val zeroY = padTop + drawableH * (maxNet.toDouble() / span.toDouble()).toFloat()

                        // Subtle dashed horizontal guides
                        drawLine(
                            color = gridColor.copy(alpha = 0.55f),
                            start = Offset(0f, padTop),
                            end = Offset(size.width, padTop),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, zeroY),
                            end = Offset(size.width, zeroY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dashEffect,
                        )

                        val stepX = if (items.size <= 1) 0f else size.width / (items.size - 1).coerceAtLeast(1)
                        val coords = items.mapIndexed { index, pt ->
                            val x = if (items.size == 1) size.width / 2f else index * stepX
                            val ratio = (maxNet - pt.netCents).toDouble() / span.toDouble()
                            val y = (padTop + drawableH * ratio.toFloat()).coerceIn(padTop, size.height - padBottom)
                            Offset(x, y)
                        }

                        if (coords.size >= 2) {
                            val strokePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 0 until coords.lastIndex) {
                                    val p0 = coords[i]
                                    val p1 = coords[i + 1]
                                    val midX = (p0.x + p1.x) / 2f
                                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(strokePath)
                                lineTo(coords.last().x, size.height - padBottom)
                                lineTo(coords.first().x, size.height - padBottom)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.28f),
                                        primaryColor.copy(alpha = 0.02f),
                                    ),
                                    startY = padTop,
                                    endY = size.height - padBottom,
                                ),
                            )
                            drawPath(
                                path = strokePath,
                                color = primaryColor,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }

                        // Highlighted vertical scrubber + glowing dot (defaults to last point if none tapped)
                        val focusIdx = if (selectedIndex in coords.indices) selectedIndex else coords.lastIndex
                        val focusPt = coords[focusIdx]
                        if (selectedIndex in coords.indices) {
                            drawLine(
                                color = primaryColor.copy(alpha = 0.55f),
                                start = Offset(focusPt.x, padTop),
                                end = Offset(focusPt.x, size.height - padBottom),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dashEffect,
                            )
                        }
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.22f),
                            radius = 10.dp.toPx(),
                            center = focusPt,
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = 5.dp.toPx(),
                            center = focusPt,
                        )
                        drawCircle(
                            color = nodeInnerColor,
                            radius = 2.5.dp.toPx(),
                            center = focusPt,
                        )
                    } else {
                        // Revolut Minimalist Pill Bars (Income vs Expense)
                        val maxBar = items.maxOfOrNull { maxOf(it.incomeCents, it.expenseCents) }
                            ?.coerceAtLeast(100L) ?: 100L
                        val baselineY = size.height - padBottom
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, baselineY),
                            end = Offset(size.width, baselineY),
                            strokeWidth = 1.2.dp.toPx(),
                        )

                        val groupW = size.width / items.size
                        val barW = (groupW * 0.28f).coerceIn(5.dp.toPx(), 18.dp.toPx())
                        val gap = (groupW * 0.08f).coerceIn(2.dp.toPx(), 6.dp.toPx())
                        val pillCorner = CornerRadius(barW / 2f, barW / 2f)

                        items.forEachIndexed { index, pt ->
                            val isDimmed = selectedIndex in items.indices && selectedIndex != index
                            val alpha = if (isDimmed) 0.30f else 0.92f
                            val centerX = index * groupW + groupW / 2f

                            if (pt.incomeCents > 0L) {
                                val h = (drawableH * (pt.incomeCents.toDouble() / maxBar.toDouble()))
                                    .toFloat()
                                    .coerceAtLeast(6.dp.toPx())
                                drawRoundRect(
                                    color = incomeColor.copy(alpha = alpha),
                                    topLeft = Offset(centerX - barW - gap / 2f, baselineY - h),
                                    size = Size(barW, h),
                                    cornerRadius = pillCorner,
                                )
                            }
                            if (pt.expenseCents > 0L) {
                                val h = (drawableH * (pt.expenseCents.toDouble() / maxBar.toDouble()))
                                    .toFloat()
                                    .coerceAtLeast(6.dp.toPx())
                                drawRoundRect(
                                    color = expenseColor.copy(alpha = alpha),
                                    topLeft = Offset(centerX + gap / 2f, baselineY - h),
                                    size = Size(barW, h),
                                    cornerRadius = pillCorner,
                                )
                            }
                        }
                    }
                }
            }

            // X-axis tabular labels
            val step = if (items.size > 10) 2 else 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                items.forEachIndexed { index, point ->
                    val show = index % step == 0 || index == items.lastIndex
                    val isHighlighted = index == selectedIndex
                    Text(
                        text = if (show) point.label else "",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isHighlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricSummaryPill(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.asTabularNumeric().copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RevolutCategoryDonutCard(
    categories: List<CategorySpendItem>,
    totalExpenseCents: Long,
    currencyCode: String,
) {
    var selectedCategoryId by remember(categories) { mutableStateOf<String?>(null) }
    val selectedCategory = categories.firstOrNull { it.categoryId == selectedCategoryId }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Gasto por categoría",
                style = MaterialTheme.typography.titleMedium,
            )

            if (categories.isEmpty() || totalExpenseCents <= 0L) {
                Text(
                    text = "No hay gastos registrados en este rango de fechas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Revolut Segmented Donut Ring with centered tabular total
                val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(180.dp)) {
                        val strokeWidth = 22.dp.toPx()
                        val inset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(inset, inset)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth),
                        )

                        val gapDegrees = if (categories.size > 1) 4f else 0f
                        var currentAngle = -90f
                        categories.forEachIndexed { index, item ->
                            val rawSweep = (item.shareRatio * 360f).coerceAtLeast(2f)
                            val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                            val color = DONUT_CATEGORY_COLORS[index % DONUT_CATEGORY_COLORS.size]
                            val isDimmed = selectedCategoryId != null && selectedCategoryId != item.categoryId
                            drawArc(
                                color = if (isDimmed) color.copy(alpha = 0.28f) else color,
                                startAngle = currentAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(
                                    width = if (selectedCategoryId == item.categoryId) strokeWidth + 4.dp.toPx() else strokeWidth,
                                    cap = StrokeCap.Round,
                                ),
                            )
                            currentAngle += rawSweep
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 28.dp),
                    ) {
                        Text(
                            text = selectedCategory?.categoryName ?: "Total gastado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = MoneyFormatter.formatCents(
                                selectedCategory?.amountCents ?: totalExpenseCents,
                                currencyCode,
                            ),
                            style = MaterialTheme.typography.titleMedium.asTabularNumeric().copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            textAlign = TextAlign.Center,
                        )
                        selectedCategory?.let { sel ->
                            Text(
                                text = "${(sel.shareRatio * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Interactive category rows inside the same 24.dp card
                Column(modifier = Modifier.fillMaxWidth()) {
                    categories.forEachIndexed { index, item ->
                        val dotColor = DONUT_CATEGORY_COLORS[index % DONUT_CATEGORY_COLORS.size]
                        val pct = (item.shareRatio * 100f).roundToInt()
                        val isSelected = selectedCategoryId == item.categoryId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedCategoryId = if (isSelected) null else item.categoryId
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.categoryName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$pct% del gasto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = MoneyFormatter.formatCents(item.amountCents, currencyCode),
                                style = MaterialTheme.typography.titleSmall.asTabularNumeric().copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                            )
                        }
                        if (index < categories.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevolutCreditUtilizationCard(
    cards: List<CardUtilizationItem>,
    overallCreditUtilization: Float,
    currencyCode: String,
) {
    val overallPct = (overallCreditUtilization * 100f).roundToInt()
    val isOverallHigh = overallPct >= 80

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Utilización de crédito",
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    shape = CircleShape,
                    color = if (isOverallHigh) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (isOverallHigh) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                ) {
                    Text(
                        text = "Global $overallPct%",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (cards.isEmpty()) {
                Text(
                    text = "Agrega tarjetas de crédito para monitorear su utilización aquí.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                cards.forEachIndexed { index, cardItem ->
                    val pct = (cardItem.utilizationRatio * 100f).roundToInt()
                    val barColor = if (pct >= 80) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = cardItem.cardName,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.titleSmall.asTabularNumeric().copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = barColor,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { cardItem.utilizationRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = barColor,
                        )
                        Text(
                            text = "${MoneyFormatter.formatCents(cardItem.currentBalanceCents, currencyCode)} / " +
                                MoneyFormatter.formatCents(cardItem.creditLimitCents, currencyCode),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (index < cards.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
            text = "Periodo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showRangePickerModal = true },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = rangeSubtitle,
                        style = MaterialTheme.typography.labelSmall,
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
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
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
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(brush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush),
        )
    }
}

private fun sampleAnalyticsPreviewState(): AnalyticsUiState.Success = AnalyticsUiState.Success(
    currencyCode = "MXN",
    selectedRange = AnalyticsTimeRange.ThisMonth,
    rangeSubtitle = "01 dic 2026 – 27 dic 2026",
    totalIncomeCents = 2_400_000L,
    totalExpenseCents = 1_120_000L,
    netFlowCents = 1_280_000L,
    categoryBreakdown = listOf(
        CategorySpendItem("c1", "Alimentos", 480_000L, 0.43f),
        CategorySpendItem("c2", "Suscripciones", 280_000L, 0.25f),
        CategorySpendItem("c3", "Transporte", 210_000L, 0.19f),
        CategorySpendItem("c4", "Entretenimiento", 150_000L, 0.13f),
    ),
    comboSeries = listOf(
        ComboChartPoint("w1", "01/12", 1_200_000L, 320_000L, 880_000L),
        ComboChartPoint("w2", "08/12", 0L, 290_000L, -290_000L),
        ComboChartPoint("w3", "15/12", 1_200_000L, 310_000L, 890_000L),
        ComboChartPoint("w4", "22/12", 0L, 200_000L, -200_000L),
    ),
    cardUtilizations = listOf(
        CardUtilizationItem("card1", "Nu Crédito", 480_000L, 2_000_000L, 0.24f),
        CardUtilizationItem("card2", "Banamex Oro", 2_900_000L, 3_500_000L, 0.83f),
    ),
    overallCreditUtilization = 0.61f,
)

@Preview(name = "Analytics Revolut Light", showBackground = true)
@Composable
private fun AnalyticsScreenLightPreview() {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF005AC1),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8E2FF),
            secondaryContainer = Color(0xFFD8E2FF),
            tertiary = Color(0xFF1B7A43),
            error = Color(0xFFD32F2F),
            background = Color(0xFFF8F9FF),
            surface = Color(0xFFF8F9FF),
            surfaceContainer = Color(0xFFECEEF4),
            surfaceContainerLow = Color(0xFFECEEF4),
            outlineVariant = Color(0xFFC4C6D0),
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalyticsScreen(
                uiState = sampleAnalyticsPreviewState(),
                onTimeRangeSelected = {},
                onOpenCustomRangePicker = {},
                onGenerateAiInsightClick = {},
            )
        }
    }
}

@Preview(name = "Analytics Revolut Dark AMOLED", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AnalyticsScreenAmoledPreview() {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFADC6FF),
            onPrimary = Color(0xFF002E69),
            primaryContainer = Color(0xFF004494),
            secondaryContainer = Color(0xFF232A3B),
            tertiary = Color(0xFF66BB6A),
            error = Color(0xFFEF5350),
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color(0xFF121417),
            surfaceContainerLow = Color(0xFF121417),
            outlineVariant = Color(0xFF2C2F36),
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalyticsScreen(
                uiState = sampleAnalyticsPreviewState(),
                onTimeRangeSelected = {},
                onOpenCustomRangePicker = {},
                onGenerateAiInsightClick = {},
            )
        }
    }
}
