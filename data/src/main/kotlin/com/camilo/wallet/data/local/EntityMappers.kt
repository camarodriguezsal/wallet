package com.camilo.wallet.data.local

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.AutoContributionFundingMode
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.AutoContributionTriggerType
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.ContributionFrequency
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.domain.model.InstitutionRoutingMode
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.MerchantMemoryRule
import com.camilo.wallet.domain.model.MonitoredAppConfig
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.ParsedNotificationIntent
import com.camilo.wallet.domain.model.SubAccountSuggestionStatus
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType

private fun List<String>.toPipe(): String = filter { it.isNotBlank() }.joinToString("|")
private fun String.fromPipe(): List<String> = if (isBlank()) emptyList() else split("|").filter { it.isNotBlank() }

fun InstitutionEntity.toDomain() = FinancialInstitution(
    id = id,
    institutionKey = institutionKey,
    name = name,
    countryCode = countryCode,
    linkedPackageNames = linkedPackagesPipe.fromPipe(),
    smsSenders = smsSendersPipe.fromPipe(),
    routingMode = runCatching { InstitutionRoutingMode.valueOf(routingMode) }
        .getOrDefault(InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS),
    colorHex = colorHex,
    iconKey = iconKey,
    sortOrder = sortOrder
)

fun FinancialInstitution.toEntity() = InstitutionEntity(
    id = id,
    institutionKey = institutionKey,
    name = name,
    countryCode = countryCode,
    linkedPackagesPipe = linkedPackageNames.toPipe(),
    smsSendersPipe = smsSenders.toPipe(),
    routingMode = routingMode.name,
    colorHex = colorHex,
    iconKey = iconKey,
    sortOrder = sortOrder
)

fun AccountEntity.toDomain() = Account(
    id = id,
    institutionId = institutionId,
    parentAccountId = parentAccountId,
    name = name,
    type = runCatching { AccountType.valueOf(type) }.getOrDefault(AccountType.SAVINGS),
    currency = CurrencyCode.fromCodeOrNull(currency) ?: CurrencyCode.COP,
    accountNumberHint = accountNumberHint,
    initialBalanceMinor = initialBalanceMinor,
    creditLimitMinor = creditLimitMinor,
    colorHex = colorHex,
    isArchived = isArchived,
    sortOrder = sortOrder
)

fun Account.toEntity() = AccountEntity(
    id = id,
    institutionId = institutionId,
    parentAccountId = parentAccountId,
    name = name,
    type = type.name,
    currency = currency.name,
    accountNumberHint = accountNumberHint,
    initialBalanceMinor = initialBalanceMinor,
    creditLimitMinor = creditLimitMinor,
    colorHex = colorHex,
    isArchived = isArchived,
    sortOrder = sortOrder
)

fun SubAccountSuggestionEntity.toDomain() = DiscoveredSubAccountSuggestion(
    id = id,
    institutionId = institutionId,
    institutionName = institutionName,
    extractedDigits = extractedDigits,
    inferredType = runCatching { AccountType.valueOf(inferredType) }.getOrDefault(AccountType.SAVINGS),
    inferredCurrency = CurrencyCode.fromCodeOrNull(inferredCurrency) ?: CurrencyCode.COP,
    sampleNotificationText = sampleNotificationText,
    occurrenceCount = occurrenceCount,
    status = runCatching { SubAccountSuggestionStatus.valueOf(status) }.getOrDefault(SubAccountSuggestionStatus.PENDING),
    createdAccountId = createdAccountId,
    firstSeenEpochMillis = firstSeenEpochMillis
)

fun DiscoveredSubAccountSuggestion.toEntity() = SubAccountSuggestionEntity(
    id = id,
    institutionId = institutionId,
    institutionName = institutionName,
    extractedDigits = extractedDigits,
    inferredType = inferredType.name,
    inferredCurrency = inferredCurrency.name,
    sampleNotificationText = sampleNotificationText,
    occurrenceCount = occurrenceCount,
    status = status.name,
    createdAccountId = createdAccountId,
    firstSeenEpochMillis = firstSeenEpochMillis
)

fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    type = runCatching { CategoryType.valueOf(type) }.getOrDefault(CategoryType.EXPENSE),
    iconKey = iconKey,
    colorHex = colorHex,
    seedKeywords = seedKeywordsPipe.fromPipe()
)

fun Category.toEntity() = CategoryEntity(
    id = id,
    name = name,
    type = type.name,
    iconKey = iconKey,
    colorHex = colorHex,
    seedKeywordsPipe = seedKeywords.toPipe()
)

