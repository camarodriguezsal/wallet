package com.camilo.wallet.presentation

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.AutoContributionFundingMode
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.AutoContributionTriggerType
import com.camilo.wallet.domain.model.BalanceTrendPeriod
import com.camilo.wallet.domain.model.CashFlowPeriod
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.ContributionFrequency
import com.camilo.wallet.domain.model.DashboardWidgetId
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.MerchantMemoryRule
import com.camilo.wallet.domain.model.MonitoredAppConfig
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.nlp.BuiltInRulePacks
import com.camilo.wallet.domain.nlp.CountryRulePack
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.InstalledAppInfo
import com.camilo.wallet.domain.repository.InstalledAppsProvider
import com.camilo.wallet.domain.repository.LedgerBackupService
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import com.camilo.wallet.domain.usecase.ApproveNotificationDraftUseCase
import com.camilo.wallet.domain.usecase.ObserveDashboardSummaryUseCase
import com.camilo.wallet.domain.usecase.ProcessIncomingNotificationUseCase
import com.camilo.wallet.domain.usecase.RecordManualTransactionUseCase
import com.camilo.wallet.domain.usecase.ResolveSubAccountSuggestionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `simulating notifications and changing Base Currency updates ViewModel state reactively`() = runTest {
        val ledgerRepo = InMemoryViewModelTestLedgerRepo()
        val settingsRepo = InMemoryViewModelTestSettingsRepo()
        val fxRepo = InMemoryViewModelTestFxRepo()
        val appsProvider = object : InstalledAppsProvider {
            override suspend fun getInstalledApps(): List<InstalledAppInfo> = listOf(
                InstalledAppInfo("com.todo1.mobile", "Bancolombia", true)
            )
            override fun isNotificationListenerEnabled(): Boolean = true
        }
        val backupService = object : LedgerBackupService {
            override suspend fun exportFullBackupJson(): String = "{}"
            override suspend fun importFullBackupJson(jsonPayload: String): Result<Int> = Result.success(0)
            override suspend fun exportTransactionsCsv(): String = "Fecha,Monto"
        }

        val viewModel = WalletViewModel(
            ledgerRepository = ledgerRepo,
            exchangeRateRepository = fxRepo,
            settingsRepository = settingsRepo,
            installedAppsProvider = appsProvider,
            backupService = backupService,
            observeDashboardSummary = ObserveDashboardSummaryUseCase(ledgerRepo, fxRepo, settingsRepo),
            processIncomingNotification = ProcessIncomingNotificationUseCase(ledgerRepo, fxRepo, settingsRepo),
            approveNotificationDraft = ApproveNotificationDraftUseCase(ledgerRepo, fxRepo),
            resolveSubAccountSuggestion = ResolveSubAccountSuggestionUseCase(ledgerRepo),
            recordManualTransaction = RecordManualTransactionUseCase(ledgerRepo, fxRepo)
        )

        viewModel.uiState.test {
            val ready = awaitItem()
            assertThat(ready.isLoading).isFalse()
            assertThat(ready.isNotificationAccessGranted).isTrue()
            assertThat(ready.baseCurrency).isEqualTo(CurrencyCode.COP)

            // Record manual multi-currency payment: USD 10.00 from Bancolombia Global (COP) at rate 4200.0
            viewModel.onAction(
                WalletAction.RecordManualTransaction(
                    type = TransactionType.EXPENSE,
                    originalMoney = Money(1_000L, CurrencyCode.USD),
                    accountId = "acct_global_bancolombia",
                    destinationAccountId = null,
                    categoryId = DefaultCatalog.CAT_SHOPPING,
                    merchantName = "AMAZON",
                    note = "Compra internacional",
                    customRateToAccount = null
                )
            )

            val afterTx = expectMostRecentItem()
            assertThat(afterTx.allTransactions).hasSize(1)
            assertThat(afterTx.allTransactions.first().originalMoney).isEqualTo(Money(1_000L, CurrencyCode.USD))
            assertThat(afterTx.allTransactions.first().accountMoney).isEqualTo(Money(4_200_000L, CurrencyCode.COP))

            // Switch base currency to USD dynamically
            viewModel.onAction(WalletAction.ChangeBaseCurrency(CurrencyCode.USD))
            val inUsd = expectMostRecentItem()
            assertThat(inUsd.baseCurrency).isEqualTo(CurrencyCode.USD)
            assertThat(inUsd.dashboard).isNotNull()
            assertThat(inUsd.dashboard!!.currentMonthExpenseInBase).isEqualTo(Money(1_000L, CurrencyCode.USD))

            // Create an ON_INCOME_RECEIVED 10% auto-contribution rule -> simulate payroll notification!
            viewModel.onAction(
                WalletAction.CreateAutoContributionRule(
                    name = "10% Ahorro Nu",
                    targetAccountId = "acct_global_nu_co",
                    fundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
                    sourceAccountId = "acct_global_bancolombia",
                    incomeCategoryId = null,
                    triggerType = AutoContributionTriggerType.ON_INCOME_RECEIVED,
                    frequency = ContributionFrequency.BIWEEKLY_15_AND_END,
                    dayOfMonth = 15,
                    customIntervalDays = 15,
                    fixedMoney = Money.zero(CurrencyCode.COP),
                    executeFirstTodayIfCalendar = false,
                    incomeTriggerAccountId = "acct_global_bancolombia",
                    incomeTriggerCategoryId = null,
                    calculationMode = IncomeAmountCalculationMode.PERCENTAGE,
                    percentageValue = 10.0,
                    targetGoalMoney = Money(100_000_000L, CurrencyCode.COP)
                )
            )
            viewModel.onAction(
                WalletAction.SimulateNotification(
                    packageName = "com.todo1.mobile",
                    appDisplayName = "Bancolombia",
                    title = "Bancolombia",
                    body = "Bancolombia le informa un pago de nomina por $2.000.000,00 en su cuenta *5511"
                )
            )

            val afterAutoSavings = expectMostRecentItem()
            assertThat(afterAutoSavings.autoContributionRules).hasSize(1)
            // 1 Amazon purchase + 1 Payroll income + 1 Auto-savings 10% transfer = 3 transactions!
            assertThat(afterAutoSavings.allTransactions).hasSize(3)

            // Test custom category creation, CashFlowPeriod + BalanceTrendPeriod.THIS_WEEK, and multi-delete notifications
            val initialCatCount = afterAutoSavings.categories.size
            viewModel.onAction(WalletAction.CreateCategory("Mascotas", CategoryType.EXPENSE, 0xFF2E7D32L))
            val afterCatCreate = expectMostRecentItem()
            assertThat(afterCatCreate.categories).hasSize(initialCatCount + 1)
            val createdCat = afterCatCreate.categories.first { it.name == "Mascotas" }
            // Reorder so the new custom category is #1!
            val reorderedIds = listOf(createdCat.id) + afterCatCreate.categories.filter { it.id != createdCat.id }.map { it.id }
            viewModel.onAction(WalletAction.ReorderCategories(reorderedIds))
            val afterCatReorder = expectMostRecentItem()
            assertThat(afterCatReorder.categories.first().id).isEqualTo(createdCat.id)

            viewModel.onAction(WalletAction.DeleteCategory(createdCat.id, createdCat.name))
            val afterCatDelete = expectMostRecentItem()
            assertThat(afterCatDelete.categories).hasSize(initialCatCount)

            viewModel.onAction(WalletAction.ChangeCashFlowPeriod(CashFlowPeriod.THIS_WEEK))
            viewModel.onAction(WalletAction.ChangeBalanceTrendPeriod(BalanceTrendPeriod.THIS_WEEK))
            val afterPeriods = expectMostRecentItem()
            assertThat(afterPeriods.dashboard!!.cashFlowPeriod).isEqualTo(CashFlowPeriod.THIS_WEEK)
            assertThat(afterPeriods.dashboard!!.balanceTrendPeriod).isEqualTo(BalanceTrendPeriod.THIS_WEEK)

            val notifIds = afterPeriods.allNotifications.map { it.id }
            if (notifIds.isNotEmpty()) {
                viewModel.onAction(WalletAction.DeleteNotifications(notifIds))
                val afterNotifDelete = expectMostRecentItem()
                assertThat(afterNotifDelete.allNotifications).hasSize(0)
            }

            val txIds = afterPeriods.allTransactions.take(2).map { it.id }
            viewModel.onAction(WalletAction.DeleteTransactions(txIds))
            val afterBulkTxDelete = expectMostRecentItem()
            assertThat(afterBulkTxDelete.allTransactions).hasSize(1)

            cancelAndIgnoreRemainingEvents()
        }
    }
}

