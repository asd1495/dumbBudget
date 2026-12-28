package com.dumbbudget.feature.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.common.ui.asTabularNumeric
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.RecurringPayment

private enum class ActiveRecurringPicker {
    NONE,
    PAYMENT_SOURCE,
    CATEGORY,
}

private const val DEFAULT_SUBSCRIPTIONS_CATEGORY_ID = "00000000-0000-4000-8000-000000000009"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringPaymentEditorBottomSheet(
    editingPayment: RecurringPayment?,
    cards: List<CreditCard>,
    accounts: List<Account>,
    categories: List<Category>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        amountCents: Long,
        categoryId: String,
        accountId: String,
        creditCardId: String?,
        billingDay: Int,
        applyThisMonthNow: Boolean,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expenseCategories = categories.filter { it.type == CategoryType.EXPENSE }
    val defaultCategoryId = expenseCategories
        .firstOrNull { it.id == DEFAULT_SUBSCRIPTIONS_CATEGORY_ID }
        ?.id
        ?: expenseCategories.firstOrNull()?.id.orEmpty()

    var name by rememberSaveable(editingPayment?.id) {
        mutableStateOf(editingPayment?.name.orEmpty())
    }
    var amountText by rememberSaveable(editingPayment?.id) {
        mutableStateOf(editingPayment?.let { centsToInput(it.amountCents) }.orEmpty())
    }
    var billingDayText by rememberSaveable(editingPayment?.id) {
        mutableStateOf((editingPayment?.billingDay ?: 1).toString())
    }
    var selectedCardId by rememberSaveable(editingPayment?.id) {
        mutableStateOf(
            if (editingPayment != null) {
                editingPayment.creditCardId
            } else {
                cards.firstOrNull()?.id
            },
        )
    }
    var selectedAccountId by rememberSaveable(editingPayment?.id) {
        mutableStateOf(
            editingPayment?.accountId ?: accounts.firstOrNull()?.id.orEmpty(),
        )
    }
    var selectedCategoryId by rememberSaveable(editingPayment?.id) {
        mutableStateOf(editingPayment?.categoryId ?: defaultCategoryId)
    }
    var applyThisMonthNow by rememberSaveable(editingPayment?.id) {
        mutableStateOf(false)
    }
    var activePicker by rememberSaveable { mutableStateOf(ActiveRecurringPicker.NONE) }

    val parsedAmount = MoneyFormatter.parseAmountToCents(amountText)
    val parsedBillingDay = billingDayText.trim().toIntOrNull()?.takeIf { it in 1..31 }
    val selectedCard = cards.firstOrNull { it.id == selectedCardId }
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val selectedCategory = expenseCategories.firstOrNull { it.id == selectedCategoryId }

    val hasValidSource = selectedCard != null || selectedAccount != null
    val canSave = name.isNotBlank() &&
        parsedAmount != null &&
        parsedBillingDay != null &&
        hasValidSource &&
        selectedCategoryId.isNotBlank()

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
                text = if (editingPayment == null) {
                    "Nuevo pago recurrente ($currencyCode)"
                } else {
                    "Editar pago recurrente"
                },
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Servicio o suscripción") },
                placeholder = { Text("Ej. Netflix, Spotify, Apple Music") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Monto mensual",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    textStyle = MaterialTheme.typography.titleLarge.asTabularNumeric(),
                    prefix = { Text("$") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = amountText.isNotBlank() && parsedAmount == null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = billingDayText,
                onValueChange = { billingDayText = it },
                label = { Text("Día de cargo mensual (1-31)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = billingDayText.isNotBlank() && parsedBillingDay == null,
                modifier = Modifier.fillMaxWidth(),
            )

            val sourceValue = when {
                selectedCard != null -> "TDC · ${selectedCard.name}"
                selectedAccount != null -> selectedAccount.name
                else -> "Seleccionar tarjeta o cuenta"
            }
            val sourceSubtitle = when {
                selectedCard != null ->
                    "Saldo actual: ${MoneyFormatter.formatCents(selectedCard.currentBalanceCents, currencyCode)}"
                selectedAccount != null ->
                    "Disponible: ${MoneyFormatter.formatCents(selectedAccount.balanceCents, selectedAccount.currencyCode)}"
                else -> "Agrega una tarjeta o cuenta primero"
            }

            RecurringDropdownField(
                label = "Domiciliado en",
                value = sourceValue,
                subtitle = sourceSubtitle,
                leadingIcon = if (selectedCard != null) Icons.Default.CreditCard else Icons.Default.AccountBalanceWallet,
                onClick = { activePicker = ActiveRecurringPicker.PAYMENT_SOURCE },
            )

            if (expenseCategories.isNotEmpty()) {
                RecurringDropdownField(
                    label = "Categoría",
                    value = selectedCategory?.name ?: "Seleccionar categoría",
                    subtitle = null,
                    leadingIcon = Icons.Default.Category,
                    onClick = { activePicker = ActiveRecurringPicker.CATEGORY },
                )
            }

            if (editingPayment == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aplicar cargo de este mes ahora",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = "Cada mes siguiente se registrará automáticamente en el día de cargo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = applyThisMonthNow,
                        onCheckedChange = { applyThisMonthNow = it },
                    )
                }
            }

            Button(
                onClick = {
                    val cents = parsedAmount ?: return@Button
                    val day = parsedBillingDay ?: return@Button
                    onSave(
                        editingPayment?.id,
                        name,
                        cents,
                        selectedCategoryId,
                        selectedAccount?.id ?: accounts.firstOrNull()?.id.orEmpty(),
                        selectedCard?.id,
                        day,
                        applyThisMonthNow,
                    )
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Text(if (editingPayment == null) "Guardar pago recurrente" else "Guardar cambios")
            }
        }
    }

    when (activePicker) {
        ActiveRecurringPicker.NONE -> Unit

        ActiveRecurringPicker.PAYMENT_SOURCE -> {
            DomiciliationPickerModal(
                cards = cards,
                accounts = accounts,
                selectedCardId = selectedCardId,
                selectedAccountId = selectedAccountId,
                currencyCode = currencyCode,
                onCardPicked = { cardId ->
                    selectedCardId = cardId
                    activePicker = ActiveRecurringPicker.NONE
                },
                onAccountPicked = { accountId ->
                    selectedCardId = null
                    selectedAccountId = accountId
                    activePicker = ActiveRecurringPicker.NONE
                },
                onDismiss = { activePicker = ActiveRecurringPicker.NONE },
            )
        }

        ActiveRecurringPicker.CATEGORY -> {
            RecurringCategoryPickerModal(
                categories = expenseCategories,
                selectedCategoryId = selectedCategoryId,
                onCategoryPicked = { catId ->
                    selectedCategoryId = catId
                    activePicker = ActiveRecurringPicker.NONE
                },
                onDismiss = { activePicker = ActiveRecurringPicker.NONE },
            )
        }
    }
}

