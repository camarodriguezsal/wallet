package com.camilo.wallet.domain.usecase

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.core.text.TextNormalizer
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.SubAccountSuggestionStatus
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import java.util.UUID

/**
 * Confirms or edits a notification from the Review Inbox AND incrementally trains the on-device NLP.
 */
class ApproveNotificationDraftUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val triggerIncomeBasedContributions: TriggerIncomeBasedContributionsUseCase =
        TriggerIncomeBasedContributionsUseCase(ledgerRepository, exchangeRateRepository)
) {

    suspend fun approveAsTransaction(
        notificationId: String,
        type: TransactionType,
        originalMoney: Money,
        accountId: String,
        destinationAccountId: String? = null,
        categoryId: String?,
        merchantName: String,
        customExchangeRateToAccount: Double? = null
    ): LedgerTransaction? {
        val notifications = ledgerRepository.getNotificationsSnapshot()
        val record = notifications.firstOrNull { it.id == notificationId } ?: return null
        val accounts = ledgerRepository.getAccountsSnapshot().associateBy { it.id }
        val account = accounts[accountId] ?: return null

        val dateIso = ProcessIncomingNotificationUseCase.epochMillisToLocalDateIso(record.postedAtEpochMillis)
        val rateToAccount = customExchangeRateToAccount
            ?: exchangeRateRepository.getRate(originalMoney.currency, account.currency, dateIso)
        val accountMoney = originalMoney.convertTo(account.currency, rateToAccount)

        val destAccount = destinationAccountId?.let { accounts[it] }
        val destMoney = if (type == TransactionType.TRANSFER && destAccount != null) {
            val destRate = exchangeRateRepository.getRate(originalMoney.currency, destAccount.currency, dateIso)
            originalMoney.convertTo(destAccount.currency, destRate)
        } else {
            null
        }

        val cleanedMerchant = TextNormalizer.cleanMerchantName(merchantName).ifBlank { merchantName.trim() }
        val tx = LedgerTransaction(
            id = "tx_${UUID.randomUUID()}",
            type = type,
            originalMoney = originalMoney,
            accountMoney = accountMoney,
            txToAccountRate = rateToAccount,
            accountId = account.id,
            institutionId = account.institutionId,
            destinationAccountId = destAccount?.id,
            destinationMoney = destMoney,
            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
            merchantName = cleanedMerchant,
            note = if (!record.extractedDigits.isNullOrBlank()) "Producto *${record.extractedDigits}" else "",
            timestampEpochMillis = record.postedAtEpochMillis,
            dateIso = dateIso,
            lifecycleStatus = TransactionLifecycleStatus.APPROVED,
            source = TransactionSource.NOTIFICATION_REVIEWED,
            linkedNotificationIds = listOf(record.id)
        )
        ledgerRepository.upsertTransaction(tx)
        if (tx.type == TransactionType.INCOME) {
            triggerIncomeBasedContributions(tx)
        }

        // Train the local NLP model (MerchantMemoryRule + Multinomial Naive Bayes tokens)
        if (type != TransactionType.TRANSFER && !categoryId.isNullOrBlank() && cleanedMerchant.isNotBlank()) {
            val tokens = (TextNormalizer.tokenize(cleanedMerchant) +
                TextNormalizer.tokenize("${record.title} ${record.body}")).distinct()
            ledgerRepository.trainMerchantAndTokens(
                normalizedMerchant = cleanedMerchant,
                categoryId = categoryId,
                preferredAccountId = account.id,
                tokens = tokens
            )
        }

        ledgerRepository.upsertNotification(
            record.copy(
                processingStatus = NotificationProcessingStatus.REVIEWED_CONFIRMED,
                linkedTransactionId = tx.id
            )
        )
        return tx
    }

    suspend fun approveReversalPairing(
        reversalNotificationId: String,
        originalTransactionId: String
    ): LedgerTransaction? {
        val record = ledgerRepository.getNotificationsSnapshot()
            .firstOrNull { it.id == reversalNotificationId } ?: return null
        val originalTx = ledgerRepository.getTransactionsSnapshot()
            .firstOrNull { it.id == originalTransactionId } ?: return null

        val reversedTx = originalTx.copy(
            lifecycleStatus = TransactionLifecycleStatus.REVERSED,
            pairedReversalNotificationId = record.id,
            linkedNotificationIds = (originalTx.linkedNotificationIds + record.id).distinct()
        )
        ledgerRepository.upsertTransaction(reversedTx)
        ledgerRepository.upsertNotification(
            record.copy(
                processingStatus = NotificationProcessingStatus.AUTO_REVERSED,
                linkedTransactionId = reversedTx.id
            )
        )
        return reversedTx
    }

    suspend fun dismissNotification(notificationId: String) {
        val record = ledgerRepository.getNotificationsSnapshot()
            .firstOrNull { it.id == notificationId } ?: return
        ledgerRepository.upsertNotification(
            record.copy(processingStatus = NotificationProcessingStatus.DISMISSED)
        )
    }
}

