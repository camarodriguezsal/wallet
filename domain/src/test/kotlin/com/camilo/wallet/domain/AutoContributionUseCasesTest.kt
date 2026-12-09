package com.camilo.wallet.domain

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.AutoContributionFundingMode
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.AutoContributionTriggerType
import com.camilo.wallet.domain.model.ContributionFrequency
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.RawNotificationInput
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.usecase.ContributionScheduleCalculator
import com.camilo.wallet.domain.usecase.EvaluateScheduledContributionsUseCase
import com.camilo.wallet.domain.usecase.NotificationProcessResult
import com.camilo.wallet.domain.usecase.ProcessIncomingNotificationUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class AutoContributionUseCasesTest {

    private lateinit var ledgerRepo: FakeWalletLedgerRepository
    private lateinit var fxRepo: FakeExchangeRateRepository
    private lateinit var settingsRepo: FakeSettingsRepository
    private lateinit var evaluateScheduled: EvaluateScheduledContributionsUseCase
    private lateinit var processNotification: ProcessIncomingNotificationUseCase

    @BeforeEach
    fun setUp() {
        ledgerRepo = FakeWalletLedgerRepository()
        fxRepo = FakeExchangeRateRepository()
        settingsRepo = FakeSettingsRepository(CurrencyCode.COP)
        evaluateScheduled = EvaluateScheduledContributionsUseCase(ledgerRepo, fxRepo)
        processNotification = ProcessIncomingNotificationUseCase(ledgerRepo, fxRepo, settingsRepo)
    }

    @Test
    fun `calculates biweekly 15-and-end-of-month and short-month February schedules accurately`() {
        val biweeklyRule = AutoContributionRule(
            id = "r1",
            name = "Ahorro Quincenal",
            targetAccountId = "acct_global_nu_co",
            frequency = ContributionFrequency.BIWEEKLY_15_AND_END
        )
        val afterDec15 = ContributionScheduleCalculator.computeNextDateAfter(
            LocalDate.of(2026, 12, 15), biweeklyRule
        )
        assertThat(afterDec15).isEqualTo(LocalDate.of(2026, 12, 31))

        val afterDec31 = ContributionScheduleCalculator.computeNextDateAfter(
            LocalDate.of(2026, 12, 31), biweeklyRule
        )
        assertThat(afterDec31).isEqualTo(LocalDate.of(2027, 1, 15))

        val monthly31Rule = AutoContributionRule(
            id = "r2",
            name = "Ahorro Fin de Mes",
            targetAccountId = "acct_global_nu_co",
            frequency = ContributionFrequency.MONTHLY_ON_DAY,
            dayOfMonth = 31
        )
        val afterJan31 = ContributionScheduleCalculator.computeNextDateAfter(
            LocalDate.of(2027, 1, 31), monthly31Rule
        )
        assertThat(afterJan31).isEqualTo(LocalDate.of(2027, 2, 28))
    }

    @Test
    fun `executes multi-currency scheduled contribution idempotently from COP account to USD account`() = runTest {
        ledgerRepo.ensureSeeded()
        ledgerRepo.upsertAccount(
            Account(
                id = "acct_usd_savings",
                name = "Bolsillo Dólares",
                type = AccountType.SAVINGS,
                currency = CurrencyCode.USD
            )
        )
        // 1 USD = 4,200 COP
        val rule = AutoContributionRule(
            id = "rule_usd_monthly",
            name = "Aporte mensual USD",
            targetAccountId = "acct_usd_savings",
            fundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
            sourceAccountId = "acct_global_bancolombia",
            triggerType = AutoContributionTriggerType.SCHEDULED_CALENDAR,
            frequency = ContributionFrequency.BIWEEKLY_15_AND_END,
            fixedMoney = Money(5_000L, CurrencyCode.USD), // USD 50.00
            nextExecutionDateIso = "2026-12-15"
        )
        ledgerRepo.upsertAutoContributionRule(rule)

        // Evaluate on Dec 16 -> catches up Dec 15 and advances nextExecutionDateIso to Dec 31
        val created = evaluateScheduled(today = LocalDate.of(2026, 12, 16))
        assertThat(created).hasSize(1)
        val tx = created.first()
        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.source).isEqualTo(TransactionSource.AUTO_CONTRIBUTION)
        assertThat(tx.originalMoney).isEqualTo(Money(5_000L, CurrencyCode.USD))
        // Deducted COP 210.000 from Bancolombia, credited USD 50.00 to Bolsillo Dólares
        assertThat(tx.accountMoney).isEqualTo(Money(21_000_000L, CurrencyCode.COP))
        assertThat(tx.destinationMoney).isEqualTo(Money(5_000L, CurrencyCode.USD))

        val updatedRule = ledgerRepo.getAutoContributionRulesSnapshot().first()
        assertThat(updatedRule.nextExecutionDateIso).isEqualTo("2026-12-31")
        assertThat(updatedRule.totalContributedInTargetMinor).isEqualTo(5_000L)

        // Re-running on same day is 100% idempotent (0 new transactions)
        val rerun = evaluateScheduled(today = LocalDate.of(2026, 12, 16))
        assertThat(rerun).hasSize(0)
        assertThat(ledgerRepo.getTransactionsSnapshot()).hasSize(1)
    }

    @Test
    fun `triggers automatic percentage savings on payroll notification without infinite loops`() = runTest {
        ledgerRepo.ensureSeeded()
        // Rule: Whenever income arrives on Bancolombia, move 10% to Nu Colombia!
        ledgerRepo.upsertAutoContributionRule(
            AutoContributionRule(
                id = "rule_pay_yourself_first",
                name = "10% de Nómina a Cajita Nu",
                targetAccountId = "acct_global_nu_co",
                fundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
                sourceAccountId = "acct_global_bancolombia",
                triggerType = AutoContributionTriggerType.ON_INCOME_RECEIVED,
                incomeTriggerAccountId = "acct_global_bancolombia",
                calculationMode = IncomeAmountCalculationMode.PERCENTAGE,
                percentageValue = 10.0
            )
        )

        val dec15MorningMs = LocalDate.of(2026, 12, 15)
            .atTime(8, 30)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        // Payroll notification arrives for $4.000.000 COP!
        val res = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia le informa un pago de nomina por $4.000.000,00 en su cuenta *5511",
                postedAtEpochMillis = dec15MorningMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(res.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)

        // Ledger must have exactly 2 transactions:
        // 1) INCOME $4.000.000 on Bancolombia
        // 2) AUTO_CONTRIBUTION TRANSFER $400.000 (10%) from Bancolombia -> Nu Colombia
        val txs = ledgerRepo.getTransactionsSnapshot()
        assertThat(txs).hasSize(2)
        val autoSavingsTx = txs.first { it.source == TransactionSource.AUTO_CONTRIBUTION }
        assertThat(autoSavingsTx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(autoSavingsTx.accountId).isEqualTo("acct_global_bancolombia")
        assertThat(autoSavingsTx.destinationAccountId).isEqualTo("acct_global_nu_co")
        assertThat(autoSavingsTx.accountMoney).isEqualTo(Money(40_000_000L, CurrencyCode.COP)) // $400.000
    }

    @Test
    fun `reconciles bidirectionally within 24h when bank notification arrives after or before scheduled contribution`() = runTest {
        ledgerRepo.ensureSeeded()

        // --- SCENARIO A: Scheduled rule runs FIRST at 09:00, Bank notification arrives at 15:00 ---
        ledgerRepo.upsertAutoContributionRule(
            AutoContributionRule(
                id = "rule_quincena_nequi",
                name = "Aporte a Nequi",
                targetAccountId = "acct_global_nequi",
                fundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
                sourceAccountId = "acct_global_bancolombia",
                triggerType = AutoContributionTriggerType.SCHEDULED_CALENDAR,
                frequency = ContributionFrequency.BIWEEKLY_15_AND_END,
                fixedMoney = Money(30_000_000L, CurrencyCode.COP), // $300.000
                nextExecutionDateIso = "2026-12-15"
            )
        )

        evaluateScheduled(today = LocalDate.of(2026, 12, 15))
        assertThat(ledgerRepo.getTransactionsSnapshot()).hasSize(1)

        val dec15AfternoonMs = LocalDate.of(2026, 12, 15)
            .atTime(15, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val bankPushAfter = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia: Transferencia exitosa por $300.000,00 a NEQUI desde cta *5511",
                postedAtEpochMillis = dec15AfternoonMs
            )
        ) as NotificationProcessResult.Recorded

        // Merged into the scheduled auto-contribution instead of double-counting!
        assertThat(bankPushAfter.notification.processingStatus).isEqualTo(NotificationProcessingStatus.MERGED_DUPLICATE)
        assertThat(ledgerRepo.getTransactionsSnapshot()).hasSize(1)

        // --- SCENARIO B: Bank notification arrives FIRST at 06:30 on Dec 31, scheduled rule runs later on Dec 31 ---
        val dec31EarlyMorningMs = LocalDate.of(2026, 12, 31)
            .atTime(6, 30)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val bankPushBefore = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia: Transferencia exitosa por $300.000,00 a NEQUI desde cta *5511",
                postedAtEpochMillis = dec31EarlyMorningMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(bankPushBefore.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(ledgerRepo.getTransactionsSnapshot()).hasSize(2) // Dec 15 + Dec 31

        // Now scheduled job runs later on Dec 31 -> detects existing Dec 31 transfer, links it & advances to 2027-01-15!
        evaluateScheduled(today = LocalDate.of(2026, 12, 31))
        assertThat(ledgerRepo.getTransactionsSnapshot()).hasSize(2) // Still only 2 total!
        val updatedRule = ledgerRepo.getAutoContributionRulesSnapshot().first { it.id == "rule_quincena_nequi" }
        assertThat(updatedRule.nextExecutionDateIso).isEqualTo("2027-01-15")
        assertThat(updatedRule.incomeCategoryId).isEqualTo(null)
    }

    @Test
    fun `respects chosen weekday for WEEKLY rules and explicit future start date for CUSTOM_DAYS`() = runTest {
        ledgerRepo.ensureSeeded()

        // 1. Weekly rule on Wednesday (dayOfWeek = 3) computed from Monday 2026-12-07 -> starts 2026-12-09
        val initialWed = com.camilo.wallet.domain.usecase.ContributionScheduleCalculator.computeInitialDateOnOrAfter(
            today = LocalDate.of(2026, 12, 7),
            frequency = ContributionFrequency.WEEKLY,
            dayOfMonth = 1,
            dayOfWeek = 3
        )
        assertThat(initialWed).isEqualTo(LocalDate.of(2026, 12, 9))

        // 2. CUSTOM_DAYS every 10 days starting on 2026-12-20 -> does NOT fire on Dec 15, fires on Dec 20, next = Dec 30
        val customRule = AutoContributionRule(
            id = "rule_custom_10d",
            name = "Ahorro cada 10 días",
            targetAccountId = "acct_global_lulo",
            fundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
            sourceAccountId = "acct_global_bancolombia",
            triggerType = AutoContributionTriggerType.SCHEDULED_CALENDAR,
            frequency = ContributionFrequency.CUSTOM_DAYS,
            customIntervalDays = 10,
            fixedMoney = Money(10_000_000L, CurrencyCode.COP),
            nextExecutionDateIso = "2026-12-20"
        )
        ledgerRepo.upsertAutoContributionRule(customRule)

        val beforeStart = evaluateScheduled(today = LocalDate.of(2026, 12, 15))
        assertThat(beforeStart).hasSize(0)

        val onStart = evaluateScheduled(today = LocalDate.of(2026, 12, 20))
        assertThat(onStart).hasSize(1)
        val afterStartRule = ledgerRepo.getAutoContributionRulesSnapshot().first { it.id == "rule_custom_10d" }
        assertThat(afterStartRule.nextExecutionDateIso).isEqualTo("2026-12-30")
    }
}
