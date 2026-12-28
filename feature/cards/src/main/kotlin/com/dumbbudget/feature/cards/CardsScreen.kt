package com.dumbbudget.feature.cards

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.date.BillingCycleDates
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.RecurringPayment
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val CARD_CYCLE_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM")

@Composable
fun CardsRoute(
    modifier: Modifier = Modifier,
    openSimulatorOnLaunch: Boolean = false,
    onSimulatorLaunchConsumed: () -> Unit = {},
    onPayCardClick: () -> Unit = {},
    viewModel: CardsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<CreditCard?>(null) }
    var showSimulatorSheet by rememberSaveable { mutableStateOf(false) }
    var showRecurringSheet by rememberSaveable { mutableStateOf(false) }
    var editingRecurring by remember { mutableStateOf<RecurringPayment?>(null) }
    var viewingCycleCard by remember { mutableStateOf<CreditCard?>(null) }

    LaunchedEffect(openSimulatorOnLaunch) {
        if (openSimulatorOnLaunch) {
            showSimulatorSheet = true
            onSimulatorLaunchConsumed()
        }
    }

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
        onPayCardClick = onPayCardClick,
        onViewCycleClick = { card -> viewingCycleCard = card },
        onOpenSimulatorClick = { showSimulatorSheet = true },
        onAddRecurringClick = {
            editingRecurring = null
            showRecurringSheet = true
        },
        onEditRecurringClick = { payment ->
            editingRecurring = payment
            showRecurringSheet = true
        },
        onApplyRecurringNowClick = viewModel::applyRecurringPaymentNow,
        onArchiveRecurringClick = viewModel::archiveRecurringPayment,
        onMarkInstallmentPaidClick = viewModel::markInstallmentMonthPaid,
        onArchiveInstallmentClick = viewModel::archiveInstallmentPlan,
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
            onDismiss = { showSimulatorSheet = false },
        )
    }

    if (showRecurringSheet) {
        RecurringPaymentEditorBottomSheet(
            editingPayment = editingRecurring,
            cards = successState.cards,
            accounts = successState.accounts,
            categories = successState.categories,
            currencyCode = successState.currencyCode,
            onDismiss = {
                showRecurringSheet = false
                editingRecurring = null
            },
            onSave = { id, name, amountCents, categoryId, accountId, cardId, billingDay, applyNow ->
                viewModel.saveRecurringPayment(
                    existingId = id,
                    name = name,
                    amountCents = amountCents,
                    categoryId = categoryId,
                    accountId = accountId,
                    creditCardId = cardId,
                    billingDay = billingDay,
                    applyThisMonthNow = applyNow,
                )
                showRecurringSheet = false
                editingRecurring = null
            },
        )
    }

    viewingCycleCard?.let { card ->
        CardCycleDetailSheet(
            card = card,
            currencyCode = successState.currencyCode,
            onEditCard = {
                viewingCycleCard = null
                editingCard = card
                showEditorSheet = true
            },
            onDismiss = { viewingCycleCard = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardsScreen(
    uiState: CardsUiState,
    onAddCardClick: () -> Unit,
    onEditCardClick: (CreditCard) -> Unit,
    onArchiveCardClick: (String) -> Unit,
    onPayCardClick: () -> Unit = {},
    onViewCycleClick: (CreditCard) -> Unit = {},
    onOpenSimulatorClick: () -> Unit,
    onAddRecurringClick: () -> Unit,
    onEditRecurringClick: (RecurringPayment) -> Unit,
    onApplyRecurringNowClick: (String) -> Unit,
    onArchiveRecurringClick: (String) -> Unit,
    onMarkInstallmentPaidClick: (String) -> Unit,
    onArchiveInstallmentClick: (String) -> Unit,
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
            var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
            val tabs = listOf(
                "Tarjetas",
                "Recurrentes (${uiState.recurringPayments.size})",
                "A meses (${uiState.installmentPlans.size})",
            )

            Column(modifier = modifier.fillMaxSize()) {
                PrimaryTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title, maxLines = 1) },
                        )
                    }
                }

                when (selectedTabIndex) {
                    0 -> RevolutCardsHubTabContent(
                        uiState = uiState,
                        onAddCardClick = onAddCardClick,
                        onEditCardClick = onEditCardClick,
                        onArchiveCardClick = onArchiveCardClick,
                        onPayCardClick = onPayCardClick,
                        onViewCycleClick = onViewCycleClick,
                        onOpenSimulatorClick = onOpenSimulatorClick,
                    )

                    1 -> RecurringPaymentsTabContent(
                        uiState = uiState,
                        onAddRecurringClick = onAddRecurringClick,
                        onEditRecurringClick = onEditRecurringClick,
                        onApplyNowClick = onApplyRecurringNowClick,
                        onArchiveClick = onArchiveRecurringClick,
                    )

                    2 -> InstallmentPlansTabContent(
                        uiState = uiState,
                        onMarkInstallmentPaidClick = onMarkInstallmentPaidClick,
                        onArchiveInstallmentClick = onArchiveInstallmentClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun RevolutCardsHubTabContent(
    uiState: CardsUiState.Success,
    onAddCardClick: () -> Unit,
    onEditCardClick: (CreditCard) -> Unit,
    onArchiveCardClick: (String) -> Unit,
    onPayCardClick: () -> Unit,
    onViewCycleClick: (CreditCard) -> Unit,
    onOpenSimulatorClick: () -> Unit,
) {
    if (uiState.cards.isEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(key = "cards_empty") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "Sin tarjetas registradas",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Agrega tus tarjetas de crédito para controlar fechas de corte, límite de pago, compras a meses y estrategias sin intereses.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onAddCardClick,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Agregar primera tarjeta")
                        }
                    }
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { uiState.cards.size })
    val selectedCardIndex = pagerState.currentPage.coerceIn(0, uiState.cards.lastIndex)
    val selectedCard = uiState.cards[selectedCardIndex]
    val domiciledCount = uiState.recurringPayments.count { it.creditCardId == selectedCard.id }
    val activePlansCount = uiState.installmentPlans.count { it.creditCardId == selectedCard.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 20.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // 1. Top HorizontalPager with adjacent card peek + page indicator dots
        item(key = "cards_pager") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    val card = uiState.cards[page]
                    RevolutVisualCreditCard(
                        card = card,
                        currencyCode = uiState.currencyCode,
                        onEditClick = { onEditCardClick(card) },
                        onArchiveClick = { onArchiveCardClick(card.id) },
                    )
                }

                // Page Indicator Dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(uiState.cards.size) { index ->
                        val isSelected = index == selectedCardIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(8.dp)
                                .width(if (isSelected) 22.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                        )
                    }
                }
            }
        }

        // 2. Three circular quick actions for the selected card (Abonar, Ver corte, Simular)
        item(key = "card_quick_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                CardCircularAction(
                    icon = Icons.Default.SwapHoriz,
                    label = "Abonar",
                    isPrimary = true,
                    onClick = onPayCardClick,
                )
                CardCircularAction(
                    icon = Icons.Default.CalendarMonth,
                    label = "Ver corte",
                    isPrimary = false,
                    onClick = { onViewCycleClick(selectedCard) },
                )
                CardCircularAction(
                    icon = Icons.Default.Calculate,
                    label = "Simular",
                    isPrimary = false,
                    onClick = onOpenSimulatorClick,
                )
            }
        }

        // 3. ElevatedCard (24.dp) current status of selected card + <= 5d Error alert badge
        item(key = "selected_card_status") {
            SelectedCardStatusCard(
                card = selectedCard,
                currencyCode = uiState.currencyCode,
                domiciledCount = domiciledCount,
                activePlansCount = activePlansCount,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // 4. Opt-in Local AI button (visible ONLY when local SLM is available)
        if (uiState.isLocalSlmAvailable) {
            item(key = "optimize_local_ai_cta") {
                FilledTonalButton(
                    onClick = onOpenSimulatorClick,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Optimizar pago con IA local")
                }
            }
        }

        // 5. Combined portfolio footer & Add New Card button
        item(key = "cards_portfolio_footer") {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Resumen global (${uiState.cards.size} tarjetas)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = MoneyFormatter.formatCents(uiState.totalDebtCents, uiState.currencyCode),
                            style = MaterialTheme.typography.titleMedium.asTabularNumeric().copy(
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Text(
                        text = "Total sin intereses: ${MoneyFormatter.formatCents(uiState.totalStatementCents, uiState.currencyCode)} · " +
                            "Límite: ${MoneyFormatter.formatCents(uiState.totalLimitCents, uiState.currencyCode)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onAddCardClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agregar nueva tarjeta")
                    }
                }
            }
        }
    }
}

