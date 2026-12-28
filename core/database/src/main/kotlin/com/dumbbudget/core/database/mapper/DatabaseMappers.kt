package com.dumbbudget.core.database.mapper

import com.dumbbudget.core.database.entity.AccountEntity
import com.dumbbudget.core.database.entity.CategoryEntity
import com.dumbbudget.core.database.entity.CreditCardEntity
import com.dumbbudget.core.database.entity.InstallmentPlanEntity
import com.dumbbudget.core.database.entity.RecurringPaymentEntity
import com.dumbbudget.core.database.entity.TransactionEntity
import com.dumbbudget.core.database.entity.UserPreferencesEntity
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.RecurringPayment
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import com.dumbbudget.core.model.UserPreferences

fun AccountEntity.toDomain(): Account = Account(
    id = id,
    name = name,
    type = AccountType.valueOf(type),
    balanceCents = balanceCents,
    currencyCode = currencyCode,
    isActive = isActive,
)

fun Account.toEntity(): AccountEntity = AccountEntity(
    id = id,
    name = name,
    type = type.name,
    balanceCents = balanceCents,
    currencyCode = currencyCode,
    isActive = isActive,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    type = CategoryType.valueOf(type),
    iconName = iconName,
    isDefault = isDefault,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    type = type.name,
    iconName = iconName,
    isDefault = isDefault,
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    accountId = accountId,
    categoryId = categoryId,
    amountCents = amountCents,
    type = TransactionType.valueOf(type),
    note = note,
    occurredAt = occurredAt,
    creditCardId = creditCardId,
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    accountId = accountId,
    categoryId = categoryId,
    amountCents = amountCents,
    type = type.name,
    note = note,
    occurredAt = occurredAt,
    creditCardId = creditCardId,
)

fun CreditCardEntity.toDomain(): CreditCard = CreditCard(
    id = id,
    name = name,
    creditLimitCents = creditLimitCents,
    currentBalanceCents = currentBalanceCents,
    statementBalanceCents = statementBalanceCents,
    minimumPaymentCents = minimumPaymentCents,
    cutoffDay = cutoffDay,
    paymentDueDay = paymentDueDay,
    annualInterestRateBps = annualInterestRateBps,
    isActive = isActive,
)

fun CreditCard.toEntity(): CreditCardEntity = CreditCardEntity(
    id = id,
    name = name,
    creditLimitCents = creditLimitCents,
    currentBalanceCents = currentBalanceCents,
    statementBalanceCents = statementBalanceCents,
    minimumPaymentCents = minimumPaymentCents,
    cutoffDay = cutoffDay,
    paymentDueDay = paymentDueDay,
    annualInterestRateBps = annualInterestRateBps,
    isActive = isActive,
)

fun UserPreferencesEntity.toDomain(): UserPreferences = UserPreferences(
    amoledPureBlackEnabled = amoledPureBlackEnabled,
    defaultCurrencyCode = defaultCurrencyCode,
    isLocalSlmInstalled = isLocalSlmInstalled,
)

fun UserPreferences.toEntity(): UserPreferencesEntity = UserPreferencesEntity(
    id = UserPreferencesEntity.SINGLETON_ID,
    amoledPureBlackEnabled = amoledPureBlackEnabled,
    defaultCurrencyCode = defaultCurrencyCode,
    isLocalSlmInstalled = isLocalSlmInstalled,
)

fun RecurringPaymentEntity.toDomain(): RecurringPayment = RecurringPayment(
    id = id,
    name = name,
    amountCents = amountCents,
    categoryId = categoryId,
    accountId = accountId,
    creditCardId = creditCardId,
    billingDay = billingDay,
    lastProcessedYearMonth = lastProcessedYearMonth,
    isActive = isActive,
)

fun RecurringPayment.toEntity(): RecurringPaymentEntity = RecurringPaymentEntity(
    id = id,
    name = name,
    amountCents = amountCents,
    categoryId = categoryId,
    accountId = accountId,
    creditCardId = creditCardId,
    billingDay = billingDay,
    lastProcessedYearMonth = lastProcessedYearMonth,
    isActive = isActive,
)

fun InstallmentPlanEntity.toDomain(): InstallmentPlan = InstallmentPlan(
    id = id,
    creditCardId = creditCardId,
    transactionId = transactionId,
    description = description,
    principalCents = principalCents,
    totalPayableCents = totalPayableCents,
    firstInstallmentCents = firstInstallmentCents,
    monthlyInstallmentCents = monthlyInstallmentCents,
    totalMonths = totalMonths,
    paidMonths = paidMonths,
    annualInterestRateBps = annualInterestRateBps,
    startYearMonth = startYearMonth,
    isActive = isActive,
)

fun InstallmentPlan.toEntity(): InstallmentPlanEntity = InstallmentPlanEntity(
    id = id,
    creditCardId = creditCardId,
    transactionId = transactionId,
    description = description,
    principalCents = principalCents,
    totalPayableCents = totalPayableCents,
    firstInstallmentCents = firstInstallmentCents,
    monthlyInstallmentCents = monthlyInstallmentCents,
    totalMonths = totalMonths,
    paidMonths = paidMonths,
    annualInterestRateBps = annualInterestRateBps,
    startYearMonth = startYearMonth,
    isActive = isActive,
)
