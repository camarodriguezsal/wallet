package com.camilo.wallet.domain

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.BalanceTrendPeriod
import com.camilo.wallet.domain.model.CashFlowPeriod
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.DashboardWidgetId
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.MerchantMemoryRule
import com.camilo.wallet.domain.model.MonitoredAppConfig
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.nlp.BuiltInRulePacks
import com.camilo.wallet.domain.nlp.CountryRulePack
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeWalletLedgerRepository : WalletLedgerRepository {
    private val institutions = MutableStateFlow<List<FinancialInstitution>>(emptyList())
    private val accounts = MutableStateFlow<List<Account>>(emptyList())
    private val suggestions = MutableStateFlow<List<DiscoveredSubAccountSuggestion>>(emptyList())
    private val categories = MutableStateFlow<List<Category>>(DefaultCatalog.categories)
    private val transactions = MutableStateFlow<List<LedgerTransaction>>(emptyList())
    private val notifications = MutableStateFlow<List<NotificationRecord>>(emptyList())
    private val monitoredApps = MutableStateFlow<List<MonitoredAppConfig>>(emptyList())
    private val autoRules = MutableStateFlow<List<AutoContributionRule>>(emptyList())
    private val merchantRules = mutableListOf<MerchantMemoryRule>()
    private val tokenCounts = mutableMapOf<String, MutableMap<String, Int>>()
    private var seeded = false

    override fun observeInstitutions(): Flow<List<FinancialInstitution>> = institutions
    override fun observeAccounts(): Flow<List<Account>> = accounts
    override fun observeSubAccountSuggestions(): Flow<List<DiscoveredSubAccountSuggestion>> = suggestions
    override fun observeCategories(): Flow<List<Category>> = categories
    override fun observeTransactions(): Flow<List<LedgerTransaction>> = transactions
    override fun observeNotifications(): Flow<List<NotificationRecord>> = notifications
    override fun observePendingReviewNotifications(): Flow<List<NotificationRecord>> =
        notifications.map { list -> list.filter { it.processingStatus == NotificationProcessingStatus.PENDING_REVIEW } }
    override fun observeMonitoredApps(): Flow<List<MonitoredAppConfig>> = monitoredApps
    override fun observeAutoContributionRules(): Flow<List<AutoContributionRule>> = autoRules

    override suspend fun getInstitutionsSnapshot(): List<FinancialInstitution> = institutions.value
    override suspend fun getAccountsSnapshot(): List<Account> = accounts.value
    override suspend fun getSubAccountSuggestionsSnapshot(): List<DiscoveredSubAccountSuggestion> = suggestions.value
    override suspend fun getCategoriesSnapshot(): List<Category> = categories.value
    override suspend fun getTransactionsSnapshot(): List<LedgerTransaction> = transactions.value
    override suspend fun getNotificationsSnapshot(): List<NotificationRecord> = notifications.value
    override suspend fun getMonitoredAppsSnapshot(): List<MonitoredAppConfig> = monitoredApps.value
    override suspend fun getAutoContributionRulesSnapshot(): List<AutoContributionRule> = autoRules.value
    override suspend fun getMerchantRulesSnapshot(): List<MerchantMemoryRule> = merchantRules.toList()
    override suspend fun getNaiveBayesTokenCountsSnapshot(): Map<String, Map<String, Int>> =
        tokenCounts.mapValues { it.value.toMap() }
    override suspend fun getActiveRulePacks(): List<CountryRulePack> = BuiltInRulePacks.ALL_DEFAULT

    override suspend fun upsertInstitution(institution: FinancialInstitution) {
        institutions.update { list -> list.filterNot { it.id == institution.id } + institution }
    }

    override suspend fun deleteInstitution(institutionId: String, moveTransactionsToOtros: Boolean) {
        val acctIds = accounts.value.filter { it.institutionId == institutionId }.map { it.id }.toSet()
        if (moveTransactionsToOtros) {
            transactions.update { list ->
                list.map { tx ->
                    if (tx.accountId in acctIds) tx.copy(accountId = DefaultCatalog.ACCT_OTROS_ID, institutionId = null)
                    else tx
                }
            }
        } else {
            transactions.update { list -> list.filterNot { it.accountId in acctIds } }
        }
        accounts.update { list -> list.filterNot { it.institutionId == institutionId } }
        institutions.update { list -> list.filterNot { it.id == institutionId } }
    }

    override suspend fun updateInstitutionsOrder(orderedInstitutionIds: List<String>) {
        val indexById = orderedInstitutionIds.withIndex().associate { it.value to it.index }
        institutions.update { list ->
            list.map { inst -> inst.copy(sortOrder = indexById[inst.id] ?: inst.sortOrder) }
        }
    }

    override suspend fun upsertAccount(account: Account) {
        accounts.update { list -> list.filterNot { it.id == account.id } + account }
    }

    override suspend fun deleteAccount(accountId: String, moveTransactionsToOtros: Boolean) {
        if (accountId == DefaultCatalog.ACCT_OTROS_ID) return
        if (moveTransactionsToOtros) {
            transactions.update { list ->
                list.map { tx ->
                    if (tx.accountId == accountId) tx.copy(accountId = DefaultCatalog.ACCT_OTROS_ID, institutionId = null)
                    else tx
                }
            }
        } else {
            transactions.update { list -> list.filterNot { it.accountId == accountId } }
        }
        accounts.update { list -> list.filterNot { it.id == accountId || it.parentAccountId == accountId } }
    }

    override suspend fun updateAccountsOrder(orderedAccountIds: List<String>) {
        val indexById = orderedAccountIds.withIndex().associate { it.value to it.index }
        accounts.update { list ->
            list.map { acct -> acct.copy(sortOrder = indexById[acct.id] ?: acct.sortOrder) }
        }
    }

    override suspend fun upsertSubAccountSuggestion(suggestion: DiscoveredSubAccountSuggestion) {
        suggestions.update { list -> list.filterNot { it.id == suggestion.id } + suggestion }
    }

    override suspend fun upsertCategory(category: Category) {
        categories.update { list -> list.filterNot { it.id == category.id } + category }
    }

    override suspend fun deleteCategory(categoryId: String) {
        categories.update { list -> list.filterNot { it.id == categoryId } }
    }

    override suspend fun upsertTransaction(transaction: LedgerTransaction) {
        transactions.update { list -> list.filterNot { it.id == transaction.id } + transaction }
    }

    override suspend fun deleteTransaction(transactionId: String) {
        transactions.update { list -> list.filterNot { it.id == transactionId } }
    }

    override suspend fun deleteTransactions(transactionIds: List<String>) {
        val toRemove = transactionIds.toSet()
        transactions.update { list -> list.filterNot { it.id in toRemove } }
    }

    override suspend fun upsertNotification(record: NotificationRecord) {
        notifications.update { list -> list.filterNot { it.id == record.id } + record }
    }

    override suspend fun deleteNotifications(notificationIds: List<String>) {
        val toRemove = notificationIds.toSet()
        notifications.update { list -> list.filterNot { it.id in toRemove } }
    }

    override suspend fun upsertMonitoredApp(config: MonitoredAppConfig) {
        monitoredApps.update { list -> list.filterNot { it.packageName == config.packageName } + config }
    }

    override suspend fun upsertAutoContributionRule(rule: AutoContributionRule) {
        autoRules.update { list -> list.filterNot { it.id == rule.id } + rule }
    }

    override suspend fun deleteAutoContributionRule(ruleId: String) {
        autoRules.update { list -> list.filterNot { it.id == ruleId } }
    }

    override suspend fun trainMerchantAndTokens(
        normalizedMerchant: String,
        categoryId: String,
        preferredAccountId: String?,
        tokens: List<String>
    ) {
        val existingIdx = merchantRules.indexOfFirst { it.normalizedMerchant == normalizedMerchant }
        if (existingIdx >= 0) {
            val prev = merchantRules[existingIdx]
            merchantRules[existingIdx] = prev.copy(
                categoryId = categoryId,
                preferredAccountId = preferredAccountId ?: prev.preferredAccountId,
                confirmationsCount = prev.confirmationsCount + 1
            )
        } else {
            merchantRules.add(MerchantMemoryRule(normalizedMerchant, categoryId, preferredAccountId, 1))
        }
        val catTokens = tokenCounts.getOrPut(categoryId) { mutableMapOf() }
        for (token in tokens) {
            catTokens[token] = (catTokens[token] ?: 0) + 1
        }
    }

    override suspend fun reassignTransactionsByDigits(
        institutionId: String,
        globalAccountId: String,
        extractedDigits: String,
        newSubAccountId: String
    ) {
        val notifsById = notifications.value.associateBy { it.id }
        transactions.update { list ->
            list.map { tx ->
                val matchesGlobal = tx.accountId == globalAccountId
                val matchesDigits = tx.note.contains("*$extractedDigits") ||
                    tx.linkedNotificationIds.any { notifsById[it]?.extractedDigits == extractedDigits }
                if (matchesGlobal && matchesDigits) {
                    tx.copy(accountId = newSubAccountId)
                } else {
                    tx
                }
            }
        }
    }

    override suspend fun ensureSeeded() {
        if (seeded) return
        seeded = true
        upsertAccount(
            Account(
                id = DefaultCatalog.ACCT_OTROS_ID,
                institutionId = null,
                parentAccountId = null,
                name = "Otros",
                type = AccountType.GLOBAL_INSTITUTION,
                currency = CurrencyCode.COP,
                colorHex = DefaultCatalog.OTROS_COLOR_HEX
            )
        )
        DefaultCatalog.defaultColombianInstitutions.forEach { inst ->
            upsertInstitution(inst)
            upsertAccount(
                Account(
                    id = "acct_global_${inst.institutionKey}",
                    institutionId = inst.id,
                    parentAccountId = null,
                    name = "${inst.name} (Global)",
                    type = if (inst.institutionKey == "nequi") AccountType.DIGITAL_WALLET else AccountType.GLOBAL_INSTITUTION,
                    currency = CurrencyCode.COP,
                    colorHex = inst.colorHex
                )
            )
            inst.linkedPackageNames.forEach { pkg ->
                upsertMonitoredApp(
                    MonitoredAppConfig(
                        packageName = pkg,
                        displayName = inst.name,
                        isEnabled = true,
                        isLikelyFinancialOrSms = true,
                        linkedInstitutionId = inst.id
                    )
                )
            }
        }
        upsertMonitoredApp(
            MonitoredAppConfig(
                packageName = "com.google.android.apps.messaging",
                displayName = "Google Messages (SMS)",
                isEnabled = true,
                isLikelyFinancialOrSms = true
            )
        )
        upsertMonitoredApp(
            MonitoredAppConfig(
                packageName = "com.google.android.apps.walletnfcrel",
                displayName = "Google Wallet",
                isEnabled = true,
                isLikelyFinancialOrSms = true
            )
        )
    }
}

