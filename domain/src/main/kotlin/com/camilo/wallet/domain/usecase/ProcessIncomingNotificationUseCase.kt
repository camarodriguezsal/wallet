package com.camilo.wallet.domain.usecase

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.ParsedNotificationIntent
import com.camilo.wallet.domain.model.RawNotificationInput
import com.camilo.wallet.domain.model.SubAccountSuggestionStatus
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.nlp.NlpParseOutcome
import com.camilo.wallet.domain.nlp.OnDeviceFinancialNlpEngine
import com.camilo.wallet.domain.reconciliation.DeduplicationAndReversalEngine
import com.camilo.wallet.domain.reconciliation.ReversalMatchResult
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

sealed interface NotificationProcessResult {
    data object IgnoredUnmonitoredApp : NotificationProcessResult
    data class Recorded(
        val notification: NotificationRecord,
        val affectedTransaction: LedgerTransaction? = null,
        val discoveredSubAccount: DiscoveredSubAccountSuggestion? = null
    ) : NotificationProcessResult
}

class ProcessIncomingNotificationUseCase(
    private val ledgerRepository: WalletLedgerRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val settingsRepository: SettingsRepository,
    private val nlpEngine: OnDeviceFinancialNlpEngine = OnDeviceFinancialNlpEngine(),
    private val reconciliationEngine: DeduplicationAndReversalEngine = DeduplicationAndReversalEngine(),
    private val triggerIncomeBasedContributions: TriggerIncomeBasedContributionsUseCase =
        TriggerIncomeBasedContributionsUseCase(ledgerRepository, exchangeRateRepository)
) {

    suspend operator fun invoke(
        input: RawNotificationInput,
        bypassAppFilter: Boolean = false
    ): NotificationProcessResult {
        ledgerRepository.ensureSeeded()

        val monitoredApps = ledgerRepository.getMonitoredAppsSnapshot()
        val matchingAppConfig = monitoredApps.firstOrNull {
            it.packageName.equals(input.packageName, ignoreCase = true)
        }
        if (!bypassAppFilter) {
            // Only read notifications from apps explicitly enabled by the user
            if (matchingAppConfig == null || !matchingAppConfig.isEnabled) {
                return NotificationProcessResult.IgnoredUnmonitoredApp
            }
        }

        val appName = input.appDisplayName.ifBlank {
            matchingAppConfig?.displayName ?: input.packageName.substringAfterLast('.')
        }
        val dateIso = epochMillisToLocalDateIso(input.postedAtEpochMillis)
        val baseCurrency = settingsRepository.getBaseCurrency()
        val googleWalletLinkedAccountId = settingsRepository.getGoogleWalletLinkedAccountId()

        val institutions = ledgerRepository.getInstitutionsSnapshot()
        val accounts = ledgerRepository.getAccountsSnapshot()
        val suggestions = ledgerRepository.getSubAccountSuggestionsSnapshot()
        val categories = ledgerRepository.getCategoriesSnapshot()
        val merchantRules = ledgerRepository.getMerchantRulesSnapshot()
        val tokenCounts = ledgerRepository.getNaiveBayesTokenCountsSnapshot()
        val rulePacks = ledgerRepository.getActiveRulePacks()

        val ignoredDigitsByInst = suggestions
            .filter { it.status == SubAccountSuggestionStatus.IGNORED_KEEP_GLOBAL }
            .groupBy({ it.institutionId }, { it.extractedDigits })
            .mapValues { it.value.toSet() }

        val notifId = "notif_${UUID.randomUUID()}"

        when (val outcome = nlpEngine.parse(
            input = input.copy(appDisplayName = appName),
            activePacks = rulePacks,
            userInstitutions = institutions,
            userAccounts = accounts,
            ignoredSubAccountDigitsByInstitution = ignoredDigitsByInst,
            categories = categories,
            merchantRules = merchantRules,
            tokenCountsByCategory = tokenCounts,
            defaultFallbackCurrency = baseCurrency,
            googleWalletDefaultAccountId = googleWalletLinkedAccountId
        )) {
            is NlpParseOutcome.IgnoredNoise -> {
                val record = NotificationRecord(
                    id = notifId,
                    packageName = input.packageName,
                    appDisplayName = appName,
                    title = input.title,
                    body = input.body,
                    postedAtEpochMillis = input.postedAtEpochMillis,
                    processingStatus = NotificationProcessingStatus.IGNORED_NOISE,
                    matchedRuleId = outcome.reason
                )
                ledgerRepository.upsertNotification(record)
                return NotificationProcessResult.Recorded(record)
            }

            is NlpParseOutcome.BlockedSmishing -> {
                val record = NotificationRecord(
                    id = notifId,
                    packageName = input.packageName,
                    appDisplayName = appName,
                    title = input.title,
                    body = input.body,
                    postedAtEpochMillis = input.postedAtEpochMillis,
                    processingStatus = NotificationProcessingStatus.BLOCKED_SMISHING,
                    matchedRuleId = outcome.reason
                )
                ledgerRepository.upsertNotification(record)
                return NotificationProcessResult.Recorded(record)
            }

            is NlpParseOutcome.ParsedFinancialEvent -> {
                return handleParsedFinancialEvent(
                    notifId = notifId,
                    input = input,
                    appName = appName,
                    dateIso = dateIso,
                    event = outcome,
                    accounts = accounts,
                    existingSuggestions = suggestions
                )
            }
        }
    }

    private suspend fun handleParsedFinancialEvent(
        notifId: String,
        input: RawNotificationInput,
        appName: String,
        dateIso: String,
        event: NlpParseOutcome.ParsedFinancialEvent,
        accounts: List<Account>,
        existingSuggestions: List<DiscoveredSubAccountSuggestion>
    ): NotificationProcessResult {
        val transactions = ledgerRepository.getTransactionsSnapshot()
        val notificationsById = ledgerRepository.getNotificationsSnapshot().associateBy { it.id }
        val accountsById = accounts.associateBy { it.id }

        // Pre-fetch conversion helper for deduplication/reversal across currencies
        val cachedRates = mutableMapOf<Pair<CurrencyCode, CurrencyCode>, Double>()
        suspend fun resolveRate(from: CurrencyCode, to: CurrencyCode): Double {
            if (from == to) return 1.0
            return cachedRates.getOrPut(from to to) {
                exchangeRateRepository.getRate(from, to, dateIso)
            }
        }
        // Pre-warm common pairs between event currency and existing account currencies
        val relevantCurrencies = (accounts.map { it.currency } + event.money.currency).distinct()
        for (c1 in relevantCurrencies) {
            for (c2 in relevantCurrencies) {
                if (c1 != c2) resolveRate(c1, c2)
            }
        }
        val syncRateLookup: (CurrencyCode, CurrencyCode) -> Double? = { f, t ->
            if (f == t) 1.0 else cachedRates[f to t]
        }

        // 1. Create or increment Sub-Account Discovery Suggestion if new digits were detected!
        val discoveredSuggestion = maybeCreateOrUpdateSubAccountSuggestion(
            event = event,
            sampleText = "${input.title} ${input.body}".trim(),
            timestampMs = input.postedAtEpochMillis,
            existingSuggestions = existingSuggestions
        )

        // 2. Handle DECLINED purchases (never alter account balances!)
        if (event.intent == ParsedNotificationIntent.DECLINED) {
            val declinedTxId = event.matchedAccount?.let { acct ->
                val rate = resolveRate(event.money.currency, acct.currency)
                val declinedTx = LedgerTransaction(
                    id = "tx_${UUID.randomUUID()}",
                    type = TransactionType.EXPENSE,
                    originalMoney = event.money,
                    accountMoney = event.money.convertTo(acct.currency, rate),
                    txToAccountRate = rate,
                    accountId = acct.id,
                    institutionId = event.matchedInstitution?.id ?: acct.institutionId,
                    categoryId = event.suggestedCategoryId,
                    merchantName = event.merchant,
                    note = "Compra rechazada / declinada (sin impacto en saldo)",
                    timestampEpochMillis = input.postedAtEpochMillis,
                    dateIso = dateIso,
                    lifecycleStatus = TransactionLifecycleStatus.DECLINED,
                    source = TransactionSource.NOTIFICATION_AUTO,
                    linkedNotificationIds = listOf(notifId)
                )
                ledgerRepository.upsertTransaction(declinedTx)
                declinedTx.id
            }

            val record = buildRecord(
                notifId, input, appName, event,
                status = NotificationProcessingStatus.DECLINED_INFO,
                linkedTxId = declinedTxId
            )
            ledgerRepository.upsertNotification(record)
            return NotificationProcessResult.Recorded(record, discoveredSubAccount = discoveredSuggestion)
        }

        // 3. Handle REVERSAL ("compra reversada / anulación / reembolso") -> pair with APPROVED purchase!
        if (event.intent == ParsedNotificationIntent.REVERSAL) {
            when (val match = reconciliationEngine.matchReversal(
                reversalMoney = event.money,
                reversalMerchant = event.merchant,
                reversalAccountId = event.matchedAccount?.id,
                reversalInstitutionId = event.matchedInstitution?.id,
                reversalTimestampMs = input.postedAtEpochMillis,
                activeTransactions = transactions,
                accountsById = accountsById,
                rateLookup = syncRateLookup
            )) {
                is ReversalMatchResult.AutoMatched -> {
                    val updatedTx = match.targetTransaction.copy(
                        lifecycleStatus = TransactionLifecycleStatus.REVERSED,
                        pairedReversalNotificationId = notifId,
                        linkedNotificationIds = (match.targetTransaction.linkedNotificationIds + notifId).distinct()
                    )
                    ledgerRepository.upsertTransaction(updatedTx)
                    val record = buildRecord(
                        notifId, input, appName, event,
                        status = NotificationProcessingStatus.AUTO_REVERSED,
                        linkedTxId = updatedTx.id
                    )
                    ledgerRepository.upsertNotification(record)
                    return NotificationProcessResult.Recorded(record, updatedTx, discoveredSuggestion)
                }

                is ReversalMatchResult.AmbiguousCandidates -> {
                    val record = buildRecord(
                        notifId, input, appName, event,
                        status = NotificationProcessingStatus.PENDING_REVIEW,
                        candidateReversalIds = match.candidates.map { it.id }
                    )
                    ledgerRepository.upsertNotification(record)
                    return NotificationProcessResult.Recorded(record, discoveredSubAccount = discoveredSuggestion)
                }

                ReversalMatchResult.NoMatchFound -> {
                    val record = buildRecord(
                        notifId, input, appName, event,
                        status = NotificationProcessingStatus.PENDING_REVIEW
                    )
                    ledgerRepository.upsertNotification(record)
                    return NotificationProcessResult.Recorded(record, discoveredSubAccount = discoveredSuggestion)
                }
            }
        }

        // 4. Handle DOUBLE NOTIFICATIONS (e.g. Google Wallet + Bank push, or Bank App + SMS)
        val duplicateTx = reconciliationEngine.findDuplicateTransaction(
            incomingPackage = input.packageName,
            incomingIntent = event.intent,
            incomingMoney = event.money,
            incomingMerchant = event.merchant,
            incomingDigits = event.extractedDigits,
            incomingInstitutionId = event.matchedInstitution?.id,
            incomingAccountId = event.matchedAccount?.id,
            incomingTimestampMs = input.postedAtEpochMillis,
            recentTransactions = transactions,
            recentNotificationsById = notificationsById,
            rateLookup = syncRateLookup
        )
        if (duplicateTx != null) {
            // If the earlier notification came only from Google Wallet (whether routed to "Otros" or to a
            // default linked Google Wallet account) and this second notification is an official bank SMS/push
            // identifying a concrete bank account (e.g. Davivienda *0469), upgrade to the real bank account!
            val incomingAcct = event.matchedAccount
            val existingLinkedNotifs = duplicateTx.linkedNotificationIds.mapNotNull { notificationsById[it] }
            val existingCameOnlyFromGoogleWallet = existingLinkedNotifs.isNotEmpty() &&
                existingLinkedNotifs.all { DeduplicationAndReversalEngine.isGoogleWalletPackage(it.packageName) }
            val incomingIsGoogleWallet = DeduplicationAndReversalEngine.isGoogleWalletPackage(input.packageName)

            val shouldUpgradeAccount = (
                duplicateTx.accountId == com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID ||
                    duplicateTx.institutionId == null ||
                    (existingCameOnlyFromGoogleWallet && !incomingIsGoogleWallet)
                ) &&
                incomingAcct != null &&
                incomingAcct.id != com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID

            val enrichedTx = if (shouldUpgradeAccount) {
                val upgradedRate = resolveRate(duplicateTx.originalMoney.currency, incomingAcct.currency)
                val upgradedAccountMoney = duplicateTx.originalMoney.convertTo(incomingAcct.currency, upgradedRate)
                val betterMerchant = if (duplicateTx.merchantName in setOf("COMERCIO", "GOOGLE WALLET") &&
                    event.merchant.isNotBlank()
                ) event.merchant else duplicateTx.merchantName
                val extraNote = if (!event.extractedDigits.isNullOrBlank()) "Producto *${event.extractedDigits}" else duplicateTx.note
                duplicateTx.copy(
                    accountId = incomingAcct.id,
                    institutionId = event.matchedInstitution?.id ?: incomingAcct.institutionId,
                    accountMoney = upgradedAccountMoney,
                    txToAccountRate = upgradedRate,
                    merchantName = betterMerchant,
                    note = extraNote,
                    linkedNotificationIds = (duplicateTx.linkedNotificationIds + notifId).distinct()
                )
            } else {
                duplicateTx.copy(
                    linkedNotificationIds = (duplicateTx.linkedNotificationIds + notifId).distinct()
                )
            }
            ledgerRepository.upsertTransaction(enrichedTx)
            val record = buildRecord(
                notifId, input, appName, event,
                status = NotificationProcessingStatus.MERGED_DUPLICATE,
                linkedTxId = enrichedTx.id
            )
            ledgerRepository.upsertNotification(record)
            return NotificationProcessResult.Recorded(record, enrichedTx, discoveredSuggestion)
        }

        // 5. Handle OWN-ACCOUNT TRANSFER PAIRING when incoming credit matches recent outgoing debit!
        if (event.intent == ParsedNotificationIntent.APPROVED_INCOME && event.matchedAccount != null) {
            val counterpartDebit = reconciliationEngine.findTransferCounterpartForIncomingCredit(
                incomingMoney = event.money,
                incomingAccountId = event.matchedAccount.id,
                incomingTimestampMs = input.postedAtEpochMillis,
                recentTransactions = transactions,
                rateLookup = syncRateLookup
            )
            if (counterpartDebit != null) {
                val destAcct = event.matchedAccount
                val destRate = resolveRate(event.money.currency, destAcct.currency)
                val destMoney = event.money.convertTo(destAcct.currency, destRate)
                val unifiedTransfer = counterpartDebit.copy(
                    type = TransactionType.TRANSFER,
                    destinationAccountId = destAcct.id,
                    destinationMoney = destMoney,
                    categoryId = null,
                    merchantName = "Transferencia propia → ${destAcct.name}",
                    linkedNotificationIds = (counterpartDebit.linkedNotificationIds + notifId).distinct()
                )
                ledgerRepository.upsertTransaction(unifiedTransfer)
                val record = buildRecord(
                    notifId, input, appName, event,
                    status = NotificationProcessingStatus.AUTO_POSTED,
                    linkedTxId = unifiedTransfer.id
                )
                ledgerRepository.upsertNotification(record)
                return NotificationProcessResult.Recorded(record, unifiedTransfer, discoveredSuggestion)
            }
        }

        // 6. Auto-post if confidence >= 0.85 and source account is known; otherwise send to Review Inbox!
        val targetAccount = event.matchedAccount
        if (targetAccount != null && event.confidence >= AUTO_POST_CONFIDENCE_THRESHOLD) {
            val rateToAccount = resolveRate(event.money.currency, targetAccount.currency)
            val accountMoney = event.money.convertTo(targetAccount.currency, rateToAccount)

            val isTransfer = event.intent == ParsedNotificationIntent.TRANSFER_OUT ||
                event.intent == ParsedNotificationIntent.CARD_PAYMENT
            val destAccount = event.destinationAccountHint

            // If it looks like a transfer/card payment to an unknown destination account, ask in Review Inbox
            if (isTransfer && destAccount == null) {
                val reviewRecord = buildRecord(
                    notifId, input, appName, event,
                    status = NotificationProcessingStatus.PENDING_REVIEW
                )
                ledgerRepository.upsertNotification(reviewRecord)
                return NotificationProcessResult.Recorded(reviewRecord, discoveredSubAccount = discoveredSuggestion)
            }

            val destMoney = if (isTransfer && destAccount != null) {
                val rateToDest = resolveRate(event.money.currency, destAccount.currency)
                event.money.convertTo(destAccount.currency, rateToDest)
            } else {
                null
            }

            val txType = when {
                isTransfer && destAccount != null -> TransactionType.TRANSFER
                event.intent == ParsedNotificationIntent.APPROVED_INCOME -> TransactionType.INCOME
                else -> TransactionType.EXPENSE
            }

            val autoTx = LedgerTransaction(
                id = "tx_${UUID.randomUUID()}",
                type = txType,
                originalMoney = event.money,
                accountMoney = accountMoney,
                txToAccountRate = rateToAccount,
                accountId = targetAccount.id,
                institutionId = event.matchedInstitution?.id ?: targetAccount.institutionId,
                destinationAccountId = destAccount?.id,
                destinationMoney = destMoney,
                categoryId = if (txType == TransactionType.TRANSFER) null else event.suggestedCategoryId,
                merchantName = event.merchant,
                note = if (!event.extractedDigits.isNullOrBlank()) "Producto *${event.extractedDigits}" else "",
                timestampEpochMillis = input.postedAtEpochMillis,
                dateIso = dateIso,
                lifecycleStatus = TransactionLifecycleStatus.APPROVED,
                source = TransactionSource.NOTIFICATION_AUTO,
                linkedNotificationIds = listOf(notifId)
            )
            ledgerRepository.upsertTransaction(autoTx)
            if (autoTx.type == TransactionType.INCOME) {
                triggerIncomeBasedContributions(autoTx)
            }
            val record = buildRecord(
                notifId, input, appName, event,
                status = NotificationProcessingStatus.AUTO_POSTED,
                linkedTxId = autoTx.id
            )
            ledgerRepository.upsertNotification(record)
            return NotificationProcessResult.Recorded(record, autoTx, discoveredSuggestion)
        } else {
            val reviewRecord = buildRecord(
                notifId, input, appName, event,
                status = NotificationProcessingStatus.PENDING_REVIEW
            )
            ledgerRepository.upsertNotification(reviewRecord)
            return NotificationProcessResult.Recorded(reviewRecord, discoveredSubAccount = discoveredSuggestion)
        }
    }

    private suspend fun maybeCreateOrUpdateSubAccountSuggestion(
        event: NlpParseOutcome.ParsedFinancialEvent,
        sampleText: String,
        timestampMs: Long,
        existingSuggestions: List<DiscoveredSubAccountSuggestion>
    ): DiscoveredSubAccountSuggestion? {
        if (!event.isUnrecognizedSubAccountDigits) return null
        val institution = event.matchedInstitution ?: return null
        val digits = event.extractedDigits ?: return null

        val existing = existingSuggestions.firstOrNull {
            it.institutionId == institution.id && it.extractedDigits == digits
        }
        if (existing != null) {
            if (existing.status != SubAccountSuggestionStatus.PENDING) return null
            val updated = existing.copy(occurrenceCount = existing.occurrenceCount + 1)
            ledgerRepository.upsertSubAccountSuggestion(updated)
            return updated
        }

        val created = DiscoveredSubAccountSuggestion(
            id = "sub_sug_${institution.id}_$digits",
            institutionId = institution.id,
            institutionName = institution.name,
            extractedDigits = digits,
            inferredType = event.inferredAccountType ?: com.camilo.wallet.domain.model.AccountType.SAVINGS,
            inferredCurrency = event.money.currency,
            sampleNotificationText = sampleText.take(180),
            occurrenceCount = 1,
            status = SubAccountSuggestionStatus.PENDING,
            firstSeenEpochMillis = timestampMs
        )
        ledgerRepository.upsertSubAccountSuggestion(created)
        return created
    }

    private fun buildRecord(
        notifId: String,
        input: RawNotificationInput,
        appName: String,
        event: NlpParseOutcome.ParsedFinancialEvent,
        status: NotificationProcessingStatus,
        linkedTxId: String? = null,
        candidateReversalIds: List<String> = emptyList()
    ): NotificationRecord {
        return NotificationRecord(
            id = notifId,
            packageName = input.packageName,
            appDisplayName = appName,
            title = input.title,
            body = input.body,
            postedAtEpochMillis = input.postedAtEpochMillis,
            processingStatus = status,
            extractedMoney = event.money,
            extractedMerchant = event.merchant,
            extractedDigits = event.extractedDigits,
            inferredAccountType = event.inferredAccountType,
            suggestedIntent = event.intent,
            suggestedInstitutionId = event.matchedInstitution?.id,
            suggestedAccountId = event.matchedAccount?.id,
            suggestedDestinationAccountId = event.destinationAccountHint?.id,
            suggestedCategoryId = event.suggestedCategoryId,
            candidateReversalTxIds = candidateReversalIds,
            confidence = event.confidence,
            matchedRuleId = event.matchedRuleId,
            linkedTransactionId = linkedTxId
        )
    }

    companion object {
        const val AUTO_POST_CONFIDENCE_THRESHOLD = 0.85

        fun epochMillisToLocalDateIso(epochMillis: Long): String {
            return Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toString()
        }
    }
}