fun TransactionEntity.toDomain(): LedgerTransaction {
    val origCur = CurrencyCode.fromCodeOrNull(originalCurrency) ?: CurrencyCode.COP
    val acctCur = CurrencyCode.fromCodeOrNull(accountCurrency) ?: origCur
    val destCur = CurrencyCode.fromCodeOrNull(destinationCurrency)
    val destMoney = if (destinationAmountMinor != null && destCur != null) {
        Money(destinationAmountMinor, destCur)
    } else {
        null
    }
    return LedgerTransaction(
        id = id,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        originalMoney = Money(originalAmountMinor, origCur),
        accountMoney = Money(accountAmountMinor, acctCur),
        txToAccountRate = txToAccountRate,
        accountId = accountId,
        institutionId = institutionId,
        destinationAccountId = destinationAccountId,
        destinationMoney = destMoney,
        categoryId = categoryId,
        merchantName = merchantName,
        note = note,
        timestampEpochMillis = timestampEpochMillis,
        dateIso = dateIso,
        lifecycleStatus = runCatching { TransactionLifecycleStatus.valueOf(lifecycleStatus) }
            .getOrDefault(TransactionLifecycleStatus.APPROVED),
        pairedReversalNotificationId = pairedReversalNotificationId,
        source = runCatching { TransactionSource.valueOf(source) }.getOrDefault(TransactionSource.MANUAL),
        linkedNotificationIds = linkedNotificationIdsPipe.fromPipe(),
        autoContributionRuleId = autoContributionRuleId
    )
}

fun LedgerTransaction.toEntity() = TransactionEntity(
    id = id,
    type = type.name,
    originalAmountMinor = originalMoney.amountMinor,
    originalCurrency = originalMoney.currency.name,
    accountAmountMinor = accountMoney.amountMinor,
    accountCurrency = accountMoney.currency.name,
    txToAccountRate = txToAccountRate,
    accountId = accountId,
    institutionId = institutionId,
    destinationAccountId = destinationAccountId,
    destinationAmountMinor = destinationMoney?.amountMinor,
    destinationCurrency = destinationMoney?.currency?.name,
    categoryId = categoryId,
    merchantName = merchantName,
    note = note,
    timestampEpochMillis = timestampEpochMillis,
    dateIso = dateIso,
    lifecycleStatus = lifecycleStatus.name,
    pairedReversalNotificationId = pairedReversalNotificationId,
    source = source.name,
    linkedNotificationIdsPipe = linkedNotificationIds.toPipe(),
    autoContributionRuleId = autoContributionRuleId
)

fun NotificationRecordEntity.toDomain(): NotificationRecord {
    val money = if (extractedAmountMinor != null && extractedCurrency != null) {
        val cur = CurrencyCode.fromCodeOrNull(extractedCurrency) ?: CurrencyCode.COP
        Money(extractedAmountMinor, cur)
    } else {
        null
    }
    return NotificationRecord(
        id = id,
        packageName = packageName,
        appDisplayName = appDisplayName,
        title = title,
        body = body,
        postedAtEpochMillis = postedAtEpochMillis,
        processingStatus = runCatching { NotificationProcessingStatus.valueOf(processingStatus) }
            .getOrDefault(NotificationProcessingStatus.PENDING_REVIEW),
        extractedMoney = money,
        extractedMerchant = extractedMerchant,
        extractedDigits = extractedDigits,
        inferredAccountType = inferredAccountType?.let { runCatching { AccountType.valueOf(it) }.getOrNull() },
        suggestedIntent = suggestedIntent?.let { runCatching { ParsedNotificationIntent.valueOf(it) }.getOrNull() },
        suggestedInstitutionId = suggestedInstitutionId,
        suggestedAccountId = suggestedAccountId,
        suggestedDestinationAccountId = suggestedDestinationAccountId,
        suggestedCategoryId = suggestedCategoryId,
        candidateReversalTxIds = candidateReversalTxIdsPipe.fromPipe(),
        confidence = confidence,
        matchedRuleId = matchedRuleId,
        linkedTransactionId = linkedTransactionId
    )
}

fun NotificationRecord.toEntity() = NotificationRecordEntity(
    id = id,
    packageName = packageName,
    appDisplayName = appDisplayName,
    title = title,
    body = body,
    postedAtEpochMillis = postedAtEpochMillis,
    processingStatus = processingStatus.name,
    extractedAmountMinor = extractedMoney?.amountMinor,
    extractedCurrency = extractedMoney?.currency?.name,
    extractedMerchant = extractedMerchant,
    extractedDigits = extractedDigits,
    inferredAccountType = inferredAccountType?.name,
    suggestedIntent = suggestedIntent?.name,
    suggestedInstitutionId = suggestedInstitutionId,
    suggestedAccountId = suggestedAccountId,
    suggestedDestinationAccountId = suggestedDestinationAccountId,
    suggestedCategoryId = suggestedCategoryId,
    candidateReversalTxIdsPipe = candidateReversalTxIds.toPipe(),
    confidence = confidence,
    matchedRuleId = matchedRuleId,
    linkedTransactionId = linkedTransactionId
)

fun MonitoredAppEntity.toDomain() = MonitoredAppConfig(
    packageName = packageName,
    displayName = displayName,
    isEnabled = isEnabled,
    isLikelyFinancialOrSms = isLikelyFinancialOrSms,
    linkedInstitutionId = linkedInstitutionId
)

