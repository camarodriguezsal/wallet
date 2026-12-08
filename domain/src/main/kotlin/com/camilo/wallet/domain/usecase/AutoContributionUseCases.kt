package com.camilo.wallet.domain.usecase

import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AutoContributionFundingMode
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.AutoContributionTriggerType
import com.camilo.wallet.domain.model.ContributionFrequency
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

object ContributionScheduleCalculator {

    /**
     * Computes the next scheduled date STRICTLY AFTER [executedDate].
     */
    fun computeNextDateAfter(
        executedDate: LocalDate,
        rule: AutoContributionRule
    ): LocalDate {
        return when (rule.frequency) {
            ContributionFrequency.DAILY -> executedDate.plusDays(1)

            ContributionFrequency.WEEKLY -> {
                val dow = DayOfWeek.of(rule.dayOfWeek.coerceIn(1, 7))
                executedDate.with(TemporalAdjusters.next(dow))
            }

            ContributionFrequency.BIWEEKLY_15_AND_END -> {
                val ym = YearMonth.from(executedDate)
                when {
                    executedDate.dayOfMonth < 15 -> executedDate.withDayOfMonth(15)
                    executedDate.dayOfMonth < ym.lengthOfMonth() -> ym.atEndOfMonth()
                    else -> executedDate.plusMonths(1).withDayOfMonth(15)
                }
            }

            ContributionFrequency.MONTHLY_ON_DAY -> {
                val nextYm = YearMonth.from(executedDate).plusMonths(1)
                val clampedDay = minOf(rule.dayOfMonth.coerceIn(1, 31), nextYm.lengthOfMonth())
                nextYm.atDay(clampedDay)
            }

            ContributionFrequency.CUSTOM_DAYS -> {
                executedDate.plusDays(rule.customIntervalDays.coerceAtLeast(1).toLong())
            }
        }
    }

    /**
     * Computes the initial execution date ON OR AFTER [today] when creating a rule.
     */
    fun computeInitialDateOnOrAfter(
        today: LocalDate,
        frequency: ContributionFrequency,
        dayOfMonth: Int,
        dayOfWeek: Int
    ): LocalDate {
        return when (frequency) {
            ContributionFrequency.DAILY,
            ContributionFrequency.CUSTOM_DAYS -> today

            ContributionFrequency.WEEKLY -> {
                val dow = DayOfWeek.of(dayOfWeek.coerceIn(1, 7))
                today.with(TemporalAdjusters.nextOrSame(dow))
            }

            ContributionFrequency.BIWEEKLY_15_AND_END -> {
                val ym = YearMonth.from(today)
                when {
                    today.dayOfMonth <= 15 -> today.withDayOfMonth(15)
                    else -> ym.atEndOfMonth()
                }
            }

            ContributionFrequency.MONTHLY_ON_DAY -> {
                val ym = YearMonth.from(today)
                val targetThisMonth = ym.atDay(minOf(dayOfMonth.coerceIn(1, 31), ym.lengthOfMonth()))
                if (!targetThisMonth.isBefore(today)) {
                    targetThisMonth
                } else {
                    val nextYm = ym.plusMonths(1)
                    nextYm.atDay(minOf(dayOfMonth.coerceIn(1, 31), nextYm.lengthOfMonth()))
                }
            }
        }
    }
}

/**
 * Evaluates all active SCHEDULED_CALENDAR rules due up to [today], with bidirectional ±24h
 * anti-duplicate reconciliation against real bank notifications that may have arrived earlier!
 */
class EvaluateScheduledContributionsUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository
) {

    suspend operator fun invoke(
        today: LocalDate = LocalDate.now()
    ): List<LedgerTransaction> {
        ledgerRepository.ensureSeeded()

        val rules = ledgerRepository.getAutoContributionRulesSnapshot()
            .filter { it.isEnabled && it.triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR }
        if (rules.isEmpty()) return emptyList()

        val accountsById = ledgerRepository.getAccountsSnapshot()
            .filter { !it.isArchived }
            .associateBy { it.id }
        var currentTransactions = ledgerRepository.getTransactionsSnapshot()
        val createdOrLinked = mutableListOf<LedgerTransaction>()

        for (rule in rules) {
            if (rule.fixedMoney.amountMinor <= 0L) continue
            val targetAccount = accountsById[rule.targetAccountId] ?: continue
            val sourceAccount = if (rule.fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER) {
                val src = rule.sourceAccountId?.let { accountsById[it] } ?: continue
                if (src.id == targetAccount.id) continue
                src
            } else {
                null
            }

            var currentRule = rule
            var nextDate = runCatching { LocalDate.parse(currentRule.nextExecutionDateIso) }.getOrNull()
                ?: ContributionScheduleCalculator.computeInitialDateOnOrAfter(
                    today, currentRule.frequency, currentRule.dayOfMonth, currentRule.dayOfWeek
                )

            var safetyIterations = 0
            var ruleModified = false

            while (!nextDate.isAfter(today) && safetyIterations < MAX_CATCH_UP_CYCLES) {
                safetyIterations++
                val scheduledDateIso = nextDate.toString()
                val scheduledNoonMs = nextDate.atTime(9, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val deterministicTxId = "tx_auto_${currentRule.id}_$scheduledDateIso"

                // 1. Idempotency check: already generated for this exact (rule, date)?
                val alreadyGenerated = currentTransactions.any { it.id == deterministicTxId }
                if (!alreadyGenerated) {
                    // 2. Anti-duplicate check: did a real bank notification already record this movement (±24h)?
                    val existingBankTx = findAlreadyNotifiedMatchingTx(
                        rule = currentRule,
                        targetAccount = targetAccount,
                        sourceAccount = sourceAccount,
                        scheduledDateIso = scheduledDateIso,
                        scheduledNoonMs = scheduledNoonMs,
                        transactions = currentTransactions
                    )

                    if (existingBankTx != null) {
                        val creditedMinor = when (existingBankTx.type) {
                            TransactionType.TRANSFER -> existingBankTx.destinationMoney?.amountMinor
                                ?: existingBankTx.accountMoney.amountMinor
                            else -> existingBankTx.accountMoney.amountMinor
                        }
                        val upgradedTx = if (
                            currentRule.fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER &&
                            sourceAccount != null &&
                            existingBankTx.type != TransactionType.TRANSFER
                        ) {
                            // Bank only sent a debit on sourceAccount or credit on targetAccount -> upgrade to full TRANSFER!
                            val rateToSrc = exchangeRateRepository.getRate(
                                currentRule.fixedMoney.currency, sourceAccount.currency, scheduledDateIso
                            )
                            val rateToTarget = exchangeRateRepository.getRate(
                                currentRule.fixedMoney.currency, targetAccount.currency, scheduledDateIso
                            )
                            val targetMoney = currentRule.fixedMoney.convertTo(targetAccount.currency, rateToTarget)
                            existingBankTx.copy(
                                type = TransactionType.TRANSFER,
                                accountId = sourceAccount.id,
                                institutionId = sourceAccount.institutionId,
                                accountMoney = currentRule.fixedMoney.convertTo(sourceAccount.currency, rateToSrc),
                                txToAccountRate = rateToSrc,
                                destinationAccountId = targetAccount.id,
                                destinationMoney = targetMoney,
                                categoryId = null,
                                autoContributionRuleId = currentRule.id,
                                note = listOf(existingBankTx.note, "Conciliado con aporte '${currentRule.name}'")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                            )
                        } else {
                            existingBankTx.copy(
                                autoContributionRuleId = currentRule.id,
                                note = listOf(existingBankTx.note, "Conciliado con aporte '${currentRule.name}'")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                            )
                        }
                        ledgerRepository.upsertTransaction(upgradedTx)
                        currentTransactions = currentTransactions.filterNot { it.id == upgradedTx.id } + upgradedTx
                        createdOrLinked.add(upgradedTx)
                        currentRule = currentRule.copy(
                            totalContributedInTargetMinor = currentRule.totalContributedInTargetMinor + creditedMinor
                        )
                    } else {
                        // 3. Execute scheduled contribution transaction!
                        val built = buildContributionTransaction(
                            txId = deterministicTxId,
                            rule = currentRule,
                            contributionMoney = currentRule.fixedMoney,
                            targetAccount = targetAccount,
                            sourceAccount = sourceAccount,
                            dateIso = scheduledDateIso,
                            timestampMs = scheduledNoonMs
                        )
                        ledgerRepository.upsertTransaction(built.first)
                        currentTransactions = currentTransactions + built.first
                        createdOrLinked.add(built.first)
                        currentRule = currentRule.copy(
                            totalContributedInTargetMinor = currentRule.totalContributedInTargetMinor + built.second
                        )
                    }
                }

                val newNextDate = ContributionScheduleCalculator.computeNextDateAfter(nextDate, currentRule)
                currentRule = currentRule.copy(
                    lastExecutedDateIso = scheduledDateIso,
                    nextExecutionDateIso = newNextDate.toString()
                )
                nextDate = newNextDate
                ruleModified = true
            }

            if (ruleModified) {
                ledgerRepository.upsertAutoContributionRule(currentRule)
            }
        }

        return createdOrLinked
    }

    private suspend fun findAlreadyNotifiedMatchingTx(
        rule: AutoContributionRule,
        targetAccount: Account,
        sourceAccount: Account?,
        scheduledDateIso: String,
        scheduledNoonMs: Long,
        transactions: List<LedgerTransaction>
    ): LedgerTransaction? {
        val rateToTarget = exchangeRateRepository.getRate(
            rule.fixedMoney.currency, targetAccount.currency, scheduledDateIso
        )
        val expectedTargetMinor = rule.fixedMoney.convertTo(targetAccount.currency, rateToTarget).amountMinor
        val expectedSourceMinor = if (sourceAccount != null) {
            val rateToSrc = exchangeRateRepository.getRate(
                rule.fixedMoney.currency, sourceAccount.currency, scheduledDateIso
            )
            rule.fixedMoney.convertTo(sourceAccount.currency, rateToSrc).amountMinor
        } else {
            null
        }

        return transactions.firstOrNull { tx ->
            if (tx.lifecycleStatus != TransactionLifecycleStatus.APPROVED) return@firstOrNull false
            if (tx.autoContributionRuleId != null) return@firstOrNull false
            if (abs(tx.timestampEpochMillis - scheduledNoonMs) > RECONCILE_WINDOW_24H_MS &&
                tx.dateIso != scheduledDateIso
            ) {
                return@firstOrNull false
            }

            when (rule.fundingMode) {
                AutoContributionFundingMode.EXTERNAL_INCOME -> {
                    tx.type == TransactionType.INCOME &&
                        tx.accountId == targetAccount.id &&
                        withinTolerance(tx.accountMoney.amountMinor, expectedTargetMinor)
                }
                AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER -> {
                    val srcId = sourceAccount?.id ?: return@firstOrNull false
                    val isMatchingTransfer = tx.type == TransactionType.TRANSFER &&
                        tx.accountId == srcId &&
                        (tx.destinationAccountId == null || tx.destinationAccountId == targetAccount.id) &&
                        withinTolerance(tx.accountMoney.amountMinor, expectedSourceMinor ?: expectedTargetMinor)
                    val isMatchingDebitOnSource = tx.type == TransactionType.EXPENSE &&
                        tx.accountId == srcId &&
                        expectedSourceMinor != null &&
                        withinTolerance(tx.accountMoney.amountMinor, expectedSourceMinor)
                    val isMatchingCreditOnTarget = tx.type == TransactionType.INCOME &&
                        tx.accountId == targetAccount.id &&
                        withinTolerance(tx.accountMoney.amountMinor, expectedTargetMinor)

                    isMatchingTransfer || isMatchingDebitOnSource || isMatchingCreditOnTarget
                }
            }
        }
    }

    private suspend fun buildContributionTransaction(
        txId: String,
        rule: AutoContributionRule,
        contributionMoney: Money,
        targetAccount: Account,
        sourceAccount: Account?,
        dateIso: String,
        timestampMs: Long
    ): Pair<LedgerTransaction, Long> {
        return if (rule.fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER && sourceAccount != null) {
            val rateToSource = exchangeRateRepository.getRate(
                contributionMoney.currency, sourceAccount.currency, dateIso
            )
            val rateToTarget = exchangeRateRepository.getRate(
                contributionMoney.currency, targetAccount.currency, dateIso
            )
            val sourceMoney = contributionMoney.convertTo(sourceAccount.currency, rateToSource)
            val destMoney = contributionMoney.convertTo(targetAccount.currency, rateToTarget)

            val tx = LedgerTransaction(
                id = txId,
                type = TransactionType.TRANSFER,
                originalMoney = contributionMoney,
                accountMoney = sourceMoney,
                txToAccountRate = rateToSource,
                accountId = sourceAccount.id,
                institutionId = sourceAccount.institutionId,
                destinationAccountId = targetAccount.id,
                destinationMoney = destMoney,
                categoryId = null,
                merchantName = "Aporte automático: ${rule.name}",
                note = "${sourceAccount.name} → ${targetAccount.name}",
                timestampEpochMillis = timestampMs,
                dateIso = dateIso,
                lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                source = TransactionSource.AUTO_CONTRIBUTION,
                autoContributionRuleId = rule.id
            )
            tx to destMoney.amountMinor
        } else {
            val rateToTarget = exchangeRateRepository.getRate(
                contributionMoney.currency, targetAccount.currency, dateIso
            )
            val targetMoney = contributionMoney.convertTo(targetAccount.currency, rateToTarget)
            val tx = LedgerTransaction(
                id = txId,
                type = TransactionType.INCOME,
                originalMoney = contributionMoney,
                accountMoney = targetMoney,
                txToAccountRate = rateToTarget,
                accountId = targetAccount.id,
                institutionId = targetAccount.institutionId,
                categoryId = rule.incomeCategoryId ?: DefaultCatalog.CAT_SALARY,
                merchantName = "Aporte automático: ${rule.name}",
                note = "Abono periódico programado",
                timestampEpochMillis = timestampMs,
                dateIso = dateIso,
                lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                source = TransactionSource.AUTO_CONTRIBUTION,
                autoContributionRuleId = rule.id
            )
            tx to targetMoney.amountMinor
        }
    }

    private fun withinTolerance(actualMinor: Long, expectedMinor: Long, ratio: Double = 0.035): Boolean {
        if (actualMinor == expectedMinor) return true
        val base = maxOf(expectedMinor, 1L).toDouble()
        return abs(actualMinor - expectedMinor).toDouble() / base <= ratio
    }

    companion object {
        private const val MAX_CATCH_UP_CYCLES = 24
        private const val RECONCILE_WINDOW_24H_MS = 24L * 3_600_000L
    }
}

/**
 * Reacts whenever a genuine external INCOME transaction is approved, automatically setting aside
 * the configured percentage (%) or fixed amount into the target savings account/sub-account!
 */
class TriggerIncomeBasedContributionsUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository
) {

    suspend operator fun invoke(incomeTx: LedgerTransaction): List<LedgerTransaction> {
        // Strict loop guard: only react to non-auto-contribution APPROVED INCOME transactions!
        if (incomeTx.type != TransactionType.INCOME ||
            incomeTx.lifecycleStatus != TransactionLifecycleStatus.APPROVED ||
            incomeTx.source == TransactionSource.AUTO_CONTRIBUTION ||
            incomeTx.autoContributionRuleId != null
        ) {
            return emptyList()
        }

        val matchingRules = ledgerRepository.getAutoContributionRulesSnapshot().filter { rule ->
            rule.isEnabled &&
                rule.triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED &&
                (rule.incomeTriggerAccountId == null || rule.incomeTriggerAccountId == incomeTx.accountId) &&
                (rule.incomeTriggerCategoryId == null || rule.incomeTriggerCategoryId == incomeTx.categoryId) &&
                incomeTx.accountMoney.amountMinor >= rule.minIncomeAmountMinor
        }
        if (matchingRules.isEmpty()) return emptyList()

        val accountsById = ledgerRepository.getAccountsSnapshot()
            .filter { !it.isArchived }
            .associateBy { it.id }
        val existingTxs = ledgerRepository.getTransactionsSnapshot()
        val generated = mutableListOf<LedgerTransaction>()

        for (rule in matchingRules) {
            val deterministicId = "tx_auto_inc_${rule.id}_${incomeTx.id}"
            if (existingTxs.any { it.id == deterministicId }) continue

            val targetAccount = accountsById[rule.targetAccountId] ?: continue
            val contributionMoney = when (rule.calculationMode) {
                IncomeAmountCalculationMode.PERCENTAGE -> {
                    val pct = (rule.percentageValue.coerceIn(0.1, 100.0)) / 100.0
                    val minor = (incomeTx.originalMoney.amountMinor * pct).roundToLong()
                    Money(minor, incomeTx.originalMoney.currency)
                }
                IncomeAmountCalculationMode.FIXED_AMOUNT -> rule.fixedMoney
            }
            if (contributionMoney.amountMinor <= 0L) continue

            if (rule.fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER) {
                // Default source is the account that just received the income (or explicit sourceAccountId)
                val sourceAccount = (rule.sourceAccountId?.let { accountsById[it] })
                    ?: accountsById[incomeTx.accountId]
                    ?: continue
                if (sourceAccount.id == targetAccount.id) continue

                val rateToSource = exchangeRateRepository.getRate(
                    contributionMoney.currency, sourceAccount.currency, incomeTx.dateIso
                )
                val rateToTarget = exchangeRateRepository.getRate(
                    contributionMoney.currency, targetAccount.currency, incomeTx.dateIso
                )
                val sourceMoney = contributionMoney.convertTo(sourceAccount.currency, rateToSource)
                val destMoney = contributionMoney.convertTo(targetAccount.currency, rateToTarget)

                val autoTx = LedgerTransaction(
                    id = deterministicId,
                    type = TransactionType.TRANSFER,
                    originalMoney = contributionMoney,
                    accountMoney = sourceMoney,
                    txToAccountRate = rateToSource,
                    accountId = sourceAccount.id,
                    institutionId = sourceAccount.institutionId,
                    destinationAccountId = targetAccount.id,
                    destinationMoney = destMoney,
                    categoryId = null,
                    merchantName = "Auto-ahorro: ${rule.name}",
                    note = if (rule.calculationMode == IncomeAmountCalculationMode.PERCENTAGE) {
                        "${rule.percentageValue}% de '${incomeTx.merchantName}'"
                    } else {
                        "Aporte por ingreso '${incomeTx.merchantName}'"
                    },
                    timestampEpochMillis = incomeTx.timestampEpochMillis + 1_000L,
                    dateIso = incomeTx.dateIso,
                    lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                    source = TransactionSource.AUTO_CONTRIBUTION,
                    autoContributionRuleId = rule.id
                )
                ledgerRepository.upsertTransaction(autoTx)
                ledgerRepository.upsertAutoContributionRule(
                    rule.copy(
                        lastExecutedDateIso = incomeTx.dateIso,
                        totalContributedInTargetMinor = rule.totalContributedInTargetMinor + destMoney.amountMinor
                    )
                )
                generated.add(autoTx)
            } else {
                val rateToTarget = exchangeRateRepository.getRate(
                    contributionMoney.currency, targetAccount.currency, incomeTx.dateIso
                )
                val targetMoney = contributionMoney.convertTo(targetAccount.currency, rateToTarget)
                val autoTx = LedgerTransaction(
                    id = deterministicId,
                    type = TransactionType.INCOME,
                    originalMoney = contributionMoney,
                    accountMoney = targetMoney,
                    txToAccountRate = rateToTarget,
                    accountId = targetAccount.id,
                    institutionId = targetAccount.institutionId,
                    categoryId = rule.incomeCategoryId ?: DefaultCatalog.CAT_INVESTMENTS,
                    merchantName = "Aporte automático: ${rule.name}",
                    note = "Disparado por ingreso '${incomeTx.merchantName}'",
                    timestampEpochMillis = incomeTx.timestampEpochMillis + 1_000L,
                    dateIso = incomeTx.dateIso,
                    lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                    source = TransactionSource.AUTO_CONTRIBUTION,
                    autoContributionRuleId = rule.id
                )
                ledgerRepository.upsertTransaction(autoTx)
                ledgerRepository.upsertAutoContributionRule(
                    rule.copy(
                        lastExecutedDateIso = incomeTx.dateIso,
                        totalContributedInTargetMinor = rule.totalContributedInTargetMinor + targetMoney.amountMinor
                    )
                )
                generated.add(autoTx)
            }
        }

        return generated
    }
}

