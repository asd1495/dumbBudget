package com.dumbbudget.feature.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.TransactionType

/**
 * Reusable global host for the < 3-click Quick Transaction ModalBottomSheet.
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
    onSuggestedCategoryApplied: (Category) -> Unit,
    onCreateDefaultAccount: () -> Unit,
    onSaveClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val amountFocusRequester = remember { FocusRequester() }
    val draft = state.draft

    LaunchedEffect(Unit) {
        amountFocusRequester.requestFocus()
    }
    val matchingCategories = state.categories.filter { category ->
        when (draft.type) {
            TransactionType.INCOME -> category.type == CategoryType.INCOME
            TransactionType.EXPENSE -> category.type == CategoryType.EXPENSE
            TransactionType.TRANSFER -> category.type == CategoryType.TRANSFER
        }
    }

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
                text = "Captura rápida (${state.currencyCode})",
                style = MaterialTheme.typography.titleLarge,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = draft.type == type,
                        onClick = { onTypeSelected(type) },
                        label = { Text(type.displayLabel()) },
                    )
                }
            }

            Text(
                text = "Monto",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = draft.amountText,
                onValueChange = onAmountChanged,
                prefix = { Text("$") },
                placeholder = { Text("0.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = draft.validationError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocusRequester),
            )

            OutlinedTextField(
                value = draft.note,
                onValueChange = onNoteChanged,
                label = { Text("Nota o concepto (opcional)") },
                placeholder = { Text("Ej. Café, gasolina, súper") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            state.suggestedCategory?.let { suggested ->
                AssistChip(
                    onClick = { onSuggestedCategoryApplied(suggested) },
                    label = { Text("Sugerencia: ${suggested.name}") },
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

            if (state.accounts.isEmpty()) {
                OutlinedButton(
                    onClick = onCreateDefaultAccount,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Crear cuenta rápida (Efectivo)")
                }
            } else {
                Text(
                    text = if (draft.type == TransactionType.TRANSFER) "Cuenta origen" else "Cuenta",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = state.accounts,
                        key = { it.id },
                    ) { account ->
                        val selected = draft.selectedAccountId == account.id &&
                            (draft.type != TransactionType.EXPENSE || draft.selectedCreditCardId == null)
                        FilterChip(
                            selected = selected,
                            onClick = { onAccountSelected(account.id) },
                            label = { Text(account.name) },
                        )
                    }

                    if (draft.type == TransactionType.EXPENSE && state.creditCards.isNotEmpty()) {
                        items(
                            items = state.creditCards,
                            key = { "card_${it.id}" },
                        ) { card ->
                            val selected = draft.selectedCreditCardId == card.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onCreditCardSelected(if (selected) null else card.id)
                                },
                                label = { Text("TDC · ${card.name}") },
                            )
                        }
                    }
                }

                if (draft.type == TransactionType.TRANSFER && state.creditCards.isNotEmpty()) {
                    Text(
                        text = "Tarjeta a pagar (opcional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            items = state.creditCards,
                            key = { "pay_card_${it.id}" },
                        ) { card ->
                            val selected = draft.selectedCreditCardId == card.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onCreditCardSelected(if (selected) null else card.id)
                                },
                                label = { Text("TDC · ${card.name}") },
                            )
                        }
                    }
                }
            }

            if (matchingCategories.isNotEmpty()) {
                Text(
                    text = "Categoría",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = matchingCategories,
                        key = { it.id },
                    ) { category ->
                        FilterChip(
                            selected = draft.selectedCategoryId == category.id,
                            onClick = { onCategorySelected(category.id) },
                            label = { Text(category.name) },
                        )
                    }
                }
            }

            draft.validationError?.let { errorMessage ->
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = onSaveClick,
                enabled = !draft.isSaving && state.accounts.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (draft.isSaving) "Guardando..." else "Guardar movimiento")
            }
        }
    }
}

private fun TransactionType.displayLabel(): String = when (this) {
    TransactionType.EXPENSE -> "Gasto"
    TransactionType.INCOME -> "Ingreso"
    TransactionType.TRANSFER -> "Transferencia"
}