private class InMemoryViewModelTestLedgerRepo : WalletLedgerRepository {
    private val institutions = MutableStateFlow(DefaultCatalog.defaultColombianInstitutions)
    private val accounts = MutableStateFlow(
        DefaultCatalog.defaultColombianInstitutions.map { inst ->
            Account(
                id = "acct_global_${inst.institutionKey}",
                institutionId = inst.id,
                name = "${inst.name} (Global)",
                type = AccountType.GLOBAL_INSTITUTION,
                currency = CurrencyCode.COP
            )
        }
    )
    private val suggestions = MutableStateFlow<List<DiscoveredSubAccountSuggestion>>(emptyList())
    private val categories = MutableStateFlow(DefaultCatalog.categories)
    private val transactions = MutableStateFlow<List<LedgerTransaction>>(emptyList())
    private val notifications = MutableStateFlow<List<NotificationRecord>>(emptyList())
    private val apps = MutableStateFlow<List<MonitoredAppConfig>>(emptyList())
    private val autoRules = MutableStateFlow<List<AutoContributionRule>>(emptyList())

    override fun observeInstitutions(): Flow<List<FinancialInstitution>> = institutions
    override fun observeAccounts(): Flow<List<Account>> = accounts
    override fun observeSubAccountSuggestions(): Flow<List<DiscoveredSubAccountSuggestion>> = suggestions
    override fun observeCategories(): Flow<List<Category>> = categories
    override fun observeTransactions(): Flow<List<LedgerTransaction>> = transactions
    override fun observeNotifications(): Flow<List<NotificationRecord>> = notifications
    override fun observePendingReviewNotifications(): Flow<List<NotificationRecord>> =
        notifications.map { l -> l.filter { it.processingStatus == NotificationProcessingStatus.PENDING_REVIEW } }
    override fun observeMonitoredApps(): Flow<List<MonitoredAppConfig>> = apps
    override fun observeAutoContributionRules(): Flow<List<AutoContributionRule>> = autoRules