fun MonitoredAppConfig.toEntity() = MonitoredAppEntity(
    packageName = packageName,
    displayName = displayName,
    isEnabled = isEnabled,
    isLikelyFinancialOrSms = isLikelyFinancialOrSms,
    linkedInstitutionId = linkedInstitutionId
)

fun MerchantRuleEntity.toDomain() = MerchantMemoryRule(
    normalizedMerchant = normalizedMerchant,
    categoryId = categoryId,
    preferredAccountId = preferredAccountId,
    confirmationsCount = confirmationsCount
)

fun MerchantMemoryRule.toEntity() = MerchantRuleEntity(
    normalizedMerchant = normalizedMerchant,
    categoryId = categoryId,
    preferredAccountId = preferredAccountId,
    confirmationsCount = confirmationsCount
)

fun ExchangeRateEntity.toDomain(): ExchangeRateQuote? {
    val base = CurrencyCode.fromCodeOrNull(baseCurrency) ?: return null
    val target = CurrencyCode.fromCodeOrNull(targetCurrency) ?: return null
    return ExchangeRateQuote(
        dateIso = dateIso,
        baseCurrency = base,
        targetCurrency = target,
        rate = rate,
        provider = provider,
        fetchedAtEpochMillis = fetchedAtEpochMillis
    )
}

fun ExchangeRateQuote.toEntity() = ExchangeRateEntity(
    dateIso = dateIso,
    baseCurrency = baseCurrency.name,
    targetCurrency = targetCurrency.name,
    rate = rate,
    provider = provider,
    fetchedAtEpochMillis = fetchedAtEpochMillis
)

fun AutoContributionRuleEntity.toDomain(): AutoContributionRule {
    val fixedCur = CurrencyCode.fromCodeOrNull(fixedCurrency) ?: CurrencyCode.COP
    val goalCur = CurrencyCode.fromCodeOrNull(targetGoalCurrency)
    val goalMoney = if (targetGoalAmountMinor != null && goalCur != null && targetGoalAmountMinor > 0L) {
        Money(targetGoalAmountMinor, goalCur)
    } else {
        null
    }
    return AutoContributionRule(
        id = id,
        name = name,
        isEnabled = isEnabled,
        targetAccountId = targetAccountId,
        fundingMode = runCatching { AutoContributionFundingMode.valueOf(fundingMode) }
            .getOrDefault(AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER),
        sourceAccountId = sourceAccountId,
        incomeCategoryId = incomeCategoryId,
        triggerType = runCatching { AutoContributionTriggerType.valueOf(triggerType) }
            .getOrDefault(AutoContributionTriggerType.SCHEDULED_CALENDAR),
        frequency = runCatching { ContributionFrequency.valueOf(frequency) }
            .getOrDefault(ContributionFrequency.BIWEEKLY_15_AND_END),
        dayOfMonth = dayOfMonth,
        dayOfWeek = dayOfWeek,
        customIntervalDays = customIntervalDays,
        fixedMoney = Money(fixedAmountMinor, fixedCur),
        nextExecutionDateIso = nextExecutionDateIso,
        lastExecutedDateIso = lastExecutedDateIso,
        incomeTriggerAccountId = incomeTriggerAccountId,
        incomeTriggerCategoryId = incomeTriggerCategoryId,
        minIncomeAmountMinor = minIncomeAmountMinor,
        calculationMode = runCatching { IncomeAmountCalculationMode.valueOf(calculationMode) }
            .getOrDefault(IncomeAmountCalculationMode.PERCENTAGE),
        percentageValue = percentageValue,
        targetGoalMoney = goalMoney,
        totalContributedInTargetMinor = totalContributedInTargetMinor
    )
}

fun AutoContributionRule.toEntity() = AutoContributionRuleEntity(
    id = id,
    name = name,
    isEnabled = isEnabled,
    targetAccountId = targetAccountId,
    fundingMode = fundingMode.name,
    sourceAccountId = sourceAccountId,
    incomeCategoryId = incomeCategoryId,
    triggerType = triggerType.name,
    frequency = frequency.name,
    dayOfMonth = dayOfMonth,
    dayOfWeek = dayOfWeek,
    customIntervalDays = customIntervalDays,
    fixedAmountMinor = fixedMoney.amountMinor,
    fixedCurrency = fixedMoney.currency.name,
    nextExecutionDateIso = nextExecutionDateIso,
    lastExecutedDateIso = lastExecutedDateIso,
    incomeTriggerAccountId = incomeTriggerAccountId,
    incomeTriggerCategoryId = incomeTriggerCategoryId,
    minIncomeAmountMinor = minIncomeAmountMinor,
    calculationMode = calculationMode.name,
    percentageValue = percentageValue,
    targetGoalAmountMinor = targetGoalMoney?.amountMinor,
    targetGoalCurrency = targetGoalMoney?.currency?.name,
    totalContributedInTargetMinor = totalContributedInTargetMinor
)
