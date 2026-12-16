package com.camilo.wallet.domain.model

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import kotlinx.serialization.Serializable

@Serializable
enum class InstitutionRoutingMode {
    /** All notifications for this bank go directly to its global umbrella account. */
    GLOBAL_ONLY,
    /** Routes to matching sub-accounts (*1234) and suggests creating sub-accounts when new digits appear. */
    SUBACCOUNTS_WITH_SUGGESTIONS
}

@Serializable
data class FinancialInstitution(
    val id: String,
    val institutionKey: String,
    val name: String,
    val countryCode: String = "CO",
    val linkedPackageNames: List<String> = emptyList(),
    val smsSenders: List<String> = emptyList(),
    val routingMode: InstitutionRoutingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
    val colorHex: Long = 0xFF1B6D4FL,
    val iconKey: String = "bank",
    val sortOrder: Int = 0
)

@Serializable
enum class AccountType(val displayNameEs: String) {
    GLOBAL_INSTITUTION("Cuenta Global del Banco"),
    SAVINGS("Cuenta de Ahorros"),
    CHECKING("Cuenta Corriente"),
    CREDIT_CARD("Tarjeta de Crédito"),
    DIGITAL_WALLET("Billetera Digital"),
    CASH("Efectivo")
}

@Serializable
data class Account(
    val id: String,
    val institutionId: String? = null,
    val parentAccountId: String? = null,
    val name: String,
    val type: AccountType,
    val currency: CurrencyCode = CurrencyCode.COP,
    val accountNumberHint: String? = null,
    val initialBalanceMinor: Long = 0L,
    val creditLimitMinor: Long? = null,
    val colorHex: Long = 0xFF1B6D4FL,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
) {
    val isSubAccount: Boolean get() = parentAccountId != null
    val isCreditCard: Boolean get() = type == AccountType.CREDIT_CARD
}

@Serializable
enum class SubAccountSuggestionStatus {
    PENDING,
    ACCEPTED_CREATED,
    IGNORED_KEEP_GLOBAL
}

@Serializable
data class DiscoveredSubAccountSuggestion(
    val id: String,
    val institutionId: String,
    val institutionName: String,
    val extractedDigits: String,
    val inferredType: AccountType,
    val inferredCurrency: CurrencyCode,
    val sampleNotificationText: String,
    val occurrenceCount: Int = 1,
    val status: SubAccountSuggestionStatus = SubAccountSuggestionStatus.PENDING,
    val createdAccountId: String? = null,
    val firstSeenEpochMillis: Long
)

@Serializable
enum class CategoryType {
    EXPENSE,
    INCOME
}

@Serializable
data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: Long,
    val seedKeywords: List<String> = emptyList()
)

@Serializable
enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER
}

@Serializable
enum class TransactionLifecycleStatus {
    /** Active transaction affecting account balances and analytics. */
    APPROVED,
    /** Approved purchase later cancelled/refunded and paired with a reversal notification (net 0). */
    REVERSED,
    /** Rejected/declined purchase (insufficient funds, blocked card); informational only, 0 balance impact. */
    DECLINED
}

@Serializable
enum class TransactionSource {
    MANUAL,
    NOTIFICATION_AUTO,
    NOTIFICATION_REVIEWED,
    AUTO_CONTRIBUTION
}

@Serializable
data class LedgerTransaction(
    val id: String,
    val type: TransactionType,
    /** Immutable original amount & currency charged by the merchant (e.g. USD 19.99). */
    val originalMoney: Money,
    /** Amount & currency applied to the payment account (e.g. COP 83.958 on a COP card, or USD 19.99 on a USD account). */
    val accountMoney: Money,
    /** Rate used from originalMoney.currency to accountMoney.currency at transaction time. */
    val txToAccountRate: Double = 1.0,
    val accountId: String,
    val institutionId: String? = null,
    /** For TRANSFER / credit card payment: target account and credited amount in target account's currency. */
    val destinationAccountId: String? = null,
    val destinationMoney: Money? = null,
    val categoryId: String? = null,
    val merchantName: String,
    val note: String = "",
    val timestampEpochMillis: Long,
    /** ISO date YYYY-MM-DD in local timezone for historical FX lookup when Base Currency changes. */
    val dateIso: String,
    val lifecycleStatus: TransactionLifecycleStatus = TransactionLifecycleStatus.APPROVED,
    val pairedReversalNotificationId: String? = null,
    val source: TransactionSource = TransactionSource.MANUAL,
    val linkedNotificationIds: List<String> = emptyList(),
    val autoContributionRuleId: String? = null
)