class FakeSettingsRepository(
    initialCurrency: CurrencyCode = CurrencyCode.COP
) : SettingsRepository {
    private val baseCurrency = MutableStateFlow(initialCurrency)
    private val offlineOnly = MutableStateFlow(false)
    private val theme = MutableStateFlow(AppThemePreference.SYSTEM)
    private val allowSimulator = MutableStateFlow(true)
    private val widgetOrder = MutableStateFlow(DashboardWidgetId.DEFAULT_ORDER)
    private val evolutionConfig = MutableStateFlow(EvolutionChartConfig())
    private val balanceTrendPeriod = MutableStateFlow(BalanceTrendPeriod.LAST_7_DAYS)
    private val cashFlowPeriod = MutableStateFlow(CashFlowPeriod.THIS_MONTH)
    private val accountGroupOrder = MutableStateFlow<List<String>>(emptyList())
    private val categoryOrder = MutableStateFlow<List<String>>(emptyList())
    private val googleWalletLinkedAccountId = MutableStateFlow<String?>(null)
    private var initialSeedDone = false

    override fun observeBaseCurrency(): Flow<CurrencyCode> = baseCurrency
    override fun observeOfflineFxOnly(): Flow<Boolean> = offlineOnly
    override fun observeThemePreference(): Flow<AppThemePreference> = theme
    override fun observeAllowAllFinancialNotificationsInSimulator(): Flow<Boolean> = allowSimulator
    override fun observeDashboardWidgetOrder(): Flow<List<DashboardWidgetId>> = widgetOrder
    override fun observeEvolutionChartConfig(): Flow<EvolutionChartConfig> = evolutionConfig
    override fun observeBalanceTrendPeriod(): Flow<BalanceTrendPeriod> = balanceTrendPeriod
    override fun observeCashFlowPeriod(): Flow<CashFlowPeriod> = cashFlowPeriod
    override fun observeAccountGroupOrder(): Flow<List<String>> = accountGroupOrder
    override fun observeCategoryOrder(): Flow<List<String>> = categoryOrder
    override fun observeGoogleWalletLinkedAccountId(): Flow<String?> = googleWalletLinkedAccountId

    override suspend fun getBaseCurrency(): CurrencyCode = baseCurrency.value
    override suspend fun setBaseCurrency(currency: CurrencyCode) {
        baseCurrency.value = currency
    }

    override suspend fun isOfflineFxOnly(): Boolean = offlineOnly.value
    override suspend fun setOfflineFxOnly(offlineOnly: Boolean) {
        this.offlineOnly.value = offlineOnly
    }

    override suspend fun setThemePreference(preference: AppThemePreference) {
        theme.value = preference
    }

    override suspend fun setDashboardWidgetOrder(order: List<DashboardWidgetId>) {
        widgetOrder.value = order
    }

    override suspend fun setEvolutionChartConfig(config: EvolutionChartConfig) {
        evolutionConfig.value = config
    }

    override suspend fun setBalanceTrendPeriod(period: BalanceTrendPeriod) {
        balanceTrendPeriod.value = period
    }

    override suspend fun setCashFlowPeriod(period: CashFlowPeriod) {
        cashFlowPeriod.value = period
    }

    override suspend fun setAccountGroupOrder(orderedGroupKeys: List<String>) {
        accountGroupOrder.value = orderedGroupKeys
    }

    override suspend fun setCategoryOrder(orderedCategoryIds: List<String>) {
        categoryOrder.value = orderedCategoryIds
    }

    override suspend fun getGoogleWalletLinkedAccountId(): String? = googleWalletLinkedAccountId.value

    override suspend fun setGoogleWalletLinkedAccountId(accountId: String?) {
        googleWalletLinkedAccountId.value = accountId
    }

    override suspend fun hasCompletedInitialSeed(): Boolean = initialSeedDone
    override suspend fun markInitialSeedCompleted() { initialSeedDone = true }
}

