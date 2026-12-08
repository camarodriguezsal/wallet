package com.camilo.wallet.domain.usecase

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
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
import java.time.YearMonth

data class AccountBalanceOverview(
    val account: Account,
    val nativeBalance: Money,
    val convertedBaseBalance: Money
)

data class InstitutionBalanceGroup(
    val institution: FinancialInstitution?,
    val groupTitle: String,
    val totalInBaseCurrency: Money,
    val globalAccount: AccountBalanceOverview?,
    val subAccounts: List<AccountBalanceOverview>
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
    val activeAutoContributionRules: List<AutoContributionRule> = emptyList()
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

        return combine(
            coreFlow,
            auxFlow,
            ledgerRepository.observeAutoContributionRules()
        ) { core, aux, autoRules ->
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
        referenceYearMonth: YearMonth = YearMonth.now()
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
        val liquidMinor = accountOverviews
            .filter { !it.account.isCreditCard }
            .sumOf { it.convertedBaseBalance.amountMinor }
        val creditDebtMinor = accountOverviews
            .filter { it.account.isCreditCard && it.convertedBaseBalance.amountMinor < 0L }
            .sumOf { -it.convertedBaseBalance.amountMinor }

        // 2. Group hierarchically by Institution (Global Account + Sub-Accounts/Cards) + Standalone Accounts
        val institutionsById = institutions.associateBy { it.id }
        val groupedByInst = accountOverviews.groupBy { it.account.institutionId }
        val institutionGroups = mutableListOf<InstitutionBalanceGroup>()

        for ((instId, overviews) in groupedByInst) {
            val inst = instId?.let { institutionsById[it] }
            val globalOverview = overviews.firstOrNull { it.account.parentAccountId == null }
            val subOverviews = overviews.filter { it.idOrNull() != globalOverview?.account?.id }
            val groupTotalMinor = overviews.sumOf { it.convertedBaseBalance.amountMinor }
            institutionGroups.add(
                InstitutionBalanceGroup(
                    institution = inst,
                    groupTitle = inst?.name ?: "Efectivo y Otras Cuentas",
                    totalInBaseCurrency = Money(groupTotalMinor, baseCurrency),
                    globalAccount = globalOverview,
                    subAccounts = subOverviews
                )
            )
        }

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

        val currentYmPrefix = referenceYearMonth.toString() // e.g. "2026-12"
        val currentMonthTxs = approvedTxs.filter { it.dateIso.startsWith(currentYmPrefix) }

        val monthIncomeMinor = currentMonthTxs
            .filter { it.type == TransactionType.INCOME }
            .sumOf { txAmountInBase(it).amountMinor }
        val monthExpenseMinor = currentMonthTxs
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { txAmountInBase(it).amountMinor }

        // 4. Category breakdown for current month expenses (fallback to all approved expenses if current month empty)
        val expensePool = currentMonthTxs.filter { it.type == TransactionType.EXPENSE }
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

        // 5. Six-month historical cash flow trend
        val monthNamesEs = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
        val sixMonthTrend = (5 downTo 0).map { offset ->
            val ym = referenceYearMonth.minusMonths(offset.toLong())
            val prefix = ym.toString()
            val ymTxs = approvedTxs.filter { it.dateIso.startsWith(prefix) }
            val inc = ymTxs.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInBase(it).amountMinor }
            val exp = ymTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInBase(it).amountMinor }
            MonthlyTrendPoint(
                yearMonth = prefix,
                labelEs = monthNamesEs[ym.monthValue - 1],
                incomeInBase = Money(inc, baseCurrency),
                expenseInBase = Money(exp, baseCurrency)
            )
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
            institutionGroups = institutionGroups,
            categoryBreakdown = categoryBreakdown,
            sixMonthTrend = sixMonthTrend,
            pendingReviewNotifications = pendingNotifs.sortedByDescending { it.postedAtEpochMillis },
            pendingSubAccountSuggestions = suggestions.sortedByDescending { it.firstSeenEpochMillis },
            recentTransactions = transactions.sortedByDescending { it.timestampEpochMillis }.take(30),
            latestFxProviderLabel = latestProvider,
            activeAutoContributionRules = autoContributionRules
        )
    }

    private fun AccountBalanceOverview.idOrNull(): String = account.id

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