@Serializable
enum class AutoContributionFundingMode(val displayNameEs: String) {
    OWN_ACCOUNT_TRANSFER("Transferencia desde otra cuenta propia"),
    EXTERNAL_INCOME("Ingreso externo directo a la cuenta")
}

@Serializable
enum class AutoContributionTriggerType(val displayNameEs: String) {
    SCHEDULED_CALENDAR("Por calendario recurrente"),
    ON_INCOME_RECEIVED("Al recibir un ingreso")
}

@Serializable
enum class ContributionFrequency(val displayNameEs: String) {
    BIWEEKLY_15_AND_END("Quincenal (día 15 y fin de mes)"),
    MONTHLY_ON_DAY("Mensual (día fijo)"),
    WEEKLY("Semanal"),
    DAILY("Diario"),
    CUSTOM_DAYS("Cada N días")
}

@Serializable
enum class IncomeAmountCalculationMode(val displayNameEs: String) {
    PERCENTAGE("Porcentaje del ingreso (%)"),
    FIXED_AMOUNT("Monto fijo")
}

@Serializable
data class AutoContributionRule(
    val id: String,
    val name: String,
    val isEnabled: Boolean = true,
    val targetAccountId: String,
    val fundingMode: AutoContributionFundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
    val sourceAccountId: String? = null,
    val incomeCategoryId: String? = null,
    val triggerType: AutoContributionTriggerType = AutoContributionTriggerType.SCHEDULED_CALENDAR,
    // Calendar trigger fields
    val frequency: ContributionFrequency = ContributionFrequency.BIWEEKLY_15_AND_END,
    val dayOfMonth: Int = 15,
    val dayOfWeek: Int = 5,
    val customIntervalDays: Int = 30,
    val fixedMoney: Money = Money(0L, CurrencyCode.COP),
    val nextExecutionDateIso: String = "",
    val lastExecutedDateIso: String? = null,
    // Income trigger fields
    val incomeTriggerAccountId: String? = null,
    val incomeTriggerCategoryId: String? = null,
    val minIncomeAmountMinor: Long = 0L,
    val calculationMode: IncomeAmountCalculationMode = IncomeAmountCalculationMode.PERCENTAGE,
    val percentageValue: Double = 10.0,
    // Optional savings goal tracking on this rule
    val targetGoalMoney: Money? = null,
    val totalContributedInTargetMinor: Long = 0L
)

@Serializable
enum class ParsedNotificationIntent {
    APPROVED_EXPENSE,
    APPROVED_INCOME,
    TRANSFER_OUT,
    CARD_PAYMENT,
    REVERSAL,
    DECLINED
}

@Serializable
enum class NotificationProcessingStatus {
    AUTO_POSTED,
    PENDING_REVIEW,
    MERGED_DUPLICATE,
    AUTO_REVERSED,
    DECLINED_INFO,
    BLOCKED_SMISHING,
    IGNORED_NOISE,
    REVIEWED_CONFIRMED,
    DISMISSED
}

@Serializable
data class RawNotificationInput(
    val packageName: String,
    val appDisplayName: String = "",
    val title: String,
    val body: String,
    val postedAtEpochMillis: Long
)

