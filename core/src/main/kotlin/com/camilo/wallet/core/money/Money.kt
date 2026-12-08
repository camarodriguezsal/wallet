package com.camilo.wallet.core.money

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

@Serializable
enum class CurrencyCode(
    val symbol: String,
    val displayNameEs: String,
    val minorDecimals: Int = 2,
    val preferIntegerDisplayWhenZeroCents: Boolean = false
) {
    COP("$", "Peso Colombiano", minorDecimals = 2, preferIntegerDisplayWhenZeroCents = true),
    USD("US$", "Dólar Estadounidense", minorDecimals = 2),
    EUR("€", "Euro", minorDecimals = 2),
    MXN("MX$", "Peso Mexicano", minorDecimals = 2),
    GBP("£", "Libra Esterlina", minorDecimals = 2),
    BRL("R$", "Real Brasileño", minorDecimals = 2),
    CLP("CLP$", "Peso Chileno", minorDecimals = 2, preferIntegerDisplayWhenZeroCents = true),
    PEN("S/", "Sol Peruano", minorDecimals = 2),
    ARS("AR$", "Peso Argentino", minorDecimals = 2, preferIntegerDisplayWhenZeroCents = true),
    CAD("CA$", "Dólar Canadiense", minorDecimals = 2);

    companion object {
        fun fromCodeOrNull(code: String?): CurrencyCode? {
            if (code.isNullOrBlank()) return null
            val clean = code.trim().uppercase()
            return entries.firstOrNull { it.name == clean }
        }
    }
}

@Serializable
data class Money(
    val amountMinor: Long,
    val currency: CurrencyCode
) {
    val isZero: Boolean get() = amountMinor == 0L
    val isNegative: Boolean get() = amountMinor < 0L

    operator fun plus(other: Money): Money {
        require(currency == other.currency) {
            "Cannot add $currency and ${other.currency} without conversion"
        }
        return copy(amountMinor = amountMinor + other.amountMinor)
    }

    operator fun minus(other: Money): Money {
        require(currency == other.currency) {
            "Cannot subtract $currency and ${other.currency} without conversion"
        }
        return copy(amountMinor = amountMinor - other.amountMinor)
    }

    fun absValue(): Money = copy(amountMinor = abs(amountMinor))

    fun toMajorDouble(): Double {
        val factor = 10.0.pow(currency.minorDecimals)
        return amountMinor / factor
    }

    fun convertTo(target: CurrencyCode, rateFromThisToTarget: Double): Money {
        if (currency == target) return this
        require(rateFromThisToTarget > 0.0) { "Exchange rate must be positive: $rateFromThisToTarget" }
        val sourceMajor = toMajorDouble()
        val targetMajor = sourceMajor * rateFromThisToTarget
        return fromMajor(targetMajor, target)
    }

    fun format(includeCurrencyCode: Boolean = false): String {
        val sign = if (amountMinor < 0) "-" else ""
        val absMinor = abs(amountMinor)
        val factor = 10.0.pow(currency.minorDecimals).roundToLong()
        val whole = absMinor / factor
        val fraction = absMinor % factor

        val usesLatamSeparators = currency in setOf(
            CurrencyCode.COP,
            CurrencyCode.EUR,
            CurrencyCode.BRL,
            CurrencyCode.CLP,
            CurrencyCode.ARS
        )
        val thousandsSep = if (usesLatamSeparators) '.' else ','
        val decimalSep = if (usesLatamSeparators) ',' else '.'

        val wholeFormatted = formatWithThousands(whole, thousandsSep)
        val showFraction = !currency.preferIntegerDisplayWhenZeroCents || fraction != 0L
        val numberPart = if (showFraction && currency.minorDecimals > 0) {
            val fracStr = fraction.toString().padStart(currency.minorDecimals, '0')
            "$wholeFormatted$decimalSep$fracStr"
        } else {
            wholeFormatted
        }

        val prefix = "${currency.symbol} "
        val suffix = if (includeCurrencyCode) " ${currency.name}" else ""
        return "$sign$prefix$numberPart$suffix".trim()
    }

    private fun formatWithThousands(value: Long, separator: Char): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val sb = StringBuilder()
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            sb.append(digits[i])
            count++
            if (count == 3 && i > 0) {
                sb.append(separator)
                count = 0
            }
        }
        return sb.reverse().toString()
    }

    companion object {
        fun zero(currency: CurrencyCode): Money = Money(0L, currency)

        fun fromMajor(major: Double, currency: CurrencyCode): Money {
            val factor = 10.0.pow(currency.minorDecimals)
            return Money((major * factor).roundToLong(), currency)
        }
    }
}
