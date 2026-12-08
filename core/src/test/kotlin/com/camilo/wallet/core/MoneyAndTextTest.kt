package com.camilo.wallet.core

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.core.money.MoneyParser
import com.camilo.wallet.core.text.TextNormalizer
import org.junit.jupiter.api.Test

class MoneyAndTextTest {

    @Test
    fun `parses Colombian and international currency formats accurately`() {
        val bancolombiaPush = MoneyParser.extractPrimaryAmount(
            "Bancolombia le informa Compra por $45.900,00 en EXITO POBLADO T.Cred *1234",
            CurrencyCode.COP
        )
        assertThat(bancolombiaPush).isEqualTo(Money(4_590_000L, CurrencyCode.COP))

        val bancolombiaSmsWithBalance = MoneyParser.extractPrimaryAmount(
            "Compra App BCOLOMBIA *1234 por $1,250,000.00 en MAC CENTER el 08/12. Saldo: $5,400,000.00",
            CurrencyCode.COP
        )
        assertThat(bancolombiaSmsWithBalance).isEqualTo(Money(125_000_000L, CurrencyCode.COP))

        val nequiSms = MoneyParser.extractPrimaryAmount(
            "Pagaste $28,500 en RAPPI. Tu saldo ahora es $150,000.",
            CurrencyCode.COP
        )
        assertThat(nequiSms).isEqualTo(Money(2_850_000L, CurrencyCode.COP))

        val usdCardCharge = MoneyParser.extractPrimaryAmount(
            "Nu: Compra aprobada por USD 19.99 en AMAZON.COM con tu tarjeta *4321",
            CurrencyCode.COP
        )
        assertThat(usdCardCharge).isEqualTo(Money(1_999L, CurrencyCode.USD))

        val usdVerificationCharge = MoneyParser.extractPrimaryAmount(
            "Reverso de compra por US$ 1.00 en GOOGLE *TEMPORARY HOLD",
            CurrencyCode.COP
        )
        assertThat(usdVerificationCharge).isEqualTo(Money(100L, CurrencyCode.USD))

        val euroPurchase = MoneyParser.extractPrimaryAmount(
            "Pagaste € 42,50 en ZARA MADRID con Visa *1234",
            CurrencyCode.COP
        )
        assertThat(euroPurchase).isEqualTo(Money(4_250L, CurrencyCode.EUR))
    }

    @Test
    fun `converts money between currencies preserving original immutable value`() {
        val originalUsd = Money(2_000L, CurrencyCode.USD) // USD 20.00
        val convertedCop = originalUsd.convertTo(CurrencyCode.COP, rateFromThisToTarget = 4_200.0)

        assertThat(originalUsd.currency).isEqualTo(CurrencyCode.USD)
        assertThat(originalUsd.amountMinor).isEqualTo(2_000L)
        assertThat(convertedCop).isEqualTo(Money(8_400_000L, CurrencyCode.COP)) // COP 84.000
        assertThat(convertedCop.format()).isEqualTo("$ 84.000")
    }

    @Test
    fun `cleans POS merchant names and computes fuzzy similarity`() {
        val cleaned = TextNormalizer.cleanMerchantName("BOLD*CREPES Y WAFFLES POBLADO CO el 12/10 a las 14:30")
        assertThat(cleaned).isEqualTo("CREPES Y WAFFLES POBLADO")

        val sim = TextNormalizer.similarity("CREPES Y WAFFLES", "CREPES & WAFFLES POBLADO")
        assertThat(sim).isGreaterThan(0.55)
    }

    @Test
    fun `detects smishing SMS links while allowing normal bank notifications`() {
        assertThat(
            TextNormalizer.isLikelySmishing(
                "Bancolombia: Compra por $850.000 en proceso. Si no fuiste tu cancela en https://bit.ly/bcol-seguro",
                isSmsChannel = true
            )
        ).isTrue()

        assertThat(
            TextNormalizer.isLikelySmishing(
                "Bancolombia: Compra aprobada por $45.900,00 en EXITO POBLADO con T.Cred *1234",
                isSmsChannel = true
            )
        ).isFalse()
    }
}