/**
 * Handles the user's choice when a new card/sub-account (*1234) is discovered in notifications,
 * OR allows manual creation of sub-accounts under a Bank.
 */
class ResolveSubAccountSuggestionUseCase(
    private val ledgerRepository: WalletLedgerRepository
) {

    suspend fun acceptAndCreateSubAccount(
        suggestionId: String,
        customName: String,
        type: AccountType,
        currency: CurrencyCode,
        creditLimitMinor: Long? = null,
        retroactivelyMoveMatchingTransactions: Boolean = true
    ): Account? {
        val suggestion = ledgerRepository.getSubAccountSuggestionsSnapshot()
            .firstOrNull { it.id == suggestionId } ?: return null
        val accounts = ledgerRepository.getAccountsSnapshot()
        val parentGlobalAccount = accounts.firstOrNull {
            it.institutionId == suggestion.institutionId && it.parentAccountId == null
        }

        val newSubAccount = Account(
            id = "acct_${suggestion.institutionId}_${suggestion.extractedDigits}_${UUID.randomUUID().toString().take(4)}",
            institutionId = suggestion.institutionId,
            parentAccountId = parentGlobalAccount?.id,
            name = customName.trim().ifBlank { "${suggestion.institutionName} *${suggestion.extractedDigits}" },
            type = type,
            currency = currency,
            accountNumberHint = suggestion.extractedDigits,
            initialBalanceMinor = 0L,
            creditLimitMinor = creditLimitMinor,
            colorHex = parentGlobalAccount?.colorHex ?: 0xFF1B6D4FL
        )
        ledgerRepository.upsertAccount(newSubAccount)

        if (retroactivelyMoveMatchingTransactions && parentGlobalAccount != null) {
            ledgerRepository.reassignTransactionsByDigits(
                institutionId = suggestion.institutionId,
                globalAccountId = parentGlobalAccount.id,
                extractedDigits = suggestion.extractedDigits,
                newSubAccountId = newSubAccount.id
            )
        }

        ledgerRepository.upsertSubAccountSuggestion(
            suggestion.copy(
                status = SubAccountSuggestionStatus.ACCEPTED_CREATED,
                createdAccountId = newSubAccount.id
            )
        )
        return newSubAccount
    }

    suspend fun keepInGlobalAccount(suggestionId: String) {
        val suggestion = ledgerRepository.getSubAccountSuggestionsSnapshot()
            .firstOrNull { it.id == suggestionId } ?: return
        ledgerRepository.upsertSubAccountSuggestion(
            suggestion.copy(status = SubAccountSuggestionStatus.IGNORED_KEEP_GLOBAL)
        )
    }
}

/**
 * Records or edits manual transactions in any currency, automatically converting to the account's currency.
 */
class RecordManualTransactionUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val triggerIncomeBasedContributions: TriggerIncomeBasedContributionsUseCase =
        TriggerIncomeBasedContributionsUseCase(ledgerRepository, exchangeRateRepository)
) {

    suspend operator fun invoke(
        existingTransactionId: String? = null,
        type: TransactionType,
        originalMoney: Money,
        accountId: String,
        destinationAccountId: String? = null,
        categoryId: String?,
        merchantName: String,
        note: String = "",
        timestampEpochMillis: Long = System.currentTimeMillis(),
        overrideTimestampEpochMillis: Long? = null,
        customRateToAccount: Double? = null
    ): LedgerTransaction? {
        val accounts = ledgerRepository.getAccountsSnapshot().associateBy { it.id }
        val account = accounts[accountId] ?: return null
        val existingTx = existingTransactionId?.let { id ->
            ledgerRepository.getTransactionsSnapshot().firstOrNull { it.id == id }
        }

        val effectiveTimestamp = overrideTimestampEpochMillis
            ?: existingTx?.timestampEpochMillis
            ?: timestampEpochMillis
        val dateIso = if (overrideTimestampEpochMillis != null) {
            ProcessIncomingNotificationUseCase.epochMillisToLocalDateIso(overrideTimestampEpochMillis)
        } else {
            existingTx?.dateIso?.takeIf { it.isNotBlank() }
                ?: ProcessIncomingNotificationUseCase.epochMillisToLocalDateIso(effectiveTimestamp)
        }

        val rateToAccount = if (originalMoney.currency == account.currency) {
            1.0
        } else {
            customRateToAccount?.takeIf { it > 0.0 }
                ?: exchangeRateRepository.getRate(originalMoney.currency, account.currency, dateIso)
        }
        val accountMoney = originalMoney.convertTo(account.currency, rateToAccount)

        val destAccount = destinationAccountId?.let { accounts[it] }
        val destMoney = if (type == TransactionType.TRANSFER && destAccount != null) {
            val rateToDest = exchangeRateRepository.getRate(originalMoney.currency, destAccount.currency, dateIso)
            originalMoney.convertTo(destAccount.currency, rateToDest)
        } else {
            null
        }

        val resolvedMerchant = merchantName.trim().ifBlank {
            existingTx?.merchantName?.takeIf { it.isNotBlank() }
                ?: if (type == TransactionType.TRANSFER) "Transferencia → ${destAccount?.name.orEmpty()}" else "Movimiento Manual"
        }

        val tx = LedgerTransaction(
            id = existingTransactionId ?: "tx_${UUID.randomUUID()}",
            type = type,
            originalMoney = originalMoney,
            accountMoney = accountMoney,
            txToAccountRate = rateToAccount,
            accountId = account.id,
            institutionId = account.institutionId,
            destinationAccountId = destAccount?.id,
            destinationMoney = destMoney,
            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
            merchantName = resolvedMerchant,
            note = note.trim(),
            timestampEpochMillis = effectiveTimestamp,
            dateIso = dateIso,
            lifecycleStatus = existingTx?.lifecycleStatus ?: TransactionLifecycleStatus.APPROVED,
            source = existingTx?.source ?: TransactionSource.MANUAL,
            linkedNotificationIds = existingTx?.linkedNotificationIds ?: emptyList(),
            pairedReversalNotificationId = existingTx?.pairedReversalNotificationId,
            autoContributionRuleId = existingTx?.autoContributionRuleId
        )
        ledgerRepository.upsertTransaction(tx)

        if (existingTx == null && tx.type == TransactionType.INCOME) {
            triggerIncomeBasedContributions(tx)
        } else if (existingTx != null &&
            existingTx.linkedNotificationIds.isNotEmpty() &&
            tx.type != TransactionType.TRANSFER &&
            !tx.categoryId.isNullOrBlank()
        ) {
            val normalizedMerchant = TextNormalizer.cleanMerchantName(tx.merchantName)
            if (normalizedMerchant.isNotBlank()) {
                ledgerRepository.trainMerchantAndTokens(
                    normalizedMerchant = normalizedMerchant,
                    categoryId = tx.categoryId,
                    preferredAccountId = tx.accountId,
                    tokens = TextNormalizer.tokenize(normalizedMerchant)
                )
            }
        }
        return tx
    }
}
