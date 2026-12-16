package com.camilo.wallet.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.domain.model.BalanceTrendPeriod
import com.camilo.wallet.domain.model.CashFlowPeriod
import com.camilo.wallet.domain.model.DashboardWidgetId
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.walletDataStore: DataStore<Preferences> by preferencesDataStore(name = "custom_wallet_settings")

class SettingsRepositoryImpl(
    private val context: Context
) : SettingsRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val keyBaseCurrency = stringPreferencesKey("base_currency")
    private val keyOfflineFxOnly = booleanPreferencesKey("offline_fx_only")
    private val keyTheme = stringPreferencesKey("theme_preference")
    private val keyHasSeeded = booleanPreferencesKey("has_completed_initial_seed")
    private val keyWidgetOrder = stringPreferencesKey("dashboard_widget_order")
    private val keyEvolutionConfig = stringPreferencesKey("evolution_chart_config")
    private val keyBalanceTrendPeriod = stringPreferencesKey("balance_trend_period")
    private val keyCashFlowPeriod = stringPreferencesKey("cash_flow_period")
    private val keyAccountGroupOrder = stringPreferencesKey("account_group_order")
    private val keyCategoryOrder = stringPreferencesKey("category_order")
    private val keyGoogleWalletLinkedAccountId = stringPreferencesKey("google_wallet_linked_account_id")

    override fun observeBaseCurrency(): Flow<CurrencyCode> {
        return context.walletDataStore.data.map { prefs ->
            CurrencyCode.fromCodeOrNull(prefs[keyBaseCurrency]) ?: CurrencyCode.COP
        }
    }

    override fun observeOfflineFxOnly(): Flow<Boolean> {
        return context.walletDataStore.data.map { prefs ->
            prefs[keyOfflineFxOnly] ?: false
        }
    }

    override fun observeThemePreference(): Flow<AppThemePreference> {
        return context.walletDataStore.data.map { prefs ->
            runCatching { AppThemePreference.valueOf(prefs[keyTheme].orEmpty()) }
                .getOrDefault(AppThemePreference.SYSTEM)
        }
    }

    override fun observeAllowAllFinancialNotificationsInSimulator(): Flow<Boolean> {
        return context.walletDataStore.data.map { true }
    }

    override fun observeDashboardWidgetOrder(): Flow<List<DashboardWidgetId>> {
        return context.walletDataStore.data.map { prefs ->
            val raw = prefs[keyWidgetOrder]
            if (raw.isNullOrBlank()) {
                DashboardWidgetId.DEFAULT_ORDER
            } else {
                val parsed = raw.split("|").mapNotNull { token ->
                    runCatching { DashboardWidgetId.valueOf(token) }.getOrNull()
                }
                val missing = DashboardWidgetId.DEFAULT_ORDER.filter { it !in parsed }
                (parsed + missing).distinct()
            }
        }
    }

    override fun observeEvolutionChartConfig(): Flow<EvolutionChartConfig> {
        return context.walletDataStore.data.map { prefs ->
            val raw = prefs[keyEvolutionConfig]
            if (raw.isNullOrBlank()) {
                EvolutionChartConfig()
            } else {
                runCatching { json.decodeFromString<EvolutionChartConfig>(raw) }
                    .getOrDefault(EvolutionChartConfig())
            }
        }
    }

    override fun observeBalanceTrendPeriod(): Flow<BalanceTrendPeriod> {
        return context.walletDataStore.data.map { prefs ->
            runCatching { BalanceTrendPeriod.valueOf(prefs[keyBalanceTrendPeriod].orEmpty()) }
                .getOrDefault(BalanceTrendPeriod.LAST_7_DAYS)
        }
    }

    override fun observeCashFlowPeriod(): Flow<CashFlowPeriod> {
        return context.walletDataStore.data.map { prefs ->
            runCatching { CashFlowPeriod.valueOf(prefs[keyCashFlowPeriod].orEmpty()) }
                .getOrDefault(CashFlowPeriod.THIS_MONTH)
        }
    }

    override fun observeAccountGroupOrder(): Flow<List<String>> {
        return context.walletDataStore.data.map { prefs ->
            val raw = prefs[keyAccountGroupOrder]
            if (raw.isNullOrBlank()) {
                emptyList()
            } else {
                raw.split("|").map { it.trim() }.filter { it.isNotBlank() }.distinct()
            }
        }
    }

    override fun observeCategoryOrder(): Flow<List<String>> {
        return context.walletDataStore.data.map { prefs ->
            val raw = prefs[keyCategoryOrder]
            if (raw.isNullOrBlank()) {
                emptyList()
            } else {
                raw.split("|").map { it.trim() }.filter { it.isNotBlank() }.distinct()
            }
        }
    }

    override fun observeGoogleWalletLinkedAccountId(): Flow<String?> {
        return context.walletDataStore.data.map { prefs ->
            prefs[keyGoogleWalletLinkedAccountId]?.takeIf { it.isNotBlank() }
        }
    }

    override suspend fun getBaseCurrency(): CurrencyCode = observeBaseCurrency().first()

    override suspend fun setBaseCurrency(currency: CurrencyCode) {
        context.walletDataStore.edit { prefs ->
            prefs[keyBaseCurrency] = currency.name
        }
    }

    override suspend fun isOfflineFxOnly(): Boolean = observeOfflineFxOnly().first()

    override suspend fun setOfflineFxOnly(offlineOnly: Boolean) {
        context.walletDataStore.edit { prefs ->
            prefs[keyOfflineFxOnly] = offlineOnly
        }
    }

    override suspend fun setThemePreference(preference: AppThemePreference) {
        context.walletDataStore.edit { prefs ->
            prefs[keyTheme] = preference.name
        }
    }

    override suspend fun setDashboardWidgetOrder(order: List<DashboardWidgetId>) {
        context.walletDataStore.edit { prefs ->
            prefs[keyWidgetOrder] = order.distinct().joinToString("|") { it.name }
        }
    }

    override suspend fun setEvolutionChartConfig(config: EvolutionChartConfig) {
        context.walletDataStore.edit { prefs ->
            prefs[keyEvolutionConfig] = json.encodeToString(config)
        }
    }

    override suspend fun setBalanceTrendPeriod(period: BalanceTrendPeriod) {
        context.walletDataStore.edit { prefs ->
            prefs[keyBalanceTrendPeriod] = period.name
        }
    }

    override suspend fun setCashFlowPeriod(period: CashFlowPeriod) {
        context.walletDataStore.edit { prefs ->
            prefs[keyCashFlowPeriod] = period.name
        }
    }

    override suspend fun setAccountGroupOrder(orderedGroupKeys: List<String>) {
        context.walletDataStore.edit { prefs ->
            prefs[keyAccountGroupOrder] = orderedGroupKeys.distinct().joinToString("|")
        }
    }

    override suspend fun setCategoryOrder(orderedCategoryIds: List<String>) {
        context.walletDataStore.edit { prefs ->
            prefs[keyCategoryOrder] = orderedCategoryIds.distinct().joinToString("|")
        }
    }

    override suspend fun getGoogleWalletLinkedAccountId(): String? {
        return observeGoogleWalletLinkedAccountId().first()
    }

    override suspend fun setGoogleWalletLinkedAccountId(accountId: String?) {
        context.walletDataStore.edit { prefs ->
            if (accountId.isNullOrBlank()) {
                prefs.remove(keyGoogleWalletLinkedAccountId)
            } else {
                prefs[keyGoogleWalletLinkedAccountId] = accountId
            }
        }
    }

    override suspend fun hasCompletedInitialSeed(): Boolean {
        return context.walletDataStore.data.map { prefs -> prefs[keyHasSeeded] ?: false }.first()
    }

    override suspend fun markInitialSeedCompleted() {
        context.walletDataStore.edit { prefs ->
            prefs[keyHasSeeded] = true
        }
    }
}