    override suspend fun getInstitutionsSnapshot() = institutions.value
    override suspend fun getAccountsSnapshot() = accounts.value
    override suspend fun getSubAccountSuggestionsSnapshot() = suggestions.value
    override suspend fun getCategoriesSnapshot() = categories.value
    override suspend fun getTransactionsSnapshot() = transactions.value
    override suspend fun getNotificationsSnapshot() = notifications.value
    override suspend fun getMonitoredAppsSnapshot() = apps.value
    override suspend fun getAutoContributionRulesSnapshot() = autoRules.value
    override suspend fun getMerchantRulesSnapshot() = emptyList<MerchantMemoryRule>()
    override suspend fun getNaiveBayesTokenCountsSnapshot() = emptyMap<String, Map<String, Int>>()
    override suspend fun getActiveRulePacks(): List<CountryRulePack> = BuiltInRulePacks.ALL_DEFAULT

    override suspend fun upsertInstitution(institution: FinancialInstitution) {
        institutions.update { it.filterNot { x -> x.id == institution.id } + institution }
    }
    override suspend fun deleteInstitution(institutionId: String, moveTransactionsToOtros: Boolean) {
        accounts.update { it.filterNot { x -> x.institutionId == institutionId } }
        institutions.update { it.filterNot { x -> x.id == institutionId } }
    }
    override suspend fun updateInstitutionsOrder(orderedInstitutionIds: List<String>) = Unit
    override suspend fun upsertAccount(account: Account) {
        accounts.update { it.filterNot { x -> x.id == account.id } + account }
    }
    override suspend fun deleteAccount(accountId: String, moveTransactionsToOtros: Boolean) {
        accounts.update { it.filterNot { x -> x.id == accountId } }
    }
    override suspend fun updateAccountsOrder(orderedAccountIds: List<String>) = Unit
    override suspend fun upsertSubAccountSuggestion(suggestion: DiscoveredSubAccountSuggestion) {
        suggestions.update { it.filterNot { x -> x.id == suggestion.id } + suggestion }
    }
    override suspend fun upsertCategory(category: Category) {
        categories.update { it.filterNot { x -> x.id == category.id } + category }
    }
    override suspend fun deleteCategory(categoryId: String) {
        categories.update { it.filterNot { x -> x.id == categoryId } }
    }
    override suspend fun upsertTransaction(transaction: LedgerTransaction) {
        transactions.update { it.filterNot { x -> x.id == transaction.id } + transaction }
    }
    override suspend fun deleteTransaction(transactionId: String) {
        transactions.update { it.filterNot { x -> x.id == transactionId } }
    }
    override suspend fun deleteTransactions(transactionIds: List<String>) {
        val toRemove = transactionIds.toSet()
        transactions.update { it.filterNot { x -> x.id in toRemove } }
    }
    override suspend fun upsertNotification(record: NotificationRecord) {
        notifications.update { it.filterNot { x -> x.id == record.id } + record }
    }
    override suspend fun deleteNotifications(notificationIds: List<String>) {
        val toRemove = notificationIds.toSet()
        notifications.update { it.filterNot { x -> x.id in toRemove } }
    }
    override suspend fun upsertMonitoredApp(config: MonitoredAppConfig) {
        apps.update { it.filterNot { x -> x.packageName == config.packageName } + config }
    }
    override suspend fun upsertAutoContributionRule(rule: AutoContributionRule) {
        autoRules.update { it.filterNot { x -> x.id == rule.id } + rule }
    }
    override suspend fun deleteAutoContributionRule(ruleId: String) {
        autoRules.update { it.filterNot { x -> x.id == ruleId } }
    }
    override suspend fun trainMerchantAndTokens(
        normalizedMerchant: String,
        categoryId: String,
        preferredAccountId: String?,
        tokens: List<String>
    ) = Unit
    override suspend fun reassignTransactionsByDigits(
        institutionId: String,
        globalAccountId: String,
        extractedDigits: String,
        newSubAccountId: String
    ) = Unit
    override suspend fun ensureSeeded() = Unit
}

