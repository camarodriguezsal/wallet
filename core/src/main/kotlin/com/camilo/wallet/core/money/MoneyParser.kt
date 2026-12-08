package com.camilo.wallet.core.money

object MoneyParser {

    // Captures explicit currency prefixes/symbols + numeric token + optional trailing ISO currency code
    private val currencyAmountRegex = Regex(
        pattern = "(?i)(?:\\b(COP|USD|EUR|MXN|GBP|BRL|CLP|PEN|ARS|CAD)\\b|(US\\$|U\\\$S|MX\\$|CA\\$|AR\\$|CLP\\$|R\\$|S/|€|£|\\$))\\s*([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)(?:\\s*\\b(COP|USD|EUR|MXN|GBP|BRL|CLP|PEN|ARS|CAD)\\b)?"
    )

    private val trailingCodeAmountRegex = Regex(
        pattern = """(?i)\b([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s+(COP|USD|EUR|MXN|GBP|BRL|CLP|PEN|ARS|CAD)\b"""
    )

    data class ExtractedMoneyCandidate(
        val money: Money,
        val rawMatch: String,
        val startIndex: Int,
        val isBalanceContext: Boolean
    )

    /**
     * Extracts the primary transaction amount from a financial message, ignoring trailing
     * "Saldo disponible: $..." amounts when an earlier transaction amount exists.
     */
    fun extractPrimaryAmount(
        text: String,
        defaultCurrency: CurrencyCode = CurrencyCode.COP
    ): Money? {
        val candidates = extractAllAmounts(text, defaultCurrency)
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { !it.isBalanceContext }?.money
            ?: candidates.first().money
    }

    fun extractAllAmounts(
        text: String,
        defaultCurrency: CurrencyCode = CurrencyCode.COP
    ): List<ExtractedMoneyCandidate> {
        val results = mutableListOf<ExtractedMoneyCandidate>()
        val occupiedRanges = mutableListOf<IntRange>()

        for (match in currencyAmountRegex.findAll(text)) {
            val isoLead = match.groupValues[1]
            val symLead = match.groupValues[2]
            val numericStr = match.groupValues[3]
            val isoTrail = match.groupValues[4]

            val currency = resolveCurrency(isoLead, symLead, isoTrail, defaultCurrency)
            val minor = parseNumericToMinor(numericStr, currency) ?: continue
            if (minor <= 0L) continue

            val contextBefore = text.substring(maxOf(0, match.range.first - 28), match.range.first)
                .lowercase()
            val isBalance = BALANCE_KEYWORDS.any { contextBefore.contains(it) }

            occupiedRanges.add(match.range)
            results.add(
                ExtractedMoneyCandidate(
                    money = Money(minor, currency),
                    rawMatch = match.value,
                    startIndex = match.range.first,
                    isBalanceContext = isBalance
                )
            )
        }

        for (match in trailingCodeAmountRegex.findAll(text)) {
            if (occupiedRanges.any { it.first <= match.range.last && match.range.first <= it.last }) {
                continue
            }
            val numericStr = match.groupValues[1]
            val isoTrail = match.groupValues[2]
            val currency = CurrencyCode.fromCodeOrNull(isoTrail) ?: defaultCurrency
            val minor = parseNumericToMinor(numericStr, currency) ?: continue
            if (minor <= 0L) continue

            val contextBefore = text.substring(maxOf(0, match.range.first - 28), match.range.first)
                .lowercase()
            val isBalance = BALANCE_KEYWORDS.any { contextBefore.contains(it) }

            results.add(
                ExtractedMoneyCandidate(
                    money = Money(minor, currency),
                    rawMatch = match.value,
                    startIndex = match.range.first,
                    isBalanceContext = isBalance
                )
            )
        }

        return results.sortedBy { it.startIndex }
    }

    fun parseNumericToMinor(
        rawNumber: String,
        currency: CurrencyCode = CurrencyCode.COP
    ): Long? {
        val trimmed = rawNumber.trim().replace(" ", "")
        if (trimmed.isEmpty()) return null

        val lastDot = trimmed.lastIndexOf('.')
        val lastComma = trimmed.lastIndexOf(',')

        val normalizedMajorStr = when {
            // Both '.' and ',' present -> last separator is decimal (if 1..2 digits after), other is thousands
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastDot > lastComma) {
                    // Anglo format: 45,900.00
                    trimmed.replace(",", "")
                } else {
                    // Latam/Euro format: 45.900,00
                    trimmed.replace(".", "").replace(',', '.')
                }
            }

            // Only ',' present
            lastComma >= 0 -> {
                val commaCount = trimmed.count { it == ',' }
                val afterComma = trimmed.substring(lastComma + 1)
                when {
                    commaCount > 1 -> trimmed.replace(",", "")
                    afterComma.length in 1..2 -> trimmed.replace(',', '.')
                    afterComma.length == 3 -> {
                        // e.g. "$50,000" in Nequi/Anglo vs "0,500"
                        val before = trimmed.substring(0, lastComma)
                        if (before == "0") trimmed.replace(',', '.') else trimmed.replace(",", "")
                    }
                    else -> trimmed.replace(",", "")
                }
            }

            // Only '.' present
            lastDot >= 0 -> {
                val dotCount = trimmed.count { it == '.' }
                val afterDot = trimmed.substring(lastDot + 1)
                when {
                    dotCount > 1 -> trimmed.replace(".", "")
                    afterDot.length in 1..2 -> trimmed // e.g. 14.99 or 1.00
                    afterDot.length == 3 -> {
                        // e.g. "$45.900" in COP/CLP/ARS/EUR vs decimal
                        val before = trimmed.substring(0, lastDot)
                        if (before == "0") trimmed else trimmed.replace(".", "")
                    }
                    else -> trimmed.replace(".", "")
                }
            }

            else -> trimmed
        }

        val majorValue = normalizedMajorStr.toDoubleOrNull() ?: return null
        return Money.fromMajor(majorValue, currency).amountMinor
    }

    private fun resolveCurrency(
        isoLead: String,
        symLead: String,
        isoTrail: String,
        defaultCurrency: CurrencyCode
    ): CurrencyCode {
        CurrencyCode.fromCodeOrNull(isoLead)?.let { return it }
        CurrencyCode.fromCodeOrNull(isoTrail)?.let { return it }
        return when (symLead.uppercase()) {
            "US$", "U\$S" -> CurrencyCode.USD
            "MX$" -> CurrencyCode.MXN
            "CA$" -> CurrencyCode.CAD
            "AR$" -> CurrencyCode.ARS
            "CLP$" -> CurrencyCode.CLP
            "R$" -> CurrencyCode.BRL
            "S/" -> CurrencyCode.PEN
            "€" -> CurrencyCode.EUR
            "£" -> CurrencyCode.GBP
            "$", "" -> defaultCurrency
            else -> defaultCurrency
        }
    }

    private val BALANCE_KEYWORDS = listOf(
        "saldo",
        "disponible",
        "cupo disp",
        "ahora tienes",
        "tu saldo",
        "avail",
        "balance"
    )
}
