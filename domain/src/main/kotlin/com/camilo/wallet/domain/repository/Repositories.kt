package com.camilo.wallet.domain.repository

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.BalanceTrendPeriod
import com.camilo.wallet.domain.model.CashFlowPeriod
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.DashboardWidgetId
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.MerchantMemoryRule
import com.camilo.wallet.domain.model.MonitoredAppConfig
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.nlp.CountryRulePack
import kotlinx.coroutines.flow.Flow

interface WalletLedgerRepository {
    fun observeInstitutions(): Flow<List<FinancialInstitution>>
    fun observeAccounts(): Flow<List<Account>>
    fun observeSubAccountSuggestions(): Flow<List<DiscoveredSubAccountSuggestion>>
    fun observeCategories(): Flow<List<Category>>
    fun observeTransactions(): Flow<List<LedgerTransaction>>
    fun observeNotifications(): Flow<List<NotificationRecord>>
    fun observePendingReviewNotifications(): Flow<List<NotificationRecord>>
    fun observeMonitoredApps(): Flow<List<MonitoredAppConfig>>
    fun observeAutoContributionRules(): Flow<List<AutoContributionRule>>

    suspend fun getInstitutionsSnapshot(): List<FinancialInstitution>
    suspend fun getAccountsSnapshot(): List<Account>
    suspend fun getSubAccountSuggestionsSnapshot(): List<DiscoveredSubAccountSuggestion>
    suspend fun getCategoriesSnapshot(): List<Category>
    suspend fun getTransactionsSnapshot(): List<LedgerTransaction>
    suspend fun getNotificationsSnapshot(): List<NotificationRecord>
    suspend fun getMonitoredAppsSnapshot(): List<MonitoredAppConfig>
    suspend fun getAutoContributionRulesSnapshot(): List<AutoContributionRule>
    suspend fun getMerchantRulesSnapshot(): List<MerchantMemoryRule>
    suspend fun getNaiveBayesTokenCountsSnapshot(): Map<String, Map<String, Int>>
    suspend fun getActiveRulePacks(): List<CountryRulePack>

    suspend fun upsertInstitution(institution: FinancialInstitution)
    suspend fun deleteInstitution(institutionId: String, moveTransactionsToOtros: Boolean = true)
    suspend fun updateInstitutionsOrder(orderedInstitutionIds: List<String>)
    suspend fun upsertAccount(account: Account)
    suspend fun deleteAccount(accountId: String, moveTransactionsToOtros: Boolean = true)
    suspend fun updateAccountsOrder(orderedAccountIds: List<String>)
    suspend fun upsertSubAccountSuggestion(suggestion: DiscoveredSubAccountSuggestion)
    suspend fun upsertCategory(category: Category)
    suspend fun deleteCategory(categoryId: String)
    suspend fun upsertTransaction(transaction: LedgerTransaction)
    suspend fun deleteTransaction(transactionId: String)
    suspend fun deleteTransactions(transactionIds: List<String>)
    suspend fun upsertNotification(record: NotificationRecord)
    suspend fun deleteNotifications(notificationIds: List<String>)
    suspend fun upsertMonitoredApp(config: MonitoredAppConfig)
    suspend fun upsertAutoContributionRule(rule: AutoContributionRule)
    suspend fun deleteAutoContributionRule(ruleId: String)

    suspend fun trainMerchantAndTokens(
        normalizedMerchant: String,
        categoryId: String,
        preferredAccountId: String?,
        tokens: List<String>
    )

    suspend fun reassignTransactionsByDigits(
        institutionId: String,
        globalAccountId: String,
        extractedDigits: String,
        newSubAccountId: String
    )

    suspend fun ensureSeeded()
}

enum class AppThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

interface SettingsRepository {
    fun observeBaseCurrency(): Flow<CurrencyCode>
    fun observeOfflineFxOnly(): Flow<Boolean>
    fun observeThemePreference(): Flow<AppThemePreference>
    fun observeAllowAllFinancialNotificationsInSimulator(): Flow<Boolean>
    fun observeDashboardWidgetOrder(): Flow<List<DashboardWidgetId>>
    fun observeEvolutionChartConfig(): Flow<EvolutionChartConfig>
    fun observeBalanceTrendPeriod(): Flow<BalanceTrendPeriod>
    fun observeCashFlowPeriod(): Flow<CashFlowPeriod>
    fun observeAccountGroupOrder(): Flow<List<String>>
    fun observeCategoryOrder(): Flow<List<String>>
    fun observeGoogleWalletLinkedAccountId(): Flow<String?>

    suspend fun getBaseCurrency(): CurrencyCode
    suspend fun setBaseCurrency(currency: CurrencyCode)
    suspend fun isOfflineFxOnly(): Boolean
    suspend fun setOfflineFxOnly(offlineOnly: Boolean)
    suspend fun setThemePreference(preference: AppThemePreference)
    suspend fun setDashboardWidgetOrder(order: List<DashboardWidgetId>)
    suspend fun setEvolutionChartConfig(config: EvolutionChartConfig)
    suspend fun setBalanceTrendPeriod(period: BalanceTrendPeriod)
    suspend fun setCashFlowPeriod(period: CashFlowPeriod)
    suspend fun setAccountGroupOrder(orderedGroupKeys: List<String>)
    suspend fun setCategoryOrder(orderedCategoryIds: List<String>)
    suspend fun getGoogleWalletLinkedAccountId(): String?
    suspend fun setGoogleWalletLinkedAccountId(accountId: String?)
    suspend fun hasCompletedInitialSeed(): Boolean
    suspend fun markInitialSeedCompleted()
}

interface ExchangeRateRepository {
    fun observeCachedRates(): Flow<List<ExchangeRateQuote>>

    /**
     * Resolves 1 [from] = X [to] for [dateIso] (YYYY-MM-DD).
     * Uses local Room SQLite cache first, fetches public daily/historical JSON rate if online,
     * and falls back to nearest cached date or built-in reference rate if offline.
     */
    suspend fun getRate(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String
    ): Double

    fun getCachedOrFallbackRateSync(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String,
        cachedQuotes: List<ExchangeRateQuote>
    ): Double

    suspend fun refreshRatesForCurrency(
        base: CurrencyCode,
        dateIso: String = "latest"
    ): Result<Int>

    suspend fun saveManualRate(
        base: CurrencyCode,
        target: CurrencyCode,
        dateIso: String,
        rate: Double
    )
}

data class InstalledAppInfo(
    val packageName: String,
    val displayName: String,
    val isLikelyFinancialOrSms: Boolean
)

interface InstalledAppsProvider {
    suspend fun getInstalledApps(): List<InstalledAppInfo>
    fun isNotificationListenerEnabled(): Boolean
}

interface LedgerBackupService {
    suspend fun exportFullBackupJson(): String
    suspend fun importFullBackupJson(jsonPayload: String): Result<Int>
    suspend fun exportTransactionsCsv(): String
}