/**
 * Executes a single contribution on-demand ("Aportar ahora") for any rule.
 */
class ExecuteAutoContributionNowUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository
) {
    suspend operator fun invoke(
        ruleId: String,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): LedgerTransaction? {
        val rule = ledgerRepository.getAutoContributionRulesSnapshot()
            .firstOrNull { it.id == ruleId } ?: return null
        if (rule.fixedMoney.amountMinor <= 0L) return null

        val accountsById = ledgerRepository.getAccountsSnapshot().associateBy { it.id }
        val targetAccount = accountsById[rule.targetAccountId] ?: return null
        val dateIso = ProcessIncomingNotificationUseCase.epochMillisToLocalDateIso(nowEpochMillis)
        val rateToTarget = exchangeRateRepository.getRate(
            rule.fixedMoney.currency, targetAccount.currency, dateIso
        )
        val targetMoney = rule.fixedMoney.convertTo(targetAccount.currency, rateToTarget)

        val tx = if (rule.fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER) {
            val sourceAccount = rule.sourceAccountId?.let { accountsById[it] } ?: return null
            if (sourceAccount.id == targetAccount.id) return null
            val rateToSource = exchangeRateRepository.getRate(
                rule.fixedMoney.currency, sourceAccount.currency, dateIso
            )
            val sourceMoney = rule.fixedMoney.convertTo(sourceAccount.currency, rateToSource)
            LedgerTransaction(
                id = "tx_auto_manual_${UUID.randomUUID()}",
                type = TransactionType.TRANSFER,
                originalMoney = rule.fixedMoney,
                accountMoney = sourceMoney,
                txToAccountRate = rateToSource,
                accountId = sourceAccount.id,
                institutionId = sourceAccount.institutionId,
                destinationAccountId = targetAccount.id,
                destinationMoney = targetMoney,
                merchantName = "Aporte automático: ${rule.name}",
                note = "${sourceAccount.name} → ${targetAccount.name}",
                timestampEpochMillis = nowEpochMillis,
                dateIso = dateIso,
                lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                source = TransactionSource.AUTO_CONTRIBUTION,
                autoContributionRuleId = rule.id
            )
        } else {
            LedgerTransaction(
                id = "tx_auto_manual_${UUID.randomUUID()}",
                type = TransactionType.INCOME,
                originalMoney = rule.fixedMoney,
                accountMoney = targetMoney,
                txToAccountRate = rateToTarget,
                accountId = targetAccount.id,
                institutionId = targetAccount.institutionId,
                categoryId = rule.incomeCategoryId ?: DefaultCatalog.CAT_SALARY,
                merchantName = "Aporte automático: ${rule.name}",
                note = "Ejecución inmediata",
                timestampEpochMillis = nowEpochMillis,
                dateIso = dateIso,
                lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                source = TransactionSource.AUTO_CONTRIBUTION,
                autoContributionRuleId = rule.id
            )
        }

        ledgerRepository.upsertTransaction(tx)
        ledgerRepository.upsertAutoContributionRule(
            rule.copy(
                lastExecutedDateIso = dateIso,
                totalContributedInTargetMinor = rule.totalContributedInTargetMinor + targetMoney.amountMinor
            )
        )
        return tx
    }
}
