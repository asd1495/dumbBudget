package com.dumbbudget.feature.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.model.CreditCard
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditCardEditorBottomSheet(
    editingCard: CreditCard?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        creditLimitCents: Long,
        currentBalanceCents: Long,
        statementBalanceCents: Long,
        minimumPaymentCents: Long,
        cutoffDay: Int,
        paymentDueDay: Int,
        annualInterestRateBps: Int,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.name.orEmpty())
    }
    var creditLimitText by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.creditLimitCents.toEditableDecimalString())
    }
    var currentBalanceText by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.currentBalanceCents.toEditableDecimalString())
    }
    var statementBalanceText by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.statementBalanceCents.toEditableDecimalString())
    }
    var minimumPaymentText by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.minimumPaymentCents.toEditableDecimalString())
    }
    var cutoffDayText by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.cutoffDay?.toString().orEmpty())
    }
    var paymentDueDayText by rememberSaveable(editingCard?.id) {
        mutableStateOf(editingCard?.paymentDueDay?.toString().orEmpty())
    }
    var interestRateText by rememberSaveable(editingCard?.id) {
        mutableStateOf(
            editingCard?.annualInterestRateBps?.takeIf { it > 0 }?.let { bps ->
                BigDecimal.valueOf(bps.toLong(), 2).stripTrailingZeros().toPlainString()
            }.orEmpty(),
        )
    }

    val creditLimitCents = parseOptionalZeroAmount(creditLimitText)
    val currentBalanceCents = parseOptionalZeroAmount(currentBalanceText)
    val statementBalanceCents = parseOptionalZeroAmount(statementBalanceText)
    val minimumPaymentCents = parseOptionalZeroAmount(minimumPaymentText)
    val cutoffDay = cutoffDayText.trim().toIntOrNull()?.takeIf { it in 1..31 }
    val paymentDueDay = paymentDueDayText.trim().toIntOrNull()?.takeIf { it in 1..31 }
    val annualInterestRateBps = if (interestRateText.isBlank()) {
        0
    } else {
        MoneyFormatter.parseInterestRateToBps(interestRateText)
    }

    val canSave = name.isNotBlank() &&
        creditLimitCents != null &&
        currentBalanceCents != null &&
        statementBalanceCents != null &&
        minimumPaymentCents != null &&
        cutoffDay != null &&
        paymentDueDay != null &&
        annualInterestRateBps != null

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (editingCard == null) {
                    "Nueva tarjeta ($currencyCode)"
                } else {
                    "Editar tarjeta ($currencyCode)"
                },
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre de la tarjeta") },
                placeholder = { Text("Ej. Banamex Oro, Nu, BBVA Azul") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            AmountFieldWithPrefix(
                title = "Límite de crédito",
                value = creditLimitText,
                onValueChange = { creditLimitText = it },
                isError = creditLimitText.isNotBlank() && creditLimitCents == null,
            )

            AmountFieldWithPrefix(
                title = "Saldo actual",
                value = currentBalanceText,
                onValueChange = { currentBalanceText = it },
                isError = currentBalanceText.isNotBlank() && currentBalanceCents == null,
            )

            AmountFieldWithPrefix(
                title = "Pago para no generar intereses",
                value = statementBalanceText,
                onValueChange = { statementBalanceText = it },
                isError = statementBalanceText.isNotBlank() && statementBalanceCents == null,
            )

            AmountFieldWithPrefix(
                title = "Pago mínimo",
                value = minimumPaymentText,
                onValueChange = { minimumPaymentText = it },
                isError = minimumPaymentText.isNotBlank() && minimumPaymentCents == null,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Día de corte (1–31)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = cutoffDayText,
                        onValueChange = { cutoffDayText = it.filter(Char::isDigit).take(2) },
                        placeholder = { Text("15") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = cutoffDayText.isNotBlank() && cutoffDay == null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Día límite pago (1–31)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = paymentDueDayText,
                        onValueChange = { paymentDueDayText = it.filter(Char::isDigit).take(2) },
                        placeholder = { Text("5") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = paymentDueDayText.isNotBlank() && paymentDueDay == null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Text(
                text = "Tasa de interés anual",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = interestRateText,
                onValueChange = { interestRateText = it },
                placeholder = { Text("0.00") },
                suffix = { Text("%") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = interestRateText.isNotBlank() && annualInterestRateBps == null,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    if (!canSave) return@Button
                    onSave(
                        editingCard?.id,
                        name,
                        creditLimitCents!!,
                        currentBalanceCents!!,
                        statementBalanceCents!!,
                        minimumPaymentCents!!,
                        cutoffDay!!,
                        paymentDueDay!!,
                        annualInterestRateBps!!,
                    )
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Text(if (editingCard == null) "Guardar tarjeta" else "Actualizar tarjeta")
            }
        }
    }
}

@Composable
private fun AmountFieldWithPrefix(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            prefix = { Text("$") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            isError = isError,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun parseOptionalZeroAmount(raw: String): Long? =
    if (raw.isBlank()) 0L else MoneyFormatter.parseAmountToCents(raw, allowZero = true)

private fun Long?.toEditableDecimalString(): String =
    if (this == null || this <= 0L) {
        ""
    } else {
        MoneyFormatter.centsToBigDecimal(this).stripTrailingZeros().toPlainString()
    }
