package com.camilo.wallet.domain.usecase

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.BalanceTrendPeriod
import com.camilo.wallet.domain.model.CashFlowPeriod
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.EvolutionGroupingMode
import com.camilo.wallet.domain.model.EvolutionRangePreset
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.SubAccountSuggestionStatus
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class AccountBalanceOverview(
    val account: Account,
    val nativeBalance: Money,
    val convertedBaseBalance: Money
)

data class InstitutionBalanceGroup(
    val groupKey: String,
    val institution: FinancialInstitution?,
    val groupTitle: String,
    val totalInBaseCurrency: Money,
    val globalAccount: AccountBalanceOverview?,
    val subAccounts: List<AccountBalanceOverview>,
    val accentColorHex: Long = 0xFF607D8BL
)

data class CategorySpendSlice(
    val category: Category,
    val amountInBase: Money,
    val shareFraction: Float,
    val transactionCount: Int
)

data class MonthlyTrendPoint(
    val yearMonth: String, // YYYY-MM
    val labelEs: String,
    val incomeInBase: Money,
    val expenseInBase: Money
)

data class BalanceTrendPoint(
    val dateIso: String,
    val axisLabelEs: String,
    val fullDateLabelEs: String,
    val balanceInBase: Money
)

data class DashboardSummary(
    val baseCurrency: CurrencyCode,
    val totalNetWorthInBase: Money,
    val availableLiquidInBase: Money,
    val creditCardDebtInBase: Money,
    val currentMonthIncomeInBase: Money,
    val currentMonthExpenseInBase: Money,
    val currentMonthNetCashFlowInBase: Money,
    val institutionGroups: List<InstitutionBalanceGroup>,
    val categoryBreakdown: List<CategorySpendSlice>,
    val sixMonthTrend: List<MonthlyTrendPoint>,
    val pendingReviewNotifications: List<NotificationRecord>,
    val pendingSubAccountSuggestions: List<DiscoveredSubAccountSuggestion>,
    val recentTransactions: List<LedgerTransaction>,
    val latestFxProviderLabel: String,
    val activeAutoContributionRules: List<AutoContributionRule> = emptyList(),
    val evolutionConfig: EvolutionChartConfig = EvolutionChartConfig(),
    val evolutionSubtitleEs: String = "Últimos 6 meses",
    val cashFlowPeriod: CashFlowPeriod = CashFlowPeriod.THIS_MONTH,
    val balanceTrendPeriod: BalanceTrendPeriod = BalanceTrendPeriod.LAST_7_DAYS,
    val balanceTrendPoints: List<BalanceTrendPoint> = emptyList(),
    val balanceTrendDeltaInBase: Money = Money.zero(baseCurrency)
)

class ObserveDashboardSummaryUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val settingsRepository: SettingsRepository
) {

    operator fun invoke(
        referenceYearMonth: YearMonth = YearMonth.now()
    ): Flow<DashboardSummary> {
        val coreFlow = combine(
            ledgerRepository.observeInstitutions(),
            ledgerRepository.observeAccounts(),
            ledgerRepository.observeCategories(),
            ledgerRepository.observeTransactions()
        ) { institutions, accounts, categories, transactions ->
            Quad(institutions, accounts, categories, transactions)
        }

        val auxFlow = combine(
            ledgerRepository.observePendingReviewNotifications(),
            ledgerRepository.observeSubAccountSuggestions(),
            settingsRepository.observeBaseCurrency(),
            exchangeRateRepository.observeCachedRates()
        ) { pendingNotifs, suggestions, baseCurrency, cachedRates ->
            Quad(pendingNotifs, suggestions, baseCurrency, cachedRates)
        }

        val prefsFlow = combine(
            settingsRepository.observeEvolutionChartConfig(),
            settingsRepository.observeAccountGroupOrder(),
            settingsRepository.observeBalanceTrendPeriod(),
            settingsRepository.observeCashFlowPeriod()
        ) { evoConfig, groupOrder, trendPeriod, cashFlowPeriod ->
            Quad(evoConfig, groupOrder, trendPeriod, cashFlowPeriod)
        }

        return combine(
            coreFlow,
            auxFlow,
            ledgerRepository.observeAutoContributionRules(),
            prefsFlow
        ) { core, aux, autoRules, prefs ->
            buildSummary(
                institutions = core.first,
                accounts = core.second.filter { !it.isArchived },
                categories = core.third,
                transactions = core.fourth,
                pendingNotifs = aux.first,
                suggestions = aux.second.filter { it.status == SubAccountSuggestionStatus.PENDING },
                baseCurrency = aux.third,
                cachedRates = aux.fourth,
                autoContributionRules = autoRules.filter { it.isEnabled },
                evolutionConfig = prefs.first,
                accountGroupOrder = prefs.second,
                balanceTrendPeriod = prefs.third,
                cashFlowPeriod = prefs.fourth,
                referenceYearMonth = referenceYearMonth
            )
        }
    }

    fun buildSummary(
        institutions: List<FinancialInstitution>,
        accounts: List<Account>,
        categories: List<Category>,
        transactions: List<LedgerTransaction>,
        pendingNotifs: List<NotificationRecord>,
        suggestions: List<DiscoveredSubAccountSuggestion>,
        baseCurrency: CurrencyCode,
        cachedRates: List<ExchangeRateQuote>,
        autoContributionRules: List<AutoContributionRule> = emptyList(),
        evolutionConfig: EvolutionChartConfig = EvolutionChartConfig(),
        accountGroupOrder: List<String> = emptyList(),
        balanceTrendPeriod: BalanceTrendPeriod = BalanceTrendPeriod.LAST_7_DAYS,
        cashFlowPeriod: CashFlowPeriod = CashFlowPeriod.THIS_MONTH,
        referenceYearMonth: YearMonth = YearMonth.now(),
        referenceDate: LocalDate = LocalDate.now()
    ): DashboardSummary {
        val approvedTxs = transactions.filter { it.lifecycleStatus == TransactionLifecycleStatus.APPROVED }

        // 1. Compute native balance for each account
        val nativeBalanceMinorByAccount = accounts.associate { it.id to it.initialBalanceMinor }.toMutableMap()
        for (tx in approvedTxs) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    nativeBalanceMinorByAccount[tx.accountId] =
                        (nativeBalanceMinorByAccount[tx.accountId] ?: 0L) - tx.accountMoney.amountMinor
                }
                TransactionType.INCOME -> {
                    nativeBalanceMinorByAccount[tx.accountId] =
                        (nativeBalanceMinorByAccount[tx.accountId] ?: 0L) + tx.accountMoney.amountMinor
                }
                TransactionType.TRANSFER -> {
                    nativeBalanceMinorByAccount[tx.accountId] =
                        (nativeBalanceMinorByAccount[tx.accountId] ?: 0L) - tx.accountMoney.amountMinor
                    val destId = tx.destinationAccountId
                    if (destId != null) {
                        val destAcct = accounts.firstOrNull { it.id == destId }
                        val creditedMinor = tx.destinationMoney?.amountMinor ?: if (destAcct != null) {
                            val r = exchangeRateRepository.getCachedOrFallbackRateSync(
                                tx.originalMoney.currency, destAcct.currency, tx.dateIso, cachedRates
                            )
                            tx.originalMoney.convertTo(destAcct.currency, r).amountMinor
                        } else {
                            0L
                        }
                        nativeBalanceMinorByAccount[destId] =
                            (nativeBalanceMinorByAccount[destId] ?: 0L) + creditedMinor
                    }
                }
            }
        }

        val todayIso = "$referenceYearMonth-01"
        val accountOverviews = accounts.map { acct ->
            val native = Money(nativeBalanceMinorByAccount[acct.id] ?: 0L, acct.currency)
            val rateToBase = exchangeRateRepository.getCachedOrFallbackRateSync(
                acct.currency, baseCurrency, "latest", cachedRates
            )
            val converted = native.convertTo(baseCurrency, rateToBase)
            AccountBalanceOverview(acct, native, converted)
        }

        val totalNetWorthMinor = accountOverviews.sumOf { it.convertedBaseBalance.amountMinor }
        // Liquidez = only positive balances available in non-credit-card accounts
        val liquidMinor = accountOverviews
            .filter { !it.account.isCreditCard && it.convertedBaseBalance.amountMinor > 0L }
            .sumOf { it.convertedBaseBalance.amountMinor }
        // Deuda = absolute sum of ALL negative account balances (credit cards + accounts in negative)
        val creditDebtMinor = accountOverviews
            .filter { it.convertedBaseBalance.amountMinor < 0L }
            .sumOf { -it.convertedBaseBalance.amountMinor }

        // 2. Group hierarchically by Institution (Global Account + Sub-Accounts/Cards) + Standalone / Otros
        val institutionsById = institutions.associateBy { it.id }
        val groupedByInst = accountOverviews.groupBy { it.account.institutionId }
        val institutionGroups = mutableListOf<InstitutionBalanceGroup>()

        for ((instId, overviews) in groupedByInst) {
            if (instId != null) {
                val inst = institutionsById[instId]
                val globalOverview = overviews.firstOrNull { it.account.parentAccountId == null }
                val subOverviews = overviews
                    .filter { it.idOrNull() != globalOverview?.account?.id }
                    .sortedWith(compareBy<AccountBalanceOverview> { it.account.sortOrder }.thenBy { it.account.name.lowercase() })
                val groupTotalMinor = overviews.sumOf { it.convertedBaseBalance.amountMinor }
                institutionGroups.add(
                    InstitutionBalanceGroup(
                        groupKey = inst?.id ?: instId,
                        institution = inst,
                        groupTitle = inst?.name ?: "Otros",
                        totalInBaseCurrency = Money(groupTotalMinor, baseCurrency),
                        globalAccount = globalOverview,
                        subAccounts = subOverviews,
                        accentColorHex = inst?.colorHex ?: globalOverview?.account?.colorHex
                            ?: com.camilo.wallet.domain.model.DefaultCatalog.OTROS_COLOR_HEX
                    )
                )
            } else {
                // Separate dedicated "Otros" bucket from Cash / other standalone accounts cleanly
                val cashOverviews = overviews.filter {
                    it.account.type == com.camilo.wallet.domain.model.AccountType.CASH &&
                        it.account.id != com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID
                }.sortedWith(compareBy<AccountBalanceOverview> { it.account.sortOrder }.thenBy { it.account.name.lowercase() })
                val otrosOverviews = overviews.filter { it !in cashOverviews }
                    .sortedWith(compareBy<AccountBalanceOverview> { it.account.sortOrder }.thenBy { it.account.name.lowercase() })

                if (cashOverviews.isNotEmpty()) {
                    val cashTotal = cashOverviews.sumOf { it.convertedBaseBalance.amountMinor }
                    institutionGroups.add(
                        InstitutionBalanceGroup(
                            groupKey = com.camilo.wallet.domain.model.DefaultCatalog.GROUP_KEY_EFECTIVO,
                            institution = null,
                            groupTitle = "Efectivo",
                            totalInBaseCurrency = Money(cashTotal, baseCurrency),
                            globalAccount = cashOverviews.first(),
                            subAccounts = cashOverviews.drop(1),
                            accentColorHex = cashOverviews.first().account.colorHex
                        )
                    )
                }

                if (otrosOverviews.isNotEmpty()) {
                    val otrosTotal = otrosOverviews.sumOf { it.convertedBaseBalance.amountMinor }
                    val mainOtros = otrosOverviews.firstOrNull {
                        it.account.id == com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID
                    } ?: otrosOverviews.first()
                    institutionGroups.add(
                        InstitutionBalanceGroup(
                            groupKey = com.camilo.wallet.domain.model.DefaultCatalog.GROUP_KEY_OTROS,
                            institution = null,
                            groupTitle = "Otros",
                            totalInBaseCurrency = Money(otrosTotal, baseCurrency),
                            globalAccount = mainOtros,
                            subAccounts = otrosOverviews.filter { it.account.id != mainOtros.account.id },
                            accentColorHex = com.camilo.wallet.domain.model.DefaultCatalog.OTROS_COLOR_HEX
                        )
                    )
                }
            }
        }

        val orderIndexByKey = accountGroupOrder.withIndex().associate { it.value to it.index }
        val sortedInstitutionGroups = institutionGroups.sortedWith(
            compareBy<InstitutionBalanceGroup> { group ->
                val explicitIdx = orderIndexByKey[group.groupKey]
                when {
                    explicitIdx != null -> explicitIdx
                    accountGroupOrder.isNotEmpty() -> 5_000 + (group.institution?.sortOrder ?: if (group.groupKey == com.camilo.wallet.domain.model.DefaultCatalog.GROUP_KEY_EFECTIVO) 1_000 else 2_000)
                    group.institution != null -> group.institution.sortOrder
                    group.groupKey == com.camilo.wallet.domain.model.DefaultCatalog.GROUP_KEY_EFECTIVO -> 10_000
                    else -> 20_000
                }
            }.thenBy { it.groupTitle.lowercase() }
        )

        // 3. Convert each transaction dynamically to Base Currency using its historical transaction date!
        fun txAmountInBase(tx: LedgerTransaction): Money {
            val rate = exchangeRateRepository.getCachedOrFallbackRateSync(
                tx.originalMoney.currency,
                baseCurrency,
                tx.dateIso.ifBlank { todayIso },
                cachedRates
            )
            return tx.originalMoney.convertTo(baseCurrency, rate)
        }

        val cashFlowStartDate = when (cashFlowPeriod) {
            CashFlowPeriod.TODAY -> referenceDate
            CashFlowPeriod.THIS_WEEK -> referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            CashFlowPeriod.LAST_7_DAYS -> referenceDate.minusDays(6)
            CashFlowPeriod.THIS_MONTH -> referenceYearMonth.atDay(1)
            CashFlowPeriod.LAST_30_DAYS -> referenceDate.minusDays(29)
            CashFlowPeriod.THIS_YEAR -> referenceDate.withDayOfYear(1)
        }
        val cashFlowEndDate = if (cashFlowPeriod == CashFlowPeriod.THIS_MONTH) {
            referenceYearMonth.atEndOfMonth()
        } else {
            referenceDate
        }
        val cashFlowTxs = approvedTxs.filter { tx ->
            val parsed = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull()
            parsed != null && !parsed.isBefore(cashFlowStartDate) && !parsed.isAfter(cashFlowEndDate)
        }

        val monthIncomeMinor = cashFlowTxs
            .filter { it.type == TransactionType.INCOME }
            .sumOf { txAmountInBase(it).amountMinor }
        val monthExpenseMinor = cashFlowTxs
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { txAmountInBase(it).amountMinor }

        // 4. Category breakdown for selected cash-flow period expenses (fallback to all approved expenses if empty)
        val expensePool = cashFlowTxs.filter { it.type == TransactionType.EXPENSE }
            .ifEmpty { approvedTxs.filter { it.type == TransactionType.EXPENSE } }
        val categoriesById = categories.associateBy { it.id }
        val totalCategoryPoolMinor = expensePool.sumOf { txAmountInBase(it).amountMinor }.coerceAtLeast(1L)

        val categoryBreakdown = expensePool
            .groupBy { it.categoryId ?: "cat_other_expense" }
            .mapNotNull { (catId, txs) ->
                val cat = categoriesById[catId] ?: categories.firstOrNull() ?: return@mapNotNull null
                val sumMinor = txs.sumOf { txAmountInBase(it).amountMinor }
                CategorySpendSlice(
                    category = cat,
                    amountInBase = Money(sumMinor, baseCurrency),
                    shareFraction = (sumMinor.toDouble() / totalCategoryPoolMinor.toDouble()).toFloat(),
                    transactionCount = txs.size
                )
            }
            .sortedByDescending { it.amountInBase.amountMinor }

        // 5. Dynamic Evolution Trend (1 week, 1 month, 3/6 months, custom start..end, or every N days!)
        val (evolutionPoints, evolutionSubtitle) = buildEvolutionTrend(
            approvedTxs = approvedTxs,
            config = evolutionConfig,
            baseCurrency = baseCurrency,
            referenceYearMonth = referenceYearMonth,
            referenceDate = referenceDate,
            txAmountInBase = ::txAmountInBase
        )

        // 5b. Total Balance Trend (day-by-day net worth over chosen period!)
        val balanceTrendPoints = buildBalanceTrendSeries(
            accounts = accounts,
            approvedTxs = approvedTxs,
            period = balanceTrendPeriod,
            baseCurrency = baseCurrency,
            cachedRates = cachedRates,
            referenceDate = referenceDate
        )
        val balanceTrendDeltaMinor = if (balanceTrendPoints.size >= 2) {
            balanceTrendPoints.last().balanceInBase.amountMinor -
                balanceTrendPoints.first().balanceInBase.amountMinor
        } else {
            0L
        }

        val latestProvider = cachedRates.maxByOrNull { it.fetchedAtEpochMillis }?.provider ?: "Tasas locales de referencia"

        return DashboardSummary(
            baseCurrency = baseCurrency,
            totalNetWorthInBase = Money(totalNetWorthMinor, baseCurrency),
            availableLiquidInBase = Money(liquidMinor, baseCurrency),
            creditCardDebtInBase = Money(creditDebtMinor, baseCurrency),
            currentMonthIncomeInBase = Money(monthIncomeMinor, baseCurrency),
            currentMonthExpenseInBase = Money(monthExpenseMinor, baseCurrency),
            currentMonthNetCashFlowInBase = Money(monthIncomeMinor - monthExpenseMinor, baseCurrency),
            institutionGroups = sortedInstitutionGroups,
            categoryBreakdown = categoryBreakdown,
            sixMonthTrend = evolutionPoints,
            pendingReviewNotifications = pendingNotifs.sortedByDescending { it.postedAtEpochMillis },
            pendingSubAccountSuggestions = suggestions.sortedByDescending { it.firstSeenEpochMillis },
            recentTransactions = transactions.sortedByDescending { it.timestampEpochMillis }.take(30),
            latestFxProviderLabel = latestProvider,
            activeAutoContributionRules = autoContributionRules,
            evolutionConfig = evolutionConfig,
            evolutionSubtitleEs = evolutionSubtitle,
            cashFlowPeriod = cashFlowPeriod,
            balanceTrendPeriod = balanceTrendPeriod,
            balanceTrendPoints = balanceTrendPoints,
            balanceTrendDeltaInBase = Money(balanceTrendDeltaMinor, baseCurrency)
        )
    }

    private fun buildBalanceTrendSeries(
        accounts: List<Account>,
        approvedTxs: List<LedgerTransaction>,
        period: BalanceTrendPeriod,
        baseCurrency: CurrencyCode,
        cachedRates: List<ExchangeRateQuote>,
        referenceDate: LocalDate
    ): List<BalanceTrendPoint> {
        val monthNamesEs = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
        val startDate = when (period) {
            BalanceTrendPeriod.THIS_WEEK -> referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            BalanceTrendPeriod.LAST_7_DAYS -> referenceDate.minusDays(6)
            BalanceTrendPeriod.LAST_30_DAYS -> referenceDate.minusDays(29)
            BalanceTrendPeriod.THIS_MONTH -> referenceDate.withDayOfMonth(1)
            BalanceTrendPeriod.THIS_YEAR -> referenceDate.withDayOfYear(1)
        }
        val totalDays = ChronoUnit.DAYS.between(startDate, referenceDate).coerceAtLeast(0L).toInt()
        val sampleStep = when {
            totalDays <= 31 -> 1
            totalDays <= 120 -> 4
            else -> 12
        }

        val sampleDates = buildList {
            var d = startDate
            while (!d.isAfter(referenceDate)) {
                add(d)
                d = d.plusDays(sampleStep.toLong())
            }
            if (isEmpty() || last() != referenceDate) {
                add(referenceDate)
            }
        }

        val parsedTxs = approvedTxs.mapNotNull { tx ->
            val d = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull() ?: return@mapNotNull null
            d to tx
        }
        val accountsById = accounts.associateBy { it.id }
        val rateToBaseByCurrency = accounts.map { it.currency }.distinct().associateWith { curr ->
            exchangeRateRepository.getCachedOrFallbackRateSync(curr, baseCurrency, "latest", cachedRates)
        }

        return sampleDates.map { targetDay ->
            val nativeByAcct = accounts.associate { it.id to it.initialBalanceMinor }.toMutableMap()
            for ((txDate, tx) in parsedTxs) {
                if (txDate.isAfter(targetDay)) continue
                when (tx.type) {
                    TransactionType.EXPENSE -> {
                        nativeByAcct[tx.accountId] = (nativeByAcct[tx.accountId] ?: 0L) - tx.accountMoney.amountMinor
                    }
                    TransactionType.INCOME -> {
                        nativeByAcct[tx.accountId] = (nativeByAcct[tx.accountId] ?: 0L) + tx.accountMoney.amountMinor
                    }
                    TransactionType.TRANSFER -> {
                        nativeByAcct[tx.accountId] = (nativeByAcct[tx.accountId] ?: 0L) - tx.accountMoney.amountMinor
                        val destId = tx.destinationAccountId
                        if (destId != null) {
                            val destAcct = accountsById[destId]
                            val creditedMinor = tx.destinationMoney?.amountMinor ?: if (destAcct != null) {
                                val r = exchangeRateRepository.getCachedOrFallbackRateSync(
                                    tx.originalMoney.currency, destAcct.currency, tx.dateIso, cachedRates
                                )
                                tx.originalMoney.convertTo(destAcct.currency, r).amountMinor
                            } else {
                                0L
                            }
                            nativeByAcct[destId] = (nativeByAcct[destId] ?: 0L) + creditedMinor
                        }
                    }
                }
            }
            val totalMinorOnDay = accounts.sumOf { acct ->
                val native = Money(nativeByAcct[acct.id] ?: 0L, acct.currency)
                val r = rateToBaseByCurrency[acct.currency] ?: 1.0
                native.convertTo(baseCurrency, r).amountMinor
            }
            val shortMonth = monthNamesEs[targetDay.monthValue - 1]
            val axisLabel = if (period == BalanceTrendPeriod.THIS_YEAR && totalDays > 60) {
                shortMonth
            } else {
                "${targetDay.dayOfMonth} $shortMonth"
            }
            val fullLabel = "${targetDay.dayOfMonth} $shortMonth ${targetDay.year}"
            BalanceTrendPoint(
                dateIso = targetDay.toString(),
                axisLabelEs = axisLabel,
                fullDateLabelEs = fullLabel,
                balanceInBase = Money(totalMinorOnDay, baseCurrency)
            )
        }
    }

    private fun buildEvolutionTrend(
        approvedTxs: List<LedgerTransaction>,
        config: EvolutionChartConfig,
        baseCurrency: CurrencyCode,
        referenceYearMonth: YearMonth,
        referenceDate: LocalDate,
        txAmountInBase: (LedgerTransaction) -> Money
    ): Pair<List<MonthlyTrendPoint>, String> {
        val monthNamesEs = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")

        val rawRange: Pair<LocalDate, LocalDate> = when (config.preset) {
            EvolutionRangePreset.LAST_7_DAYS -> referenceDate.minusDays(6) to referenceDate
            EvolutionRangePreset.LAST_30_DAYS -> referenceDate.minusDays(29) to referenceDate
            EvolutionRangePreset.LAST_3_MONTHS -> referenceYearMonth.minusMonths(2).atDay(1) to referenceDate
            EvolutionRangePreset.LAST_6_MONTHS -> referenceYearMonth.minusMonths(5).atDay(1) to referenceDate
            EvolutionRangePreset.CUSTOM_DATES -> {
                val start = config.customStartDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: referenceDate.minusDays(29)
                val end = config.customEndDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: referenceDate
                if (start.isAfter(end)) end to start else start to end
            }
        }
        val startDate = rawRange.first
        val endDate = rawRange.second
        val totalDays = ChronoUnit.DAYS.between(startDate, endDate).coerceAtLeast(0L) + 1L

        val effectiveMode = when (config.groupingMode) {
            EvolutionGroupingMode.AUTO -> when {
                config.preset == EvolutionRangePreset.LAST_6_MONTHS ||
                    config.preset == EvolutionRangePreset.LAST_3_MONTHS ||
                    totalDays > 65L -> EvolutionGroupingMode.MONTHLY
                totalDays <= 10L -> EvolutionGroupingMode.DAILY
                else -> EvolutionGroupingMode.EVERY_N_DAYS
            }
            else -> config.groupingMode
        }

        val effectiveStepDays = when (effectiveMode) {
            EvolutionGroupingMode.DAILY -> 1
            EvolutionGroupingMode.EVERY_N_DAYS -> {
                if (config.groupingMode == EvolutionGroupingMode.AUTO) 7
                else config.intervalDays.coerceIn(1, 90)
            }
            else -> 30
        }

        val parsedTxs = approvedTxs.mapNotNull { tx ->
            val d = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull() ?: return@mapNotNull null
            d to tx
        }

        val points = mutableListOf<MonthlyTrendPoint>()
        if (effectiveMode == EvolutionGroupingMode.MONTHLY) {
            var ym = YearMonth.from(startDate)
            val endYm = YearMonth.from(endDate)
            var safety = 0
            while (!ym.isAfter(endYm) && safety < 24) {
                safety++
                val prefix = ym.toString()
                val ymTxs = approvedTxs.filter { it.dateIso.startsWith(prefix) }
                val inc = ymTxs.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInBase(it).amountMinor }
                val exp = ymTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInBase(it).amountMinor }
                points.add(
                    MonthlyTrendPoint(
                        yearMonth = prefix,
                        labelEs = monthNamesEs[ym.monthValue - 1],
                        incomeInBase = Money(inc, baseCurrency),
                        expenseInBase = Money(exp, baseCurrency)
                    )
                )
                ym = ym.plusMonths(1)
            }
        } else {
            var cursor = startDate
            var safety = 0
            while (!cursor.isAfter(endDate) && safety < 62) {
                safety++
                val bucketEnd = cursor.plusDays((effectiveStepDays - 1).toLong()).let {
                    if (it.isAfter(endDate)) endDate else it
                }
                val bucketTxs = parsedTxs.filter { (d, _) -> !d.isBefore(cursor) && !d.isAfter(bucketEnd) }
                val inc = bucketTxs.filter { (_, tx) -> tx.type == TransactionType.INCOME }
                    .sumOf { (_, tx) -> txAmountInBase(tx).amountMinor }
                val exp = bucketTxs.filter { (_, tx) -> tx.type == TransactionType.EXPENSE }
                    .sumOf { (_, tx) -> txAmountInBase(tx).amountMinor }

                val label = if (cursor == bucketEnd) {
                    "${cursor.dayOfMonth} ${monthNamesEs[cursor.monthValue - 1]}"
                } else if (cursor.monthValue == bucketEnd.monthValue) {
                    "${cursor.dayOfMonth}-${bucketEnd.dayOfMonth} ${monthNamesEs[cursor.monthValue - 1]}"
                } else {
                    "${cursor.dayOfMonth}/${cursor.monthValue}-${bucketEnd.dayOfMonth}/${bucketEnd.monthValue}"
                }

                points.add(
                    MonthlyTrendPoint(
                        yearMonth = cursor.toString(),
                        labelEs = label,
                        incomeInBase = Money(inc, baseCurrency),
                        expenseInBase = Money(exp, baseCurrency)
                    )
                )
                cursor = bucketEnd.plusDays(1)
            }
        }

        val rangeLabel = when (config.preset) {
            EvolutionRangePreset.LAST_7_DAYS -> "Última semana"
            EvolutionRangePreset.LAST_30_DAYS -> "Último mes"
            EvolutionRangePreset.LAST_3_MONTHS -> "Últimos 3 meses"
            EvolutionRangePreset.LAST_6_MONTHS -> "Últimos 6 meses"
            EvolutionRangePreset.CUSTOM_DATES -> "$startDate a $endDate"
        }
        val groupLabel = when (effectiveMode) {
            EvolutionGroupingMode.DAILY -> "Diario"
            EvolutionGroupingMode.EVERY_N_DAYS -> "Cada $effectiveStepDays días"
            EvolutionGroupingMode.MONTHLY -> "Mensual"
            EvolutionGroupingMode.AUTO -> ""
        }
        val subtitle = if (groupLabel.isNotBlank()) "$rangeLabel • $groupLabel" else rangeLabel
        return points to subtitle
    }

    private fun AccountBalanceOverview.idOrNull(): String = account.id

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
