package com.camilo.wallet.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.domain.model.InstitutionRoutingMode
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.MonitoredAppConfig
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.RawNotificationInput
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.InstalledAppInfo
import com.camilo.wallet.domain.repository.InstalledAppsProvider
import com.camilo.wallet.domain.repository.LedgerBackupService
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import com.camilo.wallet.domain.usecase.ApproveNotificationDraftUseCase
import com.camilo.wallet.domain.usecase.ContributionScheduleCalculator
import com.camilo.wallet.domain.usecase.DashboardSummary
import com.camilo.wallet.domain.usecase.EvaluateScheduledContributionsUseCase
import com.camilo.wallet.domain.usecase.ExecuteAutoContributionNowUseCase
import com.camilo.wallet.domain.usecase.NotificationProcessResult
import com.camilo.wallet.domain.usecase.ObserveDashboardSummaryUseCase
import com.camilo.wallet.domain.usecase.ProcessIncomingNotificationUseCase
import com.camilo.wallet.domain.usecase.RecordManualTransactionUseCase
import com.camilo.wallet.domain.usecase.ResolveSubAccountSuggestionUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class WalletUiState(
    val isLoading: Boolean = true,
    val dashboard: DashboardSummary? = null,
    val institutions: List<FinancialInstitution> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val allTransactions: List<LedgerTransaction> = emptyList(),
    val allNotifications: List<NotificationRecord> = emptyList(),
    val monitoredApps: List<MonitoredAppConfig> = emptyList(),
    val autoContributionRules: List<AutoContributionRule> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isNotificationAccessGranted: Boolean = false,
    val baseCurrency: CurrencyCode = CurrencyCode.COP,
    val offlineFxOnly: Boolean = false,
    val themePreference: AppThemePreference = AppThemePreference.SYSTEM,
    val dashboardWidgetOrder: List<DashboardWidgetId> = DashboardWidgetId.DEFAULT_ORDER,
    val evolutionChartConfig: EvolutionChartConfig = EvolutionChartConfig(),
    val googleWalletLinkedAccountId: String? = null,
    val isRefreshingFx: Boolean = false,
    val previewFxRate: Double = 1.0
)

sealed interface WalletUiEffect {
    data class ShowSnackbar(val message: String) : WalletUiEffect
    data class RequestSaveFile(
        val suggestedFileName: String,
        val mimeType: String,
        val content: String
    ) : WalletUiEffect
}

sealed interface WalletAction {
    data object RefreshEnvironment : WalletAction
    data class ChangeBaseCurrency(val currency: CurrencyCode) : WalletAction
    data object RefreshExchangeRates : WalletAction
    data class SetOfflineFxOnly(val offlineOnly: Boolean) : WalletAction
    data class SaveManualRate(val from: CurrencyCode, val to: CurrencyCode, val rate: Double) : WalletAction
    data class RequestRatePreview(val from: CurrencyCode, val to: CurrencyCode) : WalletAction
    data class ChangeTheme(val preference: AppThemePreference) : WalletAction

    data class CreateInstitution(
        val name: String,
        val countryCode: String,
        val currency: CurrencyCode,
        val routingMode: InstitutionRoutingMode,
        val initialBalanceMinor: Long,
        val colorHex: Long = 0xFF1B6D4FL,
        val institutionKeyOverride: String? = null,
        val linkedPackageNames: List<String> = emptyList(),
        val smsSenders: List<String> = emptyList()
    ) : WalletAction

    data class DeleteInstitution(
        val institutionId: String,
        val institutionName: String,
        val moveTransactionsToOtros: Boolean
    ) : WalletAction

    data class UpdateInstitution(
        val institution: FinancialInstitution,
        val newName: String,
        val newColorHex: Long,
        val linkedPackageNames: List<String>,
        val smsSenders: List<String>,
        val routingMode: InstitutionRoutingMode = institution.routingMode
    ) : WalletAction

    data class ToggleInstitutionRoutingMode(
        val institution: FinancialInstitution
    ) : WalletAction

    data class CreateAccountOrSubAccount(
        val institutionId: String?,
        val parentAccountId: String?,
        val name: String,
        val type: AccountType,
        val currency: CurrencyCode,
        val accountNumberHint: String?,
        val initialBalanceMinor: Long,
        val creditLimitMinor: Long?
    ) : WalletAction

    data class UpdateAccount(
        val account: Account,
        val newName: String,
        val newType: AccountType,
        val newInitialBalanceMinor: Long,
        val newColorHex: Long
    ) : WalletAction

    data class DeleteAccount(
        val accountId: String,
        val accountName: String,
        val moveTransactionsToOtros: Boolean
    ) : WalletAction

    data class RenameAccount(val account: Account, val newName: String) : WalletAction

