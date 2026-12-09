package com.camilo.wallet.di

import com.camilo.wallet.data.fx.ExchangeRateRepositoryImpl
import com.camilo.wallet.data.local.WalletDatabase
import com.camilo.wallet.data.repository.LedgerBackupServiceImpl
import com.camilo.wallet.data.repository.WalletLedgerRepositoryImpl
import com.camilo.wallet.data.settings.SettingsRepositoryImpl
import com.camilo.wallet.domain.nlp.LocalCategoryClassifier
import com.camilo.wallet.domain.nlp.OnDeviceFinancialNlpEngine
import com.camilo.wallet.domain.reconciliation.DeduplicationAndReversalEngine
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.InstalledAppsProvider
import com.camilo.wallet.domain.repository.LedgerBackupService
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import com.camilo.wallet.domain.usecase.ApproveNotificationDraftUseCase
import com.camilo.wallet.domain.usecase.EvaluateScheduledContributionsUseCase
import com.camilo.wallet.domain.usecase.ExecuteAutoContributionNowUseCase
import com.camilo.wallet.domain.usecase.ObserveDashboardSummaryUseCase
import com.camilo.wallet.domain.usecase.ProcessIncomingNotificationUseCase
import com.camilo.wallet.domain.usecase.RecordManualTransactionUseCase
import com.camilo.wallet.domain.usecase.ResolveSubAccountSuggestionUseCase
import com.camilo.wallet.domain.usecase.TriggerIncomeBasedContributionsUseCase
import com.camilo.wallet.presentation.WalletViewModel
import com.camilo.wallet.service.InstalledAppsProviderImpl
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    // Database DAO
    single { WalletDatabase.createDao(androidContext()) }

    // Repositories & Platform Services
    single<SettingsRepository> { SettingsRepositoryImpl(androidContext()) }
    single<ExchangeRateRepository> { ExchangeRateRepositoryImpl(get(), get()) }
    single<WalletLedgerRepository> { WalletLedgerRepositoryImpl(androidContext(), get(), get()) }
    single<LedgerBackupService> { LedgerBackupServiceImpl(get()) }
    single<InstalledAppsProvider> { InstalledAppsProviderImpl(androidContext()) }

    // Domain NLP & Reconciliation Engines
    single { LocalCategoryClassifier() }
    single { OnDeviceFinancialNlpEngine(get()) }
    single { DeduplicationAndReversalEngine() }

    // Domain UseCases
    factory { TriggerIncomeBasedContributionsUseCase(get(), get()) }
    factory { EvaluateScheduledContributionsUseCase(get(), get()) }
    factory { ExecuteAutoContributionNowUseCase(get(), get()) }
    factory { ObserveDashboardSummaryUseCase(get(), get(), get()) }
    factory { ProcessIncomingNotificationUseCase(get(), get(), get(), get(), get(), get()) }
    factory { ApproveNotificationDraftUseCase(get(), get(), get()) }
    factory { ResolveSubAccountSuggestionUseCase(get()) }
    factory { RecordManualTransactionUseCase(get(), get(), get()) }

    // Presentation ViewModel
    viewModel {
        WalletViewModel(
            ledgerRepository = get(),
            exchangeRateRepository = get(),
            settingsRepository = get(),
            installedAppsProvider = get(),
            backupService = get(),
            observeDashboardSummary = get(),
            processIncomingNotification = get(),
            approveNotificationDraft = get(),
            resolveSubAccountSuggestion = get(),
            recordManualTransaction = get(),
            evaluateScheduledContributions = get(),
            executeAutoContributionNow = get()
        )
    }
}
