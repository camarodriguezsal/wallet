package com.camilo.wallet.domain.reconciliation

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.core.text.TextNormalizer
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.ParsedNotificationIntent
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import kotlin.math.abs

sealed interface ReversalMatchResult {
    data class AutoMatched(val targetTransaction: LedgerTransaction, val score: Double) : ReversalMatchResult
    data class AmbiguousCandidates(val candidates: List<LedgerTransaction>) : ReversalMatchResult
    data object NoMatchFound : ReversalMatchResult
}

class DeduplicationAndReversalEngine {

    /**
     * Detects double notifications for the same real-world transaction:
     * - Same app re-posting an identical status-bar update within 90 seconds
     * - Bank Push + Bank SMS within 5 minutes
     * - Google Wallet NFC push + Bank Card push within 5 minutes
     */
    fun findDuplicateTransaction(
        incomingPackage: String,
        incomingIntent: ParsedNotificationIntent,
        incomingMoney: Money,
        incomingMerchant: String,
        incomingDigits: String?,
        incomingInstitutionId: String?,
        incomingAccountId: String?,
        incomingTimestampMs: Long,
        recentTransactions: List<LedgerTransaction>,
        recentNotificationsById: Map<String, NotificationRecord>,
        rateLookup: (from: CurrencyCode, to: CurrencyCode) -> Double?
    ): LedgerTransaction? {
        val expectedTxType = when (incomingIntent) {
            ParsedNotificationIntent.APPROVED_EXPENSE -> TransactionType.EXPENSE
            ParsedNotificationIntent.APPROVED_INCOME -> TransactionType.INCOME
            ParsedNotificationIntent.TRANSFER_OUT,
            ParsedNotificationIntent.CARD_PAYMENT -> TransactionType.TRANSFER
            ParsedNotificationIntent.REVERSAL,
            ParsedNotificationIntent.DECLINED -> return null
        }

        // Special Case: Reconcile against an AUTO_CONTRIBUTION executed within ±24h so bank notifications
        // for the same scheduled debit/deposit/transfer merge cleanly instead of double-counting!
        val matchingAutoContribution = recentTransactions.firstOrNull { tx ->
            tx.lifecycleStatus == TransactionLifecycleStatus.APPROVED &&
                tx.source == TransactionSource.AUTO_CONTRIBUTION &&
                abs(incomingTimestampMs - tx.timestampEpochMillis) <= AUTO_CONTRIBUTION_RECONCILE_WINDOW_MS &&
                isCompatibleWithAutoContribution(
                    tx = tx,
                    incomingIntent = incomingIntent,
                    incomingMoney = incomingMoney,
                    incomingAccountId = incomingAccountId,
                    incomingInstitutionId = incomingInstitutionId,
                    rateLookup = rateLookup
                )
        }
        if (matchingAutoContribution != null) {
            return matchingAutoContribution
        }

        val candidates = recentTransactions.filter { tx ->
            tx.lifecycleStatus == TransactionLifecycleStatus.APPROVED &&
                tx.type == expectedTxType &&
                abs(incomingTimestampMs - tx.timestampEpochMillis) <= CROSS_CHANNEL_WINDOW_MS
        }

        for (tx in candidates) {
            if (!amountsEquivalent(incomingMoney, tx.originalMoney, tx.accountMoney, rateLookup)) {
                continue
            }

            val linkedNotifs = tx.linkedNotificationIds.mapNotNull { recentNotificationsById[it] }
            val cameFromDifferentPackage = linkedNotifs.any {
                !it.packageName.equals(incomingPackage, ignoreCase = true)
            }
            val timeDeltaMs = abs(incomingTimestampMs - tx.timestampEpochMillis)
            val merchantSim = TextNormalizer.similarity(incomingMerchant, tx.merchantName)

            val sameAccountOrDigits = (incomingAccountId != null && incomingAccountId == tx.accountId) ||
                (incomingInstitutionId != null && incomingInstitutionId == tx.institutionId) ||
                (!incomingDigits.isNullOrBlank() && linkedNotifs.any { it.extractedDigits == incomingDigits })

            val conflictingDifferentBanks = incomingInstitutionId != null &&
                tx.institutionId != null &&
                incomingInstitutionId != tx.institutionId

            val existingCameOnlyFromGoogleWallet = linkedNotifs.isNotEmpty() &&
                linkedNotifs.all { isGoogleWalletPackage(it.packageName) }
            val incomingIsGoogleWallet = isGoogleWalletPackage(incomingPackage)
            val googleWalletOverrideAllowed =
                (existingCameOnlyFromGoogleWallet && !incomingIsGoogleWallet) ||
                    (incomingIsGoogleWallet && !existingCameOnlyFromGoogleWallet)

            // Case A: Cross-channel duplicate (e.g. Google Wallet + Bank App/SMS, or Bank App + SMS) within 5 min.
            // Even when Google Wallet uses a virtual card token or is linked by default to a different bank,
            // matching Price + Time between Google Wallet and an official bank notification represents the same purchase!
            if (cameFromDifferentPackage && (!conflictingDifferentBanks || googleWalletOverrideAllowed)) {
                return tx
            }

            // Case B: Same-app status bar update burst within 90 seconds with same merchant
            if (!cameFromDifferentPackage && timeDeltaMs <= SAME_APP_BURST_WINDOW_MS &&
                sameAccountOrDigits && (merchantSim >= 0.75 || incomingMerchant == tx.merchantName)
            ) {
                return tx
            }
        }

        return null
    }

