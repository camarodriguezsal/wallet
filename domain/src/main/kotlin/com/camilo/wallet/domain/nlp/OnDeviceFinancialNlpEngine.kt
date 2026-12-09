package com.camilo.wallet.domain.nlp

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.core.money.MoneyParser
import com.camilo.wallet.core.text.TextNormalizer
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.MerchantMemoryRule
import com.camilo.wallet.domain.model.ParsedNotificationIntent
import com.camilo.wallet.domain.model.RawNotificationInput

sealed interface NlpParseOutcome {
    data class IgnoredNoise(val reason: String) : NlpParseOutcome
    data class BlockedSmishing(val reason: String) : NlpParseOutcome
    data class ParsedFinancialEvent(
        val intent: ParsedNotificationIntent,
        val money: Money,
        val merchant: String,
        val extractedDigits: String?,
        val inferredAccountType: AccountType?,
        val matchedInstitution: FinancialInstitution?,
        val matchedAccount: Account?,
        val isUnrecognizedSubAccountDigits: Boolean,
        val destinationAccountHint: Account?,
        val suggestedCategoryId: String?,
        val confidence: Double,
        val matchedRuleId: String
    ) : NlpParseOutcome
}

class OnDeviceFinancialNlpEngine(
    private val categoryClassifier: LocalCategoryClassifier = LocalCategoryClassifier()
) {

    private val genericDigitsRegexes = listOf(
        Regex("""(?i)(?:t\.?\s*cred|t\.?\s*deb|tdc|tdd|cta(?:\.\s*aho|\.\s*cte)?|cuenta|ahorros|corriente|tarjeta|visa|mastercard|amex|terminada\s+en)\s*(?:nro|no\.?)?\s*[*•xX]{0,4}\s*(\d{3,4})\b"""),
        Regex("""[*•]{2,4}\s*(\d{3,4})\b"""),
        Regex("""\*(\d{4})\b""")
    )

    private val genericMerchantRegexes = listOf(
        Regex("""(?i)\b(?:lugar|establecimiento|comercio)\s*[:.]?\s*([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+hora\b|\s+tarjeta\b|\s+el\s+\d|\.\s*$|\.$|$)"""),
        Regex("""(?i)(?:compra|pagaste|pago|consumo|reverso|reversada|anulacion|reembolso|rechazada|declinada).*?\b(?:en|at)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+|\s+desde\s+|\s+el\s+\d|\s+a\s+las\s+|\s+hora\s+|\s+por\s+\$|\.\s*|\s+t\.?\s*cred|\s+t\.?\s*deb|\s+cta|\s+[*•]+\d{3,4}|\s+saldo|$)"""),
        Regex("""(?i)(?:transferiste|transferencia|enviaste).*?\b(?:a|hacia)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+desde\s+|\s+el\s+\d|\.\s*|\s+saldo|$)"""),
        Regex("""(?i)(?:recibiste|te cayeron|te enviaron|abono).*?\b(?:de|desde)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\.|!|\s+en\s+tu|\s+tu\s+saldo|$)""")
    )

    fun parse(
        input: RawNotificationInput,
        activePacks: List<CountryRulePack>,
        userInstitutions: List<FinancialInstitution>,
        userAccounts: List<Account>,
        ignoredSubAccountDigitsByInstitution: Map<String, Set<String>>,
        categories: List<Category>,
        merchantRules: List<MerchantMemoryRule>,
        tokenCountsByCategory: Map<String, Map<String, Int>>,
        defaultFallbackCurrency: CurrencyCode = CurrencyCode.COP,
        googleWalletDefaultAccountId: String? = null
    ): NlpParseOutcome {
        val combinedRaw = listOf(input.title.trim(), input.body.trim())
            .filter { it.isNotBlank() }
            .joinToString(". ")

        if (combinedRaw.isBlank()) {
            return NlpParseOutcome.IgnoredNoise("empty_notification")
        }

        val isSmsApp = isKnownSmsPackage(input.packageName)

        // 1. Anti-Smishing Shield
        if (TextNormalizer.isLikelySmishing(combinedRaw, isSmsChannel = isSmsApp)) {
            return NlpParseOutcome.BlockedSmishing("suspicious_external_link_in_message")
        }

        val normalizedText = TextNormalizer.normalizeForMatching(combinedRaw)
        val packs = activePacks.ifEmpty { BuiltInRulePacks.ALL_DEFAULT }

        // 2. Noise / OTP / Promo filter
        for (pack in packs) {
            val hitNoise = pack.noisePatterns.firstOrNull { pattern ->
                normalizedText.contains(TextNormalizer.normalizeForMatching(pattern))
            }
            if (hitNoise != null) {
                return NlpParseOutcome.IgnoredNoise("noise_pattern:$hitNoise")
            }
        }

        // 3. Identify Institution Spec & User FinancialInstitution
        val matchedSpecPair = findMatchingInstitutionSpec(input.packageName, normalizedText, packs)
        val matchedPack = matchedSpecPair?.first ?: packs.first()
        val matchedSpec = matchedSpecPair?.second

        val matchedUserInstitution = resolveUserInstitution(
            packageName = input.packageName,
            normalizedText = normalizedText,
            matchedSpec = matchedSpec,
            userInstitutions = userInstitutions,
            isSmsApp = isSmsApp
        )

        val isGoogleWallet = matchedSpec?.institutionKey == "google_wallet" ||
            input.packageName.equals("com.google.android.apps.walletnfcrel", ignoreCase = true)

        // 4. Extract Account / Card last digits early so card currency & institution can inform parsing
        val extractedDigits = extractAccountDigits(combinedRaw, matchedSpec)
        val inferredAccountType = inferAccountType(normalizedText, matchedUserInstitution)

        val cardMatchedByDigits = if (!extractedDigits.isNullOrBlank()) {
            userAccounts.firstOrNull { !it.isArchived && it.accountNumberHint?.endsWith(extractedDigits) == true }
        } else {
            null
        }
        val googleWalletLinkedAccount = if (isGoogleWallet && !googleWalletDefaultAccountId.isNullOrBlank()) {
            userAccounts.firstOrNull { !it.isArchived && it.id == googleWalletDefaultAccountId }
        } else {
            null
        }
        val effectiveUserInstitution = matchedUserInstitution
            ?: cardMatchedByDigits?.institutionId?.let { instId ->
                userInstitutions.firstOrNull { it.id == instId }
            }
            ?: googleWalletLinkedAccount?.institutionId?.let { instId ->
                userInstitutions.firstOrNull { it.id == instId }
            }

        // 5. Extract primary amount & currency (for GLOBAL wallets like Google Wallet, bare '$' uses card/country currency!)
        val effectiveDefaultCurrency = when {
            matchedPack.countryCode == "GLOBAL" ->
                cardMatchedByDigits?.currency ?: googleWalletLinkedAccount?.currency ?: defaultFallbackCurrency
            else -> matchedPack.defaultCurrency
        }
        val extractedMoney = MoneyParser.extractPrimaryAmount(
            text = combinedRaw,
            defaultCurrency = effectiveDefaultCurrency
        ) ?: MoneyParser.extractPrimaryAmount(combinedRaw, defaultFallbackCurrency)
            ?: return NlpParseOutcome.IgnoredNoise("no_monetary_amount_found")

        // 6. Classify Intent & Lifecycle (Order matters: DECLINED -> REVERSAL -> CARD_PAYMENT -> TRANSFER_OUT -> INCOME -> EXPENSE)
        val intent = classifyIntent(normalizedText, packs, isGoogleWallet = isGoogleWallet)
            ?: return NlpParseOutcome.IgnoredNoise("no_transactional_intent")

        // 7. Extract Merchant / Counterparty
        val rawMerchant = extractMerchant(input.title, input.body, combinedRaw, matchedSpec, effectiveUserInstitution)
        val cleanedMerchant = TextNormalizer.cleanMerchantName(rawMerchant).ifBlank {
            when (intent) {
                ParsedNotificationIntent.CARD_PAYMENT -> "PAGO TARJETA DE CREDITO"
                ParsedNotificationIntent.TRANSFER_OUT -> "TRANSFERENCIA"
                ParsedNotificationIntent.APPROVED_INCOME -> "ABONO RECIBIDO"
                ParsedNotificationIntent.REVERSAL -> "REVERSO DE COMPRA"
                ParsedNotificationIntent.DECLINED -> "COMPRA RECHAZADA"
                ParsedNotificationIntent.APPROVED_EXPENSE -> matchedSpec?.displayName?.uppercase() ?: "COMERCIO"
            }
        }

        // 8. Route to Global Account vs Sub-account / Card (and check for newly discovered sub-account digits!)
        val routing = routeAccount(
            packageName = input.packageName,
            extractedDigits = extractedDigits,
            matchedInstitution = effectiveUserInstitution,
            userAccounts = userAccounts.filter { !it.isArchived },
            ignoredDigitsByInstitution = ignoredSubAccountDigitsByInstitution,
            merchantRules = merchantRules,
            cleanedMerchant = cleanedMerchant,
            isGoogleWallet = isGoogleWallet,
            googleWalletLinkedAccount = googleWalletLinkedAccount
        )

        // 9. Detect if destination of transfer / card payment references another own account!
        val destinationAccount = if (
            intent == ParsedNotificationIntent.TRANSFER_OUT ||
            intent == ParsedNotificationIntent.CARD_PAYMENT
        ) {
            detectOwnDestinationAccount(
                normalizedText = normalizedText,
                extractedDigits = extractedDigits,
                sourceAccount = routing.account,
                userInstitutions = userInstitutions,
                userAccounts = userAccounts.filter { !it.isArchived },
                isCardPayment = intent == ParsedNotificationIntent.CARD_PAYMENT
            )
        } else {
            null
        }

        // 10. Predict Category for Expenses & Incomes
        val categoryPrediction = when (intent) {
            ParsedNotificationIntent.APPROVED_EXPENSE,
            ParsedNotificationIntent.REVERSAL,
            ParsedNotificationIntent.DECLINED -> categoryClassifier.predictCategory(
                merchant = cleanedMerchant,
                fullText = combinedRaw,
                targetType = CategoryType.EXPENSE,
                categories = categories,
                merchantRules = merchantRules,
                tokenCountsByCategory = tokenCountsByCategory
            )
            ParsedNotificationIntent.APPROVED_INCOME -> categoryClassifier.predictCategory(
                merchant = cleanedMerchant,
                fullText = combinedRaw,
                targetType = CategoryType.INCOME,
                categories = categories,
                merchantRules = merchantRules,
                tokenCountsByCategory = tokenCountsByCategory
            )
            ParsedNotificationIntent.TRANSFER_OUT,
            ParsedNotificationIntent.CARD_PAYMENT -> null
        }

        // 11. Compute calibrated confidence score
        val isFallbackOtros = routing.account?.id == com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID
        var confidence = 0.55
        if (effectiveUserInstitution != null || (routing.account != null && !isFallbackOtros)) {
            confidence += 0.18
        } else if (isFallbackOtros) {
            confidence += 0.12
        }
        if (routing.account != null && !isFallbackOtros) {
            confidence += if (routing.isUnrecognizedSubAccountDigits) 0.08 else 0.10
        }
        if (cleanedMerchant !in setOf("COMERCIO", "TRANSFERENCIA", "ABONO RECIBIDO")) confidence += 0.08
        if (categoryPrediction != null && categoryPrediction.confidence >= 0.80) confidence += 0.10
        if (intent == ParsedNotificationIntent.TRANSFER_OUT && destinationAccount != null) confidence += 0.12
        if (intent == ParsedNotificationIntent.CARD_PAYMENT && destinationAccount != null) confidence += 0.15
        if (isGoogleWallet && routing.account != null) {
            confidence = maxOf(confidence, 0.86)
        }
        if (routing.isUnrecognizedSubAccountDigits) {
            // Keep high enough if user prefers auto-posting to bank global, or surface suggestion banner
            confidence = minOf(confidence, 0.86)
        }

        return NlpParseOutcome.ParsedFinancialEvent(
            intent = intent,
            money = extractedMoney,
            merchant = cleanedMerchant,
            extractedDigits = extractedDigits,
            inferredAccountType = inferredAccountType,
            matchedInstitution = effectiveUserInstitution,
            matchedAccount = routing.account,
            isUnrecognizedSubAccountDigits = routing.isUnrecognizedSubAccountDigits,
            destinationAccountHint = destinationAccount,
            suggestedCategoryId = categoryPrediction?.categoryId,
            confidence = confidence.coerceIn(0.0, 0.99),
            matchedRuleId = "${matchedPack.countryCode}:${matchedSpec?.institutionKey ?: "generic"}:${intent.name.lowercase()}"
        )
    }

    private fun classifyIntent(
        normalizedText: String,
        packs: List<CountryRulePack>,
        isGoogleWallet: Boolean = false
    ): ParsedNotificationIntent? {
        fun matchesAny(selector: (CountryRulePack) -> List<String>): Boolean {
            return packs.any { pack ->
                selector(pack).any { pat ->
                    normalizedText.contains(TextNormalizer.normalizeForMatching(pat))
                }
            }
        }

        return when {
            matchesAny { it.declinePatterns } -> ParsedNotificationIntent.DECLINED
            matchesAny { it.reversalPatterns } -> ParsedNotificationIntent.REVERSAL
            matchesAny { it.cardPaymentPatterns } -> ParsedNotificationIntent.CARD_PAYMENT
            matchesAny { it.transferOutPatterns } -> ParsedNotificationIntent.TRANSFER_OUT
            matchesAny { it.incomePatterns } -> ParsedNotificationIntent.APPROVED_INCOME
            matchesAny { it.expensePatterns } -> ParsedNotificationIntent.APPROVED_EXPENSE
            // Google Wallet short format: "RICO RAPIDO. $ 52.000 con Visa •••• 0469" or "$52.000 •••• 0469"
            isGoogleWallet ||
                normalizedText.contains("visa") ||
                normalizedText.contains("mastercard") ||
                normalizedText.contains("••••") ->
                ParsedNotificationIntent.APPROVED_EXPENSE
            else -> null
        }
    }

    private fun findMatchingInstitutionSpec(
        packageName: String,
        normalizedText: String,
        packs: List<CountryRulePack>
    ): Pair<CountryRulePack, InstitutionNlpSpec>? {
        // First match by exact Android packageName
        for (pack in packs) {
            for (spec in pack.institutions) {
                if (spec.knownPackages.any { it.equals(packageName, ignoreCase = true) }) {
                    return pack to spec
                }
            }
        }
        // Next match by text signature (useful for SMS or simulated notifications!)
        for (pack in packs) {
            for (spec in pack.institutions) {
                if (spec.textSignatures.any { sig ->
                        normalizedText.contains(TextNormalizer.normalizeForMatching(sig))
                    }
                ) {
                    return pack to spec
                }
            }
        }
        return null
    }

    private fun resolveUserInstitution(
        packageName: String,
        normalizedText: String,
        matchedSpec: InstitutionNlpSpec?,
        userInstitutions: List<FinancialInstitution>,
        isSmsApp: Boolean = false
    ): FinancialInstitution? {
        // Priority 1: Explicit app package link configured by the user (for non-SMS direct app notifications)
        if (!isSmsApp) {
            userInstitutions.firstOrNull { inst ->
                inst.linkedPackageNames.any { it.equals(packageName, ignoreCase = true) }
            }?.let { return it }
        }
        // Priority 2: Built-in rule pack institution key match
        if (matchedSpec != null) {
            userInstitutions.firstOrNull {
                it.institutionKey.equals(matchedSpec.institutionKey, ignoreCase = true)
            }?.let { return it }
        }
        // Priority 3: Bank name or SMS sender keywords in the notification body/title
        return userInstitutions.firstOrNull { inst ->
            val normName = TextNormalizer.normalizeForMatching(inst.name)
            (normName.length >= 3 && normalizedText.contains(normName)) ||
                inst.smsSenders.any { sender ->
                    val normSender = TextNormalizer.normalizeForMatching(sender)
                    normSender.length >= 3 && normalizedText.contains(normSender)
                }
        }
    }

    private fun extractAccountDigits(
        rawText: String,
        spec: InstitutionNlpSpec?
    ): String? {
        val specRegexes = spec?.accountDigitsPatterns.orEmpty().map { Regex(it) }
        for (regex in specRegexes + genericDigitsRegexes) {
            val match = regex.find(rawText)
            val digits = match?.groupValues?.getOrNull(1)?.trim()
            if (!digits.isNullOrBlank()) return digits
        }
        return null
    }

    private fun inferAccountType(
        normalizedText: String,
        institution: FinancialInstitution?
    ): AccountType {
        return when {
            normalizedText.contains("t.cred") ||
                normalizedText.contains("t cred") ||
                normalizedText.contains("tdc") ||
                normalizedText.contains("tarjeta de credito") ||
                normalizedText.contains("cupo") -> AccountType.CREDIT_CARD
            normalizedText.contains("corriente") ||
                normalizedText.contains("cta.cte") ||
                normalizedText.contains("cta cte") -> AccountType.CHECKING
            normalizedText.contains("nequi") ||
                normalizedText.contains("daviplata") ||
                institution?.institutionKey == "nequi" -> AccountType.DIGITAL_WALLET
            else -> AccountType.SAVINGS
        }
    }

    private fun extractMerchant(
        title: String,
        body: String,
        combinedRaw: String,
        spec: InstitutionNlpSpec?,
        institution: FinancialInstitution?
    ): String {
        val specRegexes = spec?.merchantPatterns.orEmpty().map { Regex(it) }
        for (regex in specRegexes + genericMerchantRegexes) {
            val match = regex.find(combinedRaw)
            val candidate = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (candidate.length >= 2 && !looksLikeBoilerplateTitle(candidate, institution)) {
                return candidate
            }
        }
        // Google Wallet often puts the merchant name directly in the notification title!
        val trimmedTitle = title.trim()
        if (trimmedTitle.length in 2..40 &&
            !looksLikeBoilerplateTitle(trimmedTitle, institution) &&
            MoneyParser.extractPrimaryAmount(trimmedTitle) == null
        ) {
            return trimmedTitle
        }
        return ""
    }

    private fun looksLikeBoilerplateTitle(
        text: String,
        institution: FinancialInstitution?
    ): Boolean {
        val norm = TextNormalizer.normalizeForMatching(text)
        val boilerplate = listOf(
            "bancolombia", "nequi", "nu", "nu colombia", "davivienda", "daviplata",
            "lulo", "lulo bank", "bbva", "google wallet", "google pay", "mensajes",
            "compra aprobada", "notificacion", "alerta", "transaccion exitosa"
        )
        if (boilerplate.any { norm == it }) return true
        val instName = institution?.name?.let { TextNormalizer.normalizeForMatching(it) }
        return instName != null && norm == instName
    }

    private data class AccountRoutingDecision(
        val account: Account?,
        val isUnrecognizedSubAccountDigits: Boolean
    )

    private fun routeAccount(
        packageName: String,
        extractedDigits: String?,
        matchedInstitution: FinancialInstitution?,
        userAccounts: List<Account>,
        ignoredDigitsByInstitution: Map<String, Set<String>>,
        merchantRules: List<MerchantMemoryRule>,
        cleanedMerchant: String,
        isGoogleWallet: Boolean = false,
        googleWalletLinkedAccount: Account? = null
    ): AccountRoutingDecision {
        // 0. If the user explicitly configured this bank as GLOBAL_ONLY, route directly to its Global Account
        // without splitting by card digits or suggesting sub-accounts!
        if (matchedInstitution?.routingMode == com.camilo.wallet.domain.model.InstitutionRoutingMode.GLOBAL_ONLY) {
            val instAccounts = userAccounts.filter { it.institutionId == matchedInstitution.id }
            val globalAccount = instAccounts.firstOrNull { it.parentAccountId == null }
                ?: instAccounts.firstOrNull()
            if (globalAccount != null) {
                return AccountRoutingDecision(
                    account = globalAccount,
                    isUnrecognizedSubAccountDigits = false
                )
            }
        }

        // 1. Exact digits match within matched institution (or across all accounts, e.g. Google Wallet Visa *1234!)
        if (!extractedDigits.isNullOrBlank()) {
            val scopedAccounts = if (matchedInstitution != null) {
                userAccounts.filter { it.institutionId == matchedInstitution.id }
            } else {
                userAccounts
            }
            val exactSubAccount = scopedAccounts.firstOrNull { acct ->
                acct.accountNumberHint?.endsWith(extractedDigits) == true ||
                    extractedDigits.endsWith(acct.accountNumberHint ?: "___")
            } ?: userAccounts.firstOrNull { acct ->
                acct.accountNumberHint?.endsWith(extractedDigits) == true
            }

            if (exactSubAccount != null) {
                return AccountRoutingDecision(exactSubAccount, isUnrecognizedSubAccountDigits = false)
            }
        }

        // 1b. If notification came from Google Wallet with no matching physical card digits,
        // use the user's explicitly linked Google Wallet account/bank/card (or fall back to "Otros" if unlinked!).
        if (isGoogleWallet) {
            if (googleWalletLinkedAccount != null) {
                return AccountRoutingDecision(
                    account = googleWalletLinkedAccount,
                    isUnrecognizedSubAccountDigits = false
                )
            }
            val otrosAccount = userAccounts.firstOrNull {
                it.id == com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID
            }
            return AccountRoutingDecision(account = otrosAccount, isUnrecognizedSubAccountDigits = false)
        }

        // 2. Fallback to institution's Global Account (and check if extractedDigits is newly discovered!)
        if (matchedInstitution != null) {
            val instAccounts = userAccounts.filter { it.institutionId == matchedInstitution.id }
            val globalAccount = instAccounts.firstOrNull { it.parentAccountId == null }
                ?: instAccounts.firstOrNull()

            val ignoredDigits = ignoredDigitsByInstitution[matchedInstitution.id].orEmpty()
            val shouldFlagNewSubAccount = !extractedDigits.isNullOrBlank() &&
                matchedInstitution.routingMode == com.camilo.wallet.domain.model.InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS &&
                extractedDigits !in ignoredDigits

            return AccountRoutingDecision(
                account = globalAccount,
                isUnrecognizedSubAccountDigits = shouldFlagNewSubAccount
            )
        }

        // 3. Check if user trained a preferred account for this merchant
        val learnedAccountId = merchantRules
            .firstOrNull { TextNormalizer.similarity(it.normalizedMerchant, cleanedMerchant) >= 0.85 }
            ?.preferredAccountId
        if (learnedAccountId != null) {
            userAccounts.firstOrNull { it.id == learnedAccountId }?.let {
                return AccountRoutingDecision(it, isUnrecognizedSubAccountDigits = false)
            }
        }

        // 4. Fallback to built-in "Otros" account for unrecognized/unconfigured banks or Google Wallet tokens
        val otrosAccount = userAccounts.firstOrNull {
            it.id == com.camilo.wallet.domain.model.DefaultCatalog.ACCT_OTROS_ID
        }
        return AccountRoutingDecision(account = otrosAccount, isUnrecognizedSubAccountDigits = false)
    }

    private fun detectOwnDestinationAccount(
        normalizedText: String,
        extractedDigits: String?,
        sourceAccount: Account?,
        userInstitutions: List<FinancialInstitution>,
        userAccounts: List<Account>,
        isCardPayment: Boolean
    ): Account? {
        val candidateAccounts = userAccounts.filter { it.id != sourceAccount?.id }
        if (isCardPayment) {
            // Match credit card by digits or same institution's credit card
            if (!extractedDigits.isNullOrBlank()) {
                candidateAccounts.firstOrNull {
                    it.isCreditCard && it.accountNumberHint?.endsWith(extractedDigits) == true
                }?.let { return it }
            }
            candidateAccounts.firstOrNull {
                it.isCreditCard && it.institutionId != null && it.institutionId == sourceAccount?.institutionId
            }?.let { return it }
        }

        // Check if text mentions another institution or account name (e.g. "Transferencia a Nequi")
        for (acct in candidateAccounts) {
            val normAcctName = TextNormalizer.normalizeForMatching(acct.name)
            if (normAcctName.length >= 4 && normalizedText.contains(normAcctName)) {
                return acct
            }
        }
        for (inst in userInstitutions) {
            if (inst.id == sourceAccount?.institutionId) continue
            val normInstName = TextNormalizer.normalizeForMatching(inst.name)
            if (normInstName.length >= 3 && normalizedText.contains(normInstName)) {
                return candidateAccounts.firstOrNull {
                    it.institutionId == inst.id && it.parentAccountId == null
                } ?: candidateAccounts.firstOrNull { it.institutionId == inst.id }
            }
        }
        return null
    }

    private fun isKnownSmsPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower.contains("messaging") ||
            lower.contains("mms") ||
            lower.contains("sms") ||
            lower == "com.samsung.android.messaging" ||
            lower == "com.google.android.apps.messaging"
    }
}
