package com.camilo.wallet.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.walletDataStore: DataStore<Preferences> by preferencesDataStore(name = "custom_wallet_settings")

class SettingsRepositoryImpl(
    private val context: Context
) : SettingsRepository {

    private val keyBaseCurrency = stringPreferencesKey("base_currency")
    private val keyOfflineFxOnly = booleanPreferencesKey("offline_fx_only")
    private val keyTheme = stringPreferencesKey("theme_preference")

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
}