@Composable
private fun RecurringDropdownField(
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
                            style = MaterialTheme.typography.bodySmall,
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
private fun DomiciliationPickerModal(
    cards: List<CreditCard>,
    accounts: List<Account>,
    selectedCardId: String?,
    selectedAccountId: String?,
    currencyCode: String,
    onCardPicked: (String) -> Unit,
    onAccountPicked: (String) -> Unit,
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
                text = "Domiciliar en",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            ) {
                if (cards.isNotEmpty()) {
                    item(key = "dom_cards_header") {
                        Text(
                            text = "Tarjetas de crédito",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    items(
                        items = cards,
                        key = { "dom_card_${it.id}" },
                    ) { card ->
                        val isSelected = selectedCardId == card.id
                        ListItem(
                            headlineContent = { Text(card.name) },
                            supportingContent = {
                                Text(
                                    "Saldo: ${MoneyFormatter.formatCents(card.currentBalanceCents, currencyCode)} / " +
                                        MoneyFormatter.formatCents(card.creditLimitCents, currencyCode),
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

                if (accounts.isNotEmpty()) {
                    if (cards.isNotEmpty()) {
                        item(key = "dom_accounts_divider") {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                    item(key = "dom_accounts_header") {
                        Text(
                            text = "Cuentas (Débito / Efectivo)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    items(
                        items = accounts,
                        key = { "dom_acc_${it.id}" },
                    ) { account ->
                        val isSelected = selectedCardId == null && selectedAccountId == account.id
                        ListItem(
                            headlineContent = { Text(account.name) },
                            supportingContent = {
                                Text(MoneyFormatter.formatCents(account.balanceCents, account.currencyCode))
                            },
                            leadingContent = {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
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
                            modifier = Modifier.clickable { onAccountPicked(account.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecurringCategoryPickerModal(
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
                    key = { "rec_cat_${it.id}" },
                ) { category ->
                    val isSelected = category.id == selectedCategoryId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCategoryPicked(category.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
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

private fun centsToInput(cents: Long): String {
    val major = cents / 100L
    val minor = kotlin.math.abs(cents % 100L)
    return if (minor == 0L) major.toString() else "$major.${minor.toString().padStart(2, '0')}"
}