class FakeExchangeRateRepository : ExchangeRateRepository {
    // Store rates relative to USD for clean triangulation (1 USD = X currency)
    private val usdToCurrencyByDate = mutableMapOf<String, Map<CurrencyCode, Double>>(
        "latest" to mapOf(
            CurrencyCode.USD to 1.0,
            CurrencyCode.COP to 4200.0,
            CurrencyCode.EUR to 0.92,
            CurrencyCode.MXN to 20.0
        )
    )
    private val quotesFlow = MutableStateFlow<List<ExchangeRateQuote>>(emptyList())

    fun setHistoricalUsdRates(dateIso: String, rates: Map<CurrencyCode, Double>) {
        usdToCurrencyByDate[dateIso] = rates + (CurrencyCode.USD to 1.0)
        val quotes = rates.map { (target, r) ->
            ExchangeRateQuote(dateIso, CurrencyCode.USD, target, r, "FakeFX", 1_700_000_000_000L)
        }
        quotesFlow.update { it + quotes }
    }

    override fun observeCachedRates(): Flow<List<ExchangeRateQuote>> = quotesFlow

    override suspend fun getRate(from: CurrencyCode, to: CurrencyCode, dateIso: String): Double {
        return getCachedOrFallbackRateSync(from, to, dateIso, quotesFlow.value)
    }

    override fun getCachedOrFallbackRateSync(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String,
        cachedQuotes: List<ExchangeRateQuote>
    ): Double {
        if (from == to) return 1.0
        val table = usdToCurrencyByDate[dateIso] ?: usdToCurrencyByDate["latest"]!!
        val usdToFrom = table[from] ?: 1.0
        val usdToTo = table[to] ?: 1.0
        return usdToTo / usdToFrom
    }

    override suspend fun refreshRatesForCurrency(base: CurrencyCode, dateIso: String): Result<Int> {
        return Result.success(4)
    }

    override suspend fun saveManualRate(
        base: CurrencyCode,
        target: CurrencyCode,
        dateIso: String,
        rate: Double
    ) {
        quotesFlow.update {
            it + ExchangeRateQuote(dateIso, base, target, rate, "Manual", System.currentTimeMillis())
        }
    }
}