    data class AcceptSubAccountSuggestion(
        val suggestionId: String,
        val customName: String,
        val type: AccountType,
        val currency: CurrencyCode,
        val retroactivelyMove: Boolean
    ) : WalletAction

    data class KeepSuggestionInGlobal(val suggestionId: String) : WalletAction

    data class RecordManualTransaction(
        val type: TransactionType,
        val originalMoney: Money,
        val accountId: String,
        val destinationAccountId: String?,
        val categoryId: String?,
        val merchantName: String,
        val note: String,
        val customRateToAccount: Double?,
        val customTimestampEpochMillis: Long? = null
    ) : WalletAction

    data class UpdateTransaction(
        val transactionId: String,
        val type: TransactionType,
        val originalMoney: Money,
        val accountId: String,
        val destinationAccountId: String?,
        val categoryId: String?,
        val merchantName: String,
        val note: String,
        val customRateToAccount: Double?,
        val customTimestampEpochMillis: Long? = null
    ) : WalletAction

    data class DeleteTransaction(val transactionId: String) : WalletAction
    data class DeleteTransactions(val transactionIds: List<String>) : WalletAction

    data class ApproveDraftAsTransaction(
        val notificationId: String,
        val type: TransactionType,
        val originalMoney: Money,
        val accountId: String,
        val destinationAccountId: String?,
        val categoryId: String?,
        val merchantName: String
    ) : WalletAction

    data class ApproveReversalPairing(
        val reversalNotificationId: String,
        val originalTransactionId: String
    ) : WalletAction

    data class DismissDraft(val notificationId: String) : WalletAction

    data class SimulateNotification(
        val packageName: String,
        val appDisplayName: String,
        val title: String,
        val body: String
    ) : WalletAction

    data class ToggleMonitoredApp(
        val packageName: String,
        val displayName: String,
        val isLikelyFinancial: Boolean,
        val enabled: Boolean
    ) : WalletAction

    data object ExportJsonBackup : WalletAction
    data object ExportCsv : WalletAction
    data class ImportJsonBackup(val jsonContent: String) : WalletAction

    data class CreateAutoContributionRule(
        val name: String,
        val targetAccountId: String,
        val fundingMode: AutoContributionFundingMode,
        val sourceAccountId: String?,
        val incomeCategoryId: String?,
        val triggerType: AutoContributionTriggerType,
        val frequency: ContributionFrequency,
        val dayOfMonth: Int,
        val dayOfWeek: Int = LocalDate.now().dayOfWeek.value,
        val customIntervalDays: Int,
        val customStartDateIso: String? = null,
        val fixedMoney: Money,
        val executeFirstTodayIfCalendar: Boolean,
        val incomeTriggerAccountId: String?,
        val incomeTriggerCategoryId: String?,
        val calculationMode: IncomeAmountCalculationMode,
        val percentageValue: Double,
        val targetGoalMoney: Money?
    ) : WalletAction

    data class ToggleAutoContributionRule(
        val rule: AutoContributionRule,
        val enabled: Boolean
    ) : WalletAction

    data class RunAutoContributionNow(val ruleId: String) : WalletAction
    data class DeleteAutoContributionRule(val ruleId: String) : WalletAction

    data class ReorderInstitutions(val orderedInstitutionIds: List<String>) : WalletAction
    data class ReorderAccountGroups(val orderedGroupKeys: List<String>) : WalletAction
    data class ReorderAccounts(val orderedAccountIds: List<String>) : WalletAction
    data class ReorderDashboardWidgets(val orderedWidgets: List<DashboardWidgetId>) : WalletAction
    data class UpdateEvolutionConfig(val config: EvolutionChartConfig) : WalletAction
    data class ChangeBalanceTrendPeriod(val period: BalanceTrendPeriod) : WalletAction
    data class ChangeCashFlowPeriod(val period: CashFlowPeriod) : WalletAction
    data class CreateCategory(
        val name: String,
        val type: CategoryType,
        val colorHex: Long
    ) : WalletAction
    data class DeleteCategory(val categoryId: String, val name: String) : WalletAction
    data class ReorderCategories(val orderedCategoryIds: List<String>) : WalletAction
    data class DeleteNotifications(val notificationIds: List<String>) : WalletAction
    data class SetGoogleWalletLinkedAccount(val accountId: String?) : WalletAction
}