    /**
     * Pairs a "Compra reversada / Anulación / Reembolso" notification with its original APPROVED purchase.
     */
    fun matchReversal(
        reversalMoney: Money,
        reversalMerchant: String,
        reversalAccountId: String?,
        reversalInstitutionId: String?,
        reversalTimestampMs: Long,
        activeTransactions: List<LedgerTransaction>,
        accountsById: Map<String, Account>,
        rateLookup: (from: CurrencyCode, to: CurrencyCode) -> Double?
    ): ReversalMatchResult {
        val eligible = activeTransactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                tx.lifecycleStatus == TransactionLifecycleStatus.APPROVED &&
                tx.timestampEpochMillis <= reversalTimestampMs + 60_000L &&
                (reversalTimestampMs - tx.timestampEpochMillis) <= REVERSAL_LOOKBACK_WINDOW_MS &&
                isAccountCompatibleForReversal(tx, reversalAccountId, reversalInstitutionId, accountsById) &&
                amountsEquivalent(reversalMoney, tx.originalMoney, tx.accountMoney, rateLookup, toleranceRatio = 0.02)
        }

        if (eligible.isEmpty()) return ReversalMatchResult.NoMatchFound

        val scored = eligible.map { tx ->
            var score = 0.35 // Base score for matching amount + compatible account/institution
            if (reversalAccountId != null && tx.accountId == reversalAccountId) {
                score += 0.20
            }
            val merchantSim = if (
                reversalMerchant.isNotBlank() &&
                reversalMerchant !in GENERIC_REVERSAL_MERCHANTS
            ) {
                TextNormalizer.similarity(reversalMerchant, tx.merchantName)
            } else {
                0.5 // Neutral when bank reversal SMS omits merchant name ("Reverso por $45.900 en T.Cred *1234")
            }
            score += 0.30 * merchantSim

            val ageHours = (reversalTimestampMs - tx.timestampEpochMillis).coerceAtLeast(0L) / 3_600_000.0
            score += when {
                ageHours <= 24.0 -> 0.18
                ageHours <= 72.0 -> 0.12
                else -> 0.05
            }
            tx to score.coerceAtMost(0.99)
        }.sortedByDescending { it.second }