private class InMemoryViewModelTestSettingsRepo : SettingsRepository {
    private val cur = MutableStateFlow(CurrencyCode.COP)
    private val off = MutableStateFlow(false)
    private val thm = MutableStateFlow(AppThemePreference.SYSTEM)
    private val widgets = MutableStateFlow(DashboardWidgetId.DEFAULT_ORDER)
    private val evoConfig = MutableStateFlow(EvolutionChartConfig())
    private val trendPeriod = MutableStateFlow(BalanceTrendPeriod.LAST_7_DAYS)
    private val cashFlow = MutableStateFlow(CashFlowPeriod.THIS_MONTH)
    private val groupOrder = MutableStateFlow<List<String>>(emptyList())
    private val catOrder = MutableStateFlow<List<String>>(emptyList())
    private val gwLinked = MutableStateFlow<String?>(null)
    override fun observeBaseCurrency() = cur
    override fun observeOfflineFxOnly() = off
    override fun observeThemePreference() = thm
    override fun observeAllowAllFinancialNotificationsInSimulator() = MutableStateFlow(true)
    override fun observeDashboardWidgetOrder() = widgets
    override fun observeEvolutionChartConfig() = evoConfig
    override fun observeBalanceTrendPeriod() = trendPeriod
    override fun observeCashFlowPeriod() = cashFlow
    override fun observeAccountGroupOrder() = groupOrder
    override fun observeCategoryOrder() = catOrder
    override fun observeGoogleWalletLinkedAccountId() = gwLinked
    override suspend fun getBaseCurrency() = cur.value
    override suspend fun setBaseCurrency(currency: CurrencyCode) { cur.value = currency }
    override suspend fun isOfflineFxOnly() = off.value
    override suspend fun setOfflineFxOnly(offlineOnly: Boolean) { off.value = offlineOnly }
    override suspend fun setThemePreference(preference: AppThemePreference) { thm.value = preference }
    override suspend fun setDashboardWidgetOrder(order: List<DashboardWidgetId>) { widgets.value = order }
    override suspend fun setEvolutionChartConfig(config: EvolutionChartConfig) { evoConfig.value = config }
    override suspend fun setBalanceTrendPeriod(period: BalanceTrendPeriod) { trendPeriod.value = period }
    override suspend fun setCashFlowPeriod(period: CashFlowPeriod) { cashFlow.value = period }
    override suspend fun setAccountGroupOrder(orderedGroupKeys: List<String>) { groupOrder.value = orderedGroupKeys }
    override suspend fun setCategoryOrder(orderedCategoryIds: List<String>) { catOrder.value = orderedCategoryIds }
    override suspend fun getGoogleWalletLinkedAccountId(): String? = gwLinked.value
    override suspend fun setGoogleWalletLinkedAccountId(accountId: String?) { gwLinked.value = accountId }
    override suspend fun hasCompletedInitialSeed() = true
    override suspend fun markInitialSeedCompleted() = Unit
}

private class InMemoryViewModelTestFxRepo : ExchangeRateRepository {
    private val rates = MutableStateFlow<List<ExchangeRateQuote>>(emptyList())
    override fun observeCachedRates() = rates
    override suspend fun getRate(from: CurrencyCode, to: CurrencyCode, dateIso: String): Double =
        getCachedOrFallbackRateSync(from, to, dateIso, emptyList())
    override fun getCachedOrFallbackRateSync(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String,
        cachedQuotes: List<ExchangeRateQuote>
    ): Double {
        if (from == to) return 1.0
        if (from == CurrencyCode.USD && to == CurrencyCode.COP) return 4200.0
        if (from == CurrencyCode.COP && to == CurrencyCode.USD) return 1.0 / 4200.0
        return 1.0
    }
    override suspend fun refreshRatesForCurrency(base: CurrencyCode, dateIso: String) = Result.success(2)
    override suspend fun saveManualRate(base: CurrencyCode, target: CurrencyCode, dateIso: String, rate: Double) = Unit
}