class WalletViewModel(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val settingsRepository: SettingsRepository,
    private val installedAppsProvider: InstalledAppsProvider,
    private val backupService: LedgerBackupService,
    private val observeDashboardSummary: ObserveDashboardSummaryUseCase,
    private val processIncomingNotification: ProcessIncomingNotificationUseCase,
    private val approveNotificationDraft: ApproveNotificationDraftUseCase,
    private val resolveSubAccountSuggestion: ResolveSubAccountSuggestionUseCase,
    private val recordManualTransaction: RecordManualTransactionUseCase,
    private val evaluateScheduledContributions: EvaluateScheduledContributionsUseCase =
        EvaluateScheduledContributionsUseCase(ledgerRepository, exchangeRateRepository),
    private val executeAutoContributionNow: ExecuteAutoContributionNowUseCase =
        ExecuteAutoContributionNowUseCase(ledgerRepository, exchangeRateRepository)
) : ViewModel() {

    private data class LocalTransientState(
        val installedApps: List<InstalledAppInfo> = emptyList(),
        val isNotificationAccessGranted: Boolean = false,
        val isRefreshingFx: Boolean = false,
        val previewFxRate: Double = 1.0
    )

    private val transientState = MutableStateFlow(
        LocalTransientState(
            isNotificationAccessGranted = runCatching {
                installedAppsProvider.isNotificationListenerEnabled()
            }.getOrDefault(false)
        )
    )
    private val _effects = MutableSharedFlow<WalletUiEffect>()
    val effects: SharedFlow<WalletUiEffect> = _effects.asSharedFlow()

    private val ledgerBundleFlow = combine(
        observeDashboardSummary(),
        ledgerRepository.observeInstitutions(),
        ledgerRepository.observeAccounts(),
        ledgerRepository.observeCategories(),
        ledgerRepository.observeTransactions()
    ) { dashboard, institutions, accounts, categories, transactions ->
        LedgerBundle(dashboard, institutions, accounts, categories, transactions)
    }

    private val configBundleFlow = combine(
        ledgerRepository.observeNotifications(),
        ledgerRepository.observeMonitoredApps(),
        settingsRepository.observeBaseCurrency(),
        settingsRepository.observeOfflineFxOnly(),
        settingsRepository.observeThemePreference()
    ) { notifications, monitoredApps, baseCurrency, offlineFx, theme ->
        ConfigBundle(notifications, monitoredApps, baseCurrency, offlineFx, theme)
    }

    private val dashboardPrefsFlow = combine(
        settingsRepository.observeDashboardWidgetOrder(),
        settingsRepository.observeEvolutionChartConfig(),
        settingsRepository.observeGoogleWalletLinkedAccountId(),
        settingsRepository.observeCategoryOrder()
    ) { widgetOrder, evoConfig, gwAccountId, categoryOrder ->
        DashboardPrefsBundle(widgetOrder, evoConfig, gwAccountId, categoryOrder)
    }

    val uiState: StateFlow<WalletUiState> = combine(
        ledgerBundleFlow,
        configBundleFlow,
        ledgerRepository.observeAutoContributionRules(),
        dashboardPrefsFlow,
        transientState
    ) { ledger, config, autoRules, dashPrefs, transient ->
        val sortedCategories = if (dashPrefs.categoryOrder.isEmpty()) {
            ledger.categories
        } else {
            val indexById = dashPrefs.categoryOrder.withIndex().associate { it.value to it.index }
            ledger.categories.sortedWith(
                compareBy<Category> { indexById[it.id] ?: Int.MAX_VALUE }
            )
        }
        WalletUiState(
            isLoading = false,
            dashboard = ledger.dashboard,
            institutions = ledger.institutions,
            accounts = ledger.accounts.filter { !it.isArchived },
            categories = sortedCategories,
            allTransactions = ledger.transactions,
            allNotifications = config.notifications,
            monitoredApps = config.monitoredApps,
            autoContributionRules = autoRules,
            installedApps = transient.installedApps,
            isNotificationAccessGranted = transient.isNotificationAccessGranted,
            baseCurrency = config.baseCurrency,
            offlineFxOnly = config.offlineFxOnly,
            themePreference = config.theme,
            dashboardWidgetOrder = dashPrefs.widgetOrder,
            evolutionChartConfig = dashPrefs.evolutionConfig,
            googleWalletLinkedAccountId = dashPrefs.googleWalletLinkedAccountId,
            isRefreshingFx = transient.isRefreshingFx,
            previewFxRate = transient.previewFxRate
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletUiState()
    )

    init {
        viewModelScope.launch {
            ledgerRepository.ensureSeeded()
            refreshInstalledAppsAndListenerState()
            if (!settingsRepository.isOfflineFxOnly()) {
                silentRefreshFx()
            }
            evaluateScheduledContributions()
        }
    }

    fun onAction(action: WalletAction) {
        when (action) {
            WalletAction.RefreshEnvironment -> viewModelScope.launch {
                refreshInstalledAppsAndListenerState()
                evaluateScheduledContributions()
            }

            is WalletAction.ChangeBaseCurrency -> viewModelScope.launch {
                settingsRepository.setBaseCurrency(action.currency)
                _effects.emit(WalletUiEffect.ShowSnackbar("Moneda predeterminada cambiada a ${action.currency.name}"))
                if (!settingsRepository.isOfflineFxOnly()) {
                    silentRefreshFx()
                }
            }

            WalletAction.RefreshExchangeRates -> viewModelScope.launch {
                transientState.update { it.copy(isRefreshingFx = true) }
                val res = exchangeRateRepository.refreshRatesForCurrency(CurrencyCode.USD, "latest")
                transientState.update { it.copy(isRefreshingFx = false) }
                val msg = res.fold(
                    onSuccess = { count -> "Tasas de cambio actualizadas ($count divisas)" },
                    onFailure = { err -> err.message ?: "Usando tasas en caché local" }
                )
                _effects.emit(WalletUiEffect.ShowSnackbar(msg))
            }

            is WalletAction.SetOfflineFxOnly -> viewModelScope.launch {
                settingsRepository.setOfflineFxOnly(action.offlineOnly)
                val msg = if (action.offlineOnly) {
                    "Modo sin conexión activado: solo se usarán tasas locales"
                } else {
                    "Consulta anónima de tasas habilitada"
                }
                _effects.emit(WalletUiEffect.ShowSnackbar(msg))
            }

            is WalletAction.SaveManualRate -> viewModelScope.launch {
                exchangeRateRepository.saveManualRate(
                    base = action.from,
                    target = action.to,
                    dateIso = LocalDate.now().toString(),
                    rate = action.rate
                )
                _effects.emit(
                    WalletUiEffect.ShowSnackbar(
                        "Tasa manual guardada: 1 ${action.from.name} = ${action.rate} ${action.to.name}"
                    )
                )
            }

            is WalletAction.RequestRatePreview -> viewModelScope.launch {
                val rate = exchangeRateRepository.getRate(
                    from = action.from,
                    to = action.to,
                    dateIso = LocalDate.now().toString()
                )
                transientState.update { it.copy(previewFxRate = rate) }
            }

            is WalletAction.ChangeTheme -> viewModelScope.launch {
                settingsRepository.setThemePreference(action.preference)
            }

            is WalletAction.CreateInstitution -> viewModelScope.launch {
                val key = action.institutionKeyOverride?.takeIf { it.isNotBlank() }
                    ?: action.name.trim().lowercase().replace(Regex("""[^a-z0-9]+"""), "_")
                val instId = "inst_${key}_${UUID.randomUUID().toString().take(4)}"
                val cleanPackages = action.linkedPackageNames.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val cleanSenders = action.smsSenders.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val inst = FinancialInstitution(
                    id = instId,
                    institutionKey = key,
                    name = action.name.trim(),
                    countryCode = action.countryCode.uppercase().ifBlank { "CO" },
                    linkedPackageNames = cleanPackages,
                    smsSenders = cleanSenders,
                    routingMode = action.routingMode,
                    colorHex = action.colorHex
                )
                ledgerRepository.upsertInstitution(inst)
                ledgerRepository.upsertAccount(
                    Account(
                        id = "acct_global_$instId",
                        institutionId = instId,
                        parentAccountId = null,
                        name = "${inst.name} (Global)",
                        type = AccountType.GLOBAL_INSTITUTION,
                        currency = action.currency,
                        initialBalanceMinor = action.initialBalanceMinor,
                        colorHex = action.colorHex
                    )
                )
                ensureLinkedAppsMonitored(cleanPackages, inst)
                _effects.emit(WalletUiEffect.ShowSnackbar("Banco '${inst.name}' creado"))
            }

            is WalletAction.UpdateInstitution -> viewModelScope.launch {
                val trimmedName = action.newName.trim().ifBlank { action.institution.name }
                val cleanPackages = action.linkedPackageNames.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val cleanSenders = action.smsSenders.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val updated = action.institution.copy(
                    name = trimmedName,
                    colorHex = action.newColorHex,
                    linkedPackageNames = cleanPackages,
                    smsSenders = cleanSenders,
                    routingMode = action.routingMode
                )
                ledgerRepository.upsertInstitution(updated)
                ensureLinkedAppsMonitored(cleanPackages, updated)
                _effects.emit(WalletUiEffect.ShowSnackbar("Banco '${updated.name}' actualizado"))
            }

            is WalletAction.DeleteInstitution -> viewModelScope.launch {
                ledgerRepository.deleteInstitution(action.institutionId, action.moveTransactionsToOtros)
                val detail = if (action.moveTransactionsToOtros) {
                    "Banco '${action.institutionName}' eliminado (movimientos movidos a Otros)"
                } else {
                    "Banco '${action.institutionName}' eliminado"
                }
                _effects.emit(WalletUiEffect.ShowSnackbar(detail))
            }

            is WalletAction.ToggleInstitutionRoutingMode -> viewModelScope.launch {
                val nextMode = if (action.institution.routingMode == InstitutionRoutingMode.GLOBAL_ONLY) {
                    InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS
                } else {
                    InstitutionRoutingMode.GLOBAL_ONLY
                }
                ledgerRepository.upsertInstitution(action.institution.copy(routingMode = nextMode))
                val label = if (nextMode == InstitutionRoutingMode.GLOBAL_ONLY) {
                    "Modo Global activado para ${action.institution.name}"
                } else {
                    "Detección de subcuentas activada para ${action.institution.name}"
                }
                _effects.emit(WalletUiEffect.ShowSnackbar(label))
            }

            is WalletAction.CreateAccountOrSubAccount -> viewModelScope.launch {
                val parentInstColor = action.institutionId?.let { id ->
                    ledgerRepository.getInstitutionsSnapshot().firstOrNull { it.id == id }?.colorHex
                } ?: 0xFF2E7D32L
                val acct = Account(
                    id = "acct_${UUID.randomUUID().toString().take(8)}",
                    institutionId = action.institutionId,
                    parentAccountId = action.parentAccountId,
                    name = action.name.trim(),
                    type = action.type,
                    currency = action.currency,
                    accountNumberHint = action.accountNumberHint?.trim()?.trimStart('*')?.takeIf { it.isNotBlank() },
                    initialBalanceMinor = action.initialBalanceMinor,
                    creditLimitMinor = action.creditLimitMinor,
                    colorHex = parentInstColor
                )
                ledgerRepository.upsertAccount(acct)
                _effects.emit(WalletUiEffect.ShowSnackbar("Cuenta '${acct.name}' (${acct.currency.name}) guardada"))
            }

            is WalletAction.UpdateAccount -> viewModelScope.launch {
                val trimmed = action.newName.trim().ifBlank { action.account.name }
                ledgerRepository.upsertAccount(
                    action.account.copy(
                        name = trimmed,
                        type = action.newType,
                        initialBalanceMinor = action.newInitialBalanceMinor,
                        colorHex = action.newColorHex
                    )
                )
                _effects.emit(WalletUiEffect.ShowSnackbar("Cuenta '$trimmed' actualizada"))
            }

            is WalletAction.DeleteAccount -> viewModelScope.launch {
                ledgerRepository.deleteAccount(action.accountId, action.moveTransactionsToOtros)
                _effects.emit(WalletUiEffect.ShowSnackbar("Cuenta '${action.accountName}' eliminada"))
            }

            is WalletAction.RenameAccount -> viewModelScope.launch {
                val trimmed = action.newName.trim()
                if (trimmed.isNotBlank()) {
                    ledgerRepository.upsertAccount(action.account.copy(name = trimmed))
                    _effects.emit(WalletUiEffect.ShowSnackbar("Cuenta renombrada a '$trimmed'"))
                }
            }

            is WalletAction.AcceptSubAccountSuggestion -> viewModelScope.launch {
                val created = resolveSubAccountSuggestion.acceptAndCreateSubAccount(
                    suggestionId = action.suggestionId,
                    customName = action.customName,
                    type = action.type,
                    currency = action.currency,
                    retroactivelyMoveMatchingTransactions = action.retroactivelyMove
                )
                if (created != null) {
                    _effects.emit(
                        WalletUiEffect.ShowSnackbar("Subcuenta '${created.name}' creada y vinculada a *${created.accountNumberHint}")
                    )
                }
            }

            is WalletAction.KeepSuggestionInGlobal -> viewModelScope.launch {
                resolveSubAccountSuggestion.keepInGlobalAccount(action.suggestionId)
                _effects.emit(WalletUiEffect.ShowSnackbar("Se mantendrá en la cuenta global del banco"))
            }

            is WalletAction.RecordManualTransaction -> viewModelScope.launch {
                val tx = recordManualTransaction(
                    type = action.type,
                    originalMoney = action.originalMoney,
                    accountId = action.accountId,
                    destinationAccountId = action.destinationAccountId,
                    categoryId = action.categoryId,
                    merchantName = action.merchantName,
                    note = action.note,
                    overrideTimestampEpochMillis = action.customTimestampEpochMillis,
                    customRateToAccount = action.customRateToAccount
                )
                if (tx != null) {
                    _effects.emit(WalletUiEffect.ShowSnackbar("Movimiento registrado (${tx.originalMoney.format(true)})"))
                }
            }

            is WalletAction.UpdateTransaction -> viewModelScope.launch {
                val tx = recordManualTransaction(
                    existingTransactionId = action.transactionId,
                    type = action.type,
                    originalMoney = action.originalMoney,
                    accountId = action.accountId,
                    destinationAccountId = action.destinationAccountId,
                    categoryId = action.categoryId,
                    merchantName = action.merchantName,
                    note = action.note,
                    overrideTimestampEpochMillis = action.customTimestampEpochMillis,
                    customRateToAccount = action.customRateToAccount
                )
                if (tx != null) {
                    _effects.emit(WalletUiEffect.ShowSnackbar("Movimiento actualizado (${tx.originalMoney.format(true)})"))
                }
            }

            is WalletAction.DeleteTransaction -> viewModelScope.launch {
                ledgerRepository.deleteTransaction(action.transactionId)
                _effects.emit(WalletUiEffect.ShowSnackbar("Movimiento eliminado"))
            }

            is WalletAction.DeleteTransactions -> viewModelScope.launch {
                if (action.transactionIds.isEmpty()) return@launch
                ledgerRepository.deleteTransactions(action.transactionIds)
                val count = action.transactionIds.size
                val msg = if (count == 1) "1 movimiento eliminado" else "$count movimientos eliminados"
                _effects.emit(WalletUiEffect.ShowSnackbar(msg))
            }

            is WalletAction.ApproveDraftAsTransaction -> viewModelScope.launch {
                val tx = approveNotificationDraft.approveAsTransaction(
                    notificationId = action.notificationId,
                    type = action.type,
                    originalMoney = action.originalMoney,
                    accountId = action.accountId,
                    destinationAccountId = action.destinationAccountId,
                    categoryId = action.categoryId,
                    merchantName = action.merchantName
                )
                if (tx != null) {
                    _effects.emit(WalletUiEffect.ShowSnackbar("Confirmado y aprendido automáticamente"))
                }
            }

            is WalletAction.ApproveReversalPairing -> viewModelScope.launch {
                val reversed = approveNotificationDraft.approveReversalPairing(
                    reversalNotificationId = action.reversalNotificationId,
                    originalTransactionId = action.originalTransactionId
                )
                if (reversed != null) {
                    _effects.emit(WalletUiEffect.ShowSnackbar("Reverso empatado con '${reversed.merchantName}'"))
                }
            }

            is WalletAction.DismissDraft -> viewModelScope.launch {
                approveNotificationDraft.dismissNotification(action.notificationId)
                _effects.emit(WalletUiEffect.ShowSnackbar("Notificación descartada"))
            }

            is WalletAction.SimulateNotification -> viewModelScope.launch {
                val res = processIncomingNotification(
                    input = RawNotificationInput(
                        packageName = action.packageName,
                        appDisplayName = action.appDisplayName,
                        title = action.title,
                        body = action.body,
                        postedAtEpochMillis = System.currentTimeMillis()
                    ),
                    bypassAppFilter = true
                )
                if (res is NotificationProcessResult.Recorded) {
                    val statusMsg = when (res.notification.processingStatus.name) {
                        "AUTO_POSTED" -> "Registrada automáticamente: ${res.notification.extractedMoney?.format(true).orEmpty()}"
                        "MERGED_DUPLICATE" -> "Notificación doble detectada y fusionada sin duplicar gasto"
                        "AUTO_REVERSED" -> "Compra reversada empatada automáticamente (gasto neto = 0)"
                        "DECLINED_INFO" -> "Compra rechazada registrada sin descontar saldo"
                        "BLOCKED_SMISHING" -> "Alerta: SMS bloqueado por enlace sospechoso (Anti-Smishing)"
                        "IGNORED_NOISE" -> "Ignorada por filtro de ruido / OTP"
                        else -> "Enviada a la Bandeja de Revisión para confirmar"
                    }
                    _effects.emit(WalletUiEffect.ShowSnackbar(statusMsg))
                }
            }

            is WalletAction.ToggleMonitoredApp -> viewModelScope.launch {
                ledgerRepository.upsertMonitoredApp(
                    MonitoredAppConfig(
                        packageName = action.packageName,
                        displayName = action.displayName,
                        isEnabled = action.enabled,
                        isLikelyFinancialOrSms = action.isLikelyFinancial
                    )
                )
            }

            WalletAction.ExportJsonBackup -> viewModelScope.launch {
                val json = backupService.exportFullBackupJson()
                _effects.emit(
                    WalletUiEffect.RequestSaveFile(
                        suggestedFileName = "custom_wallet_backup_${LocalDate.now()}.json",
                        mimeType = "application/json",
                        content = json
                    )
                )
            }

            WalletAction.ExportCsv -> viewModelScope.launch {
                val csv = backupService.exportTransactionsCsv()
                _effects.emit(
                    WalletUiEffect.RequestSaveFile(
                        suggestedFileName = "custom_wallet_movimientos_${LocalDate.now()}.csv",
                        mimeType = "text/csv",
                        content = csv
                    )
                )
            }

            is WalletAction.ImportJsonBackup -> viewModelScope.launch {
                val result = backupService.importFullBackupJson(action.jsonContent)
                val msg = result.fold(
                    onSuccess = { count -> "Backup restaurado con éxito ($count movimientos)" },
                    onFailure = { "Error al restaurar archivo JSON: ${it.message}" }
                )
                _effects.emit(WalletUiEffect.ShowSnackbar(msg))
            }

            is WalletAction.CreateAutoContributionRule -> viewModelScope.launch {
                val today = LocalDate.now()
                val chosenDayOfWeek = action.dayOfWeek.coerceIn(1, 7)
                val initialNextDate = if (action.triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR) {
                    val parsedCustomStart = action.customStartDateIso?.let { iso ->
                        runCatching { LocalDate.parse(iso) }.getOrNull()
                    }
                    when {
                        action.frequency == ContributionFrequency.CUSTOM_DAYS && parsedCustomStart != null -> parsedCustomStart
                        action.executeFirstTodayIfCalendar -> today
                        else -> ContributionScheduleCalculator.computeInitialDateOnOrAfter(
                            today = today,
                            frequency = action.frequency,
                            dayOfMonth = action.dayOfMonth,
                            dayOfWeek = chosenDayOfWeek
                        )
                    }.toString()
                } else {
                    ""
                }

                val rule = AutoContributionRule(
                    id = "auto_rule_${UUID.randomUUID().toString().take(8)}",
                    name = action.name.trim(),
                    isEnabled = true,
                    targetAccountId = action.targetAccountId,
                    fundingMode = action.fundingMode,
                    sourceAccountId = action.sourceAccountId,
                    incomeCategoryId = action.incomeCategoryId,
                    triggerType = action.triggerType,
                    frequency = action.frequency,
                    dayOfMonth = action.dayOfMonth.coerceIn(1, 31),
                    dayOfWeek = chosenDayOfWeek,
                    customIntervalDays = action.customIntervalDays.coerceAtLeast(1),
                    fixedMoney = action.fixedMoney,
                    nextExecutionDateIso = initialNextDate,
                    incomeTriggerAccountId = action.incomeTriggerAccountId,
                    incomeTriggerCategoryId = action.incomeTriggerCategoryId,
                    calculationMode = action.calculationMode,
                    percentageValue = action.percentageValue.coerceIn(0.1, 100.0),
                    targetGoalMoney = action.targetGoalMoney
                )
                ledgerRepository.upsertAutoContributionRule(rule)
                val executed = if (rule.triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR) {
                    evaluateScheduledContributions(today)
                } else {
                    emptyList()
                }
                val snack = if (executed.isNotEmpty()) {
                    "Regla '${rule.name}' creada y primer aporte ejecutado hoy"
                } else {
                    "Regla de aporte automático '${rule.name}' activada"
                }
                _effects.emit(WalletUiEffect.ShowSnackbar(snack))
            }

            is WalletAction.ToggleAutoContributionRule -> viewModelScope.launch {
                ledgerRepository.upsertAutoContributionRule(action.rule.copy(isEnabled = action.enabled))
                if (action.enabled) {
                    evaluateScheduledContributions()
                }
            }

            is WalletAction.RunAutoContributionNow -> viewModelScope.launch {
                val tx = executeAutoContributionNow(action.ruleId)
                if (tx != null) {
                    _effects.emit(
                        WalletUiEffect.ShowSnackbar("Aporte ejecutado: ${tx.originalMoney.format(true)}")
                    )
                } else {
                    _effects.emit(
                        WalletUiEffect.ShowSnackbar("Para ejecutar manualmente, configura un monto fijo en la regla")
                    )
                }
            }

            is WalletAction.DeleteAutoContributionRule -> viewModelScope.launch {
                ledgerRepository.deleteAutoContributionRule(action.ruleId)
                _effects.emit(WalletUiEffect.ShowSnackbar("Regla de aporte eliminada"))
            }

            is WalletAction.ReorderInstitutions -> viewModelScope.launch {
                ledgerRepository.updateInstitutionsOrder(action.orderedInstitutionIds)
            }

            is WalletAction.ReorderAccountGroups -> viewModelScope.launch {
                settingsRepository.setAccountGroupOrder(action.orderedGroupKeys)
                val instIds = action.orderedGroupKeys.filterNot {
                    it == com.camilo.wallet.domain.model.DefaultCatalog.GROUP_KEY_EFECTIVO ||
                        it == com.camilo.wallet.domain.model.DefaultCatalog.GROUP_KEY_OTROS
                }
                if (instIds.isNotEmpty()) {
                    ledgerRepository.updateInstitutionsOrder(instIds)
                }
            }

            is WalletAction.ReorderAccounts -> viewModelScope.launch {
                ledgerRepository.updateAccountsOrder(action.orderedAccountIds)
            }

            is WalletAction.ReorderDashboardWidgets -> viewModelScope.launch {
                settingsRepository.setDashboardWidgetOrder(action.orderedWidgets)
            }

            is WalletAction.UpdateEvolutionConfig -> viewModelScope.launch {
                settingsRepository.setEvolutionChartConfig(action.config)
            }

            is WalletAction.ChangeBalanceTrendPeriod -> viewModelScope.launch {
                settingsRepository.setBalanceTrendPeriod(action.period)
            }

            is WalletAction.ChangeCashFlowPeriod -> viewModelScope.launch {
                settingsRepository.setCashFlowPeriod(action.period)
            }

            is WalletAction.CreateCategory -> viewModelScope.launch {
                val trimmed = action.name.trim()
                if (trimmed.isBlank()) return@launch
                val newCat = Category(
                    id = "cat_custom_${UUID.randomUUID().toString().take(8)}",
                    name = trimmed,
                    type = action.type,
                    iconKey = if (action.type == CategoryType.INCOME) "payments" else "label",
                    colorHex = action.colorHex
                )
                ledgerRepository.upsertCategory(newCat)
                _effects.emit(WalletUiEffect.ShowSnackbar("Categoría '$trimmed' creada"))
            }

            is WalletAction.DeleteCategory -> viewModelScope.launch {
                ledgerRepository.deleteCategory(action.categoryId)
                _effects.emit(WalletUiEffect.ShowSnackbar("Categoría '${action.name}' eliminada"))
            }

            is WalletAction.ReorderCategories -> viewModelScope.launch {
                settingsRepository.setCategoryOrder(action.orderedCategoryIds)
            }

            is WalletAction.DeleteNotifications -> viewModelScope.launch {
                if (action.notificationIds.isEmpty()) return@launch
                ledgerRepository.deleteNotifications(action.notificationIds)
                val count = action.notificationIds.size
                val msg = if (count == 1) "1 notificación eliminada" else "$count notificaciones eliminadas"
                _effects.emit(WalletUiEffect.ShowSnackbar(msg))
            }

            is WalletAction.SetGoogleWalletLinkedAccount -> viewModelScope.launch {
                settingsRepository.setGoogleWalletLinkedAccountId(action.accountId)
                val msg = if (action.accountId.isNullOrBlank()) {
                    "Google Wallet sin enlazar: los pagos solitarios irán a Otros"
                } else {
                    val acctName = ledgerRepository.getAccountsSnapshot()
                        .firstOrNull { it.id == action.accountId }?.name ?: "la cuenta elegida"
                    "Google Wallet enlazado a '$acctName'"
                }
                _effects.emit(WalletUiEffect.ShowSnackbar(msg))
            }
        }
    }

    private suspend fun ensureLinkedAppsMonitored(
        packageNames: List<String>,
        institution: FinancialInstitution
    ) {
        if (packageNames.isEmpty()) return
        val existingByPkg = ledgerRepository.getMonitoredAppsSnapshot().associateBy { it.packageName }
        val installedByPkg = transientState.value.installedApps.associateBy { it.packageName }
        packageNames.forEach { pkg ->
            val displayName = installedByPkg[pkg]?.displayName
                ?: existingByPkg[pkg]?.displayName
                ?: institution.name
            ledgerRepository.upsertMonitoredApp(
                MonitoredAppConfig(
                    packageName = pkg,
                    displayName = displayName,
                    isEnabled = true,
                    isLikelyFinancialOrSms = true,
                    linkedInstitutionId = institution.id
                )
            )
        }
    }

    private suspend fun refreshInstalledAppsAndListenerState() {
        val granted = runCatching { installedAppsProvider.isNotificationListenerEnabled() }.getOrDefault(false)
        // Update permission immediately before querying installed apps so it never flashes false!
        transientState.update { it.copy(isNotificationAccessGranted = granted) }
        val apps = runCatching { installedAppsProvider.getInstalledApps() }.getOrDefault(emptyList())
        transientState.update {
            it.copy(
                installedApps = apps,
                isNotificationAccessGranted = granted
            )
        }
    }

    private suspend fun silentRefreshFx() {
        transientState.update { it.copy(isRefreshingFx = true) }
        exchangeRateRepository.refreshRatesForCurrency(CurrencyCode.USD, "latest")
        transientState.update { it.copy(isRefreshingFx = false) }
    }

    private data class LedgerBundle(
        val dashboard: DashboardSummary,
        val institutions: List<FinancialInstitution>,
        val accounts: List<Account>,
        val categories: List<Category>,
        val transactions: List<LedgerTransaction>
    )

    private data class ConfigBundle(
        val notifications: List<NotificationRecord>,
        val monitoredApps: List<MonitoredAppConfig>,
        val baseCurrency: CurrencyCode,
        val offlineFxOnly: Boolean,
        val theme: AppThemePreference
    )

    private data class DashboardPrefsBundle(
        val widgetOrder: List<DashboardWidgetId>,
        val evolutionConfig: EvolutionChartConfig,
        val googleWalletLinkedAccountId: String?,
        val categoryOrder: List<String>
    )
}