        val (bestTx, bestScore) = scored.first()
        if (scored.size == 1 && bestScore >= 0.65) {
            return ReversalMatchResult.AutoMatched(bestTx, bestScore)
        }
        val secondScore = scored.getOrNull(1)?.second ?: 0.0
        if (bestScore >= 0.78 && (bestScore - secondScore) >= 0.12) {
            return ReversalMatchResult.AutoMatched(bestTx, bestScore)
        }
        return ReversalMatchResult.AmbiguousCandidates(scored.take(5).map { it.first })
    }

    /**
     * Pairs an incoming credit in Account B with a recent outgoing debit from Account A (within 15 min)
     * so transfers between own accounts (e.g. Bancolombia -> Nequi) are unified as a single TRANSFER.
     */
    fun findTransferCounterpartForIncomingCredit(
        incomingMoney: Money,
        incomingAccountId: String,
        incomingTimestampMs: Long,
        recentTransactions: List<LedgerTransaction>,
        rateLookup: (from: CurrencyCode, to: CurrencyCode) -> Double?
    ): LedgerTransaction? {
        return recentTransactions
            .filter { tx ->
                tx.lifecycleStatus == TransactionLifecycleStatus.APPROVED &&
                    tx.accountId != incomingAccountId &&
                    (tx.type == TransactionType.EXPENSE || (tx.type == TransactionType.TRANSFER && tx.destinationAccountId == null)) &&
                    abs(incomingTimestampMs - tx.timestampEpochMillis) <= OWN_TRANSFER_WINDOW_MS &&
                    amountsEquivalent(incomingMoney, tx.originalMoney, tx.accountMoney, rateLookup, toleranceRatio = 0.025)
            }
            .minByOrNull { abs(incomingTimestampMs - it.timestampEpochMillis) }
    }

    private fun isAccountCompatibleForReversal(
        tx: LedgerTransaction,
        reversalAccountId: String?,
        reversalInstitutionId: String?,
        accountsById: Map<String, Account>
    ): Boolean {
        if (reversalAccountId == null && reversalInstitutionId == null) return true
        if (reversalAccountId != null && tx.accountId == reversalAccountId) return true
        val txInst = tx.institutionId ?: accountsById[tx.accountId]?.institutionId
        val revInst = reversalInstitutionId ?: reversalAccountId?.let { accountsById[it]?.institutionId }
        return txInst != null && txInst == revInst
    }

    private fun amountsEquivalent(
        incoming: Money,
        txOriginal: Money,
        txAccount: Money,
        rateLookup: (from: CurrencyCode, to: CurrencyCode) -> Double?,
        toleranceRatio: Double = 0.035
    ): Boolean {
        if (incoming.currency == txOriginal.currency && incoming.amountMinor == txOriginal.amountMinor) {
            return true
        }
        if (incoming.currency == txAccount.currency && incoming.amountMinor == txAccount.amountMinor) {
            return true
        }
        // Cross-currency check (e.g., Google Wallet reports USD 10.00 while Bank SMS reports COP 42.100)
        val rate = rateLookup(incoming.currency, txOriginal.currency)
        if (rate != null && rate > 0.0) {
            val converted = incoming.convertTo(txOriginal.currency, rate)
            val diff = abs(converted.amountMinor - txOriginal.amountMinor).toDouble()
            val base = maxOf(txOriginal.amountMinor, 1L).toDouble()
            if (diff / base <= toleranceRatio) return true
        }
        return false
    }

    private fun isCompatibleWithAutoContribution(
        tx: LedgerTransaction,
        incomingIntent: ParsedNotificationIntent,
        incomingMoney: Money,
        incomingAccountId: String?,
        incomingInstitutionId: String?,
        rateLookup: (from: CurrencyCode, to: CurrencyCode) -> Double?
    ): Boolean {
        val amountMatchesSource = amountsEquivalent(incomingMoney, tx.originalMoney, tx.accountMoney, rateLookup)
        val amountMatchesDest = tx.destinationMoney?.let { destM ->
            amountsEquivalent(incomingMoney, tx.originalMoney, destM, rateLookup)
        } ?: false
        if (!amountMatchesSource && !amountMatchesDest) return false

        return when (tx.type) {
            TransactionType.INCOME -> {
                incomingIntent == ParsedNotificationIntent.APPROVED_INCOME &&
                    ((incomingAccountId != null && incomingAccountId == tx.accountId) ||
                        (incomingInstitutionId != null && incomingInstitutionId == tx.institutionId))
            }
            TransactionType.TRANSFER -> {
                when (incomingIntent) {
                    ParsedNotificationIntent.TRANSFER_OUT,
                    ParsedNotificationIntent.CARD_PAYMENT,
                    ParsedNotificationIntent.APPROVED_EXPENSE -> {
                        (incomingAccountId != null && incomingAccountId == tx.accountId) ||
                            (incomingInstitutionId != null && incomingInstitutionId == tx.institutionId)
                    }
                    ParsedNotificationIntent.APPROVED_INCOME -> {
                        incomingAccountId != null && incomingAccountId == tx.destinationAccountId
                    }
                    else -> false
                }
            }
            TransactionType.EXPENSE -> false
        }
    }

    companion object {
        private const val SAME_APP_BURST_WINDOW_MS = 90_000L // 90 seconds
        private const val CROSS_CHANNEL_WINDOW_MS = 5 * 60_000L // 5 minutes
        private const val OWN_TRANSFER_WINDOW_MS = 15 * 60_000L // 15 minutes
        private const val AUTO_CONTRIBUTION_RECONCILE_WINDOW_MS = 24L * 3_600_000L // ±24 hours
        private const val REVERSAL_LOOKBACK_WINDOW_MS = 30L * 24 * 3_600_000L // 30 days
        private val GENERIC_REVERSAL_MERCHANTS = setOf(
            "REVERSO DE COMPRA", "COMPRA RECHAZADA", "COMERCIO", "BANCOLOMBIA", "NU COLOMBIA", "DAVIVIENDA"
        )

        fun isGoogleWalletPackage(packageName: String): Boolean {
            return packageName.equals("com.google.android.apps.walletnfcrel", ignoreCase = true) ||
                packageName.equals("com.google.android.gms", ignoreCase = true)
        }
    }
}