@Composable
private fun RevolutVisualCreditCard(
    card: CreditCard,
    currencyCode: String,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit,
) {
    val isHighUtilization = card.utilizationRatio >= HIGH_UTILIZATION_THRESHOLD
    val gradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF004494),
            Color(0xFF005AC1),
            Color(0xFF1D3557),
        ),
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(198.dp),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "CAT / Tasa anual ${MoneyFormatter.formatInterestRateBps(card.annualInterestRateBps)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.80f),
                        )
                    }
                    Row {
                        IconButton(onClick = onEditClick) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar tarjeta",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = onArchiveClick) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Archivar tarjeta",
                                tint = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Saldo utilizado",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    Text(
                        text = MoneyFormatter.formatCents(card.currentBalanceCents, currencyCode),
                        style = MaterialTheme.typography.headlineMedium.asTabularNumeric().copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                    )
                    LinearProgressIndicator(
                        progress = { card.utilizationRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = if (isHighUtilization) Color(0xFFFFB4AB) else Color(0xFFADC6FF),
                        trackColor = Color.White.copy(alpha = 0.24f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Límite: ${MoneyFormatter.formatCents(card.creditLimitCents, currencyCode)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Text(
                            text = "${(card.utilizationRatio * 100f).toInt()}% usado",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isHighUtilization) Color(0xFFFFB4AB) else Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardCircularAction(
    icon: ImageVector,
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.width(88.dp),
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
        )
    }
}

@Composable
private fun SelectedCardStatusCard(
    card: CreditCard,
    currencyCode: String,
    domiciledCount: Int,
    activePlansCount: Int,
    modifier: Modifier = Modifier,
) {
    val nextCutoffDate = BillingCycleDates.nextOccurrence(card.cutoffDay)
    val nextDueDate = BillingCycleDates.nextOccurrence(card.paymentDueDay)
    val daysToCutoff = BillingCycleDates.daysUntil(card.cutoffDay)
    val daysToDue = BillingCycleDates.daysUntil(card.paymentDueDay)
    val isDueSoon = BillingCycleDates.isPaymentDueSoon(card.paymentDueDay)

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Estado actual · ${card.name}",
                    style = MaterialTheme.typography.titleMedium,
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Vence en ${daysToDue}d",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            StatusMetricRow(
                label = "Deuda total",
                value = MoneyFormatter.formatCents(card.currentBalanceCents, currencyCode),
                valueColor = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatusMetricRow(
                label = "Pago para no generar intereses",
                value = MoneyFormatter.formatCents(card.statementBalanceCents, currencyCode),
                valueColor = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatusMetricRow(
                label = "Pago mínimo",
                value = MoneyFormatter.formatCents(card.minimumPaymentCents, currencyCode),
                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatusMetricRow(
                label = "Fecha de corte",
                value = "${nextCutoffDate.format(CARD_CYCLE_DATE_FORMATTER)} (en ${daysToCutoff}d)",
                valueColor = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatusMetricRow(
                label = "Fecha límite de pago",
                value = "${nextDueDate.format(CARD_CYCLE_DATE_FORMATTER)} (en ${daysToDue}d)",
                valueColor = if (isDueSoon) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )

            if (domiciledCount > 0 || activePlansCount > 0) {
                val badges = buildList {
                    if (domiciledCount > 0) add("$domiciledCount recurrente(s)")
                    if (activePlansCount > 0) add("$activePlansCount plan(es) a meses")
                }
                Text(
                    text = badges.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun StatusMetricRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.asTabularNumeric().copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardCycleDetailSheet(
    card: CreditCard,
    currencyCode: String,
    onEditCard: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nextCutoff = BillingCycleDates.nextOccurrence(card.cutoffDay)
    val nextDue = BillingCycleDates.nextOccurrence(card.paymentDueDay)
    val daysToCutoff = BillingCycleDates.daysUntil(card.cutoffDay)
    val daysToDue = BillingCycleDates.daysUntil(card.paymentDueDay)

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
                text = "Ciclo de facturación · ${card.name}",
                style = MaterialTheme.typography.titleLarge,
            )
            StatusMetricRow(
                label = "Día de corte mensual",
                value = "Día ${card.cutoffDay} · ${nextCutoff.format(CARD_CYCLE_DATE_FORMATTER)} (${daysToCutoff}d)",
                valueColor = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatusMetricRow(
                label = "Día límite de pago",
                value = "Día ${card.paymentDueDay} · ${nextDue.format(CARD_CYCLE_DATE_FORMATTER)} (${daysToDue}d)",
                valueColor = if (daysToDue <= BillingCycleDates.DUE_SOON_THRESHOLD_DAYS) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatusMetricRow(
                label = "Crédito disponible",
                value = MoneyFormatter.formatCents(
                    (card.creditLimitCents - card.currentBalanceCents).coerceAtLeast(0L),
                    currencyCode,
                ),
                valueColor = MaterialTheme.colorScheme.tertiary,
            )
            Button(
                onClick = onEditCard,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Editar fechas o saldos")
            }
        }
    }
}

@Composable
private fun RecurringPaymentsTabContent(
    uiState: CardsUiState.Success,
    onAddRecurringClick: () -> Unit,
    onEditRecurringClick: (RecurringPayment) -> Unit,
    onApplyNowClick: (String) -> Unit,
    onArchiveClick: (String) -> Unit,
) {
    val currentYmKey = YearMonth.now().toString()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "recurring_summary") {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Pagos recurrentes mensuales",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = MoneyFormatter.formatCents(uiState.monthlyRecurringTotalCents, uiState.currencyCode),
                        style = MaterialTheme.typography.headlineSmall.asTabularNumeric().copy(
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = "Suscripciones como Netflix, Spotify o Apple Music se registran automáticamente cada mes al llegar su día de cargo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onAddRecurringClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nuevo pago recurrente")
                    }
                }
            }
        }

        if (uiState.recurringPayments.isEmpty()) {
            item(key = "recurring_empty") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Aún no tienes suscripciones registradas",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Agrega tus pagos domiciliados y elige la tarjeta o cuenta desde la que se cobran cada mes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.recurringPayments,
                key = { "rec_${it.id}" },
            ) { payment ->
                val isAppliedThisMonth = payment.lastProcessedYearMonth == currentYmKey
                val sourceLabel = payment.creditCardId?.let { cardId ->
                    uiState.cardsById[cardId]?.let { "TDC · ${it.name}" }
                } ?: uiState.accountsById[payment.accountId]?.name ?: "Cuenta"
                val categoryName = uiState.categoriesById[payment.categoryId]?.name
                val daysUntilCharge = BillingCycleDates.daysUntil(payment.billingDay)

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = payment.name,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = listOfNotNull(
                                        sourceLabel,
                                        categoryName,
                                        "Día ${payment.billingDay}",
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = MoneyFormatter.formatCents(payment.amountCents, uiState.currencyCode),
                                style = MaterialTheme.typography.titleMedium.asTabularNumeric().copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isAppliedThisMonth) {
                                AssistChip(
                                    onClick = {},
                                    shape = CircleShape,
                                    label = { Text("Aplicado este mes") },
                                    leadingIcon = {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        leadingIconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    ),
                                )
                            } else {
                                FilledTonalButton(
                                    onClick = { onApplyNowClick(payment.id) },
                                    shape = CircleShape,
                                ) {
                                    Icon(Icons.Default.Autorenew, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Aplicar hoy (${daysUntilCharge}d)")
                                }
                            }

                            Row {
                                IconButton(onClick = { onEditRecurringClick(payment) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar pago recurrente")
                                }
                                IconButton(onClick = { onArchiveClick(payment.id) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Archivar pago recurrente",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstallmentPlansTabContent(
    uiState: CardsUiState.Success,
    onMarkInstallmentPaidClick: (String) -> Unit,
    onArchiveInstallmentClick: (String) -> Unit,
) {
    val totalRemainingCents = uiState.installmentPlans.sumOf { it.remainingBalanceCents }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "installments_summary") {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Mensualidades activas (MSI / MCI)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${MoneyFormatter.formatCents(uiState.monthlyInstallmentsTotalCents, uiState.currencyCode)} / mes",
                        style = MaterialTheme.typography.headlineSmall.asTabularNumeric().copy(
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = "Saldo pendiente en planes: " +
                            MoneyFormatter.formatCents(totalRemainingCents, uiState.currencyCode),
                        style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (uiState.installmentPlans.isEmpty()) {
            item(key = "installments_empty") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Sin compras diferidas a meses",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Al registrar un gasto con tarjeta de crédito desde el botón +, activa \"Diferir a meses (MSI / MCI)\" para llevar el control exacto aquí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.installmentPlans,
                key = { "plan_${it.id}" },
            ) { plan ->
                InstallmentPlanCard(
                    plan = plan,
                    cardName = uiState.cardsById[plan.creditCardId]?.name ?: "Tarjeta",
                    currencyCode = uiState.currencyCode,
                    onMarkMonthPaidClick = { onMarkInstallmentPaidClick(plan.id) },
                    onArchiveClick = { onArchiveInstallmentClick(plan.id) },
                )
            }
        }
    }
}

@Composable
private fun InstallmentPlanCard(
    plan: InstallmentPlan,
    cardName: String,
    currencyCode: String,
    onMarkMonthPaidClick: () -> Unit,
    onArchiveClick: () -> Unit,
) {
    val badgeText = if (plan.isInterestFree) {
        "${plan.totalMonths} MSI"
    } else {
        "${plan.totalMonths} MCI · ${MoneyFormatter.formatInterestRateBps(plan.annualInterestRateBps)}"
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.description,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "TDC · $cardName · Inicio ${plan.startYearMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AssistChip(
                    onClick = {},
                    shape = CircleShape,
                    label = { Text(badgeText) },
                )
            }

            LinearProgressIndicator(
                progress = { plan.progressRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Mensualidad: ${MoneyFormatter.formatCents(plan.monthlyInstallmentCents, currencyCode)}",
                    style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${plan.paidMonths} / ${plan.totalMonths} meses",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Text(
                text = "Restante: ${MoneyFormatter.formatCents(plan.remainingBalanceCents, currencyCode)} · " +
                    "Total financiado: ${MoneyFormatter.formatCents(plan.totalPayableCents, currencyCode)}",
                style = MaterialTheme.typography.bodySmall.asTabularNumeric(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onMarkMonthPaidClick,
                    shape = CircleShape,
                ) {
                    Text("Registrar cuota (+1)")
                }
                IconButton(onClick = onArchiveClick) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Archivar plan a meses",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(brush),
        )
    }
}

private const val HIGH_UTILIZATION_THRESHOLD = 0.80f

private fun sampleCardsPreviewState(): CardsUiState.Success {
    val card1 = CreditCard(
        id = "c-1",
        name = "Nu Crédito",
        creditLimitCents = 2_000_000L,
        currentBalanceCents = 480_000L,
        statementBalanceCents = 480_000L,
        minimumPaymentCents = 48_000L,
        cutoffDay = 12,
        paymentDueDay = 2,
        annualInterestRateBps = 5900,
    )
    val card2 = CreditCard(
        id = "c-2",
        name = "Banamex Oro",
        creditLimitCents = 3_500_000L,
        currentBalanceCents = 1_120_000L,
        statementBalanceCents = 900_000L,
        minimumPaymentCents = 90_000L,
        cutoffDay = 18,
        paymentDueDay = 8,
        annualInterestRateBps = 6200,
    )
    return CardsUiState.Success(
        cards = listOf(card1, card2),
        cardsById = listOf(card1, card2).associateBy { it.id },
        currencyCode = "MXN",
        totalDebtCents = 1_600_000L,
        totalStatementCents = 1_380_000L,
        totalLimitCents = 5_500_000L,
        isLocalSlmAvailable = true,
    )
}

@Preview(name = "Cards Hub Light", showBackground = true)
@Composable
private fun CardsScreenLightPreview() {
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
            CardsScreen(
                uiState = sampleCardsPreviewState(),
                onAddCardClick = {},
                onEditCardClick = {},
                onArchiveCardClick = {},
                onOpenSimulatorClick = {},
                onAddRecurringClick = {},
                onEditRecurringClick = {},
                onApplyRecurringNowClick = {},
                onArchiveRecurringClick = {},
                onMarkInstallmentPaidClick = {},
                onArchiveInstallmentClick = {},
            )
        }
    }
}

@Preview(name = "Cards Hub Dark AMOLED", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CardsScreenAmoledPreview() {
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
            CardsScreen(
                uiState = sampleCardsPreviewState(),
                onAddCardClick = {},
                onEditCardClick = {},
                onArchiveCardClick = {},
                onOpenSimulatorClick = {},
                onAddRecurringClick = {},
                onEditRecurringClick = {},
                onApplyRecurringNowClick = {},
                onArchiveRecurringClick = {},
                onMarkInstallmentPaidClick = {},
                onArchiveInstallmentClick = {},
            )
        }
    }
}
