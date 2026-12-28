package com.dumbbudget.feature.transactions

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.common.money.InstallmentCalculator
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode

private enum class ActiveQuickPicker {
    NONE,
    ACCOUNT,
    TRANSFER_CARD,
    CATEGORY,
    INSTALLMENT_MONTHS,
}

/**
 * Reusable global host for the < 3-click Revolut-style Quick Transaction ModalBottomSheet.
 */
@Composable
fun QuickTransactionSheetHost(
    isOpen: Boolean,
    preferredType: TransactionType? = null,
    onDismiss: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    LaunchedEffect(isOpen, preferredType) {
        if (isOpen) {
            viewModel.prepareQuickCapture(preferredType)
        }
    }

    if (!isOpen) return

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val successState = uiState as? TransactionsUiState.Success ?: return

    QuickTransactionBottomSheet(
        state = successState,
        onDismiss = {
            viewModel.resetDraft()
            onDismiss()
        },
        onTypeSelected = viewModel::onTransactionTypeSelected,
        onAmountChanged = viewModel::onAmountChanged,
        onNoteChanged = viewModel::onNoteChanged,
        onAccountSelected = viewModel::onAccountSelected,
        onCreditCardSelected = viewModel::onCreditCardSelected,
        onCategorySelected = viewModel::onCategorySelected,
        onDeferredInstallmentsToggled = viewModel::onDeferredInstallmentsToggled,
        onInstallmentMonthsSelected = viewModel::onInstallmentMonthsSelected,
        onInstallmentsWithInterestToggled = viewModel::onInstallmentsWithInterestToggled,
        onInstallmentAnnualRateChanged = viewModel::onInstallmentAnnualRateChanged,
        onSuggestedCategoryApplied = viewModel::applySuggestedCategory,
        onCreateDefaultAccount = viewModel::createDefaultCashAccount,
        onSaveClick = {
            viewModel.saveQuickTransaction(onSaved = onDismiss)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTransactionBottomSheet(
    state: TransactionsUiState.Success,
    onDismiss: () -> Unit,
    onTypeSelected: (TransactionType) -> Unit,
    onAmountChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onAccountSelected: (String) -> Unit,
    onCreditCardSelected: (String?) -> Unit,
    onCategorySelected: (String) -> Unit,
    onDeferredInstallmentsToggled: (Boolean) -> Unit,
    onInstallmentMonthsSelected: (Int) -> Unit,
    onInstallmentsWithInterestToggled: (Boolean) -> Unit,
    onInstallmentAnnualRateChanged: (String) -> Unit,
    onSuggestedCategoryApplied: (Category) -> Unit,
    onCreateDefaultAccount: () -> Unit,
    onSaveClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val amountFocusRequester = remember { FocusRequester() }
    var activePicker by rememberSaveable { mutableStateOf(ActiveQuickPicker.NONE) }

    val draft = state.draft
    val matchingCategories = state.categories.filter { category ->
        when (draft.type) {
            TransactionType.INCOME -> category.type == CategoryType.INCOME
            TransactionType.EXPENSE -> category.type == CategoryType.EXPENSE
            TransactionType.TRANSFER -> category.type == CategoryType.TRANSFER
        }
    }

    LaunchedEffect(Unit) {
        amountFocusRequester.requestFocus()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        QuickTransactionSheetContent(
            state = state,
            matchingCategories = matchingCategories,
            amountFocusRequester = amountFocusRequester,
            onTypeSelected = onTypeSelected,
            onAmountChanged = onAmountChanged,
            onNoteChanged = onNoteChanged,
            onOpenAccountPicker = { activePicker = ActiveQuickPicker.ACCOUNT },
            onOpenTransferCardPicker = { activePicker = ActiveQuickPicker.TRANSFER_CARD },
            onOpenCategoryPicker = { activePicker = ActiveQuickPicker.CATEGORY },
            onOpenInstallmentMonthsPicker = { activePicker = ActiveQuickPicker.INSTALLMENT_MONTHS },
            onDeferredInstallmentsToggled = onDeferredInstallmentsToggled,
            onInstallmentsWithInterestToggled = onInstallmentsWithInterestToggled,
            onInstallmentAnnualRateChanged = onInstallmentAnnualRateChanged,
            onSuggestedCategoryApplied = onSuggestedCategoryApplied,
            onCreateDefaultAccount = onCreateDefaultAccount,
            onSaveClick = onSaveClick,
        )
    }

    when (activePicker) {
        ActiveQuickPicker.NONE -> Unit

        ActiveQuickPicker.ACCOUNT -> {
            AccountOrCardPickerModal(
                title = if (draft.type == TransactionType.EXPENSE) "Seleccionar cuenta o tarjeta" else "Seleccionar cuenta",
                accounts = state.accounts,
                creditCards = if (draft.type == TransactionType.EXPENSE) state.creditCards else emptyList(),
                selectedAccountId = draft.selectedAccountId,
                selectedCreditCardId = if (draft.type == TransactionType.EXPENSE) draft.selectedCreditCardId else null,
                currencyCode = state.currencyCode,
                onAccountPicked = { id ->
                    onAccountSelected(id)
                    activePicker = ActiveQuickPicker.NONE
                },
                onCardPicked = { cardId ->
                    onCreditCardSelected(cardId)
                    activePicker = ActiveQuickPicker.NONE
                },
                onDismiss = { activePicker = ActiveQuickPicker.NONE },
            )
        }

        ActiveQuickPicker.TRANSFER_CARD -> {
            TransferCreditCardPickerModal(
                creditCards = state.creditCards,
                selectedCreditCardId = draft.selectedCreditCardId,
                currencyCode = state.currencyCode,
                onCardPicked = { cardId ->
                    onCreditCardSelected(cardId)
                    activePicker = ActiveQuickPicker.NONE
                },
                onDismiss = { activePicker = ActiveQuickPicker.NONE },
            )
        }

        ActiveQuickPicker.CATEGORY -> {
            CategoryPickerModal(
                categories = matchingCategories,
                selectedCategoryId = draft.selectedCategoryId,
                onCategoryPicked = { id ->
                    onCategorySelected(id)
                    activePicker = ActiveQuickPicker.NONE
                },
                onDismiss = { activePicker = ActiveQuickPicker.NONE },
            )
        }

        ActiveQuickPicker.INSTALLMENT_MONTHS -> {
            InstallmentMonthsPickerModal(
                selectedMonths = draft.installmentMonths,
                onMonthsPicked = { months ->
                    onInstallmentMonthsSelected(months)
                    activePicker = ActiveQuickPicker.NONE
                },
                onDismiss = { activePicker = ActiveQuickPicker.NONE },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickTransactionSheetContent(
    state: TransactionsUiState.Success,
    matchingCategories: List<Category>,
    amountFocusRequester: FocusRequester = remember { FocusRequester() },
    onTypeSelected: (TransactionType) -> Unit,
    onAmountChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onOpenAccountPicker: () -> Unit,
    onOpenTransferCardPicker: () -> Unit,
    onOpenCategoryPicker: () -> Unit,
    onOpenInstallmentMonthsPicker: () -> Unit,
    onDeferredInstallmentsToggled: (Boolean) -> Unit,
    onInstallmentsWithInterestToggled: (Boolean) -> Unit,
    onInstallmentAnnualRateChanged: (String) -> Unit,
    onSuggestedCategoryApplied: (Category) -> Unit,
    onCreateDefaultAccount: () -> Unit,
    onSaveClick: () -> Unit,
) {
    val draft = state.draft
    val selectedAccount = state.accounts.firstOrNull { it.id == draft.selectedAccountId }
    val selectedCard = state.creditCards.firstOrNull { it.id == draft.selectedCreditCardId }
    val selectedCategory = matchingCategories.firstOrNull { it.id == draft.selectedCategoryId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Top SegmentedButton for Gasto / Ingreso / Transferencia
        val types = listOf(
            TransactionType.EXPENSE,
            TransactionType.INCOME,
            TransactionType.TRANSFER,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            types.forEachIndexed { index, type ->
                SegmentedButton(
                    selected = draft.type == type,
                    onClick = { onTypeSelected(type) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = types.size,
                    ),
                    label = { Text(type.displayLabel(), maxLines = 1) },
                )
            }
        }

        // 2. Giant Centered Tabular Numeric Input ($ + non-editable 0.00 placeholder)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Monto (${state.currencyCode})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val amountStyle = MaterialTheme.typography.displayMedium.asTabularNumeric().copy(
                fontSize = 44.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "$",
                    style = amountStyle.copy(color = MaterialTheme.colorScheme.primary),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.widthIn(min = 120.dp),
                ) {
                    if (draft.amountText.isEmpty()) {
                        Text(
                            text = "0.00",
                            style = amountStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            ),
                        )
                    }
                    BasicTextField(
                        value = draft.amountText,
                        onValueChange = onAmountChanged,
                        textStyle = amountStyle,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .width(IntrinsicSize.Min)
                            .widthIn(min = 120.dp)
                            .focusRequester(amountFocusRequester),
                    )
                }
            }
        }

        // 3. Concept OutlinedTextField (16.dp) + Local AI AssistChip (> 70% confidence)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft.note,
                onValueChange = onNoteChanged,
                label = { Text("Concepto o nota") },
                placeholder = { Text("Ej. Café, uber, netflix") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            state.suggestedCategory?.let { suggested ->
                AssistChip(
                    onClick = { onSuggestedCategoryApplied(suggested) },
                    shape = CircleShape,
                    label = { Text("Sugerencia IA: ${suggested.name}") },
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

        // 4. Account / Payment Source Modal Dropdown (16.dp)
        if (state.accounts.isEmpty()) {
            OutlinedButton(
                onClick = onCreateDefaultAccount,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Crear cuenta rápida (Efectivo)")
            }
        } else {
            val accountFieldTitle = when (draft.type) {
                TransactionType.TRANSFER -> "Cuenta origen"
                TransactionType.EXPENSE -> "Pagar con"
                TransactionType.INCOME -> "Cuenta destino"
            }
            val isExpenseWithCard = draft.type == TransactionType.EXPENSE && selectedCard != null
            val accountValueText = if (isExpenseWithCard) {
                "TDC · ${selectedCard.name}"
            } else {
                selectedAccount?.name ?: "Seleccionar cuenta"
            }
            val accountSubtitle = if (isExpenseWithCard) {
                "Saldo actual: ${MoneyFormatter.formatCents(selectedCard.currentBalanceCents, state.currencyCode)}"
            } else {
                selectedAccount?.let {
                    "Disponible: ${MoneyFormatter.formatCents(it.balanceCents, it.currencyCode)}"
                }
            }

            ModalDropdownField(
                label = accountFieldTitle,
                value = accountValueText,
                subtitle = accountSubtitle,
                leadingIcon = if (isExpenseWithCard) Icons.Default.CreditCard else Icons.Default.AccountBalanceWallet,
                onClick = onOpenAccountPicker,
            )
        }

        // Credit-card installment deferral (MSI / MCI) when spending on a TDC
        if (draft.type == TransactionType.EXPENSE && selectedCard != null) {
            InstallmentDeferralSection(
                draft = draft,
                currencyCode = state.currencyCode,
                onToggleDeferred = onDeferredInstallmentsToggled,
                onOpenMonthsPicker = onOpenInstallmentMonthsPicker,
                onToggleWithInterest = onInstallmentsWithInterestToggled,
                onAnnualRateChanged = onInstallmentAnnualRateChanged,
            )
        }

        // Dedicated credit-card destination modal dropdown when paying a TDC via Transfer
        if (draft.type == TransactionType.TRANSFER && state.creditCards.isNotEmpty()) {
            ModalDropdownField(
                label = "Tarjeta a pagar (opcional)",
                value = selectedCard?.let { "TDC · ${it.name}" } ?: "Ninguna (transferencia general)",
                subtitle = selectedCard?.let {
                    "Pago sin intereses: ${MoneyFormatter.formatCents(it.statementBalanceCents, state.currencyCode)}"
                },
                leadingIcon = Icons.Default.CreditCard,
                onClick = onOpenTransferCardPicker,
            )
        }

        // Category modal dropdown selector (16.dp)
        if (matchingCategories.isNotEmpty()) {
            ModalDropdownField(
                label = "Categoría",
                value = selectedCategory?.name ?: "Seleccionar categoría",
                subtitle = null,
                leadingIcon = Icons.Default.Category,
                onClick = onOpenCategoryPicker,
            )
        }

        draft.validationError?.let { errorMessage ->
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // 5. Primary 56.dp Pill Save Button (CircleShape)
        Button(
            onClick = onSaveClick,
            enabled = !draft.isSaving && state.accounts.isNotEmpty(),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(
                text = if (draft.isSaving) "Guardando..." else "Guardar movimiento",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun InstallmentDeferralSection(
    draft: QuickCaptureDraft,
    currencyCode: String,
    onToggleDeferred: (Boolean) -> Unit,
    onOpenMonthsPicker: () -> Unit,
    onToggleWithInterest: (Boolean) -> Unit,
    onAnnualRateChanged: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Diferir a meses (MSI / MCI)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Divide esta compra en mensualidades fijas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = draft.isDeferredInstallments,
                    onCheckedChange = onToggleDeferred,
                )
            }

            if (draft.isDeferredInstallments) {
                ModalDropdownField(
                    label = "Plazo",
                    value = "${draft.installmentMonths} meses",
                    subtitle = null,
                    leadingIcon = Icons.Default.CalendarMonth,
                    onClick = onOpenMonthsPicker,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !draft.installmentsWithInterest,
                        onClick = { onToggleWithInterest(false) },
                        shape = CircleShape,
                        label = { Text("Sin intereses (MSI)") },
                    )
                    FilterChip(
                        selected = draft.installmentsWithInterest,
                        onClick = { onToggleWithInterest(true) },
                        shape = CircleShape,
                        label = { Text("Con intereses (MCI)") },
                    )
                }

                if (draft.installmentsWithInterest) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Tasa de interés anual",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = draft.installmentAnnualRateText,
                            onValueChange = onAnnualRateChanged,
                            textStyle = MaterialTheme.typography.titleMedium.asTabularNumeric(),
                            placeholder = { Text("0.00") },
                            suffix = { Text("%") },
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                val parsedPrincipal = MoneyFormatter.parseAmountToCents(draft.amountText)
                val parsedRateBps = if (draft.installmentsWithInterest) {
                    draft.installmentAnnualRateText
                        .trim()
                        .replace(",", ".")
                        .toBigDecimalOrNull()
                        ?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal("250") }
                        ?.multiply(BigDecimal(100))
                        ?.setScale(0, RoundingMode.HALF_UP)
                        ?.toInt()
                } else {
                    0
                }

                if (parsedPrincipal != null && parsedRateBps != null) {
                    val preview = InstallmentCalculator.calculate(
                        principalCents = parsedPrincipal,
                        totalMonths = draft.installmentMonths,
                        annualInterestRateBps = parsedRateBps,
                    )
                    val monthlyText = MoneyFormatter.formatCents(preview.monthlyInstallmentCents, currencyCode)
                    val totalText = MoneyFormatter.formatCents(preview.totalPayableCents, currencyCode)
                    val summary = if (preview.isInterestFree) {
                        "${preview.totalMonths} mensualidades de $monthlyText (Sin intereses)"
                    } else {
                        "${preview.totalMonths} mensualidades de $monthlyText · Total: $totalText"
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstallmentMonthsPickerModal(
    selectedMonths: Int,
    onMonthsPicked: (Int) -> Unit,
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
                text = "Seleccionar plazo",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
            ) {
                items(
                    items = InstallmentCalculator.STANDARD_TERMS,
                    key = { "term_$it" },
                ) { months ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "$months meses",
                                style = MaterialTheme.typography.bodyLarge.asTabularNumeric(),
                            )
                        },
                        trailingContent = {
                            if (months == selectedMonths) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable { onMonthsPicked(months) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModalDropdownField(
    label: String,
    value: String,
    subtitle: String?,
    leadingIcon: ImageVector,
    onClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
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
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Abrir selector",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountOrCardPickerModal(
    title: String,
    accounts: List<Account>,
    creditCards: List<CreditCard>,
    selectedAccountId: String?,
    selectedCreditCardId: String?,
    currencyCode: String,
    onAccountPicked: (String) -> Unit,
    onCardPicked: (String) -> Unit,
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
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            ) {
                items(
                    items = accounts,
                    key = { "pick_acc_${it.id}" },
                ) { account ->
                    val isSelected = selectedAccountId == account.id && selectedCreditCardId == null
                    ListItem(
                        headlineContent = { Text(account.name) },
                        supportingContent = {
                            Text(
                                text = MoneyFormatter.formatCents(account.balanceCents, account.currencyCode),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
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
                        modifier = Modifier.clickable { onAccountPicked(account.id) },
                    )
                }

                if (creditCards.isNotEmpty()) {
                    item(key = "pick_cards_divider") {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Text(
                            text = "Tarjetas de crédito",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    items(
                        items = creditCards,
                        key = { "pick_card_${it.id}" },
                    ) { card ->
                        val isSelected = selectedCreditCardId == card.id
                        ListItem(
                            headlineContent = { Text(card.name) },
                            supportingContent = {
                                Text(
                                    text = "Saldo: ${MoneyFormatter.formatCents(card.currentBalanceCents, currencyCode)} / " +
                                        MoneyFormatter.formatCents(card.creditLimitCents, currencyCode),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            leadingContent = {
                                Icon(Icons.Default.CreditCard, contentDescription = null)
                            },
                            trailingContent = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Seleccionada",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                            modifier = Modifier.clickable { onCardPicked(card.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransferCreditCardPickerModal(
    creditCards: List<CreditCard>,
    selectedCreditCardId: String?,
    currencyCode: String,
    onCardPicked: (String?) -> Unit,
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
                text = "Tarjeta a pagar",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                item(key = "pick_no_card") {
                    ListItem(
                        headlineContent = { Text("Ninguna (transferencia general)") },
                        trailingContent = {
                            if (selectedCreditCardId == null) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable { onCardPicked(null) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                items(
                    items = creditCards,
                    key = { "pay_pick_card_${it.id}" },
                ) { card ->
                    val isSelected = selectedCreditCardId == card.id
                    ListItem(
                        headlineContent = { Text(card.name) },
                        supportingContent = {
                            Text(
                                text = "Pago sin intereses: ${MoneyFormatter.formatCents(card.statementBalanceCents, currencyCode)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Default.CreditCard, contentDescription = null)
                        },
                        trailingContent = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionada",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.clickable { onCardPicked(card.id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerModal(
    categories: List<Category>,
    selectedCategoryId: String?,
    onCategoryPicked: (String) -> Unit,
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
                text = "Seleccionar categoría",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            ) {
                items(
                    items = categories,
                    key = { "pick_cat_${it.id}" },
                ) { category ->
                    val isSelected = category.id == selectedCategoryId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCategoryPicked(category.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionada",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun TransactionType.displayLabel(): String = when (this) {
    TransactionType.EXPENSE -> "Gasto"
    TransactionType.INCOME -> "Ingreso"
    TransactionType.TRANSFER -> "Transferencia"
}

private fun sampleQuickCapturePreviewState(): TransactionsUiState.Success {
    val food = Category("cat-1", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
    val subs = Category("cat-2", "Suscripciones", CategoryType.EXPENSE, "subscriptions", true)
    val acc = Account("acc-1", "Débito BBVA", AccountType.CHECKING, 1_850_000L, "MXN")
    val card = CreditCard("c-1", "Nu Crédito", 2_000_000L, 480_000L, 480_000L, 48_000L, 12, 2, 5900)
    return TransactionsUiState.Success(
        transactions = emptyList(),
        accounts = listOf(acc),
        creditCards = listOf(card),
        categories = listOf(food, subs),
        categoriesById = listOf(food, subs).associateBy { it.id },
        accountsById = mapOf(acc.id to acc),
        currencyCode = "MXN",
        suggestedCategory = food,
        draft = QuickCaptureDraft(
            type = TransactionType.EXPENSE,
            amountText = "245.50",
            note = "Café y chilaquiles",
            selectedAccountId = acc.id,
            selectedCategoryId = food.id,
        ),
    )
}

@Preview(name = "Quick Capture Light", showBackground = true)
@Composable
private fun QuickCaptureLightPreview() {
    val state = sampleQuickCapturePreviewState()
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF005AC1),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8E2FF),
            secondaryContainer = Color(0xFFD8E2FF),
            background = Color(0xFFF8F9FF),
            surface = Color(0xFFF8F9FF),
            surfaceContainer = Color(0xFFECEEF4),
            outlineVariant = Color(0xFFC4C6D0),
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            QuickTransactionSheetContent(
                state = state,
                matchingCategories = state.categories,
                onTypeSelected = {},
                onAmountChanged = {},
                onNoteChanged = {},
                onOpenAccountPicker = {},
                onOpenTransferCardPicker = {},
                onOpenCategoryPicker = {},
                onOpenInstallmentMonthsPicker = {},
                onDeferredInstallmentsToggled = {},
                onInstallmentsWithInterestToggled = {},
                onInstallmentAnnualRateChanged = {},
                onSuggestedCategoryApplied = {},
                onCreateDefaultAccount = {},
                onSaveClick = {},
            )
        }
    }
}

@Preview(name = "Quick Capture Dark AMOLED", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun QuickCaptureAmoledPreview() {
    val state = sampleQuickCapturePreviewState()
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFADC6FF),
            onPrimary = Color(0xFF002E69),
            primaryContainer = Color(0xFF004494),
            secondaryContainer = Color(0xFF232A3B),
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color(0xFF121417),
            outlineVariant = Color(0xFF2C2F36),
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            QuickTransactionSheetContent(
                state = state,
                matchingCategories = state.categories,
                onTypeSelected = {},
                onAmountChanged = {},
                onNoteChanged = {},
                onOpenAccountPicker = {},
                onOpenTransferCardPicker = {},
                onOpenCategoryPicker = {},
                onOpenInstallmentMonthsPicker = {},
                onDeferredInstallmentsToggled = {},
                onInstallmentsWithInterestToggled = {},
                onInstallmentAnnualRateChanged = {},
                onSuggestedCategoryApplied = {},
                onCreateDefaultAccount = {},
                onSaveClick = {},
            )
        }
    }
}