@Serializable
data class NotificationRecord(
    val id: String,
    val packageName: String,
    val appDisplayName: String,
    val title: String,
    val body: String,
    val postedAtEpochMillis: Long,
    val processingStatus: NotificationProcessingStatus,
    val extractedMoney: Money? = null,
    val extractedMerchant: String? = null,
    val extractedDigits: String? = null,
    val inferredAccountType: AccountType? = null,
    val suggestedIntent: ParsedNotificationIntent? = null,
    val suggestedInstitutionId: String? = null,
    val suggestedAccountId: String? = null,
    val suggestedDestinationAccountId: String? = null,
    val suggestedCategoryId: String? = null,
    val candidateReversalTxIds: List<String> = emptyList(),
    val confidence: Double = 0.0,
    val matchedRuleId: String? = null,
    val linkedTransactionId: String? = null
)

@Serializable
data class MonitoredAppConfig(
    val packageName: String,
    val displayName: String,
    val isEnabled: Boolean,
    val isLikelyFinancialOrSms: Boolean = false,
    val linkedInstitutionId: String? = null
)

@Serializable
data class MerchantMemoryRule(
    val normalizedMerchant: String,
    val categoryId: String,
    val preferredAccountId: String? = null,
    val confirmationsCount: Int = 1
)

@Serializable
data class ExchangeRateQuote(
    val dateIso: String,
    val baseCurrency: CurrencyCode,
    val targetCurrency: CurrencyCode,
    val rate: Double,
    val provider: String,
    val fetchedAtEpochMillis: Long
)

@Serializable
enum class DashboardWidgetId(val displayNameEs: String) {
    BALANCE_HERO("Saldo Total"),
    BANKS_GRID("Bancos y Cuentas"),
    AUTO_CONTRIBUTIONS("Aportes Automáticos"),
    CASH_FLOW("Flujo de Caja"),
    BALANCE_TREND("Tendencia del Saldo"),
    EVOLUTION_CHART("Evolución"),
    CATEGORY_DONUT("Distribución por Categorías"),
    RECENT_TRANSACTIONS("Últimos Movimientos");

    companion object {
        val DEFAULT_ORDER: List<DashboardWidgetId> = listOf(
            BALANCE_HERO,
            BANKS_GRID,
            AUTO_CONTRIBUTIONS,
            CASH_FLOW,
            BALANCE_TREND,
            EVOLUTION_CHART,
            CATEGORY_DONUT,
            RECENT_TRANSACTIONS
        )
    }
}

@Serializable
enum class BalanceTrendPeriod(val displayNameEs: String) {
    THIS_WEEK("Esta semana"),
    LAST_7_DAYS("Últimos 7 días"),
    THIS_MONTH("Este mes"),
    LAST_30_DAYS("Últimos 30 días"),
    THIS_YEAR("Este año")
}

@Serializable
enum class CashFlowPeriod(val displayNameEs: String) {
    TODAY("Hoy"),
    THIS_WEEK("Esta semana"),
    LAST_7_DAYS("Últimos 7 días"),
    THIS_MONTH("Este mes"),
    LAST_30_DAYS("Últimos 30 días"),
    THIS_YEAR("Este año")
}

@Serializable
enum class EvolutionRangePreset(val displayNameEs: String) {
    LAST_7_DAYS("1 Semana"),
    LAST_30_DAYS("1 Mes"),
    LAST_3_MONTHS("3 Meses"),
    LAST_6_MONTHS("6 Meses"),
    CUSTOM_DATES("De fecha a fecha")
}

@Serializable
enum class EvolutionGroupingMode(val displayNameEs: String) {
    AUTO("Automático"),
    DAILY("Por día"),
    EVERY_N_DAYS("Cada N días"),
    MONTHLY("Por mes")
}

@Serializable
data class EvolutionChartConfig(
    val preset: EvolutionRangePreset = EvolutionRangePreset.LAST_6_MONTHS,
    val customStartDateIso: String? = null,
    val customEndDateIso: String? = null,
    val groupingMode: EvolutionGroupingMode = EvolutionGroupingMode.AUTO,
    val intervalDays: Int = 7
)
